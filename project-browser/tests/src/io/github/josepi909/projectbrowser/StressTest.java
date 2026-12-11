package io.github.josepi909.projectbrowser;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.zip.CRC32;
import javax.imageio.ImageIO;

/**
 * The hard cases, apart from Bitwig: damaged and odd files, made-up libraries by the thousand, several
 * threads at once, big and broken artwork; then how long each step takes (lines starting "time").
 * Arguments: a projects.json to time too (optional).
 */
public class StressTest {
   static int failures;
   static int checks;

   static void check(boolean ok, String what) {
      checks++;
      System.out.println((ok ? "ok    " : "FAIL  ") + what);
      if (!ok) {
         failures++;
      }
   }

   static void time(String what, double ms) {
      System.out.println("time  " + what + ": " + (ms >= 10 ? String.valueOf(Math.round(ms)) : String.format("%.2f", ms)) + " ms");
   }

   interface Work {
      void run() throws Exception;
   }

   /** The middle time of several runs, in ms. */
   static double median(int runs, Work work) throws Exception {
      double[] ms = new double[runs];
      for (int i = 0; i < runs; i++) {
         long t = System.nanoTime();
         work.run();
         ms[i] = (System.nanoTime() - t) / 1e6;
      }
      Arrays.sort(ms);
      return ms[runs / 2];
   }

   static void touch(Path p, String text, long modified) throws Exception {
      Files.createDirectories(p.getParent());
      Files.writeString(p, text);
      p.toFile().setLastModified(modified);
   }

   static final List<Path> TEMP = new ArrayList<>();

   /** A folder of the test's own, taken away at the end. */
   static Path temp(String name) throws Exception {
      Path dir = Files.createTempDirectory(name);
      TEMP.add(dir);
      return dir;
   }

   static void tidy() {
      for (Path dir : TEMP) {
         try (var all = Files.walk(dir)) {
            all.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
         } catch (Throwable ignored) {
         }
      }
   }

   static final long T0 = 1_700_000_000_000L;
   static final long DAY = 24L * 60 * 60 * 1000;

   public static void main(String[] args) throws Exception {
      Library.myProjects = () -> null;                                // 0.2.1-dev.2: no Bitwig here
      Library.bitwigDefault = () -> null;                             // 0.2.1-dev.3: likewise
      Path lib = temp("pbstresslib");
      Library.testDir = lib;                                           // never the real library
      json();
      view();
      files();
      together();
      artwork();
      timing(args.length > 0 ? Path.of(args[0]) : null);
      tidy();
      System.out.println(failures == 0 ? "ALL PASSED (" + checks + ")" : failures + " FAILED of " + checks);
      System.exit(failures == 0 ? 0 : 1);
   }

   // ------------------------------------------------------------------ JSON

   static void json() {
      Random r = new Random(1);
      String pool = "ab \"\\\n\r\t/u{}[]:,\u0000\u001f\u007fé中 ";
      int wrong = 0;
      for (int i = 0; i < 5000; i++) {
         StringBuilder s = new StringBuilder();
         for (int n = r.nextInt(40); n > 0; n--) {
            if (r.nextInt(12) == 0) {
               s.append("🎵");                               // a note (two chars)
            } else {
               s.append(pool.charAt(r.nextInt(pool.length())));
            }
         }
         Object back;
         try {
            back = Json.parse(Json.quote(s.toString()));
         } catch (Throwable t) {
            back = t;
         }
         if (!s.toString().equals(back)) {
            wrong++;
         }
      }
      check(wrong == 0, "JSON: 5000 odd strings written and read back the same (" + wrong + " wrong)");
      check(Json.parse(Json.quote(null)) == null, "JSON: null written as null");

      List<Library.Project> some = made(new Random(2), 6, "/p");
      for (Library.Project p : some) {
         p.colour = 0;                                                 // colours are read from colours.tsv, not from here
      }
      String doc = Library.toJson(some, List.of(new File("/p")));
      int bad = 0;
      String worst = "";
      for (int cut = 0; cut < doc.length(); cut++) {
         String part = doc.substring(0, cut);
         try {
            Json.parse(part);
            if (!part.strip().equals(doc.strip())) {
               bad++;
               worst = "read a cut file as whole at " + cut;
            }
         } catch (IllegalArgumentException expected) {
            // refused: right
         } catch (Throwable t) {
            bad++;
            worst = t + " at " + cut;
         }
      }
      check(bad == 0, "JSON: a file cut off at any of its " + doc.length() + " places is refused cleanly " + worst);

      String letters = "{}[]\",:\\ntu0123456789.-+eE truefalsn";
      int odd = 0;
      String first = "";
      for (int i = 0; i < 200_000; i++) {
         StringBuilder s = new StringBuilder();
         for (int n = r.nextInt(24); n > 0; n--) {
            s.append(letters.charAt(r.nextInt(letters.length())));
         }
         try {
            Json.parse(s.toString());
         } catch (IllegalArgumentException expected) {
            // refused: right
         } catch (Throwable t) {
            if (odd++ == 0) {
               first = t + " for " + s;
            }
         }
      }
      check(odd == 0, "JSON: 200000 lines of rubbish read or refused, nothing else (" + odd + ") " + first);

      for (String deep : new String[] {"[".repeat(200_000), "{\"a\":".repeat(200_000), "[".repeat(5000) + "]".repeat(5000)}) {
         String got;
         try {
            Json.parse(deep);
            got = "read";
         } catch (IllegalArgumentException expected) {
            got = "refused";
         } catch (Throwable t) {
            got = t.getClass().getSimpleName();
         }
         check(got.equals("refused"), "JSON: " + deep.length() + " chars of nesting refused, not a stack overflow (" + got + ")");
      }

      String mixed = "{\"projects\": [1, \"x\", null, {\"folder\": 5}, {\"folder\": \"/a\"}, {\"folder\": \"/a\", \"versions\": 7},"
            + " {\"folder\": \"/b\", \"versions\": [3, {\"file\": 4}, {\"file\": \"/b/x.bwproject\", \"size\": \"big\","
            + " \"stars\": 99, \"saved\": 1.5e3, \"openTasks\": null, \"artwork\": 3}]}]}";
      List<Library.Project> got = Library.fromJson(mixed, Map.of());
      check(got.size() == 1 && got.get(0).versions.size() == 1 && got.get(0).newest().stars == 5
            && got.get(0).newest().size == 0 && got.get(0).newest().modified == 1500 && got.get(0).newest().artwork == null,
            "projects.json with wrong kinds of values: what is right is kept, stars capped at 5");
      check(Library.fromJson("{\"projects\": {}}", Map.of()).isEmpty() && Library.fromJson("{}", Map.of()).isEmpty(),
            "projects.json without a list of projects: empty");
      boolean refused = false;
      try {
         Library.fromJson("[]", Map.of());
      } catch (IllegalArgumentException e) {
         refused = true;
      }
      check(refused, "projects.json that is a list, not an object: refused");
      String again = Library.toJson(Library.fromJson(doc, Map.of()), List.of(new File("/p")));
      check(strip(again).equals(strip(doc)), "projects.json read and written again: the same text");
   }

