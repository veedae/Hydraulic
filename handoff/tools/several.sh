#!/bin/bash
# several.sh <run>...: full_run.sh for each pack, and a short summary of each
S=/tmp/hydraulic-work; rm -f $S/runs/*/STOP
for r in "$@"; do [ -f $S/runs/$r/audit.json ] && cp $S/runs/$r/audit.json $S/runs/$r/audit-old.json
  bash $S/tools/full_run.sh $r > $S/run-$r.log 2>&1
  python3 -I $S/tools/allempty.py $r | cut -c1-600
  grep -a "PackModule" $S/runs/$r/logs/all-debug.log | grep -a "Could not read the renderer\|Could not convert\|Could not use the model\|Could not make a" | cut -c1-220 | sort -u | head
done; echo ALL DONE
