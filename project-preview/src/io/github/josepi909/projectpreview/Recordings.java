package io.github.josepi909.projectpreview;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A project's master recordings: Bitwig's master recorder writes each take to the project's folder as
 * "master-recordings/<project name> - YYYY-MM-DD HH.MM.SS.wav" (sometimes an .mp3 beside it), where the
 * name is the project's (usually its folder's) name, not the .bwproject file's: the versions saved in one
 * folder share their takes.
 */
final class Recordings {
   private Recordings() {
   }

   /**
    * One take: its file; its name (the file's, without ".wav" and without the date the recorder adds, which
    * {@code when} shows in full); when it was recorded ("2 Dec 2026  ·  21:53:30"); and how long it is
    * (seconds; NaN unknown).
    */
   static final class Take {
      final File file;
      final String name;
      final String when;
      final double seconds;
      final long size;                       // the file's size and time as listed: a take being recorded
      final long modified;                   // ... changes both
      final boolean favourite;               // starred: its file name is in the folder's favourites.txt

      Take(File file, String name, String when, double seconds, long size, long modified, boolean favourite) {
         this.file = file;
         this.name = name;
         this.when = when;
         this.seconds = seconds;
         this.size = size;
         this.modified = modified;
         this.favourite = favourite;
      }

      /** The file's size and time as listed, as one word: a take written to since has another. */
      String version() {
         return size + ":" + modified;
      }

      /** "1:49", or "" when the length is unknown. */
      String length() {
         return Double.isNaN(seconds) || seconds < 0 ? "" : minutes(seconds);
      }
   }

