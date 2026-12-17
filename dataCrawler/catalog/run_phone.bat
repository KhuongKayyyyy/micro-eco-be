@echo off
rem Background phone re-crawl + import + SKU/inventory + collection tagging.
cd /d %~dp0
set PYTHONIOENCODING=utf-8
set PYTHONUNBUFFERED=1
echo START %date% %time% > result\run_phone_status.txt
python -u crawl.py --category phone > result\run_phone.log 2>&1
echo CRAWL_DONE %time% >> result\run_phone_status.txt
python -u import_mongo.py --category phone > result\imp_phone.log 2>&1
python -u import_mongo.py --category phone --uri mongodb://localhost:27017 >> result\imp_phone.log 2>&1
python -u migrate_skus.py --seed-stock 50 >> result\imp_phone.log 2>&1
python -u migrate_skus.py --seed-stock 50 --uri mongodb://localhost:27017 >> result\imp_phone.log 2>&1
python -u tag_collections.py >> result\imp_phone.log 2>&1
python -u tag_collections.py --uri mongodb://localhost:27017 >> result\imp_phone.log 2>&1
echo ALL_DONE %date% %time% >> result\run_phone_status.txt
