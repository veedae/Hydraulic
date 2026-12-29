S=/tmp/hydraulic-work; r=$1; rm -f $S/runs/$r/STOP
for i in 1 2; do timeout 280 bash $S/tools/full_run.sh $r > $S/results/an3-$r.txt 2>&1; grep "ident" $S/results/an3-$r.txt; python3 -I $S/tools/packhash.py $r $S/h$i.json; done
python3 -I - <<'P'
import json
a,b=[json.load(open(f'/tmp/hydraulic-work/h{i}.json')) for i in (1,2)]
d=[k for k in a.keys()|b.keys() if a.get(k)!=b.get(k)]; print('differing',len(d)); print('\n'.join(sorted(d)[:30]))
P
