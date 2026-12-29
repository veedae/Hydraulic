"""item_types.py <jar dir>: modded item model types, properties and tints, with an example of each"""
import sys,os,re,zipfile,io,json,collections
C=collections.Counter(); ex={}; special=collections.Counter(); spitem=collections.defaultdict(set); n=0
def mc(t): return ":" not in t or t.startswith("minecraft:")
def note(kind,t,node,item):
    C[kind,t]+=1; ex.setdefault((kind,t),(item,json.dumps(node)[:330]))
def walk(m,item):
    if not isinstance(m,dict): return
    t=m.get("type","?"); 
    if not mc(t): note("type",t,m,item)
    p=m.get("property")
    if isinstance(p,str) and not mc(p): note("property",t+" "+p,m,item)
    for ti in m.get("tints",[]) or []:
        if not mc(ti.get("type","")): note("tint",ti.get("type"),ti,item)
    if t.endswith("special"):
        k=m.get("model",{}).get("type"); special[k]+=1; spitem[k].add(item)
    for k in ("on_true","on_false","fallback","model"): walk(m.get(k),item)
    for c in m.get("models",[]) or []: walk(c,item)
    for c in (m.get("cases") or [])+(m.get("entries") or []): walk(c.get("model"),item)
def jar(z):
    global n
    for e in z.namelist():
        if e.endswith(".jar") and e.startswith("META-INF/"): jar(zipfile.ZipFile(io.BytesIO(z.read(e))))
        m=re.fullmatch(r"assets/([^/]+)/items/(.+)\.json",e)
        if m and m[1]!="minecraft":
            try: d=json.loads(z.read(e).decode("utf-8-sig"),strict=False)
            except Exception as x: C["bad",str(x)[:40]]+=1; continue
            n+=1; walk(d.get("model"),m[1]+":"+m[2])
for f in sorted(os.listdir(sys.argv[1])):
    if zipfile.is_zipfile(sys.argv[1]+"/"+f): jar(zipfile.ZipFile(sys.argv[1]+"/"+f))
print(n,"items")
for k,c in C.most_common(60): print(c,k,ex.get(k))
print("special",[(k,c,sorted(spitem[k])[:3]) for k,c in special.most_common(30)])
