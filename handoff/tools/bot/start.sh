#!/bin/bash
# start.sh <run>: starts a pack in the background, and waits until it's up or has failed
S=/tmp/hydraulic-work; R=$S/runs/$1; rm -f $R/serve.out
(bash $S/tools/bot/serve.sh $1 > /dev/null 2>&1 &)
for i in $(seq 185); do grep -q "ready=" $R/serve.out 2>/dev/null && break; sleep 3; done; cat $R/serve.out
