"""Compares every block state's Java quads with what the converted packs draw on Bedrock.

usage: audit_blocks.py <run dir> <client.jar> <texture mappings json> [mod filter]
"""
import collections, functools, hashlib, io, json, math, os, re, sys, zipfile
from PIL import Image

run, client, mappings_path = sys.argv[1:4]
only = sys.argv[4] if len(sys.argv) > 4 else None

# ---------------------------------------------------------------- Java assets
models, blockstates, textures, metas = {}, {}, {}, {}
bad_json = collections.Counter()
def load_json(data):
    return json.loads(data.decode("utf-8-sig", "replace"), strict=False)
def read_jar(z, depth=0):
    # Mods that are only for clients aren't on the server, so Bedrock players don't get their changes
    if "fabric.mod.json" in z.namelist() and load_json(z.read("fabric.mod.json")).get("environment") == "client": return
    for n in z.namelist():
        if n.startswith("META-INF/jars/") and n.endswith(".jar") and depth < 4:
            read_jar(zipfile.ZipFile(io.BytesIO(z.read(n))), depth + 1); continue
        m = re.match(r"assets/([^/]+)/(models|blockstates|textures)/(.+)$", n)
        if not m: continue
        ns, kind, path = m.groups()
        try:
            if kind == "models" and path.endswith(".json"): models.setdefault(f"{ns}:{path[:-5]}", (z, n))
            elif kind == "blockstates" and path.endswith(".json"): blockstates.setdefault(f"{ns}:{path[:-5]}", (z, n))
            elif kind == "textures" and path.endswith(".png"): textures.setdefault(f"{ns}:{path[:-4]}", (z, n))
            elif kind == "textures" and path.endswith(".png.mcmeta"): metas.setdefault(f"{ns}:{path[:-11]}", (z, n))
        except Exception as e: bad_json[str(e)[:60]] += 1
for f in sorted(os.listdir(f"{run}/mods")):
    if f.endswith(".jar"): read_jar(zipfile.ZipFile(f"{run}/mods/{f}"))
vanilla = zipfile.ZipFile(client); read_jar(vanilla)

@functools.lru_cache(None)
def raw_model(key):
    if key.startswith("minecraft:builtin/") or key not in models: return None
    z, n = models[key]
    try: return load_json(z.read(n))
    except Exception: return None
def norm(key): return key if ":" in key else "minecraft:" + key
@functools.lru_cache(None)
def model(key):
    """(elements, textures, ao) with parents merged, or None if missing"""
    chain, k = [], key
    while k:
        m = raw_model(k)
        if m is None:
            if not chain: return None
            break
        if m in chain: break
        chain.append(m); k = norm(m["parent"]) if m.get("parent") else None
    tex, elements, ao = {}, None, True
    for m in chain:
        for s, t in (m.get("textures") or {}).items(): tex.setdefault(s, t)
        if elements is None and m.get("elements") : elements = m["elements"]
        if str(m.get("ambientocclusion")).lower() == "false": ao = False
    return elements or [], tex, ao
def resolve(tex, slot):
    seen = set(); slot = slot.lstrip("#")
    while True:
        if slot in seen or slot not in tex: return None
        seen.add(slot); v = tex[slot]
        if isinstance(v, dict): v = v.get("sprite", "")
        if not v.startswith("#"): return norm(v)
        slot = v[1:]

