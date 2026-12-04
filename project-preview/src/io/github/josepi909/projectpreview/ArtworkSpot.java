package io.github.josepi909.projectpreview;

import bitwig.obf.NIj;                                                  // the PNG file type, for a file dialog
import bitwig.obf.SbG;                                                  // a file type
import bitwig.obf.cyP;                                                  // the JPEG file type (jpg, jpeg)
import bitwig.obf.dAa;                                                  // a button: text and/or icon, and a click action
import bitwig.obf.dIW;                                                  // a drag session: what a widget does with a drag over it
import bitwig.obf.dJJ;                                                  // the mouse entering a widget
import bitwig.obf.dJL;                                                  // the mouse leaving it
import bitwig.obf.dJB;                                                  // a drag's drop
import bitwig.obf.dJx;                                                  // a drag entering
import bitwig.obf.dJy;                                                  // a drag leaving
import bitwig.obf.dJz;                                                  // a drag moving over
import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dnF;                                                  // a padding around one widget: left, right, top, bottom
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.eob;                                                  // what a drag carries
import bitwig.obf.iok;                                                  // a colour
import com.bitwig.base.geom.IBe;                                        // a box's direction
import com.bitwig.base.geom.tfK;                                        // a size: width, height
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface
import com.bitwig.graphics.qc1;                                         // an image in Bitwig's drawing memory
import com.bitwig.graphics.xWe;                                         // its rounded-rectangle helper
import com.bitwig.windowing_system.RKg;                                 // what a file dialog may choose: files only, ...
import com.bitwig.windowing_system.Wkj;                                 // a drag's effect: not allowed, copy, ...
import com.bitwig.windowing_system.WzZ;                                 // Bitwig's native file dialog

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.function.Consumer;

/**
 * The project's artwork on the Dashboard: a square, the image cut to fill it, its corners rounded like
 * the tiles'. With no artwork, a tile-grey square with a "Choose…" button (Bitwig's own file dialog, PNG
 * and JPEG) and a note that an image can be dropped on it. An image dropped from the Finder (one PNG or
 * JPEG) sets it too, and replaces artwork already there; the square is lit with Bitwig's drop colour while
 * such a drag is over it. What is chosen or dropped goes to the panel, which copies it beside the project.
 *
 * With an image, a pencil (choose another) and a cross (remove it) show in its top right corner while the
 * mouse is over the square (Bitwig tells a widget that asks, iD_, when the mouse enters and leaves it).
 *
 * The image (already small, see Artwork) is handed to Bitwig's drawing on the UI thread the first time it
 * is drawn, and given back when the square leaves the screen (made again if it comes back). Drawn as
 * Bitwig draws its own images: save, clip to the square, move and scale, paint at 0,0, restore.
 */
final class ArtworkSpot extends dWb {
   private final long size;                                             // logical px a side
   private final BufferedImage image;                                   // null: none
   private final File project;                                          // whose artwork (null: none can be set)
   private final Consumer<File> chosen;                                 // given an image chosen or dropped
   private final Runnable remove;                                       // takes the project's own artwork away (null: none)
   private static final String HOVER = "Hover Icon button (brighter)";
   private static final long BUTTON = 20;                               // the corner buttons' size
   private static final long INSET = 4;                                 // their distance from the corner
   private final dIW session = new Drop();                              // the one drag session, every move
   private qc1 drawn;                                                   // the image in Bitwig's drawing memory
   private boolean over;                                                // an image is being dragged over it
   private boolean choosing;                                            // the file dialog is open
   private final dve buttons;                                           // the pencil and cross (null: none)
   private boolean hovered;                                             // the mouse is over the square

