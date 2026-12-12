package io.github.josepi909.projectbrowser;

import bitwig.obf.bDS;                                                  // an on/off value (a tick box's)
import bitwig.obf.dzv;                                                  // Bitwig's tick box
import bitwig.obf.LJt;                                                  // a property holding a text (the picker's palette)
import bitwig.obf.Sxr;                                                  // a size policy: a fixed size
import bitwig.obf.aBg;
import bitwig.obf.aBl;                                                  // the Dashboard: its sizes                                                  // the Dashboard's projects page
import bitwig.obf.cGH;                                                  // Bitwig's colour picker: the palette's colours,
                                                                        // its X and its palette chooser (the track menu's)
import bitwig.obf.dAa;                                                  // a button: text and/or icon, and a click action
import bitwig.obf.dDj;                                                  // a plain grid of colours to click
import bitwig.obf.dJH;                                                  // a mouse press, handed to the widget it is for
import bitwig.obf.dKW;                                                  // a right-click menu, as it is made
import bitwig.obf.dWb;                                                  // a row or column of widgets
import bitwig.obf.dnF;                                                  // a padding around one widget: left, right, top, bottom
import bitwig.obf.dnI;                                                  // a holder of one widget, swapped at will
import bitwig.obf.dnf;                                                  // a window's popups: shows a menu at a place
import bitwig.obf.doW;                                                  // a double-click action
import bitwig.obf.dsg;                                                  // a window's root panel: its keyboard focus
import bitwig.obf.duf;                                                  // the item lists' key actions and context
import bitwig.obf.dug;                                                  // the navigation key actions
import bitwig.obf.dqT;                                                  // an icon (an SVG of Bitwig's, its own colours)
import bitwig.obf.duG;                                                  // a window's top widget
import bitwig.obf.duY;                                                  // a single-line text, cut with an ellipsis
import bitwig.obf.dut;                                                  // a plain label
import bitwig.obf.duw;                                                  // how a text is cut when too long
import bitwig.obf.dve;                                                  // a widget
import bitwig.obf.ecL;                                                  // a text field's text, as a model
import bitwig.obf.ecM;                                                  // ... told of each change to it
import bitwig.obf.ecV;                                                  // Bitwig's single-line text field (its own value)
import bitwig.obf.ecg;                                                  // a text model of its own
import bitwig.obf.ecz;                                                  // Bitwig's search field (the Dashboard's own)
import bitwig.obf.edw;                                                  // the field's commit (Enter), with its text
import bitwig.obf.eeY;                                                  // a theme colour
import bitwig.obf.eiH;                                                  // the application's theme
import bitwig.obf.ejt;                                                  // something that gives a text its colour
import bitwig.obf.eoJ;                                                  // how a double-click came
import bitwig.obf.eoV;                                                  // a mouse event
import bitwig.obf.foz;                                                  // an event listener
import bitwig.obf.iok;                                                  // a colour
import bitwig.obf.kn;                                                   // a size policy: as wide as the room
import bitwig.obf.w3;                                                   // Bitwig's size policies (the search field's height)
import com.bitwig.base.geom.BZG;                                        // a place: x, y (whole numbers)
import com.bitwig.base.geom.IBe;                                        // a box's direction
import com.bitwig.base.geom.tfK;                                        // a size: width, height
import com.bitwig.flt.app.CHR;                                          // the application
import com.bitwig.graphics.SYo;                                         // Bitwig's drawing surface
import com.bitwig.graphics.xWe;                                         // its rounded-rectangle helper
import com.bitwig.windowing_system.RKg;                                 // what a file dialog may choose: folders only, ...
import com.bitwig.windowing_system.WzZ;                                 // Bitwig's native file dialog

import java.io.File;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The browser's page, in the Dashboard's switcher beside Bitwig's list and Quick Start:
 *
 *   on the left: Show (the filters, with how many projects each lets through) and Sort by
 *   beside them: Bitwig's own search field (the list follows the typing), then the projects (folders of
 *     versions): each with its artwork, its best stars, its date for the sort; a project folds out to its
 *     versions; double-click opens; right-click: Open, Show in Finder, its artwork for every version
 *   beside "Show" in the left column (dev.28): an info icon; clicked, how many there are and when they were
 *   scanned, and Rescan project folders (under the list: an empty strip, so it ends where the filters do)
 *
 * The keyboard (dev.3), once a row has been clicked (the page takes the keyboard): up and down move along the
 * list, right folds a project out (into its versions), left goes back up to the project and folds it, Enter
 * opens. Bitwig's own keys, as in its lists: the page says it is a list going down (duf.FzB), so Bitwig sends
 * up and down as "Select previous/next item", right and left as "Expand/Collapse Item", Enter as
 * "open_in_editor"; the page answers them (keys()). Up and down also work while typing in the search field.
 *
 * Clicking a row shows its version under the list (Bitwig's info area and Project Preview, through
 * Bridge.select); whenever the list changes (a filter, a sort, a search), its top version is shown. Bitwig
 * calls everything here on its UI thread; the library is read and the folders scanned on the mod's scanner
 * thread, the artwork read on its artwork thread, the results handed back with ProjectBrowser.ui.
 *
 * The list is made in parts (dev.3): the first FIRST_ROWS projects at once, the rest MORE_ROWS at a time,
 * each part after Bitwig has drawn the last (a whole list of 1408 projects took a quarter of a second, and
 * clicks waited for it). Choosing a row only repaints; folding adds or removes that project's versions.
 */
final class BrowserPage extends dWb {
   private static final long PROJECT_ROW = 36;           // dev.22: as a row of Bitwig's own lists (its "Dashboard
                                                         // User" list style, eiC: 36; 34 up to dev.21)
   private static final long VERSION_ROW = 24;
   private static final long SIDE_ROW = 22;              // (24 up to dev.19: 20 rows and two gaps fit the left column)
   private static final long THUMB = 23;                 // a project's artwork, a side: the box of the file icon in
                                                         // Bitwig's own rows (browser/document.svg, 23 px; ours
                                                         // was 28 up to dev.20, 24 in dev.21)
   // dev.34 ("a few pixels padding here, taken from the other side facing the arrow, so that doesn't move";
   // his example: Bitwig's file icon, with air before the name): the artwork fills its 23 px where Bitwig's
   // icon doesn't, so it touched the name. 4 px moved from before it to after it: 3 + 23 + 7, the name where it was.
   private static final long ICON_IN = 3;                // dev.22: a row of Bitwig's lists (aBg.cfM(yC)) is 7 px,
   private static final long ICON_GAP = 7;               // its icon, 3 px, its name: ours the same sum, the artwork in
                                                         // the icon's place ("replace the old file icon with the
                                                         // artwork ... text position should match exactly")
   private static final long GUTTER = 22;                // dev.21: the fold arrows' room, left of the search box's
                                                         // edge (2 + the arrow's 16 + 4); the page starts this far
                                                         // left of Bitwig's own lists while it shows (gutter())
   // dev.35 ("i think we should indent the folder contents to show the difference"): 14 px further in
   // than the project's own name.
   private static final long VERSION_STEP = 14;
   private static final long VERSION_INDENT = GUTTER + ICON_IN + THUMB + ICON_GAP + VERSION_STEP;   // the versions' names under
                                                                                     // the project's
   private static final long CHECK_ROW = 34;             // dev.27: the tick box's row, its name on two lines
   private static final long SIDE_WIDTH = 150;           // the filters' and sorts' column: as wide as Bitwig's
                                                         // buttons in the Dashboard's left column (132 up to dev.19)
   private static final long FRAME = 2;                  // dev.30: the outline around the filters, sorts and folders,
                                                         // and the lines between the three (Bitwig's inspector: 2 px)
   private static final long FRAME_PAD = 3;              // the outline, or a line, to the rows beside it
   private static final long FRAME_ROUND = 4;            // the outline's corners
   private static final String FRAME_EDGE = "Grey 4";    // the outline and the lines: two steps up from the page
   private static final String FRAME_FILL = "Grey 2";    // inside it: the Dashboard's own grey
   private static final long SECTION_GAP = 8;            // over "Sort by" and "Folders" (12 up to dev.19)
   private static final long SIDE_GAP = 22;              // between that column and the list (35 up to dev.12, as Bitwig
                                                         // leaves left of the column; 13 given to the right margin)
   private static final long RIGHT_MARGIN = 20;          // right of the list's scroll bar strip: with the strip's 12 the
                                                         // rows end 32 px from the Dashboard's edge, as its entries on
                                                         // the left start 32 px from the other ("match padding")
   private static final long DATE_BOX = 110;             // a row's colour mark and date (118 up to dev.12)
   private static final String RESCAN = "Rescan project folders";   // dev.27: in the right-click menus
   private static final long INFO = 13;                  // dev.28: the info icon beside "Show"
   private static final long HEAD_IN = 4;                // dev.32: a heading's fold arrow starts this far in (its
                                                         // chevron then stands where the rows' words start, 10)
   private static final long HEAD_GAP = 1;               // ... the arrow's box to the heading's words
   private static final long INFO_GAP = 6;               // "Show" to the icon, the icon to "Scanning…"
   private static final int BOTTOM_GAP = 8;              // dev.31: under the filters and under the list, in place of
                                                         // 40 px: what Bitwig keeps free under its left column
                                                         // (dnF.cfM(col, 0, 32, 0, 40)), and a strip as tall under
                                                         // the list since dev.23 so the two ended level ("a hidden border here that cuts off text
                                                         // unnecessarily when app is resized"): both end 8 px over
                                                         // the page's end, the filters by the left box's bottom
                                                         // padding (gutter()), the list by the strip under it
   private static final long FIELD_HEIGHT = 29;          // the search field (w3.ucQ, as the Dashboard's)
   private static final int FIELD_GAP = 4;               // under it, before the list (as Bitwig's own page: dWb.MRY(4, ...))
   private static final long STAR = 11;                  // each star's box (browser/favorite_mini.svg is 9 px)
   private static final long ARROW = 16;                 // the fold arrow's box (the icons are 15 px)
   // The fold arrow: Bitwig's chevron (its browser tree's), a 4 x 7 line in a 15 px box. Up to dev.18 the filled
   // triangle list_expand_closed.svg / list_expand_open.svg: "the same as the play icon.. lets change it"; of
   // the mockup's choices (the chevron, the big chevron fold_arrow_*_big.svg) the chevron was taken ("b").
   private static final String ARROW_CLOSED = "fold_arrow_right.svg";
   private static final String ARROW_OPEN = "fold_arrow_down.svg";
   private static final long VERS_WIDTH = 50;            // a project's "12 vers", at the right of its own column
   private static final long BUTTON_WIDTH = 64;
   private static final int BAR_ROOM = 12;               // right of the rows, always: Bitwig's scroll bar is drawn there
   private static final long LIST_HEIGHT = 20_000;       // what the list asks for, whatever it holds (see Scrolling)
   private static final int FIRST_ROWS = 40;             // projects made at once (a screen and more)
   private static final int MORE_ROWS = 150;             // ... then this many at a time
   private static final long RESCAN_AFTER_MS = 10_000;   // shown again later than this: scanned again
   private static final long RESCAN_EVERY_MS = 30_000;   // while the page shows: scanned again this often (no rescan needed)
   private static final long WATCH_EVERY_MS = 400;       // the chosen version's rating file looked at this often
   // dev.36: with the page showing but not used (Bitwig left open, or behind another program) it looked at the
   // rating file 2.5 times a second and walked every folder each half minute, for as long as it showed. After
   // IDLE_AFTER_MS without a press, a key or typing on the page: every 5 minutes and every 2 seconds; the
   // next one brings the usual pace back, and a look at once.
   private static final long IDLE_AFTER_MS = 120_000;
   private static final long RESCAN_IDLE_MS = 300_000;
   private static final long WATCH_IDLE_MS = 2000;
   private static final long DOT = 9;                    // a colour's circle
   private static final long DOT_BOX = 11;               // ... its box (the colour filter's side by side)
   private static final long PICKER_PAD = 6;             // a menu's edge to the picker's first colour (measured
                                                         // in a screenshot of dev.15: the menu at 72, the colours at 78)
   private static final long PICKER_GAP = 2;             // under the circles' row, before the picker's menu
   private static final long MARK_GAP = 5;               // left of a row's colour circle, in its date box
   private static final long DATE_ONLY = DATE_BOX - MARK_GAP - DOT_BOX;   // the date's box with the colours hidden
   private static final long TICK_BOX = 23;              // a tick box: Bitwig's own box (17 px) and its gap to a label (6 px), as in
                                                         // Bitwig's Settings; the words go straight after (0.3.0-dev.3; dev.2: 18 and 6 more)
   private static final long GRID_HEIGHT = 18;           // the seven colours side by side in a project's menu
   /**
    * The seven colours' circles, as 0xAARRGGBB: as Finder's tag colours until one is given another (dev.10: a
    * right-click on a circle of the filter opens Bitwig's colour picker; every project with that colour changes
    * with it). Never changed in place: a new array each time, read by the circles as they are drawn.
    */
   private static volatile int[] markArgb = defaultMarks();
   /** The palette the picker opens on: the one last chosen in it (Bitwig keeps its own in each project). */
   private static volatile String palette = Library.DEFAULT_PALETTE;
   private static volatile boolean hideStars;            // dev.15: the list without its stars / its colour marks
   private static volatile boolean hideArtwork;          // dev.21: ... without its artwork ("Hide artwork")
   private static volatile boolean hideColours;          // (a row's menu: "Hide stars", "Hide colours"; marks.tsv)
   private static volatile boolean hideDate;             // dev.29: ... without its dates ("Hide date")
   private static volatile boolean hideCount;            // dev.33: ... without its "12 vers" column ("another right
                                                         // click menu to hide version count column")
   private static volatile boolean foldShow;             // dev.32: the filters / the sorts / the folders folded up
   private static volatile boolean foldSort;             // under their headings ("icon and ability to fold these
   private static volatile boolean foldFolders;          // down"; marks.tsv, as the hidden ones)
   private static volatile boolean daysAgo;              // ... or "12 days ago" in their place

