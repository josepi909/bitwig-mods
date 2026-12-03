# Project: Project Preview

A mod for Bitwig Studio (through Patchbay). Click a project on the Dashboard and the bottom of the page
shows what's in it, without opening it: its tempo and key, its arrangement and clip launcher at a glance, its artwork, your
notes and tasks for it, and its master recordings, which you can play, rename and record.

**Beta.** Tested on macOS only so far. Reports from Windows and Linux are very welcome.

![The preview at the bottom of the Dashboard: the project's tempo and key, artwork, notes, tasks, master recordings and arrangement](images/dashboard.png)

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
  - **Right-click a take → Rename…** to rename it. The date the recorder adds stays on the file. A name
    another take has, or one that can't be a file name, is refused with the reason.

    ![Right-click a take for Rename…](images/rename-menu.png)

  - **Record**, across the bottom, runs the master recorder of the project open in the window (and starts
    the transport if it's stopped). It shows when the clicked project is in that project's folder.
- **The arrangement band**, across the page: one thin lane per track with clips in the arranger, in the
  tracks' colours, with bar numbers, the cue markers, and the length in bars and minutes.

  ![The arrangement band: a lane per track, cue markers along the top, bar numbers along the bottom](images/arrangement-band.png)

  Its **Launcher** tab shows the clip launcher instead: a row per track with launcher clips, a column per
  scene that has clips (each with its own number below and its name on top; empty scenes are left out),
  and how many clips there are in how many scenes. The tab you pick stays picked until Bitwig quits. A project with clips in only
  one of the two shows that one.

## Files it keeps beside your projects

The mod never changes your `.bwproject` files. What it writes sits beside them, so it moves, zips and
backs up with the project:

| File | What | When |
|---|---|---|
| `<project>.notes.txt` | your notes, plain text | when you type notes; removed when you empty them |
| `<project>.tasks.txt` | your tasks, as a Markdown checklist (`- [ ]`, `- [x]`) | when you add a task |
| `<project>.artwork.png` / `.jpg` | the project's artwork | when you choose or drop one |

`<project>` is the `.bwproject` file's name. Notes and tasks open in any text editor (a task list
changed there shows in Bitwig at once; notes, the next time the project is clicked). **Rename…** renames
the take's `.wav` file in `master-recordings`.

## Needs

- Bitwig Studio 6.1 to 6.1.4, 6.1.7 or 6.1.10: the 6.1 versions Patchbay supports. Tested in Bitwig
  6.1.7; prepared without starting Bitwig on 6.1 and 6.1.10.
- Patchbay with BML 0.36. No frameworks are needed.

## Known limits

- Projects saved by an older Bitwig (before 6.0) have no key: Bitwig added the project key in 6.0. Their
  tempo and arrangement show from Bitwig 4.1 on; for a project saved by an older Bitwig still, open it and
  save it in Bitwig 6 to see them.
- Tracks without a colour of their own draw grey in the band.
- Projects using Bitwig's encrypted content aren't read.

## When something goes wrong

The mod writes what it does and any error to Bitwig's log (on macOS
`~/Library/Logs/Bitwig/BitwigStudio.log`), on lines with `Project preview:`. Please include those lines,
your operating system and your Bitwig version when you report a problem.

To stop using it, turn it off in Patchbay. The files above stay beside your projects; delete them if you
don't want them.
