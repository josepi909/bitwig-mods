package io.github.josepi909.projectpreview;

import bitwig.obf.bDS;                                                  // an on/off value (a menu item's tick)
import bitwig.obf.dAa;                                                  // a button: text and/or icon
import bitwig.obf.dJH;                                                  // a click (where, in the widget)
import bitwig.obf.dKW;                                                  // a right-click menu, as it is made
import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dnF;                                                  // a padding around one widget
import bitwig.obf.dnI;                                                  // a holder of one widget, swapped
import bitwig.obf.dut;                                                  // a label in one of the theme's texts
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.ecR;                                                  // a multi-line text box (Bitwig's Comments)
import bitwig.obf.ecl;                                                  // ... its text view: lines, line height
import bitwig.obf.eeY;                                                  // a theme colour
import bitwig.obf.eff;                                                  // the theme's colours, by name
import bitwig.obf.ejt;                                                  // something that gives a text its colour
import bitwig.obf.eoV;                                                  // a click's modifier keys
import bitwig.obf.iok;                                                  // a colour
import com.bitwig.base.geom.IBe;                                        // a box's direction
import com.bitwig.base.geom.tfK;                                        // a size: width, height
import com.bitwig.flt.document.core.iface.pHd;                          // a project document
import com.bitwig.flt.document.core.master.g2L;                         // the project document Bitwig opens
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 0.3.0-dev.1 ("lets try and implement the notes and tasks from the loaded project in the panel here", then "C, so
 * its clear where the info comes from", "add the star rating, image, color as the header above the notes section",
 * "all data, shoudl be editable from there also"): a section of Bitwig's Project Panel for the open project: its
 * artwork, stars and Project Browser colour at the top, then its notes and tasks. The same files the Dashboard
 * shows (beside the .bwproject), so a change in one shows in the other. A project never saved has no files yet: a
 * line says so. (Up to dev.2 the section's title folded it all away; since dev.3 the notes and the tasks fold each
 * on its own, and the title is a heading.)
 *
 * 0.3.0-dev.2 (after trying dev.1: "on opening the preview data was visible in other tabs, shoudl only be in
 * the info tab", "need to make 'fit' with a few new lines available in notes, and the space gone in tasks"):
 * - On the Info tab only: the section is part of the Info page (infoPage), so Bitwig shows it with that tab and
 *   hides it with the others (dev.1 sat under every tab, above Project Remotes, and weighed itself per tab).
 * - The cards fit what is in them: each is in a Panel.Share (as on the Dashboard) whose height follows what the
 *   card says it needs (their need: the notes with NOTES_SPARE more, a few empty lines to type in; the tasks as
 *   they are), up to MOST. The Info page keeps its least height (weight 0: Bitwig's column shares its height by
 *   weight, dJY / Abw, so its Comments box, which took the spare height, is as small as Bitwig lets it be), the
 *   section follows under it, and what is spare is left under the section.
 * - Copy and Paste Notes, Tasks and Artwork on a right-click anywhere in it (the Shares' and the top row's
 *   menus, Panel.MenuArea; dev.1 had them only on a task's own menu).
 * - The artwork follows its file too (another card, Project Browser, a paste).
 *
 * 0.3.0-dev.3 (after dev.2: "justify at the bottom of the section leaving bitwig notes field alone as much as
 * possible - currently thats only 5 lines and it starts to wrap"): the section at the bottom of the Info tab, and
 * Bitwig's page (its fields, then its Comments box, which stretches) over it with all the room that is left, as
 * Bitwig has it without the section. dev.2 gave the page and the section weight 0 and a spacer under them the
 * rest; Bitwig's column (Abw.cfM, read 2026-12-11) gives each part its least size, then shares what is left out
 * evenly among the parts that can still grow, weight or not: the page and the spacer each got half (the log:
 * page 540, spacer 541), and the Comments box was squeezed as the cards grew. Now the section can't grow (its
 * greatest height is its least: nj_), so the page is the only part that does. And the section never takes more
 * than half the tab: past that, its cards are made smaller (refit) and scroll inside, so the Comments box keeps
 * the rest.
 * - "collapse should be on note and tasks separately, not a project notes and tasks text" (and, asked, "Keep the
 *   title"): a fold arrow left of each card's label (NotesEditor.Card.fold, TasksCard.fold). Folded, a card is
 *   its label row (the tasks' with how many are done), FOLDED_HEIGHT tall, and the other card has the room. Each
 *   fold is kept (Fold.store: for every project, as the Dashboard's fold). The title no longer folds.
 * - "if there are existing comments in bitwigs area, that we size our windows so they are not obscured ...
 *   concerned about small screens hiding bitwigs comments": Bitwig's page needs its fields and all the lines of
 *   its Comments box (and one more to type on: pageNeed); the cards' room is what that leaves, if less than half
 *   the tab. On a small screen with long comments the cards get smaller first (never under 60 each) and scroll.
 *   The Comments box is found as the page's multi-line text boxes (ecR: cLb.cfM(dWb, String, ESe, true) makes
 *   one with ecR.cfM(ecL); the single-line fields are ecV); its lines as wrapped (ecl.EUG) at their height
 *   (ecl.FFu), as the notes card measures its own (NotesEditor.Card.measure).
 *
 * 0.3.0-dev.4 (with a screenshot of dev.3: Bitwig's Comments box empty and tall, our cards scrolling: "ok now
 * we have gone too far.. there are no notes, but our stuff is squished"): no more half-the-tab limit. The log had
 * the tab 1023 px, Bitwig's page needing 272 (its fields and two lines of Comments), the cards asking 317 and 359
 * but given 408 between them. Now the cards' room is all the page leaves when its Comments show every line and
 * one more (pageNeed); with no comments that is nearly all the tab. Half the tab only while the page's need can't
 * be told (no Comments box found, not laid out yet). Then: "give bw comments an extra line": two spare lines under
 * Bitwig's comments (COMMENTS_SPARE), so an empty Comments box shows three.
 *
 * 0.3.0-dev.5 (after seeing dev.4: "remove some of the line padding in bitwig note, just leave one empty line
 * visible before we start changing", our notes card "we also have too much padding here ... just one line you can
 * type into", "same for bw notes"): one empty line under our notes (NOTES_SPARE, a line: up to dev.4 about three)
 * and one under Bitwig's comments (COMMENTS_SPARE 1; an empty Comments box is that one line: its text read, as
 * ecl.SiF().UNj(), since an empty box and a one-line one both wrap to one line), less round them (COMMENTS_EDGES
 * 8: its frame's 3 px padding each side, and 2). And "in the artwork bar a right click menu saying use all space
 * which switches the view to give our mods all the space, leave bitwig note with only 1 line": "Use All Space",
 * ticked while on (Bitwig's own ticked menu item: dKW.cfM(String, Runnable, AQw) with a bDS), above Copy and
 * Paste on the artwork row (TopRow). On: Bitwig's Comments box one line whatever it holds, and our notes card
 * takes the rest of the tab (the tasks card as it asks; with the notes folded, the tasks take it). Kept
 * (Fold.store: panel-section.all-space).
 */
final class ProjectSection extends dWb implements Recorder.OnScreen {
   private static final String NOTES_FOLDED = "panel-section.notes-folded";
   private static final String TASKS_FOLDED = "panel-section.tasks-folded";
   private static final long FOLDED_HEIGHT = 34;   // a folded card (logical px): its label row and edges
   private static final long ART = 56;             // the artwork square (the Dashboard's is 64)
   private static final long CARD_WIDTH = 260;     // the cards' width as asked (they fill the panel's width)
   private static final long STAR = 19;            // each star, as the Dashboard's
   private static final int LOOK_EVERY = 4;        // ticks (half a second each) between looks at the files
   private static final long NOTES_SPARE = 13;     // logical px under the notes to type in: one line, at Bitwig's
                                                   // line spacing (dev.7; 16 with dev.6's 3 px more; dev.2-4: 48)
   private static final long LEAST = 60;           // a card's least height
   private static final long MOST = 480;           // ... and its greatest: more scrolls inside it
   private static final long FIRST_NOTES = 110;    // the heights until the cards say what they need
   private static final long FIRST_TASKS = 90;
   private static final int LOG_AFTER = 4;         // ticks after the cards are shown: their heights in the log
   private static final long COMMENTS_EDGES = 8;   // logical px round the Comments' lines (its frame's padding: 3+3)
   private static final long COMMENTS_SPARE = 1;   // empty lines under Bitwig's comments (dev.4: 2; dev.5: "just
                                                   // leave one empty line visible")
   private static final String ALL_SPACE = "panel-section.all-space";
   private static final String SPLIT = "panel-section.split";    // where the drag bar was left (dev.13): the notes'
                                                   // share of the two cards' room, per mille; -1 the cards size themselves

   private final pHd document;
   private dve page;                                // Bitwig's Info page above it
   private List<ecR> textBoxes;                     // its multi-line text boxes (Comments), once found
   private final dnI body = dnI.meo();
   private dnI artSpot = dnI.meo();                 // made again with each body (a widget has one parent)
   private dnI starsSpot = dnI.meo();
   private dnI colourSpot = dnI.meo();
   private Panel.Share notesShare;                  // the cards' boxes: their heights
   private Panel.Share tasksShare;
   private long notesWant = FIRST_NOTES;            // the heights the cards ask for (logical px), as fitted
   private long tasksWant = FIRST_TASKS;
   private long limitUsed = -1;                     // the cards' room (logical px) when last fitted
   private boolean notesFolded;
   private boolean allSpace;                        // Use All Space: Bitwig's Comments one line, the rest ours
   private boolean tasksFolded;
   private int split = -1;                          // the drag bar's split (per mille of the room to the notes), -1: none
   private boolean splitDirty;                      // ... changed: kept at the next tick
   private long dragNotes;                          // at the drag's press (logical px): the notes' height
   private long dragTotal;                          // ... and the two cards' together
   private boolean dragMoved;                       // the mouse has moved since the press (a click alone changes nothing)
   private NotesEditor.Card notesCardShown;         // the cards shown (null: none, or not of these kinds)
   private TasksCard tasksCardShown;
   private volatile boolean onScreen;

   private File file;                               // the .bwproject shown (null: never saved); UI thread
   private boolean known;                           // file has been asked for once
   private int builds;                              // body builds begun: only the last one is shown
   private Carry.Pair pair;                         // the notes and tasks cards shown (null: none)
   private int stars = -1;                          // shown (-1: no project file)
   private int colour = -1;                         // shown, 1 to 7, 0 none (-1: no Project Browser)
   private int[] marks;                             // the seven's colours
   private String ratingStamp;                      // the files as last read: size and date
   private long coloursStamp;
   private String artStamp;
   private boolean looking;
   private int ticks;
   private int logAt = -1;                          // the tick the heights go to the log at (-1: done)

   private ProjectSection(pHd document) {
      super();
      this.document = document;
      FzB(IBe.MRY);                                                    // a column
      H_();
      TMF(0);
      try {
         var settings = Fold.store();
         notesFolded = settings != null && settings.getBoolean(NOTES_FOLDED, false);
         tasksFolded = settings != null && settings.getBoolean(TASKS_FOLDED, false);
         allSpace = settings != null && settings.getBoolean(ALL_SPACE, false);
         split = settings == null ? -1 : settings.getInt(SPLIT, -1);
         if (split > 1000) {
            split = -1;
         }
      } catch (Throwable t) {
         ProjectPreview.once("the panel section's folds", t);
      }
      dWb head = dWb.IwV(4);                                           // a row: the title
      dut title = dut.UNj("Project Notes & Tasks");
      head.HL(title);
      head.JJY();
      try {
         eeY text = Panel.theme().BAa().x3t();                         // as Bitwig's own section titles
         if (text != null) {
            title.Hnt((ejt) text);                                     // a colour for the text (eeY is both)
         }
      } catch (Throwable t) {
         ProjectPreview.once("the panel section's title colour", t);
      }
      HL(dnF.cfM(head, 4, 4, 6, 4));                                  // dev.11: 6 (was 10), so the room over the title
                                                                       // matches the room under the artwork (9 px each)
      HL(body);
      Recorder.follow(this, ProjectSection::tick);                     // twice a second while on the screen
   }

   /**
    * Bitwig's Info page with this section under it, and the spare room under that: what the panel's Info tab
    * shows in its place. The page alone if this can't be made.
    */
   static dve infoPage(dve page, pHd document) {
      ProjectSection section = new ProjectSection(document);
      section.page = page;
      dWb column = dWb.UNj(0);
      column.HL(page);                                                 // all the room the section leaves
      column.cfM(section, 0f);                                         // at the bottom, as tall as its cards: no more
      ProjectPreview.ui(section::tick);                                // its project's files at once
      return column;
   }

   // ------------------------------------------------------------------ the tick

   private void tick() {
      try {
         if (L_()) {
            return;                                                    // disposed: the panel was closed
         }
         File now = projectFile();
         if (!known || !Objects.equals(now, file)) {                   // opened, saved the first time, saved as
            known = true;
            file = now;
            build();
         }
         refit();                                                      // the tab's height may have changed
         if (splitDirty) {
            keepSplit();
         }
         if (++ticks == logAt) {
            logAt = -1;
            logSizes();
         }
         if (ticks % LOOK_EVERY == 0) {
            look();
         }
      } catch (Throwable t) {
         ProjectPreview.once("the panel section's tick", t);
      }
   }

   /** The open project's .bwproject, or null while it has never been saved (asks the document: UI thread). */
   private File projectFile() {
      try {
         if (document instanceof g2L project) {
            String path = project.wZs();                               // "" until it is saved
            return path == null || path.isEmpty() ? null : new File(path);
         }
      } catch (Throwable t) {
         ProjectPreview.once("the open project's file", t);
      }
      return null;
   }

   /** Once the cards are up: the heights the Info tab gives its parts, in the log (device px), to tune them. */
   private void logSizes() {
      try {
         if (pair == null || yiX() <= 0 || page == null) {
            return;
         }
         List<ecR> boxes = textBoxes();                                 // the page's Comments box
         dve comments = boxes.isEmpty() ? null : boxes.get(boxes.size() - 1);
         ecl view = comments == null ? null : boxes.get(boxes.size() - 1).QOl();
         dve column = RbC();
         Panel.note("Project Panel, Info tab (device px): page " + page.yiX()
               + (comments == null ? ", no Comments box found" : ", its Comments box " + comments.yiX()
                     + (view == null ? "" : " (" + view.EUG() + " lines of " + view.FFu() + ")"))
               + ", the page needs " + pageNeed() + ", section " + yiX()
               + (column == null ? "" : " of " + column.yiX())
               + (notesShare == null ? "" : ", notes " + notesShare.yiX())
               + (tasksShare == null ? "" : ", tasks " + tasksShare.yiX())
               + "; the cards ask for (logical px) notes " + notesWant + ", tasks " + tasksWant
               + ", their room " + (limitUsed == Long.MAX_VALUE ? "not known" : limitUsed)
               + (allSpace ? "; Use All Space on" : ""));
      } catch (Throwable t) {
         ProjectPreview.once("logging the panel section's sizes", t);
      }
   }

   // ------------------------------------------------------------------ the cards' folds

   private void foldNotes() {
      try {
         notesFolded = !notesFolded;
         keep(NOTES_FOLDED, notesFolded);
         Panel.note(notesFolded ? "the panel's notes folded" : "the panel's notes unfolded");
         if (notesCardShown != null) {
            notesCardShown.fold(notesFolded, FOLDED_HEIGHT, () -> ProjectPreview.ui(this::foldNotes));
         }
         limitUsed = -1;
         refit();
      } catch (Throwable t) {
         ProjectPreview.once("folding the panel's notes", t);
      }
   }

   private void foldTasks() {
      try {
         tasksFolded = !tasksFolded;
         keep(TASKS_FOLDED, tasksFolded);
         Panel.note(tasksFolded ? "the panel's tasks folded" : "the panel's tasks unfolded");
         if (tasksCardShown != null) {
            tasksCardShown.fold(tasksFolded, FOLDED_HEIGHT, () -> ProjectPreview.ui(this::foldTasks));
         }
         limitUsed = -1;
         refit();
      } catch (Throwable t) {
         ProjectPreview.once("folding the panel's tasks", t);
      }
   }

   /** Use All Space on or off (the artwork row's right-click): the cards fitted again. */
   private void allSpace() {
      try {
         allSpace = !allSpace;
         keep(ALL_SPACE, allSpace);
         Panel.note(allSpace ? "the panel section uses all the space (Bitwig's Comments one line)"
               : "the panel section shares the space with Bitwig's Comments");
         limitUsed = -1;
         refit();
      } catch (Throwable t) {
         ProjectPreview.once("the panel section's Use All Space", t);
      }
   }

   private static void keep(String key, boolean folded) {
      var settings = Fold.store();
      if (settings != null) {
         settings.putBoolean(key, folded);
      }
   }

   // ------------------------------------------------------------------ the body

   /** The body for the file now open: a line while there is none, else its files read (off the UI thread), then shown. */
   private void build() {
      int build = ++builds;
      File f = file;
      pair = null;
      stars = -1;
      if (f == null) {
         dve line = dnF.cfM(Panel.small("Save the project to keep notes, tasks, stars and artwork here."), 6, 6, 2, 8);
         Panel.disposedWhenReplaced(line);
         body.cfM(line);
         return;
      }
      ProjectPreview.files(() -> {
         String notes = "";
         String tasks = "";
         int rating = 0;
         int c = -1;
         int[] seven = null;
         String ratingAt = null;
         long coloursAt = 0;
         String artAt = null;
         try {
            ratingAt = stampOf(Rating.fileFor(f));
            coloursAt = BrowserColours.stamp();
            artAt = artStampOf(f);
            notes = Notes.read(f);
            tasks = Tasks.text(f);
            rating = Rating.read(f);
            c = BrowserColours.colourOf(f.getParentFile());
            seven = c >= 0 ? BrowserColours.marks() : null;
         } catch (Throwable t) {
            ProjectPreview.once("reading the open project's notes and tasks", t);
         }
         String n = notes, k = tasks, ra = ratingAt, aa = artAt;
         int r = rating, cc = c;
         int[] m = seven;
         long ca = coloursAt;
         ProjectPreview.ui(() -> {
            try {
               if (build == builds && f.equals(file) && !L_()) {
                  ratingStamp = ra;
                  coloursStamp = ca;
                  artStamp = aa;
                  show(f, n, k, r, cc, m);
               }
            } catch (Throwable t) {
               ProjectPreview.once("showing the open project's notes and tasks", t);
            }
         });
      });
   }

   private void show(File f, String notes, String tasks, int rating, int c, int[] seven) {
      Carry.Pair made = new Carry.Pair(() -> f);                       // Copy / Paste Notes, Tasks and Artwork
      made.artworkChanged = () -> {
         if (f.equals(file)) {
            artwork(f);
         }
      };
      dve tasksCard = TasksCard.card(() -> f, CARD_WIDTH, -1, tasks, made, true);
      dve notesCard = NotesEditor.card(() -> f, CARD_WIDTH, -1, notes, text -> {
         if (tasksCard instanceof TasksCard card) {                     // Make Task: the selected notes, as tasks
            card.addTasks(Tasks.fromText(text));
         }
      }, made, true);
      pair = made;
      notesCardShown = notesCard instanceof NotesEditor.Card card ? card : null;
      tasksCardShown = tasksCard instanceof TasksCard card ? card : null;
      if (notesCardShown != null) {                                    // each folded as it was left
         notesCardShown.fold(notesFolded, FOLDED_HEIGHT, () -> ProjectPreview.ui(this::foldNotes));
      }
      if (tasksCardShown != null) {
         tasksCardShown.fold(tasksFolded, FOLDED_HEIGHT, () -> ProjectPreview.ui(this::foldTasks));
      }
      stars = rating;
      colour = c;
      marks = seven;
      artSpot = dnI.meo();
      starsSpot = dnI.meo();
      colourSpot = dnI.meo();
      java.util.function.Supplier<Carry.Pair> menu = () -> made;

      Panel.Share notesBox = new Panel.Share(notesCard, LEAST, CARD_WIDTH, Long.MAX_VALUE, FIRST_NOTES, menu);
      Panel.Share tasksBox = new Panel.Share(tasksCard, LEAST, CARD_WIDTH, Long.MAX_VALUE, FIRST_TASKS, menu);
      notesShare = notesBox;
      tasksShare = tasksBox;
      notesWant = FIRST_NOTES;
      tasksWant = FIRST_TASKS;
      limitUsed = -1;
      if (notesCard instanceof NotesEditor.Card card) {                // each as tall as what is in it
         card.need = px -> {
            if (notesShare == notesBox) {
               notesWant = fitted(px + NOTES_SPARE);
               limitUsed = -1;
               refit();
            }
         };
      }
      if (tasksCard instanceof TasksCard card) {
         card.need = px -> {
            if (tasksShare == tasksBox) {
               tasksWant = fitted(px);
               limitUsed = -1;
               refit();
            }
         };
      }

      dWb side = dWb.UNj(6);                                           // the stars over the colours
      side.HL(starsSpot);
      side.HL(colourSpot);
      dWb top = dWb.IwV(10);                                           // the artwork, then the stars and colours
      top.HL(artSpot);
      top.HL(side);
      top.JJY();
      dWb column = dWb.UNj(0);                                         // dev.13: the gaps their own (the drag bar is one)
      column.HL(dnF.cfM(new TopRow(top, menu), 0, 0, 0, 9));          // right-click: Copy / Paste; 9 px to the notes,
                                                                       // as over the title (dev.11)
      column.HL(notesBox);
      column.HL(new DragBar(new Between()));                           // the gap between the cards: drag it (dev.13)
      column.HL(tasksBox);
      dve content = dnF.cfM(column, 4, 4, 2, 6);
      Panel.disposedWhenReplaced(content);                            // the cards in it with it, when made again
      body.cfM(content);
      logAt = ticks + LOG_AFTER;                                       // the heights logged again, once fitted
      artwork(f);
      showStars();
      showColour();
   }

   /** A card's height (logical px) for what it says it needs, between LEAST and MOST. */
   private static long fitted(long px) {
      return Math.max(LEAST, Math.min(MOST, px));
   }

   /**
    * The cards' heights: as they ask, unless that is more than their room (cardsRoom). Then the room is shared:
    * a card asking for less than half of it gets what it asks, the other the rest; both asking for more, half
    * each (never under LEAST); a folded card stays folded. Told to their boxes (Share.height lays the tab out
    * again only when a height changes). On each need and each tick: the window, and Bitwig's comments, change.
    */
   private void refit() {
      try {
         Panel.Share notesBox = notesShare;
         Panel.Share tasksBox = tasksShare;
         if (notesBox == null || tasksBox == null || pair == null) {
            return;
         }
         long limit = cardsRoom(notesBox, tasksBox);
         if (limit == limitUsed) {
            return;
         }
         limitUsed = limit;
         boolean notesShut = notesFolded && notesCardShown != null;
         boolean tasksShut = tasksFolded && tasksCardShown != null;
         long notes = notesShut ? FOLDED_HEIGHT : notesWant;
         long tasks = tasksShut ? FOLDED_HEIGHT : tasksWant;
         if (allSpace && limit != Long.MAX_VALUE) {                    // Use All Space: the rest of the tab is ours
            if (!notesShut) {
               notes = Math.max(notes, limit - tasks);                 // the notes take it (more lines to type in)
            } else if (!tasksShut) {
               tasks = Math.max(tasks, limit - notes);
            }
         }
         if (split >= 0 && !notesShut && !tasksShut) {                 // dev.13: where the drag bar was left
            long total = Math.min(notes + tasks, limit);
            if (total >= 2 * LEAST) {
               notes = Math.max(LEAST, Math.min(total - LEAST, Math.round(total * split / 1000.0)));
               tasks = total - notes;
            }
         }
         if (notes + tasks > limit && !(notesShut && tasksShut)) {
            long half = limit / 2;
            if (notesShut) {
               tasks = limit - notes;                                  // a folded card stays folded: the other has the rest
            } else if (tasksShut) {
               notes = limit - tasks;
            } else if (notes <= half) {
               tasks = limit - notes;
            } else if (tasks <= half) {
               notes = limit - tasks;
            } else {
               notes = half;
               tasks = limit - half;
            }
            notes = notesShut ? notes : Math.max(LEAST, notes);
            tasks = tasksShut ? tasks : Math.max(LEAST, tasks);
         }
         notesBox.height(notes);
         tasksBox.height(tasks);
      } catch (Throwable t) {
         ProjectPreview.once("fitting the panel section's cards", t);
      }
   }

   /**
    * The cards' room (logical px): the Info tab less what Bitwig's page needs (its fields, and its Comments' every
    * line and one more: pageNeed) and less the rest of the section (its title, the artwork row, the gaps). Half
    * the tab while the page's need can't be told. Long.MAX_VALUE until the tab is laid out (then the cards are as
    * they ask, and fitted again at the next tick).
    */
   private long cardsRoom(Panel.Share notesBox, Panel.Share tasksBox) {
      dve column = RbC();
      long unit = eLY(1000L);
      if (column == null || column.yiX() <= 0 || yiX() <= 0 || unit <= 0) {
         return Long.MAX_VALUE;
      }
      long rest = yiX() - notesBox.yiX() - tasksBox.yiX();              // device px
      long pageNeeds = pageNeed();
      long room = pageNeeds > 0
            ? column.yiX() - pageNeeds - rest                          // all Bitwig's page leaves, its comments in sight
            : column.yiX() / 2 - rest;                                 // (its need not known: half the tab)
      return Math.max(2 * LEAST, room * 1000 / unit);
   }

   /**
    * The height (device px) Bitwig's page needs: as it is now, with each multi-line text box (its Comments) as
    * tall as all its lines and COMMENTS_SPARE more (an empty one: one line; with Use All Space: one line, whatever
    * it holds). 0 while it can't be told (not laid out yet, no such box).
    */
   private long pageNeed() {
      if (page == null || page.yiX() <= 0) {
         return 0;
      }
      List<ecR> boxes = textBoxes();
      if (boxes.isEmpty()) {
         return 0;
      }
      long need = page.yiX();
      for (ecR box : boxes) {
         ecl view = box.QOl();
         int line = view == null ? 0 : view.FFu();
         if (line <= 0 || box.yiX() <= 0) {
            return 0;
         }
         long lines;
         if (allSpace || blank(view)) {
            lines = 1;                                                 // one line to type on
         } else {
            lines = Math.max(1, view.EUG()) + COMMENTS_SPARE;          // its lines as wrapped, and one to type on
         }
         need += lines * line + eLY(COMMENTS_EDGES) - box.yiX();
      }
      return need;
   }

   /** Whether a text box holds nothing but spaces and empty lines (its text: ecl.SiF(), the text it shows). */
   private static boolean blank(ecl view) {
      var text = view.SiF();
      String all = text == null ? null : text.UNj();
      return all == null || all.isBlank();
   }

   /** The page's multi-line text boxes, looked for in it once (it is made once, with the panel). */
   private List<ecR> textBoxes() {
      if (textBoxes == null || textBoxes.isEmpty()) {
         List<ecR> found = new ArrayList<>();
         find(page, found, 0);
         textBoxes = found;
      }
      return textBoxes;
   }

   private static void find(dve widget, List<ecR> found, int depth) {
      if (widget == null || depth > 12) {
         return;
      }
      if (widget instanceof ecR box) {
         found.add(box);
         return;                                                       // (its own parts are not looked into)
      }
      for (Object child : widget.jm_()) {
         if (child instanceof dve part) {
            find(part, found, depth + 1);
         }
      }
   }

   /** No taller than its least height (its cards as fitted): Bitwig's page above it takes the rest of the tab. */
   @Override
   public tfK nj_() {
      tfK most = super.nj_();                                          // Bitwig's own
      try {
         return new tfK(most.FzB(), super.mL_().IwV());
      } catch (Throwable t) {
         ProjectPreview.once("the panel section's height", t);
         return most;
      }
   }

   // ------------------------------------------------------------------ artwork

   /** The artwork square at once (how to add one), the image once it is read (off the UI thread). As the Dashboard's. */
   private void artwork(File f) {
      artSpot.cfM(new ArtworkSpot(ART, null, f, image -> useArtwork(f, image), null));
      ProjectPreview.background(() -> {
         File image = Artwork.find(f);
         java.awt.image.BufferedImage loaded = image == null ? null : Artwork.load(image);
         if (loaded == null) {
            return;
         }
         boolean own = Artwork.isOwn(image, f);                        // a folder's shared image isn't removed here
         ProjectPreview.ui(() -> {
            try {
               if (f.equals(file) && !L_()) {
                  artSpot.cfM(new ArtworkSpot(ART, loaded, f, chosen -> useArtwork(f, chosen),
                        own ? () -> removeArtwork(f) : null));
               }
            } catch (Throwable t) {
               ProjectPreview.once("the panel section's artwork", t);
            }
         });
      });
   }

   private void removeArtwork(File f) {
      ProjectPreview.background(() -> {
         Artwork.remove(f);
         String at = artStampOf(f);
         ProjectPreview.ui(() -> {
            if (f.equals(file)) {
               artStamp = at;                                          // our own change: not read back as one
               artwork(f);
            }
         });
      });
   }

   private void useArtwork(File f, File image) {
      ProjectPreview.background(() -> {
         if (Artwork.use(image, f)) {
            String at = artStampOf(f);
            ProjectPreview.ui(() -> {
               if (f.equals(file)) {
                  artStamp = at;
                  artwork(f);
               }
            });
         }
      });
   }

   /** The image the project shows (its own, or its folder's) as path, size and date; "" for none. Off the UI thread. */
   private static String artStampOf(File f) {
      File image = Artwork.find(f);
      return image == null ? "" : image.getPath() + ":" + image.length() + ":" + image.lastModified();
   }

   // ------------------------------------------------------------------ stars

   private void showStars() {
      if (stars < 0) {
         starsSpot.cfM(Panel.small(""));
         return;
      }
      dWb row = dWb.IwV(0);
      List<dAa> shown = new ArrayList<>();
      for (int i = 1; i <= 5; i++) {
         int n = i;
         dAa star = dAa.mtS();
         star.TMF(i <= stars ? "favorite_on.svg" : "favorite_off.svg"); // the browser's own stars
         star.Hnt(() -> rate(n));
         star.tp2(Panel.ICON_HOVER);                                   // an icon button: no button background
         shown.add(star);
         row.HL(new Panel.Box(star, STAR, STAR));
      }
      row.JJY();
      starsSpot.cfM(row);
      try {
         eff colours = Panel.theme().BAa();                            // tinted as the Dashboard's
         eeY on = colours.cfM("Accent (default)");
         eeY off = colours.x3t();
         if (off == null) {
            off = colours.Dah();
         }
         for (int i = 0; i < shown.size(); i++) {
            shown.get(i).VpW().setValue(i < stars && on != null ? on : off);
         }
      } catch (Throwable t) {
         ProjectPreview.once("the panel section's star colours", t);
      }
   }

   /** A star clicked: the project rated so (the star it has already: no stars), saved beside it. */
   private void rate(int n) {
      try {
         File f = file;
         if (f == null || stars < 0) {
            return;
         }
         int rating = n == stars ? 0 : n;
         Rating.write(f, rating);
         stars = rating;
         showStars();
      } catch (Throwable t) {
         ProjectPreview.once("rating the open project", t);
      }
   }

   // ------------------------------------------------------------------ colour

   private void showColour() {
      colourSpot.cfM(colour >= 0 && marks != null ? new Colours(colour, marks) : Panel.small(""));
   }

   /** A colour clicked: given to the project's folder in Project Browser's colours (the one it has: none). */
   private void pick(int c) {
      try {
         File f = file;
         if (f == null || colour < 0) {
            return;
         }
         int value = c == colour ? 0 : c;
         colour = value;
         showColour();
         Panel.note("the open project's colour set in the panel: " + (value > 0 ? BrowserColours.NAMES[value - 1] : "none"));
         ProjectPreview.files(() -> {
            BrowserColours.set(f.getParentFile(), value);
            long at = BrowserColours.stamp();
            ProjectPreview.ui(() -> coloursStamp = at);                // our own write: not read back as a change
         });
      } catch (Throwable t) {
         ProjectPreview.once("giving the open project a colour", t);
      }
   }

   /** The seven colours side by side: the project's ringed, the others dimmed. A click picks one. */
   private final class Colours extends dWb {
      private static final long STEP = 16;          // each colour's room
      private static final long DOT = 11;           // a colour's circle
      private static final long TALL = 16;
      private final int chosen;
      private final int[] argb;

      Colours(int chosen, int[] argb) {
         super();
         FzB(IBe.cfM);                                                 // a row (of nothing: painted)
         H_();
         this.chosen = chosen;
         this.argb = argb.clone();
      }

      private tfK size() {
         return new tfK(eLY(STEP * argb.length), eLY(TALL));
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

      @Override
      public void cfM(SYo g) {
         super.cfM(g);
         try {
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            double step = STEP * u;
            double r = DOT * u / 2;
            double y = yiX() / 2.0;
            iok white = new iok(0xFFFFFFFF);
            iok dark = new iok(0xFF202020);
            for (int i = 0; i < argb.length; i++) {
               double x = step * i + step / 2;
               iok c = new iok(argb[i]);
               if (i + 1 == chosen) {
                  circle(g, x, y, r + 1.5 * u, white);                 // the project's: a ring round it
                  circle(g, x, y, r, c);
               } else {
                  circle(g, x, y, r * 0.8, c.cfM(dark, 0.45f));        // the others: smaller, dimmed
               }
            }
         } catch (Throwable t) {
            ProjectPreview.once("the panel section's colours", t);
         }
      }

      private void circle(SYo g, double x, double y, double r, iok c) {
         g.nVd();
         g.MRY(x, y, r);
         g.Hnt(c);
         g.wGc();
      }

      @Override
      public boolean cfM(double x, double y, eoV keys) {               // a left press: taken
         try {
            return true;
         } catch (Throwable t) {
            return false;
         }
      }

      @Override
      public void cfM(dJH press) {                                     // which colour, then it is set
         try {
            long step = eLY(STEP);
            int at = step <= 0 ? -1 : (int) (press.hbP() / step);
            if (at >= 0 && at < argb.length) {
               int c = at + 1;
               ProjectPreview.ui(() -> pick(c));
            }
         } catch (Throwable t) {
            ProjectPreview.once("a colour clicked in the panel", t);
         }
      }
   }

   /**
    * The artwork row (artwork, stars, colours) with its right-click menu: Copy and Paste Notes, Tasks and Artwork
    * (Panel.MenuArea's), then the section's Use All Space (dev.12; first here until dev.11). Bitwig asks the widgets under the mouse for a
    * menu (ja_), the nearest first, and each adds its items (cfM(dKW, eoV)), as on Panel.Share.
    */
   /**
    * What the drag bar between the cards moves (0.3.0-dev.13: "can we make the gap between notes and tasks
    * dragable"; one split for every project, as he picked). The room the two cards have together stays; the
    * drag hands it from one to the other, each keeping LEAST. The split is kept as the notes' share of that
    * room, so it holds when the tab or Bitwig's comments change its size. A double-click: none (the cards size
    * themselves, as before). Nothing while either card is folded.
    */
   private final class Between implements DragBar.Split {
      @Override
      public boolean active() {
         try {
            return notesShare != null && tasksShare != null && notesCardShown != null && tasksCardShown != null
                  && !notesFolded && !tasksFolded;
         } catch (Throwable t) {
            ProjectPreview.once("the drag bar: active", t);
            return false;
         }
      }

      @Override
      public void start() {
         try {
            long unit = eLY(1000L);
            if (unit <= 0 || notesShare == null || tasksShare == null) {
               dragTotal = 0;
               return;
            }
            dragNotes = notesShare.yiX() * 1000 / unit;
            dragTotal = dragNotes + tasksShare.yiX() * 1000 / unit;
            dragMoved = false;
         } catch (Throwable t) {
            ProjectPreview.once("the drag bar: start", t);
         }
      }

      @Override
      public void move(double down) {
         try {
            if (dragTotal < 2 * LEAST || (!dragMoved && Math.abs(down) < 1)) {
               return;
            }
            dragMoved = true;
            long notes = Math.max(LEAST, Math.min(dragTotal - LEAST, dragNotes + Math.round(down)));
            split = (int) Math.round(notes * 1000.0 / dragTotal);
            splitDirty = true;
            limitUsed = -1;
            refit();
         } catch (Throwable t) {
            ProjectPreview.once("the drag bar: move", t);
         }
      }

      @Override
      public void automatic() {
         try {
            if (split < 0) {
               return;
            }
            split = -1;
            splitDirty = true;
            limitUsed = -1;
            refit();
         } catch (Throwable t) {
            ProjectPreview.once("the drag bar: automatic", t);
         }
      }
   }

   /** The drag bar's split kept, for every project (Bitwig's settings for the mod). */
   private void keepSplit() {
      splitDirty = false;
      try {
         var settings = Fold.store();
         if (settings != null) {
            settings.putInt(SPLIT, split);
         }
         ProjectPreview.log(split < 0 ? "Project Panel: Notes and Tasks size themselves again"
               : "Project Panel: Notes and Tasks split at " + (split / 10) + " % of their room", null);
      } catch (Throwable t) {
         ProjectPreview.once("keeping the drag bar's split", t);
      }
   }

   /**
    * Use All Space (ticked while on) on a right-click anywhere in the section, after the items of what is under
    * the mouse (0.3.0-dev.12: "the right click area for use all space is very small"; only the artwork row had it
    * until dev.11): the title, the artwork row, the gaps, the cards.
    */
   @Override
   public boolean ja_() {                                              // protected in Bitwig; public in the compile jar
      try {
         return true;
      } catch (Throwable t) {
         return false;
      }
   }

   @Override
   public void cfM(dKW items, eoV event) {                             // protected in Bitwig; public in the compile jar
      try {
         items.cfM("Use All Space", () -> ProjectPreview.ui(this::allSpace), new bDS(allSpace));
         items.cfM("Black Backgrounds", () -> ProjectPreview.ui(this::blackOrGrey), new bDS(Look.black()));   // dev.14
      } catch (Throwable t) {
         ProjectPreview.once("the panel section's menu items", t);
      }
   }

   /** The cards black or grey (the gear's "Black backgrounds", here in the section's right-click menu: dev.14). */
   private void blackOrGrey() {
      try {
         boolean black = Look.black();
         Look.black(!black);
         ProjectPreview.log(black ? "the cards grey" : "the cards black", null);
         jbi();                                                        // the section and its cards drawn again
         Object notes = notesCardShown;
         if (notes instanceof dve card) {
            card.jbi();
         }
         Object tasks = tasksCardShown;
         if (tasks instanceof dve card) {
            card.jbi();
         }
      } catch (Throwable t) {
         ProjectPreview.once("the panel section's Black Backgrounds", t);
      }
   }

   private final class TopRow extends dWb {
      private final java.util.function.Supplier<Carry.Pair> menu;

      TopRow(dve content, java.util.function.Supplier<Carry.Pair> menu) {
         super();
         this.menu = menu;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      @Override
      public boolean ja_() {                                           // protected in Bitwig; public in the compile jar
         try {
            return true;
         } catch (Throwable t) {
            return false;
         }
      }

      @Override
      public void cfM(dKW items, eoV event) {                          // protected in Bitwig; public in the compile jar
         try {
            Panel.MenuArea.add(menu, items);                           // Use All Space follows: the section's own
         } catch (Throwable t) {
            ProjectPreview.once("the panel section's menu items", t);
         }
      }
   }

   // ------------------------------------------------------------------ changes made elsewhere

   /**
    * Every two seconds: the stars, colours and artwork as their files now are (the Dashboard, Project Browser, a
    * paste or another program may have changed them). Sizes and dates first, off the UI thread; a file read only
    * when they changed. The notes and tasks cards follow their own files (NotesEditor.follow, TasksCard.tick).
    */
   private void look() {
      File f = file;
      if (f == null || looking || pair == null) {
         return;
      }
      looking = true;
      String ratingBefore = ratingStamp;
      long coloursBefore = coloursStamp;
      String artBefore = artStamp;
      ProjectPreview.files(() -> {
         int rating = -1;
         int c = -2;
         int[] seven = null;
         String ratingAt = null;
         long coloursAt = coloursBefore;
         String artAt = artBefore;
         try {
            File rf = Rating.fileFor(f);
            ratingAt = stampOf(rf);
            if (!ratingAt.equals(ratingBefore) || Notes.waitingFile(rf)
                  || Math.abs(System.currentTimeMillis() - rf.lastModified()) <= 3000) {
               rating = Rating.read(f);
            }
            coloursAt = BrowserColours.stamp();
            if (coloursAt != coloursBefore) {
               c = BrowserColours.colourOf(f.getParentFile());
               seven = c >= 0 ? BrowserColours.marks() : null;
            }
            artAt = artStampOf(f);
         } catch (Throwable t) {
            ProjectPreview.once("looking at the open project's files", t);
         }
         String ra = ratingAt, aa = artAt;
         int r = rating, cc = c;
         int[] m = seven;
         long ca = coloursAt;
         ProjectPreview.ui(() -> {
            looking = false;
            try {
               if (!f.equals(file) || L_()) {
                  return;
               }
               if (ra != null) {
                  ratingStamp = ra;
               }
               coloursStamp = ca;
               if (r >= 0 && stars >= 0 && r != stars) {
                  stars = r;
                  showStars();
               }
               if (cc != -2) {
                  colour = cc;
                  marks = m;
                  showColour();
               }
               if (aa != null && !aa.equals(artStamp)) {
                  artStamp = aa;
                  Panel.note("the open project's artwork changed: shown again");
                  artwork(f);
               }
            } catch (Throwable t) {
               ProjectPreview.once("showing the open project's files as they now are", t);
            }
         });
      });
   }

   private static String stampOf(File file) {
      return file.length() + ":" + file.lastModified();
   }

   // ------------------------------------------------------------------ on the screen

   @Override
   public boolean onScreen() {
      return onScreen;
   }

   @Override
   public void iA_() {                                                 // protected in Bitwig; public in the compile jar
      onScreen = true;
      try {
         super.iA_();
      } catch (Throwable t) {
         ProjectPreview.once("the panel section coming on the screen", t);
      }
      ProjectPreview.ui(() -> {                                        // the Info tab opened: its files now, not in
         try {                                                         // half a second
            if (!L_()) {
               tick();
            }
         } catch (Throwable t) {
            ProjectPreview.once("the panel section shown", t);
         }
      });
   }

   @Override
   public void iB_() {
      onScreen = false;
      try {
         super.iB_();
      } catch (Throwable t) {
         ProjectPreview.once("the panel section going off the screen", t);
      }
   }
}
