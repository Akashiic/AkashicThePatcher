#!/usr/bin/env python3
"""Build Akashic-ThePatcher beta.73 from the beta.72-LagFinder JAR.

    python3 build.py --base <beta.72 jar> --out <new jar> --jdk21 <jdk21 home> --libs <fetch_build_libs.sh dir>

beta.73 = beta.72 + a quiet search for a microphone in the versions of AkashicVoiceChat that ask for one every 3 seconds (see
README.md). tools/PatchBeta73.java makes the loading plugin, which exists only as bytecode, register the new transformer.
Version metadata updated; no other existing class changes.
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
STUBS = HERE / "stubs"
BASE_VERSION = "1.1.0-beta.72"
BASE_SHA256 = "ebe4703d3aa37e44049922675bb2a58cdbca56b85768c68307075959631b0160"
OUTPUT_VERSION = "1.1.0-beta.73"
STAMP = (2026, 12, 27, 12, 0, 0)

PATCH_TOOL = HERE / "tools/PatchBeta73.java"
PACKAGE = "com/akashic/thepatcher/module/voice/"
MOD_CLASS = "com/akashic/thepatcher/AkashicThePatcherMod.class"
MANIFEST = "META-INF/MANIFEST.MF"
MCMOD = "mcmod.info"
PLUGIN_CLASS = "com/akashic/thepatcher/core/AkashicThePatcherLoadingPlugin.class"
LIBS_SHA256 = {
    "asm-9.7.jar": "adf46d5e34940bdf148ecdd26a9ee8eea94496a72034ff7141066b3eea5c4e9d",
    "asm-tree-9.7.jar": "62f4b3bc436045c1acb5c3ba2d8ec556ec3369093d7f5d06c747eb04b56d52b1",
    "asm-analysis-9.7.jar": "7bc6bcbc21379948a0c8c467fb0f864206e5b818f6bc0b546872f5c9f941556f",
    "launchwrapper-1.12.jar": "57f402b626d16cc2705bf2a37add7adbb074f0ca3b3102fa6e23aa303dae682f",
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
    for arg in ("base", "out", "jdk21", "libs"):
        parser.add_argument(f"--{arg}", type=Path, required=True)
    args = parser.parse_args()
    if args.out.exists() or args.out.resolve() == args.base.resolve():
        parser.error("--out must be a new path")
    if hashlib.sha256(args.base.read_bytes()).hexdigest() != BASE_SHA256:
        parser.error("beta.73 requires the beta.72-LagFinder JAR")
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

        # Java 8 bytecode, what the game runs.
        classes = work / "classes"
        classpath = os.pathsep.join(map(str, (args.base, *(args.libs / name for name in ("launchwrapper-1.12.jar", "asm-9.7.jar")))))
        subprocess.run([javac, "--release", "8", "-proc:none", "-encoding", "UTF-8", "-Xlint:-options", "-nowarn",
                        "-classpath", classpath, "-sourcepath", str(STUBS), "-implicit:none", "-d", str(classes)]
                       + [str(p) for p in sources()], check=True, env=env)
        added = added_classes(classes)
        if not added or not all(n.startswith(PACKAGE) for n in added):
            parser.error("unexpected compiler output: %s" % added)

        tool_path = os.pathsep.join(str(args.libs / n) for n in ("asm-9.7.jar", "asm-tree-9.7.jar", "asm-analysis-9.7.jar"))
        patched = work / "patched"
        subprocess.run([java, "-cp", tool_path, str(PATCH_TOOL), str(args.base), str(patched)], check=True, env=env)
        if added_classes(patched) != [PLUGIN_CLASS]:
            parser.error("unexpected patched classes")
        subprocess.run([java, "-cp", str(args.libs / "asm-9.7.jar"), str(VERSION_TOOL),
                        str(args.base), BASE_VERSION, OUTPUT_VERSION, str(patched / MOD_CLASS)], check=True, env=env)

        if any(n in names for n in added):
            parser.error("unexpected classes in the base JAR")
        replacements = {name: (patched / name).read_bytes() for name in (PLUGIN_CLASS, MOD_CLASS)}
        replacements[MANIFEST] = bump(base.read(MANIFEST), MANIFEST)
        replacements[MCMOD] = bump(base.read(MCMOD), MCMOD)

        built = work / "beta73.jar"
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
