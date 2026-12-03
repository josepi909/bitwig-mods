package io.github.josepi909.projectpreview;

import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dnF;                                                  // a padding around one widget: left, right, top, bottom
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.ecM;                                                  // told of each change to a text
import bitwig.obf.ecR;                                                  // Bitwig's multi-line text editor
import bitwig.obf.ecg;                                                  // a plain text buffer the editor edits
import bitwig.obf.efu;                                                  // a theme font
import bitwig.obf.eim;                                                  // a text style: font, colours, frame
import bitwig.obf.ejt;                                                  // something that gives a colour
import bitwig.obf.iok;                                                  // a colour
import com.bitwig.base.geom.IBe;                                        // a box's direction
import com.bitwig.base.geom.tfK;                                        // a size: width, height
import com.bitwig.graphics.Hpk;                                         // a font at the drawing's scale
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface
import com.bitwig.graphics.xWe;                                         // its rounded-rectangle helper

import java.io.File;
import java.util.function.Supplier;

/**
 * A project's notes in Bitwig's multi-line text editor, on the Dashboard. Each
 * change is handed to Notes, which writes it once typing pauses. The project is asked for at each change,
 * so a project saved under a new name (or saved for the first time) gets the note at its new place; the
 * editor also looks now and then while it is drawn, so the note follows such a save without a keystroke.
 * A hint shows faintly while the note is empty.
 *
 * The editor draws no background of its own (its style's "Display Background" is taken off its frame):
 * it sits in a card painted like the Tempo and Key tiles, under a NOTES label, its text in the style's
 * light text colour.
 */
final class NotesEditor extends ecR {
   private static final long LOOK_EVERY_NS = 1_000_000_000L;

   private final ecg text;
   private final Supplier<File> project;     // the .bwproject, or null while there is none
   private final long width;                 // logical px
   private final long height;                // logical px; below 0: as tall as it is given
   private File savedFor;                    // the project the note was last read or saved for
   private long lookedAt;

   /**
    * The notes in a card like the Tempo and Key tiles: a NOTES label over the editor, on the tiles' grey.
    * Of fixed size, or with a height below 0 as big as it is given.
    */
   /** With the note's text already read (off the UI thread), or null to read it here. */
   static dve card(Supplier<File> project, long width, long height, String note) {
      try {
         dWb column = dWb.UNj(2);                                      // a column
         column.HL(dnF.cfM(Panel.label("Notes"), 3, 0, 0, 0));        // in line with the editor's text
         column.cfM(create(project, Math.max(60L, width - 14), -1, note), 1.0f);   // the rest of the card
         return new Card(dnF.cfM(column, 7, 7, 9, 5), width, height);
      } catch (Throwable t) {
         ProjectPreview.once("the notes card", t);
         return create(project, width, height, note);
      }
   }

   /** The card: its content on a rounded patch of the tiles' grey. */
   private static final class Card extends dWb {
      private final long width;               // logical px
      private final long height;              // logical px; below 0: as big as it is given

      Card(dve content, long width, long height) {
         super();
         this.width = width;
         this.height = height;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      @Override
      public tfK mL_() {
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
   static dve create(Supplier<File> project, long width, long height, String note) {
      try {
         File file = ask(project);
         ecg text = new ecg(file == null ? "" : note != null ? note : Notes.read(file));
         NotesEditor editor = new NotesEditor(text, project, width, height, file);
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

   private NotesEditor(ecg text, Supplier<File> project, long width, long height, File file) {
      super();
      this.text = text;
      this.project = project;
      this.width = width;
      this.height = height;
      this.savedFor = file;
      MRY(text);                                                       // as ecR.cfM(ecL) sets one up
      H_();
      plain();
   }

   /** Each time Bitwig gives the editor its style: the style, then no background on its frame. */
   @Override
   public void cfM(eim style) {                                        // protected in Bitwig; public in the compile jar
      super.cfM(style);
      plain();
   }

   /** No background on the editor's frame, so the card's grey shows through. */
   private void plain() {
      try {
         dnF frame = gfw();
         if (frame != null) {
            frame.UNj((ejt) null);                                     // none (Bitwig allows null)
         }
      } catch (Throwable t) {
         ProjectPreview.once("the notes editor's background", t);
      }
   }

   void changed() {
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
