package io.github.josepi909.projectpreview;

import bitwig.obf.dAa;                                                  // a button: text and/or icon, and a click action
import bitwig.obf.eeY;                                                  // a theme colour
import bitwig.obf.iok;                                                  // a colour
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface
import com.bitwig.graphics.xWe;                                         // its rounded-rectangle helper
import bitwig.obf.dKW;                                                  // a menu (here: a pop-up holding one widget)
import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dnI;                                                  // a holder of one widget, swapped at will
import bitwig.obf.dnf;                                                  // a window's popups: shows a menu at a place
import bitwig.obf.duG;                                                  // a window's top widget
import bitwig.obf.dve;                                                  // a widget
import com.bitwig.base.geom.BZG;                                        // a place: x, y (whole numbers)
import com.bitwig.base.geom.IBe;                                        // a box's direction
import com.bitwig.base.geom.tfK;                                        // a size: width, height
import com.bitwig.windowing_system.RKg;                                 // what a file dialog may choose: folders only, ...
import com.bitwig.windowing_system.WzZ;                                 // Bitwig's native file dialog

import java.io.File;

/**
 * The gear at the preview's top right, left of the fold arrow, and the settings panel it opens (0.2.0-dev.9:
 * "maybe we should switch a gear icon, and settings panel that pops out"; the mockup's A): the views of the
 * boxes and of the arrangement, "Title only", "Hide from recent projects view" (the footer's tick box up to
 * dev.8), and where the master recordings come from. Since 0.2.0-dev.17 it is the only place for them ("we
 * have right click menus that we no longer need with the setting panel"): the fold arrows' menus and the
 * recordings card's menu are gone.
 *
 * The panel is one widget in a menu of the gear's own, shown under the gear by the window's popups, as
 * Project Browser shows Bitwig's colour picker under its circles (dKW.FzB(widget), TMF(widget), ELS(),
 * kI_().cfM(menu, x, y, ...)): a click in a menu's widget doesn't close the menu (only its items do), so
 * several things can be changed in a row; a click anywhere else closes it. After each change its content is
 * made again, a turn of the UI thread later (not inside the click of a widget being replaced).
 */
final class Gear extends dWb {
   // 0.2.0-dev.36 ("lets make the setting icon the same size as a bitwig square", "put in a square with black
   // border", "make it orange with black writing"): the gear black, on an orange square with a black edge,
   // as tall as Bitwig's own square buttons (his picture of the transport's: about 24 px).
   private static final long SIZE = 24;          // the square (Bitwig's settings.svg is 19 x 19, in its middle)
   private static eeY black;                     // the icon's colour, made once
   private static final long WIDTH = 260;        // the panel's content (logical px)
   private static final long ROW = 20;           // a tick box's row
   private static final long UNDER = 4;          // the gear's bottom to the panel's top
   private static final long MENU_EDGE = 8;      // about what a menu keeps left and right of its widget

   private final Panel panel;
   private dKW shown;                            // the panel's menu, while it may be on the screen
   private dnI content;                          // ... what it holds
   private long placedX, placedY;                // the gear's place in the window as the panel was shown
   private boolean choosing;                     // the folder dialog is open
   private dnI helpContent;                      // the help pop-out's content, while it may be on the screen
   private static int helpTab;                   // the help's tab last looked at (while Bitwig runs)
   private static boolean beforeFolded;          // the boxes' view as "Title only" was ticked: unticked, that
   private static Fold.Mode beforeMode;          // view again (while Bitwig runs; else the expanded view)
   private static boolean beforeKnown;

   Gear(Panel panel) {
      super();
      this.panel = panel;
      FzB(IBe.MRY);                                                    // a column
      H_();
      dAa button = dAa.mtS();
      button.TMF("action/setup.svg");                                  // Bitwig's own gear (0.2.1-dev.2; up to
                                                                       // dev.1 settings.svg, which draws sliders)
      button.Hnt(this::clicked);
      button.tp2(Panel.ICON_HOVER);                                    // an icon button: no button background
      try {
         if (black == null) {
            black = eeY.cfM("Project Preview gear", new iok(0xFF000000));
         }
         button.VpW().setValue(black);                                 // icon_color_style, as the record icon's red
      } catch (Throwable t) {
         ProjectPreview.once("the gear's black", t);
      }
      HL(button);
   }

