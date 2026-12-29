# particles.py <run> <log name>: spawns every particle the run's mods have a file for next to the Bedrock client, and lists what it is shown
import sys,zipfile,glob,io,re,time,subprocess,collections,json
S='/tmp/hydraulic-work'; run,name=sys.argv[1:3]; R=f'{S}/runs/{run}'
ids=set()
def walk(z,d):
    for i in z.namelist():
        m=re.fullmatch(r'assets/([^/]+)/particles/(.+)\.json',i)
        if m and m[1]!='minecraft': ids.add(f'{m[1]}:{m[2]}')
        if i.endswith('.jar') and d<3:
            try: walk(zipfile.ZipFile(io.BytesIO(z.read(i))),d+1)
            except Exception: pass
for f in glob.glob(R+'/mods/*.jar'): walk(zipfile.ZipFile(f),0)
def cmd(*c): subprocess.run(['bash',f'{S}/tools/bot/cmd.sh',run,*c])
ids=sorted(ids); log=f'{S}/tools/bot/logs/{name}'
start=len(open(log,errors='replace').read()); con=len(open(R+'/console.log','rb').read())
for i in range(0,len(ids),10):
    cmd(*[f'execute at BedrockBot run particle {x} ~ ~2 ~ 0.2 0.2 0.2 0.05 3 force' for x in ids[i:i+10]])
time.sleep(3)
got=collections.defaultdict(list)
for l in open(log,errors='replace').read()[start:].splitlines():
    m=re.search(r'PARTICLE (\S+) (.*)',l)
    if m: got[m[1]].append(m[2])
base=collections.defaultdict(list)
for k,v in got.items():
    t=re.sub(r'_glowing$','',k); t=t if t in ids else re.sub(r'_(fixed|upright)$','',t); base[t]+= [(k,x) for x in v]
con=open(R+'/console.log','rb').read()[con:].decode('utf8','replace')
bad=set(re.findall(r'particle (\S+) ~',con))
shown=[x for x in ids if x in base]; print('shown',len(shown),'of',len(ids))
kinds=collections.Counter(re.sub(r'^'+re.escape(t),'',v[0][0]) or 'lit' for t,v in base.items()); print(dict(kinds))
sizes=[len(x) for v in base.values() for _,x in v]; print('variables bytes avg',sum(sizes)//max(1,len(sizes)),'max',max(sizes or [0]))
print('not shown',[x for x in ids if x not in base])
