#!/bin/bash
# serve.sh <run>: starts a pack that the Bedrock test client can join, until <run>/STOP exists
S=/tmp/hydraulic-work; R=$S/runs/$1; rm -f $R/STOP $R/COMMANDS $R/AUDIT
BOT=1 HOLD=1500 LIMIT=900 JVM="-Dlog4j2.configurationFile=$S/tools/log4j2-debug.xml -Dlog4j.configurationFile=$S/tools/log4j2-debug.xml" python3 -I $S/tools/run_server.py $R $S/server/hydraulic.jar > $R/serve.out 2>&1
