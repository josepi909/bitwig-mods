# Testing Project Browser

Two halves: a script for what can be checked without Bitwig, and a checklist for what needs clicking.
Before each install, run the script; after installing, go through the checklist, then run the script's
log check.

## 1. The script (about 3 minutes)

In the mod's folder:

```bash
python3 tests/run.py
```

| Part | What it proves |
|---|---|
| `build` | It compiles, and Patchbay's own preparation accepts it on every Bitwig installed that Patchbay supports: Patchbay won't call it "not available" or fail to load it. |
| `lint` | Every hook and every method Bitwig calls in the mod catches `Throwable`, so a mistake in the mod is logged instead of taking Bitwig down. |
| `library` | The scan, `projects.json`, the filters, sorts and search, and sharing artwork, on a made-up folder of projects (26 checks). |
| `logs` | Bitwig's last two runs and Patchbay's last session: no errors from the mod, no fatal crash, and which version Patchbay loaded. Exceptions from other mods are listed but don't fail it. |

It ends with `ALL PASSED` (exit code 0) or `SOME PARTS FAILED` and what failed.

## 2. In Bitwig (about 10 minutes): 0.1.0-dev.5

Install with Bitwig closed, then start Bitwig from Patchbay. If Bitwig shows a crash dialog at any point,
click **Cancel** (don't send it), note the step, and run `python3 tests/run.py logs`.

**What dev.5 changes** (Dashboard → Project Browser)

1. **Click a project's arrow**: it folds out (arrow points down); click again, it folds back. The project
   is not opened. Clicking a bit left of the arrow, or just right of it, also folds.
2. **Click a project anywhere else** (artwork, name, stars, date): it's chosen and does NOT fold.
3. **Double-click a project's name**: it opens. Double-click its arrow: it doesn't open.
4. **"All projects" (a long list), scrolled down, then another long filter or a sort**: the list jumps to
   the very top and the **top project is lit** and visible (dev.4 stopped about 19 rows down).
5. **Project names**: the same grey as Bitwig's own Recent list, not white. A chosen filter stays white.
6. **The filter column**: the gap on its right (before the list) as wide as the one on its left.

**As before** (quick check)

7. Stars whole and in one column with the dates; Up / Down after a filter change move on from the top.
8. Right-click: Open, Show in Finder. Keyboard: Right folds out, Left folds back, Enter opens.
9. Nothing jumps when switching filters; Bitwig doesn't feel laggy.

Afterwards: `python3 tests/run.py logs`. In the log: `a project row pressed at x …` (the first 4 clicks on
project rows: where, and whether it folded), `list to the top: position … -> 0`, `the list's top chosen:`.

## 12. In Bitwig: 0.1.0-dev.16 (a changed artwork shows in the list)

1. Choose a version in the list. In Project Preview, give it another artwork.
2. Within about a second or two the small picture in the list's row is the new one (no Scan pressed).
3. Do the same for a project whose picture comes from its folder (artwork / cover image): it follows too.
4. Change it back: the row follows again.

Afterwards: `python3 tests/run.py logs`. In the log: `artwork of … changed: scanned again`.

## 11. In Bitwig: 0.1.0-dev.15 (Newest only with the filters; hide stars, hide colours)

**Newest only**

1. Note the numbers beside the filters. Tick **Newest only**: no number changes.
2. Click **Has recordings**: about 12 projects, with the tick and without. One row each, no fold arrows.
3. The same for **5 stars**, **3 stars and up**, **Open tasks**: the same projects with the tick as without.
4. Untick it: the arrows are back, projects fold out as before.

**Hide stars, hide colours**

5. Right-click a project: at the end of the menu, under **List**: **Hide stars** and **Hide colours**.
6. **Hide stars**: no row has stars any more, the names have more room. The menu now says **Show stars**.
7. **Hide colours**: the circles are gone, the dates stay in line at the right. **Show colours** brings them back.
8. The same two items are in a version's right-click menu.
9. With both hidden: the star filters and the colour circles at the left still filter the list.
10. Quit and restart Bitwig: what was hidden is still hidden.

Afterwards: `python3 tests/run.py logs`. In the log: `the list's stars: hidden`, `the list's colours: shown`.

## 10. In Bitwig: 0.1.0-dev.14 (the colour circles in one column)

1. In the list, look down the colour circles of projects with different dates ("Yesterday, 21:47",
   "3 Dec, 06:49", "30 Nov, 00:58"): they stand exactly under each other.
2. Give a project a colour from its menu, then another: the circle appears in that same column.
3. Sort by Name, then by Last opened: still one column.
4. The dates still end on one line at the right, and no circle touches a date or the stars.

## 9. In Bitwig: 0.1.0-dev.13 (the right margin)

Install with Bitwig closed, then start Bitwig from Patchbay. Crash dialog: **Cancel**, note the step.

1. The room right of the dates is as wide as the room left of "New Project" (about 32 px each).
2. The search field, the rows and the Scan button end on one line at the right.
3. The scroll bar (a long list) sits just right of the rows, inside that margin.
4. The Show column is closer to the list; the colour mark sits a little closer to the stars and the date.
   A row dated "Yesterday, ..." still shows its mark with room on both sides.
5. Sections 7 and 8, if not tried yet.

## 8. In Bitwig: 0.1.0-dev.12 (no auto-backups)

Install with Bitwig closed, then start Bitwig from Patchbay. Crash dialog: **Cancel**, note the step.

1. Open the browser and wait for the first scan: the footer drops from 1421 projects to about 280 (about
   4200 versions). Nothing from an "auto-backups ..." folder is listed.
2. Search for a project you know has backups (for example "eurika" or "higher states"): only the project's
   own versions come up, no backup copies.
3. The filters' counts are smaller too (they counted the backups before).
4. Section 7's steps (the picker closes), if not tried yet.

## 7. In Bitwig: 0.1.0-dev.11 (the picker closes)

Install with Bitwig closed, then start Bitwig from Patchbay. Crash dialog: **Cancel**, note the step.

1. Right-click a filter circle, click a colour in the picker: the circle changes **and the menu closes**.
2. Right-click a circle, open the ">" and choose another palette: the picker stays open on the new palette;
   click a colour: it closes.
3. Right-click a project, click one of the seven colours under "Colour": the project gets it and the menu
   closes.
4. Give two circles the very same colour, then right-click a project and click the second of them in the
   row: the project gets the second mark (filter by each circle to see which).
5. Still open from section 6 if not tried: step 9 (the theme).

## 6. In Bitwig: 0.1.0-dev.10 (pick the colours, 1 and 2 star filters, no jump, theme)

Install with Bitwig closed, then start Bitwig from Patchbay. Crash dialog: **Cancel**, note the step.

1. **No jump**: click "All projects", then "Opened this week" (a short list, no scroll bar), then back.
   The dates, stars and "vers" stay in the same place: nothing moves 12 px sideways. With a long list the
   scroll bar sits right of the dates, over an empty strip.
2. **Star filters**: five rows now: 5, 4+, 3+, 2+, 1+ (stars, a small "+"). "2+" shows every project
   with two stars or more; "1+" plus "Unrated" is all of them.
3. **Pick a colour**: right-click one of the seven circles in the left column: Bitwig's own colour
   picker opens in a menu (the grid, an X, the ">" for palettes). Click a colour: that circle is that
   colour now, and so is every project marked with it, at once. Note whether the menu closes by itself.
4. **The X** in the picker: the circle goes back to its first colour (red, orange, ...).
5. **Palettes**: the ">" in the picker: choose "Ice Pops" (or another). Right-click another circle: the
   picker opens on that palette. "Import from Image" is Bitwig's own; try it only if you want to.
6. **Right-click beside the circles** (same row): no menu. Left-click a circle: still the filter.
7. **A project's menu** (right-click a project): under "Colour" a row of the seven colours as they are now
   (Bitwig's own colour buttons), then "No colour" if it has one. Click one: the project gets that mark.
8. Quit and restart Bitwig: the circles' colours, the projects' marks and the palette are still there.
9. **Theme**: change Bitwig's look while the browser shows (a theme mod's other theme, or Settings >
   contrast): texts, stars, tick boxes and the chosen row follow within half a second. The ring round a
   chosen circle is the theme's bright text colour (white as before in the usual theme).

Afterwards: `python3 tests/run.py logs`. In the log: `colour picker for ...`, `colour N (...) is now #rrggbb`,
`the picker's palette: ...`, and (step 9) `the theme's colours changed: the page made again`, once per change,
not over and over.

## 5. In Bitwig: 0.1.0-dev.9 (four look changes, a faster scan)

Install with Bitwig closed, then start Bitwig from Patchbay. Crash dialog: **Cancel**, note the step.

1. **Star filters** (left column): three rows drawn as orange stars: five, four with a "+", three with a
   "+" (and up), each with its count at the right. Click each: the list filters as "5 stars", "4 stars and
   up", "3 stars and up" did.
   (dev.10 adds 2+ and 1+: section 6.)
2. **Colour row**: no word "Colour" any more; seven **round** marks from the left. Click one: only that
   colour (ringed white). Click it again, or beside the marks: all again.
3. **Colour marks in the list** (a coloured project): round too, between the stars and the date.
4. **Version counts**: each project row says "12 vers" ("1 ver") in a column of its own, at the right,
   just left of the stars: the counts line up one under another. Long names are cut before it.
5. **Scan**: everything found as before (same project and version counts in the footer as dev.8). Projects
   kept inside a project's own samples / plugin-states / recordings / bounce folder are no longer looked
   for (none expected).
6. Ratings still follow: click stars in Project Preview: the browser's stars follow within half a second;
   a rating changed while the Dashboard was closed shows after coming back.

Afterwards: `python3 tests/run.py logs`. The `scanned: … in N ms` lines should say fewer ms than dev.8's
(about 140 ms before).

## 4. In Bitwig: 0.1.0-dev.8 (what dev.7 couldn't show, and Newest only)

Install with Bitwig closed, then start Bitwig from Patchbay. Crash dialog: **Cancel**, note the step.

1. **Tick boxes**: each folder under "Folders" has a small box left of its name, orange inside when on
   (as Project Preview's task boxes). Untick one: its projects leave. Click its greyed **name**: it comes
   back on (a click anywhere on a turned-off folder turns it on).
2. **Right-click a project**: a menu at last: Open, Show in Finder, (Use this artwork for every version),
   then a **Colour** heading with the seven colours. Pick one: a circle in that colour between its stars
   and its date. Right-click again: **No colour** takes it off.
3. **Right-click a version**: Open, Show in Finder. **Right-click a folder** (left column): Show in Finder,
   Don't look in this folder, Remove from the list.
4. **Colour row** under the filters: seven circles. Click one: only that colour's projects (ringed white).
   Click it again, or the word "Colour": all again. Quit and restart Bitwig: colours still there.
5. **Newest only** (under the Colour row): tick it: one row per project, no fold arrows; stars and dates
   are the newest version's; "5 stars" and the other filters count by the newest version; a search finds
   project names and newest versions' names only. Untick: as before.
6. **Double-click** a project's arrow: it folds twice (opens nothing). Double-click its name: it opens.
7. **Live stars after a scan**: choose a version, wait a minute (a half-minute scan passes), click stars in
   Project Preview: the browser's stars still follow within half a second.
8. Open a project, work a minute, come back to the Dashboard: the list is as you left it and refreshes.

Afterwards: `python3 tests/run.py logs`. In the log: `on the screen` / `off the screen`, `colour menu for …`,
`colour of …`, `colour filter: …`, `newest only: on`; and NO `scanned:` lines while a project was open.

## 3. In Bitwig: 0.1.0-dev.7 (dev.6 passed 1-5 and 9-10; colours again)

Install with Bitwig closed, then start Bitwig from Patchbay. Crash dialog: **Cancel**, note the step.

**Folders** (left column, under "Sort by")

1. "Folders" lists your Projects folder with a ticked (orange) box and its project count.
2. **+ Add folder…** opens Bitwig's folder picker; choose a folder with projects in it: it's listed, ticked,
   and its projects come into the list within a second or two.
3. Click a folder's **name**: only its projects show (the row lit). Click it again: all again.
4. Click a folder's **tick box**: it unticks, greys, and its projects leave the list. Tick it again: back.
5. Right-click a folder: Show in Finder, Don't look in this folder, Remove from the list (the projects stay
   on the disk). Untick or remove every folder: the list is empty, nothing breaks.

**Colours**

6. Right-click a project: under a **Colour** heading in the menu, pick one (dev.7: no submenu): a circle in
   that colour appears between its stars and its date, centred in the gap. Pick another: it changes.
   **No colour**: it goes.
7. The **Colour** row under the filters: click a circle: only that colour's projects (circle ringed white,
   row lit). Click it again, or the word "Colour": all again.
