package io.github.josepi909.projectpreview;

import bml.api.Settings;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Where the MASTER RECORDINGS card finds its takes (0.2.0-dev.7: "specify additional master recordings
 * folders, and provide a way to switch the list of sources ... add folder, and then list the folders and
 * show/hide files from each, multiple selections permitted"): the project's own master-recordings folder,
 * and any number of other folders, added in the gear's panel or the card's right-click menu. Each is shown
 * or not, as is the project's own, and the card lists the shown ones' audio files in groups, a folder after
 * another.
 *
 * The other folders are each project's own list (0.2.0-dev.11: "lets make the secondary recordings folder,
 * per project"; until then one list for every project, in the mod's settings: those keys, takes.folders,
 * takes.unshown and takes.own, are left as they are and no longer read). A project's list is kept in a
 * small text file in its folder, "master-recordings-folders.txt" (his choice: "File in the project
 * folder"), beside its master-recordings folder: it moves with the project, and every version saved in the
 * folder shares it, as they share the takes. A folder a line; "hidden: " before one that isn't shown;
 * "hidden: this project" when the project's own takes aren't. No file while there is nothing to keep.
 * Written through Notes' text files (after a short pause, and as Bitwig quits).
 *
 * Where the project's new takes are recorded (0.2.0-dev.24: "recorder should be able to set destination path
 * of recording, on a per project basis. defaulting to bitwig"; set in the gear's panel, his choice "A") is
 * kept in the same file, as a line "record to: " and the folder: none, Bitwig's own master-recordings. That
 * folder's takes are listed with the others', whether or not it is on the list (unless it is on it, hidden).
 *
 * 0.2.1-dev.1 (see RecordAll): with "Override default project recorder location" on, a project with no
 * "record to: " line records to that folder (or its own folder in it), and that place's takes are listed for
 * every project. "record to: this project" keeps a project on Bitwig's own master-recordings while the
 * override is on (no line at all while it is off). Project Browser and Project Portfolio read these lines too.
 *
 * The starred takes of the other folders stay in the mod's settings (their files' paths: the mod writes no
 * file into a folder that isn't a project's). Changed on the UI and files threads, read on any: each list
 * is replaced whole.
 */
final class Sources {
   private static final String STARS = "takes.stars";
   private static final String FILE = "master-recordings-folders.txt";
   private static final String HIDDEN = "hidden: ";
   private static final String OWN = "this project";
   private static final String RECORD_TO = "record to: ";
   private static final String HEAD = "# Project Preview: other folders of recordings shown for this project. A folder a line.";
   private static final int KEPT = 300;                                // lists held in memory (the last looked at)

   private Sources() {
   }

   /** A project folder's list: the other folders, which of them aren't shown, whether its own takes are. */
   private record Listed(List<String> folders, Set<String> unshown, boolean own, String recordTo) {
   }

   private static final Listed NONE = new Listed(List.of(), Set.of(), true, null);

