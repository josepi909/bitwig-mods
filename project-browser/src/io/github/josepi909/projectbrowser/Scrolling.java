package io.github.josepi909.projectbrowser;

import bitwig.obf.dSG;                                                  // a scroll bar
import bitwig.obf.dSK;                                                  // a scroll view: its viewport and scroll bars
import bitwig.obf.dSX;                                                  // a viewport's scroll position, along one axis
import bitwig.obf.dTA;                                                  // a viewport: what a scroll view scrolls
import bitwig.obf.dTc;                                                  // a scroll bar, as a scroll view holds it
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.eeY;                                                  // a colour of the theme
import com.bitwig.base.geom.IBe;                                        // a direction: across or down
import com.bitwig.base.geom.tfK;                                        // a size: width, height

/**
 * Bitwig's scroll view (dSK over a viewport, dTA), as its own lists use it, for the browser's list (copied from Project Preview, as mods share no classes; there, for the master
 * recordings, the tasks), scrolling up and down only: each row as wide as the room. Its bars are Bitwig's,
 * kept thin: Bitwig's bar (dSG) draws a 4 px handle at the edge of its 12 px strip, and the whole strip once
 * the mouse is over it, over the rows' right end (the takes' stars, the tasks' crosses). Bar never hears
 * the mouse come in (iD_ false: Bitwig sends entering and leaving only to a widget that asks), so it stays
 * thin; it still scrolls by dragging its handle, and the mouse wheel scrolls the list. Its strip is 8 px (the
 * handle at its far edge, 4 px from the rows), and in the lists it sits beside the rows, not over them
 * (dSL.E3(false): the rows lose its width while it shows), so the rows' stars and crosses still take
 * their clicks.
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
            ProjectBrowser.once("a thin scroll bar's size", t);
            return size;
         }
      }
   }

   /** A bar for a direction: a thin one, or Bitwig's own if that can't be made. */
   static dSG bar(IBe direction) {
      try {
         return new Bar(direction);
      } catch (Throwable t) {
         ProjectBrowser.once("a thin scroll bar", t);
         return dSG.cfM(direction);                                    // Bitwig's own
      }
   }

   /** A list in a scroll view: up and down only, with thin bars. */
   static final class View extends dSK {
      private dTA viewport;
      private long tall;                         // the height it asks for, whatever it holds (0: its content's)
      private int told;                          // scroll positions logged so far (the first few)

      /**
       * over: the bar is drawn over the content's right edge, as Bitwig's scroll views do by themselves (the
       * content then keeps one width whether the bar shows or not; the caller leaves that edge empty); else
       * beside the rows, which lose its width while it shows.
       */
      View(dTA viewport, boolean over) {
         super();                                                      // makes its bars (cfM(IBe), below)
         this.viewport = viewport;
         MRY(viewport);                                                // as dSK.cfM(dTA) sets one up
         H_();
         if (!over) {
            try {
               E3(false);                                              // the bar beside the rows, not over them
            } catch (Throwable t) {
               ProjectBrowser.once("a scroll view's bar beside its rows", t);
            }
         }
      }

      /**
       * Each of the view's two bars, as Bitwig's scroll view makes them (dTn's constructor asks): Bitwig's own,
       * which widens its grab to the whole 12 px strip when the mouse is over it (dev.1's thin bar, from
       * Project Preview, stayed 4 px: too small to grab, as it sits beside the rows here, not over buttons).
       */
      @Override
      public dTc cfM(IBe direction) {                                  // protected in Bitwig; public in the compile jar
         try {
            return dSG.cfM(direction);                                 // Bitwig's own
         } catch (Throwable t) {
            ProjectBrowser.once("a scroll view's bar", t);
            return bar(direction);                                     // the thin one
         }
      }

      /**
       * Asks for this height (px) whatever the list holds, so the page around it keeps its size: a short
       * list (a filter that lets few projects through) no longer lets Bitwig's info area below take the room.
       */
      void tall(long px) {
         tall = px;
      }

      @Override
      public tfK iH_() {
         return tallest(super.iH_());
      }

      @Override
      public tfK nj_() {
         return tallest(super.nj_());
      }

      private tfK tallest(tfK own) {
         if (tall <= 0 || own == null) {
            return own;
         }
         try {
            long h = eLY(tall);
            return own.IwV() >= h ? own : new tfK(own.FzB(), h);
         } catch (Throwable t) {
            ProjectBrowser.once("a list's height", t);
            return own;
         }
      }

      /** Scrolled the least that shows the rows from `top`, `height` tall (in the list's units). */
      void show(long top, long height) {
         try {
            dSX down = viewport == null ? null : viewport.xlY();
            if (down == null) {
               return;
            }
            long at = down.dvk();
            long room = yiX();                                         // the view's own height: what shows
            if (top < at) {
               down.MRY(top);
            } else if (room > 0 && top + height > at + room) {
               down.MRY(top + height - room);
            }
         } catch (Throwable t) {
            ProjectBrowser.once("scrolling a row into view", t);
         }
      }

      /** Scrolled to the top (the first few times logged: where it was, where it went). */
      void toStart() {
         try {
            dSX down = viewport == null ? null : viewport.xlY();      // the up-and-down position
            if (down != null) {
               long was = down.dvk();
               down.MRY(0L);                                           // the top (PD3() is the height that
               if (told < 6) {                                         // shows, not the least: dev.4 went a page down)
                  told++;
                  ProjectBrowser.log("list to the top: position " + was + " -> " + down.dvk() + " (shows "
                        + down.PD3() + " of " + down.Esj() + ")", null);
               }
            }
         } catch (Throwable t) {
            ProjectBrowser.once("scrolling a list to the top", t);
         }
      }

      /** Scrolled to the bottom. */
      void toEnd() {
         try {
            dSX down = viewport == null ? null : viewport.xlY();
            if (down != null) {
               down.MRY(Math.max(0L, down.Esj() - down.PD3()));        // the content's height less what shows
            }
         } catch (Throwable t) {
            ProjectBrowser.once("scrolling a list to the bottom", t);
         }
      }
   }

   /**
    * The content in a scroll view (up and down only), or the content itself if one can't be made; over: the
    * bar over the content's right edge (see View).
    */
   static dve of(dve content, boolean over) {
      try {
         dTA viewport = dTA.FzB(content);                              // the viewport, the content in it
         viewport.eLY(false);                                          // no sideways scrolling: as wide as the room
         try {
            // dev.23: no dark fade at an edge with more to scroll to ("some unwanted shader/gradient going on
            // here? please remove"). Bitwig's viewport paints it (dTA.cfM(SYo, Jkg, int), 16 px, gfw()) in the
            // colour dTA.cfM(eeY) sets (the theme's eff.emh() from its constructor), and paints none for null:
            // the paint's first lines are "no colour: return". Nothing else reads that colour.
            viewport.cfM((eeY) null);
         } catch (Throwable t) {
            ProjectBrowser.once("a scroll view without its fade", t);
         }
         return new View(viewport, over);
      } catch (Throwable t) {
         ProjectBrowser.once("a scroll view", t);
         return content;
      }
   }
}
