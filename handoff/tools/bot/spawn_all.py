"""spawn_all.py <run> <log name>: spawns each modded entity of the pack for the client, and reports what the client got."""
import json, re, subprocess, sys, time, os
S = "/tmp/hydraulic-work"; run, name = sys.argv[1], sys.argv[2]; R = f"{S}/runs/{run}"; log = f"{S}/tools/bot/logs/{name}"
def cmd(*lines): subprocess.run(["bash", f"{S}/tools/bot/cmd.sh", run, *lines])
def size(p): return os.path.getsize(p)
def tail(p, at):
    with open(p, errors="replace") as f: f.seek(at); return f.read()
ids = json.load(open(f"{S}/tools/bot/types/{run}.json"))
missing, plain, bad, ok = [], [], {}, []
for e in ids:
    at, con = size(log), size(f"{R}/console.log")
    cmd(f"summon {e} 3 -58 3 {{NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Tags:[\"probe\"]}}"); time.sleep(0.5)
    text, console = tail(log, at), tail(f"{R}/console.log", con)
    adds = re.findall(r" ADD .*? identifier=([a-z0-9_:./-]+)", text)
    errors = [l for l in console.splitlines() if re.search(r"ERROR|Exception", l)]
    if errors: bad[e] = errors[0][:200] + " | " + (errors[1][:160] if len(errors) > 1 else "")
    if e in adds: ok.append(e)
    elif adds: plain.append(f"{e} -> {adds[0]}")
    else: missing.append(e + ("" if "Summoned" in console else " (not summoned: " + (console.strip().splitlines() or ["?"])[-1][-90:] + ")"))
    cmd("kill @e[tag=probe]")
print(len(ids), "modded entity types;", len(ok), "arrive as themselves"); print("missing", len(missing)); [print("  ", m) for m in missing]
print("shown as something else", plain); print("errors", len(bad)); [print("  ", k, v) for k, v in bad.items()]