8. Quit and restart Bitwig: the colours are still there.

**No Scan needed**

9. Choose a version, then click stars in Project Preview: the browser's stars change within half a second
   (the version's row, the project's row, the star filters' counts).
10. Save a new version of a project in Bitwig (or add a project folder in Finder), go back to the Dashboard:
    it's in the list within about 30 seconds, without pressing Scan. The footer doesn't flash "Scanning…".

**As before** (quick check): the arrow folds, filters jump to the top, double-click opens, keyboard works.

Afterwards: `python3 tests/run.py logs`. In the log: `colour menu for …`, `colour of …: Blue`, `colour filter: …`.

## 13. dev.20: the filters in the left column

1. Open the Dashboard and click **Project Browser**: the filters (Show, Sort by, Folders) are in the left
   column under the entries. New Project, Open File and Manage Licenses are gone while it shows.
2. The search field and the list start where Bitwig's own do: click **Recent Projects**, then **Project
   Browser**, and watch the left edge of the search field. It shouldn't move.
3. Click **Recent Projects**, **My Projects**, **My Templates**, **Quick Start**: each time the filters are gone
   and the three buttons are back, spaced as before.
4. The Project Preview panel stays where it is, and the same height, on every entry.
5. **Stars**: under "All projects" is one row of five grey stars. Click the third: the first three light up, a
   count shows at the right, the list shows the projects with 3 stars and up. Click the fifth: 5 stars only.
   Click the lit level again, or beside the stars: all projects again.
6. The other filters, the colours (click, right-click picker under the circles), Newest only, the sorts and
   the folders' tick boxes and menus work as before.
7. If the filters are taller than the column (add folders): the column scrolls with the mouse wheel.

Afterwards in the log: `filters added to the Dashboard's left column`, `filters in the left column: … px of
room, … px tall`.

## 14. dev.21: arrows in the gap, smaller artwork, orange arrow, Hide artwork

1. Project Browser: the artwork's left edge is on the search box's left edge. The fold arrows hang left of
   it, in the gap beside the filters. The lit row is as wide as the search box.
2. Click Recent Projects, then Project Browser: the search box's left edge doesn't move. Bitwig's own lists
   look exactly as before. The left column's entries and filters don't jump sideways.
3. The artwork is a little smaller (24 px).
4. The stars row is under the colour circles.
5. Click a project: its arrow is orange. Click another: the first one's arrow is grey again (unless folded
   out). Click an arrow: it folds out and is orange.
