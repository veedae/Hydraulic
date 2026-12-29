"""order.py <run>: registries where modded entries are before vanilla ones"""
import json,sys
o=json.load(open('/tmp/hydraulic-work/runs/'+sys.argv[1]+'/audit.json'))['order']
for r,k in o.items():
    v=[i for i,x in enumerate(k) if x.startswith('minecraft:')]
    m=[i for i,x in enumerate(k) if not x.startswith('minecraft:')]
    if v and m and min(m)<max(v): print(r,len(v),'vanilla, first modded at',min(m),k[min(m)],'| last vanilla',max(v),k[max(v)],'| modded before last vanilla',sum(i<max(v) for i in m))
