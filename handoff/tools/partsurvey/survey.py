# Which methods the mods' particle classes override and which client classes they use
import zipfile,glob,io,re,collections,struct
S='/tmp/hydraulic-work/runs'
def parse(b):
    n=struct.unpack('>H',b[8:10])[0]; p=10; cp=[None]*n; i=1
    while i<n:
        t=b[p]
        if t==1:
            l=struct.unpack('>H',b[p+1:p+3])[0]; cp[i]=b[p+3:p+3+l].decode('utf8','replace'); p+=3+l
        elif t in(7,8,16,19,20): cp[i]=(t,struct.unpack('>H',b[p+1:p+3])[0]); p+=3
        elif t in(9,10,11,12,17,18): cp[i]=(t,)+struct.unpack('>HH',b[p+1:p+5]); p+=5
        elif t in(3,4): cp[i]=None; p+=5
        elif t in(5,6): p+=9; i+=1
        elif t==15: p+=4
        i+=1
    acc,this,sup,ni=struct.unpack('>HHHH',b[p:p+8]); p+=8+2*ni
    name=lambda i: cp[cp[i][1]] if i else None
    out=[]
    for kind in range(2):
        c=struct.unpack('>H',b[p:p+2])[0]; p+=2
        for _ in range(c):
            a,nm,d,ac=struct.unpack('>HHHH',b[p:p+8]); p+=8
            if kind: out.append(cp[nm])
            for _ in range(ac): p+=6+struct.unpack('>I',b[p+2:p+6])[0]
    refs=set()
    for c in cp:
        if isinstance(c,tuple) and c[0] in(9,10,11):
            nt=cp[c[2]]; refs.add((name(c[1]),cp[nt[1]]))
    return name(this),name(sup),out,refs
classes={}
def walk(z,d):
    for i in z.infolist():
        n=i.filename
        if n.endswith('.jar') and d<3:
            try: walk(zipfile.ZipFile(io.BytesIO(z.read(i))),d+1)
            except Exception: pass
        elif n.endswith('.class') and not n.startswith('net/minecraft/'):
            b=z.read(i)
            if b'net/minecraft/client/particle/' in b:
                try: c=parse(b); classes[c[0]]=c
                except Exception as e: print('bad',n,e)
for r in glob.glob(S+'/*/mods/*.jar'): walk(zipfile.ZipFile(r),0)
def isp(c,d=0):
    s=classes[c][1]
    if s and s.startswith('net/minecraft/client/particle/') and 'Provider' not in s: return s
    return isp(s,d+1) if s in classes and d<9 else None
P={c:isp(c) for c in classes}; P={c:v for c,v in P.items() if v}
print(len(P),'particle classes'); print(collections.Counter(P.values()).most_common(30))
m=collections.Counter(); r=collections.Counter()
for c in P:
    m.update(set(classes[c][2])); r.update({f'{o}.{n}' for o,n in classes[c][3] if o and (o.startswith('net/minecraft/client') or 'blaze3d' in o) and not o.startswith('net/minecraft/client/particle/')})
    r.update({f'LEVEL.{n}' for o,n in classes[c][3] if o in('net/minecraft/client/multiplayer/ClientLevel',)})
print(m.most_common(45)); print()
for k,v in r.most_common(90): print(v,k)
print([c for c in P if 'extract' in classes[c][2]][:60])
