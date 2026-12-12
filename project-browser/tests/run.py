#!/usr/bin/env python3
"""Project Browser's tests: what can be checked without clicking through Bitwig.

    python3 tests/run.py                 all four parts below
    python3 tests/run.py build lint      just those parts
    python3 tests/run.py logs            only the log check (after using Bitwig)

  build  build.py --check: compiles the mod and runs Patchbay's own preparation (BML) offline on every
         Bitwig in /Applications that a map pack supports. Catches what would make Patchbay refuse the mod
         ("not available") or fail to load it.
  lint   the rule that keeps a mod from taking Bitwig down: every hook, and every method Bitwig calls in the
         mod (paint, hover, clicks, buttons' actions), catches Throwable.
  library  the library's scan, its projects.json and the list's filters, sorts and search, on a made-up
         folder of projects (tests/src/.../LibraryTest.java), and the artwork shared to a folder.
  stress the hard cases (tests/src/.../StressTest.java): damaged library files, odd file names, links and
         loops, folders listed twice, eight threads at once, broken and huge artwork, thousands of made-up
         projects; then how long each step takes (also on the real projects.json, read only).
  logs   Bitwig's log of its last run and the one before, and Patchbay's (BML) session log: the mod's own
         errors, Bitwig's fatal crashes, and which version of the mod was loaded.

Don't run it while a build of the mod is under way elsewhere (build/ is shared). The exit code is 0 when
every part passed.
"""
import os
import re
import subprocess
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
MOD = HERE.parent
SRC = MOD / "src" / "io" / "github" / "josepi909" / "projectbrowser"
WORK = MOD / "build" / "tests"                    # results: never published (build/ is ignored by git)
LOGS = Path.home() / "Library" / "Logs" / "Bitwig"

sys.path.insert(0, str(MOD))
import build  # noqa: E402  (the mod's build.py: its JDK and BML paths)


class Report:
    def __init__(self, part):
        self.part, self.failures, self.warnings, self.notes = part, [], [], []

    def fail(self, s):
        self.failures.append(s)

    def warn(self, s):
        self.warnings.append(s)

    def note(self, s):
        self.notes.append(s)

    def show(self):
        status = "FAIL" if self.failures else "ok"
        print(f"\n== {self.part}: {status}")
        for s in self.notes:
            print(f"   {s}")
        for s in self.warnings:
            print(f"   warning: {s}")
        for s in self.failures:
            print(f"   FAIL: {s}")
        return not self.failures


# ---------------------------------------------------------------------------------------------- build

def part_build(args):
    r = Report("build (compile + Patchbay's preparation offline)")
    p = subprocess.run([sys.executable, str(MOD / "build.py"), "--check"], cwd=MOD,
                       capture_output=True, text=True)
    out = p.stdout + p.stderr
    for line in out.splitlines():
        if line.startswith("BUILD_OK") or "PREPARE_OK" in line:
            r.note(line.strip()[:160])
        elif "error:" in line or "PREPARE_FAIL" in line or "offline check failed" in line:
            r.fail(line.strip()[:200])
    if p.returncode != 0 and not r.failures:
        r.fail(f"build.py exited {p.returncode}: " + " | ".join(out.strip().splitlines()[-3:])[:300])
    if p.returncode == 0 and not any("PREPARE_OK" in n for n in r.notes):
        r.fail("no Bitwig was prepared (no map pack matches an installed Bitwig)")
    return r


# ----------------------------------------------------------------------------------------------- lint

# Methods Bitwig only asks for a size or a yes/no: a plain return is fine there.
PLAIN = {"mL_", "iH_", "nj_", "iD_", "ja_", "toString", "hashCode", "equals", "size",
         "removeEldestEntry", "close"}                                      # java.util and java.io, not Bitwig


HEADER = re.compile(r"^[ \t]*(?:(?:public|protected|private|static|final|synchronized|abstract)[ \t]+)*"
                    r"[\w.]+(?:<[\w<>, ?.]*>)?(?:\[\])*[ \t]+(\w+)[ \t]*\(", re.M)


