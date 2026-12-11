package io.github.josepi909.projectpreview;

import bitwig.obf.dKW;                                                  // a right-click menu, as it is made
import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dnF;                                                  // a padding around one widget: left, right, top, bottom
import bitwig.obf.dnI;                                                  // a holder of one widget, swapped
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.ecM;                                                  // told of each change to a text
import bitwig.obf.ecR;                                                  // Bitwig's multi-line text editor
import bitwig.obf.ecg;                                                  // a plain text buffer the editor edits
import bitwig.obf.efu;                                                  // a theme font
import bitwig.obf.ehY;                                                  // a text style (Bitwig's, for its texts)
import bitwig.obf.ecl;                                                  // the editor's text view
import bitwig.obf.eim;                                                  // a text style: font, colours, frame
import bitwig.obf.ejt;                                                  // something that gives a colour
import bitwig.obf.eoV;                                                  // a click's modifier keys
import bitwig.obf.iok;                                                  // a colour
import com.bitwig.base.geom.IBe;                                        // a box's direction
import com.bitwig.base.geom.tfK;                                        // a size: width, height
import com.bitwig.graphics.Hpk;                                         // a font at the drawing's scale
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface
import com.bitwig.graphics.xWe;                                         // its rounded-rectangle helper

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A project's notes in Bitwig's multi-line text editor, on the Dashboard. Each
 * change is handed to Notes, which writes it once typing pauses. The project is asked for at each change,
 * so a project saved under a new name (or saved for the first time) gets the note at its new place; the
 * editor also looks now and then while it is drawn, so the note follows such a save without a keystroke.
 * A hint shows faintly while the note is empty. Text selected in it, right-clicked: Make Task (one task per
 * line, into the tasks card beside it), above Bitwig's own Cut, Copy and Paste. Right-clicked anywhere:
 * Make Bullet ("• " at the start of the line, or of each selected line), or Remove Bullet where they all have one;
 * then Copy Notes, Tasks and Artwork, and Paste them from another project (see Carry: added by the card's
 * share, Panel.Share, as anywhere in the notes and tasks and on the project's line above them).
 *
 * The editor draws no background of its own (its style's "Display Background" is taken off its frame):
 * it sits in a card painted like the Tempo and Key tiles, under a NOTES label, its text in the style's
 * light text colour.
 */
final class NotesEditor extends ecR implements Recorder.OnScreen {
   private static final long LOOK_EVERY_NS = 1_000_000_000L;
   private static final int LINE_GAP = 3;    // px more between the notes' lines than Bitwig's texts have

   private final ecg text;
   private final Supplier<File> project;     // the .bwproject, or null while there is none
   private final long width;                 // logical px
   private final long height;                // logical px; below 0: as tall as it is given
   private Card card;                        // the card it is in (null: none), told the notes' height
   private File savedFor;                    // the project the note was last read or saved for
   private long lookedAt;
   private final Consumer<String> makeTask;  // Make Task: the selected text, to the tasks card (or null)
   private String shownSelection;            // the selection as last drawn (a right-click may clear it first)
   private int shownFrom = -1;               // ... where it was in the text (-1: none)
   private int shownTo = -1;
   private ehY spaced;                       // the notes' text style: Bitwig's, LINE_GAP more between lines
   private Carry.Pair pair;                  // the tasks card beside it, for Copy and Paste Notes, Tasks and Artwork
   private volatile boolean onScreen;        // shown: its file is followed (see follow)
   private int changes;                      // edits made in it (typing, a paste, a bullet): see follow
   private boolean following;                // its text being put as the file has it: not an edit
   private boolean looking;                  // a look at the file under way (UI thread only)
   private File stampFor;                    // the file the stamp below is of
   private String stamp;                     // its notes file's size and date when last read

   /**
    * The notes in a card like the Tempo and Key tiles: a NOTES label over the editor, on the tiles' grey.
    * Of fixed size, or with a height below 0 as big as it is given.
    */
   /** With the note's text already read (off the UI thread), or null to read it here. */
   static dve card(Supplier<File> project, long width, long height, String note, Consumer<String> makeTask,
         Carry.Pair pair) {
      return card(project, width, height, note, makeTask, pair, false);
   }

   /** With foldable: a place for a fold arrow left of the label (0.3.0-dev.3, the Project Panel's card: Card.fold). */
   static dve card(Supplier<File> project, long width, long height, String note, Consumer<String> makeTask,
         Carry.Pair pair, boolean foldable) {
      try {
         dWb column = dWb.UNj(2);                                      // a column
         dnI arrow = null;
         dve label = dnF.cfM(Panel.label("Notes"), 3, 0, 0, Panel.UNDER_LABEL);   // in line with the editor's text;
         if (foldable) {                                               // the first line in line with the other cards'
            arrow = dnI.meo();
            dWb row = dWb.IwV(0);                                      // the fold arrow, then the label
            row.HL(dnF.cfM(arrow, 0, 2, 0, 0));
            row.HL(label);
            row.JJY();
            label = row;
         }
         column.HL(label);
         dve editor = create(project, Math.max(60L, width - 14), -1, note, makeTask, pair);
         column.cfM(editor, 1.0f);                                     // the rest
         Card card = new Card(dnF.cfM(column, 7, 7, 9, 5), width, height);
         card.arrowSpot = arrow;
         card.editorShown = editor;
         if (editor instanceof NotesEditor made) {                     // the card's height for all the notes, told
            card.editor = made;                                        // as the editor draws (see Card.measure)
            made.card = card;
         }
         return card;
      } catch (Throwable t) {
         ProjectPreview.once("the notes card", t);
         return create(project, width, height, note, makeTask, pair);
      }
   }

   /** The card: its content on a rounded patch of the tiles' grey. */
   static final class Card extends dWb {
      private final long width;               // logical px
      private final long height;              // logical px; below 0: as big as it is given
      private NotesEditor editor;             // the editor in it (null: none could be made)
      private dnI arrowSpot;                  // the fold arrow, left of the label (null: a card that doesn't fold)
      private dve editorShown;                // the editor, or what shows in its place: out of sight while folded
      private boolean folded;
      private long foldedHeight;              // logical px: its height while folded
      /** Told the height (logical px) the card needs to show all its notes, when that changes (see Fold). */
      java.util.function.LongConsumer need;
      private final Fold.Need told = new Fold.Need();

      /**
       * The card's height for all the notes: what it has round the editor (its label, its edges), the notes'
       * lines as wrapped at the editor's width (ecl.EUG) at their height (ecl.FFu, device px), and a little
       * for the editor's own edges. Worked out as the editor draws (typing, a new width), once it is laid out.
       */
      void measure(int lines, long line) {
         try {
            if (need == null || folded || editor == null || line <= 0 || yiX() <= 0 || editor.yiX() <= 0) {
               return;
            }
            long device = yiX() - editor.yiX() + Math.max(1, lines) * line + eLY(10L);
            long px = (device * 1000 + eLY(1000L) - 1) / Math.max(1, eLY(1000L));
            if (told.take(px)) {
               java.util.function.LongConsumer to = need;
               ProjectPreview.ui(() -> to.accept(px));                 // after this paint, not in it
            }
         } catch (Throwable t) {
            ProjectPreview.once("measuring the notes", t);
         }
      }

      Card(dve content, long width, long height) {
         super();
         this.width = width;
         this.height = height;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      /**
       * 0.3.0-dev.3 (asked: "collapse should be on note and tasks separately"): folded, the card is its label row
       * (the arrow and NOTES) and the given height, the editor out of sight; open, as before. The arrow calls click.
       */
      void fold(boolean now, long height, Runnable click) {
         try {
            if (arrowSpot == null || L_()) {
               return;
            }
            folded = now;
            foldedHeight = height;
            arrowSpot.cfM(new Panel.FoldButton(now, click));
            if (editorShown != null) {
               editorShown.t_(!now);
            }
            iQ_();                                                     // its sizes asked again (mL_)
         } catch (Throwable t) {
            ProjectPreview.once("folding the notes card", t);
         }
      }

      @Override
      public tfK mL_() {
         if (folded) {
            return new tfK(0, eLY(foldedHeight));                      // its label row
         }
         return height < 0 ? new tfK(0, eLY(60)) : new tfK(0, eLY(height));
      }

      /** Filling: as tall as the tasks card beside or under it asks to be, so the two share the room equally. */
      @Override
      public tfK iH_() {
         return new tfK(eLY(width), eLY(height < 0 ? 120 : height));
      }

      @Override
      public tfK nj_() {
         return height < 0 ? super.nj_() : new tfK(eLY(width), eLY(height));
      }

      @Override
      public void cfM(SYo g) {
         try {
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            iok fill = Panel.colour(this, Panel.FILL);
            if (fill != null) {
               xWe.cfM(g, u, 0, 0, Sxo(), yiX(), fill, fill, (int) Math.round(6 * u));
            }
         } catch (Throwable t) {
            ProjectPreview.once("notes card paint", t);
         }
         super.cfM(g);
      }
   }

   /**
    * The notes editor for a project, its text read from the project's note. With a height below 0 it
    * takes whatever room it is given (at least a little).
    */
   /** With the note's text already read (off the UI thread), or null to read it here. */
   static dve create(Supplier<File> project, long width, long height, String note, Consumer<String> makeTask,
         Carry.Pair pair) {
      try {
         File file = ask(project);
         ecg text = new ecg(file == null ? "" : note != null ? note : Notes.read(file));
         NotesEditor editor = new NotesEditor(text, project, width, height, file, makeTask);
         editor.pair = pair;
         if (pair != null) {
            pair.notes = editor;                                       // Copy and Paste Notes, Tasks and Artwork (Carry)
         }
         text.cfM(new ecM() {
            @Override
            public void cfM(int from, int to) {
               editor.changed();
            }

            @Override
            public void MRY(int from, int to) {
               editor.changed();
            }

            @Override
            public void Hnt(int from, int to) {
               editor.changed();
            }
         });
         return editor;
      } catch (Throwable t) {
         ProjectPreview.once("the notes editor", t);
         return Panel.label("Notes can't be shown here.");
      }
   }

   /** Set while the editor is being set up: its scroll bars are made thin (see ProjectPreviewHooks.notesBar). */
   private static final ThreadLocal<Boolean> MAKING = new ThreadLocal<>();

   static boolean making() {
      return Boolean.TRUE.equals(MAKING.get());
   }

   private NotesEditor(ecg text, Supplier<File> project, long width, long height, File file,
         Consumer<String> makeTask) {
      super();
      this.makeTask = makeTask;
      this.text = text;
      this.project = project;
      this.width = width;
      this.height = height;
      this.savedFor = file;
      MAKING.set(true);
      try {
         MRY(text);                                                    // as ecR.cfM(ecL) sets one up (its bars: thin)
      } finally {
         MAKING.remove();
      }
      H_();
      plain();
      Recorder.follow(this, NotesEditor::follow);                      // twice a second while on the screen
   }

   /** Each time Bitwig gives the editor its style: the style, then no background on its frame. */
   @Override
   public void cfM(eim style) {                                        // protected in Bitwig; public in the compile jar
      super.cfM(style);
      plain();
   }

   /**
    * No background on the editor's frame, so the card's grey shows through; the text in the tasks' colour
    * (the file-info pane's value colour, as Panel.text), set on the editor's text view, which takes it over
    * its style's (ecl.cfM(eeY), read by its Zyp()).
    */
   private void plain() {
      try {
         dnF frame = gfw();
         if (frame != null) {
            frame.UNj((ejt) null);                                     // none (Bitwig allows null)
         }
      } catch (Throwable t) {
         ProjectPreview.once("the notes editor's background", t);
      }
      try {
         ecl view = QOl();
         if (view != null) {
            view.cfM(Panel.valueColour());
         }
      } catch (Throwable t) {
         ProjectPreview.once("the notes' text colour", t);
      }
      spaceLines();
   }

   /**
    * More room between the notes' lines. The text view's style is Bitwig's text style, shared by its texts,
    * so it is never changed itself: it is copied (ehZ.lYc, through Bitwig's copier), the copy's line
    * spacing (ehZ.iHb: px added to the font's height for each line) made LINE_GAP more, and the copy given
    * to the view (edg.MRY). The view works out its line height as it comes into a window (ecl.cfM(dnf):
    * the font's height plus that spacing), so this is done as the editor is made, before that, and again
    * each time Bitwig gives the editor a style (a new one is copied in turn; the view's own is let be).
    */
   private void spaceLines() {
      try {
         ecl view = QOl();
         if (view == null) {
            return;
         }
         ehY now;
         try {
            now = view.Ktv();                                          // its style: one set, or the theme's
         } catch (Throwable notYet) {
            now = Panel.theme().ghS().IwV();                           // the theme's (ecl.Ktv's own default)
         }
         if (now == null || now == spaced) {
            return;
         }
         ehY copy = now.lYc();
         copy.cfM(now.iHb() + LINE_GAP);
         view.MRY(copy);
         spaced = copy;
      } catch (Throwable t) {
         ProjectPreview.once("the notes' line spacing", t);
      }
   }

   /** The text selected in the editor, or null for none. */
   private String selected() {
      try {
         ecl view = QOl();
         String s = view == null ? null : view.Fsx();                  // Fsx: the selection's text
         return s == null || s.isBlank() ? null : s;
      } catch (Throwable t) {
         ProjectPreview.once("the notes' selection", t);
         return null;
      }
   }

   /**
    * The editor has a menu (ja_): Bitwig asks it, above the text under the mouse, for its items, then adds
    * its own Cut, Copy and Paste. With text selected (or selected when last drawn: the right-click may have
    * cleared it), Make Task, or Make N Tasks for N lines.
    */
   @Override
   public boolean ja_() {                                              // protected in Bitwig; public in the compile jar
      return true;
   }

   @Override
   public void cfM(dKW menu, eoV event) {                              // protected in Bitwig; public in the compile jar
      try {
         super.cfM(menu, event);
      } catch (Throwable t) {
         ProjectPreview.once("the notes' menu (Bitwig's part)", t);
      }
      try {
         String chosen = selected();
         if (chosen == null) {
            chosen = shownSelection;
         }
         List<String> lines = Tasks.fromText(chosen);
         if (makeTask != null && savedFor != null && !lines.isEmpty()) {
            String text = chosen;
            menu.cfM(lines.size() == 1 ? "Make Task" : "Make " + lines.size() + " Tasks", () -> {
               try {
                  makeTask.accept(text);
               } catch (Throwable t) {
                  ProjectPreview.once("making a task from the notes", t);
               }
            });
         }
      } catch (Throwable t) {
         ProjectPreview.once("the notes' menu", t);
      }
      try {
         bulletItem(menu);
      } catch (Throwable t) {
         ProjectPreview.once("the notes' bullet item", t);
      }
      // Copy / Paste Notes, Tasks and Artwork come next, from the card's share (Panel.Share): Bitwig goes on
      // up from here to it. Added here too until dev.21, they would show twice now.
   }

   /** The note as it is now (for Copy Notes and Tasks). */
   String text() {
      return text.UNj();
   }

   /**
    * Notes pasted from another project (Paste Notes and Tasks): after the note's last line, a blank line
    * between, as if typed there, so the editor shows them and saves them as it saves typing (changed). Not
    * when the note would grow past what is read back (Notes.MAX_BYTES): false, nothing pasted (until
    * dev.23 it was pasted, and the note then showed empty).
    */
   boolean append(String more) {
      try {
         if (more == null || more.isBlank()) {
            return true;
         }
         String now = text.UNj();
         String gap = now.isBlank() ? "" : now.endsWith("\n\n") ? "" : now.endsWith("\n") ? "\n" : "\n\n";
         String add = now.isBlank() ? more : gap + more;
         long bytes = (long) now.getBytes(java.nio.charset.StandardCharsets.UTF_8).length
               + add.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
         if (bytes > Notes.MAX_BYTES) {
            return false;
         }
         text.cfM(add, text.IwV());                                    // inserted at the end (ecL.cfM(String, int))
         return true;
      } catch (Throwable t) {
         ProjectPreview.once("pasting notes", t);
         return false;
      }
   }

   private static final String BULLET = "\u2022 ";                    // "• ", as Option-8 then a space types it
   private static final int MOST_LINES = 1000;                         // lines bulleted at once, at the most

   /**
    * Make Bullet: "• " at the start of the caret's line, or of each line the selection is on (blank ones left
    * out); a line that starts "- " or "* " has that put right. Remove Bullet when they all have one. The
    * selection as last drawn counts if the right-click cleared it. Made, or taken off, in the editor's text
    * (the buffer: ecL.cfM(text, at) and cfM(at, length)), which tells the editor, which saves it as typing.
    */
   private void bulletItem(dKW menu) {
      ecl view = QOl();
      if (view == null || L_()) {
         return;
      }
      int from;
      int to;
      if (selected() != null) {
         from = view.ai3();
         to = view.qI1();
      } else if (shownSelection != null && shownFrom >= 0) {
         from = shownFrom;
         to = shownTo;
      } else {
         from = view.ai3();                                            // no selection: the caret, both ends
         to = from;
      }
      String all = text.UNj();
      List<Integer> starts = lineStarts(all, from, to);
      boolean several = starts.size() > 1;
      int bulleted = 0;
      int others = 0;
      for (int start : starts) {
         String line = lineAt(all, start);
         if (line.startsWith(BULLET)) {
            bulleted++;
         } else if (!several || !line.isBlank()) {
            others++;
         }
      }
      boolean remove = others == 0 && bulleted > 0;
      int n = remove ? bulleted : others;
      if (n == 0) {
         return;
      }
      String label = (remove ? "Remove " : "Make ") + (n == 1 ? "Bullet" : n + " Bullets");
      int a = from;
      int b = to;
      menu.cfM(label, () -> {
         try {
            bullets(a, b, remove);
         } catch (Throwable t) {
            ProjectPreview.once("bulleting the notes", t);
         }
      });
   }

   /** The bullets made or taken off, as the menu offered (the text read again: it is the text now). */
   private void bullets(int from, int to, boolean remove) {
      if (L_()) {
         return;
      }
      String all = text.UNj();
      int length = all.length();
      from = Math.max(0, Math.min(from, length));
      to = Math.max(from, Math.min(to, length));
      List<Integer> starts = lineStarts(all, from, to);
      boolean several = starts.size() > 1;
      for (int i = starts.size() - 1; i >= 0; i--) {                  // from the last: the earlier places stay put
         int start = starts.get(i);
         String line = lineAt(all, start);
         if (remove) {
            if (line.startsWith(BULLET)) {
               text.cfM(start, BULLET.length());
            }
         } else if (!line.startsWith(BULLET) && (!several || !line.isBlank())) {
            if (line.startsWith("- ") || line.startsWith("* ")) {
               text.cfM(start, 2);                                     // a typed bullet, put right
            }
            text.cfM(BULLET, start);
         }
      }
   }

   /**
    * Where each line from the one {@code from} is on to the one {@code to} is on starts (a line that starts
    * just at {@code to}, a selection ending at its start, left out). At most MOST_LINES.
    */
   private static List<Integer> lineStarts(String all, int from, int to) {
      List<Integer> starts = new ArrayList<>();
      int start = all.lastIndexOf('\n', from - 1) + 1;
      starts.add(start);
      int end = all.indexOf('\n', start);
      while (end >= 0 && end + 1 < to && starts.size() < MOST_LINES) {
         starts.add(end + 1);
         end = all.indexOf('\n', end + 1);
      }
      return starts;
   }

   private static String lineAt(String all, int start) {
      int end = all.indexOf('\n', start);
      return all.substring(start, end < 0 ? all.length() : end);
   }

   void changed() {
      if (following) {
         return;                                                       // the file's own text, put in: not saved back
      }
      changes++;
      try {
         File file = ask(project);
         if (file != null) {
            Notes.later(file, text.UNj());
            savedFor = file;
         }
      } catch (Throwable t) {
         ProjectPreview.once("noting a change to a note", t);
      }
   }

   /** Now and then: if the project has a file now, or a new one, the note goes there too. */
   void look() {
      long now = System.nanoTime();
      if (now - lookedAt < LOOK_EVERY_NS) {
         return;
      }
      lookedAt = now;
      File file = ask(project);
      if (file != null && !file.equals(savedFor)) {
         String note = text.UNj();
         if (!note.isEmpty()) {
            Notes.later(file, note);
         }
         savedFor = file;
      }
   }

   /**
    * 0.3.0-dev.2 (with the Project Panel's notes: "tasks update immediately, but the notes are not
    * updating"): twice a second while on the screen, the note as its file now has it, as the tasks card follows
    * its list (TasksCard.tick). Up to dev.1 a card read its note only when it was made: a note changed in the
    * other place (the Dashboard's card, the Project Panel's, another program) showed only when a project was
    * clicked again, and typing in the old text then wrote it over the change. The file's size and date are
    * asked first, off the UI thread, and it is read only when they changed (or while another card's text waits
    * to be written, or for 3 s after a change: a disk that keeps whole seconds); Notes.read gives a text
    * waiting to be written before the disk's. Shown only if nothing was typed here meanwhile (the edit count),
    * and never as empty when the file is there but couldn't be read (too big, held).
    */
   private void follow() {
      try {
         if (L_() || looking) {
            return;
         }
         File file = ask(project);
         if (file == null || !file.equals(savedFor)) {
            return;                                                    // no file yet, or a new one: look() saves there
         }
         looking = true;
         int seen = changes;
         String before = file.equals(stampFor) ? stamp : null;
         ProjectPreview.files(() -> {
            String read = null;
            String sized = null;
            boolean unchanged = false;
            try {
               File notes = Notes.fileFor(file);
               long modified = notes.lastModified();                   // (0 for no file)
               sized = notes.length() + ":" + modified;
               if (sized.equals(before) && Notes.waiting(file) == null
                     && Math.abs(System.currentTimeMillis() - modified) > 3000) {
                  unchanged = true;
               } else {
                  read = Notes.read(file);
                  if (read.isEmpty() && notes.length() > 0 && Notes.waiting(file) == null) {
                     read = null;                                      // there, but not read: the note is kept
                  }
               }
            } catch (Throwable t) {
               ProjectPreview.once("looking at a note's file", t);
            } finally {
               String text = read;
               String readAs = read == null ? null : sized;
               boolean same = unchanged;
               ProjectPreview.ui(() -> {
                  looking = false;
                  try {
                     if (same || L_()) {
                        return;
                     }
                     boolean settled = seen == changes && file.equals(savedFor);
                     stampFor = file;
                     stamp = settled ? readAs : null;                  // not compared now: read again next time
                     if (text != null && settled && !sameText(text, this.text.UNj())) {
                        Panel.note("a note changed in its file (another card, or by hand): shown");
                        show(text);
                     }
                  } catch (Throwable t) {
                     ProjectPreview.once("showing a note changed in its file", t);
                  }
               });
            }
         });
      } catch (Throwable t) {
         looking = false;
         ProjectPreview.once("following a note's file", t);
      }
   }

   /** The editor's whole text made the file's (not an edit: nothing is saved back). */
   private void show(String note) {
      following = true;
      try {
         int length = text.IwV();
         if (length > 0) {
            text.cfM(0, length);                                       // all of it out (ecL.cfM(at, length))
         }
         if (!note.isEmpty()) {
            text.cfM(note, 0);                                         // the file's in (ecL.cfM(String, at))
         }
      } finally {
         following = false;
      }
   }

   private static boolean sameText(String a, String b) {
      return a.replace("\r\n", "\n").replace('\r', '\n').stripTrailing()       // a blank note has no file: as ""
            .equals(b.replace("\r\n", "\n").replace('\r', '\n').stripTrailing());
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
         ProjectPreview.once("the notes coming on the screen", t);
      }
   }

   @Override
   public void iB_() {
      onScreen = false;
      try {
         super.iB_();
      } catch (Throwable t) {
         ProjectPreview.once("the notes going off the screen", t);
      }
   }

   private static File ask(Supplier<File> project) {
      try {
         return project.get();
      } catch (Throwable t) {
         ProjectPreview.once("finding the project's file", t);
         return null;
      }
   }

   @Override
   public tfK mL_() {
      return height < 0 ? new tfK(eLY(60L), eLY(40L)) : new tfK(0, eLY(height));
   }

   @Override
   public tfK iH_() {
      return new tfK(eLY(width), eLY(height < 0 ? 200L : height));
   }

   @Override
   public tfK nj_() {
      return height < 0 ? new tfK(Long.MAX_VALUE, Long.MAX_VALUE) : new tfK(eLY(width), eLY(height));
   }

   @Override
   public void cfM(SYo g) {
      super.cfM(g);
      try {
         shownSelection = selected();                                  // for Make Task, if a right-click clears it
         ecl view = QOl();
         if (shownSelection != null && view != null) {
            shownFrom = view.ai3();                                    // its start and end (ecZ: the lesser and the
            shownTo = view.qI1();                                      // greater of its anchor and its caret)
         } else {
            shownFrom = -1;
            shownTo = -1;
         }
      } catch (Throwable t) {
         ProjectPreview.once("noting the notes' selection", t);
      }
      try {
         ecl view = QOl();
         if (card != null && view != null) {
            card.measure(view.EUG(), view.FFu());                      // the card's height for all the notes
         }
      } catch (Throwable t) {
         ProjectPreview.once("measuring the notes' lines", t);
      }
      try {
         look();
         if (text.UNj().isEmpty()) {
            efu f = jl_().Ai().tp2();                                  // the section labels' font
            Hpk font = f == null ? null : kI_().cfM(f, this);
            if (font != null) {
               double u = g.cfM(1000L) / 1000.0;
               String hint = savedFor == null ? "Kept once the project is saved" : "Type notes for this project…";
               g.cfM(font);
               g.cfM(6 * u, 5 * u + font.cfM().cfM(), hint, jl_().BAa().Dah().cfM(this));
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("notes paint", t);
      }
   }
}