   /** The orange square with its black edge, then the gear on it. */
   @Override
   public void cfM(SYo g) {
      try {
         double u = g.cfM(1000L) / 1000.0;                             // one pixel at the drawing's scale
         eeY accent = jl_().BAa().cfM("Accent (default)");
         if (accent != null) {
            iok orange = accent.cfM(this);
            // dev.40 ("not great": dev.36's square came out striped orange and black; the helper's two colours
            // aren't fill and edge): a black rounded square, and an orange one 1 px inside it.
            iok edge = new iok(0xFF000000);
            int round = (int) Math.round(3 * u);
            Look.round(g, 0, 0, Sxo(), yiX(), round, edge);
            Look.round(g, u, u, Sxo() - 2 * u, yiX() - 2 * u, Math.max(0, round - 1), orange);
         }
      } catch (Throwable t) {
         ProjectPreview.once("the gear's square", t);
      }
      super.cfM(g);
   }

   @Override
   public tfK mL_() {
      return new tfK(eLY(SIZE), eLY(SIZE));
   }

   @Override
   public tfK iH_() {
      return new tfK(eLY(SIZE), eLY(SIZE));
   }

   @Override
   public tfK nj_() {
      return new tfK(eLY(SIZE), eLY(SIZE));
   }

   private void clicked() {
      ProjectPreview.ui(() -> {                                        // once the click itself is done
         try {
            open();
         } catch (Throwable t) {
            ProjectPreview.once("opening the settings panel", t);
         }
      });
   }

   /** The panel, in a menu under the gear, its right edge about in line with the gear's. */
   private void open() {
      dnf popups = kI_();                                              // null when the gear is off the screen
      if (popups == null || L_()) {
         return;
      }
      dKW menu = dKW.FzB(this);                                        // as dve.ucQ makes a widget's menu
      dnI holder = dnI.meo();
      holder.cfM(build());
      Panel.Slot slot = new Panel.Slot(holder, WIDTH, -1);             // one width, whatever it holds
      menu.TMF(slot);
      menu.ELS();
      BZG at = HJr();                                                  // the gear's place in the window
      long x = Math.max(0, at.FzB() + Sxo() - eLY(WIDTH + 2 * MENU_EDGE));
      long y = at.hUR() + yiX() + eLY(UNDER);
      duG window = jg_();
      // 0.2.0-dev.27 ("its also off the screen when minimised"): with the preview folded the gear is at the
      // window's bottom and the panel under it ran off the window. With no room under the gear for the
      // panel's height, it goes above the gear; never above the window's top.
      long tall = tall(slot);
      boolean over = false;
      if (window != null && y + tall > window.yiX()) {
         y = Math.max(0, at.hUR() - eLY(UNDER) - tall);
         over = true;
      }
      popups.lYc();                                                    // any menu still open goes, as in dve.nVd
      popups.cfM(menu, x, y, window != null && window.EYR(), true);
      shown = menu;
      content = holder;
      placedX = at.FzB();
      placedY = at.hUR();
      Panel.note(over ? "the settings panel opened, above the gear" : "the settings panel opened");
   }

   /** The panel's height with the menu's own edges (physical px): what it asks for, or about what it has had. */
   private long tall(Panel.Slot slot) {
      long tall = 0;
      try {
         tall = slot.iH_().IwV();
      } catch (Throwable t) {
         ProjectPreview.once("the settings panel's height", t);
      }
      return (tall > 0 ? tall : eLY(340)) + eLY(2 * MENU_EDGE);
   }

