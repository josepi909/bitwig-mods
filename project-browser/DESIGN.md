# Project: Project Browser — design

A companion to Project Preview. It adds a **Project Browser** entry to the Dashboard's left column,
under My Templates, opening a Finder for projects: each project folds out to its versions, every row shows the project's data, smart lists
pick out your best or unfinished ones, and a search looks inside the projects. It keeps a library of
every project on the computer, filled by a scanner.

Agreed 2026-12-05 from mockups A (one list, versions fold out) and C (smart lists down the left).
"I like the version bit": the fold-out versions are the heart of it. Then "lets add this view here":
an entry of its own under My Templates, not a replacement for My Projects.

## On screen

```
Bitwig's left column   | smart lists      | [search names, plug-ins, samples, tracks…          ]
 Quick Start           |  All projects  71 |   Project / version     Saved   BPM  Key    Length Takes Rating  
 Recent Projects       |  ★★★★★          4 | v rose techno · 15      3 Dec   126  F min  6:12   3     ★★★★☆  [Open]
 My Projects           |  ★★★ and up    23 |     helper 0.15 (newest) 3 Dec   126  F min  6:12   3     ★★★★☆  [Open]
 My Templates          |  Open tasks     9 |     helper 0.14          2 Dec   126  F min  6:12   2     ★★★☆☆  [Open]
 Project Browser  <-   |  Has recordings 31|     13 older versions…
 [New Project] …       |  Unrated       40 | > WITHOUT YOU · 31       5 Dec   127  E min  7:18   6     ★★★★★  [Open]
                       |  Folders ▾        |
                       | 412 versions · scanned 2 min ago   (right-click: Rescan project folders; a Scan button up to dev.26)
--------------------------------------------------------------------------------------------------
Project Preview (unchanged): artwork, notes, tasks, master recordings, the arrangement band
```

- Bitwig's own entries (Quick Start, Recent Projects, My Projects, My Templates) stay as they are.
  The new entry looks and behaves like them (orange bar when chosen) and shows the browser on the
  right.
- A **project** is a folder holding `.bwproject` files; each file is a **version**. Its row shows the
  newest version's data and how many versions there are. The chevron folds the versions out, newest
  first, each with its own data. Bitwig's `auto-backups` folders are skipped, and (dev.9) the `samples`, `plugin-states`, `recordings` and `bounce` folders of a folder that holds a project.
- Click a project or a version: Bitwig's own selection runs (below), so Bitwig fills the info area
  and Project Preview shows it. **Open** (or a double-click) opens that version.
- Smart lists: All projects, ★★★★★, ★★★ and up, Open tasks, Has recordings, Unrated, then the scanned
  folders. Each with its count. A project matches by its newest version.
- Ratings, notes, tasks and takes stay Project Preview's files beside each project. The browser only
  reads them (copies them into the library to sort and filter).

## How it ties into Bitwig (read in 6.1.4-named bytecode, 2026-12-05)

- The Dashboard page is `aBg`, built once per window in `aBg.MRY(aBl)`. The body row is
  `dWb.cfM(I, [left column (dnF), ucQ])`; `ucQ` (`dWe`) is the switchable right side holding the list
  column (search field + scroll view `TMF` (`ecz`) around the list `TtY` (`emX`)) and the Quick Start
  view (`iAj()`), added with `dWe.HL(Ldve;)V` (occurrences 1 and 2).
- A row click lands in `aBg.cfM(VGL)` (private): `VGL.MRY()` is an `emR`, whose `MRY()` is a `yC`;
  Bitwig then calls `CHR.Grk().cfM(yC.tp2(), new aBh(this))`, which loads the project's details and
  fills the info area through `aBg.cfM(z2y, iyP)`. Project Preview hooks both methods.
