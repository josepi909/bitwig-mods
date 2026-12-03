package io.github.josepi909.projectpreview;

import bitwig.obf.AWA;                                                  // Bitwig's file preview player (the browser's)
import bitwig.obf.aBW;                                                  // a window's project view
import bitwig.obf.aCp;                                                  // a window: its projects, the active one
import bitwig.obf.aXa;                                                  // the browser's preview strip: play, stop, waveform
import bitwig.obf.dAa;                                                  // a button: text and/or icon, and a click action
import bitwig.obf.dKW;                                                  // a context menu, as it is made
import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dnF;                                                  // a padding around one widget: left, right, top, bottom
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.dnI;                                                  // a holder of one widget, swapped at will
import bitwig.obf.duG;                                                  // a window's root widget
import bitwig.obf.eeY;                                                  // a theme colour
import bitwig.obf.eff;                                                  // the theme's colours
import bitwig.obf.eoV;                                                  // a mouse event
import bitwig.obf.iok;                                                  // a colour
import com.bitwig.base.geom.IBe;                                        // a box's direction
import com.bitwig.base.geom.tfK;                                        // a size: width, height
import com.bitwig.flt.app.CHR;                                          // the application
import com.bitwig.flt.document.core.iface.pHd;                          // a project document
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface
import com.bitwig.graphics.xWe;                                         // its rounded-rectangle helper

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The Dashboard's MASTER RECORDINGS card, at the right of the info line, tiles and notes (as tall as they
 * are): the project folder's takes, newest first, two lines each: a play icon (a stop icon while that take
 * plays) in a column of its own, the take's name (its file's, cut with an ellipsis when too long), and under
 * it the date and time it was recorded, its length at the right; a star at the right of the name (Bitwig's
 * browser stars; starred takes are listed in the folder's master-recordings/favourites.txt). As many takes
 * at a time as the card has
 * room for over the strip and the record bar; with more, arrows in the header turn the page (right: older,
 * left: newer).
 *
 * With a project open in the window, a take plays in Bitwig's own file preview player, as the browser's:
 * one for each project, made in it as the card first shows takes there and kept, as the browser's is, until
 * the project closes. Its strip (play, stop, the take's waveform; click in it to play from there) sits
 * under the takes, the newest take loaded in it (not played) so its waveform shows at once, and the sound
 * goes where the browser's previews go. When the card goes off the screen, or
 * that project closes or is no longer the window's, the strip leaves the card and is disposed (the strip
 * draws from its project: drawn from a closed one it crashes Bitwig); the player stays in its project
 * (Bitwig would take a player out of its project as its last strip goes, and doing that as the window
 * changed projects crashed Bitwig's audio engine). The next take played makes a new strip, on that
 * project's player. With no project open a take plays on the mod's own player (see Player), without a
 * strip. Clicking a take's icon plays it (and stops any
 * other); clicking it again stops it.
 *
 * Right-click a take for Rename…: Bitwig's name prompt, the name as the row shows it; the file is renamed
 * beside the others (".wav" and the recorder's date kept, so the take keeps its time and its place).
 *
 * Under it all, across the card, the record bar (see Recorder). The takes are looked for off the UI
 * thread, again every two seconds while the card is on the screen (a take renamed or removed in the Finder
 * shows), and when a take recorded with the bar ends. Playback stops when the card goes (another
 * project is clicked, or the Dashboard closes).
 */
final class TakesCard extends dWb implements Recorder.OnScreen {
   private static final String HOVER = "Hover Icon button (brighter)";
   private static final int FIRST_FIT = 4;     // takes a page, until the room is measured
   private static final long PLAY_WIDTH = 20;  // the play icons' column
   private static final long ROW_HEIGHT = 19;  // a play icon, beside the name
   private static final long STAR_WIDTH = 20;  // the stars' column, at the right
   private static final long TAKE_HEIGHT = 34; // a take: its name, then when and how long
   private static final long STRIP_HEIGHT = 42; // Bitwig's preview strip (38 px), or a word in its place: fixed,
   private static final long BAR_HEIGHT = 24;   // ... as is the record bar's (a button, or a word), so the
                                                // card doesn't move as they come
   private static final long WANT_NS = 120_000_000_000L;   // how long a take clicked during a load waits for it

   private final File project;
   private final long width;
   private final long height;
   private final dnI header = dnI.meo();
   private final dnI list = dnI.meo();
   private final dAa newer;
   private final dAa older;
   private final dnI strip = dnI.meo();       // Bitwig's preview strip, or a word on it
   private AWA bitwig;                        // Bitwig's preview player in the open project; null: none (yet)
   private pHd playerProject;                 // the project it was made in
   private Guard guard;                       // the strip, as the card holds it
   Runnable bar;                              // the record bar under it all (see Recorder): kept, and ticked, by the card
   private volatile boolean onScreen;         // set as Bitwig tells the card it comes on (iA_) or goes off (iB_) the
                                              // screen: false until then, so a card built hidden makes no player
   private String loaded;                     // the take loaded in it
   private String loadedVersion;              // ... its size and time then (a take written to since is read again)
   private boolean preloadPending;            // the newest take waits: a take was being recorded
   private String notice;                     // a word in the header for a while (a rename that failed)
   private long noticeUntil;
   private String wanted;                     // a take clicked while the player was loading another, to play once loaded
   private long wantedAt;
   private Boolean shownPlaying;              // whether it played when the icons were last drawn
   private boolean hinted;
   private boolean makeFailed;                // making the player failed: not tried again until a take is clicked
   private boolean relooking;                 // a look for the takes is under way, off the UI thread
   private int ticks;
   private List<Recordings.Take> takes = new ArrayList<>();
   private int page;
   private int fit = FIRST_FIT;               // takes a page: as many as there is room for (measured as drawn)
   private boolean looked;

   TakesCard(File project, long width, long height) {
      super();
      this.project = project;
      this.width = width;
      this.height = height;
      this.fit = FIT.getOrDefault(false, FIRST_FIT);
      FzB(IBe.MRY);                                                    // a column
      H_();
      newer = dAa.mtS();
      newer.TMF("stepper_arrow_left.svg");
      newer.Hnt(() -> turn(-1));
      newer.tp2(HOVER);
      older = dAa.mtS();
      older.TMF("stepper_arrow_right.svg");
      older.Hnt(() -> turn(+1));
      older.tp2(HOVER);
      dWb top = dWb.IwV(2);                                            // a row: the label, then the arrows
      top.cfM(header, 1.0f);
      top.HL(newer);
      top.HL(older);
      strip.cfM(Panel.small(""));
      dWb column = dWb.UNj(6);
      column.HL(top);
      column.cfM(new TakeArea(), 1.0f);                                // the takes: the room the card has left
      column.HL(new Panel.Box(strip, listWidth(), STRIP_HEIGHT));      // the preview strip under them
      column.HL(new Panel.Box(Recorder.dashboardBar(project, this), listWidth(), BAR_HEIGHT));   // the record bar
      HL(dnF.cfM(column, 10, 10, 9, 8));
      refresh();
      relook();
      Recorder.follow(this, TakesCard::tick);                          // twice a second while it is on the screen
   }

   @Override
   public boolean onScreen() {
      return onScreen;
   }

   @Override
   public void iA_() {                                                 // protected in Bitwig; public in the compile jar
      onScreen = true;
      try {
         super.iA_();
      } catch (Throwable t) {
         ProjectPreview.once("the takes card coming on the screen", t);
      }
   }

   /** The takes a page last measured, with Bitwig's strip under them and without: a new card starts so. */
   private static final Map<Boolean, Integer> FIT = new java.util.concurrent.ConcurrentHashMap<>();

   /** The takes' width: the card's, inside its padding. */
   private long listWidth() {
      return Math.max(40L, width - 20);
   }

   /** The project open in the card's window, or null. */
   private pHd document() {
      aCp window = aCp.Hnt(this);
      aBW view = window == null ? null : window.Dah();
      return ProjectPreview.document(view);
   }

   /**
    * Twice a second, while the card is on the screen: once it is in a window with a project open and has
    * takes, Bitwig's preview player and its strip are made, the newest take loaded; the icons follow the
    * player (a take that ends turns its icon back to play). Every two seconds the takes are looked for again.
    */
   private void tick() {
      try {
         if (bar != null) {
            bar.run();                                                 // the record bar (it catches its own)
         }
         if (++ticks % 4 == 0) {
            relook();                                                  // renamed, removed or added in the Finder
         }
         checkPlayer();
         if (bitwig == null && !makeFailed && looked && !takes.isEmpty() && document() != null) {
            makePlayer();
            preload();
         }
         playWanted();
         if (preloadPending) {
            preload();                                                 // a take was being recorded: the newest, now
         }
         if (notice != null && System.nanoTime() > noticeUntil) {
            notice = null;
            refresh();
         }
         if (bitwig == null && !hinted && document() == null) {
            hinted = true;
            strip.cfM(dnF.cfM(Panel.small("Open a project to scrub takes in Bitwig's preview player"), 2, 0, 4, 0));
         }
         boolean playing = bitwig != null && bitwig.tp2();
         if (shownPlaying == null || playing != shownPlaying) {
            shownPlaying = playing;
            refresh();
         }
      } catch (Throwable t) {
         ProjectPreview.once("Bitwig's preview player", t);
      }
   }

   /**
    * Bitwig's preview player (and its strip), in the project open in the card's window: made as the card
    * first shows takes there (a project with no takes gets none), or as a take is clicked.
    */
   private void makePlayer() {
      aXa made = null;
      try {
         pHd document = onScreen ? document() : null;                  // none for a card off the screen (or built hidden)
         if (document != null && alive(document)) {
            bitwig = playerFor(document);
            playerProject = document;
            made = aXa.cfM(bitwig);
            guard = new Guard(made, document);
            strip.cfM(guard);
            fit = FIT.getOrDefault(true, fit);                         // the strip takes some of the room
         }
      } catch (Throwable t) {
         bitwig = null;
         playerProject = null;
         guard = null;
         makeFailed = true;
         ProjectPreview.once("making Bitwig's preview player", t);
         try {
            if (made != null && !made.L_()) {
               made.iy_();                                             // a strip made but not shown: disposed
            }
         } catch (Throwable ignored) {
         }
      }
   }

   /** Each open project's player for the takes (weak: a closed project goes, and its player with it). */
   private static final Map<pHd, WeakReference<AWA>> PLAYERS = Collections.synchronizedMap(new WeakHashMap<>());

   /**
    * The project's player for the takes: made when first needed, as the browser makes its own (one for this
    * user), and kept, as the browser's is, until the project closes. A player counts the strips it is in,
    * and Bitwig takes it out of its project as the last one goes; this one is counted once more (AWA.FzB,
    * what a strip does as it is put in), so it stays: its strips come and go, and taking a player out of
    * a project as the window changed projects crashed Bitwig's audio engine.
    */
   private static AWA playerFor(pHd document) {
      WeakReference<AWA> ref = PLAYERS.get(document);
      AWA player = ref == null ? null : ref.get();
      if (player != null && !gone(player)) {
         return player;
      }
      player = document.MRY(CHR.Grk().Ktv()).cfM();                    // a player for this user, as the browser's
      player.FzB();                                                    // kept in the project, whatever its strips do
      PLAYERS.put(document, new WeakReference<>(player));
      ProjectPreview.log("made Bitwig's preview player in the open project (kept until it closes)", null);
      return player;
   }

   /** Whether a player has been disposed (its project closed). */
   private static boolean gone(AWA player) {
      try {
         return player instanceof com.bitwig.ramona.core.oDc object && object.L_();
      } catch (Throwable t) {
         return true;
      }
   }

   /**
    * The player belongs to the project it was made in. Once that project is closed (another opened in its
    * place, say) or is no longer the one open in the card's window, the player and its strip go: Bitwig's
    * strip draws from its project, and drawing from a closed one crashes Bitwig.
    */
   private void checkPlayer() {
      if (bitwig != null && (!alive(playerProject) || playerProject != document())) {
         dropPlayer(!alive(playerProject) ? "its project closed" : "the window has another project");
      }
   }

   /**
    * Lets go of Bitwig's preview strip: its take stops, and the strip leaves the card and is disposed (it signs
    * itself up to two of Bitwig's settings, the browser's auto-play and import mode, and only its disposal
    * signs it off: kept, it would keep its project too, closed or not). While the strip's project is open,
    * Bitwig disposes it as it leaves the card, as Bitwig does its own; once that project has closed, only the
    * strip's settings are let go (its player went with the project). The player itself stays in its project
    * (see playerFor); the next take played makes a new strip. Each time is logged, with why.
    */
   private void dropPlayer(String why) {
      if (bitwig == null) {
         return;
      }
      ProjectPreview.log("the takes card lets go of Bitwig's preview strip: " + why, null);
      AWA player = bitwig;
      pHd made = playerProject;
      Guard old = guard;
      bitwig = null;
      playerProject = null;
      guard = null;
      loaded = null;
      loadedVersion = null;
      wanted = null;
      boolean open = alive(made);
      try {
         if (open && player.tp2()) {
            player.BNq();                                              // stop, while its project is there
         }
      } catch (Throwable t) {
         ProjectPreview.once("stopping Bitwig's preview player", t);
      }
      try {
         if (open && old != null && disposable(old)) {
            old.MYI(true);                                             // Bitwig disposes it as it takes it out
         }
         hinted = false;
         strip.cfM(Panel.small(""));
         fit = FIT.getOrDefault(false, fit);
         refresh();
      } catch (Throwable t) {
         ProjectPreview.once("taking Bitwig's preview strip away", t);
      }
      if (!open && old != null) {
         old.release();
      }
   }

   /**
    * Whether Bitwig can dispose a widget of the card's. Disposing asks for the widget's window, which Bitwig
    * finds by walking up to the topmost widget (dve.kI_: if ZTl, the in-a-window flag, then Wov().kI_()),
    * and only a window's root (duG) answers. As Bitwig quits, it cuts the page off its window before it
    * clears the flag: the topmost widget is then no window, asks itself again, and the walk never ends
    * (a StackOverflowError, seen 2026-12-03 as a project closed with Bitwig). Then the strip is left as it
    * is: Bitwig is closing anyway. A widget out of a window (no flag) is disposed as before.
    */
   private static boolean disposable(dve widget) {
      try {
         if (!widget.ZTl() || widget.Wov() instanceof duG) {
            return true;
         }
         ProjectPreview.log("Bitwig's preview strip left as it is: its window is closing", null);
         return false;
      } catch (Throwable t) {
         return false;
      }
   }

   /** Whether a project is still open: a closed one is no longer in Bitwig's document store. */
   static boolean alive(pHd document) {
      try {
         return document instanceof com.bitwig.ramona.core.AVL object
               && com.bitwig.ramona.core.Rzi.MRY(object) != null;
      } catch (Throwable t) {
         return false;
      }
   }

   /**
    * Holds Bitwig's preview strip, and draws it only while the strip's project is open: between that
    * project closing and the card letting the strip go, nothing of it is drawn. Bitwig also tells a widget
    * as it comes on or goes off the screen and as it leaves the window, and the strip answers each by
    * calling its player: once the strip's project has closed, the strip is told none of these (its player
    * went with the project).
    */
   private final class Guard extends dWb {
      private final aXa content;
      private final pHd made;
      private boolean dropping;

      Guard(aXa content, pHd made) {
         super();
         this.content = content;
         this.made = made;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      private boolean open() {
         try {
            return alive(made);
         } catch (Throwable t) {
            return false;
         }
      }

      @Override
      public void b_(SYo g) {                                          // its children's paint
         if (open()) {
            super.b_(g);
         } else if (!dropping) {
            dropping = true;
            ProjectPreview.ui(() -> dropPlayer("its project closed (seen as it was drawn)"));
         }
      }

      @Override
      public void iA_() {                                              // on the screen
         try {
            if (open()) {
               super.iA_();
            }
         } catch (Throwable t) {
            ProjectPreview.once("showing Bitwig's preview strip", t);
         }
      }

      @Override
      public void iB_() {                                              // off the screen
         try {
            if (open()) {
               super.iB_();
            }
         } catch (Throwable t) {
            ProjectPreview.once("hiding Bitwig's preview strip", t);
         }
      }

      @Override
      public void uva() {                                              // out of the window
         try {
            if (open()) {
               super.uva();
            }
         } catch (Throwable t) {
            ProjectPreview.once("taking Bitwig's preview strip out", t);
         }
      }

      /**
       * Its project has closed: the strip signs off Bitwig's settings (the first thing its disposal does;
       * what follows, its player's, may fail on a player that has gone, and is let be).
       */
      void release() {
         try {
            if (!content.L_() && disposable(content)) {
               content.iy_();
            }
         } catch (Throwable t) {
            ProjectPreview.once("letting go of Bitwig's preview strip (its project closed)", t);
         }
      }
   }

   /**
    * The newest take, loaded into Bitwig's preview strip without playing it, so its waveform shows (as a
    * sample clicked in the browser shows with its auto-preview off). Not while the player plays: loading
    * another file stops it. cfM(path, false) loads and doesn't play, whatever the auto-preview toggle says
    * (the toggle is asked only when the flag is true). Not while the player is loading a file either: a file
    * asked for then is kept for after it, and played then if the auto-preview toggle is on. Not while the
    * project is recording (the newest take may be the one being written): once it has stopped. A take
    * written to since it was loaded is loaded again: Bitwig's player doesn't read a file again when it is
    * asked for the one it has (hgq.MRY), so "" is asked for first (MRY: noted, nothing loaded).
    */
   private void preload() {
      try {
         if (!onScreen || bitwig == null || takes.isEmpty() || !alive(playerProject)) {
            return;
         }
         if (recording()) {
            preloadPending = true;                                     // tried again as the card ticks
            return;
         }
         preloadPending = false;
         if (bitwig.tp2() || loading(bitwig) || wanted != null) {
            return;                                                    // playing, loading, or a take clicked waits
         }
         Recordings.Take newest = takes.get(0);
         String path = newest.file.getPath();
         if (path.equals(loaded) && newest.version().equals(loadedVersion)) {
            return;                                                    // loaded, as it is now
         }
         if (path.equals(loaded)) {
            bitwig.cfM("", false);                                     // written to since: read again
         }
         bitwig.cfM(path, false);
         loaded = path;
         loadedVersion = newest.version();
      } catch (Throwable t) {
         ProjectPreview.once("loading the newest take into Bitwig's preview strip", t);
      }
   }

   /**
    * One take's row, of fixed size. Right-clicked anywhere on it, it offers Rename…: Bitwig makes the menu
    * for the widget under the mouse, then asks each widget above it that says it has a menu (ja_) to add
    * to it (cfM(menu, event)); the menu shows if anything was added.
    */
   private final class TakeRow extends dWb {
      private final Recordings.Take take;

      TakeRow(Recordings.Take take, dve content) {
         super();
         this.take = take;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      @Override
      public boolean ja_() {                                           // protected in Bitwig; public in the compile jar
         return true;
      }

      @Override
      public void cfM(dKW menu, eoV event) {                           // protected in Bitwig; public in the compile jar
         try {
            if (!recording()) {                                        // a take being written isn't renamed
               menu.cfM("Rename\u2026", () -> rename(take));
            }
         } catch (Throwable t) {
            ProjectPreview.once("the take's menu", t);
         }
      }

      private tfK size() {
         try {
            return new tfK(eLY(listWidth()), eLY(TAKE_HEIGHT));
         } catch (Throwable t) {
            ProjectPreview.once("a take row's size", t);
            return new tfK(listWidth(), TAKE_HEIGHT);
         }
      }

      @Override
      public tfK mL_() {
         return size();
      }

      @Override
      public tfK iH_() {
         return size();
      }

      @Override
      public tfK nj_() {
         return size();
      }
   }

   /** Whether the project open in the card's window is recording a take now. */
   private boolean recording() {
      try {
         return Recorder.active(document());
      } catch (Throwable t) {
         return false;
      }
   }

   /**
    * Asks for the take's new name (Bitwig's name prompt, the name as the row shows it), then renames its file
    * off the UI thread: the new name, the recorder's date if it had one, ".wav", in the same folder. A name
    * another take has (told apart without case: on most disks "Take" and "take" are one file) keeps the
    * prompt open, saying so; it is told from the takes as last listed, without the disk. The take is stopped
    * and let go of first (Windows can't rename a file a player has open). A rename that fails says so in the
    * card's header. The card follows: the rows, and the newest take loaded in the strip.
    */
   private void rename(Recordings.Take take) {
      try {
         File old = take.file;
         File folder = old.getParentFile();
         String stamp = Recordings.stamp(old);
         NamePrompt.ask(this, "Rename Take", take.name, name -> {
            File target = new File(folder, name + stamp + ".wav");
            if (target.getName().equals(old.getName())) {
               return null;                                            // the same name: nothing to do
            }
            if (taken(target, old)) {
               return "Another take has that name.";                   // the prompt stays open
            }
            letGo(old);
            ProjectPreview.files(() -> move(old, target));
            return null;
         });
      } catch (Throwable t) {
         ProjectPreview.once("renaming a take", t);
      }
   }

   /** Whether another take, as last listed, has the file name (told apart without case). */
   private boolean taken(File target, File old) {
      for (Recordings.Take other : takes) {
         if (!other.file.equals(old) && other.file.getName().equalsIgnoreCase(target.getName())) {
            return true;
         }
      }
      return false;
   }

   /** Stops a take about to be renamed, and has Bitwig's strip let go of it (asked for "": nothing loaded). */
   private void letGo(File take) {
      String path = take.getPath();
      try {
         if (Player.isPlaying(take)) {
            Player.stop();
         }
         if (bitwig != null && alive(playerProject) && (path.equals(loaded)
               || bitwig instanceof com.bitwig.flt.document.core.master.file_preview.MVg p && path.equals(p.MIO()))) {
            if (bitwig.tp2()) {
               bitwig.BNq();
            }
            bitwig.cfM("", false);
            loaded = null;                                             // the newest is loaded again once listed
            loadedVersion = null;
         }
         if (path.equals(wanted)) {
            wanted = null;
         }
         refresh();
      } catch (Throwable t) {
         ProjectPreview.once("letting go of a take to rename it", t);
      }
   }

   /**
    * Renames a take's file (on the files thread). A change of case only goes by a passing name (a disk that
    * doesn't tell case apart sees one file, and a move to itself does nothing). Never over another file.
    */
   private void move(File old, File target) {
      try {
         java.nio.file.Path from = old.toPath();
         java.nio.file.Path to = target.toPath();
         if (old.getName().equalsIgnoreCase(target.getName())) {
            java.nio.file.Path passing = new File(old.getParentFile(), old.getName() + ".renaming").toPath();
            moveTrying(from, passing);
            try {
               moveTrying(passing, to);
            } catch (Throwable t) {
               moveTrying(passing, from);                              // back as it was
               throw t;
            }
         } else {
            moveTrying(from, to);
         }
         ProjectPreview.log("take renamed: " + old.getName() + " -> " + target.getName(), null);
         try {
            Recordings.renamed(old, target);                           // its star goes with it
         } catch (Throwable t) {
            ProjectPreview.log("couldn't move the star of " + old.getName() + " to its new name", t);
         }
         ProjectPreview.ui(this::relook);
      } catch (Throwable t) {
         ProjectPreview.log("couldn't rename the take " + old.getName() + " to " + target.getName(), t);
         String why = t instanceof java.nio.file.FileAlreadyExistsException ? "another take has that name"
               : t instanceof java.nio.file.NoSuchFileException ? "the take isn't there any more"
               : t instanceof java.nio.file.AccessDeniedException ? "the file is in use or read-only"
               : "see Bitwig's log";
         ProjectPreview.ui(() -> {
            notice("Couldn't rename: " + why);
            relook();
         });
      }
   }

   /** A move, tried again a few times when the file is held (Windows holds one a moment after a player). */
   private static void moveTrying(java.nio.file.Path from, java.nio.file.Path to) throws java.io.IOException,
         InterruptedException {
      for (int tries = 1; ; tries++) {
         try {
            java.nio.file.Files.move(from, to);                        // never over another file
            return;
         } catch (java.nio.file.FileAlreadyExistsException | java.nio.file.NoSuchFileException e) {
            throw e;
         } catch (java.io.IOException e) {
            if (tries >= 5) {
               throw e;
            }
            Thread.sleep(250);
         }
      }
   }

   /** A word in the card's header for six seconds. */
   private void notice(String text) {
      notice = text;
      noticeUntil = System.nanoTime() + 6_000_000_000L;
      refresh();
   }

   /**
    * The takes' room: what the card has left over the strip and the record bar. As it is drawn it says how
    * many takes fit, and the page is made again when that changes.
    */
   private final class TakeArea extends dWb {
      TakeArea() {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(list);
      }

      @Override
      public tfK mL_() {
         try {
            return new tfK(0, eLY(TAKE_HEIGHT));
         } catch (Throwable t) {
            return new tfK(0, TAKE_HEIGHT);
         }
      }

      @Override
      public tfK iH_() {
         try {
            return new tfK(eLY(listWidth()), eLY(TAKE_HEIGHT * FIRST_FIT));
         } catch (Throwable t) {
            return new tfK(listWidth(), TAKE_HEIGHT * FIRST_FIT);
         }
      }

      @Override
      public tfK nj_() {
         return new tfK(Long.MAX_VALUE, Long.MAX_VALUE);
      }

      @Override
      public void cfM(SYo g) {
         super.cfM(g);
         try {
            long take = eLY(TAKE_HEIGHT);
            int rows = take <= 0 ? fit : (int) Math.max(1, yiX() / take);
            if (rows != fit) {
               fit = rows;
               FIT.put(bitwig != null, rows);
               ProjectPreview.ui(TakesCard.this::refresh);             // after this paint
            }
         } catch (Throwable t) {
            ProjectPreview.once("measuring the takes' room", t);
         }
      }
   }

   /**
    * Whether Bitwig's player is still loading a file: the file asked for (file_location_to_preview, MVg.MIO)
    * isn't yet the one ready to play (file_location_ready_to_be_previewed, MVg.RDJ). A file asked for
    * meanwhile is kept for after it, and then played only if the auto-preview toggle is on, so a take clicked
    * then is played by the card itself once it is ready (see playWanted).
    */
   private static boolean loading(AWA player) {
      try {
         if (player instanceof com.bitwig.flt.document.core.master.file_preview.MVg p) {
            String asked = p.MIO();
            String ready = p.RDJ();
            return asked != null && !asked.isEmpty() && !asked.equals(ready);
         }
      } catch (Throwable t) {
         ProjectPreview.once("asking Bitwig's preview player whether it is loading", t);
      }
      return false;
   }

   /**
    * A take clicked while the player was loading another: once it is the file ready to play, it is played
    * (Bitwig's own "play what is loaded"); once it plays, or after two minutes, it is let be.
    */
   private void playWanted() {
      if (wanted == null) {
         return;
      }
      try {
         if (!onScreen || bitwig == null || !alive(playerProject) || System.nanoTime() - wantedAt > WANT_NS) {
            wanted = null;
            return;
         }
         if (bitwig.tp2()) {
            wanted = null;                                             // playing (Bitwig played it itself)
            return;
         }
         if (bitwig instanceof com.bitwig.flt.document.core.master.file_preview.MVg p && wanted.equals(p.RDJ())) {
            String path = wanted;
            wanted = null;
            bitwig.cfM(path);                                          // loaded: plays it
            loaded = path;
            refresh();
         }
      } catch (Throwable t) {
         wanted = null;
         ProjectPreview.once("playing a take once it is loaded", t);
      }
   }

   /** Whether this take is the one playing, on whichever player. */
   private boolean playing(Recordings.Take take) {
      if (bitwig != null) {
         return take.file.getPath().equals(loaded) && bitwig.tp2();
      }
      return Player.isPlaying(take.file);
   }

   /**
    * Looks (again) for the takes, off the UI thread (one look at a time). The rows are made again only when
    * something changed; when a new take has come, the first page shows, and it is loaded into the strip.
    */
   void relook() {
      if (relooking) {
         return;
      }
      relooking = true;
      ProjectPreview.background(() -> {
         List<Recordings.Take> found = null;
         try {
            found = Recordings.all(project);
         } finally {
            List<Recordings.Take> result = found;
            if (!ProjectPreview.ui(() -> looked(result))) {
               relooking = false;
            }
         }
      });
   }

   /** On the UI thread, after a look for the takes. */
   private void looked(List<Recordings.Take> found) {
      relooking = false;
      try {
         if (found == null || looked && same(found, takes)) {
            return;                                                    // as they were: the rows stay
         }
         boolean newer = !found.isEmpty() && (takes.isEmpty() || !found.get(0).file.equals(takes.get(0).file));
         boolean changed = loaded != null && writtenSince(found);
         takes = found;
         page = newer ? 0 : Math.min(page, pages() - 1);
         looked = true;
         boolean made = false;
         if (onScreen && bitwig == null && !makeFailed && !takes.isEmpty() && document() != null) {
            makePlayer();                                              // the strip comes with the first rows
            made = bitwig != null;
         }
         refresh();
         if (newer || made || changed || loaded == null) {
            preload();                                                 // a new take, a new strip, or one written to
         }
      } catch (Throwable t) {
         ProjectPreview.once("listing the takes", t);
      }
   }

   /** Whether the take loaded in the strip has been written to since it was loaded (it was being recorded). */
   private boolean writtenSince(List<Recordings.Take> found) {
      for (Recordings.Take take : found) {
         if (take.file.getPath().equals(loaded)) {
            return !take.version().equals(loadedVersion);
         }
      }
      return false;
   }

   /** Whether two lists of takes are the same: the same files, names, dates, lengths, sizes, times and stars. */
   private static boolean same(List<Recordings.Take> a, List<Recordings.Take> b) {
      if (a.size() != b.size()) {
         return false;
      }
      for (int i = 0; i < a.size(); i++) {
         Recordings.Take x = a.get(i);
         Recordings.Take y = b.get(i);
         if (!x.file.equals(y.file) || !x.name.equals(y.name) || !x.when.equals(y.when)
               || Double.compare(x.seconds, y.seconds) != 0 || !x.version().equals(y.version())
               || x.favourite != y.favourite) {
            return false;
         }
      }
      return true;
   }

   private int pages() {
      return Math.max(1, (takes.size() + fit - 1) / fit);
   }

   private void turn(int by) {
      try {
         page = Math.max(0, Math.min(pages() - 1, page + by));
         refresh();
      } catch (Throwable t) {
         ProjectPreview.once("turning the takes' page", t);
      }
   }

   private void click(Recordings.Take take) {
      try {
         checkPlayer();
         if (bitwig == null) {
            makeFailed = false;                                        // a click tries again
            makePlayer();
         }
         if (bitwig != null) {
            Player.stop();                                             // no two players at once
            String path = take.file.getPath();
            if (path.equals(loaded) && bitwig.tp2()) {
               bitwig.BNq();                                           // stop
               wanted = null;
            } else {
               // Load it into the strip and play it (from the start if it is loaded already). Not
               // cfM(path, true): that plays only while the strip's auto-preview toggle is on.
               boolean busy = loading(bitwig);
               if (path.equals(loaded) && !take.version().equals(loadedVersion)) {
                  bitwig.cfM("", false);                               // written to since it was loaded: read again
               }
               bitwig.cfM(path);
               loaded = path;
               loadedVersion = take.version();
               wanted = busy ? path : null;                            // played as soon as it is loaded (see playWanted)
               wantedAt = System.nanoTime();
            }
         } else if (Player.isPlaying(take.file)) {
            Player.stop();
         } else {
            Player.play(take.file, this::refresh);                     // stops any other; refreshes at its end
         }
         refresh();
      } catch (Throwable t) {
         ProjectPreview.once("playing a take", t);
      }
   }

   /** The header and the rows as things stand. */
   private void refresh() {
      try {
         int n = takes.size();
         page = Math.max(0, Math.min(page, pages() - 1));             // the room may have changed
         int from = page * fit;
         int to = Math.min(n, from + fit);
         String text = "Master recordings";
         if (n > fit) {
            text += "  " + (from + 1) + "–" + to + " of " + n;
         }
         if (notice != null) {
            text = notice;                                             // for a few seconds (see tick)
         }
         header.cfM(Panel.label(text));
         newer.t_(n > fit);
         older.t_(n > fit);
         dWb rows = dWb.UNj(0);                                        // a column of takes
         List<Object[]> stars = new ArrayList<>();                     // {star, starred}: tinted once shown
         if (n == 0) {
            rows.HL(dnF.cfM(Panel.small(looked ? "None yet: record one with REC." : "…"), 0, 0, 4, 0));
         }
         for (int i = from; i < to; i++) {
            Recordings.Take take = takes.get(i);
            dAa play = dAa.mtS();
            play.TMF(playing(take) ? "stop.svg" : "play.svg");
            play.Hnt(() -> click(take));
            play.tp2(HOVER);
            dWb below = dWb.IwV(6);                                    // a row: when, ... length
            below.HL(Panel.small(take.when));
            below.JJY();                                               // the length at the right
            below.HL(Panel.small(take.length()));
            dWb lines = dWb.UNj(1);                                    // a column: the name, then that row
            lines.HL(Panel.text(take.name));                           // cut with an ellipsis when too long
            lines.HL(below);
            dAa star = dAa.mtS();
            star.TMF(take.favourite ? "favorite_on.svg" : "favorite_off.svg");   // the browser's own stars
            star.Hnt(() -> star(take));
            star.tp2(HOVER);
            stars.add(new Object[] {star, take.favourite});
            dWb row = dWb.IwV(6);                                      // a row: icon, the lines, the star
            row.HL(new Panel.Box(play, PLAY_WIDTH, ROW_HEIGHT));       // every icon in one column
            row.cfM(lines, 1.0f);                                      // the rest of the width
            row.HL(new Panel.Box(star, STAR_WIDTH, ROW_HEIGHT));       // at the right, beside the name
            rows.HL(new TakeRow(take, row));                           // each take as tall; right-click: Rename…
         }
         list.cfM(rows);
         tint(stars);
      } catch (Throwable t) {
         ProjectPreview.once("the takes list", t);
      }
   }

   /**
    * A take's star clicked: the take is starred, or unstarred, in its folder's favourites.txt (on the files
    * thread); the takes are looked for again, and the rows follow.
    */
   private void star(Recordings.Take take) {
      try {
         boolean on = !take.favourite;
         ProjectPreview.files(() -> {
            try {
               Recordings.star(take.file, on);
            } catch (Throwable t) {
               ProjectPreview.log("couldn't " + (on ? "star " : "unstar ") + take.file, t);
               ProjectPreview.ui(() -> notice("Couldn't " + (on ? "star" : "unstar") + ": see Bitwig's log"));
            }
            ProjectPreview.ui(this::relook);
         });
      } catch (Throwable t) {
         ProjectPreview.once("starring a take", t);
      }
   }

   /** The stars, once shown: the accent for a starred take, grey for the others (as the record icon). */
   private void tint(List<Object[]> stars) {
      try {
         eff colours = jl_().BAa();
         eeY accent = colours.cfM("Accent (default)");
         for (Object[] s : stars) {
            boolean starred = (Boolean) s[1];
            ((dAa) s[0]).VpW().setValue(starred && accent != null ? accent : colours.Dah());   // icon_color_style
         }
      } catch (Throwable t) {
         ProjectPreview.once("the stars' colour", t);
      }
   }

   /** The card is taken off the screen: what it plays stops. */
   @Override
   public void iB_() {                                                 // protected in Bitwig; public in the compile jar
      onScreen = false;
      try {
         if (bitwig != null && alive(playerProject) && bitwig.tp2()) {
            bitwig.BNq();                                              // before the strip lets the player go
         }
      } catch (Throwable t) {
         ProjectPreview.once("stopping Bitwig's preview player", t);
      }
      try {
         super.iB_();
      } catch (Throwable t) {
         ProjectPreview.once("the takes card leaving the screen", t);
      }
      ProjectPreview.ui(() -> dropPlayer("the card went off the screen"));   // and lets it go, while its project is open
      try {
         for (Recordings.Take take : takes) {
            if (Player.isPlaying(take.file)) {
               Player.stop();
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("stopping the preview", t);
      }
   }

   @Override
   public tfK mL_() {
      return new tfK(eLY(width), eLY(height));
   }

   @Override
   public tfK iH_() {
      return new tfK(eLY(width), eLY(height));
   }

   @Override
   public tfK nj_() {
      return new tfK(eLY(width), eLY(height));
   }

   @Override
   public void cfM(SYo g) {
      try {
         double u = g.cfM(1000L) / 1000.0;                             // one pixel at the drawing's scale
         iok fill = Panel.colour(this, Panel.FILL);
         if (fill != null) {
            xWe.cfM(g, u, 0, 0, Sxo(), yiX(), fill, fill, (int) Math.round(6 * u));
         }
      } catch (Throwable t) {
         ProjectPreview.once("takes card paint", t);
      }
      super.cfM(g);
   }
}