   ArtworkSpot(long size, BufferedImage image, File project, Consumer<File> chosen, Runnable remove) {
      super();
      this.size = size;
      this.image = image;
      this.project = project;
      this.chosen = chosen;
      this.remove = remove;
      FzB(IBe.MRY);                                                     // a column
      H_();
      if (image != null && project != null) {                           // a pencil to change it, a cross to remove it
         dWb corner = dWb.IwV(0);                                       // a row: ... pencil, cross
         corner.JJY();
         corner.HL(new Panel.Box(icon("pencil.svg", this::choose), BUTTON, BUTTON));
         if (remove != null) {
            corner.HL(new Panel.Box(icon("close.svg", this::removeOwn), BUTTON, BUTTON));
         }
         buttons = dnF.cfM(corner, 0, (int) INSET, (int) INSET, 0);
         buttons.t_(false);                                             // shown only while the mouse is over the square
         HL(buttons);
         JJY();
      } else {
         buttons = null;
      }
      if (image == null && project != null && size < 100) {             // how to add one, in a small square: a
         dWb button = dWb.IwV(0);                                       // camera with a plus in the middle (a drop
         button.JJY();                                                  // works too); a + until dev.19
         button.HL(new Camera(icon("checkbox_off.svg", this::choose))); // Bitwig's: draws nothing (ours is drawn)
         button.JJY();
         JJY();
         HL(button);
         JJY();
      } else if (image == null && project != null) {                    // how to add one
         dAa choose = dAa.cfM("Choose…", this::choose);
         dWb button = dWb.IwV(0);                                       // a row: the button in the middle
         button.JJY();
         button.HL(choose);
         button.JJY();
         dWb note = dWb.IwV(0);
         note.JJY();
         note.HL(Panel.small("or drop an image"));
         note.JJY();
         JJY();
         HL(button);
         Hnt(6L);
         HL(note);
         JJY();
      }
   }

   @Override
   public tfK mL_() {
      return new tfK(eLY(size), eLY(size));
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
      try {
         paint(g);
      } catch (Throwable t) {
         ProjectPreview.once("artwork paint", t);
      }
      super.cfM(g);
      try {
         if (over) {
            lit(g);
         }
      } catch (Throwable t) {
         ProjectPreview.once("artwork drop paint", t);
      }
   }

   private void paint(SYo g) {
      double u = g.cfM(1000L) / 1000.0;                                 // one pixel at the drawing's scale
      double w = Sxo(), h = yiX();
      double radius = Math.round(6 * u);
      if (image != null && drawn == null) {
         drawn = g.cfM().cfM(image, false);                              // into Bitwig's drawing memory (UI thread)
      }
      if (drawn != null && drawn.UNj() > 0 && drawn.IwV() > 0) {
         double scale = Math.max(w / drawn.UNj(), h / drawn.IwV());      // fill the square
         g.qoU();                                                       // save
         try {
            g.nVd();                                                    // a new path
            g.Hnt(0, 0, w, h, radius);                                  // ... the rounded square
            g.lYc();                                                    // clip to it
            g.FzB(Math.floor((w - drawn.UNj() * scale) / 2), Math.floor((h - drawn.IwV() * scale) / 2));
            g.Hnt(scale, scale);                                        // scale
            g.cfM(drawn, 0, 0, com.bitwig.graphics.CHR.IwV);             // bilinear
         } finally {
            g.ucQ();                                                    // restore
         }
         if (project != null && buttons != null && hovered) {
            backing(g, u, w);
         }
         return;
      }
      iok fill = Panel.colour(this, Panel.FILL);
      if (fill != null) {
         xWe.cfM(g, u, 0, 0, w, h, fill, fill, (int) radius);
      }
   }

   private static dAa icon(String svg, Runnable click) {
      dAa button = dAa.mtS();
      button.TMF(svg);
      button.Hnt(click);
      button.tp2(HOVER);
      return button;
   }

   private void removeOwn() {
      try {
         if (remove != null) {
            remove.run();
         }
      } catch (Throwable t) {
         ProjectPreview.once("removing artwork", t);
      }
   }

   /**
    * The empty square's button: a camera with a plus, drawn here (Bitwig has no plain picture or camera icon,
    * only coloured ones), over a button that draws nothing and takes the click. The info line's grey, lighter
    * while the mouse is over it, as the tasks' crosses. Drawn as Bitwig fills its shapes: a path (nVd, then
    * moveTo MRY(x,y), lineTo cfM(x,y), closePath E3, a circle MRY(x,y,r), a rounded rectangle Hnt(x,y,w,h,r),
    * a rectangle MRY(x,y,w,h)), its colour Hnt(iok), fill wGc (as aod: MRY(DDDD), Hnt(iok), wGc).
    */
   private static final class Camera extends dWb {
      private static final long WIDTH = 30;                             // logical px
      private static final long HEIGHT = 26;
      private static final double SCALE = 1.15;                         // the drawing's units to logical px
      private boolean over;                                             // the mouse is over it

      Camera(dve button) {
         super();
         FzB(IBe.MRY);                                                  // a column: the button, filling it
         H_();
         HL(button);
      }

