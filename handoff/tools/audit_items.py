"""Compares how every modded item looks in the inventory on Java with what Bedrock is told to show.

usage: audit_items.py <run dir> <client.jar> <texture mappings json>
"""
import collections, io, json, os, re, runpy, sys, zipfile
from PIL import Image
sys.argv = sys.argv[:4]
G = runpy.run_path(sys.argv[0].replace("audit_items", "audit_blocks"), run_name="audit")
norm, raw_model, model, textures, metas, pack_files, packs = (G[k] for k in "norm raw_model model textures metas pack_files packs".split())
run = sys.argv[1]; audit = G["audit"]

# ---------------------------------------------------------------- Java
items = {}
def read(z, d=0):
    if "fabric.mod.json" in z.namelist() and G["load_json"](z.read("fabric.mod.json")).get("environment") == "client": return
    for n in z.namelist():
        if n.startswith("META-INF/jars/") and n.endswith(".jar") and d < 4: read(zipfile.ZipFile(io.BytesIO(z.read(n))), d+1); continue
        m = re.match(r"assets/([^/]+)/items/(.+)\.json$", n)
        if m:
            try: items.setdefault(f"{m[1]}:{m[2]}", G["load_json"](z.read(n)))
            except Exception: pass
for f in sorted(os.listdir(f"{run}/mods")):
    if f.endswith(".jar"): read(zipfile.ZipFile(f"{run}/mods/{f}"))
read(zipfile.ZipFile(sys.argv[2]))

INVENTORY = {"display_context": "gui", "main_hand": "right", "charge_type": "none", "context_dimension": "minecraft:overworld", "context_entity_type": "minecraft:player"}
def shown(m, components):
    """[(model, tints)] in the inventory, None for what is drawn by code"""
    t = m.get("type", "?"); s = lambda x: x.removeprefix("minecraft:")
    if s(t) == "model": return [(norm(m["model"]), m.get("tints") or [])]
    if s(t) == "composite": return [x for c in m["models"] for x in shown(c, components)]
    if s(t) == "empty": return []
    if s(t) == "condition":
        on = s(m["property"]) == "has_component" and not m.get("ignore_default") and norm(m["component"]) in components
        return shown(m["on_true" if on else "on_false"], components)
    if s(t) == "select":
        want = INVENTORY.get(s(m["property"]))
        for c in m["cases"]:
            w = c["when"] if isinstance(c["when"], list) else [c["when"]]
            if want is not None and want in w: return shown(c["model"], components)
        return shown(m.get("fallback") or m["cases"][0]["model"], components)
    if s(t) == "range_dispatch":
        v = m.get("scale", 1) if s(m["property"]) == "count" and m.get("normalize") is False else 0
        best = [e for e in m["entries"] if e["threshold"] <= v]
        return shown(max(best, key=lambda e: e["threshold"])["model"] if best else m.get("fallback") or {"type": "empty"}, components)
    return [None]
def chain(k):
    out = []
    while k and k not in out:
        out.append(k); m = raw_model(k); k = norm(m["parent"]) if m and m.get("parent") else None
    return out
def rgb(v):
    if isinstance(v, list): return tuple(round(c*255) for c in v[:3])
    v &= 0xFFFFFF; return (v >> 16, v >> 8 & 255, v & 255)
colormap = Image.open(io.BytesIO(textures["minecraft:colormap/grass"][0].read(textures["minecraft:colormap/grass"][1]))).convert("RGB")
def tint(t):
    k = t["type"].removeprefix("minecraft:")
    if k == "constant": return rgb(t["value"])
    if k == "grass":
        a = min(1, max(0, t["temperature"])); b = min(1, max(0, t["downfall"])) * a
        return colormap.getpixel((int((1-a)*255), int((1-b)*255)))
    return rgb(t["default"]) if "default" in t else (255, 255, 255)
BIOME = {-12012264: "default_foliage", -8345771: "birch_foliage", -10380959: "evergreen_foliage"}
def block_tint(t):
    if t["type"].endswith("grass"): return "grass"
    if t.get("value") in BIOME: return BIOME[t["value"]]
    r, g, b = tint(t); return None if (r, g, b) == (255, 255, 255) else f"{r << 16 | g << 8 | b:x}"
def image(z, n):
    im = Image.open(io.BytesIO(z.read(n)))
    if im.mode in ("I;16", "I"): im = im.point(lambda v: v / 256).convert("L")
    return im.convert("RGBA")
