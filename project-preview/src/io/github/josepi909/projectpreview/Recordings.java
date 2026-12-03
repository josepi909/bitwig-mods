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

      Take(File file, String name, String when, double seconds, long size, long modified) {
         this.file = file;
         this.name = name;
         this.when = when;
         this.seconds = seconds;
         this.size = size;
         this.modified = modified;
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
            takes.add(new Take(f, (String) k[2], (String) k[3], seconds(f), f.length(), f.lastModified()));
         }
      } catch (Throwable t) {
         ProjectPreview.once("finding master recordings", t);
      }
      return takes;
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
