"""audit_state.py <run dir> <client.jar> <mappings> <state>... prints the quads that differ"""
import sys,io,contextlib,json
states=sys.argv[4:]; sys.argv=sys.argv[:4]+["\0none"]
import runpy
g=runpy.run_path(__file__.replace("audit_state","audit_blocks"),run_name="audit")
for s in states:
    info=g["audit"]["states"][s]; block,props=g["split_state"](s); b=info["bedrock"]
    parts=g["variants_for"](block,props); c,hidden=g["bedrock_components"](b["block"],tuple(sorted(b["properties"].items())))
    r=c.get("rotation") or [0,0,0]; print("=====",s,info["class"],info["shape"]); print("parts",json.dumps(parts)[:500]); print("comp",json.dumps(c)[:900]); print("props",b["properties"],"hidden",sorted(hidden)[:8])
    act=g["bedrock_quads"](c["geometry"]["id"],r[0],r[1],hidden) or []
    exp=[]
    for part in parts or []:
        v=part[0]; exp+=g["java_quads"](g["norm"](v["model"]),v.get("x",0)%360,v.get("y",0)%360,v.get("uvlock",False)) or []
    print("problems",dict(g["compare_quads"](exp,act,c.get("materials") or {})))
    A={q for q,_ in act}; E={q[0] for q in exp}
    for q in [q for q in exp if q[0] not in A][:4]: print("  only java   ",q)
    for q in [q for q in act if q[0] not in E][:4]: print("  only bedrock",q)
    for q in exp[:3]: print("  java tex",q[1],q[2:])