def java_methods(text):
    """(annotations, name, body, position) for each method of a Java file. Comments and strings are blanked
    first so their braces don't count; a method is a line "type name(" with no "=" before it, its body the
    braces after its closing parenthesis."""
    blank = re.sub(r'//[^\n]*|/\*.*?\*/|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\])\'',
                   lambda m: re.sub(r"[^\n]", " ", m.group(0)), text, flags=re.S)
    found = []
    for m in HEADER.finditer(blank):
        name = m.group(1)
        line_start = blank.rfind("\n", 0, m.start()) + 1
        head = blank[line_start:m.end()]
        if name in ("if", "for", "while", "switch", "catch", "synchronized", "return", "new", "else", "throw") \
                or re.search(r"\b(return|new|throw|else)\b|=", head):
            continue
        depth, i = 1, m.end()                                        # past the parameters' parenthesis
        while depth and i < len(blank):
            depth += {"(": 1, ")": -1}.get(blank[i], 0)
            i += 1
        rest = blank[i:i + 200]
        brace = re.match(r"\s*(?:throws[\w., \s]+)?\{", rest)
        if not brace:
            continue                                                 # a call, or no body
        i += brace.end()
        body_start, depth = i, 1
        while depth and i < len(blank):
            depth += {"{": 1, "}": -1}.get(blank[i], 0)
            i += 1
        before = max(blank.rfind(";", 0, line_start), blank.rfind("}", 0, line_start), blank.rfind("{", 0, line_start))
        annotations = text[before + 1:line_start]
        found.append((annotations, name, text[body_start:i - 1], m.start()))
    return found


def catches(body):
    return re.search(r"catch\s*\(\s*(?:final\s+)?Throwable\b", body) is not None


# The mod's helpers that run what they're given inside their own catch (Throwable).
SAFE_HELPERS = {("ProjectBrowser", n) for n in ("ui", "background", "once", "log")}
# Plain Java with no side effects worth guarding.
PURE = {"Math", "Integer", "Long", "Double", "Float", "Boolean", "Character", "String", "Objects", "Locale"}


def outside_helpers(code):
    """The code with what is handed to the catching helpers blanked: it runs inside their catch."""
    out, i = [], 0
    for m in re.finditer(r"\b(\w+)\s*\.\s*(\w+)\s*\(", code):
        if (m.group(1), m.group(2)) not in SAFE_HELPERS or m.start() < i:
            continue
        depth, j = 1, m.end()
        while depth and j < len(code):
            depth += {"(": 1, ")": -1}.get(code[j], 0)
            j += 1
        out.append(code[i:m.end()])
        i = j - 1
    out.append(code[i:])
    return "".join(out)
CALL = re.compile(r"(?:\b(\w+)\s*\.\s*)?\b(\w+)\s*\(")
NOT_CALLS = {"if", "for", "while", "switch", "catch", "synchronized", "return", "new", "throw", "super", "this"}


