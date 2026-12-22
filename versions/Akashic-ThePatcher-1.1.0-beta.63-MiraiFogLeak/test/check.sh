#!/usr/bin/env bash
# Build beta.63 from beta.62 and run its gates on Java 8 and Java 21 (-Xverify:all).
#   check.sh <jdk8> <jdk21> <fetch_build_libs.sh dir> <beta.62 jar> <unused output jar> [Mirai jar]
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
jdk8=${1:?provide a Java 8 JDK directory}
jdk21=${2:?provide a Java 21 JDK directory}
libs=${3:?provide the tools/ci/fetch_build_libs.sh output directory}
base=${4:?provide the beta.62 Akashic-ThePatcher JAR}
out=${5:?provide an unused output JAR path}
mirai=${6:-}
work=$(mktemp -d)
trap 'rm -rf "${work:?}"' EXIT

python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --base "$base" --out "$out"
python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --base "$base" --out "$work/again.jar"
cmp "$out" "$work/again.jar"
echo "BETA63_DETERMINISTIC PASS"

# Exact delta against beta.62: four entries changed, one class added.
python3 - "$base" "$out" <<'PY'
import json
import struct
import sys
from zipfile import ZipFile

with ZipFile(sys.argv[1]) as base, ZipFile(sys.argv[2]) as patched:
    assert patched.testzip() is None
    inherited = set(base.namelist())
    assert {name for name in inherited if base.read(name) != patched.read(name)} == {
        "META-INF/MANIFEST.MF", "mcmod.info",
        "com/akashic/thepatcher/AkashicThePatcherMod.class",
        "com/akashic/thepatcher/core/AkashicThePatcherLoadingPlugin.class",
    }
    assert set(patched.namelist()) - inherited == {"com/akashic/thepatcher/module/mirai/MiraiFogLeakTransformer.class"}
    for name in patched.namelist():
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.63"]
    assert b"Implementation-Version: 1.1.0-beta.63" in patched.read("META-INF/MANIFEST.MF")
print("BETA63_DELTA PASS entries=%d" % len(patched.namelist()))
PY

# The plugin differs from beta.62's only by the register call.
"$jdk21/bin/javap" -c -p -cp "$base" com.akashic.thepatcher.core.AkashicThePatcherLoadingPlugin > "$work/plugin-62.txt"
"$jdk21/bin/javap" -c -p -cp "$out" com.akashic.thepatcher.core.AkashicThePatcherLoadingPlugin > "$work/plugin-63.txt"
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

old, new = ops(sys.argv[1] + "/plugin-62.txt"), ops(sys.argv[1] + "/plugin-63.txt")
i = new.index("invokestatic Method com/akashic/thepatcher/module/mirai/MiraiFogLeakTransformer.register:(Ljava/util/List;)V")
assert new[i - 1].startswith("aload"), new[i - 1]
assert new[:i - 1] + new[i + 1:] == old, "plugin differs beyond the register call"
print("BETA63_BYTECODE PASS")
PY

mkdir -p "$work/shapes" "$work/gate"
runtime="$out:$libs/launchwrapper-1.12.jar:$libs/log4j-api.jar"
"$jdk21/bin/javac" --release 8 -nowarn -d "$work/shapes" $(find "$project/test/mirai-shape" -name '*.java')
"$jdk21/bin/javac" --release 8 -nowarn -cp "$runtime" -d "$work/gate" "$project/test/FogLeakGate.java"
# ASM 5 on Java 8 (LaunchWrapper), ASM 9 on Java 21 (RetroFuturaBootstrap).
"$jdk8/bin/java" -Xverify:all -cp "$work/gate:$runtime:$libs/asm-all-5.0.3.jar" FogLeakGate "$work/shapes/" ${mirai:+"$mirai"}
"$jdk21/bin/java" -Xverify:all -cp "$work/gate:$runtime:$libs/asm-9.7.jar:$libs/asm-tree-9.7.jar:$libs/asm-analysis-9.7.jar" \
    FogLeakGate "$work/shapes/" ${mirai:+"$mirai"}
echo "BETA63_GATES PASS"
