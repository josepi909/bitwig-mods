package io.github.josepi909.projectpreview;

import bitwig.obf.aBW;                                                  // a window's project view
import bitwig.obf.dpN;                                                  // Bitwig's application: runs code on its UI thread
import bml.api.Bml;
import com.bitwig.flt.document.core.iface.pHd;                          // a project document

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The mod's handle in Patchbay (its log), and the two threads it uses: one reading files, Bitwig's UI thread. */
final class ProjectPreview {
   static final Bml.Mod MOD = mod();

   /** The mod's handle in Patchbay; null if there is none (then nothing is logged, and nothing else fails). */
   private static Bml.Mod mod() {
      try {
         return Bml.mod("project-preview");
      } catch (Throwable t) {
         return null;
      }
   }

   private ProjectPreview() {
   }

   static void log(String message, Throwable t) {
      try {
         if (MOD == null) {
            return;
         }
         if (t == null) {
            MOD.log("Project preview: " + message);
         } else {
            MOD.log("Project preview: " + message, t);
         }
      } catch (Throwable ignored) {
      }
   }

   private static final Set<String> NOTED = ConcurrentHashMap.newKeySet();

   /** One log line per distinct problem, for code Bitwig calls often. */
   static void once(String what, Throwable t) {
      if (NOTED.add(what)) {
         log(what, t);
      }
   }

   /** Reads projects one at a time, off the UI thread (a deep stack: documents nest deeply). */
   private static final ExecutorService READER = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(null, r, "Project preview reader", 16L << 20);
      t.setDaemon(true);
      t.setPriority(Thread.NORM_PRIORITY - 1);
      return t;
   });

   /**
    * Small reads beside a project (its notes and tasks files, whether it is there), off the UI
    * thread and not queued behind a long read of a big project.
    */
   private static final ExecutorService FILES = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Project preview files");
      t.setDaemon(true);
      return t;
   });

   static void files(Runnable work) {
      FILES.execute(() -> {
         try {
            work.run();
         } catch (Throwable t) {
            once("reading beside a project", t);
         }
      });
   }

   /**
    * A take moved to the Trash: on a thread of its own, as it waits for the system (on Windows maybe for the
    * user's answer), so the files thread's reads (a project clicked, the takes looked for) don't wait for
    * it. Until 0.2.0-dev.23 on the files thread: "Reading…" waited up to 30 s behind a Delete.
    */
   private static final ExecutorService TRASHER = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Project preview trash");
      t.setDaemon(true);
      return t;
   });

   static void trashing(Runnable work) {
      TRASHER.execute(() -> {
         try {
            work.run();
         } catch (Throwable t) {
            once("moving a take to the Trash", t);
         }
      });
   }

   static void background(Runnable work) {
      READER.execute(() -> {
         try {
            work.run();
         } catch (Throwable t) {
            once("background work", t);
         }
      });
   }

   /**
    * Runs on Bitwig's UI thread, after the current event. False when it couldn't be posted: as Bitwig quits
    * its UI thread is gone (asyncExec then fails with a NullPointerException), and that is no error.
    */
   static boolean ui(Runnable work) {
      Runnable safe = () -> {
         try {
            work.run();
         } catch (Throwable t) {
            once("UI update", t);
         }
      };
      try {
         dpN.TVZ().asyncExec(safe);
         return true;
      } catch (NullPointerException quitting) {
         return false;                                                 // no UI thread any more: Bitwig is quitting
      } catch (Throwable t) {
         once("posting to the UI thread", t);
         return false;
      }
   }

   /** A window's project document, or null (also while the window has none yet, as it opens). */
   static pHd document(Object window) {
      try {
         return window instanceof aBW view ? view.mtS() : null;
      } catch (Throwable t) {
         return null;                                                  // Bitwig asserts when there is none yet
      }
   }

}
