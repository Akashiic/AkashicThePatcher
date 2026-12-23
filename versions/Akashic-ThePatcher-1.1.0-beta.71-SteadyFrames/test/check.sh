#!/usr/bin/env bash
# Build beta.71 from beta.70 and run its gates on Java 8 and Java 21 (-Xverify:all).
#   check.sh <jdk8> <jdk21> <fetch_build_libs.sh dir> <beta.70 jar> <unused output jar>
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
jdk8=${1:?provide a Java 8 JDK directory}
jdk21=${2:?provide a Java 21 JDK directory}
libs=${3:?provide the tools/ci/fetch_build_libs.sh output directory}
base=${4:?provide the beta.70 Akashic-ThePatcher JAR}
out=${5:?provide an unused output JAR path}
# The gates run in the work directory (log4j writes a logs folder there), so the paths must be absolute.
libs=$(realpath "$libs")
out=$(realpath -m "$out")
work=$(mktemp -d)
trap 'rm -rf "${work:?}"' EXIT

while read -r filename checksum url; do
    # Maven Central answers 429 to busy CI addresses: try its Google mirror next (any other URL gets a second round).
    for source in "$url" "${url/repo.maven.apache.org/maven-central.storage-download.googleapis.com}"; do
        curl --fail --silent --show-error --location --retry 3 "$source" -o "$work/$filename" && break
    done
    echo "$checksum  $work/$filename" | sha256sum -c --quiet
done <<LIST
minecraft.jar a4fc2284657544e0f4bcc964f927c2fda3e3a205178ed1d5d58883aaf9780cce https://launcher.mojang.com/v1/objects/e80d9b3bf5085002218d4be59e668bac718abbc6/client.jar
forge-userdev.jar 6ed364c0defdb481a41ef2d99c02d382f16fc42a6ea0ea1c2b849848d8466e91 https://maven.minecraftforge.net/net/minecraftforge/forge/1.7.10-10.13.4.1614-1.7.10/forge-1.7.10-10.13.4.1614-1.7.10-userdev.jar
specialsource.jar e2cab24b1c12400ad73b15972bb21e4273a0dc7081c8b3c136ddfdd824c78518 https://repo.maven.apache.org/maven2/net/md-5/SpecialSource/1.11.4/SpecialSource-1.11.4-shaded.jar
commons-lang3.jar 131f0519a8e4602e47cf024bfd7e0834bcf5592a7207f9a2fdb711d4f5afc166 https://libraries.minecraft.net/org/apache/commons/commons-lang3/3.1/commons-lang3-3.1.jar
LIST
unzip -p "$work/forge-userdev.jar" conf/packaged.srg > "$work/forge.srg"
"$jdk21/bin/java" -jar "$work/specialsource.jar" --quiet -i "$work/minecraft.jar" \
    -o "$work/minecraft-srg.jar" -m "$work/forge.srg"

for target in "$out" "$work/again.jar"; do
    python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --minecraft-srg "$work/minecraft-srg.jar" \
        --base "$base" --out "$target"
done
cmp "$out" "$work/again.jar"
echo "BETA71_DETERMINISTIC PASS"

# Exact delta against beta.70: the version, the loading plugin, the list of mixin files and four classes made again.
python3 - "$base" "$out" <<'PY'
import json
import struct
import sys
from zipfile import ZipFile

