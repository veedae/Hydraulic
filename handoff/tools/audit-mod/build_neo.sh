# build_neo.sh: the audit mod against Geyser for NeoForge, as its shaded names differ
S=/tmp/hydraulic-work; cd $S/tools/audit-mod; J=/usr/lib/jvm/java-25-openjdk-amd64/bin
C=$(find ~/.gradle/caches \( -name 'guava-3*-jre.jar' -o -name 'gson-2*.jar' -o -name 'fastutil-8*.jar' -o -name 'datafixerupper*.jar' -o -name 'brigadier*.jar' -o -name 'mergetool-*-api.jar' \) | grep -v sources | tr '\n' ':')
L=$(find $S/dec/gneo/META-INF/jars $S/neo/server/libraries -name '*.jar' | grep -iv "minecraft/server\|neoform\|installer" | tr '\n' ':')
rm -rf outneo; mkdir outneo; $J/javac -nowarn -d outneo -cp "$S/server/geyser-neoforge.jar:/root/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-merged-deobf/26.3/minecraft-merged-deobf-26.3.jar:$C$L" src/audit/AuditMod.java neo/audit/*.java && cp -r neo-meta/* outneo/ && (cd outneo && $J/jar cf $S/server/audit-neoforge.jar .) && ls -la $S/server/audit-neoforge.jar
