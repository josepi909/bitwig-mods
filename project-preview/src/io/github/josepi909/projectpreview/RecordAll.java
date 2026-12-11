package io.github.josepi909.projectpreview;

import bml.api.Settings;

import java.io.File;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "Override default project recorder location (this applies to all projects)" (0.2.1-dev.1: "we need to have
 * an override option for the default master recordings location, currently BW folder, but need to be able to
 * set alternative that applys to all projects"; "create options for subfodlers on off"): one folder, picked
 * in the gear's panel, that every project records its new takes to instead of Bitwig's master-recordings
 * folder, unless the project picked its own Record-to folder (or "This project") in the same panel.
 *
 * - "A folder for each project" (on at first): a take goes in a folder named after the project's folder,
 *   inside the one picked ("Masters/My Song/My Song - 2026-12-11 16.30.00.wav"), made as the first take
 *   starts. Off: every project's takes are side by side in the one picked; a take is the project's when its
 *   name is the project folder's name and the recorder's date ("My Song - 2026-12-11 16.30.00.wav"), so the
 *   recorder's take is given that name as it starts, and a take renamed later is no longer listed.
 * - The folder's takes are listed for every project (Sources.of) while the override is on, whatever the
 *   project records to now: what was recorded there is the project's.
 *
 * Kept in the mod's settings: record.all.on ("true"), record.all.folder (its path), record.all.subfolders
 * ("false" when off). Project Browser and Project Portfolio read the same three from this mod's
 * settings.properties (their RecordAll), so their "Has recordings" and playlist find the takes too: keep the
 * keys and these rules as they are, or change all three mods together.
 *
 * Reading is a lookup in memory (BML's Settings), safe on any thread, the UI thread too.
 */
final class RecordAll {
   static final String ON = "record.all.on";
   static final String FOLDER = "record.all.folder";
   static final String SUBFOLDERS = "record.all.subfolders";

   /** The recorder's date at a take's name's end: " - 2026-12-11 16.30.00.wav" (Recordings.STAMP's). */
   private static final Pattern STAMP = Pattern.compile(
         " - (\\d{4})-(\\d{2})-(\\d{2}) (\\d{2})\\.(\\d{2})\\.(\\d{2})\\.[A-Za-z0-9]+$", Pattern.CASE_INSENSITIVE);

   private RecordAll() {
   }

   private static String get(String key) {
      try {
         Settings kept = Fold.store();
         return kept == null ? null : kept.get(key, null);
      } catch (Throwable t) {
         ProjectPreview.once("reading the override of the recorder's folder", t);
         return null;
      }
   }

   private static void put(String key, String value) {
      try {
         Settings kept = Fold.store();
         if (kept != null) {
            if (value == null) {
               kept.remove(key);
            } else {
               kept.put(key, value);
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("keeping the override of the recorder's folder", t);
      }
      Sources.changed();                                               // the cards look again
   }

   /** Whether the box is ticked (a folder may not be picked yet: see folder()). */
   static boolean ticked() {
      return "true".equalsIgnoreCase(get(ON));
   }

   /** The folder picked, ticked or not; null if none was. */
   static File chosen() {
      String path = get(FOLDER);
      return path == null || path.isBlank() ? null : new File(path.strip());
   }

   /** The folder every project records to: the one picked while the box is ticked; null otherwise. */
   static File folder() {
      return ticked() ? chosen() : null;
   }

   /** Whether the override is in use: ticked, with a folder picked. */
   static boolean on() {
      return folder() != null;
   }

   /** "A folder for each project": on unless unticked. */
   static boolean subfolders() {
      return !"false".equalsIgnoreCase(get(SUBFOLDERS));
   }

   static void ticked(boolean on) {
      put(ON, on ? "true" : null);
   }

   static void chosen(File folder) {
      put(FOLDER, folder == null ? null : folder.getAbsolutePath());
   }

   static void subfolders(boolean on) {
      put(SUBFOLDERS, on ? null : "false");
   }

   /**
    * Where a project folder's takes go while the override is on: its own folder inside the one picked, or the
    * one picked itself ("A folder for each project" off). Null while it is off.
    */
   static File placeFor(File projectFolder) {
      File all = folder();
      if (all == null || projectFolder == null) {
         return null;
      }
      String name = projectFolder.getName();
      return subfolders() && !name.isEmpty() ? new File(all, name).getAbsoluteFile() : all.getAbsoluteFile();
   }

   /** Whether a folder is the one picked, holding every project's takes side by side (subfolders off). */
   static boolean shared(File folder) {
      File all = folder();
      return all != null && folder != null && !subfolders()
            && folder.getAbsoluteFile().equals(all.getAbsoluteFile());
   }

   /**
    * Whether a file in the shared folder is one of the project folder's takes: its name is the folder's name
    * and the recorder's date (case ignored). In any other folder every take is the project's.
    */
   static boolean belongs(String name, File folder, File projectFolder) {
      if (!shared(folder)) {
         return true;
      }
      if (name == null || projectFolder == null) {
         return false;
      }
      Matcher m = STAMP.matcher(name);
      return m.find() && name.substring(0, m.start()).strip().equalsIgnoreCase(projectFolder.getName().strip());
   }

   /**
    * The name a new take gets in the shared folder: the recorder's own name ("<project> - date.wav") with the
    * project folder's name before the date, so belongs() finds it; elsewhere, the recorder's name as it is.
    */
   static String takeName(File to, File projectFolder, String bitwigs) {
      try {
         if (!shared(to) || projectFolder == null || bitwigs == null) {
            return bitwigs;
         }
         Matcher m = STAMP.matcher(bitwigs);
         String name = projectFolder.getName().strip();
         if (!m.find() || name.isEmpty()) {
            return bitwigs;
         }
         return name + bitwigs.substring(m.start());
      } catch (Throwable t) {
         ProjectPreview.once("naming a take in the shared recordings folder", t);
         return bitwigs;
      }
   }

   /** The folder's name, for the panel ("Masters"), or its path when it has none. */
   static String label(File folder) {
      if (folder == null) {
         return "";
      }
      String name = folder.getName();
      return name.isEmpty() ? folder.getPath() : name;
   }

   /** For the log: what the override is now. */
   static String describe() {
      File all = folder();
      return all == null ? "off" : all + (subfolders() ? " (a folder for each project)" : " (one folder)");
   }
}
