package io.github.josepi909.projectbrowser;

import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.eeY;                                                  // a theme colour
import bitwig.obf.iok;                                                  // a colour
import com.bitwig.base.geom.IBe;                                        // a box's direction
import com.bitwig.base.geom.tfK;                                        // a size: width, height
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface
import com.bitwig.graphics.qc1;                                         // an image in Bitwig's drawing memory
import com.bitwig.graphics.xWe;                                         // its rounded-rectangle helper

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/**
 * The projects' artwork, small: read and shrunk to PX a side on the mod's artwork thread when a row first
 * shows it, kept for the last MAX shown. Drawn as Project Preview draws its artwork (ArtworkSpot, copied:
 * mods share no classes): handed to Bitwig's drawing on the UI thread the first time it is drawn, and given
 * back when the square leaves the screen.
 */
final class Thumbs {
   private Thumbs() {
   }

   static final int PX = 64;                             // px a side: sharp on a 2x screen at 30 points
   private static final int MAX = 600;                   // images kept (64 x 64 x 4 bytes: 16 KB each)

   /**
    * An image file as it was at one moment: its path with its date and size (Library.stamp; 0 not known). The
    * same path written again is another image (dev.16: Project Preview saves a new artwork under the old
    * name, and the list kept showing the first one it had read).
    */
   private record Key(File file, long stamp) {
   }

