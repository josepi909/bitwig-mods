#!/usr/bin/env python3
"""Build Project: Project Preview (a BML mod) on this Mac, following docs/sdk/building.md of the BML install.

    python3 build.py            build into dist/project-browser/ (the installable mod folder)
    python3 build.py --check    ... and run BML's offline preparation on it (PREPARE_OK), in a scratch
                                copy of the loader so the running Bitwig is untouched: on the Bitwig
                                Patchbay starts (/Applications/Bitwig Studio.app) together with every
                                other mod enabled in Patchbay, and on each other Bitwig in /Applications
                                that an installed map pack supports with the mod alone
    python3 build.py --install  ... and copy it into the BML install's mods/ folder
    python3 build.py --source DIR   build another mod folder in this layout (its mod.json, src/, README,
                                images/, package/, build.json), e.g. the upstream mod's folder in a
                                noctweaks checkout; dist/<its id>/ here, the remapped jar cache shared

Steps (the documented ones, adapted): the kit's compile-jar on a copy of the installed Bitwig jar
renamed to 6.1.4 Windows names (tools/bwjar_remap.py, since the mod is written in those names; the
jar is Bitwig 6.1.7's, from "Bitwig Studio 6.1.7.app" or BITWIG_APP, checked against the 6.1.7 map
pack), javac --release 21, the kit's finish (checks every
@Hook against that jar, writes hooks.json, rewrites the classes), helper.jar, the finished mod.json
assembled from mod.json + hooks.json, README, images and package files, and uses.tsv.

Needs: a JDK with javac 21 or later (JAVA_HOME, or Homebrew's openjdk), Bitwig Studio (its bundled
Java 25 runs the mod kit), the BML install (BML_HOME or the Patchbay default).
"""
from __future__ import annotations

import hashlib
import json
import os
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
SRC = HERE                              # the mod folder being built (--source), HERE by default
MOD_ID = "project-browser"              # from SRC/mod.json once main() has read it
def _newest_bml() -> Path:
    installs = Path.home() / "Library/Application Support/PatchbayLauncher/installs"
    found = sorted(installs.glob("BML-*-macos"), key=lambda p: p.stat().st_mtime)
    return found[-1] if found else installs / "BML-0.36.0-dev.17-macos"


BML = Path(os.environ.get("BML_HOME") or _newest_bml())
# The Bitwig the mod compiles against: 6.1.7, the build MAP_PACK translates to. Patchbay starts
# RUN_APP, which can be another version (6.1.10 since 3 Dec 2026), checked by --check.
COMPILE_APP = Path(os.environ.get("BITWIG_APP") or "/Applications/Bitwig Studio 6.1.7.app")
RUN_APP = Path("/Applications/Bitwig Studio.app")
BITWIG_JAVA_HOME = COMPILE_APP / "Contents/PlugIns/JavaVM-x64.bundle/Contents/Home"
BITWIG_JAR = COMPILE_APP / "Contents/Java/bitwig.jar"
LIBS_JAR = COMPILE_APP / "Contents/Java/libs.jar"
WORK = HERE / "build"               # scratch: remapped jar, compile jar, classes, hooks.json
DIST = HERE / "dist" / MOD_ID
# The same mod under other ids (comparison builds): never on together, so never checked together.
SAME_MOD = ("project-browser",)
MAP_PACK = BML / "maps" / "macos-6.1.7-map1" / "remap" / "windows-6.1.4__macos-6.1.7.tsv.gz"


def jdk_bin() -> Path:
    user_jvms = sorted(str(p) for p in (Path.home() / "Library/Java/JavaVirtualMachines").glob("*/Contents/Home"))
    for cand in [os.environ.get("JAVA_HOME"), *reversed(user_jvms), "/opt/homebrew/opt/openjdk",
                 "/opt/homebrew/opt/openjdk@21", "/usr/local/opt/openjdk"]:
        if cand and (Path(cand) / "bin" / "javac").exists():
            out = subprocess.run([str(Path(cand) / "bin" / "javac"), "-version"], capture_output=True, text=True)
            try:
                major = int((out.stdout + out.stderr).split()[-1].split(".")[0])
            except (IndexError, ValueError):
                continue
            if major >= 21:
                return Path(cand) / "bin"
            print(f"  (skipping {cand}: javac {major} is older than 21)")
    raise SystemExit("no JDK with javac 21+ found: set JAVA_HOME or install Homebrew's openjdk")


