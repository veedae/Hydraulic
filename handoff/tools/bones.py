import sys,zipfile,json,io,glob,re
run,want=sys.argv[1],sys.argv[2:]
def walk(z):
    for n in z.namelist():
        if n.endswith('.geo.json') or ('models/entity' in n and n.endswith('.json')):
            try: g=json.loads(z.read(n))
            except Exception: continue
            for m in g.get('minecraft:geometry',[]):
                i=m['description']['identifier']
                if any(w in i for w in want): print(i,[b['name']+('<'+b['parent'] if b.get('parent') else '') for b in m.get('bones',[])][:26])
for p in glob.glob(run+'/**/*.mcpack',recursive=True)+glob.glob(run+'/**/packs/*.zip',recursive=True):
    try: walk(zipfile.ZipFile(p))
    except Exception as e: pass
