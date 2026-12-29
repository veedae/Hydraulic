"""probe.py <run> <log name> <template with {}> <json file> <index>: runs a command for each id, reports server errors and whether the client stays connected."""
import json, os, re, subprocess, sys, time
S = "/tmp/hydraulic-work"; run, name, template, file, index = sys.argv[1:6]; R = f"{S}/runs/{run}"; log = f"{S}/tools/bot/logs/{name}"
def tail(p, at):
    with open(p, errors="replace") as f: f.seek(at); return f.read()
got, unknown, bad = [], [], {}
for i in json.load(open(file))[int(index)]:
    at, con = os.path.getsize(log), os.path.getsize(f"{R}/console.log")
    subprocess.run(["bash", f"{S}/tools/bot/cmd.sh", run, template.replace("{}", i)])
    console, client = tail(f"{R}/console.log", con), tail(log, at)
    errors = [l for l in console.splitlines() if re.search(r"ERROR|Exception|Could not", l)]
    if errors: bad[i] = " | ".join(e[:170] for e in errors[:2])
    elif re.search(r"Unknown|<--\[HERE\]|Can't find|not a valid", console): unknown.append(i)
    else: got.append((i, re.findall(r"^\d+ (?!DATA|MOVE|DELTA)([A-Z][A-Za-z]+) ", client, re.M)))
    if "KICK" in client or "DISCONNECT" in client: print("client disconnected at", i); break
print("fine", len(got), "unknown to the server", unknown, "errors", len(bad)); [print("  ", k, v) for k, v in bad.items()]
print(got[:3])
