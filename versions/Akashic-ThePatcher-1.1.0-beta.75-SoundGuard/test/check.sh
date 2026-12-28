#!/usr/bin/env bash
# Build beta.75 from beta.74 and run its gates on Java 8 and Java 21 (-Xverify:all).
#   check.sh <jdk8> <jdk21> <fetch_build_libs.sh dir> <beta.74 jar> <unused output jar>
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
jdk8=${1:?provide a Java 8 JDK directory}
jdk21=${2:?provide a Java 21 JDK directory}
libs=${3:?provide the tools/ci/fetch_build_libs.sh output directory}
base=${4:?provide the beta.74 Akashic-ThePatcher JAR}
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
echo "BETA75_DETERMINISTIC PASS"

# Exact delta against beta.74: the version, the loading plugin, PatchLog of Backhand and the classes of module/soundguard.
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
        "com/akashic/forbiddenbackhand/util/PatchLog.class",
    }, changed
    module = "com/akashic/thepatcher/module/soundguard/"
    assert set(patched.namelist()) - inherited == {module + "%s.class" % name for name in (
        "Streams", "SoundGuardTransformer", "SoundGuardTransformer$Editor", "SoundGuardTransformer$Codec",
        "SoundGuardTransformer$Codec$Initialize", "SoundGuardTransformer$Codec$ReadBytes", "SoundGuardTransformer$Tooltips",
        "SoundGuardTransformer$Tooltips$1")}
    for name in patched.namelist():
        if name.endswith(".class"):
            assert struct.unpack_from(">H", patched.read(name), 6)[0] <= 52, name
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.75"]
    assert b"Implementation-Version: 1.1.0-beta.75" in patched.read("META-INF/MANIFEST.MF")
print("BETA75_DELTA PASS entries=%d" % len(patched.namelist()))
PY

# Minecraft's own sound engine; test/org/lwjgl is a sound card that only keeps the queues.
classpath="$libs/asm-9.7.jar:$libs/launchwrapper-1.12.jar:$libs/log4j-api.jar:$libs/log4j-core.jar"
classpath="$classpath:$libs/soundsystem-20120107.jar:$libs/librarylwjglopenal-20100824.jar:$libs/codecjorbis-20101023.jar:$out"
mkdir "$work/gate"
find "$project/test" -name '*.java' -print0 |
    xargs -0 "$jdk8/bin/javac" -proc:none -nowarn -XDignore.symbol.file -encoding UTF-8 -cp "$classpath" -d "$work/gate"

# sound <java> <original | changed> <what fails> <result>
sound() {
    local before=
    [ "$2" = original ] || before="$work/changed:"
    "$1/bin/java" -Xverify:all -cp "$before$work/gate:$classpath" SoundGate "$3" "$4" "$project/test/tone.ogg" 2>/dev/null | sed "s/^/$2 /"
}
for java in "$jdk8" "$jdk21"; do
    (cd "$work/gate" && "$java/bin/java" -Xverify:all -Dfile.encoding=UTF-8 -cp "$work/gate:$classpath" ClassesGate "$work/changed")
    same=$("$java/bin/java" -cp "$work/gate:$classpath" SoundGate decode "$project/test/tone.ogg")
    changed=$("$java/bin/java" -cp "$work/changed:$work/gate:$classpath" SoundGate decode "$project/test/tone.ogg")
    [ "$same" = "$changed" ] || { echo "another sound: $same / $changed" >&2; exit 1; }
    echo "$changed"
    # The first half of a file: as long as half of the sound, not less.
    head -c "$(($(stat -c %s "$project/test/tone.ogg") / 2))" "$project/test/tone.ogg" > "$work/half.ogg"
    "$java/bin/java" -cp "$work/changed:$work/gate:$classpath" SoundGate decode "$work/half.ogg"
    jobs=()
    for run in "original none plays" "original first frozen" "original cut frozen" "original later silent" \
        "changed none plays" "changed first plays" "changed cut plays" "changed later plays" "changed breaks plays" "changed gone silent"; do
        # shellcheck disable=SC2086
        sound "$java" $run &
        jobs+=($!)
    done
    for job in "${jobs[@]}"; do wait "$job"; done
done
echo "BETA75_GATES PASS"
