package io.github.josepi909.projectpreview;

import java.io.File;
import java.util.Locale;

/**
 * A project's rating, one to five stars: "<project name>.rating.txt" beside its .bwproject, holding the number;
 * no file for none. Read and written through Notes' text files (written after a short pause, and as Bitwig
 * quits), so it moves, zips and syncs with the project, and the .bwproject is never changed.
 */
final class Rating {
   private Rating() {
   }

   /** The rating file of a project: its name without ".bwproject", then ".rating.txt", in its folder. */
   static File fileFor(File project) {
      String name = project.getName();
      if (name.toLowerCase(Locale.ROOT).endsWith(".bwproject")) {
         name = name.substring(0, name.length() - ".bwproject".length());
      }
      return new File(project.getParentFile(), name + ".rating.txt");
   }

   /** The project's stars, 1 to 5; 0 for none (or a file that doesn't hold a rating). */
   static int read(File project) {
      try {
         int stars = Integer.parseInt(Notes.readFile(fileFor(project)).trim());
         return stars >= 1 && stars <= 5 ? stars : 0;
      } catch (Throwable t) {
         return 0;
      }
   }

   /** The project's stars as they now are: 0 removes the file. */
   static void write(File project, int stars) {
      Notes.laterFile(fileFor(project), stars >= 1 && stars <= 5 ? stars + "\n" : "");
   }
}
