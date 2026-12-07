package io.github.josepi909.projectbrowser;

import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Copy Notes, Tasks and Artwork, then Paste them into another version, from a row's right-click menu
 * (dev.30: "duplicate the copy paste function we have in project preview in browser - add to the file right
 * click menu"). Project Preview keeps the three beside each project under its name ("<name>.notes.txt",
 * "<name>.tasks.txt", "<name>.artwork.png|jpg|jpeg"), so a version saved under a new name starts with none.
 *
 * Here it is done on those files, by Project Preview's own rules (its Carry, Notes, Tasks and Artwork):
 * pasted after what the other version has already, nothing replaced.
 *  - notes: after the note's last line, a blank line between; not when the note would grow past what Project
 *    Preview reads back (MAX_BYTES), nor into a note that can't be read (too big).
 *  - tasks: done or not as they were, pinned ones under the pinned ones there, the others at the bottom, as
 *    many as a list takes (MAX_TASKS). The file is written in Project Preview's form ("- [ ] ", "- [x] ",
 *    "- [!] " pinned), as it writes it itself at the next change.
 *  - artwork: the image the version copied from shows becomes the other's own only when that one has none of
 *    its own: over a folder's shared image only when the copied one was the first version's own, and never
 *    the image it shows already. No image is ever deleted.
 * Each file is written beside its final place and moved there in one step.
 *
 * Between the two mods ("copy paste might not work between mods"): mods can't call each other, but both run
 * in Bitwig's one Java and see its system properties. The project copied from is kept there as a path
 * (SHARED), by either mod; a Paste in the other reads that project's files.
 */
final class Carry {
   private Carry() {
   }

   /** The same name in Project Preview's Carry. */
   static final String SHARED = "io.github.josepi909.carry.from";
   /**
    * dev.36: when the copy was made (ms since 1970), beside the path: Project Preview's worker reads it to
    * know a copy made here is newer than what it holds of its own (a second copy of the same project had the
    * same path, and was passed by). Nothing else of the two mods' exchange changes.
    */
   static final String SHARED_AT = "io.github.josepi909.carry.at";

   static final long MAX_BYTES = 1 << 20;                               // Project Preview's Notes.MAX_BYTES
   static final int MAX_TASKS = 300;                                    // Project Preview's Tasks.MAX_TASKS

   static final String COPY = "Copy Notes, Tasks and Artwork";

   /** What a paste did, for the log and the tests. */
   record Done(boolean notes, int tasks, File artwork, String left) {
      boolean anything() {
         return notes || tasks > 0 || artwork != null;
      }
   }

   /** One task, as Project Preview's Tasks.Task. */
   record Task(boolean done, String text, boolean pinned) {
   }

   /** The version copied from (here or in Project Preview), or null: none yet, or not a project's path. */
   static File copied() {
      try {
         String path = System.getProperty(SHARED);
         if (path == null || path.isBlank() || !path.toLowerCase(Locale.ROOT).endsWith(".bwproject")) {
            return null;
         }
         return new File(path);
      } catch (Throwable t) {
         return null;
      }
   }

   static void copy(File version) {
      try {
         System.setProperty(SHARED, version.getPath());
         System.setProperty(SHARED_AT, String.valueOf(System.currentTimeMillis()));   // dev.36: after the path
         ProjectBrowser.log("notes, tasks and artwork copied from " + version.getName(), null);
      } catch (Throwable t) {
         ProjectBrowser.once("copying notes, tasks and artwork", t);
      }
   }

   /** "Paste Notes, Tasks and Artwork from “name”". */
   static String pasteLabel(File from) {
      return "Paste Notes, Tasks and Artwork from “" + Library.stem(from.getName()) + "”";
   }

   static File notesFile(File version) {
      return new File(version.getParentFile(), Library.stem(version.getName()) + ".notes.txt");
   }

   static File tasksFile(File version) {
      return new File(version.getParentFile(), Library.stem(version.getName()) + ".tasks.txt");
   }

