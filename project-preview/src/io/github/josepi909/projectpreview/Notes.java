package io.github.josepi909.projectpreview;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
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
   private static final long MAX_BYTES = 1 << 20;      // a note larger than this isn't read (it isn't a note)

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
         Runtime.getRuntime().addShutdownHook(new Thread(Notes::flush, "Project preview notes at exit"));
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

   /** A text file beside a project (its note, its tasks), "" for none; what is waiting to be written, if anything is. */
   static String readFile(File file) {
      synchronized (PENDING) {
         Pending pending = PENDING.get(file);
         if (pending != null) {
            return pending.text;
         }
      }
      try {
         if (!file.isFile() || file.length() > MAX_BYTES) {
            return "";
         }
         return Files.readString(file.toPath(), StandardCharsets.UTF_8);
      } catch (Throwable t) {
         ProjectPreview.once("reading a note", t);
         return "";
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
      if (text.strip().isEmpty()) {
         Files.deleteIfExists(file.toPath());                          // an emptied note: no file
         return;
      }
      File folder = file.getParentFile();
      if (folder == null || !folder.isDirectory()) {
         throw new IOException("the project's folder isn't there");
      }
      File temporary = new File(folder, "." + file.getName() + ".saving");
      Files.writeString(temporary.toPath(), text, StandardCharsets.UTF_8);
      try {
         Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING,
               StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException atomicFailed) {
         Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
      }
   }
}
