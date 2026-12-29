"""scantimes.py <run>: how long each mod's entity scan took"""
import re,sys
def ms(t): h,m,s=t.split(':'); return int(h)*3600+int(m)*60+float(s)
prev=None; out=[]
for l in open(f'/tmp/hydraulic-work/runs/{sys.argv[1]}/logs/all-debug.log',errors='replace'):
    m=re.match(r'(\d\d:\d\d:\d\d\.\d+) .*EntityPackModule/([^)]+)\) (Scanning|Scan captured)(.*)',l)
    if not m: continue
    if m[3]=='Scanning': prev=(ms(m[1]),m[2],m[4])
    elif prev: out.append((ms(m[1])-prev[0],prev[1])); prev=None
out.sort(reverse=True); print(len(out),'scans, %.1f s'%sum(o[0] for o in out)); print(', '.join('%s %.1f'%(b,a) for a,b in out[:12]))
