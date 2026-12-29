"""Lists the texture of every modded fluid block: fluids.py <run>"""
import json,sys,glob,zipfile
R='/tmp/hydraulic-work/runs/'+sys.argv[1]; a=json.load(open(R+'/audit.json')); T={}; files=set()
for f in glob.glob(R+'/config/hydraulic/storage/**/*.mcpack',recursive=True):
    z=zipfile.ZipFile(f); files|=set(z.namelist())
    if 'textures/terrain_texture.json' in z.namelist(): T.update(json.loads(z.read('textures/terrain_texture.json'))['texture_data'])
ok=n=0; bad=[]
for k,v in a['states'].items():
    if not k.endswith('[level=0]') or k.startswith('minecraft') or 'cauldron' in k: continue
    b=a['blocks'][v['bedrock']['block']]; m=b['components'].get('materials') or {}
    ts={x[0] for x in m.values()}; n+=1
    ps=[(T.get(t) or {}).get('textures') for t in ts]
    ps=[p.get('path') if isinstance(p,dict) else p for p in ps]
    if ts and "hydraulic:missing" not in ts: ok+=1; print("  ",k,sorted(ps))
    else: bad.append((k,sorted(map(str,ts)),ps))
print(sys.argv[1],'fluids',ok,'/',n); [print('  ',x) for x in bad[:8]]
