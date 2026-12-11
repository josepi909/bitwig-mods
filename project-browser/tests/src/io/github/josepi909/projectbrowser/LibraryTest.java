package io.github.josepi909.projectbrowser;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Tries the library's scan, its JSON and the view's filters on a made-up folder of projects. */
public class LibraryTest {
   static int failures;

   static void check(boolean ok, String what) {
      System.out.println((ok ? "ok    " : "FAIL  ") + what);
      if (!ok) {
         failures++;
      }
   }

   static void touch(Path p, String text, long modified) throws Exception {
      Files.createDirectories(p.getParent());
      Files.writeString(p, text);
      p.toFile().setLastModified(modified);
   }

   public static void main(String[] args) throws Exception {
      Library.myProjects = () -> null;                                // 0.2.1-dev.2: no Bitwig here
      Library.bitwigDefault = () -> null;                             // 0.2.1-dev.3: likewise
      Path root = Files.createTempDirectory("pbtest");
      long t0 = 1_700_000_000_000L;
      // song A: three versions, v2 rated 4 with its own artwork, v3 rated 2, tasks on v3, takes on v2
      touch(root.resolve("Song A/song a v1.bwproject"), "x", t0);
      touch(root.resolve("Song A/song a v2.bwproject"), "xx", t0 + 1000);
      touch(root.resolve("Song A/song a v3.bwproject"), "xxx", t0 + 2000);
      touch(root.resolve("Song A/song a v2.rating.txt"), "4\n", t0);
      touch(root.resolve("Song A/song a v3.rating.txt"), "﻿2\n", t0);
      touch(root.resolve("Song A/song a v3.tasks.txt"), "- [ ] mix\n- [x] bounce\n- [!] send\nplain line\n", t0);
      touch(root.resolve("Song A/song a v2.artwork.jpg"), "notanimage", t0);
      touch(root.resolve("Song A/song a v2.artwork.png"), "notanimage", t0);
      touch(root.resolve("Song A/master-recordings/song a v2 - 2026-12-01 10.00.00.wav"), "w", t0);
      touch(root.resolve("Song A/master-recordings/song a v2 - 2026-12-02 10.00.00.wav"), "w", t0);
      // song B: one version, a cover image for the folder, no stars
      touch(root.resolve("Song B/b.bwproject"), "b", t0 + 5000);
      touch(root.resolve("Song B/Cover.JPG"), "c", t0);
      // skipped: auto-backups, hidden folder, template folder
      touch(root.resolve("Song B/auto-backups/b-backup.bwproject"), "z", t0);
      // dev.12: also the name with something after it (a sync tool's copies), the project in a folder of its own
      touch(root.resolve("Song B/auto-backups 22.48.07 22.48.07/b old bwproject/b old.bwproject"), "z", t0);
      touch(root.resolve("Song A/Auto-Backups (2)/a-backup.bwproject"), "z", t0);
      touch(root.resolve(".hidden/h.bwproject"), "z", t0);
      touch(root.resolve("t.bwtemplate/t.bwproject"), "z", t0);

      List<Library.Project> ps = Library.scan(List.of(root.toFile()), n -> { });
      check(ps.size() == 2, "two projects found (got " + ps.size() + ")");
      check(Library.backups("auto-backups") && Library.backups("auto-backups 22.48.07") && !Library.backups("my backups")
            && !Library.backups("auto") && !Library.backups(null), "which folders are auto-backups");
      Library.Project b = ps.get(0), a = ps.get(1);
      check(b.name.equals("Song B") && a.name.equals("Song A"), "newest project first: " + b.name + ", " + a.name);
      check(a.versions.size() == 3 && a.newest().name().equals("song a v3"), "Song A's versions, newest first");
      Library.Version v2 = a.versions.get(1), v3 = a.versions.get(0);
      check(v2.stars == 4 && v3.stars == 2 && a.versions.get(2).stars == 0, "stars per version (4, 2, 0)");
      check(a.stars() == 4, "project's stars: its best (4)");
      check(v2.artwork != null && v2.artwork.getName().equals("song a v2.artwork.png"), "own artwork: png before jpg ("
            + v2.artwork + ")");
      check(a.artwork() != null && a.artwork().equals(v2.artwork), "project artwork: newest version that has one");
      check(v3.tasks == 3 && a.tasks() == 3, "open tasks: 3 (pinned and plain lines open, ticked not): " + v3.tasks);
      // dev.36: Project Preview's rule: the versions saved in one folder share the folder's takes
      check(v2.takes == 2 && v3.takes == 2 && a.takes() == 2, "recordings: the folder's 2, for each version: " + v2.takes);
      check(b.folderArtwork != null && b.folderArtwork.getName().equals("Cover.JPG") && b.artwork() == b.folderArtwork,
            "folder artwork (Cover.JPG) for Song B");

      // JSON round trip
      String json = Library.toJson(ps, List.of(root.toFile()));
      List<Library.Project> back = Library.fromJson(json, Map.of(v3.file.getPath(), t0 + 9999L));
      check(back.size() == 2 && back.get(1).versions.size() == 3, "JSON: same projects and versions back");
      Library.Project a2 = back.get(1);
      check(a2.versions.get(1).stars == 4 && a2.versions.get(0).tasks == 3 && a2.versions.get(1).takes == 2,
            "JSON: stars, tasks, takes back");
      check(a2.versions.get(0).opened == t0 + 9999L, "JSON: last opened merged from opened.tsv");
      check(back.get(0).folderArtwork != null, "JSON: folder artwork back");
      check(Json.parse("{\"a\": \"q\\\"\\n\\u00e9\", \"b\": [1, 2.5, true, null]}") instanceof Map, "JSON: escapes and kinds");

      // dev.16: an artwork written again under the same name is another artwork (the list kept the old picture)
      check(v2.artworkStamp != 0 && b.folderArtworkStamp != 0 && a.artworkStamp() == v2.artworkStamp
            && b.artworkStamp() == b.folderArtworkStamp && a.versions.get(0).artworkStamp == 0
            && a2.versions.get(1).artworkStamp == v2.artworkStamp
            && back.get(0).folderArtworkStamp == b.folderArtworkStamp && Library.fingerprint(back) != 0,
            "artwork stamps: from the scan, the project's is its artwork's, kept through JSON");
      long look = Library.artworkLook(v2.file);
      check(look == Library.artworkLook(v2.file), "the artwork files looked at twice: the same number");
      touch(root.resolve("Song A/song a v2.artwork.png"), "another image", t0 + 60_000);
      List<Library.Project> repainted = Library.scan(List.of(root.toFile()), n -> { });
      check(repainted.get(1).versions.get(1).artwork.equals(v2.artwork)
            && repainted.get(1).versions.get(1).artworkStamp != v2.artworkStamp
            && Library.fingerprint(repainted) != Library.fingerprint(ps) && Library.artworkLook(v2.file) != look,
            "an artwork saved again under its name: a new stamp, a new fingerprint, seen by the look");
      touch(root.resolve("Song B/Cover.JPG"), "cc", t0 + 60_000);
      check(Library.artworkLook(b.versions.get(0).file) != Library.artworkLook(v2.file)
            && Library.scan(List.of(root.toFile()), n -> { }).get(0).folderArtworkStamp != b.folderArtworkStamp,
            "a folder's image saved again: a new stamp");
      touch(root.resolve("Song A/song a v2.artwork.png"), "notanimage", t0);   // as they were
      touch(root.resolve("Song B/Cover.JPG"), "c", t0);
      check(Library.fingerprint(Library.scan(List.of(root.toFile()), n -> { })) == Library.fingerprint(ps),
            "the files as they were: the fingerprint as it was");

      // view
      long now = t0 + 10_000;
      List<View.Shown> all = View.shown(back, View.Filter.ALL, View.Sort.NAME, "", Set.of(), now);
      check(all.size() == 2 && all.get(0).project.name.equals("Song A"), "sort by name");
      check(View.shown(back, View.Filter.FOUR, View.Sort.OPENED, "", Set.of(), now).size() == 1, "4 stars and up: 1");
      check(View.shown(back, View.Filter.ONE, View.Sort.OPENED, "", Set.of(), now).size() == 1
            && View.shown(back, View.Filter.TWO, View.Sort.OPENED, "", Set.of(), now).size() == 1
            && View.shown(back, View.Filter.FIVE, View.Sort.OPENED, "", Set.of(), now).isEmpty(),
            "1 and 2 stars and up include a 4 star project; 5 stars doesn't");
      check(View.shown(back, View.Filter.UNRATED, View.Sort.OPENED, "", Set.of(), now).size() == 1, "unrated: 1");
      check(View.shown(back, View.Filter.TASKS, View.Sort.OPENED, "", Set.of(), now).size() == 1, "open tasks: 1");
      check(View.shown(back, View.Filter.TAKES, View.Sort.OPENED, "", Set.of(), now).size() == 1, "recordings: 1");
      List<View.Shown> hit = View.shown(back, View.Filter.ALL, View.Sort.OPENED, "A V2", Set.of(), now);
      check(hit.size() == 1 && hit.get(0).versions != null && hit.get(0).versions.size() == 1,
            "search by version name: the project unfolded with that version only");
      List<View.Shown> byName = View.shown(back, View.Filter.ALL, View.Sort.OPENED, "song b", Set.of(), now);
      check(byName.size() == 1 && byName.get(0).versions == null, "search by project name: folded");
      check(View.shown(back, View.Filter.ALL, View.Sort.OPENED, "", Set.of(), now).get(0).project.name.equals("Song A"),
            "last opened: Song A first (opened after Song B's save)");

      // newest only (dev.15): one row a project, its older versions not shown; the filters, counts, sorts and the
      // row's stars judge the whole project, as without it (Song A: v3 has 2 stars, v2 has 4, recordings on v2)
      boolean sameProjects = true;
      for (View.Filter f : View.Filter.values()) {
         sameProjects &= View.shown(back, f, 0, null, View.Sort.NAME, "", Set.of(), now, true).size()
               == View.shown(back, f, 0, null, View.Sort.NAME, "", Set.of(), now, false).size();
      }
      check(sameProjects, "newest only: every filter shows the projects it shows without it");
      check(View.shown(back, View.Filter.FOUR, 0, null, View.Sort.NAME, "", Set.of(), now, true).size() == 1
            && View.shown(back, View.Filter.FIVE, 0, null, View.Sort.NAME, "", Set.of(), now, true).isEmpty(),
            "newest only: 4 stars and up finds the project whose older version has 4 (its newest has 2)");
      check(a2.stars() == 4 && a2.newest().stars == 2, "the row's stars are the project's best, newest only or not");
      List<View.Shown> one = View.shown(back, View.Filter.ALL, 0, null, View.Sort.NAME, "", Set.of(a2.folder), now, true);
      check(one.size() == 2 && one.stream().allMatch(x -> x.versions == null), "newest only: nothing unfolded");
      check(View.shown(back, View.Filter.ALL, 0, null, View.Sort.NAME, "a v2", Set.of(), now, true).isEmpty()
            && View.shown(back, View.Filter.ALL, 0, null, View.Sort.NAME, "a v3", Set.of(), now, true).size() == 1,
            "newest only: search finds the newest version's name, not an older one's");
      List<View.Shown> takes = View.shown(back, View.Filter.TAKES, 0, null, View.Sort.NAME, "", Set.of(), now, true);
      check(takes.size() == 1 && takes.get(0).versions == null && a2.newest().takes == 2
            && View.counts(back, now)[View.Filter.TAKES.ordinal()] == 1,
            "newest only: a project with recordings of an older version is still under Has recordings");

      // artwork for every version
      File written = Library.shareArtwork(a);
      check(written != null && written.getName().equals("artwork.png") && written.isFile(), "shared artwork: artwork.png");
      touch(root.resolve("Song B/artwork.png"), "old", t0);
      touch(root.resolve("Song B/b.artwork.jpg"), "new", t0);
      List<Library.Project> again = Library.scan(List.of(root.toFile()), n -> { });
      Library.Project b2 = again.stream().filter(p -> p.name.equals("Song B")).findFirst().orElseThrow();
      File w2 = Library.shareArtwork(b2);
      check(w2 != null && w2.getName().equals("artwork.jpg"), "Song B shares artwork.jpg");
      check(new File(b2.folder, "artwork-previous.png").isFile() && !new File(b2.folder, "artwork.png").exists(),
            "the old artwork.png renamed to artwork-previous.png (it would have won)");

      // folders: on, off, added, removed (folders.txt in a library folder of the test's own)
      Path lib = Files.createTempDirectory("pblib");
      Library.testDir = lib;
      Path other = Files.createTempDirectory("pbother");
      touch(other.resolve("Song C/c.bwproject"), "c", t0 + 7000);
      Files.writeString(lib.resolve("folders.txt"), "# a comment\n" + root + "\n#off\t" + other + "\n#offset is a comment\n");
      List<Library.Folder> fl = Library.folderList();
      check(fl.size() == 2 && fl.get(0).on() && !fl.get(1).on() && fl.get(1).path().equals(other.toFile()),
            "folders.txt: one on, one off (#off and a tab), comments left out: " + fl);
      check(Library.folders().equals(List.of(root.toFile())), "only the folders turned on are scanned");
      Library.turn(other.toFile(), true);
      check(Library.folders().size() == 2, "a folder turned on: both scanned");
      List<Library.Project> both = Library.scan(Library.folders(), n -> { });
      check(both.size() == 3 && View.countIn(both, other.toFile()) == 1 && View.countIn(both, root.toFile()) == 2,
            "counted by folder: 2 and 1");
      check(View.shown(both, View.Filter.ALL, 0, other.toFile(), View.Sort.NAME, "", Set.of(), now).size() == 1,
            "only one folder's projects shown");
      check(View.under(new File(root.toFile(), "Song A"), root.toFile())
            && !View.under(new File(root + "x", "Song A"), root.toFile()), "inside a folder: by whole names");
      check(!Library.addFolder(other.toFile()), "a folder listed already isn't added again");
      Library.removeFolder(other.toFile());
      check(Library.folderList().size() == 1, "a folder removed from the list");
      check(Files.exists(other.resolve("Song C/c.bwproject")), "its projects stay on the disk");
      check(Library.addFolder(other.toFile()) && Library.folderList().size() == 2, "a folder added");
      Library.turn(root.toFile(), false);
      Library.turn(other.toFile(), false);
      check(Library.folders().isEmpty() && Library.folderList().size() == 2,
            "all folders off: nothing scanned (Bitwig's own folder not put back)");

      // a folder listed inside another listed folder: walked once
      List<File> nested = List.of(root.toFile(), new File(root.toFile(), "Song A"));
      List<Library.Project> once = Library.scan(nested, n -> { });
      Library.Project a3 = once.stream().filter(p -> p.name.equals("Song A")).findFirst().orElseThrow();
      check(once.size() == 2 && a3.versions.size() == 3 && a3.takes() == 2,
            "a folder inside another listed folder: its versions and recordings counted once ("
            + a3.versions.size() + ", " + a3.takes() + ")");
      check(Library.insideAnother(new File(root.toFile(), "Song A"), nested) && !Library.insideAnother(root.toFile(), nested),
            "inside another folder: the inner one only");

      // colours (colours.tsv, the browser's own: no Finder tags, so Windows too)
      check(Library.colourNumber("red") == 1 && Library.colourNumber("Grey") == 7 && Library.colourNumber("Pink") == 0,
            "colour names to numbers");
      Library.Project c = both.stream().filter(p -> p.name.equals("Song C")).findFirst().orElseThrow();
      Library.setColour(c.folder, 5);
      Library.setColour(a.folder, 1);
      Library.setColour(a.folder, 0);
      check(Library.colours().size() == 1 && Library.colours().get(c.folder.getPath()) == 5, "colours.tsv: Blue kept, none taken off");
      check(Files.readString(lib.resolve("colours.tsv")).contains("\tBlue\n"), "colours.tsv names the colour");
      Library.applyColours(both);
      check(c.colour == 5 && both.stream().filter(p -> p != c).allMatch(p -> p.colour == 0), "each project's colour from colours.tsv");
      check(View.shown(both, View.Filter.ALL, 5, null, View.Sort.NAME, "", Set.of(), now).size() == 1
            && View.shown(both, View.Filter.ALL, 1, null, View.Sort.NAME, "", Set.of(), now).isEmpty(), "the colour filter");
      check(Library.toJson(both, List.of()).contains("\"colour\": \"Blue\""), "projects.json says the colour");
      long before = Library.fingerprint(both);
      c.colour = 2;
      check(Library.fingerprint(both) != before, "a colour changes the fingerprint (projects.json written again)");

      // dev.10: the seven colours' own colours (marks.tsv) and the picker's palette
      int[] first = Library.markColours();
      check(first.length == 7 && first[0] == 0xFFFF453A && first[6] == 0xFF98989D && !Files.exists(lib.resolve("marks.tsv")),
            "no marks.tsv: the seven have their first colours");
      check(Library.palette().equals("Classic"), "no marks.tsv: the Classic palette");
      Library.setMarkColour(2, 0xFF12AB34);
      Library.setMarkColour(7, 0x00FFFFFF & 0xFFABCDEF);               // no alpha given: still that colour
      Library.setMarkColour(9, 0xFF000000);                            // no such mark: nothing
      Library.setMarkColour(0, 0xFF000000);
      int[] changed = Library.markColours();
      check(changed[1] == 0xFF12AB34 && changed[6] == 0xFFABCDEF && changed[0] == first[0] && changed[4] == first[4],
            "two marks changed, the others as they were");
      String marks = Files.readString(lib.resolve("marks.tsv"));
      check(marks.contains("Orange\t#12ab34\n") && marks.contains("Grey\t#abcdef\n") && !marks.contains("Red\t"),
            "marks.tsv names the changed ones only");
      Library.setPalette("Ice Pops");
      check(Library.palette().equals("Ice Pops") && Library.markColours()[1] == 0xFF12AB34,
            "the palette kept beside the colours");
      Library.setPalette("bad\tname");
      Library.setPalette("  ");
      Library.setPalette(null);
      check(Library.palette().equals("Ice Pops"), "a palette name that can't be written is refused");
      Library.setMarkColour(2, first[1]);                              // its first colour again: its line goes
      check(Library.markColours()[1] == first[1] && !Files.readString(lib.resolve("marks.tsv")).contains("Orange"),
            "a mark given its first colour back leaves marks.tsv");
      Files.writeString(lib.resolve("marks.tsv"), "# note\nred\t#00FF00\nBlue\tnonsense\nPink\t#123456\n\nGreen\n"
            + "Purple\t#12345\nPALETTE\t Kelvin \n");
      int[] odd = Library.markColours();
      check(odd[0] == 0xFF00FF00 && odd[4] == first[4] && odd[3] == first[3] && odd[5] == first[5],
            "a hand-written marks.tsv: what can be read is, the rest keeps its first colour");
      check(Library.palette().equals("Kelvin"), "... and its palette");
      // dev.15: the list's stars and colour marks hidden, in marks.tsv beside the colours
      check(!Library.hidden(Library.STARS_LINE) && !Library.hidden(Library.COLOURS_LINE), "nothing hidden to begin with");
      Library.setHidden(Library.STARS_LINE, true);
      Library.setHidden("palette", true);                              // not one of the two: nothing
      check(Library.hidden(Library.STARS_LINE) && !Library.hidden(Library.COLOURS_LINE)
            && Library.palette().equals("Kelvin") && Library.markColours()[0] == 0xFF00FF00
            && Files.readString(lib.resolve("marks.tsv")).contains("stars\thidden"),
            "stars hidden: written, the colours and the palette kept");
      Library.setHidden(Library.COLOURS_LINE, true);
      Library.setHidden(Library.STARS_LINE, false);
      check(!Library.hidden(Library.STARS_LINE) && Library.hidden(Library.COLOURS_LINE)
            && !Files.readString(lib.resolve("marks.tsv")).contains("stars\thidden"), "shown again: its line goes");
      // dev.29: the list's dates hidden, or shown as days ago, in marks.tsv too
      check(!Library.hidden(Library.DATE_LINE) && !Library.daysAgo(), "the dates shown, as dates, to begin with");
      Library.setHidden(Library.DATE_LINE, true);
      Library.setDaysAgo(true);
      check(Library.hidden(Library.DATE_LINE) && Library.daysAgo() && Library.hidden(Library.COLOURS_LINE)
            && Library.palette().equals("Kelvin")
            && Files.readString(lib.resolve("marks.tsv")).contains("date\thidden")
            && Files.readString(lib.resolve("marks.tsv")).contains("age\tdays"),
            "the dates hidden and as days ago: both written, the rest kept");
      Library.setHidden(Library.DATE_LINE, false);
      check(!Library.hidden(Library.DATE_LINE) && Library.daysAgo()
            && !Files.readString(lib.resolve("marks.tsv")).contains("date\thidden"),
            "the dates shown again: its line goes, days ago stays");
      Library.setDaysAgo(false);
      check(!Library.daysAgo() && !Files.readString(lib.resolve("marks.tsv")).contains("age\t"),
            "dates again: its line goes");
      Files.writeString(lib.resolve("marks.tsv"), "Stars\t HIDDEN \ncolours\tyes\n");
      check(Library.hidden(Library.STARS_LINE) && !Library.hidden(Library.COLOURS_LINE),
            "a hand-written line: \"hidden\" in any case hides, anything else doesn't");
      check(!Library.hidden(Library.FILTERS_LINE) && !Library.hidden(Library.SORTS_LINE)
            && !Library.hidden(Library.FOLDERS_LINE), "no part of the left column folded to begin with");
      Library.setHidden(Library.SORTS_LINE, true);
      Library.setHidden(Library.FOLDERS_LINE, true);
      check(!Library.hidden(Library.FILTERS_LINE) && Library.hidden(Library.SORTS_LINE)
            && Library.hidden(Library.FOLDERS_LINE) && Library.hidden(Library.STARS_LINE)
            && Files.readString(lib.resolve("marks.tsv")).contains("sorts\thidden\n")
            && Files.readString(lib.resolve("marks.tsv")).contains("folders\thidden\n"),
            "the sorts and the folders folded: kept, the other lines too");
      Library.setHidden(Library.FILTERS_LINE, true);
      Library.setHidden(Library.SORTS_LINE, false);
      check(Library.hidden(Library.FILTERS_LINE) && !Library.hidden(Library.SORTS_LINE)
            && Library.hidden(Library.FOLDERS_LINE)
            && !Files.readString(lib.resolve("marks.tsv")).contains("sorts\t"),
            "the filters folded, the sorts out again: its line goes");
      check(!Library.hidden(Library.COUNT_LINE), "the version count shown to begin with");
      Library.setHidden(Library.COUNT_LINE, true);
      check(Library.hidden(Library.COUNT_LINE) && Library.hidden(Library.FILTERS_LINE)
            && Files.readString(lib.resolve("marks.tsv")).contains("version-count\thidden\n"),
            "the version count hidden: kept, the other lines too");
      Library.setHidden(Library.COUNT_LINE, false);
      check(!Library.hidden(Library.COUNT_LINE) && !Files.readString(lib.resolve("marks.tsv")).contains("version-count\thidden"),   // (the file's first line names it)
            "the version count shown again: its line goes");
      check(Library.parseColour("#FFffFF") == 0xFFFFFFFF && Library.parseColour("000000") == 0xFF000000
            && Library.parseColour("#fff") == 0 && Library.parseColour(null) == 0 && Library.parseColour("#gggggg") == 0
            && Library.formatColour(0x80010203).equals("#010203"), "colours to text and back");
      Files.delete(lib.resolve("marks.tsv"));
      Library.setColour(c.folder, 5);                                  // a project keeps its mark whatever its look
      Library.setMarkColour(5, 0xFF010101);
      Library.applyColours(both);
      check(c.colour == 5 && Library.colours().get(c.folder.getPath()) == 5
            && Files.readString(lib.resolve("colours.tsv")).contains("\tBlue\n"),
            "a mark's new colour changes no project's mark");
      Files.delete(lib.resolve("marks.tsv"));

      // stars read again (the page watches the chosen version's rating file)
      Library.Version cv = c.newest();
      touch(Library.ratingFile(cv.file).toPath(), "5\n", t0);
      cv.stars = Library.readStars(Library.ratingFile(cv.file));
      check(cv.stars == 5 && c.stars() == 5, "a rating written: the version's and the project's stars follow");

      carry();
      recordAll();
      myProjects(lib);
      oldDefault(lib);
      starsWritten();

      System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
      System.exit(failures == 0 ? 0 : 1);
   }

