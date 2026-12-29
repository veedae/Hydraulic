"""oversize.py <run>...: block geometries outside of Bedrock's 30x30x30 limit"""
import json,sys,glob,zipfile,math,itertools,collections
R='/tmp/hydraulic-work/runs/'
def rot(p,o,a):
    # x is mirrored compared to Java
    x,y,z=-(p[0]-o[0]),p[1]-o[1],p[2]-o[2]
    ax,ay,az=[math.radians(v) for v in (-a[0],-a[1],a[2])]
    y,z=y*math.cos(ax)-z*math.sin(ax),y*math.sin(ax)+z*math.cos(ax)
    x,z=x*math.cos(ay)+z*math.sin(ay),-x*math.sin(ay)+z*math.cos(ay)
    x,y=x*math.cos(az)-y*math.sin(az),x*math.sin(az)+y*math.cos(az)
    return -x+o[0],y+o[1],z+o[2]
for run in sys.argv[1:]:
    big=collections.OrderedDict(); n=0; out=0
    for f in glob.glob(R+run+'/**/*.mcpack',recursive=True)+glob.glob(R+run+'/**/packs/*.zip',recursive=True):
        z=zipfile.ZipFile(f)
        for e in z.namelist():
            if 'models/blocks/' not in e or not e.endswith('.json'): continue
            for g in json.loads(z.read(e)).get('minecraft:geometry',[]):
                lo=[1e9]*3; hi=[-1e9]*3; n+=1
                for b in g.get('bones',[]):
                    for c in b.get('cubes',[]):
                        o,s,i=c['origin'],c['size'],c.get('inflate',0)
                        for k in itertools.product((0,1),repeat=3):
                            p=[o[j]-i+k[j]*(s[j]+2*i) for j in range(3)]
                            if 'rotation' in c: p=rot(p,c.get('pivot',[0,0,0]),c['rotation'])
                            for j in range(3): lo[j]=min(lo[j],p[j]); hi[j]=max(hi[j],p[j])
                if lo[0]>1e8: continue
                size=[hi[j]-lo[j] for j in range(3)]
                if max(size)>30.01 or max(hi)>30.01 or min(lo)<-30.01: big[g['description']['identifier']]=[round(v,1) for v in lo+hi]
                if hi[0]<-7 or lo[0]>7 or hi[2]<-7 or lo[2]>7 or hi[1]<1 and lo[1]<-.01 or lo[1]>15: out+=1
    print(run,'geometries',n,'too big',len(big),'outside of the base block',out)
    for k,v in list(big.items())[:12]: print('   ',k,v)
