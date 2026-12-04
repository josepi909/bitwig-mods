package io.github.josepi909.projectpreview;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a project file holds, for the Dashboard's preview: the Bitwig version that saved it, its tracks
 * (from the small metadata block at the start of the file), its tempo, its key and the plug-ins it uses
 * (from the document itself, read once in a stream: nothing of it is kept but this summary).
 *
 * A .bwproject starts with a 42-character header ("BtWg", format, serialization, the document's offset,
 * the plug-in states' offset), then a metadata object ("meta", fields given by name: application_version_name,
 * creator, structure = the track tree as a small document of its own, ...), then the document: objects
 * of numbered classes with numbered fields. Names used here: in the track tree, class 643 is a group
 * (field 2769 its name, 2766 its tracks, 2767 its effect tracks, 2768 its master), 647 an audio track,
 * 648 an instrument track, 649 a hybrid track, 650 an effect track, 651 a master. In the document, class 1217 is a
 * parameter of type tempo (field 701 its id, "TEMPO" for the transport's; 712 its value; Bitwig 4 leaves the id
 * empty, so there it is the parameter in field 529 of the transport, class 215), class 5541 the
 * project's key (5568 its root note, 0 = C; 5567 its scale as a mask of the twelve notes from the root),
 * classes 421, 1832 and 4114 plug-in devices (VST2, VST3, CLAP; field 154 the name, 155 the maker,
 * 157 the kind: 0 audio FX, 1 note FX, 2 instrument). Documents in other formats (Bitwig's encrypted
 * content) are not read.
 */
final class ProjectInfo {
   static final int GROUP = 0, INSTRUMENT = 1, AUDIO = 2, HYBRID = 3, FX = 4, OTHER = 5;     // track types
   static final int VST2 = 1, VST3 = 2, CLAP = 3;                                 // plug-in formats
   static final int AUDIO_FX = 0, NOTE_FX = 1, INSTRUMENT_KIND = 2;               // plug-in kinds

   /** A track of the tree, in order: its name, its type and how many groups it sits in. */
   static final class Track {
      final String name;
      final int type;
      final int depth;

      Track(String name, int type, int depth) {
         this.name = name;
         this.type = type;
         this.depth = depth;
      }
   }

   /** A plug-in the project uses, once per name and format, with how many devices use it. */
   static final class Plugin {
      final String name;
      final String maker;
      final int format;
      final int kind;
      int uses = 1;

      Plugin(String name, String maker, int format, int kind) {
         this.name = name;
         this.maker = maker;
         this.format = format;
         this.kind = kind;
      }
   }

   /** A cue marker in the arranger: where (in beats) and its name. */
   static final class Cue {
      final double position;
      final String name;

      Cue(double position, String name) {
         this.position = position;
         this.name = name;
      }
   }

   final String version;            // the Bitwig version that saved it; "" when not known
   final long modified;
   final List<Track> tracks;
   final double tempo;              // NaN when not known
   final int keyRoot;               // 0 = C ... 11 = B; -1 when the project has no key
   final int keyScale;              // the scale's notes as a mask, bit n = n semitones above the root
   final List<Plugin> plugins;
   final boolean documentRead;      // false: only the metadata could be read
   /**
    * The arranger's clips, one entry per track that has any, in the track list's order: start, length,
    * start, length… in beats.
    */
   final List<double[]> lanes;
   /**
    * Each lane's track, counting every track of the list in the same order (with clips or not): which of
    * the tracks' colours (see trackColours) is the lane's.
    */
   final int[] laneTracks;
   final int trackCount;            // the tracks counted so
   final List<Cue> cues;            // by position
   final double arrangementStart;   // beats; both 0 when the arranger is empty
   final double arrangementEnd;
   /**
    * The clip launcher: one entry per track that has launcher clips, in the track list's order, the scenes
    * (0 the first) its clips are in, ascending; launcherTracks: each row's track, counted as for laneTracks.
    */
   final List<int[]> launcher;
   final int[] launcherTracks;
   final List<String> scenes;       // the scenes' names, in order ("" when unnamed)
   final int sceneCount;            // the scenes, or more when a clip sits beyond the last one listed
   /**
    * Each track's colour as the file has it, counted as for laneTracks: 0xRRGGBB with alpha 0xFF, or 0 for
    * a track with no colour of its own.
    */
   final int[] trackColours;

