"""Counts Java model features across every mod in the cache."""
import json, sys, zipfile, io, os, collections, re
C = collections.Counter(); ex = collections.defaultdict(set)
def note(k, w, n=1):
    C[k] += n
    if len(ex[k]) < 4: ex[k].add(w)
def jars(path_or_bytes, name, depth=0):
    try: z = zipfile.ZipFile(path_or_bytes)
    except Exception: return
    yield name, z
    for n in z.namelist():
        if n.startswith("META-INF/") and n.endswith(".jar") and depth < 2:
            yield from jars(io.BytesIO(z.read(n)), name + "!" + os.path.basename(n), depth + 1)
def load(z, n):
    try: return json.loads(z.read(n).decode("utf-8-sig"), strict=False)
    except Exception: note("unparseable json", n); return None
def variants(v): return v if isinstance(v, list) else [v]
cache = sys.argv[1]
for f in sorted(os.listdir(cache)):
    for name, z in jars(f"{cache}/{f}", f[:8]):
        paths = collections.defaultdict(int)
        for n in z.namelist():
            m = re.match(r"assets/([^/]+)/(blockstates|models/block|models|items|equipment)/(.+)\.json$", n)
            if not m: continue
            ns, kind, p = m.groups()
            if ns == "minecraft": pass
            j = load(z, n)
            if not isinstance(j, dict): continue
            if kind == "blockstates":
                note("blockstates", n)
                if "multipart" in j:
                    note("multipart blockstates", n)
                    sel = j["multipart"]
                    if len(sel) == 1: note("multipart with one selector", n)
                    s = json.dumps([x.get("when") for x in sel])
                    if "|" in s: note("multipart with | value", n)
                    if '"!' in s: note("multipart with ! value", n)
                    if "AND" in s or "OR" in s: note("multipart with AND/OR", n)
                vs = [v for x in j.get("variants", {}).values() for v in variants(x)] if isinstance(j.get("variants"), dict) else []
                vs += [v for x in j.get("multipart", []) for v in variants(x.get("apply", {}))]
                for key, x in (j.get("variants") or {}).items() if isinstance(j.get("variants"), dict) else []:
                    if len(variants(x)) > 1: note("states with weighted variants", n)
                if any(v.get("z") for v in vs if isinstance(v, dict)): note("blockstates using z rotation", n)
                if any(v.get("uvlock") for v in vs if isinstance(v, dict)): note("blockstates using uvlock", n)
                for v in vs:
                    mk = v.get("model") if isinstance(v, dict) else None
                    if not isinstance(mk, str): note("variant with inline/custom model", n); continue
                    if ":" not in mk or mk.startswith("minecraft:"): note("variants using vanilla model directly", n + " " + mk)
                    elif mk.split(":")[0] != ns: note("variants using another namespace's model", n + " " + mk)
            elif kind.startswith("models"):
                blk = kind == "models/block"
                K = "block" if blk else "item/other"
                note(K + " models", n)
                paths[(ns, p.rsplit("/", 1)[-1])] += blk
                if "loader" in j: note(f"loader {j['loader'] if isinstance(j['loader'], str) else j['loader'].get('id')}", n)
                if "neoforge:data" in j or "neoforge_data" in j: note("neoforge face data", n)
                for t in (j.get("textures") or {}).values() if isinstance(j.get("textures"), dict) else []:
                    if isinstance(t, dict): t = t.get("sprite", "")
                    if blk and isinstance(t, str) and not t.startswith("#"):
                        b = t.split(":")[-1]
                        if not b.startswith("block/"): note("block textures outside block/", n + " " + t)
                els = j.get("elements")
                if not isinstance(els, list): continue
                note(K + " models with elements", n)
                if len(els) > 60: note(K + " models with >60 elements", n)
                flags = set()
                for e in els:
                    r = e.get("rotation")
                    if isinstance(r, dict):
                        if r.get("rescale"): flags.add("rescale")
                        ang = [r.get(a, 0) for a in "xyz"]
                        if sum(1 for a in ang if a) > 1: flags.add("multi-axis rotation")
                    fr, to = e.get("from", [0,0,0]), e.get("to", [0,0,0])
                    if min(fr + to) < -7 or max(fr + to) > 23: flags.add("bounds beyond 30px")
                    if any(a > b for a, b in zip(fr, to)): flags.add("inverted element")
                    for d, x in (e.get("faces") or {}).items():
                        cf = x.get("cullface")
                        if cf is not None and cf not in ("up","down","north","south","east","west"): flags.add(f"cullface {cf!r}")
                        if x.get("rotation"): flags.add("face rotation")
                        if "neoforge_data" in x: flags.add("neoforge_data")
                    if e.get("light_emission"): flags.add("light_emission")
                    if e.get("shade") is False: flags.add("shade false")
                for fl in flags: note(f"{K} models with {fl}", n)
            elif kind == "items":
                note("item definitions", n)
                def walk(m):
                    if not isinstance(m, dict): return
                    t = str(m.get("type", "")).replace("minecraft:", "")
                    note("item node " + t + (":" + str(m.get("property", "")).replace("minecraft:", "") if "property" in m else "") + (":" + str((m.get("model") or {}).get("type")) if t == "special" else ""), n)
                    for k in ("on_true", "on_false", "fallback"): walk(m.get(k))
                    for k in ("entries", "cases"):
                        for e in m.get(k, []): walk(e.get("model"))
                    for e in m.get("models", []): walk(e)
                    if m.get("tints"): note("item node with tints", n)
                walk(j.get("model"))
            elif kind == "equipment": note("equipment definitions", n)
        for k, v in paths.items():
            if v > 1: note("block model names used in several folders", name + " " + str(k), v)
for k, v in sorted(C.items(), key=lambda kv: -kv[1]): print(f"{v:7} {k:55} {sorted(ex[k])[:2] if v < 3000 else ''}"[:330])
