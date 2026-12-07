package io.github.josepi909.projectpreview;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A WAV or AIFF file as the mod reads it itself (0.2.0-dev.13): where its samples are and how they are kept,
 * from its header alone. For the takes' own light strip and player: "some of the files from the secondary
 * folder are very large ... i think its trying to load into memory ... make sure change recordings is
 * instant..and viewable" (Bitwig's preview player loads a whole file into the audio engine and analyses it
 * before it shows or plays it: 2 to 28 seconds a file in his log, and the engine stumbled), and "aiff are not
 * playing in player". Nothing of the file is held in memory: a waveform is a few thousand short reads spread
 * over the file (peaks), and playing reads it as it goes (Player).
 *
 * Read: WAV (RIFF, and RF64 / BW64 for files over 4 GB) with whole-number samples of 8, 16, 24 or 32 bits or
 * floats of 32 or 64; AIFF, and AIFF-C kept as plain samples (NONE, twos, sowt, in24, in32, fl32, fl64).
 * Anything else (a packed format, MP3, FLAC, ...) is not a Sound: of() gives null, and Bitwig's player has it.
 */
final class Sound {
   final File file;
   final long dataStart;                      // where the samples start in the file
   final long frames;                         // how many there are (a frame: one sample of each channel)
   final int channels;
   final int bytes;                           // a sample's bytes: 1, 2, 3, 4 or 8
   final int frameSize;                       // channels * bytes
   final double rate;                         // frames a second
   final boolean bigEndian;
   final boolean floating;
   final boolean unsigned;                    // WAV's 8-bit samples

   private Sound(File file, long dataStart, long frames, int channels, int bytes, double rate, boolean bigEndian,
                 boolean floating, boolean unsigned) {
      this.file = file;
      this.dataStart = dataStart;
      this.frames = frames;
      this.channels = channels;
      this.bytes = bytes;
      this.frameSize = channels * bytes;
      this.rate = rate;
      this.bigEndian = bigEndian;
      this.floating = floating;
      this.unsigned = unsigned;
   }

   /** Its length in seconds. */
   double seconds() {
      return frames / rate;
   }

   // ------------------------------------------------------------------ reading the header

   private static final int KEPT = 5000;      // headers held (the takes listed lately)

   /** A header as it was read: the file's size and time then, and the Sound (null: not one). */
   private record Read(long size, long modified, Sound sound) {
   }

