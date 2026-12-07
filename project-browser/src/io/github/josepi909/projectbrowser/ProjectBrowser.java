package io.github.josepi909.projectbrowser;

import bitwig.obf.dpN;                                                  // Bitwig's application: runs code on its UI thread
import bml.api.Bml;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** The mod's handle in Patchbay (its log), and the threads it uses: the scanner, the artwork reader, the watcher, a timer, Bitwig's UI thread. */
final class ProjectBrowser {
   static final Bml.Mod MOD = mod();

   /** The mod's handle in Patchbay; null if there is none (then nothing is logged, and nothing else fails). */
   private static Bml.Mod mod() {
      try {
         return Bml.mod("project-browser");
      } catch (Throwable t) {
         return null;
      }
   }

   private ProjectBrowser() {
   }

   static void log(String message, Throwable t) {
      try {
         if (MOD == null) {
            return;
         }
         if (t == null) {
            MOD.log("Project browser: " + message);
         } else {
            MOD.log("Project browser: " + message, t);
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

   /** Scans folders and reads projects, one job at a time, off the UI thread (a deep stack: documents nest deeply). */
   private static final ExecutorService SCANNER = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(null, r, "Project browser scanner", 16L << 20);
      t.setDaemon(true);
      t.setPriority(Thread.NORM_PRIORITY - 1);
      return t;
   });

   /** Reads and shrinks the artwork thumbnails, one at a time, apart from the scanner. */
   private static final ExecutorService IMAGES = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Project browser artwork");
      t.setDaemon(true);
      t.setPriority(Thread.NORM_PRIORITY - 1);
      return t;
   });

   /** Counts time for later(): waits only, runs nothing itself. */
   private static final ScheduledExecutorService TIMER = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "Project browser timer");
      t.setDaemon(true);
      return t;
   });

   /** Looks at the chosen version's rating file, apart from the scanner (a scan may be running). */
   private static final ExecutorService WATCHER = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Project browser watcher");
      t.setDaemon(true);
      t.setPriority(Thread.NORM_PRIORITY - 1);
      return t;
   });

   /**
    * dev.36: the small jobs that must not wait for a scan: the library's small files written (a colour, a
    * mark, a folder ticked, a project's opening) and Show in Finder. One at a time, in the order asked, on a
    * thread of their own. Up to dev.35 they shared the scanner's thread: behind a scan of a slow or sleeping
    * disk a colour was written minutes later, or never if Bitwig quit first.
    */
   private static final ExecutorService SMALL = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Project browser saves");
      t.setDaemon(true);
      return t;
   });

   private static final long QUIT_WAIT_MS = 2000;                      // what Bitwig's quit waits for those, at most

   static {
      try {                                                            // as Bitwig quits: the saves asked for so far
         Runtime.getRuntime().addShutdownHook(new Thread(() -> {       // are let finish, for two seconds at the most
            try {                                                      // (an empty job behind them, waited for)
               SMALL.submit(() -> { }).get(QUIT_WAIT_MS, TimeUnit.MILLISECONDS);
            } catch (Throwable stillWriting) {
               // a disk that doesn't answer: Bitwig quits without it
            }
         }, "Project browser saves at exit"));
      } catch (Throwable t) {
         once("the saves at exit", t);
      }
   }

   static void small(Runnable work) {
      SMALL.execute(() -> {
         try {
            work.run();
         } catch (Throwable t) {
            once("a small save", t);
         }
      });
   }

   static void watcher(Runnable work) {
      WATCHER.execute(() -> {
         try {
            work.run();
         } catch (Throwable t) {
            once("watching a file", t);
         }
      });
   }

   static void images(Runnable work) {
      IMAGES.execute(() -> {
         try {
            work.run();
         } catch (Throwable t) {
            once("reading artwork", t);
         }
      });
   }

   /** Runs on Bitwig's UI thread after that many ms. */
   static void later(long ms, Runnable work) {
      try {
         TIMER.schedule(() -> ui(work), ms, TimeUnit.MILLISECONDS);
      } catch (Throwable t) {
         once("waiting", t);
      }
   }

   static void background(Runnable work) {
      SCANNER.execute(() -> {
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
}
