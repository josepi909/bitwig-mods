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
9. MASTER RECORDINGS: play a take, stop it; play one while another plays. While recording, click the take
   being recorded: no "Error loading files" from Bitwig, the header says "STILL RECORDING" for a few
   seconds, whole (dev.23's longer notice was cut off); the strip keeps the newest finished take, and loads the new one once it is finished
   (dev.22: Bitwig's error for its unfinished "RREC" file). After it, `tests/run.py logs`: no "reading a
   recording's length" error. Right-click → **Rename…**:
   a new name works; a name another take has, or one with `/`, is refused with the reason. With more
   takes than fit, the list scrolls (mouse wheel, scroll bar), no sideways scrolling.
   The card is narrow (240 px), no gap between a take's date and its length; Notes and Tasks are as
   wide as each other at any window width. Rename a take to a very long name: cut with "…", and
   hovering it shows the whole name.
   Each play arrow's middle level with the middle of its take's name, close to the card's left edge, the
   name just after it; each star clear of the scroll bar.
   Exactly four takes in sight (five until 0.2.0-dev.21), none cut in half at the bottom; more than four scroll.
   Each star level with its take's length ("0:11"), as in dev.16.
   Right-click a take: **Delete** under Rename…. Delete one (playing, starred): it stops, leaves the list,
   is in the Trash (Finder: Put Back returns it; the list shows it again, its star gone). The strip loads
   the newest take. Not offered while recording. On Windows it goes to the Recycle Bin.
   Delete a take, then click another project at once: it shows straight away (dev.23: Delete has its own
   thread; it held project reads up to 30 s). WINDOWS (VM): Delete a take that was just playing: it goes to
   the Recycle Bin within a few seconds (no 30 s wait, no "Couldn't delete"). A take on a USB stick or a
   network share: Windows asks "permanently delete?"; Cancel keeps it ("Couldn't delete"); until dev.23 it
   was deleted for good without asking.
   CLICK A NAME (dev.24): click a take's name (or its date): it shows in the strip, not playing; the strip's
   play button plays it. Click another take's name while one plays: the playing one stops, the clicked one
   is loaded. Click the name of the take playing: it keeps playing. The play icon and the star still do
   their own thing; a double-click on a name does nothing more. While recording, the take being recorded's
   name: "STILL RECORDING".
   MAGNIFIER (dev.24): beside MASTER RECORDINGS (none with no takes), its middle about level with the
   label's, the label where it was (in line with NOTES and TASKS); click it: Finder opens the
   master-recordings folder (Windows: Explorer).
   DROPPED FILES (dev.24): drop an MP3, a FLAC and an AIFF into master-recordings: each shows within two
   seconds, by its file date, and plays; the AIFF has a length, the MP3 and FLAC none. Rename the MP3:
   it stays an .mp3. A take's MP3 copy beside its WAV (same name): one row, the WAV. A text file there: not
   listed.
9c. TEXT FILES (dev.23): in a text editor, save a project's .tasks.txt as "UTF-8 with BOM" (Notepad) and
   another's as UTF-16 ("Unicode"): both show their tasks, the first task keeps its tick. A .notes.txt in
   an old encoding with accents (é) reads with them. Make a .notes.txt over 1 MB: the card shows it empty;
   type a letter: the old file is kept beside it as "<name>.notes (kept <date time>).txt", nothing lost.
   Paste notes into a project whose notes would pass 1 MB: not pasted (the log says so), tasks still are.
   A task pasted over 500 characters with an emoji at the cut: saved (no endless "couldn't save").
9a. A project with no artwork: a camera with a + in the middle of the square (a + until dev.19), lighter
   under the mouse; click it: the file dialog. Dropping an image still works.
9b. The project's stars, under the tempo and key, each whole (not cut at its edges) and a little bigger than in
   dev.18 (19 px, the icon's own size): click the third star (three lit), click it again (none);
   the unlit ones a lighter grey than the takes' unstarred stars (dev.24: Medium Light Text);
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

FOLD (0.2.0-dev.3): the arrow at the preview's top right.

1. Click the arrow: the three boxes shrink to a short strip (each box's label and first lines; Master
   Recordings shows the newest take's name, its date and "and N more", or "None yet."). The arrow points
   right. The arrangement moves up; the list above gets the room. Click again: full height, arrow down.
2. Folded to the strip: type in the notes, tick a task, add a task. All work; the boxes scroll.
3. Right-click the arrow: "When folded", then Short strip, Hide the boxes, Fit what's in them; the one in
   use has a dot after it. Only these (no Copy/Paste items under them).
4. Pick "Hide the boxes": the three boxes go, the arrow points right. Click the arrow: they are back.
5. Pick "Fit what's in them": the boxes are as tall as the fullest one needs (at least one take's room plus
   the player strip and the record bar; never taller than unfolded). Add tasks or type lines of notes:
   the boxes grow, to full height at the most, then scroll. Delete them: the boxes shrink again. Nothing
   flickers between two heights.
6. Fitted, click through projects with many and few notes, tasks and takes: each fits. A small jump right
   after a click (the boxes measured once drawn) is expected.
7. Fitted or unfolded, play a take, then fold with the arrow: playback stops (the box is made again), no
   crash. Unfold: the takes are back, play works.
8. A take playing in an open project, then fold to the strip, switch project tabs, close the project. No
   crash.
9. Quit Bitwig folded (each of the three ways in turn) and start it again: the preview comes back folded
   the same way. Quit unfolded: it comes back unfolded.
10. Quick Start and back to Recent Projects; a project that can't be read; no project clicked yet
    ("Click a project…"): the arrow is there and folds; nothing odd.
11. Resize Bitwig's window narrower and wider while fitted: the boxes follow as the lines wrap.

FOLD, THE ARRANGEMENT AREA (0.2.0-dev.4): the second arrow, at the right end of the ARRANGER / LAUNCHER row.

1. Click it: the arrangement shrinks to a short strip (64 px: thinner lanes, the bar numbers still under
   them). The arrow points right. Click again: full height.
2. Folded, switch between ARRANGER, LAUNCHER (ARRANGE) and LAUNCHER (MIX): each shows as a short strip.
3. Right-click the arrow: "When folded", Short strip, Hide the view, Fit what's in it (a dot after the one
   in use). Hide: only the tabs' row stays (the tabs still switch; the text at the right still shows).
   Fit: a project with three tracks gets a low band, one with many gets up to the full height; LAUNCHER
   (MIX) is as tall as its scenes need.
4. The two arrows are independent: fold the boxes one way and the arrangement another.
5. Quit and start Bitwig: both folds come back as they were left.
6. Folded any way, click through projects, one that can't be read, and "Click a project…": nothing odd.

FIT WITH NO TAKES (0.2.0-dev.4): boxes folded with "Fit what's in them".

7. A project with no master recordings and few notes and tasks: the row is short (about 100 px); Master
   Recordings says "None yet." with no player and no "Open this project to record it".
8. A project with takes: Master Recordings is the full box (player, record bar), as tall as its takes need.
9. With the fitted empty project open in Bitwig: unfold, record a take with REC, fold again: the full box
   shows the take. Delete the take (right-click it): the short "None yet." box is back.

## COMPACT VIEW (0.2.0-dev.5)

**The menu**

1. Right-click the fold arrow at the preview's top right. The menu's heading is **View**, with four items:
   **Expanded view**, **Compact view**, **Hide the boxes**, **Fit what's in them**. The one in use has a dot.
2. Pick **Compact view**: the three boxes go short (as "Short strip" did). Pick **Expanded view**: full size
   again, the arrow points down.
3. Click the arrow: it folds to the view picked last (Compact view here). Click again: full size.
4. The arrow at the right of ARRANGER / LAUNCHER has the same four items (its own: **Hide the view**,
   **Fit what's in it**).

**Master recordings in the compact view**

5. Open a project that has several master recordings, and click it in the Dashboard. Compact view: the box
   shows the label and a list of the takes (one whole, the top of the next), each with a play icon, its
   date, length and star, and a thin scroll bar when there are more than fit. No waveform strip, no REC.
6. Scroll the list with the wheel. Click a take's play icon: it plays through Bitwig, the icon turns to stop.
   Click it again: it stops. Play one, then another: the first stops.
7. While a take plays, pick Expanded view: the sound stops, the full box comes with its waveform strip and
   REC. Back to Compact view: the list again.
8. Right-click a take in the compact list: Rename… and Delete are there as in the full box.
9. Click a different project while a take plays: the sound stops.
10. A project with no takes, Compact view: the box says "None yet.".
11. With no project open in the window (only the Dashboard): play still works (the mod's own player).
12. Close the project while the Dashboard shows its compact box, open another: no error, no crash.

## RECORDINGS FOLDERS PER PROJECT, AND THE ORANGE DOT (0.2.0-dev.11)

1. My Projects: click project A. Gear, under "Recordings from": only **This project** (ticked) and
   **Add folder…**. The folder added in dev.7 or dev.9 for all projects is not listed.
2. Add folder…: choose a folder that holds audio files. The recordings box lists A's own takes under "This
   project" and the folder's under its name. Each take of the added folder has a small **orange dot** before
   its name; A's own takes have none.
3. The play icons, names, dates and stars of the dotted takes line up with the others; a long name still
   ends with "…". Compact view: the same dots.
4. Click project B (in another folder): the added folder is not in its recordings box, nor in the gear's
   panel. Click A again: it is back.
5. In Finder, A's folder holds **master-recordings-folders.txt** (a second or two after step 2), with the
   folder's path in it.
6. Gear: untick the folder: its takes go, the file's line starts with "hidden: ". Tick it: they are back.
7. Gear: untick "This project" for A: only the folder's takes. Project B still shows its own takes.
8. Gear: Remove the folder, tick "This project": the box is as before step 2, and the text file is gone.
9. The recordings box's right-click menu shows the same list for the project, and its Add folder… adds to
   this project only.
10. A project with two versions saved in one folder: a folder added for one shows for the other too.
11. While the preview reads a project ("Reading…"), the gear's panel says "Select a project to pick its
    folders." under "Recordings from".
12. Quit Bitwig, start it again: A's folder is still listed for A.

## NOTHING UNDER THE LIST ON RECENT PROJECTS (0.2.0-dev.12; replaces dev.10's steps)

1. Recent Projects, a project selected, preview showing. Gear: tick **Hide from recent projects view**. The
   preview goes, and **nothing** is under the list: no name, no "by …", no "modified …", no path. The list
   may use the room.
2. Click other projects: still nothing under the list. Open one with a double-click or the Open button: as
   always.
3. My Projects: the preview as before (name with its magnifier, tempo and key, cards, arrangement, the date
   and path in the bottom line). Back to Recent Projects: nothing under the list.
4. Quick Start, then Recent Projects: as in 1. Quit Bitwig and start it again: as in 1 from the start.
5. My Projects: gear, untick the box. Recent Projects: the preview is back, and the selected project's line
   is the preview's (name with magnifier; no "by …" or path under the name).
6. Two Bitwig windows, both on Recent Projects: turn the tick box from My Projects in one. The other window
   follows.

## RECORDINGS SHOW AND PLAY AT ONCE (0.2.0-dev.13)

WAV and AIFF recordings now use the mod's own waveform strip and player. Nothing is loaded into Bitwig.

1. Select a project whose newest recording is a WAV or AIFF. Its waveform shows in the strip under the
   list straight away (a thin line for a moment, then the bars), with its length at the right.
2. Click a very large recording from the other folder (a WAV of an hour or more). Its waveform shows at
   once. Bitwig does not stall, and the audio engine does not blip.
3. Click several recordings one after another, quickly. Each shows at once.
4. Click a recording's play arrow. It plays within a moment. The played part turns a darker blue (orange
   in dev.13) and a white line moves along. The time at the right counts up ("1:05 / 58:10").
5. Click in the middle of the waveform. It plays from there.
6. Click the stop icon (in the row, or left of the waveform). It stops at once.
7. Play an AIFF recording. It plays.
8. Let a short recording play to its end. The icons go back to play arrows.
9. While one plays, select another project. The sound stops.
10. The sound comes out of the Mac's sound output (System Settings > Sound), not through Bitwig's mixer.
    Say if it comes out of the wrong place, or not at all.
11. A FLAC or MP3 recording: click it. It still uses Bitwig's own strip (it may take a few seconds to load
    if it is large). A FLAC or MP3 over 64 MB is no longer loaded until you click it.
12. Compact view: the play arrows in the short list play and stop as before.

## THE WAVEFORM BLUE, AS BITWIG'S (0.2.0-dev.14)

1. Select a project with a WAV or AIFF recording. The strip under the list is black with a filled blue
   waveform, as Bitwig's own strip was.
2. Play it. A white line moves along; the part already played is a darker blue.
3. Stop it. The whole waveform is the bright blue again.

## THE HELP (0.2.0-dev.16)

1. Click the gear. At the bottom of its panel there is a **Help** line.
2. Click it. The panel gives way to a help pop-out with five tabs: Recordings, Notes, Tasks, Project, Views.
   All of it is inside the window.
3. Click each tab. Its words show; the pop-out keeps its size. No line is cut at its right end.
4. Read the Recordings tab against what the box does. Say what is wrong, missing or too long.
5. Click outside: it closes. Open it again: it is on the tab you last looked at.

## A NEW INSTALL STARTS FITTED AND COMPACT (0.2.0-dev.15)

Only seen with no views kept yet. To see it: quit Bitwig, and in
`~/Library/Application Support/BML/mods/project-preview/settings.properties` take out the four lines that
start with `cards.` and `band.` (keep a copy). Start Bitwig.
1. The boxes are fitted to what is in them, the arrangement is the compact strip.
2. Pick other views in the gear's panel, quit and start Bitwig: your views are kept.

## SHORTER BOXES, THE BOTTOM LINES LEVEL, A SMALL RECORD BUTTON (0.2.0-dev.21)

Views in the gear's panel: Boxes = Expanded.

1. The three boxes are a little shorter than before (264 px, were 300): about one recording's row less.
   The recordings box shows four takes, none cut in half; a fifth scrolls.
2. A project that is not open, with tasks: "N OF M DONE" (tasks box) and "Open this project to record it"
   (recordings box) stand on the same line, and both a little nearer the boxes' bottom edge than before.
3. The open project: the Record button is only as wide as its dot and the word Record, in the middle under
   the strip, as far under the strip as before.
4. Click Record: the button is across the box while it records ("Recording  0:05  (click to stop)", red dot).
   Click it: recording stops, the small centred Record button is back, the new take is in the list.
5. Views = Fit: with one, two, three takes the box is as tall as they need; with four or more, as Expanded.
   Views = Compact: as before.
6. The notes box and the tasks box end level with the recordings box; nothing is cut at their bottoms.

## DRAGGING THE VOLUME, AND THE SPEAKER'S COLOUR (0.2.0-dev.20)

1. Press in the orange volume bar and move the mouse up and down with the button held: the orange line
   follows the mouse, and a playing take gets louder and quieter as it moves. Let go: it stays there.
2. Drag past the top or the bottom of the bar, or sideways off it, button still held: the line stops at the
   top or the bottom and still follows the mouse's height. Nothing else on the page reacts.
3. Drag slowly past about four fifths up: the line catches there for a moment (the take as it is).
4. A plain click in the bar still sets it, as in dev.19. A right-click on the bar opens no volume change.
5. THE SPEAKER: click it. It turns grey, and stays grey. Click a take's name: the take shows and does not
   play. Click the speaker again: it is light again, and a name click plays. (dev.18 and dev.19: the clicks
   were taken, the log says so, but the colour may not have changed.)
6. After a session with drags: `python3 tests/run.py logs`, no "[project-preview]" fault lines.

## THE STRIP AS BITWIG'S (0.2.0-dev.18; the volume bar 0.2.0-dev.19)

For a WAV or AIFF take (the mod's own strip). Compare with Bitwig's strip in the Browser.

1. Click a take's name: one black plate across the box's width. On it, from the left: the orange volume bar,
   the waveform in Bitwig's blue, and at the right a play arrow over a speaker. No play icon outside the
   plate at the left, and no time at the right.
2. THE VOLUME BAR (dev.19; dev.18's moved with the sound, which was wrong): it is there at once, playing or
   not, dim orange with an orange line on top, about four fifths of the way up as a new install starts. It
   stays still: it does not move with the sound, and is the same for every take.
3. Play a take and click low in the bar: the line goes to the click and the take is quieter at once. Click at
   the very bottom: silence. Click near the top: louder than the take is. Click about four fifths up: it
   settles where it started (the take as it is). Quit Bitwig and start it again: the bar is where it was left.
4. The speaker is lit as a new install starts: the click on the name played the take. While it plays: the
   play arrow is a stop square, a white line moves through the waveform and the part played is dimmer.
5. Click the speaker: it goes grey. Click another take's name: it shows and does not play. Click the speaker
   again: lit, and a name click plays again. Quit Bitwig, start it again: the speaker is as it was left.
6. Click in the waveform: it plays from there, speaker lit or not. The play arrows in the rows work as before.
7. Nothing is cut off at the plate's edges, and the two icons sit inside the plate.
8. A FLAC or MP3 take still shows Bitwig's own strip, with Bitwig's own speaker and volume (its own settings).
9. Gear > Help > Recordings: a line about the speaker and one about the volume.

## TWO RIGHT-CLICK MENUS GONE (0.2.0-dev.17)

The gear's panel now does what these two menus did, so they are taken out. Older steps in this file that
right-click a fold arrow, or the recordings box for its folders, no longer apply: use the gear's panel.

1. Right-click each fold arrow (the boxes' at the top right, the arrangement's at its row's right end): no
   "View" menu. A click still folds and unfolds, to the view picked in the gear's panel.
2. Right-click the MASTER RECORDINGS box on its label or on empty room: no "Recordings from" menu.
3. Right-click a take: only **Rename…** and **Delete** (no folder items under them).
4. Gear > Recordings from: showing, hiding, adding and removing folders all still work there.
5. Hide every source in the gear's panel: the box says "All hidden: see the gear's panel.".
6. The other menus are as before: a notes line (Make Bullet, Make Task), a task (Pin Task), and Copy / Paste
   Notes, Tasks and Artwork on the notes, the tasks and the project's line.
7. Gear > Help > Views: the arrows' line no longer speaks of right-clicking.

## THE ARRANGEMENT'S WHOLE ROW HIDDEN (0.2.0-dev.13)

1. Gear icon > set the arrangement view to Hidden (or right-click its fold arrow > Hide the view, then
   fold it). The whole row goes: the ARRANGER / LAUNCHER tabs, the "232 bars · 7:18 · saved in" text and
   the arrow.
2. Gear icon > set it back to Expanded (or Compact). The row and the view come back.
3. Compact and Fit are as before: the row stays.

## THE GEAR AND ITS SETTINGS PANEL (0.2.0-dev.9)

The tick box "Hide from recent projects view" is no longer in the bottom line: it is in the gear's panel.
Where the sections below say "tick the box", open the gear and tick it there.

1. At the preview's top right, left of the fold arrow, there is a gear. Click it: a panel opens under it,
   inside the window, with: BOXES (Expanded, Compact, Fit, Hidden), ARRANGEMENT (the same four), tick boxes
   "Title only" and "Hide from recent projects view", and "Recordings from" (This project, each added folder
   with Remove, Add folder…).
2. The view in use in each row is the underlined one. Click another: the preview behind changes at once, the
   panel stays open, and the underline moves. Try all four in both rows.
3. Tick "Title only": only the project's line is left (the gear and the arrow stay). Untick: the boxes' view
   from before is back.
4. Tick "Hide from recent projects view", click outside the panel (it closes), go to Recent Projects: plain
   Bitwig, no preview, no gear. My Projects: the gear is there; untick it; Recent Projects has the preview again.
5. "This project" unticked: the takes list empties (or shows only the added folders' takes) within a second.
   Tick it again.
6. "Add folder…": the panel closes and Bitwig's folder dialog opens. Pick a folder with audio files: its takes
   show as a group. Open the gear: the folder is listed, ticked. Untick it: its group goes. "Remove": it leaves
   the list (its files are untouched).
7. Open the panel, then click a project in the list: the panel closes, the click works as usual.
8. Open the panel, press Esc: it closes.
9. The fold arrows still work as before (click, right-click menus), and the recordings box's right-click menu.
10. A second Bitwig window's Dashboard: its gear works on its own preview.
11. Bitwig's log has no error lines from `[project-preview]`.

## NO PREVIEW ON RECENT PROJECTS (0.2.0-dev.8; replaces dev.6's "hide a project")

1. Dashboard, My Projects (or Project Browser): click a project. At the right end of the preview's bottom line
   (the line with "modified …" and the path) there is a tick box, **Hide from recent projects view**, unticked.
2. Recent Projects, box unticked: the preview shows there as before.
3. My Projects: tick the box. Nothing changes on this page (the box is ticked).
4. Recent Projects: no preview at all, and (since 0.2.0-dev.12) nothing under the list: no frame, no artwork,
   no cards, no arrangement, no fold arrows, no tick box, and no info line of Bitwig's either.
5. My Projects, My Templates, Project Browser: the preview shows as before, the tick box ticked. Click a
   project: name, tempo and key, cards, arrangement, the date and path in the bottom line.
6. Back and forth between Recent Projects and My Projects a few times: each page as in 4 and 5, nothing left
   over from the other (no "by …" line in the preview, no preview parts on Recent Projects).
7. Quick Start, then Recent Projects: as in 4.
8. Quit Bitwig and start it again (the Dashboard opens on Recent Projects): as in 4 from the start.
9. My Projects: untick the box. Recent Projects: the preview is back.
10. A project that dev.7's tick box had taken out of the Recent list is in the list again.
11. While a take plays in the preview on My Projects (box ticked), go to Recent Projects: it stops.

## EMPTY CARDS, SHORTER (0.2.0-dev.8)

1. Compact view, a project with no notes, no tasks and no recordings: the three cards end just under the
   tasks card's + line (about 83 px tall, 100 before). No gap under the + line.
2. Click from one such project to another: the cards keep that height (no jump). The very first one after
   Bitwig starts may settle once.
3. A project with several tasks or several lines of notes: the compact view is as tall as before (100 px).
4. Add a first task to an empty project in the compact view, remove it again: the cards follow, no flicker
   that goes on.
5. "Fit what's in them" on an empty project: as short as in 1. With notes or tasks: as tall as they need.
6. Expanded view: as before; with no tasks there is no empty line under the + line's box.

## NO FADE IN THE LISTS (0.2.0-dev.8)

1. A project with more tasks than fit, and more recordings than fit (compact view and expanded view): the
   last task and the last take in sight are as bright as the others. No dark shading over the list's bottom
   edge, or its top edge once scrolled down.
2. The lists still scroll (wheel, the thin bar), and their rows still take clicks.

## TITLE ONLY (0.2.0-dev.8)

1. Right-click the fold arrow at the preview's top right: the menu reads Expanded view, Compact view, Hide the
   boxes, Fit what's in them, **Title only**.
2. Pick Title only: just the project's line is left in the frame: artwork, name, tempo and key, stars, the
   arrow. No boxes, no arrangement or launcher, no bottom line. The list above gets the room.
3. Click other projects: the line follows. Stars can still be set; the artwork can still be changed.
4. Click the arrow: the expanded view. Click it again: Title only again. The menu shows the dot on the view
   in use.
5. Quit Bitwig and start it again: still Title only.
6. A take playing as Title only is picked: it stops.
7. The arrangement's own fold arrow has no "Title only" in its menu (three views, as before).

## TASKS IN THE COMPACT VIEW (0.2.0-dev.7)

1. Compact view, a project with tasks: the tasks box has no "x of y done" line at its bottom; the tasks have
   its room. Expanded view, and Fit: the line is back.

## MORE RECORDING FOLDERS (0.2.0-dev.7)

1. Right-click the MASTER RECORDINGS box (on its label, or on empty room; on a take the same items come
   under Rename… and Delete): heading **Recordings from**, **This project** with a dot, and **Add folder…**.
2. Add folder…: Bitwig's folder dialog. Pick a folder with a few audio files. Its files join the list under a
   small heading with the folder's name; the project's own takes are under **This project**.
3. Click another project: the added folder's files are there too (the folders are the same for every project).
4. Play a take from the added folder; star it; rename it; all as for the project's own. (Its star is kept in
   the mod's settings: no file is written into the added folder.)
5. Right-click, click the folder's name: its dot goes and its takes leave the list. Click it again: back.
6. Right-click, click **This project**: the project's own takes leave; only the folder's stay. Again: back.
7. Add a second folder: three groups, in the order This project, first folder, second folder.
8. Hide everything: the box says "All hidden: right-click to show.".
9. Under **Take a folder off this list**, click a folder: it leaves the menu and the list. Its files are
   still on the disk.
10. Quit Bitwig and start it again: the folders, and which are shown, are as they were left.
11. With no folder added and This project shown, the box looks as it did before (no headings).
12. The compact view and Fit work with the groups (the list scrolls).
13. A folder with more than 200 audio files: its heading says "newest 200 of N".

## THE VOLUME BAR DRAGS; PASTE WITH PROJECT BROWSER (0.2.0-dev.22)

**The volume bar**

1. Play a take. Press on the orange bar and move left and right without letting go: the bar follows the
   mouse and the take gets quieter and louder as it moves.
2. Let go: the bar stays. A single click still jumps the bar to that place.
3. Drag past the bar's left end: silent, the speaker goes grey. Past its right end: full.
4. Quit Bitwig and start it again: the bar is where it was left.

**Copy and paste with Project Browser** (needs Project Browser 0.1.0-dev.30 or later)

5. In Project Browser, right-click a project: Copy Notes, Tasks and Artwork. Click another project, then
   right-click its notes here: **Paste Notes, Tasks and Artwork from “the first one”**. Click: its notes and
   tasks are added, its artwork too if this one had none.
6. Right-click the notes here: Copy. In Project Browser, right-click another project: Paste … from this
   one's name. Click: the row is selected and the pasted notes and tasks show here within a second.
7. Copy and paste between two projects all within this mod: as before.
8. Type in the notes, then at once click the same project again in the list: what was typed stays.

## THE ARRANGEMENT'S ARROW ON "FIT" (0.2.0-dev.23)

1. Gear: Arrangement = Fit. Click a project with ten or more tracks that have clips: the arrangement is at
   its full height (Fit can't be taller), and its arrow points down.
2. Click the arrow: the arrangement goes to the short strip, the arrow points right. Click again: back to
   the full height. (Before: nothing moved.) The gear still shows Fit.
3. Click a project with few tracks (under ten): Fit is shorter than full. The arrow points right; a click
   unfolds to the full height, another click fits it again, as before.
4. Gear: Arrangement = Compact, then Expanded, then Hidden: each as before; the arrow folds and unfolds on
   Compact as before.
5. The boxes' arrow (top right) is unchanged.

## THE RECORDER'S FOLDER, A PROJECT'S OWN (0.2.0-dev.24)

1. Click a project, open the gear's panel: under "Recordings from" there is "Record to", showing
   "Bitwig's folder (master-recordings)" and a "Choose folder…" button.
2. Choose folder…: Bitwig's folder dialog opens on the project's folder. Pick a folder (make a new one if
   you like). Open the gear again: "Record to" shows that folder's name, and a "Bitwig's folder" button.
3. Open that project, record a take (Bitwig's round record button, or Record in the box), stop.
   The take's file is in the folder you picked, named as always (project name, date, time). It is NOT in
   the project's master-recordings folder.
4. Bitwig's "finished" notice: its show-in-Browser link shows the take where it is.
5. Back on the Dashboard: the take is in the Master Recordings box, with the orange dot (another folder).
   It plays, its waveform shows.
6. Gear: "Bitwig's folder". Record again: the take goes to the project's master-recordings folder, as before.
7. Another project: its "Record to" is its own (Bitwig's folder until you pick one).
8. Pick a folder on a drive, unplug the drive, record: the take goes to Bitwig's own folder (the log says why).
9. The file "master-recordings-folders.txt" in the project's folder has a line "record to: " and the folder.
   Delete the line by hand with Bitwig closed: Bitwig's folder again.
10. Help (gear, Recordings tab) mentions Record to.

## RECORD TO AS TICK BOXES (0.2.0-dev.25)

1. Gear, under "Record to": a tick box "This project (Bitwig's own folder)", then one for each folder of
   "Recordings from", then "Choose folder…". Exactly one box is ticked. Nothing is cut off at the right.
2. Tick a folder: the tick moves to it. Record a take in that project: it lands in that folder.
3. Tick "This project": takes go to the project's master-recordings again.
4. Click the ticked folder: the tick goes back to "This project".
5. Choose folder…: the folder picked is ticked, and it is now also in "Recordings from" (shown).
6. Remove the ticked folder from "Recordings from": it stays under "Record to", ticked, until another is ticked.

## MASTER / USER TABS IN THE RECORDINGS BOX (0.2.0-dev.26)

1. A project with only its own master-recordings: the header reads "MASTER RECORDINGS", as before.
2. A project with another folder (in "Recordings from", or ticked under "Record to"): the header is two
   tabs, MASTER RECORDINGS and USER. The one in sight is bright, the other grey (brighter under the mouse).
3. MASTER RECORDINGS lists only the project's own master-recordings takes. USER lists only the other
   folders' takes, under each folder's name.
4. The box opens on USER when the project records to another folder, on MASTER RECORDINGS otherwise.
5. Click each tab: the list changes; play, star, rename and delete work in both.
6. The magnifier opens the folder of the tab in sight.
7. The two names sit level with NOTES and TASKS. (Not measured: say if they sit high or low.)

## THE SETTINGS PANEL STAYS IN SIGHT (0.2.0-dev.27)

1. Fold the preview to Title only (the gear near the window's bottom). Click the gear: the panel opens
   ABOVE the gear, all of it in the window.
2. In it, pick Expanded: the preview grows, and the panel moves to under the gear's new place (it may blink once).
3. Pick Title only / Hidden / Compact / Fit in turn: each time the panel ends beside the gear, all in sight.
4. Help, opened with the gear at the bottom: all in sight too.
5. With the preview expanded, the panel opens under the gear as before.

## HIDE RECORDING DATES (0.2.0-dev.28)

1. Gear: a tick box "Hide recording dates" above "Recordings from". Tick it: within half a second each
   take's date and time are gone; its length and star stay on the second line, the rows as tall as before.
2. Untick: the dates are back. The setting holds for every project and after a restart.

## TABS UNDERLINED, "CUSTOM", A MAGNIFIER PER FOLDER (0.2.0-dev.29)

1. With another folder: the header's tabs read MASTER RECORDINGS and CUSTOM; the one in sight has the orange
   line under it, as ARRANGER / LAUNCHER in the arrangement view. No magnifier in the header.
2. Each folder's heading in the list ("This project", "bounces various") has a magnifier: it opens that folder.
3. A project with no other folder: "MASTER RECORDINGS" and its magnifier in the header, as before.
4. The orange line is whole (not cut at the bottom) and doesn't touch the first heading. (Not measured.)

## TALLER CARDS, SMALL RECORD BUTTON, "+" ICONS, REMOVE (0.2.0-dev.30)

1. The three boxes are 18 px taller. Under a folder's heading four takes show whole: the fourth's date line and star too.
2. The Record button is about 104 px wide, in the middle of the box; not across it.
3. Gear: "Add folder…" and "Choose folder…" are each a "+" icon; each opens the folder dialog as before.
4. Tick a folder under "Record to": it is in "Recordings from" and ticked there (shown).
5. "Remove" beside the folder you record to: it leaves both lists, and "This project" is ticked under Record to.

## NOTES/TASKS HEADING (dev.31), THE STRIP STAYS PUT (dev.32)

1. Gear's panel: the first heading reads "Notes/Tasks" (was "Boxes").
2. A project with a custom folder and no master recordings: click MASTER RECORDINGS and CUSTOM in turn.
   The waveform strip and the Record button don't move.

## NO FOLDER LINE, MAGNIFIERS IN THE GEAR (0.2.0-dev.33)

1. Both tabs: the list starts with a take; no "bounces various · newest…" line. Four whole takes show.
2. Gear, "Recordings from": a magnifier right after "This project" and after each folder's name. Each opens its folder.
3. A folder's row still has its tick box and "Remove" at the right.
4. The boxes are as tall as before dev.30 (264 px).

## A TAKE PLAYS ON THROUGH A SIZE CHANGE (0.2.0-dev.34)

1. Play a WAV take. Click the boxes' fold arrow, or pick Expanded / Compact / Fit in the gear: it plays on.
   In the expanded box the strip shows it, its line moving; its icon is "stop".
2. Change the arrangement's view while it plays: it plays on.
3. Pick Hidden or Title only: it stops (as before).
4. Click another project, or leave the Dashboard: it stops (as before).
5. An MP3 take (Bitwig's own player) still stops on a size change: known.

## THE TABS' NAMES AS NOTES AND TASKS (0.2.0-dev.35)

1. MASTER RECORDINGS and CUSTOM are the same size as NOTES and TASKS and sit on the same line.
2. The orange line under the tab in sight is whole.
3. The arrangement's tabs (ARRANGER, LAUNCHER…) are unchanged.

## THE GEAR AS A BUTTON (dev.36), THE TICK BOX'S WORDS (dev.37)

1. The gear is a black icon on an orange square with a black edge, 24 px, as tall as Bitwig's square buttons.
   It opens the panel as before. The project's name and the fold arrow beside it haven't moved oddly.
2. The panel's tick box reads: Hide from "Recent Projects" view.

## SHORTER FOOTER (dev.38), ORANGE WORDS IN THE RECORD BAR (dev.39)

1. The "modified … path" line sits nearer the bottom border, with less room over it; the preview is about
   14 px shorter. With the arrangement showing, the line is still clear of the bar numbers.
2. A project that isn't the open one: "Open this project to record it" is orange, centred where Record would be.

## THE GEAR PLAIN ORANGE, THE RECORD BAR AT ONCE (0.2.0-dev.40)

1. The gear: a plain orange square, a thin black edge, the gear black in its middle. No stripes.
2. Click projects one after another: "Open this project to record it" (or Record, on the open project) is
   there at once, not after seconds of "…".

## THE FOOTER'S MAGNIFIER (0.2.0-dev.41)

1. The magnifier at the end of the path sits level with the path's text (2 px higher than in dev.39). It
   still opens the folder, and none of it is cut off.

## THE CODE REVIEW'S FIXES (0.2.0-dev.42)

1. Play a take (WAV), then click another project within a second, or close the Dashboard: within about a
   second nothing plays on. Play a take and change the view's size (fold arrow): it still plays on.
2. With two tabs, pick Custom, then change the view's size: still on Custom, and the takes are there at
   once (no "…").
3. In the gear's panel add a custom folder with no takes in it, or change Record to: the takes card's
   header follows within seconds (one tab or two, the right one bright).
4. A project with long notes: click it, click another, click back. The notes start at their top.
5. Open the gear's panel and close it (click away, Escape): the Dashboard is as before; open it again a few
   times, resize the window with it open: it stays by the gear.
6. Record on the open project from the Dashboard's bar, with Record to on the project's own folder and on
   a picked folder: the take lands where it says, and the click is as quick as before.
7. Tick a task, edit a task, change tasks.txt in a text editor: each shows within a few seconds.
8. Click a take's play icon several times fast: plays and stops each time, the icons follow, nothing flickers.
9. Hover a recordings tab and move the mouse straight out of the window: the tab isn't left bright.
10. Copy Notes here, then Copy Notes from the same project in Project Browser (once it is updated), paste
    here: the newer copy is pasted.
11. Gear's panel with "Title only": no view is marked in either row.
12. Help: the text fills the panel's width, no line cut off at the right.
13. Bitwig's log: no line starting "project-preview" with an exception after all of the above.

## ONE RECORDINGS FOLDER FOR ALL PROJECTS, THE NEW NAME (0.2.1-dev.1)

Before: in Patchbay the mod is listed as **Dashboard: Project Preview** (not "Dashboard: Project: …").
Have a scratch folder ready, e.g. `~/Music/Masters`.

1. Gear's panel, Record to: at the top, "Override default project recorder location" and under it, muted,
   "(this applies to all projects)". Both fit the panel; nothing cut off.
2. Tick it: the panel closes and Bitwig's folder dialog opens. Cancel: still unticked.
3. Tick it again and pick `Masters`: ticked, with "Masters", its magnifier and **Change** under it, then
   "A folder for each project" ticked. The magnifier opens `Masters` in Finder.
4. The project's own choices now read "Default (Masters)" (ticked) and "This project (Bitwig's own folder)".
5. Open a saved project, record a short take from the Dashboard's bar: it lands in
   `Masters/<project folder>/`, named as Bitwig names it. The takes box shows two tabs, CUSTOM bright, with
   the take (orange dot).
6. Untick "A folder for each project", record again: the take lands in `Masters/` itself, named
   `<project folder> - <date>.wav`. Both takes show for this project; another project shows neither.
7. Tick "This project (Bitwig's own folder)" for this project, record: the take lands in its own
   master-recordings. The Masters takes still show (CUSTOM). Another project still records to Masters.
8. Tick "Default (Masters)" again: it records to Masters again.
9. A project with its own Record to folder (picked with +): keeps recording there with the override on.
10. **Change** picks another folder: the panel follows; new takes go there.
11. Untick the override: Record to is as before (This project + folders). Tick it again: no dialog, the
    last folder comes back.
12. Help (Recordings): the new paragraph about the override reads well and fits.
13. Bitwig's log: no line starting "project-preview" with an exception.

## STARS FROM THEIR FILE, BITWIG'S GEAR (0.2.1-dev.2)

1. The settings button beside the fold arrows is a gear (Bitwig's own, action/setup.svg), not sliders: lit
   orange as before, and the panel opens as before.
2. In Project Browser, click a project so the card shows it, then right-click it and click a star: the card's
   stars change within about a second, with nothing else changing (notes, tasks, a take playing go on).
3. "No stars" from the Browser's menu: the card's stars all go grey within a second.
4. Stars clicked in the card itself: as before (no flicker back to the old number).
5. Another project chosen while a star is being set: the card shows the new project's own stars.
6. Bitwig's log: "stars of … changed in their file: a -> b" for 2 and 3; no line starting "project-preview"
   with an exception.

## THE PROJECT PANEL'S NOTES & TASKS (0.3.0-dev.1)

Open a saved project and show the Project Panel (the one with Settings, Info, Sections, Files, Plug-ins).

1. Above Project Remotes: "Project Notes & Tasks" with a fold arrow; under it the artwork square, five stars,
   seven colour dots (only with Project Browser installed), then the NOTES and TASKS cards: the same as the
   Dashboard shows for this project.
2. Info tab: the cards take the room under the fields. The dark box under Copyright (Bitwig's own Comments
   box) is small, not a big gap. Click in it: it still takes typing (Bitwig's own; nothing to keep).
3. Sections, Files, Plug-ins: the list gets most of the height and the section is shorter. Back to Info: the
   section grows again (within half a second).
4. Type a note. Space and letters type; they don't start playback or other shortcuts. Open the Dashboard:
   its card for this project has the note.
5. Tasks: add one, tick one, pin one. The Dashboard shows the same.
6. Stars: click the 4th, four go orange. Click it again: none. The Dashboard shows the same.
7. Colour: click a dot, it gets a white ring. Project Browser shows that colour at its next scan (or the next
   time the Dashboard opens). Click it again: no colour.
8. Artwork: click the square (or drop an image on it): the image shows. The pencil changes it, the cross
   removes it. The Dashboard shows the same.
9. On the Dashboard, change the open project's stars and its note, then close the Dashboard: the panel shows
   both within about 2 seconds.
10. The fold arrow: the section folds to its title and the page above gets the room. Restart Bitwig: still
    folded. Unfold.
11. File > New: "Save the project to keep notes, tasks, stars and artwork here." Save it: empty cards, no
    stars, an empty artwork square.
12. Save As (a new version): the section follows the new file (its own notes, empty, as on the Dashboard).
13. Two projects open in tabs: each one's panel shows its own project.
14. Right-click a card: Copy and Paste Notes, Tasks and Artwork work as on the Dashboard.
15. Bitwig's log: lines "Project Panel section on tab N: …" (the heights each tab gets: send them, they tune
    the room); no line starting "project-preview" with an exception.

## THE PANEL'S SECTION ON INFO ONLY, FITTED; NOTES FOLLOW THEIR FILE (0.3.0-dev.2)

1. Settings, Sections, Files, Plug-ins: no "Project Notes & Tasks"; the lists have their whole height as
   before. Info: the section shows at once (no half-second wait).
2. Info: the section sits close under Copyright (Bitwig's Comments box as small as Bitwig lets it be: does it
   still show a line you can click in?). The notes card is as tall as its text plus about three empty lines;
   the tasks card as tall as its tasks and the add row, no empty space. What's spare is under the section.
3. Type a few lines into the notes: the card grows with them. Add tasks: the tasks card grows; remove some:
   it shrinks.
4. Very long notes (or many tasks): the card stops growing at about 480 px and scrolls inside.
5. Right-click the artwork, the stars, the notes or the tasks (also an empty tasks card): Copy Notes, Tasks and
   Artwork. Save As a new version: the section shows the new version, empty. Right-click: Paste … from the old
   one: notes, tasks and artwork show at once.
6. Notes changed elsewhere: change the open project's note on the Dashboard, close it: the panel's note shows
   the change within a second. Change it in the panel, open the Dashboard (same project selected): its card
   shows the change within a second. Typing in either is never undone.
7. Artwork changed on the Dashboard or pasted there: the panel shows it within about 2 seconds.
8. Stars and colour as in dev.1.
9. Bitwig's log: one line "Project Panel, Info tab (device px): page …, its Comments box …, section …"
   (send it); no line starting "project-preview" with an exception.

## THE PANEL'S SECTION AT THE BOTTOM; NOTES AND TASKS FOLD ON THEIR OWN (0.3.0-dev.3)

1. Info tab: Bitwig's fields at the top, its Comments box under them stretching as without the mod; our
   section at the very bottom, no empty space under it.
2. "Project Notes & Tasks" is a plain heading: no arrow, a click does nothing.
3. The NOTES card has a fold arrow left of its label; so has TASKS. Click Notes' arrow: the notes card shrinks to
   its label line, the Comments box gets the room. Click again: back. Same for Tasks (folded it shows "2 of 5
   done" at the right of its label line).
4. Fold one, switch project (or quit and reopen Bitwig): it is still folded. The Dashboard's cards don't fold
   this way (unchanged).
5. Long notes and many tasks: the section never takes more than half the Info tab; the cards scroll inside.
   Make the Bitwig window shorter: the cards get smaller with it; taller: they get their full height back.
6. Typing new lines: the notes card grows (up to that half), about three spare lines under the text.
7. As in dev.2: Info tab only; notes follow their file; Copy / Paste on a right-click anywhere in the section.
8. Bitwig's comments stay in sight: type 10 or so lines in Bitwig's Comments box (or open a project that has
   them). All of them show, with a spare line under them; our cards get smaller to make room (never under about
   3 lines each) and scroll inside. Type more lines: within half a second our cards shrink again. Delete them:
   our cards get their room back (up to half the tab).
9. Small screen: make the Bitwig window short (or try a laptop screen) with long Bitwig comments: Bitwig's
   comments first, our cards smallest. Folding one of our cards gives the other its room.
10. Bitwig's log: one "Project Panel, Info tab (device px)" line about 2 s after the cards show, with the
   Comments box's lines, what the page needs, what the cards ask for and their room (send it if anything looks
   wrong); no "project-preview" exception lines.

## OUR CARDS GET ALL THE ROOM BITWIG'S COMMENTS DON'T NEED (0.3.0-dev.4)

1. A project with no Bitwig comments: the Comments box is three lines tall; our notes and tasks cards show all
   their text and tasks (no scroll bar), unless the screen really is too short.
2. Type comments in Bitwig's box: each new line makes the box a line taller and our cards a line shorter, within
   half a second; two empty lines stay under the last comment. Delete them: our cards get the room back.
3. Very long comments on a short window: Bitwig's comments first, our cards at their smallest (about 3 lines).
4. As in dev.3: section at the bottom, Notes and Tasks fold on their own, title a plain heading.
5. Bitwig's log: the "Project Panel, Info tab (device px)" line: "their room" now near the tab's height less
   the page's need (not half the tab).

## ONE SPARE LINE EACH; USE ALL SPACE (0.3.0-dev.5)

1. Our notes card: one empty line under the last line of text to type into (dev.4: about three).
2. Bitwig's Comments box, empty: one line tall. With comments: all their lines and one empty line under them.
   Less padding round them than dev.4.
3. Right-click the artwork, the stars or the colours: "Use All Space" (no tick), then Copy / Paste.
4. Click it: Bitwig's Comments box shrinks to one line (even with many comments: it scrolls), our notes card
   takes the rest of the tab; the tasks card stays as tall as its tasks. Right-click again: "Use All Space"
   ticked; click: back as in 2.
5. Use All Space on, notes folded: the tasks card takes the rest. Both folded: Bitwig's box gets it back.
6. Use All Space is kept: switch project, restart Bitwig: still on.
7. Bitwig's log: the "Project Panel, Info tab" line ends "; Use All Space on" while it is; no exception lines.

## BITWIG'S OWN TICK BOXES (0.3.0-dev.6)

Asked: "we need to change our tickbox design to match bitwig" (the round ones in Bitwig's Settings).

1. Tasks card, on the Dashboard and in the Project Panel's Info tab: each task's tick box is Bitwig's own, as in
   Settings: a grey circle when not done, the accent (orange) circle with a tick when done.
2. Click a task's box: it ticks, the task is struck through and moves as before. Click again: unticked.
3. The rows line up as before: the box in the middle of its row, the pin of a pinned task in the same place.
4. The settings panel (the gear): every tick box is Bitwig's round one ("Title only", "Hide from Recent
   Projects", "Hide recording dates", the recordings folders, the recorder location ones). A click on each does
   what it did.
5. A theme from Patchbay, if you use one: the boxes take its tick box colours, as Bitwig's Settings do.
6. Bitwig's log: no "a tick box's click" or "a tick box's size" lines, no exception lines.

## TICK BOX WORDS AT BITWIG'S GAP (0.3.0-dev.7)

Asked: "our text alignment is not correct apply to other boxes also" (dev.6: words 13 px after the circle).

1. Settings panel (gear): each tick box's words start about 6 px after the circle, as in Bitwig's Settings
   (dev.6: about 13). "(this applies to all projects)" starts exactly under "Override default…".
2. "A folder for each project" (indented under the override) lines up with the words above it.
3. Tasks card: a task's text starts at the same place on every row: ticked, unticked, pinned, and the
   "+" row's field. The circles sit under the pin and the + (same middle).
4. The magnifier after "This project" in "Recordings from": 6 px after the words, as before.
5. (also dev.7, "Yes, match both") Notes card, on the Dashboard and in the Project Panel: the text is white and
   its lines as close together as in Bitwig's Comments box (dev.6: grey, 3 px more between lines). In the
   Project Panel, side by side with Bitwig's comments: the same font, size, colour and spacing.
6. One empty line under the notes to type into, of the same height as a line of text.

## RECORDINGS AS BITWIG'S BROWSER LISTS FILES (0.3.0-dev.8)

1. Dashboard, a project with several takes: each take is one line: Bitwig's orange audio-file icon, the
   name, and the star at the right, on a dark list background like the browser's.
2. Point at a take: a play button appears left of its star. Move away: it goes. While a take plays its
   button shows stop, mouse or not. Clicking it plays or stops the take, as before.
3. Click a take's name: its row turns blue and it goes into the strip under the list. With the strip's
   speaker on, it plays too; with the speaker off, it only goes into the strip.
4. The panel over the strip shows the picked take: the icon and its name, then Length, Recorded (date and
   time), Rate ("44.1k") and BPM (the project's tempo). "Hide recording dates" in the gear leaves Recorded
   out. A take from another folder shows no BPM.
5. When the card opens, the newest take is in the strip and its row is blue, its panel filled.
6. About 4 takes in sight; more scroll. Right-click a take: Rename… and Delete, as before.
7. Compact view (cards folded): one-line takes, about 6 in sight, no panel and no strip; clicking a take
   plays it, clicking again stops it.
8. Recording a new take with REC: it comes at the top; the newest is in the strip once finished.

## BLACK LIST, BLUE PICK, DATE IN FULL (0.3.0-dev.9)

1. The takes sit on black, the same black as the player strip under them (dev.8: light grey).
2. The picked take's row is dark blue, as in Bitwig's browser (dev.8: grey). The stars show clearly.
3. The panel's facts start under the icon: Length, Recorded with the full date and time ("6 Jun 2026
   18:43"), Rate and BPM, all in the card, none cut off.

## BLACK OR GREY CARDS, ROUNDED GREY BORDERS (0.3.0-dev.10)

1. Dashboard: the Notes, Tasks and Master Recordings cards are all black, each inside a thin rounded grey
   border, like Bitwig's browser pane.
2. Gear's panel: a new tick box "Black backgrounds", ticked. Untick it: all three cards turn the old grey
   at once (still with the grey border); the takes' list is grey too, the picked take still blue. Tick it
   again: all black.
3. Quit and restart Bitwig: the choice is kept.
4. Project Panel (Info tab): the Notes and Tasks cards follow the same choice (black next to Bitwig's own
   near-black Comments box). If they only change after you click in the panel, tell me.
5. Text, stars, tick boxes and fold arrows are all readable on black.

## REAL ROUNDED CORNERS, FULL ICON, EVEN GAPS (0.3.0-dev.11)

1. Dashboard: the Notes, Tasks and Master Recordings cards have clearly rounded corners (as round as the
   artwork's), with the thin grey border following the curve all the way round.
2. The other boxes are smoothly rounded too: the arrangement preview, the player strips, the artwork when it
   has no picture, the record dot is a true circle.
3. The panel under the takes list: the orange file icon beside the name shows whole, not cut off.
4. Project Panel (Info tab): the room over "Project Notes & Tasks" and the room under the artwork look the
   same (9 px each).
5. "Black backgrounds" off: the grey cards keep the same rounded corners.

## USE ALL SPACE ANYWHERE IN THE SECTION (0.3.0-dev.12)

1. Project Panel (Info tab): right-click the "Project Notes & Tasks" title, the gaps between the parts, the
   artwork row, inside the Notes card and inside the Tasks card: each menu ends with "Use All Space" (ticked
   while on), after that spot's own items (bullets, Copy / Paste, task items).
2. Clicking it switches Use All Space as before, from any of these spots.
3. The Dashboard's cards don't offer it.

## DRAG BAR BETWEEN NOTES AND TASKS (0.3.0-dev.13, includes dev.12)

1. Project Panel (Info tab), both cards open: between Notes and Tasks a grip of three short grey lines; it
   gets lighter with the mouse over it.
2. Drag it up: Notes get shorter, Tasks taller, by as much; down: the other way. The section keeps its height,
   Bitwig's fields above don't move. Neither card goes below about 3 lines.
3. A single click on it changes nothing.
4. Switch to another project, quit and restart Bitwig: the split stays where you left it (one split for all
   projects). Typing more Bitwig comments or making the window shorter keeps the same proportion.
5. Double-click the bar: the cards size themselves again, as before.
6. Fold Notes or Tasks: no grip, dragging does nothing. Unfold: the grip is back.
7. Use All Space on: the bar splits all the room between the cards.
8. Dashboard: no drag bar.
9. (dev.12) Use All Space on a right-click anywhere in the section.

## 0.3.0-dev.14: drag bar that shows, take rows, value line, Black Backgrounds in the panel's menu

Found in the user's pictures for the README (2026-12-12) and his word "long file names are still an issue.. mouseover not doing anything".

1. Project Panel, Info tab, Notes and Tasks both open: there is a 9 px gap between the two cards with three short
   grey lines in its middle. (dev.13: no gap at all, the cards touched, nothing to drag.)
2. Point at the lines: they brighten. Drag up and down: the room moves between the cards. Double-click: automatic again.
   Bitwig's log then has "Notes and Tasks split at N %".
3. Master Recordings: every take's star is at the row's right edge, in one column. Point at a take: the play
   button shows just left of its star.
4. A take with a very long name: the name is cut with "…", and its play button and star are still at the right.
   If not, send a picture of that row.
5. The panel under the list: the values (7:17, the date, 44.1k, 127) show whole, not cut at the bottom.
6. Right-click in the Project Panel section: "Black Backgrounds" under "Use All Space", ticked while black.
   Choosing it turns the cards grey / black at once; the gear's tick box follows.

## TASKS IN BITWIG'S NOTES WHITE (0.3.1-dev.2; dev.1 drew them nearly invisible, the wrong style colour)

The task text was grey (#AEAEAE) beside white notes (#FFFFFF). It now takes the colour Bitwig's own text
boxes write in (the theme's text-box style, as the Comments box and our notes).

1. Dashboard, a saved project with notes and tasks: the open tasks' text is the same white as the notes.
2. A done task is still dim and struck through.
3. Double-click a task to change it: the text being typed is the same white.
4. Project Panel, Info tab: the same there, beside Bitwig's Comments box.
5. Black backgrounds on and off: the white is the same on both.
6. Take names and the values under the takes list are unchanged (grey, as file names in Bitwig's browser).

## MASTER RECORDINGS IN THE SAME WHITE (0.3.1-dev.3)

1. Master Recordings: every take's name is the same white as the notes and tasks.
2. The panel under the list: the picked take's name and the values (7:17, the date, 44.1k, 127) are white;
   the small labels over them (Length, Recorded, Rate, BPM) are still grey.
3. The picked take's row is still blue, with its name readable on it.
4. A long take name is still cut with "…", with the play button and star at the right.
5. Compact view: the take names are white there too.
