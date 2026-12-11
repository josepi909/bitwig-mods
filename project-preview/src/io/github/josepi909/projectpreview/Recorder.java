package io.github.josepi909.projectpreview;

import bitwig.obf.SEJ;                                                  // a project's transport
import bitwig.obf.aBW;                                                  // a window's project view
import bitwig.obf.aCp;                                                  // a window: its projects, the active one
import bitwig.obf.dAa;                                                  // a button: text and/or icon, and a click action
import bitwig.obf.dnF;                                                  // a padding around one widget: left, right, top, bottom
import bitwig.obf.dnI;                                                  // a holder of one widget, swapped at will
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.eff;                                                  // the theme's colours, by name
import bitwig.obf.oQU;                                                  // the transport's properties: is_playing, play, ...
import com.bitwig.flt.document.core.iface.pHd;                          // a project document
import com.bitwig.flt.document.core.master.g2L;                         // the project document Bitwig opens
import com.bitwig.flt.document.file.iYN;                                // a project's folder

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Bitwig's master recorder, as the mod uses it: the project's own record toggle (what Bitwig's record
 * button in the Project panel runs; the mod's Record button also starts the transport when it is stopped),
 * whether it is recording, for how long, and the record icon's colours (grey, Bitwig Red while recording,
 * as Bitwig shows them).
 *
 * Also the Dashboard's record bar, across the bottom of the MASTER RECORDINGS card: its Record button
 * records the project open in the window, so it shows (and works) only when the clicked project is in that
 * project's folder (where the takes go; the versions saved in a folder share them); otherwise the bar says
 * to open the project. It can be used while the project plays, and shows the time while it records. When
 * a take ends, the card looks again and shows the new take.
 */
final class Recorder {
   private Recorder() {
   }

   static final String RECORD_ICON = "launcher/record.svg";

   /**
    * A widget that follows something only while it is on the screen: Bitwig tells a widget as it comes on
    * (iA_) and goes off (iB_); off the screen, its ticks are skipped (the Dashboard's page, and so its cards,
    * live as long as the window, closed or not).
    */
   interface OnScreen {
      boolean onScreen();
   }

