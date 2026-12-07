package io.github.josepi909.projectpreview;

import bml.api.Settings;

/**
 * Whether a click on a take's name plays it, as well as showing it in the strip: the speaker in the mod's own
 * strip (0.2.0-dev.18: "we need this styling back", his picture of Bitwig's strip, whose speaker is Bitwig's
 * "play on selection"). On as a new install starts, as Bitwig's is. The mod's own setting: Bitwig's own
 * preference is neither read nor changed, so its strip (a FLAC, an MP3) goes by its own speaker.
 *
 * One setting for every project, kept in the mod's settings in Patchbay. Read and set on the UI thread.
 */
final class Follow {
   private static final String KEY = "takes.follow";

   private Follow() {
   }

   private static Boolean on;                                          // null: not read yet

   /** Whether a take plays as its name is clicked. */
   static boolean on() {
      Boolean known = on;
      if (known != null) {
         return known;
      }
      boolean read = true;
      try {
         Settings kept = Fold.store();
         if (kept != null) {
            read = kept.getBoolean(KEY, true);
         }
      } catch (Throwable t) {
         ProjectPreview.once("reading whether a take plays as it is picked", t);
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
         ProjectPreview.once("keeping whether a take plays as it is picked", t);
      }
   }
}
