#!/usr/bin/env python3
"""Build Akashic-ThePatcher beta.61 from the beta.60-AngelicaRgb257 JAR.

    python3 build.py --base <beta.60 jar> --out <new jar> --jdk21 <jdk21 home> --libs <fetch_build_libs.sh dir>
        [--mcp-classes <new dir>]

beta.61 = beta.60 with a new HologramFastPath: a hologram line with a wrongly typed value in its synced data no longer
stops the client (see README.md). The class is compiled against MCP-named stubs (beta.43's, with this folder's on top)
and renamed to SRG by beta.43's ReobfHooks. --mcp-classes keeps the MCP-named copy, for the gate.
"""

import argparse
import hashlib
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import zipfile


HERE = Path(__file__).resolve().parent
BETA43 = HERE.parent / "Akashic-ThePatcher-1.1.0-beta.43-HologramFastPath"
VERSION_TOOL = HERE.parent / "Akashic-ThePatcher-1.1.0-beta.54-ChromaShadowGuard/tools/PatchThePatcherVersion.java"
REOBF_TOOL = BETA43 / "tools/ReobfHooks.java"
BASE_VERSION = "1.1.0-beta.60"
BASE_SHA256 = "272e415eda42562a13be4a889a2240fbaaf7dac678d5021b8d23b37dc0a041d0"
OUTPUT_VERSION = "1.1.0-beta.61"

HOOKS = "com/akashic/hologramfastpath/HologramFastPath"
MOD_CLASS = "com/akashic/thepatcher/AkashicThePatcherMod.class"
MANIFEST = "META-INF/MANIFEST.MF"
MCMOD = "mcmod.info"
LIBS_SHA256 = {
    "asm-9.7.jar": "adf46d5e34940bdf148ecdd26a9ee8eea94496a72034ff7141066b3eea5c4e9d",
    "asm-tree-9.7.jar": "62f4b3bc436045c1acb5c3ba2d8ec556ec3369093d7f5d06c747eb04b56d52b1",
    "asm-analysis-9.7.jar": "7bc6bcbc21379948a0c8c467fb0f864206e5b818f6bc0b546872f5c9f941556f",
    "launchwrapper-1.12.jar": "57f402b626d16cc2705bf2a37add7adbb074f0ca3b3102fa6e23aa303dae682f",
    "asm-all-5.0.3.jar": "09d44e6adddaab9fd89ea3164c439f71c755769fa8d3a940352ab3d2003b98ff",
    "lwjgl-2.9.1.jar": "c118f8d84313980f79e1e7f7ae4b14b10c2f20c77ea4a1c29f6f0b02bc139077",
}


def bump(data, name):
    """Replace the one occurrence of the base version in a text entry, keeping its bytes otherwise."""
    pattern = re.escape(BASE_VERSION.encode("ascii")) + rb"(?![0-9])"
    updated, count = re.subn(pattern, OUTPUT_VERSION.encode("ascii"), data)
    if count != 1:
        raise ValueError("expected one %s in %s, found %d" % (BASE_VERSION, name, count))
    return updated


def overlay(*trees):
    """The .java files of the trees; a later tree's file replaces the same path of an earlier one."""
    files = {}
    for tree in trees:
        files.update({p.relative_to(tree): p for p in tree.rglob("*.java")})
    return [str(files[key]) for key in sorted(files)]


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    for arg in ("base", "out", "jdk21", "libs"):
        parser.add_argument(f"--{arg}", type=Path, required=True)
    parser.add_argument("--mcp-classes", type=Path)
    args = parser.parse_args()
    if args.out.exists() or args.out.resolve() == args.base.resolve():
        parser.error("--out must be a new path")
    if hashlib.sha256(args.base.read_bytes()).hexdigest() != BASE_SHA256:
        parser.error("beta.61 requires the beta.60-AngelicaRgb257 JAR")
    for name, expected in LIBS_SHA256.items():
        if hashlib.sha256((args.libs / name).read_bytes()).hexdigest() != expected:
            parser.error("unexpected %s; use tools/ci/fetch_build_libs.sh" % name)
    java = str(args.jdk21 / "bin/java")
    env = {"PATH": "/usr/bin:/bin"}
    asm9 = os.pathsep.join(str(args.libs / j) for j in ("asm-9.7.jar", "asm-tree-9.7.jar", "asm-analysis-9.7.jar"))

    def javac(*options):
        subprocess.run([str(args.jdk21 / "bin/javac"), "-proc:none", "-encoding", "UTF-8"] + list(options), check=True, env=env)

    with tempfile.TemporaryDirectory(dir=args.out.parent) as folder, zipfile.ZipFile(args.base) as base:
        if any(re.fullmatch(r"META-INF/[^/]+\.(?:SF|RSA|DSA|EC)", n, re.IGNORECASE) for n in base.namelist()):
            parser.error("cannot modify a signed base JAR")
        work = Path(folder)
        stubs, mcp, srg, tools = (work / n for n in ("stubs", "mcp", "srg", "tools"))
        javac("--release", "8", "-Xlint:-options", "-d", str(stubs), *overlay(BETA43 / "stubs", HERE / "stubs"))
        classpath = os.pathsep.join([str(stubs), str(args.base)]
                                    + [str(args.libs / j) for j in ("launchwrapper-1.12.jar", "asm-all-5.0.3.jar", "lwjgl-2.9.1.jar")])
        javac("--release", "8", "-Xlint:all,-options", "-Werror", "-cp", classpath, "-d", str(mcp),
              str(HERE / "src" / (HOOKS + ".java")))
        if [p.relative_to(mcp).as_posix() for p in mcp.rglob("*.class")] != [HOOKS + ".class"]:
            parser.error("unexpected compiler output")
        javac("-cp", asm9, "-d", str(tools), str(VERSION_TOOL), str(REOBF_TOOL))
        tool_cp = os.pathsep.join((str(tools), asm9))
        subprocess.run([java, "-Xverify:all", "-cp", tool_cp, "com.akashic.compatlab.tools.ReobfHooks",
                        str(HERE / "tools/srg-members.txt"), str(mcp), str(srg)], check=True, env=env)
        subprocess.run([java, "-Xverify:all", "-cp", tool_cp, "com.akashic.compatlab.tools.PatchThePatcherVersion",
                        str(args.base), BASE_VERSION, OUTPUT_VERSION, str(work / "mod.class")], check=True, env=env)

        replacements = {
            MANIFEST: bump(base.read(MANIFEST), MANIFEST),
            MCMOD: bump(base.read(MCMOD), MCMOD),
            MOD_CLASS: (work / "mod.class").read_bytes(),
            HOOKS + ".class": (srg / (HOOKS + ".class")).read_bytes(),
        }
        built = work / "beta61.jar"
        with zipfile.ZipFile(built, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
            for entry in base.infolist():
                payload = replacements.pop(entry.filename) if entry.filename in replacements else base.read(entry)
                out.writestr(entry, payload)
        if replacements:
            parser.error("not in the base JAR: %s" % sorted(replacements))
        with zipfile.ZipFile(built) as check:
            if check.testzip() is not None:
                parser.error("corrupt output")
        if args.mcp_classes:
            shutil.copytree(mcp, args.mcp_classes)
        # The destination was checked before the build. Link without overwriting if it appeared in the meantime.
        os.link(built, args.out)


if __name__ == "__main__":
    main()
