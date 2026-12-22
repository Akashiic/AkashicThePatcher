#!/usr/bin/env bash
# Build the integrated JAR and check both Forge 1.7.10 render call sites with UniMixins on Java 8.
set -euo pipefail
project=$(cd "$(dirname "$0")/.." && pwd)
jdk8=${1:?provide a Java 8 JDK directory}
jdk21=${2:?provide a Java 21 JDK directory}
libs=${3:?provide the tools/ci/fetch_build_libs.sh output directory}
base=${4:?provide a base Akashic-ThePatcher JAR}
out=${5:?provide an unused output JAR path}
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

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
python3 "$project/build.py" --jdk21 "$jdk21" --libs "$libs" --minecraft-srg "$work/minecraft-srg.jar" \
    --base "$base" --out "$out"

# Verify the exact delta against the beta.54 JAR, including the inherited ChromaShadowGuard.
python3 - "$base" "$out" <<'PY'
import json
import sys
from zipfile import ZipFile

with ZipFile(sys.argv[1]) as base, ZipFile(sys.argv[2]) as patched:
    inherited = set(base.namelist())
    assert inherited <= set(patched.namelist())
    assert "com/akashic/thepatcher/module/chromashadow/ChromaShadowGuardTransformer.class" in inherited
    assert {name for name in inherited if base.read(name) != patched.read(name)} == {
        "META-INF/MANIFEST.MF", "com/akashic/thepatcher/AkashicThePatcherMod.class", "mcmod.info",
    }
    assert set(patched.namelist()) - inherited == {
        "mixins.akashiccreativetabicon.json",
        "com/akashic/thepatcher/module/creativetab/mixin/MixinGuiContainerCreativeIcon.class",
    }
    metadata = json.loads(patched.read("mcmod.info"))
    assert [mod["version"] for mod in metadata if mod["modid"] == "akashicthepatcher"] == ["1.1.0-beta.55"]
    assert patched.testzip() is None
PY

classpath="$libs/asm-9.7.jar:$libs/asm-tree-9.7.jar:$libs/*"
"$jdk8/bin/javac" -proc:none -cp "$classpath" -d "$work" "$project/test/CreativeTabIconGate.java"
for side in CLIENT SERVER; do
    "$jdk8/bin/java" -Dmixin.debug.countInjections=true -Xverify:all \
        -cp "$work:$classpath:$work/minecraft-srg.jar:$out" CreativeTabIconGate "$out" "$side"
done

asm="$libs/asm-9.7.jar:$libs/asm-commons-9.7.jar"
tool="$project/../../tools/ci/DevJar.java"
mapping="$libs/mcp_stable-12-1.7.10.zip"
"$jdk21/bin/javac" --release 8 -cp "$asm" -d "$work" "$tool"
for artifact in "$work/minecraft-srg.jar" "$out"; do
    if [ "$artifact" = "$out" ]; then
        target="$work/thepatcher-mcp.jar"
    else
        target="$work/minecraft-mcp.jar"
    fi
    "$jdk21/bin/java" -cp "$work:$asm" DevJar "$artifact" "$mapping" "$target"
done
"$jdk8/bin/java" -Dmixin.debug.countInjections=true -Xverify:all \
    -cp "$work:$classpath:$work/minecraft-mcp.jar:$work/thepatcher-mcp.jar" \
    CreativeTabIconGate "$work/thepatcher-mcp.jar" CLIENT MCP
