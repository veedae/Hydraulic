S=/tmp/hydraulic-work; J=/usr/lib/jvm/java-25-openjdk-amd64/bin; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
cd /home/user/Hydraulic; ./gradlew -q :shared:compileJava 2>&1 | grep -A3 "error:"
CP=$(cat $S/tools/scan/cp.txt); MC=/root/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-merged-deobf/26.3/minecraft-merged-deobf-26.3.jar
$J/javac -nowarn -d $S/tools/layercheck/out -cp "$CP" $S/tools/layercheck/LayerCheck.java 2>&1 | grep -A2 error; $J/java -cp "$S/tools/layercheck/out:$S/copied.jar:$CP" LayerCheck $MC $S/copied.jar shared/build/generated/vanilla-models/hydraulic/vanilla-models.json 2>&1 | grep -v WARN | cut -c1-400 | cat