6. Right-click a project or version: **Hide artwork**. The artwork goes, the names move to the search box's
   edge. **Show artwork** brings it back. The choice is kept after a restart.

In the log: `the left column's box: 32 px at its right, 185.0 wide`.

## 15. dev.22: rows as Bitwig's own (artwork in the file icon's place)

1. Open Recent Projects, note where a row's file icon and name start. Open Project Browser: the artwork
   (or the folder icon) is where the file icon was, the same size (23 px), and the names start on the same
   line as Bitwig's names. Flip between the two a few times to compare.
2. The rows are as tall as Bitwig's (36 px): the first rows of both lists sit at the same height.
3. The fold arrows are still in the gap on the left; the lit row still starts on the search box's edge.
4. Fold a project out: its versions' names are under the project's name.
5. Right-click: Hide artwork. The names start a little in from the search box's edge. Show artwork: back.

In the log: `measured: project row … x 36: … Fixed@29[23x23] … Shrink@55`.

## 16. dev.23: no fade, the list and the filters end level

1. With a small window (the filters scroll): no dark band at the bottom of the filters or of the list, and
   none at the top after scrolling down.
2. The last visible bit of the filters and of the list end at the same height. The Scan button sits midway
   between the list and Project Preview's panel.
3. The list still scrolls (wheel, bar, arrow keys); the filters still scroll.

