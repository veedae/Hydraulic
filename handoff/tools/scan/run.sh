#!/bin/bash
# run.sh <folder of jars> [mod id regex]
S=/tmp/hydraulic-work; J=/usr/lib/jvm/java-25-openjdk-amd64/bin; CP=$(cat $S/tools/scan/cp.txt); export _JAVA_OPTIONS= JAVA_TOOL_OPTIONS=
$J/javac -nowarn -d $S/tools/scan/out -cp "$CP" $S/tools/scan/src/org/geysermc/hydraulic/entity/ScanMods.java 2>&1 | grep -A3 "error:"
cd $S/tools/scan && $J/java -Xmx9G -cp "$S/tools/scan/out:$CP" org.geysermc.hydraulic.entity.ScanMods "$@"
