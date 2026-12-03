package io.github.josepi909.projectpreview;

/** Stands in for the mod's logger, so the project reader runs outside Bitwig (tests/run.py read). */
final class ProjectPreview {
   private ProjectPreview() {
   }

   static void log(String message, Throwable t) {
      System.err.println("LOG " + message + (t == null ? "" : " " + t));
   }
}
