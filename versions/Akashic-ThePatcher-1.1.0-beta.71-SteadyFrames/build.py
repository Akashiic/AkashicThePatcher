#!/usr/bin/env python3
"""Build Akashic-ThePatcher beta.71 from the beta.70-ShorterStalls JAR.

    python3 build.py --base <beta.70 jar> --out <new jar> --jdk21 <jdk21 home> --libs <fetch_build_libs.sh dir>
                     --minecraft-srg <vanilla 1.7.10 client with SRG names, see test/check.sh>

beta.71 = beta.70 + late ticks, packets and tasks spread over frames and a lighter tick (see README.md).
tools/PatchBeta71.java makes the loading plugin, which exists only as bytecode, register the new transformers. REPLACED
lists the classes of earlier versions that are compiled again. Version metadata updated; no other existing class changes.
"""

import argparse
import hashlib
import os
from pathlib import Path
import re
import subprocess
import tempfile
import zipfile


HERE = Path(__file__).resolve().parent
VERSION_TOOL = HERE.parent / "Akashic-ThePatcher-1.1.0-beta.54-ChromaShadowGuard/tools/PatchThePatcherVersion.java"
STUBS = (HERE / "stubs", HERE / "quiet-stubs", HERE.parent / "Akashic-ThePatcher-1.1.0-beta.68-FrameCost/stubs")
BASE_VERSION = "1.1.0-beta.70"
BASE_SHA256 = "66bb8227d3a8085ebe670e6ad548db4ef9b2ccb38fb4c0523f94a9b88e469652"
OUTPUT_VERSION = "1.1.0-beta.71"
STAMP = (2026, 12, 23, 18, 0, 0)

PATCH_TOOL = HERE / "tools/PatchBeta71.java"
PACKAGES = ("com/akashic/thepatcher/module/steady/", "com/akashic/thepatcher/module/threads/", "dev/akashic/steady/mixins/")
REPLACED = ("com/akashic/thepatcher/module/dimensionswitch/ChunkPacing.class",
            "com/akashic/thepatcher/module/worldentry/WorldEntryWarmup.class",
            "com/akashic/thepatcher/module/sampler/LwjglColorCapabilityProbe.class",
            "dev/akashic/dimensionswitch/mixins/MixinNetworkManagerPacing.class")
CONFIG = "mixins.akashicsteadyframes.json"
MOD_CLASS = "com/akashic/thepatcher/AkashicThePatcherMod.class"
MANIFEST = "META-INF/MANIFEST.MF"
MCMOD = "mcmod.info"
PLUGIN_CLASS = "com/akashic/thepatcher/core/AkashicThePatcherLoadingPlugin.class"
LIBS_SHA256 = {
    "asm-9.7.jar": "adf46d5e34940bdf148ecdd26a9ee8eea94496a72034ff7141066b3eea5c4e9d",
    "angelica-2.2.57.jar": "7e878477e604aa56f4fb5511eebb1f2e5a6c8b2817cfe90d2018ed53ab269f6d",
    "asm-tree-9.7.jar": "62f4b3bc436045c1acb5c3ba2d8ec556ec3369093d7f5d06c747eb04b56d52b1",
    "asm-analysis-9.7.jar": "7bc6bcbc21379948a0c8c467fb0f864206e5b818f6bc0b546872f5c9f941556f",
    "launchwrapper-1.12.jar": "57f402b626d16cc2705bf2a37add7adbb074f0ca3b3102fa6e23aa303dae682f",
    "lwjgl3ify-3.1.2-forgePatches.jar": "f2d6c5ea99db1dce1644548bd59ecda4eb6724a4489e20305453675ab39b597a",
    "gtnhlib-0.11.54.jar": "61340948f200ce52f210380ec00ec763fe867fac10c6342743e04c1688e85039",
    "lwjgl-2.9.1.jar": "c118f8d84313980f79e1e7f7ae4b14b10c2f20c77ea4a1c29f6f0b02bc139077",
    "+unimixins-all-1.7.10-0.3.1.jar": "ad0ea4f92daf7bf7ec5c10e16258425e47929126954aea5d80df69ce26cd7318",
}


def sources():
    return sorted(p for p in (HERE / "src").rglob("*.java"))


def added_classes(classes_dir):
    return sorted(p.relative_to(classes_dir).as_posix() for p in classes_dir.rglob("*.class"))


def bump(data, name):
    """Replace the one occurrence of the base version in a text entry, keeping its bytes otherwise."""
    pattern = re.escape(BASE_VERSION.encode("ascii")) + rb"(?![0-9])"
    updated, count = re.subn(pattern, OUTPUT_VERSION.encode("ascii"), data)
    if count != 1:
        raise ValueError("expected one %s in %s, found %d" % (BASE_VERSION, name, count))
    return updated


