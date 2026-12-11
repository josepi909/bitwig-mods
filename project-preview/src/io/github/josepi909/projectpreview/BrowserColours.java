package io.github.josepi909.projectpreview;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.TreeMap;

/**
 * Project Browser's colours, for the Project Panel's section (0.3.0-dev.1: ProjectSection shows the open project's
 * colour and sets it). They are Project Browser's: its library folder holds colours.tsv (a project's folder, a tab,
 * the colour's name: Red, Orange, Yellow, Green, Blue, Purple or Grey) and marks.tsv (each of the seven's own
 * colour, "Red\t#RRGGBB", among other lines of its own). The library is found as Project Portfolio finds it:
 * beside this mod's own data folder, BML keeps every mod's under one "mods" folder by the mod's id
 * (…/mods/project-preview/data, so …/mods/project-browser/library). Never made here.
 *
 * colours.tsv is written as Project Browser writes it (Library.setColour): read whole, the one line changed, written
 * whole through a passing file moved over it. The passing file has a name of its own (Project Browser's is
 * "colours.tsv.writing": two writers at once shared it, and one failed). A file that is there but can't be read is
 * never written over (every other colour would be lost). Project Browser reads the file again at its next scan.
 */
final class BrowserColours {
   static final String[] NAMES = {"Red", "Orange", "Yellow", "Green", "Blue", "Purple", "Grey"};
   /** The seven's colours until marks.tsv gives them others: Project Browser's own defaults. */
   private static final int[] DEFAULT_ARGB = {0xFFFF453A, 0xFFFF9F0A, 0xFFFFD60A, 0xFF32D74B, 0xFF0A84FF, 0xFFBF5AF2,
         0xFF98989D};
   private static final String COLOUR_FILE = "colours.tsv";
   private static final String MARK_FILE = "marks.tsv";
   private static final String PASSING = ".preview-writing";
   private static final String HEADER = "# Project Browser's colours: a project's folder, a tab, its colour.\n";

   static volatile Path testLibrary;              // tests: the library folder to use

   private BrowserColours() {
   }

   /** Project Browser's library folder, or null when it isn't there (Project Browser not installed, never opened). */
   static Path library() {
      if (testLibrary != null) {
         return testLibrary;
      }
      try {
         Path own = ProjectPreview.MOD == null ? null : ProjectPreview.MOD.resource("data");
         Path mods = own == null ? null : own.toAbsolutePath().getParent();
         mods = mods == null ? null : mods.getParent();
         Path dir = mods == null ? null : mods.resolve("project-browser").resolve("library");
         return dir != null && Files.isDirectory(dir) ? dir : null;
      } catch (Throwable t) {
         ProjectPreview.once("finding Project Browser's library", t);
         return null;
      }
   }

   /** A colour's number (1 to 7) from its name; 0 for none or a name that isn't one. */
   static int number(String name) {
      String n = name == null ? "" : name.strip();
      for (int i = 0; i < NAMES.length; i++) {
         if (NAMES[i].equalsIgnoreCase(n)) {
            return i + 1;
         }
      }
      return 0;
   }

   /**
    * A project folder's colour: 1 to 7, 0 for none; -1 when Project Browser's library isn't there (no colours to
    * show or set). Its line is the folder's path as Project Browser scanned it; a path that differs only in case
    * (a disk that ignores case) is the same folder.
    */
   static int colourOf(File folder) {
      Path dir = library();
      if (dir == null || folder == null) {
         return -1;
      }
      try {
         Map<String, Integer> all = read(dir.resolve(COLOUR_FILE));
         String key = keyFor(all, folder);
         return key == null ? 0 : all.get(key);
      } catch (Throwable t) {
         ProjectPreview.once("reading Project Browser's " + COLOUR_FILE, t);
         return 0;
      }
   }

