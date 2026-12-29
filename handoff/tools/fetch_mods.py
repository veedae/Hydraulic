"""Downloads the server-side mods and overrides of an .mrpack into <run dir>."""
import json, sys, urllib.request, zipfile, os, hashlib
from concurrent.futures import ThreadPoolExecutor
pack, run, cache = sys.argv[1:4]
skip = [s.lower() for s in sys.argv[4:]]
UA = {"User-Agent": "hydraulic-dev-testing"}
z = zipfile.ZipFile(pack); idx = json.loads(z.read("modrinth.index.json"))
os.makedirs(f"{run}/mods", exist_ok=True); os.makedirs(cache, exist_ok=True)
def fetch(f):
    name = os.path.basename(f["path"]); c = f"{cache}/{f['hashes']['sha1']}"
    if not os.path.exists(c):
        data = urllib.request.urlopen(urllib.request.Request(f["downloads"][0], headers=UA), timeout=120).read()
        assert hashlib.sha1(data).hexdigest() == f["hashes"]["sha1"], name
        open(c, "wb").write(data)
    if not name.endswith(".jar"): return None
    os.link(c, f"{run}/mods/{name}") if not os.path.exists(f"{run}/mods/{name}") else None
    return name
files = [f for f in idx["files"] if f["path"].startswith("mods/") and f.get("env", {}).get("server") != "unsupported"
         and not any(s in os.path.basename(f["path"]).lower() for s in skip)]
with ThreadPoolExecutor(6) as p: done = [n for n in p.map(fetch, files) if n]
for n in z.namelist():
    for pre in ("overrides/", "server-overrides/"):
        if n.startswith(pre) and not n.endswith("/") and (n[len(pre):].startswith(("config/", "mods/", "datapacks/"))):
            rel = os.path.normpath(n[len(pre):]); assert not rel.startswith("..")
            if any(s in rel.lower() for s in skip): continue
            os.makedirs(os.path.dirname(f"{run}/{rel}"), exist_ok=True); open(f"{run}/{rel}", "wb").write(z.read(n))
print(len(done), "mods,", len([m for m in os.listdir(f"{run}/mods")]), "jars in mods/")