   /**
    * Runs a task on the UI thread twice a second for as long as its owner lives (and Bitwig runs): not while
    * the owner is off the screen (see OnScreen), and not while the last one is still waiting to run (the UI
    * thread is busy: a project loading, say), so they don't pile up.
    *
    * 0.2.0-dev.42: it ends too once the owner, a widget, is disposed (a card replaced by a newer one). Until
    * then only once the owner had been garbage-collected: every card ever shown was still asked twice a
    * second until then. Whether it is disposed is one flag of the widget's, read without asking Bitwig for
    * anything (oDc.L_(), read in its bytecode: a plain field test), so it is read here, off the UI thread.
    */
   private static final ScheduledExecutorService TICK = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "Project preview recorder");
      t.setDaemon(true);
      return t;
   });

   static <T> void follow(T owner, java.util.function.Consumer<T> update) {
      WeakReference<T> ref = new WeakReference<>(owner);
      AtomicReference<ScheduledFuture<?>> self = new AtomicReference<>();
      AtomicBoolean waiting = new AtomicBoolean();
      self.set(TICK.scheduleAtFixedRate(() -> {
         T o = ref.get();
         boolean gone = o == null;
         try {
            gone = gone || o instanceof com.bitwig.ramona.core.oDc object && object.L_();   // disposed
         } catch (Throwable t) {
            // not told: it goes on until its owner is collected, as before
         }
         if (gone) {
            ScheduledFuture<?> f = self.get();
            if (f != null) {
               f.cancel(false);
            }
            return;
         }
         if (o instanceof OnScreen widget && !widget.onScreen() || !waiting.compareAndSet(false, true)) {
            return;                                                    // off the screen, or the last one still waits
         }
         if (!ProjectPreview.ui(() -> {
            waiting.set(false);
            update.accept(o);
         })) {
            ScheduledFuture<?> f = self.get();                         // Bitwig is quitting: no more updates
            if (f != null) {
               f.cancel(false);
            }
         }
      }, 500, 500, TimeUnit.MILLISECONDS));
   }

   static void later(long ms, Runnable work) {
      TICK.schedule(() -> ProjectPreview.ui(work), ms, TimeUnit.MILLISECONDS);
   }

   static boolean active(pHd document) {
      return document != null && document.gG().getBoolValue();
   }

   static long seconds(pHd document) {
      return document == null ? 0 : document.iSl().getIntegerValue() / 1000L;
   }

   /**
    * Bitwig's own master record toggle for the project. Starting a take starts the transport too if it is
    * stopped (so the take isn't silence); stopping a take leaves the transport as it is.
    */
   static void toggle(pHd document) {
      if (document == null) {
         return;
      }
      if (!active(document)) {
         playIfStopped(document);
      }
      document.MDw().run();
   }

   /**
    * The project's transport: "play" if it isn't playing. Its is_playing value and play action are made as
    * the project makes its own (a ramona value or action on the transport object, from the transport's
    * property list).
    */
   static void playIfStopped(pHd document) {
      try {
         if (!(document instanceof g2L project)) {
            return;
         }
         SEJ transport = project.tHK();
         if (transport == null) {
            return;
         }
         if (!new com.bitwig.ramona.core.lBQ(transport, oQU.TMF.LEd()).getBoolValue()) {      // is_playing
            new com.bitwig.ramona.core.cuN(transport, oQU.TMF.JhA()).run();                  // play
         }
      } catch (Throwable t) {
         ProjectPreview.once("starting the transport for a take", t);
      }
   }

   /** The record icon grey, or Bitwig Red while recording. */
   static void colour(dAa button, boolean recording) {
      try {
         eff colours = button.jl_().BAa();
         button.VpW().setValue(recording ? colours.zqN() : colours.Dah());   // icon_color_style
      } catch (Throwable t) {
         ProjectPreview.once("the record icon's colour", t);
      }
   }

   // ------------------------------------------------------------------ the Dashboard's record bar

   /**
    * The Dashboard's record bar for the clicked project, across the bottom of the MASTER RECORDINGS card;
    * the card is told when a take ends.
    */
   static dve dashboardBar(File project, TakesCard card) {
      try {
         Bar bar = new Bar(project, card);
         ProjectPreview.ui(bar::update);                               // dev.40: once it is on the page, not half
         Recorder.later(60, bar::update);                              // a second later at the card's first tick
         card.bar = bar::update;                                       // kept, and ticked, by the card (its button isn't always shown)
         return bar.holder;
      } catch (Throwable t) {
         ProjectPreview.once("the Dashboard's record bar", t);
         return Panel.small("");
      }
   }

   /**
    * Small text in the accent orange (0.2.0-dev.39: "this can be in orange text in place of the record
    * button"; grey at the bar's bottom left until then).
    */
   private static dve orange(String words) {
      bitwig.obf.dut text = Panel.small(words);
      try {
         bitwig.obf.eeY accent = Panel.theme().BAa().cfM("Accent (default)");
         if (accent != null) {
            text.Hnt((bitwig.obf.ejt) accent);
         }
      } catch (Throwable t) {
         ProjectPreview.once("the record bar's orange words", t);
      }
      return text;
   }

   /** Whether two folders are one, as the file system has it: found once for each pair (while Bitwig runs). */
   private static final java.util.Map<String, Boolean> SAME = new java.util.concurrent.ConcurrentHashMap<>();

   private static final class Bar {
      final File project;
      final TakesCard card;
      final dAa button;                                                // "Record": as wide as its dot and word, centred
      final dAa stop;                                                  // while recording: its time, across the bar
      final dve idle;                                                  // the Record button in its row
      File openFolder;                                                 // the open project's folder last looked at
      Boolean openSame;                                                // ... and whether it is the project's (null:
                                                                       // being found out, on the files thread)
      boolean known;                                                   // whether document() could tell
      final dnI holder = dnI.meo();                                    // the button, or why there is none
      Boolean shownMine;
      Boolean shownActive;
      long shownSeconds = -1;
      long checkedAt;                                                  // when the Record-to folder was last looked at

      Bar(File project, TakesCard card) {
         this.project = project;
         this.card = card;
         button = dAa.cfM("Record", this::click);
         button.TMF(RECORD_ICON);
         stop = dAa.cfM("Recording", this::click);
         stop.TMF(RECORD_ICON);
         // dev.30 ("record button size did not change earlier"): centred alone left it as wide as the bar (a text
         // button takes all the width it is given); in a box of its own width it can't.
         idle = Panel.centred(new Panel.Box(button, 104, 23));
         holder.cfM(Panel.small("…"));                                 // until it is known whose project this is
      }

      /**
       * The project open in the bar's window, when the clicked project is in its folder. Whether it is, is
       * found out on the files thread (the folders as the file system has them: links, case), once for each
       * folder the window's project is in; until then {@code known} is false.
       */
      private pHd document() {
         known = true;
         aCp window = aCp.Hnt(holder);                                 // the holder is always on the card
         if (window == null) {
            known = false;                                             // not on the page yet (dev.40): asked again
            return null;
         }
         aBW view = window.Dah();
         pHd document = ProjectPreview.document(view);
         if (!(document instanceof g2L open)) {
            return null;
         }
         iYN directory = open.iHb();                                   // null until it is saved
         File at = directory == null ? null : directory.cfM();
         if (at == null) {
            return null;
         }
         if (!at.equals(openFolder)) {                                 // looked up once for each folder (it reads the disk)
            openFolder = at;
            File asked = at;
            // 0.2.0-dev.40 ("takes a few seconds for the new orange text to show.. can we get rid of that
            // lag"): the bar waited for the files thread, which is busy reading the project just clicked.
            // Now it goes by the answer found before for these two folders, or by the paths as they are
            // written, at once; the file system's answer (links, case) corrects it if it differs.
            String key = asked.getPath() + "\n" + project.getParent();
            Boolean before = SAME.get(key);
            openSame = before != null ? before
                  : asked.getAbsoluteFile().equals(project.getAbsoluteFile().getParentFile());
            if (before == null) {
               ProjectPreview.files(() -> {
                  boolean same = canonical(asked).equals(canonical(project.getParentFile()));
                  if (SAME.size() > 500) {
                     SAME.clear();
                  }
                  SAME.put(key, same);
                  ProjectPreview.ui(() -> {
                     if (asked.equals(openFolder)) {
                        openSame = same;
                     }
                  });
               });
            }
         }
         if (openSame == null) {
            known = false;
            return null;
         }
         return openSame ? document : null;
      }

      private void click() {
         try {
            toggle(document());
            update();
         } catch (Throwable t) {
            ProjectPreview.once("the Dashboard's record button", t);
         }
      }

      void update() {
         try {
            pHd document = document();
            if (!known) {
               return;                                                 // as it was, until the folders are compared
            }
            boolean mine = document != null;
            long now = System.nanoTime();
            if (mine && openFolder != null && (checkedAt == 0 || now - checkedAt > CHECK_EVERY_NS)) {
               checkedAt = now;                                        // dev.42: so a take started here finds the
               checkSoon(openFolder);                                  // folder looked at already (see takeFile)
            }
            boolean active = active(document);
            long secs = active ? seconds(document) : 0;
            if (shownMine != null && mine == shownMine && active == shownActive && secs == shownSeconds) {
               return;
            }
            boolean ended = Boolean.TRUE.equals(shownActive) && !active;
            boolean whose = shownMine == null || mine != shownMine     // the button comes or goes,
                  || (mine && !Boolean.valueOf(active).equals(shownActive));   // or one takes the other's place
            shownMine = mine;
            shownActive = active;
            shownSeconds = secs;
            if (active) {
               stop.IwV("Recording  " + Recordings.minutes(secs) + "  (click to stop)");
            }
            if (whose) {                                               // 0.2.0-dev.21: the words at the bar's bottom, on
               holder.cfM(!mine                                        // the tasks' count's line; "Record" small, centred
                     ? Panel.centred(new Panel.Middle(orange("Open this project to record it"),
                           TakesCard.BAR_HEIGHT))                       // dev.39: orange, where Record would be
                     : active ? stop : idle);
            }
            if (mine) {
               colour(active ? stop : button, active);
            }
            if (ended && card != null) {
               card.relook();                                          // the take just written
               later(1500, card::relook);                              // ... once Bitwig has finished it
            }
         } catch (Throwable t) {
            ProjectPreview.once("following the master recorder (Dashboard)", t);
         }
      }
   }

   /**
    * Where a new take is written (0.2.0-dev.24): Bitwig's own file for it (the project's master-recordings
    * folder, "<project> - date time.wav"), or a file of that name in the folder picked for the project in the
    * gear's panel (Sources.recordTo), made if it isn't there. Bitwig's own whenever anything is amiss: no
    * folder picked, a project never saved, a folder that can't be made or written to. Never throws.
    * Called as the recording starts, on the UI thread (the hook "record-to" in ProjectPreviewHooks).
    *
    * 0.2.0-dev.42, to keep the disk off the UI thread here (a disk asleep held Bitwig's window up as Record
    * was clicked):
    * - Which folder: from the project's list as it is held (Sources.recordToIn), never read here. It is held
    *   once the project has been shown in the Dashboard, or its folders changed in the gear's panel, or the
    *   record bar has looked (check). If it isn't (a project opened from the File menu and never shown), the
    *   files thread reads it and this waits for it, LIST_WAIT_MS at the most; not read by then, this take
    *   goes to Bitwig's own folder (logged), and the next finds the list held.
    * - Whether the folder is there and can be written to: not asked when a look off the UI thread (check)
    *   found it so within the last CHECK_GOOD_NS (60 s); else asked here, as before.
    */
   static File takeFile(g2L project, File own) {
      try {
         if (project == null || own == null) {
            return own;
         }
         iYN directory = project.iHb();                                // null until the project is saved
         File folder = directory == null ? null : directory.cfM();
         if (folder == null) {
            return own;
         }
         if (!Sources.known(folder)) {                                 // not read yet: read off this thread
            java.util.concurrent.CompletableFuture<Boolean> read = new java.util.concurrent.CompletableFuture<>();
            ProjectPreview.files(() -> {
               try {
                  Sources.prime(folder);
               } finally {
                  read.complete(Boolean.TRUE);
               }
            });
            try {
               read.get(LIST_WAIT_MS, TimeUnit.MILLISECONDS);
            } catch (Throwable t) {                                    // not in time: read for the next take
               ProjectPreview.log("recording to Bitwig's own folder: this project's Record-to folder wasn't read"
                     + " in time (" + folder + ")", null);
               return own;
            }
         }
         File to = Sources.recordToIn(folder);
         if (to == null) {
            return own;
         }
         Long good = CHECKED.get(to.getPath());
         if (good == null || System.nanoTime() - good > CHECK_GOOD_NS) {   // not looked at lately: now, as before
            if (!to.isDirectory() && !to.mkdirs() && !to.isDirectory()) {
               ProjectPreview.log("recording to Bitwig's own folder: couldn't make " + to, null);
               return own;
            }
            if (!to.canWrite()) {
               ProjectPreview.log("recording to Bitwig's own folder: can't write to " + to, null);
               return own;
            }
         }
         File take = new File(to, RecordAll.takeName(to, folder, own.getName()));   // 0.2.1-dev.1: named after the
                                                                       // project's folder in the override's shared one
         ProjectPreview.log("recording to " + take, null);
         return take;
      } catch (Throwable t) {
         ProjectPreview.once("the folder a take is recorded to", t);
         return own;
      }
   }

   private static final long LIST_WAIT_MS = 250;                      // the most takeFile waits for a list's read
   private static final long CHECK_GOOD_NS = 60_000_000_000L;         // how long a folder found good stays so
   private static final long CHECK_EVERY_NS = 20_000_000_000L;        // the record bar looks again this often

   /**
    * Each Record-to folder found there and writable by check(), off the UI thread: its path, and when
    * (System.nanoTime()). One found amiss is taken out, so takeFile asks for itself.
    */
   private static final java.util.Map<String, Long> CHECKED = new java.util.concurrent.ConcurrentHashMap<>();

   /**
    * Off the UI thread (0.2.0-dev.42): a project folder's list read if it isn't held, and its Record-to
    * folder, if it has one, looked at: there, and can be written to. Nothing is made here (takeFile makes a
    * folder that isn't there, as a take starts). Never throws.
    */
   static void check(File projectFolder) {
      try {
         if (projectFolder == null) {
            return;
         }
         Sources.prime(projectFolder);
         File to = Sources.recordToIn(projectFolder);
         if (to == null) {
            return;
         }
         if (to.isDirectory() && to.canWrite()) {
            if (CHECKED.size() > 200) {
               CHECKED.clear();                                        // a bound: a few folders at the most
            }
            CHECKED.put(to.getPath(), System.nanoTime());
         } else {
            CHECKED.remove(to.getPath());
         }
      } catch (Throwable t) {
         ProjectPreview.once("looking at the folder takes are recorded to", t);
      }
   }

   /** check(), on the files thread: called on the UI thread (the record bar, a folder picked). Never throws. */
   static void checkSoon(File projectFolder) {
      try {
         if (projectFolder != null) {
            ProjectPreview.files(() -> check(projectFolder));
         }
      } catch (Throwable t) {
         ProjectPreview.once("asking for a look at the folder takes are recorded to", t);
      }
   }

   private static File canonical(File f) {
      try {
         return f.getCanonicalFile();
      } catch (Throwable t) {
         return f.getAbsoluteFile();
      }
   }
}
