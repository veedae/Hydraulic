#!/bin/bash
# full_run.sh <run>...: starts each pack once with debug logs, then audits blocks, items and entities
S=/tmp/hydraulic-work
for n in "$@"; do R=$S/runs/$n;  echo "=== $n"
python3 -I $S/tools/audit_blocks.py $R $S/server/client.jar $S/src/converter/mappings/textures.json 2>&1 | cut -c1-600
python3 -I $S/tools/audit_items.py $R $S/server/client.jar $S/src/converter/mappings/textures.json 2>&1 | cut -c1-600
python3 -I $S/tools/audit_entities.py $R 2>&1 | cut -c1-2500; python3 -I $S/tools/scantimes.py $n; done