   /** Copy and Paste Notes, Tasks and Artwork (dev.30): on the files, by Project Preview's rules. */
   static void carry() throws Exception {
      Path dir = Files.createTempDirectory("pbcarry");
      Path a = dir.resolve("Song v1.bwproject");
      Path b = dir.resolve("Song v2.bwproject");
      Path c = dir.resolve("other").resolve("Else.bwproject");
      Files.createDirectories(c.getParent());
      Files.writeString(a, "x");
      Files.writeString(b, "x");
      Files.writeString(c, "x");
      byte[] png = java.util.Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");

      String before = System.getProperty(Carry.SHARED);
      System.clearProperty(Carry.SHARED);
      check(Carry.copied() == null, "nothing copied yet: no Paste");
      System.setProperty(Carry.SHARED, "/somewhere/a.txt");
      check(Carry.copied() == null, "a path that isn't a project's: no Paste");
      Carry.copy(a.toFile());
      check(a.toFile().equals(Carry.copied()) && Carry.pasteLabel(a.toFile()).equals(
            "Paste Notes, Tasks and Artwork from \u201CSong v1\u201D"), "copied: the Paste item names the version");
      if (before == null) {
         System.clearProperty(Carry.SHARED);
      } else {
         System.setProperty(Carry.SHARED, before);
      }

      // nothing beside the first: nothing pasted, nothing made
      Carry.Done none = Carry.paste(a.toFile(), b.toFile());
      check(!none.anything() && !Files.exists(dir.resolve("Song v2.notes.txt"))
            && !Files.exists(dir.resolve("Song v2.tasks.txt")), "nothing to paste: no files made");

      Files.writeString(dir.resolve("Song v1.notes.txt"), "first line\nsecond");
      Files.writeString(dir.resolve("Song v1.tasks.txt"), "- [ ] mix\n- [x] bounce\n- [!] send\nplain line\n");
      Files.write(dir.resolve("Song v1.artwork.png"), png);
      Carry.Done first = Carry.paste(a.toFile(), b.toFile());
      check(first.notes() && Files.readString(dir.resolve("Song v2.notes.txt")).equals("first line\nsecond"),
            "notes into a version with none: as they are");
      check(first.tasks() == 4 && Files.readString(dir.resolve("Song v2.tasks.txt")).equals(
            "- [!] send\n- [ ] mix\n- [x] bounce\n- [ ] plain line\n"),
            "tasks into a version with none: the pinned one first, done ones done, in Project Preview's form");
      check(first.artwork() != null && first.artwork().getName().equals("Song v2.artwork.png")
            && java.util.Arrays.equals(Files.readAllBytes(first.artwork().toPath()), png),
            "artwork into a version with none: its own copy");
      check(Files.exists(dir.resolve("Song v1.artwork.png")) && Files.readString(dir.resolve("Song v1.notes.txt"))
            .equals("first line\nsecond"), "the version copied from keeps its own");
      try (var left = Files.list(dir)) {
         check(left.noneMatch(f -> f.getFileName().toString().endsWith(".saving")), "no half-written file left");
      }

      // a second paste: after what is there, nothing replaced
      Files.writeString(dir.resolve("Song v2.notes.txt"), "mine\n");
      Files.writeString(dir.resolve("Song v2.tasks.txt"), "- [!] top\n- [ ] own\n");
      Carry.Done second = Carry.paste(a.toFile(), b.toFile());
      check(second.notes() && Files.readString(dir.resolve("Song v2.notes.txt")).equals("mine\n\nfirst line\nsecond"),
            "notes after the note there, a blank line between");
      check(second.tasks() == 4 && Files.readString(dir.resolve("Song v2.tasks.txt")).equals(
            "- [!] top\n- [!] send\n- [ ] own\n- [ ] mix\n- [x] bounce\n- [ ] plain line\n"),
            "tasks: pinned under the pinned ones there, the others at the bottom");
      check(second.artwork() == null && second.left().contains("artwork not pasted"),
            "artwork: not over a version's own");
      check(Carry.joinNotes("a\n\n", "b").equals("a\n\nb") && Carry.joinNotes("a\n", "b").equals("a\n\nb")
            && Carry.joinNotes("  \n", "b").equals("b"), "the gap before pasted notes: one blank line, none in an empty note");

      // limits
      check(Carry.joinNotes("x".repeat((int) Carry.MAX_BYTES - 2), "abc") == null,
            "notes that would be longer than a note is read back: not pasted");
      StringBuilder many = new StringBuilder();
      for (int i = 0; i < Carry.MAX_TASKS - 2; i++) {
         many.append("- [ ] t").append(i).append('\n');
      }
      Files.writeString(dir.resolve("Song v2.tasks.txt"), many.toString());
      Carry.Done capped = Carry.paste(a.toFile(), b.toFile());
      check(capped.tasks() == 2 && Carry.parse(Files.readString(dir.resolve("Song v2.tasks.txt"))).size() == Carry.MAX_TASKS,
            "tasks: only as many as a list takes");
      Carry.Done full = Carry.paste(a.toFile(), b.toFile());
      check(full.tasks() == 0 && full.left().contains("full")
            && Carry.parse(Files.readString(dir.resolve("Song v2.tasks.txt"))).size() == Carry.MAX_TASKS,
            "a full list: no task pasted, the list as it was");
      byte[] big = new byte[(int) Carry.MAX_BYTES + 10];
      java.util.Arrays.fill(big, (byte) 'n');
      Files.write(dir.resolve("Song v2.notes.txt"), big);
      Carry.Done kept = Carry.paste(a.toFile(), b.toFile());
      check(!kept.notes() && Files.size(dir.resolve("Song v2.notes.txt")) == big.length,
            "a note there that is too big to read: left as it is");

      // other encodings, as Project Preview reads them
      Files.write(dir.resolve("Song v1.notes.txt"), new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'h', 'i'});
      Files.delete(dir.resolve("Song v2.notes.txt"));
      Carry.paste(a.toFile(), b.toFile());
      check(Files.readString(dir.resolve("Song v2.notes.txt")).equals("hi"), "a note with UTF-8's mark: pasted without it");
      check(Carry.decode(new byte[] {(byte) 0xFF, (byte) 0xFE, 'h', 0, 'i', 0}).equals("hi")
            && Carry.decode(new byte[] {'c', 'a', 'f', (byte) 0xE9}).equals("caf\u00e9"),
            "UTF-16 with its mark and Windows' own letters are read");

