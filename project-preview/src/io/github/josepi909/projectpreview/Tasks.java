package io.github.josepi909.projectpreview;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A project's tasks: a checklist in "<project name>.tasks.txt" beside its .bwproject, one task per line in
 * Markdown's checklist form ("- [ ] mix the drums", "- [x] bounce the stems"), so the list opens, and can be
 * edited, in any text editor. A line in another form is read as an open task. The last task removed takes
 * the file with it. Written as the notes are (see Notes): after a short pause, in one step.
 */
final class Tasks {
   private Tasks() {
   }

   /** One task: done or not, and what it says (one line). */
   record Task(boolean done, String text) {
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
         if (line.length() >= 5 && (line.charAt(0) == '-' || line.charAt(0) == '*') && line.charAt(1) == ' '
               && line.charAt(2) == '[' && line.charAt(4) == ']') {
            char mark = line.charAt(3);
            done = mark == 'x' || mark == 'X';
            line = line.substring(5).strip();
         } else if (line.startsWith("- ") || line.startsWith("* ")) {
            line = line.substring(2).strip();
         }
         if (!line.isEmpty()) {
            tasks.add(new Task(done, line));
         }
      }
      return tasks;
   }

   static String format(List<Task> tasks) {
      StringBuilder text = new StringBuilder();
      for (Task task : tasks) {
         text.append(task.done() ? "- [x] " : "- [ ] ").append(task.text()).append('\n');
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
