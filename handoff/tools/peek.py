import sys,zipfile,json,io
from PIL import Image
R=sys.argv[1]; st=R+"/config/hydraulic/storage"
def pk(m): return zipfile.ZipFile(f"{st}/{m}/{m}.mcpack")
import os
def jar(sub):
    f=[x for x in os.listdir(R+"/mods") if sub in x.lower()][0]; return zipfile.ZipFile(R+"/mods/"+f)
z=pk("blockus")
t=json.loads(z.read("textures/terrain_texture.json"))["texture_data"]
for n in ["blockus:gray_beveled_glass","blockus:rainbow_petals"]:
    print(n,t[n]); e=t[n]["textures"]; p=e if isinstance(e,str) else e["path"]
    b=Image.open(io.BytesIO(z.read(p+".png"))); j=Image.open(io.BytesIO(jar("blockus").read("assets/blockus/textures/block/"+n.split(":")[1]+".png")))
    print(b.mode,b.size,j.mode,j.size,j.info.keys())
    B,J=b.convert("RGBA"),j.convert("RGBA"); d=[(a,c) for a,c in zip(B.getdata(),J.getdata()) if a!=c]; print(len(d),d[:4])
e=jar("extshape"); 
print(json.dumps(json.loads(e.read("assets/extshape/models/block/vertical_stairs.json")))[:2500])
g=json.loads(pk("extshape").read("models/blocks/extshape.block.vertical_stairs.json")); print(json.dumps(g["minecraft:geometry"][0]["bones"])[:3000])