   private static final Map<Key, BufferedImage> CACHE = new LinkedHashMap<>(64, 0.75f, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<Key, BufferedImage> eldest) {
         return size() > MAX;
      }
   };
   /** The images being read, each with what to run once it is there (every square that waits for it). */
   private static final Map<Key, List<Runnable>> PENDING = new HashMap<>();
   private static final Set<Key> FAILED = Collections.synchronizedSet(new HashSet<>());
   private static final long MAX_PIXELS = 150_000_000L;  // an image bigger than this isn't read at all

   static BufferedImage get(File image, long stamp) {
      synchronized (CACHE) {
         return CACHE.get(new Key(image, stamp));
      }
   }

   /**
    * The image read on the artwork thread (once), then `then` on the UI thread: for every square that asked
    * meanwhile too (dev.7 told only the first; a list made again while its artwork was being read kept grey
    * squares). The same `then` (a square's own) is kept once.
    */
   static void request(File image, long stamp, Runnable then) {
      if (image == null) {
         return;
      }
      Key key = new Key(image, stamp);
      if (FAILED.contains(key) || get(image, stamp) != null) {
         return;
      }
      synchronized (PENDING) {
         List<Runnable> waiting = PENDING.get(key);
         if (waiting != null) {
            if (!waiting.contains(then) && waiting.size() < 16) {
               waiting.add(then);
            }
            return;
         }
         waiting = new ArrayList<>(2);
         waiting.add(then);
         PENDING.put(key, waiting);
      }
      ProjectBrowser.images(() -> {
         List<Runnable> waiting;
         try {
            BufferedImage small = load(image);
            if (small == null) {
               FAILED.add(key);
            } else {
               synchronized (CACHE) {
                  CACHE.put(key, small);
               }
            }
         } finally {
            synchronized (PENDING) {
               waiting = PENDING.remove(key);
            }
         }
         if (waiting != null) {
            for (Runnable then1 : waiting) {
               ProjectBrowser.ui(then1);
            }
         }
      });
   }

   /** An image put (back) among those kept, as the newest used. */
   private static void keep(File image, long stamp, BufferedImage small) {
      synchronized (CACHE) {
         CACHE.put(new Key(image, stamp), small);
      }
   }

   /** Forgets an image (changed on disk): read again when next shown. */
   static void forget(File image) {
      synchronized (CACHE) {
         CACHE.keySet().removeIf(k -> k.file().equals(image));
      }
      synchronized (FAILED) {
         FAILED.removeIf(k -> k.file().equals(image));
      }
   }

   /** The image cut to a centred square and shrunk to PX a side (halving first: a big photo stays smooth). */
   static BufferedImage load(File file) {
      try {
         BufferedImage source = read(file);
         if (source == null || source.getWidth() <= 0 || source.getHeight() <= 0) {
            ProjectBrowser.once("artwork that isn't an image Java reads: " + file.getName(), null);
            return null;
         }
         int side = Math.min(source.getWidth(), source.getHeight());
         BufferedImage now = source.getSubimage((source.getWidth() - side) / 2, (source.getHeight() - side) / 2, side, side);
         int size = side;
         boolean copied = false;                                       // a copy of its own (the square shares the
         while (size / 2 >= PX) {                                      // big image's memory)
            size /= 2;
            now = scaled(now, size);
            copied = true;
         }
         return copied && size == PX ? now : scaled(now, PX);
      } catch (Throwable t) {
         ProjectBrowser.once("reading artwork " + file.getName(), t);
         return null;
      }
   }

   /**
    * The image as Java reads it, a big one read small: only every n-th pixel each way, so that its shorter
    * side keeps at least 4 x PX (read whole, a 6000 px photo takes over 100 MB for a moment, in Bitwig's own
    * memory; one after another on the artwork thread, but Bitwig crashes if its memory runs out). Only its
    * centred square is read, which is all load() keeps (dev.26: a long thin image, 400 x 300,000 px say, has
    * a short side that asks for every pixel, and was read whole: about half a GB). Null if it is no image
    * Java reads, or a huge one.
    */
   static BufferedImage read(File file) throws java.io.IOException {   // not private: the tests ask it
      try (ImageInputStream in = ImageIO.createImageInputStream(file)) {
         if (in == null) {
            return null;
         }
         Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
         if (!readers.hasNext()) {
            return null;
         }
         ImageReader reader = readers.next();
         try {
            reader.setInput(in, true, true);
            int w = reader.getWidth(0), h = reader.getHeight(0);
            if (w <= 0 || h <= 0 || (long) w * h > MAX_PIXELS) {
               return null;
            }
            int side = Math.min(w, h);
            int step = Math.max(1, side / (PX * 4));
            ImageReadParam how = reader.getDefaultReadParam();
            if (w != h) {
               how.setSourceRegion(new java.awt.Rectangle((w - side) / 2, (h - side) / 2, side, side));
            }
            if (step > 1) {
               how.setSourceSubsampling(step, step, 0, 0);
            }
            return reader.read(0, how);
         } finally {
            reader.dispose();
         }
      }
   }

   private static BufferedImage scaled(BufferedImage image, int size) {
      BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = out.createGraphics();
      try {
         g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
         g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
         g.drawImage(image, 0, 0, size, size, null);
      } finally {
         g.dispose();
      }
      return out;
   }

   /** A project's artwork in a square of fixed size: a grey square until the image is read. */
   static final class Thumb extends dWb {
      private static final String FILL = "Grey 3";
      private final long size;
      private final File image;
      private final long stamp;                          // the file's date and size when the scan saw it
      private qc1 drawn;                                 // the image in Bitwig's drawing memory
      private BufferedImage from;                        // ... made from this
      private final Runnable again = () -> {             // drawn again, with the image (one per square: asked
         try {                                           // at every paint until the image is there)
            jbi();
         } catch (Throwable t) {
            ProjectBrowser.once("a thumbnail drawn again", t);
         }
      };

      Thumb(File image, long stamp, long size) {
         super();
         this.image = image;
         this.stamp = stamp;
         this.size = size;
         FzB(IBe.MRY);
         H_();
      }

      @Override
      public tfK mL_() {
         try {
            return new tfK(eLY(size), eLY(size));
         } catch (Throwable t) {
            return new tfK(size, size);
         }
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
            ProjectBrowser.once("a thumbnail's paint", t);
         }
         super.cfM(g);
      }

      private void paint(SYo g) {
         double u = g.cfM(1000L) / 1000.0;                             // one pixel at the drawing's scale
         double w = Sxo(), h = yiX();
         double radius = Math.round(3 * u);
         BufferedImage small = get(image, stamp);
         if (small == null && drawn != null && from != null) {
            // dev.36: the cache let this image go (more than MAX artworks shown since) but the square still
            // holds it, for the same file and stamp (both are the square's for good): used as it is and put
            // back, not read and shrunk from the disk again.
            small = from;
            keep(image, stamp, small);
         }
         if (small == null) {
            request(image, stamp, again);
         } else if (drawn == null || from != small) {
            free();
            drawn = g.cfM().cfM(small, false);                         // into Bitwig's drawing memory (UI thread)
            from = small;
         }
         if (drawn != null && drawn.UNj() > 0 && drawn.IwV() > 0) {
            double scale = Math.max(w / drawn.UNj(), h / drawn.IwV());   // fill the square
            g.qoU();                                                   // save
            try {
               g.nVd();                                                // a new path
               g.Hnt(0, 0, w, h, radius);                              // ... the rounded square
               g.lYc();                                                // clip to it
               g.FzB(Math.floor((w - drawn.UNj() * scale) / 2), Math.floor((h - drawn.IwV() * scale) / 2));
               g.Hnt(scale, scale);                                    // scale
               g.cfM(drawn, 0, 0, com.bitwig.graphics.CHR.IwV);        // bilinear
            } finally {
               g.ucQ();                                                // restore
            }
            return;
         }
         eeY c = jl_().BAa().cfM(FILL);
         iok fill = c == null ? null : c.cfM(this);
         if (fill != null) {
            xWe.cfM(g, u, 0, 0, w, h, fill, fill, (int) radius);
         }
      }

      private void free() {
         if (drawn != null) {
            qc1 gone = drawn;
            drawn = null;
            from = null;
            gone.iy_();
         }
      }

      /** Off the screen: the image goes back to Bitwig's drawing memory (made again if the square returns). */
      @Override
      public void iB_() {                                              // protected in Bitwig; public in the compile jar
         try {
            free();
         } catch (Throwable t) {
            ProjectBrowser.once("letting a thumbnail go", t);
         }
         super.iB_();
      }
   }
}
