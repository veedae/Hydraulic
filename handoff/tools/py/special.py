# special.py <mods dir>...: which special item models the mods' item files use
import sys,zipfile,io,json,glob,collections,os
types=collections.defaultdict(list)
def walk(o,item):
    if isinstance(o,dict):
        if o.get('type') in('minecraft:special','special'):
            m=o.get('model',{}); types[m.get('type')].append((item,json.dumps(m),o.get('base')))
        for v in o.values(): walk(v,item)
    elif isinstance(o,list):
        for v in o: walk(v,item)
def scan(z):
    for n in z.namelist():
        p=n.split('/')
        if len(p)>3 and p[0]=='assets' and p[2]=='items' and n.endswith('.json'):
            try: walk(json.loads(z.read(n)),p[1]+':'+'/'.join(p[3:])[:-5])
            except Exception as e: pass
        elif n.endswith('.jar'):
            try: scan(zipfile.ZipFile(io.BytesIO(z.read(n))))
            except Exception: pass
for d in sys.argv[1:]:
    for j in glob.glob(d+'/*.jar'):
        try: scan(zipfile.ZipFile(j))
        except Exception as e: print(j,e)
for t,v in sorted(types.items(),key=lambda x:-len(x[1])): print(t,len(set(x[0] for x in v))); [print('     ',*x) for x in sorted(set(v))[:3]]
