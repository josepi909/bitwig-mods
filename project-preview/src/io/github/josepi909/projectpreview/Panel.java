package io.github.josepi909.projectpreview;

import bitwig.obf.Sxr;                                                  // a fixed size policy
import bitwig.obf.dAa;                                                  // a button: text and/or icon, and a click action
import bitwig.obf.dJJ;                                                  // the mouse entering a widget
import bitwig.obf.dJL;                                                  // the mouse leaving it
import bitwig.obf.dKW;                                                  // a right-click menu, as it is made
import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dnF;                                                  // a padding around one widget: left, right, top, bottom
import bitwig.obf.dnI;                                                  // a holder of one widget, swapped at will
import bitwig.obf.duY;                                                  // a text
import bitwig.obf.dut;                                                  // a label in one of the theme's text styles
import bitwig.obf.duw;                                                  // how a text that doesn't fit is cut
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.ecl;                                                  // Bitwig's multi-line label (wraps)
import bitwig.obf.efu;                                                  // a theme font
import bitwig.obf.eff;                                                  // the theme's colours, by name
import bitwig.obf.eeY;                                                  // a theme colour
import bitwig.obf.eiH;                                                  // the theme
import bitwig.obf.ejt;                                                  // something that gives a text its colour
import bitwig.obf.eoV;                                                  // a click's modifier keys
import bitwig.obf.iok;                                                  // a colour
import com.bitwig.base.geom.IBe;                                        // a box's direction: cfM across
import com.bitwig.base.geom.tfK;                                        // a size: width, height
import com.bitwig.flt.app.CHR;                                          // the application
import com.bitwig.graphics.Hpk;                                         // a font at the drawing's scale
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface
import com.bitwig.graphics.xWe;                                         // its rounded-rectangle helper

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * The preview at the bottom of the Dashboard's projects page, for the project selected in the list. Under
 * Bitwig's own info line (name, author, date, path): its tempo and key on two tiles in a large font, which
 * Bitwig saved it, and its notes (a text box, saved beside the project; see Notes). Under that, across
 * the page, the arrangement band. The project is read on a thread of its own; "Reading…" shows until it is
 * done. Everything here runs on Bitwig's UI thread.
 *
 * A template (My Templates) is a folder, "<name>.bwtemplate", holding a template.bwproject of the same
 * format as a project's file: that file is the one shown (its notes go beside it, inside the template).
 */
final class Panel {
   private static final long WIDTH = 300;       // the band's preferred width (it takes the page's)
   private static final long LEFT_WIDTH = 520;    // Bitwig's info line and the tiles and notes under it
   private static final long TAKES_WIDTH = 240;   // the MASTER RECORDINGS card (and its record bar), at the right:
                                                  // fixed, as wide as a take's row needs (its date, a 5-figure
                                                  // length, the star, the scroll bar); wider, it only had a gap in
                                                  // each row (dev.13). A longer name is cut with an ellipsis, and
                                                  // Bitwig's label shows it whole on hover (duY.jHi: z3I(kIh()))
   private static final long FOOTER_HEIGHT = 18;  // the footer's line: the date, path and magnifier centred in it
   private static final long CARDS_HEIGHT = 300;  // the notes and tasks, and the takes card beside them (tops in
                                                  // line, under the info line): fixed, so the page doesn't jump
   private static final String ICON_HOVER = "Hover Icon button (brighter)";
   private static final long STAR_SIZE = 19;   // each of the project's stars, under the tempo and key: the icon's
                                               // own size (favorite_on.svg is 19 x 19; at 14 until dev.18 its
                                               // edges were cut off)
   static final int UNDER_LABEL = 6;            // under the NOTES and TASKS labels: their first lines in line with
                                                // the first take's (the takes card's header row is taller)
   private static final int FRAME_PAD = 10;     // inside the border
   private static final int FRAME_MARGIN = 6;   // outside it, at the page's right
   private static final long TILE_GAP = 8;
   private static final long SHARED_WIDTH = 248;  // the notes card and the tasks card, left of the takes: each at
                                                  // least this wide, and they share the rest of the row equally
                                                  // (sized alike), so they are always as wide as each other
   private static final long ART_SIZE = 64;                            // the artwork square, at the info line's left
   private static final long ART_GAP = 10;                             // between it and the info line
   private static final String EMPTY = "Click a project to see what's in it.";
   static final String FILL = "Grey 3";         // the tiles: one step up from the page (Grey 2)

   private final dnI art = dnI.meo();           // the artwork, at the info line's left
   private final dnI footer = dnI.meo();        // under the band: the project's modified date and path (Bitwig's)
   private dnI footerDate;                      // ... their spots in it, new for each fill of the info line
   private dnI footerPath;
   private dnI footerReveal;                    // ... and the magnifier's, at the path's end (once the path is in)
   private dnI displaySpot;                     // tempo and key, beside the project's name (the newest title's)
   private String shownTempo = "";            // the tempo shown there ("127.00"): "" for none
   private String shownKey = "";              // the key shown there ("E minor pentatonic"): "" for none
   private int shownRating = -1;              // the project's stars shown under them: 0 none yet, -1 no stars
   private final dnI facts = dnI.meo();         // the notes (or a message), under them, at the left
   private final dnI tasksSpot = dnI.meo();     // the tasks, beside the notes
   private final dnI side = dnI.meo();          // the MASTER RECORDINGS card, at their right, full height
   private final dnI band = dnI.meo();          // the arrangement band under the page's info line
   private Band shownBand;                      // the band shown: its colours, once found, go to the next
   /** The band's view last picked with its tabs: the launcher (true) or the arrangement; kept while Bitwig runs. */
   private static boolean launcherPicked;
   /** Which launcher view was last picked: Launcher (Mix), as Bitwig's Mix layout (true), or Launcher (Arrange), as its Arrange layout. */
   private static boolean verticalPicked;
   private dve area;                            // all of it: the info line, the facts and the band, framed
   private File showing;                        // the project shown (null while a click is being read)
   private volatile int clicks;                 // counts the clicks (on the UI thread): a read for an older one is let be
   private int shownClick;                      // the click last shown, or answered with a message
   private File picked;                         // what the list last selected (the same project selected again?)
   private File cardsFor;                       // the project the notes and tasks cards are up for (null: none)
   private Carry.Pair carry;                    // ... their Copy and Paste (null: none), for the right-click
                                                // anywhere on the project's line and in the notes and tasks
   private static int noted;                    // lines logged by note() this run

   Panel() {
      message(null, EMPTY);
   }

   /**
    * The page's preview area, framed by a thin grey border: Bitwig's info line with the tempo, key and
    * notes under it, in a box of fixed width (so a long path can't widen the Dashboard) and fixed height
    * (so the page doesn't jump), the MASTER RECORDINGS card at its right as tall, and the arrangement band
    * across the area under them.
    */
   dve area(dve info) {
      dWb head = dWb.IwV(0);                                           // a row: the artwork, Bitwig's info line
      head.HL(art);
      head.Hnt(ART_GAP);
      dWb centred = dWb.UNj(0);                                        // a column as tall as the artwork: the
      centred.JJY();                                                   // info line in its middle
      centred.HL(new Slot(info, LEFT_WIDTH - ART_SIZE - ART_GAP, -1));
      centred.JJY();
      head.HL(new Slot(centred, LEFT_WIDTH - ART_SIZE - ART_GAP, ART_SIZE, true));   // taller if the info needs it
      head.JJY();
      Supplier<Carry.Pair> menu = () -> carry;                         // Copy / Paste Notes, Tasks and Artwork
      dWb row = dWb.IwV((int) TILE_GAP);                               // a row under it: the notes, the tasks, the
                                                                       // takes card, their tops in line. The notes
                                                                       // and tasks share sized alike (least, wanted,
                                                                       // greatest, weight), so Bitwig's layout gives
                                                                       // them the same width; the takes' is fixed
      row.cfM(new Share(facts, SHARED_WIDTH, SHARED_WIDTH, Long.MAX_VALUE, CARDS_HEIGHT, menu), 1.0f);
      row.cfM(new Share(tasksSpot, SHARED_WIDTH, SHARED_WIDTH, Long.MAX_VALUE, CARDS_HEIGHT, menu), 1.0f);
      row.cfM(new Share(side, TAKES_WIDTH, TAKES_WIDTH, TAKES_WIDTH, CARDS_HEIGHT), 1.0f);
      dWb inside = dWb.UNj(0);                                         // a column: the head, the cards, the band
      inside.HL(new MenuArea(head, menu));                             // the project's line, right-clicked
      inside.Hnt(10);
      inside.HL(row);
      inside.HL(band);
      inside.HL(dnF.cfM(footer, 0, 0, 16, 0));                         // well clear of the band's bar numbers (6 until dev.16)
      Frame frame = new Frame(dnF.cfM(inside, FRAME_PAD, FRAME_PAD, FRAME_PAD, FRAME_PAD));
      frame.owner = this;                                              // the page's widgets hold the panel
      area = dnF.cfM(frame, 0, FRAME_MARGIN, 0, 10);
      try {
         if (!info.uev()) {                                            // the page opens on Quick Start or the like
            shown(false);
         }
      } catch (Throwable t) {
         ProjectPreview.once("the Dashboard's first section", t);
      }
      return area;
   }

