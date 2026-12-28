#!/usr/bin/env bash
# Build beta.74 from beta.73 and run its gates on Java 8 and Java 21 (-Xverify:all).
#   check.sh <jdk8> <jdk21> <fetch_build_libs.sh dir> <beta.73 jar> <unused output jar>
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
jdk8=${1:?provide a Java 8 JDK directory}
jdk21=${2:?provide a Java 21 JDK directory}
libs=${3:?provide the tools/ci/fetch_build_libs.sh output directory}
base=${4:?provide the beta.73 Akashic-ThePatcher JAR}
out=${5:?provide an unused output JAR path}
# The gates run in the work directory (log4j writes a logs folder there), so the paths must be absolute.
libs=$(realpath "$libs")
base=$(realpath "$base")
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
echo "BETA74_DETERMINISTIC PASS"

# Exact delta against beta.73: the version, two replaced classes and one that moved; four new ones.
python3 - "$base" "$out" <<'PY'
import json
import struct
import sys
from zipfile import ZipFile

with ZipFile(sys.argv[1]) as base, ZipFile(sys.argv[2]) as patched:
    assert patched.testzip() is None
    inherited, now = set(base.namelist()), set(patched.namelist())
    module = "com/akashic/thepatcher/module/framecost/"
    assert inherited - now == {module + "PipeContents$Shape.class"}
    assert now - inherited == {module + name + ".class" for name in ("FaceStates", "PipeMeshes", "PipeMeshes$1", "PipeMeshes$Shape")}
    assert {name for name in inherited & now if base.read(name) != patched.read(name)} == {
        "META-INF/MANIFEST.MF", "mcmod.info", "com/akashic/thepatcher/AkashicThePatcherMod.class",
        module + "DrawStates.class", module + "PipeContents.class",
    }
    for name in patched.namelist():
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.74"]
    assert b"Implementation-Version: 1.1.0-beta.74" in patched.read("META-INF/MANIFEST.MF")
print("BETA74_DELTA PASS entries=%d" % len(patched.namelist()))
PY

# The real EventBus and its listeners come from the Forge development JAR, where they have their names.
unzip -q "$work/forge-userdev.jar" binaries.jar -d "$work"
unzip -q "$work/binaries.jar" 'cpw/*' -d "$work/forge"
# Unpacked, because the LWJGL JAR is sealed and the gate has its own GL11 in front of it.
unzip -q "$libs/lwjgl-2.9.1.jar" 'org/*' -d "$work/lwjgl"
classpath="$work/forge:$libs/asm-9.7.jar:$libs/asm-tree-9.7.jar:$libs/launchwrapper-1.12.jar:$libs/log4j-api.jar:$libs/log4j-core.jar"
classpath="$classpath:$libs/gtnhlib-0.11.54.jar:$work/lwjgl:$libs/joml-1.10.5.jar:$libs/fastutil-core-8.5.12.jar"
classpath="$classpath:$libs/guava-17.0.jar:$libs/jopt-simple-4.5.jar:$work/commons-lang3.jar:$work/minecraft-srg.jar:$out"
beta68="$project/../Akashic-ThePatcher-1.1.0-beta.68-FrameCost"
beta69="$project/../Akashic-ThePatcher-1.1.0-beta.69-RestoredFaces"

# Without Angelica: the new JAR runs, and the old one stops as it did for the player.
mkdir -p "$work/without" "$work/gate"
find "$beta68/stubs/"{codechicken,mekanism,net/minecraftforge/common,net/minecraftforge/fluids} -name '*.java' -print0 |
    xargs -0 "$jdk8/bin/javac" -proc:none -nowarn -XDignore.symbol.file -encoding UTF-8 -cp "$classpath" -d "$work/without" \
        "$project/test/NoAngelicaGate.java"

# With Angelica: the gates of beta.68 and beta.69 run again, on the new classes, with their fixtures.
with="$classpath:$libs/angelica-2.2.57.jar"
{ find "$beta69/test/fixtures" -name '*.java' -print0
    find "$beta68/test/fixtures" -name '*.java' ! -name TesrMeshCache.java -print0
    find "$beta68/stubs/"{journeymap,codechicken,mekanism,net/minecraftforge/common,net/minecraftforge/fluids} -name '*.java' ! -name RenderPartTransmitter.java \
        ! -name ColourRGBA.java -print0; } |
    xargs -0 "$jdk8/bin/javac" -proc:none -nowarn -XDignore.symbol.file -encoding UTF-8 -cp "$with" -d "$work/gate" \
        "$beta68/test/FrameCostGate.java" "$beta69/test/RestoredFacesGate.java"
for java in "$jdk8" "$jdk21"; do
    (cd "$work" && "$java/bin/java" -Xverify:all -cp "$work/without:$classpath" NoAngelicaGate "$out" new)
    (cd "$work" && "$java/bin/java" -Xverify:all -cp "$work/without:${classpath/"$out"/"$base"}" NoAngelicaGate "$base" old)
    (cd "$work" && "$java/bin/java" -Xverify:all -cp "$work/gate:$with" FrameCostGate)
    (cd "$work" && "$java/bin/java" -Xverify:all -cp "$work/gate:$with" RestoredFacesGate \
        "$libs/angelica-2.2.57.jar" "$work/minecraft-srg.jar")
done
echo "BETA74_GATES PASS"
