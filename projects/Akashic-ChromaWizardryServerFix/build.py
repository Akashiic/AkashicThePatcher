"""Build and gate Akashic-ChromaWizardryServerFix-<version>.jar (deterministic: fixed entry order and timestamps).

    python3 build.py --jdk8 <jdk8 home> --jdk21 <jdk21 home> --libs <dir> --out <jar>

--libs: tools/ci/fetch_build_libs.sh of this repository (launchwrapper-1.12, asm-all-5.0.3, log4j-api,
+unimixins-all-1.7.10-0.3.1). FML is compiled against the stubs in test/fml-stubs (only IFMLLoadingPlugin,
FMLLaunchHandler and Side are used; the stubs are never shipped).

Gates (ServerFixGate, -Xverify:all, on the real AkashicLateMixins of Akashic Chromatic Expansion 1.33.2):
  * dedicated server + Electroblob's Wizardry 1.1.6 shape: compat.emp.WizardryForcefieldMixin is left out of the list,
    every other entry is the same and in the same order; a second pass changes nothing
  * dedicated server + a Wizardry with ownerName/ownerCache: list unchanged
  * client: no transformer registered, list unchanged
  * kill-switch -Dakashic.chromaWizardryServerFix.disable=true: list unchanged
"""
import argparse, hashlib, pathlib, subprocess, tempfile, zipfile

VERSION = "1.0.0"
HERE = pathlib.Path(__file__).resolve().parent
EPOCH = (2026, 11, 30, 0, 0, 0)
LIBS = ("launchwrapper-1.12.jar", "asm-all-5.0.3.jar", "log4j-api.jar")
UNIMIXINS = "+unimixins-all-1.7.10-0.3.1.jar"


def run(cmd, expect=None):
    p = subprocess.run([str(c) for c in cmd], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, env={"PATH": "/usr/bin:/bin"})
    text = "\n".join(l for l in p.stdout.decode("utf-8", "replace").splitlines() if not l.startswith("Picked up"))
    if p.returncode != 0 or (expect and expect not in text):
        raise SystemExit("FAILED: %s\n%s" % (" ".join(map(str, cmd)), text[-4000:]))
    return text


def cp(*parts):
    return ":".join(str(p) for p in parts)


def javac(a, *rest):
    return run([pathlib.Path(a.jdk21) / "bin/javac", "--release", "8", "-nowarn", "-encoding", "UTF-8", "-proc:none"] + list(rest))


def build(a, work):
    libs = [pathlib.Path(a.libs) / j for j in LIBS]
    fml = work / "fml"
    javac(a, "-d", fml, *sorted((HERE / "test/fml-stubs").rglob("*.java")))
    classes = work / "classes"
    javac(a, "-g:source,lines", "-cp", cp(fml, *libs), "-d", classes, *sorted((HERE / "src/main/java").rglob("*.java")))
    entries = {"META-INF/MANIFEST.MF": (HERE / "src/main/resources/MANIFEST.MF").read_bytes()}
    for p in sorted(classes.rglob("*.class")):
        entries[p.relative_to(classes).as_posix()] = p.read_bytes()
    out = work / "out.jar"
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        for name, data in entries.items():
            info = zipfile.ZipInfo(name, EPOCH)
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            z.writestr(info, data)
    return out.read_bytes()


def gates(a, jar, work):
    libs = [pathlib.Path(a.libs) / j for j in LIBS]
    t = HERE / "test"
    fml = work / "fml"
    javac(a, "-d", fml, *sorted((t / "fml-stubs").rglob("*.java")))
    mc = work / "mc"
    javac(a, "-d", mc, *sorted((t / "mc-stubs").rglob("*.java")), *sorted((t / "addon-stubs").rglob("*.java")))
    addon = work / "addon"
    javac(a, "-cp", cp(mc, fml, pathlib.Path(a.libs) / UNIMIXINS), "-d", addon, *sorted((t / "addon-src").rglob("*.java")))
    shapes = {}
    for s in ("wizardry-1.1.6", "wizardry-owner-fields"):
        shapes[s] = work / s
        javac(a, "-cp", mc, "-d", shapes[s], *sorted((t / s).rglob("*.java")))
    test = work / "test"
    javac(a, "-cp", cp(*libs), "-d", test, t / "ServerFixGate.java")
    java8 = pathlib.Path(a.jdk8) / "bin/java"
    report = []
    cases = [
        ("server, Wizardry 1.1.6", "SERVER", [], "wizardry-1.1.6", "dropped"),
        ("server, Wizardry with owner fields", "SERVER", [], "wizardry-owner-fields", "unchanged"),
        ("client, Wizardry 1.1.6", "CLIENT", [], "wizardry-1.1.6", "unchanged"),
        ("server, kill-switch", "SERVER", ["-Dakashic.chromaWizardryServerFix.disable=true"], "wizardry-1.1.6", "unchanged"),
    ]
    for label, side, flags, shape, expect in cases:
        text = run([java8, "-Xverify:all", "-Dstub.side=" + side] + flags +
                   ["-cp", cp(test, jar, fml, mc, addon, shapes[shape], pathlib.Path(a.libs) / UNIMIXINS,
                              *libs, pathlib.Path(a.libs) / "log4j-core.jar"),
                    "ServerFixGate", addon, expect], "SERVER_FIX_GATE PASS expect=" + expect)
        report.append(label + ": " + " | ".join(l for l in text.splitlines() if "GATE" in l or "AkashicChromaWizardryServerFix" in l or "late mixin" in l.lower()))
    return report


def main():
    ap = argparse.ArgumentParser()
    for n in ("--jdk8", "--jdk21", "--libs", "--out"):
        ap.add_argument(n, required=True)
    a = ap.parse_args()
    builds = []
    for _ in range(2):
        with tempfile.TemporaryDirectory() as tmp:
            builds.append(build(a, pathlib.Path(tmp)))
    assert builds[0] == builds[1], "non-deterministic build"
    out = pathlib.Path(a.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_bytes(builds[0])
    with tempfile.TemporaryDirectory() as tmp:
        for line in gates(a, out.resolve(), pathlib.Path(tmp)):
            print("GATE", line)
    print("BUILT", out.name, hashlib.sha256(builds[0]).hexdigest(), len(builds[0]))


if __name__ == "__main__":
    main()
