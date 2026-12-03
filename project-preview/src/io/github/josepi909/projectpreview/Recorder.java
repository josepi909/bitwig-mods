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
         if (o == null) {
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
         if (card != null) {
            card.bar = bar::update;                                    // kept, and ticked, by the card (its button isn't always shown)
         } else {
            follow(bar, Bar::update);
         }
         return bar.holder;
      } catch (Throwable t) {
         ProjectPreview.once("the Dashboard's record bar", t);
         return Panel.small("");
      }
   }

   private static final class Bar {
      final File project;
      final TakesCard card;
      final dAa button;
      File openFolder;                                                 // the open project's folder last looked at
      Boolean openSame;                                                // ... and whether it is the project's (null:
                                                                       // being found out, on the files thread)
      boolean known;                                                   // whether document() could tell
      final dnI holder = dnI.meo();                                    // the button, or why there is none
      Boolean shownMine;
      Boolean shownActive;
      long shownSeconds = -1;

      Bar(File project, TakesCard card) {
         this.project = project;
         this.card = card;
         button = dAa.cfM("Record", this::click);
         button.TMF(RECORD_ICON);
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
         aBW view = window == null ? null : window.Dah();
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
            openSame = null;
            File asked = at;
            ProjectPreview.files(() -> {
               boolean same = canonical(asked).equals(canonical(project.getParentFile()));
               ProjectPreview.ui(() -> {
                  if (asked.equals(openFolder)) {
                     openSame = same;
                  }
               });
            });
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
            boolean active = active(document);
            long secs = active ? seconds(document) : 0;
            if (shownMine != null && mine == shownMine && active == shownActive && secs == shownSeconds) {
               return;
            }
            boolean ended = Boolean.TRUE.equals(shownActive) && !active;
            boolean whose = shownMine == null || mine != shownMine;     // the button comes or goes
            shownMine = mine;
            shownActive = active;
            shownSeconds = secs;
            if (whose) {
               holder.cfM(mine ? button : dnF.cfM(Panel.small("Open this project to record it"), 2, 0, 4, 2));
            }
            button.IwV(active ? "Recording  " + Recordings.minutes(secs) + "  (click to stop)" : "Record");
            colour(button, active);
            if (ended && card != null) {
               card.relook();                                          // the take just written
               later(1500, card::relook);                              // ... once Bitwig has finished it
            }
         } catch (Throwable t) {
            ProjectPreview.once("following the master recorder (Dashboard)", t);
         }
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
