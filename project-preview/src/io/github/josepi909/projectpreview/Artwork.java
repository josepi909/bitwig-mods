package io.github.josepi909.projectpreview;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/**
 * A project's artwork: an image beside its .bwproject. "<project name>.artwork.png" (or .jpg, .jpeg) is that
 * project's own; failing that, an "artwork", "cover" or "folder" image in the folder is shared by every
 * project there (the versions of a song saved side by side). Names are matched without regard to case.
 *
 * Read off the UI thread, cut to a centred square and shrunk to SIZE px a side (a large photo would
 * otherwise take tens of MB of Bitwig's drawing memory), and kept for the last few projects shown.
 */
final class Artwork {
   private Artwork() {
   }

   static final int SIZE = 320;                                         // px a side: sharp on a 2x screen
   private static final String[] EXTENSIONS = {"png", "jpg", "jpeg"};
   private static final String[] SHARED = {"artwork", "cover", "folder"};

   private static final Map<String, BufferedImage> CACHE = new LinkedHashMap<>(16, 0.75f, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
         return size() > 16;
      }
   };

   /**
    * Images that couldn't be read, by the same key as CACHE's (the path, size and time), and when
    * (System.nanoTime()): not read, and not logged, again until the file changes or FAILED_NS have passed
    * (0.2.0-dev.42; until then at every selection of the project). Guarded by CACHE.
    */
   private static final Map<String, Long> FAILED = new HashMap<>();
   private static final long FAILED_NS = 300_000_000_000L;             // five minutes: a passing fault isn't kept

   private static String stem(File project) {
      String name = project.getName();
      return name.toLowerCase(Locale.ROOT).endsWith(".bwproject")
            ? name.substring(0, name.length() - ".bwproject".length()) : name;
   }

   /** The project's own artwork file name, for an image of this extension. */
   static File ownFile(File project, String extension) {
      return new File(project.getParentFile(), stem(project) + ".artwork." + extension);
   }

   /** The project's artwork file, or null. */
   static File find(File project) {
      File folder = project == null ? null : project.getParentFile();
      String[] names = folder == null ? null : folder.list();          // names only: a folder of samples isn't looked at file by file
      if (names == null) {
         return null;
      }
      Map<String, String> byName = new HashMap<>();
      for (String n : names) {
         byName.put(n.toLowerCase(Locale.ROOT), n);
      }
      String own = stem(project).toLowerCase(Locale.ROOT) + ".artwork.";
      for (String extension : EXTENSIONS) {
         File f = fileNamed(folder, byName.get(own + extension));
         if (f != null) {
            return f;
         }
      }
      for (String base : SHARED) {
         for (String extension : EXTENSIONS) {
            File f = fileNamed(folder, byName.get(base + "." + extension));
            if (f != null) {
               return f;
            }
         }
      }
      return null;
   }

   /** The file of that name in the folder, if there is one (and it is a file, not a folder); else null. */
   private static File fileNamed(File folder, String name) {
      if (name == null) {
         return null;
      }
      File f = new File(folder, name);
      return f.isFile() ? f : null;
   }

   /** Whether the image is the project's own artwork (not a folder's shared one). */
   static boolean isOwn(File image, File project) {
      return image.getName().toLowerCase(Locale.ROOT).startsWith(stem(project).toLowerCase(Locale.ROOT) + ".artwork.");
   }

   /** The project's own artwork files deleted (every format). */
   static void remove(File project) {
      for (String extension : EXTENSIONS) {
         try {
            File own = ownFile(project, extension);
            if (java.nio.file.Files.deleteIfExists(own.toPath())) {
               ProjectPreview.log("artwork removed: " + own, null);
            }
         } catch (Throwable t) {
            ProjectPreview.log("couldn't remove the artwork of " + project.getName(), t);
         }
      }
   }

   static boolean isImage(File file) {
      String name = file.getName().toLowerCase(Locale.ROOT);
      for (String extension : EXTENSIONS) {
         if (name.endsWith("." + extension)) {
            return true;
         }
      }
      return false;
   }

   /**
    * An image chosen or dropped for the project becomes its own artwork: copied beside it as
    * "<project name>.artwork.<extension>" (in one step), replacing the project's own artwork in another
    * format. Only an image that can be read is used. True when done (off the UI thread).
    */
   static boolean use(File image, File project) {
      try {
         if (load(image) == null) {
            ProjectPreview.log("not used as artwork (not an image that can be read): " + image, null);
            return false;
         }
         String name = image.getName().toLowerCase(Locale.ROOT);
         String extension = name.substring(name.lastIndexOf('.') + 1);
         File target = ownFile(project, extension);
         if (!image.getCanonicalFile().equals(target.getCanonicalFile())) {
            File temporary = new File(target.getParentFile(), "." + target.getName() + ".saving");
            java.nio.file.Files.copy(image.toPath(), temporary.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            try {
               java.nio.file.Files.move(temporary.toPath(), target.toPath(),
                     java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.io.IOException atomicFailed) {
               java.nio.file.Files.move(temporary.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
         }
         for (String other : EXTENSIONS) {
            if (!other.equals(extension)) {
               java.nio.file.Files.deleteIfExists(ownFile(project, other).toPath());
            }
         }
         ProjectPreview.log("artwork for " + project.getName() + ": " + target.getName() + " (from " + image + ")", null);
         return true;
      } catch (Throwable t) {
         ProjectPreview.log("couldn't use " + image + " as artwork", t);
         return false;
      }
   }

   /** The image, square and small, or null (off the UI thread). */
   static BufferedImage load(File file) {
      String key = file.getAbsolutePath() + "|" + file.length() + "|" + file.lastModified();
      synchronized (CACHE) {
         BufferedImage known = CACHE.get(key);
         if (known != null) {
            return known;
         }
         Long failed = FAILED.get(key);
         if (failed != null && System.nanoTime() - failed < FAILED_NS) {
            return null;                                               // couldn't be read, and hasn't changed
         }
      }
      BufferedImage image = null;
      try (ImageInputStream in = ImageIO.createImageInputStream(file)) {
         Iterator<ImageReader> readers = in == null ? null : ImageIO.getImageReaders(in);
         if (readers != null && readers.hasNext()) {
            ImageReader reader = readers.next();
            try {
               reader.setInput(in, true, true);
               int w = reader.getWidth(0), h = reader.getHeight(0);
               int side = Math.min(w, h);
               ImageReadParam param = reader.getDefaultReadParam();
               param.setSourceRegion(new Rectangle((w - side) / 2, (h - side) / 2, side, side));
               int step = Math.max(1, side / (SIZE * 2));              // read only every step-th pixel of a big one
               param.setSourceSubsampling(step, step, 0, 0);
               image = shrink(reader.read(0, param));
            } finally {
               reader.dispose();
            }
         }
      } catch (Throwable t) {
         ProjectPreview.log("couldn't read the artwork " + file, t);
      }
      synchronized (CACHE) {
         if (image != null) {
            CACHE.put(key, image);
         } else {
            if (FAILED.size() > 200) {
               FAILED.clear();                                         // a bound
            }
            FAILED.put(key, System.nanoTime());
         }
      }
      return image;
   }

   /** A square image at most SIZE a side, each pixel the average of the ones it covers. */
   private static BufferedImage shrink(BufferedImage source) {
      int side = Math.min(source.getWidth(), source.getHeight());
      if (side <= 0) {
         return null;
      }
      int[] in = source.getRGB(0, 0, side, side, null, 0, side);
      int out = Math.min(SIZE, side);
      int[] pixels = new int[out * out];
      for (int y = 0; y < out; y++) {
         int y0 = y * side / out, y1 = Math.max(y0 + 1, (y + 1) * side / out);
         for (int x = 0; x < out; x++) {
            int x0 = x * side / out, x1 = Math.max(x0 + 1, (x + 1) * side / out);
            long a = 0, r = 0, g = 0, b = 0;
            int n = 0;
            for (int sy = y0; sy < y1; sy++) {
               int row = sy * side;
               for (int sx = x0; sx < x1; sx++) {
                  int p = in[row + sx];
                  int alpha = p >>> 24;
                  a += alpha;
                  r += ((p >> 16) & 0xFF) * alpha;                     // weighted by alpha: no dark fringes
                  g += ((p >> 8) & 0xFF) * alpha;
                  b += (p & 0xFF) * alpha;
                  n++;
               }
            }
            int pixel = 0;
            if (a > 0) {
               pixel = (int) (a / n) << 24 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a);
            }
            pixels[y * out + x] = pixel;
         }
      }
      BufferedImage image = new BufferedImage(out, out, BufferedImage.TYPE_INT_ARGB);
      image.setRGB(0, 0, out, out, pixels, 0, out);
      return image;
   }
}
