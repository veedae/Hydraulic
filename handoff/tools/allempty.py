"""allempty.py <run>...: blocks that show nothing in any state, by their audit"""
import sys,json
for name in sys.argv[1:]:
    blocks=json.load(open('/tmp/hydraulic-work/runs/'+name+'/audit.json'))['blocks']
    out=[]
    for key,b in blocks.items():
        text=json.dumps(b['components'].get('geometry'))+json.dumps([p.get('components',{}).get('geometry') if isinstance(p,dict) else p for p in (b.get('permutations') or [])])
        if 'hydraulic.empty' in text and text.count('geometry.')==text.count('hydraulic.empty'): out.append(key)
    print('==',name,len(out),' '.join(sorted(out)))