   /**
    * Whether the page shows a file list (Recent, My Projects, My Templates) or another section (Quick
    * Start and the like): the preview, and the band, go only with a list. Hidden, nothing plays.
    */
   void shown(boolean list) {
      if (area != null) {
         area.t_(list);
      }
      if (!list) {
         Player.stop();
      }
   }


   /**
    * The band, with its two tabs: the arrangement and the launcher. The view last picked shows; when it has
    * no clips and the other has, the other shows (the pick stays). The tab shown is its heading; the other
    * is a button, or grey text when it has no clips.
    */
   private void band(File file, ProjectInfo info, String note, int[] colours) {
      boolean arranged = info != null && !info.lanes.isEmpty();
      boolean launched = info != null && !info.launcher.isEmpty();
      boolean launcher = launcherPicked ? launched || !arranged : launched && !arranged;
      String shownNote = note;
      if (launcher && info != null && info.documentRead) {
         shownNote = info.arrangerReadable() ? "No clips in the launcher."
               : "Open this project and save it in Bitwig 6 to see its launcher.";
      }
      Band drawn = new Band(file, info, shownNote, colours, launcher, launcher && verticalPicked, this::refreshBand);
      dWb box = dWb.UNj(4);
      dWb top = dWb.IwV(16);                                           // a row: the tabs at the left, the extent at the right
      dWb tabs = dWb.IwV(14);
      if (info == null || !info.documentRead) {
         tabs.HL(new Tab("Arranger", true, null));                   // Bitwig's own words (dev.17;
                                                                       // Arrangement, Launcher-H and Launcher-V before)
      } else {
         tabs.HL(tab("Arranger", !launcher, arranged, false, false, drawn, note));
         tabs.HL(tab("Launcher (Arrange)", launcher && !verticalPicked, launched, true, false, drawn, note));
         tabs.HL(tab("Launcher (Mix)", launcher && verticalPicked, launched, true, true, drawn, note));
      }
      top.HL(tabs);
      top.JJY();                                                       // the row takes the page's width: the rest goes right
      if (info != null) {
         String text = launcher ? (launched ? launcherText(info) : "") : (arranged ? arrangementText(info) : "");
         if (!info.version.isEmpty()) {                                // moved here from beside the tiles
            text += (text.isEmpty() ? "" : "  ·  ") + "saved in Bitwig " + info.version;
         }
         if (!info.documentRead) {
            text += (text.isEmpty() ? "" : "  ·  ") + "only partly read";
         }
         if (!text.isEmpty()) {
            top.HL(small(text));
         }
      }
      box.HL(top);
      box.HL(drawn);
      shownBand = drawn;
      band.cfM(dnF.cfM(box, 0, 0, 14, 0));
   }

   /** One of the band's tabs: the one shown, another to click, or another with no clips (not clickable). */
   private Tab tab(String name, boolean shown, boolean clips, boolean toLauncher, boolean vertical, Band drawn,
                   String note) {
      return new Tab(name, shown, shown || !clips ? null : () -> pick(toLauncher, vertical, drawn, note));
   }

   /** A tab clicked: that view, remembered, and the band again with it (and with the colours found so far). */
   private void pick(boolean toLauncher, boolean vertical, Band drawn, String note) {
      try {
         launcherPicked = toLauncher;
         if (toLauncher) {
            verticalPicked = vertical;
         }
         if (drawn == shownBand && drawn.info != null) {
            band(drawn.file, drawn.info, note, drawn.trackColours);
         }
      } catch (Throwable t) {
         ProjectPreview.once("the band's tabs", t);
      }
   }

   /**
    * The project's artwork: the square at once (how to add one), the image once it is read (off the UI
    * thread).
    */
   void artwork(File file) {
      art.cfM(new ArtworkSpot(ART_SIZE, null, file, image -> useArtwork(file, image), null));
      ProjectPreview.background(() -> {
         File image = Artwork.find(file);
         java.awt.image.BufferedImage loaded = image == null ? null : Artwork.load(image);
         if (loaded == null) {
            return;
         }
         boolean own = Artwork.isOwn(image, file);                     // a folder's shared image isn't removed here
         ProjectPreview.ui(() -> {
            if (file.equals(showing)) {
               art.cfM(new ArtworkSpot(ART_SIZE, loaded, file, chosen -> useArtwork(file, chosen),
                     own ? () -> removeArtwork(file) : null));
            }
         });
      });
   }

   /** The project's own artwork taken away (off the UI thread); a folder's shared image shows, if any. */
   private void removeArtwork(File project) {
      ProjectPreview.background(() -> {
         Artwork.remove(project);
         ProjectPreview.ui(() -> {
            if (project.equals(showing)) {
               artwork(project);
            }
         });
      });
   }

   /** An image chosen or dropped for the project: copied beside it (off the UI thread), then shown. */
   private void useArtwork(File project, File image) {
      ProjectPreview.background(() -> {
         if (Artwork.use(image, project)) {
            ProjectPreview.ui(() -> {
               if (project.equals(showing)) {
                  artwork(project);
               }
            });
         }
      });
   }

   /** The project shown was saved since it was read: its band again, from the file as it now is. */
   private void refreshBand(File file) {
      ProjectPreview.background(() -> {
         ProjectInfo info = ProjectInfo.read(file);
         int[] colours = coloursOf(info);
         ProjectPreview.ui(() -> {
            if (file.equals(showing)) {
               band(file, info, bandNote(info), colours);
            }
         });
      });
   }

   /** The tracks' colours as the project file has them, or null when it gives none. */
   private static int[] coloursOf(ProjectInfo info) {
      return info != null && info.coloured() ? info.trackColours : null;
   }

   /**
    * The list's selection: a project file and the name the list shows (both null for none). Everything the
    * preview needs from the disk is read off the UI thread (the project may be on a disk that has to wake up,
    * or big), then shown at once; the last project stays up meanwhile, and "Reading…" shows only when it
    * takes a while. A click made since lets an older read be.
    */
   void select(File picked, String name) {
      boolean again = picked != null && picked.equals(this.picked) && cardsFor != null;
      this.picked = picked;
      Notes.soon();                                                    // the last project's note, written now
      Player.stop();                                                   // the last project's preview
      int click = ++clicks;
      if (again) {                                                     // the list selected the project shown again
         note("the same project selected again: its notes and tasks kept as they are");   // (it was rebuilt,
      } else {                                                         // say): read again, the notes being typed and
         showing = null;                                               // the tasks left as they are (show)
         displays("", "", -1);                                         // not beside the next project's name
      }                                                                // (the last project's artwork, read late, let be)
      if (picked == null) {
         shownClick = click;
         message(null, EMPTY);
         return;
      }
      String title = name != null && !name.isEmpty() ? name : stem(picked);
      Recorder.later(150, () -> {
         if (!again && click == clicks && shownClick != click) {
            message(title, "Reading…");                                // a slow disk, or a big project not read before
         }
      });
      ProjectPreview.files(() -> prepare(click, picked, title));
   }

   /**
    * Off the UI thread: the project file behind what was clicked, whether it is there, and its info (from
    * the cache, or read by the reader, which reads one project at a time).
    */
   private void prepare(int click, File picked, String title) {
      if (click != clicks) {
         return;                                                       // clicked away already
      }
      try {
         File file = projectOf(picked);                                // for a template: the project in it
         if (file == null) {
            if (UNKNOWN.add(picked.getPath())) {
               ProjectPreview.log("no preview for " + picked + (picked.isDirectory() ? " (a folder)" : ""), null);
            }
            answer(click, title, "No preview for this kind of file.");
         } else if (!file.isFile()) {
            answer(click, title, "The file isn't there any more.");
         } else if (ProjectInfo.isCached(file)) {
            ready(click, file, title, ProjectInfo.cached(file));
         } else {
            ProjectPreview.background(() -> {
               if (click != clicks) {
                  return;
               }
               try {
                  ready(click, file, title, ProjectInfo.read(file));
               } catch (Throwable t) {
                  ProjectPreview.once("reading the clicked project", t);
                  answer(click, title, "This project can't be read.");
               }
            });
         }
      } catch (Throwable t) {
         ProjectPreview.once("preparing the clicked project", t);
         answer(click, title, "This project can't be read.");
      }
   }

