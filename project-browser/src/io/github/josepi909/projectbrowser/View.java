package io.github.josepi909.projectbrowser;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What the list shows of the library: the projects that pass the filter and the search, in the sort's
 * order, each folded or with the versions to show. Plain Java (nothing of Bitwig's), so it can be tried
 * apart from Bitwig.
 */
final class View {
   private View() {
   }

   private static final long DAY = 24L * 60 * 60 * 1000;

   enum Sort {
      OPENED("Last opened"), SAVED("Last saved"), NAME("Name"), STARS("Stars"), VERSIONS("Versions");

      final String label;

      Sort(String label) {
         this.label = label;
      }
   }

   enum Filter {
      ALL("All projects"), FIVE("5 stars"), FOUR("4 stars and up"), THREE("3 stars and up"), TWO("2 stars and up"),
      ONE("1 star and up"), UNRATED("Unrated"),
      WEEK("Opened this week"), MONTH("Opened this month"), TASKS("Open tasks"), TAKES("Has recordings");

      final String label;

      Filter(String label) {
         this.label = label;
      }

      /**
       * The project judged by all its versions, whether or not the list shows only its newest (up to dev.14
       * "Newest only" judged it by its newest version alone: a project whose recordings, stars or tasks were an
       * older version's fell out of the filter; 12 projects with recordings became 1. "every project must have
       * a newest").
       */
      boolean test(Library.Project p, long now) {
         return switch (this) {
            case ALL -> true;
            case FIVE -> p.stars() >= 5;                           // that many and up (dev.10 adds 2 and 1:
            case FOUR -> p.stars() >= 4;                           // "show 1 and 2 stars, but do include those
            case THREE -> p.stars() >= 3;                          // with more")
            case TWO -> p.stars() >= 2;
            case ONE -> p.stars() >= 1;
            case UNRATED -> p.stars() == 0;
            case WEEK -> now - p.used() < 7 * DAY;
            case MONTH -> now - p.used() < 31 * DAY;
            case TASKS -> p.tasks() > 0;
            case TAKES -> p.takes() > 0;
         };
      }
   }

   /** One project as shown: unfolded with these versions, or folded (versions null). */
   static final class Shown {
      final Library.Project project;
      final List<Library.Version> versions;

      Shown(Library.Project project, List<Library.Version> versions) {
         this.project = project;
         this.versions = versions;
      }
   }

   /** The words searched for, lower case; none for an empty search. */
   static String[] words(String query) {
      String q = query == null ? "" : query.strip().toLowerCase(Locale.ROOT);
      return q.isEmpty() ? new String[0] : q.split("\\s+");
   }

   static boolean matches(String name, String[] words) {
      String n = name.toLowerCase(Locale.ROOT);
      for (String w : words) {
         if (!n.contains(w)) {
            return false;
         }
      }
      return true;
   }

   /**
    * The projects to show. A search matches a project by its name (then shown as folded or unfolded as the
    * user left it) or by its versions' names (then shown unfolded with only those versions).
    */
   static List<Shown> shown(List<Library.Project> projects, Filter filter, Sort sort, String query, Set<File> unfolded,
         long now) {
      return shown(projects, filter, 0, null, sort, query, unfolded, now);
   }

   /** The same, also only the projects of one colour (0: any) and inside one folder (null: any). */
   static List<Shown> shown(List<Library.Project> projects, Filter filter, int colour, File within, Sort sort, String query,
         Set<File> unfolded, long now) {
      return shown(projects, filter, colour, within, sort, query, unfolded, now, false);
   }

   /**
    * The same; newest only: one row a project, never unfolded (its older versions aren't shown), and a search
    * finds it by its own name or its newest version's. The filters, the sorts and the row's stars and date are
    * the project's, as without it: the same projects in the same order (dev.15).
    */
   static List<Shown> shown(List<Library.Project> projects, Filter filter, int colour, File within, Sort sort, String query,
         Set<File> unfolded, long now, boolean newestOnly) {
      return shown(projects, filter, colour, within, null, sort, query, unfolded, now, newestOnly);
   }

   /** The same, with the folder's real name (dev.36; null: not known): see under(project, root, rootReal). */
   static List<Shown> shown(List<Library.Project> projects, Filter filter, int colour, File within, File withinReal,
         Sort sort, String query, Set<File> unfolded, long now, boolean newestOnly) {
      String[] words = words(query);
      List<Shown> out = new ArrayList<>();
      for (Library.Project p : projects) {
         if (!filter.test(p, now) || (colour > 0 && p.colour != colour)
               || (within != null && !under(p, within, withinReal))) {
            continue;
         }
         if (newestOnly) {
            if (words.length == 0 || matches(p.name, words) || matches(p.newest().name(), words)) {
               out.add(new Shown(p, null));
            }
            continue;
         }
         if (words.length == 0 || matches(p.name, words)) {
            out.add(new Shown(p, unfolded.contains(p.folder) ? p.versions : null));
            continue;
         }
         List<Library.Version> hits = new ArrayList<>();
         for (Library.Version v : p.versions) {
            if (matches(v.name(), words)) {
               hits.add(v);
            }
         }
         if (!hits.isEmpty()) {
            out.add(new Shown(p, hits));
         }
      }
      Comparator<Library.Project> order = order(sort);
      out.sort((a, b) -> order.compare(a.project, b.project));
      return out;
   }

   static Comparator<Library.Project> order(Sort sort) {
      Comparator<Library.Project> used = Comparator.comparingLong((Library.Project p) -> p.used()).reversed();
      Comparator<Library.Project> name = Comparator.comparing(p -> p.name, String.CASE_INSENSITIVE_ORDER);
      return switch (sort) {
         case OPENED -> used.thenComparing(name);
         case SAVED -> Comparator.comparingLong((Library.Project p) -> p.newest().modified).reversed().thenComparing(name);
         case NAME -> name.thenComparing(used);
         case STARS -> Comparator.comparingInt((Library.Project p) -> p.stars()).reversed().thenComparing(used);
         case VERSIONS -> Comparator.comparingInt((Library.Project p) -> p.versions.size()).reversed().thenComparing(used);
      };
   }

   /** The date a project's row shows for the sort: last opened (or saved), else its newest's save. */
   static long date(Library.Project p, Sort sort) {
      return sort == Sort.OPENED ? p.used() : p.newest().modified;
   }

   static long date(Library.Version v, Sort sort) {
      return sort == Sort.OPENED ? v.used() : v.modified;
   }

   /**
    * dev.36: whether a project is in a listed folder or inside it: by its path as the scan named it, or by
    * the two real names (links followed; the scan works both out on the scanner thread, null: not known).
    * A folder listed inside another through a link, or by its real name inside one listed through a link,
    * holds the same projects under another spelling: by paths alone it counted none and its filter was empty.
    */
   static boolean under(Library.Project p, File root, File rootReal) {
      return under(p.folder, root) || (p.real != null && rootReal != null && under(p.real, rootReal));
   }

   /** Whether a project's folder is this folder or inside it (by its path: the scan's paths start with it). */
   static boolean under(File folder, File root) {
      if (folder == null || root == null) {
         return false;
      }
      String f = folder.getPath();
      String r = root.getPath();
      if (f.equals(r)) {
         return true;
      }
      return f.startsWith(r.endsWith(File.separator) ? r : r + File.separator);
   }

   /** How many projects are in this folder (or inside it). */
   static int countIn(List<Library.Project> projects, File root) {
      return countIn(projects, root, null);
   }

   /** The same, a project also counted when it is inside the folder by the two real names (dev.36). */
   static int countIn(List<Library.Project> projects, File root, File rootReal) {
      int n = 0;
      for (Library.Project p : projects) {
         if (under(p, root, rootReal)) {
            n++;
         }
      }
      return n;
   }

   /** How many projects each filter lets through. */
   static int[] counts(List<Library.Project> projects, long now) {
      Filter[] all = Filter.values();
      int[] n = new int[all.length];
      for (Library.Project p : projects) {
         for (int i = 0; i < all.length; i++) {
            if (all[i].test(p, now)) {
               n[i]++;
            }
         }
      }
      return n;
   }
}
