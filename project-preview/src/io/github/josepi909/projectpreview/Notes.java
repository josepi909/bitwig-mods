package io.github.josepi909.projectpreview;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * A project's notes: plain text in "<project name>.notes.txt" beside its .bwproject, so they move, zip and
 * back up with the project and open in any text editor. An emptied note removes its file.
 *
 * Saving waits until typing has paused for a moment, then writes on a thread of its own; changing to
 * another project, or Bitwig quitting, writes what is waiting at once. Writes go to a temporary file first
 * and replace the note in one step, so a note is never left half written.
 */
final class Notes {
   private Notes() {
   }

   private static final long PAUSE_MS = 800;
   private static final long RETRY_MS = 5000;          // a save that failed (the file held, say) is tried again
   private static final int RETRIES = 24;              // ... for two minutes
   static final long MAX_BYTES = 1 << 20;              // a note larger than this isn't read (it isn't a note)

   /**
    * Text files that are there but couldn't be read (held by another program, larger than MAX_BYTES): shown
    * as empty, so the first save to one keeps the file as it was beside it before writing (see keepAside).
    * Until 0.2.0-dev.23 such a file was replaced by what was typed or pasted, and lost.
    */
   private static final Set<File> UNREADABLE = ConcurrentHashMap.newKeySet();