# ---------------------------------------------------------------- geometry
def mat_mul(a, b): return [[sum(a[i][k]*b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
def rot(axis, deg):
    c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
    if deg % 90 == 0: c, s = round(c), round(s)
    return {"x": [[1,0,0],[0,c,-s],[0,s,c]], "y": [[c,0,s],[0,1,0],[-s,0,c]], "z": [[c,-s,0],[s,c,0],[0,0,1]]}[axis]
def apply(m, p, o): 
    d = [p[i]-o[i] for i in range(3)]
    return tuple(sum(m[i][k]*d[k] for k in range(3)) + o[i] for i in range(3))
FACES = ("down", "up", "north", "south", "west", "east")
def corners(face, f, t):
    """texture top left, top right, bottom right, bottom left"""
    (x0,y0,z0),(x1,y1,z1) = f, t
    return {"up": [(x0,y1,z0),(x1,y1,z0),(x1,y1,z1),(x0,y1,z1)], "down": [(x0,y0,z1),(x1,y0,z1),(x1,y0,z0),(x0,y0,z0)],
            "north": [(x1,y1,z0),(x0,y1,z0),(x0,y0,z0),(x1,y0,z0)], "south": [(x0,y1,z1),(x1,y1,z1),(x1,y0,z1),(x0,y0,z1)],
            "west": [(x0,y1,z0),(x0,y1,z1),(x0,y0,z1),(x0,y0,z0)], "east": [(x1,y1,z1),(x1,y1,z0),(x1,y0,z0),(x1,y0,z1)]}[face]
def pos_to_uv(face, p):
    x, y, z = p
    return {"up": (x, z), "down": (x, 16-z), "north": (16-x, 16-y), "south": (x, 16-y), "west": (z, 16-y), "east": (16-z, 16-y)}[face]
def uv_to_pos(face, u, v):
    return {"up": (u,16,v), "down": (u,0,16-v), "north": (16-u,16-v,0), "south": (u,16-v,16), "west": (0,16-v,u), "east": (16,16-v,16-u)}[face]
NORMAL = {"up": (0,1,0), "down": (0,-1,0), "north": (0,0,-1), "south": (0,0,1), "west": (-1,0,0), "east": (1,0,0)}
BY_NORMAL = {v: k for k, v in NORMAL.items()}
def quad_uvs(u0, v0, u1, v1, r):
    c = [(u0,v0),(u1,v0),(u1,v1),(u0,v1)]; k = (r // 90) % 4
    return [c[(i - k) % 4] for i in range(4)]
Q = 100
def canonical(points, uvs):
    c = [tuple(round(a*Q)/Q + 0.0 for a in (*p, *u)) for p, u in zip(points, uvs)]
    i = min(range(4), key=lambda j: c[j]); return tuple(c[i:] + c[:i])
def degenerate(points):
    a, b, c = points[0], points[1], points[3]
    return all(abs(a[i]-b[i]) < 1e-4 for i in range(3)) or all(abs(a[i]-c[i]) < 1e-4 for i in range(3))

@functools.lru_cache(None)
def java_quads(key, x, y, uvlock, diagonal=None, z=0):
    """[(quad, texture, tinted, shade, ao)] of a model"""
    m = model(key)
    if m is None: return None
    elements, tex, ao = m; out = []
    turn = mat_mul(rot("z", -z), mat_mul(rot("y", -y), rot("x", -x)))
    for e in elements:
        f, t = e["from"], e["to"]; r = e.get("rotation"); rm = None
        if r:
            if "axis" in r: angles = {r["axis"]: r.get("angle", 0)}
            else: angles = {a: r.get(a, 0) for a in "xyz"}
            rm = mat_mul(mat_mul(rot("z", angles.get("z", 0)), rot("y", angles.get("y", 0))), rot("x", angles.get("x", 0)))
            if r.get("rescale"):
                sc = [1 / max(abs(rm[i][j]) for i in range(3)) for j in range(3)]
                rm = [[rm[i][j]*sc[j] for j in range(3)] for i in range(3)]
            origin = r.get("origin", [8, 8, 8])
        for face, d in (e.get("faces") or {}).items():
            if face not in FACES: continue
            uv = d.get("uv") or {"down": [f[0],16-t[2],t[0],16-f[2]], "up": [f[0],f[2],t[0],t[2]], "north": [16-t[0],16-t[1],16-f[0],16-f[1]],
                                 "south": [f[0],16-t[1],t[0],16-f[1]], "west": [f[2],16-t[1],t[2],16-f[1]], "east": [16-t[2],16-t[1],16-f[2],16-f[1]]}[face]
            uvs = quad_uvs(*uv, d.get("rotation", 0))
            pts = corners(face, f, t)
            if uvlock and (x or y or z):
                target = BY_NORMAL[tuple(round(a) for a in apply(turn, NORMAL[face], (0,0,0)))]
                uvs = [pos_to_uv(target, apply(turn, uv_to_pos(face, *p), (8,8,8))) for p in uvs]
            if rm: pts = [apply(rm, p, origin) for p in pts]
            pts = [apply(turn, p, (8,8,8)) for p in pts]
            if diagonal: # RotatedVariant.rotateQuad: stretch each vertex on the axis, then turn it
                k = math.sqrt(2); sx, sz = (k, 1) if diagonal == "x" else (1, k)
                pts = [apply(rot("y", -45), ((p[0]-8)*sx+8, p[1], (p[2]-8)*sz+8), (8,8,8)) for p in pts]
            if degenerate(pts): continue
            out.append((canonical(pts, uvs), resolve(tex, d["texture"]), d.get("tintindex", -1) + 1, e.get("shade", True), ao))
    return out

# ---------------------------------------------------------------- blockstates
@functools.lru_cache(None)
def blockstate(key):
    if key not in blockstates: return None
    z, n = blockstates[key]
    try: return load_json(z.read(n))
    except Exception: return None
def match_value(expected, value):
    return value is not None and any(value != t[1:] if t.startswith("!") else value == t for t in str(expected).lower().split("|"))
def match_when(when, props):
    if not when: return True
    if "OR" in when: return any(match_when(w, props) for w in when["OR"])
    if "AND" in when: return all(match_when(w, props) for w in when["AND"])
    return all(match_value(v if not isinstance(v, bool) else str(v), props.get(k)) for k, v in when.items())
DIRS = ["south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east"] # EightWayDirection
def turn_dir(d, n): return DIRS[(DIRS.index(d) + n) % 8]
def diagonal_parts(kind, base, props):
    """What Diagonal Blocks' MultiPartAppender makes out of a blockstate file"""
    if not base.get("multipart"): return variants_of(base, props) if kind != "diagonalwalls" else None
    only = lambda d: all((props[o] == "true") == (o in (d, turn_dir(d, 4))) for o in DIRS)
    center = only("south_east") or only("south_west")
    def convert(w): # WallMultiPartTranslator
        if "OR" in w or "AND" in w:
            k = "OR" if "OR" in w else "AND"; terms = [c for c in map(convert, w[k]) if c]; return {k: terms} if terms else None
        out = {}
        for k, v in w.items():
            v = str(v).lower(); vals = [{"low": "true", "none": "false"}.get(t, t) for t in v.split("|") if t != "tall"]
            if vals: out[k] = "|".join(vals)
        return out or None
    def flat(w): return [kv for c in w.get("OR", w.get("AND", [])) for kv in flat(c)] if "OR" in w or "AND" in w else list(w.items())
    def turned(w): return {k: [turned(c) for c in v] for k, v in w.items()} if "OR" in w or "AND" in w else {(turn_dir(k, 1) if k in DIRS else k): v for k, v in w.items()}
    out = []
    axis = lambda d: "z" if d in ("north", "south") else "x"
    for p in base["multipart"]:
        apply_ = p["apply"] if isinstance(p["apply"], list) else [p["apply"]]; w = p.get("when")
        add = lambda d: out.append([{**v, "diagonal": d} for v in apply_])
        if w and kind == "diagonalwalls":
            w = convert(w)
            if not w: continue
        if not w:
            if kind != "diagonalwindows" or not center: out.append(apply_)
            else: add("x" if only("south_east") else "z")
            continue
        sides = [(k, str(v).lower()) for k, v in flat(w) if k in DIRS]
        if not sides:
            if match_when(w, props): out.append(apply_)
        elif any(v == "true" for _, v in sides):
            if match_when(w, props): out.append(apply_)
            if match_when(turned(w), props): add(axis(sides[0][0]))
        else:
            if match_when(w, props) and not center: out.append(apply_)
            if only(turn_dir(sides[0][0], -1)): add(axis(turn_dir(sides[0][0], 2)))
    return out
def is_custom(v): return ("type" in v or "fabric:type" in v)
def with_state(v): return {**v, **v["state"]} if is_custom(v) and isinstance(v.get("state"), dict) else v
def variants_for(block, props):
    parts = parts_for(block, props)
    return parts and [[with_state(v) for v in part] for part in parts]
def parts_for(block, props):
    """[[variant, ...], ...], one list for each part, or None without a blockstate"""
    b = blockstate(block)
    if b is None:
        m = re.match(r"(diagonal(?:walls|fences|windows)):([^/]+)/(.+)$", block)
        base = m and blockstate(f"{m[2]}:{m[3]}")
        return diagonal_parts(m[1], base, props) if base else None
    return variants_of(b, props)
def variants_of(b, props):
    for key, v in (b.get("variants") or {}).items():
        want = dict(p.split("=", 1) for p in key.split(",") if "=" in p)
        if all(props.get(k) == v2 for k, v2 in want.items()): return [v if isinstance(v, list) else [v]]
    return [p["apply"] if isinstance(p["apply"], list) else [p["apply"]] for p in b.get("multipart") or [] if match_when(p.get("when"), props)]

# ---------------------------------------------------------------- Bedrock packs
geometries, terrain, flipbooks, pack_files, culling = {}, {}, {}, {}, set()
packs = {}
storage = f"{run}/config/hydraulic/storage"
for mod in sorted(os.listdir(storage)):
    p = f"{storage}/{mod}/{mod}.mcpack"
    if not os.path.exists(p): continue
    z = packs[mod] = zipfile.ZipFile(p)
    for n in z.namelist():
        pack_files.setdefault(n, z)
        if n.startswith("models/blocks/"):
            for g in json.loads(z.read(n))["minecraft:geometry"]: geometries[g["description"]["identifier"]] = g
        elif n == "textures/terrain_texture.json": terrain.update(json.loads(z.read(n))["texture_data"])
        elif n == "textures/flipbook_textures.json":
            for f in json.loads(z.read(n)): flipbooks[f["atlas_tile"]] = f
        elif n.startswith("block_culling/"): culling.add(json.loads(z.read(n))["minecraft:block_culling_rules"]["description"]["identifier"])

bedrock_names = {}
def walk(p, v):
    if isinstance(v, dict):
        for k, x in v.items(): walk(p + [k], x)
    else: bedrock_names["/".join(p)] = "/".join(p[:-1]) + "/" + (v[0] if isinstance(v, list) else v)
walk([], json.load(open(mappings_path)))
ROOTS = {"block": "blocks", "item": "items", "gui": "ui"}

@functools.lru_cache(None)
def pixels(where, name):
    z = {"java": lambda: textures[name][0], "bedrock": lambda: pack_files[name]}[where]()
    data = z.read(textures[name][1] if where == "java" else name)
    try: im = Image.open(io.BytesIO(data)).convert("RGBA")
    except Exception: return "unreadable"
    return hashlib.md5(repr(im.size).encode() + im.tobytes()).hexdigest()

def tinted_pixels(name, color):
    im = Image.open(io.BytesIO(textures[name][0].read(textures[name][1]))).convert("RGBA"); r = im.split()
    c = [ch.point(lambda v, m=m: v * m // 255) for ch, m in zip(r[:3], (color >> 16, color >> 8 & 255, color & 255))]
    im = Image.merge("RGBA", (*c, r[3])); im = Image.composite(im, Image.new("RGBA", im.size), r[3].point(lambda v: 255 if v else 0))
    return hashlib.md5(repr(im.size).encode() + im.tobytes()).hexdigest()

@functools.lru_cache(None)
def texture_matches(java, atlas_id):
    """None if the atlas entry shows the Java texture, otherwise why not"""
    if java is None: return None if atlas_id not in terrain else "texture missing on Java but not on Bedrock"
    entry = terrain.get(atlas_id)
    if entry is None: return "not in atlas" if java in textures else None
    t = entry["textures"]
    paths = [v["path"] for v in t["variations"]] if isinstance(t, dict) and "variations" in t else [t if isinstance(t, str) else t["path"] if isinstance(t, dict) else t[0]]
    reason = "wrong texture"
    for path in paths:
        if path + ".png" in pack_files:
            tint = re.search(r"_tinted_([0-9a-f]+)$", path)
            if java in textures and pixels("bedrock", path + ".png") == (tinted_pixels(java, int(tint[1], 16)) if tint else pixels("java", java)): return None
        else:
            ns, p = java.split(":", 1); p = bedrock_names.get(p, p); root, _, rest = p.partition("/")
            if ns == "minecraft" and path == f"textures/{ROOTS.get(root, root)}/{rest}": return None
            reason = "texture file missing"
    return reason

TOKEN = re.compile(r"\s*(query\.block_property\('([^']+)'\)\s*[=!]=\s*('([^']*)'|[-\d.]+|true|false)|&&|\|\||!|\(|\))")
@functools.lru_cache(None)
def parse(cond):
    toks, i = [], 0
    while i < len(cond):
        m = TOKEN.match(cond, i)
        if not m: raise ValueError(cond[i:])
        if m[2]: v = m[4] if m[4] is not None else {"true": 1.0, "false": 0.0}.get(m[3]); eq = ("eq", m[2], v if v is not None else float(m[3])); toks.append(("not", eq) if "!=" in m[1] else eq)
        else: toks.append(m[1])
        i = m.end()
        if not cond[i:].strip(): break
    def expr(j):
        a, j = conj(j)
        while j < len(toks) and toks[j] == "||": b, j = conj(j+1); a = ("or", a, b)
        return a, j
    def conj(j):
        a, j = unary(j)
        while j < len(toks) and toks[j] == "&&": b, j = unary(j+1); a = ("and", a, b)
        return a, j
    def unary(j):
        if toks[j] == "!": a, j = unary(j+1); return ("not", a), j
        if toks[j] == "(": a, j = expr(j+1); assert toks[j] == ")"; return a, j+1
        return toks[j], j+1
    return expr(0)[0]
def value(v): return float(v) if isinstance(v, (int, float, bool)) else v
def holds(tree, props):
    # not recursive for or, as those can be long
    if tree[0] == "or":
        while tree[0] == "or":
            if holds(tree[2], props): return True
            tree = tree[1]
        return holds(tree, props)
    if tree[0] == "and": return holds(tree[1], props) and holds(tree[2], props)
    if tree[0] == "not": return not holds(tree[1], props)
    return value(props.get(tree[1])) == tree[2]

def cube_geometry(): return None
@functools.lru_cache(None)
def bedrock_quads(geo_id, rx, ry, visible):
    """[(quad, material)] of a geometry, visible is the bones that are hidden"""
    turn = mat_mul(rot("y", ry), rot("x", rx)); out = []
    if geo_id == "minecraft:geometry.full_block":
        for face in FACES:
            pts = corners(face, (0,0,0), (16,16,16))
            out.append((canonical([apply(turn, p, (8,8,8)) for p in pts], quad_uvs(0,0,16,16,0)), face))
        return out
    g = geometries.get(geo_id)
    if g is None: return None
    for bone in g.get("bones") or []:
        if bone["name"] in visible: continue
        for c in bone.get("cubes") or []:
            o, s = c["origin"], c["size"]
            f, t = (8-o[0]-s[0], o[1], o[2]+8), (8-o[0], o[1]+s[1], o[2]+s[2]+8)
            rm = None
            if c.get("rotation"):
                a, pv = c["rotation"], c.get("pivot", [0,0,0]); origin = (8-pv[0], pv[1], pv[2]+8)
                rm = mat_mul(mat_mul(rot("z", a[2]), rot("y", -a[1])), rot("x", -a[0]))
            for face, d in c["uv"].items():
                if d is None: continue
                (u, v), (du, dv) = d["uv"], d["uv_size"]
                uv = (u, v, u+du, v+dv) if face not in ("up", "down") else (u+du, v+dv, u, v)
                pts = corners(face, f, t)
                if rm: pts = [apply(rm, p, origin) for p in pts]
                pts = [apply(turn, p, (8,8,8)) for p in pts]
                if degenerate(pts): continue
                out.append((canonical(pts, quad_uvs(*uv, d.get("uv_rotation") or 0)), d.get("material_instance") or face))
    return out

# ---------------------------------------------------------------- compare
audit = json.load(open(f"{run}/audit.json"))
def split_state(s):
    m = re.match(r"([^\[]+)(?:\[(.*)\])?$", s)
    return m[1], dict(p.split("=", 1) for p in m[2].split(",")) if m[2] else {}

missing_cubes = set()
LOOKS = {"geometry", "rotation", "materials"}
@functools.lru_cache(None)
def bedrock_components(block, props_key):
    b = audit["blocks"][block]; props = dict(props_key); c = dict(b["components"])
    for cond, comp in b["permutations"]:
        if not LOOKS & comp.keys(): continue
        if holds(parse(cond), props): c.update(comp)
    hidden = frozenset(bone for bone, cond in (c.get("geometry", {}).get("bones") or {}).items() if not holds(parse(cond), props))
    return c, hidden

def close(a, b): return all(abs(x-y) <= 0.03 for p, q in zip(a, b) for x, y in zip(p, q))
def compare_quads(expected, actual, materials):
    """problems between Java quads and Bedrock quads"""
    problems = collections.Counter()
    left = collections.defaultdict(list)
    for quad, mat in actual: left[quad].append(mat)
    rest = []
    for q in expected:
        if left.get(q[0]):
            check_material(q, left[q[0]], materials, problems)
        else: rest.append(q)
    flat = [(q, m) for q, ms in left.items() for m in ms]
    for q in rest:
        hit = next((i for i, (a, _) in enumerate(flat) if any(close(q[0], a[k:] + a[:k]) for k in range(4))), None)
        if hit is not None:
            l = [flat[hit][1]]; check_material(q, l, materials, problems); flat.pop(hit)
            continue
        pos = lambda c: sorted(p[:3] for p in c)
        near = any(all(abs(x-y) <= 0.03 for p, r in zip(pos(q[0]), pos(a)) for x, y in zip(p, r)) for a, _ in flat)
        problems["uv or winding differs" if near else "quad missing"] += 1
    if len(flat) > len(rest): problems["extra quad"] += len(flat) - len(rest)
    return problems
def check_material(q, mats, materials, problems):
    best = None
    for i, m in enumerate(mats):
        inst = materials.get(m) or materials.get("*")
        if inst is None: p = {"no material": 1}
        else:
            p = {}
            why = texture_matches(q[1], inst[0])
            if why: p[why] = 1
            got = inst[2] or (re.search(r"_tinted_([0-9a-f]+)$", inst[0]) or [None, None])[1]
            if not isinstance(q[2], int) and q[2] != got: p[f"tint differs"] = 1
            if q[3] != inst[3]: p["shade differs"] = 1
            if q[4] != (inst[4] > 0): p["ambient occlusion differs"] = 1
        if best is None or len(p) < len(best[1]): best = (i, p)
    mats.pop(best[0]); problems.update(best[1])

def check(states):
    """(state, problems) for each of the states"""
    cache, out = {}, []
    for state in states:
        info = audit["states"][state]
        block, props = split_state(state)
        b = info.get("bedrock")
        if b is None: problems = {"not registered": 1}
        else:
            parts = variants_for(block, props)
            key = (json.dumps(parts), info["shape"], b["block"], json.dumps(b["properties"], sort_keys=True))
            problems = cache.get(key)
            if problems is None:
                c, hidden = bedrock_components(b["block"], tuple(sorted(b["properties"].items())))
                r = c.get("rotation") or [0, 0, 0]
                actual = bedrock_quads(c["geometry"]["id"], r[0], r[1], hidden)
                if info["class"].endswith("LiquidBlock") or "fluid_" in c["geometry"]["id"]: problems = {}
                elif actual is None: problems = {"geometry missing": 1}
                elif info["shape"] == "INVISIBLE": problems = {"extra quad": 1} if actual else {}
                elif parts is None: # shown as a missing model on both
                    materials = c.get("materials") or {}
                    cube = [(canonical(corners(f, (0,0,0), (16,16,16)), quad_uvs(0,0,16,16,0)), None, 0, True, True) for f in FACES]
                    problems = compare_quads(cube, actual, materials); missing_cubes.add(block)
                else:
                    expected, problems = [], None
                    for part in parts:
                        found = [java_quads(norm(v.get("model", "missing:missing")), v.get("x", 0) % 360, v.get("y", 0) % 360, v.get("uvlock", False), v.get("diagonal"), v.get("z", 0) % 360) for v in part]
                        expected.append([f for f in found if f is not None] or [None])
                    if any(e == [None] and all(map(is_custom, p)) for e, p in zip(expected, parts)): problems = {"drawn by code, shown as the item" if actual else "drawn by code, not shown": 1}
                    elif any(e == [None] for e in expected): problems = {"model missing on Java": 1}
                    else:
                        # any of the weighted variants is fine, but only for the whole part
                        choice = [max(range(len(part)), key=lambda i: part[i].get("weight", 1)) if len(e) == len(part) else 0 for part, e in zip(parts, expected)]
                        problems = compare_quads(list(dict.fromkeys(q for e, i in zip(expected, choice) for q in e[i])), list(dict.fromkeys(actual)), c.get("materials") or {})
                if c["geometry"].get("culling") and c["geometry"]["culling"] not in culling: problems = {**problems, "culling rules missing": 1}
                if info["entity"] and set(problems) == {"extra quad"}: problems = {"drawn in code": 1}
                elif not actual and info["class"] != "AirBlock" and not info["class"].endswith("LiquidBlock"): problems = {**problems, "nothing": 1}
                cache[key] = problems
        out.append((state, dict(problems)))
    return out

total, ok = collections.Counter(), collections.Counter()
reasons, examples, blocks_bad, mods = collections.Counter(), collections.defaultdict(list), collections.defaultdict(set), collections.defaultdict(collections.Counter)
by_code, nothing = collections.defaultdict(int), collections.defaultdict(int)
def tally(results):
    for state, problems in results:
        block = state.split("[")[0]; mod = block.split(":")[0]
        # What a block entity renderer draws isn't in the Java models, so there is nothing to compare it with
        if "drawn in code" in problems: by_code[block] += 1; del problems["drawn in code"]
        if "nothing" in problems: nothing[block] += 1; del problems["nothing"]
        total["states"] += 1; mods[mod]["states"] += 1
        if not problems: ok["states"] += 1; mods[mod]["ok"] += 1
        for p in problems:
            reasons[p] += 1; blocks_bad[p].add(block)
            if len(examples[p]) < 400: examples[p].append(state)
if __name__ == "__main__":
    import multiprocessing
    by_block = collections.defaultdict(list)
    for state in audit["states"]:
        if not only or state.split(":")[0] == only: by_block[state.split("[")[0]].append(state)
    # The zips can't be shared between processes, so read everything in here first
    for k in list(models): raw_model(k)
    for k in list(blockstates): blockstate(k)
    for t in list(textures): pixels("java", t)
    for n in list(pack_files):
        if n.endswith(".png") and "/blocks/" in n: pixels("bedrock", n)
    with multiprocessing.get_context("fork").Pool(4) as pool:
        for result in pool.imap_unordered(check, by_block.values(), 8): tally(result)
    print(f"packs {len(packs)}  bedrock blocks {len(audit['blocks'])}  java blocks {len({split_state(s)[0] for s in audit['states']})}  permutations {sum(len(b['permutations']) for b in audit['blocks'].values())}  "
          f"bedrock states {sum(math.prod([len(v) for v in b['properties'].values()] or [1]) for b in audit['blocks'].values())}")
    print(f"states identical: {ok['states']} / {total['states']} = {100*ok['states']/max(1,total['states']):.2f}%")
    every = collections.Counter(split_state(s)[0] for s in audit["states"]); empty = [b for b, n in nothing.items() if n == every[b]]
    print(f"  with quads drawn in code (not compared): {sum(by_code.values())} states, {len(by_code)} blocks, e.g. {sorted(by_code)[:4]}")
    print(f"  blocks that show nothing at all: {len(empty)}, of those with a block entity {sum(audit['states'][next(s for s in audit['states'] if split_state(s)[0] == b)]['entity'] for b in empty)}, e.g. {sorted(empty)[:12]}")
    for p, n in reasons.most_common(): print(f"  {p}: {n} states, {len(blocks_bad[p])} blocks, e.g. {sorted(blocks_bad[p])[:4]}")
    print("worst mods:")
    for mod, c in sorted(mods.items(), key=lambda m: m[1]["ok"] - m[1]["states"])[:20]:
        if c["ok"] < c["states"]: print(f"  {mod}: {c['ok']}/{c['states']}")
    json.dump({"examples": examples, "blocks": {k: sorted(v) for k, v in blocks_bad.items()}}, open(f"{run}/audit-report.json", "w"), indent=1)
