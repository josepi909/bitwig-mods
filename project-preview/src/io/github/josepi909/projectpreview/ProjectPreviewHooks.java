package io.github.josepi909.projectpreview;

import bitwig.obf.VGL;                                                  // a value change: the list's new selection
import bitwig.obf.aBg;                                                  // the Dashboard's projects page (Recent, My Projects, My Templates)
import bitwig.obf.aBl;                                                  // the Dashboard
import bitwig.obf.dSG;                                                  // a scroll bar
import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dXA;                                                  // a fixed gap in a row or column
import bitwig.obf.duY;                                                  // a single-line text
import bitwig.obf.ecR;                                                  // Bitwig's multi-line text editor
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.emX;                                                  // the projects list (a tree list)
import bitwig.obf.emR;                                                  // a row of the projects list
import bitwig.obf.pPb;                                                  // a list the page shows (Recent, My Projects, My Templates)
import bitwig.obf.yC;                                                   // a project file the list shows
import bml.api.Arg;
import bml.api.At;
import bml.api.Hook;
import bml.api.This;
import com.bitwig.base.geom.IBe;                                        // a direction: across or down
import com.bitwig.base.io.z2y;                                          // a library path
import com.bitwig.flt.library.metadata.master.iyP;                      // a project's library entry

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Every hook of Project Preview.
 *
 * The Dashboard's projects page (aBg) builds itself as one column, dWb.MRY(8, body row, info line) in
 * aBg.MRY(aBl): the body row holds the sections and buttons on the left and the list; the info line (name,
 * author, date, path of the selected project) is a holder under it. The hook on that column puts the info
 * line in the preview's framed area (the info line with the tiles and notes under it, the takes at its
 * right, the arrangement band under them); the body row (which takes the rest of the height) gives it the
 * room. The page's list reports its selection to
 * aBg.cfM(VGL), which starts loading the info line; the preview and the band follow the same selection.
 */
public final class ProjectPreviewHooks {
   private ProjectPreviewHooks() {
   }

   /** The page being built, from its builder's start to the column the band goes into (weak, as below). */
   private static final ThreadLocal<WeakReference<aBg>> BUILDING = new ThreadLocal<>();

   /**
    * Each page's panel (one page a window). Weak both ways: the panel's widgets are in the page, and hold
    * the panel (see Panel.area), so the panel lives as long as its page, and a closed window's page goes.
    */
   private static final Map<aBg, WeakReference<Panel>> PANELS = Collections.synchronizedMap(new WeakHashMap<>());

   static Panel panel(aBg page) {
      WeakReference<Panel> ref = page == null ? null : PANELS.get(page);
      return ref == null ? null : ref.get();
   }

   private static aBg page(ThreadLocal<WeakReference<aBg>> which) {
      WeakReference<aBg> ref = which.get();
      return ref == null ? null : ref.get();
   }

   @Hook(target = aBg.class, method = "MRY(LaBl;)V", at = At.ENTRY, id = "dashboard-build")
   public static void dashboardBuild(@This aBg page) {
      try {
         BUILDING.set(new WeakReference<>(page));
      } catch (Throwable t) {
         ProjectPreview.once("noting the Dashboard being built", t);
      }
   }

