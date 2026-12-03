package io.github.josepi909.projectpreview;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.File;

/**
 * Plays one recording at a time through the Mac's current sound output (Java Sound, as 16-bit PCM), on a
 * thread of its own. Playing another recording, or stop(), ends the one playing; when a recording ends,
 * for whatever reason, its "ended" action runs on Bitwig's UI thread.
 */
final class Player {
   private Player() {
   }

   private static File playing;            // guarded by Player.class
   private static Playback current;        // guarded by Player.class

   private static final class Playback implements Runnable {
      final File file;
      final Runnable ended;
      volatile boolean stop;

      Playback(File file, Runnable ended) {
         this.file = file;
         this.ended = ended;
      }

      @Override
      public void run() {
         try (AudioInputStream in = AudioSystem.getAudioInputStream(file)) {
            AudioFormat source = in.getFormat();
            int channels = Math.max(1, source.getChannels());
            AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, source.getSampleRate(), 16, channels,
                  channels * 2, source.getSampleRate(), false);
            try (AudioInputStream data = AudioSystem.getAudioInputStream(pcm, in);
                 SourceDataLine line = AudioSystem.getSourceDataLine(pcm)) {
               int quarterSecond = Math.max(pcm.getFrameSize(),
                     (int) (pcm.getFrameRate() / 4) * pcm.getFrameSize());
               line.open(pcm, quarterSecond * 2);
               line.start();
               byte[] buffer = new byte[quarterSecond];
               int n;
               while (!stop && (n = data.read(buffer, 0, buffer.length)) > 0) {
                  line.write(buffer, 0, n - n % pcm.getFrameSize());
               }
               if (stop) {
                  line.flush();
               } else {
                  line.drain();
               }
               line.stop();
            }
         } catch (Throwable t) {
            ProjectPreview.log("couldn't play " + file, t);
         } finally {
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
   }

   /** Plays the file (after stopping what is playing); ended runs on the UI thread when it stops. */
   static synchronized void play(File file, Runnable ended) {
      stop();
      Playback playback = new Playback(file, ended);
      current = playback;
      playing = file;
      Thread t = new Thread(playback, "Project preview player");
      t.setDaemon(true);
      t.start();
   }

   /** Stops what is playing, if anything. */
   static synchronized void stop() {
      if (current != null) {
         current.stop = true;
         current = null;
         playing = null;
      }
   }

   static synchronized boolean isPlaying(File file) {
      return file != null && file.equals(playing);
   }
}
