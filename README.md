# bitwig-mods

Mods for Bitwig Studio, made for [Patchbay](https://github.com/shaboogen-dev/Patchbay) (BML). Each mod
is in a folder of its own, with its source, and is released as `<mod-id>-<version>.zip`.

| Mod | What it does |
|---|---|
| [Dashboard: Project Preview](project-preview/) | Click a project on the Dashboard to see what's in it without opening it: tempo and key, your rating, its arrangement and clip launcher at a glance, artwork, notes, tasks, and its master recordings, which you can play, rename, delete and record. The open project's notes and tasks show in Bitwig's Project Panel too. **Beta**: 0.2.2 tested on macOS, not yet on Windows or Linux. |
| [Dashboard: Project Browser](project-browser/) | A Finder for your projects as its own Dashboard entry: each project folds out to its versions, with artwork, stars and colours, filters, sorting, folders to scan and a search by name. Click a project and Project Preview shows it. Can open with Bitwig. Needs Project Preview. **Beta**, tested on macOS. |

The two are made to be used together: the Browser finds a project, the Preview shows what's in it.

![Project Browser's list and Project Preview at the bottom of Bitwig's Dashboard](project-preview/images/dashboard.png)

## Installing

**In Patchbay Launcher** (0.9.6 or later): open **Sources**, find `josepi909/bitwig-mods` in the source
list and add it (or **Sources → Mods → + Add**, type `josepi909/bitwig-mods`, click **Check**). Then
install the mods from the Mods list, tick them, click **Load**, and start Bitwig from Patchbay. The
Launcher keeps it up to date.

**Or by hand:**

1. Download `project-preview-<version>.zip` (and `project-browser-<version>.zip`) from [Releases](https://github.com/josepi909/bitwig-mods/releases).
   Don't unzip it.
2. In Patchbay: **Mods → Add Mod…**, pick each ZIP, tick the mods, then click **Load**.
3. Start Bitwig from Patchbay.

## Problems

Please [open an issue](https://github.com/josepi909/bitwig-mods/issues) with what happened, your operating system and Bitwig version, and the mod's lines
from Bitwig's log (see the mod's README).

## Licence

MIT. See [LICENSE](LICENSE).
