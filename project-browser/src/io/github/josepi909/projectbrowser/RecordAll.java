package io.github.josepi909.projectbrowser;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Project Preview's "Override default project recorder location (this applies to all projects)" (its
 * RecordAll, 0.2.1-dev.1), read from Project Preview's settings.properties beside this mod's data folder (BML
 * keeps every mod's under one "mods" folder by the mod's id: …/mods/project-browser/library, so
 * …/mods/project-preview/settings.properties). Read only, never written: it is Project Preview's.
 *
 * Its rules, as Project Preview has them: while the box is ticked with a folder picked, every project folder's
 * takes are in its own folder inside the one picked (record.all.subfolders not "false"), or side by side in
 * the one picked, where a take is the project's when its name is the project folder's name and the recorder's
 * date. Keep the keys and rules the same as Project Preview's.
 */
final class RecordAll {
   private static final String PREVIEW = "project-preview";
   private static final Pattern STAMP = Pattern.compile(
         " - (\\d{4})-(\\d{2})-(\\d{2}) (\\d{2})\\.(\\d{2})\\.(\\d{2})\\.[A-Za-z0-9]+$", Pattern.CASE_INSENSITIVE);

   /** The tests' settings file: used instead of Project Preview's when set. */
   static volatile Path testSettings;

   /** The override as read: the folder (null: off) and whether each project has its own folder in it. */
   record State(File folder, boolean subfolders) {
      /** Where a project folder's takes are: null while the override is off. */
      File placeFor(File projectFolder) {
         if (folder == null || projectFolder == null) {
            return null;
         }
         String name = projectFolder.getName();
         return subfolders && !name.isEmpty() ? new File(folder, name).getAbsoluteFile() : folder.getAbsoluteFile();
      }

      /** Whether a folder is the one holding every project's takes side by side. */
      boolean shared(File f) {
         return folder != null && !subfolders && f != null && f.getAbsoluteFile().equals(folder.getAbsoluteFile());
      }

      /** Whether a file name in the shared folder is one of the project folder's takes. */
      boolean belongs(String name, File projectFolder) {
         if (name == null || projectFolder == null) {
            return false;
         }
         Matcher m = STAMP.matcher(name);
         return m.find() && name.substring(0, m.start()).strip().equalsIgnoreCase(projectFolder.getName().strip());
      }
   }

   static final State OFF = new State(null, true);

   private static volatile Object[] last;                              // {file, size, date, State}

   private RecordAll() {
   }

   /** Project Preview's settings file, or null when this mod's data folder isn't known. */
   private static Path settingsFile() {
      if (testSettings != null) {
         return testSettings;
      }
      if (Library.testDir != null) {
         return null;                                                  // the tests: no override unless set
      }
      Path own = Library.dir();                                        // …/mods/project-browser/library
      Path mods = own == null ? null : own.toAbsolutePath().getParent();
      mods = mods == null ? null : mods.getParent();
      return mods == null ? null : mods.resolve(PREVIEW).resolve("settings.properties");
   }

   /** The override as Project Preview keeps it now: read again only when the file's size or date changed. */
   static State read() {
      try {
         Path file = settingsFile();
         if (file == null || !Files.isRegularFile(file)) {
            return OFF;
         }
         long size = Files.size(file);
         long date = Files.getLastModifiedTime(file).toMillis();
         Object[] was = last;
         if (was != null && was[0].equals(file) && (long) was[1] == size && (long) was[2] == date) {
            return (State) was[3];
         }
         Properties p = new Properties();
         p.load(new java.io.StringReader(new String(Files.readAllBytes(file), StandardCharsets.UTF_8)));
         String path = p.getProperty("record.all.folder", "").strip();
         boolean on = "true".equalsIgnoreCase(p.getProperty("record.all.on", "").strip()) && !path.isEmpty();
         boolean subfolders = !"false".equalsIgnoreCase(p.getProperty("record.all.subfolders", "").strip());
         State now = on ? new State(new File(path), subfolders) : OFF;
         last = new Object[] {file, size, date, now};
         return now;
      } catch (Throwable t) {
         ProjectBrowser.once("reading Project Preview's recorder folder override", t);
         return OFF;
      }
   }
}
