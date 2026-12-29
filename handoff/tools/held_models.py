"""Counts modded items by how their gui and held models differ (flat icon, 3D, or drawn by code)."""
import sys, zipfile, json, pathlib, collections
jars = [p for p in pathlib.Path(sys.argv[1]).iterdir() if p.is_file()]
client = sys.argv[2]; models, items = {}, {}
def key(k, default="minecraft"): return k if ":" in k else default + ":" + k
for j in [pathlib.Path(client), *jars]:
    try: z = zipfile.ZipFile(j)
    except Exception: continue
    for n in z.namelist():
        p = n.split("/")
        if len(p) < 4 or p[0] != "assets" or not n.endswith(".json"): continue
        try:
            if p[2] == "models": models.setdefault(p[1] + ":" + "/".join(p[3:])[:-5], json.loads(z.read(n)))
            elif p[2] == "items" and p[1] != "minecraft" and j.name != "client.jar": items.setdefault(p[1] + ":" + "/".join(p[3:])[:-5], json.loads(z.read(n)))
        except Exception: pass
def kind(k):
    k = key(k); seen = 0
    while k and seen < 30:
        if k == "minecraft:builtin/generated": return "flat"
        m = models.get(k)
        if m is None: return "missing"
        if m.get("elements"): return "3d"
        k = key(m["parent"]) if m.get("parent") else None; seen += 1
    return "empty"
def shown(m, ctx):
    t = m.get("type", "").replace("minecraft:", "")
    if t == "model": return (key(m["model"]),)
    if t == "composite": return tuple(x for c in m["models"] for x in shown(c, ctx))
    if t == "condition": return shown(m["on_false"], ctx)
    if t == "range_dispatch": return shown(m["fallback"], ctx) if m.get("fallback") else ()
    if t == "select":
        if m["property"].endswith("display_context"):
            for c in m["cases"]:
                w = c["when"]; w = w if isinstance(w, list) else [w]
                if ctx in w: return shown(c["model"], ctx)
        return shown(m["fallback"], ctx) if m.get("fallback") else shown(m["cases"][0]["model"], ctx)
    return ("special",)
c, ex = collections.Counter(), {}
for k, d in items.items():
    try: g, f, t = (shown(d["model"], x) for x in ("gui", "firstperson_righthand", "thirdperson_righthand"))
    except Exception as e: c["error"] += 1; continue
    kg, kf = ("+".join(sorted({"special" if m == "special" else kind(m) for m in x})) for x in (g, f))
    n = f"gui {kg}, " + ("same model held" if g == f == t else f"held {kf}")
    c[n] += 1; ex.setdefault(n, []).append(k)
print(len(items), "items")
for n, v in c.most_common(): print(f"{v:6} {n:45} {ex[n][:5]}")
