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
5. The band's tabs, ARRANGER, LAUNCHER (ARRANGE) and LAUNCHER (MIX), switch; a launcher-only project opens
   on a LAUNCHER tab (ARRANGER grey); the tab picked stays picked for the next project.
   Under the band, a clear gap before the "modified … path" line (about three times dev.16's).
   A magnifier right after the path's end (not at the far right); click it: Finder shows the project.
   A path too long for the window is cut with "…", the magnifier still after it.
6. NOTES: type a line, click another project, come back: it's there. Empty it: it stays empty.
7. TASKS: add three (the field is the row after the last task), tick one, untick it, remove one.
   After Enter the field is empty and still has the keyboard: type the next task straight away, Enter.
   Each new task has only its own text (never the one before it); the + adds what is typed too.
   A long task wraps close to its cross (dev.21: the crosses' column 8 px, right after the text, the card's
   right edge 3 px in; until dev.20 ~14 px was left empty before the crosses). The crosses line up, the add
   field ends under them, "1 of 4 done" ends where the crosses end (dev.21: 9 px short of them). Each
   cross sits on its task's first line, as a lowercase x would (dev.21: 2–3 px low).
   Click into a task's text and type: no cursor, nothing changes (the text is only to read; dev.13–16 took typing).
   Double-click a task (two clicks, not three): it becomes editable where it is, wrapping as it did, the
   cursor at the end (no Edit Task prompt since dev.19). It types, selects and right-clicks (Cut, Copy,
   Paste) as the notes do; Enter saves (no new line). Again, then click somewhere else (the notes, the add
   field, the browser): saved too. Esc: note whether it puts the old text back or saves. Empty it and press
   Enter: the task keeps its old text. A long task stays wrapped on its lines while it is changed (dev.19:
   one line that ran off the right). While one is being changed, tick another task or double-click
   another: the first is saved, then that happens. With more than fit, the list scrolls
   and adding one scrolls to the bottom. The done count is at the card's bottom. Scroll bars (tasks,
   recordings, notes) stay thin under the mouse. A long task wraps onto more lines (between words), its
   cross still at the right; done, each of its lines is struck through. A gap above the add row.
   A wrapped task has the same gap under its last line as a one-line task; a little space between all
   tasks. Select 60+ lines of notes: **Make 50 Tasks** (at most 50 at once).
   Right-click a task, over its tickbox or its text: **Pin Task**, then Copy (and Paste) Notes, Tasks and
   Artwork, nothing else (no Cut or Paste). Pinned: an orange push-pin in place of its
   tickbox, centred where the tickboxes are, the task at the top, counted in "x of y done" as not done; the file has
   `- [!] text`. Right-click it (pin or text): **Unpin Task** (then Copy / Paste): back to a tickbox, just under the pinned ones.
   Right-click the card off a task: only Copy (and Paste) Notes, Tasks and Artwork; the add field: its Cut,
   Copy and Paste, then those (dev.22; no menu until dev.21).
   NOTES: lines a little further apart than Bitwig's other text. Type for a while (pausing): the text
   never jumps back or loses the cursor (the log may say "the same project selected again").
   NOTES: select a line, right-click: **Make Task** (above Cut, Copy, Paste): it's the last task, the list
   scrolled to it. Select three bullet lines: **Make 3 Tasks**, without their bullets. Nothing selected: no
   Make Task. An unsaved project: no Make Task.
   NOTES: right-click a line (nothing selected): **Make Bullet** puts "• " at its start; right-click it
   again: **Remove Bullet**. Select four lines, one blank: **Make 3 Bullets**; a line typed "- x" becomes "• x".
   The bullets are saved (click another project and back). Option-8 types • too.
   COPY / PASTE: right-click anywhere in the notes card, the tasks card (a task, the empty part under
   the tasks, the add field) or the project's line above them (artwork, name, tempo, key, stars, the space
   to their right): **Copy Notes, Tasks and Artwork** (at the end of the menu, once: the notes' menu had it
   twice would be wrong; dev.21: the tasks card off a task and the project's line had no menu). Not in
   MASTER RECORDINGS, the band or the line under it. Click another project in the list, right-click its notes or tasks:
   **Paste Notes, Tasks and Artwork from "<first project>"**. The notes come after its own (a blank line
   between), the tasks after its own (pinned ones under its pinned ones, ticks kept); its artwork square
   shows the first project's image (now its own <name>.artwork.jpg/png) if it had none of its own (one of
   its own is kept). Click away and back: saved, in the new project's own files; the first project
   unchanged. Paste again into a third project: works (the copy is kept). On the project copied from: no
   Paste. An unsaved project: neither.
8. Artwork: **Choose…** a PNG; hover for the pencil and the cross; remove it; drop a JPEG from Finder.
9. MASTER RECORDINGS: play a take, stop it; play one while another plays. Right-click → **Rename…**:
   a new name works; a name another take has, or one with `/`, is refused with the reason. With more
   takes than fit, the list scrolls (mouse wheel, scroll bar), no sideways scrolling.
   The card is narrow (240 px), no gap between a take's date and its length; Notes and Tasks are as
   wide as each other at any window width. Rename a take to a very long name: cut with "…", and
   hovering it shows the whole name.
   Each play arrow's middle level with the middle of its take's name, close to the card's left edge, the
   name just after it; each star clear of the scroll bar.
   Exactly five takes in sight, none cut in half at the bottom; more than five scroll.
   Each star level with its take's length ("0:11"), as in dev.16.
   Right-click a take: **Delete** under Rename…. Delete one (playing, starred): it stops, leaves the list,
   is in the Trash (Finder: Put Back returns it; the list shows it again, its star gone). The strip loads
   the newest take. Not offered while recording. On Windows it goes to the Recycle Bin.
9a. A project with no artwork: a camera with a + in the middle of the square (a + until dev.19), lighter
   under the mouse; click it: the file dialog. Dropping an image still works.
9b. The project's stars, under the tempo and key, each whole (not cut at its edges) and a little bigger than in
   dev.18 (19 px, the icon's own size): click the third star (three lit), click it again (none);
   click another project and back: the rating stays (`<project>.rating.txt` beside the project).
   The magnifier beside the name shows the project in Finder / Explorer.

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

MEMORY (0.2.0-dev.15): click through 30+ projects, a few times over, with Activity Monitor open on
Bitwig Studio: its memory settles rather than climbing with every click (replaced cards are disposed).
