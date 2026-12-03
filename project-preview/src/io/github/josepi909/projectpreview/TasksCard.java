package io.github.josepi909.projectpreview;

import bitwig.obf.dAa;                                                  // a button: text and/or icon, and a click action
import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dnF;                                                  // a padding around one widget: left, right, top, bottom
import bitwig.obf.dnI;                                                  // a holder of one widget, swapped at will
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.ecV;                                                  // Bitwig's single-line text field (its own value)
import bitwig.obf.edw;                                                  // the field's commit (Enter), with its text
import bitwig.obf.foz;                                                  // an event listener
import bitwig.obf.iok;                                                  // a colour
import com.bitwig.base.geom.IBe;                                        // a box's direction
import com.bitwig.base.geom.tfK;                                        // a size: width, height
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface
import com.bitwig.graphics.xWe;                                         // its rounded-rectangle helper

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * A project's tasks in a card like the notes card, on the Dashboard: a TASKS label
 * (with how many are done, and arrows that scroll a screenful when there are more than fit), one row per
 * task (a tickbox, the task, a cross to remove it), and a field at the bottom: type a task and press Enter
 * (or click the +) to add it. Ticking, adding and removing are saved through Tasks; the card reads the file
 * again now and then, so a change made in another window's Dashboard or in a text
 * editor shows up. The list shows as many rows as the card has room for; a task added shows at the bottom,
 * with the ones before it above.
 */
final class TasksCard extends dWb implements Recorder.OnScreen {
   private static final long ROW_HEIGHT = 20;
   private static final long ICON_WIDTH = 20;
   private static final String HOVER = "Hover Icon button (brighter)";

   private final Supplier<File> project;     // the .bwproject, or null while there is none
   private final long width;                 // logical px
   private final long height;                // logical px; below 0: as tall as it is given
   private final dnI count = dnI.meo();      // "2 of 5 done"
   private final dAa up;
   private final dAa down;
   private final ListArea area = new ListArea();
   private final dnI adding = dnI.meo();     // the add row, or why there is none
   private ecV field;                        // a new one after each task added (that also ends the editing)
   private dWb addRow;

   private File file;                        // the project the tasks are shown for
   private List<Tasks.Task> tasks = new ArrayList<>();
   private String shownText = "";            // the file's text the list was made from (or saved as)
   private int changes;                      // counts the list's loads and saves: a look begun before one is let be
   private boolean looking;                  // a look at the tasks file is under way, off the UI thread
   private volatile boolean onScreen;        // false until Bitwig tells the card it comes on or goes off the screen
   private int fit;                          // rows there is room for (measured as it is drawn)
   private int first;                        // the first task shown (the list scrolls; it isn't paged)
   private Boolean addShown;                 // whether the add row is in (it is put in only when that changes)

   /** The rows there was room for, last measured, for each card width: a new card starts with as many. */
   private static final Map<Long, Integer> FIT = new ConcurrentHashMap<>();

   /** With the tasks file's text already read (off the UI thread), or null to read it here. */
   static dve card(Supplier<File> project, long width, long height, String text) {
      try {
         return new TasksCard(project, width, height, text);
      } catch (Throwable t) {
         ProjectPreview.once("the tasks card", t);
         return Panel.small("");
      }
   }

   private TasksCard(Supplier<File> project, long width, long height, String text) {
      super();
      this.project = project;
      this.width = width;
      this.height = height;
      this.fit = FIT.getOrDefault(width, 3);
      FzB(IBe.MRY);                                                    // a column
      H_();

      up = dAa.mtS();
      up.TMF("stepper_arrow_left.svg");
      up.Hnt(() -> turn(-1));
      up.tp2(HOVER);
      down = dAa.mtS();
      down.TMF("stepper_arrow_right.svg");
      down.Hnt(() -> turn(+1));
      down.tp2(HOVER);
      dWb top = dWb.IwV(2);                                            // a row: the label, ... the count, the arrows
      top.HL(dnF.cfM(Panel.label("Tasks"), 3, 0, 0, 0));
      top.JJY();                                                       // the count at the right
      top.HL(count);
      top.HL(up);
      top.HL(down);

      newAddRow();

      dWb column = dWb.UNj(4);
      column.HL(top);
      column.cfM(area, 1.0f);                                          // the rows: the room there is
      column.HL(adding);
      HL(dnF.cfM(column, 7, 7, 7, 7));

      file = ask();
      if (text != null && file != null) {
         show(text);
      } else {
         load();
      }
      Recorder.follow(this, TasksCard::tick);                          // twice a second while it is on the screen
   }