      // artwork: a folder's shared image
      Files.write(c.getParent().resolve("cover.jpg"), png);            // Else shows its folder's image
      Carry.Done overShared = Carry.paste(a.toFile(), c.toFile());
      check(overShared.artwork() != null && overShared.artwork().getName().equals("Else.artwork.png")
            && Files.exists(c.getParent().resolve("cover.jpg")),
            "a version's own artwork goes over a folder's shared image, which stays");
      Files.delete(c.getParent().resolve("Else.artwork.png"));
      Files.delete(dir.resolve("Song v2.artwork.png"));
      Files.write(dir.resolve("artwork.png"), png);                    // v2 now shows the folder's image
      Files.delete(dir.resolve("Song v1.artwork.png"));                // ... and so does v1
      Carry.Done sameImage = Carry.paste(a.toFile(), b.toFile());
      check(sameImage.artwork() == null && !Files.exists(dir.resolve("Song v2.artwork.png")),
            "the folder's image both versions show already: not copied");
      Carry.Done sharedToShared = Carry.paste(a.toFile(), c.toFile());
      check(sharedToShared.artwork() == null, "a folder's shared image doesn't go over another folder's");
      Files.delete(c.getParent().resolve("cover.jpg"));
      Carry.Done sharedToNone = Carry.paste(a.toFile(), c.toFile());
      check(sharedToNone.artwork() != null && sharedToNone.artwork().getName().equals("Else.artwork.png"),
            "a folder's shared image goes to a version that shows none");
      Files.write(dir.resolve("Song v1.artwork.jpg"), "not an image".getBytes());
      Files.delete(c.getParent().resolve("Else.artwork.png"));
      Carry.Done broken = Carry.paste(a.toFile(), c.toFile());
      check(broken.artwork() == null && broken.left().contains("not an image"), "a file that isn't an image: not pasted");