   /** The first version's notes, tasks and artwork added to the second's (off the UI thread). Never throws. */
   static Done paste(File from, File to) {
      boolean notes = false;
      int tasks = 0;
      File artwork = null;
      StringBuilder left = new StringBuilder();
      try {
         if (from == null || to == null || !from.isFile() || !to.isFile()) {
            return new Done(false, 0, null, "the project copied from, or the one to paste into, isn't there");
         }
         if (same(from, to)) {
            return new Done(false, 0, null, "the same project");
         }
         try {
            String more = read(notesFile(from));
            if (more != null && !more.isBlank()) {
               String now = read(notesFile(to));
               String joined = now == null ? null : joinNotes(now, more);
               if (joined == null) {
                  left.append("notes not pasted (the note there can't be read, or would be too long); ");
               } else {
                  write(notesFile(to), joined);
                  notes = true;
               }
            }
         } catch (Throwable t) {
            left.append("notes not pasted (").append(t).append("); ");
         }
         try {
            String more = read(tasksFile(from));
            List<Task> add = more == null ? List.of() : parse(more);
            if (!add.isEmpty()) {
               String now = read(tasksFile(to));
               if (now == null) {
                  left.append("tasks not pasted (the list there can't be read); ");
               } else {
                  List<Task> list = parse(now);
                  tasks = append(list, add);
                  String text = format(list);
                  if (tasks > 0 && text.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES) {
                     write(tasksFile(to), text);
                  } else {
                     tasks = 0;
                     left.append("tasks not pasted (the list there is full); ");
                  }
               }
            }
         } catch (Throwable t) {
            tasks = 0;
            left.append("tasks not pasted (").append(t).append("); ");
         }
         try {
            File image = artwork(from);
            if (image != null) {
               File there = artwork(to);
               boolean wanted = !image.equals(there) && (there == null || (!own(there, to) && own(image, from)));
               if (!wanted) {
                  left.append("artwork not pasted (it has its own, or shows that one already); ");
               } else if (!isImage(image)) {
                  left.append("artwork not pasted (not an image that can be read); ");
               } else {
                  String name = image.getName().toLowerCase(Locale.ROOT);
                  File target = new File(to.getParentFile(),
                        Library.stem(to.getName()) + ".artwork." + name.substring(name.lastIndexOf('.') + 1));
                  File passing = new File(to.getParentFile(), "." + target.getName() + ".saving");
                  Files.copy(image.toPath(), passing.toPath(), StandardCopyOption.REPLACE_EXISTING);
                  move(passing, target);
                  artwork = target;
               }
            }
         } catch (Throwable t) {
            artwork = null;
            left.append("artwork not pasted (").append(t).append("); ");
         }
      } catch (Throwable t) {
         left.append(t);
      }
      return new Done(notes, tasks, artwork, left.toString().strip());
   }

   private static boolean same(File a, File b) {
      try {
         return a.getCanonicalFile().equals(b.getCanonicalFile());
      } catch (IOException e) {
         return a.equals(b);
      }
   }

   // ------------------------------------------------------------------ notes

   /**
    * The note with more after its last line, a blank line between (Project Preview's NotesEditor.append);
    * null when it would be longer than a note is read back.
    */
   static String joinNotes(String now, String more) {
      String gap = now.isBlank() ? "" : now.endsWith("\n\n") ? "" : now.endsWith("\n") ? "\n" : "\n\n";
      String joined = now.isBlank() ? more : now + gap + more;
      return joined.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES ? null : joined;
   }

   // ------------------------------------------------------------------ tasks

   /** Project Preview's Tasks.parse. */
   static List<Task> parse(String text) {
      List<Task> tasks = new ArrayList<>();
      for (String raw : text.lines().toList()) {
         String line = raw.strip();
         if (line.isEmpty()) {
            continue;
         }
         boolean done = false;
         boolean pinned = false;
         if (line.length() >= 5 && (line.charAt(0) == '-' || line.charAt(0) == '*') && line.charAt(1) == ' '
               && line.charAt(2) == '[' && line.charAt(4) == ']') {
            char mark = line.charAt(3);
            done = mark == 'x' || mark == 'X';
            pinned = mark == '!';
            line = line.substring(5).strip();
         } else if (line.startsWith("- ") || line.startsWith("* ")) {
            line = line.substring(2).strip();
         }
         if (!line.isEmpty()) {
            tasks.add(new Task(done, line, pinned));
         }
      }
      return tasks;
   }

