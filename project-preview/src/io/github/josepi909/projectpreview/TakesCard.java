package io.github.josepi909.projectpreview;

import bitwig.obf.AWA;                                                  // Bitwig's file preview player (the browser's)
import bitwig.obf.aBW;                                                  // a window's project view
import bitwig.obf.aCp;                                                  // a window: its projects, the active one
import bitwig.obf.aXa;                                                  // the browser's preview strip: play, stop, waveform
import bitwig.obf.dAa;                                                  // a button: text and/or icon, and a click action
import bitwig.obf.dJH;                                                  // a mouse press, handed to the widget it is for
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
 * browser stars; starred takes are listed in the folder's master-recordings/favourites.txt). All of them,
 * in the room the card has over the strip and the record bar: with more than fit, the list scrolls
 * (Bitwig's own scroll view, its bar kept thin: see Scrolling); a new take scrolls it to the top.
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
 * other); clicking it again stops it. Clicking anywhere else on the take (its name, its date) loads it into
 * the strip without playing it (dev.24, see cue). The magnifier beside the card's label opens the
 * master-recordings folder in Finder (Explorer).
 *
 * Right-click a take for Rename…: Bitwig's name prompt, the name as the row shows it; the file is renamed
 * beside the others (its extension and the recorder's date kept, so the take keeps its time and its place). Or
 * Delete, under it: the take goes to the Trash (the Recycle Bin on Windows), so it can be put back.
 *
 * Under it all, across the card, the record bar (see Recorder). The takes are looked for off the UI
 * thread, again every two seconds while the card is on the screen (a take renamed or removed in the Finder
 * shows), and when a take recorded with the bar ends. Playback stops when the card goes (another
 * project is clicked, or the Dashboard closes).
 */
final class TakesCard extends dWb implements Recorder.OnScreen {
   private static final String HOVER = "Hover Icon button (brighter)";
   private static final int SHOWN = 5;         // takes in sight at once: the list is as tall as five, no more
                                               // (dev.16: it took the card's room left, and cut a sixth in half)
   private static final long PLAY_WIDTH = 16;  // the play icons' column (20 until dev.15): the button as wide,
                                               // so it doesn't cut its icon (it is at the button's padding)
   private static final long PLAY_CENTRE = 5;  // the icon's middle, from the column's left (see PlayBox)
   private static final long PLAY_GAP = 0;     // between the column and the take's name (6 until dev.15, 4 in
                                               // dev.16): the icon drawn left of its padding leaves room enough
   private static final long STAR_ROOM = 6;    // right of the stars: off the list's scroll bar (dev.15: touching it)
   private static final long ROW_HEIGHT = 19;  // a play icon, beside the name
   private static final long STAR_WIDTH = 20;  // the stars' column, at the right
   private static final long STAR_HEIGHT = 14; // a star, on the date's line (as tall as its text)
   private static final long STAR_LIFT = 3;    // the star's icon, up to the date's line (Bitwig's button puts it
                                               // at its style's top padding: 3 px under the text)
   private static final long HEADER_HEIGHT = 16; // the header's row: the first take in line with the other cards'
   private static final long TAKE_HEIGHT = 36; // a take: its name, then when and how long (34 until dev.16):
                                               // five fill the 183 px the card has for the list (300 px tall)
   private static final long STRIP_HEIGHT = 42; // Bitwig's preview strip (38 px), or a word in its place: fixed,
   private static final long BAR_HEIGHT = 24;   // ... as is the record bar's (a button, or a word), so the
                                                // card doesn't move as they come
   private static final long WIDE = Integer.MAX_VALUE;   // as wide as the card is given: the rest of the page's width
   private static final long WANT_NS = 120_000_000_000L;   // how long a take clicked during a load waits for it

   private final File project;
   private final long width;
   private final long height;
   private final dnI header = dnI.meo();
   private final dnI list = dnI.meo();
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
   private boolean looked;
   private Scrolling.View scroller;           // the takes' scroll view (null if it couldn't be made)

   TakesCard(File project, long width, long height) {
      super();
      this.project = project;
      this.width = width;
      this.height = height;
      FzB(IBe.MRY);                                                    // a column
      H_();
      strip.cfM(Panel.small(""));
      dWb column = dWb.UNj(6);
      column.HL(new Wide(header, HEADER_HEIGHT));                      // the label, at the top as the other cards'
      column.cfM(new TakeArea(), 1.0f);                                // the takes: the room the card has left
      column.HL(new Wide(strip, STRIP_HEIGHT));                        // the preview strip under them
      column.HL(new Wide(Recorder.dashboardBar(project, this), BAR_HEIGHT));   // the record bar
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

   /**
    * One widget at the card's width, at least the takes' first width, and of fixed height (the preview strip,
    * the record bar): as wide as the card is given.
    */
   private final class Wide extends dWb {
      private final long tall;

      Wide(dve content, long height) {
         super();
         tall = height;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      @Override
      public tfK mL_() {
         return new tfK(eLY(listWidth()), eLY(tall));
      }

      @Override
      public tfK iH_() {
         return mL_();
      }

      @Override
      public tfK nj_() {
         return new tfK(WIDE, eLY(tall));
      }
   }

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
         if (L_()) {
            return;                                                    // disposed: replaced by a newer card
         }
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
         if (!L_()) {                                                  // disposed (replaced): nothing made again
            strip.cfM(Panel.small(""));
            refresh();
         }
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
       * Disposed with the card (the card is disposed as the panel replaces it: Panel.disposedWhenReplaced),
       * before the card's own letting go (dropPlayer, posted as it went off the screen) has run. While the
       * strip's project is open, disposed as Bitwig disposes its own; once that project has closed, only the
       * strip's settings are let go (release): its player went with the project, and the rest of its
       * disposal would reach it (the crash of dev.22 came from a closed project's strip).
       */
      @Override
      public void iy_() {                                              // protected in Bitwig; public in the compile jar
         try {
            if (!open()) {
               release();
            } else if (disposable(this)) {                             // not as Bitwig's window closes (see disposable)
               super.iy_();
            }
         } catch (Throwable t) {
            ProjectPreview.once("disposing Bitwig's preview strip with the card", t);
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
    * project is recording (the newest take may be the one being written): once it has stopped. Never a take
    * Bitwig is still finishing ("RREC", see Recordings.written), even after the recording stops: the newest
    * finished one meanwhile, the newest once it is finished. A take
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
         Recordings.Take newest = null;                                // the newest finished take: one Bitwig is
         for (Recordings.Take take : takes) {                          // still writing can't be opened yet
            if (take.written) {
               newest = take;
               break;
            }
         }
         if (newest != takes.get(0)) {
            preloadPending = true;                                     // the newest, once it is finished
         }
         if (newest == null) {
            return;
         }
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
   /**
    * A take's star in its box, drawn STAR_LIFT px higher so the icon sits on the date's line. Only the drawing
    * moves (each child is drawn under the shift its parent sets): the box keeps its size and place, so the
    * row is as tall as before and the star takes its clicks where it is drawn. Moving the date and length
    * down instead made the row taller than a take's height, and cut the star's points off (dev.9).
    */
   private static final class StarBox extends dWb {
      StarBox(dve star) {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(star);
      }

      private tfK size() {
         try {
            return new tfK(eLY(STAR_WIDTH), eLY(STAR_HEIGHT));
         } catch (Throwable t) {
            ProjectPreview.once("a star's size", t);
            return new tfK(STAR_WIDTH, STAR_HEIGHT);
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

      @Override
      public void b_(SYo g) {                                          // its child's paint: the star, lifted
         boolean shifted = false;
         try {
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            g.qoU();                                                   // save
            shifted = true;
            g.FzB(0, -STAR_LIFT * u);                                  // shift up
         } catch (Throwable t) {
            ProjectPreview.once("lifting a star", t);
         }
         try {
            super.b_(g);
         } catch (Throwable t) {
            ProjectPreview.once("a take's star paint", t);
         } finally {
            if (shifted) {
               try {
                  g.ucQ();                                             // restore
               } catch (Throwable t) {
                  ProjectPreview.once("lifting a star (restoring)", t);
               }
            }
         }
      }
   }

   /**
    * A take's play (or stop) icon, its middle on the middle of the take's name line and PLAY_CENTRE px from
    * the column's left. Bitwig's icon button puts its icon at its style's padding: in dev.16 the arrow sat
    * low of the name's middle, and in from the left. The box finds where the icon is (the button's content,
    * d3(), at zab/qTC, Sxo by yiX) and where the name is (the lines' first child: its qTC in the lines, theirs
    * in the row, against the box's own), and shifts the drawing. Only the drawing moves (as StarBox, and
    * TasksCard's PinBox): the button keeps its size and place, and takes its clicks there.
    */
   private static final class PlayBox extends dWb {
      private final dAa play;
      private final dve name;
      private final dve lines;

      PlayBox(dAa play, dve name, dve lines) {
         super();
         this.play = play;
         this.name = name;
         this.lines = lines;
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(play);
      }

      private tfK size() {
         try {
            return new tfK(eLY(PLAY_WIDTH), eLY(ROW_HEIGHT));
         } catch (Throwable t) {
            ProjectPreview.once("a play icon's size", t);
            return new tfK(PLAY_WIDTH, ROW_HEIGHT);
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

      @Override
      public void b_(SYo g) {                                          // its child's paint: the icon, placed
         boolean shifted = false;
         try {
            dve icon = play.d3();
            if (icon != null && icon.Sxo() > 0 && icon.yiX() > 0) {
               double u = g.cfM(1000L) / 1000.0;                       // one pixel at the drawing's scale
               double dx = PLAY_CENTRE * u - (play.zab() + icon.zab() + icon.Sxo() / 2.0);
               double dy = 0;
               if (name.yiX() > 0) {
                  double middle = lines.qTC() + name.qTC() + name.yiX() / 2.0 - qTC();   // the name's, in the box
                  dy = middle - (play.qTC() + icon.qTC() + icon.yiX() / 2.0);
               }
               g.qoU();                                                // save
               shifted = true;
               g.FzB(Math.round(dx), Math.round(dy));                  // shift (whole pixels: a crisp icon)
            }
         } catch (Throwable t) {
            ProjectPreview.once("placing a play icon", t);
         }
         try {
            super.b_(g);
         } catch (Throwable t) {
            ProjectPreview.once("a play icon's paint", t);
         } finally {
            if (shifted) {
               try {
                  g.ucQ();                                             // restore
               } catch (Throwable t) {
                  ProjectPreview.once("placing a play icon (restoring)", t);
               }
            }
         }
      }
   }

   /**
    * A take's lines as tall as they need, and no taller (their greatest height is their wanted one): the take
    * row's room under them stays there, empty. In dev.17 the takes grew from 34 to 36 px and Bitwig stretched
    * the lines to fill them, which moved the date's line against the star's fixed lift (StarBox): the star sat
    * off the length's line.
    */
   private static final class Natural extends dWb {
      Natural(dve content) {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      @Override
      public tfK nj_() {
         try {
            return new tfK(Long.MAX_VALUE, super.iH_().IwV());         // as wide as the row, as tall as wanted
         } catch (Throwable t) {
            ProjectPreview.once("a take's lines' greatest size", t);
            return super.nj_();
         }
      }
   }

   private final class TakeRow extends dWb {
      private final Recordings.Take take;

      TakeRow(Recordings.Take take, dve content) {
         super();
         this.take = take;
         FzB(IBe.MRY);                                                 // a column: the take's lines, then the
         H_();                                                         // room left under them (TAKE_HEIGHT is a
         HL(new Natural(content));                                     // little more than they need)
         JJY();
      }

      @Override
      public boolean ja_() {                                           // protected in Bitwig; public in the compile jar
         return true;
      }

      /**
       * A left press on the take away from its play icon and its star: the take loaded into the strip, not
       * played (cue). Bitwig's window (dpl) hands a left press first to the press tracker of a button under
       * the mouse (the icon's, the star's: they keep theirs); else it looks for the deepest widget under the
       * mouse that takes one (dvR: dve.cfM(x, y, keys), false by default; children first, enQ) and hands it
       * the press (dve.cfM(dJH)). The row's name, date and length take none, so the row does.
       */
      @Override
      public boolean cfM(double x, double y, eoV keys) {               // protected in Bitwig; public in the compile jar
         try {
            return true;
         } catch (Throwable t) {
            ProjectPreview.once("a take's click", t);
            return false;
         }
      }

      @Override
      public void cfM(dJH press) {                                     // protected in Bitwig; public in the compile jar
         try {
            ProjectPreview.ui(() -> cue(take));                        // after the press: the rows are made again
         } catch (Throwable t) {
            ProjectPreview.once("clicking a take", t);
         }
      }

      @Override
      public void cfM(dKW menu, eoV event) {                           // protected in Bitwig; public in the compile jar
         try {
            if (!recording()) {                                        // a take being written isn't renamed
               menu.cfM("Rename\u2026", () -> rename(take));             // ... nor deleted
               menu.cfM("Delete", () -> delete(take));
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
         tfK size = size();
         return new tfK(WIDE, size.IwV());                             // as wide as the card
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
    * off the UI thread: the new name, the recorder's date if it had one, its extension, in the same folder. A name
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
            File target = new File(folder, name + stamp + Recordings.suffix(old));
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

   /**
    * A take deleted (its menu's Delete, under Rename…): stopped and let go of, as for a rename, then moved to
    * the Trash on a thread of its own (Recordings.trash: the Recycle Bin on Windows, which asks before
    * deleting for good where there is none), so it can be put back. A starred take's star goes with it, on
    * the files thread as stars are written. One that can't be moved says so in the header.
    */
   private void delete(Recordings.Take take) {
      try {
         File file = take.file;
         boolean starred = take.favourite;
         letGo(file);
         ProjectPreview.trashing(() -> trash(file, starred));
      } catch (Throwable t) {
         ProjectPreview.once("deleting a take", t);
      }
   }

   private void trash(File file, boolean starred) {
      try {
         Recordings.trash(file);
         ProjectPreview.log("take moved to the Trash: " + file.getName(), null);
         ProjectPreview.files(() -> {
            if (starred) {
               try {
                  Recordings.star(file, false);                        // off favourites.txt
               } catch (Throwable t) {
                  ProjectPreview.log("couldn't take the star of " + file.getName() + " off", t);
               }
            }
            ProjectPreview.ui(this::relook);
         });
      } catch (Throwable t) {
         ProjectPreview.log("couldn't move the take " + file.getName() + " to the Trash", t);
         ProjectPreview.ui(() -> {
            notice("Couldn't delete: see Bitwig's log");
            relook();
         });
      }
   }

   /**
    * Whether another take, as last listed, has the name: its file's name without its extension, told apart
    * without case ("Take.mp3" beside "Take.wav" would show two takes of one name, and the MP3 would be taken
    * for the WAV's copy and hidden, see Recordings).
    */
   private boolean taken(File target, File old) {
      for (Recordings.Take other : takes) {
         if (!other.file.equals(old) && Recordings.stem(other.file.getName())
               .equalsIgnoreCase(Recordings.stem(target.getName()))) {   // "Take.mp3" beside "Take.wav": one name
            return true;
         }
      }
      return false;
   }

   /** Stops a take about to be renamed or deleted, and has Bitwig's strip let go of it (asked for "": nothing loaded). */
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
         ProjectPreview.once("letting go of a take to rename or delete it", t);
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
    * The takes' room: what the card has left over the strip and the record bar. The takes are in Bitwig's
    * scroll view, up and down only, its bar kept thin (see Scrolling): with more takes than fit, the mouse
    * wheel or the bar shows the rest.
    */
   private final class TakeArea extends dWb {
      TakeArea() {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         dve scrolled = Scrolling.of(list);
         scroller = scrolled instanceof Scrolling.View view ? view : null;
         HL(scrolled);
      }

      @Override
      public tfK mL_() {
         try {
            return new tfK(0, eLY(TAKE_HEIGHT * SHOWN));
         } catch (Throwable t) {
            return new tfK(0, TAKE_HEIGHT * SHOWN);
         }
      }

      @Override
      public tfK iH_() {
         try {
            return new tfK(eLY(listWidth()), eLY(TAKE_HEIGHT * SHOWN));
         } catch (Throwable t) {
            return new tfK(listWidth(), TAKE_HEIGHT * SHOWN);
         }
      }

      @Override
      public tfK nj_() {
         try {
            return new tfK(Long.MAX_VALUE, eLY(TAKE_HEIGHT * SHOWN));    // never taller: no part of a sixth take
         } catch (Throwable t) {
            return new tfK(Long.MAX_VALUE, TAKE_HEIGHT * SHOWN);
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
    * something changed; when a new take has come (at the top), it is loaded into the strip.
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
         looked = true;
         if (newer && scroller != null) {
            scroller.toStart();                                        // the new take, at the top
         }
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
               || x.favourite != y.favourite || x.written != y.written) {
            return false;
         }
      }
      return true;
   }

   private void click(Recordings.Take take) {
      try {
         if (!take.written) {                                          // the take Bitwig is still writing: Bitwig
            notice("Still recording");                                // can't open it (Recordings.written); in
                                                                       // the header's room (dev.23's was cut off)
            return;
         }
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

   /**
    * A take clicked away from its icon (its name, its date): loaded into Bitwig's preview strip without
    * playing it, so its waveform shows; the strip's play button, or the take's icon, plays it. cfM(path,
    * false) loads and doesn't play, whatever the auto-preview toggle says (see preload). Loading another file
    * stops the one playing; the take already loaded, as it is now, is left as it is (playing or not). A take
    * Bitwig is still writing can't be opened (Recordings.written). With no Bitwig player (no project open)
    * nothing is loaded: the mod's own player has no strip.
    */
   private void cue(Recordings.Take take) {
      try {
         if (L_()) {
            return;                                                    // disposed: replaced by a newer card
         }
         if (!take.written) {
            notice("Still recording");
            return;
         }
         checkPlayer();
         if (bitwig == null) {
            makeFailed = false;                                        // a click tries again
            makePlayer();
         }
         if (bitwig == null) {
            return;
         }
         String path = take.file.getPath();
         if (path.equals(loaded) && take.version().equals(loadedVersion)) {
            return;                                                    // loaded, as it is now
         }
         Player.stop();                                                // no two players at once
         if (path.equals(loaded)) {
            bitwig.cfM("", false);                                     // written to since it was loaded: read again
         }
         bitwig.cfM(path, false);
         loaded = path;
         loadedVersion = take.version();
         wanted = null;                                                // a take clicked to play while loading: not now
         refresh();
      } catch (Throwable t) {
         ProjectPreview.once("loading a take into Bitwig's preview strip", t);
      }
   }

   /** The magnifier beside the label: the master-recordings folder opened in Finder (off the UI thread). */
   private void openRecordings() {
      try {
         File folder = new File(project.getParentFile(), "master-recordings");
         ProjectPreview.background(() -> Panel.openFolder(folder));
      } catch (Throwable t) {
         ProjectPreview.once("opening the master recordings", t);
      }
   }

   /** The header and the rows as things stand. */
   private void refresh() {
      try {
         if (L_()) {
            return;                                                    // disposed: replaced by a newer card
         }
         int n = takes.size();
         String text = notice != null ? notice : "Master recordings";  // a notice for a few seconds (see tick)
         dWb top = dWb.IwV(4);                                         // a row: the label, the magnifier (dev.24)
         dWb label = dWb.UNj(0);                                       // the label at the top, at its own height,
         label.HL(Panel.label(text));                                  // ... as before (in line with the other
         label.JJY();                                                  // cards' labels)
         top.HL(label);
         if (n > 0) {                                                  // takes listed: the folder is there
            dAa reveal = dAa.mtS();
            reveal.TMF("search.svg");                                  // the magnifier, as beside the project's name
            reveal.Hnt(this::openRecordings);
            reveal.tp2(HOVER);
            top.HL(new Panel.Middle(new Panel.Box(reveal, 16, 16), HEADER_HEIGHT));   // the whole icon
         }
         top.JJY();
         header.cfM(top);
         dWb rows = dWb.UNj(0);                                        // a column of all the takes (it scrolls)
         List<Object[]> stars = new ArrayList<>();                     // {star, starred}: tinted once shown
         if (n == 0) {
            rows.HL(dnF.cfM(Panel.small(looked ? "None yet: record one with REC." : "…"), 0, 0, 4, 0));
         }
         for (int i = 0; i < n; i++) {
            Recordings.Take take = takes.get(i);
            dAa play = dAa.mtS();
            play.TMF(playing(take) ? "stop.svg" : "play.svg");
            play.Hnt(() -> click(take));
            play.tp2(HOVER);
            dAa star = dAa.mtS();
            star.TMF(take.favourite ? "favorite_on.svg" : "favorite_off.svg");   // the browser's own stars
            star.Hnt(() -> star(take));
            star.tp2(HOVER);
            stars.add(new Object[] {star, take.favourite});
            dWb below = dWb.IwV(6);                                    // a row: when, ... length, the star
            below.HL(Panel.small(take.when));
            below.JJY();                                               // the length and star at the right
            below.HL(Panel.small(take.length()));
            below.HL(new StarBox(star));                               // on the date's line
            dWb lines = dWb.UNj(1);                                    // a column: the name, then that row
            dve name = Panel.text(take.name);                          // cut with an ellipsis when too long
            lines.HL(name);
            lines.HL(below);
            dWb row = dWb.IwV((int) PLAY_GAP);                         // a row: icon, the lines
            row.HL(new PlayBox(play, name, lines));                    // every icon in one column, on its name's line
            row.cfM(lines, 1.0f);                                      // the rest of the width
            rows.HL(new TakeRow(take, dnF.cfM(row, 0, (int) STAR_ROOM, 0, 0)));   // each take as tall; right-click: Rename…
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
      return new tfK(WIDE, eLY(height));                               // the rest of the page's width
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