   /**
    * 0.2.0-dev.27 ("the settings window needs to move when the pane expands"): a view picked in the panel
    * moves the gear (the preview grows or shrinks) and the panel stayed where it was. After a change, once
    * the page is laid out again (looked at twice, a little apart), a panel whose gear has moved is shown
    * again at the gear's new place.
    */
   private void follow() {
      for (long wait : new long[] {80, 350}) {
         try {
            Recorder.later(wait, () -> {                               // on the UI thread, that much later (dev.42:
               try {                                                   // the mod's timer; a thread each until then)
                  dKW menu = shown;
                  if (menu == null || L_() || kI_() == null) {
                     return;
                  }
                  if (!open(menu)) {                                   // closed meanwhile (a click outside it):
                     shown = null;                                     // not opened again (see open(dKW))
                     content = null;
                     return;
                  }
                  BZG at = HJr();
                  if (at.FzB() != placedX || at.hUR() != placedY) {
                     open();                                           // the open one goes, a new one at the gear
                  }
               } catch (Throwable t) {
                  ProjectPreview.once("the settings panel following the gear", t);
               }
            });
         } catch (Throwable t) {
            ProjectPreview.once("the settings panel following the gear (later)", t);
         }
      }
   }

   /**
    * Whether a menu is still on the screen (0.2.0-dev.42). Up to dev.41 the panel was taken to be open until
    * the mod closed it itself: clicked away within a third of a second of a change in it, it came back at
    * the gear's new place, closing whatever menu had been opened since. Bitwig's popups (dnf) put a menu
    * into a popup window of its own as they show it (dsQ.IwV(menu): the window is then the menu's parent)
    * and take it out as they close it, however it is closed (dnf.MRY(drO): dsQ.IwV(null), after which
    * Bitwig itself checks the menu's parent is null; both read in the bytecode). So a menu with a parent is
    * open. (dnf.Hnt(drO) looks like the question but closes the menus over the one asked about.)
    */
   private static boolean open(dKW menu) {
      try {
         return menu != null && !menu.L_() && menu.RbC() != null;
      } catch (Throwable t) {
         ProjectPreview.once("asking whether the settings panel is open", t);
         return false;
      }
   }

   /** After a change: the panel's content again, as things now are. */
   private void again() {
      ProjectPreview.ui(() -> {
         try {
            dnI holder = content;
            if (holder != null && !holder.L_()) {
               holder.cfM(build());
               follow();
            }
         } catch (Throwable t) {
            ProjectPreview.once("the settings panel after a change", t);
         }
      });
   }

   private void close() {
      dKW menu = shown;
      shown = null;
      content = null;
      if (menu == null) {
         return;
      }
      ProjectPreview.ui(() -> {
         try {
            menu.pYg();                                                // off the screen, if it shows
         } catch (Throwable t) {
            ProjectPreview.once("closing the settings panel", t);
         }
      });
   }

   /** A click's action: caught, and the panel made again after it. */
   private Runnable does(String what, Runnable change) {
      return () -> {
         try {
            change.run();
         } catch (Throwable t) {
            ProjectPreview.once("the settings panel: " + what, t);
         }
         again();
      };
   }

   // ------------------------------------------------------------------ what the panel holds

