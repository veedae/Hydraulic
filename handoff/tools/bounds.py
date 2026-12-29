import zipfile,glob,sys,io
def scan(z,label):
    for f in z.namelist():
        if f.endswith('.class') and 'mixin' in f.lower():
            b=z.read(f)
            if b'CuboidModelElement' in b: print(label,f, b'32' in b, b'\xc1\x80\x00\x00' in b or b'MIN_EXTENT' in b)
        elif f.endswith('.jar'):
            try: scan(zipfile.ZipFile(io.BytesIO(z.read(f))),label+'!'+f)
            except Exception as e: pass
for j in glob.glob(sys.argv[1]+'/*.jar'): scan(zipfile.ZipFile(j),j.split('/')[-1])
