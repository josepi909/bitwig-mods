package io.github.josepi909.projectpreview;

import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dut;                                                  // a one-line text
import bitwig.obf.dve;                                                  // a widget

import java.util.ArrayList;
import java.util.List;

/**
 * The help the gear's panel opens (0.2.0-dev.16: "write a popout help screen to explain master recordings",
 * "lets make a help section somewhere"; his choices: "In the gear's panel", "All sections now"): what each
 * part of the preview does, a tab a part. Only the words and how they are laid out; the pop-out is Gear's.
 *
 * A section is lines: "# " a heading, "- " a bullet, "" a gap, anything else a paragraph. Each is broken
 * between words into lines of WRAP letters at the most, a one-line text each (Bitwig's wrapping label needs
 * a width given by a card; in a menu a one-line text is sure of its size), and every section is filled up to
 * as many lines as the longest has, so the pop-out keeps one size from tab to tab.
 *
 * The master recordings' part follows Bitwig's own user guide ("Master Recording, to Directly Capture
 * Audio"), in other words.
 */
final class Help {
   private Help() {
   }

   static final String[] TABS = {"Recordings", "Notes", "Tasks", "Project", "Views"};

   /**
    * A line's letters, at the most; the pop-out is WIDTH wide (logical px), which holds them. 78 since
    * 0.2.0-dev.42 (64 until then: in his picture the lines ended at about two thirds of the pop-out, "to."
    * alone on a line). Measured in that picture: the fullest lines are 5.0 to 5.2 px a letter, in 464 px of
    * room, so 78 letters are about 400 px and a line of wide letters still fits.
    */
   private static final int WRAP = 78;
   static final long WIDTH = 470;

   private static final String[][] TEXT = {
      {  // Recordings
         "A master recording captures everything you hear from the master track, straight to an audio file."
               + " It doesn't need the transport: record without pressing play, or catch a whole live take"
               + " with its starts and stops.",
         "",
         "# To record",
         "- Open the project. Click Record at the bottom of the box, or Bitwig's round record button beside"
               + " the level meter at the top of the window. Click again to stop.",
         "- Each take is saved in the project's master-recordings folder, with the date and time in its name."
               + " To save a project's takes elsewhere, pick a folder in the gear's panel, under Record to.",
         "- To save every project's takes in one place, tick Override default project recorder location"
               + " under Record to and pick the folder. With A folder for each project ticked, each project gets"
               + " its own folder inside it. A project with its own Record to folder keeps it.",
         "",
         "# In the box",
         "- The play arrow plays a take. Click its name to see its waveform. Click in the waveform to play"
               + " from there.",
         "- The speaker beside the waveform: while it is lit, a click on a take's name plays it too.",
         "- The orange bar left of the waveform is the volume. Click or drag in it to set it.",
         "- The star marks a favourite.",
         "- Right-click a take to rename or delete it. A deleted take goes to the Trash.",
         "- The magnifier opens the takes' folder on your disk.",
         "- An orange dot marks a take from another folder. Add folders in the gear's panel, under"
               + " Recordings from.",
         "- WAV and AIFF takes play through the computer's sound output, not through Bitwig's mixer.",
         "",
         "# To use a take",
         "- In Bitwig, the folder icon beside the record button shows the takes in the Browser. Drag one"
               + " onto a track, the Launcher or a Sampler.",
      },
      {  // Notes
         "A place for anything about the project: where you left off, ideas, settings to remember.",
         "",
         "- Click in the box and type. It is saved a moment after you stop typing.",
         "- Right-click a line for Make Bullet or Remove Bullet.",
         "- Select some lines, right-click and pick Make Task: each line becomes a task.",
         "- The notes are a text file beside the project, named after it and ending in .notes.txt. Any text"
               + " editor opens it.",
      },
      {  // Tasks
         "A checklist of what is still to do on the project.",
         "",
         "- Type a task at the bottom and press Enter, or click the plus.",
         "- Tick a task when it is done. The cross at its right removes it.",
         "- Double-click a task to change its words. Enter, or a click elsewhere, saves it.",
         "- Right-click a task for Pin Task: it stays at the top, with a pin in place of its tick box.",
         "- The bottom of the box counts what is done.",
         "- The tasks are a text file beside the project, named after it and ending in .tasks.txt.",
      },
      {  // Project
         "The line at the top of the preview: the project's artwork, name, tempo, key and stars.",
         "",
         "- Stars: click a star to rate the project, one to five. Click the same star again to clear it.",
         "- Artwork: click the square to choose a picture, or drop one on it. Hover over it for a pencil"
               + " (choose another) and a cross (remove it).",
         "- The magnifier beside the name shows the project's file on your disk.",
         "",
         "# Copy to another version",
         "- Right-click the notes, the tasks or the project's line and pick Copy Notes, Tasks and Artwork.",
         "- Click the other project in the list, right-click there and pick Paste Notes, Tasks and Artwork.",
         "- The notes and tasks go after any it has already. Nothing is replaced.",
      },
      {  // Views
         "The gear's panel sets how much of the preview shows. Notes/Tasks is the row of notes, tasks and recordings."
               + " Arrangement is the view of the project's clips under them.",
         "",
         "- Expanded: full size.",
         "- Compact: a short strip.",
         "- Fit: as tall as what is in it.",
         "- Hidden: gone, until you bring it back here.",
         "- Title only: just the project's line.",
         "- Hide from \"Recent Projects\" view: no preview on the Recent Projects page.",
         "",
         "- The arrows at the right fold and unfold the boxes and the arrangement. What folded means is"
               + " the view picked here.",
         "- The arrangement's tabs show the project's clips three ways: Arranger, Launcher (Arrange) and"
               + " Launcher (Mix).",
         "- What you pick is remembered.",
      },
   };