   /**
    * The page's column (the method's third dWb.MRY(int, dve...)), given the body row and the info line:
    * Bitwig's column, with the info line in a row beside the preview, and the arrangement band under it.
    */
   @Hook(target = aBg.class, method = "MRY(LaBl;)V", at = At.REPLACE_CALL,
         callOwner = dWb.class, call = "MRY(I[Ldve;)LdWb;", occurrence = 3, id = "dashboard-column")
   public static dWb dashboardColumn(int gap, dve[] children) {
      aBg page = page(BUILDING);
      BUILDING.remove();
      Panel panel = null;
      dve[] parts = children;
      try {
         if (children != null && children.length == 2) {
            panel = new Panel();
            parts = new dve[] {children[0], panel.area(children[1])};   // the info line, in the framed preview
            if (page != null) {
               PANELS.put(page, new WeakReference<>(panel));
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("adding the preview", t);
         panel = null;
         parts = children;                                             // Bitwig's page as it was
      }
      return dWb.MRY(gap, parts);                                      // Bitwig's own column
   }

   /** The page whose info line is being filled, for the gap under it. */
   private static final ThreadLocal<WeakReference<aBg>> FILLING = new ThreadLocal<>();

   @Hook(target = aBg.class, method = "cfM(Lcom/bitwig/base/io/z2y;Lcom/bitwig/flt/library/metadata/master/iyP;)V",
         at = At.ENTRY, id = "info-fill")
   public static void infoFill(@This aBg page) {
      try {
         FILLING.set(new WeakReference<>(page));
         Panel panel = panel(page);
         if (panel != null) {
            panel.footerClear();                                       // the date and path, filled as they come
         }
      } catch (Throwable t) {
         ProjectPreview.once("noting the info line being filled", t);
      }
   }

   /**
    * The 32 px gap Bitwig leaves under the info line (name, author, date, path): none on a page with the
    * preview, whose tiles follow right under it. Other pages keep Bitwig's gap.
    */
   @Hook(target = aBg.class, method = "cfM(Lcom/bitwig/base/io/z2y;Lcom/bitwig/flt/library/metadata/master/iyP;)V",
         at = At.REPLACE_CALL, callOwner = dWb.class, call = "Hnt(J)LdXA;", occurrence = 1, id = "info-gap")
   public static dXA infoGap(dWb column, long gap) {
      long wanted = gap;
      try {
         aBg page = page(FILLING);
         if (page != null && panel(page) != null) {
            wanted = 0;
         }
      } catch (Throwable t) {
         ProjectPreview.once("the gap under the info line", t);
      }
      return column.Hnt(wanted);                                       // Bitwig's own gap, smaller
   }

   /**
    * The info line's first line added, "by <author>" (Bitwig adds it only when there is an author; its
    * first dWb.HL in the method, at 165): left out on a page with the preview (on your own projects the
    * author is always you, and the line is room the preview can use). Other pages keep it.
    */
   @Hook(target = aBg.class, method = "cfM(Lcom/bitwig/base/io/z2y;Lcom/bitwig/flt/library/metadata/master/iyP;)V",
         at = At.REPLACE_CALL, callOwner = dWb.class, call = "HL(Ldve;)V", occurrence = 1, id = "info-author")
   public static void infoAuthor(dWb column, dve line) {
      boolean skip = false;
      try {
         aBg page = page(FILLING);
         skip = page != null && panel(page) != null;
      } catch (Throwable t) {
         ProjectPreview.once("the info line's author", t);
      }
      if (!skip) {
         column.HL(line);                                              // Bitwig's own add
      }
   }

   /**
    * The info line's first box (the method's first dWb.MRY(int, dve...), at 33: the project's name over the
    * row for its author and tags): on a page with the preview, the name in a row with the project's key
    * beside it (Panel.titleRow). Other pages keep Bitwig's.
    */
   @Hook(target = aBg.class, method = "cfM(Lcom/bitwig/base/io/z2y;Lcom/bitwig/flt/library/metadata/master/iyP;)V",
         at = At.REPLACE_CALL, callOwner = dWb.class, call = "MRY(I[Ldve;)LdWb;", occurrence = 1, id = "info-title")
   public static dWb infoTitle(int gap, dve[] children) {
      dve[] parts = children;
      try {
         aBg page = page(FILLING);
         Panel panel = page == null ? null : panel(page);
         if (panel != null && children != null && children.length > 0 && children[0] != null) {
            parts = children.clone();
            parts[0] = panel.titleRow(children[0]);
         }
      } catch (Throwable t) {
         parts = children;
         ProjectPreview.once("the key beside the name", t);
      }
      return dWb.MRY(gap, parts);                                      // Bitwig's own box
   }

   /** Whether the project whose info line is being filled has no tags, on a page with the preview (for infoTags). */
   private static final ThreadLocal<Boolean> NO_TAGS = new ThreadLocal<>();

   /**
    * The project's tags, as the info line reads them (the method's only iyP.ij_, at 172): Bitwig's, noted
    * as none on a page with the preview when there are none.
    */
   @Hook(target = aBg.class, method = "cfM(Lcom/bitwig/base/io/z2y;Lcom/bitwig/flt/library/metadata/master/iyP;)V",
         at = At.REPLACE_CALL, callOwner = iyP.class, call = "ij_()Ljava/lang/String;", occurrence = 1,
         id = "info-tags-text")
   public static String infoTagsText(iyP entry) {
      String tags = entry.ij_();                                       // Bitwig's own read
      try {
         aBg page = page(FILLING);
         NO_TAGS.set(page != null && panel(page) != null && (tags == null || tags.isBlank()));
      } catch (Throwable t) {
         NO_TAGS.remove();
         ProjectPreview.once("the info line's tags", t);
      }
      return tags;
   }

   /**
    * The tags' add to the info line (the method's 2nd dWb.HL, at 178): with no tags, on a page with the
    * preview, left out (Bitwig adds an empty label, an empty line under the name). Other pages keep it.
    */
   @Hook(target = aBg.class, method = "cfM(Lcom/bitwig/base/io/z2y;Lcom/bitwig/flt/library/metadata/master/iyP;)V",
         at = At.REPLACE_CALL, callOwner = dWb.class, call = "HL(Ldve;)V", occurrence = 2, id = "info-tags")
   public static void infoTags(dWb row, dve tags) {
      boolean skip = false;
      try {
         skip = Boolean.TRUE.equals(NO_TAGS.get());
         NO_TAGS.remove();
      } catch (Throwable t) {
         ProjectPreview.once("the info line's tags line", t);
      }
      if (!skip) {
         row.HL(tags);                                                 // Bitwig's own add
      }
   }

   /** The selected project's path, noted while a page with the preview fills its info line (for infoPath). */
   private static final ThreadLocal<String> PATH = new ThreadLocal<>();

   /**
    * The info line's path text, Bitwig's one-line label (cut with "…" when too long; the method's only
    * duY.MIO, at 249): Bitwig's own, and on a page with the preview its path is noted for infoPath.
    */
   @Hook(target = aBg.class, method = "cfM(Lcom/bitwig/base/io/z2y;Lcom/bitwig/flt/library/metadata/master/iyP;)V",
         at = At.REPLACE_CALL, callOwner = duY.class, call = "MIO(Ljava/lang/String;)LduY;", occurrence = 1,
         id = "info-path-text")
   public static duY infoPathText(String path) {
      try {
         aBg page = page(FILLING);
         PATH.set(page != null && panel(page) != null ? path : null);
      } catch (Throwable t) {
         PATH.remove();
         ProjectPreview.once("the info line's path", t);
      }
      return duY.MIO(path);                                            // Bitwig's own
   }

   /**
    * The modified date's add to the info line (the method's 3rd dWb.HL, at 239): on a page with the preview,
    * in the footer under the arrangement instead. Other pages keep it.
    */
   @Hook(target = aBg.class, method = "cfM(Lcom/bitwig/base/io/z2y;Lcom/bitwig/flt/library/metadata/master/iyP;)V",
         at = At.REPLACE_CALL, callOwner = dWb.class, call = "HL(Ldve;)V", occurrence = 3, id = "info-modified")
   public static void infoModified(dWb column, dve line) {
      boolean moved = false;
      try {
         aBg page = page(FILLING);
         Panel panel = page == null ? null : panel(page);
         if (panel != null) {
            moved = panel.footerModified(line);
         }
      } catch (Throwable t) {
         moved = false;
         ProjectPreview.once("the info line's date", t);
      }
      if (!moved) {
         column.HL(line);                                              // Bitwig's own add
      }
   }

   /**
    * The path's add to the info line (the method's 4th dWb.HL, at 270): on a page with the preview, in the
    * footer under the arrangement instead (the magnifier beside the name shows it in Finder). Other pages
    * keep Bitwig's one line.
    */
   @Hook(target = aBg.class, method = "cfM(Lcom/bitwig/base/io/z2y;Lcom/bitwig/flt/library/metadata/master/iyP;)V",
         at = At.REPLACE_CALL, callOwner = dWb.class, call = "HL(Ldve;)V", occurrence = 4, id = "info-path")
   public static void infoPath(dWb column, dve line) {
      boolean moved = false;
      try {
         boolean ours = PATH.get() != null;
         PATH.remove();
         aBg page = ours ? page(FILLING) : null;
         Panel panel = page == null ? null : panel(page);
         if (panel != null) {
            moved = panel.footerPath(line);
         }
      } catch (Throwable t) {
         moved = false;
         ProjectPreview.once("the info line's path", t);
      }
      if (!moved) {
         column.HL(line);                                              // Bitwig's own add
      }
   }

   /**
    * The page opens a section without a file list (Quick Start and the like; Bitwig hides its info line
    * there): no preview. The section the page opens with is set before the panel is made, which reads it
    * from the info line (see Panel.bottom).
    */
   @Hook(target = aBg.class, method = "cfM(I)V", at = At.ENTRY, id = "section-other")
   public static void sectionOther(@This aBg page) {
      shown(page, false);
   }

   /** The page opens a file list (Recent, My Projects, My Templates): the preview again. */
   @Hook(target = aBg.class, method = "cfM(LpPb;I)V", at = At.ENTRY, id = "section-list")
   public static void sectionList(@This aBg page) {
      shown(page, true);
   }

   static void shown(aBg page, boolean list) {
      try {
         Panel panel = panel(page);
         if (panel != null) {
            panel.shown(list);
         }
      } catch (Throwable t) {
         ProjectPreview.once("following the Dashboard's section", t);
      }
   }

   /**
    * The page puts a list in (the Dashboard opening on Recent Projects; a list section clicked; a section's
    * button built while it is the open one): Bitwig's own step, which clears the selection, then the list's
    * top project is selected, as a click would (Bitwig's own "first row when none": emX.iAj), so the info
    * line, the preview and the band show it from the start. Tried again a little later for a list still
    * loading; never over a project already selected.
    */
   @Hook(target = aBg.class, method = "LzO()V", at = At.REPLACE_CALL, callOwner = emX.class,
         call = "qoU(Ljava/lang/Object;)V", occurrence = 1, id = "list-top-open")
   public static void listTopOpen(emX list, Object model) {
      list.qoU(model);                                                 // Bitwig's own
      selectTop(list);
   }

   @Hook(target = aBg.class, method = "cfM(LpPb;I)V", at = At.REPLACE_CALL, callOwner = emX.class,
         call = "qoU(Ljava/lang/Object;)V", occurrence = 1, id = "list-top-section")
   public static void listTopSection(emX list, Object model) {
      list.qoU(model);                                                 // Bitwig's own
      selectTop(list);
   }

   @Hook(target = aBg.class, method = "cfM(LbhI;I)Ldve;", at = At.REPLACE_CALL, callOwner = emX.class,
         call = "qoU(Ljava/lang/Object;)V", occurrence = 1, id = "list-top-build")
   public static void listTopBuild(emX list, Object model) {
      list.qoU(model);                                                 // Bitwig's own
      selectTop(list);
   }

   private static void selectTop(emX list) {
      try {
         ProjectPreview.ui(() -> {
            if (shown(list) && !list.iAj()) {                          // nothing to select yet, or already selected
               Recorder.later(500, () -> {
                  if (shown(list) && !list.iAj()) {
                     Recorder.later(1500, () -> {
                        if (shown(list)) {
                           list.iAj();
                        }
                     });
                  }
               });
            }
         });
      } catch (Throwable t) {
         ProjectPreview.once("selecting the list's top project", t);
      }
   }

   /** Whether the list is still there to select in: not disposed, and on the screen. */
   private static boolean shown(emX list) {
      try {
         return !list.L_() && list.uev();
      } catch (Throwable t) {
         return false;
      }
   }

   /** The list's selection changed: the panel shows the selected project. */
   @Hook(target = aBg.class, method = "cfM(LVGL;)V", at = At.ENTRY, id = "dashboard-selection")
   public static void dashboardSelection(@This aBg page, @Arg(0) VGL change) {
      try {
         Panel panel = panel(page);
         if (panel == null) {
            return;
         }
         File file = null;
         String name = null;
         Object row = change == null ? null : change.MRY();            // the newly selected row
         if (row instanceof emR listRow && listRow.MRY() instanceof yC item) {   // its project
            z2y path = item.tp2();                                     // where the project is
            file = path == null ? null : path.cfM();                   // ... as a file
            name = item.LaE();                                         // the name the list shows
         }
         panel.select(file, name);
      } catch (Throwable t) {
         ProjectPreview.once("following the selection", t);
      }
   }

   /**
    * The two scroll bars Bitwig's multi-line editor makes as it is set up (ecR.MRY(ecL), its two
    * dSG.cfM(IBe): up-and-down first, then across): for the notes card's editor, thin ones that don't widen
    * under the mouse, as the takes' and tasks' lists have (Scrolling.Bar); only while NotesEditor is making
    * its editor (NotesEditor.making). Every other editor in Bitwig gets Bitwig's own.
    */
   @Hook(target = ecR.class, method = "MRY(LecL;)V", at = At.REPLACE_CALL, callOwner = dSG.class,
         call = "cfM(Lcom/bitwig/base/geom/IBe;)LdSG;", occurrence = 1, id = "notes-bar-down")
   public static dSG notesBarDown(IBe direction) {
      return notesBar(direction);
   }

   @Hook(target = ecR.class, method = "MRY(LecL;)V", at = At.REPLACE_CALL, callOwner = dSG.class,
         call = "cfM(Lcom/bitwig/base/geom/IBe;)LdSG;", occurrence = 2, id = "notes-bar-across")
   public static dSG notesBarAcross(IBe direction) {
      return notesBar(direction);
   }

   private static dSG notesBar(IBe direction) {
      try {
         if (NotesEditor.making()) {
            return Scrolling.bar(direction);
         }
      } catch (Throwable t) {
         ProjectPreview.once("the notes' scroll bars", t);
      }
      return dSG.cfM(direction);                                       // Bitwig's own
   }
}