   private static final ScheduledExecutorService WRITER = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "Project preview notes");
      t.setDaemon(true);
      return t;
   });

   /** Notes waiting to be written, by note file, with the save that will write them. */
   private static final Map<File, Pending> PENDING = new LinkedHashMap<>();

   /** Held while a file is written: its temporary file has one name. */
   private static final Object WRITING = new Object();

   private static final class Pending {
      final String text;
      final Future<?> save;
      final int failed;                     // saves of this text that failed so far

      Pending(String text, Future<?> save) {
         this(text, save, 0);
      }

      Pending(String text, Future<?> save, int failed) {
         this.text = text;
         this.save = save;
         this.failed = failed;
      }
   }

   static {
      try {
         Runtime.getRuntime().addShutdownHook(new Thread(Notes::flushAtExit, "Project preview notes at exit"));
      } catch (Throwable t) {
         ProjectPreview.once("notes at exit", t);
      }
   }

   /** The note file of a project: its name without ".bwproject", then ".notes.txt", in its folder. */
   static File fileFor(File project) {
      String name = project.getName();
      if (name.toLowerCase(Locale.ROOT).endsWith(".bwproject")) {
         name = name.substring(0, name.length() - ".bwproject".length());
      }
      return new File(project.getParentFile(), name + ".notes.txt");
   }

   /** The project's note, "" for none; what is waiting to be written, if anything is. */
   static String read(File project) {
      return readFile(fileFor(project));
   }

   /** The project's note that is waiting to be written, or null when none is (no disk is read). */
   static String waiting(File project) {
      synchronized (PENDING) {
         Pending pending = PENDING.get(fileFor(project));
         return pending == null ? null : pending.text;
      }
   }

   /** A text file beside a project (its note, its tasks), "" for none; what is waiting to be written, if anything is. */
   static String readFile(File file) {
      synchronized (PENDING) {
         Pending pending = PENDING.get(file);
         if (pending != null) {
            return pending.text;
         }
      }
      try {
         if (!file.isFile()) {
            UNREADABLE.remove(file);
            return "";
         }
         if (file.length() > MAX_BYTES) {
            if (UNREADABLE.add(file)) {                                // logged once (the tasks card reads again)
               ProjectPreview.log("not read, larger than " + MAX_BYTES + " bytes: " + file, null);
            }
            return "";
         }
         String text = decode(Files.readAllBytes(file.toPath()));
         UNREADABLE.remove(file);
         return text;
      } catch (Throwable t) {
         UNREADABLE.add(file);
         ProjectPreview.once("reading a note", t);
         return "";
      }
   }

   /**
    * A text file's bytes as text, whatever wrote it: UTF-8 (with or without the mark some editors put at the
    * start), UTF-16 with its mark (Notepad's "Unicode", PowerShell 5's ">"), else Windows' own encoding (an
    * old editor's accented letters). Until 0.2.0-dev.23 only UTF-8 without the mark: the others couldn't be
    * read (shown empty) or read the mark as a character (a first task that lost its tick, a rating of 0).
    * Saved again as UTF-8.
    */
   static String decode(byte[] bytes) {
      int n = bytes.length;
      if (n >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF) {
         return strictOrWindows(java.util.Arrays.copyOfRange(bytes, 3, n));
      }
      if (n >= 2 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xFE) {
         return new String(bytes, 2, n - 2, StandardCharsets.UTF_16LE);
      }
      if (n >= 2 && (bytes[0] & 0xFF) == 0xFE && (bytes[1] & 0xFF) == 0xFF) {
         return new String(bytes, 2, n - 2, StandardCharsets.UTF_16BE);
      }
      return strictOrWindows(bytes);
   }

   private static String strictOrWindows(byte[] bytes) {
      try {
         return StandardCharsets.UTF_8.newDecoder()
               .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
               .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
               .decode(java.nio.ByteBuffer.wrap(bytes)).toString();
      } catch (java.nio.charset.CharacterCodingException notUtf8) {
         java.nio.charset.Charset windows;
         try {
            windows = java.nio.charset.Charset.forName("windows-1252");
         } catch (Throwable t) {
            windows = StandardCharsets.ISO_8859_1;
         }
         return new String(bytes, windows);
      }
   }

   /** The project's note as it now reads: written once typing has paused. */
   static void later(File project, String text) {
      laterFile(fileFor(project), text);
   }

   /** A text file beside a project as it now reads: written after the pause ("" removes it). */
   static void laterFile(File file, String text) {
      synchronized (PENDING) {
         Pending old = PENDING.remove(file);
         if (old != null) {
            old.save.cancel(false);
         }
         ScheduledFuture<?> save = WRITER.schedule(() -> saveNow(file), PAUSE_MS, TimeUnit.MILLISECONDS);
         PENDING.put(file, new Pending(text, save));
      }
   }

   /** Writes every note that is waiting without waiting for the pause (on the notes thread). */
   static void soon() {
      synchronized (PENDING) {
         for (Map.Entry<File, Pending> entry : PENDING.entrySet()) {
            File file = entry.getKey();
            entry.getValue().save.cancel(false);
            entry.setValue(new Pending(entry.getValue().text, WRITER.submit(() -> saveNow(file))));
         }
      }
   }

   private static final long EXIT_WAIT_MS = 4000;      // the most Bitwig's quitting waits for the last notes

   /**
    * As Bitwig quits: every note that is waiting is written, on a thread of its own, and the quitting waits
    * for it EXIT_WAIT_MS at the most (0.2.0-dev.42). Until then it wrote on the quitting's own thread and
    * waited for as long as the write took: with a note waiting for a disk that had gone (a drive unplugged,
    * a network folder), Bitwig never finished quitting. A write takes a few milliseconds.
    */
   private static void flushAtExit() {
      try {
         Thread writer = new Thread(() -> {
            try {
               flush();
            } catch (Throwable t) {
               // quitting: nothing more to do, and the log may be gone
            }
         }, "Project preview notes at exit (writing)");
         writer.setDaemon(true);                                       // never keeps Bitwig from quitting
         writer.start();
         writer.join(EXIT_WAIT_MS);
      } catch (Throwable t) {
         // interrupted, or no thread to be had: Bitwig quits
      }
   }

   /** Whether a text is waiting to be written to that file (no disk is read). */
   static boolean waitingFile(File file) {
      synchronized (PENDING) {
         return PENDING.containsKey(file);
      }
   }

   /** Writes every note that is waiting, now, on the caller's thread (as Bitwig quits). */
   static void flush() {
      File[] files;
      synchronized (PENDING) {
         files = PENDING.keySet().toArray(new File[0]);
      }
      for (File file : files) {
         saveNow(file);
      }
   }

   /**
    * Writes the text waiting for a file. It stays the file's text for readers until it is written (else a
    * read in between would find the old file); a newer text waiting by then is left for its own write. A
    * write that fails (another program holds the file, say) is tried again every five seconds for two
    * minutes, the text still waiting; the first failure and the last are logged.
    */
   private static void saveNow(File file) {
      Pending pending;
      synchronized (PENDING) {
         pending = PENDING.get(file);
         if (pending == null) {
            return;                                                    // written already
         }
         pending.save.cancel(false);
      }
      boolean written = false;
      try {
         synchronized (WRITING) {                                      // one write at a time (the save at exit, the notes thread)
            write(file, pending.text);
         }
         written = true;
      } catch (Throwable t) {
         if (pending.failed == 0) {
            ProjectPreview.log("couldn't save the note " + file + " (trying again)", t);
         } else if (pending.failed + 1 >= RETRIES) {
            ProjectPreview.log("gave up saving the note " + file, t);
         }
      } finally {
         synchronized (PENDING) {
            if (written || pending.failed + 1 >= RETRIES || PENDING.get(file) != pending) {
               PENDING.remove(file, pending);                          // done, given up, or a newer text waits
            } else {
               try {
                  PENDING.put(file, new Pending(pending.text,
                        WRITER.schedule(() -> saveNow(file), RETRY_MS, TimeUnit.MILLISECONDS), pending.failed + 1));
               } catch (Throwable t) {
                  PENDING.remove(file, pending);                       // Bitwig is quitting
               }
            }
         }
      }
   }

   private static void write(File file, String text) throws IOException {
      if (UNREADABLE.contains(file) && file.isFile()) {
         keepAside(file);                                              // what couldn't be read isn't lost
      }
      UNREADABLE.remove(file);
      if (text.strip().isEmpty()) {
         Files.deleteIfExists(file.toPath());                          // an emptied note: no file
         return;
      }
      File folder = file.getParentFile();
      if (folder == null || !folder.isDirectory()) {
         throw new IOException("the project's folder isn't there");
      }
      File temporary = new File(folder, "." + file.getName() + ".saving");
      Files.write(temporary.toPath(), text.getBytes(StandardCharsets.UTF_8));   // a stray half of an emoji
                                                                       // becomes "?" (writeString refused it)
      try {
         Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING,
               StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException atomicFailed) {
         Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
      }
   }

   /**
    * A text file that couldn't be read, moved aside before it is written: "Song.notes.txt" becomes
    * "Song.notes (kept 2026-12-05 02.49.00).txt" beside it, so nothing typed or pasted replaces it. Fails
    * (and the save is tried again) while the file is held.
    */
   private static void keepAside(File file) throws IOException {
      String name = file.getName();
      String stem = name.toLowerCase(Locale.ROOT).endsWith(".txt") ? name.substring(0, name.length() - 4) : name;
      String when = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern(
            "yyyy-MM-dd HH.mm.ss", Locale.ROOT));
      File kept = new File(file.getParentFile(), stem + " (kept " + when + ").txt");
      for (int i = 2; kept.exists() && i < 100; i++) {
         kept = new File(file.getParentFile(), stem + " (kept " + when + " " + i + ").txt");
      }
      Files.move(file.toPath(), kept.toPath());                        // never over another file
      ProjectPreview.log("couldn't read " + file + ", so it was kept as " + kept.getName()
            + " before saving", null);
   }
}
