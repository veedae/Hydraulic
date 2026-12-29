#!/bin/bash
# Builds the NeoForge jar and copies it to the server harness.
cd /home/user/Hydraulic && export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
./gradlew :neoforge:mergeShadowAndJarJar --console=plain 2>&1 | grep -E "error:|FAILED|BUILD" -A4
cp neoforge/build/libs/hydraulic-neoforge.jar /tmp/hydraulic-work/server/