   /** Each list read so far, by its file: read once (off the UI thread, as a project is read), then held. */
   private static final java.util.Map<File, Listed> LISTS = java.util.Collections.synchronizedMap(
         new java.util.LinkedHashMap<>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(java.util.Map.Entry<File, Listed> eldest) {
               return size() > KEPT;
            }
         });

   private static volatile Set<String> stars;                          // null: not read yet
   private static volatile int version;                                // counts the changes: the cards look again

   private static List<String> lines(String key) {
      List<String> read = new ArrayList<>();
      try {
         Settings kept = Fold.store();
         String all = kept == null ? "" : kept.get(key, "");
         for (String line : all.split("\n")) {
            if (!line.isBlank() && !read.contains(line.strip())) {
               read.add(line.strip());
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("reading the starred takes of other folders", t);
      }
      return read;
   }

   private static void keep(String key, java.util.Collection<String> lines) {
      try {
         Settings kept = Fold.store();
         if (kept != null) {
            if (lines.isEmpty()) {
               kept.remove(key);
            } else {
               kept.put(key, String.join("\n", lines));
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("keeping the starred takes of other folders", t);
      }
   }

   private static synchronized void read() {
      if (stars == null) {
         stars = new LinkedHashSet<>(lines(STARS));
      }
   }

   /** The file a project's list is kept in: in the project's folder (null for no project, or no folder). */
   static File fileFor(File project) {
      File folder = project == null ? null : project.getAbsoluteFile().getParentFile();
      return folder == null ? null : new File(folder, FILE);
   }

   /**
    * What a project folder's list is held under in LISTS (0.2.0-dev.42): its file's path, absolute and with
    * every "." and ".." taken out, as written (the disk isn't asked). One key for the gear's panel, which
    * knows a project by its file as the Dashboard's list gives it, and for the recorder, which knows the
    * open project by its folder: until then each held the list under the path as it had it, and the two
    * could differ. (Two spellings of one folder that only the disk can tell are one, a link or another
    * case, are still two keys.)
    */
   private static File key(File project) {
      File file = fileFor(project);
      if (file == null) {
         return null;
      }
      try {
         return file.toPath().normalize().toFile();
      } catch (Throwable t) {                                          // a path Java can't take apart: as it is
         return file;
      }
   }

   /** The project's list, as kept (or as it waits to be written); nothing listed and its own shown without a file. */
   private static Listed listed(File project) {
      File file = fileFor(project);
      File key = key(project);
      if (file == null || key == null) {
         return NONE;
      }
      Listed held = LISTS.get(key);
      if (held != null) {
         return held;
      }
      Listed read = NONE;
      try {
         List<String> folders = new ArrayList<>();
         Set<String> unshown = new LinkedHashSet<>();
         boolean own = true;
         String recordTo = null;
         for (String raw : Notes.readFile(file).split("\n")) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) {
               continue;
            }
            if (line.regionMatches(true, 0, RECORD_TO, 0, RECORD_TO.length())) {
               String to = line.substring(RECORD_TO.length()).strip();
               recordTo = to.isEmpty() ? null : to;                    // the last such line counts
               continue;
            }
            boolean hidden = line.regionMatches(true, 0, HIDDEN, 0, HIDDEN.length());
            String path = hidden ? line.substring(HIDDEN.length()).strip() : line;
            if (hidden && path.equalsIgnoreCase(OWN)) {
               own = false;
            } else if (!path.isEmpty() && !folders.contains(path)) {
               folders.add(path);
               if (hidden) {
                  unshown.add(path);
               }
            }
         }
         if (!folders.isEmpty() || !own || recordTo != null) {
            read = new Listed(List.copyOf(folders), Set.copyOf(unshown), own, recordTo);
         }
      } catch (Throwable t) {
         ProjectPreview.once("reading a project's recordings folders", t);
      }
      LISTS.put(key, read);
      return read;
   }

   /** The project's list as it now is: held, and written to its file after the pause (no file for nothing). */
   private static void keep(File project, Listed now) {
      File file = fileFor(project);
      File key = key(project);
      if (file == null || key == null) {
         return;
      }
      LISTS.put(key, now);
      version++;
      try {
         StringBuilder text = new StringBuilder();
         if (!now.folders().isEmpty() || !now.own() || now.recordTo() != null) {
            text.append(HEAD).append('\n');
            if (now.recordTo() != null) {
               text.append(RECORD_TO).append(now.recordTo()).append('\n');
            }
            if (!now.own()) {
               text.append(HIDDEN).append(OWN).append('\n');
            }
            for (String path : now.folders()) {
               text.append(now.unshown().contains(path) ? HIDDEN : "").append(path).append('\n');
            }
         }
         Notes.laterFile(file, text.toString());
      } catch (Throwable t) {
         ProjectPreview.once("keeping a project's recordings folders", t);
      }
   }

   /** Counts the changes to the folders and to what is shown. */
   static int version() {
      return version;
   }

   /** Something every project's list depends on changed (RecordAll): the cards look again. */
   static void changed() {
      version++;
   }

   /** The project's other folders, in the order they were added. */
   static List<File> folders(File project) {
      List<File> all = new ArrayList<>();
      for (String path : listed(project).folders()) {
         all.add(new File(path));
      }
      return all;
   }

   /** Whether one of the project's other folders is shown. */
   static boolean shown(File project, File folder) {
      return !listed(project).unshown().contains(folder.getAbsolutePath());
   }

   /** Whether the project's own master recordings are shown. */
   static boolean ownShown(File project) {
      return listed(project).own();
   }

   /** The project's own master-recordings folder. */
   static File own(File project) {
      return new File(project.getParentFile(), "master-recordings");
   }

   /**
    * The folders the card lists for a project, in the card's order: the project's own (if shown), then each
    * of its other folders shown. One of the other folders that is the project's own isn't listed twice.
    */
   static List<File> of(File project) {
      Listed kept = listed(project);
      List<File> list = new ArrayList<>();
      File mine = own(project).getAbsoluteFile();
      if (kept.own()) {
         list.add(mine);
      }
      for (String path : kept.folders()) {
         File folder = new File(path);
         if (!kept.unshown().contains(path) && !folder.equals(mine)) {
            list.add(folder);
         }
      }
      String to = kept.recordTo();                                      // where its takes are recorded: listed too
      if (to != null && !to.equalsIgnoreCase(OWN) && !kept.folders().contains(to)
            && !new File(to).getAbsoluteFile().equals(mine)) {
         list.add(new File(to));
      }
      File all = RecordAll.placeFor(project.getAbsoluteFile().getParentFile());   // 0.2.1-dev.1: the override's
      if (all != null && !all.equals(mine)) {                           // place, for every project while it is on
         boolean listed = false;
         for (File f : list) {
            listed |= f.getAbsoluteFile().equals(all);
         }
         for (String path : kept.folders()) {                           // on the list, hidden: as the list says
            listed |= new File(path).getAbsoluteFile().equals(all);
         }
         if (!listed) {
            list.add(all);
         }
      }
      return list;
   }

   /**
    * Where the project's new takes are recorded; null: Bitwig's own place, its master-recordings folder. The
    * folder picked for the project; else, while the override is on (RecordAll), its place there, unless the
    * project said "This project" (0.2.1-dev.1).
    */
   static File recordTo(File project) {
      if (project == null) {
         return null;
      }
      String to = listed(project).recordTo();
      if (to == null) {
         File all = RecordAll.placeFor(project.getAbsoluteFile().getParentFile());
         return all == null || all.equals(own(project).getAbsoluteFile()) ? null : all;
      }
      if (to.equalsIgnoreCase(OWN)) {
         return null;
      }
      File folder = new File(to);
      return folder.getAbsoluteFile().equals(own(project).getAbsoluteFile()) ? null : folder;
   }

   /**
    * What the project picked under "Record to" (0.2.1-dev.1), as the gear's panel ticks it: null for nothing
    * (the default: the override's folder while it is on, else Bitwig's own), THIS_PROJECT for Bitwig's own
    * kept while the override is on, else the folder.
    */
   static String recordToChoice(File project) {
      return project == null ? null : listed(project).recordTo();
   }

   /** recordToChoice's word for "This project (Bitwig's own folder)", kept while the override is on. */
   static final String THIS_PROJECT = OWN;

   /**
    * "This project (Bitwig's own folder)" ticked (0.2.1-dev.1): while the override is on, kept as
    * "record to: this project", so the project stays on Bitwig's own folder; while it is off, no line (the
    * default is Bitwig's own already).
    */
   static synchronized void recordToOwn(File project) {
      if (project == null || fileFor(project) == null) {
         return;
      }
      Listed kept = listed(project);
      String to = RecordAll.on() ? OWN : null;
      if (!java.util.Objects.equals(to, kept.recordTo())) {
         keep(project, new Listed(kept.folders(), kept.unshown(), kept.own(), to));
         Recorder.checkSoon(fileFor(project).getParentFile());
      }
   }

   /**
    * The same, for a project's folder (the recorder knows the open project by its folder), from the list as
    * it is held only: the disk is never read here (0.2.0-dev.42; the recorder asks on Bitwig's UI thread, as
    * a take starts). Null too while the folder's list isn't held: ask known() first, and prime() it off the
    * UI thread.
    */
   static File recordToIn(File projectFolder) {
      if (!known(projectFolder)) {
         return null;
      }
      return recordTo(new File(projectFolder, FILE));                  // any file in it stands for it; held: no read
   }

   /** Whether a project folder's list is held (read already, or changed here): no disk is read to tell. */
   static boolean known(File projectFolder) {
      try {
         File key = projectFolder == null ? null : key(new File(projectFolder, FILE));
         return key != null && LISTS.get(key) != null;
      } catch (Throwable t) {
         return false;
      }
   }

   /** A project folder's list read, if it isn't held yet. Off the UI thread (it may read the disk). */
   static void prime(File projectFolder) {
      try {
         if (projectFolder != null) {
            listed(new File(projectFolder, FILE));
         }
      } catch (Throwable t) {
         ProjectPreview.once("reading a project's recordings folders ahead of a take", t);
      }
   }

   /** Sets where the project's new takes are recorded; null (or its own folder): Bitwig's own place again. */
   static synchronized void recordTo(File project, File folder) {
      if (project == null || fileFor(project) == null) {
         return;
      }
      Listed kept = listed(project);
      String to = folder == null ? null : folder.getAbsoluteFile().equals(own(project).getAbsoluteFile())
            ? (RecordAll.on() ? OWN : null)                            // 0.2.1: Bitwig's own, kept past the override
            : folder.getAbsolutePath();
      if (!java.util.Objects.equals(to, kept.recordTo())) {
         keep(project, new Listed(kept.folders(), kept.unshown(), kept.own(), to));
         Recorder.checkSoon(fileFor(project).getParentFile());         // dev.42: the folder looked at now, off the
      }                                                                // UI thread, not as the next take starts
   }

   /** Adds a folder to the project's list (shown); false if it is listed already, or is the project's own. */
   static synchronized boolean add(File project, File folder) {
      Listed kept = listed(project);
      String path = folder.getAbsolutePath();
      if (fileFor(project) == null || kept.folders().contains(path) || folder.getAbsoluteFile().equals(own(project).getAbsoluteFile())) {
         return false;
      }
      List<String> folders = new ArrayList<>(kept.folders());
      folders.add(path);
      keep(project, new Listed(List.copyOf(folders), kept.unshown(), kept.own(), kept.recordTo()));
      return true;
   }

   /** Takes a folder off the project's list (its files stay where they are, and its takes' stars). */
   static synchronized void remove(File project, File folder) {
      Listed kept = listed(project);
      String path = folder.getAbsolutePath();
      List<String> folders = new ArrayList<>(kept.folders());
      if (!folders.remove(path)) {
         return;
      }
      Set<String> hidden = new LinkedHashSet<>(kept.unshown());
      hidden.remove(path);
      keep(project, new Listed(List.copyOf(folders), Set.copyOf(hidden), kept.own(), kept.recordTo()));
   }

   /** Shows one of the project's other folders' takes, or not. */
   static synchronized void show(File project, File folder, boolean show) {
      Listed kept = listed(project);
      String path = folder.getAbsolutePath();
      Set<String> hidden = new LinkedHashSet<>(kept.unshown());
      if (kept.folders().contains(path) && (show ? hidden.remove(path) : hidden.add(path))) {
         keep(project, new Listed(kept.folders(), Set.copyOf(hidden), kept.own(), kept.recordTo()));
      }
   }

   /** Shows the project's own master recordings, or not. */
   static synchronized void ownShown(File project, boolean show) {
      Listed kept = listed(project);
      if (kept.own() != show) {
         keep(project, new Listed(kept.folders(), kept.unshown(), show, kept.recordTo()));
      }
   }

   /** Whether a take of one of the other folders is starred. */
   static boolean starred(File take) {
      read();
      return stars.contains(take.getAbsolutePath());
   }

   /** Stars a take of one of the other folders, or unstars it. */
   static synchronized void star(File take, boolean on) {
      read();
      Set<String> starred = new LinkedHashSet<>(stars);
      String path = take.getAbsolutePath();
      if (on ? starred.add(path) : starred.remove(path)) {
         stars = starred;
         keep(STARS, starred);
      }
   }

   /** A take of one of the other folders was renamed: its star, if it had one, goes with it. */
   static synchronized void renamed(File old, File target) {
      read();
      if (stars.contains(old.getAbsolutePath())) {
         Set<String> starred = new LinkedHashSet<>(stars);
         starred.remove(old.getAbsolutePath());
         starred.add(target.getAbsolutePath());
         stars = starred;
         keep(STARS, starred);
      }
   }
}
