"""Migration: product.variants -> product.skus + groupKey + configName, and inventory seeding.

Usage (from micro-eco-be/dataCrawler/catalog):
    python migrate_skus.py --dry-run
    python migrate_skus.py                                   # DB from MONGO_URI / local-secrets.properties
    python migrate_skus.py --uri mongodb://localhost:27017
    python migrate_skus.py --seed-stock 50                   # also create inventory rows (only for SKUs without one)

Idempotent: products that already have skus keep their SKU codes.
"""
import argparse
from collections import Counter
from datetime import datetime, timezone

from common import resolve_mongo_uri
from sku_model import base_code, build_skus, config_name, group_key

INVENTORY_CLASS = "com.example.inventoryService.entity.Inventory"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--uri")
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--seed-stock", type=int, default=0, help="initial stock per SKU in micro-eco-inventory")
    args = ap.parse_args()

    from pymongo import MongoClient, UpdateOne
    uri = resolve_mongo_uri(args.uri)
    client = MongoClient(uri, serverSelectionTimeoutMS=20000)
    print("[mongo]", "Atlas" if "mongodb.net" in uri else uri)
    db = client["micro-eco"]
    stats, ops = Counter(), []

    for p in db.product.find({}, {"name": 1, "link": 1, "price": 1, "listPrice": 1, "images": 1,
                                  "variants": 1, "skus": 1, "groupKey": 1, "configName": 1}):
        variants = p.get("variants") or []
        update = {}
        if not p.get("groupKey"):
            update["groupKey"] = group_key(p.get("name"), p.get("link"), variants)
        if not p.get("configName"):
            cfg = config_name(p.get("name"), p.get("link"), variants)
            if cfg:
                update["configName"] = cfg
        if not p.get("skus"):
            update["skus"] = build_skus(base_code(p.get("link"), p["_id"]), p.get("price"), p.get("listPrice"),
                                        p.get("images"), variants)
        if update:
            stats["products_updated"] += 1
            ops.append(UpdateOne({"_id": p["_id"]}, {"$set": update, "$unset": {"variants": ""}}))
        elif "variants" in p:
            ops.append(UpdateOne({"_id": p["_id"]}, {"$unset": {"variants": ""}}))

    if not args.dry_run and ops:
        db.product.bulk_write(ops, ordered=False)
    if not args.dry_run:
        dup = list(db.product.aggregate([{"$unwind": "$skus"}, {"$group": {"_id": "$skus.sku", "n": {"$sum": 1}}},
                                         {"$match": {"n": {"$gt": 1}}}, {"$limit": 3}]))
        if dup:
            print("[index] WARN duplicate SKU codes, unique index not created:", [d["_id"] for d in dup])
        else:
            db.product.create_index("skus.sku", unique=True, sparse=True, name="skus_sku_unique")
            db.product.create_index("groupKey", sparse=True, name="groupKey")
            print("[index] skus.sku (unique) and groupKey ensured")

    groups = Counter(p.get("groupKey") for p in db.product.find({}, {"groupKey": 1}))
    multi = sum(1 for k, n in groups.items() if k and n > 1)
    total_skus = sum(len(p.get("skus") or []) for p in db.product.find({}, {"skus": 1}))
    print(f"products={db.product.count_documents({})} updated={stats['products_updated']} "
          f"skus={total_skus} groups={len(groups)} groups_with_several_configs={multi}"
          + (" (dry-run)" if args.dry_run else ""))

    if args.seed_stock and not args.dry_run:
        inv = client["micro-eco-inventory"].inventory
        now = datetime.now(timezone.utc)
        iops = []
        for p in db.product.find({}, {"skus": 1}):
            for s in p.get("skus") or []:
                iops.append(UpdateOne({"sku": s["sku"]}, {"$setOnInsert": {
                    "sku": s["sku"], "productId": str(p["_id"]), "totalQuantity": args.seed_stock,
                    "reservedQuantity": 0, "availableQuantity": args.seed_stock, "lowStockThreshold": 5,
                    "createdAt": now, "updatedAt": now, "_class": INVENTORY_CLASS}}, upsert=True))
        if iops:
            res = inv.bulk_write(iops, ordered=False)
            inv.create_index("sku", unique=True, name="sku_unique")
            print(f"[inventory] created={res.upserted_count} existing={len(iops) - res.upserted_count}")


if __name__ == "__main__":
    main()
