package io.github.josepi909.projectbrowser;

import bitwig.obf.iok;                                                  // a colour
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface

/**
 * A filled rounded rectangle with true, smooth corners (0.3.0-dev.4, as Project Preview's boxes): Bitwig's xWe
 * helper rounds only about 2 px whatever the radius asked; a path's rounded rectangle is what the thumbnails'
 * artwork already used. Positions and radius in device pixels. The caller catches.
 */
final class Round {
   private Round() {
   }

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
}
