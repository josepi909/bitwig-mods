package io.github.josepi909.projectpreview;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.File;
import java.io.RandomAccessFile;

/**
 * Plays one recording at a time through the computer's current sound output (Java Sound, as 16-bit PCM), on a
 * thread of its own. Playing another recording, or stop(), ends the one playing; when a recording ends,
 * for whatever reason, its "ended" action runs on Bitwig's UI thread.
 *
 * A WAV or AIFF the mod reads itself (Sound) is read from the disk as it plays, from any place in it
 * (0.2.0-dev.13): it starts at once whatever its size, and where it is playing can be asked (frame). More
 * than two channels: the first two. A sample rate the output won't open is played at a half or a quarter of
 * its frames. Any other file Java Sound opens is played from its start, as before.
 *
 * How loud: every sample times gain (0.2.0-dev.19; the strip's volume bar, see Volume).
 */
final class Player {
   private Player() {
   }

   private static volatile float gain = 1f; // what each sample is multiplied by (the strip's volume bar)
   private static File playing;            // guarded by Player.class
   private static Playback current;        // guarded by Player.class

   private static final class Playback implements Runnable {
      final File file;
      final long from;                     // the frame it starts at
      final Runnable ended;
      volatile boolean stop;
      volatile SourceDataLine line;        // while it plays
      volatile int step = 1;               // file frames to one played
      volatile long total = -1;            // the file's frames, once known

      Playback(File file, long from, Runnable ended) {
         this.file = file;
         this.from = Math.max(0, from);
         this.ended = ended;
      }

      @Override
      public void run() {
         try {
            Sound sound = Sound.of(file);
            if (sound != null) {
               own(sound);
            } else {
               other();
            }
         } catch (Throwable t) {
            ProjectPreview.log("couldn't play " + file, t);
         } finally {
            line = null;
            synchronized (Player.class) {
               if (current == this) {
                  current = null;
                  playing = null;
               }
            }
            if (ended != null) {
               ProjectPreview.ui(ended);
            }
         }
      }

      /** A Sound: read as it plays, from the frame asked for. */
      private void own(Sound sound) throws Exception {
         total = sound.frames;
         int out = Math.min(2, sound.channels);
         SourceDataLine opened = null;
         AudioFormat pcm = null;
         Throwable why = null;
         for (int tried = 1; tried <= 4 && opened == null; tried *= 2) {
            float rate = (float) (sound.rate / tried);
            pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, rate, 16, out, out * 2, rate, false);
            try {
               SourceDataLine made = AudioSystem.getSourceDataLine(pcm);
               int quarterSecond = Math.max(pcm.getFrameSize(), (int) (rate / 4) * pcm.getFrameSize());
               made.open(pcm, quarterSecond * 2);
               opened = made;
               step = tried;
            } catch (Throwable t) {
               why = t;                                                // that rate isn't opened: half of it
            }
         }
         if (opened == null) {
            throw new IllegalStateException("no sound output for " + sound.rate + " Hz", why);
         }
         try (SourceDataLine play = opened; RandomAccessFile in = new RandomAccessFile(file, "r")) {
            int every = step;
            int block = Math.max(1, (int) (pcm.getFrameRate() / 8));   // played frames a read: an eighth of a second
            byte[] read = new byte[block * every * sound.frameSize];
            byte[] write = new byte[block * out * 2];
            long at = Math.min(from, sound.frames);
            in.seek(sound.dataStart + at * sound.frameSize);
            play.start();
            line = play;
            while (!stop && at < sound.frames) {
               int frames = (int) Math.min((long) block * every, sound.frames - at);
               int want = frames * sound.frameSize;
               int got = 0;
               while (got < want) {
                  int r = in.read(read, got, want - got);
                  if (r <= 0) {
                     break;
                  }
                  got += r;
               }
               int whole = got / sound.frameSize / every;              // played frames in what was read
               if (whole <= 0) {
                  break;
               }
               int w = 0;
               float loud = gain;                                      // as it is now: the bar may be moved as it plays
               for (int f = 0; f < whole; f++) {
                  for (int c = 0; c < out; c++) {
                     float sum = 0;
                     for (int s = 0; s < every; s++) {
                        sum += sound.sample(read, ((f * every + s) * sound.channels + c) * sound.bytes);
                     }
                     float v = sum / every * loud;
                     int pcm16 = v != v ? 0 : Math.round(Math.max(-1f, Math.min(1f, v)) * 32767f);
                     write[w++] = (byte) pcm16;
                     write[w++] = (byte) (pcm16 >> 8);
                  }
               }
               play.write(write, 0, w);
               at += (long) whole * every;
            }
            if (stop) {
               play.flush();
            } else {
               play.drain();
            }
            play.stop();
         }
      }

