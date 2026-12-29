"""audit_entities.py <run>: which modded entity types have a client entity with geometry, texture and animation."""
import sys, json, zipfile, glob, collections, re
run = sys.argv[1]; audit = json.load(open(f"{run}/audit.json"))
ents, geos, files, anims = {}, {"geometry.item_sprite"}, set(), set()
for p in glob.glob(f"{run}/config/hydraulic/packs/*.mcpack") + glob.glob(f"{run}/**/hydraulic/**/*.mcpack", recursive=True):
    z = zipfile.ZipFile(p)
    for n in z.namelist():
        files.add(n)
        if not n.endswith(".json"): continue
        if n.startswith("entity/"):
            d = json.loads(z.read(n))["minecraft:client_entity"]["description"]; ents[d["identifier"]] = d
        elif n.startswith("models/"):
            for g in json.loads(z.read(n)).get("minecraft:geometry", []): geos.add(g["description"]["identifier"])
        elif n.startswith("animations/"): anims |= set(json.loads(z.read(n)).get("animations", {}))
found = {}; out = collections.defaultdict(list)
for id, e in audit["entities"].items():
    d = ents.get(id); why = []
    if not e["bedrock"]: why.append("not registered")
    if d is None: why.append("no client entity")
    else:
        if not all(g in geos for g in d["geometry"].values()): why.append("geometry missing")
        if "empty" in str(d["geometry"]) or "item_sprite" in str(d["geometry"]):
            why.append("invisible" if "empty" in str(d["geometry"]) else "sprite")
        t = d.get("textures", {}).values()
        if not all(f"{x}.png" in files for x in t): why.append("texture missing")
        if not d.get("animations"): why.append("not animated")
    out[", ".join(why) or "converted"].append(id + ("" if e["category"] == "misc" else "*"))
print(run.split("/")[-1], len(audit["entities"]), "entity types (* = mob)")
for k, v in sorted(out.items(), key=lambda x: -len(x[1])): print(f"  {k}: {len(v)}", v[:60])