def part_lint(args):
    r = Report("lint (everything Bitwig calls catches Throwable)")
    checked = 0
    files = sorted(SRC.glob("*.java"))
    for path in files:
        text = path.read_text(encoding="utf-8")
        methods = java_methods(text)
        by_name = {}
        for ann, name, body, pos in methods:
            by_name.setdefault(name, []).append(body)

        def safe(body, own=None, seen=()):
            """Catches Throwable itself, or makes only calls that can't reach Bitwig uncaught: Bitwig's own
            (super's, or the replaced call's owner, own), the mod's catching helpers, and methods of this
            file that are safe in turn. Constructors aren't followed."""
            if catches(body):
                return True
            code = re.sub(r"\bnew\s+[\w.<>]+\s*\(", "(", outside_helpers(body))   # constructors: not followed
            for m in CALL.finditer(code):
                owner, name = m.group(1), m.group(2)
                if name in NOT_CALLS or owner in ("super",) or (owner and owner == own):
                    continue
                if (owner, name) in SAFE_HELPERS or owner in PURE:
                    continue
                if name in by_name and (owner in (None, "this") or owner[0].islower()):
                    if name in seen:
                        continue
                    if all(safe(b, None, seen + (name,)) for b in by_name[name]):
                        continue
                return False
            return True

        line = lambda pos: text.count("\n", 0, pos) + 1
        for ann, name, body, pos in methods:
            where = f"{path.name}:{line(pos)} {name}()"
            if "@Hook" in ann:
                checked += 1
                own = None
                if "REPLACE_CALL" in ann:                              # its first parameter: the call's owner
                    head = text[pos:text.index("{", pos)]
                    first = re.search(r"\(\s*(?:@\w+\s+)?[\w.<>\[\]]+\s+(\w+)", head)
                    own = first.group(1) if first else None
                if not safe(body, own):
                    r.fail(f"{where}: a hook that doesn't catch Throwable")
            elif "@Override" in ann and name not in PLAIN:
                checked += 1
                if not safe(body):
                    r.warn(f"{where}: Bitwig calls it; no catch (Throwable) found (check by hand)")
        # actions handed straight to Bitwig's buttons: dAa.cfM("…", () -> m(…)), .Hnt(() -> m(…)), .Hnt(this::m)
        for m in re.finditer(r"(?:dAa\.cfM\([^;]*?,\s*|\.Hnt\(\s*)(?:\(\)\s*->\s*(\w+)\(|this::(\w+))", text):
            target = m.group(1) or m.group(2)
            checked += 1
            bodies = by_name.get(target, [])
            if bodies and not all(safe(b) for b in bodies):
                r.fail(f"{path.name}:{line(m.start())} the button action {target}() doesn't catch Throwable")
    r.note(f"{checked} hooks, overrides and button actions checked in {len(files)} files")
    dead_overrides(r)
    return r


def dead_overrides(r):
    """Patchbay (BML 0.36) gives an override Bitwig's name for the running version only when its class extends
    (or implements) a Bitwig class DIRECTLY. Declared in a class under one of the mod's own (ProjectRow under
    Row, TickBox under Fixed), it keeps its 6.1.4 name and Bitwig never calls it on any other version: no
    error, no log line (found in dev.7: no right-click menus, no colour circles, no tick boxes). So: every
    override of a Bitwig method must sit in the class that extends Bitwig's, and ask the mod's own methods."""
    helper = MOD / "dist" / "project-browser" / "helper.jar"
    jar = MOD / "build" / "bitwig-614names.jar"
    if not helper.is_file() or not jar.is_file():
        r.warn("dead overrides not checked: no built helper.jar or no 6.1.4-named Bitwig jar (run build first)")
        return
    import zipfile
    sys.path.insert(0, str(MOD / "tools"))
    import mod_uses
    bw = mod_uses.Bitwig(str(jar))
    own = {}
    with zipfile.ZipFile(helper) as z:
        for entry in z.namelist():
            if entry.endswith(".class"):
                _, me, sup, ifs, _, methods = mod_uses.parse(z.read(entry))
                own[me] = (sup, ifs, methods)
    found = 0
    for me, (sup, ifs, methods) in sorted(own.items()):
        if sup not in own:
            continue                                       # extends Bitwig's (or Java's) directly: translated
        roots, c = [], sup                                 # Bitwig's classes above the mod's own in between
        while c in own:
            roots += [i for i in own[c][1] if i in bw.names]
            c = own[c][0]
        if c in bw.names:
            roots.append(c)
        direct = [i for i in ifs if i in bw.names]
        for name, desc in sorted(methods):
            if name.startswith("<") or name.startswith("lambda$"):
                continue
            if any(bw.declaring(d, name, desc, False) for d in direct):
                continue                                   # of a Bitwig interface the class names itself
            for root in roots:
                if bw.declaring(root, name, desc, False):
                    found += 1
                    r.fail(f"{me.split('/')[-1]}.{name}{desc} overrides Bitwig's ({root}) from under the mod's "
                           f"own {sup.split('/')[-1]}: Bitwig never calls it. Declare it in the class that "
                           f"extends Bitwig's.")
                    break
    r.note(f"dead overrides (under the mod's own classes): {found} in {len(own)} classes")


