#!/usr/bin/env python3
"""Build Akashic-ThePatcher beta.63 from the beta.62-WorldEntryWarmup JAR.

    python3 build.py --base <beta.62 jar> --out <new jar> --jdk21 <jdk21 home> --libs <fetch_build_libs.sh dir>
        --forge-patches <lwjgl3ify-3.1.2-forgePatches.jar> --unimixins <+unimixins-all-1.7.10-0.3.1.jar>

beta.63 = beta.62 with the world entry warm-up started before the menu (see README.md): ClassPrefetch, ClassVault,
WorldEntryWarmup and GameAccess are replaced, and the list of classes is put in the order of their first use. Nothing is
added.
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
BASE_VERSION = "1.1.0-beta.62"
BASE_SHA256 = "dd2ac67731acad356a788340380d46ea0b0bd9b9b1e36b2fac588d6e5496e926"
OUTPUT_VERSION = "1.1.0-beta.63"

MODULES = "com/akashic/thepatcher/module/"
SPEED = MODULES + "startupspeed/"
ENTRY = MODULES + "worldentry/"
MOD_CLASS = "com/akashic/thepatcher/AkashicThePatcherMod.class"
REPLACED = [SPEED + c + ".class" for c in ("ClassPrefetch", "ClassVault", "ClassVault$1", "ClassVault$Entry", "ClassVault$Gate", "ClassVault$Look",
                                           "ClassVault$Record", "ClassVault$Resources", "ClassVault$Tail", "ClassVault$Transformers",
                                           "ClassVault$Trip")] + [ENTRY + c + ".class" for c in ("GameAccess", "WorldEntryWarmup")]
LIST = "assets/akashicthepatcher/world-entry.txt.gz"
MANIFEST = "META-INF/MANIFEST.MF"
MCMOD = "mcmod.info"
CHANGED = sorted([MANIFEST, MCMOD, MOD_CLASS, LIST] + REPLACED)
LIBS_SHA256 = {
    "asm-9.7.jar": "adf46d5e34940bdf148ecdd26a9ee8eea94496a72034ff7141066b3eea5c4e9d",
    "asm-tree-9.7.jar": "62f4b3bc436045c1acb5c3ba2d8ec556ec3369093d7f5d06c747eb04b56d52b1",
    "asm-analysis-9.7.jar": "7bc6bcbc21379948a0c8c467fb0f864206e5b818f6bc0b546872f5c9f941556f",
    "launchwrapper-1.12.jar": "57f402b626d16cc2705bf2a37add7adbb074f0ca3b3102fa6e23aa303dae682f",
    "asm-all-5.0.3.jar": "09d44e6adddaab9fd89ea3164c439f71c755769fa8d3a940352ab3d2003b98ff",
}


FORGE_PATCHES_SHA256 = "f2d6c5ea99db1dce1644548bd59ecda4eb6724a4489e20305453675ab39b597a"
UNIMIXINS_SHA256 = "ad0ea4f92daf7bf7ec5c10e16258425e47929126954aea5d80df69ce26cd7318"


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
    for arg in ("base", "out", "jdk21", "libs", "forge-patches", "unimixins"):
        parser.add_argument(f"--{arg}", type=Path, required=True)
    args = parser.parse_args()
    if args.out.exists() or args.out.resolve() == args.base.resolve():
        parser.error("--out must be a new path")
    if hashlib.sha256(args.base.read_bytes()).hexdigest() != BASE_SHA256:
        parser.error("beta.63 requires the beta.62-WorldEntryWarmup JAR")
    for name, expected in LIBS_SHA256.items():
        if hashlib.sha256((args.libs / name).read_bytes()).hexdigest() != expected:
            parser.error("unexpected %s; use tools/ci/fetch_build_libs.sh" % name)
    for path, expected in ((args.forge_patches, FORGE_PATCHES_SHA256), (args.unimixins, UNIMIXINS_SHA256)):
        if hashlib.sha256(path.read_bytes()).hexdigest() != expected:
            parser.error("unexpected %s" % path.name)
    javac = str(args.jdk21 / "bin/javac")
    java = str(args.jdk21 / "bin/java")
    env = {"PATH": "/usr/bin:/bin"}

    with tempfile.TemporaryDirectory(dir=args.out.parent) as folder, zipfile.ZipFile(args.base) as base:
        names = base.namelist()
        if any(re.fullmatch(r"META-INF/[^/]+\.(?:SF|RSA|DSA|EC)", n, re.IGNORECASE) for n in names):
            parser.error("cannot modify a signed base JAR")
        work = Path(folder)

        # Java 8 bytecode, so FML's scanner can read the jar on any Java, but not --release 8: ClassPrefetch refers to
        # beta.59's ClassVault, which uses Java 21's own classes.
        classes = work / "classes"
        asm9 = os.pathsep.join(str(args.libs / j) for j in ("asm-9.7.jar", "asm-tree-9.7.jar", "asm-analysis-9.7.jar"))
        classpath = os.pathsep.join((str(args.base), str(args.forge_patches), asm9, str(args.unimixins)))
        subprocess.run([javac, "-source", "8", "-target", "8", "-proc:none", "-encoding", "UTF-8",
                        "-Xlint:all,-options,-classfile,-path,-removal,-deprecation", "-classpath", classpath, "-d", str(classes)]
                       + [str(p) for p in sorted((HERE / "src").rglob("*.java"))], check=True, env=env)
        added = added_classes(classes)
        expected_added = sorted(REPLACED)
        if added != expected_added:
            parser.error("unexpected compiler output: %s" % added)

        # Offline edits of the binary-only classes.
        tools = work / "tools"
        subprocess.run([javac, "-proc:none", "-encoding", "UTF-8", "-cp", asm9, "-d", str(tools),
                        str(VERSION_TOOL)], check=True, env=env)
        tool_cp = os.pathsep.join((str(tools), asm9))
        subprocess.run([java, "-Xverify:all", "-cp", tool_cp, "com.akashic.compatlab.tools.PatchThePatcherVersion",
                        str(args.base), BASE_VERSION, OUTPUT_VERSION, str(work / "mod.class")], check=True, env=env)

        replacements = {
            MANIFEST: bump(base.read(MANIFEST), MANIFEST),
            MCMOD: bump(base.read(MCMOD), MCMOD),
            MOD_CLASS: (work / "mod.class").read_bytes(),
            LIST: (HERE / "resources" / LIST).read_bytes(),
        }
        replacements.update({name: (classes / name).read_bytes() for name in REPLACED})
        if sorted(replacements) != CHANGED:
            parser.error("unexpected replacement set")

        built = work / "beta63.jar"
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
