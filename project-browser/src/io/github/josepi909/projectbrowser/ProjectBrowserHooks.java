package io.github.josepi909.projectbrowser;

import bitwig.obf.aBg;                                                  // the Dashboard's projects page (Recent, My Projects, My Templates)
import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dWe;                                                  // the page's switcher: the list, Quick Start, (the browser)
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.pPb;                                                  // a list the page shows (Recent, My Projects, My Templates)
import bml.api.Arg;
import bml.api.At;
import bml.api.Hook;
import bml.api.This;
import com.bitwig.flt.app.Ac;                                           // Bitwig's "open a project" task
import com.bitwig.flt.prefs.dWm;                                        // Bitwig's Recent Projects list

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Every hook of Project Browser.
 *
 * The Dashboard's projects page (aBg) builds itself once per window, in aBg.MRY(aBl): its switcher (ucQ, a
 * dWe) gets the list column, then Quick Start (dWe.HL, occurrences 1 and 2), and the left column is
 * dWb.MRY(7, [Quick Start, Recent Projects, My Projects, My Templates, a gap, the buttons…]) (occurrence 2;
 * Project Preview replaces occurrence 3, the page's column). The browser's page goes into the switcher after
 * Quick Start (its third child), and its entry into the left column after My Templates. Bitwig's own
 * entries and lists are left as they are.
 */
public final class ProjectBrowserHooks {
   private ProjectBrowserHooks() {
   }

   /** The page being built, for the build's calls below (they get no page of their own). */
   private static final ThreadLocal<aBg> BUILDING = new ThreadLocal<>();

   /**
    * Each window's page and its browser. Both held weakly (the browser holds its page, so a plain value would
    * keep the key, and the pair, for good): a page Bitwig lets go of goes, its browser with it. The browser
    * lives as long as its page: it is a widget in the page's switcher.
    */
   private static final Map<aBg, WeakReference<BrowserPage>> PAGES = Collections.synchronizedMap(new WeakHashMap<>());

   private static BrowserPage browser(aBg page) {
      WeakReference<BrowserPage> ref = page == null ? null : PAGES.get(page);
      return ref == null ? null : ref.get();
   }

   @Hook(target = aBg.class, method = "MRY(LaBl;)V", at = At.ENTRY, id = "page-build")
   public static void pageBuild(@This aBg page) {
      try {
         BUILDING.set(page);
      } catch (Throwable t) {
         ProjectBrowser.once("noting the page being built", t);
      }
   }

   /** Quick Start goes into the switcher (Bitwig's own call), then the browser's page after it. */
   @Hook(target = aBg.class, method = "MRY(LaBl;)V", at = At.REPLACE_CALL,
         callOwner = dWe.class, call = "HL(Ldve;)V", occurrence = 2, id = "browser-page")
   public static void browserPage(dWe switcher, dve quickStart) {
      switcher.HL(quickStart);                                         // Bitwig's own
      try {
         aBg page = BUILDING.get();
         if (page != null && switcher.Wby() == Bridge.PAGE) {         // the list and Quick Start in, nothing else
            BrowserPage browser = new BrowserPage(page);
            switcher.HL(browser);
            PAGES.put(page, new WeakReference<>(browser));
         } else {
            ProjectBrowser.log("the page's switcher wasn't as expected; no browser added", null);
         }
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't add the browser's page", t);
      }
   }

   /** The left column, with the browser's entry after My Templates (only if its page was added). */
   @Hook(target = aBg.class, method = "MRY(LaBl;)V", at = At.REPLACE_CALL,
         callOwner = dWb.class, call = "MRY(I[Ldve;)LdWb;", occurrence = 2, id = "left-column")
   public static dWb leftColumn(int gap, dve[] items) {
      dve[] parts = items;
      try {
         aBg page = BUILDING.get();
         BUILDING.remove();
         BrowserPage browser = browser(page);
         if (browser != null && items != null && items.length > 4) {
            dve entry = Bridge.entry(page, () -> {
               try {
                  Bridge.showPage(page, browser.lastList);
                  browser.shown();
               } catch (Throwable t) {
                  ProjectBrowser.log("couldn't show the browser", t);
               }
            });
            dve[] more = new dve[items.length + 1];
            System.arraycopy(items, 0, more, 0, 4);                    // Quick Start, Recent, My Projects, My Templates
            more[4] = entry;
            System.arraycopy(items, 4, more, 5, items.length - 4);     // the gap and the buttons
            parts = more;
            ProjectBrowser.log("added to the Dashboard", null);
            dWb column = withFilters(gap, more, browser);
            if (column != null) {
               return column;
            }
            browser.sideIntoPage();                                    // as up to dev.19: left of the list
         }
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't add the browser's entry", t);
         parts = items;
      }
      return dWb.MRY(gap, parts);
   }

   /**
    * dev.20: the left column with the browser's filters under the entries. The same column as Bitwig's
    * (dWb.MRY(gap, ...) is a column with that gap), holding the five entries, then the filters' panel taking
    * the room that is left, then Bitwig's own gap and buttons in a column of their own with the same gap: the
    * browser hides that box as a whole while its filters show, so Bitwig's own showing and hiding of the
    * buttons inside it (Upgrade…, Exit Demo Mode) goes on as before. Null if it can't be made.
    */
   private static dWb withFilters(int gap, dve[] parts, BrowserPage browser) {
      try {
         dve[] entries = new dve[5];
         System.arraycopy(parts, 0, entries, 0, 5);
         dve[] rest = new dve[parts.length - 5];
         System.arraycopy(parts, 5, rest, 0, rest.length);
         dve panel = browser.sidePanel();
         dWb buttons = dWb.MRY(gap, rest);
         dWb column = dWb.MRY(gap, entries);
         column.cfM(panel, 1.0f);                                      // the room under the entries
         column.HL(buttons);
         browser.inLeftColumn(buttons);
         ProjectBrowser.log("filters added to the Dashboard's left column", null);
         return column;
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't put the filters in the left column", t);
         return null;
      }
   }

   /** The page opens a section that isn't a list (Quick Start): the left column is Bitwig's again. */
   @Hook(target = aBg.class, method = "cfM(I)V", at = At.ENTRY, id = "section-other")
   public static void sectionOther(@This aBg page) {
      try {
         BrowserPage browser = browser(page);
         if (browser != null) {
            browser.leftColumn(false);
         }
      } catch (Throwable t) {
         ProjectBrowser.once("noting the page's section", t);
      }
   }

   /** The page opens one of Bitwig's lists: noted, to open it again under the browser when its entry is chosen. */
   @Hook(target = aBg.class, method = "cfM(LpPb;I)V", at = At.ENTRY, id = "section-list")
   public static void sectionList(@This aBg page, @Arg(0) pPb list, @Arg(1) int index) {
      try {
         BrowserPage browser = browser(page);
         if (browser != null) {
            if (index != Bridge.ENTRY && list != null) {
               browser.lastList = list;
            }
            if (index != Bridge.ENTRY) {
               browser.leaving();                                      // dev.36: the list's own selection shown again
            }
            browser.leftColumn(index == Bridge.ENTRY);                // dev.20: its filters in the left column, or not
         }
      } catch (Throwable t) {
         ProjectBrowser.once("noting the page's list", t);
      }
   }

   /**
    * Bitwig has opened a project (its open task's last step puts it at the top of Recent Projects): the
    * time is noted in the library's opened.tsv, and the browsers' lists know it at once.
    */
   @Hook(target = Ac.class, method = "MRY()V", at = At.REPLACE_CALL,
         callOwner = dWm.class, call = "Hnt(Ljava/lang/String;)V", occurrence = 1, id = "project-opened")
   public static void projectOpened(dWm recent, String path) {
      recent.Hnt(path);                                                // Bitwig's own
      try {
         long when = System.currentTimeMillis();
         ProjectBrowser.small(() -> Library.recordOpen(path, when));   // dev.36: not behind a scan
         List<BrowserPage> browsers = new ArrayList<>();
         synchronized (PAGES) {
            for (WeakReference<BrowserPage> ref : PAGES.values()) {
               BrowserPage browser = ref.get();
               if (browser != null) {
                  browsers.add(browser);
               }
            }
         }
         for (BrowserPage browser : browsers) {
            ProjectBrowser.ui(() -> browser.opened(path, when));       // the page's own thread, whichever this is
         }
      } catch (Throwable t) {
         ProjectBrowser.once("noting a project's opening", t);
      }
   }

   /**
    * 0.3.0-dev.1 (asked: "is there a switch we can set so that when bitwig opens it starts in our browser", then
    * "tick box - with 'start bitwig with this view'"): the Dashboard's project page picks what it shows first
    * as the last step of its making (aBg.MRY(aBl) calls the private aBg.LzO() at 449, after the left column at
    * 443: Recent Projects, or Quick Start with no recent project; the page is made once a run: one "added to
    * the Dashboard" a log). Bitwig's pick stays as it is; then, if the tick box is on (Library.startHere, read off
    * the UI thread), the browser's entry is chosen as a click on it does (Bridge.showPage, browser.shown), unless
    * something else was chosen meanwhile (the page's chosen entry, fJR, still Bitwig's pick). aBg's LzO()V: dve
    * has a private LzO()Ldve; (another descriptor), aBg has no subclass of its own making the call. Bitwig's own
    * call stays outside the catch.
    */
   @Hook(target = aBg.class, method = "MRY(LaBl;)V", at = At.REPLACE_CALL, callOwner = aBg.class,
         call = "LzO()V", occurrence = 1, id = "start-view")
   public static void startView(aBg page) {
      page.LzO();                                                      // Bitwig's own: its first pick
      try {
         BrowserPage browser = browser(page);
         if (browser == null) {
            return;
         }
         Object picked = page.fJR.getValue();                          // the entry Bitwig chose (0: Recent Projects)
         ProjectBrowser.background(() -> {
            if (!Library.startHere()) {
               return;
            }
            ProjectBrowser.ui(() -> {
               try {
                  if (!java.util.Objects.equals(page.fJR.getValue(), picked)) {
                     ProjectBrowser.log("start with this view: something else was chosen first; left as it is", null);
                     return;
                  }
                  Bridge.showPage(page, browser.lastList);
                  browser.shown();
                  ProjectBrowser.log("Bitwig started with the browser's view (Start Bitwig with this view)", null);
               } catch (Throwable t) {
                  ProjectBrowser.log("couldn't start with the browser's view", t);
               }
            });
         });
      } catch (Throwable t) {
         ProjectBrowser.once("starting with the browser's view", t);
      }
   }
}
