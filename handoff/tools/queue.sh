#!/bin/bash
# queue.sh <run>...: rebuilds both jars, then runs full_run.sh for each into its own file <run>.txt
S=/tmp/hydraulic-work; mkdir -p $S/results
bash $S/tools/build.sh > $S/results/build.txt 2>&1; bash $S/tools/build_neo.sh >> $S/results/build.txt 2>&1; grep "BUILD\|error:" $S/results/build.txt
for r in "$@"; do bash $S/tools/full_run.sh $r > $S/results/$r.txt 2>&1; grep -a "AUDIT network" $S/runs/$r/console.log | cut -c1-90; grep -av "Deprec\|getdata" $S/results/$r.txt | tr -d '\0' | cut -c1-330; done
python3 -I - "$@" <<'P'
import zipfile,glob,sys
for r in sys.argv[1:]:
    n=[i.filename for f in glob.glob(f'/tmp/hydraulic-work/runs/{r}/config/hydraulic/storage/*/*.mcpack') for i in zipfile.ZipFile(f).infolist()]
    print(r,'files',len(n),'too long',sum(len(x)>=80 for x in n))
P
