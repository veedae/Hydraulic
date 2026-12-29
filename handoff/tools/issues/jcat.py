"""jcat.py <run> <path>...: prints matching asset files (glob) from the mods of a run, nested jars included"""
import sys, zipfile, io, fnmatch, os
run=sys.argv[1]; pats=sys.argv[2:]
def walk(name, z, depth=0):
    for n in z.namelist():
        if any(fnmatch.fnmatch(n,p) for p in pats):
            print("##",name,n); d=z.read(n); print(d[:1500].decode('utf-8','replace') if not n.endswith('.png') else len(d))
        if n.endswith('.jar') and depth<3:
            try: walk(name+"!"+n.split('/')[-1], zipfile.ZipFile(io.BytesIO(z.read(n))), depth+1)
            except Exception as e: print("bad",n,e)
d=f"/tmp/hydraulic-work/runs/{run}/mods"
for f in sorted(os.listdir(d)):
    if f.endswith('.jar') and not f.startswith('zz-'): walk(f, zipfile.ZipFile(f"{d}/{f}"))
