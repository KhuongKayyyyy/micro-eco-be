@echo off
rem Resume phone crawl (failed details + new filter pages), then import + SKU/inventory + tagging on local and Atlas.
cd /d %~dp0
set PYTHONIOENCODING=utf-8
set PYTHONUNBUFFERED=1
echo START %date% %time% > result\run_phone_retry_status.txt
python -u crawl.py --category phone --headless > result\run_phone_retry.log 2>&1
echo CRAWL_DONE %time% >> result\run_phone_retry_status.txt
python -u import_mongo.py --category phone --uri mongodb://localhost:27017 > result\imp_phone_retry_local.log 2>&1
python -u migrate_skus.py --seed-stock 50 --uri mongodb://localhost:27017 >> result\imp_phone_retry_local.log 2>&1
python -u tag_collections.py --uri mongodb://localhost:27017 >> result\imp_phone_retry_local.log 2>&1
echo LOCAL_DONE %time% >> result\run_phone_retry_status.txt
python -u import_mongo.py --category phone > result\imp_phone_retry_atlas.log 2>&1
python -u migrate_skus.py --seed-stock 50 >> result\imp_phone_retry_atlas.log 2>&1
python -u tag_collections.py >> result\imp_phone_retry_atlas.log 2>&1
echo ALL_DONE %date% %time% >> result\run_phone_retry_status.txt
