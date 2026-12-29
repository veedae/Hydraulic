# refs.py <needle> <jar or dir>...: classes (also in nested jars) whose bytes contain the text
import sys,zipfile,io,os,glob
n=sys.argv[1].encode()
def scan(z,name):
    for e in z.namelist():
        if e.endswith('.class'):
            if n in z.read(e): print(name,e)
        elif e.endswith('.jar'):
            try: scan(zipfile.ZipFile(io.BytesIO(z.read(e))),name+'>'+e.split('/')[-1])
            except Exception: pass
for a in sys.argv[2:]:
    for j in ([a] if a.endswith('.jar') else glob.glob(a+'/*.jar')):
        try: scan(zipfile.ZipFile(j),os.path.basename(j))
        except Exception as e: print(j,e)
