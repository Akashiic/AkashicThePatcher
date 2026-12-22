#!/usr/bin/env python3
"""Build Akashic-ThePatcher beta.60 from the beta.59-ClassVault JAR.

    python3 build.py --out <new jar> --jdk21 <jdk21 home> --libs <fetch_build_libs.sh dir>

beta.60 = beta.59 +
  RgbFontBridge: finds getListMode() where Angelica 2.2.57 moved it (GLSMDraws / DisplayListManager). Without it every
    RGB colour was drawn with the nearest of the 16 legacy colours.
  AngelicaDecorationPostProcessor: whitespace decoration profile of Angelica 2.2.57's drawString.
  Version metadata updated. The base JAR is in base/ because beta.57 to beta.59 are not recorded under releases/.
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
BASE = HERE / "base/!Akashic-ThePatcher-1.1.0-beta.59-ClassVault.jar"
BASE_VERSION = "1.1.0-beta.59"
BASE_SHA256 = "112aad257857134164403c7ff073987d3c5a6e7e12a2d9ec771916393ee20826"
OUTPUT_VERSION = "1.1.0-beta.60"

PKG = "com/akashic/thepatcher/module/rgb/"
SOURCES = ["RgbFontBridge", "AngelicaDecorationPostProcessor"]
CLASSES = [PKG + name + ".class" for name in
           ("AngelicaDecorationPostProcessor", "RgbFontBridge", "RgbFontBridge$1", "RgbFontBridge$Mode")]
MOD_CLASS = "com/akashic/thepatcher/AkashicThePatcherMod.class"
MANIFEST = "META-INF/MANIFEST.MF"
MCMOD = "mcmod.info"
LIBS_SHA256 = {
    "asm-9.7.jar": "adf46d5e34940bdf148ecdd26a9ee8eea94496a72034ff7141066b3eea5c4e9d",
    "asm-tree-9.7.jar": "62f4b3bc436045c1acb5c3ba2d8ec556ec3369093d7f5d06c747eb04b56d52b1",
    "asm-analysis-9.7.jar": "7bc6bcbc21379948a0c8c467fb0f864206e5b818f6bc0b546872f5c9f941556f",
}


def bump(data, name):
    """Replace the one occurrence of the base version in a text entry, keeping its bytes otherwise."""
    pattern = re.escape(BASE_VERSION.encode("ascii")) + rb"(?![0-9])"
    updated, count = re.subn(pattern, OUTPUT_VERSION.encode("ascii"), data)
    if count != 1:
        raise ValueError("expected one %s in %s, found %d" % (BASE_VERSION, name, count))
    return updated


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    for arg in ("out", "jdk21", "libs"):
        parser.add_argument(f"--{arg}", type=Path, required=True)
    args = parser.parse_args()
    if args.out.exists():
        parser.error("--out must be a new path")
    if hashlib.sha256(BASE.read_bytes()).hexdigest() != BASE_SHA256:
        parser.error("base/ does not hold the beta.59-ClassVault JAR")
    for name, expected in LIBS_SHA256.items():
        if hashlib.sha256((args.libs / name).read_bytes()).hexdigest() != expected:
            parser.error("unexpected %s; use tools/ci/fetch_build_libs.sh" % name)
    javac = str(args.jdk21 / "bin/javac")
    java = str(args.jdk21 / "bin/java")
    env = {"PATH": "/usr/bin:/bin"}

    with tempfile.TemporaryDirectory(dir=args.out.parent) as folder, zipfile.ZipFile(BASE) as base:
        names = base.namelist()
        if any(re.fullmatch(r"META-INF/[^/]+\.(?:SF|RSA|DSA|EC)", n, re.IGNORECASE) for n in names):
            parser.error("cannot modify a signed base JAR")
        if not set(CLASSES) <= set(names):
            parser.error("base JAR lacks the RGB classes")
        work = Path(folder)

        # Java 8 bytecode. ASM 5 API only, as in beta.59; compiled against ASM 9.7 for its generics.
        classes = work / "classes"
        asm9 = os.pathsep.join(str(args.libs / j) for j in ("asm-9.7.jar", "asm-tree-9.7.jar", "asm-analysis-9.7.jar"))
        classpath = os.pathsep.join((str(BASE), asm9))
        subprocess.run([javac, "--release", "8", "-proc:none", "-encoding", "UTF-8", "-Xlint:all,-options,-rawtypes,-unchecked", "-Werror",
                        "-classpath", classpath, "-d", str(classes)]
                       + [str(HERE / "src" / PKG / (s + ".java")) for s in SOURCES], check=True, env=env)
        compiled = sorted(p.relative_to(classes).as_posix() for p in classes.rglob("*.class"))
        if compiled != sorted(CLASSES):
            parser.error("unexpected compiler output: %s" % compiled)

        # The mod class is binary-only: its version constant is edited offline.
        tools = work / "tools"
        subprocess.run([javac, "-proc:none", "-encoding", "UTF-8", "-cp", asm9, "-d", str(tools),
                        str(VERSION_TOOL)], check=True, env=env)
        tool_cp = os.pathsep.join((str(tools), asm9))
        subprocess.run([java, "-Xverify:all", "-cp", tool_cp, "com.akashic.compatlab.tools.PatchThePatcherVersion",
                        str(BASE), BASE_VERSION, OUTPUT_VERSION, str(work / "mod.class")], check=True, env=env)

        replacements = {
            MANIFEST: bump(base.read(MANIFEST), MANIFEST),
            MCMOD: bump(base.read(MCMOD), MCMOD),
            MOD_CLASS: (work / "mod.class").read_bytes(),
        }
        replacements.update((name, (classes / name).read_bytes()) for name in CLASSES)

        built = work / "beta60.jar"
        with zipfile.ZipFile(built, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
            for entry in base.infolist():
                payload = replacements[entry.filename] if entry.filename in replacements else base.read(entry)
                out.writestr(entry, payload)
        with zipfile.ZipFile(built) as check:
            if check.testzip() is not None:
                parser.error("corrupt output")
        # The destination was checked before the build. Link without overwriting if it appeared in the meantime.
        os.link(built, args.out)


if __name__ == "__main__":
    main()
