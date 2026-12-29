"""How Java draws each item in the inventory, and how that relates to the item's block."""
import sys,json,collections,re,runpy
sys.argv=sys.argv[:4]+["\0none"]
g=runpy.run_path(sys.argv[0].replace("item_stats","audit_blocks"),run_name="audit")
import os,zipfile,io
R=sys.argv[1]; items={}
def read(z,d=0):
    for n in z.namelist():
        if n.startswith("META-INF/jars/") and n.endswith(".jar") and d<4: read(zipfile.ZipFile(io.BytesIO(z.read(n))),d+1); continue
        m=re.match(r"assets/([^/]+)/items/(.+)\.json$",n)
        if m:
            try: items.setdefault(f"{m[1]}:{m[2]}",json.loads(z.read(n).decode("utf-8-sig"),strict=False))
            except Exception as e: print("bad",n,e)
for f in sorted(os.listdir(R+"/mods")):
    if f.endswith(".jar"): read(zipfile.ZipFile(f"{R}/mods/{f}"))
defaults={}
for s,i in g["audit"]["states"].items():
    if i.get("default"): b,p=g["split_state"](s); defaults[b]=(p,i)
def root(k):
    chain=[]
    while k:
        chain.append(k); m=g["raw_model"](k)
        if m is None: break
        k=g["norm"](m["parent"]) if m.get("parent") else None
        if k in chain: break
    return chain
c=collections.Counter(); ex=collections.defaultdict(list)
def add(k,i): c[k]+=1; ex[k].append(i)
for i,d in items.items():
    m=d.get("model",{}); t=m.get("type","?").replace("minecraft:","")
    if t!="model": add(("definition",t,m.get("property","")),i)
    while t in("select","condition","range_dispatch","composite"):
        m=m.get("fallback") or m.get("on_false") or (m.get("models") or [None])[0] or (m.get("cases") or m.get("entries") or [{}])[0].get("model") or {}
        t=m.get("type","?").replace("minecraft:","")
    if t!="model": add(("leaf",t),i); continue
    k=g["norm"](m["model"]); ch=root(k); mod=g["model"](k)
    if mod is None: add("model missing",i); continue
    flat=any(x in("minecraft:item/generated","minecraft:builtin/generated") for x in ch)
    std=k==i.replace(":",":item/")
    if not std: c["not at item/<path>"]+=1
    if m.get("tints"): add(("tints",)+tuple(x["type"] for x in m["tints"]),i)
    if i in defaults:
        if flat: add(("block item flat",),i); continue
        parts=g["variants_for"](i,defaults[i][0]) or []
        same=len(parts)==1 and any(g["norm"](v["model"]) in ch for v in parts[0])
        if same: add("block item same model",i); continue
        ref=None
        if parts:
            q=lambda ks:sorted((a[0],a[1]) for k2,x,y,u in ks for a in g["java_quads"](k2,x,y,u) or [])
            eq=q([(k,0,0,False)])==q([(g["norm"](p[0]["model"]),p[0].get("x",0)%360,p[0].get("y",0)%360,p[0].get("uvlock",False)) for p in parts])
            if eq: add("block item same quads",i); continue
        add("block item other model",i)
    else: add("flat" if flat else "3d" if mod[0] else "no elements",i)
for k,n in c.most_common(): print(n,k,ex[k][::max(1,len(ex[k])//5)][:5] if k in ex else "")
o=collections.Counter(re.sub(r"^.*?(_?[a-z]+)$",r"\1",x) for x in ex["block item other model"]); print(o.most_common(25))
