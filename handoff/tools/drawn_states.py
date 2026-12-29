"""drawn_states.py <run> <block>...: a state of each block for which something was drawn"""
import re,sys
L=open(f"/tmp/hydraulic-work/runs/{sys.argv[1]}/console.log",errors="replace").read()
for b in sys.argv[2:]:
    n=0; seen=set()
    for m in re.finditer(r"TMPDRAW Block\{("+re.escape(b)+r")\}(\[[^\]]*\])? (\d+) cubes",L):
        if m[3] in seen or m[3]=="0": continue
        seen.add(m[3]); print(m[1]+(m[2] or "")); n+=1
        if n==2: break
