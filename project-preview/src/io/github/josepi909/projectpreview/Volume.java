package io.github.josepi909.projectpreview;

import bml.api.Settings;

/**
 * How loud the mod's own player plays a take: the orange bar at the left of the mod's strip (0.2.0-dev.19:
 * "volume was missing initially then arrived, then jumpy"; dev.18 took Bitwig's bar for a level meter, and it
 * is its preview volume). A place on the bar, 0 at its bottom to 1 at its top, as Bitwig's volumes: the sound
 * is multiplied by twice the place's cube, so 0.794 is the take as it is (0 dB, where it starts) and the top
 * is +6 dB. The mod's own setting: Bitwig's preview volume is neither read nor changed.
 *
 * One setting for every project, kept in the mod's settings in Patchbay. Read and set on the UI thread.
 */
final class Volume {
   private static final String KEY = "takes.volume";
   static final float UNITY = 0.7937f;                                 // the cube root of a half: 0 dB

   private Volume() {
   }

   private static Float at;                                            // null: not read yet

   /** The place on the bar, 0..1. */
   static float at() {
      Float known = at;
      if (known != null) {
         return known;
      }
      float read = UNITY;
      try {
         Settings kept = Fold.store();
         if (kept != null) {
            String text = kept.get(KEY, "");
            if (!text.isEmpty()) {
               float value = Float.parseFloat(text.trim());
               if (value >= 0f && value <= 1f) {                       // (not a number: neither)
                  read = value;
               }
            }
         }
      } catch (Throwable t) {
         ProjectPreview.once("reading the takes' volume", t);
      }
      at = read;
      return read;
   }

   /** What the sound is multiplied by at that place: 0 at the bottom, 1 at UNITY, 2 at the top. */
   static float gain(float place) {
      float p = Math.max(0f, Math.min(1f, place));
      return Math.abs(p - UNITY) < 0.005f ? 1f : 2f * p * p * p;
   }

   static void set(float place) {
      float now = Math.max(0f, Math.min(1f, place));
      at = now;
      try {
         Settings kept = Fold.store();
         if (kept != null) {
            kept.put(KEY, Float.toString(now));
         }
      } catch (Throwable t) {
         ProjectPreview.once("keeping the takes' volume", t);
      }
   }
}
