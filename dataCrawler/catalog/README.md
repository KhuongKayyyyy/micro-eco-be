# Catalog crawler (cellphones.com.vn → micro-eco)

Replaces `dataCrawler/product/main.py` for new categories (phones already imported stay as-is).

| File | Role |
|---|---|
| `config.py` | Categories + listing pages to crawl (brand pages and collection pages) |
| `crawl.py` | Selenium crawler → `result/<category>.json` (resumable, no DB access) |
| `import_mongo.py` | Upsert `result/<category>.json` into Mongo (by product `link`) |
| `migrate_structure.py` | One-off: fix category tree, brand names, variant format, indexes |

Categories: `laptop`, `tablet`, `smartwatch` (watch/band), `sound`, `camera`, `accessory`, or `all`.

## Run
```bash
cd dataCrawler/catalog
pip install -r requirements.txt

# 1) once, before importing (already applied on 2026-12-16 if you see "nothing to change")
python migrate_structure.py --dry-run
python migrate_structure.py

# 2) quick test: 3 products per page
python crawl.py --category laptop --limit 3
python import_mongo.py --category laptop --dry-run

# 3) full crawl + import (each category can take 30-90 min)
python crawl.py --category laptop
python import_mongo.py --category laptop
```
DB target = `--uri` > env `MONGO_URI` > `micro-eco-be/local-secrets.properties` > `mongodb://localhost:27017`.

## Data model written
- `product_category`: roots Phone, Tablet, Laptop, Smartwatch, Sound, Camera, Accessory; sub-categories have `parentId` = root id.
- `product`: `categoryId` = root, `subCategoryIds` = collections (Gaming, Student, Headphone…), `price` (int, giá bán),
  `listPrice` (int, giá gạch or null), `link` (unique), `variants[] {sku, type CONFIG|COLOR, name, price, image, link}`.
- `brand`: `categoryIds` = roots the brand sells in.

## Notes
- Re-running `crawl.py` resumes: products already having details are skipped. Delete `result/<category>.json` to start over.
- A page that 404s is logged in `result/<category>.json → log.failed` and skipped; fix the URL in `config.py`.
- `--headless` may be blocked by the site's bot protection; run with a visible browser if listings come back empty.
