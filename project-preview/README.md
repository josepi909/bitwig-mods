# Dashboard: Project Preview

A mod for Bitwig Studio (through Patchbay). Click a project on the Dashboard and the bottom of the page
shows what's in it, without opening it: its tempo and key, your rating, its arrangement and clip launcher at
a glance, its artwork, your notes and tasks for it, and its master recordings, which you can play, rename,
delete and record.

**Beta.** Install it from Patchbay Launcher's **Sources** (`josepi909/bitwig-mods`), or download its ZIP
from [Releases](https://github.com/josepi909/bitwig-mods/releases) and add it in Patchbay with
**Mods → Add Mod…**. 0.3.1 is tested on macOS. It still needs testing on Windows and Linux (earlier
versions ran on Windows): reports are very welcome.

**Its companion:** [Project Browser](https://github.com/josepi909/bitwig-mods/tree/main/project-browser#readme)
adds a Finder for all your projects to the Dashboard, with their versions, stars and colours. Click a
project there and this preview shows it. Project Preview works without it; the Browser needs Project
Preview. See
[Working with Project Browser](#working-with-project-browser).

![Bitwig's Dashboard with the preview at the bottom: the project's artwork, name, tempo, key and rating; its notes and tasks; its recordings with the strip under them; and the arrangement band with its three tabs. Above it, Project Browser's list](images/dashboard.png)

## What's new in 0.3.0

*0.3.1 fixes the text whites: tasks and take names now match the notes.*

- **Master Recordings like Bitwig's own browser.** One line per take, a play button when you point at
  one, the picked take in blue, and a panel with its length, date, sample rate and BPM.
- **Black cards.** Notes, Tasks and Master Recordings are black, like Bitwig's browser, each inside a
  rounded grey border. **Black backgrounds**, in the gear's panel and in the Project Panel's right-click
  menu, switches them back to grey.
- **Bitwig's own look.** Bitwig's round tick boxes on the tasks and in the settings, the notes in
  Bitwig's own text colour and line spacing, and smooth rounded corners on every box.
- **In the Project Panel:** a drag bar between Notes and Tasks, and **Use All Space** on a right-click
  anywhere in the section. See [In Bitwig's Project Panel](#in-bitwigs-project-panel).

## New in 0.2.2

- **The open project in Bitwig's Project Panel.** Its notes, tasks, stars and artwork (and its colour,
  with Project Browser) show on the panel's Info tab, under Bitwig's own fields, and you can change them
  there. See [In Bitwig's Project Panel](#in-bitwigs-project-panel).

## New in 0.2.1

- **One recordings folder for all your projects.** In the gear's panel, under Record to: **Override
  default project recorder location**, with a folder for each project if you like. See
  [One recordings folder for all your projects](#one-recordings-folder-for-all-your-projects).
- **Stars stay in step.** Stars set somewhere else, such as Project Browser's right-click menu, show on
  the preview within a second.
- **Bitwig's own gear** on the settings button.
- **A new name:** Dashboard: Project Preview. Patchbay lists it under Other.

## Contents

- [Using it while you work on a track](#using-it-while-you-work-on-a-track)
- [On the Dashboard](#on-the-dashboard)
- [How much of it shows](#how-much-of-it-shows)
- [Recordings in other folders](#recordings-in-other-folders)
- [In Bitwig's Project Panel](#in-bitwigs-project-panel)
- [Working with Project Browser](#working-with-project-browser)
- [Files it keeps beside your projects](#files-it-keeps-beside-your-projects)
- [Needs](#needs)
- [Projects from older Bitwig versions](#projects-from-older-bitwig-versions)
- [Known limits](#known-limits)
- [When something goes wrong](#when-something-goes-wrong)

## Using it while you work on a track

When you come back to a track after a few days, click it on the Dashboard: the notes say where you left
off, the tasks say what's still to do, and the band shows how far the arrangement got. Click the older
versions saved beside it to compare their arrangements and tempo. Open it, and while it loads, play the
last few master recordings to get your ears back in. As you work, go back to the Dashboard to record a
take after each change, rename it for what you changed ("less compression"), and star the ones worth
keeping. Drop a reference track into its `master-recordings` folder to hear it beside your takes. Give it
artwork and a rating, so you know it at a glance. Before you close, tick off what's done, add what's
next, and leave a line in the notes for next time. Saved a new version under a new name? Copy the notes,
tasks and artwork over to it in two right-clicks.

## On the Dashboard

In Recent Projects, My Projects and My Templates (not Quick Start), the page opens on the top project of
the list, and clicking another shows it. The same goes for the list of
[Project Browser](https://github.com/josepi909/bitwig-mods/tree/main/project-browser#readme), if you use it.

- **The project's line**: its artwork, its name, its tempo and key as Bitwig's transport shows them, and
  its rating.

  ![The project's line: the artwork, the name, the tempo and key, and four of five stars](images/project-line.png)

  - **Rating**: click a star to give the project one to five; click the same star again to clear it.
  - **Artwork**: it's `<project>.artwork.png` (or `.jpg`) beside the project, else an image called
    `artwork`, `cover` or `folder` in the project's folder (shared by the versions saved there). With
    none, the square shows a camera: click it to choose a PNG or JPEG, or drop one from your file browser.
    Hover over it for a pencil (choose another) and a cross (remove the project's own artwork).
- **NOTES**: type anything. Saved a moment after you stop typing. Right-click a line for **Make Bullet**
  (or **Remove Bullet**); select some lines and right-click for **Make Task**, which turns each line into
  a task.

  ![Lines selected in the notes, right-clicked: Make Task, Remove Bullet, and Copy Notes, Tasks and Artwork](images/notes-menu.png)

- **TASKS**: a checklist. Type a task and press Enter (or +), tick it when done, remove it with the cross.
  Double-click a task to change its text where it is; Enter or a click elsewhere saves it. Right-click a
  task for **Pin Task**: it stays at the top, with a pin in place of its tickbox. The card's bottom counts
  what's done.

  ![The NOTES and TASKS cards: bullet points in the notes; a pinned task, open tasks, a done task struck through, and a task wrapped onto two lines](images/notes-and-tasks.png)

- **Copy to another version**: right-click anywhere in the notes, the tasks or the project's line, and
  pick **Copy Notes, Tasks and Artwork**. Click the other project in the list, right-click there, and pick
  **Paste Notes, Tasks and Artwork from "…"**. The notes and tasks go after any it has already; nothing is
  replaced. The artwork is copied only if the project has none of its own.

  ![Right-click the project's line: Copy Notes, Tasks and Artwork](images/copy-menu.png)

- **MASTER RECORDINGS**: the takes Bitwig's master recorder made for this project (its folder's
  `master-recordings`), newest first, one to a line as in Bitwig's browser. Any audio file you drop into
  that folder (WAV, AIFF, FLAC, MP3, OGG, Opus, M4A or AAC) shows there too.
  - **Pick a take**: click its name. Its row turns blue, its waveform goes into the strip under the
    list, and the panel between them shows its name, length, the date it was recorded, its sample rate
    and the project's BPM. The newest take is picked when the card opens.
  - **Play**: point at a take and a play button shows beside its star; click it to play, again to stop.
    Click in the waveform to play from there.
  - A name too long for its row is cut with "…". Point at it and Bitwig shows the whole name.
  - **The strip**: the speaker at its right, while lit, makes a click on a take's name play it too. The
    orange bar at its left is the volume: click or drag in it.
  - WAV and AIFF takes play at once, with or without a project open, and while a project is loading. They
    play through the computer's sound output, not through Bitwig's mixer.
  - Click a take's **star** to mark it as a favourite, again to unmark it. Stars stay with the takes (in
    a `favourites.txt` in `master-recordings`) and follow a take through Rename….
  - **Right-click a take → Rename…** to rename it. The date the recorder adds stays on the file, and so
    does its type (`.wav`, `.mp3`…). A name another take has, or one that can't be a file name, is refused
    with the reason.

    ![Right-click a take for Rename…](images/rename-menu.png)

  - **Right-click a take → Delete** moves its file to the Trash (the Recycle Bin on Windows), so you can
    put it back from there. On a drive with no Trash (a network drive, a USB stick), macOS says it
    couldn't, and Windows asks before deleting it for good.
  - **Record**, at the bottom, runs the master recorder of the project open in the window (and starts
    the transport if it's stopped). It's there when the project you clicked is the open one, or another
    version saved in its folder; otherwise the box says **Open this project to record it**. The take
    being recorded shows at the top of the list, and plays once it's stopped. While it records, the takes
    offer no Rename… or Delete.

    ![MASTER RECORDINGS: three takes, one to a line, each with Bitwig's audio-file icon and a star at the right; the picked take in blue with a stop button while it plays; under the list its name, length, date, sample rate and BPM, then the waveform with the volume bar at its left and the play and speaker buttons at its right](images/master-recordings.png)

  - To use a take in a track: in Bitwig, the folder icon beside the record button shows the takes in the
    Browser. Drag one onto a track, the Launcher or a Sampler.

- **The arrangement band**, across the page: one thin lane per track with clips in the arranger, in the
  tracks' colours, with bar numbers, the cue markers, and the length in bars and minutes.

  ![The arrangement band: the Arranger, Launcher (Arrange) and Launcher (Mix) tabs, a lane per track in its colour, cue markers along the top, bar numbers along the bottom](images/arrangement-band.png)

  Under the band: when the project was last saved, its path, and a magnifier that shows it in the Finder
  (Explorer on Windows).
  <br>

- **The launcher tabs**: **Launcher (Arrange)** and **Launcher (Mix)** show the project's clip launcher instead of its
  arrangement, laid out the two ways Bitwig shows it. Scenes with no clips are hidden, so the scene
  numbers can skip (1, 3, 5…). The top right counts the clips and the scenes they're in.
  - **Launcher (Arrange)**, as Bitwig's Arrange layout shows it: a row per track with launcher clips, a column per
    scene, each scene's number below and its name on top.

    ![The Launcher (Arrange) tab: a row per track, a column per scene with clips, scene names along the top](images/launcher-arrange-band.png)

  - **Launcher (Mix)**, as Bitwig's Mix layout shows it: a column per track, a row per scene, each scene's
    number and name at the left. With many scenes the band grows taller, up to three times its height,
    and past that the rows get thinner, with fewer of them labelled.

    ![The Launcher (Mix) tab: a column per track, a row per scene with clips, scene numbers and names at the left](images/launcher-mix-band.png)

  The tab you pick is remembered. A project with clips in only the arranger or only the launcher shows
  that one.

## How much of it shows

The **gear**, the orange square beside the fold arrows at the right of the preview, opens a small settings panel. It sets how
tall the preview is, in two rows: **Notes/Tasks** (the notes, the tasks and the recordings) and
**Arrangement** (the band under them).

| View | What you get |
|---|---|
| **Expanded** | Full size. |
| **Compact** | A short strip. |
| **Fit** | As tall as what's in it. |
| **Hidden** | Gone, until you bring it back in the gear's panel. |

- **Title only** shows just the project's line.
- **Hide from "Recent Projects" view** shows no preview on the Recent Projects page; the other pages keep it.
- **The arrows at the right** fold and unfold the boxes and the arrangement. What "folded" means is the
  view picked in the gear's panel.
- **Hide recording dates** shows the picked take's panel without its date.
- **Black backgrounds** makes the Notes, Tasks and Master Recordings cards black, like Bitwig's
  browser. Untick it for grey. It's ticked to start with.
- **Help** opens a pop-out that explains each part of the preview, a tab for each.

![The gear's panel: the views for Notes/Tasks and Arrangement, the four tick boxes (Black backgrounds ticked), Recordings from, Record to with the override for all projects, and Help](images/gear-panel.png)

![The Help pop-out, on its Recordings tab](images/help.png)

Some of the views, from most to least:

**Notes/Tasks on Compact, Arrangement on Expanded**: the boxes as a short strip.

![The notes, tasks and recordings as a short strip above the full arrangement](images/compact-view.png)

**Notes/Tasks on Hidden, Arrangement on Expanded**: the project's line and the arrangement.

![The project's line and the full arrangement, no boxes](images/view-arrangement-only.png)

**Notes/Tasks on Hidden, Arrangement on Compact**: the arrangement as a thin band.

![The project's line and the arrangement as a thin band](images/view-arrangement-compact.png)

**Title only**: the most room for the list above.

![Title only: just the project's artwork, name, tempo, key and stars](images/view-title-only.png)

A new install starts with the boxes on Fit and the arrangement on Compact. What you pick is remembered.

## Recordings in other folders

The recordings box has two tabs: **MASTER RECORDINGS**, the project's own takes, and **CUSTOM**, takes from
other folders. Both are set per project, in the gear's panel:

- **Recordings from**: **Add folder…** adds a folder of audio files to this project's list, for
  references, bounces or old mixes kept elsewhere. Tick or untick a folder to show or hide its takes, and
  untick **This project** to hide the project's own. The magnifier beside each folder opens it on your
  disk. An orange dot marks a take that comes from another folder.
- **Record to**: where this project's new takes are saved. It starts on **This project (Bitwig's own
  folder)**; **+** picks another. Every version saved in the project's folder uses the same choice.

![The CUSTOM tab: takes from another folder, each with an orange dot](images/custom-tab.png)

The list is kept in a small text file in the project's folder (see the table below), so it moves with the
project.

### One recordings folder for all your projects

At the top of **Record to**, **Override default project recorder location** (it applies to all
projects) saves every project's new takes in one folder you pick, instead of each project's own
`master-recordings` folder:

- Tick it and pick the folder. **Change** picks another; untick it to go back to Bitwig's own folders.
  Takes already recorded stay where they are.
- **A folder for each project** (ticked at first): each project's takes go in a folder named after the
  project's folder, inside the one you picked (`Masters/My Song/My Song v3 - 2026-12-11 16.30.00.wav`),
  made when its first take starts. Unticked, every project's takes sit side by side in the one folder,
  each named after its project's folder and the date (`Masters/My Song - 2026-12-11 16.30.00.wav`); a
  take renamed later no longer shows in its project.
- While it is on, **Record to** shows **Default (the folder's name)** for a project that follows it, and
  **This project (Bitwig's own folder)** for one that should keep recording beside the project. A project
  with its own Record to folder keeps it.
- The override's takes show in the **CUSTOM** tab of every project, and Project Browser and Project
  Portfolio find them too.

The override is kept in the mod's own settings, not beside the projects, so it doesn't move with a
project to another computer.

## In Bitwig's Project Panel

While you work on a track, its notes and tasks are one click away. Open Bitwig's Project Panel and its
**Info** tab: under Bitwig's own fields (Title, Artist, Comments…) is a section, **Project Notes &
Tasks**, for the project that's open.

![The section with Notes and Tasks folded: Bitwig's Comments box takes the room, and Tasks still shows 1 of 8 done](images/project-panel-folded.png) ![Bitwig's Project Panel on its Info tab: Bitwig's own fields and Comments box at the top, then Project Notes & Tasks with the project's artwork, stars and colours, its notes card and its tasks card with the drag bar between them, one task pinned and one done](images/project-panel.png)

*Left: Notes and Tasks folded. Right: both open.*

- **What it shows:** the project's artwork, stars, notes and tasks, and its colour from
  [Project Browser](https://github.com/josepi909/bitwig-mods/tree/main/project-browser#readme) (the colour
  row stays empty without it). They're the same files as on the Dashboard, and you change them the same
  way: type in the notes, tick and add tasks, click a star, pick a colour, drop or choose artwork.
- **Always in step.** A change made on the Dashboard or in a text editor shows in the panel within a
  second or two, and one made in the panel shows on the Dashboard the same way.
- **Sized to fit.** The notes card is as tall as your notes and one empty line to type on; the tasks
  card is as tall as its tasks. Each folds up with the arrow by its name, and stays folded until you
  open it again.
- **Bitwig's Comments come first.** Bitwig's own Comments box keeps room for all its lines and one more.
  On a small screen, the notes and tasks get smaller first and scroll inside.
- **Your own split.** Drag the bar between Notes and Tasks up or down to give one more room and the
  other less. The split is kept for all your projects; double-click the bar and the cards size
  themselves again. The bar hides while either card is folded.
- **Use All Space.** Right-click anywhere in the section and tick **Use All Space**: Bitwig's
  Comments box shrinks to one line and the notes take the rest of the tab. Untick it to go back. It's
  remembered.
- **Black Backgrounds**, in the same menu, switches the cards between black and grey, as the tick box in
  the gear's panel does.
- **Copy and paste.** Right-click anywhere in the section for **Copy Notes, Tasks and Artwork**. Open
  another project, say a version you've just saved under a new name, and the same menu has **Paste
  Notes, Tasks and Artwork from** the first one.

![The right-click menu in the Project Panel section: Copy Notes, Tasks and Artwork, then Use All Space and Black Backgrounds; behind it the Notes and Tasks cards with the drag bar between them](images/project-panel-menu.png)

The section is on the Info tab only. Bitwig's other tabs in the panel are as Bitwig made them.

## Working with Project Browser

[Project Browser](https://github.com/josepi909/bitwig-mods/tree/main/project-browser#readme) is a second
mod from the same repository: a Finder for every project on your disks, as its own Dashboard entry. The
two are made to be used together. Project Preview works alone; the Browser needs Project Preview.

- **Click a project or a version in the Browser** and this preview shows it, as it does for Bitwig's own
  lists.
- **The Browser shows what you set here**: the stars, the artwork, and which projects have open tasks or
  recordings. Change a star here and the Browser's row follows.
- **Copy here, paste there**: **Copy Notes, Tasks and Artwork** in one mod can be pasted in the other.
- **Same files**: both read the same small text files beside your projects. Neither changes a
  `.bwproject`.

![Project Browser's page: its filters at the left, its list of projects, and Project Preview at the bottom showing the selected one](https://raw.githubusercontent.com/josepi909/bitwig-mods/main/project-browser/images/browser.png)

## Files it keeps beside your projects

The mod never changes your `.bwproject` files. What it writes sits beside them, so it moves, zips and
backs up with the project:

| File | What | When |
|---|---|---|
| `<project>.notes.txt` | your notes, plain text | when you type notes; removed when you empty them |
| `<project>.tasks.txt` | your tasks, as a Markdown checklist (`- [ ]`, `- [x]`; `- [!]` for a pinned one) | when you add a task |
| `<project>.rating.txt` | the project's rating, 1 to 5 | when you rate it; removed when you clear it |
| `<project>.artwork.png` / `.jpg` | the project's artwork | when you choose or drop one |
| `master-recordings/favourites.txt` | the starred takes' file names, one a line | when you star a take; removed when none is starred |
| `master-recordings-folders.txt` | the project's other recordings folders, which are hidden, and its Record to folder (`this project` when it keeps Bitwig's own folder while the override is on) | when you add a folder or pick a Record to folder; removed when there's nothing to keep |

`<project>` is the `.bwproject` file's name. Notes and tasks open in any text editor (a task list
changed there shows in Bitwig at once; notes, the next time the project is clicked). The mod saves them as
UTF-8, and reads ones another editor saved as UTF-16 or in an older encoding. **Rename…** renames
the take's file; **Delete** moves it to the Trash. The mod writes nothing into a folder you added under
Recordings from: stars on those takes are kept in the mod's own settings.

## Needs

- Bitwig Studio 6.1 to 6.1.4, 6.1.7 or 6.1.10: the 6.1 versions Patchbay supports. Tested in Bitwig
  6.1.7 and 6.1.10; prepared without starting Bitwig on 6.1.
- Patchbay with BML 0.36. No frameworks are needed.
- [Project Browser](https://github.com/josepi909/bitwig-mods/tree/main/project-browser#readme) is optional.

## Projects from older Bitwig versions

The preview reads the project file as it is, whichever Bitwig saved it (the band's top right says
which):

| Saved in | What shows |
|---|---|
| Bitwig 6 | All of it: tempo and key, the arrangement and launcher in the tracks' colours, cue markers. |
| Bitwig 4 and 5 | Tempo, and the arrangement and launcher in the tracks' colours. No key: Bitwig added the project key in 6.0. |
| Bitwig 3 or older | The band asks you to open the project and save it in Bitwig 6; then it shows like any other. |

Notes, tasks, artwork and master recordings are files beside the project, so they work for a project
from any version.

## Known limits

- Tracks without a colour of their own draw grey in the band.
- Projects using Bitwig's encrypted content aren't read.
- A take's length shows for WAV and AIFF files only.
- Takes that aren't WAV or AIFF (MP3, FLAC…) play only while a project is open in Bitwig.
- WAV and AIFF takes play through the computer's sound output, so they don't pass through Bitwig's mixer
  or your monitoring chain.
- Notes over 1 MB don't show. If you type in the card anyway, the old file is kept beside the new one as
  `<project>.notes (kept <date and time>).txt`, so nothing is lost.

## When something goes wrong

The mod writes what it does and any error to Bitwig's log (on macOS
`~/Library/Logs/Bitwig/BitwigStudio.log`), on lines with `Project preview:`. Please
[open an issue](https://github.com/josepi909/bitwig-mods/issues) with those lines, your operating system
and your Bitwig version.

To stop using it, turn it off in Patchbay. The files above stay beside your projects; delete them if you
don't want them.
