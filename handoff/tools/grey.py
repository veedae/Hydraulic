import os,sys,zipfile,io,struct,collections
R=sys.argv[1]; c=collections.Counter()
for f in os.listdir(R+"/mods"):
    if not f.endswith(".jar"): continue
    z=zipfile.ZipFile(R+"/mods/"+f)
    for n in z.namelist():
        if n.startswith("assets/") and "/textures/" in n and n.endswith(".png"):
            b=z.open(n).read(30)
            if b[:4]==b"\x89PNG": c[(b[25],b[24])]+=1
print("(colour type, bit depth)",c.most_common())