# -------------------------------------------------------------------------------------------- library

def part_library(args):
    r = Report("library (scan, projects.json, filters, sorts, search, artwork sharing)")
    out = WORK / "library-test"
    import shutil
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    jdk = build.jdk_bin()
    cp = ":".join([str(MOD / "build" / "bitwig614-compile.jar"), str(build.BML / "modkit" / "bml-api.jar")])
    sources = [str(SRC / n) for n in ("Library.java", "View.java", "Json.java", "ProjectBrowser.java", "Carry.java",
                                      "RecordAll.java", "MyProjects.java")]
    sources.append(str(HERE / "src" / "io" / "github" / "josepi909" / "projectbrowser" / "LibraryTest.java"))
    c = subprocess.run([str(jdk / "javac"), "--release", "21", "-proc:none", "-encoding", "UTF-8", "-cp", cp,
                        "-d", str(out), *sources], capture_output=True, text=True)
    if c.returncode != 0:
        r.fail("the test doesn't compile: " + c.stderr.strip()[:400])
        return r
    p = subprocess.run([str(jdk / "java"), "-cp", str(out) + ":" + cp, "io.github.josepi909.projectbrowser.LibraryTest"],
                       capture_output=True, text=True)
    lines = [l for l in p.stdout.splitlines() if l.startswith(("ok", "FAIL"))]
    for l in lines:
        if l.startswith("FAIL"):
            r.fail(l[6:])
    r.note(f"{len(lines)} checks, {sum(l.startswith('ok') for l in lines)} passed")
    if p.returncode != 0 and not r.failures:
        r.fail(f"the test stopped (exit {p.returncode}): " + p.stderr.strip()[-300:])
    return r


# --------------------------------------------------------------------------------------------- stress

def part_stress(args):
    r = Report("stress (damaged files, odd names, links, 8 threads at once, broken artwork, timings)")
    out = WORK / "stress-test"
    import shutil
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    jdk = build.jdk_bin()
    cp = ":".join([str(MOD / "build" / "bitwig614-compile.jar"), str(build.BML / "modkit" / "bml-api.jar")])
    sources = [str(SRC / n) for n in ("Library.java", "View.java", "Json.java", "ProjectBrowser.java", "Thumbs.java",
                                      "Carry.java", "RecordAll.java", "MyProjects.java", "Round.java")]         # dev.36: Library reads ratings and tasks with Carry
    sources.append(str(HERE / "src" / "io" / "github" / "josepi909" / "projectbrowser" / "StressTest.java"))
    c = subprocess.run([str(jdk / "javac"), "--release", "21", "-proc:none", "-encoding", "UTF-8", "-cp", cp,
                        "-d", str(out), *sources], capture_output=True, text=True)
    if c.returncode != 0:
        r.fail("the test doesn't compile: " + c.stderr.strip()[:400])
        return r
    # the real library's projects.json is timed too if it is there (read only; the test's own folders are temporary)
    real = Path.home() / "Library" / "Application Support" / "BML" / "mods" / "project-browser" / "library" / "projects.json"
    command = [str(jdk / "java"), "-Xmx1g", "-Djava.awt.headless=true", "-cp", str(out) + ":" + cp,
               "io.github.josepi909.projectbrowser.StressTest"] + ([str(real)] if real.is_file() else [])
    p = subprocess.run(command, capture_output=True, text=True)
    lines = [l for l in p.stdout.splitlines() if l.startswith(("ok", "FAIL"))]
    for l in lines:
        if l.startswith("FAIL"):
            r.fail(l[6:])
    r.note(f"{len(lines)} checks, {sum(l.startswith('ok') for l in lines)} passed")
    for l in p.stdout.splitlines():
        if l.startswith("time  "):
            r.note(l[6:])
    if p.returncode != 0 and not r.failures:
        r.fail(f"the test stopped (exit {p.returncode}): " + p.stderr.strip()[-300:])
    return r


# ----------------------------------------------------------------------------------------------- logs

