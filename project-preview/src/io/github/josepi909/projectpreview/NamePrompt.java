package io.github.josepi909.projectpreview;

import bitwig.obf.dWO;
import bitwig.obf.dnI;                                                  // a grid of widgets: column, row
import bitwig.obf.doG;                                                  // a dialog's button handler
import bitwig.obf.dtX;                                                  // Bitwig's dialog: a title, content, OK and Cancel
import bitwig.obf.dtY;                                                  // a dialog's buttons
import bitwig.obf.dut;                                                  // a text label
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.ecV;                                                  // Bitwig's single-line text field (its own value)
import com.bitwig.base.io.pYi;                                          // file name checks

import java.util.function.Function;

/**
 * Bitwig's name prompt, as its Create Collection uses it: a title, one text field (focused, Enter is OK),
 * OK and Cancel. The answer is checked as a file name; a name that won't do keeps the dialog open, saying
 * why under the field.
 */
final class NamePrompt {
   private NamePrompt() {
   }

   /** Names Windows keeps for devices, with or without an extension: no file can have one. */
   private static final java.util.regex.Pattern RESERVED =
         java.util.regex.Pattern.compile("(?i)(con|prn|aux|nul|com[1-9]|lpt[1-9])(\\..*)?");

   /**
    * Asks for a name. {@code ok} gets the cleaned name and answers null to close the dialog, or why the
    * name won't do (shown under the field, the dialog kept open: a file of that name is there already, say).
    */
   static void ask(dve owner, String title, String initial, Function<String, String> ok) {
      prompt(owner, title, "Name:", initial, true, ok);
   }

   /**
    * Asks for a line of text (a task's, say): the same prompt, the answer only trimmed (and kept on one line),
    * not checked as a file name. {@code ok} answers null to close the dialog, or why the text won't do.
    */
   static void askText(dve owner, String title, String label, String initial, Function<String, String> ok) {
      prompt(owner, title, label, initial, false, ok);
   }

   private static void prompt(dve owner, String title, String label, String initial, boolean fileName,
         Function<String, String> ok) {
      try {
         dtX dialog = dtX.ycx();
         dialog.MJ(title);
         dialog.BDm(true);
         dialog.jFL(true);
         ecV field = ecV.bB();                                         // the text field
         field.E3(initial);
         field.TMF(40);                                                // its width (as Bitwig's text prompts set it)
         field.xlY().Hnt(event -> {                                    // Enter in the field: the OK button
            try {
               dialog.ke_();
            } catch (Throwable t) {
               ProjectPreview.once(title + " (Enter)", t);
            }
         });
         dWO grid = dWO.xcy();                                         // a label and the field, side by side
         grid.AVR().IwV(10);
         grid.SI().IwV(10);
         grid.cfM(dut.UNj(label), 0, 0);
         grid.cfM(field, 1, 0);
         dnI message = dnI.meo();                                      // why a name won't do, under the field
         message.cfM(dut.UNj(" "));
         grid.cfM(message, 1, 1);
         dialog.IwV(grid);                                             // the dialog's content
         dialog.Hnt(field);                                            // keyboard focus
         dialog.cfM((doG) (handle, button) -> {
            try {
               if (button == dtY.MRY.ordinal()) {                      // Cancel
                  return true;
               }
               String typed = String.valueOf(field.VpW());
               String name = fileName ? clean(typed) : typed.replace('\n', ' ').replace('\r', ' ').strip();
               String why = name.isEmpty() ? (fileName ? "Type a name." : "Type some text.")
                     : !fileName ? ok.apply(name)
                     : name.startsWith(".") ? "A name can't start with a dot."
                     : !pYi.iHb(name) ? "That can't be a file name."             // iHb: a usable file name
                     : RESERVED.matcher(name).matches() ? "Windows keeps that name for itself."
                     : ok.apply(name);
               if (why != null) {
                  message.cfM(dut.UNj(why));
                  return false;                                        // the dialog stays open
               }
               return true;
            } catch (Throwable t) {
               ProjectPreview.once(title, t);
               return true;                                            // closes: nothing more can be done
            }
         });
         dialog.FzB(owner);
      } catch (Throwable t) {
         ProjectPreview.once(title + " (the prompt)", t);
      }
   }

   /** The name with the characters a file name can't have taken out, and ".wav" if it was typed. */
   static String clean(String raw) {
      String s = raw == null ? "" : raw.replaceAll("[<>:\"/\\\\|?*\\x00-\\x1f]", " ").strip();
      if (s.toLowerCase(java.util.Locale.ROOT).endsWith(".wav")) {
         s = s.substring(0, s.length() - 4).strip();
      }
      return s;
   }
}