with ZipFile(sys.argv[1]) as base, ZipFile(sys.argv[2]) as patched:
    assert patched.testzip() is None
    inherited = set(base.namelist())
    changed = {name for name in inherited if base.read(name) != patched.read(name)}
    assert changed == {
        "META-INF/MANIFEST.MF", "mcmod.info", "com/akashic/thepatcher/AkashicThePatcherMod.class",
        "com/akashic/thepatcher/core/AkashicThePatcherLoadingPlugin.class",
        "com/akashic/thepatcher/module/dimensionswitch/ChunkPacing.class",
        "com/akashic/thepatcher/module/worldentry/WorldEntryWarmup.class",
        "com/akashic/thepatcher/module/sampler/LwjglColorCapabilityProbe.class",
        "dev/akashic/dimensionswitch/mixins/MixinNetworkManagerPacing.class",
    }, changed
    added = set(patched.namelist()) - inherited
    module = "com/akashic/thepatcher/module/steady/"
    quiet = "com/akashic/thepatcher/module/threads/"
    threads = {name for name in added if name.startswith(quiet)}
    assert {name[len(quiet):].split("$")[0].replace(".class", "") for name in threads} == {
        "BlockNames", "ChunkNotes", "CubePoints", "EventQuestions", "HorizonTickers", "MapColors", "PumpSources", "QuietTransformer",
        "Shortcuts", "SkillIndex"}, threads
    added -= threads
    others = {"mixins.akashicsteadyframes.json", "dev/akashic/steady/mixins/MixinMinecraftPacing.class",
              "dev/akashic/steady/mixins/MixinCraftingManagerLooks.class", "dev/akashic/steady/mixins/MixinGameRulesValue.class",
              "dev/akashic/steady/mixins/MixinEntityTameableOwner.class", "dev/akashic/steady/mixins/MixinWorldKeepsPlayers.class"}
    assert others < added, added
    assert all(name.startswith(module) and name.endswith(".class") for name in added - others), added
    assert {name[len(module):].split("$")[0].replace(".class", "") for name in added - others} == {
        "AstralBarriers", "FrameBudget", "MapPictures", "PacketEnds", "PlayersStay", "RecipeLooks", "ScreenCameras", "ShaderVariants", "SteadyFrames", "SteadyTransformer", "Sweep", "TaskPacing", "TickPacing",
        "WebLookups", "WorldNoise"}
    for name in patched.namelist():
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.71"]
    assert b"Implementation-Version: 1.1.0-beta.71" in patched.read("META-INF/MANIFEST.MF")
print("BETA71_DELTA PASS entries=%d" % len(patched.namelist()))
PY

mkdir -p "$work/gate"
classpath="$libs/asm-9.7.jar:$libs/asm-tree-9.7.jar:$libs/launchwrapper-1.12.jar:$libs/log4j-api.jar:$libs/log4j-core.jar"
classpath="$classpath:$libs/guava-17.0.jar:$libs/jopt-simple-4.5.jar:$work/commons-lang3.jar:$work/minecraft-srg.jar:$out:$libs/angelica-2.2.57.jar"
find "$project/test/fixtures" -name '*.java' -print0 |
    xargs -0 "$jdk8/bin/javac" -proc:none -nowarn -XDignore.symbol.file -encoding UTF-8 -cp "$classpath" -d "$work/gate" \
        "$project/test/SteadyFramesGate.java"
for java in "$jdk8" "$jdk21"; do
    (cd "$work" && "$java/bin/java" -Xverify:all -cp "$work/gate:$classpath" SteadyFramesGate)
done

mkdir -p "$work/quiet" "$work/lwjgl"
# LWJGL is unpacked, because its JAR is sealed and the gate has its own GL11.
unzip -q "$libs/lwjgl-2.9.1.jar" 'org/*' -d "$work/lwjgl"
classpath="$libs/asm-9.7.jar:$libs/asm-tree-9.7.jar:$libs/launchwrapper-1.12.jar:$libs/log4j-api.jar:$libs/log4j-core.jar"
classpath="$classpath:$libs/guava-17.0.jar:$libs/jopt-simple-4.5.jar:$work/commons-lang3.jar:$work/lwjgl:$work/minecraft-srg.jar:$out"
find "$project/test/quiet-fixtures" -name '*.java' -print0 |
    xargs -0 "$jdk8/bin/javac" -proc:none -nowarn -XDignore.symbol.file -encoding UTF-8 -cp "$classpath" -d "$work/quiet" \
        "$project/test/QuietThreadsGate.java"
for java in "$jdk8" "$jdk21"; do
    (cd "$work" && "$java/bin/java" -Xverify:all -cp "$work/quiet:$classpath" QuietThreadsGate)
done
echo "BETA71_GATES PASS"
