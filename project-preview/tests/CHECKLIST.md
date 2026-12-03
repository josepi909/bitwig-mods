# Testing Project Preview

Two halves: a script for what can be checked without Bitwig, and a checklist for what needs clicking.
Before each install, run the script; after installing, go through the checklist, then run the script's
log check.

## 1. The script (about 3 minutes)

From macOS's Terminal (macOS keeps ~/Documents and the like from other apps), in the mod's folder:

```bash
python3 tests/run.py
```

| Part | What it proves |
|---|---|
| `build` | It compiles, and Patchbay's own preparation accepts it on every Bitwig installed that Patchbay supports: Patchbay won't call it "not available" or fail to load it. |
| `lint` | Every hook and every method Bitwig calls in the mod catches `Throwable`, so a mistake in the mod is logged instead of taking Bitwig down. |
| `read` | The mod's project reader reads every `.bwproject` on the Mac with no exception and none taking over 20 s, and (against the last good read) nothing changed for files that haven't changed. |
| `logs` | Bitwig's last two runs and Patchbay's last session: no errors from the mod, no fatal crash, and which version Patchbay loaded. Exceptions from other mods are listed but don't fail it. |

It ends with `ALL PASSED` (exit code 0) or `SOME PARTS FAILED` and what failed. Parts can be run alone
(`python3 tests/run.py logs`). After a change that is meant to read projects differently, check the
differences it lists, then keep the new read: `python3 tests/run.py read --accept`.

## 2. In Bitwig (about 10 minutes)

Start Bitwig from Patchbay. If Bitwig shows a crash dialog at any point, click **Cancel** (don't send it),
note the step, and run `python3 tests/run.py logs`.

**On the Dashboard, no project open**

1. Recent Projects: the top project is selected and its preview shows (info line, tempo and key, notes,
   tasks, master recordings, the band).
2. Click quickly down ten projects. Nothing freezes; the last one clicked is the one shown.
3. My Projects, then My Templates (click a template): the preview follows. Quick Start: no preview.
   Back to Recent Projects: the preview again.
4. A project from Bitwig 4 or 5: tempo, the band in its tracks' colours. A file that isn't a project
   Bitwig can open (if you have one): "This project can't be read."
5. The band's tabs: ARRANGEMENT and LAUNCHER switch; a launcher-only project opens on LAUNCHER (its
   ARRANGEMENT grey); the tab picked stays picked for the next project.
6. NOTES: type a line, click another project, come back: it's there. Empty it: it stays empty.
7. TASKS: add three, tick one, untick it, remove one. With more than fit, the arrows page through them.
8. Artwork: **Choose…** a PNG; hover for the pencil and the cross; remove it; drop a JPEG from Finder.
9. MASTER RECORDINGS: play a take, stop it; play one while another plays. Right-click → **Rename…**:
   a new name works; a name another take has, or one with `/`, is refused with the reason.

**With a project open**

10. Open project A from the Dashboard, then go back to the Dashboard and click A in the list:
    **Record** shows. Record five seconds, stop: the new take is listed.
11. Play one of A's takes on the Dashboard, then open project B from the Dashboard. No audio engine
    crash; B opens.
12. Back on the Dashboard with a take playing, close project A's tab. No crash.
13. Save A while the Dashboard shows it: within a second or two the band shows A as saved.

**Quitting**

14. Type a note, then quit Bitwig at once, with a take playing. It quits cleanly. Start it again: the
    note is there.

Then, in Terminal: `python3 tests/run.py logs`. It should say `ALL PASSED` and name the version you
installed.
