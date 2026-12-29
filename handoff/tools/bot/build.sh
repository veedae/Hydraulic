#!/bin/bash
# Compiles the Bedrock test client against the libraries Geyser uses
S=/tmp/hydraulic-work; C=/root/.gradle/caches/modules-2/files-2.1; export PATH=/usr/lib/jvm/java-25-openjdk-amd64/bin:$PATH
unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
CP=$(find $C/org.cloudburstmc* $C/io.netty $C/org.bitbucket.b_c $C/net.raphimc $C/net.lenni0451.commons $C/com.google.code.gson/gson/2.14.0 $C/org.slf4j/slf4j-api/2.0.18 $C/org.checkerframework/checker-qual/4.2.2 -name "*.jar" | grep -v "sources\|osx" | tr '\n' ':')
CP="$CP$(ls $S/tools/bot/lib/*.jar | tr "\n" ":")"; echo "$CP" > $S/tools/bot/cp.txt; javac -nowarn -cp "$CP" -d $S/tools/bot/out $S/tools/bot/src/*.java 2>&1 | grep -A2 "error" | head -40
