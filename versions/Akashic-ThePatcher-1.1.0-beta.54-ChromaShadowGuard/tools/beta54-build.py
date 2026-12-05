"""Build and gate 1.1.0-beta.54-ChromaShadowGuard from the beta.53 release JAR.

    python3 beta54-build.py --jdk8 <jdk8 home> --jdk21 <jdk21 home> --libs <dir> --out <output.jar>

--libs: tools/ci/fetch_build_libs.sh (uses launchwrapper-1.12, asm-all-5.0.3, the ASM 9.7 jars and
+unimixins-all-1.7.10-0.3.1).

Akashic Chromatic Expansion 1.33.2 x the client's Electroblob's Wizardry 1.1.6: the addon's late mixin
compat.emp.WizardryForcefieldMixin (config mixins.akashicchroma.late.json, "required": true) shadows
EntityForcefield.ownerName / ownerCache, fields of the server's Wizardry build. The client's Wizardry has neither, Mixin
fails the config and the client stops in pre-init (InvalidMixinException: @Shadow field ownerName was not located in the
target class electroblob.wizardry.entity.construct.EntityForcefield; NoClassDefFoundError in
WizardryRegistry.registerEntities).

beta.54 = beta.53 +
  ChromaShadowGuardTransformer (client only, @MixinSafeTransformer, registered last, after beta.53's water pass fix)
    armed only when mixins.akashicchroma.late.json is on the class path
    for each mixin class of br.com.redeakashic.chromaabilities.mixin: a @Shadow field that none of its targets has
      (read from the installed jars) becomes the mixin's own private field akashicpatcher$<name> (always empty), with
      every access in the mixin; nothing else changes; shadows that resolve are left alone
    fails closed per field (no readable target, present in some targets only, other type, static); ASM verifier;
      -Dakashic.chromaShadowGuard.disable=true
  AkashicThePatcherLoadingPlugin.getASMTransformerClass: one register call added (tools/PatchBeta54Plugin.java)

Gates (results in reports/final-build-audit.json):
  * deterministic double build; entries: plugin, mod class, manifest, mcmod.info changed, the transformer added,
    the rest byte-identical to beta.53; class major <= 52; plugin: only getASMTransformerClass differs
  * registration on the JVM verifier: client = beta.53's list + ChromaShadowGuardTransformer last; server = beta.53's
  * Mixingasm's trust rule with the real UniMixins 0.3.1 jar: trusted; without UniMixins the class still loads
  * ChromaShadowGuardGate (-Xverify:all) on the real Akashic Chromatic Expansion 1.33.2 mixin sources
    (WizardryForcefieldMixin, WizardryPlayerInventoryBondMixin, compiled against the real UniMixins annotations):
    patched with the upstream 1.7.10 EntityForcefield shape (ownerName/ownerCache become own fields, the other
    shadows and every injector unchanged); untouched with the server's shape, with a field of another type, with the
    kill-switch, without the addon's mixin config, and with beta.53
"""
import argparse
import hashlib
import json
import pathlib
import re
import struct
import subprocess
import tempfile
import zipfile

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent
REPO = ROOT.parent.parent
BASE = REPO / "releases/v1.1.0-beta.53-NeoStatesDragonApiWaterPass/!Akashic-ThePatcher-1.1.0-beta.53-NeoStatesDragonApiWaterPass.jar"
BASE_SHA = "17ab2facd1e35ef1871987731e6ca4bbf9a0b68237d3d29dd0a23e18084905e3"
OLD = "1.1.0-beta.53"
NEW = "1.1.0-beta.54"

THIRD_PARTY = {
    "asm-9.7.jar": "adf46d5e34940bdf148ecdd26a9ee8eea94496a72034ff7141066b3eea5c4e9d",
    "asm-tree-9.7.jar": "62f4b3bc436045c1acb5c3ba2d8ec556ec3369093d7f5d06c747eb04b56d52b1",
    "asm-analysis-9.7.jar": "7bc6bcbc21379948a0c8c467fb0f864206e5b818f6bc0b546872f5c9f941556f",
    "asm-util-9.7.jar": "37a6414d36641973f1af104937c95d6d921b2ddb4d612c66c5a9f2b13fc14211",
    "launchwrapper-1.12.jar": "57f402b626d16cc2705bf2a37add7adbb074f0ca3b3102fa6e23aa303dae682f",
    "asm-all-5.0.3.jar": "09d44e6adddaab9fd89ea3164c439f71c755769fa8d3a940352ab3d2003b98ff",
    "+unimixins-all-1.7.10-0.3.1.jar": "ad0ea4f92daf7bf7ec5c10e16258425e47929126954aea5d80df69ce26cd7318",
}
ASM9 = ("asm-9.7.jar", "asm-tree-9.7.jar", "asm-analysis-9.7.jar", "asm-util-9.7.jar")
RUNTIME = ("launchwrapper-1.12.jar", "asm-all-5.0.3.jar")
UNIMIXINS = "+unimixins-all-1.7.10-0.3.1.jar"

