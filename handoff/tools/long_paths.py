import sys,os,zipfile,collections
s=sys.argv[1]+"/config/hydraulic/storage"; c=collections.Counter(); ex={}
for m in os.listdir(s):
    p=f"{s}/{m}/{m}.mcpack"
    if not os.path.exists(p): continue
    for n in zipfile.ZipFile(p).namelist():
        if len(n)>=80: k=(m,"/".join(n.split("/")[:2])); c[k]+=1; ex[k]=n
for k,v in c.most_common(25): print(v,k,ex[k])
