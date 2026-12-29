#!/bin/bash
# dec.sh <jar> <name> <class path glob>... : decompiles classes of a mod into $S/dec/<name>/out
S=/tmp/hydraulic-work; export PATH=/usr/lib/jvm/java-25-openjdk-amd64/bin:$PATH
jar=$1; d=$S/dec/$2; shift 2; mkdir -p $d/in $d/out; unzip -qo "$jar" "$@" -d $d/in; java -jar $S/server/vineflower.jar -log=ERROR $d/in $d/out > $d/log 2>&1; find $d/out -name "*.java"