   private ProjectInfo(String version, long modified, List<Track> tracks, double tempo, int keyRoot, int keyScale,
                       List<Plugin> plugins, boolean documentRead, List<double[]> lanes, int[] laneTracks,
                       int trackCount, List<Cue> cues, List<int[]> launcher, int[] launcherTracks,
                       List<String> scenes, int[] trackColours) {
      this.version = version;
      this.modified = modified;
      this.tracks = tracks;
      this.tempo = tempo;
      this.keyRoot = keyRoot;
      this.keyScale = keyScale;
      this.plugins = plugins;
      this.documentRead = documentRead;
      this.lanes = lanes;
      this.laneTracks = laneTracks;
      this.trackCount = trackCount;
      this.cues = cues;
      double start = Double.MAX_VALUE, end = 0;
      for (double[] lane : lanes) {
         for (int i = 0; i + 1 < lane.length; i += 2) {
            start = Math.min(start, lane[i]);
            end = Math.max(end, lane[i] + lane[i + 1]);
         }
      }
      if (end > 0) {
         for (Cue cue : cues) {
            start = Math.min(start, cue.position);
            end = Math.max(end, cue.position);
         }
      }
      this.arrangementStart = end > 0 ? Math.max(0, start) : 0;
      this.arrangementEnd = end;
      this.launcher = launcher;
      this.launcherTracks = launcherTracks;
      this.scenes = scenes;
      int count = scenes.size();
      for (int[] row : launcher) {
         if (row.length > 0) {
            count = Math.max(count, row[row.length - 1] + 1);
         }
      }
      this.sceneCount = count;
      this.trackColours = trackColours;
   }

   /** Whether the file gave any track a colour. */
   boolean coloured() {
      for (int c : trackColours) {
         if (c != 0) {
            return true;
         }
      }
      return false;
   }

   /** Whether the band has anything to draw: clips in the arranger or in the launcher. */
   boolean hasClips() {
      return !lanes.isEmpty() || !launcher.isEmpty();
   }

   /** The scenes that have a launcher clip, ascending (0 the first). */
   int[] usedScenes() {
      return launcher.stream().flatMapToInt(java.util.Arrays::stream).filter(s -> s >= 0).sorted().distinct().toArray();
   }

   /** The launcher's clips, counted. */
   int launcherClips() {
      int n = 0;
      for (int[] row : launcher) {
         n += row.length;
      }
      return n;
   }

   // ------------------------------------------------------------------ reading, cached

