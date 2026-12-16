"""Load result/<category>.json into Mongo (micro-eco DB).

Usage (from micro-eco-be/dataCrawler/catalog):
    python import_mongo.py --category laptop --dry-run
    python import_mongo.py --category laptop                       # DB from MONGO_URI / local-secrets.properties
    python import_mongo.py --category all --uri mongodb://localhost:27017

- Root category  : found by name (parentId null); created if missing.
- Sub-categories : get-or-create by (name, parentId=root).
- Brand          : get-or-create by name (case-insensitive); root category added to brand.categoryIds.
- Product        : UPSERT by `link` (re-running never duplicates). Run migrate_structure.py once before.
"""
import argparse
import json
import re

from bson import ObjectId

from common import RESULT_DIR, get_db, slugify, PRODUCT_CLASS, BRAND_CLASS, CATEGORY_CLASS
from config import CATEGORIES
from sku_model import base_code, build_skus, config_name, group_key


class Resolver:
    def __init__(self, db, dry):
        self.db, self.dry, self.cache = db, dry, {}

    def _insert(self, coll, doc):
        doc["_id"] = ObjectId()
        if not self.dry:
            self.db[coll].insert_one(doc)
        return str(doc["_id"])

    def root(self, name):
        key = ("root", name)
        if key not in self.cache:
            c = self.db.product_category.find_one({"name": name, "parentId": None})
            self.cache[key] = str(c["_id"]) if c else self._insert(
                "product_category", {"name": name, "image": "", "parentId": None, "_class": CATEGORY_CLASS})
        return self.cache[key]

    def sub(self, name, root_id):
        key = ("sub", name, root_id)
        if key not in self.cache:
            c = self.db.product_category.find_one({"name": name, "parentId": root_id})
            if not c:
                print(f"  + sub-category {name}")
            self.cache[key] = str(c["_id"]) if c else self._insert(
                "product_category", {"name": name, "image": "", "parentId": root_id, "_class": CATEGORY_CLASS})
        return self.cache[key]

    def brand(self, name, root_id):
        key = ("brand", name.lower())
        if key not in self.cache:
            b = self.db.brand.find_one({"name": {"$regex": f"^{re.escape(name)}$", "$options": "i"}})
            if not b:
                print(f"  + brand {name}")
            self.cache[key] = str(b["_id"]) if b else self._insert(
                "brand", {"name": name, "image": "", "categoryIds": [], "_class": BRAND_CLASS})
        bid = self.cache[key]
        if not self.dry:
            self.db.brand.update_one({"_id": ObjectId(bid)}, {"$addToSet": {"categoryIds": root_id}})
        return bid


# products from "hot sale"/suggestion carousels that slipped into a category listing
OTHER_ROOT_PREFIX = {
    "Laptop": r"^(điện thoại|máy tính bảng|tai nghe|loa|đồng hồ|sạc|cáp|ốp|miếng dán|camera)\b",
    "Tablet": r"^(điện thoại|laptop|tai nghe|loa|đồng hồ|sạc|cáp|camera)\b",
    "Smartwatch": r"^(điện thoại|laptop|máy tính bảng|tai nghe|loa|sạc|cáp|camera)\b",
    "Sound": r"^(điện thoại|laptop|máy tính bảng|đồng hồ|sạc|camera)\b",
    "Camera": r"^(điện thoại|laptop|máy tính bảng|tai nghe|loa|đồng hồ)\b",
    "Accessory": r"^(điện thoại|laptop|máy tính bảng|iphone \d|samsung galaxy [sazf]\d|đồng hồ thông minh)\b",
}
LD_BRAND_FIX = {"hãng khác": None, "khác": None, "other": None}


def pick_brand(p):
    """JSON-LD brand of the product page > brand of the listing page > brand detected from the name."""
    ld = (p.get("ldBrand") or "").strip()
    ld = re.sub(r"\s*(chính hãng|việt nam|vn)$", "", ld, flags=re.I).strip()
    if ld and ld.lower() not in LD_BRAND_FIX:
        # keep the canonical spelling already used in config (e.g. 'TP-Link', 'Xiaomi')
        from config import KNOWN_BRANDS
        for b in KNOWN_BRANDS:
            if b.lower() == ld.lower():
                return b
        return ld[:1].upper() + ld[1:]
    return p.get("brand") or "Other"


def import_category(db, key, dry):
    path = RESULT_DIR / f"{key}.json"
    if not path.exists():
        print(f"[{key}] {path.name} not found - run crawl.py first")
        return
    products = json.loads(path.read_text(encoding="utf-8")).get("products", [])
    r = Resolver(db, dry)
    root_name = CATEGORIES[key]["root"]
    root_id = r.root(root_name)
    inserted = updated = skipped = foreign = 0
    foreign_re = re.compile(OTHER_ROOT_PREFIX.get(root_name, r"$^"), re.I)
    for p in products:
        if "attributes" not in p:          # detail not crawled yet
            skipped += 1
            continue
        if foreign_re.search(p["name"]):
            foreign += 1
            print(f"  - skip (other category): {p['name'][:70]}")
            continue
        sub_ids = [r.sub(s, root_id) for s in p.get("subCategories", [])]
        doc = {
            "name": p["name"],
            "description": p.get("description", ""),
            "price": p.get("price") or 0,
            "listPrice": p.get("listPrice"),
            "videoURL": p.get("videoURL", ""),
            "brandId": r.brand(pick_brand(p), root_id),
            "categoryId": root_id,
            "images": p.get("images") or ([p["image"]] if p.get("image") else []),
            "attributes": p.get("attributes", []),
            "groupKey": group_key(p["name"], p["link"], p.get("variants")),
            "configName": config_name(p["name"], p["link"], p.get("variants")),
            "skus": build_skus(base_code(p["link"], None), p.get("price") or 0, p.get("listPrice"),
                               p.get("images") or ([p["image"]] if p.get("image") else []),
                               p.get("variants")),
            "_class": PRODUCT_CLASS,
        }
        if dry:
            continue
        res = db.product.update_one(
            {"link": p["link"]},
            {"$set": doc,
             "$addToSet": {"subCategoryIds": {"$each": sub_ids}},
             "$setOnInsert": {"status": "ACTIVE"},
             "$unset": {"variants": ""}},
            upsert=True)
        inserted += 1 if res.upserted_id else 0
        updated += 0 if res.upserted_id else 1
    print(f"[{key}] {'DRY-RUN ' if dry else ''}inserted={inserted} updated={updated} "
          f"skipped(no detail)={skipped} skipped(other category)={foreign} total_in_file={len(products)}")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--category", required=True, choices=list(CATEGORIES) + ["all"])
    ap.add_argument("--uri")
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args()
    db = get_db(args.uri)
    for key in (CATEGORIES if args.category == "all" else [args.category]):
        import_category(db, key, args.dry_run)


if __name__ == "__main__":
    main()
