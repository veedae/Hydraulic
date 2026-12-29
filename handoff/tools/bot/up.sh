#!/bin/bash
# up.sh <run> <log name>: starts a pack in the background, waits until it's up and joins it with the Bedrock test client
S=/tmp/hydraulic-work; B=$S/tools/bot; R=$S/runs/$1; rm -f $R/serve.out
(bash $B/serve.sh $1 > /dev/null 2>&1 &)
for i in $(seq 180); do grep -q "ready=" $R/serve.out 2>/dev/null && break; sleep 3; done; cat $R/serve.out
bash $B/cmd.sh $1 'whitelist off' 'gamerule advance_time false' 'gamerule spawn_mobs false' 'time set day'
rm -f $B/logs/$2; (bash $B/join.sh $2 > /dev/null 2>&1 &); for i in $(seq 40); do grep -q PLAYER_SPAWN $B/logs/$2 2>/dev/null && break; sleep 1; done; sleep 2
bash $B/cmd.sh $1 'gamemode creative BedrockBot' 'tp BedrockBot 0 -60 0' 'forceload add -16 -16 32 32'; grep "STARTGAME\|KICK\|DISC" $B/logs/$2 | cut -c1-200
