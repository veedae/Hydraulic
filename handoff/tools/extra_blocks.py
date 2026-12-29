"""extra_blocks.py <run>: why each item needed its own block"""
import sys,json,collections
a=json.load(open(sys.argv[1]+"/audit.json")); B=a["blocks"]; c=collections.Counter(); ex=collections.defaultdict(list)
import runpy
for name,i in a["items"].items():
    b=(i.get("bedrock") or {}).get("components",{}).get("minecraft:block_placer")
    if not b or not i.get("block"): continue
    id=b["block"] if isinstance(b["block"],str) else b["block"]["name"]
    if id==i["block"]: c["same"]+=1; continue
    x=B[id]["components"]; y=dict(B[i["block"]]["components"])
    # the default state is the first value of everything, so take the first permutation that holds
    why=[]
    if x["geometry"].get("id")!=y["geometry"].get("id"): why.append("geometry"+(" uvlock/rotated" if "uvlock" in y["geometry"]["id"] else " multipart" if "multipart" in y["geometry"]["id"] else " own" if "inventory" in x["geometry"]["id"] and "_inventory" not in x["geometry"]["id"] else ""))
    if x["geometry"].get("culling")!=y["geometry"].get("culling"): why.append("culling")
    if (y.get("rotation") or [0,0,0])!=[0,0,0]: why.append("rotation")
    mx,my=x["materials"],y["materials"]
    if mx!=my:
        d=set()
        for k in set(mx)|set(my):
            if k not in mx or k not in my: d.add("slots"); continue
            for n,p,q in zip(("texture","method","tint","dim","ao","variation"),mx[k],my[k]):
                if p!=q: d.add(n)
        why.append("materials:"+",".join(sorted(d)))
    k=" | ".join(why) or "nothing?"; c[k]+=1; ex[k].append(name)
for k,n in c.most_common(): print(n,k,ex[k][::max(1,len(ex[k])//5)][:6])
