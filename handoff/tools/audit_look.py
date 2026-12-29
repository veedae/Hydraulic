import json,sys,collections
R=sys.argv[1]
rep=json.load(open(R+"/audit-report.json"))
for p,b in rep["blocks"].items():
    print("==",p,len(b)); print("  ",b[::max(1,len(b)//14)][:16]); print("  ",rep["examples"][p][:3])
a=json.load(open(R+"/audit.json"))
top=sorted(a["blocks"].items(),key=lambda kv:-len(kv[1]["permutations"]))
print("perm histogram",sorted(collections.Counter(len(b["permutations"]) for b in a["blocks"].values()).items(),key=lambda x:-x[0]*x[1])[:12])
for n,b in top[:6]: print(n,len(b["permutations"]),{k:len(v) for k,v in b["properties"].items()},collections.Counter(tuple(sorted(c)) for _,c in b["permutations"]))
comp=collections.Counter()
for b in a["blocks"].values():
    for _,c in b["permutations"]:
        for k in c: comp[k]+=1
print(comp)
print("longest condition",max(len(c) for b in a["blocks"].values() for c,_ in b["permutations"]))
