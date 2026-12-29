import sys; sys.argv=['x']
src=open('/tmp/hydraulic-work/tools/partsurvey/survey.py').read().split('classes={}')[0]
exec(src)
z=zipfile.ZipFile('/tmp/hydraulic-work/server/client.jar')
r=collections.defaultdict(set)
for n in z.namelist():
    if n.startswith('net/minecraft/client/particle/') and n.endswith('.class'):
        t,s,m,refs=parse(z.read(n))
        for o,k in refs:
            if o and (o.startswith('net/minecraft/client/') and not o.startswith('net/minecraft/client/particle/') or 'mojang/blaze3d' in o): r[o].add(k)
for o in sorted(r): print(o, sorted(r[o]))