## 17. dev.24: the names stay put with the artwork hidden

1. Right-click a row: Hide artwork. The artwork goes; the project names and the versions' names don't move
   (still in line with Bitwig's names in Recent Projects). Show artwork: the artwork is back, nothing moves.


## 18. dev.26: the seven faults from the deep retest

1. Right arrow: scroll well down, click a folded project, press Right. Its versions fold out, the first one
   is lit, and the list stays where it was (up to dev.25 it jumped to the top). Do the same on the last
   project that shows at the bottom edge: the list moves just enough to show the lit version.
2. Up, Down, Left still move as before; Left folds the project and lights it.
3. Folders: untick a folder that lies inside a ticked one. After the scan its projects are gone from the
   list and the count at "All projects" drops. Tick it again: they are back.
4. A folder that is a link (an alias-style shortcut made with `ln -s`) added with "+ Add folder…": its
   projects are listed. (Skip if there is none to hand.)
5. Colours: give a few projects a colour, one after another, quickly. Each circle stays. Wait a minute:
   they are all still there. Filter by that colour: all of them show.
6. Open the Dashboard's Project Browser after starting Bitwig: the log has one "scanned:" line at the
   first showing, not two.
7. Artwork still shows for every project that had one (square, tall and wide pictures alike), and a
   changed artwork still shows in the list.

## 19. In Bitwig: 0.1.0-dev.27 (the tick box's new name; Scan in the right-click menus)

**Show newest versions only**

1. In the left column, under the stars, the tick box now reads **Show newest** / **versions only**, on two
   lines (the column is too narrow for one). Nothing is cut off, and it doesn't touch "Sort by" under it.
2. Click anywhere on it: ticked, one row a project, no fold arrows. Click again: as before.

**Rescan project folders**

3. Under the list there is no Scan button any more. The line with the counts is still there, and the list
   ends at the same height as the filters on the left, as before.
4. Right-click that line: a menu with one item, **Rescan project folders**. Click it: the line says
   "Scanning… N versions found", then the counts and a new "scanned at" time.
5. Right-click a project, then a version: the same item is last in the menu, under Hide stars / Hide colours /
   Hide artwork. It scans.
6. Right-click a folder on the left: the item is there too, above "Remove from the list". It scans.
7. Leave the page open a minute: it still scans by itself (a new project appears without asking).

## 20. In Bitwig: 0.1.0-dev.28 (the info icon beside "Show")

1. Open Project Browser. Under the list there is no text line any more (an empty strip: the list still ends
   level with the filters on the left).
2. In the left column, beside the "Show" heading, there is a small round icon with a slanted "i".
3. Click the icon. A small menu opens under it: "274 projects", "3899 versions", "Scanned at 19:48" (your
   numbers), then a line, then **Rescan project folders**.
4. Pick a filter that lets few projects through, then click the icon: the first line reads "12 of 274
   projects".
5. Click **Rescan project folders** in that menu. "Scanning…" shows beside the icon while the scan runs, then
   goes. Clicking the icon during the scan shows "Scanning… N versions found".
6. Right-click the "Show" row: **Rescan project folders** is there too. It is still in the menus of the
   rows and the folders.
7. Say how the icon looks (size, place, colour), and whether you would rather the numbers show on hover.

## 21. In Bitwig: 0.1.0-dev.29 (the dates: hidden, or as days ago; the search bar's width)

**The dates**

1. Right-click a project. Under LIST, after Hide artwork, there are two new items: **Hide date** and
   **Show days since opened** (it reads "since saved" when the list is sorted by anything but Last opened).
2. Click **Show days since opened**: every row's date becomes "Today", "1 day ago", "12 days ago". The
   versions under a folded-out project too. The colour circles stay in their column.
3. Right-click again: the item now reads **Show dates**. Click it: the dates are back ("Today, 23:26").
4. Click **Hide date**: no dates in any row; the stars move to the right, the colour circles stay beside
   them. The menu now has **Show date** only. Click it: the dates are back, in the form last picked.
5. Sort by Last saved, then pick the days: they count from the last save.
6. Quit Bitwig and start it again: the list shows the dates as they were left (hidden, days or dates).

**The search bar**

7. The search bar is as wide as the one on Recent Projects (compare the two pages: both end at the same
   place), and starts where it did. The list under it is as wide as before.
8. Type in it: the list follows as before. The cross at its right end empties it. Tab goes from it to the
   list and back.


## 22. In Bitwig: 0.1.0-dev.30 (copy and paste notes, tasks and artwork; the box around the filters)

Best with Project Preview 0.2.0-dev.22 or later installed too (it reads a note again when it was changed
from here).

**Copy and paste**

1. Right-click a project that has notes, tasks and artwork. Under Show in Finder there is **Copy Notes,
   Tasks and Artwork**. Click it. (A project's row copies its newest version; fold it out and right-click a
   version to copy that one.)
2. Right-click another project (or version) that has none. The menu now also has **Paste Notes, Tasks and
   Artwork from “name”**. Click it.
3. The row is selected, and Project Preview shows the pasted notes and tasks within a second. The row's
   artwork and its open-tasks count follow.
4. Paste a second time into the same one: the notes are there twice, a blank line between; the tasks twice;
   nothing was replaced. Its own artwork stays.
5. Right-click the project copied from: it has Copy, but no Paste (not into itself).
6. Before anything was copied (a fresh start of Bitwig): no Paste item anywhere.

**Between the two mods**

7. In Project Preview, right-click the notes: Copy Notes, Tasks and Artwork. Then here, right-click another
   project: Paste … from that project's name. Click: pasted.
8. Here, Copy on a project. Then click another project, and in Project Preview right-click the notes: Paste
   … from the first one's name. Click: the notes and tasks show at once.

**The box**

9. Show, Sort by and Folders are in one outlined box with round corners: a thin grey outline, a thin line
   between Show's part and Sort by, another between Sort by and Folders. As the boxes in Bitwig's inspector.
10. The box is as wide as Bitwig's buttons above it. The rows inside sit a little in from the outline; the
    lit row (the chosen filter, the chosen sort) doesn't touch it.
11. The box ends just under "Add folder…", not at the bottom of the window.
12. Add or remove a folder, pick a filter, a colour, a star filter, another sort: the box is drawn again
    around what is there, the lines in their places.
13. A small window: the box scrolls with the filters.
14. Another theme (if one is loaded): the outline follows it.

## 23. In Bitwig: 0.1.0-dev.31 (the filters and the list reach down to near the preview)

1. Open the Dashboard on Project Browser. The box with Show, Sort by and Folders, and the list beside it,
   both reach down to about 8 px over the end of their area (40 px before).
2. Make the window shorter, bit by bit: the filters' box is cut off (and scrolls) only when its end is
   about 8 px from the bottom, not 40 px earlier. The list's last row the same.
3. The filters and the list still end at the same height.
4. Click Recent Projects, My Projects, a template entry: Bitwig's own pages look as they always did (their
   buttons at the left, the same room under them). Back to Project Browser: as in step 1.
