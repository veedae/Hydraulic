# menus.py <run> <log> [filter]: places each block of the pack's mods next to the bot, uses it, and prints what the client was shown
import sys,re,os,glob,zipfile,subprocess,time
S='/tmp/hydraulic-work'; B=S+'/tools/bot'; run,log=sys.argv[1],B+'/logs/'+sys.argv[2]; pat=re.compile(sys.argv[3] if len(sys.argv)>3 else '.')
skip=re.compile(r'stairs|slab|_wall|wall_|fence|planks|_log$|_wood$|leaves|_ore$|carpet|pane$|glass|_bricks?$|_block$|sapling|flower|button|pressure_plate|trapdoor|_door$|sign|banner|potted|candle|coral|torch|wool|concrete|terracotta|path|pillar|_tiles?$|polished|cut_|chiseled|smooth|cracked|mossy|vine|grass|bush|mushroom|dirt|sand|stone$|deepslate$|plush|mosaic|lantern|bars|chain|ladder|rail$|cable|pipe|tank|crop|plant|cake|statue|slate$|lamp|light|_beam|trim|panel|window|pot$|egg|rug|curtain|fluid')
ids=set()
def scan(z):
    for n in z.namelist():
        m=re.match(r'assets/([a-z0-9_.-]+)/blockstates/([a-z0-9_/.-]+)\.json$',n)
        if m and m[1]!='minecraft' and not skip.search(m[2]) and pat.search(m[1]+':'+m[2]): ids.add(m[1]+':'+m[2])
        if n.endswith('.jar'):
            import io
            try: scan(zipfile.ZipFile(io.BytesIO(z.read(n))))
            except Exception: pass
for j in glob.glob(f'{S}/runs/{run}/mods/*.jar'):
    try: scan(zipfile.ZipFile(j))
    except Exception as e: print(j,e)
ids=sorted(ids); print(len(ids),'blocks')
con=f'{S}/runs/{run}/console.log'
C=f'{S}/runs/{run}/COMMANDS'
def cmd(*c):
    open(C+'.tmp','w').write('\n'.join(c)+'\n'); os.rename(C+'.tmp',C)
    while os.path.exists(C): time.sleep(.03)
def ctl(c):
    open(B+'/control.tmp','w').write(c); os.rename(B+'/control.tmp',B+'/control')
    while os.path.exists(B+'/control'): time.sleep(.03)
cmd('difficulty peaceful','gamemode survival BedrockBot','fill -3 -61 -3 3 -61 3 stone','tp BedrockBot 0.5 -60 0.5','clear BedrockBot','effect give BedrockBot minecraft:resistance infinite 255 true')
time.sleep(1)
for b in ids:
    cmd('setblock 2 -60 0 air',f'setblock 2 -60 0 {b}'); time.sleep(.12)
    a=os.path.getsize(log); c=os.path.getsize(con); ctl('use 2 -60 0'); time.sleep(.35)
    with open(log,errors='replace') as f: f.seek(a); t=f.read()
    with open(con,errors='replace') as f: f.seek(c); e=f.read()
    title=re.findall(r'"CustomName": "([^"]*)"',t); size=[len(re.findall('BaseItemData\\(',l)) for l in t.splitlines() if ' INVENTORY ' in l]
    texts=[l.split(' ',2)[2][:110] for l in t.splitlines() if ' TEXT ' in l]
    forms=[l.split(' ',2)[2][:110] for l in t.splitlines() if ' FORM ' in l]
    errs=[l[:200] for l in e.splitlines() if re.search(r'Exception|ERROR|WARN|error',l)]
    if ' OPEN ' in t or texts or forms or errs:
        print(b,'|','OPEN' if ' OPEN ' in t else '-','|',re.sub('§.','',title[-1]) if title else '','|',size[-1] if ' OPEN ' in t and size else '','|',' / '.join(texts+forms),'|',' // '.join(errs[:2]),flush=True)
    if ' OPEN ' in t: ctl('close'); time.sleep(.2)
    n=ids.index(b)
    if n%25==24:
        cmd('clear BedrockBot','kill @e[type=!player]','tp BedrockBot 0.5 -60 0.5','setblock 2 -60 0 air','setblock 2 -60 0 minecraft:chest'); time.sleep(.2)
        a=os.path.getsize(log); ctl('use 2 -60 0'); time.sleep(.4)
        with open(log,errors='replace') as f: f.seek(a); t=f.read()
        if ' OPEN ' not in t: print('CONTROL FAILED after',b,flush=True); break
        ctl('close'); time.sleep(.2)
cmd('setblock 2 -60 0 air')
