# Project: Project Preview

A mod for Bitwig Studio (through Patchbay). Click a project on the Dashboard and the bottom of the page
shows what's in it, without opening it: its tempo and key, its arrangement and clip launcher at a glance, its artwork, your
notes and tasks for it, and its master recordings, which you can play, rename and record.

**Beta.** Install it from Patchbay Launcher's **Sources** (`josepi909/bitwig-mods`), or download its ZIP
from [Releases](https://github.com/josepi909/bitwig-mods/releases) and add it in Patchbay with
**Mods → Add Mod…**. Tested on macOS and Windows. Reports from Linux are very welcome.

![The preview at the bottom of the Dashboard: the project's tempo and key, artwork, notes, tasks, master recordings with their stars and the Record button, and the arrangement band with its three tabs](images/dashboard.png)

## Using it while you work on a track

When you come back to a track after a few days, click it on the Dashboard: the notes say where you
left off, the tasks say what's still to do, and the band shows how far the arrangement got. Click the older
versions saved beside it to compare their arrangements and tempo. Open it, and while it loads, play the
last few master recordings to get your ears back in. As you work, go back to the Dashboard to record a
take after each change, rename it for what you changed ("less compression"), and star the ones worth
keeping. Give it artwork, so you know it at a glance. Before you close, tick off what's done, add
what's next, and leave a line in the notes for next time.

## On the Dashboard

In Recent Projects, My Projects and My Templates (not Quick Start), the page opens on the top project of
the list, and clicking another shows it:

- **The info line**: Bitwig's own (name, date, path), with the whole path, wrapped.
- **Tempo and key** on two tiles, and which Bitwig saved the project.
- **Artwork**: a square at the right. It's `<project>.artwork.png` (or `.jpg`) beside the project, else
  an image called `artwork`, `cover` or `folder` in the project's folder (shared by the versions saved
  there). With none, click **Choose…** or drop a PNG or JPEG from your file browser. Hover over it for a
  pencil (choose another) and a cross (remove the project's own artwork).
- **NOTES**: type anything. Saved a moment after you stop typing.
- **TASKS**: a checklist. Type a task and press Enter (or +), tick it when done, remove it with the cross.

  ![The NOTES and TASKS cards](images/notes-and-tasks.png)

- **MASTER RECORDINGS**: the takes Bitwig's master recorder made for this project (its folder's
  `master-recordings`), newest first, with each take's name, date and length.
  - Click a take's play icon to play it, again to stop. With a project open, takes play in Bitwig's own preview
    strip under the list (click the waveform to play from there).
  - The player keeps working while a project is loading in Bitwig, so you can listen to the takes while
    you wait. A take clicked before the strip is ready plays as soon as it is.
  - Click a take's **star** to mark it as a favourite, again to unmark it. Stars stay with the takes (in
    a `favourites.txt` in `master-recordings`) and follow a take through Rename….
  - **Right-click a take → Rename…** to rename it. The date the recorder adds stays on the file. A name
    another take has, or one that can't be a file name, is refused with the reason.

    ![Right-click a take for Rename…](images/rename-menu.png)

  - **Record**, across the bottom, runs the master recorder of the project open in the window (and starts
    the transport if it's stopped). It shows when the clicked project is in that project's folder.

    ![Bitwig's preview strip playing a take, with the Record button under it](images/record-strip.png)

- **The arrangement band**, across the page: one thin lane per track with clips in the arranger, in the
  tracks' colours, with bar numbers, the cue markers, and the length in bars and minutes.

  ![The arrangement band: the Arranger, Launcher (Arrange) and Launcher (Mix) tabs, a lane per track in its colour, cue markers along the top, bar numbers along the bottom](images/arrangement-band.png)
  <br>

- **The launcher tabs**: **Launcher (Arrange)** and **Launcher (Mix)** show the project's clip launcher instead of its
  arrangement, laid out the two ways Bitwig shows it. Scenes with no clips are hidden, so the scene
  numbers can skip (1, 3, 5…). The top right counts the clips and the scenes they're in.
  - **Launcher (Arrange)**, as Bitwig's Arrange layout shows it: a row per track with launcher clips, a column per
    scene, each scene's number below and its name on top.

    ![The Launcher (Arrange) tab: a row per track, a column per scene with clips, scene names along the top](images/launcher-h-band.png)

  - **Launcher (Mix)**, as Bitwig's Mix layout shows it: a column per track, a row per scene, each scene's
    number and name at the left. With many scenes the band grows taller, up to three times its height,
    and past that the rows get thinner, with fewer of them labelled.

    ![The Launcher (Mix) tab: a column per track, a row per scene with clips, scene numbers and names at the left](images/launcher-v-band.png)

  The tab you pick stays picked until Bitwig quits. A project with clips in only the arranger or only the
  launcher shows that one.

## Files it keeps beside your projects

The mod never changes your `.bwproject` files. What it writes sits beside them, so it moves, zips and
backs up with the project:

| File | What | When |
|---|---|---|
| `<project>.notes.txt` | your notes, plain text | when you type notes; removed when you empty them |
| `<project>.tasks.txt` | your tasks, as a Markdown checklist (`- [ ]`, `- [x]`) | when you add a task |
| `<project>.artwork.png` / `.jpg` | the project's artwork | when you choose or drop one |
| `master-recordings/favourites.txt` | the starred takes' file names, one a line | when you star a take; removed when none is starred |

`<project>` is the `.bwproject` file's name. Notes and tasks open in any text editor (a task list
changed there shows in Bitwig at once; notes, the next time the project is clicked). **Rename…** renames
the take's `.wav` file in `master-recordings`.

## Needs

- Bitwig Studio 6.1 to 6.1.4, 6.1.7 or 6.1.10: the 6.1 versions Patchbay supports. Tested in Bitwig
  6.1.7 and 6.1.10; prepared without starting Bitwig on 6.1.
- Patchbay with BML 0.36. No frameworks are needed.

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

## When something goes wrong

The mod writes what it does and any error to Bitwig's log (on macOS
`~/Library/Logs/Bitwig/BitwigStudio.log`), on lines with `Project preview:`. Please include those lines,
your operating system and your Bitwig version when you report a problem.

To stop using it, turn it off in Patchbay. The files above stay beside your projects; delete them if you
don't want them.
