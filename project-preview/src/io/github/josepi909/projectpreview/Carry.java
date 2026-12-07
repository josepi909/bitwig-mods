package io.github.josepi909.projectpreview;

import bitwig.obf.dKW;                                                  // a right-click menu, as it is made

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Copy Notes, Tasks and Artwork, then Paste them into another project, from the right-click menus of the
 * notes and tasks cards: a new version of a song (saved under a new name) starts with none of its own, as
 * they are kept beside each project under its name (<name>.notes.txt, <name>.tasks.txt,
 * <name>.artwork.jpg). Pick the project to paste into in the Dashboard's list, as any project is picked. The
 * copy is the cards' notes and tasks as they were when copied (a task being changed in place is saved
 * first) and the artwork file the project showed, kept while Bitwig runs, until copied again. Pasted after
 * what the other project has already: nothing is replaced. The notes and tasks through the cards, so they
 * show at once and are saved their own way (the notes as typing is, the tasks as adding is); the artwork
 * as an image chosen for it is (Artwork.use), only when the project has none of its own, and not a folder's
 * shared image to a project that shows it already.
 */
final class Carry {
   private Carry() {
   }

   private static File copiedFrom;                                      // the project copied from (null: none yet)
   private static String copiedNotes = "";
   private static List<Tasks.Task> copiedTasks = List.of();
   private static File copiedArtwork;                                   // the image the project showed (null: none)

   /**
    * The project last copied from, as a path, where Project Browser reads it and writes its own (0.2.0-dev.22:
    * "copy paste might not work between mods"; mods can't call each other, but both run in Bitwig's one Java
    * and see its system properties). A copy made there is pasted here from that project's files.
    */
   static final String SHARED = "io.github.josepi909.carry.from";

   /**
    * When that copy was made, in milliseconds (System.currentTimeMillis(), as text), beside SHARED
    * (0.2.0-dev.42): each mod sets it with every copy of its own. The path alone couldn't tell a second copy
    * of the same project, made in Project Browser after one made here, from the one made here: Paste then
    * used the notes and tasks as they were at the first copy.
    */
   static final String SHARED_AT = "io.github.josepi909.carry.at";

   private static long copiedAt;                                        // when the copy here was made (0: none yet)

   /** The time in SHARED_AT, or 0 when there is none (a Project Browser that doesn't set it yet). */
   private static long sharedAt() {
      try {
         String at = System.getProperty(SHARED_AT);
         return at == null || at.isBlank() ? 0 : Long.parseLong(at.strip());
      } catch (Throwable t) {
         return 0;
      }
   }

   /**
    * The project copied from in Project Browser since the last copy here, or null: another project than the
    * one copied here, or (0.2.0-dev.42) the same one, copied there later than here (by SHARED_AT): its files
    * on the disk are then newer than what was kept here.
    */
   private static File copiedElsewhere() {
      try {
         String path = System.getProperty(SHARED);
         if (path == null || path.isBlank() || !path.toLowerCase(Locale.ROOT).endsWith(".bwproject")) {
            return null;
         }
         File shared = new File(path);
         if (!shared.equals(copiedFrom)) {
            return shared;
         }
         return sharedAt() > copiedAt ? shared : null;
      } catch (Throwable t) {
         return null;
      }
   }

   /** A project's name as the list shows it: its file name without ".bwproject". */
   static String name(File project) {
      String name = project.getName();
      return name.toLowerCase(Locale.ROOT).endsWith(".bwproject")
            ? name.substring(0, name.length() - ".bwproject".length()) : name;
   }

   /** The notes and tasks cards shown together for one project: what Copy takes and where Paste puts it. */
   static final class Pair {
      private final Supplier<File> project;
      NotesEditor notes;                                                // set as each card is made (null: none)
      TasksCard tasks;
      Runnable artworkChanged;                                          // the artwork shown again (on the UI thread)

      Pair(Supplier<File> project) {
         this.project = project;
      }

      /** Copy Notes and Tasks, and Paste Notes and Tasks from "…" when another project's were copied. */
      void items(dKW menu) {
         try {
            File here = project.get();
            if (here == null) {
               return;                                                 // not saved yet: no files to copy or paste
            }
            menu.cfM("Copy Notes, Tasks and Artwork", () -> copy(here));
            File elsewhere = copiedElsewhere();
            if (elsewhere != null) {                                   // copied in Project Browser: from its files
               if (!elsewhere.equals(here)) {
                  menu.cfM("Paste Notes, Tasks and Artwork from \u201C" + name(elsewhere) + "\u201D",
                        () -> pasteFrom(elsewhere, here));
               }
               return;
            }
            File from = copiedFrom;
            if (from != null && !from.equals(here)
                  && (!copiedNotes.isBlank() || !copiedTasks.isEmpty() || copiedArtwork != null)) {
               menu.cfM("Paste Notes, Tasks and Artwork from \u201C" + name(from) + "\u201D", () -> paste(here));
            }
         } catch (Throwable t) {
            ProjectPreview.once("the copy and paste items", t);
         }
      }

