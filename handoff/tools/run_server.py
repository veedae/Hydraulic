"""Starts a Fabric server in <run dir> with Hydraulic, waits for it to finish starting, runs console commands, then stops it."""
import os, re, shutil, subprocess, sys, threading, time
S = "/tmp/hydraulic-work"
run, hydraulic = sys.argv[1], sys.argv[2]
neo = run.rstrip("/").endswith("-neoforge"); platform = "neoforge" if neo else "fabric"
if neo: hydraulic = hydraulic.replace("hydraulic.jar", "hydraulic-neoforge.jar")
hold = float(os.environ.get("HOLD", "0")); limit = float(os.environ.get("LIMIT", "1500")); heap = os.environ.get("HEAP", "7G")
os.makedirs(f"{run}/mods", exist_ok=True)
for old in os.listdir(f"{run}/mods"):
    if old.startswith("zz-"): os.remove(f"{run}/mods/{old}")
shutil.copy(hydraulic, f"{run}/mods/zz-hydraulic.jar")
if not os.environ.get("NO_GEYSER"): shutil.copy(f"{S}/server/geyser-{platform}.jar", f"{run}/mods/zz-geyser.jar")
for extra in filter(None, os.environ.get("EXTRA", "").replace("audit.jar", "audit-neoforge.jar" if neo else "audit.jar").split(":")): shutil.copy(extra, f"{run}/mods/zz-" + os.path.basename(extra))
if os.environ.get("CLEAN", "1") == "1": shutil.rmtree(f"{run}/config/hydraulic", ignore_errors=True)
open(f"{run}/eula.txt", "w").write("eula=true\n")
if not os.path.exists(f"{run}/server.properties"):
    open(f"{run}/server.properties", "w").write("online-mode=false\nlevel-type=minecraft\\:flat\nview-distance=4\nsimulation-distance=3\nmax-tick-time=-1\nspawn-protection=0\ngamemode=creative\nserver-port=25565\nallow-flight=true\nenforce-secure-profile=false\n")
conf = f"{run}/config/Geyser-{"NeoForge" if neo else "Fabric"}/config.yml"
if os.environ.get("BOT") and os.path.exists(conf):  # lets the local test client in: bot/
    text = open(conf).read()
    for a, b in {r"transport: \w+": "transport: raknet", r"auth-type: \w+": "auth-type: offline", r"validate-bedrock-login: \w+": "validate-bedrock-login: false"}.items(): text = re.sub(a, b, text)
    open(conf, "w").write(text)
cp = ":".join(f"{S}/server/lib/{j}" for j in sorted(os.listdir(f"{S}/server/lib")))
env = {k: v for k, v in os.environ.items() if k != "_JAVA_OPTIONS"}
log = open(f"{run}/console.log", "w"); t0 = time.time()
if neo:
    if not os.path.exists(f"{run}/libraries"): os.symlink(f"{S}/neo/server/libraries", f"{run}/libraries")
    main = [f"@libraries/net/neoforged/neoforge/{open(f'{run}/NEOFORGE').read().strip()}/unix_args.txt"]
else: main = ["-Dfabric.gameJarPath=" + f"{S}/server/server.jar", "-cp", cp, "net.fabricmc.loader.impl.launch.knot.KnotServer"]
p = subprocess.Popen(["/usr/lib/jvm/java-25-openjdk-amd64/bin/java", f"-Xmx{heap}", "--enable-native-access=ALL-UNNAMED", *os.environ.get("JVM", "").split(), *main, "nogui"], cwd=run, env=env, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors="replace")
ready = threading.Event(); geyser = threading.Event(); audited = threading.Event()
def pump():
    for line in p.stdout:
        log.write(line); log.flush()
        if re.search(r"Done \([\d.,]+s\)! For help", line): ready.set()
        if "AUDIT dumped" in line or "AUDIT failed" in line: audited.set()
        if "Geyser" in line and "Started Geyser" in line or "Done (" in line and "eyser" in line: geyser.set()
threading.Thread(target=pump, daemon=True).start()
while p.poll() is None and time.time() - t0 < limit and not (ready.is_set() and geyser.is_set()): time.sleep(1)
print(f"ready={ready.is_set()} geyser={geyser.is_set()} exit={p.poll()} after {time.time()-t0:.0f}s", flush=True)
if p.poll() is None:
    if os.environ.get("AUDIT"):
        open(f"{run}/AUDIT", "w").close(); print("audited", audited.wait(300), flush=True)
    end = time.time() + hold
    while p.poll() is None and time.time() < end and not os.path.exists(f"{run}/STOP"):
        if os.path.exists(f"{run}/COMMANDS"):  # lines to type into the console
            lines = open(f"{run}/COMMANDS").read(); os.remove(f"{run}/COMMANDS"); p.stdin.write(lines); p.stdin.flush()
        time.sleep(0.2)
    try: p.stdin.write("stop\n"); p.stdin.flush(); p.wait(90)
    except Exception: p.kill()
if os.path.exists(f"{run}/STOP"): os.remove(f"{run}/STOP")
print("stopped", p.returncode)