def run(cmd, **kw):
    print("  $", " ".join(str(c) for c in cmd)[:300])
    subprocess.run([str(c) for c in cmd], check=True, **kw)


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def remapped_jar() -> Path:
    """The installed Bitwig jar with 6.1.4 Windows names, rebuilt when the jar or the map changes."""
    stamp = WORK / "bitwig-614names.stamp"
    out = WORK / "bitwig-614names.jar"
    if not BITWIG_JAR.is_file():
        raise SystemExit(f"no Bitwig at {COMPILE_APP}: set BITWIG_APP to the Bitwig 6.1.7 app")
    jar_hash = sha256(BITWIG_JAR)
    pack = MAP_PACK.parent.parent
    if jar_hash != json.loads((pack / "map.json").read_text(encoding="utf-8"))["target_jar_sha256"]:
        raise SystemExit(f"{BITWIG_JAR} isn't the Bitwig {pack.name} is for: set BITWIG_APP to the Bitwig 6.1.7 app")
    want = f"{jar_hash} {sha256(MAP_PACK)}"
    if out.exists() and stamp.exists() and stamp.read_text() == want:
        return out
    print("remapping the installed Bitwig jar to 6.1.4 Windows names (a few minutes, once)")
    inverse = WORK / "inverse.tsv.gz"
    run([sys.executable, HERE / "tools" / "invert_map.py", MAP_PACK, BITWIG_JAR, inverse])
    run([sys.executable, HERE / "tools" / "bwjar_remap.py", BITWIG_JAR, out, inverse])
    stamp.write_text(want)
    (WORK / "bitwig614-compile.jar").unlink(missing_ok=True)
    return out


def compile_jar(bitwig614: Path) -> Path:
    out = WORK / "bitwig614-compile.jar"
    if not out.exists():
        run([BITWIG_JAVA_HOME / "bin" / "java", "-jar", BML / "modkit" / "bml-modkit.jar", "compile-jar", bitwig614, out])
    return out


def target_id(t: dict, targets: dict) -> str:
    for tid, existing in targets.items():
        if existing == t:
            return tid
    if t["kind"] == "class":
        base = t["class"]
    else:
        base = f"{t['owner']}.{t['name']}"
    base = base.replace("/", ".").replace("$", "_")
    base = "".join(ch for ch in base if ch.isalnum() or ch in "_.-")
    tid, n = base, 1
    while tid in targets:
        n += 1
        tid = f"{base}-{n}"
    targets[tid] = t
    return tid


def framework_jars() -> list[Path]:
    """The helper.jar of each framework in build.json's classpath_mods ("<id>@<version>"), taken from the
    BML install's mods/ folder, for javac and the kit's finish (docs/sdk/building.md, step 3)."""
    build = SRC / "build.json"
    names = json.loads(build.read_text(encoding="utf-8")).get("classpath_mods", []) if build.is_file() else []
    jars = []
    for name in names:
        fid, _, version = name.partition("@")
        folder = BML / "mods" / fid
        jar = folder / "helper.jar"
        if not jar.is_file():
            raise SystemExit(f"{fid} isn't installed in {BML / 'mods'} (build.json's classpath_mods names it)")
        have = json.loads((folder / "mod.json").read_text(encoding="utf-8"))["mod"]["version"]
        if version and have != version:
            print(f"note: compiling against {fid} {have}; build.json names {version}")
        jars.append(jar)
    return jars


def finished_manifest(source: dict, hooks: dict) -> dict:
    """docs/sdk/building.md, 'The finished mod.json'."""
    m = json.loads(json.dumps(source))
    targets = m.setdefault("targets", {})
    out_hooks = m.setdefault("hooks", [])
    for h in hooks.get("hooks", []):
        entry = {"id": h["id"], "target": target_id(h["target"], targets), "transform": h["transform"]}
        if "returns" in h:
            entry["returns"] = h["returns"]
        if "method_from" in h:
            entry["method"] = {"from_target": target_id(h["method_from"], targets)}
            entry["body"] = {"template": h["body"]}
        if "match" in h:
            mt = h["match"]
            if "target" in mt:
                entry["match"] = {"opcode": mt["opcode"], "target": target_id(mt["target"], targets), "occurrence": mt["occurrence"]}
            else:
                entry["match"] = {k: mt[k] for k in ("opcode", "owner", "name", "descriptor", "occurrence") if k in mt}
        entry["bridge"] = h["bridge"]
        out_hooks.append(entry)
    if hooks.get("hook_classes"):
        m["helper"] = {"jar": "helper.jar", "class": hooks["hook_classes"][0]}
    if hooks.get("fields"):
        fields = []
        for f in hooks["fields"]:
            owner = target_id(f["owner"], targets)
            fields.append({"id": f["id"], "owner": owner, "name": f["name"], "descriptor": f["descriptor"]})
        m["fields"] = fields
    if hooks.get("access"):
        m["opens"] = sorted(target_id(a, targets) for a in hooks["access"])
    ordered = {k: m[k] for k in ("manifest_version", "mod", "built_against", "helper", "targets", "hooks", "fields", "opens") if k in m}
    ordered.update({k: v for k, v in m.items() if k not in ordered})
    return ordered