   private dve build() {
      dWb all = dWb.UNj(3);                                            // a column
      try {
         all.HL(heading("Notes/Tasks"));                           // dev.31 ("Boxes" until then)
         all.HL(views(Fold.CARDS));
         all.Hnt(6);
         all.HL(heading("Arrangement"));
         all.HL(views(Fold.BAND));
         all.Hnt(6);
         boolean title = Fold.CARDS.folded(Fold.Mode.TITLE);
         all.HL(tick("Title only", title, does("title only", () -> titleOnly(!title))));
         all.HL(tick("Hide from \"Recent Projects\" view", Plain.on(), does("recent projects", panel::plainClicked)));
         boolean dates = TakesCard.datesHidden();                      // dev.28
         all.HL(tick("Hide recording dates", dates, does("the takes' dates", () -> {
            TakesCard.datesHidden(!dates);
            ProjectPreview.log(dates ? "the takes' dates shown" : "the takes' dates hidden", null);
         })));
         boolean black = Look.black();                                 // 0.3.0-dev.10: the three cards black or grey
         all.HL(tick("Black backgrounds", black, does("the cards' background", () -> {
            Look.black(!black);
            ProjectPreview.log(black ? "the cards grey" : "the cards black", null);
            panel.cardsAgain();                                        // the cards drawn again, in the new colour
         })));
         all.Hnt(6);
         all.HL(heading("Recordings from"));
         File project = panel.shownProject();                         // the lists are each project's own (dev.11)
         if (project == null) {
            all.HL(Panel.small("Select a project to pick its folders."));
         } else {
            boolean own = Sources.ownShown(project);
            all.HL(tick("This project", own, does("this project's recordings", () -> {
               Sources.ownShown(project, !own);
               ProjectPreview.log(own ? "this project's recordings hidden" : "this project's recordings shown", null);
            }), reveal(Sources.own(project))));                        // dev.33: its magnifier, here
            for (File folder : Sources.folders(project)) {
               boolean on = Sources.shown(project, folder);
               dWb row = dWb.IwV(8);                                   // a row: the tick box and name, "remove"
               row.cfM(tick(name(folder), on, does("a recordings folder", () -> {
                  Sources.show(project, folder, !on);
                  ProjectPreview.log(on ? "a recordings folder hidden" : "a recordings folder shown", null);
               }), reveal(folder)), 1.0f);
               row.HL(new Panel.Tab("Remove", false, does("removing a recordings folder", () -> {
                  String to = Sources.recordToChoice(project);         // dev.30: the folder recorded to, removed:
                  if (to != null && !to.equalsIgnoreCase(Sources.THIS_PROJECT)   // the default again (0.2.1: the
                        && new File(to).getAbsoluteFile().equals(folder.getAbsoluteFile())) {   // project's own pick)
                     Sources.recordTo(project, null);
                     ProjectPreview.log("this project records to the default folder again", null);
                  }
                  Sources.remove(project, folder);                     // off the list; its files aren't touched
                  ProjectPreview.log("a recordings folder taken off the list", null);
               })));
               all.HL(row);
            }
            dWb add = dWb.IwV(0);
            add.HL(plus(this::addFolder));                             // dev.30: "+" (was "Add folder…")
            add.JJY();
            all.HL(add);
         }
         all.Hnt(6);
         all.HL(heading("Record to"));                                 // 0.2.0-dev.24: where this project's new
         recordAll(all);                                               // takes go (see Sources.recordTo); 0.2.1:
         if (project == null) {                                        // first the override for all (RecordAll)
            all.HL(Panel.small("Select a project to pick where it records."));
         } else {
            // 0.2.0-dev.25 ("recording part needs work.. make the destination a tick box.. only one permitted of
            // course"; in dev.24 the folder's name with two buttons beside it, the second cut off at the panel's
            // edge): a tick box for Bitwig's own folder and one for each folder of the project's list, one of
            // them ticked. A click on another moves the tick; on the ticked folder, back to the default.
            // 0.2.1-dev.1: while the override is on, "Default (<its folder>)" first (no folder picked for the
            // project), then "This project (Bitwig's own folder)", kept as the project's own choice.
            String choice = Sources.recordToChoice(project);
            boolean mine = Sources.THIS_PROJECT.equalsIgnoreCase(choice);
            File picked = choice == null || mine ? null : new File(choice);
            if (RecordAll.on()) {
               all.HL(tick("Default (" + RecordAll.label(RecordAll.folder()) + ")", choice == null,
                     does("recording to the default folder", () -> {
                        if (choice != null) {
                           Sources.recordTo(project, null);
                           ProjectPreview.log("this project records to the default folder again ("
                                 + RecordAll.describe() + ")", null);
                        }
                     })));
               all.HL(tick(BITWIGS, mine, does("recording to Bitwig's folder", () -> {
                  if (!mine) {
                     Sources.recordToOwn(project);
                     ProjectPreview.log("this project records to Bitwig's own folder (override passed by)", null);
                  }
               })));
            } else {
               File to = Sources.recordTo(project);
               all.HL(tick(BITWIGS, to == null, does("recording to Bitwig's folder", () -> {
                  if (to != null) {
                     Sources.recordTo(project, null);
                     ProjectPreview.log("this project records to Bitwig's own folder again", null);
                  }
               })));
            }
            java.util.List<File> places = new java.util.ArrayList<>(Sources.folders(project));
            if (picked != null && !places.contains(picked)) {
               places.add(picked);                                     // picked, and since taken off the list
            }
            for (File folder : places) {
               boolean on = picked != null && folder.getAbsoluteFile().equals(picked.getAbsoluteFile());
               all.HL(tick(name(folder), on, does("the folder to record to", () -> {
                  if (!on) {                                           // dev.30: a folder recorded to is on the
                     Sources.add(project, folder);                     // "Recordings from" list, and shown
                     Sources.show(project, folder, true);
                  }
                  Sources.recordTo(project, on ? null : folder);
                  ProjectPreview.log(on ? "this project records to the default folder again"
                        : "this project records to " + folder, null);
               })));
            }
            dWb choose = dWb.IwV(0);
            choose.HL(plus(this::recordToFolder));                     // dev.30: "+" (was "Choose folder…")
            choose.JJY();
            all.HL(choose);
         }
         all.Hnt(6);
         dWb help = dWb.IwV(0);                                        // 0.2.0-dev.16: the help (see Help)
         help.HL(new Panel.Tab("Help", false, this::help));
         help.JJY();
         all.HL(help);
      } catch (Throwable t) {
         ProjectPreview.once("the settings panel's content", t);
      }
      return bitwig.obf.dnF.cfM(all, 2, 2, 4, 6);
   }