def newest_session_log():
    sessions = build.BML / "sessions"
    logs = sorted(sessions.glob("*/bml.log"), key=lambda p: p.stat().st_mtime) if sessions.is_dir() else []
    return logs[-1] if logs else None


def part_logs(args):
    r = Report("logs (Bitwig's last two runs, Patchbay's last session)")
    others = {}
    for log in (LOGS / "BitwigStudio.log", LOGS / "BitwigStudio-previous-run.log"):
        if not log.is_file():
            continue
        lines = log.read_text(encoding="utf-8", errors="replace").splitlines()
        first = next((re.match(r"\[(\S+ \d+:\d+:\d+)", l) for l in lines if l.startswith("[20")), None)
        started = first.group(1) if first else "?"
        errors = 0
        for i, l in enumerate(lines):
            nxt = lines[i + 1] if i + 1 < len(lines) else ""
            exception = re.match(r"\s*([\w$.]+(Exception|Error)\b|at )", nxt) is not None
            if l.startswith("[project-browser]") and exception:
                errors += 1
                r.fail(f"{log.name} (run of {started}): {l.split('Project browser:', 1)[-1].strip()[:120]} "
                       f"-> {nxt.strip()[:120]}")
            elif "Application crashing" in l or re.search(r" fatal\]", l):
                r.fail(f"{log.name} (run of {started}): Bitwig crashed: {l.strip()[:160]}")
            elif re.match(r"\s*at io\.github\.josepi909\.", l):
                prev = next((lines[j] for j in range(i - 1, max(0, i - 60), -1)
                             if not lines[j].startswith(("\tat ", "\t... ", "Caused by"))), "")
                if not prev.startswith("[project-browser]"):
                    errors += 1
                    r.fail(f"{log.name} (run of {started}): the mod in a stack trace: {prev.strip()[:150]}")
            elif re.match(r"\s*at com\.bitwig\.mods\.(\w+)", l):
                mod = re.match(r"\s*at com\.bitwig\.mods\.(\w+)", l).group(1)
                others[mod] = others.get(mod, 0) + 1
        if errors == 0:
            r.note(f"{log.name} (run of {started}): no errors from the mod")
    for mod, n in sorted(others.items()):
        r.note(f"other mods in stack traces (not this one): {mod} ({n} frames)")
    resolved = build.BML / "loader" / "mod-runtime" / "resolved-mods" / "project-browser.json"
    installed = build.BML / "mods" / "project-browser" / "mod.json"
    try:
        import json
        loaded = json.loads(resolved.read_text(encoding="utf-8"))["mod"]["version"]
        on_disk = json.loads(installed.read_text(encoding="utf-8"))["mod"]["version"]
        r.note(f"Patchbay last prepared project-browser {loaded} "
               f"({time.strftime('%Y-%m-%d %H:%M', time.localtime(resolved.stat().st_mtime))}); installed: {on_disk}")
        if loaded != on_disk:
            r.warn(f"Bitwig hasn't been started with the installed {on_disk} yet (it last ran {loaded})")
    except (OSError, ValueError, KeyError) as e:
        r.warn(f"which version Patchbay loaded is unknown ({e})")
    session = newest_session_log()
    if session:
        text = session.read_text(encoding="utf-8", errors="replace")
        for l in text.splitlines():
            if "project-browser" in l and re.search(r"\b(ERROR|error|fail|FAIL|not available|skipp)", l):
                r.fail(f"Patchbay: {l.strip()[:200]}")
    return r


# ----------------------------------------------------------------------------------------------- main

PARTS = {"build": part_build, "lint": part_lint, "library": part_library, "stress": part_stress,
         "logs": part_logs}


def main(argv):
    args, parts, i = {}, [], 0
    while i < len(argv):
        a = argv[i]
        if a in PARTS:
            parts.append(a)
        else:
            print(__doc__)
            return 2
        i += 1
    ok = True
    for name in parts or list(PARTS):
        ok = PARTS[name](args).show() and ok
    print("\nALL PASSED" if ok else "\nSOME PARTS FAILED")
    return 0 if ok else 1


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