   private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct",
         "Nov", "Dec"};

   private static final Pattern STAMP = Pattern.compile(
         " - (\\d{4})-(\\d{2})-(\\d{2}) (\\d{2})\\.(\\d{2})\\.(\\d{2})\\.wav$", Pattern.CASE_INSENSITIVE);

   /**
    * Every .wav take in the project's master-recordings folder, newest first. The recorder names takes
    * after the project's folder name, and every version saved in the folder shares them, so all of the
    * folder's takes are the project's.
    */
   static List<Take> all(File project) {
      List<Take> takes = new ArrayList<>();
      try {
         File folder = new File(project.getParentFile(), "master-recordings");
         File[] files = folder.listFiles();
         if (files == null) {
            return takes;
         }
         java.util.Set<String> stars = new java.util.HashSet<>(favourites(folder));
         List<Object[]> keyed = new ArrayList<>();                     // {sort key, file, name, when}
         for (File f : files) {
            String n = f.getName();
            if (n.startsWith(".") || !n.toLowerCase(Locale.ROOT).endsWith(".wav") || !f.isFile()) {
               continue;
            }
            Matcher m = STAMP.matcher(n);
            String stem = n.substring(0, n.length() - ".wav".length());
            String name;
            String key;
            String when;
            if (m.find()) {
               name = n.substring(0, m.start()).strip();               // the date is shown below it, in full
               key = m.group(1) + m.group(2) + m.group(3) + m.group(4) + m.group(5) + m.group(6);
               int month = Integer.parseInt(m.group(2));
               when = Integer.parseInt(m.group(3)) + " " + MONTHS[Math.max(0, Math.min(11, month - 1))] + " "
                     + m.group(1) + "  ·  " + m.group(4) + ":" + m.group(5) + ":" + m.group(6);
            } else {
               name = stem;                                            // renamed, or not the recorder's: as it is
               java.time.LocalDateTime t = java.time.LocalDateTime.ofInstant(
                     java.time.Instant.ofEpochMilli(f.lastModified()), java.time.ZoneId.systemDefault());
               key = String.format(Locale.ROOT, "%04d%02d%02d%02d%02d%02d", t.getYear(), t.getMonthValue(),
                     t.getDayOfMonth(), t.getHour(), t.getMinute(), t.getSecond());
               when = t.getDayOfMonth() + " " + MONTHS[t.getMonthValue() - 1] + " " + t.getYear() + "  ·  "
                     + String.format(Locale.ROOT, "%02d:%02d:%02d", t.getHour(), t.getMinute(), t.getSecond());
            }
            keyed.add(new Object[] {key, f, name.isEmpty() ? stem : name, when});
         }
         keyed.sort(Comparator.comparing((Object[] k) -> (String) k[0]).reversed());
         for (Object[] k : keyed) {
            File f = (File) k[1];
            takes.add(new Take(f, (String) k[2], (String) k[3], seconds(f), f.length(), f.lastModified(),
                  stars.contains(f.getName())));
         }
      } catch (Throwable t) {
         ProjectPreview.once("finding master recordings", t);
      }
      return takes;
   }

   /** The file in a master-recordings folder that lists its starred takes, one file name a line. */
   static final String FAVOURITES = "favourites.txt";

   /**
    * The file names a master-recordings folder's favourites.txt lists (blank lines and lines starting with
    * "#" skipped), in its order; none when it isn't there or can't be read.
    */
   static List<String> favourites(File folder) {
      List<String> names = new ArrayList<>();
      try {
         File list = new File(folder, FAVOURITES);
         if (list.isFile()) {
            for (String line : java.nio.file.Files.readAllLines(list.toPath(), java.nio.charset.StandardCharsets.UTF_8)) {
               String name = line.strip();
               if (!name.isEmpty() && !name.startsWith("#") && !names.contains(name)) {
                  names.add(name);
               }
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("reading a favourites.txt", t);
      }
      return names;
   }

   /**
    * Stars a take, or unstars it: its file name is added to, or taken from, its folder's favourites.txt,
    * which goes when nothing is left in it. Written whole to a passing file first, then moved over the old
    * one, so a half-written list is never read. For the files thread.
    */
   static void star(File take, boolean on) throws java.io.IOException {
      File folder = take.getParentFile();
      List<String> names = favourites(folder);
      names.remove(take.getName());
      if (on) {
         names.add(take.getName());
      }
      write(folder, names);
   }

   /** A take was renamed: its star, if it had one, goes with it. For the files thread. */
   static void renamed(File old, File target) throws java.io.IOException {
      File folder = old.getParentFile();
      List<String> names = favourites(folder);
      int at = names.indexOf(old.getName());
      if (at >= 0) {
         names.set(at, target.getName());
         write(folder, names);
      }
   }

   /** The Mac's Trash, asked through osascript's bridge to Foundation (NSFileManager.trashItemAtURL), as Finder does. */
   private static final String MAC_TRASH = "function run(argv) { ObjC.import('Foundation'); "
         + "var url = $.NSURL.fileURLWithPath(argv[0]); "
         + "return $.NSFileManager.defaultManager.trashItemAtURLResultingItemURLError(url, null, null) ? 'trashed' : 'failed'; }";
   /** Windows' Recycle Bin, through .NET's file system helper; the path comes in an environment variable. */
   private static final String WINDOWS_TRASH = "Add-Type -AssemblyName Microsoft.VisualBasic; "
         + "[Microsoft.VisualBasic.FileIO.FileSystem]::DeleteFile($env:PROJECT_PREVIEW_TRASH, 'OnlyErrorDialogs', 'SendToRecycleBin')";

   /**
    * A take moved to the Trash (the Recycle Bin on Windows; gio's trash elsewhere), so it can be put back:
    * never deleted outright, and left where it is if that fails. Done by the system, not Java (Bitwig's Java
    * has no Trash, and AWT's isn't for Bitwig's window system). Checked by the file being gone after. For
    * the files thread: it waits for the system, at most TRASH_WAIT seconds.
    */
   static void trash(File take) throws java.io.IOException, InterruptedException {
      String path = take.getAbsolutePath();
      String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
      ProcessBuilder command;
      if (os.contains("mac")) {
         command = new ProcessBuilder("osascript", "-l", "JavaScript", "-e", MAC_TRASH, path);
      } else if (os.contains("win")) {
         command = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", WINDOWS_TRASH);
         command.environment().put("PROJECT_PREVIEW_TRASH", path);
      } else {
         command = new ProcessBuilder("gio", "trash", path);
      }
      Process process = command.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
      if (!process.waitFor(TRASH_WAIT, java.util.concurrent.TimeUnit.SECONDS)) {
         process.destroy();
         throw new java.io.IOException("the Trash didn't answer in " + TRASH_WAIT + " seconds");
      }
      if (take.exists()) {
         throw new java.io.IOException("still there after the Trash was asked (exit " + process.exitValue() + ")");
      }
   }

   private static final long TRASH_WAIT = 30;

   private static void write(File folder, List<String> names) throws java.io.IOException {
      java.nio.file.Path list = new File(folder, FAVOURITES).toPath();
      if (names.isEmpty()) {
         java.nio.file.Files.deleteIfExists(list);
         return;
      }
      java.nio.file.Path passing = new File(folder, FAVOURITES + ".writing").toPath();
      java.nio.file.Files.write(passing, (String.join("\n", names) + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
      java.nio.file.Files.move(passing, list, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
            java.nio.file.StandardCopyOption.ATOMIC_MOVE);
   }

   /**
    * Each take's length, by path, with the size and time it had: listing the folder again reads only the
    * takes that are new or have changed (one being recorded grows).
    */
   private static final Map<String, double[]> LENGTHS = new ConcurrentHashMap<>();

   /**
    * The date the master recorder put in a take's file name (" - 2026-12-02 22.15.29"), or "" for none: a
    * renamed take keeps it, so it keeps its time and its place in the list.
    */
   static String stamp(File take) {
      String n = take.getName();
      Matcher m = STAMP.matcher(n);
      return m.find() ? n.substring(m.start(), n.length() - ".wav".length()) : "";
   }

   /** The length of a WAV file in seconds; NaN when it can't be told. */
   private static double seconds(File file) {
      String path = file.getPath();
      long size = file.length();
      long modified = file.lastModified();
      double[] known = LENGTHS.get(path);
      if (known != null && known[0] == size && known[1] == modified) {
         return known[2];
      }
      double seconds = header(file);
      if (LENGTHS.size() > 5000) {
         LENGTHS.clear();                                              // a bound: never more than a few thousand
      }
      LENGTHS.put(path, new double[] {size, modified, seconds});
      return seconds;
   }

   /** The length of a WAV file in seconds, from its header; NaN when it can't be told. */
   private static double header(File file) {
      try {
         AudioFileFormat format = AudioSystem.getAudioFileFormat(file);
         AudioFormat audio = format.getFormat();
         long frames = format.getFrameLength();
         if (frames > 0 && audio.getFrameRate() > 0) {
            return frames / (double) audio.getFrameRate();
         }
         if (audio.getFrameSize() > 0 && audio.getFrameRate() > 0) {
            return file.length() / (double) audio.getFrameSize() / audio.getFrameRate();
         }
      } catch (Throwable t) {
         ProjectPreview.once("reading a recording's length", t);
      }
      return Double.NaN;
   }

   /** "1:49" for 109 seconds. */
   static String minutes(double seconds) {
      long s = Math.round(Math.floor(seconds));
      return s / 60 + ":" + String.format(Locale.ROOT, "%02d", s % 60);
   }
}