      // what can't be done
      Carry.Done self = Carry.paste(a.toFile(), a.toFile());
      check(!self.anything(), "a version into itself: nothing");
      Carry.Done gone = Carry.paste(dir.resolve("Gone.bwproject").toFile(), b.toFile());
      check(!gone.anything() && !gone.left().isEmpty(), "the version copied from deleted since: nothing, and said");
      Carry.Done nulls = Carry.paste(null, null);
      check(!nulls.anything(), "no versions at all: nothing, no throw");
   }

   /** 0.2.1-dev.1: Project Preview's "Override default project recorder location", as "Has recordings" counts it. */
   static void recordAll() throws Exception {
      long t0 = 1_700_000_000_000L;
      Path settings = Files.createTempDirectory("pbprefs").resolve("settings.properties");
      RecordAll.testSettings = settings;
      try {
         // a folder for each project (the default)
         Path root = Files.createTempDirectory("pball");
         Path masters = Files.createTempDirectory("pbmasters");
         touch(root.resolve("Song X/song x v1.bwproject"), "x", t0);
         touch(root.resolve("Song Y/song y.bwproject"), "y", t0);
         touch(root.resolve("Song Y/master-recordings/song y - 2026-12-01 10.00.00.wav"), "w", t0);
         touch(root.resolve("Song Y/master-recordings-folders.txt"), "record to: this project\n", t0);
         touch(masters.resolve("Song X/song x v1 - 2026-12-11 10.00.00.wav"), "w", t0);
         touch(masters.resolve("Song X/song x v1 - 2026-12-11 11.00.00.wav"), "w", t0);
         touch(masters.resolve("Song Y/song y - 2026-12-11 10.00.00.wav"), "w", t0);
         String props = "record.all.folder=" + masters.toString().replace("\\", "\\\\").replace(":", "\\:")
               + "\nrecord.all.on=true\n";
         touch(settings, props, t0);
         Map<String, Integer> got = takes(root);
         check(got.get("Song X") == 2, "override, a folder each: the project's own folder in it (2): " + got);
         check(got.get("Song Y") == 2, "override listed whatever the project records to: own 1 + its folder 1: " + got);

         // one folder for all: a take is the project's by its name, the project folder's and the date
         Path root2 = Files.createTempDirectory("pball2");
         Path flat = Files.createTempDirectory("pbflat");
         touch(root2.resolve("Song X/song x v1.bwproject"), "x", t0);
         touch(root2.resolve("Song Y/song y.bwproject"), "y", t0);
         touch(flat.resolve("Song X - 2026-12-11 10.00.00.wav"), "w", t0);
         touch(flat.resolve("song x - 2026-12-11 11.00.00.aif"), "w", t0);            // case ignored
         touch(flat.resolve("Song X v2 - 2026-12-11 10.00.00.wav"), "w", t0);         // another project's
         touch(flat.resolve("Song X best take.wav"), "w", t0);                       // renamed: no one's
         touch(flat.resolve("Song Y - 2026-12-11 10.00.00.wav"), "w", t0);
         touch(settings, "record.all.folder=" + flat.toString().replace(":", "\\:")
               + "\nrecord.all.on=true\nrecord.all.subfolders=false\n", t0 + 1000);
         got = takes(root2);
         check(got.get("Song X") == 2 && got.get("Song Y") == 1, "override, one folder: each project's by name: " + got);

         // off: ticked off, or no folder
         Path root3 = Files.createTempDirectory("pball3");
         touch(root3.resolve("Song X/song x v1.bwproject"), "x", t0);
         touch(settings, "record.all.folder=" + flat.toString().replace(":", "\\:") + "\n", t0 + 2000);
         got = takes(root3);
         check(got.get("Song X") == 0, "override ticked off: not counted: " + got);
         touch(settings, "record.all.on=true\n", t0 + 3000);
         Path root4 = Files.createTempDirectory("pball4");
         touch(root4.resolve("Song X/song x v1.bwproject"), "x", t0);
         got = takes(root4);
         check(got.get("Song X") == 0, "override with no folder picked: off: " + got);
         check(new RecordAll.State(new java.io.File("/m"), true).placeFor(new java.io.File("/p/Song X"))
               .equals(new java.io.File("/m/Song X")), "a folder each: <folder>/<project folder's name>");
         check(new RecordAll.State(new java.io.File("/m"), false).belongs("Song X - 2026-12-11 10.00.00.wav",
               new java.io.File("/p/song x")) && !new RecordAll.State(new java.io.File("/m"), false)
               .belongs("Song X - 2026-12-11.wav", new java.io.File("/p/Song X")), "a take's name: folder + full date");
      } finally {
         RecordAll.testSettings = null;
      }
   }

   private static Map<String, Integer> takes(Path root) {
      Map<String, Integer> out = new java.util.TreeMap<>();
      for (Library.Project p : Library.scan(List.of(root.toFile()), n -> { })) {
         out.put(p.name, p.takes());
      }
      return out;
   }

   /** 0.2.1-dev.2: Bitwig's My Projects folder (Settings > Locations), always first in the folders. */
   static void myProjects(Path lib) throws Exception {
      Path mine = Files.createTempDirectory("pbmine");
      Path other = Files.createTempDirectory("pbother");
      Files.deleteIfExists(lib.resolve("folders.txt"));
      Library.myProjects = mine::toFile;
      try {
         List<Library.Folder> fl = Library.folderList();
         check(fl.size() == 1 && fl.get(0).path().equals(mine.toFile()) && fl.get(0).on(),
               "no folders.txt: Bitwig's My Projects alone, scanned: " + fl);
         check(Library.addFolder(other.toFile()) && Library.folderList().size() == 2
               && Library.folderList().get(0).path().equals(mine.toFile()), "a folder added: after My Projects");
         check(!Files.readString(lib.resolve("folders.txt")).contains(mine.toString()),
               "My Projects isn't written to folders.txt while it is on (it follows Bitwig)");
         check(!Library.addFolder(mine.toFile()), "My Projects isn't added twice");
         Library.turn(mine.toFile(), false);
         check(!Library.folderList().get(0).on() && Library.folders().equals(List.of(other.toFile()))
               && Files.readString(lib.resolve("folders.txt")).contains(mine.toString()),
               "My Projects turned off: kept off in folders.txt, not scanned");
         Library.turn(mine.toFile(), true);
         Library.turn(mine.toFile(), true);
         check(Library.folders().equals(List.of(mine.toFile(), other.toFile())), "turned on again: both scanned");
         Library.removeFolder(mine.toFile());
         check(Library.folderList().size() == 2 && !Library.folderList().get(0).on(),
               "Remove on My Projects turns it off (it would come back)");
         Library.turn(mine.toFile(), true);
         Path moved = Files.createTempDirectory("pbmoved");
         Library.myProjects = moved::toFile;                           // the setting changed in Bitwig
         List<Library.Folder> after = Library.folderList();
         check(after.get(0).path().equals(moved.toFile()) && after.size() == 2
               && after.stream().noneMatch(f -> f.path().equals(mine.toFile())),
               "Bitwig's setting changed: the new folder first, the old one gone: " + after);
         Files.writeString(lib.resolve("folders.txt"), moved + "\n" + other + "\n");
         check(Library.folderList().size() == 2, "My Projects also listed by hand: once");
         Library.myProjects = () -> new java.io.File("/no/such/folder");
         check(Library.folderList().size() == 1 && Library.folderList().get(0).path().equals(other.toFile()),
               "a My Projects folder that isn't there: not listed (dev.3: the list file keeps it only while off)");
         Library.myProjects = () -> { throw new IllegalStateException("no Bitwig"); };
         check(Library.myProjectsFolder() == null, "Bitwig can't be asked: none, no throw");
      } finally {
         Library.myProjects = () -> null;
         Files.deleteIfExists(lib.resolve("folders.txt"));
      }
   }

   /** 0.2.1-dev.3: an older build's folders.txt: its first folder, Bitwig's default put there by the build, left out once. */
   static void oldDefault(Path lib) throws Exception {
      Path def = Files.createTempDirectory("pbdefault");
      Path mine = Files.createTempDirectory("pbmine3");
      Path other = Files.createTempDirectory("pbother3");
      Path list = lib.resolve("folders.txt");
      String head = "# Project Browser scans these folders, one a line; \"#off\" and a tab before a folder: not scanned.\n";
      Library.bitwigDefault = def::toFile;
      try {
         Library.myProjects = mine::toFile;
         Files.writeString(list, head + def + "\n" + other + "\n");             // as dev.1 wrote it
         List<Library.Folder> fl = Library.folderList();
         check(fl.size() == 2 && fl.get(0).path().equals(mine.toFile()) && fl.get(1).path().equals(other.toFile()),
               "older list: the default folder it starts with left out, My Projects + the one added: " + fl);
         String now = Files.readString(list);
         check(now.contains(Library.FROM_BITWIG) && !now.contains(def.toString()) && now.contains(other.toString()),
               "older list: written again, marked, without the default folder");
         check(Library.addFolder(def.toFile()) && Library.folderList().size() == 3, "the default folder added back by hand");
         Files.writeString(list, Files.readString(list).replace(other + "\n", "") + other + "\n");
         List<Library.Folder> kept = Library.folderList();
         check(kept.size() == 3 && kept.stream().anyMatch(f -> f.path().equals(def.toFile())),
               "a marked list: the default folder added by hand stays, even first: " + kept);

         Files.writeString(list, head + mine + "\n" + other + "\n");             // default = My Projects (unchanged)
         Library.bitwigDefault = mine::toFile;
         List<Library.Folder> same = Library.folderList();
         check(same.size() == 2 && same.get(0).path().equals(mine.toFile()) && same.get(0).on(),
               "older list whose default is My Projects: nothing left out");
         check(!Files.readString(list).contains(mine.toString()), "... and My Projects no longer written (it follows Bitwig)");

         Library.bitwigDefault = def::toFile;
         Files.writeString(list, head + other + "\n" + def + "\n");               // the default not first: added by hand
         check(Library.folderList().size() == 3, "older list with the default folder not first: kept");

         Library.myProjects = () -> null;                              // Bitwig's My Projects not known yet
         Files.writeString(list, head + def + "\n" + other + "\n");
         check(Library.folderList().size() == 2 && !Files.readString(list).contains(Library.FROM_BITWIG),
               "My Projects not known: nothing left out, nothing written (done at a later read)");
      } finally {
         Library.myProjects = () -> null;
         Library.bitwigDefault = () -> null;
         Files.deleteIfExists(list);
      }
   }

   /** 0.2.1-dev.4: stars set from the right-click menu, written as Project Preview writes them. */
   static void starsWritten() throws Exception {
      Path dir = Files.createTempDirectory("pbstars");
      java.io.File v = dir.resolve("Ünïcode song v2.bwproject").toFile();
      Files.writeString(v.toPath(), "x");
      java.io.File rating = Library.ratingFile(v);
      check(Library.writeStars(v, 3) && Files.readString(rating.toPath()).equals("3\n")
            && Library.readStars(rating) == 3, "3 stars written as Project Preview writes them (\"3\" and a new line)");
      check(Library.writeStars(v, 5) && Library.readStars(rating) == 5, "5 stars over 3");
      check(Library.writeStars(v, 0) && !rating.exists() && Library.readStars(rating) == 0, "no stars: the file removed");
      check(Library.writeStars(v, 0), "no stars again, no file: fine");
      check(Library.writeStars(v, 9) && !rating.exists(), "a number out of 1 to 5: no stars");
      check(!dir.resolve(rating.getName() + ".writing").toFile().exists(), "no passing file left beside it");
      java.io.File gone = dir.resolve("no such folder/x.bwproject").toFile();
      check(!Library.writeStars(gone, 2), "a folder that isn't there: not written, no throw");
   }
}
