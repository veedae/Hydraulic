"""diffstate.py <run> <state>...: prints the quads that are only on one side"""
import runpy, sys, json, os
states = sys.argv[2:]; run = sys.argv[1]; S = "/tmp/hydraulic-work"
sys.argv = [S + "/tools/audit_blocks.py", run, S + "/server/client.jar", S + "/src/converter/mappings/textures.json"]
G = runpy.run_path(sys.argv[0], run_name="audit")
for state in states:
    info = G["audit"]["states"][state]; block, props = G["split_state"](state); b = info["bedrock"]
    parts = G["variants_for"](block, props); print(state, len(parts), "parts"); 
    for p in parts: print("  ", json.dumps(p)[:200])
    c, hidden = G["bedrock_components"](b["block"], tuple(sorted(b["properties"].items()))); r = c.get("rotation") or [0, 0, 0]
    actual = G["bedrock_quads"](c["geometry"]["id"], r[0], r[1], hidden)
    java = [q for p in parts for q in G["java_quads"](G["norm"](p[0]["model"]), p[0].get("x", 0) % 360, p[0].get("y", 0) % 360, p[0].get("uvlock", False), p[0].get("diagonal"), p[0].get("z", 0) % 360) or []]
    print("  geometry", c["geometry"]["id"], "hidden", sorted(hidden)[:20], "java", len(java), "bedrock", len(actual))
    points = lambda q: tuple(sorted(tuple(round(x, 1) for x in p[:3]) for p in q))
    js, bs = {points(q[0]) for q in java}, {points(q[0]) for q in actual}
    print("  positions only on java", len(js - bs), sorted(js - bs)[:3]); print("  positions only on bedrock", len(bs - js), sorted(bs - js)[:3])
    ju, bu = {tuple(tuple(round(x, 1) for x in p) for p in q[0]) for q in java}, {tuple(tuple(round(x, 1) for x in p) for p in q[0]) for q in actual}
    print("  with uv: only java", len(ju - bu), "only bedrock", len(bu - ju)); [print("    J", x) for x in sorted(ju - bu)[:2]]; [print("    B", x) for x in sorted(bu - ju)[:2]]