   /** Project Preview's Tasks.format. */
   static String format(List<Task> tasks) {
      StringBuilder text = new StringBuilder();
      for (Task task : tasks) {
         text.append(task.pinned() ? "- [!] " : task.done() ? "- [x] " : "- [ ] ").append(task.text()).append('\n');
      }
      return text.toString();
   }

   /** Project Preview's TasksCard.append: how many were added. */
   static int append(List<Task> tasks, List<Task> more) {
      int added = 0;
      for (Task task : more) {
         if (tasks.size() >= MAX_TASKS) {
            break;
         }
         if (task.pinned()) {
            int top = 0;
            while (top < tasks.size() && tasks.get(top).pinned()) {
               top++;
            }
            tasks.add(top, task);
         } else {
            tasks.add(task);
         }
         added++;
      }
      return added;
   }

   // ------------------------------------------------------------------ artwork

   /** The image Project Preview shows for a version (its Artwork.find): its own, then its folder's; or null. */
   static File artwork(File version) {
      File folder = version.getParentFile();
      String[] names = folder == null ? null : folder.list();
      if (names == null) {
         return null;
      }
      Map<String, String> byName = new HashMap<>();
      for (String n : names) {
         byName.put(n.toLowerCase(Locale.ROOT), n);
      }
      String own = Library.stem(version.getName()).toLowerCase(Locale.ROOT) + ".artwork.";
      for (String extension : Library.IMAGE_EXTENSIONS) {
         File f = named(folder, byName.get(own + extension));
         if (f != null) {
            return f;
         }
      }
      for (String base : new String[] {"artwork", "cover", "folder"}) {
         for (String extension : Library.IMAGE_EXTENSIONS) {
            File f = named(folder, byName.get(base + "." + extension));
            if (f != null) {
               return f;
            }
         }
      }
      return null;
   }

   private static File named(File folder, String name) {
      if (name == null) {
         return null;
      }
      File f = new File(folder, name);
      return f.isFile() ? f : null;
   }

   /** Whether the image is the version's own artwork (not its folder's shared one). */
   static boolean own(File image, File version) {
      return image.getName().toLowerCase(Locale.ROOT)
            .startsWith(Library.stem(version.getName()).toLowerCase(Locale.ROOT) + ".artwork.");
   }

   /** Whether Java reads the file as an image (its first bytes looked at; nothing decoded). */
   private static boolean isImage(File file) {
      try (ImageInputStream in = ImageIO.createImageInputStream(file)) {
         return in != null && ImageIO.getImageReaders(in).hasNext();
      } catch (Throwable t) {
         return false;
      }
   }

   // ------------------------------------------------------------------ files

   /** A text file beside a version: "" for none, null when it can't be read (bigger than a note is, or held). */
   static String read(File file) {
      try {
         if (!file.isFile()) {
            return "";
         }
         if (file.length() > MAX_BYTES) {
            return null;
         }
         return decode(Files.readAllBytes(file.toPath()));
      } catch (Throwable t) {
         return null;
      }
   }

   /** Project Preview's Notes.decode: UTF-8 with or without its mark, UTF-16 with its mark, else Windows' own. */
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

   /** Written beside its place, then moved there in one step (as Project Preview writes them). */
   private static void write(File file, String text) throws IOException {
      File folder = file.getParentFile();
      if (folder == null || !folder.isDirectory()) {
         throw new IOException("the project's folder isn't there");
      }
      File passing = new File(folder, "." + file.getName() + ".saving");
      Files.write(passing.toPath(), text.getBytes(StandardCharsets.UTF_8));
      move(passing, file);
   }

   private static void move(File passing, File target) throws IOException {
      try {
         Files.move(passing.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException atomicRefused) {
         Files.move(passing.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
      }
   }
}