   // ------------------------------------------------------------------ the help

   /**
    * "Help" in the panel (0.2.0-dev.16: "lets make a help section somewhere"; his choice: in the gear's
    * panel): the panel's menu gives way to another under the gear, holding the help: a row of tabs (Help.TABS)
    * and the tab's words. Shown as the panel is; Bitwig keeps a menu inside the window (dOY.cfM(tfK): its
    * place is brought back so that all of it shows), so a tall one opened low moves up.
    */
   private void help() {
      ProjectPreview.ui(() -> {                                        // once the click itself is done
         try {
            dnf popups = kI_();
            if (popups == null || L_()) {
               return;
            }
            dKW menu = dKW.FzB(this);
            dnI holder = dnI.meo();
            holder.cfM(helpBody());
            Panel.Slot helpSlot = new Panel.Slot(holder, Help.WIDTH, -1);
            menu.TMF(helpSlot);           // one width, whatever the tab
            menu.ELS();
            BZG at = HJr();
            long x = Math.max(0, at.FzB() + Sxo() - eLY(Help.WIDTH + 2 * MENU_EDGE));
            long y = at.hUR() + yiX() + eLY(UNDER);
            duG window = jg_();
            if (window != null && y + tall(helpSlot) > window.yiX()) {  // no room under the gear (dev.27): above it
               y = Math.max(0, at.hUR() - eLY(UNDER) - tall(helpSlot));
            }
            popups.lYc();                                              // the panel's menu goes
            popups.cfM(menu, x, y, window != null && window.EYR(), true);
            shown = null;
            content = null;
            helpContent = holder;
            Panel.note("the help opened");
         } catch (Throwable t) {
            ProjectPreview.once("opening the help", t);
         }
      });
   }

   /** The help's tabs, the one shown marked, over that tab's words. */
   private dve helpBody() {
      dWb all = dWb.UNj(0);
      try {
         int tab = Math.max(0, Math.min(Help.TABS.length - 1, helpTab));
         dWb tabs = dWb.IwV(12);
         for (int i = 0; i < Help.TABS.length; i++) {
            int pick = i;
            tabs.HL(new Panel.Tab(Help.TABS[i], i == tab, i == tab ? null : () -> helpPick(pick)));
         }
         tabs.JJY();
         all.HL(tabs);
         all.Hnt(8);
         all.HL(Help.section(tab));
      } catch (Throwable t) {
         ProjectPreview.once("the help's content", t);
      }
      return bitwig.obf.dnF.cfM(all, 2, 2, 4, 6);
   }

