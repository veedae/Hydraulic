#!/bin/bash
# join.sh <name>: joins the running server, logging to bot/logs/<name>
S=/tmp/hydraulic-work; B=$S/tools/bot; mkdir -p $B/logs; rm -f $B/control $B/logs/$1*
/usr/lib/jvm/java-25-openjdk-amd64/bin/java --enable-native-access=ALL-UNNAMED -Dbedrock.maxDecompressedBytes=268435456 -cp "$B/out:$(cat $B/cp.txt)" Bot 19132 $B/logs/$1 $B/control > $B/logs/$1.out 2>&1
