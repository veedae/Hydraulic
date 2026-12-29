#!/bin/bash
# audit_run.sh <run name>...: starts each pack, dumps what was registered and compares it with Java
S=/tmp/hydraulic-work
for name in "$@"; do
  R=$S/runs/$name; rm -f $R/STOP $R/AUDIT $R/audit.json $R/audit-report.json
  echo "=== $name"
  AUDIT=1 LIMIT=1500 EXTRA=$S/server/audit.jar python3 -I $S/tools/run_server.py $R $S/server/hydraulic.jar
  python3 -I $S/tools/audit_blocks.py $R $S/server/client.jar $S/src/converter/mappings/textures.json 2>&1 | cut -c1-500
  python3 -I $S/tools/audit_items.py $R $S/server/client.jar $S/src/converter/mappings/textures.json 2>&1 | cut -c1-500
  python3 -I $S/tools/audit_entities.py $R 2>&1 | cut -c1-1500
done
