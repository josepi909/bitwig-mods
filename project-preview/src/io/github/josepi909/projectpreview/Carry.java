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
