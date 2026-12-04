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
 * folder share their takes. Any other audio file Bitwig opens, dropped in that folder, is a take too
 * (dev.24): an AIFF, FLAC, MP3, OGG, Opus, M4A or AAC file. Not the recorder's copy beside a WAV take (the
 * .mp3 with the WAV's name): the take is its WAV.
 */
final class Recordings {
   private Recordings() {
   }

   /**
    * One take: its file; its name (the file's, without its extension and without the date the recorder adds, which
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
      final boolean written;                 // finished: a WAV is not the take Bitwig is still writing (written())

      Take(File file, String name, String when, double seconds, long size, long modified, boolean favourite,
            boolean written) {
         this.file = file;
         this.name = name;
         this.when = when;
         this.seconds = seconds;
         this.size = size;
         this.modified = modified;
         this.favourite = favourite;
         this.written = written;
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
         " - (\\d{4})-(\\d{2})-(\\d{2}) (\\d{2})\\.(\\d{2})\\.(\\d{2})\\.[A-Za-z0-9]+$", Pattern.CASE_INSENSITIVE);

   /**
    * The audio files listed as takes: the ones Bitwig opens (its audio formats' own extensions, dev.24: WAV,
    * AIFF, FLAC, MP3, OGG, Opus, M4A, AAC; not MP4, a video's), lower case. Bitwig's preview strip plays
    * them all; the mod's own player (no project open) only WAV and AIFF.
    */
   private static final java.util.Set<String> AUDIO = java.util.Set.of("wav", "wave", "rf64", "aif", "aiff",
         "flac", "mp3", "ogg", "opus", "m4a", "aac");
   private static final java.util.Set<String> WAV = java.util.Set.of("wav", "wave", "rf64");   // the recorder's
   private static final java.util.Set<String> LENGTH_READ = java.util.Set.of("wav", "wave", "rf64", "aif",
         "aiff");                                                      // the ones Java tells the length of

   /** A file name's extension, lower case, without its dot ("" for none). */
   static String extension(String name) {
      int dot = name.lastIndexOf('.');
      return dot <= 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
   }

   /** A file name's extension with its dot, as it is written (".wav", ".MP3"; "" for none). */
   static String suffix(File file) {
      String name = file.getName();
      int dot = name.lastIndexOf('.');
      return dot <= 0 ? "" : name.substring(dot);
   }

   /** A file name without its extension. */
   static String stem(String name) {
      int dot = name.lastIndexOf('.');
      return dot <= 0 ? name : name.substring(0, dot);
   }

   /**
    * Every take in the project's master-recordings folder (each audio file Bitwig opens, see AUDIO), newest
    * first. The recorder names takes after the project's folder name, and every version saved in the folder
    * shares them, so all of the folder's takes are the project's.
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
         java.util.Set<String> wavs = new java.util.HashSet<>();      // the WAV takes' names, without extension
         for (File f : files) {
            String n = f.getName();
            if (!n.startsWith(".") && WAV.contains(extension(n))) {
               wavs.add(stem(n).toLowerCase(Locale.ROOT));
            }
         }
         List<Object[]> keyed = new ArrayList<>();                     // {sort key, file, name, when}
         for (File f : files) {
            String n = f.getName();
            String extension = extension(n);
            if (n.startsWith(".") || !AUDIO.contains(extension) || !f.isFile()) {
               continue;
            }
            if (!WAV.contains(extension) && wavs.contains(stem(n).toLowerCase(Locale.ROOT))) {
               continue;                                               // the recorder's copy beside a WAV take
            }
            Matcher m = STAMP.matcher(n);
            String stem = stem(n);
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
            boolean written = !WAV.contains(extension(f.getName())) || written(f);   // the take being recorded:
                                                                       // not yet (a dropped file: as it is)
            takes.add(new Take(f, (String) k[2], (String) k[3], written ? seconds(f) : Double.NaN, f.length(),
                  f.lastModified(), stars.contains(f.getName()), written));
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
   /**
    * Windows' Recycle Bin, through .NET's file system helper; the path comes in an environment variable.
    * AllDialogs: where a file can't go to the Recycle Bin (a network drive, a USB stick, a bin that is off
    * or too small), Windows asks before deleting it for good, as Explorer does, and Cancel leaves it. Until
    * 0.2.0-dev.23 OnlyErrorDialogs, which answers yes for the user: such a take was deleted for good.
    */
   private static final String WINDOWS_TRASH = "Add-Type -AssemblyName Microsoft.VisualBasic; "
         + "[Microsoft.VisualBasic.FileIO.FileSystem]::DeleteFile($env:PROJECT_PREVIEW_TRASH, 'AllDialogs', 'SendToRecycleBin')";