   /** One line as it is shown: its words, whether it is a heading, whether a bullet starts on it, its indent. */
   private record Line(String words, boolean heading, boolean bullet, boolean indented) {
   }

   private static final List<List<Line>> LINES = new ArrayList<>();
   private static int most;

   static {
      for (String[] section : TEXT) {
         List<Line> lines = new ArrayList<>();
         for (String part : section) {
            if (part.isEmpty()) {
               lines.add(new Line(" ", false, false, false));
            } else if (part.startsWith("# ")) {
               lines.add(new Line(part.substring(2), true, false, false));
            } else {
               boolean bullet = part.startsWith("- ");
               List<String> broken = wrap(bullet ? part.substring(2) : part, bullet ? WRAP - 3 : WRAP);
               for (int i = 0; i < broken.size(); i++) {
                  lines.add(new Line(broken.get(i), false, bullet && i == 0, bullet));
               }
            }
         }
         LINES.add(lines);
         most = Math.max(most, lines.size());
      }
   }

   /** Words broken into lines of that many letters at the most (a longer word has a line of its own). */
   static List<String> wrap(String words, int width) {
      List<String> lines = new ArrayList<>();
      StringBuilder line = new StringBuilder();
      for (String word : words.trim().split("\\s+")) {
         if (line.length() > 0 && line.length() + 1 + word.length() > width) {
            lines.add(line.toString());
            line.setLength(0);
         }
         if (line.length() > 0) {
            line.append(' ');
         }
         line.append(word);
      }
      if (line.length() > 0) {
         lines.add(line.toString());
      }
      return lines;
   }

   /** How many lines the longest section has (for the tests). */
   static int most() {
      return most;
   }

   /** A section's lines, as the tests read them. */
   static List<String> words(int tab) {
      List<String> out = new ArrayList<>();
      for (Line line : LINES.get(Math.max(0, Math.min(TABS.length - 1, tab)))) {
         out.add(line.words());
      }
      return out;
   }

   /** A section as a column of one-line texts, filled up to the longest section's lines. */
   static dve section(int tab) {
      dWb column = dWb.UNj(1);
      List<Line> lines = LINES.get(Math.max(0, Math.min(TABS.length - 1, tab)));
      for (Line line : lines) {
         if (line.heading()) {
            column.HL(Panel.small(line.words()));
         } else if (line.indented()) {
            dWb row = dWb.IwV(0);
            row.HL(new Panel.Slot(value(line.bullet() ? "•" : " "), 14, -1));
            row.HL(value(line.words()));
            row.JJY();
            column.HL(row);
         } else {
            column.HL(value(line.words()));
         }
      }
      for (int i = lines.size(); i < most; i++) {
         column.HL(value(" "));
      }
      return column;
   }

   /** A line of the help: the tasks' and notes' text colour, never cut. */
   private static dut value(String s) {
      dut text = dut.UNj(s);
      text.Hnt((bitwig.obf.ejt) Panel.valueColour());
      return text;
   }
}
