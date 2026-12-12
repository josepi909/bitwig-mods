package io.github.josepi909.projectpreview;

import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.iok;                                                  // a colour
import bml.api.Settings;
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface

/**
 * The cards' background (0.3.0-dev.10): black, as Bitwig's browser lists its files, or the tiles' grey (the
 * look until dev.9). One switch for the three cards together, the notes, the tasks and the master recordings
 * ("all three panels, switchable together"), on the Dashboard and in the Project Panel: "Black backgrounds"
 * in the gear's panel. Black as a new install starts ("should be black to match the bw").
 *
 * Each card has a rounded grey border round it either way, as the browser's pane (his picture: "the curvery
 * grey border separating and containing each"; 1 px, #464646, measured in it). The black is the browser's
 * list's, #0A0A0A, the same as the preview strip's plate (measured; no theme colour gives it).
 *
 * One setting for every project, kept in the mod's settings in Patchbay. Read and set on the UI thread.
 */
final class Look {
   private static final String KEY = "cards.black";
   static final int BLACK = 0xFF0A0A0A;          // the browser's list (and the strip's plate)
   static final int BORDER = 0xFF464646;         // the browser pane's border
   private static final long RADIUS = 6;         // the cards' corners (as before)

   private static Boolean black;                 // null: not read yet

   private Look() {
   }

   /** Whether the cards are black (else the tiles' grey). */
   static boolean black() {
      Boolean known = black;
      if (known != null) {
         return known;
      }
      boolean read = true;
      try {
         Settings kept = Fold.store();
         if (kept != null) {
            read = kept.getBoolean(KEY, true);
         }
      } catch (Throwable t) {
         ProjectPreview.once("reading whether the cards are black", t);
      }
      black = read;
      return read;
   }

   static void black(boolean now) {
      black = now;
      try {
         Settings kept = Fold.store();
         if (kept != null) {
            kept.putBoolean(KEY, now);
         }
      } catch (Throwable t) {
         ProjectPreview.once("keeping whether the cards are black", t);
      }
   }

   /**
    * A filled rounded rectangle with true, smooth corners (0.3.0-dev.11: "we dont have the curves yet"). Bitwig's
    * xWe helper rounds only about 2 px whatever the radius asked; a path's rounded rectangle is what the
    * artwork's corners already used. Positions and radius in device pixels; nothing drawn when empty.
    */
   static void round(SYo g, double x, double y, double w, double h, double radius, iok colour) {
      if (colour == null || w <= 0 || h <= 0) {
         return;
      }
      double r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
      g.nVd();                                                         // a new path
      g.Hnt(x, y, w, h, r);                                            // ... the rounded rectangle
      g.Hnt(colour);
      g.wGc();                                                         // filled
   }

   /**
    * A card's background, painted under what it holds: the border's grey all over its rounded shape, then
    * the card's black (or grey) 1 px inside it. The caller catches.
    */
   static void card(dve card, SYo g) {
      double u = g.cfM(1000L) / 1000.0;                                // one pixel at the drawing's scale
      iok fill = black() ? new iok(BLACK) : Panel.colour(card, Panel.FILL);
      if (fill == null) {
         return;
      }
      iok line = new iok(BORDER);
      int radius = (int) Math.round(RADIUS * u);
      double w = card.Sxo(), h = card.yiX();
      Look.round(g, 0, 0, w, h, radius, line);                   // the border's colour, all over
      Look.round(g, u, u, w - 2 * u, h - 2 * u, Math.max(0, radius - (int) Math.round(u)), fill);
   }
}
