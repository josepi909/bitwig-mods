package io.github.josepi909.projectpreview;

import bitwig.obf.dJJ;                                                  // the mouse entering a widget
import bitwig.obf.dJL;                                                  // the mouse leaving it
import bitwig.obf.dqT;                                                  // an icon (an SVG of the theme's, in its own colours)
import bitwig.obf.duY;                                                  // a line of text
import bitwig.obf.duw;                                                  // where a too-long text is cut
import bitwig.obf.AWA;                                                  // Bitwig's file preview player (the browser's)
import bitwig.obf.aBW;                                                  // a window's project view
import bitwig.obf.aCp;                                                  // a window: its projects, the active one
import bitwig.obf.aXa;                                                  // the browser's preview strip: play, stop, waveform
import bitwig.obf.dAa;                                                  // a button: text and/or icon, and a click action
import bitwig.obf.dJH;                                                  // a mouse press, handed to the widget it is for
import bitwig.obf.dJM;                                                  // a mouse move, handed to the press's tracker
import bitwig.obf.dKW;                                                  // a context menu, as it is made
import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dnF;                                                  // a padding around one widget: left, right, top, bottom
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.dnI;                                                  // a holder of one widget, swapped at will
import bitwig.obf.duG;                                                  // a window's root widget
import bitwig.obf.eeY;                                                  // a theme colour
import bitwig.obf.eff;                                                  // the theme's colours
import bitwig.obf.drX;                                                  // a press's tracker: gets the moves until the release
import bitwig.obf.eoV;                                                  // a mouse event
import bitwig.obf.eoW;                                                  // a mouse button (cfM: the left one, "SELECTION")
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
 * are): the project folder's takes, newest first, one line each as Bitwig's browser lists files (0.3.0-dev.8):
 * Bitwig's audio-file icon, the take's name (its file's, cut with an ellipsis when too long), a play button
 * (a stop button while that take plays) in sight while the mouse is on the take, and a star at the right
 * (Bitwig's browser stars; starred takes are listed in the folder's master-recordings/favourites.txt), on the
 * theme's list background. The take in the strip is picked: its row blue, and over the strip a panel with its
 * name, length, when it was recorded, its sample rate and (the project's own takes) the project's BPM. Until
 * dev.7 two lines a take: the play icon at the left, the date and length under the name. All of them,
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
 * strip. Clicking a take's play button plays it (and stops any other); clicking it again stops it. Clicking
 * anywhere else on the take picks it: it goes into the strip, and plays too while the strip's speaker is on,
 * as the browser's (dev.8; dev.24 to dev.7: never played, see cue). In a compact card, with no strip,
 * clicking a take plays or stops it. The magnifier beside the card's label opens the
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
 *
 * More folders (0.2.0-dev.7, see Sources): right-click the card (anywhere; on a take, under its Rename… and
 * Delete) for "Recordings from": the project's own takes and each other folder added, shown or not (a dot
 * marks the shown ones; click to turn one), "Add folder…" (Bitwig's folder dialog), and the folders again to
 * take one off the list. The other folders are the same for every project. With takes from more than the
 * project's own folder in the list, each folder's takes come under a small heading with its name.
 *
 * Compact (0.2.0-dev.5: the cards folded to the compact view, "scrollbar and play icon, but no player
 * viewable"): the label and the takes only, in the height the fold gives, scrolling as before; each take's
 * icon plays and stops it. No preview strip in sight and no record bar. The strip is still made and still in
 * the card, in a box of no height that is never drawn (see Unseen): Bitwig's player only runs while a strip
 * of its is on the screen (hgq.UNj, called by the strip's iA_, turns the player on at the first one; hgq.hUR,
 * by its iB_, stops it and turns it off at the last), and a widget counts as on the screen by its
 * visibility and its window, not its size (dve.a_ and dve.Bpn; all read in the bytecode).
 */
final class TakesCard extends dWb implements Recorder.OnScreen {
   private static final String HOVER = "Hover Icon button (brighter)";
   private static final int SHOWN = 4;         // takes in sight at once: the list is as tall as four, no more
                                               // (five until 0.2.0-dev.21: "reducing number of recordings by one")
                                               // (dev.16: it took the card's room left, and cut a sixth in half)
   private static final int COMPACT_SHOWN = 6; // in a compact card (0.3.0-dev.8: one-line takes, six as tall as
                                               // four were)
   private static final long STAR_ROOM = 6;    // right of the stars: off the list's scroll bar (dev.15: touching it)
   private static final long STAR_WIDTH = 20;  // the stars' column, at the right
   private static final long PLAY_WIDTH = 18;  // the play (or stop) button's column, left of the star: in sight
                                               // while the mouse is on the take, or while it plays
   private static final long ICON_WIDTH = 23;  // Bitwig's audio-file icon (browser/audio_file.svg: 23 x 23, its
                                               // square 15 px in the middle), at the left of each take
   private static final long ICON_GAP = 2;     // between the icon and the name
   private static final long HEADER_HEIGHT = 16; // the header's row: the first take in line with the other cards'
   private static final long NAME_LEAST = 24;  // a take's name's least width (dev.14)
   private static final long SCROLL_ROOM = 8;  // the list's scroll bar
   private static final long TAKE_HEIGHT = 23; // a take: one line, as Bitwig's browser lists files (0.3.0-dev.8:
                                               // "can we show it like this", his picture of the browser; 36 with
                                               // two lines until dev.7, 34 until 0.2.0-dev.16)
   private static final long INFO_HEIGHT = 55; // the picked take's panel over the strip: its name, then its length,
                                               // when it was recorded, its sample rate and BPM (as the browser's)
   // INFO_HEIGHT: the name line (23), 2, the facts (a label over its value: 27), 2 under, and 1 to spare = 55
   // (dev.14: 51 since dev.11 cut the values' bottoms by a pixel or two, seen in his pictures for the README).
   private static final long NAME_LINE = 23;   // the panel's name line: the file icon's full height (dev.11: 18
                                               // cut the icon off)
   // The browser's list colours, measured in his picture and video of it (0.3.0-dev.9, "should be black to match
   // the bw"): neither is a theme colour as it is (dev.8 tried the theme's "List Item Background" and "Selected
   // Tree Item Background": a light grey list, 203, and a grey pick, 148, the old light theme's).
   private static final int LIST_GROUND = 0xFF0A0A0A;   // the list's black (as the strip's plate, LightStrip.PLATE)
   private static final int PICKED_BLUE = 0xFF214E73;   // the picked file's row
   private static final long STRIP_HEIGHT = 42; // Bitwig's preview strip (38 px), or a word in its place: fixed,
   static final long BAR_HEIGHT = 31;           // ... as is the record bar's (a button, or a word), so the
                                                // card doesn't move as they come. 24 until 0.2.0-dev.21: now
                                                // down to BAR_UNDER px off the card's bottom, where the tasks'
                                                // count ends, so the bar's words are on the count's line
   private static final int BAR_UNDER = 4;      // under the bar (the tasks card's bottom padding: BOTTOM_PAD)
   private static final long WIDE = Integer.MAX_VALUE;   // as wide as the card is given: the rest of the page's width
   private static final long WANT_NS = 120_000_000_000L;   // how long a take clicked during a load waits for it

   private static final long COMPACT_ROUND = 9 + 8 + HEADER_HEIGHT + 6;   // a compact card's edges, header and gap

   private final File project;
   private final long width;
   private final boolean compact;             // the label and the takes only (the cards' compact view)
   private long height;                       // as the fold has it (see resize)
   private int rows = SHOWN;                  // takes in sight at that height: 1 to SHOWN
   private TakeArea takeArea;
   /** Run (on the UI thread) when the number of takes changes: the fold may fit the cards to it. */
   Runnable counted;
   private final dnI header = dnI.meo();
   private final dnI list = dnI.meo();
   private final dnI strip = dnI.meo();       // Bitwig's preview strip, or a word on it
   private final dnI info = dnI.meo();        // the picked take's panel, over the strip (0.3.0-dev.8)
   private AWA bitwig;                        // Bitwig's preview player in the open project; null: none (yet)
   private pHd playerProject;                 // the project it was made in
   private Guard guard;                       // the strip, as the card holds it
   private final dnI lightSpot = dnI.meo();   // the mod's own strip, for a take it reads itself (see LightStrip)
   private LightStrip lightStrip;             // ... the one in it (null: none, Bitwig's strip shows)
   private Recordings.Take lit;               // the take in it (noted in a compact card too, which shows no strip)
   private String litVersion;                 // ... its size and time then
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
   private int sourcesSeen = Sources.version();   // the folders' list as the takes were last looked for
   private boolean datesSeen = datesHidden();  // "Hide recording dates" as the rows were last made
   private Boolean userTab;                   // 0.2.0-dev.26, the header's two tabs: the one picked (null: none
                                              // picked yet, the tab of the folder the project records to)
   private boolean remembered;                // 0.2.0-dev.42: the takes shown are the ones this project's last
                                              // card had (REMEMBERED), until this card's first look is back
   // What the header and the rows were last made from (0.2.0-dev.42, see refresh): made again only when one
   // of these differs.
   private boolean built;                     // made at all, and to the end
   private List<Recordings.Take> builtAll;    // the takes (the list itself: a look that finds a change gives a new one)
   private boolean builtSplit, builtUser, builtDates, builtKnown, builtTinted;
   private String builtNotice;
   private String builtPlaying;               // which rows showed the stop icon
   private String builtPicked;                // the take picked (blue), its panel shown: its path, or ""
   private int builtSources;                  // Sources.version() then

   /**
    * What each project's takes card last showed (0.2.0-dev.42): its takes as last listed and the tab picked,
    * by project file, for the last few projects. A change of the view's size makes a new card (the card for
    * its compact one, or back): it started empty ("…" until its first look was back) and on the tab the
    * project records to, whatever was picked. Now it starts with the list and the tab the card before had;
    * its own first look follows as before and corrects it. No widgets are kept here: files, names, numbers.
    */
   private record Kept(List<Recordings.Take> takes, Boolean tab) {
   }

   private static final int KEPT = 40;
   private static final Map<File, Kept> REMEMBERED = new java.util.LinkedHashMap<>(16, 0.75f, true) {   // guarded by itself
      @Override
      protected boolean removeEldestEntry(Map.Entry<File, Kept> eldest) {
         return size() > KEPT;
      }
   };

   /** The card's takes and tab kept for the project's next card (once it has looked, or started from kept ones). */
   private void remember() {
      try {
         if (looked || remembered) {
            synchronized (REMEMBERED) {
               REMEMBERED.put(project, new Kept(takes, userTab));
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("keeping the takes for the next card", t);
      }
   }

   /** Every takes card made and not yet disposed (weakly held), for stray(). Guarded by itself. */
   private static final List<WeakReference<TakesCard>> LIVE = new ArrayList<>();

   TakesCard(File project, long width, long height, boolean compact) {
      super();
      this.project = project;
      this.width = width;
      this.height = height;
      this.compact = compact;
      rows = rowsAt(height);
      FzB(IBe.MRY);                                                    // a column
      H_();
      strip.cfM(Panel.small(""));
      dWb column = dWb.UNj(6);
      column.HL(new Wide(header, HEADER_HEIGHT));                      // the label, at the top as the other cards'
      takeArea = new TakeArea();
      column.cfM(takeArea, 1.0f);                                      // the takes: the room the card has left
      if (compact) {
         dWb all = dWb.UNj(0);                                         // a column, nothing between its two parts:
         all.HL(dnF.cfM(column, 10, 10, 9, 8));                        // the label and the takes,
         all.HL(new Unseen(strip));                                    // and Bitwig's strip, out of sight
         HL(all);
      } else {
         dWb strips = dWb.UNj(0);                                      // Bitwig's preview strip, or the mod's own
         strips.HL(strip);                                             // light one: one of the two is in sight
         strips.HL(lightSpot);
         lightSpot.cfM(Panel.small(""));
         lightSpot.t_(false);
         info.cfM(Panel.small(""));
         column.HL(new Wide(info, INFO_HEIGHT));                       // the picked take's panel (dev.8)
         column.HL(new Wide(strips, STRIP_HEIGHT));                    // the strip under the takes
         column.HL(new Wide(Recorder.dashboardBar(project, this), BAR_HEIGHT));   // the record bar
         HL(dnF.cfM(column, 10, 10, 9, BAR_UNDER));
      }
      try {
         synchronized (LIVE) {
            LIVE.removeIf(ref -> ref.get() == null || ref.get().L_());   // the collected and the disposed go
            LIVE.add(new WeakReference<>(this));
         }
         Kept kept;
         synchronized (REMEMBERED) {
            kept = REMEMBERED.get(project);
         }
         if (kept != null) {                                           // dev.42: as this project's last card was
            takes = kept.takes();
            userTab = kept.tab();
            remembered = true;
         }
      } catch (Throwable t) {
         ProjectPreview.once("starting the takes card from the last one", t);
      }
      refresh();
      relook();
      Recorder.follow(this, TakesCard::tick);                          // twice a second while it is on the screen
   }

   /** What the card has round its takes: its edges, the header, the preview strip and the record bar. */
   private static final long ROUND = 9 + BAR_UNDER + HEADER_HEIGHT + 6 + 6 + INFO_HEIGHT + 6 + STRIP_HEIGHT + 6
         + BAR_HEIGHT;                        // 172: with SHOWN takes 264, the cards' height unfolded (nothing to
                                              // spare: the bar ends where the padding starts)

   /** The card's height (logical px) with that many takes all in sight: one at least, SHOWN at the most. */
   static long need(int takes) {
      return ROUND + TAKE_HEIGHT * Math.max(1, Math.min(SHOWN, takes));
   }

   /** The compact card's height (logical px) for that many takes, all in sight (the panel caps it). */
   static long compactNeed(int takes) {
      return COMPACT_ROUND + TAKE_HEIGHT * Math.max(1, Math.min(COMPACT_SHOWN, takes));
   }

   /** The takes in sight in a card that tall: whole ones only, one at least, SHOWN at the most. */
   private static int rowsAt(long height) {
      return (int) Math.max(1, Math.min(SHOWN, (height - ROUND) / TAKE_HEIGHT));
   }

   /** How many takes there are (0 until they are looked for). */
   int count() {
      return takes.size();
   }

   /**
    * Another height (the cards folded or unfolded, or fitted to what is in them): the takes' room is as many
    * whole takes as it holds, and Bitwig lays the card out again (dve.iQ_ clears a widget's sizes and those
    * of the widgets it is in, and asks for a layout; read in its bytecode).
    */
   void resize(long now) {
      try {
         if (now == height || L_()) {
            return;
         }
         height = now;
         rows = rowsAt(now);
         if (takeArea != null) {
            takeArea.again();                                          // its sizes, then each widget's up from it
         }
         iQ_();
      } catch (Throwable t) {
         ProjectPreview.once("the takes card's new height", t);
      }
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

   /**
    * Bitwig's preview strip in a compact card: in the card, so Bitwig counts it as on the screen and its
    * player plays (see the class's note), but of no height and never drawn.
    */
   private final class Unseen extends dWb {
      Unseen(dve content) {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         HL(content);
      }

      @Override
      public tfK mL_() {
         return new tfK(0, 0);
      }

      @Override
      public tfK iH_() {
         try {
            return new tfK(eLY(listWidth()), 0);
         } catch (Throwable t) {
            return new tfK(0, 0);
         }
      }

      @Override
      public tfK nj_() {
         return new tfK(WIDE, 0);
      }

      @Override
      public void b_(SYo g) {                                          // its children's paint: none
      }
   }

   /** The takes' room (logical px): whole takes in the card; in a compact one, all the height it has left. */
   private long listTall() {
      return compact ? Math.max(TAKE_HEIGHT, height - COMPACT_ROUND) : TAKE_HEIGHT * rows;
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
         if (sourcesSeen != Sources.version() && !relooking) {         // a folder added, shown or hidden (here or
            relook();                                                  // in another window): its takes come or go
         }
         if (datesSeen != datesHidden()) {                             // ticked in the gear's panel: the rows again
            refresh();
         }
         if (built && !pickedPath().equals(builtPicked)) {             // dev.8: another take in the strip (the newest
            refresh();                                                 // loaded): its row blue, its panel
         }
         checkPlayer();
         if (bitwig == null && !makeFailed && looked && bitwigFirst() && document() != null) {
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
         boolean playing = bitwig != null && bitwig.tp2() || Player.isPlaying();
         if (shownPlaying == null || playing != shownPlaying) {
            shownPlaying = playing;
            refresh();
         }
         if (lightStrip != null) {
            lightStrip.follow();                                       // its icons, and the place heard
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
         if (!onScreen || takes.isEmpty()) {
            return;
         }
         if (recording()) {
            preloadPending = true;                                     // tried again as the card ticks
            return;
         }
         preloadPending = false;
         boolean busy = bitwig != null && alive(playerProject) && (bitwig.tp2() || loading(bitwig));
         if (Player.isPlaying() && !busy && wanted == null) {          // dev.34: playing on after a size change:
            for (Recordings.Take take : takes) {                       // its take in this card's strip
               if (take.sound != null && Player.isPlaying(take.file)
                     && (lit == null || !lit.file.equals(take.file))) {
                  light(take);
                  refresh();
               }
            }
         }
         if (busy || wanted != null || Player.isPlaying()) {
            return;                                                    // playing, loading, or a take clicked waits
         }
         Recordings.Take newest = newest();                            // the newest finished take: one Bitwig is
         if (newest != takes.get(0)) {                                 // still writing can't be opened yet
            preloadPending = true;                                     // the newest, once it is finished
         }
         if (newest == null) {
            return;
         }
         if (newest.sound != null) {                                   // one the mod reads itself: in its own
            if (lit == null || !lit.file.equals(newest.file) || !newest.version().equals(litVersion)) {
               light(newest);                                          // strip, at once (see LightStrip)
            }
            return;
         }
         if (bitwig == null || !alive(playerProject) || newest.size > PRELOAD_MOST) {
            return;                                                    // no player; or a big packed file, which
         }                                                             // Bitwig loads only when it is clicked
         if (lit != null) {
            unlight();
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
         ProjectPreview.once("loading the newest take into the strip", t);
      }
   }

   /** The newest finished take (null: none): one Bitwig is still writing isn't shown or played yet. */
   private Recordings.Take newest() {
      for (Recordings.Take take : takes) {
         if (take.written) {
            return take;
         }
      }
      return null;
   }

   /** A packed file (FLAC, MP3, ...) larger than this isn't loaded into Bitwig's strip until it is clicked. */
   private static final long PRELOAD_MOST = 64L << 20;

   /**
    * Whether the newest take is one for Bitwig's player to show as the card comes up: only then is Bitwig's
    * player made before a take is clicked (0.2.0-dev.13; until then, with any take: a player, and a load into
    * the audio engine, for every project looked at).
    */
   private boolean bitwigFirst() {
      Recordings.Take newest = newest();
      return newest != null && newest.sound == null && newest.size <= PRELOAD_MOST;
   }

   /** The take in the mod's own strip: its waveform at once, played from the disk (see LightStrip). */
   private void light(Recordings.Take take) {
      try {
         lit = take;
         litVersion = take.version();
         Player.warm();                                                // its first play as quick as the later ones
         if (compact || L_()) {
            return;                                                    // no strip in sight
         }
         lightStrip = new LightStrip(take);
         lightSpot.cfM(lightStrip);
         strip.t_(false);
         lightSpot.t_(true);
      } catch (Throwable t) {
         ProjectPreview.once("showing a take in the light strip", t);
      }
   }

   /** The mod's own strip away: Bitwig's shows again. */
   private void unlight() {
      try {
         lit = null;
         litVersion = null;
         if (lightStrip != null) {
            lightStrip = null;
            lightSpot.cfM(Panel.small(""));
         }
         lightSpot.t_(false);
         strip.t_(true);
      } catch (Throwable t) {
         ProjectPreview.once("taking the light strip away", t);
      }
   }

   /** Bitwig's own icon for an audio file, as its browser shows beside each one. */
   private static dve fileIcon() {
      return dqT.cfM("browser/audio_file.svg");
   }

   /** The take in the strip (the mod's own, or Bitwig's): its path, or "" for none. */
   private String pickedPath() {
      if (lit != null) {
         return lit.file.getPath();
      }
      return loaded == null ? "" : loaded;
   }

   /** Whether that take is the one in the strip: picked, blue, its panel shown. */
   private boolean picked(Recordings.Take take) {
      String path = pickedPath();
      return !path.isEmpty() && path.equals(take.file.getPath());
   }

   /** The picked take among those listed (null: none of them). */
   private Recordings.Take pickedTake(List<Recordings.Take> all) {
      for (Recordings.Take take : all) {
         if (picked(take)) {
            return take;
         }
      }
      return null;
   }

   /** The browser's picked-file blue (measured: see PICKED_BLUE). */
   private static iok pickedColour(dve widget) {
      return new iok(PICKED_BLUE);
   }

   /**
    * The picked take's panel, over the strip (0.3.0-dev.8, as the browser's file panel over its strip):
    * Bitwig's audio-file icon and the take's name, then under the name its length, when it was recorded (not
    * with "Hide recording dates"), its sample rate and, for the project's own takes, the project's tempo
    * ("shwo bpm also next to sample rate"). A part not known (an MP3's length, another folder's tempo) is
    * left out. Nothing picked: empty.
    */
   private dve infoPanel(Recordings.Take take) {
      if (take == null) {
         return Panel.small("");
      }
      dWb top = dWb.IwV(0);                                            // a row: the icon, the name
      top.HL(new Panel.Box(new Panel.Middle(fileIcon(), NAME_LINE), ICON_WIDTH, NAME_LINE));
      top.Hnt(ICON_GAP);
      duY name = duY.MIO(take.name);                                   // the theme's text colour, as the browser's
      try {
         name.Hnt((bitwig.obf.ejt) Panel.noteColour());                 // the notes' white, as the take names (0.3.1-dev.3)
      } catch (Throwable t) {
         ProjectPreview.once("the picked take's name, its colour", t);
      }
      name.MRY(duw.FzB);                                               // cut with an ellipsis when too long
      top.cfM(new Panel.Middle(name, NAME_LINE), 1.0f);
      dWb facts = dWb.IwV(10);                                         // a row of facts, each a label over its value
      String length = take.length();
      if (!length.isEmpty()) {
         facts.HL(fact("Length", length));
      }
      if (!datesSeen && !take.when.isEmpty()) {
         facts.cfM(fact("Recorded", shortWhen(take.when)), 1.0f);      // the room left (cut when too long)
      } else {
         facts.JJY();
      }
      String rate = rateText(take.rate);
      if (!rate.isEmpty()) {
         facts.HL(fact("Rate", rate));
      }
      String bpm = take.own ? bpmText() : "";
      if (!bpm.isEmpty()) {
         facts.HL(fact("BPM", bpm));
      }
      dWb panel = dWb.UNj(2);                                          // a column: the name line, the facts
      panel.HL(top);
      panel.HL(dnF.cfM(facts, 4, (int) STAR_ROOM, 0, 0));             // from under the icon (dev.9: under the
                                                                       // name in dev.8 cut the date short)
      return dnF.cfM(panel, 0, 0, 2, 0);
   }

   /** A label over its value, as the browser's file panel shows them. */
   private static dve fact(String label, String value) {
      dWb fact = dWb.UNj(1);
      fact.HL(Panel.small(label));
      fact.HL(Panel.text(value));
      return fact;
   }

   /** "12 Dec 2026  ·  18:43:12" as "12 Dec 2026 18:43"; anything else as it is. */
   static String shortWhen(String when) {
      int dot = when.indexOf("  \u00b7  ");
      if (dot < 0) {
         return when;
      }
      String time = when.substring(dot + 5);
      return when.substring(0, dot) + " " + (time.length() >= 5 ? time.substring(0, 5) : time);
   }

   /** 44100 as "44.1k", 48000 as "48k"; "" when not known. */
   static String rateText(double rate) {
      if (Double.isNaN(rate) || rate < 1000) {
         return "";
      }
      double k = Math.round(rate / 100.0) / 10.0;
      return (k == Math.rint(k) ? String.valueOf((long) k) : String.valueOf(k)) + "k";
   }

   /** The project's tempo ("123", "122.5"), as last read; "" when not known yet. */
   private String bpmText() {
      try {
         ProjectInfo read = ProjectInfo.cached(project);
         String text = read == null ? "" : read.tempoText();
         return text.endsWith(" BPM") ? text.substring(0, text.length() - 4) : text;
      } catch (Throwable t) {
         ProjectPreview.once("the takes' tempo", t);
         return "";
      }
   }

   /** Bitwig's player stopped, if it plays (a take of the mod's own player is about to). */
   private void stopBitwig() {
      try {
         wanted = null;
         if (bitwig != null && alive(playerProject) && bitwig.tp2()) {
            bitwig.BNq();
         }
      } catch (Throwable t) {
         ProjectPreview.once("stopping Bitwig's preview player", t);
      }
   }

   /** The mod's own player stopped, or came to the take's end: the icons follow. */
   private void ended() {
      try {
         if (!L_()) {
            refresh();
         }
      } catch (Throwable t) {
         ProjectPreview.once("a take's end", t);
      }
   }

   /** A take of the mod's own, played from that frame. */
   private void playLight(Recordings.Take take, long frame) {
      stopBitwig();
      if (lit == null || !lit.file.equals(take.file) || !take.version().equals(litVersion)) {
         light(take);
      }
      Player.play(take.file, frame, this::ended);
      refresh();
   }

   /**
    * The mod's own strip for a WAV or AIFF take (0.2.0-dev.13: "make sure change recordings is instant..and
    * viewable"), looking as Bitwig's own does (0.2.0-dev.18: "we need this styling back", his picture of
    * Bitwig's strip; measured in it): one black plate, and on it the volume bar at the left (dim orange up to
    * where it is set, an orange line on top; 0.2.0-dev.19, dev.18 had taken it for a level meter: "volume was
    * missing initially then arrived, then jumpy"), the take's waveform in Bitwig's blue, and at the right a play
    * (or stop) icon over the speaker, which is whether a click on a take's name plays it (Follow). No time
    * beside it any more (Bitwig's has none; a take's length is in its row).
    *
    * The waveform is read from the file in places, off the UI thread (Sound.peaks: at once, whatever the
    * file's size), and the take plays from the disk (Player), so nothing is loaded into Bitwig's audio engine.
    * A click in the waveform plays from there. While it plays, the played part is dimmed, a white line marks
    * the place heard, and the strip is drawn again some fifteen times a second.
    */
   private final class LightStrip extends dWb {
      private static final long TALL = 38;        // as Bitwig's strip
      private static final int COLUMNS = 2000;    // the waveform as read: more than the strip has pixels
      private static final long METER = 13;       // the volume bar's width, as Bitwig's (11 and 1 each side)
      private static final long ICON = 17;        // the play and speaker icons' boxes, as Bitwig's
      private final Recordings.Take take;
      private final Sound sound;
      private final dnI button = dnI.meo();
      private final dnI speaker = dnI.meo();
      private final Wave wave = new Wave();
      private final VolumeBar meter = new VolumeBar();
      private volatile float[] peaks;
      private Boolean shownPlaying;
      private Boolean shownFollow;
      private dAa speakerIcon;                    // the speaker as last made,
      private boolean speakerTinted;              // and whether it has its colour yet (only once on the screen)
      private long at = -1;                       // the frame heard (-1: not playing)
      private boolean running;                    // the quick redraws are under way

      LightStrip(Recordings.Take take) {
         super();
         this.take = take;
         this.sound = take.sound;
         FzB(IBe.MRY);                                                 // a column
         H_();
         dWb buttons = dWb.UNj(0);                                     // a column: play over the speaker
         buttons.HL(new Panel.Box(button, ICON, ICON));
         buttons.HL(new Panel.Box(speaker, ICON, ICON));
         dWb row = dWb.IwV(5);                                         // a row: the volume, the waveform, the icons
         row.HL(meter);
         row.cfM(wave, 1.0f);
         row.HL(new Panel.Middle(buttons, TALL));
         HL(dnF.cfM(row, 4, 3, 0, 0));                                 // 4 px clear at the left, 3 at the right
         Player.gain(Volume.gain(Volume.at()));                        // as loud as the bar says, from the first play
         follow();
         float[] known = sound.peaksKnown(COLUMNS);
         if (known != null) {
            peaks = known;
         } else {
            ProjectPreview.background(() -> {
               try {
                  float[] read = sound.peaks(COLUMNS);
                  ProjectPreview.ui(() -> {
                     try {
                        peaks = read;
                        if (!L_()) {
                           wave.jbi();                                 // drawn again
                        }
                     } catch (Throwable t) {
                        ProjectPreview.once("showing a take's waveform", t);
                     }
                  });
               } catch (Throwable t) {
                  ProjectPreview.once("reading a take's waveform", t);
               }
            });
         }
      }

      /** The icons and the played part as things stand (twice a second from the card, and at each change). */
      void follow() {
         try {
            if (L_()) {
               return;
            }
            boolean playing = Player.isPlaying(take.file);
            boolean turned = shownPlaying == null || playing != shownPlaying;
            if (turned) {
               shownPlaying = playing;
               dAa play = dAa.mtS();
               play.TMF(playing ? "stop.svg" : "play.svg");
               play.Hnt(() -> click(take));
               play.tp2(HOVER);
               button.cfM(play);
            }
            boolean on = Follow.on();
            if (shownFollow == null || on != shownFollow) {
               shownFollow = on;
               dAa icon = dAa.mtS();
               icon.TMF("play_follow_selection.svg");                  // Bitwig's speaker, as in its own strip
               icon.Hnt(this::speakerClicked);
               icon.tp2(HOVER);
               speaker.cfM(icon);
               speakerIcon = icon;
               speakerTinted = false;
            }
            tintSpeaker();                                             // at every look: it costs nothing
            if (!speakerTinted) {
               ProjectPreview.ui(this::tintSpeaker);                   // and once the new icon has its style
            }
            long before = at;
            at = playing ? Math.max(0, Player.frame(take.file)) : -1;
            if (playing || turned || at != before) {                   // 0.2.0-dev.42: drawn again only while it
               wave.jbi();                                             // plays or as it starts or stops (at every
            }                                                          // tick until then, playing or not)
            if (playing && !running) {
               running = true;
               quick();
            }
         } catch (Throwable t) {
            ProjectPreview.once("the light strip", t);
         }
      }

      /** The speaker clicked: a click on a take's name plays it from now on, or no longer does. */
      private void speakerClicked() {
         try {
            Follow.set(!Follow.on());
            ProjectPreview.log("a take plays as its name is clicked: " + (Follow.on() ? "on" : "off"), null);
            follow();
         } catch (Throwable t) {
            ProjectPreview.once("the strip's speaker", t);
         }
      }

      /**
       * The speaker's colour: light while on, grey while off, from the card's theme as the stars' are. Only
       * once the strip is on the screen. (dev.18 and dev.19 set it once, as the icon was made, from the
       * strip's own theme and with any fault kept quiet: "the white speaker does nothing".)
       */
      private void tintSpeaker() {
         try {
            dAa icon = speakerIcon;
            if (icon == null || !onScreen || L_() || TakesCard.this.L_()) {
               return;
            }
            eff colours = TakesCard.this.jl_().BAa();
            icon.VpW().setValue(Follow.on() ? colours.MYI() : colours.Dah());   // icon_color_style
            speakerTinted = true;
         } catch (Throwable t) {
            ProjectPreview.once("the speaker's colour", t);
         }
      }

      /** While the take plays and the strip is in sight: the played part, drawn again a moment later. */
      private void quick() {
         Recorder.later(66, () -> {
            try {
               if (L_() || !onScreen || lightStrip != this || !Player.isPlaying(take.file)) {
                  running = false;
                  return;
               }
               at = Math.max(0, Player.frame(take.file));
               wave.jbi();
               quick();
            } catch (Throwable t) {
               running = false;
               ProjectPreview.once("the light strip's redraw", t);
            }
         });
      }

      // Bitwig's own strip, as measured in his picture of it (0.2.0-dev.18):
      private static final int PLATE = 0xFF0A0A0A;   // its black,
      private static final int WAVE = 0xFF4490D1;    // its waveform's blue (dev.14 to dev.17: #51ACFA),
      private static final int PLAYED = 0xFF2B5B84;  // that blue dimmed (the part played),
      private static final int LEVEL = 0xFF4B2711;   // its volume bar's body
      private static final int LEVEL_TOP = 0xFFF16E24;   // and the line on top of it

      /** The plate, under all of it. */
      @Override
      public void cfM(SYo g) {
         super.cfM(g);
         try {
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            double w = Sxo(), h = yiX();
            if (w <= 0 || h <= 0) {
               return;
            }
            iok plate = new iok(PLATE);
            Look.round(g, 0, 0, w, h, (int) Math.round(3 * u), plate);
         } catch (Throwable t) {
            ProjectPreview.once("the light strip's plate", t);
         }
      }

      /** Columns from..to of the waveform as one filled shape, mirrored about the middle line. */
      private void shape(SYo g, double[] half, int from, int to, double x0, double u, double middle, iok colour) {
         if (to <= from) {
            return;
         }
         g.nVd();                                                      // a new path
         g.MRY(x0 + from * u, middle - half[from]);                    // move to
         for (int i = from; i < to; i++) {
            g.cfM(x0 + (i + 0.5) * u, middle - half[i]);               // line to: along the top
         }
         g.cfM(x0 + to * u, middle - half[to - 1]);
         g.cfM(x0 + to * u, middle + half[to - 1]);
         for (int i = to - 1; i >= from; i--) {
            g.cfM(x0 + (i + 0.5) * u, middle + half[i]);               // back along the bottom
         }
         g.cfM(x0 + from * u, middle + half[from]);
         g.E3();                                                       // closed
         g.Hnt(colour);
         g.wGc();                                                      // filled
      }

      /**
       * The volume, as Bitwig's bar: dim orange from 4 px above the plate's bottom up to where it is set, with
       * an orange line on top; always there, playing or not. A click in it sets it to the click's height, and
       * a drag moves it with the mouse (VolumeDrag) (Volume: the take as it is at about four fifths of the
       * way up, where it starts; +6 dB at the top; silence at the bottom). What plays follows at once.
       */
      private final class VolumeBar extends dWb {
         VolumeBar() {
            super();
            FzB(IBe.MRY);
            H_();
         }

         private tfK size() {
            return new tfK(eLY(METER), eLY(TALL));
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
         public boolean cfM(double x, double y, eoV keys) {            // protected in Bitwig; public in the compile jar
            return true;                                               // a press here is the bar's
         }

         @Override
         public void cfM(dJH press) {                                  // protected in Bitwig; public in the compile jar
            try {
               to(press.Grk());                                        // in the widget (dve.cfM(dJH) checks it so)
            } catch (Throwable t) {
               ProjectPreview.once("a click in the volume bar", t);
            }
         }

         /**
          * A press of the left button here gets a tracker of the bar's own, as Bitwig's buttons give theirs
          * (dzg.MRY; the window asks each widget under the mouse through dve.IwV, and hands the tracker the
          * press, every move and the release): the volume follows the mouse while the button is down
          * (0.2.0-dev.20: "add dragging to the volume bar").
          */
         @Override
         public drX MRY(eoW button, double x, double y, eoV keys, int clicks) {   // protected in Bitwig; public in the compile jar
            try {
               if (button == eoW.cfM && !L_()) {
                  return new VolumeDrag(this::to);
               }
            } catch (Throwable t) {
               ProjectPreview.once("a press in the volume bar", t);
            }
            return super.MRY(button, x, y, keys, clicks);
         }

         /** The volume set to a height in the bar (the widget's own y, 0 at its top). */
         private void to(double y) {
            try {
               if (L_()) {
                  return;
               }
               double h = yiX();
               double edge = eLY(4L);                                  // the bar's 4 px clear, top and bottom
               if (h <= 2 * edge) {
                  return;
               }
               float place = (float) Math.max(0, Math.min(1, (h - edge - y) / (h - 2 * edge)));
               if (Math.abs(place - Volume.UNITY) < 0.04f) {
                  place = Volume.UNITY;                                // near the take as it is: just that
               }
               if (place == Volume.at()) {
                  return;
               }
               Volume.set(place);
               Player.gain(Volume.gain(place));
               jbi();                                                  // drawn again
            } catch (Throwable t) {
               ProjectPreview.once("setting the volume", t);
            }
         }

         @Override
         public void cfM(SYo g) {
            super.cfM(g);
            try {
               double u = g.cfM(1000L) / 1000.0;                       // one pixel at the drawing's scale
               double w = Sxo(), h = yiX();
               if (w <= 0 || h <= 8 * u) {
                  return;
               }
               double top = 4 * u, bottom = h - 4 * u;
               double y = Math.round(bottom - Volume.at() * (bottom - top));
               iok body = new iok(LEVEL);
               iok line = new iok(LEVEL_TOP);
               if (bottom - y > 2 * u) {
                  xWe.cfM(g, u, 0, y + 2 * u, w, bottom - y - 2 * u, body, body, 0);
               }
               xWe.cfM(g, u, 0, Math.min(y, bottom - 2 * u), w, 2 * u, line, line, 0);
            } catch (Throwable t) {
               ProjectPreview.once("the light strip's volume bar", t);
            }
         }
      }

      /** The waveform: takes a press (played from there), and draws itself. */
      private final class Wave extends dWb {
         Wave() {
            super();
            FzB(IBe.MRY);
            H_();
         }

         @Override
         public tfK mL_() {
            return new tfK(eLY(40L), eLY(TALL));
         }

         @Override
         public tfK iH_() {
            return mL_();
         }

         @Override
         public tfK nj_() {
            return new tfK(WIDE, eLY(TALL));
         }

         @Override
         public boolean cfM(double x, double y, eoV keys) {            // protected in Bitwig; public in the compile jar
            return true;                                               // a press here is the waveform's
         }

         @Override
         public void cfM(dJH press) {                                  // protected in Bitwig; public in the compile jar
            try {
               double wide = Sxo();
               double x = press.hbP();                                 // in the widget (dve.cfM(dJH) checks it so)
               if (wide <= 0 || sound.frames <= 0) {
                  return;
               }
               long frame = (long) (Math.max(0, Math.min(1, x / wide)) * sound.frames);
               ProjectPreview.ui(() -> {                               // after the press
                  try {
                     if (!L_() && take.written) {
                        playLight(take, Math.min(frame, sound.frames - 1));
                     }
                  } catch (Throwable t) {
                     ProjectPreview.once("playing a take from a place in it", t);
                  }
               });
            } catch (Throwable t) {
               ProjectPreview.once("a click in a take's waveform", t);
            }
         }

         @Override
         public void cfM(SYo g) {
            super.cfM(g);
            try {
               // 0.2.0-dev.14 ("player has changed color"; his choice: "Blue, like before"): a filled waveform
               // in Bitwig's blue, a white line at the place heard, the played part the same blue dimmed.
               // 0.2.0-dev.18: the plate is the strip's (under the volume bar and the icons too), the blue as
               // measured in his picture of Bitwig's strip.
               double u = g.cfM(1000L) / 1000.0;                       // one pixel at the drawing's scale
               double w = Sxo(), h = yiX();
               iok blue = new iok(WAVE);
               iok dim = new iok(PLAYED);
               if (w <= 0 || h <= 0) {
                  return;
               }
               float[] read = peaks;
               double middle = Math.round(h / 2);
               double room = h / 2 - 3 * u;
               double x0 = 0;
               double inside = w;
               int columns = (int) Math.floor(inside / u);             // one a pixel
               double heard = at < 0 || sound.frames <= 0 ? -1 : at / (double) sound.frames;
               if (read == null || read.length == 0 || columns <= 0) {
                  xWe.cfM(g, u, x0, middle, Math.max(0, inside), u, blue, blue, 0);   // not read yet: a line
                  return;
               }
               double[] half = new double[columns];
               for (int c = 0; c < columns; c++) {
                  int from = (int) ((long) c * read.length / columns);
                  int to = Math.max(from + 1, (int) ((long) (c + 1) * read.length / columns));
                  float peak = 0;
                  for (int i = from; i < to && i < read.length; i++) {
                     peak = Math.max(peak, read[i]);
                  }
                  half[c] = Math.max(u / 2, peak * room);
               }
               int split = heard < 0 ? 0 : Math.max(0, Math.min(columns, (int) Math.round(heard * columns)));
               shape(g, half, 0, split, x0, u, middle, dim);           // what has played
               shape(g, half, split, columns, x0, u, middle, blue);    // what is to come (all of it when stopped)
               if (heard >= 0) {
                  iok line = new iok(0xFFFFFFFF);                      // the place heard: a white line
                  xWe.cfM(g, u, x0 + split * u, 2 * u, u, h - 4 * u, line, line, 0);
               }
            } catch (Throwable t) {
               ProjectPreview.once("a take's waveform", t);
            }
         }
      }
   }

   /**
    * The volume bar's press tracker (0.2.0-dev.20). Bitwig's window hands it the press (cfM(dJH)), every move
    * until the release (drX.hUR(dJM) adds the move up, then cfM(dJM)) and the release (cfM(dJI), which ends
    * it: not overridden). Where the mouse is, in the bar: where it was pressed (ODA(), the y dve.IwV gave)
    * plus how far it has moved down since (OzW()).
    *
    * 0.2.0-dev.22: jC_() says true. The window (dpl) hands a tracker the moves only if it does
    * ("E3 != null && E3.jC_()", read in its bytecode; drX's own says false), so up to dev.21 the press set the
    * volume and the drag did nothing ("volume control is still not working.. check bitwigs one?": Bitwig's
    * own, avf, says true there).
    */
   private static final class VolumeDrag extends drX {
      private final java.util.function.DoubleConsumer to;             // takes the height in the bar

      VolumeDrag(java.util.function.DoubleConsumer to) {
         super();
         this.to = to;
      }

      @Override
      public boolean jC_() {                                           // the moves, too, are this tracker's
         return true;
      }

      @Override
      public void cfM(dJH press) {
         try {
            to.accept(ODA());
         } catch (Throwable t) {
            ProjectPreview.once("a press on the volume bar", t);
         }
      }

      @Override
      public void cfM(dJM move) {
         try {
            to.accept(ODA() + OzW());
         } catch (Throwable t) {
            ProjectPreview.once("dragging the volume bar", t);
         }
      }
   }

   /**
    * A take's name with an orange dot before it (0.2.0-dev.11: "highlight secondary project tracks with
    * orange dot next to filename"): a take from one of the project's other folders, not its own
    * master-recordings. The name, moved right by the dot's room; the dot (the theme's accent, Bitwig's
    * orange) painted in that room, on the middle of the name's height. As tall as the name alone.
    */
   private static final class Dotted extends dWb {
      private static final long SIZE = 6;        // the dot's width and height
      private static final long ROOM = 10;       // from the box's left to the name

      Dotted(dve name) {
         super();
         FzB(IBe.MRY);                                                 // a column: the name, filling it
         H_();
         HL(dnF.cfM(name, (int) ROOM, 0, 0, 0));
      }

      @Override
      public void cfM(SYo g) {
         super.cfM(g);                                                 // the name
         try {
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            double size = SIZE * u;
            double y = Math.round((yiX() - size) / 2);
            iok dot = Panel.colour(this, "Accent (default)");
            if (dot != null) {
               Look.round(g, 0, y, size, size, (int) Math.round(size / 2), dot);
            }
         } catch (Throwable t) {
            ProjectPreview.once("a take's dot", t);
         }
      }
   }

   /**
    * A take's name in its row (dev.14): at its own width, or less when the row is short (its least width is
    * NAME_LEAST, and its label cuts the name with an ellipsis), and never wider than the list has room for beside
    * the icon, the play button and the star. Until dev.14 the name was as wide as its text and the play button
    * and the star came straight after it: the stars were not in line, and a long name pushed both out of sight.
    */
   private static final class NameBox extends dWb {
      private final long most;                 // its greatest width (device px); 0: its name's own

      NameBox(dve content, long most) {
         super();
         this.most = most;
         FzB(IBe.cfM);                                                 // a row
         H_();
         HL(content);
      }

      private long capped(long wide) {
         return most > 0 ? Math.min(wide, most) : wide;
      }

      @Override
      public tfK mL_() {
         tfK least = super.mL_();
         try {
            return new tfK(Math.min(least.FzB(), eLY(NAME_LEAST)), least.IwV());
         } catch (Throwable t) {
            ProjectPreview.once("a take's name's least size", t);
            return least;
         }
      }

      @Override
      public tfK iH_() {
         tfK wanted = super.iH_();
         try {
            return new tfK(Math.max(1, capped(wanted.FzB())), wanted.IwV());
         } catch (Throwable t) {
            ProjectPreview.once("a take's name's size", t);
            return wanted;
         }
      }

      @Override
      public tfK nj_() {
         tfK wanted = super.iH_();
         try {
            return new tfK(Math.max(1, capped(wanted.FzB())), wanted.IwV());   // never 0 wide: a box leaves that out
         } catch (Throwable t) {
            ProjectPreview.once("a take's name's greatest size", t);
            return wanted;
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

   /**
    * One take's row, of fixed size. Right-clicked anywhere on it, it offers Rename…: Bitwig makes the menu
    * for the widget under the mouse, then asks each widget above it that says it has a menu (ja_) to add
    * to it (cfM(menu, event)); the menu shows if anything was added.
    */
   private final class TakeRow extends dWb {
      private final Recordings.Take take;
      private final dve play;                  // its play (or stop) button: in sight while the mouse is on the row
      private final boolean plays;             // ... or while the take plays

      TakeRow(Recordings.Take take, dve content, dve play, boolean plays) {
         super();
         this.take = take;
         this.play = play;
         this.plays = plays;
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
            if (compact) {                                             // no strip to pick it into: it plays, or stops
               ProjectPreview.ui(() -> click(take));
            } else {
               ProjectPreview.ui(() -> cue(take));                     // after the press: the rows are made again
            }
         } catch (Throwable t) {
            ProjectPreview.once("clicking a take", t);
         }
      }

      /** Bitwig sends the mouse's entering and leaving (dJJ, dJL) only to a widget that asks for them. */
      @Override
      public boolean iD_() {
         return true;
      }

      @Override
      public void cfM(dJJ entered) {                                    // protected in Bitwig; public in the compile jar
         super.cfM(entered);
         over(true);
      }

      @Override
      public void cfM(dJL left) {
         super.cfM(left);
         over(false);
      }

      /** The play button in sight while the mouse is on the take (moving onto the button doesn't leave it). */
      private void over(boolean on) {
         try {
            play.t_(on || plays);
            jbi();                                                     // drawn again
         } catch (Throwable t) {
            ProjectPreview.once("a take's hover", t);
         }
      }

      /** The take picked (in the strip): its row in the theme's picked-item blue, as the browser's. */
      @Override
      public void cfM(SYo g) {
         super.cfM(g);
         try {
            if (!compact && picked(take)) {
               iok blue = pickedColour(this);
               if (blue != null) {
                  double u = g.cfM(1000L) / 1000.0;                    // one pixel at the drawing's scale
                  xWe.cfM(g, u, 0, 0, Sxo(), yiX(), blue, blue, 0);
               }
            }
         } catch (Throwable t) {
            ProjectPreview.once("a picked take's colour", t);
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
            boolean own = take.own;
            ProjectPreview.files(() -> move(old, target, own));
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
         boolean own = take.own;
         letGo(file);
         ProjectPreview.trashing(() -> trash(file, starred, own));
      } catch (Throwable t) {
         ProjectPreview.once("deleting a take", t);
      }
   }

   private void trash(File file, boolean starred, boolean own) {
      try {
         Recordings.trash(file);
         ProjectPreview.log("take moved to the Trash: " + file.getName(), null);
         ProjectPreview.files(() -> {
            if (starred) {
               try {
                  Recordings.star(file, false, own);                   // off favourites.txt (or the settings)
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
         if (!other.file.equals(old) && java.util.Objects.equals(other.file.getParentFile(), target.getParentFile())
               && Recordings.stem(other.file.getName())                // (in its own folder: another folder's take
               .equalsIgnoreCase(Recordings.stem(target.getName()))) {   // may share it) "Take.mp3" beside "Take.wav": one name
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
         if (lit != null && lit.file.equals(take)) {
            unlight();                                                 // the newest is shown again once listed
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
   private void move(File old, File target, boolean own) {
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
            Recordings.renamed(old, target, own);                      // its star goes with it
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
      /** Its sizes asked again (another number of takes in sight), and a layout (dve.iQ_). */
      void again() {
         iQ_();
      }

      TakeArea() {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         dve scrolled = Scrolling.of(list);
         scroller = scrolled instanceof Scrolling.View view ? view : null;
         HL(scrolled);
      }

      /**
       * The takes on the browser's black, as its files (0.3.0-dev.8; the black since dev.9). With the cards
       * grey ("Black backgrounds" off, dev.10), on the card's grey: nothing painted.
       */
      @Override
      public void cfM(SYo g) {
         super.cfM(g);
         try {
            if (!Look.black()) {
               return;
            }
            iok ground = new iok(LIST_GROUND);
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            xWe.cfM(g, u, 0, 0, Sxo(), yiX(), ground, ground, 0);
         } catch (Throwable t) {
            ProjectPreview.once("the takes' background", t);
         }
      }

      @Override
      public tfK mL_() {
         try {
            return new tfK(0, eLY(listTall()));
         } catch (Throwable t) {
            return new tfK(0, TAKE_HEIGHT);
         }
      }

      @Override
      public tfK iH_() {
         try {
            return new tfK(eLY(listWidth()), eLY(listTall()));
         } catch (Throwable t) {
            return new tfK(listWidth(), TAKE_HEIGHT);
         }
      }

      @Override
      public tfK nj_() {
         try {
            return new tfK(Long.MAX_VALUE, eLY(listTall()));            // never taller: no part of one more take
         } catch (Throwable t) {                                       // (a compact card: the height it has)
            return new tfK(Long.MAX_VALUE, TAKE_HEIGHT);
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
      if (Player.isPlaying(take.file)) {
         return true;
      }
      return bitwig != null && take.file.getPath().equals(loaded) && bitwig.tp2();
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
      sourcesSeen = Sources.version();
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
         if (found == null) {
            return;
         }
         if (looked && same(found, takes)) {                           // as they were: the rows stay. 0.2.0-dev.42:
            refresh();                                                 // but the header may not (the Record-to
            return;                                                    // folder or the folders changed: one tab or
         }                                                             // two, which one; "all hidden"): refresh
                                                                       // makes it again only if it differs
         boolean newer = !found.isEmpty() && (takes.isEmpty() || !found.get(0).file.equals(takes.get(0).file));
         boolean changed = loaded != null && writtenSince(found);
         boolean another = !looked || found.size() != takes.size();
         takes = found;
         looked = true;
         remembered = false;
         remember();                                                   // dev.42: for the project's next card
         if (another && counted != null) {
            try {
               counted.run();                                          // the fold fits the cards to the takes
            } catch (Throwable t) {
               ProjectPreview.once("telling the fold how many takes there are", t);
            }
         }
         if (newer && scroller != null) {
            scroller.toStart();                                        // the new take, at the top
         }
         boolean made = false;
         if (lit != null) {                                            // the take in the light strip, as now
            Recordings.Take now = null;                                // listed
            for (Recordings.Take take : takes) {
               if (take.file.equals(lit.file)) {
                  now = take;
                  break;
               }
            }
            if (now == null || now.sound == null) {
               unlight();                                              // renamed, deleted, or its folder hidden
            } else if (!now.version().equals(litVersion)) {
               light(now);                                             // written to since: its waveform again
            } else {
               lit = now;
            }
         }
         if (onScreen && bitwig == null && !makeFailed && bitwigFirst() && document() != null) {
            makePlayer();                                              // the strip comes with the first rows
            made = bitwig != null;
         }
         refresh();
         if (newer || made || changed || loaded == null && lit == null) {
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
         if (take.sound != null) {                                     // one the mod reads itself: its own player,
            if (Player.isPlaying(take.file)) {                         // at once (0.2.0-dev.13)
               Player.stop();
               refresh();
            } else {
               playLight(take, 0);
            }
            return;
         }
         if (lit != null) {
            unlight();                                                 // Bitwig's strip shows this one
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
         if (L_() || compact) {
            return;                                                    // disposed: replaced by a newer card; or
         }                                                             // compact: no strip in sight to load it into
         if (!take.written) {                                          // (and loading another stops the one playing)
            notice("Still recording");
            return;
         }
         if (take.sound != null) {                                     // one the mod reads itself: its waveform
            if (lit != null && lit.file.equals(take.file) && take.version().equals(litVersion)) {
               return;                                                 // in the strip, as it is now
            }
            if (Follow.on()) {                                         // the strip's speaker: it plays, too
               playLight(take, 0);
               return;
            }
            stopBitwig();                                              // as loading another into Bitwig's does
            Player.stop();
            light(take);
            refresh();
            return;
         }
         if (lit != null) {
            unlight();                                                 // Bitwig's strip shows this one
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
         bitwig.cfM(path, true);                                       // dev.8: and played if the strip's speaker
                                                                       // (Bitwig's "play on selection") is on, as the
                                                                       // browser's (dev.24 to dev.7: never played)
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
         File folder = new File(project.getParentFile(), "master-recordings");   // (the magnifier shows only
         ProjectPreview.background(() -> Panel.openFolder(folder));    // without the two tabs: the project's own)
      } catch (Throwable t) {
         ProjectPreview.once("opening the master recordings", t);
      }
   }

   /**
    * Whether the header is two tabs, "Master recordings" and "User" (0.2.0-dev.26: "when you [add] a second
    * recording location, split the header into two cards, master and user, put the right files in the right
    * places"): the project has another folder shown, or records to one, or a take from one is listed.
    */
   private boolean split() {
      try {
         for (Recordings.Take take : takes) {
            if (!take.own) {
               return true;
            }
         }
         if (Sources.recordTo(project) != null) {
            return true;
         }
         File mine = Sources.own(project).getAbsoluteFile();
         for (File folder : Sources.of(project)) {
            if (!folder.getAbsoluteFile().equals(mine)) {
               return true;
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("the takes' two tabs", t);
      }
      return false;
   }

   /** The tab in sight when there are two: the one clicked; until one is, where the project records to. */
   private boolean user() {
      try {
         return userTab != null ? userTab : Sources.recordTo(project) != null;
      } catch (Throwable t) {
         ProjectPreview.once("the takes' tab", t);
         return false;
      }
   }

   private void tab(boolean user) {
      try {
         userTab = user;
         remember();                                                   // dev.42: for the project's next card
         refresh();
         if (takeArea != null) {
            takeArea.again();
         }
      } catch (Throwable t) {
         ProjectPreview.once("a takes tab clicked", t);
      }
   }

   private static final String DATES_KEY = "takes.dates.hidden";
   private static volatile Boolean datesHidden;                        // null: not read yet

   /**
    * "Hide recording dates" in the gear's panel (0.2.0-dev.28: "also to this menu show hide recording dates";
    * his choice: the rows keep their two lines, only the date and time go). One setting for every project,
    * kept in the mod's settings.
    */
   static boolean datesHidden() {
      Boolean known = datesHidden;
      if (known != null) {
         return known;
      }
      boolean read = false;
      try {
         bml.api.Settings kept = Fold.store();
         if (kept != null) {
            read = kept.getBoolean(DATES_KEY, false);
         }
      } catch (Throwable t) {
         ProjectPreview.once("reading whether the takes' dates are hidden", t);
      }
      datesHidden = read;
      return read;
   }

   static void datesHidden(boolean now) {
      datesHidden = now;
      try {
         bml.api.Settings kept = Fold.store();
         if (kept != null) {
            kept.putBoolean(DATES_KEY, now);
         }
      } catch (Throwable t) {
         ProjectPreview.once("keeping whether the takes' dates are hidden", t);
      }
   }

   /** The header and the rows as things stand. */
   private void refresh() {
      try {
         if (L_()) {
            return;                                                    // disposed: replaced by a newer card
         }
         boolean split = split(), user = split && user();
         datesSeen = datesHidden();
         List<Recordings.Take> all = takes, takes = all;                // the tab's takes, when there are two tabs
         if (split) {
            takes = new ArrayList<>();
            for (Recordings.Take take : all) {
               if (take.own != user) {
                  takes.add(take);
               }
            }
         }
         int n = takes.size();
         // 0.2.0-dev.42: made again only when what it shows has changed. A click on a take's icon ran this two
         // or three times (the click, the player's "ended", the next tick), each making every row anew. What
         // the header and the rows are made from: the takes (the list itself: it is never changed in place,
         // and a look that finds any change brings a new list of new takes, which the rows' clicks hold),
         // the tabs, the dates hidden or not, a notice, whether the takes are known yet ("…"), the folders
         // (the words of an empty list), and which rows show the stop icon. Not skipped until the stars
         // have their colour (they get it only once the card is in a window). In doubt, made again.
         StringBuilder stops = new StringBuilder();
         for (int i = 0; i < n; i++) {
            if (playing(takes.get(i))) {
               stops.append(i).append(' ');
            }
         }
         String playingNow = stops.toString();
         String pickedNow = pickedPath();
         boolean known = looked || remembered;
         int sources = Sources.version();
         if (built && builtTinted && all == builtAll && split == builtSplit && user == builtUser
               && datesSeen == builtDates && known == builtKnown && sources == builtSources
               && java.util.Objects.equals(notice, builtNotice) && playingNow.equals(builtPlaying)
               && pickedNow.equals(builtPicked)) {
            if (lightStrip != null) {
               lightStrip.follow();                                    // its icon, as before
            }
            return;
         }
         built = false;                                                // (a fault half way: made again next time)
         String text = notice != null ? notice : "Master recordings";  // a notice for a few seconds (see tick)
         dWb top = dWb.IwV(4);                                         // a row: the label, the magnifier (dev.24)
         dWb label = dWb.UNj(0);                                       // the label at the top, at its own height,
         if (split && notice == null) {                                // two tabs: the one in sight is bright
            label.HL(new Panel.Tab("Master recordings", !user, () -> tab(false), true, 1));   // dev.29: the tab
                                                                       // in sight underlined, as the band's tabs
         } else {
            label.HL(Panel.label(text));                               // ... as before (in line with the other
         }
         label.JJY();                                                  // cards' labels)
         top.HL(label);
         if (n > 0 && !split) {                                        // takes listed: the folder is there (with
                                                                       // two tabs, dev.29: on each folder's heading)
            dAa reveal = dAa.mtS();
            reveal.TMF("search.svg");                                  // the magnifier, as beside the project's name
            reveal.Hnt(this::openRecordings);
            reveal.tp2(HOVER);
            top.HL(new Panel.Middle(new Panel.Box(reveal, 16, 16), HEADER_HEIGHT));   // the whole icon
         }
         if (split && notice == null) {
            dWb second = dWb.UNj(0);
            second.HL(new Panel.Tab("Custom", user, () -> tab(true), true, 1));   // dev.29: "Custom" ("User" in
            second.JJY();                                               // dev.26 to dev.28)
            top.Hnt(14);
            top.HL(second);
         }
         top.JJY();
         header.cfM(top);
         dWb rows = dWb.UNj(0);                                        // a column of all the takes (it scrolls)
         List<Object[]> stars = new ArrayList<>();                     // {star, starred}: tinted once shown
         if (n == 0) {
            boolean none = !Sources.ownShown(project) && Sources.of(project).isEmpty();   // every source is hidden
            rows.HL(dnF.cfM(Panel.small(!known ? "…" : none ? "All hidden: see the gear's panel."
                  : user ? "None in the custom folders yet." : split && !Sources.ownShown(project)
                  ? "Hidden: see the gear's panel." : compact ? "None yet." : "None yet: record one with REC."),
                  0, 0, 4, 0));                                        // (a compact card has no record bar)
         }
         // dev.33 ("remove this, magnifiers should be in settings"): no folder headings in the list (the two
         // tabs say which takes these are; each folder's magnifier is in the gear's panel).
         // 0.3.0-dev.8 ("can we show it like this", his picture and video of Bitwig's browser): one line a take,
         // as the browser lists files: Bitwig's audio-file icon, the name, then (right) a play button, in sight
         // while the mouse is on the take or while it plays (a stop button then), and the star. The take
         // picked (in the strip) is blue, as the browser's picked file. Its date and length are in the panel
         // over the strip (see infoPanel). Until dev.7: two lines, the play icon at the left, the date and the
         // length under the name.
         long nameMost = 0;                                            // dev.14: a name's greatest width (device px):
         try {                                                         // the list's, less the row's other parts and
            long wide = list.Sxo();                                    // the scroll bar. 0: not laid out yet, no cap
            if (wide > 0) {
               nameMost = Math.max(eLY(NAME_LEAST),
                     wide - eLY(ICON_WIDTH + ICON_GAP + PLAY_WIDTH + STAR_WIDTH + STAR_ROOM + SCROLL_ROOM));
            }
         } catch (Throwable t) {
            ProjectPreview.once("the takes' names' room", t);
         }
         for (int i = 0; i < n; i++) {
            Recordings.Take take = takes.get(i);
            boolean plays = playing(take);
            dAa play = dAa.mtS();
            play.TMF(plays ? "stop.svg" : "play.svg");
            play.Hnt(() -> click(take));
            play.tp2(HOVER);
            play.t_(plays);                                            // in sight while it plays, or the mouse is on it
            dAa star = dAa.mtS();
            star.TMF(take.favourite ? "favorite_on.svg" : "favorite_off.svg");   // the browser's own stars
            star.Hnt(() -> star(take));
            star.tp2(HOVER);
            stars.add(new Object[] {star, take.favourite});
            dve name = Panel.text(take.name);                          // cut with an ellipsis when too long
            if (!take.own) {                                           // from one of the project's other folders:
               name = new Dotted(name);                                // an orange dot before its name
            }
            dWb row = dWb.IwV(0);                                      // a row: icon, name, play, star
            row.HL(new Panel.Box(new Panel.Middle(fileIcon(), TAKE_HEIGHT), ICON_WIDTH, TAKE_HEIGHT));
            row.Hnt(ICON_GAP);
            row.HL(new NameBox(new Panel.Middle(name, TAKE_HEIGHT), nameMost));   // dev.14: squeezed first (its label
            row.JJY();                                                 // cuts it with an ellipsis); the play button
                                                                       // and the star at the row's right, in line
            row.HL(new Panel.Box(new Panel.Middle(play, TAKE_HEIGHT), PLAY_WIDTH, TAKE_HEIGHT));
            row.HL(new Panel.Box(new Panel.Middle(star, TAKE_HEIGHT), STAR_WIDTH, TAKE_HEIGHT));
            rows.HL(new TakeRow(take, dnF.cfM(row, 0, (int) STAR_ROOM, 0, 0), play, plays));   // right-click: Rename…
         }
         list.cfM(rows);
         if (!compact) {
            info.cfM(infoPanel(pickedTake(all)));                      // dev.8: the picked take's panel
         }
         builtTinted = tint(stars);
         builtAll = all;
         builtSplit = split;
         builtUser = user;
         builtDates = datesSeen;
         builtKnown = known;
         builtSources = sources;
         builtNotice = notice;
         builtPlaying = playingNow;
         builtPicked = pickedNow;
         built = true;
         if (lightStrip != null) {
            lightStrip.follow();                                       // its icon, as the rows' icons
         }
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
               Recordings.star(take.file, on, take.own);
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

   /**
    * The stars, once shown: the accent for a starred take, grey for the others (as the record icon). Whether
    * they got their colour (dev.42): only from a card that is on the screen is it sure to be the window's.
    */
   private boolean tint(List<Object[]> stars) {
      try {
         eff colours = jl_().BAa();
         eeY accent = colours.cfM("Accent (default)");
         for (Object[] s : stars) {
            boolean starred = (Boolean) s[1];
            ((dAa) s[0]).VpW().setValue(starred && accent != null ? accent : colours.Dah());   // icon_color_style
         }
         return onScreen;
      } catch (Throwable t) {
         ProjectPreview.once("the stars' colour", t);
         return false;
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
         if (resizing()) {
            return;                                                    // dev.34: the view changed size; it plays on
         }
         for (Recordings.Take take : takes) {
            if (Player.isPlaying(take.file)) {
               Player.stop();
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("stopping the preview", t);
      }
   }

   private static volatile long resizedAt;                             // System.nanoTime() of the last size change

   /**
    * 0.2.0-dev.34 ("the audio playing from the preview cuts off if you change the size, would be nice if it
    * didn't"): the panel says its boxes or arrangement are changing size (a fold arrow, a view picked in the
    * gear's panel). A takes card taken off the screen within the next second, with the boxes still in sight,
    * was swapped for its other form (expanded / compact) or laid out again: the mod's own player plays on,
    * and the new card shows the take. (Bitwig's own player, for takes the mod doesn't read itself, still
    * stops: its strip goes with the card.)
    */
   static void resizing(boolean now) {
      resizedAt = now ? System.nanoTime() : 0;
      if (now) {
         try {
            Recorder.later(STRAY_MS, TakesCard::stray);                // dev.42: and a look, once it is over
         } catch (Throwable t) {
            ProjectPreview.once("asking for a look at what plays after a size change", t);
         }
      }
   }

   private static final long STRAY_MS = 1200;                          // a little after the "plays on" second

   /**
    * 0.2.0-dev.42, on the UI thread, a little after a size change's "plays on" second: if the mod's own
    * player still plays a file that no takes card in sight lists, it is stopped. The second lets a card
    * leave the screen without stopping its take, because a new card is to take it over; when none did (the
    * Dashboard closed in that second, another project came up), nothing in sight could stop it any more.
    */
   private static void stray() {
      try {
         File playing = Player.playing();
         if (playing == null) {
            return;
         }
         List<TakesCard> cards = new ArrayList<>();
         synchronized (LIVE) {
            for (WeakReference<TakesCard> ref : LIVE) {
               TakesCard card = ref.get();
               if (card != null) {
                  cards.add(card);
               }
            }
         }
         for (TakesCard card : cards) {
            if (card.onScreen && !card.L_() && card.lists(playing)) {
               return;                                                 // in sight, with its stop icon
            }
         }
         Player.stop();
         ProjectPreview.log("stopped a take that played on with no takes card in sight: " + playing.getName(), null);
      } catch (Throwable t) {
         ProjectPreview.once("looking at what plays after a size change", t);
      }
   }

   /** Whether the card lists that file as one of its takes. */
   private boolean lists(File file) {
      for (Recordings.Take take : takes) {
         if (take.file.equals(file)) {
            return true;
         }
      }
      return false;
   }

   private static boolean resizing() {
      long at = resizedAt;
      return at != 0 && System.nanoTime() - at < 1_000_000_000L
            && !(Fold.CARDS.folded() && (Fold.CARDS.mode() == Fold.Mode.HIDE || Fold.CARDS.mode() == Fold.Mode.TITLE));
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
         Look.card(this, g);                                           // black or grey, in its rounded grey border
      } catch (Throwable t) {
         ProjectPreview.once("takes card paint", t);
      }
      super.cfM(g);
   }
}
