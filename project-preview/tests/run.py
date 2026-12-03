#!/usr/bin/env python3
"""Project Preview's tests: what can be checked without clicking through Bitwig.

    python3 tests/run.py                 all four parts below
    python3 tests/run.py build lint      just those parts
    python3 tests/run.py read --accept   keep this read as the one later reads are compared with
    python3 tests/run.py read --list F   read the projects listed in F (one path a line) instead
    python3 tests/run.py logs            only the log check (after using Bitwig)

  build  build.py --check: compiles the mod and runs Patchbay's own preparation (BML) offline on every
         Bitwig in /Applications that a map pack supports. Catches what would make Patchbay refuse the mod
         ("not available") or fail to load it.
  lint   the rule that keeps a mod from taking Bitwig down: every hook, and every method Bitwig calls in the
         mod (paint, hover, clicks, menus, drops, buttons' actions), catches Throwable.
  read   the mod's own project reader over every project on this Mac (~/Documents, ~/Downloads,
         ~/Desktop, ~/Music), as the Dashboard reads them: no exception, no read over 20 s, and, against
         the last accepted read, nothing changed for a file that hasn't changed.
  logs   Bitwig's log of its last run and the one before, and Patchbay's (BML) session log: the mod's own
         errors, Bitwig's fatal crashes, and which version of the mod was loaded.

Run it from macOS's Terminal: macOS keeps ~/Documents and the like from other apps. Don't run it while a
build of the mod is under way elsewhere (build/ is shared). The exit code is 0 when every part passed.
"""
import os
import re
import subprocess
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
MOD = HERE.parent
SRC = MOD / "src" / "io" / "github" / "josepi909" / "projectpreview"
WORK = MOD / "build" / "tests"                    # results: never published (build/ is ignored by git)
BASELINE = WORK / "read-baseline.tsv"
LOGS = Path.home() / "Library" / "Logs" / "Bitwig"
FOLDERS = [Path.home() / n for n in ("Documents", "Downloads", "Desktop", "Music")]
COMPARED = ["result", "version", "docRead", "tracks", "plugins", "tempo", "keyRoot", "lanes", "cues", "arrStart",
            "arrEnd", "trackCount", "launcherRows", "launcherClips", "sceneCount", "usedScenes",
            "colouredTracks"]
SLOW_MS = 2000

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
SAFE_HELPERS = {("ProjectPreview", n) for n in ("ui", "background", "files", "once", "log")} | {("Recorder", "later")}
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
    return r


# ----------------------------------------------------------------------------------------------- read

def projects(args):
    if args.get("list"):
        return [l.strip() for l in Path(args["list"]).read_text().splitlines() if l.strip()], []
    found, refused = [], []
    for folder in FOLDERS:
        if not folder.is_dir():
            continue
        try:
            os.listdir(folder)
        except PermissionError:
            refused.append(str(folder))
            continue
        for root, dirs, files in os.walk(folder, onerror=lambda e: None):
            dirs[:] = [d for d in dirs if not d.startswith(".") and d != "Library"]
            found += [os.path.join(root, f) for f in files if f.lower().endswith(".bwproject")]
    return sorted(found), refused


def load_tsv(path):
    rows = {}
    lines = path.read_text(encoding="utf-8", errors="replace").splitlines()
    head = lines[0].split("\t")
    for l in lines[1:]:
        cells = l.split("\t")
        if len(cells) == len(head):
            row = dict(zip(head, cells))
            rows[row["path"]] = row
    return rows


