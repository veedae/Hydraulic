#!/bin/bash
# run.sh <jar> <limit ms>
S=/tmp/hydraulic-work; J=/usr/lib/jvm/java-25-openjdk-amd64/bin; CP=$(cat $S/tools/scan/cp.txt); export _JAVA_OPTIONS= JAVA_TOOL_OPTIONS=
$J/javac -nowarn -d $S/tools/hang/out -cp "$CP" $S/tools/hang/Hang.java 2>&1 | grep -A3 "error"
cd $S/tools/hang && $J/java -Xmx9G -cp "$S/tools/hang/out:$CP" Hang "$@" 2>&1 | grep -v "WARN\|Picked"