def frame(key):
    if key not in textures: return None
    im = image(*textures[key])
    if key in metas:
        a = G["load_json"](metas[key][0].read(metas[key][1])).get("animation")
        if a is not None:
            w, h = a.get("width"), a.get("height"); s = min(im.size)
            w, h = (s, s) if not w and not h else (w or im.width, h or im.height)
            i = next((f if isinstance(f, int) else f["index"] for f in a.get("frames") or []), 0); c = im.width // w
            im = im.crop((i % c * w, i // c * h, i % c * w + w, i // c * h + h))
    return im
def expected_icon(models):
    layers = []
    for k, tints in models:
        _, tex, _ = model(k); i = 0
        while f"layer{i}" in tex:
            t = G["resolve"](tex, f"layer{i}")
            if t is None: break
            layers.append((t, tint(tints[i]) if i < len(tints) else (255, 255, 255))); i += 1
    images = [(frame(t), c) for t, c in layers]; images = [x for x in images if x[0]]
    if not images: return None
    size = tuple(max(im.size[i] for im, _ in images) for i in (0, 1)); out = Image.new("RGBA", size)
    for im, c in images:
        im = im.resize(size, Image.NEAREST)
        r = [ch.point(lambda v, m=m: v * m // 255) for ch, m in zip(im.split()[:3], c)]
        out = Image.alpha_composite(out, Image.merge("RGBA", (*r, im.split()[3])))
    return out

# ---------------------------------------------------------------- Bedrock
item_textures = {}
for z in packs.values():
    if "textures/item_texture.json" in z.namelist(): item_textures.update(json.loads(z.read("textures/item_texture.json"))["texture_data"])
BLOCK = {"gui": ([30,225,0],[0,0,0],[.625]*3), "ground": ([0,0,0],[0,3,0],[.25]*3), "fixed": ([0,0,0],[0,0,0],[.5]*3), "head": ([0,0,0],[0,0,0],[1]*3),
         "thirdperson_righthand": ([75,45,0],[0,2.5,0],[.375]*3), "firstperson_righthand": ([0,45,0],[0,0,0],[.4]*3), "firstperson_lefthand": ([0,225,0],[0,0,0],[.4]*3)}
def display(k):
    out = {}
    for m in map(raw_model, chain(k)):
        own = dict((m or {}).get("display") or {})
        # Java falls back to the right hand of the same file
        for person in ("firstperson", "thirdperson"):
            if person + "_righthand" in own: own.setdefault(person + "_lefthand", own[person + "_righthand"])
        for c, d in own.items():
            out.setdefault(c, (d.get("rotation", [0,0,0]), d.get("translation", [0,0,0]), d.get("scale", [1,1,1])))
    return out
def same_image(a, b):
    if a.size != b.size: return False
    return all((x[3] == 0 and y[3] == 0) or all(abs(p-q) <= 2 for p, q in zip(x, y)) for x, y in zip(a.getdata(), b.getdata()))

def check(name, item):
    b = item.get("bedrock")
    if b is None: return ["not registered"]
    comps = b.get("components", b); props = comps.get("item_properties", {})
    icon = props.get("minecraft:icon"); icon = (icon or {}).get("textures", {}).get("default") if icon else None
    placer = comps.get("minecraft:block_placer"); uses_block = bool(placer and placer.get("canUseBlockAsIcon"))
    definition = items.get(item["model"] or "")
    if definition is None: return ["no item definition on Java"]
    models = shown(definition["model"], item["components"])
    drawn_by_code = None in models; models = [m for m in models if m and model(m[0])]
    solid = [m for m in models if model(m[0])[0]]
    problems = []
    if not models: return ["drawn by code on Java" if drawn_by_code else "model missing on Java"]
    held = any("minecraft:item/handheld" in chain(m[0]) for m in models)
    if not solid:
        if held != bool(props.get("hand_equipped")): problems.append("handheld differs")
        want = expected_icon(models)
        if want is None: return ["texture missing on Java" if len(model(models[0][0])[1]) else "nothing to show on Java"]
        if uses_block: problems.append("shows the block instead of an icon")
        entry = item_textures.get(icon)
        if entry is None: return problems + ["no icon"]
        t = entry["textures"]; path = (t if isinstance(t, str) else t["path"] if isinstance(t, dict) else t[0]) + ".png"
        if path not in pack_files: return problems + ["icon file missing"]
        if not same_image(want, image(pack_files[path], path)): problems.append("icon differs")
        return problems
    if not uses_block: return problems + ["shows an icon instead of the block"]
    block = placer["block"]; block = block if isinstance(block, str) else block.get("name")
    data = audit["blocks"].get(block)
    if data is None: return problems + ["unknown block"]
    state = tuple(sorted((k, v[0]) for k, v in data["properties"].items()))
    c, hidden = G["bedrock_components"](block, state); r = c.get("rotation") or [0, 0, 0]
    actual = G["bedrock_quads"](c["geometry"]["id"], 0, 0, hidden) if r == [0, 0, 0] else G["bedrock_quads"](c["geometry"]["id"], r[0], r[1], hidden)
    if actual is None: return problems + ["geometry missing"]
    want = [(*q[:2], block_tint(tints[q[2]-1]) if q[2] and q[2] <= len(tints) else None, *q[3:]) for k, tints in solid for q in G["java_quads"](k, 0, 0, False)]
    problems += list(G["compare_quads"](want, actual, c.get("materials") or {}))
    geo = G["geometries"].get(c["geometry"]["id"]) or {}; got = geo.get("item_display_transforms")
    if got is None and c["geometry"]["id"] != "minecraft:geometry.full_block" and "hydraulic.cube" not in c["geometry"]["id"]: problems.append("no display transforms")
    have = {k: (v["rotation"], v["translation"], v["scale"]) for k, v in got.items()} if got else BLOCK
    for context, w in ({**{k: ([0,0,0],[0,0,0],[1,1,1]) for k in BLOCK}, **display(solid[0][0])}).items():
        if context in have and any(abs(x-y) > 1e-3 for p, q in zip(w, have[context]) for x, y in zip(p, q)): problems.append(f"{context} transform differs")
    return problems

if __name__ == "__main__":
    reasons = collections.defaultdict(list); ok = 0
    for name, item in audit["items"].items():
        try: problems = check(name, item)
        except Exception as e: problems = [f"audit error {type(e).__name__} {e}"]
        ok += not problems
        for p in set(problems): reasons[p].append(name)
    n = len(audit["items"]); print(f"items identical: {ok} / {n} = {100*ok/max(1,n):.2f}%")
    for p, l in sorted(reasons.items(), key=lambda x: -len(x[1])): print(f"  {p}: {len(l)}, e.g. {l[::max(1,len(l)//5)][:6]}")
    json.dump(reasons, open(f"{run}/audit-items-report.json", "w"), indent=1)