   /** Without the line that says when it was written. */
   static String strip(String json) {
      return json.replaceAll("\"written\": \\d+", "");
   }

   // ------------------------------------------------------------------ made-up libraries

   static final String[] WORDS = {"techno", "Ambient", "dub", "Song", "idea", "MIX", "live", "bass", "café", "夜", "v2", "final"};

   /** n projects with 1 to 8 versions each, dates, stars and the rest by chance (many ties). */
   static List<Library.Project> made(Random r, int n, String root) {
      List<Library.Project> out = new ArrayList<>();
      for (int i = 0; i < n; i++) {
         String name = WORDS[r.nextInt(WORDS.length)] + " " + WORDS[r.nextInt(WORDS.length)] + (r.nextInt(3) == 0 ? "" : " " + i);
         File folder = new File(root + (r.nextInt(4) == 0 ? "/sub" : ""), name + " #" + i);
         List<Library.Version> versions = new ArrayList<>();
         for (int v = 1 + r.nextInt(8); v > 0; v--) {
            long saved = T0 - r.nextInt(60) * DAY - (r.nextInt(3) == 0 ? 0 : r.nextInt(100_000));
            versions.add(new Library.Version(new File(folder, WORDS[r.nextInt(WORDS.length)] + " " + v + ".bwproject"),
                  r.nextInt(1 << 20), saved, r.nextInt(3) == 0 ? 1 + r.nextInt(5) : 0,
                  r.nextInt(5) == 0 ? new File(folder, "x.artwork.png") : null, r.nextInt(6) == 0 ? r.nextInt(4) : 0,
                  r.nextInt(8) == 0 ? r.nextInt(3) : 0, r.nextInt(3) == 0 ? T0 - r.nextInt(60) * DAY : 0));
         }
         versions.sort(Comparator.comparingLong((Library.Version v) -> v.modified).reversed()
               .thenComparing(v -> v.file.getName(), String.CASE_INSENSITIVE_ORDER));
         Library.Project p = new Library.Project(folder, Collections.unmodifiableList(versions), null);
         p.colour = r.nextInt(4) == 0 ? 1 + r.nextInt(7) : 0;
         out.add(p);
      }
      return out;
   }

   static List<String> names(List<View.Shown> shown) {
      List<String> out = new ArrayList<>();
      for (View.Shown s : shown) {
         out.add(s.project.folder.getPath());
      }
      return out;
   }

   // ------------------------------------------------------------------ the list's logic

   static void view() {
      Random r = new Random(3);
      List<Library.Project> ps = made(r, 3000, "/lib");
      long now = T0 + DAY;
      Set<File> none = Set.of();

      for (boolean newest : new boolean[] {false, true}) {
         String mode = newest ? " (newest only)" : "";
         int[] counts = View.counts(ps, now);
         boolean same = true;
         for (View.Filter f : View.Filter.values()) {
            same &= View.shown(ps, f, 0, null, View.Sort.NAME, "", none, now, newest).size() == counts[f.ordinal()];
         }
         check(same, "each filter's count is what the list then shows" + mode);
         check(counts[View.Filter.ALL.ordinal()] == ps.size()
               && counts[View.Filter.WEEK.ordinal()] <= counts[View.Filter.MONTH.ordinal()]
               && counts[View.Filter.FIVE.ordinal()] <= counts[View.Filter.FOUR.ordinal()]
               && counts[View.Filter.FOUR.ordinal()] <= counts[View.Filter.THREE.ordinal()]
               && counts[View.Filter.THREE.ordinal()] <= counts[View.Filter.TWO.ordinal()]
               && counts[View.Filter.TWO.ordinal()] <= counts[View.Filter.ONE.ordinal()]
               && counts[View.Filter.FIVE.ordinal()] > 0 && counts[View.Filter.TWO.ordinal()] > counts[View.Filter.THREE.ordinal()]
               && counts[View.Filter.ONE.ordinal()] + counts[View.Filter.UNRATED.ordinal()] == ps.size(),
               "the counts fit each other (5 within 4 within 3 within 2 within 1; 1 and up plus Unrated is all)" + mode);
         for (View.Sort sort : View.Sort.values()) {
            Comparator<Library.Project> order = View.order(sort);
            int broken = 0;
            for (int i = 0; i < 20_000; i++) {
               Library.Project a = ps.get(r.nextInt(ps.size())), b = ps.get(r.nextInt(ps.size())), c = ps.get(r.nextInt(ps.size()));
               if (Integer.signum(order.compare(a, b)) != -Integer.signum(order.compare(b, a))) {
                  broken++;
               }
               if (order.compare(a, b) <= 0 && order.compare(b, c) <= 0 && order.compare(a, c) > 0) {
                  broken++;
               }
            }
            List<View.Shown> sorted = View.shown(ps, View.Filter.ALL, 0, null, sort, "", none, now, newest);
            int outOfOrder = 0;
            for (int i = 1; i < sorted.size(); i++) {
               if (order.compare(sorted.get(i - 1).project, sorted.get(i).project) > 0) {
                  outOfOrder++;
               }
            }
            check(broken == 0 && outOfOrder == 0 && sorted.size() == ps.size(),
                  "sort by " + sort.label + mode + ": a sound order, 3000 projects in it (" + broken + ", " + outOfOrder + ")");
         }
      }

      // newest only (dev.15) shows the same projects in the same order as without it, each as one folded row;
      // a search then finds a project by its own name or its newest version's, never by an older version's
      boolean alike = true;
      Set<File> third = new java.util.HashSet<>();
      for (int i = 0; i < ps.size(); i += 3) {
         third.add(ps.get(i).folder);                                   // a third unfolded: newest only folds them
      }
      for (View.Filter f : View.Filter.values()) {
         for (View.Sort sort : View.Sort.values()) {
            List<View.Shown> ticked = View.shown(ps, f, 0, null, sort, "", third, now, true);
            alike &= names(ticked).equals(names(View.shown(ps, f, 0, null, sort, "", third, now, false)))
                  && ticked.stream().allMatch(x -> x.versions == null);
            for (String q : new String[] {"techno", "dub 2", "夜"}) {
               String[] words = View.words(q);
               List<String> want = new ArrayList<>();
               for (View.Shown x : View.shown(ps, f, 0, null, sort, "", none, now, false)) {
                  if (View.matches(x.project.name, words) || View.matches(x.project.newest().name(), words)) {
                     want.add(x.project.folder.getPath());
                  }
               }
               alike &= names(View.shown(ps, f, 0, null, sort, q, third, now, true)).equals(want);
            }
         }
      }
      check(alike, "newest only shows the projects and the order it shows without it, all folded; a search by the"
            + " project's or its newest version's name (11 filters, 5 sorts, 3 searches)");

      // searches
      String[] odd = {"(.*[", "\\", "  ", "\t", "*", "a b c d e f g", "\u0000", "café", "CAFÉ", "🎵", "x".repeat(10_000)};
      boolean calm = true;
      for (String q : odd) {
         try {
            View.shown(ps, View.Filter.ALL, 0, null, View.Sort.NAME, q, none, now, false);
            View.shown(ps, View.Filter.ALL, 0, null, View.Sort.NAME, q, none, now, true);
         } catch (Throwable t) {
            calm = false;
         }
      }
      check(calm, "odd searches (brackets, backslash, tabs, 10000 letters) throw nothing");
      check(names(View.shown(ps, View.Filter.ALL, 0, null, View.Sort.NAME, "   ", none, now, false))
            .equals(names(View.shown(ps, View.Filter.ALL, 0, null, View.Sort.NAME, "", none, now, false))),
            "a search of spaces alone is no search");
      check(names(View.shown(ps, View.Filter.ALL, 0, null, View.Sort.NAME, "TECHNO Dub", none, now, false))
            .equals(names(View.shown(ps, View.Filter.ALL, 0, null, View.Sort.NAME, "dub  techno", none, now, false))),
            "a search minds neither capitals nor the words' order");
      check(!View.shown(ps, View.Filter.ALL, 0, null, View.Sort.NAME, "CAFÉ", none, now, false).isEmpty(),
            "a search finds accented names whatever the capitals");
      List<View.Shown> hits = View.shown(ps, View.Filter.ALL, 0, null, View.Sort.NAME, "final 3", none, now, false);
      boolean right = true;
      for (View.Shown s : hits) {
         if (s.versions != null && !View.matches(s.project.name, View.words("final 3"))) {
            for (Library.Version v : s.versions) {
               right &= View.matches(v.name(), View.words("final 3"));
            }
         }
      }
      check(right && !hits.isEmpty(), "found by version name: only the versions that match are shown");

      // folding, colours, folders
      Library.Project open = ps.get(7);
      List<View.Shown> withOpen = View.shown(ps, View.Filter.ALL, 0, null, View.Sort.NAME, "", Set.of(open.folder), now, false);
      int unfolded = 0;
      for (View.Shown s : withOpen) {
         if (s.versions != null) {
            unfolded++;
            check(s.project == open && s.versions == open.versions, "the unfolded project shows all its versions");
         }
      }
      check(unfolded == 1, "one project unfolded, the others folded");
      int byColour = 0;
      for (int c = 1; c <= 7; c++) {
         byColour += View.shown(ps, View.Filter.ALL, c, null, View.Sort.NAME, "", none, now, false).size();
      }
      int coloured = 0;
      for (Library.Project p : ps) {
         coloured += p.colour > 0 ? 1 : 0;
      }
      check(byColour == coloured, "the seven colour filters together show every coloured project once");
      int inSub = View.shown(ps, View.Filter.ALL, 0, new File("/lib/sub"), View.Sort.NAME, "", none, now, false).size();
      check(inSub == View.countIn(ps, new File("/lib/sub")) && inSub > 0 && inSub < ps.size()
            && View.countIn(ps, new File("/lib")) == ps.size() && View.countIn(ps, new File("/li")) == 0,
            "a folder's count is what its filter shows; a folder named like the start of another isn't it");
      check(View.under(new File("/a/Projects2/x"), new File("/a/Projects2")) && !View.under(new File("/a/Projects2/x"), new File("/a/Projects"))
            && View.under(new File("/a/b"), new File("/a/b")) && !View.under(new File("/a"), new File("/a/b"))
            && !View.under(null, new File("/a")) && !View.under(new File("/a"), null) && View.under(new File("/a"), new File("/")),
            "inside a folder: Projects2 is not inside Projects");
      List<Library.Project> before = new ArrayList<>(ps);
      View.shown(ps, View.Filter.ALL, 0, null, View.Sort.STARS, "", none, now, false);
      check(before.equals(ps), "sorting the list leaves the library's own order alone");
      check(View.shown(new ArrayList<>(), View.Filter.ALL, 0, null, View.Sort.NAME, "x", none, now, true).isEmpty()
            && View.counts(new ArrayList<>(), now)[0] == 0, "an empty library: an empty list");

      // the week's and the month's edges
      Library.Version edge = new Library.Version(new File("/e/e.bwproject"), 1, now - 7 * DAY, 0, null, 0, 0, 0);
      Library.Version inside = new Library.Version(new File("/f/f.bwproject"), 1, now - 7 * DAY + 1, 0, null, 0, 0, 0);
      Library.Version ahead = new Library.Version(new File("/g/g.bwproject"), 1, now + 400 * DAY, 0, null, 0, 0, 0);
      check(!View.Filter.WEEK.test(new Library.Project(new File("/e"), List.of(edge), null), now)
            && View.Filter.WEEK.test(new Library.Project(new File("/f"), List.of(inside), null), now)
            && View.Filter.MONTH.test(new Library.Project(new File("/e"), List.of(edge), null), now)
            && View.Filter.WEEK.test(new Library.Project(new File("/g"), List.of(ahead), null), now),
            "opened this week: under seven days ago (a date in the future counts as now)");
   }