PKG = "com/akashic/thepatcher/module/chromashadow/"
SOURCES = [ROOT / "src" / PKG / "ChromaShadowGuardTransformer.java"]
EXPECTED_ADDED = sorted([PKG + "ChromaShadowGuardTransformer.class"])
PLUGIN = "com/akashic/thepatcher/core/AkashicThePatcherLoadingPlugin.class"
MOD = "com/akashic/thepatcher/AkashicThePatcherMod.class"
MANIFEST = "META-INF/MANIFEST.MF"
MCMOD = "mcmod.info"
EXPECTED_CHANGED = sorted([MANIFEST, MOD, PLUGIN, MCMOD])
TRANSFORMER = "com.akashic.thepatcher.module.chromashadow.ChromaShadowGuardTransformer"
KILL = ["-Dakashic.chromaShadowGuard.disable=true"]
FORCEFIELD = "br.com.redeakashic.chromaabilities.mixin.compat.emp.WizardryForcefieldMixin"
BOND = "br.com.redeakashic.chromaabilities.mixin.bond.WizardryPlayerInventoryBondMixin"


def sha(data):
    return hashlib.sha256(data).hexdigest()


def major(data):
    return struct.unpack_from(">H", data, 6)[0]


def readzip(path):
    with zipfile.ZipFile(str(path)) as z:
        assert z.testzip() is None
        return {n: z.read(n) for n in z.namelist() if not n.endswith("/")}


