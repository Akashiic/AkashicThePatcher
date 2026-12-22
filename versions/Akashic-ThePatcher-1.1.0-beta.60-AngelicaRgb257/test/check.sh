#!/usr/bin/env bash
# Build beta.60 from the beta.59 JAR in base/ and run its gates on Java 8 and Java 21 (-Xverify:all).
#   check.sh <jdk8> <jdk21> <fetch_build_libs.sh dir> <unused output jar>
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
jdk8=${1:?provide a Java 8 JDK directory}
jdk21=${2:?provide a Java 21 JDK directory}
libs=${3:?provide the tools/ci/fetch_build_libs.sh output directory}
out=${4:?provide an unused output JAR path}
base="$project/base/!Akashic-ThePatcher-1.1.0-beta.59-ClassVault.jar"
beta44="$project/../Akashic-ThePatcher-1.1.0-beta.44-Angelica240Decoration/test"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --out "$out"
python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --out "$work/again.jar"
cmp "$out" "$work/again.jar"
echo "BETA60_DETERMINISTIC PASS"

# Exact delta against beta.59: seven entries changed, nothing added or removed.
python3 - "$base" "$out" <<'PY'
import json
import struct
import sys
from zipfile import ZipFile

with ZipFile(sys.argv[1]) as base, ZipFile(sys.argv[2]) as patched:
    assert base.namelist() == patched.namelist()
    assert {name for name in base.namelist() if base.read(name) != patched.read(name)} == {
        "META-INF/MANIFEST.MF", "mcmod.info",
        "com/akashic/thepatcher/AkashicThePatcherMod.class",
        "com/akashic/thepatcher/module/rgb/AngelicaDecorationPostProcessor.class",
        "com/akashic/thepatcher/module/rgb/RgbFontBridge.class",
        "com/akashic/thepatcher/module/rgb/RgbFontBridge$1.class",
        "com/akashic/thepatcher/module/rgb/RgbFontBridge$Mode.class",
    }
    for name in patched.namelist():
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.60"]
print("BETA60_DELTA PASS entries=%d" % len(patched.namelist()))
PY

# The real Angelica 2.2.57 has getListMode() in one of the classes the bridge looks in, and not in GLStateManager.
for owner in GLSMDraws GLStateManager; do
    "$jdk21/bin/javap" -cp "$libs/angelica-2.2.57.jar" "com.gtnewhorizons.angelica.glsm.$owner" > "$work/$owner.txt"
done
grep -q "public static int getListMode()" "$work/GLSMDraws.txt"
if grep -q "getListMode()" "$work/GLStateManager.txt"; then
    echo "GLStateManager has getListMode() again" >&2
    exit 1
fi
echo "BETA60_ANGELICA_LAYOUT PASS"

asm="$libs/asm-9.7.jar:$libs/asm-tree-9.7.jar:$libs/asm-analysis-9.7.jar"
common="$asm:$libs/launchwrapper-1.12.jar:$libs/log4j-api.jar:$libs/log4j-core.jar"
mkdir -p "$work/stubs" "$work/gate"
"$jdk8/bin/javac" -nowarn -source 8 -target 8 -cp "$common" -d "$work/stubs" \
    $(find "$beta44/stubs" "$project/test/angelica-stubs" -name '*.java')
"$jdk8/bin/javac" -nowarn -source 8 -target 8 -cp "$out:$work/stubs:$common" -d "$work/gate" \
    "$beta44/DecorationGate.java" "$beta44/PlacementGate.java" "$project/test/RgbModeGate.java"
for jdk in "$jdk8" "$jdk21"; do
    run() { "$jdk/bin/java" -Xverify:all -cp "$work/gate:$1:$work/stubs:$common" "${@:2}"; }
    run "$base" RgbModeGate fallback
    run "$out" RgbModeGate native
    # Whitespace decoration: 2.2.57 is new, 2.2.40 must keep working, a second pass changes nothing.
    for version in 2.2.57 2.2.40; do
        run "$out" DecorationGate "$libs/angelica-$version.jar" "$work/font.class" | tee "$work/log"
        grep -q "changed=true endpointFix=true" "$work/log"
        run "$out" PlacementGate "$work/font.class" 12 46 49 | tee "$work/log"
        grep -q "PLACEMENT PASS" "$work/log"
        run "$out" DecorationGate "$work/font.class" "$work/again.class" | grep "changed=false endpointFix=true"
    done
done
echo "BETA60_GATES PASS"