   /** A tab of the help clicked: its words, a turn of the UI thread later (not inside the tab's own click). */
   private void helpPick(int tab) {
      try {
         helpTab = tab;
         ProjectPreview.ui(() -> {
            try {
               dnI holder = helpContent;
               if (holder != null && !holder.L_()) {
                  holder.cfM(helpBody());
               }
            } catch (Throwable t) {
               ProjectPreview.once("the help after a tab", t);
            }
         });
      } catch (Throwable t) {
         ProjectPreview.once("picking a tab of the help", t);
      }
   }

   private static dve heading(String words) {
      dWb row = dWb.IwV(0);
      row.HL(Panel.small(words));
      row.JJY();
      return row;
   }

   /** A row of an area's views, the one it is in marked (the band's tabs' look): a click picks another. */
   private dve views(Fold fold) {
      dWb row = dWb.IwV(12);
      // 0.2.0-dev.42: with "Title only" ticked neither area shows, so neither row marks a view (the boxes'
      // row marked none already; the arrangement's still marked the view it would have, as if it showed).
      // Each view can still be clicked: the arrangement's is kept for when "Title only" is unticked.
      boolean title = Fold.CARDS.folded(Fold.Mode.TITLE);
      boolean open = !fold.folded() && !title;
      row.HL(view("Expanded", open, fold, null));
      row.HL(view("Compact", !title && fold.folded(Fold.Mode.STRIP), fold, Fold.Mode.STRIP));
      row.HL(view("Fit", !title && fold.folded(Fold.Mode.FIT), fold, Fold.Mode.FIT));
      row.HL(view("Hidden", !title && fold.folded(Fold.Mode.HIDE), fold, Fold.Mode.HIDE));
      row.JJY();
      return row;
   }

   private dve view(String name, boolean used, Fold fold, Fold.Mode mode) {
      return new Panel.Tab(name, used, used ? null : does("a view", () -> panel.view(fold, mode)));
   }

   /** A magnifier that opens a folder in the Finder (dev.33: beside each folder of "Recordings from"). */
   private static dve reveal(File folder) {
      dAa button = dAa.mtS();
      button.TMF("search.svg");
      button.Hnt(() -> {
         try {
            ProjectPreview.background(() -> Panel.openFolder(folder));
         } catch (Throwable t) {
            ProjectPreview.once("opening a recordings folder from the settings panel", t);
         }
      });
      button.tp2(Panel.ICON_HOVER);
      return new Panel.Middle(new Panel.Box(button, 16, 16), ROW);
   }

   /** A tick box, its words at their own width, and a widget straight after them. */
   private static dve tick(String words, boolean on, Runnable click, dve after) {
      dWb row = dWb.IwV(0);                                            // dev.7: the words at Bitwig's gap after the box
      row.HL(new TasksCard.TickBox(on, click, 0, ROW));                // Bitwig's own tick box (0.3.0-dev.6)
      row.HL(new Panel.Middle(Panel.small(words), ROW));
      row.Hnt(6L);
      row.HL(after);
      row.JJY();
      return row;
   }

   /** A tick box and its words: the box takes the click. */
   private static dve tick(String words, boolean on, Runnable click) {
      dWb row = dWb.IwV(0);                                            // dev.7: the words at Bitwig's gap after the box
      row.HL(new TasksCard.TickBox(on, click, 0, ROW));                // Bitwig's own tick box (0.3.0-dev.6)
      row.cfM(new Panel.Middle(Panel.small(words), ROW), 1.0f);
      return row;
   }

   /** A "+" icon button, as the tasks' own: adds a folder. */
   private static dve plus(Runnable click) {
      dAa button = dAa.mtS();
      button.TMF("add.svg");
      button.Hnt(click);
      button.tp2(Panel.ICON_HOVER);
      return new Panel.Box(button, 16, ROW);
   }

