#!/bin/bash
# run.sh <run> <mod jar glob>: prints the particle registrations Conduit finds in a mod
S=/tmp/hydraulic-work; J=/usr/lib/jvm/java-25-openjdk-amd64/bin; CP=$(cat $S/tools/scan/cp.txt); export _JAVA_OPTIONS= JAVA_TOOL_OPTIONS=
cd $S/tools/parts && $J/java -Xmx6G -cp "$S/tools/parts/out:$CP" Parts $S/runs/$1/mods/$2 $(ls $S/runs/$1/mods/*.jar | grep -v "/$(basename $S/runs/$1/mods/$2)") 2>&1 | grep -v "WARN\|Picked"
