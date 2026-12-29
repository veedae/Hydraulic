# menu.py <run> <log>: prints the menus and items the client was sent since the last call
import sys,re,os
log,mark=sys.argv[1],sys.argv[1]+'.mark'; start=int(open(mark).read()) if os.path.exists(mark) else 0
text=open(log,errors='replace').read()
if start>len(text): start=0
open(mark,'w').write(str(len(text)))
def items(l):
    out=[]
    for part in l.split('BaseItemData(')[1:]:
        i=re.search(r'identifier=([^,]+)',part); c=re.search(r'count=(\d+)',part); n=re.search(r'"Name": "([^"]*)"',part)
        i=i[1].replace('minecraft:','').replace('item:','')
        out.append('.' if i=='air' else '#' if i=='-649' else i+('x'+c[1] if c else '')+(f'"{n[1]}"' if n and n[1] else ''))
    return out
for l in text[start:].splitlines():
    p=l.split(' ',2)
    if len(p)<3: continue
    if p[1]=='BLOCKENTITY' and 'CustomName' in l: print('title',re.search(r'"CustomName": "([^"]*)"',l)[1])
    elif p[1]=='INVENTORY':
        x=items(l)
        if len(x)%9==0 and len(x)>=9 and 'id=1' in l.replace('containerId=1','id=1')[-400:] or len(x)>36 or 1:
            print('content',len(x)); [print('   ',' '.join(x[i:i+9])) for i in range(0,len(x),9)] if len(x)!=36 or '-v' in sys.argv else None
    elif p[1]=='SLOT': print('slot',(re.search(r'containerId=(\d+)',l) or [0,'?'])[1],re.search(r'slot=(\d+)',l) and re.search(r'slot=(\d+)',l)[1],items(l)[:1])
    elif p[1] in('OPEN','CLOSE','TEXT'): print(p[1],p[2][:160])
    elif p[1]=='RESPONSE': print('response',re.findall(r'result=(\w+)',l))
