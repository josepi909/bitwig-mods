package io.github.josepi909.projectbrowser;

import bitwig.obf.JYv;                                                  // lit while a value equals its own (the entry's orange bar)
import bitwig.obf.VGL;                                                  // a value change: here, "this row was clicked"
import bitwig.obf.aBg;                                                  // the Dashboard's projects page
import bitwig.obf.aBk;                                                  // the Dashboard's left-column entries
import bitwig.obf.cDc;                                                  // the icon for a file's type
import bitwig.obf.dut;                                                  // a plain label
import bitwig.obf.dvW;                                                  // a widget with children
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.emR;                                                  // a row of the projects list
import bitwig.obf.emS;                                                  // the list's selection
import bitwig.obf.pPb;                                                  // a list the page shows (Recent, My Projects, My Templates)
import bitwig.obf.rMe;                                                  // a value that can be read (the selection's current row)
import bitwig.obf.yC;                                                   // a project file a list shows: name, path, icon
import com.bitwig.base.io.z2y;                                          // a library path

import java.io.File;

/**
 * Where the browser meets Bitwig's Dashboard page (aBg). It hands the page its own project items (yC), so a
 * click in the browser runs Bitwig's own "a row was clicked" (aBg.cfM(VGL)): Bitwig fills the info area under
 * the list, and Project Preview, which follows that method, shows the project. Open runs Bitwig's own open
 * (aBg.MRY(yC)). Nothing of Project Preview's is called: mods can't call each other.
 */
final class Bridge {
   private Bridge() {
   }

   /** The entry's number: Bitwig's are 0 Recent Projects, 1 My Projects, 2 My Templates, 3 Quick Start. */
   static final int ENTRY = 4;
   /** The page's place in the page's switcher (ucQ): Bitwig shows section n > 2 as its child n - 2. */
   static final int PAGE = ENTRY - 2;
   static final String LABEL = "Project Browser";

   /** A version as Bitwig's lists hand a project over: its name, its path, its type's icon. */
   static final class Item implements yC {
      final File file;
      private final String name;

      Item(File file, String name) {
         this.file = file;
         this.name = name;
      }

      @Override
      public String LaE() {                                            // the name shown
         try {
            return name;
         } catch (Throwable t) {
            return "";
         }
      }

      @Override
      public z2y tp2() {                                               // where it is
         try {
            return new z2y(file);
         } catch (Throwable t) {
            ProjectBrowser.once("a version's path", t);
            return null;
         }
      }

      @Override
      public String Ucl() {                                            // its icon, as Bitwig's recent list gives it
         try {
            return cDc.cfM(new z2y(file).MRY());
         } catch (Throwable t) {
            ProjectBrowser.once("a version's icon", t);
            return "";
         }
      }
   }

   /** The version shown under the list, as if clicked in Bitwig's own list. */
   static void select(aBg page, File file, String name) {
      try {
         if (page == null || file == null) {
            return;
         }
         page.cfM(new VGL(page.fJR, new emR(new Item(file, name)), null));   // Bitwig's "a row was clicked"
      } catch (Throwable t) {
         ProjectBrowser.once("showing a version", t);
      }
   }

   /**
    * dev.36: the row Bitwig's own list has as its current one, or null: the value of the selection's
    * "current row" (aBg.TtY.MYI().QNk()). That value is what Bitwig's page listens to: aBg.QOl() adds
    * aBg.cfM(VGL) as its listener (read in bytecode: the page's field nVd, bootstrap method "eventOccurred"
    * -> aBg.cfM(VGL), added with emS.QNk().addListener), and emX.iAj() sets it with emS.h_(row).
    */
   static Object current(aBg page) {
      try {
         emS selection = page == null || page.TtY == null ? null : page.TtY.MYI();
         rMe row = selection == null ? null : selection.QNk();
         return row == null ? null : row.getValue();
      } catch (Throwable t) {
         ProjectBrowser.once("reading the list's own selection", t);
         return null;
      }
   }

   /**
    * dev.36: Bitwig's own list's current row shown under the list again, as when it was clicked: the same
    * "a row was clicked" as select() runs, with the list's own row (an emR holding Bitwig's yC) in place of
    * one of the browser's. For when the user leaves the browser for a list whose selection didn't change:
    * Bitwig then says nothing, and its info area (and Project Preview) kept the browser's project while the
    * list lit another. False if the list has no current project row.
    */
   static boolean reselect(aBg page) {
      try {
         Object row = current(page);
         if (!(row instanceof emR item) || !(item.MRY() instanceof yC)) {
            return false;
         }
         page.cfM(new VGL(page.TtY.MYI().QNk(), row, null));           // Bitwig's "a row was clicked"
         return true;
      } catch (Throwable t) {
         ProjectBrowser.once("showing the list's own selection again", t);
         return false;
      }
   }

   /** The version opened, as Bitwig's own Open button does (the Dashboard closes). */
   static void open(aBg page, File file, String name) {
      try {
         if (page == null || file == null) {
            return;
         }
         ProjectBrowser.log("opening " + file.getName(), null);
         page.MRY(new Item(file, name));                               // Bitwig's open, for its list's items
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't open " + file, t);
      }
   }

   /**
    * The browser's entry chosen: Bitwig's own "open a list" for the list it showed last (so the info area
    * and Project Preview show, as for any list, and the entry's number is the chosen one), then the
    * browser's page in place of the list.
    */
   static void showPage(aBg page, pPb lastList) {
      try {
         pPb list = lastList;
         if (list == null) {
            list = page.wGc.MRY();                                     // Recent Projects' list
         }
         page.cfM(list, ENTRY);                                        // Bitwig's: shows a list and the info area
         page.ucQ.Hnt(PAGE);                                           // the switcher: the browser's page
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't show the browser's page", t);
      }
   }

   /** The entry for the left column, made as Bitwig makes its own, then given its plain label. */
   static dve entry(aBg page, Runnable chosen) {
      dve entry = aBk.cfM(page, LABEL, new JYv(page.fJR, Integer.valueOf(ENTRY)), chosen);
      if (!relabel(entry, LABEL, 0)) {
         ProjectBrowser.log("the entry's label wasn't found to name it", null);
      }
      return entry;
   }

   /** Gives the first plain label inside a widget the text (Bitwig made it with a translation key). */
   private static boolean relabel(dve widget, String text, int depth) {
      if (widget instanceof dut label) {
         label.Grk(text);                                              // plain text, as dut.UNj(String) sets it
         return true;
      }
      if (depth < 8 && widget instanceof dvW box) {
         for (Object child : box.jm_()) {                              // its children
            if (child instanceof dve w && relabel(w, text, depth + 1)) {
               return true;
            }
         }
      }
      return false;
   }
}
