"""render_states.py <run dir> <client.jar> <mappings> <out.png> <state>...: draws the Bedrock look of block states, seen from the north-east and above"""
import sys, runpy
import numpy as np
from PIL import Image, ImageDraw
out=sys.argv[4]; states=sys.argv[5:]; sys.argv=sys.argv[:4]+["\0none"]
g=runpy.run_path(__file__.replace("render_states","audit_blocks"),run_name="audit")
SIZE=260
import io
back={v:k for k,v in g["bedrock_names"].items()}
def image(atlas):
    e=g["terrain"].get(atlas)
    if e is None: return None
    t=e["textures"]; p=t["variations"][0]["path"] if isinstance(t,dict) and "variations" in t else t if isinstance(t,str) else t["path"] if isinstance(t,dict) else t[0]
    for x in (".png",".tga"):
        if p+x in g["pack_files"]: im=Image.open(io.BytesIO(g["pack_files"][p+x].read(p+x))).convert("RGBA"); break
    else:
        root,_,rest=p[len("textures/"):].partition("/"); root={"blocks":"block","items":"item"}.get(root,root)
        n=next((n for n in (back.get(root+"/"+rest),root+"/"+rest) if n and "minecraft:"+n in g["textures"]),None)
        if n is None: return None
        z,e=g["textures"]["minecraft:"+n]; im=Image.open(io.BytesIO(z.read(e))).convert("RGBA")
    if im.height>im.width and im.height%im.width==0 and "drawn" not in atlas: im=im.crop((0,0,im.width,im.width))
    return np.array(im)
def view(front):
    # camera looks from the north (-z), a little east and above
    a=np.radians(35 if front else 215); e=np.radians(28)
    fwd=np.array([np.sin(a)*np.cos(e),-np.sin(e),np.cos(a)*np.cos(e)]) # direction of view: towards +z
    right=np.cross(fwd,[0,1,0]); right/=np.linalg.norm(right); up=np.cross(right,fwd)
    return right,up,fwd
def draw(state,front):
    img=np.zeros((SIZE,SIZE,3)); img[:]=(70,90,120); depth=np.full((SIZE,SIZE),1e9); right,up,fwd=view(front)
    info=g["audit"]["states"].get(state)
    if not info: return None
    b=info["bedrock"]; c,hidden=g["bedrock_components"](b["block"],tuple(sorted(b["properties"].items())))
    r=c.get("rotation") or [0,0,0]; mats=c.get("materials") or {}
    quads=g["bedrock_quads"](c["geometry"]["id"],r[0],r[1],hidden) or []
    for q,m in quads:
        inst=mats.get(m) or mats.get("*")
        tex=image(inst[0]) if inst else None
        P=np.array([p[:3] for p in q],float); UV=np.array([p[3:5] for p in q],float)
        n=np.cross(P[1]-P[0],P[2]-P[0]); n=n/(np.linalg.norm(n) or 1)
        light=0.6+0.4*abs(n[1])+ (0.15*abs(n[2]))
        X=(P-8)@right; Y=(P-8)@up; Z=(P-8)@fwd; s=SIZE/34
        sx=SIZE/2+X*s; sy=SIZE/2-Y*s
        for tri in ((0,1,2),(0,2,3)):
            x=sx[list(tri)]; y=sy[list(tri)]; d=(y[1]-y[2])*(x[0]-x[2])+(x[2]-x[1])*(y[0]-y[2])
            if abs(d)<1e-6: continue
            x0,x1=max(0,int(x.min())),min(SIZE-1,int(x.max())+1); y0,y1=max(0,int(y.min())),min(SIZE-1,int(y.max())+1)
            if x1<=x0 or y1<=y0: continue
            gx,gy=np.meshgrid(np.arange(x0,x1+1)+.5,np.arange(y0,y1+1)+.5)
            w0=((y[1]-y[2])*(gx-x[2])+(x[2]-x[1])*(gy-y[2]))/d; w1=((y[2]-y[0])*(gx-x[2])+(x[0]-x[2])*(gy-y[2]))/d; w2=1-w0-w1
            ins=(w0>=-1e-6)&(w1>=-1e-6)&(w2>=-1e-6)
            t=list(tri); z=w0*Z[t[0]]+w1*Z[t[1]]+w2*Z[t[2]]; u=w0*UV[t[0],0]+w1*UV[t[1],0]+w2*UV[t[2],0]; v=w0*UV[t[0],1]+w1*UV[t[1],1]+w2*UV[t[2],1]
            sub=depth[y0:y1+1,x0:x1+1]; ok=ins&(z<sub)
            if tex is None: col=np.zeros(z.shape+(4,)); col[:]=(255,0,255,255)
            else:
                T=tex; h,w=T.shape[:2]; col=T[np.clip((v/16*h).astype(int),0,h-1),np.clip((u/16*w).astype(int),0,w-1)]
                if col.shape[-1]==3: col=np.dstack([col,np.full(z.shape,255)])
            ok&=col[...,3]>10
            sub[ok]=z[ok]; img[y0:y1+1,x0:x1+1][ok]=np.clip(col[ok][:,:3]*light,0,255)
    return Image.fromarray(img.astype(np.uint8)),len(quads)
sheet=Image.new("RGB",(SIZE*2*min(3,len(states)),(SIZE+16)*((len(states)+2)//3)),"white"); d=ImageDraw.Draw(sheet)
for i,s in enumerate(states):
    x,y=(i%3)*SIZE*2,(i//3)*(SIZE+16)
    for j in (0,1):
        r=draw(s,j==0)
        if r is None: d.text((x+4,y),"no state "+s,fill="red"); break
        sheet.paste(r[0],(x+j*SIZE,y+16))
    else: d.text((x+4,y+2),f"{s[-78:]} ({r[1]})",fill="black")
sheet.save(out); print(out)