   // ------------------------------------------------------------------ odd files and folders

   static void files() throws Exception {
      Path root = temp("pbstress");
      Path lib = Library.testDir;

      // ratings and tasks, as they may be found
      String[][] ratings = {{"5", "5"}, {" 3 \n", "3"}, {"﻿4\r\n", "4"}, {"0", "0"}, {"6", "0"}, {"-1", "0"}, {"abc", "0"},
            {"", "0"}, {"4.5", "0"}, {"1\n2", "0"}, {"٥", "5"}, {"5" + " ".repeat(80), "5"}};
      for (int i = 0; i < ratings.length; i++) {
         touch(root.resolve("Rated/r" + i + ".bwproject"), "x", T0 + i);
         touch(root.resolve("Rated/r" + i + ".rating.txt"), ratings[i][0], T0);
      }
      touch(root.resolve("Tasks/t.bwproject"), "x", T0);
      touch(root.resolve("Tasks/t.tasks.txt"), "﻿- [ ] one\r\n- [x] done\r\n- [X] done\r\n\r\n   \r\n- [!] pinned\r\nplain\r\n", T0);
      // names
      touch(root.resolve("Caps/Mix.BWPROJECT"), "x", T0);
      touch(root.resolve("Caps/mix.RATING.TXT"), "4", T0);
      touch(root.resolve("Caps/MIX.Artwork.JPEG"), "x", T0);
      touch(root.resolve("Caps/master-recordings/mix - 2026-12-01.WAV"), "x", T0);
      touch(root.resolve("Caps/Master-Recordings/note.txt"), "x", T0);
      touch(root.resolve("Hidden/._ghost.bwproject"), "x", T0);
      touch(root.resolve("Hidden/.dot.bwproject"), "x", T0);
      touch(root.resolve("Hidden/real.bwproject"), "", T0);
      touch(root.resolve("Hidden/not a project.bwproject.txt"), "x", T0);
      touch(root.resolve("Hidden/bwproject"), "x", T0);
      touch(root.resolve("Hidden/Auto-Backups/b.bwproject"), "x", T0);
      touch(root.resolve("Hidden/My.BWTemplate/t.bwproject"), "x", T0);
      String long1 = "n".repeat(200);
      String odd = "Café – 夜 🎵 \"quoted\" back\\slash";
      touch(root.resolve("Names/" + long1 + ".bwproject"), "x", T0);
      touch(root.resolve("Names/" + odd + ".bwproject"), "x", T0 + 5);
      touch(root.resolve("Names/" + odd + ".rating.txt"), "2", T0);
      // a project's own samples and plug-in data are not walked; such a folder elsewhere is
      touch(root.resolve("Own/own.bwproject"), "x", T0);
      touch(root.resolve("Own/samples/inner/inner.bwproject"), "x", T0);
      touch(root.resolve("Own/Plugin-States/p.bwproject"), "x", T0);
      touch(root.resolve("Own/bounce/b.bwproject"), "x", T0);
      touch(root.resolve("Own/recordings/r.bwproject"), "x", T0);
      touch(root.resolve("Own/master-recordings/own - take 1.wav"), "x", T0);
      touch(root.resolve("Own/other/kept.bwproject"), "x", T0);
      touch(root.resolve("Samples/Pack/pack.bwproject"), "x", T0);
      touch(root.resolve("Recordings/live.bwproject"), "x", T0);
      touch(root.resolve("Recordings/samples/s.wav"), "x", T0);
      // depth: a version 12 folders down is found, 13 not
      Path deep = root;
      for (int i = 1; i <= 11; i++) {
         deep = deep.resolve("d" + i);
      }
      touch(deep.resolve("twelve.bwproject"), "x", T0);
      touch(deep.resolve("d12/thirteen.bwproject"), "x", T0);
      // links: a loop, a link to a folder outside, a link to a version
      Path outside = temp("pbstressout");
      touch(outside.resolve("Out/out.bwproject"), "x", T0);
      touch(root.resolve("Loop/loop.bwproject"), "x", T0);
      boolean links = true;
      try {
         Files.createSymbolicLink(root.resolve("Loop/again"), root.resolve("Loop"));
         Files.createSymbolicLink(root.resolve("Loop/up"), root);
         Files.createSymbolicLink(root.resolve("Linked"), outside.resolve("Out"));
         Files.createSymbolicLink(root.resolve("Loop/link.bwproject"), outside.resolve("Out/out.bwproject"));
         Files.createSymbolicLink(root.resolve("Loop/dead.bwproject"), outside.resolve("nothing"));
      } catch (Throwable t) {
         links = false;
      }
      // a folder that may not be read
      touch(root.resolve("Locked/in/locked.bwproject"), "x", T0);
      boolean locked = true;
      try {
         Files.setPosixFilePermissions(root.resolve("Locked/in"), PosixFilePermissions.fromString("---------"));
      } catch (Throwable t) {
         locked = false;
      }

      long t = System.nanoTime();
      List<Library.Project> ps = Library.scan(List.of(root.toFile()), n -> { });
      double took = (System.nanoTime() - t) / 1e6;
      Map<String, Library.Project> by = new java.util.HashMap<>();
      for (Library.Project p : ps) {
         by.put(p.name, p);
      }
      Library.Project rated = by.get("Rated");
      boolean stars = rated != null && rated.versions.size() == ratings.length;
      StringBuilder got = new StringBuilder();
      if (stars) {
         for (Library.Version v : rated.versions) {
            int i = Integer.parseInt(v.name().substring(1));
            stars &= v.stars == Integer.parseInt(ratings[i][1]);
            got.append(i).append('=').append(v.stars).append(' ');
         }
      }
      check(stars, "rating files: 1 to 5 read (spaces, a BOM, other digits), anything else is no stars: " + got);
      check(by.get("Tasks") != null && by.get("Tasks").tasks() == 3, "tasks with Windows line ends and a BOM: 3 open ("
            + (by.get("Tasks") == null ? "none" : by.get("Tasks").tasks()) + ")");
      Library.Project caps = by.get("Caps");
      check(caps != null && caps.versions.size() == 1 && caps.newest().name().equals("Mix") && caps.newest().stars == 4
            && caps.newest().artwork != null && caps.newest().takes == 1,
            "capitals in file names (.BWPROJECT, .RATING.TXT, .Artwork.JPEG, .WAV) all still found");
      Library.Project hidden = by.get("Hidden");
      check(hidden != null && hidden.versions.size() == 1 && hidden.newest().name().equals("real") && hidden.newest().size == 0
            && !by.containsKey("Auto-Backups") && !by.containsKey("My.BWTemplate"),
            "hidden and ._ files, backups (any capitals) and templates passed by; an empty project file is listed");
      Library.Project named = by.get("Names");
      check(named != null && named.versions.size() == 2 && named.newest().name().equals(odd) && named.newest().stars == 2
            && named.versions.get(1).name().equals(long1), "a 200 letter name and one with accents, quotes and a backslash");
      List<Library.Project> back = Library.fromJson(Library.toJson(ps, List.of(root.toFile())), Map.of());
      check(Library.fingerprint(back) == Library.fingerprint(ps), "all of it through projects.json and back: the same library");
      check(by.containsKey("d11") && !by.containsKey("d12"), "12 folders down is found, deeper is not walked");
      check(by.containsKey("Own") && by.get("Own").takes() == 1 && by.containsKey("other") && !by.containsKey("inner")
            && !by.containsKey("Plugin-States") && !by.containsKey("bounce") && !by.containsKey("recordings"),
            "a project's own samples, plugin-states, bounce and recordings folders are not walked; its recordings are counted");
      check(by.containsKey("Pack") && by.containsKey("Recordings"),
            "a folder merely named Samples or Recordings (no project beside it) is walked as any other");
      if (links) {
         Library.Project loop = by.get("Loop");
         check(loop != null && loop.versions.size() == 1 && !by.containsKey("Linked") && !by.containsKey("Out") && took < 5000,
               "links: a loop ends, linked folders and versions are not followed (" + Math.round(took) + " ms)");
         // dev.26: a listed folder that is itself a link (it scanned as empty: the walk took the link for a file)
         Path linkRoot = outside.resolve("LinkToRoot");
         Files.createSymbolicLink(linkRoot, root);
         List<Library.Project> viaLink = Library.scan(List.of(linkRoot.toFile()), n -> { });
         Library.Project ratedL = viaLink.stream().filter(p -> p.name.equals("Rated")).findFirst().orElse(null);
         check(viaLink.size() == ps.size() && ratedL != null && ratedL.folder.equals(linkRoot.resolve("Rated").toFile())
               && ratedL.versions.size() == ratings.length && ratedL.versions.stream().anyMatch(v -> v.stars == 5),
               "a listed folder that is a link is scanned (" + viaLink.size() + " projects of " + ps.size()
                     + "), its projects named under the link");
         List<Library.Project> linkToo = Library.scan(List.of(root.toFile(), linkRoot.toFile()), n -> { });
         check(linkToo.size() == ps.size(), "a folder and a link to it, both listed: walked once (" + linkToo.size() + ")");
      }
      if (locked) {
         check(!by.containsKey("in") && ps.size() >= 6, "a folder that may not be read is passed by, the rest scanned");
         Files.setPosixFilePermissions(root.resolve("Locked/in"), PosixFilePermissions.fromString("rwxr-xr-x"));
      }

      // dev.26: a folder turned off inside a scanned one is passed by; a scanned one inside that is still walked
      List<Library.Project> full = Library.scan(List.of(root.toFile()), n -> { });
      File own = root.resolve("Own").toFile();
      File kept = root.resolve("Own/other").toFile();
      List<Library.Project> less = Library.scan(List.of(root.toFile()), List.of(own), n -> { });
      Set<String> without = new HashSet<>();
      less.forEach(p -> without.add(p.name));
      check(less.size() == full.size() - 2 && !without.contains("Own") && !without.contains("other") && without.contains("Rated"),
            "a folder turned off inside a scanned folder: its projects are left out (" + less.size() + " of " + full.size() + ")");
      for (List<File> order : List.of(List.of(root.toFile(), kept), List.of(kept, root.toFile()))) {
         List<Library.Project> some = Library.scan(order, List.of(own), n -> { });
         Library.Project other = some.stream().filter(p -> p.name.equals("other")).findFirst().orElse(null);
         check(some.size() == full.size() - 1 && other != null && other.versions.size() == 1
               && some.stream().noneMatch(p -> p.name.equals("Own")),
               "a scanned folder inside one turned off, inside a scanned one: walked on its own, once (" + some.size() + ")");
      }
      check(Library.scan(List.of(root.resolve("Tasks").toFile()), List.of(root.toFile()), n -> { }).size() == 1
            && Library.scan(List.of(root.toFile()), Arrays.asList((File) null, new File("/no/such")), n -> { }).size() == full.size()
            && Library.scan(List.of(root.toFile()), null, n -> { }).size() == full.size(),
            "a scanned folder under one turned off; folders turned off that aren't there or are null: all as before");

      // folders to scan that aren't right
      boolean calm = true;
      int doubled = -1;
      try {
         Library.scan(new ArrayList<>(), n -> { });
         Library.scan(Arrays.asList((File) null, new File("/no/such/folder"), root.resolve("Tasks/t.bwproject").toFile()), n -> { });
         List<Library.Project> twice = Library.scan(Arrays.asList(root.toFile(), root.toFile(), new File(root.toFile(), "."),
               new File(root + File.separator)), n -> { });
         doubled = twice.stream().filter(p -> p.name.equals("Rated")).findFirst().orElseThrow().versions.size();
      } catch (Throwable th) {
         calm = false;
      }
      check(calm, "no folders, a missing one, a file given as a folder: nothing thrown");
      check(doubled == ratings.length, "the same folder listed several times is walked once (" + doubled + " versions, "
            + ratings.length + " there)");

      // the library's own files, damaged
      Files.writeString(lib.resolve("folders.txt"), "﻿# note\r\n" + root + "  \r\n" + root + "\r\n\r\n#off\t" + outside + "\r\n#off"
            + outside + "\r\n#off \t \r\n");
      List<Library.Folder> fl = Library.folderList();
      check(fl.size() == 2 && fl.get(0).on() && fl.get(0).path().equals(root.toFile()) && !fl.get(1).on()
            && fl.get(1).path().equals(outside.toFile()), "folders.txt with Windows line ends, a BOM, a doubled line: " + fl);
      Files.writeString(lib.resolve("opened.tsv"), "no tab\n\t5\n/a/b.bwproject\tnot a number\n/a/b.bwproject\t100\n"
            + "/a/b.bwproject\t50\n/a/tab\tin name.bwproject\t70\n/a/c.bwproject\t 80 \n\n");
      Map<String, Long> opened = Library.opened();
      check(opened.size() == 3 && opened.get("/a/b.bwproject") == 100 && opened.get("/a/c.bwproject") == 80,
            "opened.tsv with damaged lines: the good ones read, the latest time kept: " + opened);
      Library.recordOpen("/a/with\ttab.bwproject", 1);
      Library.recordOpen("/a/with\nline.bwproject", 1);
      Library.recordOpen(null, 1);
      Library.recordOpen(root.resolve("Tasks/t.bwproject").toString(), T0 + 99 * DAY);
      check(Library.opened().size() == 4, "an opening noted; names that would break the file are left out");
      Files.writeString(lib.resolve("colours.tsv"), "# note\nno tab\n/x\tPink\n/y\t blue \n/z\t\n\tRed\n" + root.resolve("Tasks") + "\tGREEN\n");
      Map<String, Integer> colours = Library.colours();
      check(colours.size() == 2 && colours.get("/y") == 5 && colours.get(root.resolve("Tasks").toString()) == 4,
            "colours.tsv with damaged lines and unknown colours: " + colours);
      Library.setColour(new File("/bad\tname"), 3);
      Library.setColour(null, 3);
      Library.setColour(new File("/y"), 99);
      check(Library.colours().size() == 1, "a colour that isn't one takes the colour off; odd names are left out");

      // dev.26: a library file that can't be read is never written back as if it had been empty
      Library.setColour(new File("/k1"), 1);
      Library.setColour(new File("/k2"), 2);
      Path cfile = lib.resolve("colours.tsv");
      byte[] cBefore = Files.readAllBytes(cfile);
      Map<String, Integer> cKnown = Library.colours();
      Path ffile = lib.resolve("folders.txt");
      byte[] fBefore = Files.readAllBytes(ffile);
      List<Library.Folder> fKnown = Library.folderList();
      boolean shut;
      try {
         Files.setPosixFilePermissions(cfile, PosixFilePermissions.fromString("---------"));
         Files.setPosixFilePermissions(ffile, PosixFilePermissions.fromString("---------"));
         shut = !Files.isReadable(cfile) && !Files.isReadable(ffile);
      } catch (Throwable th) {
         shut = false;
      }
      if (shut) {
         Library.setColour(new File("/k3"), 3);
         Library.setColour(new File("/k1"), 0);
         Map<String, Integer> cMeanwhile = Library.colours();
         boolean added = Library.addFolder(new File("/new/one"));
         Library.turn(root.toFile(), false);
         Library.removeFolder(root.toFile());
         List<Library.Folder> fMeanwhile = Library.folderList();
         Files.setPosixFilePermissions(cfile, PosixFilePermissions.fromString("rw-r--r--"));
         Files.setPosixFilePermissions(ffile, PosixFilePermissions.fromString("rw-r--r--"));
         check(Arrays.equals(cBefore, Files.readAllBytes(cfile)) && cMeanwhile.equals(cKnown) && cKnown.size() == 3,
               "colours.tsv that can't be read: not written over by the next colour, the colours last read stay " + cMeanwhile);
         check(!added && Arrays.equals(fBefore, Files.readAllBytes(ffile)) && fMeanwhile.equals(fKnown) && fKnown.size() == 2,
               "folders.txt that can't be read: not written over by add, tick or remove, the folders last read stay");
         Library.setColour(new File("/k3"), 3);
         check(Library.colours().size() == 4, "readable again: the next colour is saved with the others");
      } else {
         Files.setPosixFilePermissions(cfile, PosixFilePermissions.fromString("rw-r--r--"));
         Files.setPosixFilePermissions(ffile, PosixFilePermissions.fromString("rw-r--r--"));
      }
      byte[] head = "# caf\u00e9\n/latin/caf\u00e9 projects\n".getBytes(StandardCharsets.ISO_8859_1);   // not UTF-8
      byte[] tail = (root + "\n").getBytes(StandardCharsets.UTF_8);
      byte[] mixed = Arrays.copyOf(head, head.length + tail.length);
      System.arraycopy(tail, 0, mixed, head.length, tail.length);
      Files.write(ffile, mixed);
      List<Library.Folder> latin = Library.folderList();
      check(latin.size() == 2 && latin.get(1).path().equals(root.toFile()),
            "folders.txt saved in another encoding: its other folders are still read " + latin);
      Files.write(ffile, fBefore);

      // projects.json: written once, not again for the same, again for a change; a damaged one read as none
      Library.turn(outside.toFile(), false);
      List<Library.Project> first = Library.scan(Library.folders(), n -> { });
      Library.Project tasks = first.stream().filter(p -> p.name.equals("Tasks")).findFirst().orElseThrow();
      check(tasks.newest().opened == T0 + 99 * DAY && tasks.colour == 4, "the scan joins the opening and the colour to the project");
      Path json = lib.resolve("projects.json");
      long stamp1 = Files.getLastModifiedTime(json).toMillis();
      byte[] text1 = Files.readAllBytes(json);
      Thread.sleep(1100);
      Library.scan(Library.folders(), n -> { });
      check(Files.getLastModifiedTime(json).toMillis() == stamp1 && Arrays.equals(text1, Files.readAllBytes(json)),
            "a scan that finds the same writes nothing");
      touch(root.resolve("Tasks/t.rating.txt"), "5", T0);
      Library.scan(Library.folders(), n -> { });
      check(!Arrays.equals(text1, Files.readAllBytes(json)), "a new rating: projects.json written again");
      List<Library.Project> loaded = Library.load();
      check(loaded.size() == first.size() && loaded.stream().anyMatch(p -> p.name.equals("Tasks") && p.stars() == 5 && p.colour == 4),
            "the library read back at the next start: the same projects, stars and colours");
      String whole = Files.readString(json);
      for (String damaged : new String[] {"", "{", whole.substring(0, whole.length() / 2), "null", "[1,2]", "\u0000\u0000\u0000", "{\"projects\": 5}"}) {
         Files.writeString(json, damaged);
         List<Library.Project> none;
         try {
            none = Library.load();
         } catch (Throwable th) {
            none = null;
         }
         check(none != null && none.isEmpty(), "a damaged projects.json (" + damaged.length() + " chars) is read as no library, nothing thrown");
      }
      Library.scan(Library.folders(), n -> { });
      check(Library.load().size() == first.size(), "the next scan writes a good projects.json over the damaged one");
      Files.delete(json);
      Files.writeString(lib.resolve("versions.tsv"), "# old\n/o/a.bwproject\t10\t2000\n/o/b.bwproject\t10\tx\nshort\n/q/c.bwproject\t1\t3000\textra\n");
      List<Library.Project> old = Library.load();
      check(old.size() == 2 && old.get(0).name.equals("q"), "the first build's versions.tsv is still read, damaged lines left out");
      try (var list = Files.list(lib)) {
         check(list.noneMatch(p -> p.getFileName().toString().endsWith(".writing")), "no half-written files left in the library folder");
      }
      Files.deleteIfExists(lib.resolve("versions.tsv"));

      // artwork for every version: nothing to share, a source that went missing
      check(Library.shareArtwork(by.get("Tasks")) == null, "no artwork to share: nothing written");
      Library.Project gone = new Library.Project(root.resolve("Tasks").toFile(), List.of(new Library.Version(
            root.resolve("Tasks/t.bwproject").toFile(), 1, T0, 0, root.resolve("Tasks/missing.artwork.png").toFile(), 0, 0, 0)), null);
      check(Library.shareArtwork(gone) == null, "artwork deleted since the scan: nothing written, nothing thrown");
   }

