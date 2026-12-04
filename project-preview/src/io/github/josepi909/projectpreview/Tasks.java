package io.github.josepi909.projectpreview;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A project's tasks: a checklist in "<project name>.tasks.txt" beside its .bwproject, one task per line in
 * Markdown's checklist form ("- [ ] mix the drums", "- [x] bounce the stems"), so the list opens, and can be
 * edited, in any text editor. A pinned task is "- [!] send the mix" (as some Markdown task lists mark an
 * important one): it stays at the top of the list and isn't ticked. A line in another form is read as an open task. The last task removed takes
 * the file with it. Written as the notes are (see Notes): after a short pause, in one step.
 */
final class Tasks {
   private Tasks() {
   }

   /**
    * Limits, so a list can't grow past what the card shows smoothly (each task is a row of widgets, all made
    * at once) nor its file past what is read back (Notes.MAX_BYTES: a file bigger than that isn't read).
    */
   static final int MAX_TASKS = 300;                // in one list: no task is added past this
   static final int MAX_MADE = 50;                  // made at once from selected notes (Make Task)
   static final int MAX_TEXT = 500;                 // characters in one task

   /** A task's text as kept: on one line, without spaces at its ends, at most MAX_TEXT characters. */
   static String clip(String text) {
      String line = text == null ? "" : text.replace('\n', ' ').replace('\r', ' ').strip();
      if (line.length() <= MAX_TEXT) {
         return line;
      }
      int end = MAX_TEXT;
      if (Character.isHighSurrogate(line.charAt(end - 1))) {
         end--;                                                        // not through an emoji (its file then
      }                                                                // couldn't be saved, until dev.23)
      return line.substring(0, end).strip();
   }

   /** One task: done or not, what it says (one line), and pinned or not (a pinned task is never done). */
   record Task(boolean done, String text, boolean pinned) {
      Task(boolean done, String text) {
         this(done, text, false);
      }
   }

   static File fileFor(File project) {
      String name = project.getName();
      if (name.toLowerCase(Locale.ROOT).endsWith(".bwproject")) {
         name = name.substring(0, name.length() - ".bwproject".length());
      }
      return new File(project.getParentFile(), name + ".tasks.txt");
   }

   /** The file's text as it now is (or is waiting to be written). */
   static String text(File project) {
      return Notes.readFile(fileFor(project));
   }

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

   /**
    * Tasks' texts from text (selected in the notes: Make Task): one per line, without a list's bullet or
    * number ("• ", "- ", "* ", "2. ") or a checklist's box, each on one line; empty lines left out. At most
    * MAX_MADE (the first ones), each clipped to MAX_TEXT.
    */
   static List<String> fromText(String text) {
      List<String> lines = new ArrayList<>();
      if (text == null) {
         return lines;
      }
      for (String raw : (Iterable<String>) text.lines().limit(MAX_MADE * 4L)::iterator) {
         if (lines.size() >= MAX_MADE) {
            break;
         }
         if (raw.length() > MAX_TEXT * 4) {
            raw = raw.substring(0, MAX_TEXT * 4);                      // the regexes below see a bounded line
         }
         String line = raw.strip()
               .replaceFirst("^(?:[\u2022\u00b7\u25aa\u25e6\u2023*\\-\u2013\u2014]+|\\d+[.)])\\s+", "")
               .replaceFirst("^\\[[ xX!]\\]\\s+", "")
               .replaceAll("\\s+", " ")
               .strip();
         if (!line.isEmpty()) {
            lines.add(clip(line));
         }
      }
      return lines;
   }

   static String format(List<Task> tasks) {
      StringBuilder text = new StringBuilder();
      for (Task task : tasks) {
         text.append(task.pinned() ? "- [!] " : task.done() ? "- [x] " : "- [ ] ").append(task.text()).append('\n');
      }
      return text.toString();
   }

   /** The tasks as they now are: written after the pause. Returns the text written. */
   static String save(File project, List<Task> tasks) {
      String text = format(tasks);
      Notes.laterFile(fileFor(project), text);
      return text;
   }
}