   private static final Map<String, Read> READ = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, Read> eldest) {
         return size() > KEPT;
      }
   });

   /**
    * The file as a Sound, or null when it isn't one the mod reads. Its header is read once (again when the
    * file's size or time changes): off the UI thread the first time (the takes are listed there).
    */
   static Sound of(File file) {
      try {
         String path = file.getPath();
         long size = file.length();
         long modified = file.lastModified();
         Read known = READ.get(path);
         if (known != null && known.size() == size && known.modified() == modified) {
            return known.sound();
         }
         Sound sound = null;
         try {
            sound = read(file, size);
         } catch (Throwable t) {
            ProjectPreview.once("reading a recording's header", t);
         }
         READ.put(path, new Read(size, modified, sound));
         return sound;
      } catch (Throwable t) {
         ProjectPreview.once("looking at a recording", t);
         return null;
      }
   }

   private static Sound read(File file, long length) throws IOException {
      if (length < 44 || !file.isFile()) {
         return null;
      }
      try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
         byte[] head = new byte[12];
         in.readFully(head);
         String root = ascii(head, 0);
         String form = ascii(head, 8);
         if ((root.equals("RIFF") || root.equals("RF64") || root.equals("BW64")) && form.equals("WAVE")) {
            return wav(in, file, length);
         }
         if (root.equals("FORM") && (form.equals("AIFF") || form.equals("AIFC"))) {
            return aiff(in, file, length, form.equals("AIFC"));
         }
         return null;
      }
   }

   private static String ascii(byte[] b, int at) {
      return new String(b, at, 4, StandardCharsets.ISO_8859_1);
   }

   private static long u32le(byte[] b, int at) {
      return (b[at] & 0xFFL) | (b[at + 1] & 0xFFL) << 8 | (b[at + 2] & 0xFFL) << 16 | (b[at + 3] & 0xFFL) << 24;
   }

   private static long u32be(byte[] b, int at) {
      return (b[at] & 0xFFL) << 24 | (b[at + 1] & 0xFFL) << 16 | (b[at + 2] & 0xFFL) << 8 | (b[at + 3] & 0xFFL);
   }

   private static int u16le(byte[] b, int at) {
      return (b[at] & 0xFF) | (b[at + 1] & 0xFF) << 8;
   }

   private static int u16be(byte[] b, int at) {
      return (b[at] & 0xFF) << 8 | (b[at + 1] & 0xFF);
   }

   private static long u64le(byte[] b, int at) {
      return u32le(b, at) | u32le(b, at + 4) << 32;
   }

   /** A WAV's chunks, up to its samples: "fmt " says how they are kept, "ds64" the sizes of a file over 4 GB. */
   private static Sound wav(RandomAccessFile in, File file, long length) throws IOException {
      long pos = 12;
      long data64 = -1;
      int tag = 0, channels = 0, align = 0, bits = 0;
      double rate = 0;
      byte[] chunk = new byte[8];
      byte[] body = new byte[40];
      for (int guard = 0; guard < 4096 && pos + 8 <= length; guard++) {
         in.seek(pos);
         in.readFully(chunk);
         String id = ascii(chunk, 0);
         long size = u32le(chunk, 4);
         if (id.equals("ds64") && size >= 24) {
            in.readFully(body, 0, 24);
            data64 = u64le(body, 8);
         } else if (id.equals("fmt ") && size >= 16) {
            int n = (int) Math.min(size, body.length);
            in.readFully(body, 0, n);
            tag = u16le(body, 0);
            channels = u16le(body, 2);
            rate = u32le(body, 4);
            align = u16le(body, 12);
            bits = u16le(body, 14);
            if (tag == 0xFFFE && n >= 26) {
               tag = u16le(body, 24);                                  // WAVE_FORMAT_EXTENSIBLE: the real one
            }
         } else if (id.equals("data")) {
            long start = pos + 8;
            long bytesHeld = size == 0xFFFFFFFFL && data64 > 0 ? data64 : size;
            if (bytesHeld <= 0 || start + bytesHeld > length) {
               bytesHeld = length - start;                             // a header not finished, or a wrong one
            }
            boolean floating = tag == 3;
            int sample = (bits + 7) / 8;
            boolean kept = tag == 1 && (bits == 8 || bits == 16 || bits == 24 || bits == 32)
                  || floating && (bits == 32 || bits == 64);
            if (!kept || channels < 1 || channels > 64 || rate < 1000 || align != channels * sample) {
               return null;
            }
            return new Sound(file, start, bytesHeld / align, channels, sample, rate, false, floating, bits == 8);
         }
         if (size == 0xFFFFFFFFL) {
            return null;                                               // only the samples may be that long
         }
         pos += 8 + size + (size & 1);
      }
      return null;
   }

   /** An AIFF's chunks, all of them (its "COMM" may come after its samples, "SSND"). */
   private static Sound aiff(RandomAccessFile in, File file, long length, boolean aifc) throws IOException {
      long pos = 12;
      int channels = 0, bits = 0;
      long frames = -1;
      double rate = 0;
      String packing = "NONE";
      long start = -1;
      byte[] chunk = new byte[8];
      byte[] body = new byte[22];
      for (int guard = 0; guard < 4096 && pos + 8 <= length; guard++) {
         in.seek(pos);
         in.readFully(chunk);
         String id = ascii(chunk, 0);
         long size = u32be(chunk, 4);
         if (id.equals("COMM") && size >= 18) {
            int n = (int) Math.min(size, body.length);
            in.readFully(body, 0, n);
            channels = u16be(body, 0);
            frames = u32be(body, 2);
            bits = u16be(body, 6);
            rate = extended(body, 8);
            if (aifc && n >= 22) {
               packing = ascii(body, 18);
            }
         } else if (id.equals("SSND") && size >= 8) {
            in.readFully(body, 0, 8);
            start = pos + 16 + u32be(body, 0);
         }
         pos += 8 + size + (size & 1);
      }
      boolean floating = packing.equalsIgnoreCase("fl32") || packing.equalsIgnoreCase("fl64");
      boolean little = packing.equals("sowt");
      boolean plain = packing.equals("NONE") || packing.equals("twos") || packing.equals("in24")
            || packing.equals("in32") || little;
      int sample = (bits + 7) / 8;
      boolean kept = floating ? bits == 32 || bits == 64 : plain && sample >= 1 && sample <= 4;
      if (!kept || start < 0 || start >= length || channels < 1 || channels > 64 || rate < 1000) {
         return null;
      }
      long held = (length - start) / ((long) channels * sample);
      long count = frames > 0 ? Math.min(frames, held) : held;
      return new Sound(file, start, count, channels, sample, rate, !little, floating, false);
   }

   /** An 80-bit extended number (AIFF's sample rate). */
   private static double extended(byte[] b, int at) {
      int exponent = (b[at] & 0x7F) << 8 | (b[at + 1] & 0xFF);
      long hi = u32be(b, at + 2);
      long lo = u32be(b, at + 6);
      double mantissa = hi * 4294967296.0 + lo;
      return exponent == 0 && mantissa == 0 ? 0 : Math.scalb(mantissa, exponent - 16383 - 63);
   }

   // ------------------------------------------------------------------ samples

   /** One sample of a buffer read from the file, -1 to 1. */
   float sample(byte[] b, int at) {
      switch (bytes) {
         case 1:
            return unsigned ? ((b[at] & 0xFF) - 128) / 128f : b[at] / 128f;
         case 2:
            return (bigEndian ? b[at] << 8 | b[at + 1] & 0xFF : b[at + 1] << 8 | b[at] & 0xFF) / 32768f;
         case 3:
            return (bigEndian ? b[at] << 16 | (b[at + 1] & 0xFF) << 8 | b[at + 2] & 0xFF
                  : b[at + 2] << 16 | (b[at + 1] & 0xFF) << 8 | b[at] & 0xFF) / 8388608f;
         case 4: {
            int v = bigEndian ? b[at] << 24 | (b[at + 1] & 0xFF) << 16 | (b[at + 2] & 0xFF) << 8 | b[at + 3] & 0xFF
                  : b[at + 3] << 24 | (b[at + 2] & 0xFF) << 16 | (b[at + 1] & 0xFF) << 8 | b[at] & 0xFF;
            return floating ? Float.intBitsToFloat(v) : v / 2147483648f;
         }
         case 8: {
            long v = 0;
            for (int i = 0; i < 8; i++) {
               v = v << 8 | b[bigEndian ? at + i : at + 7 - i] & 0xFFL;
            }
            return (float) Double.longBitsToDouble(v);
         }
         default:
            return 0;
      }
   }

   // ------------------------------------------------------------------ the waveform

   private static final int BLOCK = 1024;     // frames read for a column, at the most
   private static final int WAVES = 48;       // waveforms held (the takes clicked lately)

   private static final Map<String, float[]> PEAKS = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, float[]> eldest) {
         return size() > WAVES;
      }
   });

   private String key(int columns) {
      return file.getPath() + "|" + file.length() + "|" + file.lastModified() + "|" + columns;
   }

   /** The waveform, if it has been read for the file as it now is: null if not. */
   float[] peaksKnown(int columns) {
      return PEAKS.get(key(columns));
   }

   /**
    * The waveform: the loudest sample of each of that many columns across the file, 0 to 1. Off the UI
    * thread. A column longer than BLOCK frames is told by its first BLOCK (a long file is read in places,
    * not whole: about 5 MB of an hour's recording), so it comes at once whatever the file's size.
    */
   float[] peaks(int columns) {
      String key = key(columns);
      float[] known = PEAKS.get(key);
      if (known != null) {
         return known;
      }
      float[] out = new float[Math.max(1, columns)];
      if (frames > 0) {
         try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
            byte[] buffer = new byte[BLOCK * frameSize];
            for (int c = 0; c < out.length; c++) {
               long from = frames * c / out.length;
               long to = Math.max(from + 1, frames * (c + 1) / out.length);
               int n = (int) Math.min(BLOCK, Math.min(to, frames) - from);
               if (n <= 0) {
                  continue;
               }
               in.seek(dataStart + from * frameSize);
               int got = 0;
               int want = n * frameSize;
               while (got < want) {
                  int r = in.read(buffer, got, want - got);
                  if (r <= 0) {
                     break;
                  }
                  got += r;
               }
               float peak = 0;
               for (int at = 0; at + bytes <= got; at += bytes) {
                  float v = Math.abs(sample(buffer, at));
                  if (v > peak) {                                      // (a NaN is never greater)
                     peak = v;
                  }
               }
               out[c] = Math.min(1f, peak);
            }
         } catch (Throwable t) {
            ProjectPreview.once("reading a recording's waveform", t);
         }
      }
      PEAKS.put(key, out);
      return out;
   }
}