   // ------------------------------------------------------------------ several threads at once

   static void together() throws Exception {
      Path root = temp("pbtogether");
      for (int i = 0; i < 40; i++) {
         for (int v = 0; v < 3; v++) {
            touch(root.resolve("P" + i + "/p" + i + " v" + v + ".bwproject"), "x", T0 + i * 1000L + v);
         }
         touch(root.resolve("P" + i + "/p" + i + " v0.rating.txt"), String.valueOf(1 + i % 5), T0);
      }
      Path lib = Library.testDir;
      Files.writeString(lib.resolve("folders.txt"), root + "\n");
      Files.deleteIfExists(lib.resolve("opened.tsv"));
      ConcurrentLinkedQueue<Throwable> thrown = new ConcurrentLinkedQueue<>();
      ConcurrentLinkedQueue<String> wrong = new ConcurrentLinkedQueue<>();
      int threads = 8;
      CountDownLatch go = new CountDownLatch(1);
      List<Thread> all = new ArrayList<>();
      for (int n = 0; n < threads; n++) {
         int me = n;
         Thread th = new Thread(() -> {
            Random r = new Random(me);
            try {
               go.await();
               for (int i = 0; i < 60; i++) {
                  switch (r.nextInt(7)) {
                     case 0, 1 -> {
                        List<Library.Project> got = Library.scan(Library.folders(), k -> { });
                        if (!got.isEmpty() && got.size() != 40) {
                           wrong.add("a scan found " + got.size() + " projects");
                        }
                     }
                     case 2 -> Library.setColour(root.resolve("P" + r.nextInt(40)).toFile(), r.nextInt(8));
                     case 3 -> Library.recordOpen(root.resolve("P" + r.nextInt(40) + "/x.bwproject").toString(), T0 + i);
                     case 4 -> Library.turn(root.toFile(), true);
                     case 5 -> {
                        List<Library.Project> got = Library.load();
                        if (!got.isEmpty() && got.size() != 40) {
                           wrong.add("the library read with " + got.size() + " projects");
                        }
                     }
                     default -> Files.writeString(root.resolve("P" + r.nextInt(40) + "/p v0.rating.txt"), String.valueOf(r.nextInt(6)));
                  }
               }
            } catch (Throwable t) {
               thrown.add(t);
            }
         }, "stress " + n);
         all.add(th);
         th.start();
      }
      go.countDown();
      boolean ended = true;
      for (Thread th : all) {
         th.join(60_000);
         ended &= !th.isAlive();
      }
      check(ended, "8 threads scanning, colouring, noting openings and reading at once: all ended (no deadlock)");
      check(thrown.isEmpty(), "... nothing thrown" + (thrown.isEmpty() ? "" : ": " + thrown.peek()));
      check(wrong.isEmpty(), "... every scan and every read whole" + (wrong.isEmpty() ? "" : ": " + wrong.peek()));
      boolean good;
      try {
         good = Library.fromJson(Files.readString(lib.resolve("projects.json")), Map.of()).size() == 40
               && Library.folderList().size() == 1 && Library.colours().size() <= 40;
      } catch (Throwable t) {
         good = false;
      }
      check(good, "... and the library's files are whole afterwards");
      long lines = Files.readAllLines(lib.resolve("opened.tsv")).stream().filter(l -> l.matches("/.*\\.bwproject\t\\d+")).count();
      check(lines == Files.readAllLines(lib.resolve("opened.tsv")).size() && lines > 0, "... each opening on a line of its own (" + lines + ")");
      try (var list = Files.list(lib)) {
         check(list.noneMatch(p -> p.getFileName().toString().endsWith(".writing")), "... no half-written files left");
      }
   }