   private static final Map<String, ProjectInfo> CACHE = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, ProjectInfo> eldest) {
         return size() > 48;
      }
   });

   private static final ProjectInfo NONE = new ProjectInfo("", 0, List.of(), Double.NaN, -1, 0, List.of(), false,
         List.of(), new int[0], 0, List.of(), List.of(), new int[0], List.of(), new int[0]);

   static String key(File file) {
      return file.getAbsolutePath() + "|" + file.length() + "|" + file.lastModified();
   }

   /**
    * A position or length (in beats) the band can draw: a number, and within ten million beats either way
    * (some 58 days at 120 BPM). A damaged file, or a field Bitwig some day uses for something else, can give
    * anything; the band numbers bars up to the end, so a huge end would keep it numbering.
    */
   static boolean sane(double beats) {
      return Double.isFinite(beats) && Math.abs(beats) <= 1e7;
   }

   /** "6.0 Beta 4", "5.3.13", "6.1": the major and minor version, and the beta's number if any. */
   private static final java.util.regex.Pattern VERSION =
         java.util.regex.Pattern.compile("(\\d{1,4})\\.(\\d{1,4})(?:\\.\\d+)*(?:\\s+Beta\\s+(\\d{1,4}))?");

   /**
    * Whether the reader knows where this file keeps its arranger clips: files saved by Bitwig 4 and later
    * (the layouts are in Scan). Read offline (2026-12-03), every one of 6,943 projects saved by Bitwig 4.1
    * to 6.1.10 kept its arranger clips in a layout the reader knows; no older project was there to read.
    * An unknown version counts as readable.
    */
   boolean arrangerReadable() {
      java.util.regex.Matcher m = VERSION.matcher(version);
      return !m.lookingAt() || Integer.parseInt(m.group(1)) >= 4;
   }

   /** The summary if it has been read already (null: not yet; NONE is returned as null too). */
   static ProjectInfo cached(File file) {
      ProjectInfo info = CACHE.get(key(file));
      return info == NONE ? null : info;
   }

   static boolean isCached(File file) {
      return CACHE.containsKey(key(file));
   }

   /** Reads the file (slow: call off the UI thread); null when it is not a project that can be read. */
   static ProjectInfo read(File file) {
      String key = key(file);
      if (CACHE.containsKey(key)) {
         ProjectInfo info = CACHE.get(key);
         return info == NONE ? null : info;
      }
      ProjectInfo info = null;
      try {
         info = parse(file);
      } catch (Throwable t) {
         ProjectPreview.log("could not read " + file.getName(), t);
      }
      CACHE.put(key, info == null ? NONE : info);
      return info;
   }

   private static ProjectInfo parse(File file) throws IOException {
      if (file == null || !file.isFile() || file.length() < 42) {
         return null;
      }
      byte[] head = new byte[42];
      int objectOffset;
      long resources;
      int format;
      int serialization;
      try (InputStream in = new FileInputStream(file)) {
         if (in.readNBytes(head, 0, 42) != 42 || head[0] != 'B' || head[1] != 't' || head[2] != 'W' || head[3] != 'g') {
            return null;
         }
         String header = new String(head, StandardCharsets.US_ASCII);
         try {
            format = Integer.parseInt(header.substring(4, 8), 16);
            serialization = Integer.parseInt(header.substring(8, 12), 16);
            objectOffset = Integer.parseInt(header.substring(16, 24), 16);
            resources = Long.parseLong(header.substring(24, 40), 16);
         } catch (NumberFormatException e) {
            return null;
         }
      }
      if (format != 3 || serialization != 2 || objectOffset <= 42 || objectOffset > file.length()) {
         return null;                                                // another format: not read
      }

      // the metadata block, between the header and the document
      String version = "";
      List<Track> tracks = new ArrayList<>();
      byte[] meta;
      try (InputStream in = new FileInputStream(file)) {
         in.skipNBytes(42);
         meta = in.readNBytes(Math.min(objectOffset - 42, 4 << 20));
      }
      try {
         Obj m = new TreeReader(meta, 0).object();
         Object v = m.get("application_version_name");
         if (v instanceof String s) {
            version = s;
         }
         if (m.get("structure") instanceof byte[] structure) {
            tracks(structure, tracks);
         }
      } catch (RuntimeException e) {
         ProjectPreview.log("could not read the metadata of " + file.getName(), e);
      }

      // the document, streamed
      long end = resources > objectOffset && resources < file.length() ? resources : file.length();
      Scan scan = new Scan();
      boolean documentRead = false;
      try (Stream in = new Stream(new FileInputStream(file), end)) {
         in.skip(objectOffset);
         scan.in = in;
         scan.object(in.i32(), -1, -1);
         documentRead = true;
      } catch (RuntimeException | IOException e) {
         ProjectPreview.log("could not read the document of " + file.getName(), e);
      }
      List<double[]> lanes = new ArrayList<>();
      if (documentRead && scan.rootGroup >= 0) {
         scan.lanes(scan.rootGroup, lanes, 0);
      }
      List<Cue> cues = new ArrayList<>(scan.cues);
      cues.sort(Comparator.comparingDouble(c -> c.position));
      double tempo = Double.isNaN(scan.tempo) ? scan.transportTempo : scan.tempo;
      return new ProjectInfo(version, file.lastModified(), tracks, tempo, scan.keyRoot, scan.keyScale,
            new ArrayList<>(scan.plugins.values()), documentRead, lanes,
            scan.laneTracks.stream().mapToInt(Integer::intValue).toArray(), scan.trackCount, cues,
            scan.launcher, scan.launcherTracks.stream().mapToInt(Integer::intValue).toArray(),
            documentRead ? List.copyOf(scan.scenes) : List.of(),
            scan.colours.stream().mapToInt(Integer::intValue).toArray());
   }

   // ------------------------------------------------------------------ the track tree

   private static void tracks(byte[] doc, List<Track> out) {
      if (doc.length < 43 || doc[0] != 'B' || doc[1] != 't' || doc[2] != 'W' || doc[3] != 'g') {
         return;
      }
      int offset = Integer.parseInt(new String(doc, 16, 8, StandardCharsets.US_ASCII), 16);
      Obj root = new TreeReader(doc, offset).object();
      if (root.get(2770) instanceof Obj project) {               // the project's own group
         group(project, 0, out);
      }
   }

   private static void group(Obj group, int depth, List<Track> out) {
      if (group.get(2766) instanceof List<?> list) {
         for (Object o : list) {
            if (o instanceof Obj track) {
               int type = switch (track.cls) {
                  case 643 -> GROUP;
                  case 647 -> AUDIO;
                  case 648 -> INSTRUMENT;
                  case 649 -> HYBRID;
                  case 650 -> FX;
                  default -> OTHER;
               };
               if (track.cls == 651) {
                  continue;                                       // a master
               }
               out.add(new Track(track.string(2769), type, depth));
               if (type == GROUP) {
                  group(track, depth + 1, out);
               }
            }
         }
      }
      if (group.get(2767) instanceof List<?> fx) {                  // the group's effect tracks
         for (Object o : fx) {
            if (o instanceof Obj track) {
               out.add(new Track(track.string(2769), FX, depth));
            }
         }
      }
   }

   /** An object of a small document, with every field kept: by number, or by name for named fields. */
   static final class Obj {
      final int cls;
      final Map<Object, Object> fields = new HashMap<>();

      Obj(int cls) {
         this.cls = cls;
      }

      Object get(Object field) {
         return fields.get(field);
      }

      String string(Object field) {
         return fields.get(field) instanceof String s ? s : "";
      }
   }

   /** Reads a small document (the metadata, the track tree) into Obj trees. */
   static final class TreeReader {
      private final byte[] d;
      private int p;

      TreeReader(byte[] data, int start) {
         d = data;
         p = start;
      }

      private void need(long n) {
         if (n < 0 || p + n > d.length) {
            throw new IllegalStateException("truncated at " + p);
         }
      }

      int u8() {
         need(1);
         return d[p++] & 0xFF;
      }

      int i16() {
         need(2);
         int v = (short) (((d[p] & 0xFF) << 8) | (d[p + 1] & 0xFF));
         p += 2;
         return v;
      }

      int i32() {
         need(4);
         int v = ((d[p] & 0xFF) << 24) | ((d[p + 1] & 0xFF) << 16) | ((d[p + 2] & 0xFF) << 8) | (d[p + 3] & 0xFF);
         p += 4;
         return v;
      }

      long i64() {
         long hi = i32() & 0xFFFFFFFFL;
         return (hi << 32) | (i32() & 0xFFFFFFFFL);
      }

      byte[] bytes(int n) {
         need(n);
         byte[] b = new byte[n];
         System.arraycopy(d, p, b, 0, n);
         p += n;
         return b;
      }

      void skip(long n) {
         need(n);
         p += (int) n;
      }

      String string() {
         int raw = i32();
         int n = raw & 0x7FFFFFFF;
         boolean wide = (raw & 0x80000000) != 0;
         need(wide ? 2L * n : n);
         String s = new String(d, p, wide ? 2 * n : n, wide ? StandardCharsets.UTF_16BE : StandardCharsets.ISO_8859_1);
         p += wide ? 2 * n : n;
         return s;
      }

      Obj object() {
         return object(i32());
      }

      Obj object(int cls) {
         if (cls == 4) {
            string();                                  // a class given by name
         }
         Obj o = new Obj(cls);
         int next = i32();
         while (next != 0) {
            Object field = next;
            if (next == 1) {
               field = string();                       // a field given by name
            }
            Object value = value(u8());
            if (value != null) {
               o.fields.put(field, value);
            }
            next = i32();
         }
         return o;
      }

      private Object value(int tag) {
         switch (tag) {
            case 1, 5: return (long) u8();
            case 2: return (long) i16();
            case 3, 11, 12: return (long) i32();
            case 6: return (double) Float.intBitsToFloat(i32());
            case 4: return i64();
            case 7: return Double.longBitsToDouble(i64());
            case 8: return string();
            case 9: return object(i32());
            case 10: return null;
            case 13, 17: return bytes(i32());
            case 14: skip(2L * i32()); return null;
            case 15, 23: skip(4L * i32()); return null;
            case 16, 24: skip(8L * i32()); return null;
            case 18: {
               List<Object> list = new ArrayList<>();
               int next = i32();
               while (next != 3) {
                  if (next == 1 || next == 2) {
                     i32();                            // an object written earlier, by number
                  } else if (next == 5) {
                     relative(list);
                  } else if (next != 0) {
                     list.add(object(next));
                  }
                  next = i32();
               }
               return list;
            }
            case 20: {
               Map<String, Object> map = new LinkedHashMap<>();
               if (u8() != 0) {
                  while (true) {
                     String k = string();
                     map.put(k, object(i32()));
                     if (u8() == 0) {
                        break;
                     }
                  }
               }
               return map;
            }
            case 21, 22: skip(16); return null;
            case 25: {
               int n = i32();
               String[] strings = new String[Math.max(0, n)];
               for (int i = 0; i < n; i++) {
                  strings[i] = string();
               }
               return strings;
            }
            case 26: {
               List<Object> one = new ArrayList<>(1);
               relative(one);
               return one.isEmpty() ? null : one.get(0);
            }
            default:
               throw new IllegalStateException("unknown value tag " + tag + " at " + (p - 1));
         }
      }

      private void relative(List<Object> into) {
         int disc = i32();
         if (disc == 1) {
            i32();
         } else {
            into.add(object(disc));
         }
         string();
      }
   }

   // ------------------------------------------------------------------ the document, streamed

   /** A buffered, forward-only reader over the file, up to the end of the document. */
   static final class Stream implements AutoCloseable {
      private final InputStream in;
      private final byte[] buf = new byte[1 << 16];
      private int at;
      private int len;
      private long pos;                    // the file position of buf[at]
      private final long end;

      Stream(InputStream in, long end) {
         this.in = in;
         this.end = end;
      }

      private void fill(int n) {
         if (len - at >= n) {
            return;
         }
         if (pos + n > end) {
            throw new IllegalStateException("past the end of the document at " + pos);
         }
         System.arraycopy(buf, at, buf, 0, len - at);
         len -= at;
         at = 0;
         try {
            while (len < n) {
               int r = in.read(buf, len, buf.length - len);
               if (r < 0) {
                  throw new IllegalStateException("truncated at " + pos);
               }
               len += r;
            }
         } catch (IOException e) {
            throw new IllegalStateException(e);
         }
      }

      int u8() {
         fill(1);
         pos++;
         return buf[at++] & 0xFF;
      }

      int i16() {
         fill(2);
         int v = (short) (((buf[at] & 0xFF) << 8) | (buf[at + 1] & 0xFF));
         at += 2;
         pos += 2;
         return v;
      }

      int i32() {
         fill(4);
         int v = ((buf[at] & 0xFF) << 24) | ((buf[at + 1] & 0xFF) << 16) | ((buf[at + 2] & 0xFF) << 8) | (buf[at + 3] & 0xFF);
         at += 4;
         pos += 4;
         return v;
      }

      long i64() {
         long hi = i32() & 0xFFFFFFFFL;
         return (hi << 32) | (i32() & 0xFFFFFFFFL);
      }

      void skip(long n) {
         if (n < 0 || pos + n > end) {
            throw new IllegalStateException("bad length at " + pos);
         }
         long inBuf = Math.min(n, len - at);
         at += (int) inBuf;
         pos += inBuf;
         long rest = n - inBuf;
         try {
            while (rest > 0) {
               long s = in.skip(rest);
               if (s <= 0) {
                  if (in.read() < 0) {
                     throw new IllegalStateException("truncated at " + pos);
                  }
                  s = 1;
               }
               rest -= s;
               pos += s;
            }
         } catch (IOException e) {
            throw new IllegalStateException(e);
         }
      }

      /** A string, or null when skipped (keep = false). */
      String string(boolean keep) {
         int raw = i32();
         long n = raw & 0x7FFFFFFFL;
         boolean wide = (raw & 0x80000000) != 0;
         long bytes = wide ? 2 * n : n;
         if (!keep || bytes > buf.length) {
            skip(bytes);
            return null;
         }
         fill((int) bytes);
         String s = new String(buf, at, (int) bytes, wide ? StandardCharsets.UTF_16BE : StandardCharsets.ISO_8859_1);
         at += (int) bytes;
         pos += bytes;
         return s;
      }

      @Override
      public void close() throws IOException {
         in.close();
      }
   }

   /**
    * Walks the document once, noting the tempo, the key, the plug-ins, the arranger's clips and the cue
    * markers as each object ends. Document classes used for the arrangement: 477 a group track (field 1246
    * its tracks, 1247 its effect tracks; the project's root group is field 1245 of the root object), 144 a
    * track. A track's arranger lane is class 82: its field 11256 (class 3831) field 11662 in files saved by
    * Bitwig 6, its field 349 (class 225) field 568 in files saved by Bitwig 4 and 5. The lane's field 543
    * lists its arranger clips: class 71 a note clip, 238 an audio clip (5482 and 5483 in files saved by the
    * 6.0 Betas 1 to 4), each with field 687 the start and 38 the length, in beats. The launcher's clips are
    * elsewhere (3831's field 11663; the track's field 350 before Bitwig 6) and are left out. Class 618
    * field 543 lists the cue markers, class 614 (687 the position, 2443 the name). The launcher is class 30,
    * the track's field 350 (Bitwig 4, 5) or 3831's field 11663 (Bitwig 6); its field 561 lists one slot
    * (class 227) per scene, in order, and a slot's field 576 holds its clip, if any. The scenes are listed
    * by class 269's field 659, class 109 each (265 the name): the root group's field 1250 holds that list
    * in Bitwig 4 and 5, its field 11259 (class 3833) field 11739 in Bitwig 6. Objects are numbered in
    * the order they start; a reference is such a number.
    */
   private static final class Scan {
      Stream in;
      double tempo = Double.NaN;
      double transportTempo = Double.NaN;                            // Bitwig 4's (its parameters have no ids)
      int keyRoot = -1;
      int keyScale = 0;
      final Map<String, Plugin> plugins = new LinkedHashMap<>();

      private int count;                                             // objects started so far
      private int[] stackClass = new int[128];                       // the objects being read, outermost first
      private int[] stackField = new int[128];                       // the field each was reached by
      private int depth;
      private int track = -1;                                        // the innermost track being read
      final Map<Integer, List<Double>> clips = new HashMap<>();      // track number: start, length, …
      final Map<Integer, List<Integer>> groupTracks = new HashMap<>();
      final Map<Integer, List<Integer>> groupEffects = new HashMap<>();
      final Set<Integer> trackObjects = new HashSet<>();
      int rootGroup = -1;
      final List<Cue> cues = new ArrayList<>();
      int trackCount;                                                // tracks counted by lanes(), in order
      final List<Integer> laneTracks = new ArrayList<>();            // each lane's track, so counted
      final Map<Integer, List<Integer>> slots = new HashMap<>();     // track number: its launcher clips' scenes
      final List<int[]> launcher = new ArrayList<>();                // made by lanes(), as the lanes are
      final List<Integer> launcherTracks = new ArrayList<>();
      final List<String> scenes = new ArrayList<>();
      final Map<Integer, Integer> trackColour = new HashMap<>();     // track number: its colour (field 1356)
      final List<Integer> colours = new ArrayList<>();               // each track's colour, counted by lanes()
      private int nextSlot = -1;                                     // a launcher slot about to start: its scene
      private int slot = -1;                                         // the launcher slot being read: its scene

      /** The tracks under a group, in the track list's order, as lanes (those with arranger clips). */
      void lanes(int group, List<double[]> out, int level) {
         if (level > 32) {
            return;
         }
         for (int member : groupTracks.getOrDefault(group, List.of())) {
            if (groupTracks.containsKey(member)) {
               lanes(member, out, level + 1);
            } else if (trackObjects.contains(member)) {
               lane(member, out);
            }
         }
         for (int effect : groupEffects.getOrDefault(group, List.of())) {
            if (trackObjects.contains(effect)) {
               lane(effect, out);
            }
         }
      }

      private void lane(int trackNumber, List<double[]> out) {
         int ordinal = trackCount++;
         colours.add(trackColour.getOrDefault(trackNumber, 0));
         List<Integer> inSlots = slots.get(trackNumber);
         if (inSlots != null && !inSlots.isEmpty()) {
            launcher.add(inSlots.stream().mapToInt(Integer::intValue).sorted().distinct().toArray());
            launcherTracks.add(ordinal);
         }
         List<Double> list = clips.get(trackNumber);
         if (list == null || list.isEmpty()) {
            return;
         }
         double[] lane = new double[list.size()];
         for (int i = 0; i < lane.length; i++) {
            lane[i] = list.get(i);
         }
         out.add(lane);
         laneTracks.add(ordinal);
      }

      /**
       * One object; parent: its parent object's class (-1 for the root); via: the parent's field holding
       * it. Returns the object's number.
       */
      int object(int cls, int parent, int via) {
         if (cls == 4) {
            in.string(false);
         }
         int self = ++count;
         if (depth == stackClass.length) {
            stackClass = Arrays.copyOf(stackClass, depth * 2);
            stackField = Arrays.copyOf(stackField, depth * 2);
         }
         stackClass[depth] = cls;
         stackField[depth] = via;
         depth++;
         int outerTrack = track;
         int outerSlot = slot;
         int listed = nextSlot;                                      // set by the slots' list just before
         nextSlot = -1;
         if (cls == 227) {
            slot = listed;
         }
         List<Integer> members = null, effects = null;
         if (cls == 144) {
            track = self;
            trackObjects.add(self);
         } else if (cls == 477) {
            members = new ArrayList<>();
            effects = new ArrayList<>();
            groupTracks.put(self, members);
            groupEffects.put(self, effects);
            if (via == 1245 && rootGroup < 0) {
               rootGroup = self;
            }
         }
         double position = Double.NaN, length = Double.NaN;     // fields 687, 38
         String cueName = null;                                  // field 2443
         String sceneName = null;                                // field 265
         String name = null, maker = null, id = null;
         int kind = -1;
         long number = Long.MIN_VALUE;          // field 457, a small number (the key's parts)
         double value = Double.NaN;              // field 712, a parameter's value
         int colour = 0;                         // field 1356 of a track, its colour
         int next = in.i32();
         while (next != 0) {
            int field = next;
            if (next == 1) {
               in.string(false);
               field = -1;
            }
            int tag = in.u8();
            switch (tag) {
               case 1, 5 -> {
                  int b = in.u8();
                  if (field == 157) {
                     kind = b;
                  } else if (field == 457) {
                     number = b;
                  }
               }
               case 2 -> {
                  int s = in.i16();
                  if (field == 457) {
                     number = s & 0xFFFF;
                  }
               }
               case 3, 11, 12 -> {
                  int v = in.i32();
                  if (field == 457) {
                     number = v;
                  }
               }
               case 6 -> in.skip(4);
               case 4 -> in.skip(8);
               case 7 -> {
                  double d = Double.longBitsToDouble(in.i64());
                  if (field == 712) {
                     value = d;
                  } else if (field == 687) {
                     position = d;
                  } else if (field == 38) {
                     length = d;
                  }
               }
               case 8 -> {
                  boolean keep = field == 154 || field == 155 || field == 701 || (field == 2443 && cls == 614)
                        || (field == 265 && cls == 109);
                  String s = in.string(keep);
                  if (field == 154) {
                     name = s;
                  } else if (field == 155) {
                     maker = s;
                  } else if (field == 701) {
                     id = s;
                  } else if (field == 2443) {
                     cueName = s;
                  } else if (field == 265) {
                     sceneName = s;
                  }
               }
               case 9 -> object(in.i32(), cls, field);
               case 10 -> { }
               case 13, 17 -> in.skip(in.i32() & 0xFFFFFFFFL);
               case 14 -> in.skip(2L * (in.i32() & 0xFFFFFFFFL));
               case 15, 23 -> in.skip(4L * (in.i32() & 0xFFFFFFFFL));
               case 16, 24 -> in.skip(8L * (in.i32() & 0xFFFFFFFFL));
               case 18 -> {
                  List<Integer> into = members == null ? null : field == 1246 ? members : field == 1247 ? effects : null;
                  boolean launcherSlots = cls == 30 && field == 561;      // one per scene, empty ones too
                  int index = 0;
                  int item = in.i32();
                  while (item != 3) {
                     if (item == 1 || item == 2) {
                        int ref = in.i32();
                        if (into != null) {
                           into.add(ref);
                        }
                     } else if (item == 5) {
                        relative(cls, field);
                     } else if (item != 0) {
                        if (launcherSlots) {
                           nextSlot = index;
                        }
                        int n = object(item, cls, field);
                        if (into != null) {
                           into.add(n);
                        }
                     }
                     index++;
                     item = in.i32();
                  }
               }
               case 20 -> {
                  if (in.u8() != 0) {
                     while (true) {
                        in.string(false);
                        object(in.i32(), cls, field);
                        if (in.u8() == 0) {
                           break;
                        }
                     }
                  }
               }
               case 21 -> in.skip(16);                                  // an id
               case 22 -> {                                             // a colour: red, green, blue, alpha
                  float r = Float.intBitsToFloat(in.i32()), g = Float.intBitsToFloat(in.i32());
                  float b = Float.intBitsToFloat(in.i32()), a = Float.intBitsToFloat(in.i32());
                  if (cls == 144 && field == 1356) {
                     colour = rgb(r, g, b, a);
                  }
               }
               case 25 -> {
                  int n = in.i32();
                  for (int i = 0; i < n; i++) {
                     in.string(false);
                  }
               }
               case 26 -> relative(cls, field);
               default -> throw new IllegalStateException("unknown value tag " + tag + " at " + (in.pos - 1));
            }
            next = in.i32();
         }

         // the object is complete
         if (cls == 1217 && "TEMPO".equals(id) && Double.isNaN(tempo) && !Double.isNaN(value)) {
            tempo = value;
         } else if (cls == 1217 && parent == 215 && via == 529 && Double.isNaN(transportTempo) && !Double.isNaN(value)) {
            transportTempo = value;
         } else if (cls == 5568 && parent == 5541 && keyRoot < 0 && number != Long.MIN_VALUE) {
            keyRoot = (int) number;
         } else if (cls == 5567 && parent == 5541 && keyScale == 0 && number != Long.MIN_VALUE) {
            keyScale = (int) number;
         } else if ((cls == 421 || cls == 1832 || cls == 4114) && name != null && !name.isEmpty()) {
            int format = cls == 421 ? VST2 : cls == 1832 ? VST3 : CLAP;
            String k = name + "|" + format;
            Plugin p = plugins.get(k);
            if (p == null) {
               plugins.put(k, new Plugin(name, maker == null ? "" : maker, format, kind));
            } else {
               p.uses++;
            }
         } else if (clip(cls) && via == 543 && depth >= 4 && track >= 0 && arrangerLane(depth - 2)
               && sane(position) && sane(length) && length > 0) {
            List<Double> list = clips.computeIfAbsent(track, k -> new ArrayList<>());
            list.add(position);
            list.add(length);
         } else if (cls == 614 && via == 543 && depth >= 2 && stackClass[depth - 2] == 618 && sane(position)) {
            cues.add(new Cue(position, cueName == null ? "" : cueName));
         } else if (cls == 109 && via == 659 && rootScenes(depth - 2) && scenes.size() < 4096) {
            scenes.add(sceneName == null ? "" : sceneName);
         } else if (via == 576 && slot >= 0 && slot < 4096 && track >= 0 && launcherSlot(depth - 2)) {
            slots.computeIfAbsent(track, k -> new ArrayList<>()).add(slot);
         }
         if (cls == 144 && colour != 0) {
            trackColour.put(self, colour);
         }
         slot = outerSlot;
         track = outerTrack;
         depth--;
         return self;
      }

      /** A colour of four fractions as 0xFFRRGGBB; 0 when it is unset (alpha 0) or not a colour. */
      private static int rgb(float r, float g, float b, float a) {
         if (!(a > 0) || !(r >= 0 && r <= 1 && g >= 0 && g <= 1 && b >= 0 && b <= 1)) {
            return 0;
         }
         return 0xFF000000 | Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
      }

      /** An arranger clip's class: 71 a note clip, 238 an audio clip; 5482 and 5483 in the 6.0 Betas 1 to 4. */
      private static boolean clip(int cls) {
         return cls == 71 || cls == 238 || cls == 5482 || cls == 5483;
      }

      /** Whether the object at stack index i is a track's arranger lane, in a layout the reader knows. */
      private boolean arrangerLane(int i) {
         if (i < 2 || stackClass[i] != 82 || stackClass[i - 2] != 144) {
            return false;
         }
         return stackField[i] == 11662 && stackClass[i - 1] == 3831 && stackField[i - 1] == 11256     // Bitwig 6
               || stackField[i] == 568 && stackClass[i - 1] == 225 && stackField[i - 1] == 349;     // Bitwig 4, 5
      }

      /**
       * Whether the object at stack index i is the project's scene list (class 269): the root group's field
       * 1250 (Bitwig 4, 5), or its field 11259 (class 3833) field 11739 (Bitwig 6). Groups have lists of their
       * own, and the transport a copy; only the root group's is taken.
       */
      private boolean rootScenes(int i) {
         if (i < 1 || stackClass[i] != 269) {
            return false;
         }
         return stackField[i] == 1250 && stackClass[i - 1] == 477 && stackField[i - 1] == 1245                 // Bitwig 4, 5
               || i >= 2 && stackField[i] == 11739 && stackClass[i - 1] == 3833 && stackField[i - 1] == 11259
               && stackClass[i - 2] == 477 && stackField[i - 2] == 1245;                                       // Bitwig 6
      }

      /** Whether the object at stack index i is a slot of a track's clip launcher, in a layout the reader knows. */
      private boolean launcherSlot(int i) {
         if (i < 2 || stackClass[i] != 227 || stackField[i] != 561 || stackClass[i - 1] != 30) {
            return false;
         }
         return stackField[i - 1] == 350 && stackClass[i - 2] == 144                                   // Bitwig 4, 5
               || i >= 3 && stackField[i - 1] == 11663 && stackClass[i - 2] == 3831 && stackField[i - 2] == 11256
               && stackClass[i - 3] == 144;                                                            // Bitwig 6
      }

      private void relative(int parent, int via) {
         int disc = in.i32();
         if (disc == 1) {
            in.i32();
         } else {
            object(disc, parent, via);
         }
         in.string(false);
      }
   }

   // ------------------------------------------------------------------ names

   private static final String[] NOTES = {"C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B"};

   /** "Bb minor", "E lydian"; "" for no key (or the chromatic scale). */
   String keyName() {
      if (keyRoot < 0 || keyRoot > 11 || keyScale == 0 || keyScale == 4095) {
         return "";
      }
      String scale = switch (keyScale) {
         case 2741 -> "major";
         case 1453 -> "minor";
         case 1709 -> "dorian";
         case 1451 -> "phrygian";
         case 2773 -> "lydian";
         case 1717 -> "mixolydian";
         case 1387 -> "locrian";
         case 2477 -> "harmonic minor";
         case 2733 -> "melodic minor";
         case 661 -> "major pentatonic";
         case 1193 -> "minor pentatonic";
         default -> "";
      };
      return NOTES[keyRoot] + (scale.isEmpty() ? "" : " " + scale);
   }

   /** The tempo as Bitwig's transport shows it: "127.00"; "" when not known. */
   String tempoDisplay() {
      if (Double.isNaN(tempo) || tempo <= 0) {
         return "";
      }
      return String.format(java.util.Locale.ROOT, "%.2f", tempo);
   }

   String tempoText() {
      if (Double.isNaN(tempo) || tempo <= 0) {
         return "";
      }
      double r = Math.round(tempo * 100) / 100.0;
      return (r == Math.rint(r) ? String.valueOf((long) r) : String.valueOf(r)) + " BPM";
   }
}
