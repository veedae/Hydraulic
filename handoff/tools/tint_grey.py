import sys,runpy,collections,io
from PIL import Image
R=sys.argv[1:]; sys.argv=["/tmp/hydraulic-work/tools/audit_items.py"]+R
G=runpy.run_path(sys.argv[0],run_name="x"); g=G["G"]
def sat(t):
    im=G["image"](*g["textures"][t]); px=[p for p in im.getdata() if p[3]>0]
    return round(sum(max(p[:3])-min(p[:3]) for p in px)/max(1,len(px)),1), max((max(p[:3])-min(p[:3]) for p in px),default=0)
def tinted(b,props):
    out=set()
    for part in g["variants_for"](b,props) or []:
        for q in g["java_quads"](g["norm"](part[0].get("model","m:m")),0,0,False) or []:
            if q[2] and q[1] in g["textures"]: out.add(q[1])
    return out
print("vanilla"); 
for b in "grass_block oak_leaves spruce_leaves birch_leaves vine leaf_litter pink_petals wildflowers short_grass sugar_cane lily_pad potted_fern bush melon_stem water_cauldron cherry_leaves azalea_leaves".split():
    bs=g["blockstate"]("minecraft:"+b) or {}; ms=[]
    for v in list((bs.get("variants") or {}).values())+[p["apply"] for p in bs.get("multipart") or []]: ms+= v if isinstance(v,list) else [v]
    t={q[1] for m in ms for q in g["java_quads"](g["norm"](m["model"]),0,0,False) or [] if q[2]}
    print("  ",b,{x.split("/")[-1]:sat(x) for x in t if x in g["textures"]})
seen={}
for s,i in g["audit"]["states"].items():
    if not i.get("default"): continue
    b,p=g["split_state"](s); t=tinted(b,p)
    if not t: continue
    d=G["items"].get(b); ms=[m for m in G["shown"](d["model"],[]) if m and g["model"](m[0])] if d else []
    solid=any(any(x[2] for x in g["java_quads"](m[0],0,0,False) or []) for m in ms); tints=[str(x.get("value",x["type"])) for m in ms for x in m[1]]
    print("  ","3d" if solid else "flat" if d else "none",tints,b,{x.split(":")[-1]:sat(x) for x in t})