   private static String name(File folder) {
      String name = folder.getName();
      return name.isEmpty() ? folder.getPath() : name;
   }

   /** "Title only" ticked: the boxes' view is noted first; unticked: that view again. */
   private void titleOnly(boolean on) {
      if (on) {
         beforeFolded = Fold.CARDS.folded();
         beforeMode = Fold.CARDS.mode();
         beforeKnown = true;
         panel.view(Fold.CARDS, Fold.Mode.TITLE);
      } else if (beforeKnown && beforeFolded && beforeMode != null && beforeMode != Fold.Mode.TITLE) {
         panel.view(Fold.CARDS, beforeMode);
      } else {
         panel.view(Fold.CARDS, null);
      }
   }

   /**
    * "Add folder…": the panel closes, then Bitwig's own folder dialog; the folder chosen is added (shown), to
    * the list of the project shown when it was clicked. The takes' card finds it at its next look
    * (Sources.version).
    */
   private void addFolder() {
      try {
         close();
         if (choosing || L_()) {
            return;
         }
         WzZ dialog = ACD();                                           // a dialog for this widget's window
         dialog.cfM("Add a folder of recordings to Master Recordings");
         dialog.cfM(RKg.Hnt);                                          // folders only
         File project = panel.shownProject();
         if (project == null) {
            return;
         }
         File start = project.getParentFile();
         if (start != null && start.isDirectory()) {
            dialog.Hnt(start);                                         // where it opens: the project's folder
         }
         dialog.cfM((com.bitwig.windowing_system.z2y) closed -> {      // on the UI thread, once it closes
            choosing = false;
            try {
               if (!closed.fJR()) {                                     // not cancelled
                  File folder = closed.hUR();                           // the folder chosen
                  if (folder != null && folder.isDirectory()) {
                     boolean added = Sources.add(project, folder);
                     ProjectPreview.log(added ? "recordings folder added" : "recordings folder already listed", null);
                  }
               }
            } catch (Throwable t) {
               ProjectPreview.once("the folder dialog's answer", t);
            }
         });
         choosing = true;
         dialog.TtY();                                                 // show it (returns at once)
      } catch (Throwable t) {
         choosing = false;
         ProjectPreview.once("adding a recordings folder", t);
      }
   }

   /** What "Record to" shows with no folder picked: Bitwig's own place. */
   private static final String BITWIGS = "This project (Bitwig's own folder)";

   private static final long INDENT = TasksCard.TICK_TEXT;   // a tick box and its gap: a line under its words starts here (dev.7: 23, was 22)

   /** A widget moved right to start under a tick box's words. */
   private static dve indented(dve inner) {
      dWb row = dWb.IwV(0);
      row.Hnt(INDENT);
      row.cfM(inner, 1.0f);
      return row;
   }

   /**
    * The override for all projects at the top of "Record to" (0.2.1-dev.1, asked as: "override default
    * project recorder location ( this apply to all projects)"; see RecordAll). Ticked with no folder picked
    * yet: the folder dialog, ticked once a folder is chosen. While on: the folder's name, its magnifier and
    * "Change", then "A folder for each project" ("create options for subfodlers on off").
    */
   private void recordAll(dWb all) {
      try {
         boolean on = RecordAll.on();
         File chosen = RecordAll.chosen();
         Runnable click = on ? does("the override of the recorder's folder", () -> {
            RecordAll.ticked(false);
            ProjectPreview.log("the recorder's folder override off", null);
         }) : chosen == null ? this::allFolder : does("the override of the recorder's folder", () -> {
            RecordAll.ticked(true);
            ProjectPreview.log("the recorder's folder override on: " + RecordAll.describe(), null);
         });
         all.HL(tick("Override default project recorder location", on, click));
         all.HL(indented(Panel.small("(this applies to all projects)")));
         if (on) {
            dWb where = dWb.IwV(6);                                    // its name and magnifier, "Change" at the right
            where.HL(new Panel.Middle(Panel.small(RecordAll.label(chosen)), ROW));
            where.HL(reveal(chosen));
            where.JJY();
            dWb row = dWb.IwV(8);
            row.cfM(where, 1.0f);
            row.HL(new Panel.Tab("Change", false, this::allFolder));
            all.HL(indented(row));
            boolean each = RecordAll.subfolders();
            all.HL(indented(tick("A folder for each project", each, does("a folder for each project", () -> {
               RecordAll.subfolders(!each);
               ProjectPreview.log("the recorder's folder override: " + RecordAll.describe(), null);
            }))));
         }
         all.Hnt(4);
      } catch (Throwable t) {
         ProjectPreview.once("the override of the recorder's folder in the panel", t);
      }
   }

