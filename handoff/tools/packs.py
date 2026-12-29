import json, sys, urllib.request, urllib.parse, io, zipfile, os
UA = {"User-Agent": "hydraulic-dev-testing"}
out = sys.argv[1]
def get(u):
    return urllib.request.urlopen(urllib.request.Request(u, headers=UA), timeout=60).read()
seen = {}
for loader in ("fabric", "neoforge"):
    for cat in ("adventure", "kitchen-sink", "technology", "magic", "quests", "challenging", "multiplayer"):
        facets = json.dumps([["project_type:modpack"], ["versions:26.3"], [f"categories:{loader}"], [f"categories:{cat}"], ["server_side:required", "server_side:optional"]])
        d = json.loads(get("https://api.modrinth.com/v2/search?" + urllib.parse.urlencode({"facets": facets, "index": "downloads", "limit": 12})))
        for h in d["hits"]:
            seen.setdefault((h["slug"], loader), h)
rows = []
for (slug, loader), h in seen.items():
    try:
        q = urllib.parse.urlencode({"game_versions": '["26.3"]', "loaders": f'["{loader}"]'})
        vs = json.loads(get(f"https://api.modrinth.com/v2/project/{slug}/version?{q}"))
        if not vs: continue
        f = next((f for f in vs[0]["files"] if f["filename"].endswith(".mrpack")), None)
        if not f or f["size"] > 200_000_000: continue
        data = get(f["url"])
        path = os.path.join(out, f"{slug}-{loader}.mrpack")
        open(path, "wb").write(data)
        idx = json.loads(zipfile.ZipFile(io.BytesIO(data)).read("modrinth.index.json"))
        mods = [x for x in idx["files"] if x["path"].startswith("mods/")]
        srv = [x for x in mods if x.get("env", {}).get("server") != "unsupported"]
        rows.append((len(srv), len(mods), h["downloads"], slug, loader, idx["dependencies"].get("minecraft"), sum(x["fileSize"] for x in srv) // 1_000_000))
    except Exception as e:
        print("skip", slug, loader, type(e).__name__, str(e)[:80])
rows.sort(reverse=True)
for r in rows: print(*r)
