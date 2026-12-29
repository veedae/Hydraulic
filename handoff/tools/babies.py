import zipfile,glob,json,sys
R='/tmp/hydraulic-work/runs/'+sys.argv[1]; want=sys.argv[2:]
seen=set(); 
for p in set(glob.glob(R+'/**/*.mcpack',recursive=True)+glob.glob(R+'/**/packs/*.zip',recursive=True)):
    try: z=zipfile.ZipFile(p)
    except Exception: continue
    geo={}; anim=set(); ents=[]
    for f in z.namelist():
        if 'models/entity' in f and f.endswith('.json'):
            for g in json.loads(z.read(f)).get('minecraft:geometry',[]): geo[g['description']['identifier']]=g
        if f.endswith('.animation.json'): anim|=set(json.loads(z.read(f))['animations'])
        if f.endswith('.entity.json'): ents.append((f,json.loads(z.read(f))['minecraft:client_entity']['description']))
    for f,d in ents:
        if d['identifier'].startswith('minecraft:'): continue
        for g in d.get('geometry',{}).values():
            if g not in geo and 'item_sprite' not in g and 'empty' not in g: print('MISSING GEO',d['identifier'],g)
        for a in d.get('animations',{}).values():
            if a not in anim: print('MISSING ANIM',d['identifier'],a)
        if 'baby' in d['geometry']: seen.add(d['identifier'])
        if any(w in d['identifier'] for w in want):
            e=dict(d); e['textures']=dict(list(d['textures'].items())[:3]); print(json.dumps(e)[:1700])
            for g in d['geometry'].values(): print(g,'height',geo[g]['description'].get('visible_bounds_height'),'bones',len(geo[g]['bones']))
            rc=[n for n in z.namelist() if n.endswith('/'+d['identifier'].split(':')[1]+'.render_controllers.json')]
            for n in rc: print(json.dumps(json.loads(z.read(n)))[:700])
print(len(seen),sorted(seen))
