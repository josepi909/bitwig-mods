package io.github.josepi909.projectpreview;

import bitwig.obf.dJH;                                                  // a press
import bitwig.obf.dJJ;                                                  // the mouse coming over
import bitwig.obf.dJL;                                                  // the mouse leaving
import bitwig.obf.dJM;                                                  // a move while pressed
import bitwig.obf.dWb;                                                  // a box of widgets
import bitwig.obf.doW;                                                  // a click's action: its name, what it does
import bitwig.obf.drX;                                                  // a press tracker
import bitwig.obf.eoJ;                                                  // a click's kind
import bitwig.obf.eoV;                                                  // the keys held
import bitwig.obf.eoW;                                                  // a mouse button
import bitwig.obf.iok;                                                  // a colour
import com.bitwig.base.geom.IBe;
import com.bitwig.base.geom.tfK;
import com.bitwig.graphics.SYo;

/**
 * The bar between the Project Panel's Notes and Tasks cards (0.3.0-dev.13: "can we make the gap between notes and
 * tasks dragable ,, up and down ( in the side panel view only ) ,, witht he drag bar icon"). The gap's height,
 * with a grip of three short grey lines in its middle (lighter while the mouse is over it or drags it; Bitwig has
 * no grip icon of its own). Drag it up or down: the room moves between the two cards (the section stays as tall).
 * Double-click it: the cards size themselves again. Does nothing, and shows no grip, while either card is folded.
 *
 * The drag as the volume bar's (TakesCard.VolumeDrag): a press tracker (drX) that says jC_() true, so Bitwig's
 * window hands it every move; the move so far is OzW() (device px, down).
 */
final class DragBar extends dWb {
   /** What the bar moves. */
   interface Split {
      boolean active();                     // both cards there and open

      void start();                         // a press: the cards' heights as they are now

      void move(double down);               // the mouse this far (logical px) below the press

      void automatic();                     // a double-click: the cards size themselves again
   }

   static final long HEIGHT = 9;                 // the gap between the cards (logical px)
   private static final long GRIP_WIDTH = 18;
   private static final int GRIP = 0xFF6A6A6A;  // the lines' grey
   private static final int GRIP_HOT = 0xFFBDBDBD;

   private final Split split;
   private boolean over;
   private boolean dragging;

   DragBar(Split split) {
      super();
      this.split = split;
      FzB(IBe.MRY);                                                    // a column (nothing in it)
      H_();
   }

   @Override
   public tfK mL_() {
      return new tfK(0, eLY(HEIGHT));
   }

   @Override
   public tfK iH_() {
      return new tfK(eLY(GRIP_WIDTH), eLY(HEIGHT));
   }

   @Override
   public tfK nj_() {
      return new tfK(Long.MAX_VALUE, eLY(HEIGHT));     // dev.14: as wide as the column. An empty box's
                                                           // greatest width is 0, and a box leaves out a child whose
                                                           // greatest width or height is 0 (dWk.ERO, read 2026-12-12):
                                                           // dev.13's bar had no height, so no gap and no grip
   }

   private boolean active() {
      try {
         return split.active();
      } catch (Throwable t) {
         ProjectPreview.once("the drag bar's state", t);
         return false;
      }
   }

   @Override
   public boolean iD_() {                                              // the mouse coming and going
      return true;
   }

   @Override
   public void cfM(dJJ entered) {
      super.cfM(entered);
      try {
         over = true;
         jbi();
      } catch (Throwable t) {
         ProjectPreview.once("the mouse over the drag bar", t);
      }
   }

   @Override
   public void cfM(dJL left) {
      super.cfM(left);
      try {
         over = false;
         jbi();
      } catch (Throwable t) {
         ProjectPreview.once("the mouse leaving the drag bar", t);
      }
   }

   /** The grip: three short lines, 2 px apart, in the bar's middle. */
   @Override
   public void cfM(SYo g) {
      super.cfM(g);
      try {
         if (!active()) {
            return;
         }
         double u = g.cfM(1000L) / 1000.0;                             // one pixel at the drawing's scale
         double w = GRIP_WIDTH * u;
         double x = Math.round((Sxo() - w) / 2);
         double y = Math.round(yiX() / 2 - 3 * u);
         iok line = new iok(over || dragging ? GRIP_HOT : GRIP);
         for (int i = 0; i < 3; i++) {
            Look.round(g, x, y + i * 3 * u, w, Math.max(1, Math.round(u)), 0, line);
         }
      } catch (Throwable t) {
         ProjectPreview.once("the drag bar's paint", t);
      }
   }

   /** A left press (not the second of a double-click) follows the mouse. */
   @Override
   public drX MRY(eoW button, double x, double y, eoV keys, int clicks) {   // protected in Bitwig; public in the compile jar
      try {
         if (button == eoW.cfM && clicks <= 1 && active()) {
            split.start();
            dragging = true;
            jbi();
            return new Follow(this);
         }
      } catch (Throwable t) {
         ProjectPreview.once("a press on the drag bar", t);
      }
      return super.MRY(button, x, y, keys, clicks);
   }

   @Override
   public doW cfM(double x, double y, eoV modifiers, eoJ kind) {    // protected in Bitwig; public in the compile jar
      try {
         if (!active()) {
            return null;
         }
         return new doW("Automatic Size", event -> {
            try {
               ProjectPreview.ui(() -> {
                  try {
                     split.automatic();
                  } catch (Throwable t) {
                     ProjectPreview.once("the cards sized automatically", t);
                  }
               });
            } catch (Throwable t) {
               ProjectPreview.once("double-clicking the drag bar", t);
            }
         });
      } catch (Throwable t) {
         ProjectPreview.once("the drag bar's double-click", t);
         return null;
      }
   }

   private void moved(double down) {
      try {
         long unit = eLY(1000L);
         if (unit > 0) {
            split.move(down * 1000.0 / unit);
         }
      } catch (Throwable t) {
         ProjectPreview.once("dragging the drag bar", t);
      }
   }

   private void released() {
      try {
         dragging = false;
         jbi();
      } catch (Throwable t) {
         ProjectPreview.once("the drag bar let go", t);
      }
   }

   /**
    * The press tracker: every move (jC_() true, else Bitwig hands it only the press and the release), the
    * distance so far (OzW(), device px) to the bar.
    */
   private static final class Follow extends drX {
      private final DragBar bar;

      Follow(DragBar bar) {
         super();
         this.bar = bar;
      }

      @Override
      public boolean jC_() {                                           // the moves, too, are this tracker's
         return true;
      }

      @Override
      public void cfM(dJH press) {
         try {
            bar.moved(0);
         } catch (Throwable t) {
            ProjectPreview.once("the drag bar pressed", t);
         }
      }

      @Override
      public void cfM(dJM move) {
         try {
            bar.moved(OzW());
         } catch (Throwable t) {
            ProjectPreview.once("the drag bar moved", t);
         }
      }

      @Override
      public void cfM(bitwig.obf.dJI release) {
         try {
            bar.released();
         } catch (Throwable t) {
            ProjectPreview.once("the drag bar released", t);
         }
         super.cfM(release);
      }
   }
}