   /**
    * A take moved to the Trash (the Recycle Bin on Windows; gio's trash elsewhere), so it can be put back:
    * never deleted outright, and left where it is if that fails. Done by the system, not Java (Bitwig's Java
    * has no Trash, and AWT's isn't for Bitwig's window system). Checked by the file being gone after. For
    * a thread of its own (ProjectPreview.trashing): it waits for the system, at most TRASH_WAIT seconds
    * (Windows: WINDOWS_WAIT, as Windows may be asking the user). Its input is closed at once: PowerShell 5
    * started from Java can sit waiting for it to close.
    */
   static void trash(File take) throws java.io.IOException, InterruptedException {
      String path = take.getAbsolutePath();
      String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
      boolean windows = os.contains("win");
      ProcessBuilder command;
      if (os.contains("mac")) {
         command = new ProcessBuilder("osascript", "-l", "JavaScript", "-e", MAC_TRASH, path);
      } else if (windows) {
         waitUntilFree(take);                                          // the player just let go of it
         command = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", WINDOWS_TRASH);
         command.environment().put("PROJECT_PREVIEW_TRASH", path);
      } else {
         command = new ProcessBuilder("gio", "trash", path);
      }
      Process process = command.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
      try {
         process.getOutputStream().close();                            // no input: nothing waits for it
      } catch (java.io.IOException ignored) {
         // started and gone already
      }
      long wait = windows ? WINDOWS_WAIT : TRASH_WAIT;
      if (!process.waitFor(wait, java.util.concurrent.TimeUnit.SECONDS)) {
         process.destroy();
         if (!take.exists()) {
            return;                                                    // trashed, then slow to end
         }
         throw new java.io.IOException("the Trash didn't answer in " + wait + " seconds");
      }
      if (take.exists()) {
         throw new java.io.IOException("still there after the Trash was asked (exit " + process.exitValue() + ")");
      }
   }

   private static final long TRASH_WAIT = 30;
   private static final long WINDOWS_WAIT = 300;                       // Windows may be asking the user

   /**
    * Windows: a file another program still has open (Bitwig's preview strip, a moment after it let go)
    * can't go to the Recycle Bin. Waits until it can be opened for writing, at most two seconds, then goes
    * on either way (Windows then says the file is in use, with Try Again).
    */
   private static void waitUntilFree(File take) throws InterruptedException {
      for (int i = 0; i < 8; i++) {
         try (java.io.RandomAccessFile open = new java.io.RandomAccessFile(take, "rw")) {
            return;
         } catch (java.io.IOException held) {
            Thread.sleep(250);
         }
      }
   }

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
      return m.find() ? n.substring(m.start(), n.lastIndexOf('.')) : "";
   }

   /**
    * Whether a take is a finished WAV file: "RIFF" (or "RF64", "BW64" for a big one) then "WAVE". Bitwig's
    * master recorder writes a take under another root chunk id, "RREC", until the take is finished, and
    * Bitwig can't open it before then: its preview player puts up "Error loading files … could not read
    * metadata: Invalid root chunk id RREC" (dev.22: the take being recorded was clicked to play). Read
    * off the UI thread, with the takes (all()).
    */
   static boolean written(File file) {
      byte[] head = new byte[12];
      try (java.io.InputStream in = new java.io.FileInputStream(file)) {
         int got = 0;
         while (got < head.length) {
            int n = in.read(head, got, head.length - got);
            if (n < 0) {
               return false;                                           // shorter than a WAV's header
            }
            got += n;
         }
      } catch (Throwable t) {
         return false;                                                 // can't be read now: as not finished
      }
      String root = new String(head, 0, 4, java.nio.charset.StandardCharsets.ISO_8859_1);
      String form = new String(head, 8, 4, java.nio.charset.StandardCharsets.ISO_8859_1);
      return (root.equals("RIFF") || root.equals("RF64") || root.equals("BW64")) && form.equals("WAVE");
   }

   /** The length of a WAV or AIFF file in seconds; NaN when it can't be told (another format: not told). */
   private static double seconds(File file) {
      if (!LENGTH_READ.contains(extension(file.getName()))) {
         return Double.NaN;                                            // MP3, FLAC, ...: Java can't read them
      }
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

   /** The length of a WAV or AIFF file in seconds, from its header; NaN when it can't be told. */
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
