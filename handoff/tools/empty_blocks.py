"""Blocks without any quads on Java in every state: nothing to see, or drawn by code."""
import sys, runpy, collections
sys.argv[0] = "/tmp/hydraulic-work/tools/audit_items.py"
G = runpy.run_path(sys.argv[0], run_name="x"); g = G["G"]; seen = collections.defaultdict(set)
for s in g["audit"]["states"]:
    b, p = g["split_state"](s)
    if "full" in seen[b]: continue
    parts = g["variants_for"](b, p)
    seen[b].add("full" if any(g["java_quads"](g["norm"](x[0].get("model", "m:m")), 0, 0, False) for x in parts or []) else "empty")
e = [b for b, v in seen.items() if v == {"empty"}]
fam = collections.Counter(b.split(":")[1].split("_")[-1] for b in e)
print(sys.argv[1].split("/")[-1], len(e), "of", len(seen)); print("  ", fam.most_common(25)); print("  ", e)
