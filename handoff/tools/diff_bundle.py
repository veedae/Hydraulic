import json,sys,collections
o=json.load(open(sys.argv[1]));n=json.load(open(sys.argv[2]))
def flat(parts,pre='',out=None):
    out={} if out is None else out
    for p in parts:
        k=pre+'/'+p['name']; out[k]=(p['pose'],p['cubes']); flat(p['children'],k,out)
    return out
for sec in ('locations','layers'):
    a,b=o[sec],n[sec]
    print(sec,'old',len(a),'new',len(b),'only old',[k for k in a if k not in b][:5])
    kinds=collections.Counter(); ex=collections.defaultdict(list)
    for k in b:
        if k not in a: kinds['missing']+=1; ex['missing'].append(k); continue
        x,y=flat(a[k]['parts']),flat(b[k]['parts']); r=set()
        if a[k]['scale']!=b[k]['scale']: r.add('scale %s'%(''))
        if a[k]['textureWidth']!=b[k]['textureWidth']: r.add('texture')
        for p in y:
            if p not in x: r.add('part missing'); continue
            pa,pb=dict(x[p][0]),dict(y[p][0]); pa.pop('scale',0); s=pb.pop('scale',1)
            if any(abs(pa[f]-pb[f])>1e-3 for f in pb): r.add('pose')
            if s!=1: r.add('part scale')
            ca,cb=x[p][1],y[p][1]
            if len(ca)!=len(cb): r.add('cube count')
            elif ca!=cb:
                for u,v in zip(ca,cb):
                    for f in v:
                        if (abs(u[f]-v[f])>1e-4 if not isinstance(v[f],bool) else u[f]!=v[f]): r.add('cube '+f)
        if set(x)-set(y): r.add('part extra')
        for q in r or {'same'}: kinds[q]+=1; ex[q].append(k)
    for q,c in kinds.most_common(): print(' ',c,q,ex[q][:4])
