#!/usr/bin/env bash
# Build beta.70 from beta.69 and run its gates on Java 8 and Java 21 (-Xverify:all).
#   check.sh <jdk8> <jdk21> <fetch_build_libs.sh dir> <beta.69 jar> <unused output jar>
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
jdk8=${1:?provide a Java 8 JDK directory}
jdk21=${2:?provide a Java 21 JDK directory}
libs=${3:?provide the tools/ci/fetch_build_libs.sh output directory}
base=${4:?provide the beta.69 Akashic-ThePatcher JAR}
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
soundsystem.jar 2882d64550240dd0c026724da664d9f97ef205c91d6a85273d10790d88608f34 https://libraries.minecraft.net/com/paulscode/soundsystem/20120107/soundsystem-20120107.jar
librarylwjglopenal.jar 107d11509f6af59b8c2ba23df828bc5d3c4e067b58f3d858c7deb90ca5308f84 https://libraries.minecraft.net/com/paulscode/librarylwjglopenal/20100824/librarylwjglopenal-20100824.jar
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
echo "BETA70_DETERMINISTIC PASS"

# Exact delta against beta.69: the version and the loading plugin; everything else is new.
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
    }, changed
    added = set(patched.namelist()) - inherited
    module = "com/akashic/thepatcher/module/stalls/"
    assert all(name.startswith(module) and name.endswith(".class") for name in added), added
    assert {name[len(module):].split("$")[0].replace(".class", "") for name in added} == {
        "StallTransformer", "SoundOpens", "RecipeIndex", "FieldLookups", "NearestPylons", "PillarScans"}
    for name in patched.namelist():
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.70"]
    assert b"Implementation-Version: 1.1.0-beta.70" in patched.read("META-INF/MANIFEST.MF")
print("BETA70_DELTA PASS entries=%d" % len(patched.namelist()))
PY

mkdir -p "$work/gate" "$work/lwjgl"
# LWJGL is unpacked, because its JAR is sealed and the gate has its own AL.
unzip -q "$libs/lwjgl-2.9.1.jar" 'org/*' -d "$work/lwjgl"
classpath="$work/soundsystem.jar:$work/librarylwjglopenal.jar:$work/lwjgl:$libs/asm-9.7.jar:$libs/asm-tree-9.7.jar"
classpath="$classpath:$libs/launchwrapper-1.12.jar:$libs/log4j-api.jar:$libs/log4j-core.jar:$libs/guava-17.0.jar"
classpath="$classpath:$libs/jopt-simple-4.5.jar:$work/commons-lang3.jar:$work/minecraft-srg.jar:$out"
find "$project/test/fixtures" -name '*.java' -print0 |
    xargs -0 "$jdk8/bin/javac" -proc:none -nowarn -XDignore.symbol.file -encoding UTF-8 -cp "$classpath" -d "$work/gate" \
        "$project/test/ShorterStallsGate.java"
for java in "$jdk8" "$jdk21"; do
    (cd "$work" && "$java/bin/java" -Xverify:all -cp "$work/gate:$classpath" ShorterStallsGate)
done
echo "BETA70_GATES PASS"