5. Nothing under the list is clickable or shows text (the old strip was empty since dev.28).

## 24. In Bitwig: 0.1.0-dev.32 (Show, Sort by and Folders fold up)

1. Left of "Show", "Sort by" and "Folders" there is a small arrow, in the headings' grey, pointing down.
   The headings' words sit a little further right than before, the arrow where the rows' words start.
2. Click "Sort by" (the arrow or the words): its five rows go, the arrow points right, the box gets shorter
   and its lines stay in place. Click again: they are back.
3. The same for "Folders" (the folders and "+ Add folder…" go) and for "Show" (the filters, the colours,
   the stars and the tick box go).
4. Click the info icon beside "Show": its panel opens as before, and nothing folds.
5. Fold "Show" while a filter is chosen (say Unrated): the list stays filtered. Unfold: the filter is still lit.
6. With all three folded the box is three rows tall. The list beside it is as before.
7. Close Bitwig with one part folded, open it again: that part is still folded.
8. Right-click "Show": Rescan project folders, as before.

## 25. In Bitwig: 0.1.0-dev.33 (Hide version count)

1. Right-click a project or a version in the list: under Hide artwork there is "Hide version count".
2. Click it: the "12 vers" column is gone from every project's row; the names have its room; the stars and
   dates stay where they were, in line with the versions' rows.