ENABLED_MODS = Path.home() / "Library/Application Support/BML/enabled-mods.properties"


def enabled_mods() -> list[Path]:
    """The other mods Patchbay has enabled (by manifest id, from BML's enabled-mods.properties), so the
    offline check sees the hooks they place too: two mods replacing the same call fail preparation."""
    if not ENABLED_MODS.exists():
        return []
    enabled = set()
    for line in ENABLED_MODS.read_text(encoding="utf-8", errors="replace").splitlines():
        if line.startswith("mod.") and "=" in line:
            key, value = line.split("=", 1)
            if value.strip().lower() == "true":
                enabled.add(key[4:].strip())
    found = []
    for manifest in sorted((BML / "mods").rglob("mod.json")):
        if len(manifest.parent.relative_to(BML / "mods").parts) > 2:
            continue
        try:
            mod_id = json.loads(manifest.read_text(encoding="utf-8")).get("mod", {}).get("id")
        except (OSError, ValueError):
            continue
        if mod_id in enabled and mod_id != MOD_ID and not mod_id.startswith(SAME_MOD):
            found.append(manifest.parent)
    return found


def required_mods() -> list[Path]:
    """The installed mods this one names in mod.json's "requires": the check of "the mod alone" needs
    them beside it, or the preparer refuses the mod."""
    try:
        needed = {r.get("id") for r in json.loads((SRC / "mod.json").read_text(encoding="utf-8")).get("requires", [])}
    except (OSError, ValueError):
        return []
    found = []
    for manifest in sorted((BML / "mods").rglob("mod.json")):
        if len(manifest.parent.relative_to(BML / "mods").parts) > 2:
            continue
        try:
            mod_id = json.loads(manifest.read_text(encoding="utf-8")).get("mod", {}).get("id")
        except (OSError, ValueError):
            continue
        if mod_id in needed and mod_id != MOD_ID:
            found.append(manifest.parent)
    return found


def installed_bitwigs() -> list[tuple[Path, Path]]:
    """(Bitwig .app, its map pack) for each Bitwig in /Applications that a pack in the BML install
    supports (matched by bitwig.jar's SHA-256, as BML does), one per jar, RUN_APP first."""
    packs = {}
    for mj in sorted((BML / "maps").glob("*/map.json")):
        try:
            packs[json.loads(mj.read_text(encoding="utf-8"))["target_jar_sha256"]] = mj.parent
        except (OSError, ValueError, KeyError):
            continue
    found, seen = [], set()
    for app in sorted(Path("/Applications").glob("*Bitwig Studio*.app"), key=lambda a: (a != RUN_APP, a.name)):
        jar = app / "Contents/Java/bitwig.jar"
        if not jar.is_file():
            continue
        jar_hash = sha256(jar)
        if jar_hash in seen:
            continue
        seen.add(jar_hash)
        if jar_hash in packs:
            found.append((app, packs[jar_hash]))
        else:
            print(f"  ({app.name}: no map pack for it in {BML / 'maps'}, not checked)")
    return found


def offline_check(app: Path, pack: Path, with_others: bool) -> bool:
    """docs/sdk/building.md, 'Check offline': prepare the built mod against one Bitwig without starting
    it. The loader is copied (it writes its mod-runtime), and the map pack and components must be real
    folders (the preparer refuses symlinks). with_others: every other mod enabled in Patchbay too."""
    root = WORK / f"bml-check-{pack.name}"
    shutil.rmtree(root, ignore_errors=True)
    shutil.copytree(BML / "loader", root / "loader", ignore=shutil.ignore_patterns("mod-runtime"))
    (root / "maps").mkdir()
    shutil.copytree(pack, root / "maps" / pack.name)
    shutil.copytree(BML / "components", root / "components")
    (root / "mods").mkdir()
    shutil.copytree(DIST, root / "mods" / MOD_ID)
    others = enabled_mods() if with_others else required_mods()
    for mod_dir in others:
        shutil.copytree(mod_dir, root / "mods" / mod_dir.relative_to(BML / "mods"))
    print(f"  {app.name} ({pack.name}): " +
          (f"with {len(others)} other enabled mod(s), as Patchbay would" if with_others
           else "the mod alone" + (f", with the {len(others)} mod(s) it needs" if others else "")))
    log = root / "prepare.log"
    with open(log, "w") as out:
        result = subprocess.run([str(BITWIG_JAVA_HOME / "bin" / "java"), "-cp", str(root / "loader" / "app" / "bml-control.jar"),
                                 "dev.bitwigre.bml.JavaPreparer", "--loader-root", str(root / "loader"),
                                 "--bitwig-bin", str(app / "Contents/Java"), "--mods-root", str(root / "mods")],
                                stdout=out, stderr=subprocess.STDOUT)
    text = log.read_text(errors="replace")
    for line in text.splitlines():
        if line.startswith(("PREPARE_OK", "PREPARE_FAILED", "DEEP_VERIFY_FAIL", "Mods:")) or "UNMAPPED" in line:
            print("    " + line[:200])
    ok = not result.returncode and "PREPARE_OK" in text
    if not ok:
        print(f"    failed; see {log}")
    return ok


