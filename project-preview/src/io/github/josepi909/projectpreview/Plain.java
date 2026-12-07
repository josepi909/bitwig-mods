package io.github.josepi909.projectpreview;

import bml.api.Settings;

/**
 * Whether the preview stays off the Dashboard's Recent Projects (0.2.0-dev.8; the tick box at the right of
 * the preview's footer, "Hide from recent projects view": "it should remove all of it, leaving the standard
 * page natural"). With it on, Recent Projects has nothing under Bitwig's list: no frame, cards, arrangement
 * or footer, and since 0.2.0-dev.12 no info line either ("this is still visible and should be hidden from
 * recent"; dev.8 to dev.11 left Bitwig's own line there) (Panel.section, Panel.place).
 * My Projects, My Templates and any other list keep the preview, and its tick box, which is where it is
 * turned off again.
 *
 * One setting for every project, kept in the mod's settings in Patchbay. Read and set on the UI thread.
 * (0.2.0-dev.6 and dev.7 took the tick box for "hide this project from the Recent list", and kept a list of
 * such projects under another key: that list is dropped as the settings are first read.)
 */
final class Plain {
   private static final String KEY = "recent.plain";
   private static final String OLD_KEY = "recent.hidden";              // dev.6 and dev.7's hidden projects

   private Plain() {
   }

   private static Boolean on;                                          // null: not read yet

   /** Whether Recent Projects is left as Bitwig's own. */
   static boolean on() {
      Boolean known = on;
      if (known != null) {
         return known;
      }
      boolean read = false;
      try {
         Settings kept = Fold.store();
         if (kept != null) {
            read = kept.getBoolean(KEY, false);
            if (!kept.get(OLD_KEY, "").isEmpty()) {
               kept.remove(OLD_KEY);
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("reading whether the preview is off Recent Projects", t);
      }
      on = read;
      return read;
   }

   static void set(boolean now) {
      on = now;
      try {
         Settings kept = Fold.store();
         if (kept != null) {
            kept.putBoolean(KEY, now);
         }
      } catch (Throwable t) {
         ProjectPreview.once("keeping whether the preview is off Recent Projects", t);
      }
   }
}
