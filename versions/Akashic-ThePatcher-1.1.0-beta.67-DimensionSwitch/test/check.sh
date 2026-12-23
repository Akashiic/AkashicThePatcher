#!/usr/bin/env bash
# Build beta.67 from beta.66 and run its gates on Java 8 and Java 21 (-Xverify:all).
#   check.sh <jdk8> <jdk21> <fetch_build_libs.sh dir> <beta.66 jar> <unused output jar>
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
jdk8=${1:?provide a Java 8 JDK directory}
jdk21=${2:?provide a Java 21 JDK directory}
libs=${3:?provide the tools/ci/fetch_build_libs.sh output directory}
base=${4:?provide the beta.66 Akashic-ThePatcher JAR}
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
LIST
unzip -p "$work/forge-userdev.jar" conf/packaged.srg > "$work/forge.srg"
"$jdk21/bin/java" -jar "$work/specialsource.jar" --quiet -i "$work/minecraft.jar" \
    -o "$work/minecraft-srg.jar" -m "$work/forge.srg"

for target in "$out" "$work/again.jar"; do
    python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --minecraft-srg "$work/minecraft-srg.jar" \
        --base "$base" --out "$target"
done
cmp "$out" "$work/again.jar"
echo "BETA67_DETERMINISTIC PASS"

# Exact delta against beta.66: four entries changed; one Mixin config and the classes of two packages added.
python3 - "$base" "$out" <<'PY'
import json
import struct
import sys
from zipfile import ZipFile

with ZipFile(sys.argv[1]) as base, ZipFile(sys.argv[2]) as patched:
    assert patched.testzip() is None
    inherited = set(base.namelist())
    assert {name for name in inherited if base.read(name) != patched.read(name)} == {
        "META-INF/MANIFEST.MF", "mcmod.info", "com/akashic/thepatcher/AkashicThePatcherMod.class",
        "com/akashic/thepatcher/module/startupspeed/StartupWaitTransformer.class",
    }
    added = set(patched.namelist()) - inherited
    config = json.loads(patched.read("mixins.akashicdimensionswitch.json"))
    mixins = {"dev/akashic/dimensionswitch/mixins/%s.class" % name for name in config["client"] + config["mixins"]}
    assert config["mixins"] == ["MixinCommandTimeFlag"] and "server" not in config, "one mixin for both sides"
    assert mixins == {name for name in added if name.startswith("dev/")}, "every mixin is listed"
    assert all(name.startswith("com/akashic/thepatcher/module/dimensionswitch/") for name in
               added - mixins - {"mixins.akashicdimensionswitch.json"}), "nothing else added"
    assert not any(name.startswith("com/falsepattern/") for name in patched.namelist()), "no stub in the JAR"
    for name in patched.namelist():
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.67"]
    assert b"Implementation-Version: 1.1.0-beta.67" in patched.read("META-INF/MANIFEST.MF")
print("BETA67_DELTA PASS entries=%d" % len(patched.namelist()))
PY

classpath="$libs/asm-9.7.jar:$libs/asm-tree-9.7.jar:$libs/asm-analysis-9.7.jar:$libs/asm-util-9.7.jar:$libs/asm-commons-9.7.jar"
classpath="$classpath:$libs/+unimixins-all-1.7.10-0.3.1.jar:$libs/launchwrapper-1.12.jar:$libs/log4j-api.jar:$libs/log4j-core.jar"
classpath="$classpath:$libs/guava-17.0.jar:$libs/jopt-simple-4.5.jar:$work/minecraft-srg.jar:$out"
mkdir -p "$work/gate"
find "$project/test/fixtures" -name '*.java' -print0 | xargs -0 "$jdk8/bin/javac" -proc:none -nowarn -cp "$classpath" -d "$work/gate" \
    "$project/test/DimensionSwitchGate.java"
for java in "$jdk8" "$jdk21"; do
    for side in CLIENT SERVER; do
        (cd "$work" && "$java/bin/java" -Xverify:all "-Dgate.side=$side" -cp "$work/gate:$classpath" DimensionSwitchGate "$out" "$side")
    done
done
echo "BETA67_GATES PASS"
