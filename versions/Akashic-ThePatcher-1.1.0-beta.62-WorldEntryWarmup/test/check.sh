#!/usr/bin/env bash
# Build beta.62 from beta.61 and run its gates (Java 21, -Xverify:all).
#   check.sh <jdk21> <fetch_build_libs.sh dir> <forgePatches jar> <unimixins jar> <beta.61 jar> <unused output jar>
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
jdk21=${1:?provide a Java 21 JDK directory}
libs=${2:?provide the tools/ci/fetch_build_libs.sh output directory}
forge_patches=${3:?provide lwjgl3ify-3.1.2-forgePatches.jar}
unimixins=${4:?provide +unimixins-all-1.7.10-0.3.1.jar}
base=${5:?provide the beta.61 Akashic-ThePatcher JAR}
out=${6:?provide an unused output JAR path}
work=$(mktemp -d)
trap 'rm -rf "${work:?}"' EXIT

for jar in "$out" "$work/again.jar"; do
    python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --base "$base" --out "$jar" \
        --forge-patches "$forge_patches" --unimixins "$unimixins"
done
cmp "$out" "$work/again.jar"
echo "BETA62_DETERMINISTIC PASS"

# Exact delta against beta.61, Java 8 bytecode, and a well-formed list.
python3 - "$base" "$out" <<'PY'
import gzip
import json
import struct
import sys
from zipfile import ZipFile

ENTRY = "com/akashic/thepatcher/module/worldentry/"
LIST = "assets/akashicthepatcher/world-entry.txt.gz"
with ZipFile(sys.argv[1]) as base, ZipFile(sys.argv[2]) as patched:
    assert patched.testzip() is None
    old, new = base.namelist(), patched.namelist()
    assert new[:len(old)] == old
    assert all(name.startswith(ENTRY) or name == LIST for name in new[len(old):]) and len(new) == len(old) + 10
    assert {name for name in old if base.read(name) != patched.read(name)} == {
        "META-INF/MANIFEST.MF", "mcmod.info",
        "com/akashic/thepatcher/AkashicThePatcherMod.class",
        "com/akashic/thepatcher/module/startupspeed/ClassPrefetch.class",
        "com/akashic/thepatcher/module/startupspeed/StartupWaitTransformer.class",
    }
    for name in new:
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.62"]
    lines = gzip.decompress(patched.read(LIST)).decode("utf-8").splitlines()
    assert len(lines) == len(set(lines)) > 3000 and all(lines)
print("BETA62_DELTA PASS entries=%d listed=%d" % (len(new), len(lines)))
PY

runtime="$out:$libs/launchwrapper-1.12.jar:$libs/asm-all-5.0.3.jar"
"$jdk21/bin/javac" -nowarn -cp "$runtime" -d "$work/gate" "$project/test/EntryGate.java"
"$jdk21/bin/java" -Xverify:all -cp "$work/gate:$runtime" EntryGate
echo "BETA62_GATES PASS"
