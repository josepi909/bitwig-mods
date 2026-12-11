package io.github.josepi909.projectbrowser;

import com.bitwig.flt.app.TL;                                          // the app (dpN.TVZ() as itself)
import com.bitwig.flt.prefs.cEc;                                      // the preferences' values (Settings)
import com.bitwig.flt.prefs.dWm;                                      // the preferences file (<version>.prefs)

import java.io.File;

/**
 * Bitwig's own "My Projects" folder (Settings > Locations > My Projects: "Location where your own projects get
 * saved to by default"), asked of Bitwig (0.2.1-dev.2, asked: "or you read the bitiwg paths.. that would be
 * better"; "bit wig has setting for this so we dont need to buidl , just read"). Up to dev.1 the Browser
 * started from a fixed Documents/Bitwig Studio/Projects, which missed a My Projects moved elsewhere
 * (F:\Bitwig\Projects on Windows).
 *
 * Read only, as Bitwig 6.1.4 has it: TL.hIO() is the app; its hDc() the preferences file, read at start;
 * tSS() that file's values; vpw() the text of "my_projects_location" (IVc.eLY(), field 6953), "" while it is
 * Bitwig's default, which is TL.Esj() (its own folder, then "Projects", the one Bitwig makes at start).
 * Plain field reads (Bitwig checks the thread only with Java's assertions on), so any thread.
 */
final class MyProjects {
   private MyProjects() {
   }

   /**
    * The folder, as Bitwig has it now; null while Bitwig's preferences aren't there yet. When Bitwig can't be
    * asked (an error): the usual Documents/Bitwig Studio/Projects, as up to dev.1.
    */
   static File folder() {
      try {
         TL app = TL.hIO();
         dWm prefs = app == null ? null : app.hDc();
         cEc values = prefs == null ? null : prefs.tSS();
         if (values == null) {
            return null;                                               // not read yet: asked again at the next read
         }
         String set = values.vpw();
         if (set != null && !set.isBlank()) {
            File f = new File(set.strip());
            return f.isAbsolute() ? f : f.getAbsoluteFile();
         }
         return app.Esj();                                             // the setting at its default
      } catch (Throwable t) {
         ProjectBrowser.once("asking Bitwig for its My Projects folder (the usual one used)", t);
         return Library.usualFolder();
      }
   }

   /** Bitwig's default projects folder (TL.Esj(): its own folder, then "Projects"); null if Bitwig can't be asked. */
   static File defaultFolder() {
      try {
         TL app = TL.hIO();
         return app == null ? null : app.Esj();
      } catch (Throwable t) {
         ProjectBrowser.once("asking Bitwig for its default projects folder", t);
         return null;
      }
   }
}
