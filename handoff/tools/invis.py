"""invis.py <run>: blocks whose geometry changed between empty and not, against audit-old.json"""
import sys,json
r='/tmp/hydraulic-work/runs/'+sys.argv[1]+'/'
a,b=(json.load(open(r+f))['blocks'] for f in ('audit-old.json','audit.json'))
g=lambda k,d:json.dumps(d[k]['components'].get('geometry'))+json.dumps(d[k].get('permutations')) if k in d else None
c=[k for k in b if ('hydraulic.empty' in (g(k,a) or ''))!=('hydraulic.empty' in g(k,b))]
print(len(c),c[:40])