def main(argv) -> int:
    global SRC, MOD_ID, DIST
    argv = list(argv)
    if "--source" in argv:
        i = argv.index("--source")
        if i + 1 >= len(argv):
            raise SystemExit("--source needs the mod folder to build")
        SRC = Path(argv[i + 1]).resolve()
        del argv[i:i + 2]
    unknown = [a for a in argv if a not in ("--install", "--check")]
    if unknown:
        raise SystemExit("unknown option(s): " + " ".join(unknown) + "\nusage: build.py [--check] [--install] [--source DIR]")
    install = "--install" in argv
    check = "--check" in argv
    if not (SRC / "mod.json").is_file():
        raise SystemExit(f"no mod.json in {SRC}")
    MOD_ID = json.loads((SRC / "mod.json").read_text(encoding="utf-8"))["mod"]["id"]
    DIST = HERE / "dist" / MOD_ID
    print(f"building {MOD_ID} from {SRC}")
    WORK.mkdir(exist_ok=True)
    jdk = jdk_bin()
    bitwig614 = remapped_jar()
    cjar = compile_jar(bitwig614)

    classes = WORK / "classes"
    shutil.rmtree(classes, ignore_errors=True)
    classes.mkdir()
    sources = sorted((SRC / "src").rglob("*.java"))
    frameworks = framework_jars()
    classpath = ":".join(str(p) for p in [cjar, LIBS_JAR, BML / "modkit" / "bml-api.jar", *frameworks])
    print("compiling", len(sources), "sources")
    run([jdk / "javac", "--release", "21", "-proc:none", "-encoding", "UTF-8", "-implicit:none",
         "-sourcepath", SRC / "src", "-cp", classpath, "-d", classes, *sources])

    hooks_json = WORK / "hooks.json"
    print("finishing (checking hooks against the remapped jar)")
    run([BITWIG_JAVA_HOME / "bin" / "java", "-jar", BML / "modkit" / "bml-modkit.jar", "finish", classes, hooks_json, bitwig614, LIBS_JAR, *frameworks])

    shutil.rmtree(DIST, ignore_errors=True)
    DIST.mkdir(parents=True)
    for extra in (SRC / "src").rglob("*"):
        if extra.is_file() and extra.suffix != ".java":
            dest = classes / extra.relative_to(SRC / "src")
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(extra, dest)
    helper = DIST / "helper.jar"
    with zipfile.ZipFile(helper, "w", zipfile.ZIP_DEFLATED) as z:
        for f in sorted(classes.rglob("*")):
            if f.is_file():
                z.write(f, str(f.relative_to(classes)))

    source_manifest = json.loads((SRC / "mod.json").read_text(encoding="utf-8"))
    manifest = finished_manifest(source_manifest, json.loads(hooks_json.read_text(encoding="utf-8")))
    (DIST / "mod.json").write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    shutil.copy2(SRC / "README.md", DIST / "README.md")
    if (SRC / "images").exists():
        shutil.copytree(SRC / "images", DIST / "images")
    if (SRC / "package").exists():
        shutil.copytree(SRC / "package", DIST, dirs_exist_ok=True)
    shutil.copytree(SRC / "src", DIST / "src")
    shutil.copy2(SRC / "build.json", DIST / "build.json")
    run([sys.executable, HERE / "tools" / "mod_uses.py", helper, bitwig614, DIST / "uses.tsv"])

    sums = "\n".join(f"{sha256(f)}  {f.relative_to(DIST)}" for f in sorted(DIST.rglob("*")) if f.is_file() and f.name != "SHA256SUMS.txt")
    (DIST / "SHA256SUMS.txt").write_text(sums + "\n")
    print(f"BUILD_OK {DIST} hooks={len(manifest['hooks'])} opens={len(manifest.get('opens', []))}")

    if check:
        print("offline check (BML's preparation, in a scratch copy of the loader)")
        failed = [app.name for app, pack in installed_bitwigs() if not offline_check(app, pack, app == RUN_APP)]
        if failed:
            raise SystemExit("offline check failed on: " + ", ".join(failed))
    if install:
        target = BML / "mods" / MOD_ID
        shutil.rmtree(target, ignore_errors=True)
        shutil.copytree(DIST, target)
        print(f"installed into {target} (tick it in Patchbay)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
