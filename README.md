# bitwig-mods

Mods for Bitwig Studio, made for [Patchbay](https://github.com/shaboogen-dev/Patchbay) (BML). Each mod
is in a folder of its own, with its source, and is released as `<mod-id>-<version>.zip`.

| Mod | What it does |
|---|---|
| [Project: Project Preview](project-preview/) | Click a project on the Dashboard to see what's in it without opening it: tempo and key, your rating, its arrangement and clip launcher at a glance, artwork, notes, tasks, and its master recordings, which you can play, rename, delete and record. **Beta**, tested on macOS and Windows. |

![Project Preview at the bottom of Bitwig's Dashboard](project-preview/images/dashboard.png)

## Installing

**In Patchbay Launcher** (0.9.6 or later): open **Sources**, find `josepi909/bitwig-mods` in the source
list and add it (or **Sources → Mods → + Add**, type `josepi909/bitwig-mods`, click **Check**). Then
install the mod from the Mods list, tick it, click **Load**, and start Bitwig from Patchbay. The
Launcher keeps it up to date.

**Or by hand:**

1. Download `project-preview-<version>.zip` from [Releases](https://github.com/josepi909/bitwig-mods/releases).
   Don't unzip it.
2. In Patchbay: **Mods → Add Mod…**, pick the ZIP, tick the mod, then click **Load**.
3. Start Bitwig from Patchbay.

## Problems

Please [open an issue](https://github.com/josepi909/bitwig-mods/issues) with what happened, your operating system and Bitwig version, and the mod's lines
from Bitwig's log (see the mod's README).

## Licence

MIT. See [LICENSE](LICENSE).
