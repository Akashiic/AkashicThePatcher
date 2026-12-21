#!/usr/bin/env bash
# Build beta.56 from beta.55 and run its gates on Java 8 and Java 21 (-Xverify:all).
#   check.sh <jdk8> <jdk21> <fetch_build_libs.sh dir> <beta.55 jar> <unused output jar>
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
jdk8=${1:?provide a Java 8 JDK directory}
jdk21=${2:?provide a Java 21 JDK directory}
libs=${3:?provide the tools/ci/fetch_build_libs.sh output directory}
base=${4:?provide the beta.55 Akashic-ThePatcher JAR}
out=${5:?provide an unused output JAR path}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --base "$base" --out "$out"
python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --base "$base" --out "$work/again.jar"
cmp "$out" "$work/again.jar"
echo "BETA56_DETERMINISTIC PASS"

# Exact delta against beta.55: five entries changed, three classes added, everything else byte-identical.
python3 - "$base" "$out" <<'PY'
import json
import struct
import sys
from zipfile import ZipFile

with ZipFile(sys.argv[1]) as base, ZipFile(sys.argv[2]) as patched:
    assert patched.testzip() is None
    inherited = set(base.namelist())
    assert inherited <= set(patched.namelist())
    assert {name for name in inherited if base.read(name) != patched.read(name)} == {
        "META-INF/MANIFEST.MF", "mcmod.info",
        "com/akashic/thepatcher/AkashicThePatcherMod.class",
        "com/akashic/thepatcher/core/AkashicThePatcherLoadingPlugin.class",
        "dev/akashic/asynciconcompat/cache/StitchLayoutCache.class",
    }
    added = set(patched.namelist()) - inherited
    assert added == {
        "com/akashic/thepatcher/module/java21/StitchCacheJavaGuard.class",
        "com/akashic/thepatcher/module/java21/JourneyMapBooleanOps.class",
        "com/akashic/thepatcher/module/java21/JourneyMapBooleanOpsTransformer.class",
    }, added
    for name in patched.namelist():
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.56"]
    assert b"Implementation-Version: 1.1.0-beta.56" in patched.read("META-INF/MANIFEST.MF")
print("BETA56_DELTA PASS entries=%d" % len(patched.namelist()))
PY

# Bytecode shape: the plugin registers the JourneyMap transformer right after ChromaShadowGuard; isEnabled starts with
# the Java guard. The rest of both methods is unchanged.
"$jdk21/bin/javap" -c -p -cp "$base" com.akashic.thepatcher.core.AkashicThePatcherLoadingPlugin > "$work/plugin-55.txt"
"$jdk21/bin/javap" -c -p -cp "$out" com.akashic.thepatcher.core.AkashicThePatcherLoadingPlugin > "$work/plugin-56.txt"
"$jdk21/bin/javap" -c -p -cp "$base" dev.akashic.asynciconcompat.cache.StitchLayoutCache > "$work/stitch-55.txt"
"$jdk21/bin/javap" -c -p -cp "$out" dev.akashic.asynciconcompat.cache.StitchLayoutCache > "$work/stitch-56.txt"
python3 - "$work" <<'PY'
import re
import sys

def ops(path):
    # Instructions without offsets and constant-pool indexes: "invokestatic Method a/B.c:()V".
    out = []
    for line in open(path, encoding="utf-8"):
        m = re.match(r"\s+\d+: (\w+)\s*(?:[#\d, ]*)?(?://\s*(.*))?$", line.rstrip())
        out.append(m.group(1) + " " + (m.group(2) or "") if m else line.strip())
    return [re.sub(r"\b(goto|if\w*)\s+\d+", r"\1", o) for o in out]

work = sys.argv[1]
p55, p56 = ops(work + "/plugin-55.txt"), ops(work + "/plugin-56.txt")
reg = "invokestatic Method com/akashic/thepatcher/module/java21/JourneyMapBooleanOpsTransformer.register:(Ljava/util/List;)V"
chroma = "invokestatic Method com/akashic/thepatcher/module/chromashadow/ChromaShadowGuardTransformer.register:(Ljava/util/List;)V"
i = p56.index(reg)
assert p56[i - 2] == chroma and p56[i - 1].startswith("aload"), p56[i - 3:i + 1]
assert p56[:i - 1] + p56[i + 1:] == p55, "plugin differs beyond the register call"
s55, s56 = ops(work + "/stitch-55.txt"), ops(work + "/stitch-56.txt")
guard = ["invokestatic Method com/akashic/thepatcher/module/java21/StitchCacheJavaGuard.blocked:()Z", "ifeq ",
         "iconst_0 ", "ireturn "]
j = s56.index(guard[0])
assert s56[j:j + 4] == guard, s56[j:j + 4]
assert s56[:j] + s56[j + 4:] == s55, "StitchLayoutCache differs beyond the guard"
print("BETA56_BYTECODE PASS")
PY

# Runtime gates on both JVMs, with the JVM verifier on every class.
stubs="$project/test"
classpath="$work/gate:$out:$libs/launchwrapper-1.12.jar:$libs/asm-9.7.jar:$libs/asm-tree-9.7.jar:$libs/asm-analysis-9.7.jar:$libs/log4j-api.jar:$work/mc"
mkdir -p "$work/dfu-old" "$work/dfu-new" "$work/journeymap" "$work/gate" "$work/mc"
"$jdk8/bin/javac" -nowarn -source 8 -target 8 -d "$work/mc" $(find "$stubs/mc-stubs" -name '*.java')
"$jdk8/bin/javac" -nowarn -source 8 -target 8 -d "$work/dfu-old" $(find "$stubs/dfu-old" -name '*.java')
"$jdk8/bin/javac" -nowarn -source 8 -target 8 -d "$work/dfu-new" $(find "$stubs/dfu-new" -name '*.java')
"$jdk8/bin/javac" -nowarn -source 8 -target 8 -cp "$work/dfu-old" -d "$work/journeymap" $(find "$stubs/journeymap" -name '*.java')
"$jdk8/bin/javac" -nowarn -source 8 -target 8 -cp "$classpath" -d "$work/gate" "$stubs/Beta56Gate.java"
for jdk in "$jdk8" "$jdk21"; do
    java="$jdk/bin/java -Xverify:all -cp $classpath"
    if "$jdk/bin/java" -version 2>&1 | grep -q '"1\.8'; then
        $java Beta56Gate stitch "$out" true
        $java -Dakashic.stitchLayoutCache=false Beta56Gate stitch "$out" false
    else
        $java Beta56Gate stitch "$out" false
        $java -Dakashic.stitchCacheJavaGuard.disable=true Beta56Gate stitch "$out" true
        $java -Dakashic.stitchCacheJavaGuard.disable=true -Dakashic.stitchLayoutCache=false Beta56Gate stitch "$out" false
    fi
    $java Beta56Gate journeymap "$work/dfu-old" "$work/dfu-new" "$work/journeymap"
done
echo "BETA56_GATES PASS"
