#!/bin/bash
# run.sh <jar> <limit ms>
S=/tmp/hydraulic-work; J=/usr/lib/jvm/java-25-openjdk-amd64/bin; CP=$(cat $S/tools/scan/cp.txt); export _JAVA_OPTIONS= JAVA_TOOL_OPTIONS=
$J/javac -nowarn -d $S/tools/hang/out -cp "$CP" $S/tools/hang/Compare.java 2>&1 | grep -A3 "error"
cd $S/tools/hang && $J/java -Xmx6G -Dmisses=true -cp "$S/tools/hang/out:$CP" Compare "$@" 2>&1 | grep -av "WARN\|Picked"