      @Override
      public tfK mL_() {
         return new tfK(eLY(WIDTH), eLY(HEIGHT));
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
         super.cfM(g);                                                  // the button, under the camera
         try {
            draw(g);
         } catch (Throwable t) {
            ProjectPreview.once("the artwork's camera", t);
         }
      }

      /** In units of a 24-wide drawing: the body, its top, the lens, and the plus in a ring at the top right. */
      private void draw(SYo g) {
         double u = g.cfM(1000L) / 1000.0;                              // one pixel at the drawing's scale
         iok grey = jl_().BAa().Dah().cfM(this);                        // the info line's grey
         iok back = Panel.colour(this, Panel.FILL);                     // the square's own grey: the cut-outs
         if (grey == null || back == null) {
            return;
         }
         iok ink = over ? grey.cfM(new iok(0xFFFFFFFF), 0.6f) : grey;
         double k = SCALE * u;
         double ox = Sxo() / 2 - 13.35 * k;                             // the drawing's middle (x 2 to 24.7,
         double oy = yiX() / 2 - 10.4 * k;                              // y 0.8 to 20) at the box's middle
         g.nVd();                                                       // the top, where the shutter is
         g.MRY(ox + 6 * k, oy + 8 * k);
         g.cfM(ox + 7.5 * k, oy + 5.2 * k);
         g.cfM(ox + 12.5 * k, oy + 5.2 * k);
         g.cfM(ox + 14 * k, oy + 8 * k);
         g.E3();
         fill(g, ink);
         g.nVd();                                                       // the body
         g.Hnt(ox + 2 * k, oy + 7.5 * k, 17 * k, 12.5 * k, 2 * k);
         fill(g, ink);
         circle(g, ox + 10.5 * k, oy + 13.8 * k, 4.2 * k, back);        // the lens: a ring
         circle(g, ox + 10.5 * k, oy + 13.8 * k, 2.7 * k, ink);
         circle(g, ox + 19.5 * k, oy + 6 * k, 5.2 * k, back);           // the plus: a gap round it,
         circle(g, ox + 19.5 * k, oy + 6 * k, 4.2 * k, ink);            // ... its disc,
         double bar = 1.6 * k, arm = 2.4 * k;
         g.nVd();                                                       // ... and the plus cut out of it
         g.MRY(ox + 19.5 * k - bar / 2, oy + 6 * k - arm, bar, 2 * arm);
         fill(g, back);
         g.nVd();
         g.MRY(ox + 19.5 * k - arm, oy + 6 * k - bar / 2, 2 * arm, bar);
         fill(g, back);
      }

      private static void circle(SYo g, double x, double y, double r, iok colour) {
         g.nVd();
         g.MRY(x, y, r);
         fill(g, colour);
      }