def make_zip(content, target):
    stamp = (2026, 11, 30, 12, 0, 0)
    with zipfile.ZipFile(str(target), "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for name in sorted(content):
            info = zipfile.ZipInfo(name, stamp)
            info.create_system = 3
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            z.writestr(info, content[name], compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
    with zipfile.ZipFile(str(target)) as z:
        assert z.testzip() is None


def run(cmd, expect=None):
    proc = subprocess.run([str(c) for c in cmd], stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                          timeout=1800, env={"PATH": "/usr/bin:/bin"})
    text = proc.stdout.decode("utf-8", "replace")
    text = "\n".join(l for l in text.splitlines() if not l.startswith("Picked up JAVA_TOOL_OPTIONS"))
    if proc.returncode != 0 or (expect and expect not in text):
        raise SystemExit("FAILED: %s\n%s" % (" ".join(map(str, cmd)), text[-4000:]))
    return text


def cp(*parts):
    return ":".join(str(p) for p in parts)


def libjars(args, names):
    return cp(*(pathlib.Path(args.libs) / j for j in names))


def javac(args, *rest):
    return run([pathlib.Path(args.jdk21) / "bin/javac", "--release", "8", "-nowarn", "-encoding", "UTF-8"] + list(rest))


def compile_dir(args, source_dir, target, *classpath):
    javac(args, *(["-cp", cp(*classpath)] if classpath else []), "-d", target, *sorted(source_dir.rglob("*.java")))
    return target


def build(args, work):
    classes = work / "classes"
    stubs = compile_dir(args, ROOT / "stubs", work / "stubs")
    javac(args, "-Xlint:all,-options", "-Werror", "-cp", cp(BASE, libjars(args, RUNTIME), stubs),
          "-d", classes, *SOURCES)
    built = sorted(p.relative_to(classes).as_posix() for p in classes.rglob("*.class"))
    assert built == EXPECTED_ADDED, built

    tools = work / "tools"
    javac(args, "-cp", libjars(args, ASM9), "-d", tools, HERE / "PatchThePatcherVersion.java", HERE / "PatchBeta54Plugin.java")
    java21 = pathlib.Path(args.jdk21) / "bin/java"
    run([java21, "-Xverify:all", "-cp", cp(tools, libjars(args, ASM9)), "com.akashic.compatlab.tools.PatchThePatcherVersion",
         BASE, OLD, NEW, work / "mod/AkashicThePatcherMod.class"], "THEPATCHER_VERSION_PATCH PASS")
    run([java21, "-Xverify:all", "-cp", cp(tools, libjars(args, ASM9)), "com.akashic.compatlab.tools.PatchBeta54Plugin",
         BASE, work / "plugin/AkashicThePatcherLoadingPlugin.class"], "BETA54_PATCH PASS")

    content = readzip(BASE)
    for name in EXPECTED_ADDED:
        assert name not in content
        content[name] = (classes / name).read_bytes()
    content[PLUGIN] = (work / "plugin/AkashicThePatcherLoadingPlugin.class").read_bytes()
    content[MOD] = (work / "mod/AkashicThePatcherMod.class").read_bytes()
    for name in (MANIFEST, MCMOD):
        text = content[name].decode("utf-8")
        assert text.count(OLD) == 1, name
        content[name] = text.replace(OLD, NEW).encode("utf-8")
    out = work / "out.jar"
    make_zip(content, out)
    return out.read_bytes()


def lines(text, *prefixes):
    return [l.strip() for l in text.splitlines() if l.strip().startswith(prefixes)]


def gates(args, jar, work):
    report = {}
    libs = pathlib.Path(args.libs).resolve()
    for name, expected in THIRD_PARTY.items():
        assert sha((libs / name).read_bytes()) == expected, "unexpected " + name
    report["third_party_sha256"] = dict(THIRD_PARTY)

    base, new = readzip(BASE), readzip(jar)
    assert not set(base) - set(new)
    added = sorted(set(new) - set(base))
    assert added == EXPECTED_ADDED, added
    changed = sorted(n for n in base if base[n] != new[n])
    assert changed == EXPECTED_CHANGED, changed
    for name in changed + added:
        if name.endswith(".class"):
            assert major(new[name]) <= 52, name
    report.update(entries=len(new), changed=changed, added=added, inherited_identical=len(base) - len(changed))

    java8 = pathlib.Path(args.jdk8) / "bin/java"
    runtime = libjars(args, RUNTIME)
    fml = compile_dir(args, ROOT / "test/fml-stubs", work / "fml")
    mc = compile_dir(args, ROOT / "test/mc-stubs", work / "mc")
    chroma = work / "chroma"  # -proc:none as the addon's build.sh (no Mixin annotation processor)
    javac(args, "-proc:none", "-cp", cp(mc, libs / UNIMIXINS), "-d", chroma, *sorted((ROOT / "test/chroma-src").rglob("*.java")))
    shapes = {s: compile_dir(args, ROOT / "test" / s, work / s, mc)
              for s in ("wizardry-client", "wizardry-server", "wizardry-nofield")}
    res = ROOT / "test/chroma-res"
    test = work / "test"
    javac(args, "-cp", cp(runtime, fml), "-d", test,
          *(ROOT / "test" / n for n in ("ChromaShadowGuardGate.java", "RegistrationGate.java", "NoMixingasmGate.java")))
    javac(args, "-cp", libs / UNIMIXINS, "-d", test / "mixingasm", ROOT / "test/MixingasmTrustGate.java")
    javac(args, "-cp", libjars(args, ASM9), "-d", test / "asm9", ROOT / "test/MethodDiff.java")

    old_file, new_file = work / "old.class", work / "new.class"
    old_file.write_bytes(base[PLUGIN])
    new_file.write_bytes(new[PLUGIN])
    text = run([java8, "-cp", cp(test / "asm9", libjars(args, ASM9)), "MethodDiff", old_file, new_file], "METHOD_DIFF")
    differing = re.search(r"differing=\[(.*?)\]", text).group(1)
    assert re.fullmatch(r"\d+ getASMTransformerClass\(\)\[Ljava/lang/String;", differing), text
    report["method_diff." + PLUGIN] = text.strip()

    lists = {}
    for label, version_jar in (("beta53", BASE), ("beta54", jar)):
        for side in ("CLIENT", "SERVER"):
            text = run([java8, "-Xverify:all", "-Dstub.side=" + side, "-cp", cp(test, version_jar, fml, runtime),
                        "RegistrationGate"], "REGISTRATION side=" + side)
            lists[(label, side)] = re.search(r"list=\[(.*)\]", text).group(1).split(", ")
            report["registration.%s.%s" % (label, side)] = re.search(r"REGISTRATION.*", text).group(0)
    assert lists[("beta54", "CLIENT")] == lists[("beta53", "CLIENT")] + [TRANSFORMER], lists[("beta54", "CLIENT")]
    assert lists[("beta54", "SERVER")] == lists[("beta53", "SERVER")], lists[("beta54", "SERVER")]

    text = run([java8, "-Xverify:all", "-cp", cp(test / "mixingasm", libs / UNIMIXINS, jar, runtime),
                "MixingasmTrustGate", TRANSFORMER, "trusted"], "MIXINGASM_TRUST PASS")
    report["mixingasm.beta54"] = text.strip().splitlines()[-1]
    text = run([java8, "-Xverify:all", "-cp", cp(test, jar, runtime), "NoMixingasmGate", TRANSFORMER], "NO_MIXINGASM PASS")
    report["without_unimixins"] = text.strip().splitlines()[-1]

    # "installed" = on the class path the transformer reads resources from
    client, server, nofield = shapes["wizardry-client"], shapes["wizardry-server"], shapes["wizardry-nofield"]
    cases = [
        ("beta54.client", jar, [], [res, client], FORCEFIELD, "patched", "ownerName,ownerCache"),
        ("beta54.client.bond", jar, [], [res, client], BOND, "unpatched", None),
        ("beta54.nofield.bond", jar, [], [res, nofield], BOND, "patched", "target"),
        ("beta54.nofield.forcefield", jar, [], [res, nofield], FORCEFIELD, "patched", "ownerCache"),
        ("beta54.server", jar, [], [res, server], FORCEFIELD, "unpatched", None),
        ("beta54.server.bond", jar, [], [res, server], BOND, "unpatched", None),
        ("beta54.disabled", jar, KILL, [res, client], FORCEFIELD, "unpatched", None),
        ("beta54.no-chroma-config", jar, [], [client], FORCEFIELD, "unpatched", None),
        ("beta53", BASE, [], [res, client], FORCEFIELD, "unpatched", None),
    ]
    for label, version_jar, flags, installed, mixin, expect, renamed in cases:
        cmd = [java8, "-Xverify:all"] + flags + ["-cp", cp(test, version_jar, fml, runtime, mc, libs / UNIMIXINS, *installed),
               "ChromaShadowGuardGate", chroma, mixin, expect] + ([renamed] if renamed else [])
        text = run(cmd, "CHROMA_SHADOW_GUARD_GATE PASS class=%s expect=%s" % (mixin, expect))
        report["gate." + label] = lines(text, "GATE", "CHROMA_SHADOW_GUARD_GATE", "[Akashic-ThePatcher]")
    return report


def main():
    parser = argparse.ArgumentParser()
    for name in ("--jdk8", "--jdk21", "--libs", "--out"):
        parser.add_argument(name, required=True)
    parser.add_argument("--report", default=str(ROOT / "reports/final-build-audit.json"))
    args = parser.parse_args()

    assert sha(BASE.read_bytes()) == BASE_SHA, "unexpected beta.53 base"
    builds = []
    for _ in range(2):
        with tempfile.TemporaryDirectory(prefix="beta54-") as tmp:
            builds.append(build(args, pathlib.Path(tmp)))
    assert builds[0] == builds[1], "non-deterministic build"
    out = pathlib.Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_bytes(builds[0])
    with tempfile.TemporaryDirectory(prefix="beta54-gates-") as tmp:
        report = gates(args, out.resolve(), pathlib.Path(tmp))
    report = dict({
        "version": NEW,
        "base": {"path": str(BASE.relative_to(REPO)), "sha256": BASE_SHA},
        "output": {"name": out.name, "sha256": sha(builds[0]), "bytes": len(builds[0])},
        "deterministic_rebuild": "PASS",
    }, **report)
    pathlib.Path(args.report).parent.mkdir(parents=True, exist_ok=True)
    pathlib.Path(args.report).write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print("BETA54_BUILD PASS sha256=%s bytes=%d" % (sha(builds[0]), len(builds[0])))


if __name__ == "__main__":
    main()
