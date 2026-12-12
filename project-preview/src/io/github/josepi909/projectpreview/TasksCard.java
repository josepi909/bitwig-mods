package io.github.josepi909.projectpreview;

import bitwig.obf.bDS;                                                  // an on/off value (a tick box's)
import bitwig.obf.dzv;                                                  // Bitwig's tick box
import bitwig.obf.dAa;                                                  // a button: text and/or icon, and a click action
import bitwig.obf.dKW;                                                  // a right-click menu, as it is made
import bitwig.obf.dJJ;                                                  // the mouse entering a widget
import bitwig.obf.dJL;                                                  // the mouse leaving it
import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dnF;                                                  // a padding around one widget: left, right, top, bottom
import bitwig.obf.dnI;                                                  // a holder of one widget, swapped at will
import bitwig.obf.doW;                                                  // a click's action: its name, what it does
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.ecg;                                                  // a text's text, as typed
import bitwig.obf.ecM;                                                  // told of each change to a text's text
import bitwig.obf.ecl;                                                  // Bitwig's multi-line label (wraps between words)
import bitwig.obf.ecV;                                                  // Bitwig's single-line text field (its own value)
import bitwig.obf.edw;                                                  // the field's commit (Enter), with its text
import bitwig.obf.eeY;                                                  // a theme colour
import bitwig.obf.efu;                                                  // a theme font
import bitwig.obf.eoJ;                                                  // what a click action is asked for
import bitwig.obf.eoV;                                                  // a click's modifier keys
import bitwig.obf.foz;                                                  // an event listener
import bitwig.obf.iok;                                                  // a colour
import com.bitwig.base.geom.IBe;                                        // a box's direction
import com.bitwig.base.geom.tfK;                                        // a size: width, height
import com.bitwig.graphics.Hpk;                                         // a font at the drawing's scale
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface
import com.bitwig.graphics.xWe;                                         // its rounded-rectangle helper

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * A project's tasks in a card like the notes card, on the Dashboard: a TASKS label, one row per task (a
 * tickbox, the task, a cross to remove it), and after the last task the next one's row: a + and a field
 * (type a task and press Enter, or click the +, to add it). The list scrolls when there are more than fit
 * (Bitwig's scroll view, its bar kept thin: see Scrolling); a task added scrolls it to the bottom, so the
 * field stays in sight. Double-click a task to change its text in place (see startEdit). How many are done
 * shows at the card's bottom. Ticking, adding, changing and removing are saved through Tasks; the card reads
 * the file again now and then, so a change made in another window's Dashboard or in a text editor shows up.
 */
final class TasksCard extends dWb implements Recorder.OnScreen {
   private static final long ROW_HEIGHT = 20;
   private static final long LEAST = 70;     // the least the card lays out in (the panel's LEAST_HEIGHT)
   private static final long ICON_WIDTH = 20;
   private static final long CROSS_WIDTH = 8;     // the crosses' column, at the right, right after the text (14,
                                                  // 4 px after it, until dev.20: a long task wrapped ~14 px early)
   private static final int RIGHT_PAD = 3;        // the card's inside right edge (7 until dev.20)
   private static final int BOTTOM_PAD = 4;       // under the count (7 until 0.2.0-dev.21: "move 1 of 5 down a bit
                                                  // more"); the recordings card's bar ends as far up (BAR_UNDER)
   private static final int COUNT_PAD = 1;        // "1 of 4 done" ending where the crosses end (dev.21: 10, 9 px
                                                  // short of them once they had moved right)
   private static final long CROSS_LIFT = 2;      // the cross raised off the row's middle, onto its text's line
   private static final String HOVER = "Hover Icon button (brighter)";
   private static final long ADD_GAP = 8;         // between the last task and the add row
   private static final long ROW_GAP = 4;         // between one task and the next

   private final Supplier<File> project;     // the .bwproject, or null while there is none
   private final long width;                 // logical px
   private final long height;                // logical px; below 0: as tall as it is given
   /** Told the height (logical px) the card needs to show all its tasks, when that changes (see Fold). */
   java.util.function.LongConsumer need;
   private final Fold.Need told = new Fold.Need();
   private final dnI count = dnI.meo();      // "2 of 5 done", at the bottom
   private dWb countRow;                     // ... its row: out of sight in the cards' compact view (compact)
   private boolean compact;
   private dnI arrowSpot;                    // the fold arrow, left of the label (null: a card that doesn't fold)
   private dnI foldedCount;                  // "2 of 5 done" beside the label while folded (null: no fold)
   private boolean folded;                   // folded to its label row (the Project Panel's cards: fold)
   private long foldedHeight;                // ... its height then (logical px)
   private String countText = "";            // "2 of 5 done", or "" with no task
   private final dnI adding = dnI.meo();     // the add row (after the last task), or why there is none
   private final ListArea area = new ListArea();
   private ecV field;                        // the add row's field: emptied after each task added (see empty)
   private dWb addRow;
   private Tasks.Task editing;               // the task being changed in place (its row shows editor), or null
   private InlineText editor;                // ... the text it is changed in
   private dnI editorSpot;                   // ... the field's spot in the row: emptied to let it go (disposed)
   private Carry.Pair pair;                  // the notes card beside it, for Copy and Paste Notes, Tasks and Artwork

   private File file;                        // the project the tasks are shown for
   private List<Tasks.Task> tasks = new ArrayList<>();
   private String shownText = "";            // the file's text the list was made from (or saved as)
   private int changes;                      // counts the list's loads and saves: a look begun before one is let be
   private boolean looking;                  // a look at the tasks file is under way, off the UI thread
   private File stampFor;                    // the project whose tasks file was last read by tick, and that
   private String stamp;                     // file's size and time then (null: not read): see tick
   private volatile boolean onScreen;        // false until Bitwig tells the card it comes on or goes off the screen
   private boolean toEnd;                    // a task was added: the list goes to its bottom once drawn
   private Boolean addShown;                 // whether the add row is in (it is put in only when that changes)

   /** With the tasks file's text already read (off the UI thread), or null to read it here. */
   static dve card(Supplier<File> project, long width, long height, String text, Carry.Pair pair) {
      return card(project, width, height, text, pair, false);
   }

   /** With foldable: a place for a fold arrow left of the label (0.3.0-dev.3, the Project Panel's card: fold). */
   static dve card(Supplier<File> project, long width, long height, String text, Carry.Pair pair, boolean foldable) {
      try {
         TasksCard card = new TasksCard(project, width, height, text, foldable);
         card.pair = pair;
         if (pair != null) {
            pair.tasks = card;                                         // Copy and Paste Notes, Tasks and Artwork (Carry)
         }
         return card;
      } catch (Throwable t) {
         ProjectPreview.once("the tasks card", t);
         return Panel.small("");
      }
   }

   private TasksCard(Supplier<File> project, long width, long height, String text, boolean foldable) {
      super();
      this.project = project;
      this.width = width;
      this.height = height;
      FzB(IBe.MRY);                                                    // a column
      H_();

      dWb top = dWb.IwV(foldable ? 0 : 2);                             // a row: the label
      if (foldable) {
         arrowSpot = dnI.meo();
         top.HL(dnF.cfM(arrowSpot, 0, 2, 0, 0));                       // the fold arrow, then the label
      }
      top.HL(dnF.cfM(Panel.label("Tasks"), 3, 0, 0, 0));
      top.JJY();
      if (foldable) {
         foldedCount = dnI.meo();                                      // how many are done, while folded
         top.HL(foldedCount);
      }
      dWb bottom = dWb.IwV(0);                                         // a row: ... how many are done, at the right
      bottom.JJY();
      bottom.HL(count);
      countRow = bottom;

      newAddRow();

      dWb column = dWb.UNj(4);
      column.HL(dnF.cfM(top, 0, 0, 0, Panel.UNDER_LABEL - 2));         // the first task in line with the other cards'
      column.cfM(area, 1.0f);                                          // the rows and the add row: the room there is
      column.HL(bottom);
      HL(dnF.cfM(column, 7, RIGHT_PAD, 9, BOTTOM_PAD));                // the label 9 px down, as the other cards'

      file = ask();
      if (text != null && file != null) {
         show(text);
      } else {
         load();
      }
      Recorder.follow(this, TasksCard::tick);                          // twice a second while it is on the screen
   }

   /**
    * The cards' compact view, or not (0.2.0-dev.7: "when in compacted view hide the x of x done in tasks"):
    * in it the row that says how many tasks are done is out of sight, and the tasks have its room.
    */
   void compact(boolean now) {
      try {
         if (now == compact || countRow == null || L_()) {
            return;
         }
         compact = now;
         countRowShown();                                              // visible, or not (Bitwig lays the card out)
      } catch (Throwable t) {
         ProjectPreview.once("the tasks card's compact view", t);
      }
   }

   /**
    * The row that says how many tasks are done: in sight with tasks, outside the compact view. With no task
    * it says nothing, and is out of the layout (0.2.0-dev.8: an empty card ends under its add row, "the + on
    * the lowest line").
    */
   private void countRowShown() {
      if (countRow != null) {
         countRow.t_(!compact && !folded && !tasks.isEmpty());
      }
      if (foldedCount != null) {
         foldedCount.cfM(folded && !countText.isEmpty()
               ? dnF.cfM(Panel.label(countText), 0, COUNT_PAD, 0, 0) : Panel.small(""));
      }
   }

   /**
    * 0.3.0-dev.3 (asked: "collapse should be on note and tasks separately"): folded, the card is its label row
    * (the arrow, TASKS, how many are done at the right) and the given height; open, as before. The arrow
    * calls click. The tasks, the add row and the count under them are out of sight while folded.
    */
   void fold(boolean now, long height, Runnable click) {
      try {
         if (arrowSpot == null || L_()) {
            return;
         }
         folded = now;
         foldedHeight = height;
         arrowSpot.cfM(new Panel.FoldButton(now, click));
         area.t_(!now);
         countRowShown();
         iQ_();                                                        // its sizes asked again (mL_)
      } catch (Throwable t) {
         ProjectPreview.once("folding the tasks card", t);
      }
   }

   /** The add row: a +, and an empty field (Enter adds what was typed). Made again only once disposed. */
   private void newAddRow() {
      ecV typing = ecV.bB();                                           // a field with a value of its own
      typing.IwV((foz) event -> {                                      // Enter: the text typed
         try {
            if (event instanceof edw commit) {
               add(commit.Hnt(), "Enter");
            }
         } catch (Throwable t) {
            ProjectPreview.once("adding a task", t);
         }
      });
      try {
         typing.xlY().cfM(true);                                       // keeps the keyboard after Enter (ecH.MRY;
      } catch (Throwable t) {                                          // without it Enter drops it: ecH.LzO wmd())
         ProjectPreview.once("the task field keeping the keyboard", t);
      }
      dAa plus = dAa.mtS();
      plus.TMF("add.svg");
      plus.Hnt(this::addTyped);
      plus.tp2(HOVER);
      dWb row = dWb.IwV(4);                                            // a row: +, the field
      row.HL(new Panel.Box(plus, ICON_WIDTH, ROW_HEIGHT));
      row.cfM(typing, 1.0f);
      Panel.disposedWhenReplaced(row);                                 // the field's scroll view, let go with it
      field = typing;
      addRow = row;
   }

   // ------------------------------------------------------------------ the list

   private File ask() {
      try {
         return project.get();
      } catch (Throwable t) {
         ProjectPreview.once("finding the project's file (tasks)", t);
         return null;
      }
   }

   private void load() {
      show(file == null ? "" : Tasks.text(file));
   }

   private void show(String text) {
      if (editor != null) {                                            // not while editing (tick waits), but if so:
         InlineText was = editor;                                      // the list as read wins
         editing = null;
         editor = null;
         letGo(was);
      }
      changes++;
      shownText = text;
      tasks = Tasks.parse(shownText);
      rebuild();
   }

   @Override
   public boolean onScreen() {
      return onScreen;
   }

   /*
    * A right-click in the card off a task: the card has no menu of its own. Bitwig opens the menu of the
    * deepest widget under the mouse that has one (dve.nVd: the first with hDc, which is ja_ unless a widget
    * says otherwise), makes its items (cfM(menu, x, y, event)), then, if that widget lets it (jb_), asks
    * each widget above it with a menu (ja_) for theirs (cfM(menu, event)). The card's share (Panel.Share)
    * has Copy and Paste Notes, Tasks and Artwork. Until dev.21 the card had the menu itself and let nothing
    * above it in (jb_ false), so its items, made in cfM(menu, event), were never asked for: no menu showed.
    * The add field's Cut, Copy and Paste get the share's two under them. A task's row keeps its own menu
    * (TaskRow: Pin Task or Unpin Task, then the same two; nothing above it).
    */

   /** The tasks as they are now (for Copy Notes and Tasks), a task being changed in place saved first. */
   List<Tasks.Task> snapshot() {
      settled(null);
      return new ArrayList<>(tasks);
   }

   /**
    * Tasks pasted from another project (Paste Notes and Tasks): done or not as they were, pinned ones under
    * the pinned ones here, the others at the bottom, as many as the list takes (Tasks.MAX_TASKS).
    */
   void append(List<Tasks.Task> more) {
      try {
         settled(null);
         if (file == null || more == null || more.isEmpty()) {
            return;
         }
         for (Tasks.Task task : more) {
            if (tasks.size() >= Tasks.MAX_TASKS) {
               break;
            }
            Tasks.Task copy = new Tasks.Task(task.done(), task.text(), task.pinned());   // one of its own
            if (copy.pinned()) {
               int top = 0;
               while (top < tasks.size() && tasks.get(top).pinned()) {
                  top++;
               }
               tasks.add(top, copy);
            } else {
               tasks.add(copy);
            }
         }
         toEnd = true;
         save();
      } catch (Throwable t) {
         ProjectPreview.once("pasting tasks", t);
      }
   }

   @Override
   public void iA_() {                                                 // protected in Bitwig; public in the compile jar
      onScreen = true;
      try {
         super.iA_();
      } catch (Throwable t) {
         ProjectPreview.once("the tasks card coming on the screen", t);
      }
   }

   @Override
   public void iB_() {
      onScreen = false;
      try {
         super.iB_();
      } catch (Throwable t) {
         ProjectPreview.once("the tasks card going off the screen", t);
      }
   }

   /**
    * Twice a second: the project's file, and its tasks file, as they now are. The tasks file is read off the
    * UI thread (the project may be on a disk that has to wake up), and shown if the list hasn't changed since.
    *
    * 0.2.0-dev.42: its size and time are asked first, and it is read only when they differ from the last
    * read's (until then the whole file, twice a second, for as long as the card was in sight). Read all the
    * same while a text waits to be written to it (another card's change: Notes hands that text over, no
    * disk), and while its time is within the last three seconds (a disk that keeps times to the second
    * can't tell two writes in one second apart, if the size stays: a task ticked, then unticked).
    */
   private void tick() {
      try {
         if (L_() || editor != null) {
            return;                                                    // disposed (replaced by a newer card), or a
         }                                                             // task is being changed: read again after
         File now = ask();
         if (!Objects.equals(now, file)) {
            file = now;                                                // saved, or saved under a new name
            load();
            return;
         }
         if (file == null || looking) {
            return;
         }
         looking = true;
         File looked = file;
         int seen = changes;
         String before = looked.equals(stampFor) ? stamp : null;       // as the file was when last read
         ProjectPreview.files(() -> {
            String text = null;
            String sized = null;
            boolean unchanged = false;
            try {
               File list = Tasks.fileFor(looked);
               long modified = list.lastModified();                    // (0 for no file)
               sized = list.length() + ":" + modified;
               if (sized.equals(before) && !Notes.waitingFile(list)
                     && Math.abs(System.currentTimeMillis() - modified) > 3000) {
                  unchanged = true;                                    // as last read: not read again
               } else {
                  text = Tasks.text(looked);
                  if (text.isEmpty() && list.length() > 0) {
                     text = null;                                      // there, but not read (too big, held):
                  }                                                    // the list is kept, not emptied
               }
            } finally {
               String read = text;
               String readAs = text == null ? null : sized;            // not read: read again at the next look
               boolean same = unchanged;
               ProjectPreview.ui(() -> {
                  looking = false;
                  if (same) {
                     return;
                  }
                  boolean settled = seen == changes && looked.equals(file)
                        && editor == null;                             // a task being changed meanwhile: not now
                  stampFor = looked;
                  stamp = settled ? readAs : null;                     // not compared now: read again next time
                  if (read != null && settled && !read.equals(shownText)) {
                     Panel.note("the tasks file changed on disk (another card, or by hand): read again");
                     show(read);                                       // changed in another card, or by hand
                  }
               });
            }
         });
      } catch (Throwable t) {
         looking = false;
         ProjectPreview.once("following the tasks file", t);
      }
   }

   private void save() {
      changes++;
      if (file != null) {
         shownText = Tasks.save(file, tasks);
      }
      rebuild();
   }

   private void add(String text, String how) {
      settled(null);
      String line = Tasks.clip(text);
      if (line.isEmpty() || file == null || tasks.size() >= Tasks.MAX_TASKS) {
         return;
      }
      tasks.add(new Tasks.Task(false, line));
      toEnd = true;                                                    // the new task and the field in sight
      save();
      Panel.note("a task added (" + how + ", " + line.length() + " characters)");
      ecV typed = field;
      ProjectPreview.ui(() -> empty(typed));                           // after the field's own event
   }

   /**
    * The field emptied for the next task; it keeps the keyboard (since dev.19: see newAddRow), so the next
    * one can be typed straight away.
    * Until dev.15 a new field took its place after each task, and the old one, taken out while it had the
    * keyboard, could go on taking the typing unseen: its old text came back with the next Enter. Bitwig's
    * field has a value of its own beside its text (edn.fJR), and puts the value back into the text when the
    * value changes (edl.LzO); Enter doesn't set the value (ecX.lYc only tells the listeners), so it is set to
    * the text typed first, then to nothing (setting "" to a value already "" would change nothing).
    */
   private void empty(ecV typed) {
      try {
         if (typed == null || typed.L_()) {
            return;                                                    // disposed: the card was replaced
         }
         String now = typed.VpW();                                     // its text, as typed
         if (now == null || now.isEmpty()) {
            return;
         }
         typed.E3(now);
         typed.E3("");
         String left = typed.VpW();
         if (left != null && !left.isEmpty()) {
            Panel.note("the task field didn't empty (" + left.length() + " characters left)");
         }
      } catch (Throwable t) {
         ProjectPreview.once("emptying the task field", t);
      }
   }

   /** The + : the text in the field, even before Enter. */
   private void addTyped() {
      try {
         add(field.VpW(), "+");                                        // the field's text, as typed
      } catch (Throwable t) {
         ProjectPreview.once("adding the typed task", t);
      }
   }

   /**
    * Where a task the rows were made from is in the list now, or -1 if it isn't there any more. A row's
    * actions (tick, cross, pin, edit) hold the task itself, not its place: the list may have been read
    * again from its file since (changed in another card, or by hand) while a menu was open or a double-click
    * waited, and a place would then be another task's. Not there: the action does nothing.
    */
   private int at(Tasks.Task task) {
      for (int i = 0; i < tasks.size(); i++) {
         if (tasks.get(i) == task) {
            return i;
         }
      }
      return -1;
   }

   private void toggle(Tasks.Task task) {
      try {
         task = settled(task);                                         // a task being changed: saved first
         int index = at(task);
         if (index >= 0) {
            tasks.set(index, new Tasks.Task(!task.done(), task.text(), task.pinned()));
            save();
         }
      } catch (Throwable t) {
         ProjectPreview.once("ticking a task", t);
      }
   }

   private void remove(Tasks.Task task) {
      try {
         task = settled(task);                                         // a task being changed: saved first
         int index = at(task);
         if (index >= 0) {
            tasks.remove(index);
            save();
         }
      } catch (Throwable t) {
         ProjectPreview.once("removing a task", t);
      }
   }

   /** Tasks made from text (Make Task, in the notes): at the bottom, the list scrolled to them. */
   void addTasks(List<String> lines) {
      try {
         if (file == null || lines == null || lines.isEmpty()) {
            return;
         }
         settled(null);
         for (String line : lines) {
            if (tasks.size() >= Tasks.MAX_TASKS) {
               break;                                                  // a list that long is no checklist
            }
            tasks.add(new Tasks.Task(false, Tasks.clip(line)));
         }
         toEnd = true;
         save();
      } catch (Throwable t) {
         ProjectPreview.once("making tasks from the notes", t);
      }
   }

   /**
    * A task pinned (to the top, under the tasks already pinned; not done) or unpinned (to just under the
    * pinned ones, so it stays in sight).
    */
   private void pin(Tasks.Task task, boolean on) {
      try {
         task = settled(task);
         int index = at(task);
         if (file == null || index < 0) {
            return;
         }
         tasks.remove(index);
         int top = 0;
         while (top < tasks.size() && tasks.get(top).pinned()) {
            top++;
         }
         tasks.add(top, new Tasks.Task(false, task.text(), on));
         save();
      } catch (Throwable t) {
         ProjectPreview.once("pinning a task", t);
      }
   }

   /**
    * A task double-clicked: its text becomes editable where it is (InlineText, wrapping as it did), with the
    * keyboard and the cursor at the end. Enter, or a click anywhere else (it loses the keyboard: jN_),
    * saves what it holds (finishEdit). Ticking, removing or pinning a task, or adding one, while a task is
    * being changed saves the change first (settled). Until dev.18 it was Bitwig's text prompt (Edit Task).
    * While a task is changed the card doesn't read the tasks file again (tick), so its row stays put.
    */
   private void startEdit(Tasks.Task task) {
      try {
         if (L_() || file == null || task == null || task == editing) {
            return;
         }
         Tasks.Task now = settled(task);                               // another task being changed: saved first
         if (at(now) < 0) {
            return;                                                    // not in the list any more (read again)
         }
         InlineText typing = new InlineText(now.text());
         typing.lost = () -> ProjectPreview.ui(() -> finishEdit(typing));   // after Bitwig's focus change
         editing = now;
         editor = typing;
         rebuild();
         ProjectPreview.ui(() -> focus(typing));                       // once it is in the card
         Panel.note("a task opened to change in place (" + now.text().length() + " characters)");
      } catch (Throwable t) {
         ProjectPreview.once("changing a task in place", t);
      }
   }

   /** The field given the keyboard, the cursor after its last letter. */
   private void focus(InlineText typing) {
      try {
         if (typing != editor || L_()) {
            return;                                                    // finished already, or the card replaced
         }
         if (!typing.takeKeyboard()) {
            Panel.note("a task's field didn't take the keyboard (click it to type)");
         }
      } catch (Throwable t) {
         ProjectPreview.once("giving a task's field the keyboard", t);
      }
   }

   /**
    * A change in place finished: the field's text saved as the task's (if it is still in the list, the text
    * isn't empty and it changed), the field let go and the row a task's text again. Returns the task as it now
    * is (the changed one, or the same), or null when it isn't in the list any more or the field was finished
    * already (each field is finished once: Enter, the click away and settled may all ask).
    */
   private Tasks.Task finishEdit(InlineText typing) {
      if (typing == null || typing != editor) {
         return null;
      }
      Tasks.Task task = editing;
      editing = null;
      editor = null;
      String typed = null;
      try {
         typed = typing.typed();
      } catch (Throwable t) {
         ProjectPreview.once("reading a task's field", t);
      }
      letGo(typing);
      try {
         int index = task == null ? -1 : at(task);
         String changed = typed == null ? "" : Tasks.clip(typed);
         if (index >= 0 && !changed.isEmpty() && !changed.equals(task.text())) {
            Tasks.Task now = new Tasks.Task(task.done(), changed, task.pinned());
            tasks.set(index, now);
            if (L_()) {
               changes++;                                              // the card replaced meanwhile (another
               if (file != null) {                                     // project clicked): saved, not redrawn
                  shownText = Tasks.save(file, tasks);
               }
            } else {
               save();
            }
            Panel.note("a task changed in place (" + changed.length() + " characters)");
            return now;
         }
         if (!L_()) {
            rebuild();
         }
         Panel.note(index < 0 ? "a task changed in place isn't in the list any more"
               : changed.isEmpty() ? "a task emptied in place: kept as it was (the cross removes it)"
               : "a task opened in place, left as it was");
         return index >= 0 ? task : null;
      } catch (Throwable t) {
         ProjectPreview.once("saving a task changed in place", t);
         return null;
      }
   }

   /**
    * A finished change let go: the keyboard dropped (dve.wmd: nothing if it hasn't it), then the text taken
    * out of its spot, which disposes it (Panel.disposedWhenReplaced; the rows it is in are only swapped out,
    * never disposed). dev.19's single-line field had a scroll view, which stayed registered until disposed.
    */
   private void letGo(InlineText typing) {
      try {
         typing.dropKeyboard();
      } catch (Throwable t) {
         ProjectPreview.once("a task's field letting the keyboard go", t);
      }
      try {
         dnI spot = editorSpot;
         editorSpot = null;
         if (spot != null) {
            spot.cfM(Panel.small(""));
         }
      } catch (Throwable t) {
         ProjectPreview.once("a task's field taken out", t);
      }
   }

   /**
    * A task being changed in place, saved before another change to the list. Returns the task to go on with:
    * the changed one if it was the one being changed, else the one given.
    */
   private Tasks.Task settled(Tasks.Task task) {
      if (editor == null) {
         return task;
      }
      Tasks.Task was = editing;
      Tasks.Task now = finishEdit(editor);
      return task != null && task == was && now != null ? now : task;
   }

   private void rebuild() {
      try {
         if (editor != null && editorSpot != null) {                   // made again while a task is changed: not
            InlineText was = editor;                                   // expected (each change to the list saves
            editing = null;                                            // the task first: settled), but if so the
            editor = null;                                             // field is let go, not put in twice
            letGo(was);
            Panel.note("a task's change in place let go (the list was made again meanwhile)");
         }
         int n = tasks.size();
         int done = 0;                                                 // of all the tasks, pinned ones too (left out
         for (Tasks.Task task : tasks) {                               // until dev.16): a pinned task is one still to
            done += task.done() && !task.pinned() ? 1 : 0;             // do, until it is unpinned and ticked
         }
         count.cfM(n == 0 ? Panel.small("") : dnF.cfM(Panel.label(done + " of " + n + " done"), 0, COUNT_PAD, 0, 0));
         countText = n == 0 ? "" : done + " of " + n + " done";
         countRowShown();
         List<dAa> pins = new ArrayList<>();                          // tinted once made

         dWb rows = dWb.UNj((int) ROW_GAP);                            // a column of tasks, a little apart
         if (file == null) {
            rows.HL(dnF.cfM(Panel.small("Kept once the project is saved."), 3, 0, 4, 0));
         } else if (n == 0) {
            rows.HL(dnF.cfM(Panel.small("No tasks yet: type one below, then Enter."), 3, 0, 4, 0));
         }
         for (int i = 0; i < n; i++) {
            Tasks.Task task = tasks.get(i);
            dAa cross = dAa.mtS();
            cross.TMF("checkbox_off.svg");                             // draws nothing: the cross is ours
            cross.Hnt(() -> remove(task));
            cross.tp2(HOVER);
            dWb row = dWb.IwV(0);                                      // a row: tickbox (or pin), 4 px, task, cross
            if (task.pinned()) {
               dAa pin = dAa.mtS();
               pin.TMF("pin2.svg");                                    // Bitwig's push-pin; no click (right-click
               pin.tp2(HOVER);                                         // the row to unpin it)
               pins.add(pin);
               row.HL(new PinBox(pin));
               row.Hnt(4L);
            } else {
               row.HL(new TickBox(task.done(), () -> toggle(task)));   // Bitwig's own tick box and its gap (dev.7: the
                                                                       // task's text at 24 px, as a pinned one's)
            }
            boolean struck = task.done() && !task.pinned();
            if (task == editing && editor != null) {                   // being changed: its text, editable, in a spot
               dnI spot = dnI.meo();                                   // of its own (emptied to let it go: letGo)
               dve box = new EditBox(editor);                          // wrapping as the task's text did
               Panel.disposedWhenReplaced(box);                        // let go when taken out (letGo)
               spot.cfM(box);
               editorSpot = spot;
               row.cfM(spot, 1.0f);
            } else {
               ecl text = Panel.wrapped(task.text(), struck ? Panel.dimColour() : Panel.noteColour());
               readOnly(text);                                         // no typing in it; its double-click is the task's (TaskText)
               dve words = struck ? new Struck(text) : text;           // a long task wraps onto more lines
               row.cfM(new TaskText(words, text, task), 1.0f);         // all the rest of the width (double-click:
            }                                                          // change it); the crosses line up at the right
            row.HL(new Cross(cross));
            rows.HL(new TaskRow(row, task));                           // right-click: Pin Task, or Unpin Task
         }
         area.holder.cfM(rows);
         tint(pins);
         boolean show = file != null;
         if (addShown == null || show != addShown) {                   // not while typing: the field keeps its place
            addShown = show;
            if (show && addRow.L_()) {
               newAddRow();                                            // the last one was disposed as it was taken out
            }
            adding.cfM(show ? addRow : Panel.small(""));
         }
      } catch (Throwable t) {
         ProjectPreview.once("the tasks list", t);
      }
   }

   /** The pins in the accent colour, as a starred take's star. */
   private void tint(List<dAa> pins) {
      try {
         eeY accent = jl_().BAa().cfM("Accent (default)");
         if (accent != null) {
            for (dAa pin : pins) {
               pin.VpW().setValue(accent);                             // the icon's colour
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("the pins' colour", t);
      }
   }

   /**
    * A task's row. Right-click: Pin Task, or Unpin Task for a pinned one, then Copy and Paste Notes, Tasks
    * and Artwork (Carry), and nothing else: the row has a menu (ja_) and lets Bitwig add none above it nor
    * its own Cut and Paste (jb_ false; see the note above snapshot()). The share's Copy and Paste are
    * added here, as the walk up to it doesn't happen.
    */
   private final class TaskRow extends dWb {
      private final Tasks.Task task;

      TaskRow(dve content, Tasks.Task task) {
         super();
         this.task = task;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      @Override
      public boolean ja_() {                                           // protected in Bitwig; public in the compile jar
         return true;
      }

      @Override
      public boolean jb_() {
         return false;
      }

      @Override
      public void cfM(dKW menu, double x, double y, eoV modifiers) {   // protected in Bitwig; public in the compile jar
         try {
            super.cfM(menu, x, y, modifiers);
         } catch (Throwable t) {
            ProjectPreview.once("a task's menu (Bitwig's part)", t);
         }
         try {
            boolean pinned = task.pinned();
            menu.cfM(pinned ? "Unpin Task" : "Pin Task", () -> pin(task, !pinned));
            if (pair != null) {
               pair.items(menu);                                       // Copy / Paste Notes, Tasks and Artwork (Carry)
            }
         } catch (Throwable t) {
            ProjectPreview.once("a task's menu", t);
         }
      }
   }

   /**
    * A pinned task's pin, where the tickboxes are, its icon's middle on the box's middle (as the tickboxes'
    * squares). Bitwig's icon button puts its icon at its style's padding, which the theme sets: the box
    * finds where the icon is (the button's content, d3(), at zab/qTC, Sxo by yiX) and shifts the drawing
    * to centre it. Only the drawing moves (as TakesCard's StarBox).
    */
   private static final class PinBox extends dWb {
      private final dAa pin;

      PinBox(dAa pin) {
         super();
         this.pin = pin;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(pin);
      }

      @Override
      public tfK mL_() {
         return new tfK(eLY(ICON_WIDTH), eLY(ROW_HEIGHT));
      }

      @Override
      public tfK iH_() {
         return mL_();
      }

      @Override
      public tfK nj_() {
         return mL_();
      }

      @Override
      public void b_(SYo g) {                                          // its child's paint: the pin, centred
         boolean shifted = false;
         try {
            dve icon = pin.d3();
            if (icon != null && icon.Sxo() > 0 && icon.yiX() > 0) {
               double dx = (Sxo() - icon.Sxo()) / 2.0 - (pin.zab() + icon.zab());
               double dy = (yiX() - icon.yiX()) / 2.0 - (pin.qTC() + icon.qTC());
               g.qoU();                                                // save
               shifted = true;
               g.FzB(Math.round(dx), Math.round(dy));                  // shift (whole pixels: a crisp icon)
            }
         } catch (Throwable t) {
            ProjectPreview.once("centring a pin", t);
         }
         try {
            super.b_(g);
         } catch (Throwable t) {
            ProjectPreview.once("a pin's paint", t);
         } finally {
            if (shifted) {
               try {
                  g.ucQ();                                             // restore
               } catch (Throwable t) {
                  ProjectPreview.once("centring a pin (restoring)", t);
               }
            }
         }
      }
   }

   /**
    * A tick box: Bitwig's own (dzv, the one in Bitwig's Settings: round, drawn from the theme, the accent with a
    * tick when on), its click running the work after the press (Ticked). 0.3.0-dev.6, asked for: "we need to change our
    * tickbox design to match bitwig"; up to dev.5 a small square painted over an invisible button. Also the
    * settings panel's (Gear.tick).
    *
    * dev.7 ("our text alignment is not correct apply to other boxes also"): Bitwig's widget is its box (17 px)
    * and its own gap to a label (6 px: eeT, dzv.cfM(ToLongFunction)), drawn at its left. So this box is that
    * width (after `pad`), and the words go straight after it with no gap of their own: they start where
    * Bitwig's Settings put a label, at pad + TICK_TEXT. dev.6 centred it in a wider box and added the row's
    * gap: the words were 13 px from the circle, not 6, and 4 px right of a pinned task's.
    */
   static final class TickBox extends dWb {
      private final long pad;                    // room at its left
      private final long tall;
      private final dve check;

      /** A task's: the circle 1 px in, under the pins' and the +'s middle; the text at 24 px, as theirs. */
      TickBox(boolean done, Runnable click) {
         this(done, click, ICON_WIDTH + 4 - TICK_TEXT, ROW_HEIGHT);
      }

      TickBox(boolean done, Runnable click, long pad, long tall) {
         super();
         this.pad = Math.max(0, pad);
         this.tall = tall;
         check = dzv.cfM(new Ticked(done, click));
         FzB(IBe.cfM);                                                 // a row: room, the box (with its gap), room
         H_();
         if (this.pad > 0) {
            Hnt(this.pad);
         }
         HL(new Panel.Middle(check, Math.max(tall, NATIVE)));          // centred up and down
         JJY();
      }

      /** Its box: pad and Bitwig's box with its gap (wider if a theme makes Bitwig's so), the row's height. */
      private tfK sized() {
         long w = eLY(pad + TICK_TEXT), h = eLY(Math.max(tall, NATIVE));
         try {
            tfK own = check.iH_();
            w = Math.max(w, eLY(pad) + own.FzB());
            h = Math.max(h, own.IwV());
         } catch (Throwable t) {
            ProjectPreview.once("a tick box's size", t);
         }
         return new tfK(w, h);
      }

      @Override
      public tfK mL_() {
         return sized();
      }

      @Override
      public tfK iH_() {
         return sized();
      }

      @Override
      public tfK nj_() {
         return sized();
      }
   }

   /** Where words after a tick box start: Bitwig's box (17 px) and its own gap to a label (6 px), as in Settings. */
   static final long TICK_TEXT = 23;

   /** Bitwig's tick box's size in its own theme (eeT: 17 px), and 1 px of room. */
   private static final long NATIVE = 18;

   /**
    * A tick box's on/off value (Bitwig's bDS, the value Bitwig's Settings boxes are bound to): a change, which
    * only its click makes, runs the click's work on the UI thread after the press (the work makes the card,
    * or the settings panel, again: not inside the press of a box being taken out). It extends Bitwig's class
    * directly, so Patchbay gives its override the running version's name.
    */
   static final class Ticked extends bDS {
      private final Runnable click;

      Ticked(boolean on, Runnable click) {
         super(on);
         this.click = click;
      }

      @Override
      public void setBoolValue(boolean on) {
         try {
            boolean was = getBoolValue();
            super.setBoolValue(on);
            if (was != on && click != null) {
               ProjectPreview.ui(click);
            }
         } catch (Throwable t) {
            ProjectPreview.once("a tick box's click", t);
         }
      }
   }

   /** A done task's text, struck through: a line across the text's own width, a little below its middle. */
   /**
    * A task's cross, at the row's right: a small "x" painted in the info line's grey (brighter under the mouse),
    * over a button that draws nothing (Bitwig's checkbox_off.svg, as the tickboxes) and takes the click.
    * Bitwig's close.svg was too big beside the task's text.
    */
   private static final class Cross extends dWb {
      private boolean over;                          // the mouse is over it

      Cross(dve button) {
         super();
         FzB(IBe.MRY);                                                 // a column: the button, filling it
         H_();
         HL(button);
      }

      @Override
      public tfK mL_() {
         return new tfK(eLY(CROSS_WIDTH), eLY(ROW_HEIGHT));
      }

      @Override
      public tfK iH_() {
         return mL_();
      }

      @Override
      public tfK nj_() {
         return mL_();
      }

      @Override
      public void cfM(SYo g) {
         super.cfM(g);                                                 // the button, under the cross
         try {
            efu label = jl_().Ai().tp2();                              // the file-info pane's label font
            Hpk font = label == null ? null : kI_().cfM(label, this);
            iok grey = jl_().BAa().Dah().cfM(this);                    // the info line's grey
            if (font == null || grey == null) {
               return;
            }
            String x = "\u00D7";
            double ascent = font.cfM().cfM();
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            double left = Math.round((Sxo() - font.cfM(x).IwV()) / 2);
            double base = Math.round(yiX() / 2 + ascent * 0.35 - CROSS_LIFT * u);   // on the text's baseline:
                                                                       // at the row's middle it sat 2.5 px
                                                                       // under the letters' middle (dev.21)
            g.cfM(font);
            g.cfM(left, base, x, over ? grey.cfM(new iok(0xFFFFFFFF), 0.6f) : grey);
         } catch (Throwable t) {
            ProjectPreview.once("a task's cross", t);
         }
      }

      /** Bitwig sends the mouse's entering and leaving (dJJ, dJL) only to a widget that asks for them. */
      @Override
      public boolean iD_() {
         return true;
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
            ProjectPreview.once("a task's cross hover", t);
         }
      }
   }

   /**
    * A task's text, only to read. Bitwig's wrapping label is made read-only (ecl.MRY: Grk(true), its tfZ()):
    * it then takes neither the keyboard (ecZ.jt_ is !tfZ) nor a triple-click (ecl.fJR answers "Select Line"
    * only when not read-only); the double-click is the row's (TaskText: Edit Task). dev.13 to dev.16 set it
    * to Grk(false), thinking that meant "not selectable": the text took a click, a cursor and typing, none of
    * it saved, and the next redraw put the task's own text back (the "old text coming back"). Set again here
    * so a change in Bitwig's default can't undo it. The label's own menu is turned off too (ecZ.hDc, set by
    * hbP): right-clicked, the text was the menu's widget, and Bitwig walked up from it adding its Cut, Copy
    * and Paste, without the row's Pin Task (dev.13). Without it the row (TaskRow) is the menu's widget
    * wherever the row is right-clicked.
    */
   private static void readOnly(ecl text) {
      try {
         text.Grk(true);                                               // read-only: no cursor, no typing
      } catch (Throwable t) {
         ProjectPreview.once("a task's text, read-only", t);
      }
      try {
         text.hbP(false);                                              // no menu of its own
      } catch (Throwable t) {
         ProjectPreview.once("a task's text, without its own menu", t);
      }
   }

   /** A done task's text, each of its lines struck through (from the line's start to its last letter). */
   private static final class Struck extends dWb {
      private final ecl text;

      Struck(ecl text) {
         super();
         this.text = text;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(text);
      }

      @Override
      public void cfM(SYo g) {
         super.cfM(g);
         try {
            double u = g.cfM(1000L) / 1000.0;
            iok line = jl_().BAa().Dah().cfM(this);                    // the done text's own (dim) colour
            int lines = text.EUG();                                    // its lines, as wrapped to its width
            if (line == null || lines < 1) {
               return;
            }
            double height = text.FFu();                                // a line's height
            double left = text.cfM(0, 1);                              // where the lines start
            double thick = Math.max(1, Math.round(u));
            for (int i = 1; i <= lines; i++) {                         // the label counts its lines from 1
               String words = text.lYc(i).stripTrailing();             // without the space it broke at
               if (words.isEmpty()) {
                  continue;
               }
               double width = Math.min(text.cfM(words.length(), i), Sxo() - left);   // to its last letter
               double y = text.TMF(i) + Math.round(height * 0.55);    // the line's top, then 55% down
               if (width > 0) {
                  xWe.cfM(g, u, left, y, width, thick, line, line, 0);
               }
            }
         } catch (Throwable t) {
            ProjectPreview.once("striking a task through", t);
         }
      }
   }

   /**
    * A task's text: double-clicked, changed in place (startEdit). On a left-button press the window
    * (dpl.cfM(dve, x, y, eoY, drX)) finds the widget the press is for, and from the second press of a run asks
    * it for its double-click action (dve.cfM(x, y, keys, eoJ): a doW, its name and what it does), from the
    * third for its triple-click action (dve.fJR(x, y, keys): a text's Select Line); it runs the one the press's
    * place in the run calls for (the 2nd press: the double's; the 3rd: the triple's, if there is one). Until
    * dev.17 Edit Task was the triple's (fJR), so it took three clicks.
    */
   private final class TaskText extends dWb {
      private final Tasks.Task task;

      TaskText(dve words, ecl text, Tasks.Task task) {
         super();
         this.task = task;
         FzB(IBe.MRY);                                                 // a column
         H_();
         TMF(0);                                                       // nothing between (a column's default: 2 px)
         HL(words);
         HL(new Gap(text));                                            // the room under its last line
      }

      /**
       * As wide as the row lets it be (the text wraps at the cross's column, and the cross stays at the
       * right), but only as tall as its lines: the list's scroll view stretches its rows to fill the card
       * when they can grow, and every task got as tall (dev.11).
       */
      @Override
      public tfK nj_() {
         try {
            return new tfK(Long.MAX_VALUE, super.iH_().IwV());
         } catch (Throwable t) {
            ProjectPreview.once("a task's greatest size", t);
            return super.nj_();
         }
      }

      @Override
      public doW cfM(double x, double y, eoV modifiers, eoJ kind) {    // protected in Bitwig; public in the compile jar
         try {
            return new doW("Edit Task", event -> {
               try {
                  ProjectPreview.ui(() -> startEdit(task));            // after the click
               } catch (Throwable t) {
                  ProjectPreview.once("double-clicking a task", t);
               }
            });
         } catch (Throwable t) {
            ProjectPreview.once("a task's double-click", t);
            return null;
         }
      }
   }

   /**
    * The room under a task's last line: what a one-line task has under its line in its row (ROW_HEIGHT, its
    * line at the top), so a one-line task's row stays ROW_HEIGHT tall and a wrapped one's last line has as
    * much room under it before the next task (dev.13: none, the lines ran on into the next task). Bitwig's
    * wrapping label is its line height (ecl.FFu) times its lines tall, nothing round them (ecl.ZCF). It is
    * 1 px wide: Bitwig's layout leaves out a child with no width or no height (dWk.ERO: syw() must be more
    * than 0 both ways), and at 0 wide (dev.14) it was left out, the room with it.
    */
   private static final class Gap extends dWb {
      private static final long FALLBACK = 5;        // before the label knows its line height
      private final ecl text;

      Gap(ecl text) {
         super();
         this.text = text;
         FzB(IBe.MRY);                                                 // a column, empty
         H_();
      }

      private tfK size() {
         try {
            long row = eLY(ROW_HEIGHT);
            long line = text.FFu();                                    // a line's height, as the label's own
            return new tfK(1, line > 0 && line < row ? row - line : eLY(FALLBACK));
         } catch (Throwable t) {
            ProjectPreview.once("the room under a task", t);
            return new tfK(1, 1);
         }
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
   }

   /**
    * The text a task is changed in: Bitwig's wrapping label, as each task's (ecl.cfM(ecL): a new ecl, its text
    * MRY(ecL), H_), only not read-only, so it looks as the task did and wraps the same while it is changed
    * (dev.19 used the single-line field: a long task ran off its right end). It types, selects and right-clicks
    * as the notes do (theirs is the same text view, in a scroll view). Enter in it starts a new line (ecl.LzO
    * inserts "\n"; overriding LzO doesn't compile: the compile jar makes dve's private LzO() public): its
    * text is followed (ecM, as the notes'), and a new line, typed or pasted, ends the change, as a click
    * anywhere else does (Bitwig calls jN_: dve.cfM(dpI), focus going from FOCUSED to anything else). A task
    * is one line: Tasks.clip makes the new line a space, and drops it at the end.
    */
   private static final class InlineText extends ecl {
      Runnable lost;                                                   // the keyboard gone (Enter, or a click away)
      private final ecg buffer;
      private boolean ended;                                           // a new line typed: finishing

      InlineText(String text) {
         super();
         buffer = new ecg(text);
         MRY(buffer);                                                  // its text
         H_();
         Grk(false);                                                   // typing allowed (each task's: Grk(true))
         buffer.cfM(new ecM() {                                        // each change to the text
            @Override
            public void cfM(int from, int to) {
               changed();
            }

            @Override
            public void MRY(int from, int to) {
               changed();
            }

            @Override
            public void Hnt(int from, int to) {
               changed();
            }
         });
         try {
            cfM(Panel.noteColour());                                   // the task's own colour: the notes' white
         } catch (Throwable t) {
            ProjectPreview.once("a task's text being changed, its colour", t);
         }
      }

      /** Its text, as typed. */
      String typed() {
         return buffer.UNj();
      }

      /** The keyboard, the cursor after the last letter. */
      boolean takeKeyboard() {
         pcV();                                                        // protected: asked for by the text itself
         int end = buffer.IwV();
         ejd(end);                                                     // the selection's two ends, both at the end:
         ERO(end);                                                     // the cursor there, nothing selected
         return true;
      }

      void dropKeyboard() {
         wmd();                                                        // nothing if it hasn't the keyboard
      }

      /** A new line in it (Enter, or pasted): the change done, after Bitwig's own handling of the key. */
      private void changed() {
         try {
            if (ended) {
               return;
            }
            String now = buffer.UNj();
            if (now != null && (now.indexOf('\n') >= 0 || now.indexOf('\r') >= 0)) {
               ended = true;
               Runnable r = lost;
               if (r != null) {
                  r.run();                                             // finishEdit, posted (it lets the keyboard go)
               }
            }
         } catch (Throwable t) {
            ProjectPreview.once("a task being changed, its text", t);
         }
      }

      @Override
      public void jN_() {                                              // protected in Bitwig; public in the compile jar
         try {
            super.jN_();
         } catch (Throwable t) {
            ProjectPreview.once("a task's text losing the keyboard (Bitwig's part)", t);
         }
         try {
            Runnable r = lost;
            if (r != null) {
               r.run();
            }
         } catch (Throwable t) {
            ProjectPreview.once("a task's text losing the keyboard", t);
         }
      }
   }

   /** The text a task is changed in, sized as a task's text (TaskText): as wide as the row lets it, as tall as its lines. */
   private static final class EditBox extends dWb {
      EditBox(InlineText text) {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         TMF(0);                                                       // nothing between
         HL(text);
         HL(new Gap(text));                                            // the room under its last line
      }

      @Override
      public tfK nj_() {
         try {
            return new tfK(Long.MAX_VALUE, super.iH_().IwV());
         } catch (Throwable t) {
            ProjectPreview.once("a task being changed, its greatest size", t);
            return super.nj_();
         }
      }
   }

   /**
    * The rows' room: what the card has left. The tasks, then the add row, in Bitwig's scroll view (up and
    * down only, its bar kept thin: see Scrolling). After a task is added, once drawn, it goes to its bottom.
    */
   private final class ListArea extends dWb {
      final dnI holder = dnI.meo();
      private final Scrolling.View scroller;

      ListArea() {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         dWb content = dWb.UNj(0);                                     // a column: the tasks, then the next one's row
         content.HL(holder);
         content.Hnt(ADD_GAP);
         content.HL(adding);
         dve scrolled = Scrolling.of(content);
         scroller = scrolled instanceof Scrolling.View view ? view : null;
         HL(scrolled);
      }

      @Override
      public tfK mL_() {
         return new tfK(0, eLY(ROW_HEIGHT));
      }

      @Override
      public tfK iH_() {
         return new tfK(eLY(Math.max(60, width - 14)), eLY(ROW_HEIGHT * 3));
      }

      @Override
      public tfK nj_() {
         return new tfK(Long.MAX_VALUE, Long.MAX_VALUE);
      }

      @Override
      public void cfM(SYo g) {
         super.cfM(g);
         measure();
         try {
            if (toEnd && scroller != null) {
               toEnd = false;
               ProjectPreview.ui(scroller::toEnd);                     // after this paint: the new rows laid out
            }
         } catch (Throwable t) {
            ProjectPreview.once("the tasks list", t);
         }
      }
   }

   /**
    * The card's height for all its tasks: what it has round the list (its label, the count, its edges), the
    * tasks as they are laid out (wrapped at the list's width) and the add row under them. Worked out as the
    * card draws (a task added, ticked or removed, a new width), once it is laid out.
    */
   private void measure() {
      try {
         if (need == null || folded || yiX() <= 0 || area.yiX() <= 0 || adding.yiX() <= 0) {
            return;
         }
         long device = yiX() - area.yiX() + area.holder.yiX() + eLY(ADD_GAP) + adding.yiX() + eLY(2L);
         long px = (device * 1000 + eLY(1000L) - 1) / Math.max(1, eLY(1000L));
         if (told.take(px)) {
            java.util.function.LongConsumer to = need;
            ProjectPreview.ui(() -> to.accept(px));                    // after this paint, not in it
         }
      } catch (Throwable t) {
         ProjectPreview.once("measuring the tasks", t);
      }
   }

   @Override
   public tfK mL_() {                                                  // room for the label, a line and the field
      if (folded) {
         return new tfK(0, eLY(foldedHeight));                         // its label row
      }
      return height < 0 ? new tfK(0, eLY(LEAST)) : new tfK(0, eLY(height));   // (ROW_HEIGHT * 5 until dev.7)
   }

   @Override
   public tfK iH_() {
      return new tfK(eLY(width), eLY(height < 0 ? 120 : height));
   }

   @Override
   public tfK nj_() {
      return height < 0 ? new tfK(Long.MAX_VALUE, Long.MAX_VALUE) : new tfK(eLY(width), eLY(height));
   }

   @Override
   public void cfM(SYo g) {
      try {
         Look.card(this, g);                                           // black or grey, in its rounded grey border
      } catch (Throwable t) {
         ProjectPreview.once("tasks card paint", t);
      }
      super.cfM(g);
      measure();
   }
}