   /**
    * The override's folder chosen (0.2.1-dev.1): the panel closes, then Bitwig's own folder dialog; the folder
    * chosen is where every project records from then on (the override ticked), unless a project picked its own.
    */
   private void allFolder() {
      try {
         close();
         if (choosing || L_()) {
            return;
         }
         WzZ dialog = ACD();                                           // a dialog for this widget's window
         dialog.cfM("Choose the folder every project's master recordings are saved to");
         dialog.cfM(RKg.Hnt);                                          // folders only
         File now = RecordAll.chosen();
         File project = panel.shownProject();
         File start = now != null && now.isDirectory() ? now : project == null ? null : project.getParentFile();
         if (start != null && start.isDirectory()) {
            dialog.Hnt(start);                                         // where it opens
         }
         dialog.cfM((com.bitwig.windowing_system.z2y) closed -> {      // on the UI thread, once it closes
            choosing = false;
            try {
               if (!closed.fJR()) {                                     // not cancelled
                  File folder = closed.hUR();                           // the folder chosen
                  if (folder != null && folder.isDirectory()) {
                     RecordAll.chosen(folder);
                     RecordAll.ticked(true);
                     ProjectPreview.log("the recorder's folder override on: " + RecordAll.describe(), null);
                  }
               }
            } catch (Throwable t) {
               ProjectPreview.once("the folder dialog's answer (all projects)", t);
            }
         });
         choosing = true;
         dialog.TtY();                                                 // show it (returns at once)
      } catch (Throwable t) {
         choosing = false;
         ProjectPreview.once("choosing the folder all projects record to", t);
      }
   }

   /**
    * "Choose folder…" under "Record to" (0.2.0-dev.24): the panel closes, then Bitwig's own folder dialog; the
    * folder chosen is where the project shown when it was clicked records its new takes from then on.
    */
   private void recordToFolder() {
      try {
         close();
         if (choosing || L_()) {
            return;
         }
         WzZ dialog = ACD();                                           // a dialog for this widget's window
         dialog.cfM("Choose the folder this project's master recordings are saved to");
         dialog.cfM(RKg.Hnt);                                          // folders only
         File project = panel.shownProject();
         if (project == null) {
            return;
         }
         File now = Sources.recordTo(project);
         File start = now != null && now.isDirectory() ? now : project.getParentFile();
         if (start != null && start.isDirectory()) {
            dialog.Hnt(start);                                         // where it opens
         }
         dialog.cfM((com.bitwig.windowing_system.z2y) closed -> {      // on the UI thread, once it closes
            choosing = false;
            try {
               if (!closed.fJR()) {                                     // not cancelled
                  File folder = closed.hUR();                           // the folder chosen
                  if (folder != null && folder.isDirectory()) {
                     Sources.add(project, folder);                      // dev.25: on the project's list too, so it
                     Sources.show(project, folder, true);               // (dev.30: and shown)
                     Sources.recordTo(project, folder);                 // stays a tick box when another is ticked
                     ProjectPreview.log("this project records to " + folder, null);
                  }
               }
            } catch (Throwable t) {
               ProjectPreview.once("the folder dialog's answer (record to)", t);
            }
         });
         choosing = true;
         dialog.TtY();                                                 // show it (returns at once)
      } catch (Throwable t) {
         choosing = false;
         ProjectPreview.once("choosing the folder to record to", t);
      }
   }
}
