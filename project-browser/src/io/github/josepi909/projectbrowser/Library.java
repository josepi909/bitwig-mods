package io.github.josepi909.projectbrowser;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * The library: every project version (.bwproject) found in the folders scanned, with what Project Preview
 * keeps beside it (its stars, its artwork) and when it was last opened, kept in the mod's data folder so
 * the page shows them at once next time. A project is the folder holding its versions.
 *
 * Files, in the data folder's "library" (Patchbay's preserve resource):
 *   projects.json  the library, written whole by each scan (only Project Browser writes it; other mods may
 *                  read it): every project, its versions, their dates, stars, artwork and last opening
 *   folders.txt    the folders scanned, one a line (made with Bitwig's projects folder the first time); one
 *                  turned off is kept as "#off<tab>path" (older builds read it as a comment)
 *   opened.tsv     one line each time Bitwig opens a project: its path and when (added to, never rewritten)
 *   colours.tsv    the colours given to projects in the browser: the project's folder, a tab, the colour's name
 *   marks.tsv      the seven colours' own colours where they were changed (name, a tab, #rrggbb), and the
 *                  palette last chosen in the colour picker
 *
 * What you set stays in the small files beside each project (Project Preview's "<version>.rating.txt" and
 * "<version>.artwork.png"), so it moves, zips and syncs with the project; the library is an index of them.
 */
final class Library {
   private Library() {
   }

   private static final String PROJECTS = "projects.json";
   private static final String OLD_VERSIONS = "versions.tsv";              // dev.1's library: read if no projects.json yet
   private static final String FOLDERS = "folders.txt";
   private static final String OPENED = "opened.tsv";
   private static final String COLOUR_FILE = "colours.tsv";
   private static final String MARK_FILE = "marks.tsv";                   // dev.10: the seven marks' own colours
   private static final String PALETTE_LINE = "palette";                  // ... and the palette last chosen, in it
   static final String DEFAULT_PALETTE = "Classic";                       // Bitwig's own first palette
   static final String STARS_LINE = "stars";                              // dev.15: "stars<tab>hidden" and
   static final String ARTWORK_LINE = "artwork";                          // dev.21: "artwork<tab>hidden" too
   static final String COLOURS_LINE = "colours";                          // "colours<tab>hidden" in it: the list
   static final String DATE_LINE = "date";                                // dev.29: "date<tab>hidden": no dates
   static final String FILTERS_LINE = "filters";                          // dev.32: "filters", "sorts" or "folders",
   static final String SORTS_LINE = "sorts";                              // a tab, "hidden": that part of the left
   static final String FOLDERS_LINE = "folders";                          // column folded up under its heading
   static final String COUNT_LINE = "version-count";                      // dev.33: "version-count<tab>hidden": the
                                                                          // list without its "12 vers" column
   static final String START_LINE = "start";                              // 0.3.0-dev.1: "start<tab>browser": Bitwig
   private static final String BROWSER = "browser";                       // starts with the browser's view
   private static final String AGE_LINE = "age";                          // ... "age<tab>days": "12 days ago" in
   private static final String DAYS = "days";                             // the dates' place
   private static final String HIDDEN = "hidden";                         // without its stars, its colour marks
   private static final String OFF = "#off\t";                            // a folder turned off, in folders.txt
   /** The colours a project may have (as Finder's tags; the browser's own, so on Windows too): number = index + 1. */
   static final String[] COLOURS = {"Red", "Orange", "Yellow", "Green", "Blue", "Purple", "Grey"};
   /**
    * What each of the seven looks like until it is given another colour (as Finder's tags), as 0xAARRGGBB. Since
    * dev.10 a project's colour is one of seven marks, still written by the names above, and a mark's own colour
    * can be changed (marks.tsv): every project with that mark changes with it.
    */
   private static final int[] DEFAULT_ARGB = {0xFFFF453A, 0xFFFF9F0A, 0xFFFFD60A, 0xFF32D74B, 0xFF0A84FF, 0xFFBF5AF2,
         0xFF98989D};
   private static final int FORMAT = 1;
   private static final int MAX_DEPTH = 12;                  // folders inside folders, at most
   private static final int MAX_VERSIONS = 100_000;          // a folder with more is not walked further
   static final String[] IMAGE_EXTENSIONS = {"png", "jpg", "jpeg"};   // Project Preview's, in its order
   private static final String[] SHARED_ART = {"artwork", "cover", "folder"};   // a folder's image for every version
   private static final java.util.Set<String> AUDIO = java.util.Set.of("wav", "wave", "rf64", "aif", "aiff", "flac",
         "mp3", "ogg", "opus", "m4a", "aac");                // a master recording's file (Project Preview's list)
   private static final java.util.Set<String> WAV = java.util.Set.of("wav", "wave", "rf64");   // the recorder's own
   private static final String SOURCES = "master-recordings-folders.txt";   // Project Preview's Sources.FILE
   private static final int MOST_TAKES = 200;                // its Recordings.MOST: counted from another folder
   private static final long OTHERS_NS = 2_000_000_000L;     // a scan lists other folders of takes this long at most
   private static final int MAX_SEEN = 400_000;              // dev.36: files and folders looked at in one listed
   private static final long MAX_WALK_NS = 90_000_000_000L;  // folder, and how long: its walk stops past either
   private static final int KEEP_MISSING = 3;                // scans a listed folder that isn't there keeps its projects

   /** One .bwproject: a version of the project its folder is. */
   static final class Version {
      final File file;
      final long size;
      final long modified;
      volatile int stars;                                    // 0 none, 1 to 5 (read again when its file changes)
      final File artwork;                                    // its own artwork, or null
      final int tasks;                                       // its open tasks (Project Preview's checklist)
      final int takes;                                       // its master recordings
      volatile long opened;                                  // when Bitwig last opened it (ms), 0 not known
      volatile long artworkStamp;                            // its artwork file's date and size (stamp()); 0 not known

      Version(File file, long size, long modified, int stars, File artwork, int tasks, int takes, long opened) {
         this.file = file;
         this.size = size;
         this.modified = modified;
         this.stars = stars;
         this.artwork = artwork;
         this.tasks = tasks;
         this.takes = takes;
         this.opened = opened;
      }

      /** Its name as shown: the file's, without ".bwproject". */
      String name() {
         return stem(file.getName());
      }

      /** When it was last opened or saved (a save means it was open then). */
      long used() {
         return Math.max(opened, modified);
      }
   }

   /** A folder of versions, newest first. */
   static final class Project {
      final File folder;
      final String name;
      final List<Version> versions;
      final File folderArtwork;                              // an artwork/cover/folder image in it, or null
      volatile int colour;                                   // its colour in the browser: COLOURS[colour - 1]; 0 none
      volatile long folderArtworkStamp;                      // the folder image's date and size; 0 not known
      volatile File real;                                    // dev.36: its folder under its one real name (links
                                                             // followed), worked out by the scan; null not known

      Project(File folder, List<Version> versions, File folderArtwork) {
         this.folder = folder;
         this.name = folder == null ? "" : folder.getName();
         this.versions = versions;
         this.folderArtwork = folderArtwork;
      }

      Version newest() {
         return versions.get(0);
      }

      /** The newest version's own artwork there is, else the folder's, else null. */
      File artwork() {
         for (Version v : versions) {
            if (v.artwork != null) {
               return v.artwork;
            }
         }
         return folderArtwork;
      }

      /**
       * That artwork file's date and size (dev.16): another image saved under the same name is another
       * thumbnail ("artwork not updating on file list after change": the list kept the first one read).
       */
      long artworkStamp() {
         for (Version v : versions) {
            if (v.artwork != null) {
               return v.artworkStamp;
            }
         }
         return folderArtworkStamp;
      }

      /** Its best-rated version's stars (0 none). */
      int stars() {
         int best = 0;
         for (Version v : versions) {
            best = Math.max(best, v.stars);
         }
         return best;
      }

      int tasks() {
         int n = 0;
         for (Version v : versions) {
            n += v.tasks;
         }
         return n;
      }

      /**
       * Its master recordings. dev.36: every version of a folder has the folder's takes (Project Preview's
       * rule: the versions saved in one folder share them), so this is the most any version has, not their
       * sum (which counted each take once a version).
       */
      int takes() {
         int n = 0;
         for (Version v : versions) {
            n = Math.max(n, v.takes);
         }
         return n;
      }

      long opened() {
         long last = 0;
         for (Version v : versions) {
            last = Math.max(last, v.opened);
         }
         return last;
      }

      long used() {
         long last = 0;
         for (Version v : versions) {
            last = Math.max(last, v.used());
         }
         return last;
      }
   }

   static String stem(String fileName) {
      return fileName.toLowerCase(Locale.ROOT).endsWith(".bwproject")
            ? fileName.substring(0, fileName.length() - ".bwproject".length()) : fileName;
   }

   private static String key(File folder, String stem) {
      return (folder == null ? "" : folder.getPath()) + "\u0000" + stem.toLowerCase(Locale.ROOT);
   }

   // ------------------------------------------------------------------ the data folder

   /** The tests' library folder: used instead of BML's when set (outside Bitwig the mod's handle isn't null). */
   static volatile Path testDir;

   /** The library's folder in BML's data folder (made if missing), or null. */
   static Path dir() {
      try {
         Path dir = testDir != null ? testDir
               : ProjectBrowser.MOD == null ? null : ProjectBrowser.MOD.resource("library");
         if (dir == null) {
            return null;
         }
         Files.createDirectories(dir);
         return dir;
      } catch (Throwable t) {
         ProjectBrowser.once("finding the library's folder", t);
         return null;
      }
   }

   /** A folder the browser looks in for projects, scanned or turned off. */
   record Folder(File path, boolean on) {
   }

   /**
    * The folders: Bitwig's My Projects folder first (0.2.1-dev.2, see myProjectsFolder), then the ones
    * folders.txt lists, on and off, in its order (blank lines and other lines starting with # left out).
    * folders.txt keeps My Projects only while it is turned off.
    */
   static synchronized List<Folder> folderList() {
      try {
         List<Folder> read = readFolders();
         foldersUnknown = false;
         return read;
      } catch (Throwable t) {
         ProjectBrowser.once("couldn't read " + FOLDERS + " (the folders last read are used, nothing is written)", t);
         foldersUnknown = foldersRead == null;
         return foldersRead == null ? new ArrayList<>() : new ArrayList<>(foldersRead);
      }
   }

   /** folders.txt as it was last read (null: not read yet): the list while the file can't be read. */
   private static List<Folder> foldersRead;

   /**
    * dev.36: the last folderList() could not read folders.txt and had no list from before either: the
    * folders are not known, which is not "no folders". A scan then is left out (it would find nothing and
    * the list would empty).
    */
   private static volatile boolean foldersUnknown;

   static boolean foldersUnknown() {
      return foldersUnknown;
   }

   /**
    * dev.36: whether a library file is there: 1 a file that is there, 0 certainly not there
    * (Files.notExists), -1 can't be told (a disk that doesn't answer, a folder that may not be looked into)
    * or there but no plain file. Up to dev.35 "not a file" counted as "no file yet": a folders.txt that
    * couldn't be looked at was written again with Bitwig's own folder alone, at a read, every half minute.
    */
   private static int there(Path file) {
      if (Files.isRegularFile(file)) {
         return 1;
      }
      return Files.notExists(file) ? 0 : -1;
   }

   /**
    * folderList's reading. It throws when folders.txt is there and can't be read (locked by another program,
    * say): up to dev.25 that counted as a list with no folders, and the next folder added, ticked or removed
    * wrote that back, so every other folder was lost.
    */
   private static List<Folder> readFolders() throws IOException {
      List<Folder> out = new ArrayList<>();
      Path dir = dir();
      Path list = dir == null ? null : dir.resolve(FOLDERS);
      int there = list == null ? 0 : there(list);
      if (there < 0) {                                                 // dev.36: not known: nothing read, nothing
         throw new IOException("can't tell whether " + FOLDERS + " is there");   // written (see there())
      }
      File mine = myProjectsFolder();                                  // 0.2.1-dev.2: Bitwig's My Projects, first;
      if (mine != null) {                                              // folders.txt says only whether it is off
         out.add(new Folder(mine, true));
      }
      boolean marked = false;                                          // 0.2.1-dev.3: written by this build or later
      boolean firstSeen = false;
      File dropped = null;
      if (there > 0) {
         for (String line : lines(list)) {
            String s = line.replace("\uFEFF", "").strip();
            if (s.equals(FROM_BITWIG)) {
               marked = true;
               continue;
            }
            boolean off = s.startsWith(OFF.strip()) && s.length() > OFF.strip().length()
                  && Character.isWhitespace(s.charAt(OFF.strip().length()));
            String path = off ? s.substring(OFF.strip().length()).strip() : s;
            if (path.isEmpty() || (!off && path.startsWith("#"))) {
               continue;
            }
            File f = new File(path);
            boolean first = !firstSeen;
            firstSeen = true;
            if (first && !marked && mine != null && !f.equals(mine) && oldDefault(f)) {
               dropped = f;                                            // 0.2.1-dev.3: see FROM_BITWIG
               continue;
            }
            if (mine != null && f.equals(mine)) {
               out.set(0, new Folder(mine, !off));                     // listed by hand too: its tick as kept
            } else if (out.stream().noneMatch(o -> o.path().equals(f))) {
               out.add(new Folder(f, !off));
            }
         }
      }                                                                // no folders.txt yet: Bitwig's My Projects
      foldersRead = List.copyOf(out);                                  // alone (up to dev.1 a fixed Documents/
      if (there > 0 && !marked && mine != null) {                      // Bitwig Studio/Projects, written there)
         saveFolders(out);                                             // 0.2.1-dev.3: looked at once, now marked
         ProjectBrowser.log(dropped == null ? FOLDERS + " from an older build: kept as it was"
               : FOLDERS + " from an older build: its first folder, " + dropped + ", was put there by the build"
               + " (Bitwig's default projects folder), not by hand, and isn't Bitwig's My Projects now ("
               + mine + "): left out", null);
      }
      return out;
   }

   /**
    * 0.2.1-dev.3 (reported: "i have changed my projoect location in BW settings,. restarted but its still showing
    * the other projects"): up to 0.2.1-dev.1 the Browser wrote Bitwig's default projects folder (Documents/
    * Bitwig Studio/Projects) as folders.txt's first folder at its first run, and dev.2 then kept it as a
    * folder added by hand, scanned beside the My Projects folder set in Bitwig. So a folders.txt without this
    * line (an older build's) is looked at once: its first folder, when it is that default folder and not
    * Bitwig's My Projects now, is left out (a build put it there; "+ Add folder…" adds it back), and the file
    * is written again with this line, so it is never done twice. Not while Bitwig's My Projects isn't known.
    */
   static final String FROM_BITWIG = "# My Projects comes from Bitwig's settings (Locations); 0.2.1-dev.3";

   /** 0.2.1-dev.3: Bitwig's default projects folder (TL.Esj()); the tests set their own (null: none). */
   static volatile java.util.function.Supplier<File> bitwigDefault = () -> MyProjects.defaultFolder();

   /** Whether a folder is the one older builds wrote first: Documents/Bitwig Studio/Projects, as they made it or as Bitwig does. */
   private static boolean oldDefault(File f) {
      try {
         File usual = new File(System.getProperty("user.home"),
               "Documents" + File.separator + "Bitwig Studio" + File.separator + "Projects");
         File bitwigs = bitwigDefault.get();
         return f.equals(usual) || (bitwigs != null && f.equals(bitwigs));
      } catch (Throwable t) {
         ProjectBrowser.once("Bitwig's default projects folder", t);
         return false;
      }
   }

   /**
    * 0.2.1-dev.2: where Bitwig's My Projects folder comes from: Bitwig's own setting (MyProjects.folder()).
    * The tests set their own (null: none).
    */
   static volatile java.util.function.Supplier<File> myProjects = () -> MyProjects.folder();

   /**
    * Bitwig's My Projects folder (Settings > Locations), if it is there: the first of the folders, always
    * listed, scanned unless turned off; it follows the setting when that changes. Null: none (not there, or
    * Bitwig's preferences not read yet).
    */
   static File myProjectsFolder() {
      try {
         File f = myProjects.get();
         return f != null && f.isDirectory() ? f : null;
      } catch (Throwable t) {
         ProjectBrowser.once("Bitwig's My Projects folder", t);
         return null;
      }
   }

   /** The list to change and write back; null when folders.txt can't be read now (nothing is written then). */
   private static List<Folder> foldersToChange() {
      try {
         return new ArrayList<>(readFolders());
      } catch (Throwable t) {
         ProjectBrowser.log(FOLDERS + " can't be read now: left as it is", t);
         return null;
      }
   }

   /**
    * A text file's lines, read as UTF-8. A byte that is no UTF-8 (a file saved by hand in another encoding)
    * becomes a "?" mark in its line; up to dev.25 it failed the whole read.
    */
   private static List<String> lines(Path file) throws IOException {
      return new String(Files.readAllBytes(file), StandardCharsets.UTF_8).lines().toList();
   }

   /** The folders to scan: those turned on. */
   static List<File> folders() {
      List<File> out = new ArrayList<>();
      for (Folder f : folderList()) {
         if (f.on()) {
            out.add(f.path());
         }
      }
      return out;
   }

   /** folders.txt written whole, the folders in this order. */
   static synchronized void saveFolders(List<Folder> folders) {
      Path dir = dir();
      if (dir == null) {
         return;
      }
      StringBuilder s = new StringBuilder("# Project Browser scans these folders, one a line; \"#off\" and a tab before a"
            + " folder: not scanned.\n" + FROM_BITWIG + "\n");
      File mine = myProjectsFolder();
      for (Folder f : folders) {
         if (f.on() && f.path().equals(mine)) {
            continue;                                                  // 0.2.1-dev.2: Bitwig's, listed anyway
         }
         s.append(f.on() ? "" : OFF).append(f.path().getPath()).append('\n');
      }
      try {
         write(dir.resolve(FOLDERS), s.toString());
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't write " + FOLDERS, t);
      }
   }

   /** A folder added (scanned), unless it is listed already; whether it was added. */
   static synchronized boolean addFolder(File folder) {
      List<Folder> now = foldersToChange();
      if (now == null) {
         return false;
      }
      for (Folder f : now) {
         if (f.path().equals(folder)) {
            return false;
         }
      }
      now.add(new Folder(folder, true));
      saveFolders(now);
      return true;
   }

   /** A folder turned on (scanned) or off (kept in the list, not scanned). */
   static synchronized void turn(File folder, boolean on) {
      List<Folder> now = foldersToChange();
      if (now == null) {
         return;
      }
      for (int i = 0; i < now.size(); i++) {
         if (now.get(i).path().equals(folder)) {
            now.set(i, new Folder(folder, on));
         }
      }
      saveFolders(now);
   }

   /** A folder taken out of the list (its projects stay on the disk). */
   static synchronized void removeFolder(File folder) {
      List<Folder> now = foldersToChange();
      if (now == null) {
         return;
      }
      if (folder != null && folder.equals(myProjectsFolder())) {       // 0.2.1-dev.2: Bitwig's My Projects is
         turn(folder, false);                                          // always listed: taken out = turned off
         return;
      }
      now.removeIf(f -> f.path().equals(folder));
      saveFolders(now);
   }

   /** Bitwig's usual projects folder, if it is there (0.2.1-dev.2: only when Bitwig can't be asked for its own). */
   static File usualFolder() {
      File f = new File(System.getProperty("user.home"),
            "Documents" + File.separator + "Bitwig Studio" + File.separator + "Projects");
      return f.isDirectory() ? f : null;
   }

   // ------------------------------------------------------------------ last opened

   /** Bitwig opened a project: one line added to opened.tsv (off the UI thread). */
   static synchronized void recordOpen(String path, long when) {
      Path dir = dir();
      if (dir == null || path == null || path.indexOf('\t') >= 0 || path.indexOf('\n') >= 0) {
         return;
      }
      try {
         Files.writeString(dir.resolve(OPENED), path + "\t" + when + "\n", StandardCharsets.UTF_8,
               StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE);
      } catch (Throwable t) {
         ProjectBrowser.once("noting a project's opening", t);
      }
   }

   /** When each project was last opened, from opened.tsv: its path to the time (ms). */
   static synchronized Map<String, Long> opened() {
      Map<String, Long> out = new HashMap<>();
      Path dir = dir();
      Path file = dir == null ? null : dir.resolve(OPENED);
      if (file == null || !Files.isRegularFile(file)) {
         return out;
      }
      try {
         List<String> all = lines(file);                               // dev.36: a byte that is no UTF-8 spoils its
         for (String line : all) {                                     // own line only (it failed the whole read)
            int tab = line.lastIndexOf('\t');
            if (tab <= 0) {
               continue;
            }
            try {
               long when = Long.parseLong(line.substring(tab + 1).trim());
               out.merge(line.substring(0, tab), when, Math::max);
            } catch (NumberFormatException skipped) {
               // a damaged line: left out
            }
         }
         if (all.size() > OPENED_MOST && all.size() - out.size() >= OPENED_MOST / 5) {
            compactOpened(file, out, all.size());
         }
      } catch (Throwable t) {
         ProjectBrowser.once("couldn't read " + OPENED, t);
      }
      return out;
   }

   private static final int OPENED_MOST = 5000;              // dev.36: opened.tsv longer than this is made short

   /**
    * dev.36: opened.tsv grew by a line at every opening, for good. Past OPENED_MOST lines it is written again
    * with each project's latest opening alone (all the list uses), oldest first, in one step (a passing file
    * moved over it). Only after a whole, good read, and only when that takes a fifth of the lines away at
    * least. Held with recordOpen (both under the library's lock), so no opening is lost between.
    */
   private static void compactOpened(Path file, Map<String, Long> latest, int lines) {
      try {
         List<Map.Entry<String, Long>> kept = new ArrayList<>(latest.entrySet());
         kept.sort(Map.Entry.comparingByValue());
         StringBuilder s = new StringBuilder(kept.size() * 96);
         for (Map.Entry<String, Long> e : kept) {
            if (e.getKey().indexOf('\n') < 0 && e.getKey().indexOf('\r') < 0) {
               s.append(e.getKey()).append('\t').append(e.getValue()).append('\n');
            }
         }
         write(file, s.toString());
         ProjectBrowser.log(OPENED + " made short: " + lines + " lines, now one for each of " + kept.size()
               + " projects", null);
      } catch (Throwable t) {
         ProjectBrowser.once("making " + OPENED + " short (left as it is)", t);
      }
   }

   // ------------------------------------------------------------------ colours

   /** A colour's number (1 to 7) from its name, 0 for none or a name that isn't one. */
   static int colourNumber(String name) {
      for (int i = 0; i < COLOURS.length; i++) {
         if (COLOURS[i].equalsIgnoreCase(name == null ? "" : name.strip())) {
            return i + 1;
         }
      }
      return 0;
   }

   /** The colours given, from colours.tsv: a project's folder path to its colour number. */
   static synchronized Map<String, Integer> colours() {
      try {
         return readColours();
      } catch (Throwable t) {
         ProjectBrowser.once("couldn't read " + COLOUR_FILE + " (the colours last read are used)", t);
         return coloursRead == null ? new HashMap<>() : new HashMap<>(coloursRead);
      }
   }

   /** colours.tsv as it was last read or written (null: not yet): the colours while the file can't be read. */
   private static Map<String, Integer> coloursRead;

   /** colours' reading. It throws when colours.tsv is there and can't be read (as readFolders, for the same reason). */
   private static Map<String, Integer> readColours() throws IOException {
      Map<String, Integer> out = new HashMap<>();
      Path dir = dir();
      Path file = dir == null ? null : dir.resolve(COLOUR_FILE);
      int there = file == null ? 0 : there(file);
      if (there < 0) {                                                 // dev.36: not known is not "no colours":
         throw new IOException("can't tell whether " + COLOUR_FILE + " is there");   // setColour then writes nothing
      }
      if (there > 0) {
         for (String line : lines(file)) {
            int tab = line.lastIndexOf('\t');
            if (tab <= 0 || line.startsWith("#")) {
               continue;
            }
            int c = colourNumber(line.substring(tab + 1));
            if (c > 0) {
               out.put(line.substring(0, tab), c);
            }
         }
      }
      coloursRead = Map.copyOf(out);
      return out;
   }

   /** A project's colour set (0: none), colours.tsv written whole (off the UI thread). */
   static synchronized void setColour(File folder, int colour) {
      Path dir = dir();
      if (dir == null || folder == null || folder.getPath().indexOf('\t') >= 0 || folder.getPath().indexOf('\n') >= 0) {
         return;
      }
      Map<String, Integer> all;
      try {
         all = new java.util.TreeMap<>(readColours());
      } catch (Throwable t) {                                          // dev.26: written back as read "empty", every
         ProjectBrowser.log(COLOUR_FILE + " can't be read now: the colour isn't saved", t);   // other colour was lost
         return;
      }
      if (colour > 0 && colour <= COLOURS.length) {
         all.put(folder.getPath(), colour);
      } else {
         all.remove(folder.getPath());
      }
      StringBuilder s = new StringBuilder("# Project Browser's colours: a project's folder, a tab, its colour.\n");
      for (Map.Entry<String, Integer> e : all.entrySet()) {
         s.append(e.getKey()).append('\t').append(COLOURS[e.getValue() - 1]).append('\n');
      }
      try {
         write(dir.resolve(COLOUR_FILE), s.toString());
         coloursRead = Map.copyOf(all);
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't write " + COLOUR_FILE, t);
      }
   }

   // ------------------------------------------------------------------ the marks' own colours

   /** A mark's colour (mark 1 to 7) until it is given another; 0 for no such mark. */
   static int defaultColour(int mark) {
      return mark > 0 && mark <= DEFAULT_ARGB.length ? DEFAULT_ARGB[mark - 1] : 0;
   }

   /** The seven marks' colours as 0xAARRGGBB, from marks.tsv; a mark not in it (or a damaged line) has its default. */
   static synchronized int[] markColours() {
      int[] out = DEFAULT_ARGB.clone();
      try {
         for (Map.Entry<String, String> e : marksOrLast().entrySet()) {
            int mark = colourNumber(e.getKey());
            int argb = parseColour(e.getValue());
            if (mark > 0 && argb != 0) {
               out[mark - 1] = argb;
            }
         }
      } catch (Throwable t) {
         ProjectBrowser.once("couldn't read " + MARK_FILE, t);
      }
      return out;
   }

   /** The palette last chosen in Bitwig's colour picker (its name, as Bitwig's own), "Classic" if none yet. */
   static synchronized String palette() {
      try {
         String name = marksOrLast().get(PALETTE_LINE);
         if (name != null && !name.isBlank()) {
            return name.strip();
         }
      } catch (Throwable t) {
         ProjectBrowser.once("couldn't read " + MARK_FILE, t);
      }
      return DEFAULT_PALETTE;
   }

   /** A mark given a colour (0xAARRGGBB; its default takes its line out), marks.tsv written whole (off the UI thread). */
   static synchronized void setMarkColour(int mark, int argb) {
      if (mark <= 0 || mark > COLOURS.length) {
         return;
      }
      try {
         Map<String, String> all = marks();
         if (argb == 0 || (argb | 0xFF000000) == DEFAULT_ARGB[mark - 1]) {
            all.remove(COLOURS[mark - 1]);
         } else {
            all.put(COLOURS[mark - 1], formatColour(argb));
         }
         writeMarks(all);
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't write " + MARK_FILE, t);
      }
   }

   /** The palette chosen in the colour picker, kept for the next time it opens. */
   static synchronized void setPalette(String name) {
      if (name == null || name.isBlank() || name.indexOf('\t') >= 0 || name.indexOf('\n') >= 0
            || name.indexOf('\r') >= 0) {
         return;
      }
      try {
         Map<String, String> all = marks();
         if (name.strip().equals(DEFAULT_PALETTE)) {
            all.remove(PALETTE_LINE);
         } else {
            all.put(PALETTE_LINE, name.strip());
         }
         writeMarks(all);
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't write " + MARK_FILE, t);
      }
   }

   /** Whether the list's stars (STARS_LINE) or colour marks (COLOURS_LINE) are hidden; shown if nothing says so. */
   static synchronized boolean hidden(String what) {
      try {
         return HIDDEN.equalsIgnoreCase(marksOrLast().get(what));
      } catch (Throwable t) {
         ProjectBrowser.once("couldn't read " + MARK_FILE, t);
         return false;
      }
   }

   /** The list's stars or colour marks hidden or shown again (shown: its line taken out), kept over a restart. */
   static synchronized void setHidden(String what, boolean hidden) {
      if (!STARS_LINE.equals(what) && !COLOURS_LINE.equals(what) && !ARTWORK_LINE.equals(what)
            && !DATE_LINE.equals(what) && !FILTERS_LINE.equals(what) && !SORTS_LINE.equals(what)
            && !FOLDERS_LINE.equals(what) && !COUNT_LINE.equals(what)) {
         return;
      }
      try {
         Map<String, String> all = marks();
         if (hidden) {
            all.put(what, HIDDEN);
         } else {
            all.remove(what);
         }
         writeMarks(all);
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't write " + MARK_FILE, t);
      }
   }

   /** Whether the list shows how many days ago in its dates' place (dev.29); dates if nothing says so. */
   static synchronized boolean daysAgo() {
      try {
         return DAYS.equalsIgnoreCase(marksOrLast().get(AGE_LINE));
      } catch (Throwable t) {
         ProjectBrowser.once("couldn't read " + MARK_FILE, t);
         return false;
      }
   }

   /** Days ago in the dates' place, or the dates again (its line taken out), kept over a restart. */
   static synchronized void setDaysAgo(boolean on) {
      try {
         Map<String, String> all = marks();
         if (on) {
            all.put(AGE_LINE, DAYS);
         } else {
            all.remove(AGE_LINE);
         }
         writeMarks(all);
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't write " + MARK_FILE, t);
      }
   }

   /**
    * 0.3.0-dev.1 (asked: "is there a switch we can set so that when bitwig opens it starts in our browser", then
    * "tick box - with 'start bitwig with this view'"): whether Bitwig's Dashboard starts on the browser's entry
    * (ProjectBrowserHooks.startView); off if nothing says so.
    */
   static synchronized boolean startHere() {
      try {
         return BROWSER.equalsIgnoreCase(marksOrLast().get(START_LINE));
      } catch (Throwable t) {
         ProjectBrowser.once("couldn't read " + MARK_FILE, t);
         return false;
      }
   }

   /** Bitwig starts with the browser's view, or as Bitwig picks (its line taken out), kept over a restart. */
   static synchronized void setStartHere(boolean on) {
      try {
         Map<String, String> all = marks();
         if (on) {
            all.put(START_LINE, BROWSER);
         } else {
            all.remove(START_LINE);
         }
         writeMarks(all);
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't write " + MARK_FILE, t);
      }
   }

   /** A file's date and size as one number: it changes when the file is written again. */
   static long stamp(long modifiedMs, long size) {
      return modifiedMs * 31 + size;
   }

   /**
    * The artwork files Project Preview may show for a version (its own "<name>.artwork.png|jpg|jpeg", then its
    * folder's artwork/cover/folder image), as one number that changes when any of them is written, added or
    * removed: looked at while the version is the chosen one, so a new artwork shows at once (off the UI thread).
    */
   static long artworkLook(File version) {
      long h = 17;
      File folder = version.getParentFile();
      String stem = stem(version.getName());
      for (String ext : IMAGE_EXTENSIONS) {
         File own = new File(folder, stem + ".artwork." + ext);
         h = 31 * h + (own.isFile() ? stamp(own.lastModified(), own.length()) : 0);
         for (String base : SHARED_ART) {
            File shared = new File(folder, base + "." + ext);
            h = 31 * h + (shared.isFile() ? stamp(shared.lastModified(), shared.length()) : 0);
         }
      }
      return h;
   }

   /** "#rrggbb" (or "rrggbb") as 0xFFRRGGBB; 0 for anything else. */
   static int parseColour(String text) {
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

   /** 0xAARRGGBB as "#rrggbb". */
   static String formatColour(int argb) {
      return String.format(java.util.Locale.ROOT, "#%06x", argb & 0xFFFFFF);
   }

   /** marks.tsv as it was last read or written (null: not yet): what its readers get while it can't be read. */
   private static Map<String, String> marksRead;

   /** marks(), or what it last gave when the file can't be read now (dev.36); it throws only with neither. */
   private static Map<String, String> marksOrLast() throws java.io.IOException {
      try {
         return marks();
      } catch (Throwable t) {
         if (marksRead == null) {
            throw t;
         }
         ProjectBrowser.once(MARK_FILE + " can't be read now: what was last read is used", t);
         return new java.util.LinkedHashMap<>(marksRead);
      }
   }

   /**
    * marks.tsv as it is: a mark's name (or "palette"), a tab, its value; in the file's order. dev.36: it
    * throws when the file can't be told to be there or not, or is there and can't be read (up to dev.35 both
    * read as "no marks", and the next change wrote the file again with that change alone); and a byte that is
    * no UTF-8 spoils its own line only.
    */
   private static Map<String, String> marks() throws java.io.IOException {
      Map<String, String> out = new java.util.LinkedHashMap<>();
      Path dir = dir();
      Path file = dir == null ? null : dir.resolve(MARK_FILE);
      int there = file == null ? 0 : there(file);
      if (there < 0) {
         throw new IOException("can't tell whether " + MARK_FILE + " is there");
      }
      if (there == 0) {
         if (file != null) {
            marksRead = Map.of();
         }
         return out;
      }
      for (String line : lines(file)) {
         int tab = line.indexOf('\t');
         if (tab <= 0 || line.startsWith("#")) {
            continue;
         }
         String key = line.substring(0, tab).strip();
         int mark = colourNumber(key);
         if (mark > 0) {
            out.put(COLOURS[mark - 1], line.substring(tab + 1).strip());
         } else if (key.equalsIgnoreCase(PALETTE_LINE)) {
            out.put(PALETTE_LINE, line.substring(tab + 1).strip());
         } else if (key.equalsIgnoreCase(STARS_LINE) || key.equalsIgnoreCase(COLOURS_LINE)
               || key.equalsIgnoreCase(ARTWORK_LINE) || key.equalsIgnoreCase(DATE_LINE)
               || key.equalsIgnoreCase(AGE_LINE) || key.equalsIgnoreCase(FILTERS_LINE)
               || key.equalsIgnoreCase(SORTS_LINE) || key.equalsIgnoreCase(FOLDERS_LINE)
               || key.equalsIgnoreCase(COUNT_LINE) || key.equalsIgnoreCase(START_LINE)) {
            out.put(key.toLowerCase(java.util.Locale.ROOT), line.substring(tab + 1).strip());
         }
      }
      marksRead = new java.util.LinkedHashMap<>(out);
      return out;
   }

   private static void writeMarks(Map<String, String> all) throws java.io.IOException {
      Path dir = dir();
      if (dir == null) {
         return;
      }
      StringBuilder s = new StringBuilder("# Project Browser's marks: a mark's name, a tab, its colour (#rrggbb);"
            + " the palette last chosen; \"stars\", \"colours\", \"artwork\" or \"date\", a tab, \"hidden\";"
            + " \"age\", a tab, \"days\"; \"filters\", \"sorts\" or \"folders\", a tab, \"hidden\" (folded);"
            + " \"version-count\", a tab, \"hidden\"; \"start\", a tab, \"browser\" (Bitwig starts with this view).\n");
      for (String name : COLOURS) {                                       // the marks in their order, then the palette
         if (all.containsKey(name)) {
            s.append(name).append('\t').append(all.get(name)).append('\n');
         }
      }
      for (String line : new String[] {PALETTE_LINE, STARS_LINE, COLOURS_LINE, ARTWORK_LINE, DATE_LINE, AGE_LINE,
            FILTERS_LINE, SORTS_LINE, FOLDERS_LINE, COUNT_LINE, START_LINE}) {
         if (all.containsKey(line)) {
            s.append(line).append('\t').append(all.get(line)).append('\n');
         }
      }
      write(dir.resolve(MARK_FILE), s.toString());
      marksRead = new java.util.LinkedHashMap<>(all);
   }

   /** Each project's colour from colours.tsv. */
   static void applyColours(List<Project> projects) {
      Map<String, Integer> all = colours();
      for (Project p : projects) {
         p.colour = all.getOrDefault(p.folder.getPath(), 0);
      }
   }

   // ------------------------------------------------------------------ load and save

   /** The projects last scanned, from projects.json (or dev.1's versions.tsv); empty if there is none yet. */
   static List<Project> load() {
      Path dir = dir();
      if (dir == null) {
         return new ArrayList<>();
      }
      Map<String, Long> opened = opened();
      Path json = dir.resolve(PROJECTS);
      if (Files.isRegularFile(json)) {
         try {
            List<Project> read = fromJson(Files.readString(json, StandardCharsets.UTF_8), opened);
            applyColours(read);
            previous = read;                                           // dev.36: what the first scan keeps for a
                                                                       // listed folder that isn't there then
            saved = fingerprint(read) * 31 + folders().hashCode();   // a scan finding the same writes nothing
            return read;
         } catch (Throwable t) {
            ProjectBrowser.log("couldn't read " + PROJECTS + " (the next scan writes it again)", t);
            return new ArrayList<>();
         }
      }
      List<Version> versions = new ArrayList<>();
      Path tsv = dir.resolve(OLD_VERSIONS);
      if (Files.isRegularFile(tsv)) {
         try {
            for (String line : Files.readAllLines(tsv, StandardCharsets.UTF_8)) {
               String[] f = line.split("\t");
               if (f.length < 3 || line.startsWith("#")) {
                  continue;
               }
               try {
                  versions.add(new Version(new File(f[0]), Long.parseLong(f[1]), Long.parseLong(f[2]), 0, null, 0, 0,
                        opened.getOrDefault(f[0], 0L)));
               } catch (NumberFormatException skipped) {
                  // a damaged line: left out
               }
            }
         } catch (Throwable t) {
            ProjectBrowser.log("couldn't read " + OLD_VERSIONS, t);
         }
      }
      List<Project> old = group(versions, Map.of());
      applyColours(old);
      return old;
   }

   static List<Project> fromJson(String text, Map<String, Long> opened) {
      Object root = Json.parse(text);
      if (!(root instanceof Map<?, ?> top)) {
         throw new IllegalArgumentException("not a JSON object");
      }
      List<Project> out = new ArrayList<>();
      for (Object p : Json.list(top, "projects")) {
         if (!(p instanceof Map<?, ?> pm)) {
            continue;
         }
         String folder = Json.str(pm, "folder");
         if (folder == null) {
            continue;
         }
         String folderArt = Json.str(pm, "folderArtwork");
         List<Version> versions = new ArrayList<>();
         for (Object v : Json.list(pm, "versions")) {
            if (!(v instanceof Map<?, ?> vm) || Json.str(vm, "file") == null) {
               continue;
            }
            String file = Json.str(vm, "file");
            String art = Json.str(vm, "artwork");
            long when = Math.max(Json.num(vm, "opened"), opened.getOrDefault(file, 0L));
            Version made = new Version(new File(file), Json.num(vm, "size"), Json.num(vm, "saved"),
                  (int) Math.max(0, Math.min(5, Json.num(vm, "stars"))), art == null ? null : new File(art),
                  (int) Json.num(vm, "openTasks"), (int) Json.num(vm, "takes"), when);
            made.artworkStamp = Json.num(vm, "artworkStamp");          // 0 in a file written before dev.16
            versions.add(made);
         }
         if (!versions.isEmpty()) {
            versions.sort(NEWEST_FIRST);
            Project made = new Project(new File(folder), Collections.unmodifiableList(versions),
                  folderArt == null ? null : new File(folderArt));
            made.folderArtworkStamp = Json.num(pm, "folderArtworkStamp");
            out.add(made);
         }
      }
      return out;
   }

   /** What projects.json last held (written or read): a scan that finds the same writes nothing. */
   private static volatile long saved;

   /**
    * projects.json, written whole to a passing file then moved over the old one (never half a file); only when
    * the scan found something new (a 2.6 MB file rewritten at each scan kept backup and Spotlight busy).
    */
   private static void save(List<Project> projects, List<File> folders) {
      Path dir = dir();
      if (dir == null) {
         return;
      }
      long now = fingerprint(projects) * 31 + folders.hashCode();
      if (now == saved && Files.isRegularFile(dir.resolve(PROJECTS))) {
         return;
      }
      try {
         write(dir.resolve(PROJECTS), toJson(projects, folders));
         saved = now;
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't write " + PROJECTS, t);
      }
   }

   /**
    * A number that changes when anything shown changes: projects, versions, sizes, dates, stars, artwork,
    * tasks, recordings, last openings. The same scan twice gives the same number (the list isn't made again).
    */
   static long fingerprint(List<Project> projects) {
      long h = 1125899906842597L;
      for (Project p : projects) {
         h = 31 * h + p.folder.hashCode();
         h = 31 * h + java.util.Objects.hashCode(p.folderArtwork);
         h = 31 * h + p.folderArtworkStamp;
         h = 31 * h + p.colour;
         for (Version v : p.versions) {
            h = 31 * h + v.file.hashCode();
            h = 31 * h + v.size;
            h = 31 * h + v.modified;
            h = 31 * h + v.opened;
            h = 31 * h + v.stars;
            h = 31 * h + v.tasks;
            h = 31 * h + v.takes;
            h = 31 * h + java.util.Objects.hashCode(v.artwork);
            h = 31 * h + v.artworkStamp;
         }
      }
      return h;
   }

   /** The library as projects.json holds it. */
   static String toJson(List<Project> projects, List<File> folders) {
      StringBuilder s = new StringBuilder(256 * 1024);
      s.append("{\n  \"format\": ").append(FORMAT)
            .append(",\n  \"about\": ").append(Json.quote("Project Browser's library: every Bitwig project version "
                  + "in the folders scanned, with its stars, artwork, open tasks and master recordings (from Project "
                  + "Preview's files beside it) and when it was "
                  + "last opened. Written by Project Browser at each scan; other mods may read it. Times are ms since 1970."))
            .append(",\n  \"written\": ").append(System.currentTimeMillis())
            .append(",\n  \"folders\": [");
      for (int i = 0; i < folders.size(); i++) {
         s.append(i == 0 ? "" : ", ").append(Json.quote(folders.get(i).getPath()));
      }
      s.append("],\n  \"projects\": [");
      boolean firstProject = true;
      for (Project p : projects) {
         s.append(firstProject ? "\n" : ",\n");
         firstProject = false;
         s.append("    {\"folder\": ").append(Json.quote(p.folder.getPath()))
               .append(", \"name\": ").append(Json.quote(p.name))
               .append(", \"folderArtwork\": ").append(Json.quote(p.folderArtwork == null ? null : p.folderArtwork.getPath()))
               .append(", \"folderArtworkStamp\": ").append(p.folderArtworkStamp)
               .append(", \"colour\": ").append(Json.quote(p.colour > 0 && p.colour <= COLOURS.length ? COLOURS[p.colour - 1] : null))
               .append(", \"versions\": [");
         boolean firstVersion = true;
         for (Version v : p.versions) {
            s.append(firstVersion ? "\n" : ",\n");
            firstVersion = false;
            s.append("      {\"file\": ").append(Json.quote(v.file.getPath()))
                  .append(", \"name\": ").append(Json.quote(v.name()))
                  .append(", \"size\": ").append(v.size)
                  .append(", \"saved\": ").append(v.modified)
                  .append(", \"opened\": ").append(v.opened)
                  .append(", \"stars\": ").append(v.stars)
                  .append(", \"openTasks\": ").append(v.tasks)
                  .append(", \"takes\": ").append(v.takes)
                  .append(", \"artwork\": ").append(Json.quote(v.artwork == null ? null : v.artwork.getPath()))
                  .append(", \"artworkStamp\": ").append(v.artworkStamp)
                  .append('}');
         }
         s.append("]}");
      }
      s.append("\n  ]\n}\n");
      return s.toString();
   }

   /** One file at a time: two writers at once shared the passing file, and one of them failed. */
   private static synchronized void write(Path target, String text) throws IOException {
      Path passing = target.resolveSibling(target.getFileName() + ".writing");
      try (BufferedWriter w = Files.newBufferedWriter(passing, StandardCharsets.UTF_8)) {
         w.write(text);
      }
      try {
         Files.move(passing, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException atomicRefused) {
         Files.move(passing, target, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   // ------------------------------------------------------------------ the scan

   /** Bitwig's own folders inside a project's folder: full of samples and plug-in data, never of projects. */
   private static final java.util.Set<String> PROJECT_CONTENT = java.util.Set.of("samples", "plugin-states", "recordings",
         "bounce");

   /**
    * The rating and task files read by the last scan: each one's size and date then, and what it held. A scan
    * reads a file again only if either changed (a library with thousands of ratings was all opened again at
    * every half-minute scan).
    */
   private static volatile Map<File, long[]> readBefore = Map.of();
   private static final long YOUNG_US = 5_000_000L;          // a file changed this lately is read anyway (a disk
                                                             // that keeps dates to 2 s could hide a second change)

   /**
    * Whether a folder (its name in small letters) is one of Bitwig's auto-backups folders: "auto-backups", or
    * that name with something after it. Up to dev.11 only the exact name was left out; a library held 1141
    * "projects" (of 1421) in folders such as "auto-backups 22.48.07 22.48.07" (copies a sync tool had made,
    * the time added to the name each pass), and a search listed them all ("we are including lists of
    * projects from autobackup folders.. we should not include these").
    */
   static boolean backups(String lowerName) {
      return lowerName != null && lowerName.startsWith("auto-backups");
   }

   /**
    * Walks the folders for .bwproject files (not inside hidden folders, Bitwig's auto-backups or templates,
    * nor the samples, plugin-states, recordings and bounce folders of a folder that holds a project; links
    * not followed, so no loops), noting the rating and artwork files beside them, then writes projects.json.
    * Tells progress every 25 versions found.
    */
   static List<Project> scan(List<File> folders, IntConsumer progress) {
      return scan(folders, List.of(), progress);
   }

   /**
    * The scan, with the folders turned off: one of those inside a scanned folder is passed by, with all it
    * holds (up to dev.25 it was walked with the folder around it, so unticking it changed nothing), and a
    * scanned folder inside one turned off is walked on its own.
    */
   static List<Project> scan(List<File> folders, List<File> notScanned, IntConsumer progress) {
      List<File> found = new ArrayList<>();                            // the versions, their sizes and dates below
      List<long[]> sizes = new ArrayList<>();
      Map<String, File> ratings = new HashMap<>();                     // folder + stem -> its .rating.txt
      Map<String, File> taskFiles = new HashMap<>();                   // folder + stem -> its .tasks.txt
      Map<File, long[]> stamps = new HashMap<>();                      // a rating or task file -> its size and date
      Map<File, List<String>> ownTakes = new HashMap<>();              // a folder -> the audio files' names in its
                                                                       // master-recordings folder (dev.36)
      Map<File, File> sourceFiles = new HashMap<>();                   // a folder -> its master-recordings-folders.txt
      List<Project> last = previous;                                   // dev.36: the library before this scan
      List<File> kept = new ArrayList<>();                             // listed folders whose projects stay as they
                                                                       // were (not there now, or its walk stopped)
      Map<File, Long> keptStamps = new HashMap<>();                    // ... their folder images' stamps
      Map<String, File> ownArt = new HashMap<>();                      // folder + stem -> its .artwork.<ext>
      Map<String, Integer> ownRank = new HashMap<>();
      Map<File, File> folderArt = new HashMap<>();                     // folder -> its artwork/cover/folder image
      Map<File, Long> artStamps = new HashMap<>();                     // an artwork image -> its date and size
      Map<File, Integer> folderRank = new HashMap<>();
      List<File> listed = new ArrayList<>();
      for (File folder : folders) {
         if (folder != null) {
            listed.add(folder);
         }
      }
      java.util.Set<File> off = new java.util.HashSet<>();
      if (notScanned != null) {
         for (File folder : notScanned) {
            if (folder != null) {
               off.add(folder);
            }
         }
      }
      // dev.36: the folders turned off under their one real name too (worked out here, on the scanner thread):
      // one listed through a link, or inside a folder listed through one, was walked all the same.
      java.util.Set<File> offReal = new java.util.HashSet<>();
      for (File folder : off) {
         offReal.add(real(folder));
      }
      missing(listed, last, kept);
      java.util.Set<File> walked = new java.util.HashSet<>();           // by their real names: each folder once
      List<File> todo = listed;
      while (!todo.isEmpty()) {
         List<File> roots = toWalk(todo);
         for (File folder : roots) {
            File realFolder = real(folder);
            if (!walked.add(realFolder)) {
               continue;
            }
            Path realRoot = realFolder.toPath();
            int foundAt = found.size();
            long began = System.nanoTime();
            boolean[] cut = {false};                                   // the walk was stopped: too many files, too long
            Path root = folder.toPath();
            Path start = root;
            try {
               // dev.26: a listed folder that is a link. Links aren't followed, so the walk took it for a file
               // and found nothing: it is walked from where it points, its files named under the link.
               if (Files.isSymbolicLink(root)) {
                  start = root.toRealPath();
               }
            } catch (Throwable t) {
               ProjectBrowser.once("where a linked folder points: " + folder, t);
            }
            Path from = start;
            boolean linked = !from.equals(root);
            try {
               Files.walkFileTree(from, EnumSet.noneOf(FileVisitOption.class), MAX_DEPTH, new SimpleFileVisitor<>() {
                  int depth = -1;                                         // of the folder being read (the root: 0)
                  final Path[] at = new Path[MAX_DEPTH + 2];              // the folder at each depth
                  final byte[] holds = new byte[MAX_DEPTH + 2];           // holds a project: 0 not known, 1 yes, 2 no
                  final boolean[] takesHere = new boolean[MAX_DEPTH + 2]; // whether it is a master-recordings folder
                  int seen;                                               // files and folders looked at so far

                  /**
                   * dev.36: one more file or folder looked at; whether that is past what one listed folder
                   * may take (a folder of hundreds of thousands of files, a disk that crawls): the walk ends
                   * there, and scan() keeps that folder's projects as they were.
                   */
                  private boolean over() {
                     seen++;
                     if (seen > MAX_SEEN || ((seen & 255) == 0 && System.nanoTime() - began > MAX_WALK_NS)) {
                        cut[0] = true;
                     }
                     return cut[0];
                  }

                  @Override
                  public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes attrs) {
                     boolean recordings = false;
                     if (over()) {
                        return FileVisitResult.TERMINATE;
                     }
                     if (depth >= 0) {
                        Path name = d.getFileName();
                        String n = name == null ? "" : name.toString();
                        String lower = n.toLowerCase(Locale.ROOT);
                        if (n.startsWith(".") || backups(lower) || lower.endsWith(".bwtemplate")) {
                           return FileVisitResult.SKIP_SUBTREE;
                        }
                        if (PROJECT_CONTENT.contains(lower) && holdsProject()) {
                           return FileVisitResult.SKIP_SUBTREE;           // a project's samples: thousands of files
                        }                                                 // looked at for nothing at every scan
                        if (!off.isEmpty() && (off.contains(named(d).toFile())
                              || offReal.contains(realRoot.resolve(from.relativize(d)).toFile()))) {
                           return FileVisitResult.SKIP_SUBTREE;           // turned off in the folders' list (dev.36:
                        }                                                 // or under its real name: the listed
                                                                          // folder's, then the way down from it)
                        if (found.size() >= MAX_VERSIONS) {
                           return FileVisitResult.TERMINATE;
                        }
                        recordings = lower.equals("master-recordings");
                     }
                     depth++;
                     at[depth] = d;
                     holds[depth] = 0;
                     takesHere[depth] = recordings;
                     return FileVisitResult.CONTINUE;
                  }

                  @Override
                  public FileVisitResult postVisitDirectory(Path d, IOException failed) {
                     if (depth >= 0) {
                        at[depth] = null;
                        depth--;
                     }
                     return FileVisitResult.CONTINUE;                     // a folder half read: the rest goes on
                  }

                  /** A walked file or folder as the list names it: under the link, when the listed folder is one. */
                  private Path named(Path p) {
                     return linked ? root.resolve(from.relativize(p)) : p;
                  }

                  /** Whether the folder being read holds a project version (looked up once, by names alone). */
                  private boolean holdsProject() {
                     if (holds[depth] == 0) {
                        holds[depth] = 2;
                        try (java.nio.file.DirectoryStream<Path> in = Files.newDirectoryStream(at[depth])) {
                           for (Path p : in) {
                              Path name = p.getFileName();
                              String n = name == null ? "" : name.toString();
                              if (!n.startsWith(".") && n.toLowerCase(Locale.ROOT).endsWith(".bwproject")) {
                                 holds[depth] = 1;
                                 break;
                              }
                           }
                        } catch (Throwable unread) {
                           // not known: walked as any folder
                        }
                     }
                     return holds[depth] == 1;
                  }

                  @Override
                  public FileVisitResult visitFile(Path walkedFile, BasicFileAttributes attrs) {
                     Path name = walkedFile.getFileName();
                     if (over()) {
                        return FileVisitResult.TERMINATE;
                     }
                     if (name == null || depth < 0 || !attrs.isRegularFile()) {
                        return FileVisitResult.CONTINUE;
                     }
                     Path f = named(walkedFile);
                     String n = name.toString();
                     int dot = n.lastIndexOf('.');
                     if (dot <= 0 || n.charAt(0) == '.') {
                        return FileVisitResult.CONTINUE;                  // hidden (macOS's "._" twins too), or no
                     }                                                    // extension: none of ours
                     String ext = n.substring(dot + 1).toLowerCase(Locale.ROOT);
                     switch (ext) {
                        case "bwproject" -> {
                           found.add(f.toFile());
                           sizes.add(new long[] {attrs.size(), attrs.lastModifiedTime().toMillis()});
                           holds[depth] = 1;
                           if (found.size() % 25 == 0) {
                              progress.accept(found.size());
                           }
                        }
                        case "txt" -> {
                           String lower = n.toLowerCase(Locale.ROOT);
                           // dev.36: as big as Project Preview reads them (its Notes.MAX_BYTES, 1 MB; up to
                           // dev.35 a rating under 64 bytes and a list under 256 KB: "5" and a line of
                           // spaces was 5 stars there and none here)
                           boolean small = attrs.size() <= Carry.MAX_BYTES;
                           boolean rating = lower.endsWith(".rating.txt") && small;
                           if (rating || (lower.endsWith(".tasks.txt") && small)) {
                              File file = f.toFile();
                              String k = key(file.getParentFile(),
                                    n.substring(0, n.length() - (rating ? ".rating.txt" : ".tasks.txt").length()));
                              (rating ? ratings : taskFiles).put(k, file);
                              stamps.put(file, new long[] {attrs.size(),
                                    attrs.lastModifiedTime().to(java.util.concurrent.TimeUnit.MICROSECONDS)});
                           } else if (lower.equals(SOURCES) && small) {  // the project's other folders of takes
                              File file = f.toFile();
                              sourceFiles.put(file.getParentFile(), file);
                              stamps.put(file, new long[] {attrs.size(),
                                    attrs.lastModifiedTime().to(java.util.concurrent.TimeUnit.MICROSECONDS)});
                           }
                        }
                        case "png", "jpg", "jpeg" -> {
                           int e = ext.equals("png") ? 0 : ext.equals("jpg") ? 1 : 2;       // IMAGE_EXTENSIONS' order
                           String base = n.substring(0, dot).toLowerCase(Locale.ROOT);
                           File file = f.toFile();
                           File parent = file.getParentFile();
                           long stamp = stamp(attrs.lastModifiedTime().toMillis(), attrs.size());
                           if (base.endsWith(".artwork")) {
                              String k = key(parent, n.substring(0, dot - ".artwork".length()));
                              if (ownRank.getOrDefault(k, Integer.MAX_VALUE) > e) {
                                 ownArt.put(k, file);
                                 ownRank.put(k, e);
                                 artStamps.put(file, stamp);
                              }
                           }
                           for (int b = 0; b < SHARED_ART.length; b++) {
                              if (base.equals(SHARED_ART[b])) {
                                 int rank = b * IMAGE_EXTENSIONS.length + e;
                                 if (folderRank.getOrDefault(parent, Integer.MAX_VALUE) > rank) {
                                    folderArt.put(parent, file);
                                    folderRank.put(parent, rank);
                                    artStamps.put(file, stamp);
                                 }
                              }
                           }
                        }
                        default -> {
                           // dev.36: every audio file in a folder's master-recordings is a take of every
                           // version saved in that folder (Project Preview's rule; up to dev.35 only files
                           // named "<version> - ...", for that version alone)
                           if (takesHere[depth] && AUDIO.contains(ext)) {
                              File parent = f.toFile().getParentFile();
                              File project = parent == null ? null : parent.getParentFile();
                              if (project != null) {
                                 ownTakes.computeIfAbsent(project, k -> new ArrayList<>()).add(n);
                              }
                           }
                        }
                     }
                     return FileVisitResult.CONTINUE;
                  }

                  @Override
                  public FileVisitResult visitFileFailed(Path f, IOException e) {
                     return FileVisitResult.CONTINUE;                     // a folder it may not read: passed by
                  }
               });
            } catch (Throwable t) {
               ProjectBrowser.log("couldn't scan " + folder, t);
            }
            if (cut[0]) {                                              // dev.36: stopped part way
               boolean had = false;
               for (Project p : last) {
                  had |= View.under(p.folder, folder);
               }
               ProjectBrowser.once("stopped looking in " + folder + " (more than " + MAX_SEEN + " files and folders, or "
                     + MAX_WALK_NS / 1_000_000_000L + " seconds): " + (had ? "its projects stay as the last scan had them"
                           : "what was found until then is listed"), null);
               if (had) {                                              // half a folder's projects would drop the
                  while (found.size() > foundAt) {                     // rest from the list: all as they were
                     found.remove(found.size() - 1);
                     sizes.remove(sizes.size() - 1);
                  }
                  kept.add(folder);
               }
            }
         }
         // Scanned folders left out as "inside another", but under a folder turned off there: the walk passed
         // them by, so they are walked next, on their own.
         List<File> realRoots = new ArrayList<>();                     // dev.36: by real names too, as the walk
         for (File folder : roots) {                                   // passes folders turned off by them
            realRoots.add(real(folder));
         }
         List<File> next = new ArrayList<>();
         for (File folder : todo) {
            if (!roots.contains(folder) && folder.isDirectory()
                  && (cutOff(folder, roots, off) || cutOff(real(folder), realRoots, offReal))) {
               next.add(folder);
            }
         }
         if (next.size() >= todo.size()) {
            break;
         }
         todo = next;
      }
      Map<String, Long> opened = opened();
      Map<File, long[]> before = readBefore;
      Map<File, long[]> now = new HashMap<>();
      long nowUs = System.currentTimeMillis() * 1000;
      List<Version> versions = new ArrayList<>(found.size());
      Map<File, Integer> takes = new HashMap<>();                      // a folder -> its takes, as Project Preview
      Map<File, Integer> others = new HashMap<>();                     // lists them; another folder listed once
      long[] spent = {0};
      RecordAll.State all = RecordAll.read();                          // 0.2.1-dev.1: Project Preview's override
      Map<File, String[]> shared = new HashMap<>();                    // ... its shared folder's names, listed once
      for (int i = 0; i < found.size(); i++) {
         File file = found.get(i);
         File folder = file.getParentFile();
         String k = key(folder, stem(file.getName()));
         Integer recorded = takes.get(folder);
         if (recorded == null) {
            recorded = takesOf(folder, ownTakes.get(folder), sourceFiles.get(folder), stamps, nowUs, others, spent, all,
                  shared);
            takes.put(folder, recorded);
         }
         Version made = new Version(file, sizes.get(i)[0], sizes.get(i)[1], held(ratings.get(k), true, stamps, before, now, nowUs),
               ownArt.get(k), held(taskFiles.get(k), false, stamps, before, now, nowUs), recorded,
               opened.getOrDefault(file.getPath(), 0L));
         made.artworkStamp = made.artwork == null ? 0 : artStamps.getOrDefault(made.artwork, 0L);
         versions.add(made);
      }
      readBefore = now;
      if (!kept.isEmpty()) {                                           // dev.36: the projects of a folder that isn't
         java.util.Set<File> have = new java.util.HashSet<>(found);    // there now, or whose walk was stopped: as
         for (Project p : last) {                                      // the last scan had them (none twice, none
            boolean stays = false;                                     // in a folder turned off since)
            for (File root : kept) {
               stays |= View.under(p.folder, root);
            }
            for (File root : off) {
               stays &= !View.under(p.folder, root);
            }
            if (!stays) {
               continue;
            }
            boolean any = false;
            for (Version v : p.versions) {
               if (have.add(v.file)) {
                  versions.add(v);
                  any = true;
               }
            }
            if (any) {
               if (p.folderArtwork != null) {
                  folderArt.putIfAbsent(p.folder, p.folderArtwork);
               }
               keptStamps.put(p.folder, p.folderArtworkStamp);
            }
         }
      }
      List<Project> projects = group(versions, folderArt);
      List<File[]> reals = new ArrayList<>();                          // each listed folder and its real name
      for (File folder : listed) {
         reals.add(new File[] {folder, real(folder)});
      }
      for (Project p : projects) {
         Long stamp = p.folderArtwork == null ? null : artStamps.get(p.folderArtwork);
         p.folderArtworkStamp = p.folderArtwork == null ? 0 : stamp != null ? stamp : keptStamps.getOrDefault(p.folder, 0L);
         p.real = realOf(p.folder, reals);
      }
      applyColours(projects);
      save(projects, listed);
      previous = projects;
      return projects;
   }

   /** The library as the last scan had it (or as it was read at the start): what a folder that can't be walked keeps. */
   private static volatile List<Project> previous = List.of();

   /** How many scans in a row each listed folder was not there (and had projects in the list). */
   private static final Map<File, Integer> MISSED = new java.util.concurrent.ConcurrentHashMap<>();

   /**
    * dev.36: the listed folders that are not there now (a disk asleep or unplugged, a share that dropped) but
    * had projects in the last scan: for KEEP_MISSING scans in a row their projects stay in the list as they
    * were (up to dev.35 one scan without the disk emptied the list of them until the next), then they are
    * left out until the folder is back. Not a folder inside another listed folder that is there: that one's
    * walk says what is in it. Said in the log once a folder.
    */
   private static void missing(List<File> listed, List<Project> last, List<File> kept) {
      try {
         List<File> there = new ArrayList<>();
         for (File folder : listed) {
            if (folder.isDirectory()) {
               there.add(folder);
               MISSED.remove(folder);
            }
         }
         for (File folder : listed) {
            if (there.contains(folder) || kept.contains(folder) || insideAnother(folder, there)) {
               continue;
            }
            boolean had = false;
            for (Project p : last) {
               had |= View.under(p.folder, folder);
            }
            if (!had) {
               continue;
            }
            if (MISSED.merge(folder, 1, Integer::sum) <= KEEP_MISSING) {
               kept.add(folder);
               ProjectBrowser.once("folder to scan isn't there now: " + folder + " (its projects stay in the list as they"
                     + " were for " + KEEP_MISSING + " scans)", null);
            } else {
               ProjectBrowser.once("folder to scan still isn't there: " + folder + " (its projects are left out until it"
                     + " is back)", null);
            }
         }
      } catch (Throwable t) {
         ProjectBrowser.once("keeping the projects of a folder that isn't there", t);
      }
   }

   /**
    * dev.36: a project's folder under its one real name: its listed folder's real name (asked of the disk
    * once a scan, here on the scanner thread), then the way down from it as the walk named it (the walk
    * follows no links, so that part is real already). Null if no listed folder holds it.
    */
   private static File realOf(File folder, List<File[]> reals) {
      File[] best = null;
      for (File[] r : reals) {
         if (r[0] != null && r[1] != null && View.under(folder, r[0])
               && (best == null || r[0].getPath().length() > best[0].getPath().length())) {
            best = r;
         }
      }
      if (best == null) {
         return null;
      }
      String rest = folder.getPath().substring(Math.min(folder.getPath().length(), best[0].getPath().length()));
      return rest.isEmpty() ? best[1] : new File(best[1], rest);
   }

   // ------------------------------------------------------------------ master recordings, as Project Preview lists them

   /** Project Preview's Sources.Listed: a folder's other folders of takes, those not shown, its own shown, where it records. */
   private record Listed(List<String> folders, java.util.Set<String> unshown, boolean own, String recordTo) {
   }

   private static final Listed NO_SOURCES = new Listed(List.of(), java.util.Set.of(), true, null);

   /** Each master-recordings-folders.txt read so far: its size and date then, and what it said. */
   private static final Map<File, Object[]> SOURCES_READ = new java.util.concurrent.ConcurrentHashMap<>();

   /** How many takes each other folder held when last listed: used when a scan has no time left to list it. */
   private static final Map<File, Integer> OTHERS_HELD = new java.util.concurrent.ConcurrentHashMap<>();

   /**
    * Project Preview's Sources.listed, from the file itself: a folder a line; "hidden: " before one not
    * shown; "hidden: this project" when its own takes aren't; "record to: " and a folder (the last such
    * line counts); blank lines and lines starting with # left out. Read again only when its size or date
    * changed (as the rating files).
    */
   private static Listed sources(File file, long[] stamp, long nowUs) {
      if (file == null) {
         return NO_SOURCES;
      }
      Object[] was = SOURCES_READ.get(file);
      if (stamp != null && was != null && (long) was[0] == stamp[0] && (long) was[1] == stamp[1]
            && Math.abs(nowUs - stamp[1]) > YOUNG_US) {
         return (Listed) was[2];
      }
      Listed read = NO_SOURCES;
      try {
         String text = Carry.read(file);                               // Project Preview's Notes.readFile
         List<String> folders = new ArrayList<>();
         java.util.Set<String> unshown = new java.util.LinkedHashSet<>();
         boolean own = true;
         String recordTo = null;
         for (String raw : (text == null ? "" : text).split("\n")) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) {
               continue;
            }
            if (line.regionMatches(true, 0, "record to: ", 0, "record to: ".length())) {
               String to = line.substring("record to: ".length()).strip();
               recordTo = to.isEmpty() ? null : to;
               continue;
            }
            boolean hidden = line.regionMatches(true, 0, "hidden: ", 0, "hidden: ".length());
            String path = hidden ? line.substring("hidden: ".length()).strip() : line;
            if (hidden && path.equalsIgnoreCase("this project")) {
               own = false;
            } else if (!path.isEmpty() && !folders.contains(path)) {
               folders.add(path);
               if (hidden) {
                  unshown.add(path);
               }
            }
         }
         if (!folders.isEmpty() || !own || recordTo != null) {
            read = new Listed(List.copyOf(folders), java.util.Set.copyOf(unshown), own, recordTo);
         }
      } catch (Throwable t) {
         ProjectBrowser.once("reading a project's recordings folders", t);
      }
      if (stamp != null) {
         if (SOURCES_READ.size() > 5000) {
            SOURCES_READ.clear();                                      // a bound: never more than a few thousand
         }
         SOURCES_READ.put(file, new Object[] {stamp[0], stamp[1], read});
      }
      return read;
   }

   /**
    * dev.36: how many takes Project Preview lists for a version saved in this folder (its Recordings.count
    * over Sources.of): the audio files of the folder's own master-recordings (the walk's own list of them;
    * none if the folder's list says "hidden: this project"), then those of each other folder shown and of
    * the folder recorded to, MOST_TAKES of each at the most. "Has recordings" is this above nothing.
    */
   private static int takesOf(File folder, List<String> ownNames, File sourcesFile, Map<File, long[]> stamps, long nowUs,
         Map<File, Integer> others, long[] spent, RecordAll.State all, Map<File, String[]> shared) {
      try {
         Listed listed = sourcesFile == null ? NO_SOURCES : sources(sourcesFile, stamps.get(sourcesFile), nowUs);
         int takes = listed.own() && ownNames != null ? takesIn(ownNames) : 0;
         if (folder == null) {
            return takes;
         }
         File mine = new File(folder, "master-recordings").getAbsoluteFile();
         for (String path : listed.folders()) {
            File other = new File(path);
            if (!listed.unshown().contains(path) && !other.equals(mine)) {
               takes += Math.min(MOST_TAKES, takesInOther(other, others, spent));
            }
         }
         String to = listed.recordTo();                                // "this project" (0.2.1): Bitwig's own
         if (to != null && !to.equalsIgnoreCase("this project") && !listed.folders().contains(to)
               && !new File(to).getAbsoluteFile().equals(mine)) {
            takes += Math.min(MOST_TAKES, takesInOther(new File(to), others, spent));
         }
         // 0.2.1-dev.1: Project Preview's override (its Sources.of): the place every project records to,
         // listed for every project unless its list has it already (shown, hidden or as where it records)
         File place = all == null ? null : all.placeFor(folder);
         if (place != null && !place.equals(mine)) {
            boolean listedAlready = to != null && new File(to).getAbsoluteFile().equals(place);
            for (String path : listed.folders()) {
               listedAlready |= new File(path).getAbsoluteFile().equals(place);
            }
            if (!listedAlready) {
               takes += Math.min(MOST_TAKES, all.shared(place) ? takesInShared(place, folder, all, shared, spent)
                     : takesInOther(place, others, spent));
            }
         }
         return takes;
      } catch (Throwable t) {
         ProjectBrowser.once("counting a project's master recordings", t);
         return 0;
      }
   }

   /** The shared folder's names as last listed: used when a scan has no time left to list it. */
   private static final Map<File, String[]> SHARED_HELD = new java.util.concurrent.ConcurrentHashMap<>();

   /**
    * 0.2.1-dev.1: a project folder's takes in the override's shared folder (every project's takes side by
    * side): those named after the project folder and the recorder's date (Project Preview's RecordAll). The
    * folder is listed once a scan, within the OTHERS_NS other folders get.
    */
   private static int takesInShared(File place, File projectFolder, RecordAll.State all, Map<File, String[]> shared,
         long[] spent) {
      String[] names = shared.get(place);
      if (names == null) {
         if (spent[0] > OTHERS_NS) {
            names = SHARED_HELD.getOrDefault(place, new String[0]);
         } else {
            long started = System.nanoTime();
            names = place.list();
            spent[0] += System.nanoTime() - started;
            names = names == null ? new String[0] : names;
            if (SHARED_HELD.size() > 50) {
               SHARED_HELD.clear();
            }
            SHARED_HELD.put(place, names);
         }
         shared.put(place, names);
      }
      List<String> own = new ArrayList<>();
      for (String n : names) {
         if (all.belongs(n, projectFolder)) {
            own.add(n);
         }
      }
      return takesIn(own);
   }

   /**
    * The takes in another folder of recordings (one outside the project, named in its list), from its
    * names alone, as Project Preview's count: listed once a scan however many projects name it. A scan
    * spends OTHERS_NS on such folders at the most (they may be on a slow or sleeping disk); past that, what
    * the folder held when last listed.
    */
   private static int takesInOther(File folder, Map<File, Integer> others, long[] spent) {
      Integer known = others.get(folder);
      if (known != null) {
         return known;
      }
      int takes;
      if (spent[0] > OTHERS_NS) {
         ProjectBrowser.once("other folders of recordings took too long to list: the rest counted as last time", null);
         takes = OTHERS_HELD.getOrDefault(folder, 0);
      } else {
         long started = System.nanoTime();
         String[] names = folder.list();
         spent[0] += System.nanoTime() - started;
         takes = names == null ? 0 : takesIn(java.util.Arrays.asList(names));
         if (OTHERS_HELD.size() > 5000) {
            OTHERS_HELD.clear();
         }
         OTHERS_HELD.put(folder, takes);
      }
      others.put(folder, takes);
      return takes;
   }

   /**
    * How many of a folder's file names are takes (Project Preview's Recordings.count): the audio files
    * Bitwig opens, not hidden ones, and not the recorder's copy beside a WAV take (the .mp3 of the same name).
    */
   static int takesIn(java.util.Collection<String> names) {
      java.util.Set<String> wavs = new java.util.HashSet<>();           // the WAV takes' names, without extension
      for (String n : names) {
         if (!n.startsWith(".") && WAV.contains(extension(n))) {
            wavs.add(nameOnly(n).toLowerCase(Locale.ROOT));
         }
      }
      int takes = 0;
      for (String n : names) {
         String extension = extension(n);
         if (n.startsWith(".") || !AUDIO.contains(extension)) {
            continue;
         }
         if (!WAV.contains(extension) && wavs.contains(nameOnly(n).toLowerCase(Locale.ROOT))) {
            continue;                                                  // the recorder's copy beside a WAV take
         }
         takes++;
      }
      return takes;
   }

   /** A file name's extension, lower case, without its dot ("" for none): Project Preview's Recordings.extension. */
   private static String extension(String name) {
      int dot = name.lastIndexOf('.');
      return dot <= 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
   }

   /** A file name without its extension: Project Preview's Recordings.stem. */
   private static String nameOnly(String name) {
      int dot = name.lastIndexOf('.');
      return dot <= 0 ? name : name.substring(0, dot);
   }

   /** What a rating (or task) file holds: as read last time if its size and date are the same, else read now. */
   private static int held(File file, boolean rating, Map<File, long[]> stamps, Map<File, long[]> before,
         Map<File, long[]> now, long nowUs) {
      if (file == null) {
         return 0;
      }
      long[] stamp = stamps.get(file);
      long[] was = before.get(file);
      int value;
      if (stamp != null && was != null && was[0] == stamp[0] && was[1] == stamp[1] && Math.abs(nowUs - stamp[1]) > YOUNG_US) {
         value = (int) was[2];
      } else {
         value = rating ? readStars(file) : openTasks(file);
      }
      if (stamp != null) {
         now.put(file, new long[] {stamp[0], stamp[1], value});
      }
      return value;
   }

   /**
    * The folders to walk, of those listed: each one once (the same folder listed twice, or under two
    * spellings, had all its versions twice), none that isn't there, none inside another (walked with it).
    */
   static List<File> toWalk(List<File> folders) {
      List<File> out = new ArrayList<>();
      List<File> real = new ArrayList<>();
      List<File> realOfAll = new ArrayList<>();
      for (File folder : folders) {
         realOfAll.add(real(folder));
      }
      for (int i = 0; i < folders.size(); i++) {
         File folder = folders.get(i);
         if (folder == null || !folder.isDirectory()) {
            ProjectBrowser.once("folder to scan isn't there: " + folder, null);
            continue;
         }
         File mine = realOfAll.get(i);
         if (real.contains(mine) || insideAnother(folder, folders) || insideAnother(mine, realOfAll)) {
            continue;
         }
         real.add(mine);
         out.add(folder);
      }
      return out;
   }

   /** Whether a folder lies inside one of the walked folders with a folder turned off between the two. */
   private static boolean cutOff(File folder, List<File> roots, java.util.Set<File> off) {
      boolean cut = false;
      for (File up = folder.getParentFile(); up != null; up = up.getParentFile()) {
         if (roots.contains(up)) {
            return cut;
         }
         if (off.contains(up)) {
            cut = true;
         }
      }
      return false;
   }

   /** The folder under its one real name (links and "." followed), or as given if that can't be found. */
   static File real(File folder) {                                     // (asks the disk: never on the UI thread)
      if (folder == null) {
         return null;
      }
      try {
         return folder.getCanonicalFile();
      } catch (Throwable t) {
         return folder.getAbsoluteFile();
      }
   }

   /** Whether this folder is inside another of the folders (a different one). */
   static boolean insideAnother(File folder, List<File> folders) {
      for (File other : folders) {
         if (other != null && !other.equals(folder) && View.under(folder, other)) {
            return true;
         }
      }
      return false;
   }

   /**
    * The stars in a rating file, 0 for none or a file that isn't one. dev.36: read as Project Preview's
    * Rating.read does (Notes.readFile, of which Carry.read is the copy: any size up to 1 MB, UTF-8 with or
    * without its mark, UTF-16 with its mark, else Windows' own), then the number alone, spaces around it cut.
    * Up to dev.35 strict UTF-8 only: a rating saved by Notepad as "Unicode" had its stars there and none here.
    */
   static int readStars(File rating) {
      if (rating == null) {
         return 0;
      }
      try {
         String text = Carry.read(rating);                             // null: too big or can't be read (Project
         int stars = Integer.parseInt((text == null ? "" : text).trim());   // Preview reads that as no rating too)
         return stars >= 1 && stars <= 5 ? stars : 0;
      } catch (Throwable t) {
         return 0;
      }
   }

   /**
    * Project Preview's checklist: its tasks not ticked; a pinned "- [!]" one is open. dev.36: counted with
    * Project Preview's own reading (Notes.readFile, then Tasks.parse: Carry.read and Carry.parse are the
    * copies), so the count is the tasks its card shows unticked. Up to dev.35 a rule of its own: "* [x]" was
    * open here and done there, a "- [ ]" with nothing after it was a task here and none there, and a list not
    * in strict UTF-8 had no tasks here at all.
    */
   static int openTasks(File tasks) {
      if (tasks == null) {
         return 0;
      }
      try {
         String text = Carry.read(tasks);                              // null: too big or can't be read (no tasks
         int open = 0;                                                 // in Project Preview either)
         for (Carry.Task task : Carry.parse(text == null ? "" : text)) {
            if (!task.done() || task.pinned()) {                       // as its card counts the done ones:
               open++;                                                 // done and not pinned
            }
         }
         return open;
      } catch (Throwable t) {
         return 0;
      }
   }

   /** A version's rating file, as Project Preview names it. */
   static File ratingFile(File version) {
      return new File(version.getParentFile(), stem(version.getName()) + ".rating.txt");
   }

   /**
    * 0.2.1-dev.4: a version's stars set from the Browser's right-click menu, written as Project Preview writes
    * them (Rating.write): "<version>.rating.txt" beside it holding the number; 0 removes the file. Whether it
    * was written (false: logged).
    */
   static boolean writeStars(File version, int stars) {
      try {
         File rating = ratingFile(version);
         if (stars >= 1 && stars <= 5) {
            write(rating.toPath(), stars + "\n");
         } else {
            Files.deleteIfExists(rating.toPath());
         }
         return true;
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't write the stars of " + version, t);
         return false;
      }
   }

   private static final Comparator<Version> NEWEST_FIRST = Comparator.comparingLong((Version v) -> v.modified).reversed()
         .thenComparing(v -> v.file.getName(), String.CASE_INSENSITIVE_ORDER);

   /** The versions grouped by folder, each project's newest first, the projects by their newest version. */
   static List<Project> group(List<Version> versions, Map<File, File> folderArt) {
      Map<File, List<Version>> byFolder = new LinkedHashMap<>();
      for (Version v : versions) {
         byFolder.computeIfAbsent(v.file.getParentFile(), k -> new ArrayList<>()).add(v);
      }
      List<Project> out = new ArrayList<>();
      for (Map.Entry<File, List<Version>> e : byFolder.entrySet()) {
         List<Version> list = e.getValue();
         list.sort(NEWEST_FIRST);
         out.add(new Project(e.getKey(), Collections.unmodifiableList(list), folderArt.get(e.getKey())));
      }
      out.sort(Comparator.comparingLong((Project p) -> p.newest().modified).reversed()
            .thenComparing(p -> p.name, String.CASE_INSENSITIVE_ORDER));
      return out;
   }

   // ------------------------------------------------------------------ artwork for every version

   /**
    * The project's newest artwork copied into its folder as "artwork.<extension>": Project Preview shows a
    * folder's artwork for every version there without its own. Versions with their own keep it; a folder
    * image already there of the same name is replaced (in one step), nothing else is deleted. The file
    * written, or null (off the UI thread).
    */
   static File shareArtwork(Project project) {
      try {
         File source = null;
         for (Version v : project.versions) {
            if (v.artwork != null && v.artwork.isFile()) {
               source = v.artwork;
               break;
            }
         }
         if (source == null) {
            ProjectBrowser.log("no artwork of its own in " + project.folder + " to share", null);
            return null;
         }
         String name = source.getName().toLowerCase(Locale.ROOT);
         String extension = name.substring(name.lastIndexOf('.') + 1);
         File target = new File(project.folder, "artwork." + extension);
         for (String other : IMAGE_EXTENSIONS) {                       // an "artwork" image Project Preview would
            if (other.equals(extension)) {                             // pick before ours: renamed, not deleted
               break;
            }
            File earlier = new File(project.folder, "artwork." + other);
            if (earlier.isFile()) {
               File kept = new File(project.folder, "artwork-previous." + other);
               for (int n = 2; kept.exists(); n++) {
                  kept = new File(project.folder, "artwork-previous " + n + "." + other);
               }
               Files.move(earlier.toPath(), kept.toPath());
               ProjectBrowser.log("renamed " + earlier.getName() + " to " + kept.getName() + " in " + project.folder, null);
            }
         }
         File passing = new File(project.folder, ".artwork." + extension + ".saving");
         Files.copy(source.toPath(), passing.toPath(), StandardCopyOption.REPLACE_EXISTING);
         try {
            Files.move(passing.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (IOException atomicRefused) {
            Files.move(passing.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
         }
         ProjectBrowser.log("artwork for every version of " + project.name + ": " + target.getName()
               + " (from " + source.getName() + ")", null);
         return target;
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't share the artwork of " + project.folder, t);
         return null;
      }
   }
}