   /** Off the UI thread: the project's notes and tasks, then all of it shown on the UI thread. */
   private void ready(int click, File file, String title, ProjectInfo info) {
      String notes = info == null ? "" : Notes.read(file);
      String tasks = info == null ? "" : Tasks.text(file);
      int rating = info == null ? -1 : Rating.read(file);
      int[] colours = coloursOf(info);
      ProjectPreview.ui(() -> {
         if (click != clicks) {
            return;
         }
         shownClick = click;
         showing = file;
         show(file, title, info, notes, tasks, colours, rating);
      });
   }

   /**
    * The info line's title (the project's name, as Bitwig made it) with a magnifier beside it that shows the
    * project in Finder (Explorer, the file manager), and the tempo and key under it; for the hook on the info
    * line (see ProjectPreviewHooks.infoTitle). Bitwig makes a new title each time it fills the info line; the
    * newest one's spot shows the tempo and key.
    */
   dve titleRow(dve title) {
      try {
         if (title instanceof dut name) {
            efu font = theme().Ai().cfM("Alert Bold");                 // 15 pt bold (the tempo's "Menu" is 13 pt):
                                                                       // the name stands out; fits the 20 px row
            if (font != null) {
               name.MRY(font);                                         // sets it (duu.MRY(efu)); dut.cfM(efu) is
                                                                       // only Bitwig's "font changed" call
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("the name's font", t);
      }
      dAa reveal = dAa.mtS();
      reveal.TMF("search.svg");                                        // Bitwig's magnifier (its search field's)
      reveal.Hnt(this::revealShown);
      reveal.tp2(ICON_HOVER);                                          // an icon button: no button background
      dWb name = dWb.IwV(4);                                           // a row: the name, the magnifier, each centred
      name.HL(new Middle(title, Display.HEIGHT));                      // ... in the display's height
      name.HL(new Middle(new Box(reveal, 16, 16), Display.HEIGHT));   // the whole icon (a smaller box cuts it off)
      name.JJY();
      dnI spot = dnI.meo();
      dWb block = dWb.UNj(3);                                          // a column: those, the tempo and key and the
                                                                       // stars under them
      block.HL(name);
      block.HL(spot);
      displaySpot = spot;
      displays(shownTempo, shownKey, shownRating);
      return block;
   }

   /**
    * A new footer for the info line Bitwig is about to fill: empty spots for its modified date and path,
    * which the info line's hooks hand over as Bitwig makes them (each widget is added once, to its spot).
    */
   void footerClear() {
      try {
         footerDate = dnI.meo();
         footerPath = dnI.meo();
         footerReveal = dnI.meo();
         dWb row = dWb.IwV(0);                                         // a row: the date, the path, the magnifier
         row.HL(new Middle(footerDate, FOOTER_HEIGHT));
         row.Hnt(12);
         row.cfM(new Middle(new Fit(footerPath), FOOTER_HEIGHT), 1.0f); // as wide as the path, or as there is room
         row.Hnt(5);
         row.HL(new Middle(footerReveal, FOOTER_HEIGHT));              // right after the path's end
         row.JJY();                                                    // the rest of the width
         footer.cfM(row);
      } catch (Throwable t) {
         footerDate = null;
         footerPath = null;
         footerReveal = null;
         ProjectPreview.once("the footer", t);
      }
   }

   /** Bitwig's "modified …" line, in the footer; false if there is no footer to take it (Bitwig adds it). */
   boolean footerModified(dve line) {
      if (footerDate == null || line == null) {
         return false;
      }
      footerDate.cfM(line);
      return true;
   }

   /** Bitwig's path line (one line, cut with "…" when too long), in the footer; false if there is none. */
   boolean footerPath(dve line) {
      if (footerPath == null || line == null) {
         return false;
      }
      footerPath.cfM(line);
      try {
         if (footerReveal != null) {
            dAa reveal = dAa.mtS();
            reveal.TMF("search.svg");                                  // the magnifier, as beside the name
            reveal.Hnt(this::revealShown);
            reveal.tp2(ICON_HOVER);
            footerReveal.cfM(new Box(reveal, 16, 16));                 // the whole icon (a smaller box cuts it off)
         }
      } catch (Throwable t) {
         ProjectPreview.once("the footer's magnifier", t);
      }
      return true;
   }

   /** The project shown, selected in Finder (Explorer, or its folder in the file manager); off the UI thread. */
   private void revealShown() {
      try {
         File file = showing;
         if (file != null) {
            ProjectPreview.background(() -> reveal(file));
         }
      } catch (Throwable t) {
         ProjectPreview.once("showing the project in Finder", t);
      }
   }

   private static void reveal(File file) {
      try {
         String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
         List<String> command;
         if (os.contains("mac")) {
            command = List.of("open", "-R", file.getAbsolutePath());
         } else if (os.contains("win")) {
            command = List.of("explorer.exe", "/select,", file.getAbsolutePath());
         } else {
            command = List.of("xdg-open", file.getAbsoluteFile().getParent());
         }
         launch(command);
      } catch (Throwable t) {
         ProjectPreview.once("opening Finder at the project", t);
      }
   }

   /**
    * A folder opened in Finder (Explorer, the file manager), showing what is in it: the takes' folder (the
    * MASTER RECORDINGS card's magnifier, dev.24). Run off the UI thread.
    */
   static void openFolder(File folder) {
      try {
         if (!folder.isDirectory()) {
            return;                                                    // gone since the takes were listed
         }
         String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
         String path = folder.getAbsolutePath();
         launch(os.contains("mac") ? List.of("open", path)
               : os.contains("win") ? List.of("explorer.exe", path) : List.of("xdg-open", path));
      } catch (Throwable t) {
         ProjectPreview.once("opening Finder at the master recordings", t);
      }
   }

   private static void launch(List<String> command) throws java.io.IOException {
      Process shown = new ProcessBuilder(command).redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
      shown.getOutputStream().close();                                 // no input (its pipe freed now, not at GC)
   }

   /**
    * Under the project's name: the tempo ("127.00") and key ("E minor pentatonic") in one display ("" for
    * none), and the project's stars under it (0 to 5; -1 for no stars, while there is no project shown).
    */
   private void displays(String tempo, String key, int rating) {
      shownTempo = tempo == null ? "" : tempo;
      shownKey = key == null ? "" : key;
      shownRating = rating;
      try {
         if (displaySpot == null) {
            return;
         }
         dWb column = dWb.UNj(3);                                      // a column: the display, the stars
         if (!shownTempo.isEmpty() || !shownKey.isEmpty()) {
            column.HL(new Display(shownTempo, shownKey));              // one display: the tempo, then the key
         }
         List<dAa> stars = new ArrayList<>();
         if (shownRating >= 0) {
            dWb row = dWb.IwV(0);                                      // a row: five stars
            for (int i = 1; i <= 5; i++) {
               int n = i;
               dAa star = dAa.mtS();
               star.TMF(i <= shownRating ? "favorite_on.svg" : "favorite_off.svg");   // the browser's own stars
               star.Hnt(() -> rate(n));
               star.tp2(ICON_HOVER);                                   // an icon button: no button background
               stars.add(star);
               row.HL(new Box(star, STAR_SIZE, STAR_SIZE));
            }
            row.JJY();
            column.HL(row);
         }
         displaySpot.cfM(column);
         eff colours = theme().BAa();                                  // tinted once shown, as the takes' stars
         eeY on = colours.cfM("Accent (default)");
         eeY off = colours.x3t();                                      // Medium Light Text: an empty star shows
         if (off == null) {                                            // (dev.24; Subtle Light Text, the takes'
            off = colours.Dah();                                       // unstarred grey, was too dark here)
         }
         for (int i = 0; i < stars.size(); i++) {
            stars.get(i).VpW().setValue(i < shownRating && on != null ? on : off);   // icon_color_style
         }
      } catch (Throwable t) {
         ProjectPreview.once("the tempo, key and stars under the name", t);
      }
   }

   /** A star clicked: the project rated so (the star it has already: no stars), saved beside it. */
   private void rate(int stars) {
      try {
         File file = showing;
         if (file == null || shownRating < 0) {
            return;
         }
         int rating = stars == shownRating ? 0 : stars;
         Rating.write(file, rating);
         displays(shownTempo, shownKey, rating);
      } catch (Throwable t) {
         ProjectPreview.once("rating the project", t);
      }
   }

   /** A message in place of the preview, for that click (if it is still the last). */
   private void answer(int click, String title, String text) {
      ProjectPreview.ui(() -> {
         if (click == clicks) {
            shownClick = click;
            message(title, text);
         }
      });
   }

   // ------------------------------------------------------------------ content

   private void message(String title, String text) {
      cardsFor = null;                                                 // the notes and tasks cards go
      carry = null;
      band(null, null, title == null ? "Click a project to see its arrangement." : "", null);
      art.cfM(small(""));
      displays("", "", -1);
      facts.cfM(text(text));
      tasksSpot.cfM(small(""));
      side.cfM(small(""));
   }

   /**
    * What the band says when it has no lanes: nothing (a project that can't be read), that the arranger is
    * empty, or, for a project saved by a Bitwig older than 4 (whose arranger the reader can't find), to save
    * it in Bitwig 6.
    */
   private static String bandNote(ProjectInfo info) {
      if (info == null || !info.documentRead) {
         return "";
      }
      return info.arrangerReadable() ? "No clips in the arranger."
            : "Open this project and save it in Bitwig 6 to see its arrangement.";
   }

   /** The project as read (its track colours from its file): its notes and tasks were read with it (off the UI thread). */
   private void show(File file, String title, ProjectInfo info, String notes, String tasks, int[] colours, int rating) {
      band(file, info, bandNote(info), colours);
      if (info == null) {
         cardsFor = null;
         carry = null;
         art.cfM(small(""));
         displays("", "", -1);
         facts.cfM(text("This project can't be read."));
         tasksSpot.cfM(small(""));
         side.cfM(small(""));
         return;
      }
      artwork(file);

      displays(info.tempoDisplay(), info.keyName(), rating);           // under the name, as Bitwig's transport
      if (!file.equals(cardsFor)) {                                    // the same project again: the notes and
                                                                       // tasks cards it has are kept (typing goes on)
         Carry.Pair pair = new Carry.Pair(() -> file);                 // Copy / Paste Notes, Tasks and Artwork,
         pair.artworkChanged = () -> {                                 // in both cards' menus
            if (file.equals(showing)) {
               artwork(file);
            }
         };
         dve tasksCard = TasksCard.card(() -> file, SHARED_WIDTH, -1, tasks, pair);   // each as wide as its share
         dve notesCard = NotesEditor.card(() -> file, SHARED_WIDTH, -1, notes, text -> {   // of the row, as tall
            if (tasksCard instanceof TasksCard card) {                  // Make Task: the selected notes, as
               card.addTasks(Tasks.fromText(text));                     // tasks
            }
         }, pair);
         disposedWhenReplaced(tasksCard);
         disposedWhenReplaced(notesCard);
         facts.cfM(notesCard);
         tasksSpot.cfM(tasksCard);
         cardsFor = file;
         carry = pair;
      }
      dve takes = new TakesCard(file, TAKES_WIDTH, CARDS_HEIGHT);       // the folder's takes, at the right
      disposedWhenReplaced(takes);
      side.cfM(takes);
   }

   /**
    * A widget Bitwig disposes as it takes it out of where it is (dve.MYI(true): dve.Hnt(dve) then calls its
    * iy_, which disposes its children too). A widget that isn't disposed stays registered where Bitwig
    * keeps track of it: a scroll view (dTA, in the notes editor, the tasks list, the add field, the takes
    * list) registers itself with its scroll positions, which Bitwig keeps in a static map (dTa) until they
    * are disposed. A card swapped out undisposed was kept, whole, for as long as Bitwig ran: one of each
    * per project clicked (dev.14). Bitwig's own widgets are disposed so as they go.
    */
   static void disposedWhenReplaced(dve widget) {
      try {
         widget.MYI(true);
      } catch (Throwable t) {
         ProjectPreview.once("a card, disposed when it is replaced", t);
      }
   }

   /** A line in Bitwig's log of what the preview did (to see what happened when something looks wrong). */
   static void note(String what) {
      if (noted < 100) {                                               // the first ones of a run are enough
         noted++;
         ProjectPreview.log(what, null);
      }
   }

   /**
    * The arrangement's extent: "224 bars · 7:28" from the start, or "bars 681–1161 · 8:00" when it starts
    * later; the time at the project tempo (tempo changes are not counted).
    */
   private static String arrangementText(ProjectInfo info) {
      double start = info.arrangementStart, end = info.arrangementEnd;
      long firstBar = Math.round(Math.floor(start / 4)) + 1;
      long lastBar = Math.round(Math.ceil(end / 4));
      String bars = start < 4 ? lastBar + " bars" : "bars " + firstBar + "–" + lastBar;
      if (Double.isNaN(info.tempo) || info.tempo <= 0) {
         return bars;
      }
      long seconds = Math.round((end - start) * 60 / info.tempo);
      return bars + "  ·  " + seconds / 60 + ":" + String.format(Locale.ROOT, "%02d", seconds % 60);
   }

   /** The launcher's extent: "57 clips in 12 of 148 scenes" ("in 12 scenes" when all have clips). */
   private static String launcherText(ProjectInfo info) {
      int used = info.usedScenes().length;
      return count(info.launcherClips(), "clip") + " in "
            + (used < info.sceneCount ? used + " of " + count(info.sceneCount, "scene") : count(used, "scene"));
   }

   private static String count(int n, String what) {
      return n + " " + what + (n == 1 ? "" : "s");
   }

   // ------------------------------------------------------------------ text styles (the file-info pane's)

   static eiH theme() {
      return CHR.Grk().FFu();                                          // the application's current theme
   }

   /** A section label: upper case, the theme's small label font. */
   static dut label(String label) {
      dut text = dut.TtY(label.toUpperCase(Locale.ROOT));
      text.cfM(theme().Ai().tp2());                                   // the file-info pane's label font
      return text;
   }

   /** The file-info pane's value colour (the tasks' text, and the notes'). */
   static eeY valueColour() {
      return theme().BAa().x3t();
   }

   /** Ordinary text in the theme's text colour, cut with an ellipsis when too long. */
   static duY text(String s) {
      duY text = duY.MIO(s);
      text.Hnt((ejt) theme().BAa().x3t());                             // the file-info pane's value colour
      text.MRY(duw.FzB);
      return text;
   }

   /** Secondary text, as the Dashboard's info line shows the date. */
   /** A value's text in the dim colour (a task that is done). */
   static duY dimText(String s) {
      duY text = duY.MIO(s);
      text.Hnt((ejt) theme().BAa().Dah());
      text.MRY(duw.FzB);
      return text;
   }

   /**
    * Secondary text that wraps onto as many lines as it needs (the info line's path): Bitwig's multi-line
    * label, as the Dashboard shows a project's description, which breaks its lines between words.
    */
   static ecl wrapped(String s) {
      return wrapped(s, dimColour());                                  // the info line's grey
   }

   /** Text that wraps onto as many lines as it needs, between words, in a theme colour (a long task). */
   static ecl wrapped(String s, eeY colour) {
      ecl text = ecl.MRY(s);
      text.cfM(colour);
      return text;
   }

   /** The info line's grey: secondary text, and a task that is done. */
   static eeY dimColour() {
      return theme().BAa().Dah();
   }

   static dut small(String s) {
      dut text = dut.UNj(s);
      text.Hnt((ejt) theme().BAa().Dah());
      return text;
   }

   /** Each path the preview couldn't show, logged once (to see what the list hands over). */
   private static final Set<String> UNKNOWN = ConcurrentHashMap.newKeySet();

   /**
    * The project file behind what the list shows: a .bwproject itself; for a template (a ".bwtemplate"
    * folder, or a file in one), the template.bwproject in it (or its only .bwproject). Null for anything else.
    */
   static File projectOf(File file) {
      if (file.getName().toLowerCase(Locale.ROOT).endsWith(".bwproject")) {
         return file;
      }
      File bundle = file.isDirectory() ? file : file.getParentFile();
      if (bundle == null || !bundle.getName().toLowerCase(Locale.ROOT).endsWith(".bwtemplate")) {
         return null;
      }
      File inner = new File(bundle, "template.bwproject");
      if (inner.isFile()) {
         return inner;
      }
      File[] any = bundle.listFiles((dir, n) -> n.toLowerCase(Locale.ROOT).endsWith(".bwproject"));
      return any != null && any.length == 1 && any[0].isFile() ? any[0] : null;
   }

   private static String stem(File file) {
      String n = file.getName();
      int dot = n.lastIndexOf('.');
      return dot > 0 ? n.substring(0, dot) : n;
   }

   /** The theme's colour of that name for this widget, or null. */
   static iok colour(dve widget, String name) {
      eeY c = widget.jl_().BAa().cfM(name);
      return c == null ? null : c.cfM(widget);
   }

   // ------------------------------------------------------------------ painted parts

   /**
    * One widget in a box of fixed width and, given one, fixed height (below 0: the content's). The box
    * states its own sizes, which a box otherwise takes from its content.
    */
   /**
    * The tempo and key as Bitwig's transport shows them, in one display under the project's name: the tempo
    * ("127.00"), then the key (the root note large, the scale small after it: "E"
    * "Minor Pentatonic"), in Bitwig's display blue ("Accent (hitech)", the transport's) on black ("Grey 0",
    * as the transport's display). Painted; as wide as its text.
    */
   static final class Display extends dWb {
      private static final long HEIGHT = 20;
      private static final long PAD = 6;             // inside the plate, left and right
      private static final long GAP = 4;             // between the root and the scale
      private static final long SEP = 10;            // between the tempo and the key
      private final String tempo;
      private final String root;
      private final String scale;

      Display(String tempo, String key) {
         super();
         FzB(IBe.MRY);
         H_();
         this.tempo = tempo;
         int space = key.indexOf(' ');
         root = space < 0 ? key : key.substring(0, space);
         scale = space < 0 ? "" : words(key.substring(space + 1));
      }

      /** "minor pentatonic" as Bitwig names it: "Minor Pentatonic". */
      private static String words(String s) {
         StringBuilder out = new StringBuilder();
         for (String w : s.split(" ")) {
            if (!w.isEmpty()) {
               out.append(out.length() == 0 ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
            }
         }
         return out.toString();
      }

      private Hpk font(String name) {
         eiH theme = jl_();
         efu f = name == null ? theme.Ai().lYc() : theme.Ai().cfM(name);   // null: the theme's Small font
         if (f == null) {
            f = theme.Ai().tp2();
         }
         return f == null ? null : kI_().cfM(f, this);
      }

      /** The x of each part from the plate's left (tempo, root, scale), and the whole width, in px. */
      private double[] layout(Hpk t, Hpk r, Hpk s, double u) {
         double x = PAD * u;
         double tempoX = x;
         x += tempo.isEmpty() ? 0 : t.cfM(tempo).IwV();
         if (!tempo.isEmpty() && !root.isEmpty()) {
            x += SEP * u;
         }
         double rootX = x;
         x += root.isEmpty() ? 0 : r.cfM(root).IwV();
         if (!scale.isEmpty()) {
            x += GAP * u;
         }
         double scaleX = x;
         x += scale.isEmpty() ? 0 : s.cfM(scale).IwV();
         return new double[] {tempoX, rootX, scaleX, x + PAD * u};
      }

      private tfK size() {
         long width = eLY(PAD * 2 + SEP + 9L * (tempo.length() + root.length() + scale.length())), height = eLY(HEIGHT);
         try {
            Hpk t = font("Menu"), r = t, s = font(null);
            if (t != null && r != null && s != null) {
               width = (long) Math.ceil(layout(t, r, s, eLY(1000L) / 1000.0)[3]);
            }
         } catch (Throwable e) {
            ProjectPreview.once("the display's size", e);
         }
         return new tfK(width, height);
      }

      @Override
      public tfK mL_() {
         return size();
      }

      @Override
      public tfK iH_() {
         return size();
      }

      @Override
      public tfK nj_() {
         return size();
      }

      /** Bitwig's display blue, from this widget's theme or else the application's; null if neither has it. */
      private iok blue() {
         iok c = colour(this, "Accent (hitech)");
         if (c == null) {
            eeY app = theme().BAa().cfM("Accent (hitech)");
            c = app == null ? null : app.cfM(this);
         }
         return c;
      }

      @Override
      public void cfM(SYo g) {
         super.cfM(g);
         try {
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            double w = Sxo(), h = yiX();
            iok plate = colour(this, "Grey 0");                        // black, as the transport's display
            if (plate == null) {
               plate = jl_().BAa().Ai().cfM(this);                     // "Display Background"
            }
            iok text = blue();
            if (text == null) {
               text = jl_().BAa().MYI().cfM(this);
            }
            if (plate != null) {
               xWe.cfM(g, u, 0, 0, w, h, plate, plate, (int) Math.round(3 * u));
            }
            Hpk t = font("Menu"), r = t, s = font(null);                // the tempo and the root alike
            if (t == null || r == null || s == null || text == null) {
               return;
            }
            double[] x = layout(t, r, s, u);
            double base = Math.round((h + r.cfM().cfM() * 0.72) / 2);  // the capitals' middle at the plate's
            if (!tempo.isEmpty()) {
               g.cfM(t);
               g.cfM(x[0], base, tempo, text);
            }
            if (!root.isEmpty()) {
               g.cfM(r);
               g.cfM(x[1], base, root, text);
            }
            if (!scale.isEmpty()) {
               g.cfM(s);
               g.cfM(x[2], base, scale, text);
            }
         } catch (Throwable e) {
            ProjectPreview.once("the display", e);
         }
      }
   }

   /** The preview area's frame: a thin rounded border of a lighter grey, the page's grey inside it. */
   static final class Frame extends dWb {
      Object owner;                                                    // what the frame shows: kept while it lives

      Frame(dve content) {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      @Override
      public void cfM(SYo g) {
         try {
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            iok line = colour(this, "Grey 4");
            if (line == null) {
               line = colour(this, FILL);
            }
            iok page = colour(this, "Grey 2");
            if (line != null && page != null) {
               int radius = (int) Math.round(8 * u);
               xWe.cfM(g, u, 0, 0, Sxo(), yiX(), line, line, radius);  // the border's colour, all over
               xWe.cfM(g, u, u, u, Sxo() - 2 * u, yiX() - 2 * u, page, page,
                     Math.max(0, radius - (int) Math.round(u)));        // ... and the page's, 1 px inside it
            }
         } catch (Throwable t) {
            ProjectPreview.once("the preview's frame", t);
         }
         super.cfM(g);
      }
   }

   /** One widget in a box of fixed size (so a column of them lines up). */
   static final class Box extends dWb {
      private final long width;
      private final long height;

      Box(dve content, long width, long height) {
         super();
         this.width = width;
         this.height = height;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      @Override
      public tfK mL_() {
         return new tfK(eLY(width), eLY(height));
      }

      @Override
      public tfK iH_() {
         return new tfK(eLY(width), eLY(height));
      }

      @Override
      public tfK nj_() {
         return new tfK(eLY(width), eLY(height));
      }
   }

   /**
    * Where a right-click anywhere gives Copy Notes, Tasks and Artwork and Paste them (Carry) for the project
    * shown: the project's line (its artwork, name, tempo, key and stars), as the notes and tasks cards do
    * (Share). Bitwig opens the menu of the deepest widget under the mouse that has one (dve.nVd: the first
    * whose hDc, ja_ unless it says otherwise, is true): off the info line's texts, this. It makes that
    * widget's items (cfM(menu, x, y, event): none here), then, if the widget lets it (jb_, yes here and for
    * texts), asks each widget from it up that has a menu (ja_) for theirs (cfM(menu, event)), this among
    * them; Bitwig's app adds none after (dpN.cfM(menu, event, widget) is empty). The menu shows if it has
    * anything. No menu while no project's cards are up (a message, a project that can't be read).
    */
   static final class MenuArea extends dWb {
      private final Supplier<Carry.Pair> menu;

      MenuArea(dve content, Supplier<Carry.Pair> menu) {
         super();
         this.menu = menu;
         FzB(IBe.MRY);                                                 // a column, the content filling it
         H_();
         HL(content);
      }

      @Override
      public boolean ja_() {                                           // protected in Bitwig; public in the compile jar
         try {
            return has(menu);
         } catch (Throwable t) {
            ProjectPreview.once("the project line's menu", t);
            return false;
         }
      }

      @Override
      public void cfM(dKW items, eoV event) {                          // protected in Bitwig; public in the compile jar
         try {
            add(menu, items);
         } catch (Throwable t) {
            ProjectPreview.once("the project line's menu items", t);
         }
      }

      /** Whether there is a project to copy from or paste into (the cards are up). */
      static boolean has(Supplier<Carry.Pair> menu) {
         try {
            return menu != null && menu.get() != null;
         } catch (Throwable t) {
            ProjectPreview.once("whether there's a Copy and Paste menu", t);
            return false;
         }
      }

      static void add(Supplier<Carry.Pair> menu, dKW items) {
         try {
            Carry.Pair pair = menu == null ? null : menu.get();
            if (pair != null) {
               pair.items(items);
            }
         } catch (Throwable t) {
            ProjectPreview.once("the Copy and Paste menu", t);
         }
      }
   }

   /**
    * One card's share of the cards' row: its least, wanted and greatest widths (logical px) as given, its
    * height fixed; the card fills it. The notes' and the tasks' have Copy and Paste Notes, Tasks and Artwork
    * (menu, as MenuArea): right-clicked anywhere in the card, its own items first (the notes' Make Task and
    * bullets, the add field's Cut, Copy and Paste), as Bitwig goes up from the widget under the mouse.
    */
   static final class Share extends dWb {
      private final long least;
      private final long wanted;
      private final long greatest;                  // Long.MAX_VALUE: no limit
      private final long height;
      private final Supplier<Carry.Pair> menu;      // the project's Copy and Paste (null: no menu)

      Share(dve content, long least, long wanted, long greatest, long height) {
         this(content, least, wanted, greatest, height, null);
      }

      Share(dve content, long least, long wanted, long greatest, long height, Supplier<Carry.Pair> menu) {
         super();
         this.least = least;
         this.wanted = wanted;
         this.greatest = greatest;
         this.height = height;
         this.menu = menu;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      @Override
      public boolean ja_() {                                           // protected in Bitwig; public in the compile jar
         try {
            return MenuArea.has(menu);
         } catch (Throwable t) {
            ProjectPreview.once("a card's menu", t);
            return false;
         }
      }

      @Override
      public void cfM(dKW items, eoV event) {                          // protected in Bitwig; public in the compile jar
         try {
            MenuArea.add(menu, items);
         } catch (Throwable t) {
            ProjectPreview.once("a card's menu items", t);
         }
      }

      @Override
      public tfK mL_() {
         return new tfK(eLY(least), eLY(height));
      }

      @Override
      public tfK iH_() {
         return new tfK(eLY(wanted), eLY(height));
      }

      @Override
      public tfK nj_() {
         return new tfK(greatest == Long.MAX_VALUE ? Long.MAX_VALUE : eLY(greatest), eLY(height));
      }
   }

   static final class Slot extends dWb {
      private final long fixedWidth;
      private final long fixedHeight;
      private final boolean grows;                   // the height at least fixedHeight, more if the content asks

      Slot(dve content, long width, long height) {
         this(content, width, height, false);
      }

      Slot(dve content, long width, long height, boolean grows) {
         super();
         fixedWidth = width;
         fixedHeight = height;
         this.grows = grows;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      @Override
      public tfK mL_() {
         return fixed(super.mL_(), 0);
      }

      @Override
      public tfK iH_() {
         return fixed(super.iH_(), eLY(fixedWidth));
      }

      @Override
      public tfK nj_() {
         return fixed(super.nj_(), eLY(fixedWidth));
      }

      private tfK fixed(tfK content, long width) {
         if (fixedHeight < 0) {
            return new tfK(width, content.IwV());
         }
         long height = eLY(fixedHeight);
         if (grows) {
            height = Math.max(height, super.iH_().IwV());              // the content's own height, if more
         }
         return new tfK(width, height);
      }
   }

   /**
    * One widget at its own width, centred in a fixed height (the name and the magnifier, side by side, each
    * centred in the display's height).
    */
   /**
    * A widget as wide as it wants to be and no wider (its greatest width is its wanted one), and narrower when
    * there isn't the room (its least is 0). Weighted in a row it takes the room up to its own width, and the
    * widgets after it follow straight on: the footer's path (Bitwig's label, cut with "…" when narrower) with
    * the magnifier at its end.
    */
   static final class Fit extends dWb {
      Fit(dve content) {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      @Override
      public tfK mL_() {
         try {
            return new tfK(0, super.mL_().IwV());
         } catch (Throwable t) {
            ProjectPreview.once("a fitted widget's least size", t);
            return new tfK(0, 0);
         }
      }

      @Override
      public tfK nj_() {
         try {
            return super.iH_();                                       // its wanted size, and no more
         } catch (Throwable t) {
            ProjectPreview.once("a fitted widget's greatest size", t);
            return new tfK(0, 0);
         }
      }
   }

   static final class Middle extends dWb {
      private final long tall;

      Middle(dve content, long height) {
         super();
         tall = height;
         FzB(IBe.MRY);                                                 // a column: room above, the widget, room below
         H_();
         JJY();
         HL(content);
         JJY();
      }

      @Override
      public tfK mL_() {
         return new tfK(super.mL_().FzB(), eLY(tall));
      }

      @Override
      public tfK iH_() {
         return new tfK(super.iH_().FzB(), eLY(tall));
      }

      @Override
      public tfK nj_() {
         return new tfK(super.iH_().FzB(), eLY(tall));                 // no wider than the widget
      }
   }

   /**
    * One of the band's tabs, at the band's top left: its name in the label font, as wide as the name. The tab
    * shown is bright with the accent under it; another is grey, brighter under the mouse, and takes a click
    * through a button under the name that draws nothing (Bitwig's checkbox_off.svg, as the tasks' tickboxes;
    * a text button would be a framed button, stretched across the row). With no clips it stays grey and
    * takes no click.
    */
   static final class Tab extends dWb {
      private static final String HOVER = "Hover Icon button (brighter)";
      private static final long HEIGHT = 18;
      private static final long UNDER = 3;           // from the names' baseline to the accent line
      private static final long LINE = 2;            // the accent line's thickness
      private final String name;
      private final boolean shown;
      private final boolean clickable;
      private boolean over;                          // the mouse is over it

      Tab(String name, boolean shown, Runnable click) {
         super();
         this.name = name.toUpperCase(Locale.ROOT);
         this.shown = shown;
         this.clickable = click != null;
         FzB(IBe.MRY);                                                 // a column: the button, filling it
         H_();
         if (click != null) {
            dAa button = dAa.mtS();
            button.TMF("checkbox_off.svg");                            // draws nothing: the name is ours
            button.Hnt(click);
            button.tp2(HOVER);                                         // an icon button: no button background
            HL(button);
         }
      }

      /** The label font at this widget's scale; null before it is on the page. */
      private Hpk font() {
         efu label = jl_().Ai().tp2();                                  // the file-info pane's label font
         return label == null ? null : kI_().cfM(label, this);
      }

      private tfK size() {
         long width = eLY(8L * name.length()), height = eLY(HEIGHT);   // until the font can be asked
         try {
            Hpk font = font();
            if (font != null) {
               width = (long) Math.ceil(font.cfM(name).IwV()) + eLY(1L);
               height = Math.max(height, (long) Math.ceil(font.cfM().cfM()) + eLY(2L + UNDER + LINE + 1L));
            }
         } catch (Throwable t) {
            ProjectPreview.once("a tab's size", t);
         }
         return new tfK(width, height);
      }

      @Override
      public tfK mL_() {
         return size();
      }

      @Override
      public tfK iH_() {
         return size();
      }

      @Override
      public tfK nj_() {
         return size();                                                // never stretched across the row
      }

      @Override
      public void cfM(SYo g) {
         super.cfM(g);                                                 // the button, under the name
         try {
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            Hpk font = font();
            iok grey = jl_().BAa().Dah().cfM(this);                    // the info line's grey
            if (font == null || grey == null) {
               return;
            }
            iok bright = grey.cfM(new iok(0xFFFFFFFF), 0.6f);
            double base = Math.round(font.cfM().cfM() + 2 * u);        // the baseline, under the ascent
            g.cfM(font);
            g.cfM(0, base, name, shown || clickable && over ? bright : grey);
            if (shown) {
               eeY accent = jl_().BAa().cfM("Accent (default)");
               iok line = accent == null ? bright : accent.cfM(this);
               xWe.cfM(g, u, 0, base + UNDER * u, Sxo(), LINE * u, line, line, 0);
            }
         } catch (Throwable t) {
            ProjectPreview.once("a tab", t);
         }
      }

      /** Bitwig sends the mouse's entering and leaving (dJJ, dJL) only to a widget that asks for them. */
      @Override
      public boolean iD_() {
         return clickable;
      }

      @Override
      public void cfM(dJJ entered) {                                    // protected in Bitwig; public in the compile jar
         super.cfM(entered);
         light(true);
      }

      @Override
      public void cfM(dJL left) {
         super.cfM(left);
         light(false);
      }

      private void light(boolean on) {
         try {
            over = on;
            jbi();                                                     // drawn again
         } catch (Throwable t) {
            ProjectPreview.once("a tab's hover", t);
         }
      }
   }

   /**
    * The arranger at a glance, across the page: on a dark canvas one thin lane per track that has arranger
    * clips (in the track list's order), its clips as blocks; the cue markers as accent lines with their
    * names above; bar numbers below. Or the launcher, two ways: Launcher (Arrange) as Bitwig's Arranger has it (a
    * row per track with launcher clips, a column per scene with clips, names above, numbers below), or
    * Launcher (Mix) as its Mix view has it (a column per track, a row per scene, numbers and names at the left);
    * empty scenes are left out. Everything is painted here. It has no children, so it states its own sizes:
    * a fixed height (Launcher (Mix)'s grows with its scenes), any width (a box's sizes otherwise come only from
    * its content).
    */
   static final class Band extends dWb {
      private static final long HEIGHT = 160;        // the arrangement's and Launcher (Arrange)'s (was 124: 30% deeper)
      private static final long NAMES = 14;          // the cue names' row
      private static final long RULER = 14;          // the bar numbers' row
      private static final long SCENE = 12;          // a launcher row, wanted: as tall as its label
      private static final long TALLEST = 372;       // Launcher (Mix)'s band, at the most (3 × the old 124)
      private final File file;                       // the project (null: nothing to show)
      private final ProjectInfo info;                // null: nothing to show
      private final String note;                     // shown when there are no lanes
      private final boolean launcher;                // the launcher's view, not the arrangement's
      private final int[] trackColours;              // each track's colour (0: none), or null
      private final boolean vertical;                // the launcher as the Mix view has it (Launcher (Mix))
      private final long height;                     // HEIGHT, or Launcher (Mix)'s (see launcherHeight)
      private final java.util.function.Consumer<File> stale;   // told when the file was saved since
      private boolean staleTold;
      private long lookedAt;                          // when the file was last looked at
      private boolean looking;                        // a look at the disk is under way, off the UI thread

      /** The colours as read from the project file, or null. */
      Band(File file, ProjectInfo info, String note, int[] colours, boolean launcher, boolean vertical,
           java.util.function.Consumer<File> stale) {
         super();
         this.file = file;
         this.stale = stale;
         this.info = info;
         this.note = note == null ? "" : note;
         this.launcher = launcher;
         this.trackColours = colours;
         this.vertical = launcher && vertical;
         this.height = this.vertical ? launcherHeight(info) : HEIGHT;
         FzB(IBe.cfM);
         H_();
      }

      /**
       * The launcher's height: a row of SCENE for each scene with clips, at least the arrangement's height and
       * at most TALLEST (the rows thin out past that).
       */
      private static long launcherHeight(ProjectInfo info) {
         int rows = info == null ? 0 : info.usedScenes().length;
         return Math.max(HEIGHT, Math.min(TALLEST, rows * SCENE + 8));
      }

      @Override
      public tfK mL_() {                                            // the smallest size
         return new tfK(0, eLY(height));
      }

      @Override
      public tfK iH_() {                                            // the preferred size
         return new tfK(eLY(WIDTH), eLY(height));
      }

      @Override
      public tfK nj_() {                                            // the largest size
         return new tfK(Long.MAX_VALUE, eLY(height));
      }

      @Override
      public void cfM(SYo g) {
         try {
            paint(g);
         } catch (Throwable t) {
            ProjectPreview.once("arrangement paint", t);
         }
         super.cfM(g);
      }

      /**
       * At most once a second, as the band is drawn: if the project was saved since it was read, the panel
       * reads it again (a new band, with its colours as saved). The disk is looked at off the UI thread.
       */
      private void look() {
         long now = System.nanoTime();
         if (file == null || info == null || stale == null || staleTold || looking
               || now - lookedAt < 1_000_000_000L) {
            return;
         }
         lookedAt = now;
         looking = true;
         ProjectPreview.files(() -> {
            boolean saved = false;
            try {
               saved = info.modified > 0 && file.lastModified() > info.modified;
            } finally {
               boolean savedSince = saved;
               if (!ProjectPreview.ui(() -> looked(savedSince))) {
                  looking = false;
               }
            }
         });
      }

      /** On the UI thread, after a look at the disk. */
      private void looked(boolean savedSince) {
         looking = false;
         if (savedSince && !staleTold) {
            staleTold = true;
            stale.accept(file);                                        // a new band, from the file as it now is
         }
      }

      private void paint(SYo g) {
         double u = g.cfM(1000L) / 1000.0;                             // one pixel at the drawing's scale
         double w = Sxo(), h = yiX();
         eff colours = jl_().BAa();
         iok canvas = colour(this, "Grey 1");
         iok block = colour(this, "Grey 6");
         iok grid = colour(this, "Grey 2");
         if (canvas == null || block == null || grid == null) {
            return;
         }
         eeY accent = colours.cfM("Accent (default)");
         iok marker = accent == null ? block : accent.cfM(this);
         iok text = colours.Dah().cfM(this);
         Hpk font = smallFont();
         double ascent = font == null ? 0 : font.cfM().cfM();
         if (font != null) {
            g.cfM(font);
         }
         if (launcher && vertical) {
            paintLauncherV(g, u, w, h, canvas, block, grid, text, font, ascent);
            return;
         }
         if (launcher) {
            paintLauncherH(g, u, w, h, canvas, block, grid, text, font, ascent);
            return;
         }

         boolean lanes = info != null && !info.lanes.isEmpty() && info.arrangementEnd > info.arrangementStart;
         double names = lanes && !info.cues.isEmpty() ? NAMES * u : 0;
         double top = names, bottom = h - RULER * u;                   // the canvas
         xWe.cfM(g, u, 0, top, w, bottom - top, canvas, canvas, (int) Math.round(3 * u));
         if (!lanes) {
            if (font != null && !note.isEmpty()) {
               double tw = font.cfM(note).IwV();
               g.cfM((w - tw) / 2, top + (bottom - top) / 2 + ascent / 2, note, text);
            }
            return;
         }

         double start = info.arrangementStart, end = info.arrangementEnd, span = end - start;
         double barPx = w / (span / 4);                                // one bar's width
         long step = 1;
         while (step * barPx < 56 * u && step < 1 << 16) {
            step *= 2;                                                 // bar numbers at least 56 px apart
         }
         long firstBar = (long) Math.floor(start / 4);
         int labels = 0;                                               // a few dozen at most: never more than 1000
         for (long bar = (firstBar + step - 1) / step * step; bar * 4 <= end && labels < 1000; bar += step, labels++) {
            double x = (bar * 4 - start) / span * w;
            if (x < 0 || x > w) {
               continue;
            }
            xWe.cfM(g, u, x, top, u, bottom - top, grid, grid, 0);     // a faint grid line
            if (font != null) {
               String number = String.valueOf(bar + 1);
               double tw = font.cfM(number).IwV();
               g.cfM(Math.min(x + 2 * u, w - tw), bottom + 2 * u + ascent, number, text);
            }
         }

         look();
         int n = info.lanes.size();
         double area = bottom - top - 8 * u;
         double lane = Math.max(2 * u, Math.min(12 * u, Math.floor(area / n / u) * u - u));
         double y = top + 4 * u;
         for (int index = 0; index < n; index++) {
            double[] clips = info.lanes.get(index);
            if (y + lane > bottom - 2 * u) {
               break;                                                  // more lanes than room: the rest are left out
            }
            iok fill = fill(info.laneTracks, index, block);
            for (int i = 0; i + 1 < clips.length; i += 2) {
               double x0 = (clips[i] - start) / span * w;
               double x1 = (clips[i] + clips[i + 1] - start) / span * w;
               double cw = Math.max(u, x1 - x0 - u);                   // a pixel's gap between clips
               xWe.cfM(g, u, x0, y, cw, lane, fill, fill, (int) Math.round(u));
            }
            y += lane + u;
         }

         iok dim = canvas.cfM(marker, 0.45f);                          // the accent, mixed into the canvas
         double free = 0;                                              // where the next name may start
         for (ProjectInfo.Cue cue : info.cues) {
            double x = Math.max(0, Math.min(w - u, (cue.position - start) / span * w));
            xWe.cfM(g, u, x, top, u, bottom - top, dim, dim, 0);       // faint through the lanes
            xWe.cfM(g, u, x, top - 3 * u, u, 6 * u, marker, marker, 0);   // bright where it meets the names
            if (font != null && !cue.name.isEmpty() && x >= free) {
               double tw = font.cfM(cue.name).IwV();
               double tx = Math.min(x + 3 * u, w - tw);
               if (tx >= free) {
                  g.cfM(tx, ascent + u, cue.name, text);
                  free = tx + tw + 8 * u;
               }
            }
         }
      }

      /** A row's colour: its track's (rows' tracks counted as for the colours), or grey. */
      private iok fill(int[] tracks, int index, iok grey) {
         int track = index < tracks.length ? tracks[index] : -1;
         if (trackColours != null && track >= 0 && track < trackColours.length && trackColours[track] != 0) {
            return new iok(trackColours[track] | 0xFF000000);
         }
         return grey;
      }

      /**
       * Launcher (Arrange), the launcher as Bitwig's Arranger has it: a column per scene that has a clip (empty
       * scenes left out; each keeps its number), at most 72 px wide, from the left, on a canvas only as wide
       * as the columns; a row per track with launcher clips, a block for each clip; the scenes' names above,
       * their numbers below.
       */
      private void paintLauncherH(SYo g, double u, double w, double h, iok canvas, iok block, iok grid, iok text,
                                  Hpk font, double ascent) {
         int[] used = info == null ? new int[0] : info.usedScenes();
         int columns = used.length;
         Map<Integer, Integer> column = new HashMap<>();
         boolean named = false;
         for (int c = 0; c < columns; c++) {
            column.put(used[c], c);
            named |= used[c] < info.scenes.size() && !info.scenes.get(used[c]).isEmpty();
         }
         double names = columns > 0 && named ? NAMES * u : 0;
         double top = names, bottom = h - RULER * u;                   // the canvas
         if (columns == 0) {
            xWe.cfM(g, u, 0, top, w, bottom - top, canvas, canvas, (int) Math.round(3 * u));
            if (font != null && !note.isEmpty()) {
               double tw = font.cfM(note).IwV();
               g.cfM((w - tw) / 2, top + (bottom - top) / 2 + ascent / 2, note, text);
            }
            return;
         }

         double cell = Math.min(w / columns, 72 * u);                  // a few scenes don't stretch across the page
         double width = Math.min(w, cell * columns);
         xWe.cfM(g, u, 0, top, width, bottom - top, canvas, canvas, (int) Math.round(3 * u));
         long step = 1;
         while (step * cell < 20 * u && step < 1 << 16) {
            step *= 2;                                                 // scene numbers at least 20 px apart
         }
         for (int c = 0; c < columns; c++) {
            double x = c * cell;
            if (c > 0 && cell >= 4 * u) {
               xWe.cfM(g, u, x, top, u, bottom - top, grid, grid, 0);  // a faint line between scenes
            }
            if (font != null && c % step == 0) {
               String number = String.valueOf(used[c] + 1);           // the scene's own number
               double tw = font.cfM(number).IwV();
               double tx = Math.max(0, Math.min(x + (cell - tw) / 2, w - tw));   // under its column
               g.cfM(tx, bottom + 2 * u + ascent, number, text);
            }
         }

         look();
         int n = info.launcher.size();
         double area = bottom - top - 8 * u;
         double lane = Math.max(2 * u, Math.min(12 * u, Math.floor(area / n / u) * u - u));
         double y = top + 4 * u;
         for (int index = 0; index < n; index++) {
            if (y + lane > bottom - 2 * u) {
               break;                                                  // more rows than room: the rest are left out
            }
            iok fill = fill(info.launcherTracks, index, block);
            for (int scene : info.launcher.get(index)) {
               Integer c = column.get(scene);
               if (c != null) {
                  double cw = Math.max(u, cell - 3 * u);               // a gap on each side of the block
                  xWe.cfM(g, u, c * cell + 2 * u, y, cw, lane, fill, fill, (int) Math.round(u));
               }
            }
            y += lane + u;
         }

         if (font != null && named) {
            double free = 0;                                           // where the next name may start
            for (int c = 0; c < columns; c++) {
               String name = used[c] < info.scenes.size() ? info.scenes.get(used[c]) : "";
               if (name.isEmpty()) {
                  continue;
               }
               double tw = font.cfM(name).IwV();
               double tx = Math.max(0, Math.min(c * cell + 2 * u, w - tw));
               if (tx >= free) {
                  g.cfM(tx, ascent + u, name, text);
                  free = tx + tw + 8 * u;
               }
            }
         }
      }

      /**
       * Launcher (Mix), the launcher as Bitwig's Mix view has it: a column per track with launcher clips (in the
       * track list's order), at most 72 px wide, from the left of a canvas only as wide as the columns; a row per scene
       * that has a clip (empty scenes left out; each keeps its number), at most 20 px tall, thinner as there
       * are more than the band has room for; a block for each clip; at the left, each scene's number and name
       * (cut to fit), on every row, or on every second or fourth when the rows are too thin for each.
       */
      private void paintLauncherV(SYo g, double u, double w, double h, iok canvas, iok block, iok grid, iok text,
                                  Hpk font, double ascent) {
         int[] used = info == null ? new int[0] : info.usedScenes();
         int rows = used.length;
         int columns = info == null ? 0 : info.launcher.size();
         if (rows == 0 || columns == 0) {
            xWe.cfM(g, u, 0, 0, w, h, canvas, canvas, (int) Math.round(3 * u));
            if (font != null && !note.isEmpty()) {
               double tw = font.cfM(note).IwV();
               g.cfM((w - tw) / 2, h / 2 + ascent / 2, note, text);
            }
            return;
         }
         Map<Integer, Integer> row = new HashMap<>();
         for (int r = 0; r < rows; r++) {
            row.put(used[r], r);
         }

         double numbers = 0, names = 0;                                // the scenes' column: numbers, names
         if (font != null) {
            for (int scene : used) {
               numbers = Math.max(numbers, font.cfM(String.valueOf(scene + 1)).IwV());
               String name = scene < info.scenes.size() ? info.scenes.get(scene) : "";
               if (!name.isEmpty()) {
                  names = Math.max(names, font.cfM(name).IwV());
               }
            }
         }
         names = Math.min(names, Math.min(140 * u, w / 4));            // longer names are cut
         double labels = numbers + (names > 0 ? 6 * u + names : 0) + 8 * u;   // and a gap before the canvas
         double cell = Math.max(u, Math.min((w - labels) / columns, 72 * u));
         double line = Math.max(u, Math.min(20 * u, Math.floor((h - 8 * u) / rows / u) * u));   // a row, its gap in it
         double gap = line >= 3 * u ? u : 0;
         double height = Math.min(h, line * rows + 8 * u);
         xWe.cfM(g, u, labels, 0, cell * columns, height, canvas, canvas, (int) Math.round(3 * u));
         for (int c = 1; c < columns && cell >= 4 * u; c++) {
            xWe.cfM(g, u, labels + c * cell, 0, u, height, grid, grid, 0);   // a faint line between tracks
         }

         look();
         double cw = Math.max(u, cell - 3 * u);                        // a gap on each side of the block
         for (int c = 0; c < columns; c++) {
            iok fill = fill(info.launcherTracks, c, block);
            for (int scene : info.launcher.get(c)) {
               Integer r = row.get(scene);
               double y = r == null ? h : 4 * u + r * line;
               if (y + line <= h) {                                    // more rows than room: the rest are left out
                  xWe.cfM(g, u, labels + c * cell + 2 * u, y, cw, line - gap, fill, fill, (int) Math.round(u));
               }
            }
         }

         if (font != null) {
            int step = 1;
            while (step * line < 12 * u && step < 1 << 16) {
               step *= 2;                                              // labels at least 12 px apart
            }
            for (int r = 0; r < rows; r += step) {
               double y = 4 * u + r * line;
               if (y + line > h) {
                  break;
               }
               double baseline = y + (line - gap) / 2 + ascent / 2;    // centred on its row
               String number = String.valueOf(used[r] + 1);
               g.cfM(numbers - font.cfM(number).IwV(), baseline, number, text);   // right-aligned
               String name = used[r] < info.scenes.size() ? info.scenes.get(used[r]) : "";
               if (!name.isEmpty() && names > 0) {
                  g.cfM(numbers + 6 * u, baseline, cut(font, name, names), text);
               }
            }
         }
      }

      /** The text, cut to the width with an ellipsis if it is wider. */
      private static String cut(Hpk font, String s, double width) {
         if (font.cfM(s).IwV() <= width) {
            return s;
         }
         int n = s.length();
         while (n > 0 && font.cfM(s.substring(0, n) + "\u2026").IwV() > width) {
            n--;
         }
         return n == 0 ? "" : s.substring(0, n).stripTrailing() + "\u2026";
      }

      /** The theme's small font at this widget's scale; null (no text) when it can't be had. */
      private Hpk smallFont() {
         efu small = jl_().Ai().lYc();                                 // "Small", 9 pt
         if (small == null) {
            ProjectPreview.once("no small font for the band", new IllegalStateException("efx.lYc() is null"));
            return null;
         }
         return kI_().cfM(small, this);
      }
   }


}
