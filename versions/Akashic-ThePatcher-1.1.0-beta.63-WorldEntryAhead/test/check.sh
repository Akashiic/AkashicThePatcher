#!/usr/bin/env bash
# Build beta.63 from beta.62 and run its gates (Java 21, -Xverify:all).
#   check.sh <jdk21> <fetch_build_libs.sh dir> <forgePatches jar> <unimixins jar> <beta.62 jar> <unused output jar>
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
beta62="$project/../Akashic-ThePatcher-1.1.0-beta.62-WorldEntryWarmup"
jdk21=${1:?provide a Java 21 JDK directory}
libs=${2:?provide the tools/ci/fetch_build_libs.sh output directory}
forge_patches=${3:?provide lwjgl3ify-3.1.2-forgePatches.jar}
unimixins=${4:?provide +unimixins-all-1.7.10-0.3.1.jar}
base=${5:?provide the beta.62 Akashic-ThePatcher JAR}
out=${6:?provide an unused output JAR path}
work=$(mktemp -d)
trap 'rm -rf "${work:?}"' EXIT

for jar in "$out" "$work/again.jar"; do
    python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --base "$base" --out "$jar" \
        --forge-patches "$forge_patches" --unimixins "$unimixins"
done
cmp "$out" "$work/again.jar"
echo "BETA63_DETERMINISTIC PASS"

# Exact delta against beta.62 and Java 8 bytecode.
python3 - "$base" "$out" <<'PY'
import gzip
import json
import struct
import sys
from zipfile import ZipFile

SPEED = "com/akashic/thepatcher/module/startupspeed/"
ENTRY = "com/akashic/thepatcher/module/worldentry/"
LIST = "assets/akashicthepatcher/world-entry.txt.gz"
with ZipFile(sys.argv[1]) as base, ZipFile(sys.argv[2]) as patched:
    assert patched.testzip() is None
    names = base.namelist()
    assert patched.namelist() == names
    changed = {name for name in names if base.read(name) != patched.read(name)}
    expected = {"META-INF/MANIFEST.MF", "mcmod.info", LIST, "com/akashic/thepatcher/AkashicThePatcherMod.class",
                SPEED + "ClassPrefetch.class", SPEED + "ClassVault.class", ENTRY + "GameAccess.class", ENTRY + "WorldEntryWarmup.class"}
    assert expected <= changed
    assert all(name in expected or name.startswith(SPEED + "ClassVault$") for name in changed), changed
    for name in names:
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    lines = [gzip.decompress(jar.read(LIST)).decode("utf-8").splitlines() for jar in (base, patched)]
    assert sorted(lines[0]) == sorted(lines[1]) and lines[0] != lines[1], "the list is only reordered"
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.63"]
print("BETA63_DELTA PASS entries=%d changed=%d" % (len(names), len(changed)))
PY

runtime="$out:$libs/launchwrapper-1.12.jar:$libs/asm-all-5.0.3.jar"
"$jdk21/bin/javac" -nowarn -cp "$runtime" -d "$work/gate" "$beta62/test/EntryGate.java"
"$jdk21/bin/java" -Xverify:all -cp "$work/gate:$runtime" EntryGate
echo "BETA63_GATES PASS"
