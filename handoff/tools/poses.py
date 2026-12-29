"""poses.py <run>...: the renderer_pose bones and channels of each converted entity"""
import sys, json, zipfile, glob, collections
for run in sys.argv[1:]:
    print("==", run.split("/")[-1]); out = collections.defaultdict(list); n = 0
    for p in glob.glob(f"{run}/config/hydraulic/**/*.mcpack", recursive=True):
        z = zipfile.ZipFile(p); geo = {}; anim = {}; ents = []
        for f in z.namelist():
            if not f.endswith(".json"): continue
            if f.startswith("models/entity"):
                for g in json.loads(z.read(f)).get("minecraft:geometry", []): geo[g["description"]["identifier"]] = g
            elif f.startswith("animations/"): anim |= json.loads(z.read(f)).get("animations", {})
            elif f.startswith("entity/"): ents.append(json.loads(z.read(f))["minecraft:client_entity"]["description"])
        for d in ents:
            n += 1; s = []
            for g in d["geometry"].values():
                for b in geo.get(g, {}).get("bones", []):
                    if b["name"].startswith("renderer_pose"): s.append((b["name"][13:], "piv", [round(x, 2) for x in b.get("pivot", [])], "rot", [round(x, 2) for x in b.get("rotation", [])]))
            for a in d.get("animations", {}).values():
                for b, c in anim.get(a, {}).get("bones", {}).items():
                    if b.startswith("renderer_pose"): s.append((b[13:], json.dumps(c)[:260]))
            if s: out[str(s)].append(d["identifier"])
    print(n, "entities,", sum(map(len, out.values())), "posed")
    for k, v in out.items(): print(" ", v[:6], len(v)); [print("     ", x) for x in eval(k)]
