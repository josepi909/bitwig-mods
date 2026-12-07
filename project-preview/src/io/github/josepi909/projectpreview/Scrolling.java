package io.github.josepi909.projectpreview;

import bitwig.obf.dSG;                                                  // a scroll bar
import bitwig.obf.dSK;                                                  // a scroll view: its viewport and scroll bars
import bitwig.obf.dSX;                                                  // a viewport's scroll position, along one axis
import bitwig.obf.dTA;                                                  // a viewport: what a scroll view scrolls
import bitwig.obf.dTc;                                                  // a scroll bar, as a scroll view holds it
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.eeY;                                                  // a theme colour
import com.bitwig.base.geom.IBe;                                        // a direction: across or down
import com.bitwig.base.geom.tfK;                                        // a size: width, height

/**
 * Bitwig's scroll view (dSK over a viewport, dTA), as its own lists use it, for the cards' lists (the master
 * recordings, the tasks), scrolling up and down only: each row as wide as the room. Its bars are Bitwig's,
 * kept thin: Bitwig's bar (dSG) draws a 4 px handle at the edge of its 12 px strip, and the whole strip once
 * the mouse is over it, over the rows' right end (the takes' stars, the tasks' crosses). Bar never hears
 * the mouse come in (iD_ false: Bitwig sends entering and leaving only to a widget that asks), so it stays
 * thin; it still scrolls by dragging its handle, and the mouse wheel scrolls the list. Its strip is 8 px (the
 * handle at its far edge, 4 px from the rows), and in the lists it sits beside the rows, not over them
 * (dSL.E3(false): the rows lose its width while it shows), so the rows' stars and crosses still take
 * their clicks. The notes editor gets the same bars, over its text's right edge (see
 * ProjectPreviewHooks.notesBar).
 */
final class Scrolling {
   private Scrolling() {
   }

   /** A scroll bar that stays thin: Bitwig's, deaf to the mouse coming over it. */
   static final class Bar extends dSG {
      private static final long ACROSS = 8;      // the strip's thickness (Bitwig's: 12)

      Bar(IBe direction) {
         super();
         MRY(direction);                                               // as dSG.cfM(IBe) makes one
         H_();
      }

      @Override
      public boolean iD_() {                                           // asks for no entering and leaving
         return false;
      }

      @Override
      public tfK mL_() {
         return thin(super.mL_());
      }

      @Override
      public tfK iH_() {
         return thin(super.iH_());
      }

      @Override
      public tfK nj_() {
         return thin(super.nj_());
      }

      /** Bitwig's size, ACROSS px thick: wide for a bar that runs down (IBe.MRY), tall for one across. */
      private tfK thin(tfK size) {
         try {
            long across = eLY(ACROSS);
            return AVR() == IBe.MRY ? new tfK(across, size.IwV()) : new tfK(size.FzB(), across);
         } catch (Throwable t) {
            ProjectPreview.once("a thin scroll bar's size", t);
            return size;
         }
      }
   }

   /** A bar for a direction: a thin one, or Bitwig's own if that can't be made. */
   static dSG bar(IBe direction) {
      try {
         return new Bar(direction);
      } catch (Throwable t) {
         ProjectPreview.once("a thin scroll bar", t);
         return dSG.cfM(direction);                                    // Bitwig's own
      }
   }

   /** A list in a scroll view: up and down only, with thin bars. */
   static final class View extends dSK {
      private dTA viewport;

      View(dTA viewport) {
         super();                                                      // makes its bars (cfM(IBe), below)
         this.viewport = viewport;
         MRY(viewport);                                                // as dSK.cfM(dTA) sets one up
         H_();
         try {
            E3(false);                                                 // the bar beside the rows, not over them
         } catch (Throwable t) {
            ProjectPreview.once("a scroll view's bar beside its rows", t);
         }
      }

      /** Each of the view's two bars, as Bitwig's scroll view makes them (dTn's constructor asks). */
      @Override
      public dTc cfM(IBe direction) {                                  // protected in Bitwig; public in the compile jar
         try {
            return bar(direction);
         } catch (Throwable t) {
            ProjectPreview.once("a scroll view's bar", t);
            return dSG.cfM(direction);                                 // Bitwig's own
         }
      }

      /** Scrolled to the top. */
      void toStart() {
         try {
            dSX down = viewport == null ? null : viewport.xlY();      // the up-and-down position
            if (down != null) {
               // 0.2.0-dev.42: 0 is the top. PD3() is the height in sight, not the least position (read in the
               // bytecode: dSX.MRY(long) keeps the position between 0 and Esj() - PD3(), the content's height
               // less what shows; dSX.UNj(), Bitwig's own "to the end", goes to Esj() - PD3()), so up to dev.41
               // a new take scrolled the list one page down. As Project Browser's Scrolling has it.
               down.MRY(0L);
            }
         } catch (Throwable t) {
            ProjectPreview.once("scrolling a list to the top", t);
         }
      }

      /** Scrolled to the bottom. */
      void toEnd() {
         try {
            dSX down = viewport == null ? null : viewport.xlY();
            if (down != null) {
               down.MRY(down.Esj());                                   // the content's height: past the most,
                                                                       // which MRY brings back to it (Esj - PD3)
            }
         } catch (Throwable t) {
            ProjectPreview.once("scrolling a list to the bottom", t);
         }
      }
   }

   /** The content in a scroll view (up and down only), or the content itself if one can't be made. */
   static dve of(dve content) {
      try {
         dTA viewport = dTA.FzB(content);                              // the viewport, the content in it
         viewport.eLY(false);                                          // no sideways scrolling: as wide as the room
         try {
            // 0.2.0-dev.8: no dark fade at an edge with more to scroll to ("remove this shading/gradient
            // please": the tasks' and the takes' last rows in sight were dimmed). Bitwig's viewport paints it
            // (dTA.cfM(SYo, Jkg, int), 16 px) in the colour dTA.cfM(eeY) sets (the theme's eff.emh() from its
            // constructor), and paints none for null: the paint's first lines are "no colour: return". Nothing
            // else reads that colour. As Project Browser's lists since its dev.23.
            viewport.cfM((eeY) null);
         } catch (Throwable t) {
            ProjectPreview.once("a scroll view without its fade", t);
         }
         return new View(viewport);
      } catch (Throwable t) {
         ProjectPreview.once("a scroll view", t);
         return content;
      }
   }
}
