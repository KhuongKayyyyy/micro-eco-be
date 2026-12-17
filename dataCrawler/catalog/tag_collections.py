"""Tag products into sub-categories that have no listing page on cellphones, using name / attributes.

Usage: python tag_collections.py [--uri mongodb://localhost:27017] [--dry-run]
Idempotent ($addToSet).
"""
import argparse
import re

from common import get_db

# (root, sub-category, rule) - rule gets the product document and returns True to tag it.
# Attribute names / values are matched against the Vietnamese labels stored from cellphones.
RULES = [
    ("Phone", "5G Phone", lambda p: any(re.search(r"\b5G\b", a.get("value") or "", re.I)
                                        for a in p.get("attributes") or [] if re.search(r"mạng|network", a.get("name") or "", re.I))
     or re.search(r"\b5G\b", p.get("name") or "")),
    ("Phone", "Foldable Phone", lambda p: re.search(r"\b(fold|flip|duo|razr|find n|magic v|mix flip)", p.get("name") or "", re.I)),
    ("Tablet", "For kid", lambda p: re.search(r"kid|trẻ em", p.get("name") or "", re.I)),
    ("Tablet", "Gaming", lambda p: re.search(r"legion|gaming|redmagic|rog", p.get("name") or "", re.I)),
    ("Tablet", "Graphics - Creative", lambda p: re.search(r"ipad pro|ipad air|tab s\d+ ultra|matepad pro|wacom", p.get("name") or "", re.I)),
    ("Tablet", "Education - Work", lambda p: re.search(r"ipad( gen| a\d+| \d+)|tab a\d|redmi pad|pad se|idea tab|tab m\d", p.get("name") or "", re.I)),
    ("Camera", "AI Camera", lambda p: re.search(r"\bAI\b", p.get("name") or "")),
]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--uri")
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args()
    db = get_db(args.uri)
    roots = {c["name"]: str(c["_id"]) for c in db.product_category.find({"parentId": None})}
    for root, sub, rule in RULES:
        if root not in roots:
            continue
        cat = db.product_category.find_one({"name": sub, "parentId": roots[root]})
        if not cat:
            print(f"[skip] sub-category {root}>{sub} not found")
            continue
        sid = str(cat["_id"])
        ids = [p["_id"] for p in db.product.find({"categoryId": roots[root]}, {"name": 1, "attributes": 1}) if rule(p)]
        if ids and not args.dry_run:
            db.product.update_many({"_id": {"$in": ids}}, {"$addToSet": {"subCategoryIds": sid}})
        total = db.product.count_documents({"subCategoryIds": sid})
        print(f"[{root}>{sub}] matched={len(ids)} now_in_sub={total}{' (dry-run)' if args.dry_run else ''}")


if __name__ == "__main__":
    main()
