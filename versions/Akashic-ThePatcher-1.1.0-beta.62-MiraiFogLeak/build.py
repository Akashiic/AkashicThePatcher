#!/usr/bin/env python3
"""Build Akashic-ThePatcher beta.62 from the beta.61-HologramWatcherGuard JAR.

    python3 build.py --base <beta.61 jar> --out <new jar> --jdk21 <jdk21 home> --libs <fetch_build_libs.sh dir>

beta.62 = beta.61 + MiraiFogLeakTransformer (client): the fog that Mirai (Distant Horizons) leaves on above the clouds no
longer reaches the HUD (see README.md). AkashicThePatcherLoadingPlugin.getASMTransformerClass gets one register call
(tools/PatchBeta62.java). Version metadata updated.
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
PATCH_TOOL = HERE / "tools/PatchBeta62.java"
BASE_VERSION = "1.1.0-beta.61"
BASE_SHA256 = "2d0c75c6ad2987f91a5fc2737baf430f25e244b9982e32d40095a9a18293261a"
OUTPUT_VERSION = "1.1.0-beta.62"
STAMP = (2026, 12, 22, 12, 0, 0)

PKG = "com/akashic/thepatcher/module/mirai/"
SOURCES = ["MiraiFogLeakTransformer"]
MOD_CLASS = "com/akashic/thepatcher/AkashicThePatcherMod.class"
PLUGIN = "com/akashic/thepatcher/core/AkashicThePatcherLoadingPlugin.class"
MANIFEST = "META-INF/MANIFEST.MF"
MCMOD = "mcmod.info"
CHANGED = sorted([MANIFEST, MCMOD, MOD_CLASS, PLUGIN])
LIBS_SHA256 = {
    "asm-9.7.jar": "adf46d5e34940bdf148ecdd26a9ee8eea94496a72034ff7141066b3eea5c4e9d",
    "asm-tree-9.7.jar": "62f4b3bc436045c1acb5c3ba2d8ec556ec3369093d7f5d06c747eb04b56d52b1",
    "asm-analysis-9.7.jar": "7bc6bcbc21379948a0c8c467fb0f864206e5b818f6bc0b546872f5c9f941556f",
    "launchwrapper-1.12.jar": "57f402b626d16cc2705bf2a37add7adbb074f0ca3b3102fa6e23aa303dae682f",
    "asm-all-5.0.3.jar": "09d44e6adddaab9fd89ea3164c439f71c755769fa8d3a940352ab3d2003b98ff",
}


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
        parser.error("beta.62 requires the released beta.61-HologramWatcherGuard JAR")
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
        if any(n == PKG + s + ".class" for n in names for s in SOURCES):
            parser.error("base JAR already contains the beta.62 classes")
        work = Path(folder)

        # New class: Java 8 bytecode. It uses only ASM tree/analysis API present since ASM 5 (LaunchWrapper's
        # asm-all 5.0.3 on Java 8, RetroFuturaBootstrap's ASM 9 on Java 21); compiled against ASM 9.7 for its generics.
        classes = work / "classes"
        asm9 = os.pathsep.join(str(args.libs / j) for j in ("asm-9.7.jar", "asm-tree-9.7.jar", "asm-analysis-9.7.jar"))
        classpath = os.pathsep.join((str(args.base), str(args.libs / "launchwrapper-1.12.jar"), asm9))
        subprocess.run([javac, "--release", "8", "-proc:none", "-encoding", "UTF-8", "-Xlint:all,-options", "-Werror",
                        "-classpath", classpath, "-d", str(classes)]
                       + [str(HERE / "src" / PKG / (s + ".java")) for s in SOURCES], check=True, env=env)
        added = added_classes(classes)
        expected_added = sorted(PKG + s + ".class" for s in SOURCES)
        if added != expected_added:
            parser.error("unexpected compiler output: %s" % added)

        # Offline edits of the binary-only classes (version, register call).
        tools = work / "tools"
        subprocess.run([javac, "-proc:none", "-encoding", "UTF-8", "-cp", asm9, "-d", str(tools),
                        str(VERSION_TOOL), str(PATCH_TOOL)], check=True, env=env)
        tool_cp = os.pathsep.join((str(tools), asm9))
        subprocess.run([java, "-Xverify:all", "-cp", tool_cp, "com.akashic.compatlab.tools.PatchThePatcherVersion",
                        str(args.base), BASE_VERSION, OUTPUT_VERSION, str(work / "mod.class")], check=True, env=env)
        subprocess.run([java, "-Xverify:all", "-cp", tool_cp, "com.akashic.compatlab.tools.PatchBeta62",
                        str(args.base), str(work / "plugin.class")], check=True, env=env)

        replacements = {
            MANIFEST: bump(base.read(MANIFEST), MANIFEST),
            MCMOD: bump(base.read(MCMOD), MCMOD),
            MOD_CLASS: (work / "mod.class").read_bytes(),
            PLUGIN: (work / "plugin.class").read_bytes(),
        }
        if sorted(replacements) != CHANGED:
            parser.error("unexpected replacement set")

        built = work / "beta62.jar"
        with zipfile.ZipFile(built, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
            for entry in base.infolist():
                payload = replacements[entry.filename] if entry.filename in replacements else base.read(entry)
                out.writestr(entry, payload)
            for name in added:
                entry = zipfile.ZipInfo(name, STAMP)
                out.writestr(entry, (classes / name).read_bytes(), compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
        with zipfile.ZipFile(built) as check:
            if check.testzip() is not None:
                parser.error("corrupt output")
        # The destination was checked before the build. Link without overwriting if it appeared in the meantime.
        os.link(built, args.out)


if __name__ == "__main__":
    main()