def add_config(manifest):
    """Add CONFIG to the MixinConfigs header, keeping the newline convention and folding at 72 bytes."""
    newline = b"\r\n" if b"\r\n" in manifest else b"\n"
    lines = manifest.split(newline)
    starts = [i for i, line in enumerate(lines) if line.startswith(b"MixinConfigs: ")]
    if len(starts) != 1:
        raise ValueError("expected one MixinConfigs manifest header")
    start = starts[0]
    end = start + 1
    while end < len(lines) and lines[end].startswith(b" "):
        end += 1
    header = lines[start] + b"".join(line[1:] for line in lines[start + 1:end])
    header += b"," + CONFIG.encode("ascii")
    lines[start:end] = [header[:72]] + [b" " + header[i:i + 71] for i in range(72, len(header), 71)]
    return newline.join(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    for arg in ("base", "out", "jdk21", "libs", "minecraft-srg"):
        parser.add_argument(f"--{arg}", type=Path, required=True)
    args = parser.parse_args()
    if args.out.exists() or args.out.resolve() == args.base.resolve():
        parser.error("--out must be a new path")
    if hashlib.sha256(args.base.read_bytes()).hexdigest() != BASE_SHA256:
        parser.error("beta.71 requires the beta.70-ShorterStalls JAR")
    for name, expected in LIBS_SHA256.items():
        if hashlib.sha256((args.libs / name).read_bytes()).hexdigest() != expected:
            parser.error("unexpected %s; use tools/ci/fetch_build_libs.sh" % name)
    javac = str(args.jdk21 / "bin/javac")
    java = str(args.jdk21 / "bin/java")
    env = {"PATH": "/usr/bin:/bin"}

    with tempfile.TemporaryDirectory(dir=args.out.parent) as folder, zipfile.ZipFile(args.base) as base:
        names = base.namelist()
        if any(re.fullmatch(r"META-INF/[^/]+\.(?:SF|RSA|DSA|EC)", n, re.IGNORECASE) for n in names):
            parser.error("cannot modify a signed base JAR")
        work = Path(folder)

        # Java 8 bytecode with SRG names (remap = false), what the game runs outside a development environment.
        classes = work / "classes"
        classpath = os.pathsep.join(map(str, (args.libs / "angelica-2.2.57.jar", args.minecraft_srg, args.base,
                                              *(args.libs / name for name in (
                                                  "gtnhlib-0.11.54.jar", "lwjgl-2.9.1.jar", "+unimixins-all-1.7.10-0.3.1.jar",
                                                  "lwjgl3ify-3.1.2-forgePatches.jar", "launchwrapper-1.12.jar",
                                                  "asm-9.7.jar", "asm-tree-9.7.jar",
                                                  "asm-analysis-9.7.jar")))))
        subprocess.run([javac, "--release", "8", "-proc:none", "-encoding", "UTF-8", "-Xlint:-options", "-nowarn",
                        "-classpath", classpath, "-sourcepath", os.pathsep.join(map(str, STUBS)), "-implicit:none", "-d", str(classes)] + [str(p) for p in sources()], check=True, env=env)
        compiled = added_classes(classes)
        added = [n for n in compiled if n not in REPLACED]
        if not added or len(compiled) - len(added) != len(REPLACED) or not all(n.startswith(PACKAGES) for n in added):
            parser.error("unexpected compiler output: %s" % added)

        tool_path = os.pathsep.join(str(args.libs / n) for n in ("asm-9.7.jar", "asm-tree-9.7.jar", "asm-analysis-9.7.jar"))
        patched = work / "patched"
        subprocess.run([java, "-cp", tool_path, str(PATCH_TOOL), str(args.base), str(patched)], check=True, env=env)
        if added_classes(patched) != [PLUGIN_CLASS]:
            parser.error("unexpected patched classes")
        subprocess.run([java, "-cp", str(args.libs / "asm-9.7.jar"), str(VERSION_TOOL),
                        str(args.base), BASE_VERSION, OUTPUT_VERSION, str(patched / MOD_CLASS)], check=True, env=env)

        if CONFIG in names or any(n in names for n in added) or not all(n in names for n in REPLACED):
            parser.error("unexpected classes in the base JAR")
        replacements = {name: (patched / name).read_bytes() for name in (PLUGIN_CLASS, MOD_CLASS)}
        replacements.update((name, (classes / name).read_bytes()) for name in REPLACED)
        replacements[MANIFEST] = add_config(bump(base.read(MANIFEST), MANIFEST))
        replacements[MCMOD] = bump(base.read(MCMOD), MCMOD)

        built = work / "beta71.jar"
        with zipfile.ZipFile(built, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
            for entry in base.infolist():
                payload = replacements[entry.filename] if entry.filename in replacements else base.read(entry)
                out.writestr(entry, payload)
            for name, source in [(CONFIG, HERE / "resources" / CONFIG)] + [(n, classes / n) for n in added]:
                entry = zipfile.ZipInfo(name, STAMP)
                out.writestr(entry, source.read_bytes(), compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
        with zipfile.ZipFile(built) as check:
            if check.testzip() is not None:
                parser.error("corrupt output")
        # The destination was checked before the build. Link without overwriting if it appeared in the meantime.
        os.link(built, args.out)


if __name__ == "__main__":
    main()