3. Right-click again: "Show version count". Click: the column is back.
4. Hidden, close Bitwig and open it again: still hidden.
5. With stars, colours, artwork, dates and the count all hidden, a row is its fold arrow and its name.

## 26. AIR BETWEEN ARTWORK AND NAME (0.1.0-dev.34)

1. Each row's artwork sits 4 px further left; there is a clear gap (7 px) before the name.
2. The names, the fold arrows and the versions' names are where they were (compare with Recent Projects).
3. With "Hide artwork" on, the names don't move.

## 27. VERSIONS INDENTED (0.1.0-dev.35)

1. Unfold a project: its versions' names start 14 px further right than the project's name.
2. The stars, colours and dates at the right are where they were; long names are cut a little sooner.

## 28. THE REVIEW'S FIXES (0.1.0-dev.36)

1. Choose a colour filter (say red). Give a red project another colour: it leaves the list at once. With
   "Unrated" on, give a project stars in Project Preview: it leaves the list. With Sort by Stars, change a
   project's stars: it moves to its place. With no such filter or sort, only the row changes, nothing jumps.
2. Click a project in the Browser, then click "Recent Projects" in the Dashboard's left column: the info
   area and Project Preview show the project that is lit in that list, not the Browser's.
3. Come back to the Project Browser: the project that was chosen is shown under the list again.
4. A project with a "- [!]" pinned task in Project Preview counts as having open tasks. A folder with two
   versions and takes in its master-recordings: both versions show "Has recordings"; the project's count is
   the folder's, not twice it. A project whose recordings are only in an extra folder set in Project
   Preview's gear also shows under "Has recordings".
