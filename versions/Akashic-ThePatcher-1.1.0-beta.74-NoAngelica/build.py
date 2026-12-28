#!/usr/bin/env python3
"""Build Akashic-ThePatcher beta.74 from the beta.73-QuietMic JAR.

    python3 build.py --base <beta.73 jar> --out <new jar> --jdk21 <jdk21 home> --libs <fetch_build_libs.sh dir> \\
        --minecraft-srg <Minecraft 1.7.10 client with SRG names>

beta.74 = beta.73 + the game opens without Angelica (see README.md). DrawStates and PipeContents are replaced, and what they
did with types of Angelica is in two new classes. Version metadata updated; no other existing class changes.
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
STUBS = HERE.parent / "Akashic-ThePatcher-1.1.0-beta.68-FrameCost/stubs"
BASE_VERSION = "1.1.0-beta.73"
BASE_SHA256 = "449a8083089d8b75bcd69bf5ad92c47525d9d6b2d9a06daf5f2109f3740f12ae"
OUTPUT_VERSION = "1.1.0-beta.74"
STAMP = (2026, 12, 28, 12, 0, 0)

PACKAGE = "com/akashic/thepatcher/module/framecost/"
MOD_CLASS = "com/akashic/thepatcher/AkashicThePatcherMod.class"
MANIFEST = "META-INF/MANIFEST.MF"
MCMOD = "mcmod.info"
# Classes of beta.73 that src/ replaces, one that moved, and those that are new.
REPLACED = {PACKAGE + "DrawStates.class", PACKAGE + "PipeContents.class"}
MOVED = PACKAGE + "PipeContents$Shape.class"
NEW = {PACKAGE + "FaceStates.class", PACKAGE + "PipeMeshes.class", PACKAGE + "PipeMeshes$1.class", PACKAGE + "PipeMeshes$Shape.class"}
LIBS_SHA256 = {
    "asm-9.7.jar": "adf46d5e34940bdf148ecdd26a9ee8eea94496a72034ff7141066b3eea5c4e9d",
    "angelica-2.2.57.jar": "7e878477e604aa56f4fb5511eebb1f2e5a6c8b2817cfe90d2018ed53ab269f6d",
    "asm-tree-9.7.jar": "62f4b3bc436045c1acb5c3ba2d8ec556ec3369093d7f5d06c747eb04b56d52b1",
    "asm-analysis-9.7.jar": "7bc6bcbc21379948a0c8c467fb0f864206e5b818f6bc0b546872f5c9f941556f",
    "launchwrapper-1.12.jar": "57f402b626d16cc2705bf2a37add7adbb074f0ca3b3102fa6e23aa303dae682f",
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


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    for arg in ("base", "out", "jdk21", "libs", "minecraft-srg"):
        parser.add_argument(f"--{arg}", type=Path, required=True)
    args = parser.parse_args()
    if args.out.exists() or args.out.resolve() == args.base.resolve():
        parser.error("--out must be a new path")
    if hashlib.sha256(args.base.read_bytes()).hexdigest() != BASE_SHA256:
        parser.error("beta.74 requires the beta.73-QuietMic JAR")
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
                                                  "launchwrapper-1.12.jar", "asm-9.7.jar", "asm-tree-9.7.jar",
                                                  "asm-analysis-9.7.jar")))))
        subprocess.run([javac, "--release", "8", "-proc:none", "-encoding", "UTF-8", "-Xlint:-options", "-nowarn",
                        "-classpath", classpath, "-sourcepath", str(STUBS), "-implicit:none", "-d", str(classes)] + [str(p) for p in sources()], check=True, env=env)
        added = added_classes(classes)
        if set(added) != REPLACED | NEW or not REPLACED <= set(names) or NEW & set(names) or MOVED not in names:
            parser.error("unexpected compiler output: %s" % added)

        patched = work / "patched"
        subprocess.run([java, "-cp", str(args.libs / "asm-9.7.jar"), str(VERSION_TOOL),
                        str(args.base), BASE_VERSION, OUTPUT_VERSION, str(patched / MOD_CLASS)], check=True, env=env)

        replacements = {name: (classes / name).read_bytes() for name in REPLACED}
        replacements[MOD_CLASS] = (patched / MOD_CLASS).read_bytes()
        replacements[MANIFEST] = bump(base.read(MANIFEST), MANIFEST)
        replacements[MCMOD] = bump(base.read(MCMOD), MCMOD)

        built = work / "beta74.jar"
        with zipfile.ZipFile(built, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
            for entry in base.infolist():
                if entry.filename == MOVED:
                    continue
                payload = replacements[entry.filename] if entry.filename in replacements else base.read(entry)
                out.writestr(entry, payload)
            for name in sorted(NEW):
                entry = zipfile.ZipInfo(name, STAMP)
                out.writestr(entry, (classes / name).read_bytes(), compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
        with zipfile.ZipFile(built) as check:
            if check.testzip() is not None:
                parser.error("corrupt output")
        # The destination was checked before the build. Link without overwriting if it appeared in the meantime.
        os.link(built, args.out)


if __name__ == "__main__":
    main()
