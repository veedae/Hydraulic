"""block_size.py <run dir>: estimates the network size of blocks, by the class of the Java block"""
import json, sys, collections
a = json.load(open(sys.argv[1] + "/audit.json")); cls = {}
for s, v in a["states"].items(): cls[s.split("[")[0]] = v["class"]
def size(c):
    n = {}
    if "collision" in c: n["collision"] = 45 + 61 * len(c["collision"])
    if "selection" in c: n["selection"] = 80
    if "geometry" in c: n["geometry"] = 40 + len(json.dumps(c["geometry"]))
    if "materials" in c: n["materials"] = 180 * len(c["materials"])
    return n
tot = collections.Counter(); count = collections.Counter(); perms = collections.Counter(); parts = collections.defaultdict(collections.Counter); boxes = collections.Counter()
for b, d in a["blocks"].items():
    k = cls.get(b, "item"); count[k] += 1
    for cond, c in d["permutations"]:
        perms[k] += 1; parts[k]["condition"] += len(cond) + 12
        for p, n in size(c).items(): parts[k][p] += n
        if "collision" in c: boxes[len(c["collision"])] += 1
for k in parts: tot[k] = sum(parts[k].values())
print("total MB", sum(tot.values()) / 1e6)
for k, n in tot.most_common(22): print(f"{n/1e6:7.1f} MB {count[k]:5} blocks {perms[k]:7} perms {n//count[k]:8} B/block  {k}  { {p: round(v/1e6,1) for p, v in parts[k].items()} }")
print("collision boxes in a permutation", sorted(boxes.items()))
