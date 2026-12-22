#!/usr/bin/env bash
# Build beta.61 from beta.60 and run its gates on Java 8 and Java 21 (-Xverify:all).
#   check.sh <jdk8> <jdk21> <fetch_build_libs.sh dir> <beta.60 jar> <unused output jar>
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
beta43="$project/../Akashic-ThePatcher-1.1.0-beta.43-HologramFastPath"
jdk8=${1:?provide a Java 8 JDK directory}
jdk21=${2:?provide a Java 21 JDK directory}
libs=${3:?provide the tools/ci/fetch_build_libs.sh output directory}
base=${4:?provide the beta.60 Akashic-ThePatcher JAR}
out=${5:?provide an unused output JAR path}
work=$(mktemp -d)
trap 'rm -rf "${work:?}"' EXIT

python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --base "$base" --out "$out" --mcp-classes "$work/new"
python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --base "$base" --out "$work/again.jar"
cmp "$out" "$work/again.jar"
echo "BETA61_DETERMINISTIC PASS"

# Exact delta against beta.60: four entries changed, nothing added or removed.
python3 - "$base" "$out" <<'PY'
import json
import struct
import sys
from zipfile import ZipFile

with ZipFile(sys.argv[1]) as base, ZipFile(sys.argv[2]) as patched:
    assert patched.testzip() is None
    assert base.namelist() == patched.namelist()
    assert {name for name in base.namelist() if base.read(name) != patched.read(name)} == {
        "META-INF/MANIFEST.MF", "mcmod.info",
        "com/akashic/thepatcher/AkashicThePatcherMod.class",
        "com/akashic/hologramfastpath/HologramFastPath.class",
    }
    for name in patched.namelist():
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.61"]
    assert b"Implementation-Version: 1.1.0-beta.61" in patched.read("META-INF/MANIFEST.MF")
print("BETA61_DELTA PASS entries=%d" % len(patched.namelist()))
PY

# The crash, with the class shipped from beta.43 to beta.60, then the same data with beta.61's. Both MCP-named, on the
# gate shapes: beta.43's, with this folder's data watcher, entity, horse and GL11 on top.
mkdir -p "$work/shape-src" "$work/shapes" "$work/old" "$work/gate"
cp -r "$beta43/test/mc-shape/." "$work/shape-src"
cp -r "$project/test/mc-shape/." "$work/shape-src"
runtime="$out:$libs/launchwrapper-1.12.jar:$libs/asm-all-5.0.3.jar:$libs/log4j-api.jar"
"$jdk21/bin/javac" --release 8 -nowarn -d "$work/shapes" $(find "$work/shape-src" -name '*.java')
"$jdk21/bin/javac" --release 8 -nowarn -cp "$work/shapes:$runtime" -d "$work/old" \
    "$beta43/src/com/akashic/hologramfastpath/HologramFastPath.java"
"$jdk21/bin/javac" --release 8 -nowarn -cp "$work/shapes:$work/new:$runtime" -d "$work/gate" "$project/test/WatcherGate.java"
for jdk in "$jdk8" "$jdk21"; do
    "$jdk/bin/java" -Xverify:all -cp "$work/gate:$work/shapes:$work/old:$runtime" WatcherGate crash
    "$jdk/bin/java" -Xverify:all -cp "$work/gate:$work/shapes:$work/new:$runtime" WatcherGate fixed
done
echo "BETA61_GATES PASS"