   // ------------------------------------------------------------------ artwork

   static BufferedImage picture(int w, int h, int type) {
      BufferedImage image = new BufferedImage(w, h, type);
      java.awt.Graphics2D g = image.createGraphics();
      g.setColor(java.awt.Color.ORANGE);
      g.fillRect(0, 0, w, h);
      g.setColor(java.awt.Color.BLUE);
      g.fillOval(w / 4, h / 4, Math.max(1, w / 2), Math.max(1, h / 2));
      g.dispose();
      return image;
   }

   /** A PNG that only says its size: a header and nothing after it. */
   static byte[] headerOnly(int w, int h) throws Exception {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      DataOutputStream out = new DataOutputStream(bytes);
      out.write(new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
      ByteArrayOutputStream chunk = new ByteArrayOutputStream();
      DataOutputStream c = new DataOutputStream(chunk);
      c.writeBytes("IHDR");
      c.writeInt(w);
      c.writeInt(h);
      c.write(new byte[] {8, 6, 0, 0, 0});
      CRC32 crc = new CRC32();
      crc.update(chunk.toByteArray());
      out.writeInt(13);
      out.write(chunk.toByteArray());
      out.writeInt((int) crc.getValue());
      return bytes.toByteArray();
   }

   static void artwork() throws Exception {
      Path dir = temp("pbart");
      int[][] sizes = {{1, 1}, {2, 3}, {63, 63}, {64, 64}, {65, 65}, {127, 127}, {128, 128}, {129, 200}, {10, 3000}, {3000, 10},
            {1024, 1024}, {3000, 3000}};
      boolean all = true;
      StringBuilder odd = new StringBuilder();
      for (int[] s : sizes) {
         File f = dir.resolve(s[0] + "x" + s[1] + ".png").toFile();
         ImageIO.write(picture(s[0], s[1], BufferedImage.TYPE_INT_ARGB), "png", f);
         BufferedImage small = Thumbs.load(f);
         if (small == null || small.getWidth() != Thumbs.PX || small.getHeight() != Thumbs.PX) {
            all = false;
            odd.append(f.getName()).append(' ');
         }
      }
      check(all, "pictures from 1 x 1 to 3000 x 3000, tall and wide: each a 64 x 64 thumbnail " + odd);
      int[] kinds = {BufferedImage.TYPE_INT_RGB, BufferedImage.TYPE_BYTE_GRAY, BufferedImage.TYPE_USHORT_GRAY,
            BufferedImage.TYPE_BYTE_INDEXED, BufferedImage.TYPE_BYTE_BINARY, BufferedImage.TYPE_4BYTE_ABGR, BufferedImage.TYPE_3BYTE_BGR};
      all = true;
      for (int kind : kinds) {
         File f = dir.resolve("kind" + kind + ".png").toFile();
         ImageIO.write(picture(300, 200, kind), "png", f);
         BufferedImage small = Thumbs.load(f);
         all &= small != null && small.getWidth() == Thumbs.PX && (small.getRGB(32, 32) & 0xFFFFFF) != 0xFFFFFF;
      }
      check(all, "grey, 16 bit, indexed, black-and-white and see-through PNGs all read");
      File photo = dir.resolve("photo.jpg").toFile();
      ImageIO.write(picture(6000, 4000, BufferedImage.TYPE_INT_RGB), "jpg", photo);
      Runtime rt = Runtime.getRuntime();
      System.gc();
      long usedBefore = rt.totalMemory() - rt.freeMemory();
      long t = System.nanoTime();
      BufferedImage small = Thumbs.load(photo);
      double ms = (System.nanoTime() - t) / 1e6;
      long usedAfter = rt.totalMemory() - rt.freeMemory();
      check(small != null && small.getWidth() == Thumbs.PX, "a 6000 x 4000 photo: a thumbnail in " + Math.round(ms) + " ms");
      time("thumbnail of a 6000 x 4000 JPEG (memory in use grew by " + Math.max(0, (usedAfter - usedBefore) >> 20) + " MB)", ms);
      File big = dir.resolve("big.png").toFile();
      ImageIO.write(picture(12000, 12000, BufferedImage.TYPE_BYTE_BINARY), "png", big);
      t = System.nanoTime();
      small = Thumbs.load(big);
      time("thumbnail of a 12000 x 12000 PNG (" + (big.length() >> 10) + " KB on disk)", (System.nanoTime() - t) / 1e6);
      check(small != null, "a 144 million pixel PNG (a small file) is read small, not whole");
      // dev.26: a long thin picture's short side asked for every pixel, so all of it was read
      File strip = dir.resolve("strip.png").toFile();
      ImageIO.write(picture(300, 40000, BufferedImage.TYPE_BYTE_BINARY), "png", strip);
      BufferedImage part = Thumbs.read(strip);
      small = Thumbs.load(strip);
      check(part != null && part.getWidth() == part.getHeight() && part.getWidth() <= 300 && small != null
            && small.getWidth() == Thumbs.PX && small.getHeight() == Thumbs.PX,
            "a long thin picture (300 x 40000): only its middle square is read ("
                  + (part == null ? "nothing" : part.getWidth() + " x " + part.getHeight()) + ")");
      File wide = dir.resolve("wide.jpg").toFile();
      ImageIO.write(picture(9000, 600, BufferedImage.TYPE_INT_RGB), "jpg", wide);
      part = Thumbs.read(wide);
      check(part != null && part.getWidth() == part.getHeight() && part.getWidth() >= Thumbs.PX * 4 - 1 && Thumbs.load(wide) != null,
            "a wide JPEG (9000 x 600): its middle square, read small (" + (part == null ? "nothing" : part.getWidth() + " x "
                  + part.getHeight()) + ")");

      byte[] good = Files.readAllBytes(dir.resolve("1024x1024.png"));
      byte[] jpeg = Files.readAllBytes(photo.toPath());
      Map<String, byte[]> broken = new java.util.LinkedHashMap<>();
      broken.put("empty.png", new byte[0]);
      broken.put("text.png", "not an image at all".getBytes(StandardCharsets.UTF_8));
      broken.put("half.png", Arrays.copyOf(good, good.length / 2));
      broken.put("start.png", Arrays.copyOf(good, 40));
      broken.put("half.jpg", Arrays.copyOf(jpeg, jpeg.length / 2));
      broken.put("start.jpg", Arrays.copyOf(jpeg, 3));
      broken.put("huge.png", headerOnly(20000, 20000));
      broken.put("large-empty.png", headerOnly(12000, 12000));
      broken.put("zero.png", headerOnly(0, 0));
      broken.put("minus.png", headerOnly(-5, 100));
      byte[] noise = new byte[4096];
      new Random(5).nextBytes(noise);
      broken.put("noise.jpg", noise);
      byte[] flipped = good.clone();
      Random r = new Random(6);
      for (int i = 0; i < 200; i++) {
         flipped[60 + r.nextInt(flipped.length - 60)] ^= (byte) (1 << r.nextInt(8));
      }
      broken.put("flipped.png", flipped);
      int thrown = 0;
      StringBuilder read = new StringBuilder();
      for (Map.Entry<String, byte[]> e : broken.entrySet()) {
         File f = dir.resolve(e.getKey()).toFile();
         Files.write(f.toPath(), e.getValue());
         try {
            BufferedImage got = Thumbs.load(f);
            if (got != null) {
               read.append(e.getKey()).append(' ');
               if (got.getWidth() != Thumbs.PX) {
                  thrown++;
               }
            }
         } catch (Throwable th) {
            thrown++;
         }
      }
      check(thrown == 0, "12 broken pictures (empty, cut off, text, noise, a header claiming 20000 x 20000): none throws"
            + (read.length() == 0 ? "" : "; still shown: " + read));
      boolean calm = true;
      try {
         calm = Thumbs.load(dir.resolve("none.png").toFile()) == null && Thumbs.load(dir.toFile()) == null;
      } catch (Throwable th) {
         calm = false;
      }
      check(calm, "a picture that is gone, or is a folder: no thumbnail, nothing thrown");
      time("thumbnail of a 1024 x 1024 PNG", median(9, () -> Thumbs.load(dir.resolve("1024x1024.png").toFile())));
      time("thumbnail of a 3000 x 3000 PNG", median(5, () -> Thumbs.load(dir.resolve("3000x3000.png").toFile())));
   }

   // ------------------------------------------------------------------ how long things take

   static void timing(Path real) throws Exception {
      Random r = new Random(9);
      List<Library.Project> ps = made(r, 3000, "/lib");
      long now = T0 + DAY;
      int versions = 0;
      for (Library.Project p : ps) {
         versions += p.versions.size();
      }
      String size = " (3000 projects, " + versions + " versions)";
      Set<File> none = Set.of();
      for (int warm = 0; warm < 30; warm++) {
         View.shown(ps, View.Filter.ALL, 0, null, View.Sort.OPENED, "tech", none, now, false);
         View.counts(ps, now);
         Library.fingerprint(ps);
      }
      for (View.Sort sort : View.Sort.values()) {
         time("list by " + sort.label + size, median(21, () -> View.shown(ps, View.Filter.ALL, 0, null, sort, "", none, now, false)));
      }
      time("list for a search" + size, median(21, () -> View.shown(ps, View.Filter.ALL, 0, null, View.Sort.OPENED, "dub 3", none, now, false)));
      time("the filters' counts" + size, median(21, () -> View.counts(ps, now)));
      time("fingerprint" + size, median(21, () -> Library.fingerprint(ps)));
      String[] json = new String[1];
      time("projects.json made" + size, median(9, () -> json[0] = Library.toJson(ps, List.of(new File("/lib")))));
      time("projects.json read (" + (json[0].length() >> 10) + " KB)", median(9, () -> Library.fromJson(json[0], Map.of())));

      // a made-up projects folder on the disk: 2000 projects, their versions, ratings, tasks, samples
      Path root = temp("pbtiming");
      int made = 0, other = 0;
      for (int i = 0; i < 2000; i++) {
         Path folder = root.resolve((i % 10 == 0 ? "Group " + (i % 7) + "/" : "") + "Project " + i);
         Files.createDirectories(folder.resolve("samples"));
         int n = 1 + r.nextInt(8);
         for (int v = 0; v < n; v++) {
            Path file = folder.resolve("project " + i + " v" + v + ".bwproject");
            Files.write(file, new byte[] {1});
            file.toFile().setLastModified(T0 - r.nextInt(1000) * 60_000L);
            made++;
            if (r.nextInt(2) == 0) {
               Files.writeString(folder.resolve("project " + i + " v" + v + ".rating.txt"), String.valueOf(1 + r.nextInt(5)));
            }
            if (r.nextInt(5) == 0) {
               Files.writeString(folder.resolve("project " + i + " v" + v + ".tasks.txt"), "- [ ] a\n- [x] b\n- [ ] c\n");
            }
            if (r.nextInt(4) == 0) {
               Files.write(folder.resolve("project " + i + " v" + v + ".artwork.png"), new byte[] {1});
            }
         }
         for (int s = 0; s < 20; s++) {
            Files.write(folder.resolve("samples/sample " + s + (s % 2 == 0 ? ".wav" : ".flac")), new byte[] {1});
            other++;
         }
      }
      Files.writeString(Library.testDir.resolve("folders.txt"), root + "\n");
      Files.deleteIfExists(Library.testDir.resolve("projects.json"));
      List<File> folders = List.of(root.toFile());
      long t = System.nanoTime();
      List<Library.Project> first = Library.scan(folders, n -> { });
      time("first scan of 2000 projects on disk (" + made + " versions, " + other + " other files), projects.json written",
            (System.nanoTime() - t) / 1e6);
      check(first.size() == 2000, "the made-up folder: 2000 projects found (" + first.size() + ")");
      time("the same scan again (nothing changed)", median(9, () -> Library.scan(folders, n -> { })));
      time("the library read at the start (projects.json, opened.tsv, colours.tsv)", median(9, Library::load));

      if (real != null && Files.isRegularFile(real)) {
         String text = Files.readString(real);
         List<Library.Project>[] mine = new List[1];
         time("your own projects.json read (" + (text.length() >> 10) + " KB)", median(9, () -> mine[0] = Library.fromJson(text, Map.of())));
         int v = 0;
         for (Library.Project p : mine[0]) {
            v += p.versions.size();
         }
         String own = " (your " + mine[0].size() + " projects, " + v + " versions)";
         long today = System.currentTimeMillis();
         for (int warm = 0; warm < 20; warm++) {
            View.shown(mine[0], View.Filter.ALL, 0, null, View.Sort.OPENED, "a", none, today, false);
         }
         time("list by Last opened" + own, median(21, () -> View.shown(mine[0], View.Filter.ALL, 0, null, View.Sort.OPENED, "", none, today, false)));
         time("list by Name" + own, median(21, () -> View.shown(mine[0], View.Filter.ALL, 0, null, View.Sort.NAME, "", none, today, false)));
         time("list for a search" + own, median(21, () -> View.shown(mine[0], View.Filter.ALL, 0, null, View.Sort.OPENED, "tech", none, today, false)));
         time("the filters' counts" + own, median(21, () -> View.counts(mine[0], today)));
         time("fingerprint" + own, median(21, () -> Library.fingerprint(mine[0])));
         time("projects.json made" + own, median(9, () -> Library.toJson(mine[0], List.of())));
         boolean sound = true;
         for (Library.Project p : mine[0]) {
            sound &= !p.versions.isEmpty() && p.folder != null;
            for (Library.Version ver : p.versions) {
               sound &= ver.file.getParentFile().equals(p.folder) && ver.stars >= 0 && ver.stars <= 5;
            }
         }
         Set<File> seen = new HashSet<>();
         int twice = 0;
         for (Library.Project p : mine[0]) {
            for (Library.Version ver : p.versions) {
               twice += seen.add(ver.file) ? 0 : 1;
            }
         }
         check(sound && twice == 0, "your own library: every version in its project's folder, none listed twice (" + twice + ")");
         check(strip(Library.toJson(mine[0], List.of())).length() > 0
               && Library.fingerprint(Library.fromJson(Library.toJson(mine[0], List.of()), Map.of())) == Library.fingerprint(mine[0]),
               "your own library written and read again: the same");
      }
   }
}
