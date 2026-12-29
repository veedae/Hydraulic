#!/bin/bash
# full_run.sh <run>...: starts each pack once with debug logs, then audits blocks, items and entities
S=/tmp/hydraulic-work
for n in "$@"; do R=$S/runs/$n; rm -f $R/STOP $R/AUDIT $R/audit.json $R/audit-report.json; echo "=== $n"
AUDIT=1 LIMIT=900 EXTRA=$S/server/audit.jar JVM="-Dlog4j2.configurationFile=$S/tools/log4j2-debug.xml -Dlog4j.configurationFile=$S/tools/log4j2-debug.xml" python3 -I $S/tools/run_server.py $R $S/server/hydraulic.jar
python3 -I $S/tools/audit_blocks.py $R $S/server/client.jar $S/src/converter/mappings/textures.json 2>&1 | cut -c1-600
python3 -I $S/tools/audit_items.py $R $S/server/client.jar $S/src/converter/mappings/textures.json 2>&1 | cut -c1-600
python3 -I $S/tools/audit_entities.py $R 2>&1 | cut -c1-2500; python3 -I $S/tools/scantimes.py $n; done
