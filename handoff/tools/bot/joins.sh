S=/tmp/hydraulic-work; B=$S/tools/bot
for r in "$@"; do for i in $(seq 60); do pgrep -f run_server.py >/dev/null || break; sleep 1; done; rm -f $S/runs/*/STOP $B/control; bash $B/up.sh $r j2-$r > /dev/null 2>&1; sleep 5
echo "== $r"; grep " STARTGAME\|PLAYER_SPAWN\|DISCONNECT" $B/logs/j2-$r | cut -c1-90; tail -2 $B/logs/j2-$r.out | cut -c1-160; grep -a "logged in with\|lost connection\|packet error" $S/runs/$r/console.log | cut -c1-260; ls -la $B/logs/j2-$r.blocks 2>/dev/null
timeout 10 bash $B/ctl.sh quit; rm -f $B/control; touch $S/runs/$r/STOP; done
