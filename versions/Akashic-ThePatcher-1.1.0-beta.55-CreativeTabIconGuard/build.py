#!/usr/bin/env python3
"""Build Akashic-ThePatcher beta.55 from the beta.54-ChromaShadowGuard JAR."""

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
BASE_VERSION = "1.1.0-beta.54"
BASE_SHA256 = "d25e414fd3f439027059cf86e20a31be24f70e53a053e7efdebda227b1d3958a"
OUTPUT_VERSION = "1.1.0-beta.55"
CONFIG = "mixins.akashiccreativetabicon.json"
CLASS = "com/akashic/thepatcher/module/creativetab/mixin/MixinGuiContainerCreativeIcon.class"
MOD_CLASS = "com/akashic/thepatcher/AkashicThePatcherMod.class"
UNIMIXINS_SHA256 = "ad0ea4f92daf7bf7ec5c10e16258425e47929126954aea5d80df69ce26cd7318"


def add_config(manifest):
    plugin = b"FMLCorePlugin: com.akashic.thepatcher.core.AkashicThePatcherLoadingPlugin"
    # Read the base manifest without altering its newline convention, including folded headers.
    newline = b"\r\n" if b"\r\n" in manifest else b"\n"
    lines = manifest.split(newline)
    version_header = b"Implementation-Version: " + BASE_VERSION.encode("ascii")
    if plugin not in lines or lines.count(version_header) != 1:
        raise ValueError("beta.55 requires the original beta.54-ChromaShadowGuard JAR")
    lines[lines.index(version_header)] = b"Implementation-Version: " + OUTPUT_VERSION.encode("ascii")
    starts = [i for i, line in enumerate(lines) if line.startswith(b"MixinConfigs: ")]
    if len(starts) != 1:
        raise ValueError("expected one MixinConfigs manifest header")
    start = starts[0]
    end = start + 1
    while end < len(lines) and lines[end].startswith(b" "):
        end += 1
    header = lines[start] + b"".join(line[1:] for line in lines[start + 1:end])
    if CONFIG.encode("ascii") in [name.strip() for name in header.partition(b": ")[2].split(b",")]:
        raise ValueError("the creative tab guard is already registered")
    header += b"," + CONFIG.encode("ascii")
    # The JAR manifest format folds physical lines at 72 bytes.
    lines[start:end] = [header[:72]] + [b" " + header[i:i + 71] for i in range(72, len(header), 71)]
    return newline.join(lines)


def update_mcmod_info(info):
    mods = [mod for mod in json.loads(info) if mod.get("modid") == "akashicthepatcher"]
    if len(mods) != 1 or mods[0].get("version") != BASE_VERSION:
        raise ValueError("expected Akashic-ThePatcher beta.54 in mcmod.info")
    version_pattern = rb'("version"\s*:\s*")' + re.escape(BASE_VERSION.encode("ascii")) + rb'"'
    updated, count = re.subn(version_pattern, rb'\g<1>' + OUTPUT_VERSION.encode("ascii") + b'"', info)
    if count != 1:
        raise ValueError("expected one beta.54 version field in mcmod.info")
    return updated


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ("base", "out", "jdk21", "libs", "minecraft-srg"):
        parser.add_argument(f"--{arg}", type=Path, required=True)
    args = parser.parse_args()
    if args.out.exists() or args.out.resolve() == args.base.resolve():
        parser.error("--out must be a new path")
    if hashlib.sha256(args.base.read_bytes()).hexdigest() != BASE_SHA256:
        parser.error("beta.55 requires the verified beta.54-ChromaShadowGuard JAR")
    unimixins = args.libs / "+unimixins-all-1.7.10-0.3.1.jar"
    if hashlib.sha256(unimixins.read_bytes()).hexdigest() != UNIMIXINS_SHA256:
        parser.error("expected the pinned UniMixins 0.3.1 JAR from tools/ci/fetch_build_libs.sh")

    with tempfile.TemporaryDirectory(dir=args.out.parent) as folder, zipfile.ZipFile(args.base) as base:
        try:
            replacements = {"META-INF/MANIFEST.MF": add_config(base.read("META-INF/MANIFEST.MF")),
                            "mcmod.info": update_mcmod_info(base.read("mcmod.info"))}
        except (ValueError, KeyError) as exc:
            parser.error(str(exc))
        if {CLASS, CONFIG}.intersection(base.namelist()):
            parser.error("base JAR already contains the creative tab guard")
        if any(re.fullmatch(r"META-INF/[^/]+\.(?:SF|RSA|DSA|EC)", name, re.IGNORECASE) for name in base.namelist()):
            parser.error("cannot modify a signed base JAR")
        work = Path(folder)
        classes = work / "classes"
        classpath = os.pathsep.join(map(str, (args.minecraft_srg, unimixins, args.libs / "log4j-api.jar")))
        subprocess.run([str(args.jdk21 / "bin/javac"), "--release", "8", "-proc:none", "-encoding", "UTF-8",
                        "-classpath", classpath, "-d", str(classes), str(HERE / "src" / CLASS.replace(".class", ".java"))],
                       check=True)
        mod_class = work / "AkashicThePatcherMod.class"
        subprocess.run([str(args.jdk21 / "bin/java"), "-cp", str(args.libs / "asm-9.7.jar"), str(VERSION_TOOL),
                        str(args.base), BASE_VERSION, OUTPUT_VERSION, str(mod_class)], check=True)
        replacements[MOD_CLASS] = mod_class.read_bytes()

        built = work / "guard.jar"
        with zipfile.ZipFile(built, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as out:
            for entry in base.infolist():
                payload = replacements[entry.filename] if entry.filename in replacements else base.read(entry)
                out.writestr(entry, payload)
            for name, source in ((CLASS, classes / CLASS), (CONFIG, HERE / "resources" / CONFIG)):
                entry = zipfile.ZipInfo(name, (2026, 12, 5, 0, 0, 0))
                out.writestr(entry, source.read_bytes(), compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
        # The destination was checked before the build. Link without overwriting if it appeared in the meantime.
        os.link(built, args.out)


if __name__ == "__main__":
    main()
