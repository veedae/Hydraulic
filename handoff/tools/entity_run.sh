#!/bin/bash
# entity_run.sh <run>...: runs packs with debug logs and shows how entities were converted
S=/tmp/hydraulic-work
for n in "$@"; do R=$S/runs/$n; rm -f $R/STOP $R/AUDIT $R/audit.json
AUDIT=1 LIMIT=900 EXTRA=$S/server/audit.jar JVM="-Dlog4j2.configurationFile=$S/tools/log4j2-debug.xml -Dlog4j.configurationFile=$S/tools/log4j2-debug.xml" python3 -I $S/tools/run_server.py $R $S/server/hydraulic.jar
python3 -I $S/tools/audit_entities.py $R; grep "EntityPackModule/\|Error processing" $R/logs/all-debug.log > $R/entities.log; done
