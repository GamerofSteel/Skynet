package net.skynet.common;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.skynet.compat.Grab;
import net.skynet.qol.QolConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Drop-Clips: nimmt die Drop-Animation (Spin und Reveal) auf und speichert sie als GIF unter skynet-clips.
 * Das Spiel wartet nie: die Grafikkarte liefert die Bilder nach, verkleinert und gepackt wird in einem eigenen Thread.
 */
public final class Clip {
   private static final Logger LOG = LoggerFactory.getLogger("SkyNet");
   /** 12,5 Bilder pro Sekunde (GIF rechnet in 1/100 s) */
   private static final long STEP = 80_000_000L;
   private static final int WIDTH = 640;
   /** nur die letzten 20 s, der Drop kommt am Ende */
   private static final int MAX_FRAMES = 250;
   private static final int KEY_EVERY = 10;
   /** passt bei Discord auch ohne Nitro */
   private static final long MAX_BYTES = 9_500_000L;
   private static final int KEEP_FILES = 50;
   private static final int LAST_CS = 250;
   private static final ScheduledExecutorService WORK = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "SkyNet Clip");
      t.setDaemon(true);
      t.setPriority(Thread.MIN_PRIORITY);
      return t;
   });

   /** laufende Aufnahme, nur im Render-Thread */
   private static Rec rec;
   private static long testUntil;
   private static String testName;
   private static boolean wanted;

   private Clip() {
   }

   private record Frame(byte[] data, boolean key, int ms) {
   }

   // ------------------------------------------------------------------ Aufnahme (Render-Thread)

   /** Die nächste Animation dieses Drops (null = egal welcher) ist nur ein Test: Der Clip bekommt ein „TEST“, damit niemand einen Drop vortäuscht. */
   public static void test(String name) {
      testName = name;
      testUntil = System.currentTimeMillis() + 15000L;
   }

   /** Eine Animation beginnt. Reveal nach Spin läuft im selben Clip weiter. */
   public static void begin(String name, int rank) {
      if (rec != null) {
         if (rec.name.equals(name)) {
            return;
         }
         end(true);
      }
      boolean t = System.currentTimeMillis() < testUntil && (testName == null || testName.equals(name));
      if (t) {
         testUntil = 0L;
      }
      boolean w = wanted;
      wanted = false;
      if (w || QolConfig.D.dropClips && rank >= QolConfig.D.clipMinRank) {
         rec = new Rec(name, t);
      }
   }

   /** In jedem gezeichneten Bild der Animation aufrufen. */
   public static void draw() {
      Rec r = rec;
      if (r == null) {
         return;
      }
      long now = System.nanoTime();
      if (now < r.next || r.busy.get() >= 3) {
         return;
      }
      r.next = Math.max(r.next + STEP, now - STEP / 2L);
      int ms = (int)((now - r.start) / 1000000L);
      // läuft vor dem nächsten Bild: dann ist dieses hier fertig gezeichnet
      Minecraft.getInstance().schedule(() -> r.grab(ms));
   }

   /** Die Animation ist vorbei. done = false: abgebrochen, bevor der Drop zu sehen war. */
   public static void end(boolean done) {
      Rec r = rec;
      rec = null;
      if (r != null) {
         r.over = true;
         boolean ok = done && System.nanoTime() - r.start > 2_000_000_000L;
         WORK.schedule(() -> r.finish(ok), 600L, TimeUnit.MILLISECONDS); // letzte Bilder kommen noch von der Grafikkarte
      }
   }

   private static final class Rec {
      final String name;
      final boolean test;
      final long start = System.nanoTime();
      final AtomicInteger busy = new AtomicInteger();
      long next = this.start;
      volatile boolean over;
      // nur Arbeits-Thread
      final ArrayDeque<Frame> frames = new ArrayDeque<>();
      boolean closed;
      int w;
      int h;
      int[] last;
      int sinceKey;
      // Messwerte fürs Log
      long grabNs;
      long grabMax;
      int grabs;
      long mapNs;
      long workNs;

      Rec(String name, boolean test) {
         this.name = name;
         this.test = test;
      }

      void grab(int ms) {
         if (this.over) {
            return;
         }
         long t = System.nanoTime();
         this.busy.incrementAndGet();
         boolean ok = false;
         try {
            ok = Grab.frame((px, sw, sh, done) -> {
               long m = System.nanoTime();
               WORK.execute(() -> {
                  long s = System.nanoTime();
                  try {
                     this.add(px, sw, sh, ms);
                  } catch (Throwable e) {
                     this.fail(e);
                  } finally {
                     done.run();
                     this.busy.decrementAndGet();
                     this.workNs += System.nanoTime() - s;
                  }
               });
               this.mapNs += System.nanoTime() - m;
            });
         } catch (Throwable e) {
            this.fail(e);
         }
         if (!ok) {
            this.busy.decrementAndGet();
         }
         t = System.nanoTime() - t;
         this.grabNs += t;
         this.grabMax = Math.max(this.grabMax, t);
         this.grabs++;
      }

      /** Aufnahme lieber ganz lassen, als in jedem Bild einen Fehler zu werfen. */
      private void fail(Throwable e) {
         if (!this.over) {
            LOG.warn("[SkyNet-Clip] Aufnahme abgebrochen", e);
         }
         this.over = true;
         this.closed = true;
         Minecraft.getInstance().execute(() -> {
            if (rec == this) {
               rec = null;
            }
         });
      }

      // ------------------------------------------------------------------ Arbeits-Thread

      private void add(ByteBuffer px, int sw, int sh, int ms) {
         if (this.closed) {
            return;
         }
         if (this.w == 0) {
            this.w = Math.min(WIDTH, sw);
            this.h = Math.max(1, Math.round((float)sh * this.w / sw));
         }
         int n = this.w * this.h;
         int[] rgb = shrink(px, sw, sh, this.w, this.h);
         boolean key = this.last == null || ++this.sinceKey >= KEY_EVERY;
         byte[] raw = new byte[n * 3];
         for (int i = 0; i < n; i++) {
            int c = rgb[i];
            int p = key ? 0 : this.last[i];
            raw[i] = (byte)((c >> 16) - (p >> 16));
            raw[n + i] = (byte)((c >> 8) - (p >> 8));
            raw[2 * n + i] = (byte)(c - p);
         }
         if (key) {
            this.sinceKey = 0;
         }
         this.last = rgb;
         this.frames.add(new Frame(pack(raw), key, ms));
         if (this.frames.size() > MAX_FRAMES + KEY_EVERY) {
            do {
               this.frames.poll();
            } while (!this.frames.peek().key());
         }
      }

      void finish(boolean save) {
         boolean skip = this.closed || !save || this.frames.size() < 10;
         this.closed = true;
         if (skip) {
            this.frames.clear();
            return;
         }
         Path tmp = null;
         try {
            long t = System.nanoTime();
            Path dir = Files.createDirectories(folder());
            String clean = this.name.replaceAll("[^A-Za-z0-9 +._-]", "").trim();
            Path file = dir.resolve(new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date()) + " " + (clean.isEmpty() ? "Drop" : clean) + (this.test ? " TEST" : "") + ".gif");
            tmp = dir.resolve("clip.tmp");
            long size = this.write(tmp, 1.0F, 10, 1);
            for (int i = 1; i <= 3 && size > MAX_BYTES; i++) {
               float k = (float)MAX_BYTES / size;
               size = this.write(tmp, i == 1 ? 1.0F : Math.max(0.55F, (float)Math.sqrt(k) * 0.95F), i == 1 ? 16 : 20, i == 3 ? 2 : 1);
            }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            int sec = Math.round((this.frames.peekLast().ms() - this.frames.peek().ms()) / 1000.0F);
            LOG.info("[SkyNet-Clip] {}: {} Bilder {}x{}, {} s, {} KB, GIF in {} ms | Render-Thread {} ms je Bild (max {}), Annahme {} ms, Arbeit {} ms",
               file.getFileName(), this.frames.size(), this.w, this.h, sec, size / 1024L, (System.nanoTime() - t) / 1000000L,
               ms(this.grabNs, this.grabs), ms(this.grabMax, 1), ms(this.mapNs, this.grabs), ms(this.workNs, this.grabs));
            tidy(dir);
            tell(file, this.name, size);
         } catch (Throwable e) {
            LOG.warn("[SkyNet-Clip] GIF nicht gespeichert", e);
            try {
               if (tmp != null) {
                  Files.deleteIfExists(tmp);
               }
            } catch (IOException ignored) {
            }
         } finally {
            this.frames.clear();
            this.last = null;
         }
      }

      /** Alle Bilder als GIF. scale verkleinert, every = 2 lässt jedes zweite Bild weg. */
      private long write(Path f, float scale, int q, int every) throws Exception {
         int tw = Math.max(1, Math.round(this.w * scale));
         int th = Math.max(1, Math.round(this.h * scale));
         int n = this.w * this.h;
         int[] cur = new int[n];
         byte[] raw = new byte[n * 3];
         int[] mark = mark(tw, th, this.test);
         List<Frame> list = new ArrayList<>(this.frames);
         int t0 = list.get(0).ms();
         try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(f), 1 << 16)) {
            Gif gif = new Gif(out, tw, th);
            int shownCs = 0;
            for (int i = 0; i < list.size(); i++) {
               Frame fr = list.get(i);
               unpack(fr.data(), raw);
               for (int k = 0; k < n; k++) {
                  int p = fr.key() ? 0 : cur[k];
                  cur[k] = ((p >> 16) + raw[k] & 255) << 16 | ((p >> 8) + raw[n + k] & 255) << 8 | p + raw[2 * n + k] & 255;
               }
               boolean end = i == list.size() - 1;
               if (i % every != 0 && !end) {
                  continue;
               }
               int nx = Math.min(list.size() - 1, i + every);
               int cs = end ? LAST_CS : Math.max(2, (list.get(nx).ms() - t0 + 5) / 10 - shownCs);
               shownCs += cs;
               int[] img = tw == this.w && th == this.h ? cur.clone() : resize(cur, this.w, this.h, tw, th);
               stamp(img, mark);
               gif.frame(img, cs, end ? Math.min(6, q) : q);
            }
            gif.end();
         }
         return Files.size(f);
      }
   }

   // ------------------------------------------------------------------ Bilder

   /** Verkleinert mit Flächenmittel und dreht das Bild richtig herum (die Grafikkarte liefert die unterste Zeile zuerst). */
   static int[] shrink(ByteBuffer px, int sw, int sh, int w, int h) {
      IntBuffer in = px.duplicate().order(ByteOrder.nativeOrder()).asIntBuffer();
      int[] row = new int[sw];
      int[] to = new int[sw];
      int[] cnt = new int[w];
      for (int x = 0; x < sw; x++) {
         to[x] = (int)((long)x * w / sw);
         cnt[to[x]]++;
      }
      int[] r = new int[w];
      int[] g = new int[w];
      int[] b = new int[w];
      int[] out = new int[w * h];
      int skip = sh >= h * 4 ? 2 : 1; // bei großen Fenstern reicht jede zweite Zeile
      for (int y = 0; y < h; y++) {
         java.util.Arrays.fill(r, 0);
         java.util.Arrays.fill(g, 0);
         java.util.Arrays.fill(b, 0);
         int y0 = (int)((long)y * sh / h);
         int y1 = Math.max(y0 + 1, (int)((long)(y + 1) * sh / h));
         int rows = 0;
         for (int s = y0; s < y1; s += skip) {
            in.get((sh - 1 - s) * sw, row, 0, sw);
            for (int x = 0; x < sw; x++) {
               int v = row[x];
               int t = to[x];
               r[t] += v & 255;
               g[t] += v >> 8 & 255;
               b[t] += v >> 16 & 255;
            }
            rows++;
         }
         for (int x = 0, o = y * w; x < w; x++, o++) {
            int n = Math.max(1, cnt[x] * rows);
            out[o] = (r[x] + n / 2) / n << 16 | (g[x] + n / 2) / n << 8 | (b[x] + n / 2) / n;
         }
      }
      return out;
   }

   /** Weiter verkleinern (bilinear), nur wenn das GIF sonst zu groß wird. */
   static int[] resize(int[] in, int sw, int sh, int w, int h) {
      int[] out = new int[w * h];
      for (int y = 0; y < h; y++) {
         float fy = Math.max(0.0F, Math.min(sh - 1.001F, (y + 0.5F) * sh / h - 0.5F));
         int y0 = (int)fy;
         int wy = (int)((fy - y0) * 256.0F);
         int y1 = Math.min(sh - 1, y0 + 1);
         for (int x = 0; x < w; x++) {
            float fx = Math.max(0.0F, Math.min(sw - 1.001F, (x + 0.5F) * sw / w - 0.5F));
            int x0 = (int)fx;
            int wx = (int)((fx - x0) * 256.0F);
            int x1 = Math.min(sw - 1, x0 + 1);
            out[y * w + x] = mix(mix(in[y0 * sw + x0], in[y0 * sw + x1], wx), mix(in[y1 * sw + x0], in[y1 * sw + x1], wx), wy);
         }
      }
      return out;
   }

   private static int mix(int a, int b, int t) {
      int rb = (a & 0xFF00FF) + (((b & 0xFF00FF) - (a & 0xFF00FF)) * t >> 8) & 0xFF00FF;
      int g = (a & 0xFF00) + (((b & 0xFF00) - (a & 0xFF00)) * t >> 8) & 0xFF00;
      return rb | g;
   }

   /** „SkyNet“ unten rechts, bei Test-Animationen zusätzlich „TEST“ oben links. */
   private static int[] mark(int w, int h, boolean test) {
      BufferedImage im = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = im.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setFont(new Font("SansSerif", Font.BOLD, 11));
      int tw = g.getFontMetrics().stringWidth("SkyNet");
      g.setColor(new Color(12, 8, 24, 235));
      g.fillRoundRect(w - tw - 16, h - 22, tw + 10, 16, 8, 8);
      g.setColor(new Color(0xC08CFF));
      g.drawString("SkyNet", w - tw - 11, h - 10);
      if (test) {
         g.setFont(new Font("SansSerif", Font.BOLD, 13));
         int t = g.getFontMetrics().stringWidth("TEST");
         g.setColor(new Color(170, 20, 20, 245));
         g.fillRoundRect(6, 6, t + 12, 18, 8, 8);
         g.setColor(Color.WHITE);
         g.drawString("TEST", 12, 20);
      }
      g.dispose();
      return im.getRGB(0, 0, w, h, null, 0, w);
   }

   private static void stamp(int[] img, int[] mark) {
      for (int i = 0; i < img.length; i++) {
         int a = mark[i] >>> 24;
         if (a != 0) {
            img[i] = mix(img[i], mark[i] & 0xFFFFFF, a == 255 ? 256 : a);
         }
      }
   }

   private static byte[] pack(byte[] raw) {
      Deflater d = new Deflater(Deflater.BEST_SPEED);
      try {
         d.setInput(raw);
         d.finish();
         byte[] buf = new byte[raw.length / 2 + 1024];
         int n = 0;
         while (!d.finished()) {
            if (n == buf.length) {
               buf = java.util.Arrays.copyOf(buf, buf.length * 2);
            }
            n += d.deflate(buf, n, buf.length - n);
         }
         return java.util.Arrays.copyOf(buf, n);
      } finally {
         d.end();
      }
   }

   private static void unpack(byte[] data, byte[] raw) throws Exception {
      Inflater f = new Inflater();
      try {
         f.setInput(data);
         int n = 0;
         while (n < raw.length) {
            int k = f.inflate(raw, n, raw.length - n);
            if (k <= 0) {
               throw new IOException("Clip-Bild unvollständig");
            }
            n += k;
         }
      } finally {
         f.end();
      }
   }

   private static String ms(long ns, int n) {
      return String.format(Locale.ROOT, "%.2f", ns / 1000000.0 / Math.max(1, n));
   }

   // ------------------------------------------------------------------ Dateien, Chat, Befehl

   private static Path folder() {
      return Minecraft.getInstance().gameDirectory.toPath().resolve("skynet-clips");
   }

   /** Nur eigene Dateien zählen, die ältesten über dem Limit gehen weg. */
   private static void tidy(Path dir) throws IOException {
      try (Stream<Path> s = Files.list(dir)) {
         List<Path> own = s.filter(p -> p.getFileName().toString().matches("\\d{4}-\\d\\d-\\d\\d_\\d\\d-\\d\\d-\\d\\d .+\\.gif")).sorted(Comparator.comparing(p -> p.getFileName().toString())).toList();
         for (int i = 0; i < own.size() - KEEP_FILES; i++) {
            Files.deleteIfExists(own.get(i));
         }
      }
   }

   private static void tell(Path file, String name, long size) {
      Minecraft mc = Minecraft.getInstance();
      mc.execute(() -> {
         if (mc.player != null) {
            String n = file.getFileName().toString();
            mc.player.sendSystemMessage(Component.literal("§6[SkyNet] §7" + net.skynet.Fmt.tr("Clip gespeichert: ", "Clip saved: ") + "§d" + name + " §8(" + String.format(Locale.ROOT, "%.1f", size / 1000000.0) + " MB) ")
               .append(link("§a§n[Copy]", new ClickEvent.RunCommand("/skynet clips copy " + n), net.skynet.Fmt.tr("GIF kopieren, in Discord mit Strg+V einfügen", "Copy the GIF, then paste it into Discord with Ctrl+V")))
               .append(Component.literal(" "))
               .append(link("§e§n[Open]", new ClickEvent.OpenFile(file.toAbsolutePath().toString()), net.skynet.Fmt.tr("GIF ansehen", "Watch the GIF")))
               .append(Component.literal(" "))
               .append(link("§e§n[Folder]", new ClickEvent.OpenFile(file.toAbsolutePath().getParent().toString()), net.skynet.Fmt.tr("Alle Clips", "All clips"))));
         }
      });
   }

   private static Component link(String s, ClickEvent c, String hover) {
      return Component.literal(s).withStyle(st -> st.withClickEvent(c).withHoverEvent(new HoverEvent.ShowText(Component.literal("§7" + hover))));
   }

   public static void register() {
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynet").then(ClientCommands.literal("clips").executes(c -> {
         openFolder();
         return 1;
      }).then(ClientCommands.literal("test").executes(c -> {
         demo();
         return 1;
      })).then(ClientCommands.literal("copy").executes(c -> {
         copy(null);
         return 1;
      }).then(ClientCommands.argument("file", StringArgumentType.greedyString()).executes(c -> {
         copy(StringArgumentType.getString(c, "file"));
         return 1;
      }))))));
   }

   /** Beispiel-Drop drehen und in jedem Fall aufnehmen. */
   public static void demo() {
      Minecraft.getInstance().execute(() -> {
         wanted = true;
         net.skynet.slayer.Drops.showcase();
      });
   }

   private static void openFolder() {
      try {
         net.skynet.compat.Mc.openUri(Files.createDirectories(folder()).toUri().toString());
      } catch (Exception e) {
         net.skynet.SkyNetClient.msg("§c" + e.getMessage());
      }
   }

   /** Datei in die Zwischenablage legen (als Datei, nicht als Bild: sonst wäre es ein Standbild). null = neuester Clip */
   private static void copy(String name) {
      WORK.execute(() -> {
         String say;
         try {
            Path dir = folder();
            Path f = null;
            if (name != null) {
               f = dir.resolve(name.replaceAll("[\\\\/:]", ""));
            } else if (Files.isDirectory(dir)) {
               try (Stream<Path> s = Files.list(dir)) {
                  f = s.filter(p -> p.getFileName().toString().endsWith(".gif")).max(Comparator.comparing(p -> p.getFileName().toString())).orElse(null);
               }
            }
            if (f == null || !Files.isRegularFile(f)) {
               say = "§c" + net.skynet.Fmt.tr("Diesen Clip gibt es nicht mehr.", "This clip no longer exists.");
            } else if (File.separatorChar == '\\' && toClipboard(f)) {
               say = "§a" + net.skynet.Fmt.tr("Clip kopiert. In Discord mit Strg+V einfügen.", "Clip copied. Paste it into Discord with Ctrl+V.");
            } else {
               net.skynet.compat.Mc.openUri(dir.toUri().toString());
               say = "§7" + net.skynet.Fmt.tr("Kopieren ging nicht, der Ordner ist offen.", "Could not copy it, so the folder is open.");
            }
         } catch (Exception e) {
            say = "§c" + e.getMessage();
         }
         String m = say;
         Minecraft.getInstance().execute(() -> net.skynet.SkyNetClient.msg(m));
      });
   }

   private static boolean toClipboard(Path f) throws Exception {
      String p = f.toAbsolutePath().toString().replace("'", "''");
      Process pr = new ProcessBuilder("powershell", "-NoProfile", "-WindowStyle", "Hidden", "-Command", "Set-Clipboard -LiteralPath '" + p + "' -ErrorAction Stop")
         .redirectErrorStream(true)
         .redirectOutput(ProcessBuilder.Redirect.DISCARD)
         .start();
      return pr.waitFor(15L, TimeUnit.SECONDS) && pr.exitValue() == 0;
   }
}