   /** The seven's colours as 0xAARRGGBB, from marks.tsv; one not in it (or a damaged line) has its default. */
   static int[] marks() {
      int[] out = DEFAULT_ARGB.clone();
      Path dir = library();
      Path file = dir == null ? null : dir.resolve(MARK_FILE);
      try {
         if (file != null && Files.isRegularFile(file)) {
            for (String line : lines(file)) {
               int tab = line.indexOf('\t');
               if (tab <= 0 || line.startsWith("#")) {
                  continue;
               }
               int mark = number(line.substring(0, tab));
               int argb = parseColour(line.substring(tab + 1));
               if (mark > 0 && argb != 0) {
                  out[mark - 1] = argb;
               }
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("reading Project Browser's " + MARK_FILE, t);
      }
      return out;
   }

   /** colours.tsv's and marks.tsv's sizes and dates as one number: changed when either file is written. */
   static long stamp() {
      Path dir = library();
      if (dir == null) {
         return 0;
      }
      return stamp(dir.resolve(COLOUR_FILE)) * 31 + stamp(dir.resolve(MARK_FILE));
   }

   private static long stamp(Path file) {
      File f = file.toFile();
      return f.lastModified() * 31 + f.length();
   }

   /**
    * A project folder given a colour (1 to 7; 0 takes its line out), colours.tsv written whole. Off the UI thread.
    * False when nothing was written (no library, a folder name a line can't hold, a file that can't be read now).
    */
   static synchronized boolean set(File folder, int colour) {
      Path dir = library();
      if (dir == null || folder == null || folder.getPath().indexOf('\t') >= 0 || folder.getPath().indexOf('\n') >= 0
            || colour < 0 || colour > NAMES.length) {
         return false;
      }
      Path file = dir.resolve(COLOUR_FILE);
      Map<String, Integer> all;
      try {
         all = read(file);
      } catch (Throwable t) {
         ProjectPreview.log(COLOUR_FILE + " can't be read now: the colour isn't saved", t);
         return false;
      }
      String key = keyFor(all, folder);
      if (key == null) {
         key = folder.getPath();
      }
      if (colour > 0) {
         all.put(key, colour);
      } else {
         all.remove(key);
      }
      StringBuilder s = new StringBuilder(HEADER);
      for (Map.Entry<String, Integer> e : all.entrySet()) {
         s.append(e.getKey()).append('\t').append(NAMES[e.getValue() - 1]).append('\n');
      }
      try {
         write(file, s.toString());
         return true;
      } catch (Throwable t) {
         ProjectPreview.log("couldn't write Project Browser's " + COLOUR_FILE, t);
         return false;
      }
   }

   /** The line's path for a folder: the same path, else one that differs only in case; null for none. */
   private static String keyFor(Map<String, Integer> all, File folder) {
      String path = folder.getPath();
      if (all.containsKey(path)) {
         return path;
      }
      for (String key : all.keySet()) {
         if (key.equalsIgnoreCase(path)) {
            return key;
         }
      }
      return null;
   }

   /** colours.tsv's lines, sorted as Project Browser writes them; empty when there is no file. It throws when the file is there and can't be read. */
   private static Map<String, Integer> read(Path file) throws IOException {
      Map<String, Integer> out = new TreeMap<>();
      if (!Files.exists(file)) {
         return out;
      }
      for (String line : lines(file)) {
         int tab = line.lastIndexOf('\t');
         if (tab <= 0 || line.startsWith("#")) {
            continue;
         }
         int c = number(line.substring(tab + 1));
         if (c > 0) {
            out.put(line.substring(0, tab), c);
         }
      }
      return out;
   }

   private static java.util.List<String> lines(Path file) throws IOException {
      String text = Notes.decode(Files.readAllBytes(file));
      java.util.List<String> out = new java.util.ArrayList<>();
      for (String line : text.split("\n")) {
         out.add(line.endsWith("\r") ? line.substring(0, line.length() - 1) : line);
      }
      return out;
   }

   private static int parseColour(String text) {
      String t = text == null ? "" : text.strip();
      if (t.startsWith("#")) {
         t = t.substring(1);
      }
      if (t.length() != 6) {
         return 0;
      }
      try {
         return 0xFF000000 | Integer.parseInt(t, 16);
      } catch (NumberFormatException notOne) {
         return 0;
      }
   }

   private static void write(Path target, String text) throws IOException {
      Path passing = target.resolveSibling(target.getFileName() + PASSING);
      try (BufferedWriter w = Files.newBufferedWriter(passing, StandardCharsets.UTF_8)) {
         w.write(text);
      }
      try {
         Files.move(passing, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException atomicRefused) {
         Files.move(passing, target, StandardCopyOption.REPLACE_EXISTING);
      }
   }
}
