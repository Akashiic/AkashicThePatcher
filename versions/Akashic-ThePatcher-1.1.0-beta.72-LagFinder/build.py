#!/usr/bin/env python3
"""Build Akashic-ThePatcher beta.72 from the beta.71-SteadyFrames JAR.

    python3 build.py --base <beta.71 jar> --out <new jar> --jdk21 <jdk21 home> --libs <fetch_build_libs.sh dir>
                     --minecraft-srg <vanilla 1.7.10 client with SRG names, see test/check.sh>

beta.72 = beta.71 + a debugger that finds more, and work of the frame and of the server's tick that was done for nothing (see
README.md). tools/PatchBeta72.java makes the loading plugin, which exists only as bytecode, register the new transformers.
REPLACED lists the classes of earlier versions that are compiled again. Two probes of beta.25 and beta.26 leave the list of
mixins. Version metadata updated; no other existing class changes.
"""

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import zipfile


HERE = Path(__file__).resolve().parent
VERSION_TOOL = HERE.parent / "Akashic-ThePatcher-1.1.0-beta.54-ChromaShadowGuard/tools/PatchThePatcherVersion.java"
STUBS = (HERE / "stubs", HERE.parent / "Akashic-ThePatcher-1.1.0-beta.68-FrameCost/stubs")
BASE_VERSION = "1.1.0-beta.71"
BASE_SHA256 = "34688537858ebc4bd28a060ad608c6030955eddfeab801bae36f516c165dddcf"
OUTPUT_VERSION = "1.1.0-beta.72"
STAMP = (2026, 12, 27, 6, 0, 0)

PATCH_TOOL = HERE / "tools/PatchBeta72.java"
MODULE = "com/akashic/thepatcher/module/"
PACKAGES = tuple(MODULE + name for name in ("trims/", "crowds/", "meshing/", "profiler/Moments", "profiler/Report$3"))
REPLACED = tuple(MODULE + "profiler/%s.class" % name for name in (
    "Kinds", "Machine", "Machine$1", "Machine$Busy", "Machine$Pause", "Profiler", "Profiler$1", "Recording", "Report", "Report$1",
    "Report$2")) + ("dev/akashic/asynciconcompat/graphics/TerrainSemanticBlendProbe.class",)
CONFIG = "mixins.akashicasynccompat.json"
PROBES = ("MixinAngelicaChunkBuildContextVertexAlphaProbe", "MixinDefaultChunkRendererDrawSubmissionProbe")
MOD_CLASS = "com/akashic/thepatcher/AkashicThePatcherMod.class"
MANIFEST = "META-INF/MANIFEST.MF"
MCMOD = "mcmod.info"
PLUGIN_CLASS = "com/akashic/thepatcher/core/AkashicThePatcherLoadingPlugin.class"
LIBS_SHA256 = {
    "guava-17.0.jar": "8c36a80ea613d0b6b8040a17cf837c5bbe3677bc1b06a058a6c174fdb787ebbc",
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


def without_probes(config):
    """Take the lines of PROBES out of the list of mixins, and nothing else."""
    lines = config.split(b"\n")
    kept = [line for line in lines if line.strip().strip(b",").strip(b'"').decode("utf-8") not in PROBES]
    if len(lines) - len(kept) != len(PROBES):
        raise ValueError("expected each probe once in %s" % CONFIG)
    updated = b"\n".join(kept)
    before, after = json.loads(config), json.loads(updated)
    before["client"] = [name for name in before["client"] if name not in PROBES]
    if before != after:
        raise ValueError("unexpected change in %s" % CONFIG)
    return updated


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    for arg in ("base", "out", "jdk21", "libs", "minecraft-srg"):
        parser.add_argument(f"--{arg}", type=Path, required=True)
    args = parser.parse_args()
    if args.out.exists() or args.out.resolve() == args.base.resolve():
        parser.error("--out must be a new path")
    if hashlib.sha256(args.base.read_bytes()).hexdigest() != BASE_SHA256:
        parser.error("beta.72 requires the beta.71-SteadyFrames JAR")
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
                                                  "asm-analysis-9.7.jar", "guava-17.0.jar")))))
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

        if CONFIG not in names or any(n in names for n in added) or not all(n in names for n in REPLACED):
            parser.error("unexpected classes in the base JAR")
        replacements = {name: (patched / name).read_bytes() for name in (PLUGIN_CLASS, MOD_CLASS)}
        replacements.update((name, (classes / name).read_bytes()) for name in REPLACED)
        replacements[MANIFEST] = bump(base.read(MANIFEST), MANIFEST)
        replacements[CONFIG] = without_probes(base.read(CONFIG))
        replacements[MCMOD] = bump(base.read(MCMOD), MCMOD)

        built = work / "beta72.jar"
        with zipfile.ZipFile(built, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
            for entry in base.infolist():
                payload = replacements[entry.filename] if entry.filename in replacements else base.read(entry)
                out.writestr(entry, payload)
            for name, source in [(n, classes / n) for n in added]:
                entry = zipfile.ZipInfo(name, STAMP)
                out.writestr(entry, source.read_bytes(), compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
        with zipfile.ZipFile(built) as check:
            if check.testzip() is not None:
                parser.error("corrupt output")
        # The destination was checked before the build. Link without overwriting if it appeared in the meantime.
        os.link(built, args.out)


if __name__ == "__main__":
    main()
