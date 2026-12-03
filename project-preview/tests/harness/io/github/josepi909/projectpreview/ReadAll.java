package io.github.josepi909.projectpreview;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Runs the mod's own project reader (ProjectInfo.parse, as the Dashboard does) over a list of .bwproject
 * files, one at a time on a thread with the mod's deep stack, each given 20 seconds: one TSV line per file.
 * Usage: ReadAll <list of paths> <results.tsv>
 */
public final class ReadAll {
   private static final String COLUMNS = "result\tms\tbytes\tmtime\tversion\tdocRead\ttracks\tplugins\ttempo\tkeyRoot"
         + "\tlanes\tcues\tarrStart\tarrEnd\ttrackCount\tlauncherRows\tlauncherClips\tsceneCount\tusedScenes"
         + "\tcolouredTracks\tdetail\tpath";

   public static void main(String[] args) throws Exception {
      Method parse = ProjectInfo.class.getDeclaredMethod("parse", File.class);
      parse.setAccessible(true);
      List<String> files = Files.readAllLines(Path.of(args[0]));
      ExecutorService one = newOne();
      int n = 0;
      try (PrintWriter out = new PrintWriter(new FileWriter(args[1]))) {
         out.println(COLUMNS);
         for (String path : files) {
            File f = new File(path);
            long t0 = System.nanoTime();
            Future<Object> job = one.submit(() -> parse.invoke(null, f));
            String result;
            String detail = "";
            Object info = null;
            try {
               info = job.get(20, TimeUnit.SECONDS);
               result = info == null ? "NULL" : "OK";
            } catch (TimeoutException e) {
               result = "TIMEOUT";
               job.cancel(true);
               one.shutdownNow();
               one = newOne();
            } catch (ExecutionException e) {
               Throwable c = e.getCause() instanceof InvocationTargetException ite ? ite.getCause() : e.getCause();
               result = "THROW";
               StackTraceElement top = c.getStackTrace().length > 0 ? c.getStackTrace()[0] : null;
               detail = c.getClass().getSimpleName() + ": " + clean(String.valueOf(c.getMessage()))
                     + (top == null ? "" : " @" + top.getMethodName() + ":" + top.getLineNumber());
            } catch (Throwable e) {
               result = "ERROR";
               detail = clean(String.valueOf(e));
            }
            long ms = (System.nanoTime() - t0) / 1_000_000;
            StringBuilder line = new StringBuilder(result).append('\t').append(ms).append('\t').append(f.length())
                  .append('\t').append(f.lastModified());
            if (info instanceof ProjectInfo p) {
               line.append('\t').append(p.version).append('\t').append(p.documentRead).append('\t').append(p.tracks.size())
                     .append('\t').append(p.plugins.size()).append('\t').append(p.tempo).append('\t').append(p.keyRoot)
                     .append('\t').append(p.lanes.size()).append('\t').append(p.cues.size())
                     .append('\t').append(p.arrangementStart).append('\t').append(p.arrangementEnd)
                     .append('\t').append(p.trackCount).append('\t').append(p.launcher.size())
                     .append('\t').append(p.launcherClips()).append('\t').append(p.sceneCount)
                     .append('\t').append(p.usedScenes().length)
                     .append('\t').append(Arrays.stream(p.trackColours).filter(c -> c != 0).count());
            } else {
               line.append("\t".repeat(16));
            }
            line.append('\t').append(detail).append('\t').append(path);
            out.println(line);
            if (++n % 500 == 0) {
               out.flush();
               System.out.println("  read " + n + " of " + files.size());
            }
         }
      }
      System.exit(0);
   }

   private static String clean(String s) {
      return s.replace('\t', ' ').replace('\n', ' ');
   }

   private static ExecutorService newOne() {
      return Executors.newSingleThreadExecutor(r -> {
         Thread t = new Thread(null, r, "reader", 16L << 20);
         t.setDaemon(true);
         return t;
      });
   }
}
