"""find_asset.py <run dir> <regex> [print]: jars (nested too) with matching files"""
import sys,os,re,zipfile,io
R,rx=sys.argv[1:3]; show=len(sys.argv)>3
def walk(z,name):
    for n in z.namelist():
        if n.endswith(".jar") and n.startswith("META-INF/"): walk(zipfile.ZipFile(io.BytesIO(z.read(n))),name+"!"+n.split("/")[-1])
        elif re.search(rx,n):
            print(name,n); 
            if show: print("   "," ".join(z.read(n).decode("utf8","replace").split())[:900])
for f in sorted(os.listdir(R+"/mods")):
    if f.endswith(".jar"): walk(zipfile.ZipFile(f"{R}/mods/{f}"),f)
