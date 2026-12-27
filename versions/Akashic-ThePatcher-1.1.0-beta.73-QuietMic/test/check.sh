#!/usr/bin/env bash
# Build beta.73 from beta.72 and run its gates on Java 8 and Java 21 (-Xverify:all).
#   check.sh <jdk8> <jdk21> <fetch_build_libs.sh dir> <beta.72 jar> <unused output jar>
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
jdk8=${1:?provide a Java 8 JDK directory}
jdk21=${2:?provide a Java 21 JDK directory}
libs=${3:?provide the tools/ci/fetch_build_libs.sh output directory}
base=${4:?provide the beta.72 Akashic-ThePatcher JAR}
out=${5:?provide an unused output JAR path}
# The gates run in the work directory (log4j writes a logs folder there), so the paths must be absolute.
libs=$(realpath "$libs")
out=$(realpath -m "$out")
work=$(mktemp -d)
trap 'rm -rf "${work:?}"' EXIT

for target in "$out" "$work/again.jar"; do
    python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" \
        --base "$base" --out "$target"
done
cmp "$out" "$work/again.jar"
echo "BETA73_DETERMINISTIC PASS"

# Exact delta against beta.72: the version, the loading plugin and the classes of module/voice.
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
    module = "com/akashic/thepatcher/module/voice/"
    assert set(patched.namelist()) - inherited == {module + "%s.class" % name for name in (
        "Microphones", "VoiceTransformer", "VoiceTransformer$Editor", "VoiceTransformer$Editor$1", "VoiceTransformer$Editor$2")}
    for name in patched.namelist():
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.73"]
    assert b"Implementation-Version: 1.1.0-beta.73" in patched.read("META-INF/MANIFEST.MF")
print("BETA73_DELTA PASS entries=%d" % len(patched.namelist()))
PY

# The gate runs in its own directory, with the stubs and the fixtures before the real classes.
classpath="$libs/asm-9.7.jar:$libs/launchwrapper-1.12.jar:$libs/log4j-api.jar:$libs/log4j-core.jar:$libs/jopt-simple-4.5.jar:$out"
mkdir "$work/gate"
find "$project/stubs" "$project/test" -name '*.java' -print0 |
    xargs -0 "$jdk8/bin/javac" -proc:none -nowarn -XDignore.symbol.file -encoding UTF-8 -cp "$classpath" -d "$work/gate"
for java in "$jdk8" "$jdk21"; do
    (cd "$work/gate" && "$java/bin/java" -Xverify:all -Dfile.encoding=UTF-8 -cp "$work/gate:$classpath" VoiceGate)
done
echo "BETA73_GATES PASS"
