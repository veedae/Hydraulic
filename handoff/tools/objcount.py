import zipfile,sys,glob,json,collections,io,os
seen=set(); c=collections.Counter()
for r in glob.glob('/tmp/hydraulic-work/runs/*/mods/*.jar')+glob.glob('/tmp/hydraulic-work/cache/**/*.jar',recursive=True):
    n=os.path.basename(r)
    if n in seen: continue
    seen.add(n)
    try: z=zipfile.ZipFile(r)
    except Exception: continue
    for f in z.namelist():
        if f.startswith('assets/') and '/models/' in f and f.endswith('.json'):
            try: j=json.loads(z.read(f))
            except Exception: continue
            if isinstance(j,dict) and any('loader' in k for k in j):
                c[(n[:40],str(j.get('loader') or j.get('fabric:type') or [v for k,v in j.items() if 'loader' in k][0]))]+=1
for k,v in c.most_common(60): print(v,*k)
