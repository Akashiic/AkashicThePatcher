#!/usr/bin/env bash
# Build beta.65 from beta.64 and run its gates (Java 21, -Xverify:all).
#   check.sh <jdk21> <fetch_build_libs.sh dir> <forgePatches jar> <unimixins jar> <beta.64 jar> <unused output jar> [GTNHLib jar]
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
jdk21=${1:?provide a Java 21 JDK directory}
libs=${2:?provide the tools/ci/fetch_build_libs.sh output directory}
forge_patches=${3:?provide lwjgl3ify-3.1.2-forgePatches.jar}
unimixins=${4:?provide +unimixins-all-1.7.10-0.3.1.jar}
base=${5:?provide the beta.64 Akashic-ThePatcher JAR}
out=${6:?provide an unused output JAR path}
gtnhlib=${7:-}
work=$(mktemp -d)
trap 'rm -rf "${work:?}"' EXIT

for jar in "$out" "$work/again.jar"; do
    python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --base "$base" --out "$jar" \
        --forge-patches "$forge_patches" --unimixins "$unimixins"
done
cmp "$out" "$work/again.jar"
echo "BETA65_DETERMINISTIC PASS"

# Exact delta against beta.64 and Java 8 bytecode.
python3 - "$base" "$out" <<'PY'
import json
import struct
import sys
from zipfile import ZipFile

VAULT = "com/akashic/thepatcher/module/startupspeed/ClassVault"
with ZipFile(sys.argv[1]) as base, ZipFile(sys.argv[2]) as patched:
    assert patched.testzip() is None
    names = base.namelist()
    assert patched.namelist() == names
    changed = {name for name in names if base.read(name) != patched.read(name)}
    expected = {"META-INF/MANIFEST.MF", "mcmod.info", "com/akashic/thepatcher/AkashicThePatcherMod.class", VAULT + ".class"}
    assert expected <= changed
    assert all(name in expected or name.startswith(VAULT + "$") for name in changed), changed
    for name in names:
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.65"]
    assert b"Implementation-Version: 1.1.0-beta.65" in patched.read("META-INF/MANIFEST.MF")
print("BETA65_DELTA PASS entries=%d changed=%d" % (len(names), len(changed)))
PY

# The name the vault looks for is the one GTNHLib uses.
if [ -n "$gtnhlib" ]; then
    unzip -l "$gtnhlib" com/gtnewhorizon/gtnhlib/eventbus/EventBusSubscriber.class > /dev/null
    echo "BETA65_REAL_GTNHLIB PASS"
fi

rest="$libs/launchwrapper-1.12.jar:$libs/asm-9.7.jar:$libs/asm-tree-9.7.jar:$forge_patches:$unimixins"
"$jdk21/bin/javac" -nowarn -cp "$out:$rest" -d "$work/gate" $(find "$project/test" -name '*.java')
"$jdk21/bin/java" -Xverify:all -cp "$work/gate:$base:$rest" NotedGate bug
"$jdk21/bin/java" -Xverify:all -cp "$work/gate:$out:$rest" NotedGate fixed
echo "BETA65_GATES PASS"
