"""One-off migration: fix category tree, brands and variant format BEFORE importing new categories.

Usage (from micro-eco-be/dataCrawler/catalog):
    python migrate_structure.py --dry-run                       # show what would change (DB from local-secrets / MONGO_URI)
    python migrate_structure.py                                 # apply
    python migrate_structure.py --uri mongodb://localhost:27017 # apply on local Mongo

Idempotent: safe to run several times.
"""
import argparse
import re
from collections import Counter

from bson import ObjectId

from common import get_db, parse_price, slugify, CATEGORY_CLASS

# Current root categories (parentId = null)
ROOTS = {
    "Phone": "69de5fb70fe88603040cb61f",
    "Tablet": "69de5fb70fe88603040cb627",
    "Laptop": "69de5fb70fe88603040cb62e",
    "Sound": "69de5fb70fe88603040cb635",
    "Camera": "69de5fb70fe88603040cb641",
    "Smartwatch": "69de5fb70fe88603040cb63a",
}
# New roots to create (fixed ids so every environment gets the same ids)
NEW_ROOTS = {
    "Accessory": ("69de5fb70fe88603040cb651",
                  "https://cdn2.cellphones.com.vn/insecure/rs:fill:150:0/q:70/plain/https://cellphones.com.vn/media/wysiwyg/phu-kien.png"),
}
# Old parent ids (from a previous DB) still referenced by sub-categories -> new root name
OLD_PARENT_TO_ROOT = {
    "69ce6550be33ad534a0a9bff": "Phone",
    "69ce682c6ba21a05b16e1100": "Tablet",
    "69ce68f46ba21a05b16e1107": "Laptop",
    "69ce7d446ba21a05b16e110e": "Sound",
    "69ce7e256ba21a05b16e1113": "Smartwatch",
    "69ce7ec96ba21a05b16e111a": "Camera",
}
BRAND_RENAMES = {"Xioami": "Xiaomi", "Mastel": "Masstel"}


def id_of(doc):
    return str(doc["_id"])


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--uri")
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args()
    db = get_db(args.uri)
    dry = args.dry_run
    changes = Counter()

    # ---------- 1. categories ----------
    sample = db.product_category.find_one()
    use_oid = isinstance(sample["_id"], ObjectId) if sample else True
    root_ids = dict(ROOTS)
    for name, (cid, image) in NEW_ROOTS.items():
        existing = db.product_category.find_one({"name": name, "parentId": None})
        if existing:
            root_ids[name] = id_of(existing)
            continue
        root_ids[name] = cid
        doc = {"_id": ObjectId(cid) if use_oid else cid, "name": name, "image": image,
               "parentId": None, "_class": CATEGORY_CLASS}
        print(f"[category] create root {name} ({cid})")
        changes["category_root_created"] += 1
        if not dry:
            db.product_category.insert_one(doc)

    valid_ids = {id_of(c) for c in db.product_category.find({}, {"_id": 1})} | set(root_ids.values())
    for c in db.product_category.find():
        pid = c.get("parentId")
        if pid is None or pid in valid_ids:
            continue
        root = OLD_PARENT_TO_ROOT.get(pid)
        if not root:
            print(f"[category] WARN {c['name']} has unknown parentId {pid} - left unchanged")
            continue
        print(f"[category] {c['name']}: parentId {pid} -> {root} ({root_ids[root]})")
        changes["category_parent_fixed"] += 1
        if not dry:
            db.product_category.update_one({"_id": c["_id"]}, {"$set": {"parentId": root_ids[root]}})

    # ---------- 2. brands ----------
    for old, new in BRAND_RENAMES.items():
        if db.brand.find_one({"name": old}):
            print(f"[brand] rename {old} -> {new}")
            changes["brand_renamed"] += 1
            if not dry:
                db.brand.update_one({"name": old}, {"$set": {"name": new}})
    for b in db.brand.find():
        cats = sorted(db.product.distinct("categoryId", {"brandId": id_of(b)}))
        merged = sorted(set(b.get("categoryIds") or []) | set(cats))
        if merged != sorted(b.get("categoryIds") or []):
            changes["brand_categoryIds_set"] += 1
            if not dry:
                db.brand.update_one({"_id": b["_id"]}, {"$set": {"categoryIds": merged}})

    # ---------- 3. products ----------
    for p in db.product.find({}, {"variants": 1, "price": 1, "listPrice": 1, "subCategoryIds": 1}):
        update = {}
        if "subCategoryIds" not in p:
            update["subCategoryIds"] = []
        if "listPrice" not in p:
            update["listPrice"] = None
        if not isinstance(p.get("price"), (int, float)) and p.get("price") is not None:
            update["price"] = parse_price(p["price"])
        new_variants, touched = [], False
        for v in p.get("variants") or []:
            v = dict(v)
            if "value" in v and "price" not in v:          # very old format
                v["price"] = v.pop("value")
                touched = True
            if v.get("price") is not None and not isinstance(v["price"], (int, float)):
                v["price"] = parse_price(v["price"])
                touched = True
            if not v.get("type"):
                v["type"] = "CONFIG"
                touched = True
            # old phone crawl mixed colors and configs: only "128GB", "1TB"... are configs
            if v.get("type") == "CONFIG" and not re.search(r"\d+\s*(GB|TB)", v.get("name") or "", re.I):
                v["type"] = "COLOR"
                v["sku"] = None
                touched = True
            if not v.get("sku"):
                v["sku"] = f"{id_of(p)}-{slugify(v.get('name'))}"
                touched = True
            new_variants.append(v)
        if touched:
            update["variants"] = new_variants
        if update:
            changes["product_updated"] += 1
            if not dry:
                db.product.update_one({"_id": p["_id"]}, {"$set": update})

    # ---------- 4. indexes ----------
    dup = list(db.product.aggregate([
        {"$match": {"link": {"$type": "string"}}},
        {"$group": {"_id": "$link", "n": {"$sum": 1}}},
        {"$match": {"n": {"$gt": 1}}}, {"$limit": 5}]))
    if dup:
        print(f"[index] WARN duplicate product links found (e.g. {dup[0]['_id']}) - unique index NOT created")
    elif not dry:
        db.product.create_index("link", unique=True, sparse=True, name="link_unique")
        print("[index] product.link unique index ensured")
    if not dry:
        db.product.create_index("subCategoryIds", name="subCategoryIds")
        db.brand.create_index("categoryIds", name="categoryIds")

    print("\n=== SUMMARY", "(dry-run, nothing written)" if dry else "(applied)")
    for k, v in changes.items():
        print(f"  {k}: {v}")
    print("  root ids:", root_ids)


if __name__ == "__main__":
    main()