      private void copy(File here) {
         try {
            String text = notes == null ? "" : notes.text();
            List<Tasks.Task> list = tasks == null ? List.of() : tasks.snapshot();
            copiedFrom = here;
            copiedAt = System.currentTimeMillis();
            try {
               System.setProperty(SHARED, here.getPath());             // Project Browser's Paste reads its files
               System.setProperty(SHARED_AT, Long.toString(copiedAt)); // dev.42: and when (see SHARED_AT)
            } catch (Throwable t) {
               ProjectPreview.once("telling the project copied from", t);
            }
            copiedNotes = text == null ? "" : text;
            copiedTasks = List.copyOf(list);
            copiedArtwork = null;
            ProjectPreview.background(() -> {                          // its folder looked at off the UI thread
               File image = Artwork.find(here);
               ProjectPreview.ui(() -> {
                  if (here.equals(copiedFrom)) {                       // not copied from another since
                     copiedArtwork = image;
                  }
               });
            });
            Panel.note("notes and tasks copied (" + copiedNotes.length() + " characters, " + copiedTasks.size()
                  + " tasks)");
         } catch (Throwable t) {
            ProjectPreview.once("copying notes and tasks", t);
         }
      }

      /** A copy made in Project Browser: the other project's notes, tasks and artwork read from its files. */
      private void pasteFrom(File from, File here) {
         try {
            Runnable shown = artworkChanged;
            ProjectPreview.background(() -> {
               try {
                  if (!from.isFile()) {
                     Panel.note("nothing pasted: the project copied from isn't there any more");
                     return;
                  }
                  String text = Notes.read(from);
                  List<Tasks.Task> list = Tasks.parse(Tasks.text(from));
                  File image = Artwork.find(from);
                  ProjectPreview.ui(() -> {
                     try {
                        if (!here.equals(project.get())) {
                           return;                                     // the cards were made again meanwhile
                        }
                        if (notes != null && !text.isBlank() && !notes.append(text)) {
                           Panel.note("notes not pasted: the project's notes would be longer than a note is read back");
                        }
                        if (tasks != null && !list.isEmpty()) {
                           tasks.append(new ArrayList<>(list));
                        }
                        if (image != null) {
                           ProjectPreview.background(() -> pasteArtwork(image, from, here, shown));
                        }
                        Panel.note("notes and tasks pasted from the other project's files (" + text.length()
                              + " characters, " + list.size() + " tasks)");
                     } catch (Throwable t) {
                        ProjectPreview.once("pasting notes and tasks from files", t);
                     }
                  });
               } catch (Throwable t) {
                  ProjectPreview.once("reading the notes and tasks to paste", t);
               }
            });
         } catch (Throwable t) {
            ProjectPreview.once("pasting notes and tasks from another project's files", t);
         }
      }

      private void paste(File here) {
         try {
            if (!here.equals(project.get())) {
               return;                                                 // the cards were made again meanwhile
            }
            if (notes != null && !copiedNotes.isBlank() && !notes.append(copiedNotes)) {
               Panel.note("notes not pasted: the project's notes would be longer than a note is read back");
            }
            if (tasks != null && !copiedTasks.isEmpty()) {
               tasks.append(new ArrayList<>(copiedTasks));
            }
            File image = copiedArtwork;
            File from = copiedFrom;
            if (image != null && from != null) {
               Runnable shown = artworkChanged;
               ProjectPreview.background(() -> pasteArtwork(image, from, here, shown));
            }
            Panel.note("notes and tasks pasted (" + copiedNotes.length() + " characters, " + copiedTasks.size()
                  + " tasks)");
         } catch (Throwable t) {
            ProjectPreview.once("pasting notes and tasks", t);
         }
      }

      /**
       * The artwork copied becomes the project's own (off the UI thread), when it has none of its own: over a
       * folder's shared image only when the copied one was the other project's own, and never the image it
       * shows already.
       */
      private static void pasteArtwork(File image, File from, File here, Runnable shown) {
         try {
            File there = Artwork.find(here);
            boolean wanted = !image.equals(there)
                  && (there == null || (!Artwork.isOwn(there, here) && Artwork.isOwn(image, from)));
            if (!wanted) {
               Panel.note("artwork not pasted (the project has its own, or shows that one already)");
               return;
            }
            if (Artwork.use(image, here) && shown != null) {
               ProjectPreview.ui(shown);
            }
         } catch (Throwable t) {
            ProjectPreview.log("couldn't paste the artwork " + image + " to " + here, t);
         }
      }
   }
}