5. Leave the page open and don't touch it: the chosen project's preview isn't started again every half
   minute (a take that plays goes on playing).
6. Type a space after the search words: the list doesn't blink or jump to its top.
7. Close the Dashboard, save a new project in a listed folder, wait a minute, open the Dashboard on the
   Project Browser: the new project is there, its list's top chosen.
8. Leave the page alone for more than 2 minutes, then change a project's stars in Project Preview's files
   from outside (or save a new project): it shows within a few seconds to 5 minutes; click a row and the page
   is quick again (a change shows within about half a second).
9. Tick a folder off under Folders while a scan runs (right after Rescan): the tick changes at once and its
   projects go when the scan ends. Click a colour during a scan, quit Bitwig at once, open it: the colour
   is kept.
10. Unplug a disk that holds a listed folder (or rename the folder away): its projects stay in the list for
    the next scans (about a minute and a half), then go; the log says so once. Plug it back: nothing lost.
11. With the library empty (all folders off): the text names the info icon beside "Show" and "Rescan
    project folders".
12. Scroll far down a long list with artwork and back up: the artworks are there at once, none blinks.
13. Click a row at the moment the list is made again (during Rescan): nothing wrong opens, no error in
    the log.
14. A listed folder that is a link to another listed folder's inside: its count and its filter show the
    projects in it; turned off, its projects go.
15. Copy Notes in the Project Browser, paste in Project Preview (dev.42 or later): the copy just made is
    the one pasted.