      private static void fill(SYo g, iok colour) {
         g.Hnt(colour);
         g.wGc();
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
            jbi();                                                      // drawn again
         } catch (Throwable t) {
            ProjectPreview.once("the artwork's camera hover", t);
         }
      }
   }

   /** Behind the corner buttons: a small dark patch, so they show on any image. */
   private void backing(SYo g, double u, double w) {
      int buttons = remove != null ? 2 : 1;
      double bw = (BUTTON * buttons + 4) * u, bh = (BUTTON + 4) * u;
      double x = w - (INSET + BUTTON * buttons + 2) * u, y = (INSET - 2) * u;
      iok patch = Panel.colour(this, "Grey 1");
      if (patch != null) {
         xWe.cfM(g, u, x, y, bw, bh, patch, patch, (int) Math.round(4 * u));
      }
   }

   /** A drag of an image over it: a frame in Bitwig's drop colour. */
   private void lit(SYo g) {
      double u = g.cfM(1000L) / 1000.0;
      double w = Sxo(), h = yiX(), t = 2 * u;
      iok c = Panel.colour(this, "Drop Indicator");
      if (c == null) {
         c = Panel.colour(this, "Grey 6");
      }
      if (c != null) {
         xWe.cfM(g, u, 0, 0, w, t, c, c, 0);
         xWe.cfM(g, u, 0, h - t, w, t, c, c, 0);
         xWe.cfM(g, u, 0, 0, t, h, c, c, 0);
         xWe.cfM(g, u, w - t, 0, t, h, c, c, 0);
      }
   }

   // ------------------------------------------------------------------ choosing and dropping

   /** "Choose…": Bitwig's own file dialog, PNG and JPEG, opening in the project's folder. */
   private void choose() {
      try {
         if (choosing || project == null) {
            return;
         }
         WzZ dialog = ACD();                                           // a dialog for this widget's window
         dialog.cfM("Choose artwork for " + project.getName());
         dialog.cfM(RKg.MRY);                                          // files only
         dialog.cfM((SbG) NIj.TtY());                                  // PNG
         dialog.cfM((SbG) cyP.TtY());                                  // JPEG
         if (project.getParentFile() != null) {
            dialog.Hnt(project.getParentFile());                       // where it opens
         }
         dialog.cfM((com.bitwig.windowing_system.z2y) closed -> {     // on the UI thread, once it closes
            choosing = false;
            try {
               if (!closed.fJR()) {                                    // not cancelled
                  File file = closed.hUR();                            // the file chosen
                  if (file != null && Artwork.isImage(file)) {
                     chosen.accept(file);
                  }
               }
            } catch (Throwable t) {
               ProjectPreview.once("the artwork dialog's answer", t);
            }
         });
         choosing = true;
         dialog.TtY();                                                 // show it (returns at once)
      } catch (Throwable t) {
         choosing = false;
         ProjectPreview.once("choosing artwork", t);
      }
   }

   /** The one image file a drag carries (by its name only: this is asked at every move), or null. */
   private static File imageIn(eob data) {
      List<?> files = data == null ? null : data.Hnt(File.class);     // files dragged from the Finder
      if (files == null || files.size() != 1 || !(files.get(0) instanceof File file)) {
         return null;
      }
      return Artwork.isImage(file) ? file : null;
   }

   /** Bitwig asks the widget under a drag what it does with it: an image, taken here; anything else, not. */
   @Override
   public dIW MRY(double x, double y, eob data) {
      try {
         return project != null && imageIn(data) != null ? session : null;
      } catch (Throwable t) {
         ProjectPreview.once("a drag over the artwork", t);
         return null;
      }
   }

   private final class Drop implements dIW {
      @Override
      public dve Nnn() {
         return ArtworkSpot.this;
      }

      @Override
      public void cfM(dJx enter) {
         light(true);
      }

      @Override
      public Wkj cfM(dJz move) {
         return Wkj.Hnt;                                               // copy
      }

      @Override
      public void cfM(dJy leave) {
         light(false);
      }

      @Override
      public Wkj cfM(dJB drop) {
         light(false);
         try {
            File file = imageIn(drop.MRY());
            if (file != null && project != null) {
               chosen.accept(file);
               return Wkj.Hnt;
            }
         } catch (Throwable t) {
            ProjectPreview.once("dropping artwork", t);
         }
         return Wkj.cfM;                                               // not allowed
      }
   }

   private void light(boolean on) {
      try {
         over = on;
         jbi();                                                        // drawn again
      } catch (Throwable t) {
         ProjectPreview.once("lighting the artwork", t);
      }
   }

   /** Bitwig sends the mouse's entering and leaving (dJJ, dJL) only to a widget that asks for them. */
   @Override
   public boolean iD_() {
      return buttons != null;
   }

   @Override
   public void cfM(dJJ entered) {                                       // protected in Bitwig; public in the compile jar
      super.cfM(entered);
      hover(true);
   }

   @Override
   public void cfM(dJL left) {
      super.cfM(left);
      hover(false);
   }

   private void hover(boolean on) {
      try {
         hovered = on;
         if (buttons != null) {
            buttons.t_(on);
         }
         jbi();                                                        // drawn again (the patch behind the buttons)
      } catch (Throwable t) {
         ProjectPreview.once("the artwork's hover", t);
      }
   }

   /** Off the screen: the image goes back to Bitwig's drawing memory (made again if the square returns). */
   @Override
   public void iB_() {                                                   // protected in Bitwig; public in the compile jar
      try {
         over = false;
         hovered = false;
         if (buttons != null) {
            ProjectPreview.ui(() -> {                                  // after the square has left the screen
               if (!hovered) {
                  buttons.t_(false);
               }
            });
         }
         if (drawn != null) {
            qc1 gone = drawn;
            drawn = null;
            gone.iy_();
         }
      } catch (Throwable t) {
         ProjectPreview.once("letting the artwork go", t);
      }
      super.iB_();
   }
}
