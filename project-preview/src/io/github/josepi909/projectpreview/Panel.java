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
   private static final long TAKES_WIDTH = 232;   // the MASTER RECORDINGS card (and its record bar), at the right
                                                  // (240 until 0.2.0-dev.2: 8 px given to the right margin):
                                                  // fixed, as wide as a take's row needs (its date, a 5-figure
                                                  // length, the star, the scroll bar); wider, it only had a gap in
                                                  // each row (dev.13). A longer name is cut with an ellipsis, and
                                                  // Bitwig's label shows it whole on hover (duY.jHi: z3I(kIh()))
   private static final long FOOTER_HEIGHT = 18;  // the footer's line: the date, path and magnifier centred in it
   private static final long CARDS_HEIGHT = 264;  // dev.33: 264 again (282 in dev.30 to dev.32, for a heading now gone;
                                                  // 300 until 0.2.0-dev.21: "a little smaller", one take fewer):
                                                  // the notes and tasks, and the takes card beside them (tops in
                                                  // line, under the info line): fixed, so the page doesn't jump
   private static final long STRIP_HEIGHT = 100;  // ... folded to a short strip (see Fold): each card's label and
                                                  // its first lines (the notes' first three, two tasks and the
                                                  // add row, the newest take), the height marked in the request
                                                  // (about 92 px): the most the compact view is
   private static final long LEAST_HEIGHT = 70;   // ... and the least a folded row of cards is: a card's label,
                                                  // a line and its edges (0.2.0-dev.8: cards with less in them
                                                  // than the strip's height are only as tall as the fullest)
   /** The page's sections, as its hooks tell them (see ProjectPreviewHooks.section). */
   static final int RECENT = 0;                   // Recent Projects
   static final int NO_LIST = -1;                 // Quick Start and the like: no file list
   static final int ANY_LIST = -2;                // not told: a list, as far as the preview goes
   static final String ICON_HOVER = "Hover Icon button (brighter)";
   private static final String ARROW_FOLDED = "fold_arrow_right.svg";   // Bitwig's chevron, as its browser tree's
   private static final String ARROW_OPEN = "fold_arrow_down.svg";      // and Project Browser's fold arrows
   private static final long STAR_SIZE = 19;   // each of the project's stars, under the tempo and key: the icon's
                                               // own size (favorite_on.svg is 19 x 19; at 14 until dev.18 its
                                               // edges were cut off)
   static final int UNDER_LABEL = 6;            // under the NOTES and TASKS labels: their first lines in line with
                                                // the first take's (the takes card's header row is taller)
   private static final int FRAME_PAD = 10;     // inside the border
   private static final int FRAME_UNDER = 4;    // ... at its bottom, under the footer's line (10 until dev.38)
   private static final int FOOTER_OVER = 8;    // over the footer's line
   private static final int FRAME_MARGIN = 32;  // outside it, at the page's right: as wide as the room left of it
                                                // (the Dashboard's entries start 32 px in), and where Project
                                                // Browser's rows end (6 until 0.2.0-dev.2: "fixing padding in
                                                // project preview on the right", "a few pixels from each box":
                                                // 8 from the takes card, 9 each from the notes and the tasks,
                                                // which share what is left of the row)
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
   private final dnI foldSpot = dnI.meo();      // the fold arrow, at the panel's top right (see Fold)
   private dve cardsRow;                        // the three cards' row: hidden while they are folded away
   private Share notesShare;                    // their shares of it: as tall as the fold has them
   private Share tasksShare;
   private Share takesShare;
   private Boolean arrowFolded;                 // how the arrow shown points (null: none made yet)
   private File takesFor;                       // the project the takes' card is up for (null: none)
   private TakesCard takesCard;                 // ... the card itself (null: none up)
   private boolean takesCompact;                // ... whether that card is the compact one (see compactTakes)
   private TasksCard tasksCard;                 // the tasks card that is up (null: none): its done count hides in
                                                // the compact view
   private int takesCount;                      // how many takes the project has, as last found
   private long notesNeed;                      // the height each card needs to show all it holds (logical px;
   private long tasksNeed;                      // 0: not known), as the cards tell it: for the fold's "fit"
   private static long emptyNotesNeed;          // ... as cards with nothing in them last told it (0: not yet): a
   private static long emptyTasksNeed;          // project without notes or tasks starts at its height, no jump
   private dve info;                            // Bitwig's info line, in the preview's head
   private boolean listShown = true;            // the page shows a file list (not Quick Start or the like)
   private dve underHead;                       // in it, all that is under the project's line: the cards, the
                                                // band, the footer (hidden by the cards' fold "Title only")
   private int section = ANY_LIST;              // the section the page has open
   private boolean plain;                       // the preview is off this section: Recent Projects, when the
                                                // footer's tick box says so (see Plain)
   private Band shownBand;                      // the band shown: its colours, once found, go to the next
   private String bandNote;                     // ... and the note it was given (see band)
   private boolean bandFills;                   // 0.2.0-dev.23: the band shown is as tall fitted as unfolded
   private static boolean bandPinched;          // ... and its arrow took it to the strip (see bandFoldClicked)
   /** The band's view last picked with its tabs: the launcher (true) or the arrangement; kept while Bitwig runs. */
   private static boolean launcherPicked;
   /** Which launcher view was last picked: Launcher (Mix), as Bitwig's Mix layout (true), or Launcher (Arrange), as its Arrange layout. */
   private static boolean verticalPicked;
   private dve area;                            // all of it: the info line, the facts and the band, framed
   private File showing;                        // the project shown (null while a click is being read)
   private volatile int clicks;                 // counts the clicks (on the UI thread): a read for an older one is let be
   private int shownClick;                      // the click last shown, or answered with a message
   private File picked;                         // what the list last selected (the same project selected again?)
   private File listed;                         // what the list has selected, also while the preview is off the
   private String listedName;                   // section (picked is then null), and the name it shows for it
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
   dve area(dve info, int open) {
      this.info = info;
      dnI infoSpot = dnI.meo();                                        // Bitwig's info line, in the head (put in
                                                                       // as the last step, see the end)
      dWb head = dWb.IwV(0);                                           // a row: the artwork, Bitwig's info line
      head.HL(art);
      head.Hnt(ART_GAP);
      dWb centred = dWb.UNj(0);                                        // a column as tall as the artwork: the
      centred.JJY();                                                   // info line in its middle
      centred.HL(new Slot(infoSpot, LEFT_WIDTH - ART_SIZE - ART_GAP, -1));
      centred.JJY();
      head.HL(new Slot(centred, LEFT_WIDTH - ART_SIZE - ART_GAP, ART_SIZE, true));   // taller if the info needs it
      head.JJY();
      Supplier<Carry.Pair> menu = () -> carry;                         // Copy / Paste Notes, Tasks and Artwork
      dWb row = dWb.IwV((int) TILE_GAP);                               // a row under it: the notes, the tasks, the
                                                                       // takes card, their tops in line. The notes
                                                                       // and tasks share sized alike (least, wanted,
                                                                       // greatest, weight), so Bitwig's layout gives
                                                                       // them the same width; the takes' is fixed
      long tall = foldedHeight();                                      // as the fold was left (see Fold)
      notesShare = new Share(facts, SHARED_WIDTH, SHARED_WIDTH, Long.MAX_VALUE, tall, menu);
      tasksShare = new Share(tasksSpot, SHARED_WIDTH, SHARED_WIDTH, Long.MAX_VALUE, tall, menu);
      takesShare = new Share(side, TAKES_WIDTH, TAKES_WIDTH, TAKES_WIDTH, tall);
      row.cfM(notesShare, 1.0f);
      row.cfM(tasksShare, 1.0f);
      row.cfM(takesShare, 1.0f);
      cardsRow = row;
      dWb top = dWb.IwV(0);                                            // a row: the project's line, taking the
      top.cfM(new MenuArea(head, menu), 1.0f);                         // width (right-clicked: Copy and Paste), and
      try {                                                            // the gear and its settings panel (see
         dnI gearSpot = dnI.meo();                                     // Gear), left of the fold arrow, at the top
         gearSpot.E3(0.0f);
         gearSpot.cfM(new Gear(this));
         top.HL(gearSpot);
         top.Hnt(8);
      } catch (Throwable t) {
         ProjectPreview.once("the settings gear", t);
      }
      foldSpot.E3(0.0f);                                               // the fold arrow at its right, at the top
      top.HL(foldSpot);                                                // (outside the line's menu: it has its own)
      dWb inside = dWb.UNj(0);                                         // a column: the head, the cards, the band
      inside.HL(top);
      dWb under = dWb.UNj(0);                                          // a column: all that is under the project's
      under.Hnt(10);                                                   // line (out of sight in "Title only")
      under.HL(row);
      under.HL(band);
      // dev.38 ("this footer is taking too much space. move the modified text down, then, everything else to
      // save space"): 8 px over the line (16 in dev.16 to dev.37, 6 before), and 4 under it to the border
      // (the frame's 10): 14 px saved, the line nearer the bottom edge.
      under.HL(dnF.cfM(footer, 0, 0, FOOTER_OVER, 0));
      inside.HL(under);
      underHead = under;
      Frame frame = new Frame(dnF.cfM(inside, FRAME_PAD, FRAME_PAD, FRAME_PAD, FRAME_UNDER));
      frame.owner = this;                                              // the page's widgets hold the panel
      area = dnF.cfM(frame, 0, FRAME_MARGIN, 0, 10);
      section = open;
      plain = open == RECENT && Plain.on();
      place();
      refold();                                                        // the arrow, and the cards as they were left
      try {
         if (!info.uev()) {                                            // the page opens on Quick Start or the like
            shown(false);
         }
      } catch (Throwable t) {
         ProjectPreview.once("the Dashboard's first section", t);
      }
      // 0.2.0-dev.42: Bitwig's info line goes into the preview only now, as the last step. Had anything above
      // thrown after it was put in (as up to dev.41, at the top), the hook's fallback would have handed
      // Bitwig's own column a widget that already had a parent (ProjectPreviewHooks.dashboardColumn).
      infoSpot.cfM(info);
      return area;
   }

   /**
    * The area in sight or not: only on a section with a file list, and not with the preview kept off the
    * section. Kept off, nothing at all is under the list (0.2.0-dev.12: "this is still visible and should be
    * hidden from recent", of Bitwig's own info line, which dev.8 to dev.11 left where Bitwig's page has it):
    * the info line stays in the hidden preview's head.
    */
   private void place() {
      try {
         if (area != null) {
            area.t_(listShown && !plain);
         }
      } catch (Throwable t) {
         ProjectPreview.once("showing or hiding the preview's area", t);
      }
   }

   /** Whether the preview is off the section the page has open (only Bitwig's list shows). */
   boolean plain() {
      return plain;
   }

   /**
    * The page opens a section (RECENT, another list's number, NO_LIST): the preview goes with every list, but
    * for Recent Projects while the footer's tick box keeps it off (see Plain). Going off, the project shown
    * is let go as when the selection goes: nothing plays, a note being typed is written, the cards go.
    */
   void section(int index) {
      section = index;
      replain(true);
      shown(index != NO_LIST);
   }

   /** The setting turned (the gear's tick box): the preview on or off the section the page has open. */
   void replain() {
      replain(false);
   }

   /**
    * The section as it is, and the setting as it now is: the preview on or off it. Bitwig's info line is
    * filled again (0.2.0-dev.10): it keeps the form of its last fill, the preview's or Bitwig's own (as it is
    * filled while the preview is off, out of sight since dev.12), and coming on again the selected project's
    * line would be in the wrong one. Coming on again
    * by the setting, the list's selected project is shown; by a section opening, the list's selection is
    * about to go, and the next one is shown as it comes.
    */
   private void replain(boolean bySection) {
      try {
         boolean now = section == RECENT && Plain.on();
         if (now != plain && area != null) {
            plain = now;
            note(now ? "off Recent Projects: only Bitwig's list" : "the preview again");
            place();
            ProjectPreviewHooks.refill(this);
            if (now) {
               chosen(null, null);
            } else if (!bySection && listed != null) {
               chosen(listed, listedName);
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("the preview on or off Recent Projects", t);
      }
   }

   /**
    * Whether the page shows a file list (Recent, My Projects, My Templates) or another section (Quick
    * Start and the like): the preview, and the band, go only with a list. Hidden, nothing plays.
    */
   void shown(boolean list) {
      listShown = list;
      place();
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
      bandNote = note;                                                 // for the band again, when its fold changes
      boolean vertical = launcher && verticalPicked;
      long full = Band.fullHeight(info, vertical);                     // unfolded: as before the fold
      long fit = Band.fitHeight(info, launcher, vertical);
      bandFills = fit >= full;                                         // fitted is as tall as unfolded (see bandFoldClicked)
      long tall = !Fold.BAND.folded() || Fold.BAND.mode() == Fold.Mode.HIDE ? full
            : Fold.BAND.mode() == Fold.Mode.STRIP || bandPinched ? Math.min(full, Band.STRIP)
            : fit;
      Band drawn = new Band(file, info, shownNote, colours, launcher, vertical, tall, this::refreshBand);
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
      top.HL(new Middle(new FoldButton(tall < full, this::bandFoldClicked),   // the band's fold arrow, at the row's
            Tab.HEIGHT));                                              // right end (see Fold); 0.2.0-dev.23: it
                                                                       // points right when the band is shorter
                                                                       // than unfolded (whether folded, before:
                                                                       // right on a fitted band at its full height)
      box.HL(top);
      box.HL(drawn);
      boolean away = Fold.BAND.folded(Fold.Mode.HIDE);                 // folded away: all of it goes, the tabs'
      if (away) {                                                      // row, the bars and the fold arrow too
         drawn.t_(false);                                              // (0.2.0-dev.13: "can we hide all of this
      }                                                                // when hidden"; until then the row stayed).
      shownBand = drawn;                                               // The gear's panel brings it back
      band.cfM(dnF.cfM(box, 0, 0, 14, 0));
      band.t_(!away);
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
      listed = picked;
      listedName = name;
      if (plain) {                                                     // the preview is off this section:
         if (this.picked != null) {                                    // nothing is read or shown (and nothing
            chosen(null, null);                                        // at all once the last project is let go)
         }
      } else {
         chosen(picked, name);
      }
   }

   private void chosen(File picked, String name) {
      boolean again = picked != null && picked.equals(this.picked) && cardsFor != null;
      this.picked = picked;
      Notes.soon();                                                    // the last project's note, written now
      TakesCard.resizing(false);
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
      int taken = info == null ? 0 : Recordings.count(file);           // how many takes it has: the fitted cards'
      int[] colours = coloursOf(info);                                 // height is right from the first drawing
      ProjectPreview.ui(() -> {
         if (click != clicks) {
            return;
         }
         shownClick = click;
         showing = file;
         takesCount = taken;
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
      dve glass = new Middle(new Box(reveal, 16, 16), Display.HEIGHT); // the whole icon (a smaller box cuts it off)
      dnI spot = dnI.meo();
      dWb block = dWb.UNj(3);                                          // a column: those, the tempo and key and the
                                                                       // stars under them
      // 0.2.0-dev.42: everything that can be made before Bitwig's title is touched is made above; the title
      // gets its new parent only here (a fault before this leaves it free for the hook's fallback, Bitwig's
      // own box: ProjectPreviewHooks.infoTitle).
      name.HL(new Middle(title, Display.HEIGHT));                      // ... in the display's height
      name.HL(glass);
      name.JJY();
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
         // dev.41 ("magnifying glass needs better alignment": it sat about 2 px under the path's middle): at
         // the row's top (1 px up from the middle of 18), with 1 px taken off under it (another px up).
         dWb glass = dWb.UNj(0);
         glass.HL(footerReveal);
         glass.JJY();
         row.HL(new Lift(new Middle(glass, FOOTER_HEIGHT), 1));          // right after the path's end
         row.JJY();                                                    // the rest of the width
         footer.cfM(row);
      } catch (Throwable t) {
         footerDate = null;
         footerPath = null;
         footerReveal = null;
         ProjectPreview.once("the footer", t);
      }
   }

   /**
    * "Hide from recent projects view" turned (the gear's panel; a tick box in the footer in dev.8): the
    * preview kept off the Dashboard's Recent Projects, which is then Bitwig's own page, or on it again (see
    * Plain; "it should remove all of it, leaving the standard page natural"). One setting for every project
    * and window; turned back from any other list's preview.
    */
   void plainClicked() {
      try {
         boolean hide = !Plain.on();
         Plain.set(hide);
         note(hide ? "the preview kept off Recent Projects" : "the preview on Recent Projects again");
         ProjectPreview.ui(() -> {                                     // not from inside the tick box's click
            try {
               ProjectPreviewHooks.eachPanel(Panel::replain);          // every window's page
            } catch (Throwable t) {
               ProjectPreview.once("the preview on or off Recent Projects", t);
            }
         });
      } catch (Throwable t) {
         ProjectPreview.once("the preview on or off Recent Projects", t);
      }
   }

   /** The project the list has selected (null: none). */
   File project() {
      return picked;
   }

   /**
    * The project the preview shows (null: none, or one still being read): the one the gear's recordings
    * folders are for. Its list of folders was read with it, off the UI thread (Recordings.count).
    */
   File shownProject() {
      return showing;
   }

   /**
    * A view picked for the cards or the band in the gear's panel: the expanded one (null), or folded that way,
    * as the fold arrows' menus do it.
    */
   void view(Fold fold, Fold.Mode mode) {
      try {
         if (mode == null || !fold.has(mode)) {
            fold.folded(false);
         } else {
            fold.mode(mode);
            fold.folded(true);
         }
         if (fold == Fold.BAND) {
            bandPinched = false;                                       // a view picked: as it is named
         }
         note("the " + (fold == Fold.CARDS ? "cards" : "band") + " "
               + (fold.folded() ? "folded (" + fold.mode().key + ")" : "unfolded") + ", picked in the settings panel");
         TakesCard.resizing(true);                                     // dev.34: what plays, plays on (dev.42: armed
                                                                       // here, by the view picked, not in refold)
         if (fold == Fold.CARDS) {
            refold();
         } else {
            rebandFolded();
         }
      } catch (Throwable t) {
         ProjectPreview.once("picking a view in the settings panel", t);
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
            dWb row = new StarsLine();                                 // a row: five stars (0.2.1-dev.2: it
                                                                       // watches their file while on the screen)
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

   /**
    * 0.2.1-dev.2 (asked after Project Browser's menu stars: "the preview card below take a long time to
    * update"): the shown project's stars were read only when a project was chosen, so stars written by
    * something else (Project Browser's right-click menu, another computer's sync) showed only at the next
    * click. Now the row of stars looks at the rating file twice a second while it is on the screen, as the
    * tasks card looks at its list: its size and date first, read only when they changed (or for 3 s after a
    * change, for disks that keep whole seconds), off the UI thread; shown if it differs.
    */
   private final class StarsLine extends dWb implements Recorder.OnScreen {
      private volatile boolean onScreen;

      StarsLine() {
         super();
         FzB(IBe.cfM);                                                 // a row, made as dWb.IwV(0) makes one
         H_();
         TMF(0);                                                       // no room between the stars
         Recorder.follow(this, StarsLine::tick);                       // twice a second while on the screen
      }

      private void tick() {
         try {
            if (!L_()) {                                               // not disposed (replaced by a newer row)
               lookAtRating();
            }
         } catch (Throwable t) {
            ProjectPreview.once("looking at the stars' file", t);
         }
      }

      @Override
      public boolean onScreen() {
         return onScreen;
      }

      @Override
      public void iA_() {                                              // protected in Bitwig; public in the compile jar
         onScreen = true;
         try {
            super.iA_();
         } catch (Throwable t) {
            ProjectPreview.once("the stars coming on the screen", t);
         }
      }

      @Override
      public void iB_() {
         onScreen = false;
         try {
            super.iB_();
         } catch (Throwable t) {
            ProjectPreview.once("the stars going off the screen", t);
         }
      }
   }

   private boolean ratingLooking;                     // a look at the rating file under way (UI thread only)
   private File ratingStampFor;                       // the project the stamp below is of
   private String ratingStamp;                        // its rating file's size and date when last read

   /** On the UI thread: the shown project's rating file looked at off it, its stars shown if they changed. */
   private void lookAtRating() {
      File file = showing;
      if (file == null || shownRating < 0 || ratingLooking) {
         return;
      }
      ratingLooking = true;
      String before = file.equals(ratingStampFor) ? ratingStamp : null;
      ProjectPreview.files(() -> {
         int stars = -1;                                               // -1: not read (unchanged, or a fault)
         String sized = null;
         try {
            File rating = Rating.fileFor(file);
            long modified = rating.lastModified();                     // (0 for no file)
            sized = rating.length() + ":" + modified;
            if (!sized.equals(before) || Notes.waitingFile(rating)
                  || Math.abs(System.currentTimeMillis() - modified) <= 3000) {
               stars = Rating.read(file);                             // a text waiting to be written: that one
            }
         } catch (Throwable t) {
            ProjectPreview.once("reading the stars' file", t);
         } finally {
            int read = stars;
            String stamp = sized;
            ProjectPreview.ui(() -> {
               ratingLooking = false;
               try {
                  if (!file.equals(showing)) {
                     return;                                           // another project shown meanwhile
                  }
                  if (stamp != null && read >= 0) {
                     ratingStampFor = file;
                     ratingStamp = stamp;
                  }
                  if (read >= 0 && shownRating >= 0 && read != shownRating) {
                     ProjectPreview.log("stars of " + file.getName() + " changed in their file: " + shownRating
                           + " -> " + read, null);
                     displays(shownTempo, shownKey, read);
                  }
               } catch (Throwable t) {
                  ProjectPreview.once("showing stars changed in their file", t);
               }
            });
         }
      });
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
      noCards();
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

   /**
    * Whether the note just read from the disk isn't the one the notes card holds, with nothing of the card's
    * waiting to be written: then another program wrote the file (Project Browser's Paste Notes, Tasks and
    * Artwork, a text editor) and the cards are made again from it (0.2.0-dev.22; until then the card kept its
    * own text and wrote it over the file at the next keystroke). Typing since the read is a text waiting, so
    * it is never lost to this. An empty read changes nothing (a file that couldn't be read reads as empty).
    * The tasks card follows its file by itself (TasksCard.tick).
    */
   private boolean noteChangedOutside(File file, String notes) {
      try {
         Carry.Pair pair = carry;
         if (pair == null || pair.notes == null || notes == null || notes.isBlank() || Notes.waiting(file) != null) {
            return false;
         }
         String held = pair.notes.text();
         boolean changed = held != null && !sameText(held, notes);
         if (changed) {
            note("the same project selected again, its note changed on the disk: read again");
         }
         return changed;
      } catch (Throwable t) {
         ProjectPreview.once("comparing the note with its file", t);
         return false;
      }
   }

   private static boolean sameText(String a, String b) {
      return a.replace("\r\n", "\n").replace('\r', '\n').strip().equals(b.replace("\r\n", "\n").replace('\r', '\n').strip());
   }

   /** The project as read (its track colours from its file): its notes and tasks were read with it (off the UI thread). */
   private void show(File file, String title, ProjectInfo info, String notes, String tasks, int[] colours, int rating) {
      band(file, info, bandNote(info), colours);
      if (info == null) {
         cardsFor = null;
         carry = null;
         noCards();
         art.cfM(small(""));
         displays("", "", -1);
         facts.cfM(text("This project can't be read."));
         tasksSpot.cfM(small(""));
         side.cfM(small(""));
         return;
      }
      artwork(file);

      displays(info.tempoDisplay(), info.keyName(), rating);           // under the name, as Bitwig's transport
      if (!file.equals(cardsFor) || noteChangedOutside(file, notes)) { // the same project again: the notes and
                                                                       // tasks cards it has are kept (typing goes on),
                                                                       // unless its note was written by another
                                                                       // program meanwhile (0.2.0-dev.22)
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
         boolean noNotes = notes == null || notes.isBlank();         // nothing in the card: its height is known
         boolean noTasks = tasks == null || tasks.isBlank();         // from the last such card (0: none yet)
         notesNeed = noNotes ? emptyNotesNeed : 0;                     // the new cards' heights for all they hold:
         tasksNeed = noTasks ? emptyTasksNeed : 0;                     // told as they first draw (for the fold)
         boolean[] first = {true, true};                               // each card's first telling
         if (notesCard instanceof NotesEditor.Card card) {
            card.need = px -> {
               if (first[0]) {
                  first[0] = false;
                  if (noNotes && px > 0) {
                     emptyNotesNeed = px;
                  }
               }
               if (file.equals(cardsFor) && px != notesNeed) {
                  notesNeed = px;
                  fit();
               }
            };
         }
         this.tasksCard = null;
         if (tasksCard instanceof TasksCard card) {
            card.need = px -> {
               if (first[1]) {
                  first[1] = false;
                  if (noTasks && px > 0) {
                     emptyTasksNeed = px;
                  }
               }
               if (file.equals(cardsFor) && px != tasksNeed) {
                  tasksNeed = px;
                  fit();
               }
            };
            this.tasksCard = card;                                     // (refold, below, tells it the view)
         }
         facts.cfM(notesCard);
         tasksSpot.cfM(tasksCard);
         cardsFor = file;
         carry = pair;
      }
      takesFor = file;
      takes();                                                         // the folder's takes, at the right
      refold();
   }

   // ------------------------------------------------------------------ the fold (see Fold)

   /** No project's cards are up (a message, a project that can't be read): nothing to fit the fold to. */
   private void noCards() {
      takesFor = null;
      takesCard = null;
      takesCompact = false;
      tasksCard = null;
      takesCount = 0;
      notesNeed = 0;
      tasksNeed = 0;
      refold();
   }

   /**
    * Whether the takes' card is the compact one (its label and the takes with their play icons, scrolling:
    * no preview strip in sight, no record bar; words only up to 0.2.0-dev.4, "short strip master recordings
    * not working.. need work, scrollbar and play icon, but no player viewable"): while the cards are folded
    * to the compact view, and while they are fitted and the project has
    * no takes ("the fit whats in them on an empty card is taking too much space hide the record message, and
    * save the space please": the card's preview strip and record bar, "Open this project to record it",
    * kept the row at 156 px with nothing in it; without them it is as short as the strip. Unfold to record
    * a first take).
    */
   private boolean compactTakes() {
      return Fold.CARDS.folded(Fold.Mode.STRIP) || Fold.CARDS.folded(Fold.Mode.FIT) && takesCount == 0;
   }

   /**
    * The takes' card for the project shown: the card itself, or its compact one (see compactTakes). A new
    * one each time, the one before disposed as it is replaced (a take playing stops, as when another project
    * is clicked). It tells when the number of takes changes: fitted, the cards follow, and the compact card
    * and the card take each other's place as the first take comes or the last one goes (a turn of the UI
    * thread later: not from inside the card being replaced).
    */
   private void takes() {
      File file = takesFor;
      if (file == null) {
         return;
      }
      boolean compact = compactTakes();
      takesCompact = compact;
      takesCard = null;                                                // (foldedHeight asks which card is up)
      long tall = compact ? foldedHeight()
            : Fold.CARDS.folded(Fold.Mode.FIT) ? Math.min(CARDS_HEIGHT, TakesCard.need(takesCount)) : CARDS_HEIGHT;
      TakesCard card = new TakesCard(file, TAKES_WIDTH, tall, compact);
      card.counted = () -> ProjectPreview.ui(() -> {
         if (card == takesCard) {
            takesCount = card.count();
            fit();
         }
      });
      disposedWhenReplaced(card);
      takesCard = card;
      side.cfM(card);
   }

   /**
    * The cards' height as the fold has it (logical px): unfolded, the full height; folded to a strip, the
    * strip's; fitted, what the fullest card needs to show all it holds (the notes' lines, the tasks, up to
    * four takes), between the strip's height and the full one. Folded away the row is hidden, at whatever
    * height it had.
    */
   private long foldedHeight() {
      try {
         if (!Fold.CARDS.folded() || Fold.CARDS.mode() == Fold.Mode.HIDE
               || Fold.CARDS.mode() == Fold.Mode.TITLE) {              // out of sight: at whatever height
            return CARDS_HEIGHT;
         }
         boolean known = notesNeed > 0 && tasksNeed > 0;               // both cards have told their heights
         long need = known ? Math.max(LEAST_HEIGHT, Math.max(notesNeed, tasksNeed))
               : Math.max(STRIP_HEIGHT, Math.max(notesNeed, tasksNeed));
         if (Fold.CARDS.mode() == Fold.Mode.STRIP) {                   // the compact view: the strip, or less when
            if (takesCount > 0) {                                      // no card has that much in it ("empty card
               need = Math.max(need, TakesCard.compactNeed(takesCount));   // view can be more compact with the +
            }                                                          // on the lowest line")
            return Math.min(STRIP_HEIGHT, need);
         }
         if (takesCard != null && !takesCompact) {                     // not for its compact card (no takes)
            need = Math.max(need, TakesCard.need(takesCount));
         }
         return Math.min(CARDS_HEIGHT, need);
      } catch (Throwable t) {
         ProjectPreview.once("the fold's height", t);
         return CARDS_HEIGHT;
      }
   }

   /**
    * A card needs another height, or has another number of takes: fitted, the cards follow; in the compact
    * view too (as tall as the fullest card, up to the strip's height).
    */
   /** The three cards drawn again (0.3.0-dev.10: their background switched, see Look). */
   void cardsAgain() {
      for (dve spot : new dve[] {facts, tasksSpot, side}) {
         try {
            spot.jbi();
         } catch (Throwable t) {
            ProjectPreview.once("the cards drawn again", t);
         }
      }
   }

   private void fit() {
      if (Fold.CARDS.folded() && Fold.CARDS.mode() != Fold.Mode.HIDE && Fold.CARDS.mode() != Fold.Mode.TITLE) {
         refold();
      }
   }

   /**
    * The fold as it now is, on the UI thread: the arrow (right while folded, down while open), the takes'
    * card or its compact one, the three cards' height, and the row hidden while the cards are folded away.
    */
   private void refold() {
      // 0.2.0-dev.42: no TakesCard.resizing(true) here any more. This also runs as a project is shown (show)
      // and as a card tells its height (fit): each armed the "plays on" second of dev.34, and a take then
      // played on after the Dashboard closed. It is armed where the user changes the view: foldClicked,
      // bandFoldClicked and view.
      try {
         boolean folded = Fold.CARDS.folded();
         Fold.Mode mode = Fold.CARDS.mode();
         if (arrowFolded == null || arrowFolded != folded) {           // a new arrow only when it turns
            foldSpot.cfM(new FoldButton(folded, () -> foldClicked(Fold.CARDS, this::refold)));
            arrowFolded = folded;
         }
         if (cardsRow == null) {
            return;                                                    // the panel isn't made yet
         }
         if (takesFor != null && (takesCard == null || compactTakes() != takesCompact)) {
            takes();                                                   // the card for its compact one, or back
         }
         long tall = foldedHeight();
         if (takesCard != null) {
            takesCard.resize(tall);
         }
         if (tasksCard != null) {
            tasksCard.compact(folded && mode == Fold.Mode.STRIP);      // no "x of y done" in the compact view
         }
         notesShare.height(tall);
         tasksShare.height(tall);
         takesShare.height(tall);
         cardsRow.t_(!(folded && mode == Fold.Mode.HIDE));
         if (underHead != null) {                                      // "Title only": the project's line alone
            underHead.t_(!(folded && mode == Fold.Mode.TITLE));
         }
      } catch (Throwable t) {
         ProjectPreview.once("folding the cards", t);
      }
   }

   /** A fold's arrow clicked: folded, or open again; then the area as it now is. */
   private void foldClicked(Fold fold, Runnable apply) {
      try {
         fold.folded(!fold.folded());
         note("the " + (fold == Fold.CARDS ? "cards" : "band") + " "
               + (fold.folded() ? "folded (" + fold.mode().key + ")" : "unfolded"));
         TakesCard.resizing(true);                                     // dev.34: what plays, plays on (dev.42: here)
         apply.run();
      } catch (Throwable t) {
         ProjectPreview.once("a fold arrow", t);
      }
   }

   /**
    * The band's fold arrow clicked (0.2.0-dev.23: "this arrow will go expand contract, when setting say compact,
    * or expanded, but not when fit is selected"). Fitted, the band is as tall as what is in it, up to its
    * unfolded height: a project with ten lanes or more fills that (36 px and 13 a lane, of 160), so folding
    * and unfolding looked the same and the arrow seemed dead. When fitted is as tall as unfolded (bandFills),
    * the arrow takes the band to the compact strip and back instead (bandPinched; not kept between runs, and
    * the view picked stays "Fit"). Any other view: folded, or open again, as before.
    */
   private void bandFoldClicked() {
      try {
         Fold fold = Fold.BAND;
         if (fold.mode() != Fold.Mode.FIT) {
            bandPinched = false;
            fold.folded(!fold.folded());
         } else if (!fold.folded()) {
            fold.folded(true);                                         // fitted; the strip if that looks the same
            bandPinched = bandFills;
         } else if (bandPinched) {
            bandPinched = false;                                       // the strip: back to fitted
         } else if (bandFills) {
            bandPinched = true;                                        // fitted at the full height: the strip
         } else {
            fold.folded(false);
         }
         note("the band " + (fold.folded() ? "folded (" + fold.mode().key + (bandPinched ? ", to the strip" : "") + ")"
               : "unfolded"));
         TakesCard.resizing(true);                                     // dev.34: what plays, plays on (dev.42: here)
         rebandFolded();
      } catch (Throwable t) {
         ProjectPreview.once("the band's fold arrow", t);
      }
   }

   /** The band's fold changed: the band again, as it was given (its project, its note, the colours found so far). */
   private void rebandFolded() {
      try {
         Band drawn = shownBand;
         if (drawn != null) {
            band(drawn.file, drawn.info, bandNote, drawn.trackColours);
         }
      } catch (Throwable t) {
         ProjectPreview.once("folding the band", t);
      }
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

   /**
    * The colour Bitwig's own text boxes write in (its Comments box, and so our notes): the theme's text-box
    * style (jl_().ghS().IwV(), what ecl.Ktv() falls back to) and its text colour dnz(), which ecl.Zyp() draws
    * the text with when no colour was set (bytecode read 2026-12-12). White in the default theme. NOT ejd():
    * that one is the box's own dark colour, and 0.3.1-dev.1 drew the tasks in it (near the card's colour). The tasks use it since 0.3.1-dev.1 ("different whites in the text fields" ...
    * "use bitwig white" ... "from their notes"); the file-info value colour if the theme has none.
    */
   static eeY noteColour() {
      try {
         eeY c = theme().ghS().IwV().dnz();
         if (c != null) {
            return c;
         }
      } catch (Throwable t) {
         ProjectPreview.once("the text boxes' colour", t);
      }
      return valueColour();
   }

   /**
    * Ordinary text, cut with an ellipsis when too long: the take names and the values under the takes list.
    * In the notes' white since 0.3.1-dev.3 ("the master recordings still grey"); the file-info pane's value
    * colour (x3t, a grey) up to then.
    */
   static duY text(String s) {
      duY text = duY.MIO(s);
      text.Hnt((ejt) noteColour());
      text.MRY(duw.FzB);
      return text;
   }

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

   /** Secondary text, as the Dashboard's info line shows the date. */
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
               Look.round(g, 0, 0, w, h, (int) Math.round(3 * u), plate);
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
               Look.round(g, 0, 0, Sxo(), yiX(), radius, line);  // the border's colour, all over
               Look.round(g, u, u, Sxo() - 2 * u, yiX() - 2 * u, Math.max(0, radius - (int) Math.round(u)), page);        // ... and the page's, 1 px inside it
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
      private long height;                          // as the fold has it (see height(long))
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

      /**
       * Another height (the cards folded, unfolded or fitted): Bitwig lays the row out again. dve.iQ_ clears
       * the sizes the widget keeps (its least, wanted and greatest, asked once and kept) and those of each
       * widget it is in, and asks for a layout (read in its bytecode: what Bitwig's own widgets do when
       * their content changes).
       */
      void height(long now) {
         try {
            if (now == height) {
               return;
            }
            height = now;
            iQ_();
         } catch (Throwable t) {
            ProjectPreview.once("a card's new height", t);
         }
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

   /**
    * The fold arrow, at the panel's top right: Bitwig's chevron as an icon button, right while the cards
    * are folded and down while they are open (as its browser's tree, and Project Browser's rows). A click
    * folds or unfolds; a right-click gives what folded means (its own menu: it sits outside the project
    * line's, so that one's Copy and Paste aren't added under it).
    */
   static final class FoldButton extends dWb {
      private static final long SIZE = 16;          // the whole icon (15 px), as the magnifier's box

      /** No menu of its own since 0.2.0-dev.17: what folded means is picked in the gear's panel. */
      FoldButton(boolean folded, Runnable click) {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         dAa arrow = dAa.mtS();
         arrow.TMF(folded ? ARROW_FOLDED : ARROW_OPEN);
         arrow.Hnt(click);
         arrow.tp2(ICON_HOVER);                                        // an icon button: no button background
         HL(arrow);
      }

      @Override
      public tfK mL_() {
         return new tfK(eLY(SIZE), eLY(SIZE));
      }

      @Override
      public tfK iH_() {
         return new tfK(eLY(SIZE), eLY(SIZE));
      }

      @Override
      public tfK nj_() {
         return new tfK(eLY(SIZE), eLY(SIZE));
      }
   }

   /**
    * One widget in a box of fixed width and, given one, fixed height (below 0: the content's). The box
    * states its own sizes, which a box otherwise takes from its content.
    */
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
    * One widget at its own width in the middle of a row (the Record button, no wider than its dot and its
    * word need: 0.2.0-dev.21). Bitwig's own way to centre: room, the widget, room (as the info line's).
    */
   static dve centred(dve content) {
      dWb row = dWb.IwV(0);
      row.JJY();
      row.HL(content);
      row.JJY();
      return row;
   }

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

   /** A widget drawn that many px higher than where it is laid out (no layout change). */
   static final class Lift extends dWb {
      private final long up;

      Lift(dve content, long up) {
         super();
         this.up = up;
         FzB(IBe.MRY);
         H_();
         HL(content);
      }

      /** As the takes' StarBox lifts its star: the children painted with the drawing moved up. */
      @Override
      public void b_(SYo g) {
         boolean moved = false;
         try {
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            g.qoU();                                                   // save
            moved = true;
            g.FzB(0, -up * u);                                         // shift up
         } catch (Throwable t) {
            ProjectPreview.once("lifting a widget", t);
         }
         try {
            super.b_(g);
         } catch (Throwable t) {
            ProjectPreview.once("a lifted widget's paint", t);
         } finally {
            if (moved) {
               try {
                  g.ucQ();                                             // restore
               } catch (Throwable t) {
                  ProjectPreview.once("lifting a widget (restore)", t);
               }
            }
         }
      }
   }

   /**
    * One widget at its own width, centred in a fixed height (the name and the magnifier, side by side, each
    * centred in the display's height).
    */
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
      private final boolean lined;                   // the accent line under the tab shown
      private final long under;                      // ... that far under the baseline
      /**
       * In a card's header (0.2.0-dev.35, "fonts have gone wrong here somewhere. check and align again";
       * measured in his picture: NOTES and TASKS 8 px capitals ending on row 30, the tabs 7 px ending on
       * row 31): the font Panel.label uses (the application theme's label font; the widget's own theme gave a
       * smaller one here) and the names at the top, where Bitwig's label draws them (no 2 px above).
       */
      private final boolean header;

      Tab(String name, boolean shown, Runnable click) {
         this(name, shown, click, true, UNDER);
      }

      /**
       * With lined false, the tab shown is bright only. The accent line that far under the names' baseline: 1
       * in a row only 16 px tall (the takes' header).
       */
      Tab(String name, boolean shown, Runnable click, boolean lined, long under) {
         super();
         this.lined = lined;
         this.under = under;
         this.header = under != UNDER;                                 // dev.35: a card's header, beside NOTES / TASKS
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
         efu label = header ? theme().Ai().tp2() : jl_().Ai().tp2();    // the file-info pane's label font
         bitwig.obf.dnf window = kI_();                                 // 0.2.0-dev.42: null until the tab is in a
         return label == null || window == null ? null : window.cfM(label, this);   // window (the gear's panel
      }                                                                // is measured before it is shown)

      private tfK size() {
         long width = eLY(8L * name.length()), height = eLY(HEIGHT);   // until the font can be asked
         try {
            Hpk font = font();
            if (font != null) {
               width = (long) Math.ceil(font.cfM(name).IwV()) + eLY(1L);
               height = Math.max(height, (long) Math.ceil(font.cfM().cfM()) + eLY(2L + under + LINE + 1L));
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
            double base = Math.round(font.cfM().cfM() + (header ? 0 : 2 * u));   // the baseline, under the ascent
            g.cfM(font);
            g.cfM(0, base, name, shown || clickable && over ? bright : grey);
            if (shown && lined) {
               eeY accent = jl_().BAa().cfM("Accent (default)");
               iok line = accent == null ? bright : accent.cfM(this);
               xWe.cfM(g, u, 0, base + under * u, Sxo(), LINE * u, line, line, 0);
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

      /**
       * Off the screen (0.2.0-dev.42, as ArtworkSpot): no longer under the mouse. Bitwig sends no "left" to a
       * widget taken away under the mouse, and a tab shown again later was still bright.
       */
      @Override
      public void iB_() {                                              // protected in Bitwig; public in the compile jar
         over = false;
         try {
            super.iB_();
         } catch (Throwable t) {
            ProjectPreview.once("a tab leaving the screen", t);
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
      static final long STRIP = 64;                  // folded to a short strip (see Fold): the names' and numbers'
                                                     // rows and 36 px of canvas (nine lanes at their thinnest)
      private static final long LANE = 13;           // a lane or launcher row at its fullest, with its gap (as painted)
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
           long height, java.util.function.Consumer<File> stale) {
         super();
         this.file = file;
         this.stale = stale;
         this.info = info;
         this.note = note == null ? "" : note;
         this.launcher = launcher;
         this.trackColours = colours;
         this.vertical = launcher && vertical;
         this.height = height;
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

      /** The band's height unfolded: HEIGHT, or Launcher (Mix)'s. */
      static long fullHeight(ProjectInfo info, boolean vertical) {
         return vertical ? launcherHeight(info) : HEIGHT;
      }

      /**
       * The band's height fitted to what is in it (see Fold): the arrangement's lanes, or the launcher's rows,
       * each at its fullest, with the names' and numbers' rows; Launcher (Mix), a row of SCENE for each scene
       * with clips. At least STRIP (also with nothing to show: the note), at most the height unfolded.
       */
      static long fitHeight(ProjectInfo info, boolean launcher, boolean vertical) {
         try {
            long full = fullHeight(info, vertical);
            if (info == null) {
               return Math.min(full, STRIP);
            }
            long need;
            if (vertical) {
               need = info.usedScenes().length * SCENE + 8;
            } else {
               int rows = launcher ? info.launcher.size() : info.lanes.size();
               need = NAMES + RULER + 8 + rows * LANE;
            }
            return Math.max(Math.min(full, STRIP), Math.min(full, need));
         } catch (Throwable t) {
            ProjectPreview.once("the band's fitted height", t);
            return HEIGHT;
         }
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
         Look.round(g, 0, top, w, bottom - top, (int) Math.round(3 * u), canvas);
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
            Look.round(g, 0, top, w, bottom - top, (int) Math.round(3 * u), canvas);
            if (font != null && !note.isEmpty()) {
               double tw = font.cfM(note).IwV();
               g.cfM((w - tw) / 2, top + (bottom - top) / 2 + ascent / 2, note, text);
            }
            return;
         }

         double cell = Math.min(w / columns, 72 * u);                  // a few scenes don't stretch across the page
         double width = Math.min(w, cell * columns);
         Look.round(g, 0, top, width, bottom - top, (int) Math.round(3 * u), canvas);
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
            Look.round(g, 0, 0, w, h, (int) Math.round(3 * u), canvas);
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
         Look.round(g, labels, 0, cell * columns, height, (int) Math.round(3 * u), canvas);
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