16. The log (mods' log, "project-browser") has no line starting "FAILED" or with a stack after a session.

## 29. PROJECT PREVIEW'S RECORDINGS FOLDER, THE NEW NAME (0.2.1-dev.1)

1. Patchbay lists it as **Dashboard: Project Browser**.
2. With Project Preview 0.2.1-dev.1's override on (a folder each), record a take on a project with no
   takes of its own, then let the Browser scan (show its page): the project shows under "with recordings".
3. Same with "A folder for each project" off: only the project whose folder name is in the take's name
   counts it.
4. Override off: the count is as before.
5. Bitwig's log: no line starting "project-browser" with an exception.

## 30. BITWIG'S MY PROJECTS FOLDER (0.2.1-dev.2)

1. Folders, at the left: the first row is the folder set in Bitwig's Settings → Locations → My Projects
   (on this Mac: Documents/Bitwig Studio/Projects, the default), ticked; Projects2 still under it.
2. Bitwig's Settings → Locations → My Projects: pick another folder with projects in it. Back on the
   Browser's page (rescan from the info icon): that folder is now first and its projects are listed; the
   old one is gone from the list. Set it back.
3. Untick My Projects: its projects leave the list. Tick it: they come back. Right-click it → Remove from
   the list: it stays, unticked. Tick it again.
4. + Add folder…: the dialog opens beside My Projects.
5. On Windows with My Projects on another drive (F:\Bitwig\Projects): the list fills from it.
6. Bitwig's log: no line starting "project-browser" with an exception.

## 31. THE OLD DOCUMENTS FOLDER TAKEN OFF ONCE (0.2.1-dev.3)

Setup: My Projects set in Bitwig to another folder (say `Documents/My Songs`), and a folders.txt from
0.2.1-dev.1 or earlier that still has `Documents/Bitwig Studio/Projects` as its first folder.

1. Start Bitwig, open the Browser: Folders shows "My Songs" first, then any folders you added. No
   "Projects" row; the old folder's projects are gone from the list.
2. + Add folder… → Documents/Bitwig Studio/Projects: added, its projects come back. Restart Bitwig: it is
   still there (taken off only once).
3. Set My Projects back to the default in Bitwig's settings, restart: one "Projects" row, first, ticked.
4. Bitwig's log: a line "folders.txt from an older build: its first folder, … left out", once; no line
   starting "project-browser" with an exception.

## 32. STARS IN THE RIGHT-CLICK MENU (0.2.1-dev.4)

1. Right-click a project's row: under "Copy…" (and "Use this artwork…"), a "Stars" heading with five stars
   in one row, the newest version's own lit; then "Colour" as before. The menu is no wider than before.
2. Click the third star: the menu closes; the row shows three stars (or its best version's, if higher).
3. Right-click it again: three lit, and "No stars" under them. Click "No stars": the newest version's stars
   go.
4. Unfold a project, right-click an older version: its own stars; set 4: that version's row shows 4, the
   project's row shows its best.
5. With a star filter or Sort by Stars on: the list follows at once.
6. Click the project so Project Preview shows it: Preview's stars are the ones just set.
7. Bitwig's log: "stars of … set to … from the menu"; no line starting "project-browser" with an exception.


## START BITWIG WITH THIS VIEW (0.3.0-dev.1)

1. Project Browser's left column, under "Show newest versions only": a tick box "Start Bitwig / with this view",
   off at first.
2. Tick it. Quit Bitwig, start it again from Patchbay: the Dashboard opens on Project Browser (its entry chosen,
   the filters in the left column), not Recent Projects.
3. Untick it, restart: the Dashboard opens as Bitwig chooses (Recent Projects, or Quick Start).
4. Ticked, and Bitwig opens a project at start instead of the Dashboard: open the Dashboard: Project Browser is
   chosen.
5. Bitwig's log: "Bitwig started with the browser's view (Start Bitwig with this view)" when ticked; no
   "project-browser" exception lines.

## BITWIG'S OWN TICK BOXES (0.3.0-dev.2)

Asked: "same change in the filters boxes" (Bitwig's round tick boxes, as in Bitwig's Settings).

1. Left column: "Show newest versions only", "Start Bitwig with this view" and each folder under "Folders" have
   Bitwig's own round tick box: grey when off, the accent (orange) with a tick when on.
2. Click the box itself: it turns on or off and the list changes as before. Click the words beside it: the
   same (folders: the name still shows only that folder's projects; a folder turned off is turned on again).
3. A folder's box: the folder is scanned or not, as before; the count beside it comes back when on.
4. In every page of the browser (each view from the gear), the left column looks and works the same.
5. Bitwig's log: no "a tick box's click" line, no "project-browser" exception lines.

## TICK BOX WORDS AT BITWIG'S GAP (0.3.0-dev.3)

1. Left column: the words after each tick box ("Show newest versions only", "Start Bitwig with this view",
   folder names) start about 6 px after the circle, as in Bitwig's Settings (dev.2: about 12).
2. A folder's name: a click on it still shows only that folder's projects; a click on the circle, or the
   small gap after it, turns the folder on or off.

## REAL ROUNDED CORNERS (0.3.0-dev.4)

1. The left column's frame round the filters, sorts and folders has smoothly rounded corners.
2. The picked folder's highlight and the thumbnails without artwork are smoothly rounded too.
