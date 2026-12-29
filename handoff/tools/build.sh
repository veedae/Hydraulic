#!/bin/bash
# Builds the Fabric jar and copies it to the server harness.
cd /home/user/Hydraulic && export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
./gradlew :fabric:mergeShadowAndJarJar "$@" --console=plain > /tmp/hydraulic-work/build.log 2>&1; r=$?
grep -E "error:|FAILED|BUILD|warning: \[(removal|deprecation)" /tmp/hydraulic-work/build.log | head -40
[ $r = 0 ] && cp fabric/build/libs/hydraulic-fabric.jar /tmp/hydraulic-work/server/hydraulic.jar
exit $r
