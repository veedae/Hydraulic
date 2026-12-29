#!/bin/bash
# sample.sh <run>: starts a pack and samples what its server thread does until it's up
S=/tmp/hydraulic-work; R=$S/runs/$1; rm -f $R/serve.out $R/STOP $S/samples/$1.txt; mkdir -p $S/samples
(bash $S/tools/bot/serve.sh $1 > /dev/null 2>&1 &)
for i in $(seq 900); do grep -q "ready=" $R/serve.out 2>/dev/null && break; sleep 0.4
P=$(pgrep -f "java.*unix_args|java.*KnotServer" | tail -1); [ -n "$P" ] && { echo "== $(date +%T)"; /usr/lib/jvm/java-25-openjdk-amd64/bin/jstack $P 2>/dev/null | sed -n '/^"Server thread"/,/^$/p' | grep "at " | sed 's/^.*at //; s/^.*\/\/*\([a-z]\)/\1/' | cut -c1-150; } >> $S/samples/$1.txt; done; cat $R/serve.out; touch $R/STOP