def part_read(args):
    r = Report("read (the mod's project reader over every project)")
    files, refused = projects(args)
    files = [f for f in files if os.path.isfile(f)]                    # gone since it was listed: nothing to read
    for f in refused:
        r.warn(f"{f} can't be read from here (macOS privacy): run this from Terminal")
    if not files:
        r.fail("no .bwproject found to read")
        return r
    WORK.mkdir(parents=True, exist_ok=True)
    classes = WORK / "classes"
    jdk = build.jdk_bin()
    sources = [str(SRC / "ProjectInfo.java")] + [str(p) for p in (HERE / "harness").rglob("*.java")]
    c = subprocess.run([str(jdk / "javac"), "-encoding", "UTF-8", "-d", str(classes)] + sources,
                       capture_output=True, text=True)
    if c.returncode != 0:
        r.fail("the reader doesn't compile: " + c.stderr.strip()[:400])
        return r
    listing = WORK / "read-list.txt"
    listing.write_text("\n".join(files) + "\n", encoding="utf-8")
    result = WORK / ("read-" + time.strftime("%Y%m%d-%H%M%S") + ".tsv")
    print(f"reading {len(files)} projects (a few minutes for thousands)...")
    t0 = time.time()
    p = subprocess.run([str(jdk / "java"), "-Xss16m", "-cp", str(classes),
                        "io.github.josepi909.projectpreview.ReadAll", str(listing), str(result)])
    if p.returncode != 0 or not result.is_file():
        r.fail(f"the reader run stopped (exit {p.returncode})")
        return r
    rows = load_tsv(result)
    r.note(f"{len(rows)} read in {time.time() - t0:.0f} s; results in {result}")
    unread = [k for k, v in rows.items() if v["result"] == "NULL"]
    if unread:
        r.note(f"{len(unread)} not readable as a Bitwig project (the Dashboard says so; not a crash), "
               f"e.g. {unread[0]}")
    bad = {k: v for k, v in rows.items() if v["result"] not in ("OK", "NULL")}
    times = sorted(int(v["ms"]) for v in rows.values() if v["ms"].isdigit())
    if times:
        r.note(f"read times: median {times[len(times) // 2]} ms, slowest {times[-1]} ms")
    for k, v in rows.items():
        if v["ms"].isdigit() and int(v["ms"]) > SLOW_MS and v["result"] == "OK":
            r.warn(f"slow read ({v['ms']} ms): {k}")
    base = load_tsv(BASELINE) if BASELINE.is_file() else None
    for k, v in sorted(bad.items()):
        known = base is not None and k in base and base[k]["result"] == v["result"]
        msg = f"{v['result']} {v['detail']}: {k}"
        (r.note if known else r.fail)(("(as before) " if known else "") + msg)
    if base is None:
        if not bad or args.get("accept"):
            result.replace(BASELINE)
            r.note("no accepted read yet: this one is kept as the one later reads are compared with")
        else:
            r.note("no accepted read yet, and this one has failures: not kept (--accept keeps it anyway)")
        return r
    changed, resaved, new = {}, 0, 0
    for k, v in rows.items():
        b = base.get(k)
        if b is None:
            new += 1
            continue
        if b.get("mtime") != v["mtime"] or b.get("bytes") != v["bytes"]:
            resaved += 1
            continue
        for col in COMPARED:
            if b.get(col, "") != v.get(col, ""):
                changed.setdefault(col, []).append(f"{b.get(col)} -> {v.get(col)}: {k}")
    r.note(f"against the accepted read: {new} new projects, {resaved} saved since (not compared)")
    for col, items in changed.items():
        r.fail(f"{len(items)} unchanged files now read with another {col}, e.g. {items[0]}")
    if args.get("accept") or (not r.failures and not changed):
        result.replace(BASELINE)
        r.note("kept as the read to compare with next time")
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
            if l.startswith("[project-preview]") and exception:
                errors += 1
                r.fail(f"{log.name} (run of {started}): {l.split('Project preview:', 1)[-1].strip()[:120]} "
                       f"-> {nxt.strip()[:120]}")
            elif "Application crashing" in l or re.search(r" fatal\]", l):
                r.fail(f"{log.name} (run of {started}): Bitwig crashed: {l.strip()[:160]}")
            elif re.match(r"\s*at io\.github\.josepi909\.", l):
                prev = next((lines[j] for j in range(i - 1, max(0, i - 60), -1)
                             if not lines[j].startswith(("\tat ", "\t... ", "Caused by"))), "")
                if not prev.startswith("[project-preview]"):
                    errors += 1
                    r.fail(f"{log.name} (run of {started}): the mod in a stack trace: {prev.strip()[:150]}")
            elif re.match(r"\s*at com\.bitwig\.mods\.(\w+)", l):
                mod = re.match(r"\s*at com\.bitwig\.mods\.(\w+)", l).group(1)
                others[mod] = others.get(mod, 0) + 1
        if errors == 0:
            r.note(f"{log.name} (run of {started}): no errors from the mod")
    for mod, n in sorted(others.items()):
        r.note(f"other mods in stack traces (not this one): {mod} ({n} frames)")
    resolved = build.BML / "loader" / "mod-runtime" / "resolved-mods" / "project-preview.json"
    installed = build.BML / "mods" / "project-preview" / "mod.json"
    try:
        import json
        loaded = json.loads(resolved.read_text(encoding="utf-8"))["mod"]["version"]
        on_disk = json.loads(installed.read_text(encoding="utf-8"))["mod"]["version"]
        r.note(f"Patchbay last prepared project-preview {loaded} "
               f"({time.strftime('%Y-%m-%d %H:%M', time.localtime(resolved.stat().st_mtime))}); installed: {on_disk}")
        if loaded != on_disk:
            r.warn(f"Bitwig hasn't been started with the installed {on_disk} yet (it last ran {loaded})")
    except (OSError, ValueError, KeyError) as e:
        r.warn(f"which version Patchbay loaded is unknown ({e})")
    session = newest_session_log()
    if session:
        text = session.read_text(encoding="utf-8", errors="replace")
        for l in text.splitlines():
            if "project-preview" in l and re.search(r"\b(ERROR|error|fail|FAIL|not available|skipp)", l):
                r.fail(f"Patchbay: {l.strip()[:200]}")
    return r


# ----------------------------------------------------------------------------------------------- main

PARTS = {"build": part_build, "lint": part_lint, "read": part_read, "logs": part_logs}


def main(argv):
    args, parts, i = {}, [], 0
    while i < len(argv):
        a = argv[i]
        if a == "--accept":
            args["accept"] = True
        elif a == "--list" and i + 1 < len(argv):
            args["list"] = argv[i + 1]
            i += 1
        elif a in PARTS:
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
