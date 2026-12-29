"""Counts textures in a mod that have the same path in more than one namespace."""
import collections, os, re, sys, zipfile
total = conflicts = 0
for f in sorted(os.listdir(sys.argv[1])):
    try: z = zipfile.ZipFile(os.path.join(sys.argv[1], f))
    except Exception: continue
    paths = collections.defaultdict(set)
    for n in z.namelist():
        g = re.match(r"assets/([^/]+)/textures/(.+)\.png$", n)
        if g: paths[g[2]].add(g[1])
    total += len(paths)
    bad = {p: ns for p, ns in paths.items() if len(ns) > 1}
    conflicts += len(bad)
    if bad: print(f, len(bad), list(bad.items())[:2])
print(total, conflicts)
