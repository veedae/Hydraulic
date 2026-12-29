import json, sys, os, zipfile, re, collections
m = json.load(open(sys.argv[1]))
flat = {}
def walk(p, v):
    if isinstance(v, dict):
        for k, x in v.items(): walk(p + "/" + k if p else k, x)
    else: flat[p] = v
walk("", m)
print(len(flat), list(flat.items())[:5], [ (k,v) for k,v in flat.items() if k.startswith("block/oak")][:6])
c = collections.Counter(); ex = {}; outs = collections.Counter()
for f in os.listdir(sys.argv[2]):
    try: z = zipfile.ZipFile(f"{sys.argv[2]}/{f}")
    except Exception: continue
    for n in z.namelist():
        g = re.match(r"assets/([^/]+)/textures/((block|item)/.+)\.png$", n)
        if g and g[1] != "minecraft":
            c["all " + g[3]] += 1
            v = flat.get(g[2])
            if v is not None and v != g[2] and v != g[2].split("/")[-1]: c["renamed " + g[3]] += 1; ex.setdefault(g[3], []).append((n, v))
print(c); print({k: v[:12] for k, v in ex.items()})
