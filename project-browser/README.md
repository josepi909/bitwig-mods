# Dashboard: Project Browser

A mod for Bitwig Studio (through Patchbay). A Finder for your projects, as its own entry on Bitwig's
Dashboard, under My Templates: every project on your disks in one list, each folding out to its versions,
with artwork, stars and colours, filters, sorting and a search by name.

**Beta.** Install it from Patchbay Launcher's **Sources** (`josepi909/bitwig-mods`), or download its ZIP
from [Releases](https://github.com/josepi909/bitwig-mods/releases) and add it in Patchbay with
**Mods → Add Mod…**. It needs Project Preview 0.2.0 or later (0.2.1 for all that's new), from the same
place. Tested on macOS only so far. Reports from Windows and Linux are very welcome.

**Its companion:** [Project Preview](https://github.com/josepi909/bitwig-mods/tree/main/project-preview#readme)
shows what's in a project at the bottom of the Dashboard: tempo, key, arrangement, notes, tasks and master
recordings. Click a project or a version in the Browser and the preview shows it. The stars, tasks,
recordings and artwork you see in the Browser are the ones you set in Project Preview. See
[Working with Project Preview](#working-with-project-preview).

![Project Browser's page on the Dashboard: the filters, sorting and folders at the left, the list of projects with artwork, stars and colours, and Project Preview at the bottom showing the selected project](images/browser.png)

## What's new in 0.3.0

*0.3.1 has no changes here: its version stays in step with Project Preview's.*

- **Bitwig's own look.** Bitwig's round tick boxes in the left column, and smooth rounded corners on its
  frame, the picked folder and the artwork placeholders.
- **With Project Preview 0.3.0:** the preview under the list has black cards and a recordings list like
  Bitwig's own browser. See
  [Project Preview](https://github.com/josepi909/bitwig-mods/tree/main/project-preview#readme).

## New in 0.2.2

- **Start Bitwig with this view.** A tick box in the left column: when it's ticked, Bitwig opens its
  Dashboard on the Browser. See [The list your way](#the-list-your-way).
- **Colours in the Project Panel.** With Project Preview 0.2.2, the open project's colour shows in
  Bitwig's Project Panel, and you can change it there. See
  [Working with Project Preview](#working-with-project-preview).

## New in 0.2.1

- **Your My Projects folder, from Bitwig.** The Browser reads it from Bitwig's Settings, under Locations,
  so projects kept on another drive show without adding the folder by hand. See [Folders](#folders).
- **Stars in the right-click menu:** a row of five stars, and **No stars**. See
  [Right-click menus](#right-click-menus).
- **Takes in Project Preview's one recordings folder** count as the project's recordings, for the "with
  recordings" filter too. See [Working with Project Preview](#working-with-project-preview).
- **A new name:** Dashboard: Project Browser. Patchbay lists it under Other.

## Contents

- [The list](#the-list)
- [Filters, sorting and search](#filters-sorting-and-search)
- [Folders](#folders)
- [Right-click menus](#right-click-menus)
- [The list your way](#the-list-your-way)
- [Working with Project Preview](#working-with-project-preview)
- [What it keeps, and where](#what-it-keeps-and-where)
- [Needs](#needs)
- [Known limits](#known-limits)
- [Problems](#problems)

## The list

Click **Project Browser** in the Dashboard's left column, under My Templates. Bitwig's own entries (Quick
Start, Recent Projects, My Projects, My Templates) stay as they are.

- **One row a project.** A project is a folder of `.bwproject` files. Its row shows its artwork, its name,
  how many versions it has, its stars, its colour and a date.
- **Versions.** Click a project's arrow to fold out the versions saved in its folder, indented under it.
  ![A project folded out: its six versions under it, the newest marked, each with its stars and date](images/versions.png)

- **Click** a row to select it. With Project Preview installed, the preview at the bottom of the page
  shows it. On a project's row, that's its newest version.
- **Double-click** a row to open it in Bitwig.
- **Stars**: click a star in a row to rate that version, as in Project Preview.

## Filters, sorting and search

In the Dashboard's left column, under the entries, in one box with three parts. Each part folds up with
its arrow.

![The left column: Show with its filters and counts, the colour circles and stars, Show newest versions only and Start Bitwig with this view (ticked), Sort by, and Folders](images/filters.png)

- **Show**: all projects, by stars, unrated, opened this week or this month, with open tasks, with
  recordings, and by colour. Each filter shows how many projects it holds.
  - **Show newest versions only** lists one row a project, with no versions to fold out.
  - The **info icon** beside "Show" says how many projects and versions were found, and when the folders
    were last scanned.

    ![The info icon's pop-up: projects, versions, the time of the last scan, and Rescan project folders](images/info.png)

- **Sort by**: last opened, last saved, name, stars or number of versions.
- **Folders**: see [Folders](#folders).
- **Search**, in the box at the top of the page: type part of a name.

  ![A search for SP: the versions with SP in their names](images/search.png)

## Folders

The Browser lists the projects in the folders you tick.

- The first folder is always Bitwig's own **My Projects** folder, as set in Bitwig's Settings, under
  Locations (0.2.1). Change it there and the Browser follows. Untick it to leave it out; **Remove from the
  list** unticks it too, since it is always listed. Earlier versions added Bitwig's default
  `Documents/Bitwig Studio/Projects` to the list by themselves; when that isn't your My Projects, it is
  taken off the list once (add it back with **+ Add folder…** if you want it).
- **+ Add folder…** adds a folder to look in. Untick one to leave it out; right-click it for **Remove from
  the list** or to show it on your disk.
- The folders are looked through again by themselves while you use the page, and less often when you
  don't. To look now, right-click a row, a folder or the "Show" heading and pick **Rescan project
  folders**.
- Bitwig's backup folders (`auto-backups…`) and templates are left out.
- A drive that's unplugged for a moment keeps its projects in the list.

## Right-click menus

**On a project or a version:**

- **Open**, and **Show in Finder** (Explorer on Windows).
- **Copy Notes, Tasks and Artwork**, and **Paste Notes, Tasks and Artwork from "…"**. The notes and tasks
  go after any the project has already; nothing is replaced. The artwork is copied only if the project has
  none of its own.
- **Use this artwork for every version** of the project.
- **Stars** (0.2.1): a row of five stars; click the third for three. **No stars** takes them off. On a
  project's row it sets the newest version's stars, on a version's row that version's. They are the same
  stars Project Preview sets, kept in the `.rating.txt` file beside the version.
- **Colour**: give the project one of seven colours, or none.
- **Hide or show** the stars, the colours, the artwork, the date and the version count.
- **Show days since opened** in place of the date ("3 days ago").
- **Rescan project folders**.

![A row's right-click menu: Open, Show in Finder, Copy Notes, Tasks and Artwork, Use this artwork for every version, the stars, the colours, and the list's show and hide items](images/row-menu.png)

**On a colour circle in the filters:** pick that colour in Bitwig's own colour picker.

![Bitwig's colour picker open under the colour circles](images/colour-picker.png)

## The list your way

Each row can show as much or as little as you like. The **List** part of a row's right-click menu hides
or shows the stars, the colours, the artwork, the version count and the date, and switches the date
between a day and time and "days ago". The three parts of the left column fold up with their arrows. What
you pick is remembered.

**Start Bitwig with this view.** Tick it in the left column, and each time Bitwig starts, its Dashboard
opens on the Browser instead of Recent Projects. If you've already clicked somewhere else by then, the
Browser leaves your choice alone. Untick it for Bitwig's own start page.

**Everything showing**: artwork, version count, stars, colours, and the date as days ago.

![The list with everything showing: artwork, version counts, stars, colour circles and days ago](images/view-everything.png)

**Names and dates only**: a plain list, like Bitwig's own.

![The list with only names and dates](images/view-names-dates.png)

**Artwork and stars, filters folded up**: more room for the list.

![The list with artwork and stars, and Show, Sort by and Folders folded up](images/view-folded-stars.png)

**Colours and dates**: no artwork, no stars.

![The list with colour circles and dates, no artwork or stars](images/view-colours-dates.png)

### With the preview made smaller

The preview at the bottom is [Project Preview](https://github.com/josepi909/bitwig-mods/tree/main/project-preview#how-much-of-it-shows).
Its gear sets how tall it is, so you choose how much room the list gets.

**Boxes as a short strip**: notes, tasks and recordings on Compact.

![The Browser's list with the preview's boxes as a short strip above the full arrangement](images/page-preview-compact.png)

**Arrangement as a thin band**: boxes hidden, arrangement on Compact.

![The Browser's list with the preview showing the project's line and a thin arrangement band](images/page-arrangement-compact.png)

**Title only**: the most room for the list.

![The Browser's list with the preview on Title only: just the project's line](images/page-title-only.png)

## Working with Project Preview

[Project Preview](https://github.com/josepi909/bitwig-mods/tree/main/project-preview#readme) is a second
mod from the same repository. The two are made to be used together.

- **The Browser finds, the Preview shows.** Select a row here and the preview at the bottom of the
  Dashboard shows that project: its arrangement, notes, tasks and master recordings. Go back to one of
  Bitwig's own lists and the preview follows that list again.
- **Set there, seen here.** Stars, artwork, tasks and recordings are set in Project Preview. The Browser
  reads them for its rows, its filters ("with open tasks", "with recordings", by stars) and its sorting.
  A star changed in the preview shows in the Browser's row at once, and one set in the Browser's
  right-click menu shows in the preview within a second (with Project Preview 0.2.1). With Project
  Preview's **Override
  default project recorder location** on (0.2.1), the takes in that folder count as the project's
  recordings too.
- **Copy here, paste there.** **Copy Notes, Tasks and Artwork** in one mod can be pasted in the other.
- **Colours in the Project Panel.** Project Preview 0.2.2 shows the open project's notes, tasks, stars
  and artwork in Bitwig's Project Panel, with the colour you gave it here. A colour picked there is the
  Browser's colour, and shows in the list at its next scan.
- **Installed together.** The Browser needs Project Preview 0.2.0 or later: tick the Browser in Patchbay
  and it ticks Project Preview for you. Project Preview works without the Browser.

## What it keeps, and where

The mod only reads your projects. It never changes a `.bwproject` file.

- **Its own library** (the list of projects found, when each was opened from the Browser, the colours you
  gave, the folders you ticked, whether Bitwig starts with the Browser) is kept in the mod's data folder, not beside your projects:
  `~/Library/Application Support/BML/mods/project-browser/library/` on macOS,
  `%LOCALAPPDATA%\BML\mods\project-browser\library\` on Windows. It's one library a computer. Delete it
  and the Browser scans again from nothing; your colours and folder list go with it.
- **Beside your projects** it writes only what you ask for: a star (`<project>.rating.txt`), a paste
  (`<project>.notes.txt`, `<project>.tasks.txt`, `<project>.artwork.png` or `.jpg`), or artwork used for
  every version. These are Project Preview's files, in its form.

## Needs

- Bitwig Studio 6.1.7 or 6.1.10 with Patchbay (BML 0.36).
- [Project Preview](https://github.com/josepi909/bitwig-mods/tree/main/project-preview#readme) 0.2.0 or
  later. Patchbay won't load the Browser without it.

## Known limits

- Not tested on Windows or Linux yet.
- Colours belong to the Browser's library on this computer; they don't travel with a project.
- "Last opened" is noted each time Bitwig opens a project while the mod is on, so it starts from the day
  you installed it.
- Search looks at names only, not inside projects.

## Problems

Please [open an issue](https://github.com/josepi909/bitwig-mods/issues) with what happened, your
operating system and Bitwig version, and the lines with `[project-browser]` from Bitwig's log (on macOS
`~/Library/Logs/Bitwig/BitwigStudio.log`).
