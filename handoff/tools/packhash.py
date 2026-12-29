import zipfile,glob,sys,hashlib,json
R='/tmp/hydraulic-work/runs/'+sys.argv[1]
o={}
for f in glob.glob(R+'/config/hydraulic/storage/**/*.mcpack',recursive=True):
    z=zipfile.ZipFile(f)
    for e in z.namelist(): o[f.split('/')[-1]+'/'+e]=hashlib.md5(z.read(e)).hexdigest()
json.dump(o,open(sys.argv[2],'w')); print(len(o))
