@echo off
rem Background re-crawl + import for sound, camera, smartwatch (started by crawler-agent).
cd /d %~dp0
set PYTHONIOENCODING=utf-8
set PYTHONUNBUFFERED=1
echo START %date% %time% > result\run_status.txt
python -u crawl.py --category sound > result\run_sound.log 2>&1
echo SOUND_DONE %time% >> result\run_status.txt
python -u crawl.py --category camera > result\run_camera.log 2>&1
echo CAMERA_DONE %time% >> result\run_status.txt
python -u crawl.py --category smartwatch --only vong-tay masstel black-shark viettel wonlex myalo goly > result\run_smartwatch.log 2>&1
echo SMARTWATCH_DONE %time% >> result\run_status.txt
python -u import_mongo.py --category sound > result\imp.log 2>&1
python -u import_mongo.py --category camera >> result\imp.log 2>&1
python -u import_mongo.py --category smartwatch >> result\imp.log 2>&1
python -u import_mongo.py --category sound --uri mongodb://localhost:27017 >> result\imp.log 2>&1
python -u import_mongo.py --category camera --uri mongodb://localhost:27017 >> result\imp.log 2>&1
python -u import_mongo.py --category smartwatch --uri mongodb://localhost:27017 >> result\imp.log 2>&1
echo ALL_DONE %date% %time% >> result\run_status.txt
