package net.skynet.music.audio;

import java.io.BufferedInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest.Builder;
import java.net.http.HttpResponse.BodyHandler;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Header;
import net.sourceforge.jaad.aac.Decoder;
import net.sourceforge.jaad.aac.SampleBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AudioPlayer {
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).followRedirects(Redirect.NEVER).build();
   private static final Object LOCK = new Object();
   static final Logger LOG = LoggerFactory.getLogger("SkyNet-Music");
   private static volatile int generation = 0;
   private static volatile boolean paused = false;
   private static volatile float gain = 0.7F;
   private static volatile long positionMs = 0L;
   private static volatile long durationMs = 0L;
   private static volatile boolean active = false;
   private static volatile String error = "";
   private static volatile long seekTo = -1L;
   public static volatile Function<URI, String> auth = u -> null;

   private AudioPlayer() {
   }

   public static boolean active() {
      return active;
   }

   public static boolean paused() {
      return paused;
   }

   public static long position() {
      return positionMs;
   }

   public static long duration() {
      return durationMs;
   }

   public static String error() {
      return error;
   }

   public static void setGain(float g) {
      gain = Math.max(0.0F, Math.min(1.0F, g));
   }

   public static void setPaused(boolean p) {
      paused = p;
   }

   public static void setEq(int bassDb, int trebleDb) {
      Pcm.bassDb = bassDb;
      Pcm.trebleDb = trebleDb;
   }

   public static void setSpeed(float s) {
      Pcm.speed = Math.max(0.5F, Math.min(1.5F, s));
   }

   public static void setDevice(String name) {
      Pcm.device = name == null ? "" : name;
   }

   public static List<String> devices() {
      return Pcm.devices();
   }

   public static String usedDevice() {
      return Pcm.usedDevice;
   }

   public static float level() {
      return active && !paused ? Pcm.level : 0.0F;
   }

   public static void seek(long ms) {
      seekTo = Math.max(0L, ms);
   }

   public static void stop() {
      synchronized (LOCK) {
         generation++;
         active = false;
         paused = false;
         positionMs = 0L;
      }
   }

   public static void play(String url, AudioPlayer.Kind kind, long knownDurationMs, Consumer<Boolean> onEnd) {
      int gen;
      synchronized (LOCK) {
         gen = ++generation;
         active = true;
         paused = false;
         positionMs = 0L;
         durationMs = knownDurationMs;
         error = "";
         seekTo = -1L;
      }

      Thread t = new Thread(() -> {
         boolean ok = false;

         try {
            if (kind == AudioPlayer.Kind.HLS_AAC) {
               playHls(url, gen);
            } else {
               playMp3(url, gen);
            }

            ok = generation == gen;
         } catch (Throwable e) {
            if (generation == gen) {
               error = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
            }

            LOG.warn("SkyNet Music: Wiedergabe fehlgeschlagen ({}): {}", kind, e.toString());
         }

         boolean mine;
         synchronized (LOCK) {
            mine = generation == gen;
            if (mine) {
               active = false;
            }
         }

         if (mine) {
            onEnd.accept(ok);
         }
      }, "SkyNet-Music-Player");
      t.setDaemon(true);
      t.setPriority(9);
      t.start();
   }

   private static boolean alive(int gen) {
      return generation == gen;
   }

   private static <T> HttpResponse<T> get(String url, BodyHandler<T> handler) throws Exception {
      return get(url, null, handler);
   }

   private static <T> HttpResponse<T> get(String url, String range, BodyHandler<T> handler) throws Exception {
      URI u = URI.create(url);

      for (int hop = 0; hop < 6; hop++) {
         Builder b = HttpRequest.newBuilder(u).timeout(Duration.ofSeconds(25L)).header("User-Agent", "SkyNet-Music/1.0").GET();
         if (range != null) {
            b.header("Range", range);
         }

         String a = auth.apply(u);
         if (a != null) {
            b.header("Authorization", a);
         }

         HttpResponse<T> r = HTTP.send(b.build(), handler);
         int c = r.statusCode();
         if (c != 301 && c != 302 && c != 303 && c != 307 && c != 308) {
            if (c / 100 != 2) {
               if (r.body() instanceof InputStream in) {
                  try {
                     in.close();
                  } catch (Exception var12) {
                  }
               }

               throw new IllegalStateException("HTTP " + c);
            }

            return r;
         }

         String loc = r.headers().firstValue("Location").orElse(null);
         if (loc == null) {
            throw new IllegalStateException("redirect without location");
         }

         if (r.body() instanceof InputStream in) {
            in.close();
         }

         u = u.resolve(loc);
      }

      throw new IllegalStateException("too many redirects");
   }

   static byte[] fetch(String url) throws Exception {
      return get(url, BodyHandlers.ofByteArray()).body();
   }

   static byte[] fetch(Hls.Ref r) throws Exception {
      if (r.len() < 0L) {
         return fetch(r.url());
      } else {
         HttpResponse<byte[]> res = get(r.url(), "bytes=" + r.off() + "-" + (r.off() + r.len() - 1L), BodyHandlers.ofByteArray());
         byte[] b = res.body();
         if (res.statusCode() == 200 && b.length > r.len()) {
            byte[] part = new byte[(int)r.len()];
            System.arraycopy(b, (int)r.off(), part, 0, part.length);
            return part;
         } else {
            return b;
         }
      }
   }

   private static void waitWhilePaused(Pcm out, int gen) throws InterruptedException {
      if (paused) {
         out.pause();

         while (paused && alive(gen) && seekTo < 0L) {
            Thread.sleep(30L);
         }

         out.resume();
      }
   }

   private static void playHls(String url, int gen) throws Exception {
      Hls h = Hls.load(url, AudioPlayer::fetch);
      if (h.segs.isEmpty()) {
         throw new IllegalStateException("empty playlist");
      }

      if (h.total > 0.0) {
         durationMs = (long)(h.total * 1000.0);
      }

      Map<String, byte[]> keys = new ConcurrentHashMap<>();
      Pcm out = new Pcm();

      try {
         int startIdx = 0;

         while (alive(gen)) {
            int from = startIdx;
            BlockingQueue<AudioPlayer.Chunk> q = new ArrayBlockingQueue<>(10);
            int[] loaderGen = new int[]{gen};
            Thread loader = new Thread(() -> {
               try {
                  for (int ix = from; ix < h.segs.size() && alive(loaderGen[0]); ix++) {
                     byte[] d = null;

                     for (int tries = 0; d == null; tries++) {
                        try {
                           d = segment(h.segs.get(ix), keys);
                        } catch (Exception ex) {
                           if (tries >= 2 || !alive(loaderGen[0])) {
                              throw ex;
                           }

                           Thread.sleep(700L * (tries + 1));
                        }
                     }

                     while (alive(loaderGen[0]) && !q.offer(new AudioPlayer.Chunk(ix, d), 100L, TimeUnit.MILLISECONDS)) {
                     }
                  }
               } catch (Exception e) {
                  error = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
               }

               // Endmarke: muss warten, bis Platz ist. Der Puffer ist am Songende fast immer voll
               try {
                  while (alive(loaderGen[0]) && !q.offer(new AudioPlayer.Chunk(-1, null), 100L, TimeUnit.MILLISECONDS)) {
                  }
               } catch (InterruptedException e) {
               }
            }, "SkyNet-Music-Loader");
            loader.setDaemon(true);
            loader.start();
            boolean restarted = false;

            try {
               Demux dm = Demux.create();
               Hls.Ref mapDone = null;
               Decoder dec = null;
               int badFrames = 0;
               int emptySegs = 0;
               SampleBuffer sb = new SampleBuffer();
               sb.setBigEndian(false);
               out.setBase((long)(h.segs.get(from).start() * 1000.0));
               long lastData = System.currentTimeMillis();

               while (alive(gen)) {
                  AudioPlayer.Chunk c = q.poll(200L, TimeUnit.MILLISECONDS);
                  if (seekTo >= 0L) {
                     restarted = true;
                     break;
                  }

                  if (c == null) {
                     if (!paused && System.currentTimeMillis() - lastData > 20000L) {
                        throw new IllegalStateException("stream stalled");
                     }
                  } else {
                     lastData = System.currentTimeMillis();
                     if (c.index() < 0 && !error.isEmpty() && positionMs + 5000L < durationMs) {
                        throw new IllegalStateException(error);
                     }

                     if (c.index() < 0) {
                        break;
                     }

                     Hls.Seg s = h.segs.get(c.index());
                     if (s.map() != null && !s.map().equals(mapDone)) {
                        dm.init(fetch(s.map()));
                        mapDone = s.map();
                     }

                     List<byte[]> frames = dm.frames(c.data());
                     if (dec == null) {
                        if (dm.asc == null) {
                           throw new IllegalStateException("no AAC config in stream");
                        }

                        dec = new Decoder(dm.asc);
                     }

                     if (frames.isEmpty()) {
                        if (++emptySegs >= 3) {
                           throw new IllegalStateException("no AAC frames in stream");
                        }
                     }

                     for (byte[] f : frames) {
                        if (!alive(gen) || seekTo >= 0L) {
                           break;
                        }

                        waitWhilePaused(out, gen);

                        try {
                           dec.decodeFrame(f, sb);
                           badFrames = 0;
                        } catch (Exception bad) {
                           if (++badFrames < 40) {
                              continue;
                           }

                           throw new IllegalStateException("AAC decode failed: " + bad);
                        }

                        byte[] pcm = sb.getData();
                        out.write(pcm, pcm.length, sb.getSampleRate(), sb.getChannels(), gain, () -> alive(gen) && seekTo < 0L);
                        positionMs = out.positionMs();
                     }

                     lastData = System.currentTimeMillis();
                     if (seekTo >= 0L) {
                        restarted = true;
                        break;
                     }
                  }
               }
            } finally {
               loaderGen[0] = -1;
            }

            if (!restarted || !alive(gen)) {
               if (alive(gen)) {
                  out.finish(true);
               }
               break;
            }

            long target = seekTo;
            seekTo = -1L;
            startIdx = 0;

            for (int i = 0; i < h.segs.size(); i++) {
               if (h.segs.get(i).start() * 1000.0 <= target) {
                  startIdx = i;
               }
            }

            positionMs = (long)(h.segs.get(startIdx).start() * 1000.0);
            out.finish(false);
            out = new Pcm();
         }
      } finally {
         out.finish(false);
      }
   }

   private static byte[] segment(Hls.Seg s, Map<String, byte[]> keys) throws Exception {
      byte[] d = fetch(s.ref());
      if (s.key() == null) {
         return d;
      }

      byte[] key = keys.get(s.key().uri());
      if (key == null) {
         key = fetch(s.key().uri());
         keys.put(s.key().uri(), key);
      }

      byte[] iv = s.key().iv();
      if (iv == null) {
         iv = ByteBuffer.allocate(16).putLong(8, s.seq()).array();
      }

      Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
      c.init(2, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
      return c.doFinal(d);
   }

   private static void playMp3(String url, int gen) throws Exception {
      HttpResponse<InputStream> r = get(url, BodyHandlers.ofInputStream());
      Pcm out = new Pcm();

      try (InputStream in = new BufferedInputStream(r.body(), 65536)) {
         Bitstream bs = new Bitstream(in);
         javazoom.jl.decoder.Decoder dec = new javazoom.jl.decoder.Decoder();
         long skipUntil = -1L;
         long decodedMs = 0L;
         byte[] buf = new byte[0];

         while (alive(gen)) {
            if (seekTo >= 0L) {
               if (seekTo > decodedMs) {
                  skipUntil = seekTo;
               }

               seekTo = -1L;
            }

            Header hd = bs.readFrame();
            if (hd == null) {
               break;
            }

            float ms = hd.ms_per_frame();
            if (skipUntil > decodedMs) {
               decodedMs += (long)ms;
               bs.closeFrame();
               if (decodedMs >= skipUntil) {
                  out.setBase(decodedMs);
                  skipUntil = -1L;
               }
            } else {
               waitWhilePaused(out, gen);
               javazoom.jl.decoder.SampleBuffer sbuf = (javazoom.jl.decoder.SampleBuffer)dec.decodeFrame(hd, bs);
               short[] s = sbuf.getBuffer();
               int n = sbuf.getBufferLength();
               if (buf.length < n * 2) {
                  buf = new byte[n * 2];
               }

               for (int i = 0; i < n; i++) {
                  buf[i * 2] = (byte)s[i];
                  buf[i * 2 + 1] = (byte)(s[i] >> 8);
               }

               out.write(buf, n * 2, sbuf.getSampleFrequency(), sbuf.getChannelCount(), gain, () -> alive(gen) && seekTo < 0L);
               decodedMs += (long)ms;
               positionMs = out.positionMs();
               bs.closeFrame();
            }
         }

         if (alive(gen)) {
            out.finish(true);
         }
      } finally {
         out.finish(false);
      }
   }

   private record Chunk(int index, byte[] data) {
   }

   public enum Kind {
      HLS_AAC,
      MP3;
   }
}
