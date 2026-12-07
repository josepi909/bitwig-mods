package io.github.josepi909.projectpreview;

import bml.api.Settings;

/**
 * The preview's two folds (0.2.0-dev.3: "provide a collapse expand option top right", "fold an empty space
 * when not in use"; 0.2.0-dev.4: "lets do the same with the arrange launcher data area"): CARDS, the notes,
 * tasks and master-recordings cards, and BAND, the arrangement and launcher view under them. For each,
 * whether it is folded, and what folded means, picked in the gear's panel (up to 0.2.0-dev.16 also by
 * right-clicking its fold arrow: "with right click option on the fold arrow to set to A and C", "give user
 * choices"; the mockup's three). A new install starts
 * with the cards fitted and the band compact (0.2.0-dev.15; unfolded up to dev.14). One setting for every project, kept in the mod's settings
 * in Patchbay (BML's settings.properties in the mod's data folder), so it is as it was left when Bitwig
 * starts again. Read and set on the UI thread; BML writes the file on a thread of its own.
 */
final class Fold {
   /** What an area does when folded. */
   enum Mode {
      /** Its first lines only: a short strip (the mockup's B), "Compact view" in the menu since 0.2.0-dev.5. */
      STRIP("strip"),
      /** Gone: only what is round it stays (A). */
      HIDE("hide"),
      /** As tall as what is in it, no taller than unfolded (C). */
      FIT("fit"),
      /**
       * The cards' fold only (0.2.0-dev.8: "one addition view which hides everything except the artwork, name
       * stars"): the project's line alone, the cards, the arrangement and the bottom line gone.
       */
      TITLE("title");

      final String key;                          // as kept in the settings

      Mode(String key) {
         this.key = key;
      }
   }

   /** The cards' fold; its menu's words for the three modes, in their order. */
   static final Fold CARDS = new Fold("cards", Mode.FIT, "Compact view", "Hide the boxes", "Fit what's in them", "Title only");
   /** The band's (the arrangement and launcher view). */
   static final Fold BAND = new Fold("band", Mode.STRIP, "Compact view", "Hide the view", "Fit what's in it");

   /**
    * The height a card says it needs, as it was last told: a new one is told, but not one that goes straight
    * back to the height before (within FLIP_NS). Fitted, a card's height follows what it needs; if a scroll
    * bar coming and going with that height changed how its text wraps, the need would flip between two
    * heights at each drawing, for ever. Then the taller one stays, until the card needs a third height.
    */
   static final class Need {
      private static final long FLIP_NS = 400_000_000L;
      private long told = -1;
      private long before = -1;
      private long held = -1;                    // a height refused as a flip back: refused until another comes
      private long at;

      /** Whether this height is to be told on (it is new, and not a flip straight back). */
      boolean take(long px) {
         if (px == told || px == held) {
            return false;
         }
         long now = System.nanoTime();
         if (px < told && px == before && now - at < FLIP_NS) {
            held = px;
            return false;
         }
         held = -1;
         before = told;
         told = px;
         at = now;
         return true;
      }
   }

   private static Settings store;                // null: nothing is kept (no Patchbay handle, an older loader)
   private static boolean opened;

   private final String name;                    // "cards", "band": its settings are <name>.folded and <name>.fold
   private final String[] labels;                // as its arrow's menu names the modes
   private final Mode first;                     // what a new install starts with (folded, to this)
   private boolean read;
   private boolean folded = true;
   private Mode mode;

   /**
    * 0.2.0-dev.15 ("make the default view on opening fit/compacted", "then remember from there"): with nothing
    * kept yet, an area starts folded, the cards fitted to what is in them and the band compact (up to dev.14:
    * both unfolded). What is picked after that is kept, as before.
    */
   private Fold(String name, Mode first, String... labels) {
      this.name = name;
      this.first = first;
      this.mode = first;
      this.labels = labels;
   }

   /** The mod's settings, asked for once: null without them. (Also Hidden's.) */
   static Settings store() {
      if (!opened) {
         opened = true;
         try {
            store = ProjectPreview.MOD == null ? null : ProjectPreview.MOD.settings();
         } catch (Throwable t) {                                       // a loader without settings: not kept
            store = null;
            ProjectPreview.once("the mod's settings (the folds aren't kept between runs)", t);
         }
      }
      return store;
   }

   /** The fold as kept, read once: with nothing kept (or no settings), folded to the area's first mode. */
   private void read() {
      if (read) {
         return;
      }
      read = true;
      try {
         Settings kept = store();
         if (kept != null) {
            folded = kept.getBoolean(name + ".folded", true);
            mode = named(kept.get(name + ".fold", first.key));
            if (!has(mode)) {                                          // a file changed by hand
               mode = first;
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("reading a fold's settings", t);
      }
   }

   /** The mode kept under that name; the short strip for a name that isn't one (a file changed by hand). */
   static Mode named(String key) {
      for (Mode m : Mode.values()) {
         if (m.key.equals(key)) {
            return m;
         }
      }
      return Mode.STRIP;
   }

   /** Whether this area has that mode (the band has no "Title only"). */
   boolean has(Mode of) {
      return of != null && of.ordinal() < labels.length;
   }

   /** What the arrow's menu calls that mode for this area. */
   String label(Mode of) {
      return has(of) ? labels[of.ordinal()] : "";
   }

   boolean folded() {
      read();
      return folded;
   }

   Mode mode() {
      read();
      return mode;
   }

   /** Folded that way: to a strip, away, or fitted. */
   boolean folded(Mode how) {
      return folded() && mode == how;
   }

   void folded(boolean now) {
      read();
      folded = now;
      try {
         Settings kept = store();
         if (kept != null) {
            kept.putBoolean(name + ".folded", now);
         }
      } catch (Throwable t) {
         ProjectPreview.once("keeping a fold", t);
      }
   }

   void mode(Mode now) {
      read();
      mode = has(now) ? now : Mode.STRIP;
      try {
         Settings kept = store();
         if (kept != null) {
            kept.put(name + ".fold", mode.key);
         }
      } catch (Throwable t) {
         ProjectPreview.once("keeping what folded means", t);
      }
   }
}