- `yC` is a 3-method interface: `LaE()` name, `tp2()` path (`z2y`, `new z2y(File)`), `Ucl()` a
  string (to check). `emR(Object)` and `VGL(rMe, Object, Object)` have public constructors.
  So the browser makes its own `yC` for a version and calls `aBg.cfM(VGL)` through
  `MethodHandles.privateLookupIn`: Bitwig and Project Preview behave exactly as for their own row.
  Project Preview needs no change. (BML: mods can't call each other except frameworks.)
- Opening: `aBg.MRY(yC)` (private) = `CHR.Grk().MRY(path, true)` then `aBl.MRY(false)` (closes the
  Dashboard). The browser calls it the same way.
- Project Preview replaces `dWb.MRY(I[Ldve;)LdWb;` occurrence 3 in `aBg.MRY(aBl)`. The browser must
  replace a different call (one REPLACE_CALL per call across all mods).
- The left column's entries: `aBg.cfM(bhI, int)` (a list: Recent, My Projects, My Templates) and
  `aBg.cfM(String, int)` (Quick Start) each return `aBk.cfM(page, label, new JYv(fJR, index), onClick)`:
  `fJR` (`fIx`) holds the chosen entry's number, `JYv` lights the orange bar while it equals `index`.
  They go into the left column with the spacer and buttons in `dWb.MRY(I[Ldve;)LdWb;` occurrence 2 of
  `aBg.MRY(aBl)` (offset 443): the browser replaces that call to add its entry after My Templates,
  made by the same `aBk.cfM` with a number of its own.
- Choosing an entry: `aBg.cfM(int)` (sections past 2) sets `fJR`, switches `ucQ` to child `index - 2`
  and hides the info area `lYc`; `aBg.cfM(pPb, int)` shows a list. The browser adds its page to
  `ucQ` (after `dWe.HL` occurrence 2), and on its entry sets `fJR`, switches `ucQ` to its page and keeps
  `lYc` (Project Preview) showing. To check in dev.1: how Project Preview's panel follows (its hooks
  on `cfM(int)` / `cfM(pPb, int)` show or hide it), and that its "select the first row" retries for
  Bitwig's lists don't fire while the browser is showing.

## The library (one per computer)

In the mod's data folder (a `preserve` directory resource `library`, shipped from `package/library/`):
`~/Library/Application Support/BML/mods/project-browser/library/`, `%LOCALAPPDATA%\BML\mods\project-browser\library\`.

- `projects.json` (since dev.2; dev.1 wrote `versions.tsv`): the library, written whole by each scan, only
  by Project Browser; other mods (Project Preview) may read it. Per project: folder, name,
  folderArtwork; per version: file, name, size, saved, opened, stars, openTasks, takes, artwork. Later:
  tempo, key, length, plug-ins, samples, tracks from a copy of Project Preview's reader. Written to a
  temporary file then moved, so a crash never leaves half a file.
- `folders.txt`: the folders to scan, one a line (made with Bitwig's projects folder the first time).
- `opened.tsv`: one line each time Bitwig opens a project (path, time), only ever added to.
- What you set stays in Project Preview's files beside each project (`.rating.txt`, `.artwork.*`,
  `.tasks.txt`, `master-recordings/`): they move, zip and sync with the project. The JSON is the index.
  Centralising them (asked 2026-12-05) would lose them when projects move: decision open.

## The scanner

- A background thread, never Bitwig's UI thread. Walks the folders (skips hidden folders,
  `auto-backups`, links that loop), notes every `.bwproject`, re-reads new or changed ones with a copy
  of Project Preview's reader (copied into this mod's package: mods can't share classes), a time limit
  per file, encrypted projects skipped.
- Runs when the Dashboard opens (at most once a minute) and on **Scan**. The footer counts while it
  runs ("Reading 212 of 412") and the list fills in as it goes.

## Builds

1. dev.1: the entry and its page: scan, projects with fold-out versions, click shows it, Open opens.
2. dev.2 (several features in one build): stars, artwork squares, sort (left column), filters (left
   column), live search, "Use this artwork for every version", "newest" in orange, Bitwig's own scroll
   bar, `projects.json`, last opened. See DEVLOG.md.
3. Next: the data columns (tempo, key, length) and search inside projects (plug-ins, samples, tracks),
   with a copy of Project Preview's reader; Folders… (choose what to scan).

## Open points

- Where Bitwig keeps its projects folder setting (Settings → Locations). The 6.1.10 prefs hold named
  locations as objects with a name string ("Projects", "patreon files") and a path in field 3410
  (`0x0d52`), e.g. `~/Documents/Bitwig Studio/Projects`. Find the Bitwig code that returns them
  rather than reading the prefs file.
- The project's name: its folder's name for now ("rose techno 0.1").
- Smart lists: done in dev.2 as a narrow column inside the page (Show, Sort by).
- The entry's name: "Project Browser" for now.
- Whether Recent Projects should get the fold-out versions too (not for now).