   private static int[] defaultMarks() {
      int[] out = new int[Library.COLOURS.length];
      for (int i = 0; i < out.length; i++) {
         out[i] = Library.defaultColour(i + 1);
      }
      return out;
   }
   private static final long PASTE_AFTER_MS = 400;       // a paste changes the files this long after its click
   private static final long SEARCH_AFTER_MS = 150;      // the list follows the typing this long after a key
   private static final long POLL_EVERY_MS = 250;        // the plain field (if Bitwig's search field can't be made)
   private static final long PROGRESS_EVERY_NS = 150_000_000L;   // the scan's count in the footer, at most this often
   private static final String LIT = "Grey 4";           // the chosen row: one step up from the page
   private static final String ACCENT = "Accent (default)";   // Bitwig's orange
   private static final String ICON_HOVER = "Hover Icon button (brighter)";
   private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH);
   private static final DateTimeFormatter THIS_YEAR = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.ENGLISH);
   private static final DateTimeFormatter OTHER_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
   private static final String OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
   private static final String SHOW_IN_FOLDER = OS.contains("mac") ? "Show in Finder"
         : OS.contains("win") ? "Show in Explorer" : "Show in folder";

   private final aBg page;
   private final dnI list = dnI.meo();
   private final dnI side = dnI.meo();
   private final dnI footer = dnI.meo();
   private final dve scroll;
   private ecV field;                                    // the search field (Bitwig's, or the plain one)
   private ecL text;                                     // its text, told of each change (null: the plain field, read)
   private List<Library.Project> projects = List.of();
   private final Set<File> unfolded = new HashSet<>();
   private File selected;
   private String selectedName;
   private Library.Version chosen;                       // the version shown under the list
   private boolean onProject;                            // the keyboard's place: the project's row (else the version's)
   private boolean loaded;
   private boolean stale;                                // the rows to make again when next shown
   private boolean polling;                              // the plain field being read
   private boolean searchPending;                        // a key typed: the list follows shortly
   private volatile boolean scanning;
   private boolean quiet;                                // the scan running is the half-minute one: the footer stays
   private volatile int found;
   private long scannedAt;
   private View.Filter filter = View.Filter.ALL;
   private int colourFilter;                             // only the projects of this colour; 0 any
   private File within;                                  // only the projects in this folder; null any
   private boolean startHere;                            // 0.3.0-dev.1: Bitwig starts with this view (kept: Library)
   private boolean newestOnly;                           // one row a project, its older versions not shown (no folding)
   private List<Library.Folder> folderList = List.of();  // the Folders section, as folders.txt has them
   private boolean scanAgain;                            // a scan asked for while one ran: once more after it
   private boolean watching;                             // the chosen version's stars being watched
   private File watchedFile;                             // ... which version's
   private long watchedStamp;                            // ... its rating file's date and size as last read
   private File artFile;                                 // dev.16: the chosen version whose artwork files were
   private long artLook;                                 // looked at, and what was seen (Library.artworkLook)
   private boolean choosingFolder;                       // the folder dialog is open
   private boolean onScreen;                             // Bitwig has the page on the screen (iA_ to iB_)
   private int screenLogged;                             // ... coming and going logged so far (the first few)
   private boolean looking;                              // the rating file being looked at (off the UI thread)
   private long scanTook;                                // how long the last scan took (ms)
   private int scansBegun;                               // dev.26: scans handed to the scanner thread so far
   private final Map<File, int[]> coloursSet = new HashMap<>();   // a project's folder -> the colour set by hand, and
                                                         // scansBegun then (see keepColours)
   private boolean libraryRead;                          // the library's files are read: cameBack() may scan
   private int quietLogged;                              // half-minute scans logged so far (the scanner thread's)
   private File announced;                               // dev.36: the version last shown under the list by the
                                                         // browser while its page showed (choose() doesn't show the
                                                         // same one twice); null: not known, the next is shown
   private boolean mineShown;                            // ... Bitwig's info area holds a project of the browser's,
                                                         // not its own list's selected one (see leaving())
   private int leavingsLogged;                           // ... the list's own shown again, logged (the first few)
   private boolean unbuilt;                              // dev.36: a library came while the page didn't show: its
                                                         // rows are made when it shows (stale), its top chosen then
   private long lastInput;                               // dev.36: when the page was last used (ms); see input()
   private int watchRun;                                 // ... the round of looks running (a newer one ends the older)
   private boolean slowPace;                             // ... the looks are at the slow pace
   private int pacesLogged;                              // ... changes of pace logged so far (the first few)
   private final Map<File, int[]> turns = new HashMap<>();   // dev.36: a folder ticked or unticked by hand -> what it
                                                         // was set to (1 on), and scansBegun once folders.txt was
                                                         // written (-1 before): shown so until a scan has read it
   private Map<File, File> realRoots = Map.of();         // dev.36: each listed folder's real name (links followed),
                                                         // from the scanner thread with each scan's result
   private View.Sort sort = View.Sort.OPENED;
   private String query = "";

   // the list as made: what it shows, its column, its rows by folder and by file, its colours
   private List<View.Shown> shown = List.of();
   private dWb column;
   private int making;                                   // the list being made (each new one: one more)
   private final Map<File, ProjectRow> projectRows = new HashMap<>();
   private final Map<File, VersionRow> versionRows = new HashMap<>();
   private eeY starOn;                                   // a lit star: Bitwig's orange
   private eeY starOff;                                  // an unlit one: Medium Light Text
   private eeY arrowColour;                              // the fold arrows: Medium Light Text, as the names
   private int themeSeen;                                // the theme's colours the rows were made in (themeNow())
   private int timed;                                    // lists made and logged so far (the first few)
   private int topsLogged;                               // tops chosen and logged so far (the first few)
   private int pressesLogged;                            // presses on project rows logged so far (the first few)
   private ColourRow colourRow;                          // the colour filter's row in the left column, as last made
   private ShowRow showRow;                              // the "Show" heading with its info icon, as last made
   private List<String> infoLines = List.of();           // what the info icon's menu says (made in foot())
   private int colourMenus;                              // colour menus made and logged so far (the first few)
   private boolean measured;                             // a row's parts measured and logged (once a run)
   private dve sidePanel;                                // dev.20: the filters' scroll view, in the Dashboard's left column
   private dve leftButtons;                              // ... and the box of Bitwig's buttons there, hidden while it shows
   private dnF leftBox;                                  // dev.21: Bitwig's box around the left column (gutter())
   private int leftPad;                                  // ... its own right padding (32)
   private int leftUnder = -1;                           // ... its own bottom padding (40); -1 not read yet
   private boolean inPage;                               // the filters are in the page after all (the column didn't take them)
   private int columnLogged;                             // the filters' room measured and logged so far (the first few)

   /** The list Bitwig's page showed last (Recent, My Projects or My Templates); null: Recent. */
   volatile bitwig.obf.pPb lastList;

   BrowserPage(aBg page) {
      super();
      FzB(IBe.cfM);                                                    // a row: the filters and sorts, then the rest
      H_();
      this.page = page;
      // dev.10: the rows keep one width. The bar sat beside them and took 12 px only while it showed, so a short
      // list (a filter letting few projects through) was 12 px wider and everything at the right jumped ("its
      // the scrollbar hiding and shift.. lock to the open width"): now the bar is over a strip kept empty.
      scroll = Scrolling.of(dnF.cfM(list, 0, BAR_ROOM, 0, 0), true);
      if (scroll instanceof Scrolling.View view) {
         view.tall(LIST_HEIGHT);                                       // the page keeps its height, short list or long
      }
      // dev.20: the filters and sorts aren't in the page any more. They go into the Dashboard's left column,
      // under the entries (sidePanel(), asked for by the left column's hook), so the search field and the list
      // start where Bitwig's own do on Recent Projects ("align to match the recent project page", "this line").
      dWb main = dWb.UNj(0);                                           // a column: the search field, the list, the footer
      main.HL(searchBar());
      main.cfM(scroll, 1.0f);
      main.HL(footer);
      try {                                                            // dev.28: the line under the list is the info
         footer.cfM(new Fixed(dWb.IwV(0), 1, BOTTOM_GAP, CENTRE));     // icon's now; dev.31: 8 px of its room stay
      } catch (Throwable t) {                                          // (40 to dev.30; the filters end there too)
         ProjectBrowser.once("the strip under the list", t);
      }
      cfM(main, 1.0f);
      Hnt(RIGHT_MARGIN);                                               // dev.13: the right margin as wide as the left
      side();
      rows(false);
      foot();
      keys();
      try {
         if (field != null) {                                          // Tab between the field and the list, as
            field.dEI(this);                                           // the Dashboard links its own
            dEI(field);
         }
      } catch (Throwable t) {
         ProjectBrowser.once("linking the search field and the list for Tab", t);
      }
   }

   // ------------------------------------------------------------------ the keyboard

   /** Bitwig's list keys, answered by the page (they come to it while it, or the search field, has the keyboard). */
   private void keys() {
      try {
         cfM(duf.E3, (Runnable) () -> key("moving up", () -> step(-1)));          // Select previous item: up
         cfM(duf.lYc, (Runnable) () -> key("moving down", () -> step(1)));        // Select next item: down
         cfM(dug.MIO, (Runnable) () -> key("folding out", this::right));         // Expand Item: right
         cfM(dug.iCS, (Runnable) () -> key("going up", this::left));             // Collapse Item: left
         cfM(dug.Ucl, (Runnable) () -> key("opening", this::enter));             // open_in_editor: Enter
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't take the list's keys", t);
      }
   }

   private void key(String what, Runnable work) {
      try {
         input();                                                      // dev.36: the page is being used
         work.run();
      } catch (Throwable t) {
         ProjectBrowser.once("the keyboard: " + what, t);
      }
   }

   /** A list going down (as Bitwig's own lists say): Bitwig sends up and down to it as its item keys. */
   @Override
   public void d_(java.util.List contexts) {
      try {
         contexts.add(duf.FzB);                                        // in_vert_item_list
      } catch (Throwable t) {
         ProjectBrowser.once("saying the page is a list", t);
      }
      super.d_(contexts);
   }

   /** The keyboard to the page (a row was clicked), from the search field or elsewhere. */
   private void takeKeyboard() {
      try {
         dsg root = kN_();                                             // the window's root panel
         if (root != null && root.QSH() != this) {
            root.wGc(this);                                            // its keyboard focus
         }
      } catch (Throwable t) {
         ProjectBrowser.once("taking the keyboard", t);
      }
   }

   /** Whether the page itself has the keyboard (not the search field: its own arrows and Enter are its own). */
   private boolean hasKeyboard() {
      try {
         dsg root = kN_();
         return root != null && root.QSH() == this;
      } catch (Throwable t) {
         return false;
      }
   }

   /** The list's rows as they stand, top to bottom. */
   private List<Row> rowsNow() {
      List<Row> out = new ArrayList<>();
      if (column == null) {
         return out;
      }
      for (Object o : column.jm_()) {
         if (o instanceof ProjectRow || o instanceof VersionRow) {
            out.add((Row) o);
         }
      }
      return out;
   }

   /** The row lit now, or null. */
   private Row current() {
      for (Row r : rowsNow()) {
         if (r.lit()) {
            return r;
         }
      }
      return null;
   }

   /** Up (-1) or down (1) one row; the first row if none is lit. */
   private void step(int by) {
      List<Row> rows = rowsNow();
      if (rows.isEmpty()) {
         return;
      }
      int at = -1;
      for (int i = 0; i < rows.size(); i++) {
         if (rows.get(i).lit()) {
            at = i;
            break;
         }
      }
      int to = at < 0 ? 0 : Math.max(0, Math.min(rows.size() - 1, at + by));
      if (to != at) {
         go(rows.get(to));
      }
   }

   /** The keyboard's place moved to this row: lit, its version shown under the list, scrolled into view. */
   private void go(Row row) {
      if (row instanceof ProjectRow p) {
         onProject = true;
         choose(p.project.newest());
      } else if (row instanceof VersionRow v) {
         onProject = false;
         choose(v.version);
      }
      inView(row);
   }

   /** Right: a project folds out, and the keyboard goes to its newest version. */
   private void right() {
      if (!hasKeyboard() || column == null || newestOnly) {            // newest only: nothing folds out
         return;
      }
      if (current() instanceof ProjectRow p) {
         if (p.versions == null) {
            int at = column.jm_().indexOf(p);
            if (at < 0) {
               return;
            }
            p.unfold(column, p.project.versions, at + 1);
            unfolded.add(p.project.folder);
         }
         if (p.versions != null && !p.versions.isEmpty()) {
            go(p.versions.get(0));
         }
      }
   }

   /** Left: from a version, back up to its project, folded; on a project, it folds. */
   private void left() {
      if (!hasKeyboard() || column == null) {
         return;
      }
      Row now = current();
      ProjectRow p = now instanceof VersionRow v ? projectRows.get(v.version.file.getParentFile())
            : now instanceof ProjectRow pr ? pr : null;
      if (p == null) {
         return;
      }
      if (p.versions != null) {
         p.fold(column);
         unfolded.remove(p.project.folder);
      }
      go(p);
   }

   /** Enter: the version shown under the list opened (the page's own Enter; the search field's searches). */
   private void enter() {
      if (hasKeyboard() && chosen != null) {
         open(chosen);
      }
   }

   /** The row scrolled into view (the least scrolling). */
   private void inView(Row row) {
      inView(row, 0);
   }

   /**
    * A row just put into the list (a version folded out with the Right arrow) has no place yet: its top and
    * its height are 0 until Bitwig lays the list out, and up to dev.25 the list then scrolled to its very top.
    * Looked at again shortly, a few times, while it is still the lit row.
    */
   private void inView(Row row, int tries) {
      try {
         if (!(scroll instanceof Scrolling.View view) || column == null) {
            return;
         }
         if (row.yiX() > 0) {
            view.show(column.qTC() + row.qTC(), row.yiX());
         } else if (tries < 8) {
            ProjectBrowser.later(tries == 0 ? 1 : 40, () -> {
               if (column != null && row.lit() && column.jm_().contains(row)) {
                  inView(row, tries + 1);
               }
            });
         }
      } catch (Throwable t) {
         ProjectBrowser.once("scrolling a row into view", t);
      }
   }

   // ------------------------------------------------------------------ showing

   /** The page has just been put on the screen (its entry chosen). */
   void shown() {
      if (!loaded) {
         loaded = true;
         ProjectBrowser.background(() -> {
            List<Library.Folder> folders = Library.folderList();
            List<Library.Project> last = Library.load();
            int[] marks = Library.markColours();
            String chosenPalette = Library.palette();
            boolean noStars = Library.hidden(Library.STARS_LINE);
            boolean noColours = Library.hidden(Library.COLOURS_LINE);
            boolean noArtwork = Library.hidden(Library.ARTWORK_LINE);
            boolean noDate = Library.hidden(Library.DATE_LINE);
            boolean noCount = Library.hidden(Library.COUNT_LINE);
            boolean noFilters = Library.hidden(Library.FILTERS_LINE);
            boolean noSorts = Library.hidden(Library.SORTS_LINE);
            boolean noFolders = Library.hidden(Library.FOLDERS_LINE);
            boolean ago = Library.daysAgo();
            boolean start = Library.startHere();
            ProjectBrowser.log("library: " + last.size() + " projects from the last scan, " + folders.size()
                  + " folder(s)", null);
            ProjectBrowser.ui(() -> {
               libraryRead = true;
               folderList = folders;
               markArgb = marks;
               palette = chosenPalette;
               hideStars = noStars;
               hideColours = noColours;
               hideArtwork = noArtwork;
               hideDate = noDate;
               hideCount = noCount;
               foldShow = noFilters;
               foldSort = noSorts;
               foldFolders = noFolders;
               daysAgo = ago;
               startHere = start;
               if (projects.isEmpty() && !last.isEmpty()) {
                  set(last, false);
               } else {
                  side();
               }
               scan();
            });
         });
      } else {
         cameBack();
      }
      input();                                                         // dev.36: its entry was clicked: in use
      poll();
      watch();
      ProjectBrowser.ui(this::reselect);                               // after Bitwig's own list has settled
   }

   /** On the screen again (the Dashboard shown with the browser chosen): scanned again, or the rows made again. */
   private void cameBack() {
      try {
         // shown() reads the library first, then scans (up to dev.25 only "loaded" was asked here: that is set
         // as the reading begins, so the first showing scanned twice).
         if (!loaded || !libraryRead) {
            return;
         }
         poll();                                                       // the watching stopped while the page was
         watch();                                                      // off the screen: on again
         if (!scanning && System.currentTimeMillis() - scannedAt > RESCAN_AFTER_MS) {
            scan();
         } else if (stale) {
            stale = false;
            side();
            rows(false);
            foot();
            settle();                                                  // dev.36: a library that came while away
         }
         if (chosen == null) {
            selectTop();                                               // a list that came while it was away
         }
      } catch (Throwable t) {
         ProjectBrowser.once("the page shown again", t);
      }
   }

   /** Bitwig put the page on the screen (also when the Dashboard comes back with the browser chosen). */
   @Override
   public void iA_() {                                                 // protected in Bitwig; public in the compile jar
      super.iA_();
      try {
         screen(true);
         ProjectBrowser.ui(this::cameBack);
      } catch (Throwable t) {
         ProjectBrowser.once("the page on the screen", t);
      }
   }

   /**
    * Bitwig took the page off the screen (the Dashboard closed, or another of its pages chosen): the watching
    * and the half-minute scans stop (up to dev.7 they went on behind an open project, as long as the browser
    * was the Dashboard's last page).
    */
   @Override
   public void iB_() {                                                 // protected in Bitwig; public in the compile jar
      try {
         screen(false);
      } catch (Throwable t) {
         ProjectBrowser.once("the page off the screen", t);
      }
      super.iB_();
   }

   private void screen(boolean on) {
      onScreen = on;
      if (on) {
         input();                                                      // dev.36: the Dashboard opened on it: in use
      } else {
         announced = null;                                             // ... what is under the list when it comes
      }                                                                // back isn't known: the next choice is shown
      if (screenLogged < 6) {
         screenLogged++;
         ProjectBrowser.log(on ? "on the screen" : "off the screen", null);
      }
   }

   /** Whether the page is the one showing: on the screen, its entry the chosen one. */
   private boolean showing() {
      try {
         return onScreen && Integer.valueOf(Bridge.ENTRY).equals(page.fJR.getValue());   // the chosen entry's number
      } catch (Throwable t) {
         return false;
      }
   }

   /** The version chosen before, shown under the list again; or the list's top one, if that's not in the list. */
   private void reselect() {
      if (!showing()) {
         return;
      }
      if (selected == null || !listed(selected)) {
         announced = null;                                             // dev.36: the page was entered: shown again
         selectTop();                                                  // even if it is the one shown before
      } else {
         announce(selected, selectedName);
      }
   }

   /**
    * dev.36: a version shown under the list (Bitwig's info area, and Project Preview), as if clicked in
    * Bitwig's own list: every such showing of the browser's goes through here, so the page knows what it
    * showed last (announced) and that the info area holds a project of its own (mineShown).
    */
   private void announce(File file, String name) {
      announced = file;
      mineShown = true;
      Bridge.select(page, file, name);
   }

   /**
    * dev.36: Bitwig's page opens one of its own lists (the hook on aBg.cfM(pPb, int), at its entry, for any
    * entry but the browser's). If the info area holds a project of the browser's, the list's own selected
    * row is shown again once Bitwig is done: Bitwig says nothing when the list's selection didn't change
    * (the list that was open under the browser), so the info area and Project Preview kept the browser's
    * project while the list lit another, and stars or notes then went to the wrong project. Only when the
    * list's current row is the same after Bitwig's own work as before it: a new one was shown by Bitwig
    * itself (or by Project Preview's "select the first row").
    */
   void leaving() {
      try {
         announced = null;
         if (!mineShown) {
            return;
         }
         Object before = Bridge.current(page);
         ProjectBrowser.ui(() -> {
            if (!mineShown || Integer.valueOf(Bridge.ENTRY).equals(page.fJR.getValue())) {
               return;                                                 // back on the browser meanwhile
            }
            mineShown = false;
            Object now = Bridge.current(page);
            boolean again = now != null && now == before && Bridge.reselect(page);
            if (leavingsLogged < 6) {
               leavingsLogged++;
               ProjectBrowser.log("left for one of Bitwig's lists: " + (again ? "its own selected project shown again"
                     : now == null ? "it has no selected project" : now != before ? "it showed its own already"
                           : "its selected row is no project"), null);
            }
         });
      } catch (Throwable t) {
         ProjectBrowser.once("leaving the browser for a list", t);
      }
   }

   /** dev.36: after rows made for a library that came while the page didn't show: its top chosen, as set() does. */
   private void settle() {
      if (unbuilt) {
         unbuilt = false;
         if (chosen == null || !listed(selected)) {
            selectTop();
         }
      }
   }

   /** Whether this version's project is in the list as it stands. */
   private boolean listed(File version) {
      File folder = version.getParentFile();
      for (View.Shown s : shown) {
         if (s.project.folder.equals(folder)) {
            return true;
         }
      }
      return false;
   }

   /** The list's top version shown under the list (Project Preview shows its artwork): after each change. */
   private void selectTop() {
      try {
         if (shown.isEmpty() || !showing()) {
            return;
         }
         View.Shown s = shown.get(0);
         boolean version = s.versions != null && !s.versions.isEmpty()    // found by a version's name: that one
               && !unfolded.contains(s.project.folder);                   // (not one folded out by hand)
         onProject = !version;
         Library.Version top = version ? s.versions.get(0) : s.project.newest();
         choose(top);
         if (topsLogged < 8) {
            topsLogged++;
            ProjectBrowser.log("the list's top chosen: " + s.project.name + (version ? " / " + top.name() : "")
                  + " (" + filter.label + ", " + shown.size() + " shown)", null);
         }
      } catch (Throwable t) {
         ProjectBrowser.once("showing the list's top version", t);
      }
   }

   /** Bitwig opened a project: its time noted, for the sort and the filters. */
   void opened(String path, long when) {
      try {
         for (Library.Project p : projects) {
            for (Library.Version v : p.versions) {
               if (v.file.getPath().equals(path)) {
                  v.opened = Math.max(v.opened, when);
                  stale = true;
               }
            }
         }
      } catch (Throwable t) {
         ProjectBrowser.once("noting an opening in the list", t);
      }
   }

   /** Scans the folders on the scanner thread; the list and the footer follow if anything changed. */
   void scan() {
      scan(false);
   }

   /** A quiet scan (the half-minute one) leaves the footer as it is; the list changes only if something did. */
   private void scan(boolean silent) {
      if (scanning) {
         if (!silent) {
            scanAgain = true;                                          // a folder changed meanwhile: once more after
            quiet = false;
            foot();
         }
         return;
      }
      scanning = true;
      quiet = silent;
      found = 0;
      if (!silent) {
         foot();
      }
      long started = System.nanoTime();
      long[] told = {0};
      int mine = ++scansBegun;
      ProjectBrowser.background(() -> {
         List<Library.Project> got = null;
         List<Library.Folder> folders = null;
         Map<File, File> reals = null;
         try {
            folders = Library.folderList();
            if (Library.foldersUnknown()) {
               // dev.36: folders.txt can't be read and no folders are known from before: that is not "no
               // folders". Nothing is scanned and the list stays as it is (a scan of no folders emptied it).
               folders = null;
               throw new java.io.IOException("the folders to scan can't be read now: not scanned, the list stays as it is");
            }
            List<File> on = new ArrayList<>();
            List<File> off = new ArrayList<>();
            Map<File, File> real = new HashMap<>();                    // dev.36: asked of the disk here, off the
            for (Library.Folder f : folders) {                         // UI thread
               (f.on() ? on : off).add(f.path());
               real.put(f.path(), Library.real(f.path()));
            }
            reals = real;
            got = Library.scan(on, off, n -> {
               found = n;
               long now = System.nanoTime();
               if (now - told[0] > PROGRESS_EVERY_NS && !silent) {     // not at every 25 versions: the footer is
                  told[0] = now;                                       // made again each time
                  ProjectBrowser.ui(this::foot);
               }
            });
            int versions = 0;
            for (Library.Project p : got) {
               versions += p.versions.size();
            }
            long ms = (System.nanoTime() - started) / 1_000_000;
            if (!silent || ms > 1000 || quietLogged++ < 3) {            // not a line every half minute
               ProjectBrowser.log("scanned: " + got.size() + " projects, " + versions + " versions in " + ms + " ms"
                     + (silent ? " (the half-minute scan; the next ones aren't logged)" : ""), null);
            }
         } catch (java.io.IOException unknown) {
            ProjectBrowser.once(unknown.getMessage(), null);
         } catch (Throwable t) {
            ProjectBrowser.log("the scan failed", t);
         } finally {
            List<Library.Project> result = got;
            List<Library.Folder> read = folders;
            Map<File, File> roots = reals;
            long took = (System.nanoTime() - started) / 1_000_000;
            ProjectBrowser.ui(() -> {
               scanning = false;
               scannedAt = System.currentTimeMillis();
               scanTook = took;
               if (roots != null) {
                  realRoots = roots;
               }
               List<Library.Folder> listed = read == null ? null : keepTurns(read, mine);
               boolean foldersChanged = listed != null && !listed.equals(folderList);
               if (listed != null) {
                  folderList = listed;
                  if (within != null && listed.stream().noneMatch(f -> f.on() && View.under(within, f.path()))) {
                     within = null;                                    // its folder was turned off or removed
                     stale = true;
                  }
               }
               if (result != null) {
                  keepColours(result, mine);
                  boolean seen = showing();
                  if (Library.fingerprint(result) != Library.fingerprint(projects)) {
                     if (seen) {
                        set(result, !projects.isEmpty());              // changed: made again, the place kept
                     } else {
                        // dev.36: not on the screen (the Dashboard closed, or another of its entries
                        // chosen): the new library is kept and its rows are made when the page shows
                        // (cameBack, or the scan it starts), not hundreds of rows nobody sees now.
                        projects = result;
                        chosen = find(selected);
                        stale = true;
                        unbuilt = true;
                     }
                  } else if (stale && seen) {
                     stale = false;
                     side();
                     rows(true);
                     settle();
                  } else if (foldersChanged && !stale) {
                     side();
                  }
               }
               foot();
               if (scanAgain) {
                  scanAgain = false;
                  scan();
               }
            });
         }
      });
   }

   /** A new library: the filters' counts, the list and the footer made again. */
   private void set(List<Library.Project> now, boolean keepPlace) {
      projects = now;
      stale = false;
      unbuilt = false;
      chosen = find(selected);                                         // the new list's own (its stars are watched
      side();                                                          // there: dev.7 kept the old list's, so
      rows(keepPlace);                                                 // stars stopped following after a scan)
      foot();
      if (chosen == null || !listed(selected)) {
         selectTop();
      }
   }

   /** This file's version in the library as it stands, or null. */
   private Library.Version find(File file) {
      if (file == null) {
         return null;
      }
      File folder = file.getParentFile();
      for (Library.Project p : projects) {
         if (p.folder.equals(folder)) {
            for (Library.Version v : p.versions) {
               if (v.file.equals(file)) {
                  return v;
               }
            }
         }
      }
      return null;
   }

   /** A row chosen: it and the one before repainted (nothing made again), and its version shown under the list. */
   private void choose(Library.Version v) {
      choose(v, false);
   }

   /**
    * dev.36: the version is shown under the list only if it isn't the one shown there already (the list's top
    * after each key of a search, each filter or sort: Project Preview read the same project again every time),
    * unless forced: a click on a row, a paste, the page entered.
    */
   private void choose(Library.Version v, boolean force) {
      File before = selected;
      selected = v.file;
      selectedName = v.name();
      chosen = v;
      repaint(before);
      repaint(selected);
      if (force || !v.file.equals(announced) || !showing()) {
         announce(v.file, v.name());
      }
   }

   private void repaint(File version) {
      try {
         if (version == null) {
            return;
         }
         VersionRow vr = versionRows.get(version);
         if (vr != null) {
            vr.jbi();
         }
         ProjectRow pr = projectRows.get(version.getParentFile());
         if (pr != null) {
            pr.markArrow();                                            // dev.21: orange for the selected project
            pr.jbi();
         }
      } catch (Throwable t) {
         ProjectBrowser.once("repainting a row", t);
      }
   }

   /** Opened, as Bitwig's own Open does (the Dashboard closes): after the click or menu that asked. */
   private void open(Library.Version v) {
      ProjectBrowser.ui(() -> Bridge.open(page, v.file, v.name()));
   }

   /** The version's file shown in Finder (Explorer), as Project Preview's magnifier does: off the UI thread. */
   private static void reveal(File file) {
      ProjectBrowser.small(() -> {                                     // dev.36: not behind a scan
         try {
            List<String> command;
            if (OS.contains("mac")) {
               command = List.of("open", "-R", file.getAbsolutePath());
            } else if (OS.contains("win")) {
               command = List.of("explorer.exe", "/select,", file.getAbsolutePath());
            } else {
               command = List.of("xdg-open", file.getAbsoluteFile().getParent());
            }
            Process shownThere = new ProcessBuilder(command).redirectErrorStream(true)
                  .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            shownThere.getOutputStream().close();                      // no input (its pipe freed now, not at GC)
         } catch (Throwable t) {
            ProjectBrowser.once("showing a project in Finder", t);
         }
      });
   }

   // ------------------------------------------------------------------ search

   /**
    * Bitwig's own search field, as the Dashboard's list has it (a magnifier, "Type to search…", a cross that
    * empties it), told of each change to its text; the plain field of dev.2 (read a few times a second, with
    * Clear) if it can't be made.
    */
   private dve searchBar() {
      dWb bar = dWb.IwV(6);
      try {
         ecg own = new ecg(30);                                        // its text, as ecz.LzO() makes it
         ecz box = ecz.cfM((ecL) own);
         box.MRY(w3.ucQ);                                              // its height, as the Dashboard sets it
         box.QOl();                                                    // "Type to search…"
         box.E3(0.5f);
         box.a_(aBl.cfM(3));                                           // dev.29: as wide as the Dashboard's own (three
         enter(box);                                                   // tiles: 559 px; aBg.MRY(aBl) sets it so)
         ((ecL) own).cfM(new ecM() {                                   // each change to the text
            @Override
            public void cfM(int at, int count) {
               typed();
            }

            @Override
            public void MRY(int at, int count) {
               typed();
            }

            @Override
            public void Hnt(int at, int count) {
               typed();
            }
         });
         bar.HL(box);                                                  // (up to dev.28 all the page's width: "our
         bar.JJY();                                                    // search bar is wider than the recent projects one")
         field = box;
         text = own;
      } catch (Throwable t) {
         ProjectBrowser.log("couldn't make Bitwig's search field: the plain one instead", t);
         try {
            ecV plain = ecV.bB();
            enter(plain);
            bar.cfM(plain, 1.0f);
            field = plain;
            bar.HL(button("Clear", this::clearPlain));
         } catch (Throwable t2) {
            ProjectBrowser.log("couldn't make the search field", t2);
            bar.JJY();
         }
      }
      return dnF.cfM(bar, (int) GUTTER, BAR_ROOM, 0, FIELD_GAP);                // at the top; its right edge over the rows' 
   }

   /** Enter searches at once (the field keeps the keyboard). */
   private void enter(ecV box) {
      box.IwV((foz) event -> {
         try {
            if (event instanceof edw commit) {
               search(commit.Hnt());
            }
         } catch (Throwable t) {
            ProjectBrowser.once("searching on Enter", t);
         }
      });
      try {
         box.xlY().cfM(true);                                          // keeps the keyboard after Enter
      } catch (Throwable t) {
         ProjectBrowser.once("the search field keeping the keyboard", t);
      }
   }

   /** A key typed (or the cross clicked): the list follows a moment later, once for a burst of keys. */
   private void typed() {
      try {
         input();                                                      // dev.36: the page is being used
         if (searchPending) {
            return;
         }
         searchPending = true;
         ProjectBrowser.later(SEARCH_AFTER_MS, () -> {
            searchPending = false;
            search(text == null ? null : text.UNj());
         });
      } catch (Throwable t) {
         ProjectBrowser.once("following the typing", t);
      }
   }

   /** The plain field only: read a few times a second while the page shows. */
   private void poll() {
      if (polling || text != null || field == null) {
         return;
      }
      polling = true;
      ProjectBrowser.later(POLL_EVERY_MS, this::tick);
   }

   private void tick() {
      try {
         if (!showing() || field == null || field.L_()) {
            polling = false;                                           // again when next shown
            return;
         }
         String now = field.VpW();
         if (!Objects.equals(now == null ? "" : now, query)) {
            search(now);
         }
      } catch (Throwable t) {
         ProjectBrowser.once("reading the search field", t);
      }
      ProjectBrowser.later(POLL_EVERY_MS, this::tick);
   }

   private void search(String typed) {
      String q = typed == null ? "" : typed;
      if (q.equals(query)) {
         return;
      }
      boolean sameWords = java.util.Arrays.equals(View.words(q), View.words(query));
      query = q;
      if (sameWords) {
         return;                                                       // dev.36: only spaces differ (a space typed
      }                                                                // after a word): the same list, not made again
      rows(false);
      foot();
      toTop();
      selectTop();
   }

   /** The plain field's Clear: its value set to its text, then to nothing (Enter doesn't set the value). */
   private void clearPlain() {
      try {
         if (field != null && !field.L_()) {
            String now = field.VpW();
            if (now != null && !now.isEmpty()) {
               field.E3(now);
               field.E3("");
            }
         }
      } catch (Throwable t) {
         ProjectBrowser.once("emptying the search field", t);
      }
      search("");
   }

   /** The list at its top: now, and again once the new rows are laid out (Bitwig keeps the old place otherwise). */
   private void toTop() {
      try {
         if (scroll instanceof Scrolling.View view) {
            view.toStart();
            ProjectBrowser.ui(view::toStart);
            ProjectBrowser.later(80, view::toStart);
         }
      } catch (Throwable t) {
         ProjectBrowser.once("scrolling to the top", t);
      }
   }

   // ------------------------------------------------------------------ filters and sorts

   /**
    * The filters and sorts for the Dashboard's left column (dev.20), in a scroll view: they take the room the
    * column has under its entries and scroll if that is too short (more folders, a small window).
    */
   dve sidePanel() {
      if (sidePanel == null) {
         Fixed box = new Fixed(side, SIDE_WIDTH, -1, FILL);
         box.E3(0.0f);                                                 // at the top
         sidePanel = Scrolling.of(box, true);
      }
      return sidePanel;
   }

   /** In the left column: the filters' panel and the box holding Bitwig's buttons there. Hidden to start with. */
   void inLeftColumn(dve buttons) {
      leftButtons = buttons;
      leftColumn(false);
   }

   /**
    * The left column as the chosen entry wants it: the browser's own shows the filters and hides Bitwig's
    * three buttons (New Project, Open File, Manage Licenses: there isn't the room for both); any other entry
    * the other way round. dvW.t_(boolean) is Bitwig's own "shown or hidden" (aBg hides its info area with it).
    */
   void leftColumn(boolean mine) {
      try {
         if (sidePanel == null || leftButtons == null || inPage) {
            return;
         }
         if (sidePanel.uev() != mine) {
            sidePanel.t_(mine);
         }
         if (leftButtons.uev() == mine) {
            leftButtons.t_(!mine);
         }
         gutter(mine);
         if (mine && columnLogged < 3) {
            columnLogged++;
            ProjectBrowser.ui(() -> {
               try {
                  ProjectBrowser.log("filters in the left column: " + sidePanel.yiX() + " px of room, "
                        + side.yiX() + " px tall, " + sidePanel.Sxo() + " wide", null);
               } catch (Throwable t) {
                  ProjectBrowser.once("measuring the filters", t);
               }
            });
         }
      } catch (Throwable t) {
         ProjectBrowser.once("showing the filters in the left column", t);
      }
   }

   /**
    * dev.21: the page starts GUTTER px further left while it shows, so its fold arrows hang in the gap beside
    * the filters and its search box and artwork stay on the line of Bitwig's own lists. The gap is the right
    * padding (32 px) of the box Bitwig puts around the left column (aBg.MRY(aBl): dnF.cfM(column, 0, 32, 0,
    * 40), sized aBl.dEI(), 185 px): that padding and that width are GUTTER less while the browser's entry is
    * chosen, and Bitwig's own again for any other entry. dnG.ERO(int) (the right padding; ESa() reads it) and
    * dve.a_(svm) (the width) both lay the page out again when the value changes (read in bytecode). The box is
    * the parent (RbC()) of the column the hook made, which is the parent of the buttons' box.
    *
    * dev.31: the same box's bottom padding (40 px, kept empty under the filters: they were cut off that far
    * over the page's end in a short window) is BOTTOM_GAP while the browser's entry is chosen, and Bitwig's own
    * again for any other. dnG.OzW(int) sets it (bnN() reads it) and lays the page out again, as ERO does (read
    * in bytecode: OzW -> HL -> MJ -> dnF.mEL -> oQi, the same end as ERO's LYs).
    */
   private void gutter(boolean mine) {
      try {
         if (leftBox == null) {
            dve column = leftButtons.RbC();
            dve box = column == null ? null : column.RbC();
            if (box == null) {
               return;                                                 // not in the page yet (being built)
            }
            if (!(box instanceof dnF pad) || pad.ESa() < GUTTER) {
               ProjectBrowser.once("the left column's box isn't as expected: the page stays where it is", null);
               return;
            }
            leftBox = pad;
            leftPad = pad.ESa();
            leftUnder = pad.bnN();
            ProjectBrowser.log("the left column's box: " + leftPad + " px at its right, " + pad.bnN() + " under, "
                  + aBl.dEI().cfM() + " wide", null);
         }
         int pad = mine ? leftPad - (int) GUTTER : leftPad;
         if (leftBox.ESa() != pad) {
            leftBox.ERO(pad);
            leftBox.a_(mine ? new Sxr(Math.round(aBl.dEI().cfM()) - GUTTER) : aBl.dEI());
         }
         if (leftUnder > BOTTOM_GAP) {                                 // dev.31: the filters down to near the page's end
            int under = mine ? BOTTOM_GAP : leftUnder;
            if (leftBox.bnN() != under) {
               leftBox.OzW(under);
            }
         }
      } catch (Throwable t) {
         ProjectBrowser.once("moving the page into the left column's gap", t);
      }
   }

   /** The left column couldn't take the filters: they go back into the page, left of the list, as up to dev.19. */
   void sideIntoPage() {
      try {
         if (inPage) {
            return;
         }
         inPage = true;
         Fixed left = new Fixed(side, SIDE_WIDTH, -1, FILL);
         left.E3(0.0f);
         IwV(left, 0);
         IwV(new Fixed(dWb.IwV(0), SIDE_GAP, 1, CENTRE), 1);
         ProjectBrowser.log("the filters are in the page: the left column couldn't take them", null);
      } catch (Throwable t) {
         ProjectBrowser.once("putting the filters back in the page", t);
      }
   }

   private void side() {
      try {
         colours();                                                    // the stars' orange (the list's rows come after)
         dWb col = dWb.UNj(0);                                         // "Show": the filters
         showRow = new ShowRow();                                      // dev.28: "Show" with the info icon beside it
         col.HL(showRow);                                              // (up to dev.19 beside the list: in line with
                                                                       // the search field, "All projects" with the
                                                                       // first project's name, dev.18)
         colourRow = null;                                             // dev.32: a folded part is its heading alone
         if (!foldShow) {
            int[] counts = View.counts(projects, System.currentTimeMillis());
            for (View.Filter f : View.Filter.values()) {
               if (starLevel(f) > 0) {
                  continue;                                            // dev.20: the five star filters are one row
               }
               col.HL(new SideRow(null, f.label, String.valueOf(counts[f.ordinal()]), () -> filter == f, () -> {
                  filter = f;
                  relist();
               }));
            }
            colourRow = new ColourRow();
            col.HL(colourRow);
            col.HL(new StarsRow(counts));                              // dev.21: "moves star filter down under the
                                                                       // colors" (dev.20: under "All projects")
            col.HL(new CheckRow("Show newest", "versions only", newestOnly, () -> {   // dev.27 ("Newest only" before)
               newestOnly = !newestOnly;
               ProjectBrowser.log("newest only: " + (newestOnly ? "on" : "off"), null);
               relist();
            }));
            col.HL(new CheckRow("Start Bitwig", "with this view", startHere, () -> {   // 0.3.0-dev.1 (asked: "tick box -
               startHere = !startHere;                                 // with 'start bitwig with this view'")
               boolean on = startHere;
               ProjectBrowser.log("start Bitwig with this view: " + (on ? "on" : "off"), null);
               ProjectBrowser.background(() -> Library.setStartHere(on));
               side();                                                 // the tick shown
            }));
         }
         dWb sorts = dWb.UNj(0);
         sorts.HL(new HeadRow("Sort by", Library.SORTS_LINE, foldSort));
         if (!foldSort) {
            for (View.Sort s : View.Sort.values()) {
               sorts.HL(new SideRow(s.label, "", () -> sort == s, () -> {
                  sort = s;
                  relist();
               }));
            }
         }
         dWb folders = dWb.UNj(0);
         folders.HL(new HeadRow("Folders", Library.FOLDERS_LINE, foldFolders));
         if (!foldFolders) {
            for (Library.Folder f : folderList) {
               folders.HL(new FolderRow(f, f.on() ? View.countIn(projects, f.path(), realRoots.get(f.path())) : -1));
            }
            folders.HL(new AddFolderRow());
         }
         dve framed;
         try {                                                         // dev.30: one outlined box, a line between
            framed = new Frame(col, sorts, folders);                   // the three ("a border around the show,
         } catch (Throwable t) {                                       // sort by and folders area - bw style")
            ProjectBrowser.once("the frame around the filters", t);
            dWb plain = dWb.UNj((int) SECTION_GAP);                    // as up to dev.29
            plain.HL(col);
            plain.HL(sorts);
            plain.HL(folders);
            framed = plain;
         }
         side.cfM(framed);
      } catch (Throwable t) {
         ProjectBrowser.once("making the filters and sorts", t);
      }
   }

   /** The list made again for a new filter, colour, folder or sort: at its top, the top chosen, the keyboard on it. */
   private void relist() {
      side();
      rows(false);
      foot();
      toTop();
      selectTop();
      takeKeyboard();                                                  // the arrows move from the top row
   }

   // ------------------------------------------------------------------ folders and colours

   /**
    * A folder turned on or off: folders.txt written, then scanned again (off the UI thread). dev.36: its tick
    * box shows the new state at once (up to dev.35 only when the scan had ended, and a second click meanwhile
    * sent the same value again): the page's own list of folders is changed now and the left column made again;
    * a folder already as asked is not sent. Until a scan begun after the writing has read folders.txt, scans'
    * lists are shown with this change (keepTurns): one that began before would untick the box again.
    */
   private void turn(Library.Folder folder, boolean on) {
      File path = folder.path();
      boolean now = folder.on();
      List<Library.Folder> next = new ArrayList<>(folderList);
      for (int i = 0; i < next.size(); i++) {
         if (next.get(i).path().equals(path)) {
            now = next.get(i).on();
            next.set(i, new Library.Folder(path, on));
         }
      }
      if (now == on) {
         return;                                                       // as asked already: not sent twice
      }
      folderList = next;
      int[] turned = {on ? 1 : 0, -1};
      turns.put(path, turned);
      ProjectBrowser.ui(this::side);                                   // after the press or the menu that asked
      ProjectBrowser.small(() -> {                                     // (its row is one of those made again)
         Library.turn(path, on);
         ProjectBrowser.log((on ? "scanning " : "not scanning ") + path, null);
         ProjectBrowser.ui(() -> {
            if (turns.get(path) == turned) {
               turned[1] = scansBegun;                                 // written: a scan begun from now on reads it
            }
            scan();
         });
      });
   }

   /** dev.36: a scan's list of folders with the ticks set by hand that it can't have read yet (see turn()). */
   private List<Library.Folder> keepTurns(List<Library.Folder> listed, int scan) {
      try {
         if (turns.isEmpty()) {
            return listed;
         }
         List<Library.Folder> out = new ArrayList<>(listed);
         for (java.util.Iterator<Map.Entry<File, int[]>> all = turns.entrySet().iterator(); all.hasNext();) {
            Map.Entry<File, int[]> turned = all.next();
            if (turned.getValue()[1] >= 0 && scan > turned.getValue()[1]) {
               all.remove();                                           // this scan read folders.txt after the
               continue;                                               // writing: its list says how it is
            }
            for (int i = 0; i < out.size(); i++) {
               if (out.get(i).path().equals(turned.getKey())) {
                  out.set(i, new Library.Folder(turned.getKey(), turned.getValue()[0] == 1));
               }
            }
         }
         return out;
      } catch (Throwable t) {
         ProjectBrowser.once("keeping a folder's tick through a scan", t);
         return listed;
      }
   }

   /** A folder taken out of the list (nothing on the disk changes), then scanned again. */
   private void remove(Library.Folder folder) {
      turns.remove(folder.path());
      ProjectBrowser.small(() -> {                                     // dev.36: not behind a scan
         Library.removeFolder(folder.path());
         ProjectBrowser.log("folder removed from the list: " + folder.path(), null);
         ProjectBrowser.ui(this::scan);
      });
   }

   /** "+ Add folder…": Bitwig's own folder dialog (folders only); the folder chosen added and scanned. */
   private void addFolder() {
      try {
         if (choosingFolder) {
            return;
         }
         WzZ dialog = ACD();                                           // a dialog for this widget's window
         dialog.cfM("Add a folder of projects to Project Browser");
         dialog.cfM(RKg.Hnt);                                          // folders only
         File usual = Library.myProjectsFolder();                       // 0.2.1-dev.2: Bitwig's My Projects
         usual = usual != null ? usual : Library.usualFolder();
         if (usual != null && usual.getParentFile() != null) {
            dialog.Hnt(usual.getParentFile());                         // where it opens
         }
         dialog.cfM((com.bitwig.windowing_system.z2y) closed -> {     // on the UI thread, once it closes
            choosingFolder = false;
            try {
               if (!closed.fJR()) {                                    // not cancelled
                  File folder = closed.hUR();                          // the folder chosen
                  if (folder != null && folder.isDirectory()) {
                     ProjectBrowser.small(() -> {                        // dev.36: not behind a scan
                        boolean added = Library.addFolder(folder);
                        ProjectBrowser.log((added ? "folder added: " : "folder already listed: ") + folder, null);
                        ProjectBrowser.ui(this::scan);
                     });
                  }
               }
            } catch (Throwable t) {
               ProjectBrowser.once("the folder dialog's answer", t);
            }
         });
         choosingFolder = true;
         dialog.TtY();                                                 // show it (returns at once)
      } catch (Throwable t) {
         choosingFolder = false;
         ProjectBrowser.once("adding a folder", t);
      }
   }

   /**
    * One of the seven colours given another colour in Bitwig's picker (mark 1 to 7; a colour with no alpha is
    * the picker's X: its first colour back): its circle in the filter and every project's that has it drawn
    * again now, marks.tsv written off the UI thread. The projects keep their mark; only its look changes.
    */
   private void picked(int mark, iok colour) {
      if (mark <= 0 || mark > Library.COLOURS.length) {
         return;
      }
      int value = colour == null ? 0 : colour.qoU();                  // 0xAARRGGBB (iok's own number)
      boolean back = (value >>> 24) == 0;
      int now = back ? Library.defaultColour(mark) : value | 0xFF000000;
      int[] all = markArgb.clone();
      if (all[mark - 1] == now) {
         return;
      }
      all[mark - 1] = now;
      markArgb = all;
      ProjectBrowser.log("colour " + mark + " (" + Library.COLOURS[mark - 1] + ") is now " + Library.formatColour(now)
            + (back ? ", its first colour" : ""), null);
      try {
         if (colourRow != null) {
            colourRow.repaint();
         }
         for (ProjectRow row : new ArrayList<>(projectRows.values())) {
            if (row.project.colour == mark) {
               row.refresh();
            }
         }
      } catch (Throwable t) {
         ProjectBrowser.once("drawing a changed colour", t);
      }
      ProjectBrowser.small(() -> Library.setMarkColour(mark, now));
   }

   /**
    * A menu closed after a click in a widget of its own (Bitwig's colour picker and grid don't close theirs;
    * its items do): dKW.pYg(), which takes the menu off the screen if it shows (kI_().MRY(menu)); once the
    * click itself is done, not inside it.
    */
   private static void close(dKW menu) {
      ProjectBrowser.ui(() -> {
         try {
            menu.pYg();
         } catch (Throwable t) {
            ProjectBrowser.once("closing a menu after a colour", t);
         }
      });
   }

   /**
    * The palette's name for Bitwig's colour picker. Bitwig hands its own picker the project's (a property of
    * the document: each project remembers its palette); the Dashboard has no project, so the browser keeps
    * one name of its own. The picker reads it once when it is made (dns.Hnt: not observable, so no tie both
    * ways) and calls setValue when another palette is chosen in it (cGH.cfM(String)), or imported (cGK).
    */
   private static final class PaletteName implements LJt {
      private volatile String name;

      PaletteName(String name) {
         this.name = name == null || name.isBlank() ? Library.DEFAULT_PALETTE : name;
      }

      @Override
      public Object getValue() {
         return name;
      }

      @Override
      public boolean isSettable() {
         return true;
      }

      @Override
      public void setValue(Object value) {
         try {
            String now = value == null ? "" : value.toString().strip();
            if (now.isEmpty() || now.equals(name)) {
               return;
            }
            name = now;
            palette = now;
            ProjectBrowser.log("the picker's palette: " + now, null);
            ProjectBrowser.small(() -> Library.setPalette(now));
         } catch (Throwable t) {
            ProjectBrowser.once("keeping the picker's palette", t);
         }
      }

      @Override
      public boolean isObservable() {
         return false;
      }

      @Override
      public void addListener(foz listener) {                          // nothing to tell: it changes only through
      }                                                                // setValue above

      @Override
      public void removeListener(foz listener) {
      }
   }

   /**
    * A project's colour set (0: none): its row redrawn now, colours.tsv written off the UI thread. dev.36:
    * with the colour filter on, the list is made again where it is (the project now belongs in it or not; up
    * to dev.35 it stayed, and no scan put that right); the project chosen stays the one under the list.
    */
   private void colour(Library.Project project, int c) {
      ProjectBrowser.log("colour of " + project.name + ": " + (c > 0 ? Library.COLOURS[c - 1] : "none"), null);
      project.colour = c;
      int[] set = {c, scansBegun, 0};                                  // the colour, the scans begun, written or not
      coloursSet.put(project.folder, set);
      ProjectRow row = projectRows.get(project.folder);
      if (row != null) {
         row.project.colour = c;                                       // the list's own, if a scan came since the
      }                                                                // menu opened (the menu holds the one before)
      if (colourFilter > 0) {
         ProjectBrowser.ui(() -> {                                     // after the menu has closed: its row is one
            rows(true);                                                // of those made again
            foot();
         });
      } else if (row != null) {
         row.refresh();
      }
      ProjectBrowser.small(() -> {                                     // dev.36: not behind a scan
         Library.setColour(project.folder, c);
         ProjectBrowser.ui(() -> {
            if (coloursSet.get(project.folder) == set) {
               set[1] = scansBegun;                                    // written: a scan begun from now on reads it
               set[2] = 1;
            }
         });
      });
   }

   /**
    * The colours set by hand put into a scan's result, when that scan began before the colour was written: it
    * may have read colours.tsv as it was, and up to dev.25 its list took the colour away again until the next
    * scan. A scan begun after the writing has read the colour: forgotten. (dev.36: the colour is written on the
    * thread of the small saves, no longer after the scan on the scanner's, so "written" is told here by that
    * thread when it is done, and a scan counts as later only from then.)
    */
   private void keepColours(List<Library.Project> result, int scan) {
      try {
         for (java.util.Iterator<Map.Entry<File, int[]>> all = coloursSet.entrySet().iterator(); all.hasNext();) {
            Map.Entry<File, int[]> set = all.next();
            if (set.getValue()[2] == 1 && scan > set.getValue()[1]) {
               all.remove();
               continue;
            }
            for (Library.Project p : result) {
               if (p.folder.equals(set.getKey())) {
                  p.colour = set.getValue()[0];
               }
            }
         }
      } catch (Throwable t) {
         ProjectBrowser.once("keeping a colour through a scan", t);
      }
   }

   /**
    * While the page shows: the chosen version's rating file looked at a few times a second (Project Preview
    * writes it when its stars are clicked), its stars shown at once when it changes; and scanned again every
    * half minute, so new and changed projects come in without a rescan.
    */
   /**
    * The theme's colours the page uses, as one number: another when the theme changes (Bitwig's own settings,
    * or a theme mod putting another theme in while Bitwig runs); 0 if they can't be read. The page's texts,
    * stars and boxes hold the theme's colours by name and are drawn with what those are at the time; this is
    * for a theme whose colours are put in as new ones, which rows made before would not have.
    */
   private int themeNow() {
      try {
         var set = theme().BAa();
         int h = 17;
         for (eeY c : new eeY[] {set.MYI(), set.x3t(), set.Dah(), set.cfM(ACCENT), set.cfM(LIT), set.cfM("Grey 1"),
               set.cfM("Grey 6")}) {
            iok now = c == null ? null : c.cfM(this);
            h = 31 * h + (c == null ? 0 : System.identityHashCode(c));  // another colour object under the name
            h = 31 * h + (now == null ? 0 : now.qoU());                // ... or the same with another value
         }
         return h == 0 ? 1 : h;
      } catch (Throwable t) {
         ProjectBrowser.once("reading the theme's colours", t);
         return 0;
      }
   }

   /** The theme changed while the page shows: the left column and the list made again in place, in its colours. */
   private void followTheme() {
      int now = themeNow();
      if (now == 0 || themeSeen == 0 || now == themeSeen || scanning) {
         return;
      }
      ProjectBrowser.log("the theme's colours changed: the page made again", null);
      side();                                                          // (colours() notes the theme they are made in)
      rows(true);
      foot();
   }

   private void watch() {
      if (watching) {
         return;
      }
      watching = true;
      int run = ++watchRun;
      ProjectBrowser.later(WATCH_EVERY_MS, () -> look(run));
   }

   /** dev.36: whether the page hasn't been used for IDLE_AFTER_MS (it then looks and scans less often). */
   private boolean idle() {
      return System.currentTimeMillis() - lastInput > IDLE_AFTER_MS;
   }

   /**
    * dev.36: the page was used: a press or a right-click on a row, a key of the list, typing in the search
    * field, its entry chosen, the Dashboard opened on it. If it was at the slow pace, the usual pace is back
    * and it looks now (a scan too, if one is due): the slow round's next look, up to two seconds away, is
    * dropped for a new round.
    */
   private void input() {
      try {
         boolean slow = idle();
         lastInput = System.currentTimeMillis();
         if (slow && watching) {
            int run = ++watchRun;
            ProjectBrowser.ui(() -> look(run));
         }
      } catch (Throwable t) {
         ProjectBrowser.once("noting that the page is used", t);
      }
   }

   private void look(int run) {
      if (run != watchRun) {
         return;                                                       // dev.36: a newer round of looks runs
      }
      boolean slow = false;
      try {
         if (!showing()) {
            watching = false;                                          // again when next shown
            return;
         }
         slow = idle();
         if (slow != slowPace) {
            slowPace = slow;
            if (pacesLogged < 6) {
               pacesLogged++;
               ProjectBrowser.log(slow ? "not used for two minutes: looking every 2 s, scanning every 5 minutes"
                     : "in use again: the usual pace", null);
            }
         }
         followTheme();
         Library.Version v = chosen;
         if (v != null && !looking) {                                  // one look at a time (a slow disk: no queue)
            looking = true;
            File known = watchedFile;
            long knownStamp = watchedStamp;
            ProjectBrowser.watcher(() -> {                             // the disk is asked off the UI thread (a
               long stamp = -1;                                        // sleeping or network disk may take seconds)
               int stars = -1;                                         // -1: not read (nothing changed)
               long art = 0;                                           // its artwork files (0: not looked at)
               try {
                  art = Library.artworkLook(v.file);
               } catch (Throwable t) {
                  ProjectBrowser.once("looking at the artwork files", t);
               }
               try {
                  File rating = Library.ratingFile(v.file);
                  stamp = rating.isFile() ? rating.lastModified() * 31 + rating.length() : -1;
                  if (!v.file.equals(known) || stamp != knownStamp) {
                     stars = Library.readStars(stamp == -1 ? null : rating);
                  }
               } catch (Throwable t) {
                  ProjectBrowser.once("looking at a rating file", t);
               }
               long stampNow = stamp;
               int starsNow = stars;
               long artNow = art;
               ProjectBrowser.ui(() -> looked(v, stampNow, starsNow, artNow));
            });
         }
         long every = Math.max(slow ? RESCAN_IDLE_MS : RESCAN_EVERY_MS, 20 * scanTook);   // a slow scan (a big or
         if (!scanning && scannedAt > 0 && System.currentTimeMillis() - scannedAt > every) {   // slow disk): less often
            scan(true);
         }
      } catch (Throwable t) {
         ProjectBrowser.once("watching the chosen version's stars", t);
      }
      ProjectBrowser.later(slow ? WATCH_IDLE_MS : WATCH_EVERY_MS, () -> look(run));
   }

   /** The rating file was looked at: its stars shown if they changed (and the same version is still chosen). */
   private void looked(Library.Version v, long stamp, int stars, long art) {
      looking = false;
      try {
         artLooked(v, art);
      } catch (Throwable t) {
         ProjectBrowser.once("a changed artwork", t);
      }
      if (stars < 0 || v != chosen) {
         return;
      }
      watchedFile = v.file;
      watchedStamp = stamp;
      if (stars != v.stars) {
         ProjectBrowser.log("stars of " + v.name() + ": " + v.stars + " -> " + stars, null);
         v.stars = stars;
         starsChanged(v);
      }
   }

   /**
    * The chosen version's artwork files were looked at (dev.16: "artwork not updating on file list after
    * change"): if one was written, added or removed since the last look at the same version, the folders are
    * scanned again now (quietly), which gives the rows their new picture, not at the next half-minute scan.
    * Put off while a scan runs: the next look asks again.
    */
   private void artLooked(Library.Version v, long art) {
      if (v != chosen || art == 0) {
         return;
      }
      if (!v.file.equals(artFile)) {                                   // another version chosen: only noted
         artFile = v.file;
         artLook = art;
         return;
      }
      if (art != artLook && !scanning) {
         artLook = art;
         ProjectBrowser.log("artwork of " + v.name() + " changed: scanned again", null);
         scan(true);
      }
   }

   /**
    * A version's stars changed: its row and its project's redrawn, the filters' counts made again. dev.36:
    * when the list depends on the stars (a star filter or Unrated chosen, or sorted by Stars) it is made again
    * where it is: the project now belongs in it or not, or at another place (up to dev.35 it stayed, and no
    * scan put that right). The project stays the one under the list even when it has left the list: a second
    * click on its stars in Project Preview must not go to another project.
    */
   private void starsChanged(Library.Version v) {
      if (starLevel(filter) > 0 || filter == View.Filter.UNRATED || sort == View.Sort.STARS) {
         side();
         rows(true);
         foot();
         return;
      }
      VersionRow vr = versionRows.get(v.file);
      if (vr != null) {
         vr.refresh();
      }
      ProjectRow pr = projectRows.get(v.file.getParentFile());
      if (pr != null) {
         pr.refresh();
      }
      side();
   }

   /** A small grey heading over the filters or the sorts, centred up and down in a box of this height. */
   /** A star filter's stars: 5, or 4 down to 1 for "that many and up"; 0 for the other filters. */
   private static int starLevel(View.Filter f) {
      return switch (f) {
         case FIVE -> 5;
         case FOUR -> 4;
         case THREE -> 3;
         case TWO -> 2;
         case ONE -> 1;
         default -> 0;
      };
   }

   private static View.Filter starFilter(int level) {
      return switch (level) {
         case 5 -> View.Filter.FIVE;
         case 4 -> View.Filter.FOUR;
         case 3 -> View.Filter.THREE;
         case 2 -> View.Filter.TWO;
         case 1 -> View.Filter.ONE;
         default -> View.Filter.ALL;
      };
   }

   /**
    * A heading's fold arrow (dev.32): Bitwig's chevron, as the projects' (dev.19), in the headings' own grey;
    * pointing down while its part shows, to the right when it is folded up. It takes no press itself: its row
    * does (see Row).
    */
   private static dve foldMark(boolean folded) {
      eeY grey = null;
      try {
         grey = theme().BAa().Dah();                                   // Subtle Light Text, as the headings' words
      } catch (Throwable t) {
         ProjectBrowser.once("a heading's fold arrow's colour", t);
      }
      return new Fixed(icon(folded ? ARROW_CLOSED : ARROW_OPEN, grey), ARROW, ARROW, CENTRE);
   }

   /** A part of the left column folded up or out again (dev.32): the column made again, the choice saved. */
   private void fold(String what) {
      try {
         boolean folded;
         if (Library.FILTERS_LINE.equals(what)) {
            folded = foldShow = !foldShow;
         } else if (Library.SORTS_LINE.equals(what)) {
            folded = foldSort = !foldSort;
         } else {
            folded = foldFolders = !foldFolders;
         }
         ProjectBrowser.log("the left column's " + what + ": " + (folded ? "folded" : "shown"), null);
         ProjectBrowser.small(() -> Library.setHidden(what, folded));
         side();
      } catch (Throwable t) {
         ProjectBrowser.once("folding a part of the left column", t);
      }
   }

   // ------------------------------------------------------------------ the list

   /**
    * The list made again for the projects, filter, sort and search as they stand: the first FIRST_ROWS
    * projects now, the rest in parts (more()); all now if the place in the list is to be kept (a scan that
    * found changes), as a short list would let the place go.
    */
   private void rows(boolean keepPlace) {
      try {
         long started = System.nanoTime();
         int me = ++making;
         colours();
         projectRows.clear();
         versionRows.clear();
         dWb col = dWb.UNj(0);
         List<View.Shown> now = View.shown(projects, filter, colourFilter, within,
               within == null ? null : realRoots.get(within), sort, query, unfolded,
               System.currentTimeMillis(), newestOnly);
         shown = now;
         column = col;
         if (now.isEmpty()) {
            String why = projects.isEmpty()
                  ? (scanning || !loaded ? "Looking for projects…"       // dev.36: where Rescan is since dev.28
                        : "No projects found. To look again: click the info icon beside “Show” on the left, then “" + RESCAN + "”.")
                  : "No projects match.";
            col.HL(dnF.cfM(small(why), 12, 0, 10, 0));
         }
         int made = add(col, now, 0, keepPlace ? Integer.MAX_VALUE : FIRST_ROWS);
         list.cfM(col);
         if (!measured && made > 0) {
            measured = true;
            ProjectBrowser.later(1500, this::measure);                 // once laid out and painted
         }
         long ms = (System.nanoTime() - started) / 1_000_000;
         if (made < now.size()) {
            ProjectBrowser.ui(() -> more(me, made, started));
         } else if (timed < 12) {
            timed++;
            ProjectBrowser.log("list made: " + now.size() + " projects in " + ms + " ms", null);
         }
      } catch (Throwable t) {
         ProjectBrowser.once("making the list's rows", t);
      }
   }

   /** The next part of the list, unless a newer list has been started since. */
   private void more(int me, int from, long started) {
      try {
         if (me != making || column == null) {
            return;
         }
         int made = add(column, shown, from, MORE_ROWS);
         if (from + made < shown.size()) {
            ProjectBrowser.ui(() -> more(me, from + made, started));
         } else if (timed < 12) {
            timed++;
            ProjectBrowser.log("list made: " + shown.size() + " projects, in parts, in "
                  + (System.nanoTime() - started) / 1_000_000 + " ms", null);
         }
      } catch (Throwable t) {
         ProjectBrowser.once("making more of the list", t);
      }
   }

   /** Up to count projects from `from`, with their unfolded versions, at the end of the column; how many. */
   private int add(dWb col, List<View.Shown> now, int from, int count) {
      int i = from;
      for (; i < now.size() && i - from < count; i++) {
         View.Shown s = now.get(i);
         ProjectRow row = new ProjectRow(s.project);
         col.HL(row);
         projectRows.put(s.project.folder, row);
         if (s.versions != null) {
            row.unfold(col, s.versions, -1);
         }
      }
      return i - from;
   }

   /** The rows' colours, from the theme as it stands (once for each list made). */
   private void colours() {
      try {
         themeSeen = themeNow();
         starOn = theme().BAa().cfM(ACCENT);
         starOff = theme().BAa().x3t();                                // Medium Light Text
         arrowColour = theme().BAa().x3t();                            // Medium Light Text, as the names
         if (starOn == null) {
            starOn = starOff;
         }
      } catch (Throwable t) {
         ProjectBrowser.once("the rows' colours", t);
      }
   }

   /**
    * Where the parts of the first project row with stars (and of the first version row) were laid out: x,
    * width and height of each, in device px. Logged once a run, to check that stars and dates line up.
    */
   private void measure() {
      try {
         ProjectRow project = null;
         VersionRow version = null;
         for (Row r : rowsNow()) {
            if (project == null && r instanceof ProjectRow p && p.project.stars() > 0) {
               project = p;
            } else if (version == null && r instanceof VersionRow v) {
               version = v;
            }
         }
         for (Row r : new Row[] {project, version}) {
            if (r == null) {
               continue;
            }
            StringBuilder b = new StringBuilder("measured: ")
                  .append(r instanceof ProjectRow ? "project row " : "version row ")
                  .append(r.Sxo()).append(" x ").append(r.yiX()).append(":");
            for (Object o : r.jm_()) {
               if (o instanceof dve w) {
                  b.append(' ').append(w.getClass().getSimpleName()).append('@').append(w.zab())
                        .append('[').append(w.Sxo()).append('x').append(w.yiX()).append(']');
               }
            }
            ProjectBrowser.log(b.toString(), null);
         }
      } catch (Throwable t) {
         ProjectBrowser.once("measuring a row", t);
      }
   }

   private void foot() {
      try {
         int versions = 0;
         for (Library.Project p : projects) {
            versions += p.versions.size();
         }
         // dev.28 ("lets move the info, to be an italic info icon next to show"): what the line under the list
         // said is kept for the menu of the info icon beside "Show" (ShowRow), a line each; while a scan asked
         // for runs, "Scanning…" shows beside the icon.
         List<String> lines = new ArrayList<>();
         boolean busy = scanning && !quiet;
         if (busy) {
            lines.add("Scanning… " + found + " versions found");
         } else {
            lines.add((shown.size() < projects.size() ? shown.size() + " of " : "") + count(projects.size(), "project"));
            lines.add(count(versions, "version"));
            if (scannedAt > 0) {
               lines.add("Scanned at " + CLOCK.format(Instant.ofEpochMilli(scannedAt).atZone(ZoneId.systemDefault())));
            }
         }
         infoLines = lines;
         if (showRow != null) {
            showRow.scanning(busy);
         }
      } catch (Throwable t) {
         ProjectBrowser.once("making the info icon's lines", t);
      }
   }

   /** "Rescan project folders" in a right-click menu: what the Scan button did up to dev.26. */
   private void rescanItem(dKW menu) {
      try {
         menu.cfM(RESCAN, () -> {
            try {
               ProjectBrowser.log("rescan asked for from a menu", null);
               scan();
            } catch (Throwable t) {
               ProjectBrowser.once("rescanning from a menu", t);
            }
         });
      } catch (Throwable t) {
         ProjectBrowser.once("the rescan item of a menu", t);
      }
   }

   private static String count(int n, String what) {
      return n + " " + what + (n == 1 ? "" : "s");
   }

   /** "Today, 18:04", "Yesterday, 09:12", "3 Dec, 02:34", "28 Nov 2025"; "" for no date. */
   static String when(long ms) {
      try {
         if (ms <= 0) {
            return "";
         }
         ZonedDateTime t = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault());
         LocalDate day = t.toLocalDate();
         LocalDate today = LocalDate.now(ZoneId.systemDefault());
         if (day.equals(today)) {
            return "Today, " + CLOCK.format(t);
         }
         if (day.equals(today.minusDays(1))) {
            return "Yesterday, " + CLOCK.format(t);
         }
         return (day.getYear() == today.getYear() ? THIS_YEAR : OTHER_YEAR).format(t);
      } catch (Throwable t) {
         return "";
      }
   }

   /** "Today", "1 day ago", "12 days ago": whole days from that day to today; "" for no date. */
   static String ago(long ms) {
      try {
         if (ms <= 0) {
            return "";
         }
         ZoneId zone = ZoneId.systemDefault();
         long days = java.time.temporal.ChronoUnit.DAYS.between(Instant.ofEpochMilli(ms).atZone(zone).toLocalDate(),
               LocalDate.now(zone));
         return days <= 0 ? "Today" : days == 1 ? "1 day ago" : days + " days ago";
      } catch (Throwable t) {
         return "";
      }
   }

   /** What a row shows for a date (dev.29): the date, how many days ago it was, or nothing. */
   static String stamp(long ms) {
      return hideDate ? "" : daysAgo ? ago(ms) : when(ms);
   }

   /**
    * Copy Notes, Tasks and Artwork, and Paste them from the version copied (here or in Project Preview), in a
    * row's menu (dev.30; see Carry). Paste only once something was copied, and not into the version itself.
    */
   private void carryItems(dKW menu, Library.Version v) {
      try {
         menu.cfM(Carry.COPY, () -> {
            try {
               Carry.copy(v.file);
            } catch (Throwable t) {
               ProjectBrowser.once("copying from the menu", t);
            }
         });
         File from = Carry.copied();
         if (from != null && !from.equals(v.file)) {
            menu.cfM(Carry.pasteLabel(from), () -> {
               try {
                  paste(from, v);
               } catch (Throwable t) {
                  ProjectBrowser.once("pasting from the menu", t);
               }
            });
         }
      } catch (Throwable t) {
         ProjectBrowser.once("the copy and paste items of a row's menu", t);
      }
   }

   /**
    * The version pasted into is chosen first, as a click chooses it: Project Preview then writes at once any
    * note or task of its own that waits to be written (its Notes.soon), so the paste reads what it has. The
    * files are changed a moment later, off the UI thread; then the version is chosen in Bitwig once more,
    * which has Project Preview read its note again (its tasks box follows its file by itself), and the
    * folders are scanned for the rows' artwork and task counts.
    */
   private void paste(File from, Library.Version v) {
      choose(v, true);                                                 // dev.36: shown even if it is shown already
      ProjectBrowser.later(PASTE_AFTER_MS, () -> ProjectBrowser.background(() -> {
         Carry.Done done = Carry.paste(from, v.file);
         ProjectBrowser.log("pasted into " + v.file.getName() + " from " + from.getName() + ": "
               + (done.notes() ? "notes, " : "no notes, ") + done.tasks() + " tasks, "
               + (done.artwork() != null ? "artwork " + done.artwork().getName() : "no artwork")
               + (done.left().isEmpty() ? "" : " (" + done.left() + ")"), null);
         if (done.artwork() != null) {
            Thumbs.forget(done.artwork());
         }
         ProjectBrowser.ui(() -> {
            if (v.file.equals(selected)) {
               announce(v.file, v.name());
            }
            if (done.anything()) {
               scan();
            }
         });
      }));
   }

   /** The project's artwork for every version: copied into its folder, then scanned again. */
   private void shareArtwork(Library.Project project) {
      ProjectBrowser.background(() -> {
         File written = Library.shareArtwork(project);
         if (written != null) {
            Thumbs.forget(written);
            ProjectBrowser.ui(this::scan);
         }
      });
   }

   private static boolean hasOwnArtwork(Library.Project project) {
      for (Library.Version v : project.versions) {
         if (v.artwork != null) {
            return true;
         }
      }
      return false;
   }

   // ------------------------------------------------------------------ rows

   /** A row of the list: a fixed height, as wide as the room; lit when it is the chosen one; takes a click. */
   private abstract class Row extends dWb {
      private final long height;
      long lit;                                          // its lit background starts this far in (px): the list's rows
                                                         // leave the arrows' gutter dark
      double menuX = -1;                                 // where its menu was last asked for, from its left edge

      Row(long height) {
         super();
         FzB(IBe.cfM);                                                 // a row
         H_();
         this.height = height;
      }

      abstract boolean lit();

      abstract void clicked();

      /** A part of the row put in place of another (stars, date) where that one was; the part now there. */
      dve swap(dve old, dve now) {
         try {
            int at = jm_().indexOf(old);
            if (at < 0) {
               return old;
            }
            MJ(old);                                                   // remove
            IwV(now, at);                                              // insert at
            return now;
         } catch (Throwable t) {
            ProjectBrowser.once("changing a part of a row", t);
            return old;
         }
      }

      /** A left press at x (in the row, from its left edge): its click, unless a part of it has its own. */
      void pressed(double x) {
         clicked();
      }

      /** What a double-click opens; null: nothing (the filters and sorts). */
      Library.Version opens() {
         return null;
      }

      /** Whether a double-click at x opens it (not on a project's arrow: that folded at the first click). */
      boolean opensAt(double x) {
         return true;
      }

      /** Whether the row has a right-click menu. */
      boolean hasMenu() {
         return false;
      }

      /** The row's right-click menu, filled. */
      void menu(dKW menu) {
      }

      /*
       * Every method of Bitwig's that a row answers is declared HERE, in the class that extends Bitwig's own,
       * and asks the row's own methods above. Patchbay gives Bitwig's names for the running version only to
       * the overrides of a class that extends a Bitwig class directly: declared in ProjectRow (a class under
       * this one), cfM(dKW, eoV) kept its 6.1.4 name on 6.1.10 and Bitwig never called it (no right-click
       * menu up to dev.7, so no colours; the same for the circles' and the tick boxes' paint under Fixed).
       */
      @Override
      public boolean ja_() {                                           // has a right-click menu
         try {
            return hasMenu();
         } catch (Throwable t) {
            return false;
         }
      }

      @Override
      public void cfM(dKW menu, eoV event) {                           // protected in Bitwig; public in the compile jar
         try {
            menu(menu);
         } catch (Throwable t) {
            ProjectBrowser.once("a row's menu", t);
         }
      }

      /**
       * Where the right-click was, before the menu is filled: Bitwig (dve.ucQ) asks the deepest widget that has
       * a menu (ja_(): this row, as none of its parts has one) with the place in the row's own measure, then
       * walks up the rows' parents filling the menu with cfM(dKW, eoV) above. The colour filter needs the
       * place: which circle was meant.
       */
      @Override
      public void cfM(dKW menu, double x, double y, eoV event) {       // protected in Bitwig; public in the compile jar
         menuX = x;
         input();                                                      // dev.36: the page is being used
         try {
            super.cfM(menu, x, y, event);                              // Bitwig's own part, as before
         } catch (Throwable t) {
            ProjectBrowser.once("a row's menu, Bitwig's part", t);
         }
      }

      /**
       * A left press on the row away from its buttons (a button takes its own press first): the row takes
       * it, as its texts and icons take none.
       */
      @Override
      public boolean cfM(double x, double y, eoV keys) {               // protected in Bitwig; public in the compile jar
         try {
            return true;
         } catch (Throwable t) {
            ProjectBrowser.once("a row's click", t);
            return false;
         }
      }

      /**
       * The press, with where it was: Bitwig hands the whole row's presses here (the arrow in it, a plain
       * widget, never gets one: dev.4's arrow did nothing), so the row looks where it was.
       */
      @Override
      public void cfM(dJH press) {                                     // protected in Bitwig; public in the compile jar
         double at = -1;
         try {
            at = press.hbP();                                          // as Bitwig checks cfM(x, y, keys) with
         } catch (Throwable t) {
            ProjectBrowser.once("where a row was clicked", t);
         }
         double x = at;
         try {
            input();                                                   // dev.36: the page is being used
            ProjectBrowser.ui(() -> {                                  // after the press
               // dev.36: the press is handled one turn of the UI later; if the list was made again in between
               // (a scan's result, a search), this row is no longer in it and its project may be another
               // object, or gone: the press is dropped (it chose a row nobody sees, or folded one out into
               // the new list at the wrong place).
               if ((this instanceof ProjectRow || this instanceof VersionRow)
                     && (column == null || !column.jm_().contains(this))) {
                  return;
               }
               if (!(this instanceof SideRow)) {
                  takeKeyboard();                                      // the arrows move along the list now
               }
               pressed(x);
            });
         } catch (Throwable t) {
            ProjectBrowser.once("clicking a row", t);
         }
      }

      /** A double-click opens the row's version (the first click chose it, or folded its project). */
      @Override
      public doW cfM(double x, double y, eoV keys, eoJ how) {          // protected in Bitwig; public in the compile jar
         try {
            Library.Version v = opens();
            if (v == null) {
               return null;
            }
            if (!opensAt(x)) {
               return new doW("Fold", (java.util.function.Consumer<Object>) event -> {
               });
            }
            return new doW("Open", (java.util.function.Consumer<Object>) event -> {
               try {
                  open(v);
               } catch (Throwable t) {
                  ProjectBrowser.once("a row's double-click", t);
               }
            });
         } catch (Throwable t) {
            ProjectBrowser.once("a row's double-click action", t);
            return null;
         }
      }

      private tfK size(long width) {
         try {
            return new tfK(width, eLY(height));
         } catch (Throwable t) {
            ProjectBrowser.once("a row's size", t);
            return new tfK(width, height);
         }
      }

      @Override
      public tfK mL_() {
         try {
            return size(eLY(120L));
         } catch (Throwable t) {
            return new tfK(120, height);
         }
      }

      @Override
      public tfK iH_() {
         try {
            return size(eLY(600L));
         } catch (Throwable t) {
            return new tfK(600, height);
         }
      }

      @Override
      public tfK nj_() {
         return size(Long.MAX_VALUE);                                  // as wide as the room
      }

      @Override
      public void cfM(SYo g) {
         try {
            if (lit()) {
               double u = g.cfM(1000L) / 1000.0;                       // one pixel at the drawing's scale
               eeY c = jl_().BAa().cfM(LIT);
               iok fill = c == null ? null : c.cfM(this);
               if (fill != null) {
                  double from = Math.round(lit * u);
                  Round.round(g, from, 0, Sxo() - from, yiX(), (int) Math.round(3 * u), fill);
               }
            }
         } catch (Throwable t) {
            ProjectBrowser.once("a row's paint", t);
         }
         super.cfM(g);
      }
   }

   /** A filter or a sort in the left column: its name, how many it lets through; lit when chosen. */
   private final class SideRow extends Row {
      private final java.util.function.BooleanSupplier chosen;
      private final Runnable action;

      SideRow(String label, String count, java.util.function.BooleanSupplier chosen, Runnable action) {
         this(null, label, count, chosen, action);
      }

      /** With something drawn in place of its words (a star filter's stars), if not null. */
      SideRow(dve drawn, String label, String count, java.util.function.BooleanSupplier chosen, Runnable action) {
         super(SIDE_ROW);
         this.chosen = chosen;
         this.action = action;
         Hnt(10L);
         HL(drawn != null ? drawn : chosen.getAsBoolean() ? name(label) : text(label));
         JJY();
         if (!count.isEmpty()) {
            HL(small(count));
         }
         Hnt(10L);
      }

      @Override
      boolean lit() {
         return chosen.getAsBoolean();
      }

      @Override
      void clicked() {
         action.run();
      }
   }

   /**
    * A project: its fold-out arrow, its artwork, then (shrinking first when the room is short) its folder's
    * name; then, the same in every row so they line up, how many versions ("12 vers"), its best stars and its date.
    */
   private final class ProjectRow extends Row {
      private final Library.Project project;
      private final Arrow arrow;                         // null: newest only (nothing to fold out)
      private List<VersionRow> versions;                 // its versions' rows while folded out; null: folded
      private dve stars;                                 // its stars, then its colour and date (made again on change)
      private dve dated;

      ProjectRow(Library.Project project) {
         super(PROJECT_ROW);
         this.project = project;
         lit = GUTTER;                                                 // lit from the search box's edge on, as wide as it
         Hnt(2L);                                                      // 2 + 16 + 4: GUTTER, the arrow left of the
                                                                       // search box's edge (his choice: the arrow
                                                                       // "in the gap on the left"). dev.21 had the
                                                                       // artwork on that edge; dev.22 puts it where
                                                                       // Bitwig's rows have their file icon
         arrow = newestOnly ? null : new Arrow();
         markArrow();                                                  // orange from the start if it's the selected one
         HL(arrow != null ? arrow : new Fixed(dWb.IwV(0), ARROW, ARROW, CENTRE));   // its room kept: all lines up
         Hnt(4L);
         Hnt(ICON_IN);                                                 // dev.22: from here on as Bitwig's own row
         if (!hideArtwork) {                                           // dev.21: "Hide artwork": no artwork, nothing
            File art = project.artwork();                              // loaded (its room kept since dev.24, below)
            dve square = art != null ? new Thumbs.Thumb(art, project.artworkStamp(), THUMB)
                  : icon("browser/folder_closed.svg");                 // (Bitwig's folder, 23 px as its file icon)
            HL(new Fixed(square, THUMB, THUMB, CENTRE));
            Hnt(ICON_GAP);
         } else {
            Hnt(THUMB + ICON_GAP);                                     // dev.24: its room kept, so the name stays where
         }                                                             // Bitwig's names are ("if we hide the artwork the
                                                                       // text moves, lets fix that")
         Shrink names = new Shrink();
         names.HL(text(project.name));                                 // as bright as Bitwig's own list's names
         names.JJY();
         cfM(names, 1.0f);
         if (!hideCount) {                                             // dev.33: "Hide version count": no column,
            Hnt(8L);                                                   // no room for it (the names get it)
            int n = project.versions.size();                           // dev.9: "12 vers" at the right of a column
            HL(new Fixed(small(n + (n == 1 ? " ver" : " vers")), VERS_WIDTH, -1, RIGHT));   // of its own, left of the stars
         }
         Hnt(10L);
         if (!hideStars) {                                             // dev.15: no stars, no room for them
            stars = starRow(project.stars());                          // its best version's, newest only or not
            HL(stars);
         }
         dated = dated(project.colour, stamp(View.date(project, sort)));
         HL(dated);
         Hnt(12L);
      }

      /** Its stars, colour and date made again (a star clicked in Project Preview, a colour chosen). */
      void refresh() {
         if (stars != null) {
            stars = swap(stars, starRow(project.stars()));
         }
         dated = swap(dated, dated(project.colour, stamp(View.date(project, sort))));
         jbi();
      }

      /** Its versions' rows under it (at the column's end for -1), the arrow turned down. */
      void unfold(dWb col, List<Library.Version> shownVersions, int at) {
         try {
            List<VersionRow> made = new ArrayList<>();
            Library.Version newest = project.newest();
            for (Library.Version v : shownVersions) {
               VersionRow vr = new VersionRow(v, v == newest);
               if (at < 0) {
                  col.HL(vr);
               } else {
                  col.IwV(vr, at + made.size());                       // insert at
               }
               made.add(vr);
               versionRows.put(v.file, vr);
            }
            versions = made;
            if (arrow != null) {
               arrow.show(true);
            }
         } catch (Throwable t) {
            ProjectBrowser.once("folding out a project", t);
         }
      }

      /** Its versions' rows taken out, the arrow turned back. */
      void fold(dWb col) {
         try {
            if (versions != null) {
               for (VersionRow vr : versions) {
                  col.MJ(vr);                                          // remove
                  versionRows.remove(vr.version.file);
               }
            }
            versions = null;
            if (arrow != null) {
               arrow.show(false);
            }
         } catch (Throwable t) {
            ProjectBrowser.once("folding a project back", t);
         }
      }

      @Override
      boolean lit() {                                                  // the chosen version's project: folded, or
         if (selected == null || (versions != null && !onProject)) {  // the keyboard on it
            return false;
         }
         return project.folder.equals(selected.getParentFile());
      }

      /** Its arrow orange if the selected version is one of its own (folded out or not), grey if not. */
      void markArrow() {
         try {
            if (arrow != null) {
               arrow.mark(selected != null && project.folder.equals(selected.getParentFile()));
            }
         } catch (Throwable t) {
            ProjectBrowser.once("colouring a fold arrow", t);
         }
      }

      @Override
      Library.Version opens() {
         return project.newest();
      }

      /** Chosen: its newest version shown under the list. It folds only by its arrow (or Right and Left). */
      @Override
      void clicked() {
         onProject = true;
         choose(project.newest(), true);                               // dev.36: a click shows it, shown or not
         jbi();
      }

      /** On the arrow: folded out or back; anywhere else: chosen. */
      @Override
      void pressed(double x) {
         boolean fold = onArrow(x);
         try {
            if (pressesLogged < 4 && arrow != null) {
               pressesLogged++;
               ProjectBrowser.log("a project row pressed at x " + Math.round(x) + " (the arrow at " + arrow.zab()
                     + ", " + arrow.Sxo() + " wide): " + (fold ? "folds" : "chosen"), null);
            }
         } catch (Throwable t) {
            ProjectBrowser.once("logging a row's press", t);
         }
         if (fold) {
            toggle();
         } else {
            clicked();
         }
      }

      /** Whether x (in the row) is on the arrow: the arrow and the gaps either side of it, up to the artwork. */
      private boolean onArrow(double x) {
         try {
            return arrow != null && x >= 0 && x < arrow.zab() + arrow.Sxo() + 4;
         } catch (Throwable t) {
            ProjectBrowser.once("where the arrow is", t);
            return false;
         }
      }

      /** A double-click on the arrow does nothing more (it folded at the first click); elsewhere it opens. */
      @Override
      boolean opensAt(double x) {
         return !onArrow(x);
      }

      /** Its arrow clicked: folded out (or back) where it is, nothing else made again. */
      void toggle() {
         dWb col = column;
         if (col == null || arrow == null) {
            return;
         }
         if (versions != null) {
            fold(col);
            unfolded.remove(project.folder);
         } else {
            int at = col.jm_().indexOf(this);
            if (at >= 0) {
               unfold(col, project.versions, at + 1);
               unfolded.add(project.folder);
            }
         }
         jbi();
      }

      @Override
      boolean hasMenu() {
         return true;
      }

      @Override
      void menu(dKW menu) {
         try {
            Library.Version newest = project.newest();
            menu.cfM("Open", () -> {
               try {
                  open(newest);
               } catch (Throwable t) {
                  ProjectBrowser.once("opening from the menu", t);
               }
            });
            menu.cfM(SHOW_IN_FOLDER, () -> {
               try {
                  reveal(newest.file);
               } catch (Throwable t) {
                  ProjectBrowser.once("showing in Finder from the menu", t);
               }
            });
            carryItems(menu, newest);                                  // dev.30: of its newest version
            if (hasOwnArtwork(project)) {
               menu.cfM("Use this artwork for every version", () -> {
                  try {
                     shareArtwork(project);
                  } catch (Throwable t) {
                     ProjectBrowser.once("sharing a project's artwork", t);
                  }
               });
            }
         } catch (Throwable t) {
            ProjectBrowser.once("a project's menu", t);
         }
         starsMenu(menu, project.newest());                            // 0.2.1-dev.4: its newest version's
         try {                                                         // the colours in the menu itself, under a
            menu.MRY("Colour");                                        // heading: the seven as a row of their
            int items = 0;                                             // colours to click (dev.10: they have no
            int[] argb = markArgb.clone();                             // names any more, each can be any colour),
            List<iok> seven = new ArrayList<>();                       // Bitwig's own plain grid of colours
            for (int c = 0; c < argb.length; c++) {
               for (int same = 0; same < c; same++) {                  // dev.11: the grid says only which colour
                  if (argb[same] == argb[c]) {                         // was clicked, so marks given the same
                     argb[c] = (argb[c] & 0xFFFFFF00) | ((argb[c] + 1) & 0xFF);   // colour are told apart by a
                     same = -1;                                        // step of blue, which no eye sees (dev.10
                  }                                                    // gave the first of them); again from 0
               }
               seven.add(new iok(argb[c]));
            }
            dDj grid = dDj.cfM(seven);
            grid.MRY(new Sxr(GRID_HEIGHT));                            // its height, as Bitwig gives its own (49: 3 rows)
            grid.cfM((foz) event -> {                                  // a colour of the grid clicked
               try {
                  iok picked = grid.QOl();
                  int value = picked == null ? 0 : picked.qoU() | 0xFF000000;
                  for (int c = 1; c <= argb.length; c++) {
                     if (argb[c - 1] == value) {
                        colour(project, c);
                        break;
                     }
                  }
               } catch (Throwable t) {
                  ProjectBrowser.once("giving a project a colour", t);
               }
               close(menu);
            });
            menu.TMF(grid);                                            // with the menu's own room at its sides
            items++;
            if (project.colour > 0) {
               menu.cfM("No colour", () -> {
                  try {
                     colour(project, 0);
                  } catch (Throwable t) {
                     ProjectBrowser.once("taking a project's colour off", t);
                  }
               });
               items++;
            }
            if (colourMenus < 3) {
               colourMenus++;
               ProjectBrowser.log("colour menu for " + project.name + ": " + items + " items", null);
            }
         } catch (Throwable t) {
            ProjectBrowser.once("a project's colour menu", t);
         }
         listMenu(menu);
      }
   }

   /** A version, under its project: its name ("newest" after the first, in orange), then its stars and date. */
   private final class VersionRow extends Row {
      private final Library.Version version;
      private dve stars;

      VersionRow(Library.Version version, boolean newest) {
         super(VERSION_ROW);
         this.version = version;
         lit = GUTTER;
         Hnt(VERSION_INDENT);                                          // under the project's name, artwork or not
         Shrink names = new Shrink();
         names.HL(text(version.name()));
         if (newest) {
            names.Hnt(8L);
            names.HL(accent("newest"));
         }
         names.JJY();
         cfM(names, 1.0f);
         Hnt(10L);
         if (!hideStars) {
            stars = starRow(version.stars);
            HL(stars);
         }
         HL(dated(0, stamp(View.date(version, sort))));                // no colour of its own: its project's
         Hnt(12L);
      }

      /** Its stars made again (clicked in Project Preview). */
      void refresh() {
         if (stars != null) {
            stars = swap(stars, starRow(version.stars));
         }
         jbi();
      }

      @Override
      boolean lit() {
         return !onProject && version.file.equals(selected);
      }

      @Override
      Library.Version opens() {
         return version;
      }

      @Override
      void clicked() {
         onProject = false;
         choose(version, true);                                        // dev.36: a click shows it, shown or not
      }

      @Override
      boolean hasMenu() {
         return true;
      }

      @Override
      void menu(dKW menu) {
         try {
            menu.cfM("Open", () -> {
               try {
                  open(version);
               } catch (Throwable t) {
                  ProjectBrowser.once("opening from the menu", t);
               }
            });
            menu.cfM(SHOW_IN_FOLDER, () -> {
               try {
                  reveal(version.file);
               } catch (Throwable t) {
                  ProjectBrowser.once("showing in Finder from the menu", t);
               }
            });
            carryItems(menu, version);                                 // dev.30
         } catch (Throwable t) {
            ProjectBrowser.once("a version's menu", t);
         }
         starsMenu(menu, version);                                     // 0.2.1-dev.4
         listMenu(menu);
      }
   }

   /**
    * 0.2.1-dev.4 (asked: "can we add to the browser right click menu the abiliuty to set the stars please";
    * "row of stars"): under the heading "Stars", five stars in one row, the version's own lit, as the Colour
    * row is made; a click on the third gives it three. "No stars" under them when it has some. A project's
    * row sets its newest version's (as Open and Copy there); a version's row, that version's. Written as
    * Project Preview writes them (Library.writeStars), so Preview shows them the next time it looks.
    */
   private void starsMenu(dKW menu, Library.Version v) {
      try {
         if (v == null) {
            return;
         }
         menu.MRY("Stars");
         menu.TMF(new MenuStars(v, menu));
         if (v.stars > 0) {
            menu.cfM("No stars", () -> setStars(v, 0));
         }
      } catch (Throwable t) {
         ProjectBrowser.once("the stars in a row's menu", t);
      }
   }

   /** A version's stars set from the menu: written off the UI thread, then its row and project's redrawn. */
   private void setStars(Library.Version v, int stars) {
      try {
         int n = Math.max(0, Math.min(5, stars));
         ProjectBrowser.small(() -> {
            boolean written = Library.writeStars(v.file, n);
            ProjectBrowser.log(written ? "stars of " + v.name() + " set to " + n + " from the menu"
                  : "stars of " + v.name() + " not set (see above)", null);
            if (written) {
               ProjectBrowser.ui(() -> {
                  try {
                     if (v.stars != n) {
                        v.stars = n;
                        starsChanged(v);
                     }
                  } catch (Throwable t) {
                     ProjectBrowser.once("showing stars set from the menu", t);
                  }
               });
            }
         });
      } catch (Throwable t) {
         ProjectBrowser.once("setting stars from the menu", t);
      }
   }

   /**
    * The menu's row of five stars (0.2.1-dev.4): the left column's star filter's look (StarsRow), but a widget
    * of its own, as wide as its stars: a Row asks for 600 px, which the menu would take. A press on a star
    * gives the version that many; the menu then closes. Every method of Bitwig's it answers is declared here,
    * in the class that extends Bitwig's own (see Row).
    */
   private final class MenuStars extends dWb {
      private static final long HEIGHT = 22;
      private static final long SIDE = 4;                // room left and right of the stars
      private final Library.Version version;
      private final dKW menu;
      private final List<dve> stars = new ArrayList<>();

      MenuStars(Library.Version version, dKW menu) {
         super();
         FzB(IBe.cfM);                                                 // a row, as Row
         H_();
         this.version = version;
         this.menu = menu;
         Hnt(SIDE);
         for (int i = 1; i <= 5; i++) {
            dve star = new Fixed(icon("browser/favorite_mini.svg", i <= version.stars ? starOn : starOff), STAR, STAR,
                  CENTRE);
            stars.add(star);
            HL(star);
         }
         Hnt(SIDE);
      }

      private tfK size() {
         try {
            return new tfK(eLY(5 * STAR + 2 * SIDE), eLY(HEIGHT));
         } catch (Throwable t) {
            ProjectBrowser.once("the menu stars' size", t);
            return new tfK(5 * STAR + 2 * SIDE, HEIGHT);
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
      public boolean cfM(double x, double y, eoV keys) {               // a left press: taken (see Row)
         try {
            return true;
         } catch (Throwable t) {
            return false;
         }
      }

      @Override
      public void cfM(dJH press) {                                     // which star, then the stars set
         try {
            double x = press.hbP();
            int at = 0;
            for (int i = 0; i < stars.size(); i++) {
               dve star = stars.get(i);
               if (x >= star.zab() && x < star.zab() + star.Sxo()) {
                  at = i + 1;
               }
            }
            if (at > 0) {
               int n = at;
               ProjectBrowser.ui(() -> setStars(version, n));
               close(menu);
            }
         } catch (Throwable t) {
            ProjectBrowser.once("a star clicked in the menu", t);
         }
      }
   }

   /**
    * The end of a row's menu (dev.15: "a right click option - hide stars and hide colors"): under the heading
    * "List", the list's stars and its colour marks hidden or shown again, in every row. Only what the rows show:
    * the filters at the left stay and still work. Kept over a restart (marks.tsv).
    */
   private void listMenu(dKW menu) {
      try {
         menu.MRY("List");
         menu.cfM(hideStars ? "Show stars" : "Hide stars", () -> hide(Library.STARS_LINE, !hideStars));
         menu.cfM(hideColours ? "Show colours" : "Hide colours", () -> hide(Library.COLOURS_LINE, !hideColours));
         menu.cfM(hideArtwork ? "Show artwork" : "Hide artwork", () -> hide(Library.ARTWORK_LINE, !hideArtwork));
         menu.cfM(hideCount ? "Show version count" : "Hide version count",                         // dev.33
               () -> hide(Library.COUNT_LINE, !hideCount));
         menu.cfM(hideDate ? "Show date" : "Hide date", () -> hide(Library.DATE_LINE, !hideDate));   // dev.29
         if (!hideDate) {                                              // the date is last opened or last saved, as
            menu.cfM(daysAgo ? "Show dates"                            // the sort has it (View.date)
                  : "Show days since " + (sort == View.Sort.OPENED ? "opened" : "saved"), () -> days(!daysAgo));
         }
      } catch (Throwable t) {
         ProjectBrowser.once("the list's part of a row's menu", t);
      }
      rescanItem(menu);                                                // dev.27: last, under the list's own
   }

   /** The list's stars or colour marks hidden or shown: the rows made again where they are, the choice saved. */
   private void hide(String what, boolean hidden) {
      try {
         if (Library.STARS_LINE.equals(what)) {
            hideStars = hidden;
         } else if (Library.ARTWORK_LINE.equals(what)) {
            hideArtwork = hidden;
         } else if (Library.DATE_LINE.equals(what)) {
            hideDate = hidden;
         } else if (Library.COUNT_LINE.equals(what)) {
            hideCount = hidden;
         } else {
            hideColours = hidden;
         }
         ProjectBrowser.log("the list's " + what + ": " + (hidden ? "hidden" : "shown"), null);
         ProjectBrowser.small(() -> Library.setHidden(what, hidden));
         ProjectBrowser.ui(() -> {                                     // after the menu has closed: its row is
            try {                                                      // one of those made again
               rows(true);
            } catch (Throwable t) {
               ProjectBrowser.once("the rows made again after hiding or showing", t);
            }
         });
      } catch (Throwable t) {
         ProjectBrowser.once("hiding or showing the list's " + what, t);
      }
   }

   /** Days ago in the dates' place, or the dates again (dev.29): the rows made again, the choice saved. */
   private void days(boolean on) {
      try {
         daysAgo = on;
         ProjectBrowser.log("the list's dates: " + (on ? "as days ago" : "as dates"), null);
         ProjectBrowser.small(() -> Library.setDaysAgo(on));
         ProjectBrowser.ui(() -> {                                     // after the menu has closed
            try {
               rows(true);
            } catch (Throwable t) {
               ProjectBrowser.once("the rows made again after changing the dates", t);
            }
         });
      } catch (Throwable t) {
         ProjectBrowser.once("changing how the list shows its dates", t);
      }
   }

   /**
    * Five small stars, the first n lit, in a box exactly five star boxes wide, so every row's stars and dates
    * line up; an empty box of the same size for none. Plain icons in the theme's colours, as Bitwig's browser
    * draws its mini stars (dqT.cfM(path, colour)): icon buttons have a minimum size of their own (their
    * style's padding and height), bigger than the star's box, and were cut (dev.3). A click goes to the row.
    */
   private dve starRow(int n) {
      if (n <= 0) {
         return new Fixed(dWb.IwV(0), STAR, STAR, RIGHT, 5);           // not 0 tall: Bitwig leaves those out
      }
      dWb row = dWb.IwV(0);
      for (int i = 1; i <= 5; i++) {
         row.HL(new Fixed(icon("browser/favorite_mini.svg", i <= n ? starOn : starOff), STAR, STAR, CENTRE));
      }
      return new Fixed(row, STAR, STAR, CENTRE, 5);
   }

   /**
    * A row's date at the right of its box, and its colour's circle at a fixed place at the left of it, so the
    * circles of all rows stand in one column whatever the date's length (up to dev.13 the circle was centred in
    * the room left of the date: 10 px further right beside "3 Dec, 06:49" than beside "Yesterday, 21:47").
    * MARK_GAP is where that centring put it beside the longest date ("Yesterday, 23:37", about 88 px of
    * DATE_BOX's 110): midway between the stars and such a date.
    */
   private static dve dated(int colour, String date) {
      boolean marks = !hideColours;                                    // dev.15: hidden: no circle, and the box
      dWb row = dWb.IwV(0);                                            // narrower by the circle's room
      if (marks && colour > 0) {
         row.Hnt(MARK_GAP);
         row.HL(new Dot(colour, false));
      }
      row.JJY();                                                       // the date to the right end
      row.HL(small(date));
      if (hideDate) {                                                  // dev.29: no date: the circle's room alone
         return new Fixed(row, marks ? MARK_GAP + DOT_BOX : 1, -1, FILL);   // (1 px: a box 0 wide may be left out)
      }
      return new Fixed(row, marks ? DATE_BOX : DATE_ONLY, -1, FILL);
   }

   /**
    * The star filters as one row of five stars (dev.20, to fit the Dashboard's left column; up to dev.19 five
    * rows, "5", "4+" down to "1+", each with its count): a click on the third star shows the projects with
    * three stars and up, and the stars up to it are lit, with how many projects that is. A click on the lit
    * level again, or beside the stars, shows all projects again.
    */
   private final class StarsRow extends Row {
      private final List<dve> stars = new ArrayList<>();
      private final int level;                           // the star filter chosen: 1 to 5; 0 none

      StarsRow(int[] counts) {
         super(SIDE_ROW);
         level = starLevel(filter);
         Hnt(9L);
         for (int i = 1; i <= 5; i++) {
            dve star = new Fixed(icon("browser/favorite_mini.svg", i <= level ? starOn : starOff), STAR, STAR, CENTRE);
            stars.add(star);
            HL(star);
         }
         JJY();
         if (level > 0) {
            HL(small(String.valueOf(counts[filter.ordinal()])));
         }
         Hnt(10L);
      }

      @Override
      boolean lit() {
         return level > 0;
      }

      @Override
      void clicked() {
         choose(0);
      }

      @Override
      void pressed(double x) {
         int at = 0;
         try {
            for (int i = 0; i < stars.size(); i++) {
               dve star = stars.get(i);
               if (x >= star.zab() && x < star.zab() + star.Sxo()) {
                  at = i + 1;
               }
            }
         } catch (Throwable t) {
            ProjectBrowser.once("which star was clicked", t);
         }
         choose(at);
      }

      private void choose(int stars) {
         View.Filter now = stars == 0 || stars == level ? View.Filter.ALL : starFilter(stars);
         if (now != filter) {
            filter = now;
            relist();
         }
      }
   }

   /**
    * The colour filter: the seven colours' circles, from the left (dev.9: no word before them); a circle shows
    * only its colour, the same again or a click beside them: any.
    */
   private final class ColourRow extends Row {
      private final List<Dot> dots = new ArrayList<>();

      ColourRow() {
         super(SIDE_ROW);
         Hnt(9L);                                                      // a circle's edge under the names' start
         for (int c = 1; c <= Library.COLOURS.length; c++) {
            Dot d = new Dot(c, c == colourFilter);
            dots.add(d);
            HL(d);
            Hnt(3L);
         }
         JJY();
      }

      @Override
      boolean lit() {
         return colourFilter > 0;
      }

      /** Beside the circles: any colour again. */
      @Override
      void clicked() {
         if (colourFilter != 0) {
            colourFilter = 0;
            relist();
         }
      }

      /** The circle at x (from the row's left edge), 1 to 7; 0: beside them. */
      private int at(double x) {
         int c = 0;
         try {
            for (Dot d : dots) {
               if (x >= d.zab() - 1.5 && x < d.zab() + d.Sxo() + 1.5) {       // the gap beside it too
                  c = d.colour;
               }
            }
         } catch (Throwable t) {
            ProjectBrowser.once("which colour was clicked", t);
         }
         return c;
      }

      @Override
      boolean hasMenu() {
         return true;
      }

      /**
       * A right-click on a circle: Bitwig's colour picker, as its track menu has it (bkF: the picker made with
       * cGH.cfM(colour, palette's name, true), lYc(1), a_(kn), cfM(true), then the menu's TMF and ELS), on the
       * circle's colour. A colour clicked in it is that circle's from then on, and every project's that has
       * it; its X gives the circle its first colour back. Beside the circles: no menu.
       *
       * dev.17 ("the color picker needs to show under the colors, and aligned to the left better"): Bitwig
       * opens a right-click menu at the mouse (dve.nVd: kI_().cfM(menu, the window's place of the click, ...)),
       * so its own menu is left empty here (an empty one isn't shown) and the picker goes in a menu of the
       * row's own, opened the same way under the circles, once the click is done.
       */
      @Override
      void menu(dKW menu) {
         int mark = at(menuX);
         if (mark == 0) {
            return;
         }
         ProjectBrowser.ui(() -> {
            try {
               picker(mark);
            } catch (Throwable t) {
               ProjectBrowser.once("opening the colour picker", t);
            }
         });
      }

      /** The picker for a circle, in a menu under the circles: its colours start under the first circle. */
      private void picker(int mark) {
         dnf popups = kI_();                                           // null when the row is off the screen
         if (popups == null || dots.isEmpty()) {
            return;
         }
         dKW menu = dKW.FzB(this);                                     // as dve.ucQ makes a widget's menu
         cGH picker = cGH.cfM(new iok(markArgb[mark - 1]), new PaletteName(palette), true);
         picker.lYc(1.0f);
         picker.a_(kn.cfM());
         picker.cfM(true);
         picker.cfM((foz) event -> {                                   // a colour clicked, or the X
            try {
               picked(mark, picker.MYI());
            } catch (Throwable t) {
               ProjectBrowser.once("a colour picked for a circle", t);
            }
            close(menu);                                               // dev.11: "pallet stays open" (choosing
         });                                                           // another palette doesn't come here)
         menu.TMF(picker);
         menu.ELS();
         BZG row = HJr();                                              // the row's place in the window
         long x = row.FzB() + dots.get(0).zab() - PICKER_PAD;
         long y = row.hUR() + yiX() + PICKER_GAP;
         duG window = jg_();
         popups.lYc();                                                 // any menu still open goes, as in dve.nVd
         popups.cfM(menu, x, y, window != null && window.EYR(), true);
         if (colourMenus < 3) {
            colourMenus++;
            ProjectBrowser.log("colour picker for " + Library.COLOURS[mark - 1] + " (palette " + palette + ") at "
               + x + ", " + y + " (the row at " + row.FzB() + ", " + row.hUR() + ", " + Sxo() + " x " + yiX() + ")",
               null);
         }
      }

      /** Its circles drawn again (one's colour changed). */
      void repaint() {
         try {
            for (Dot d : dots) {
               d.jbi();
            }
            jbi();
         } catch (Throwable t) {
            ProjectBrowser.once("drawing the colour filter again", t);
         }
      }

      @Override
      void pressed(double x) {
         int c = at(x);
         if (c == 0) {
            clicked();
            return;
         }
         colourFilter = colourFilter == c ? 0 : c;
         ProjectBrowser.log("colour filter: " + (colourFilter > 0 ? Library.COLOURS[colourFilter - 1] : "any"), null);
         relist();
      }
   }

   /**
    * A tick box and its name in the left column: a click anywhere on it turns it on or off. dev.27: its name is
    * "Show newest versions only" ("change newest only to show newest versions only"), too long for one line of
    * the column (150 px, as wide as Bitwig's own; a text that doesn't fit is cut with an ellipsis), so it is
    * on two lines and the row is taller.
    */
   private final class CheckRow extends Row {
      private final Runnable action;

      CheckRow(String first, String second, boolean on, Runnable action) {
         super(CHECK_ROW);
         this.action = action;
         Hnt(10L);
         HL(new TickBox(on, action));                                  // Bitwig's own tick box and its gap (0.3.0-dev.2;
                                                                       // dev.3: no 6 px more, the words at Bitwig's gap)
         dWb lines = dWb.UNj(0);                                       // a column: the two lines of its name
         lines.HL(line(on ? name(first) : text(first)));
         lines.HL(line(on ? name(second) : text(second)));
         lines.E3(0.5f);                                               // centred up and down in the row
         HL(lines);
         JJY();
         Hnt(10L);
      }

      /** One line of the name at the left of its column (a text alone in a column sits in its middle). */
      private dWb line(dve text) {
         dWb row = dWb.IwV(0);
         row.HL(text);
         row.JJY();
         return row;
      }

      @Override
      boolean lit() {
         return false;
      }

      @Override
      void clicked() {
         action.run();
      }
   }

   /**
    * A folder looked in: its tick box (scanned or not), its name, how many projects in it. The box turns it on
    * or off; the name shows only its projects (again: all). Right-click: Show in Finder, Remove from the list.
    */
   private final class FolderRow extends Row {
      private final Library.Folder folder;
      private final TickBox tick;

      FolderRow(Library.Folder folder, int count) {
         super(SIDE_ROW);
         this.folder = folder;
         Hnt(10L);
         boolean turnOn = !folder.on();                                // what a click on its box asks
         tick = new TickBox(folder.on(), () -> turn(folder, turnOn));  // Bitwig's own tick box and its gap (0.3.0-dev.2;
         HL(tick);                                                     // dev.3: the name at Bitwig's gap after it)
         String label = folder.path().getName().isEmpty() ? folder.path().getPath() : folder.path().getName();
         Shrink names = new Shrink();
         names.HL(folder.path().equals(within) ? name(label) : folder.on() ? text(label) : small(label));
         names.JJY();
         cfM(names, 1.0f);
         if (count >= 0) {
            Hnt(6L);
            HL(small(String.valueOf(count)));
         }
         Hnt(10L);
      }

      @Override
      boolean lit() {
         return folder.path().equals(within);
      }

      /** On the name: only this folder's projects, or all again. A folder turned off: turned on again. */
      @Override
      void clicked() {
         if (!folder.on()) {
            turn(folder, true);                                        // dev.7: a click on its name did nothing
            return;
         }
         within = folder.path().equals(within) ? null : folder.path();
         relist();
      }

      @Override
      void pressed(double x) {
         boolean onTick;
         try {
            onTick = x >= 0 && x < tick.zab() + tick.Sxo();             // its box and its gap (dev.3: they end where the name begins)
         } catch (Throwable t) {
            ProjectBrowser.once("where a folder's tick box is", t);
            onTick = false;
         }
         if (onTick) {
            turn(folder, !folder.on());
         } else {
            clicked();
         }
      }

      @Override
      boolean hasMenu() {
         return true;
      }

      @Override
      void menu(dKW menu) {
         try {
            menu.cfM(SHOW_IN_FOLDER, () -> {
               try {
                  reveal(folder.path());
               } catch (Throwable t) {
                  ProjectBrowser.once("showing a folder in Finder", t);
               }
            });
            menu.cfM(folder.on() ? "Don't look in this folder" : "Look in this folder", () -> {
               try {
                  turn(folder, !folder.on());
               } catch (Throwable t) {
                  ProjectBrowser.once("turning a folder on or off", t);
               }
            });
            rescanItem(menu);                                          // dev.27
            menu.cfM("Remove from the list", () -> {
               try {
                  remove(folder);
               } catch (Throwable t) {
                  ProjectBrowser.once("removing a folder", t);
               }
            });
         } catch (Throwable t) {
            ProjectBrowser.once("a folder's menu", t);
         }
      }
   }

   /**
    * The "Show" heading of the left column with an info icon beside it (dev.28: "lets move the info, to be an
    * italic info icon next to show"; up to dev.27 a line under the list). A click on the icon opens a menu
    * under it: how many projects and versions there are and when they were scanned (or the scan's count
    * while one runs), then "Rescan project folders". While a scan asked for runs, "Scanning…" shows beside
    * the icon. Right-clicked anywhere, the row offers the rescan too. The row takes the press and looks
    * where it was (a plain widget in it gets none: see Row).
    */
   private final class ShowRow extends Row {
      private static final String SCANNING = "Scanning…";
      private final InfoIcon icon = new InfoIcon();
      private dve note;                                  // "Scanning…" or nothing, after the icon
      private boolean busy;

      ShowRow() {
         super(SIDE_ROW);
         busy = scanning && !quiet;
         note = small(busy ? SCANNING : "");
         Hnt(HEAD_IN);                                                 // dev.32: its fold arrow first
         HL(foldMark(foldShow));
         Hnt(HEAD_GAP);
         HL(small("Show"));
         Hnt(INFO_GAP);
         HL(icon);
         Hnt(INFO_GAP);
         HL(note);
         JJY();
      }

      /** A scan asked for runs, or not: "Scanning…" beside the icon. */
      void scanning(boolean now) {
         try {
            if (now != busy) {
               busy = now;
               note = swap(note, small(now ? SCANNING : ""));
            }
         } catch (Throwable t) {
            ProjectBrowser.once("the scan's note beside the info icon", t);
         }
      }

      @Override
      boolean lit() {
         return false;
      }

      @Override
      void clicked() {
      }

      @Override
      void pressed(double x) {                                         // after the press (Row), on the UI thread
         try {
            double slack = eLY(4L);
            if (x >= icon.zab() - slack && x <= icon.zab() + icon.Sxo() + slack) {
               info();
            } else {
               fold(Library.FILTERS_LINE);                             // dev.32: anywhere else folds the filters
            }
         } catch (Throwable t) {
            ProjectBrowser.once("a click on the info icon", t);
         }
      }

      /** The info in a menu of the row's own, under the icon (opened as the colour picker's: see ColourRow). */
      private void info() {
         dnf popups = kI_();                                           // null when the row is off the screen
         if (popups == null) {
            return;
         }
         dKW menu = dKW.FzB(this);
         dWb lines = dWb.UNj(2);
         for (String line : infoLines) {
            lines.HL(plain(line));
         }
         menu.TMF(lines);                                              // any widget goes in a menu, padded
         menu.ELS();                                                   // a line before what comes next
         rescanItem(menu);
         BZG row = HJr();                                              // the row's place in the window
         long x = row.FzB() + icon.zab() - PICKER_PAD;
         long y = row.hUR() + yiX() + PICKER_GAP;
         duG window = jg_();
         popups.lYc();                                                 // any menu still open goes, as in dve.nVd
         popups.cfM(menu, x, y, window != null && window.EYR(), true);
      }

      @Override
      boolean hasMenu() {
         return true;
      }

      @Override
      void menu(dKW menu) {
         rescanItem(menu);
      }
   }

   /**
    * The info icon: a disc in the small texts' grey with a slanted "i" cut dark in it (drawn, as the colours'
    * circles are: Bitwig has no such icon). It takes no press itself: its row looks where the press was.
    */
   private static final class InfoIcon extends Fixed {
      InfoIcon() {
         super(dWb.IwV(0), INFO, INFO, CENTRE);
      }

      @Override
      void paint(SYo g) {                                              // from Fixed's paint (see Fixed)
         double w = Sxo(), h = yiX();
         double k = Math.min(w, h) / 13.0;                             // drawn in units of a 13-wide box
         double ox = (w - 13 * k) / 2, oy = (h - 13 * k) / 2;
         eeY grey = jl_().BAa().Dah();                                 // Subtle Light Text, as "Show"
         iok disc = grey == null ? null : grey.cfM(this);
         iok ink = themeColour(this, "Grey 1");
         if (disc == null || ink == null) {
            return;
         }
         circle(g, ox + 6.5 * k, oy + 6.5 * k, 6.5 * k, disc);
         circle(g, ox + 7.35 * k, oy + 3.55 * k, 1.0 * k, ink);        // the i's dot
         g.nVd();                                                      // its stem, leaning to the right
         g.MRY(ox + 5.95 * k, oy + 5.5 * k);
         g.cfM(ox + 7.65 * k, oy + 5.5 * k);
         g.cfM(ox + 6.35 * k, oy + 10.2 * k);
         g.cfM(ox + 4.65 * k, oy + 10.2 * k);
         g.E3();
         g.Hnt(ink);
         g.wGc();
      }
   }

   /**
    * The "Sort by" or "Folders" heading (dev.32): its fold arrow, then its words; a click anywhere on it folds
    * its part up, or out again. ("Show" is ShowRow: the same, with the info icon.)
    */
   private final class HeadRow extends Row {
      private final String what;

      HeadRow(String label, String what, boolean folded) {
         super(SIDE_ROW);
         this.what = what;
         Hnt(HEAD_IN);
         HL(foldMark(folded));
         Hnt(HEAD_GAP);
         HL(small(label));
         JJY();
      }

      @Override
      boolean lit() {
         return false;
      }

      @Override
      void clicked() {
         fold(what);
      }
   }

   /** "+ Add folder…" under the folders: Bitwig's own folder dialog. */
   private final class AddFolderRow extends Row {
      AddFolderRow() {
         super(SIDE_ROW);
         Hnt(10L);
         HL(small("+ Add folder…"));
         JJY();
      }

      @Override
      boolean lit() {
         return false;
      }

      @Override
      void clicked() {
         addFolder();
      }
   }

   /** A colour's circle (as Finder's tags) centred in a small box; ringed in white when it is the filter chosen. */
   private static final class Dot extends Fixed {
      final int colour;
      private final boolean ring;

      Dot(int colour, boolean ring) {
         super(dWb.IwV(0), DOT_BOX, DOT_BOX, CENTRE);
         this.colour = colour;
         this.ring = ring;
      }

      @Override
      void paint(SYo g) {                                              // from Fixed's paint (see Fixed)
         int[] argb = markArgb;
         if (colour > 0 && colour <= argb.length) {
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            double w = Sxo(), h = yiX();
            if (ring) {                                                // the theme's bright text colour (white in
               iok bright = null;                                      // Bitwig's own theme; up to dev.9 always white,
               try {                                                   // which a light theme would hide)
                  eeY text = jl_().BAa().MYI();
                  bright = text == null ? null : text.cfM(this);
               } catch (Throwable t) {
                  ProjectBrowser.once("the chosen colour's ring", t);
               }
               circle(g, w / 2, h / 2, Math.min(w, h) / 2, bright != null ? bright : new iok(0xFFFFFFFF));
            }
            double d = Math.min(DOT * u, Math.min(w, h) - (ring ? 2 * u : 0));
            circle(g, w / 2, h / 2, d / 2, new iok(argb[colour - 1]));
         }
      }
   }

   /**
    * A filled circle, as Bitwig draws its own (aRy): a new path, the circle MRY(x, y, radius), the colour
    * Hnt(iok), fill wGc. (Up to dev.8 the colours were rounded boxes, xWe's, with the radius of a circle: they
    * came out as squares, "make the color marks circles instead of squares".)
    */
   private static void circle(SYo g, double x, double y, double radius, iok colour) {
      g.nVd();
      g.MRY(x, y, radius);
      g.Hnt(colour);
      g.wGc();
   }

   /** A colour of the theme, by name, for a widget (null when the theme has none). Was TickBox.colour. */
   private static iok themeColour(dve widget, String name) {
      eeY c = widget.jl_().BAa().cfM(name);
      return c == null ? null : c.cfM(widget);
   }

   /**
    * A tick box: Bitwig's own (dzv, the one in Bitwig's Settings: round, drawn from the theme, the accent with a
    * tick when on), at the left of a box of its own (0.3.0-dev.2, asked for: "same change in the filters boxes";
    * up to 0.3.0-dev.1 a small square painted here). The box is Bitwig's box and its own gap to a label (dev.3,
    * "our text alignment is not correct"): the words after it start where Bitwig's Settings put a label. A press on it is its own (Bitwig's tick box keeps its
    * presses, as buttons do), and runs the click's work after the press (Ticked); a press elsewhere on its row
    * is the row's, as before.
    */
   private static final class TickBox extends Fixed {
      TickBox(boolean on, Runnable click) {
         super(dzv.cfM(new Ticked(on, click)), TICK_BOX, -1, FILL);    // as tall as Bitwig's box; its box at the left
      }
   }

   /**
    * A tick box's on/off value (Bitwig's bDS, the value Bitwig's Settings boxes are bound to): a change, which
    * only its click makes, runs the click's work on the UI thread after the press (the work makes the left
    * column again: not inside the press of a box being taken out). It extends Bitwig's class directly, so
    * Patchbay gives its override the running version's name.
    */
   private static final class Ticked extends bDS {
      private final Runnable click;

      Ticked(boolean on, Runnable click) {
         super(on);
         this.click = click;
      }

      @Override
      public void setBoolValue(boolean on) {
         try {
            boolean was = getBoolValue();
            super.setBoolValue(on);
            if (was != on && click != null) {
               ProjectBrowser.ui(click);
            }
         } catch (Throwable t) {
            ProjectBrowser.once("a tick box's click", t);
         }
      }
   }

   /**
    * A project's fold arrow, in the names' colour (an icon in a holder of its own had none, and showed black
    * in dev.3). It takes no press itself: its row folds when pressed on it (ProjectRow.pressed).
    */
   private final class Arrow extends Fixed {
      private dqT shown;
      private boolean open;                              // pointing down: its project folded out
      private boolean marked;                            // its project is the selected one

      Arrow() {
         this(icon(ARROW_CLOSED, arrowColour));
      }

      private Arrow(dqT first) {
         super(first, ARROW, ARROW, CENTRE, 1);
         this.shown = first;
      }

      /** Open (pointing down) or closed (pointing right). */
      void show(boolean open) {
         this.open = open;
         draw();
      }

      /** Its project is the selected one, or not (the arrow drawn again only on a change). */
      void mark(boolean selected) {
         if (selected != marked) {
            marked = selected;
            draw();
         }
      }

      /**
       * dev.21 ("selected tracks arrow orange and if click orange"): Bitwig's orange (the stars') while its
       * project is the selected one or is folded out; the names' grey otherwise.
       */
      private void draw() {
         try {
            dqT now = icon(open ? ARROW_OPEN : ARROW_CLOSED, open || marked ? starOn : arrowColour);
            int at = jm_().indexOf(shown);
            if (at < 0) {
               return;
            }
            MJ(shown);                                                 // remove
            IwV(now, at);                                              // insert at
            shown = now;
         } catch (Throwable t) {
            ProjectBrowser.once("turning a fold arrow", t);
         }
      }
   }

   private static final int FILL = 0, CENTRE = 1, RIGHT = 2;

   /**
    * One widget in a box of fixed width (and height, or the content's for -1): filling it, centred in it,
    * or at its right end (dates). E3(0.5f): centred up and down in its row. A width of `times` boxes of
    * `width` is that many scaled boxes (5 stars: 5 x eLY(11), not eLY(55), which may round smaller).
    */
   private static class Fixed extends dWb {
      private final long width;
      private final long height;
      private final int times;

      Fixed(dve content, long width, long height, int place) {
         this(content, width, height, place, 1);
      }

      Fixed(dve content, long width, long height, int place, int times) {
         super();
         this.width = width;
         this.height = height;
         this.times = times;
         FzB(IBe.cfM);                                                 // a row
         H_();
         if (place == FILL) {
            cfM(content, 1.0f);                                        // all the room
         } else {
            JJY();
            HL(content);
            if (place == CENTRE) {
               JJY();
            }
         }
         E3(0.5f);
      }

      private tfK sized(tfK own) {
         try {
            return new tfK(times * eLY(width), height < 0 ? own.IwV() : eLY(height));
         } catch (Throwable t) {
            ProjectBrowser.once("a fixed box's size", t);
            return own;
         }
      }

      @Override
      public tfK mL_() {
         return sized(super.mL_());
      }

      @Override
      public tfK iH_() {
         return sized(super.iH_());
      }

      @Override
      public tfK nj_() {
         return sized(height < 0 ? super.nj_() : super.iH_());
      }

      /** What a box under this one draws (a colour's circle, a tick box); nothing here. */
      void paint(SYo g) {
      }

      /**
       * Bitwig's paint, declared here for the boxes under this one: Patchbay gives Bitwig's name for the running
       * version only to overrides in a class that extends a Bitwig class directly (see Row). Declared in Dot
       * and TickBox, it was never called on 6.1.10: no circles, no tick boxes up to dev.7.
       */
      @Override
      public void cfM(SYo g) {
         super.cfM(g);
         try {
            paint(g);
         } catch (Throwable t) {
            ProjectBrowser.once("a box's paint", t);
         }
      }
   }

   /**
    * The filters, the sorts and the folders in one outlined box, a line between each two (dev.30), as the
    * boxes of Bitwig's inspector are drawn: a 2 px outline with round corners, 2 px lines from side to side.
    * The outline is drawn around the parts, down to the last one's end, whatever height the box itself is
    * given; the lines where its line-high spacers are. Drawn before the rows, which go on top.
    *
    * It extends Bitwig's class directly, so Patchbay gives its paint Bitwig's name on the running version
    * (see Row).
    */
   private static final class Frame extends dWb {
      private final List<dve> lines = new ArrayList<>();
      private dve last;

      Frame(dve... parts) {
         super();
         FzB(IBe.MRY);                                                 // a column
         H_();
         int pad = (int) (FRAME + FRAME_PAD);
         for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
               dve line = new Fixed(dWb.IwV(0), 1, FRAME, FILL);       // the line's room; the line is drawn here
               lines.add(line);
               HL(line);
            }
            last = dnF.cfM(parts[i], pad, pad, i == 0 ? pad : (int) FRAME_PAD,
                  i == parts.length - 1 ? pad : (int) FRAME_PAD);
            HL(last);
         }
      }

      @Override
      public void cfM(SYo g) {
         try {
            double u = g.cfM(1000L) / 1000.0;                          // one pixel at the drawing's scale
            eeY edgeColour = jl_().BAa().cfM(FRAME_EDGE);
            eeY fillColour = jl_().BAa().cfM(FRAME_FILL);
            iok edge = edgeColour == null ? null : edgeColour.cfM(this);
            iok fill = fillColour == null ? null : fillColour.cfM(this);
            if (edge != null && fill != null && last != null) {
               double w = Sxo();
               double h = Math.min(yiX(), last.qTC() + last.yiX());
               double b = Math.max(1, Math.round(FRAME * u));
               if (w > 2 * b && h > 2 * b) {
                  Round.round(g, 0, 0, w, h, (int) Math.round(FRAME_ROUND * u), edge);
                  Round.round(g, b, b, w - 2 * b, h - 2 * b, (int) Math.round((FRAME_ROUND - FRAME) * u), fill);
                  for (dve line : lines) {
                     xWe.cfM(g, u, b, line.qTC(), w - 2 * b, line.yiX(), edge, edge, 0);
                  }
               }
            }
         } catch (Throwable t) {
            ProjectBrowser.once("the frame's paint", t);
         }
         super.cfM(g);
      }
   }

   /**
    * A row that may be made as narrow as the room needs, down to nothing (its texts cut, then hidden at its
    * edge): a row's names, so what follows them (stars, date) sits at the same place in every row.
    */
   private static final class Shrink extends dWb {
      Shrink() {
         super();
         FzB(IBe.cfM);                                                 // a row
         H_();
         E3(0.5f);
      }

      @Override
      public tfK mL_() {
         tfK own = super.mL_();
         try {
            return new tfK(0, own.IwV());
         } catch (Throwable t) {
            ProjectBrowser.once("a shrinking box's size", t);
            return own;
         }
      }
   }

   // ------------------------------------------------------------------ parts

   private static eiH theme() {
      return CHR.Grk().FFu();                                          // the application's current theme
   }

   private static dqT icon(String path) {
      dqT icon = dqT.cfM(path);                                        // one of Bitwig's icons, by its path
      icon.E3(0.5f);                                                   // centred up and down
      return icon;
   }

   /** One of Bitwig's icons in a colour of the theme (the theme's own if null), as its browser's stars. */
   private static dqT icon(String path, eeY colour) {
      dqT icon = colour != null ? dqT.cfM(path, colour) : dqT.cfM(path);
      icon.E3(0.5f);
      return icon;
   }

   /** The chosen filter's or sort's name: bright (as Bitwig's chosen entry on the left), cut with an ellipsis. */
   private static duY name(String s) {
      duY text = duY.MIO(s);
      text.Hnt((ejt) theme().BAa().MYI());                             // Light Text
      text.MRY(duw.FzB);                                               // cut at the end
      text.E3(0.5f);
      return text;
   }

   /** A version's name. */
   private static duY text(String s) {
      duY text = duY.MIO(s);
      text.Hnt((ejt) theme().BAa().x3t());                             // Medium Light Text
      text.MRY(duw.FzB);
      text.E3(0.5f);
      return text;
   }

   /** A line of the info icon's menu: Medium Light Text, never cut. */
   private static dut plain(String s) {
      dut text = dut.UNj(s);
      text.Hnt((ejt) theme().BAa().x3t());
      text.E3(0.5f);
      return text;
   }

   /** Secondary text: counts and dates. */
   private static dut small(String s) {
      dut text = dut.UNj(s);
      text.Hnt((ejt) theme().BAa().Dah());                             // Subtle Light Text
      text.E3(0.5f);
      return text;
   }

   /** A small text in Bitwig's orange ("newest"). */
   private static dut accent(String s) {
      dut text = dut.UNj(s);
      eeY orange = theme().BAa().cfM(ACCENT);
      text.Hnt((ejt) (orange != null ? orange : theme().BAa().Dah()));
      text.E3(0.5f);
      return text;
   }

   /** A button as Bitwig's list makes its Open: text on a button of a fixed width. */
   private static dAa button(String label, Runnable action) {
      dAa button = dAa.mtS();
      button.IwV(label);                                               // its text
      button.Hnt(() -> {                                               // its click
         try {
            action.run();
         } catch (Throwable t) {
            ProjectBrowser.once("a button's click", t);
         }
      });
      button.a_(new Sxr(BUTTON_WIDTH));                                // its width
      button.E3(0.5f);
      return button;
   }
}