      /** Any other file Java Sound opens: from its start. */
      private void other() throws Exception {
         try (AudioInputStream in = AudioSystem.getAudioInputStream(file)) {
            AudioFormat source = in.getFormat();
            int channels = Math.max(1, source.getChannels());
            AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, source.getSampleRate(), 16, channels,
                  channels * 2, source.getSampleRate(), false);
            try (AudioInputStream data = AudioSystem.getAudioInputStream(pcm, in);
                 SourceDataLine play = AudioSystem.getSourceDataLine(pcm)) {
               int quarterSecond = Math.max(pcm.getFrameSize(),
                     (int) (pcm.getFrameRate() / 4) * pcm.getFrameSize());
               play.open(pcm, quarterSecond * 2);
               play.start();
               line = play;                                            // 0.2.0-dev.42: for stop() (see there)
               byte[] buffer = new byte[quarterSecond];
               int n;
               while (!stop && (n = data.read(buffer, 0, buffer.length)) > 0) {
                  float loud = gain;
                  if (loud != 1f) {                                     // 16-bit, low byte first
                     for (int i = 0; i + 1 < n; i += 2) {
                        int v = Math.round((short) ((buffer[i] & 0xFF) | (buffer[i + 1] << 8)) * loud);
                        v = Math.max(-32768, Math.min(32767, v));
                        buffer[i] = (byte) v;
                        buffer[i + 1] = (byte) (v >> 8);
                     }
                  }
                  play.write(buffer, 0, n - n % pcm.getFrameSize());
               }
               if (stop) {
                  play.flush();
               } else {
                  play.drain();
               }
               play.stop();
            }
         }
      }

      /** The file's frame now heard (what the output has played, not what it has been handed). */
      long frame() {
         SourceDataLine play = line;
         long played = 0;
         try {
            played = play == null ? 0 : play.getLongFramePosition() * step;
         } catch (Throwable t) {
            played = 0;
         }
         long at = from + played;
         return total >= 0 ? Math.min(at, total) : at;
      }
   }

   private static boolean warmed;          // guarded by Player.class

   /**
    * Has Java Sound find the computer's sound outputs, once, on a thread of its own: the first recording
    * played then starts as soon as the later ones (finding them takes most of a second the first time).
    * Nothing is opened and nothing is played.
    */
   static synchronized void warm() {
      if (warmed) {
         return;
      }
      warmed = true;
      try {
         Thread t = new Thread(() -> {
            try {
               AudioSystem.getSourceDataLine(
                     new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, 48000f, 16, 2, 4, 48000f, false));
            } catch (Throwable t2) {
               // no output now: playing says so when it is asked for
            }
         }, "Project preview player (warm-up)");
         t.setDaemon(true);
         t.start();
      } catch (Throwable t) {
         // not warmed: the first play is the slower one
      }
   }

   /** Plays the file from its start (after stopping what is playing); ended runs on the UI thread when it stops. */
   static synchronized void play(File file, Runnable ended) {
      play(file, 0, ended);
   }

   /** Plays the file from that frame (a Sound; any other file from its start). */
   static synchronized void play(File file, long from, Runnable ended) {
      stop();
      Playback playback = new Playback(file, from, ended);
      current = playback;
      playing = file;
      Thread t = new Thread(playback, "Project preview player");
      t.setDaemon(true);
      t.start();
   }

   /**
    * Stops what is playing, if anything.
    *
    * 0.2.0-dev.42: its output is stopped and emptied too. Until then only the flag was set, which the
    * playback's thread reads between two writes: one held in a write (the sound interface unplugged, say)
    * never ended, and the take stopped was heard on for up to an eighth of a second, over the next one. A
    * line stopped and flushed lets its write go (Java Sound's write waits only while the line runs and isn't
    * flushing). Done on a short thread of its own, not on the caller's (Bitwig's UI thread): stopping asks
    * the computer's sound system, which mustn't be able to hold Bitwig's window up. The line is still closed
    * by the playback's own thread, as before.
    */
   static synchronized void stop() {
      if (current != null) {
         Playback old = current;
         old.stop = true;
         current = null;
         playing = null;
         try {
            SourceDataLine line = old.line;                            // null: not started yet, or over
            if (line != null) {
               Thread t = new Thread(() -> {
                  try {
                     line.stop();
                     line.flush();
                  } catch (Throwable t2) {
                     // closed meanwhile by its own thread, or the output has gone: it has stopped either way
                  }
               }, "Project preview player (stop)");
               t.setDaemon(true);
               t.start();
            }
         } catch (Throwable t) {
            // not stopped from here: its thread stops at its next write, as before
         }
      }
   }

   /** The file playing, or null when nothing plays. */
   static synchronized File playing() {
      return playing;
   }

   static synchronized boolean isPlaying(File file) {
      return file != null && file.equals(playing);
   }

   /** Whether anything plays. */
   static synchronized boolean isPlaying() {
      return playing != null;
   }

   /** The frame of the file now heard; -1 when it isn't the one playing. */
   static long frame(File file) {
      Playback playback;
      synchronized (Player.class) {
         playback = file != null && file.equals(playing) ? current : null;
      }
      return playback == null ? -1 : playback.frame();
   }

   /** What every sample is multiplied by from now on (1: the take as it is); what plays follows within an eighth of a second. */
   static void gain(float now) {
      gain = now != now ? 1f : Math.max(0f, Math.min(4f, now));
   }
}