   /** The add row: a +, and an empty field (Enter adds what was typed). */
   private void newAddRow() {
      ecV typing = ecV.bB();                                           // a field with a value of its own
      typing.IwV((foz) event -> {                                      // Enter: the text typed
         try {
            if (event instanceof edw commit) {
               add(commit.Hnt());
            }
         } catch (Throwable t) {
            ProjectPreview.once("adding a task", t);
         }
      });
      dAa plus = dAa.mtS();
      plus.TMF("add.svg");
      plus.Hnt(this::addTyped);
      plus.tp2(HOVER);
      dWb row = dWb.IwV(4);                                            // a row: +, the field
      row.HL(new Panel.Box(plus, ICON_WIDTH, ROW_HEIGHT));
      row.cfM(typing, 1.0f);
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
      changes++;
      shownText = text;
      tasks = Tasks.parse(shownText);
      rebuild();
   }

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
    */
   private void tick() {
      try {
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
         ProjectPreview.files(() -> {
            String text = null;
            try {
               text = Tasks.text(looked);
            } finally {
               String read = text;
               ProjectPreview.ui(() -> {
                  looking = false;
                  if (read != null && seen == changes && looked.equals(file) && !read.equals(shownText)) {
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

   private void add(String text) {
      String line = text == null ? "" : text.replace('\n', ' ').replace('\r', ' ').strip();
      if (line.isEmpty() || file == null) {
         return;
      }
      tasks.add(new Tasks.Task(false, line));
      first = Math.max(0, tasks.size() - Math.max(1, fit));           // the new task at the bottom, the ones before it above
      save();
      ProjectPreview.ui(() -> {                                        // after the field's own event
         try {
            newAddRow();                                               // an empty field for the next one
            if (Boolean.TRUE.equals(addShown)) {
               adding.cfM(addRow);
            }
         } catch (Throwable t) {
            ProjectPreview.once("a new task field", t);
         }
      });
   }

   /** The + : the text in the field, even before Enter. */
   private void addTyped() {
      String typed = null;
      try {
         typed = field.xlY().NMA();                                    // the field's text, as edited
      } catch (Throwable t) {
         typed = null;                                                 // not being edited: its value
      }
      try {
         add(typed == null || typed.isBlank() ? field.JqA() : typed);
      } catch (Throwable t) {
         ProjectPreview.once("adding the typed task", t);
      }
   }

   private void toggle(int index) {
      try {
         if (index < tasks.size()) {
            Tasks.Task task = tasks.get(index);
            tasks.set(index, new Tasks.Task(!task.done(), task.text()));
            save();
         }
      } catch (Throwable t) {
         ProjectPreview.once("ticking a task", t);
      }
   }

   private void remove(int index) {
      try {
         if (index < tasks.size()) {
            tasks.remove(index);
            save();
         }
      } catch (Throwable t) {
         ProjectPreview.once("removing a task", t);
      }
   }

   private void turn(int by) {
      try {
         first += by * Math.max(1, fit);                              // a screenful up or down
         rebuild();
      } catch (Throwable t) {
         ProjectPreview.once("turning the tasks' page", t);
      }
   }

   private void rebuild() {
      try {
         int n = tasks.size();
         int perPage = Math.max(1, fit);
         first = Math.max(0, Math.min(first, n - perPage));             // never past the last screenful
         up.t_(n > perPage);
         down.t_(n > perPage);
         int done = 0;
         for (Tasks.Task task : tasks) {
            done += task.done() ? 1 : 0;
         }
         count.cfM(n == 0 ? Panel.small("") : dnF.cfM(Panel.small(done + " of " + n + " done"), 0, 6, 2, 0));

         dWb rows = dWb.UNj(0);                                        // a column of tasks
         if (file == null) {
            rows.HL(dnF.cfM(Panel.small("Kept once the project is saved."), 3, 0, 4, 0));
         } else if (n == 0) {
            rows.HL(dnF.cfM(Panel.small("No tasks yet: type one below, then Enter."), 3, 0, 4, 0));
         }
         int from = first, to = Math.min(n, from + perPage);
         for (int i = from; i < to; i++) {
            Tasks.Task task = tasks.get(i);
            int index = i;
            dAa tick = dAa.mtS();
            tick.TMF("checkbox_off.svg");                              // Bitwig's: draws nothing (the box is ours)
            tick.Hnt(() -> toggle(index));
            tick.tp2(HOVER);                                           // an icon button: no button background
            dAa cross = dAa.mtS();
            cross.TMF("close.svg");
            cross.Hnt(() -> remove(index));
            cross.tp2(HOVER);
            dWb row = dWb.IwV(4);                                      // a row: tickbox, task, cross
            row.HL(new TickBox(tick, task.done()));
            row.cfM(task.done() ? new Struck(Panel.dimText(task.text())) : Panel.text(task.text()), 1.0f);
            row.HL(new Panel.Box(cross, ICON_WIDTH, ROW_HEIGHT));
            rows.HL(row);
         }
         area.holder.cfM(rows);
         boolean show = file != null;
         if (addShown == null || show != addShown) {                   // not while typing: the field keeps its place
            addShown = show;
            adding.cfM(show ? addRow : Panel.small(""));
         }
      } catch (Throwable t) {
         ProjectPreview.once("the tasks list", t);
      }
   }

   /**
    * A tickbox: a small rounded square (the theme's Grey 6 edge round Grey 1), filled with the accent colour
    * when the task is done, drawn over a button that takes the click (drawn after it, so a background the
    * button draws can't hide it). Bitwig's own checkbox icons draw only the tick: Bitwig's checkboxes draw
    * their box themselves.
    */
   private static final class TickBox extends dWb {
      private static final long SIZE = 12;
      private final boolean done;

      TickBox(dve button, boolean done) {
         super();
         this.done = done;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(button);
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
      public void cfM(SYo g) {
         super.cfM(g);                                                 // the button, under it
         try {
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            double size = SIZE * u;
            double x = Math.round((Sxo() - size) / 2), y = Math.round((yiX() - size) / 2);
            iok edge = Panel.colour(this, "Grey 6");
            iok inside = Panel.colour(this, "Grey 1");
            if (edge != null && inside != null) {
               xWe.cfM(g, u, x, y, size, size, edge, edge, (int) Math.round(3 * u));
               xWe.cfM(g, u, x + u, y + u, size - 2 * u, size - 2 * u, inside, inside, (int) Math.round(2 * u));
               if (done) {
                  bitwig.obf.eeY accent = jl_().BAa().cfM("Accent (default)");
                  iok mark = accent == null ? edge : accent.cfM(this);
                  xWe.cfM(g, u, x + 3 * u, y + 3 * u, size - 6 * u, size - 6 * u, mark, mark, (int) Math.round(u));
               }
            }
         } catch (Throwable t) {
            ProjectPreview.once("tickbox paint", t);
         }
      }
   }

   /** A done task's text, struck through: a line across the text's own width, a little below its middle. */
   private static final class Struck extends dWb {
      private final dve text;

      Struck(dve text) {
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
            double width = Math.min(text.iH_().FzB(), Sxo());          // the text's width (FzB), or the room
            double y = Math.round(text.yiX() * 0.55);
            iok line = jl_().BAa().Dah().cfM(this);                    // the done text's own (dim) colour
            if (line != null && width > 0) {
               xWe.cfM(g, u, 0, y, width, Math.max(1, Math.round(u)), line, line, 0);
            }
         } catch (Throwable t) {
            ProjectPreview.once("striking a task through", t);
         }
      }
   }

   /** The rows' room: takes what the card has left, and says how many rows fit in it. */
   private final class ListArea extends dWb {
      final dnI holder = dnI.meo();

      ListArea() {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(holder);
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
         try {
            long row = eLY(ROW_HEIGHT);
            int rows = row <= 0 ? fit : (int) Math.max(1, yiX() / row);
            if (rows != fit) {
               fit = rows;
               FIT.put(width, rows);
               ProjectPreview.ui(TasksCard.this::rebuild);             // after this paint
            }
         } catch (Throwable t) {
            ProjectPreview.once("measuring the tasks list", t);
         }
      }
   }

   @Override
   public tfK mL_() {                                                  // room for the label, two tasks and the field
      return height < 0 ? new tfK(0, eLY(ROW_HEIGHT * 5)) : new tfK(0, eLY(height));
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
         double u = g.cfM(1000L) / 1000.0;                             // one pixel at the drawing's scale
         iok fill = Panel.colour(this, Panel.FILL);
         if (fill != null) {
            xWe.cfM(g, u, 0, 0, Sxo(), yiX(), fill, fill, (int) Math.round(6 * u));
         }
      } catch (Throwable t) {
         ProjectPreview.once("tasks card paint", t);
      }
      super.cfM(g);
   }
}
