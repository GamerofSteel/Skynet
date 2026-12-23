package net.skynet.qol;

import net.skynet.gui.Boxes;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.skynet.UiScale;
import net.skynet.common.Chrome;
import net.skynet.common.Fx;
import net.skynet.common.World;
import net.skynet.compat.Quads;
import net.skynet.gui.Theme;
import net.skynet.qol.WarpMenu.Isle;
import net.skynet.qol.WarpMenu.Warp;

/** Warp-Karte: schwebende Inseln, Klick warpt, Rechtsklick öffnet alle Ziele der Insel. */
public final class WarpScreen extends Screen {
   private static final int AC = Gui.LILAC;
   private static final int TOP = 40;
   private static final int BOTTOM = 46;
   private static final int PAD = 3;

   /** Fertige Insel auf der Grafikkarte; (cx, cy) = Mitte der Oberfläche im Bild. */
   private record Shot(Identifier id, Identifier glow, int w, int h, int cx, int cy, long at) {
   }

   private record Baked(Isle isle, byte[] img, byte[] glow, int w, int h, int cx, int cy, int key) {
   }

   private static final Identifier ATLAS = Identifier.fromNamespaceAndPath("skynet", "warp/atlas");
   private static final Identifier HALO = Identifier.fromNamespaceAndPath("skynet", "warp/halo");
   private static final Map<Isle, IsleMesh> MESH = new ConcurrentHashMap<>();
   private static final Map<Isle, Shot> SHOTS = new HashMap<>();
   private static final Queue<Baked> READY = new ConcurrentLinkedQueue<>();
   /** Wechselnde Puffer: die Grafikkarte liest sie erst nach dem Zeichnen. */
   private static final IsleMesh.Buf[] BUFS = new IsleMesh.Buf[12];
   private static int buf = 0;
   private static IsleMesh.Tiles tiles;
   private static volatile byte[][] atlas;
   /** Atlas liegt auf der Grafikkarte: ab dann dreht sich die Insel unter der Maus in 3D. */
   private static boolean live = false;
   private static volatile int wanted = 0;

   private record Hit(int x, int y, int w, int h, Runnable left, Runnable right) {
      boolean at(double mx, double my) {
         return mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
      }
   }

   private final List<Hit> hits = new ArrayList<>();
   private final Map<Isle, Float> grow = new HashMap<>();
   private final Map<Isle, Long> since = new HashMap<>();
   private final long opened = System.currentTimeMillis();
   private float f = 1.0F;
   private int W;
   private int H;
   private float k = 1.0F;
   private EditBox box;
   private String query = "";
   private int sel = 0;
   private Isle hover;
   private Isle pop;
   /** Bildschirmpixel je Einheit */
   private float dev = 1.0F;
   private Hit popArea;
   private long last = System.currentTimeMillis();
   private String island = "";

   public WarpScreen() {
      super(Component.literal("SkyNet Warps"));
   }

   /** Für die Vorschau im Selbsttest. */
   public WarpScreen(String query, String isle) {
      this();
      this.query = query;
      for (Isle i : WarpMenu.ISLES) {
         if (i.name().equals(isle)) {
            this.pop = i;
         }
      }
   }

   // ---------------- Inselbilder ----------------

   /** Inseln im Hintergrund bauen und genau in Bildschirmgröße rechnen, damit jeder Pixel scharf sitzt. */
   private void bake() {
      int key = Math.round(this.k * this.dev * 1000.0F);
      if (key == wanted) {
         return;
      }
      wanted = key;
      float px = this.k * this.dev;
      if (tiles == null) {
         ResourceManager rm = this.minecraft.getResourceManager();
         tiles = new IsleMesh.Tiles(n -> read(rm, n));
      }
      IsleMesh.Tiles ti = tiles;
      List<Isle> todo = new ArrayList<>(WarpMenu.ISLES);
      // Hub zuerst, er ist am größten
      todo.sort((a, b) -> Integer.compare(b.w(), a.w()));
      AtomicInteger next = new AtomicInteger();
      AtomicInteger left = new AtomicInteger(todo.size());
      int threads = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 2));
      for (int n = 0; n < threads; n++) {
         Thread t = new Thread(() -> {
            for (int j = next.getAndIncrement(); j < todo.size() && wanted == key; j = next.getAndIncrement()) {
               Isle i = todo.get(j);
               try {
                  IsleMesh m = MESH.computeIfAbsent(i, q -> new IsleMesh(Isles.build(q.name()), ti));
                  IsleMesh.Art a = m.bake(Math.round(i.w() * px));
                  BufferedImage img = IsleMesh.pad(a.img(), PAD);
                  READY.add(new Baked(i, png(img), png(IsleMesh.glow(img, PAD)), img.getWidth(), img.getHeight(), a.cx() + PAD, a.cy() + PAD, key));
               } catch (Exception e) {
                  // Insel bleibt ohne Bild, Name und Klick funktionieren trotzdem
                  System.err.println("[SkyNet] warp island " + i.name() + ": " + e);
               }
               if (left.decrementAndGet() == 0 && atlas == null) {
                  try {
                     atlas = new byte[][]{png(ti.image()), png(IsleMesh.halo())};
                  } catch (IOException e) {
                     // dann bleibt es bei den Standbildern
                  }
               }
            }
         }, "SkyNet warp map " + n);
         t.setDaemon(true);
         t.setPriority(Thread.MIN_PRIORITY + 1);
         t.start();
      }
   }

   private static BufferedImage read(ResourceManager rm, String name) {
      try (InputStream in = rm.open(Identifier.withDefaultNamespace("textures/block/" + name + ".png"))) {
         return ImageIO.read(in);
      } catch (Exception e) {
         return null;
      }
   }

   private static byte[] png(BufferedImage img) throws IOException {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      ImageIO.write(img, "png", out);
      return out.toByteArray();
   }

   /** Ein paar fertige Inseln pro Bild hochladen. */
   private static void upload(long now) {
      if (!live && atlas != null) {
         try {
            register(ATLAS, NativeImage.read(atlas[0]));
            register(HALO, NativeImage.read(atlas[1]));
            live = true;
         } catch (IOException e) {
            atlas = null;
         }
      }
      for (int n = 0; n < 4; n++) {
         Baked b = READY.poll();
         if (b == null) {
            return;
         }
         if (b.key() != wanted) {
            continue;
         }
         String name = "warp/" + b.isle().name().toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", "_");
         Identifier id = Identifier.fromNamespaceAndPath("skynet", name);
         Identifier glow = Identifier.fromNamespaceAndPath("skynet", name + "_glow");
         try {
            register(id, NativeImage.read(b.img()));
            register(glow, NativeImage.read(b.glow()));
            Shot old = SHOTS.get(b.isle());
            SHOTS.put(b.isle(), new Shot(id, glow, b.w(), b.h(), b.cx(), b.cy(), old == null ? now : old.at()));
         } catch (IOException e) {
            SHOTS.remove(b.isle());
         }
      }
   }

   private static void register(Identifier id, NativeImage img) {
      Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "skynet " + id, img));
   }

   private static void blit(GuiGraphicsExtractor g, Identifier id, Shot s, int color) {
      g.blit(RenderPipelines.GUI_TEXTURED, id, -s.cx(), -s.cy(), 0.0F, 0.0F, s.w(), s.h(), s.w(), s.h(), s.w(), s.h(), color);
   }

   @Override
   protected void init() {
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
      this.k = Math.max(1.0F, Math.min(1.7F, Math.min(this.W / 860.0F, this.H / 450.0F)));
      this.dev = (float)this.minecraft.getWindow().getGuiScale() / this.f;
      this.bake();
      this.box = new EditBox(this.font, this.W / 2 - 92, 17, 190, 10, Component.literal("Search"));
      this.box.setBordered(false);
      this.box.setMaxLength(40);
      this.box.setTextColor(Theme.TEXT);
      this.box.setHint(Component.literal("Type to search, Enter to warp").withStyle(ChatFormatting.DARK_GRAY));
      this.box.setValue(this.query);
      this.box.setResponder(q -> {
         this.query = q;
         this.sel = 0;
         this.pop = null;
      });
      this.addRenderableWidget(this.box);
      this.setInitialFocus(this.box);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   // ---------------- Zeichnen ----------------

   @Override
   public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
      long now = System.currentTimeMillis();
      int mid = this.height * 6 / 10;
      Boxes.add(0, 0, this.width, mid, 0xFF080B22, 0xFF1C1648);
      Boxes.add(0, mid, this.width, this.height, 0xFF1C1648, 0xFF43235F);
      Random r = new Random(7L);
      for (int i = 0; i < 110; i++) {
         int x = r.nextInt(Math.max(1, this.width));
         int y = r.nextInt(Math.max(1, this.height));
         int a = (int)(70 + 60 * Math.sin(now / (600.0 + r.nextInt(900)) + i));
         Boxes.add(x, y, x + 1, y + 1, Theme.alpha(0xFFFFFFFF, Math.max(10, a)));
      }
      // Wolkenbänke ziehen langsam vorbei
      for (int i = 0; i < 9; i++) {
         int cw = 60 + r.nextInt(90);
         int span = this.width + cw * 2;
         int x = (int)((r.nextInt(span) + now / (90.0 + i * 14)) % span) - cw;
         int y = this.height / 5 + r.nextInt(Math.max(1, this.height * 3 / 4));
         for (int j = 0; j < 4; j++) {
            int in = j == 0 ? cw / 4 : j == 1 ? cw / 9 : j == 2 ? 0 : cw / 6;
            Boxes.add(x + in, y + j * 3, x + cw - in, y + j * 3 + 3, 0x12C9B8FF);
         }
      }
      Boxes.flush(g);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int rmx, int rmy, float pt) {
      long now = System.currentTimeMillis();
      float dt = Math.min(0.1F, (now - this.last) / 1000.0F);
      this.last = now;
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      this.island = World.island();
      Chrome.begin(g, this.f, this.opened);

      List<Warp> found = this.query.isBlank() ? List.of() : WarpMenu.search(this.query);
      this.sel = found.isEmpty() ? 0 : Math.min(this.sel, Math.min(5, found.size() - 1));
      boolean list = !found.isEmpty();

      // Insel unter der Maus, außer eine Liste liegt darüber
      boolean onList = list && mx >= this.W / 2 - 110 && mx < this.W / 2 + 110 && my < 36 + Math.min(6, found.size()) * 18;
      this.hover = null;
      if (!onList && (this.popArea == null || !this.popArea.at(mx, my))) {
         for (Isle i : WarpMenu.ISLES) {
            if (this.inIsle(i, mx, my)) {
               this.hover = i;
            }
         }
      }
      upload(now);
      this.paths(g, now);
      // vergrößerte Inseln zuletzt, damit sie über ihren Nachbarn liegen
      List<Isle> order = new ArrayList<>(WarpMenu.ISLES);
      order.sort((a, b) -> Float.compare(this.rank(a), this.rank(b)));
      for (Isle i : order) {
         boolean hit = found.isEmpty() && this.query.isBlank() || found.stream().anyMatch(w -> WarpMenu.isle(w) == i);
         this.isle(g, i, now, dt, hit);
      }
      this.header(g, mx, my);
      this.favorites(g, mx, my);
      if (this.pop != null) {
         this.popup(g, this.pop, mx, my);
      }
      if (!this.query.isBlank()) {
         this.results(g, found, mx, my);
      }
      super.extractRenderState(g, mx, my, pt);
      g.pose().popMatrix();
   }

   private int px(Isle i) {
      return 16 + (int)(i.x() * (this.W - 32));
   }

   private int py(Isle i) {
      return TOP + (int)(i.y() * (this.H - TOP - BOTTOM));
   }

   /** Halbe Breite der Klickfläche; flache Inseln sind breiter als hoch. */
   private int half(Isle i) {
      return (int)(i.w() * this.k * (i.w() > 100 ? 0.5F : 0.6F));
   }

   private boolean inIsle(Isle i, int mx, int my) {
      float hw = i.w() * this.k / 2.0F;
      return Math.abs(mx - this.px(i)) <= this.half(i) && my >= this.py(i) - hw * 1.15F && my <= this.labelY(i) + 13;
   }

   private int labelY(Isle i) {
      return this.py(i) + (int)(i.w() * this.k * 0.44F);
   }

   /** Punktlinien vom Hub zu den Inseln. */
   private void paths(GuiGraphicsExtractor g, long now) {
      Isle hub = WarpMenu.ISLES.stream().filter(i -> i.name().equals("Hub")).findFirst().orElseThrow();
      int hx = this.px(hub);
      int hy = this.py(hub);
      for (Isle i : WarpMenu.ISLES) {
         if (i == hub) {
            continue;
         }
         int dx = this.px(i) - hx;
         int dy = this.py(i) - hy;
         int n = Math.max(1, (int)(Math.sqrt(dx * dx + dy * dy) / 9.0));
         boolean on = this.pop == i || this.hover == i;
         for (int s = 0; s < n; s++) {
            float t = (s + (now % 1400L) / 1400.0F) / n;
            int x = hx + (int)(dx * t);
            int y = hy + (int)(dy * t);
            Boxes.add(x, y, x + 2, y + 1, Theme.alpha(on ? Gui.GOLD : 0xFFBFAEFF, on ? 0xC0 : 0x2C));
         }
      }
      Boxes.flush(g);
   }

   private float rank(Isle i) {
      return (this.hover == i || this.pop == i ? 2.0F : 0.0F) + this.grow.getOrDefault(i, 0.0F);
   }

   private void isle(GuiGraphicsExtractor g, Isle i, long now, float dt, boolean lit) {
      boolean over = this.hover == i || this.pop == i;
      float gr = this.grow.getOrDefault(i, 0.0F);
      gr += ((over ? 1.0F : 0.0F) - gr) * Math.min(1.0F, dt * 9.0F);
      if (!over && gr < 0.01F) {
         gr = 0.0F;
      }
      this.grow.put(i, gr);
      int x = this.px(i);
      int y = this.py(i);
      float bob = Math.round(Math.sin(now / 1100.0 + i.x() * 19.0F + i.y() * 7.0F) * 2.0 * this.dev) / this.dev;
      boolean here = WarpMenu.here(i, this.island);
      Shot s = SHOTS.get(i);
      IsleMesh m = MESH.get(i);
      if (s != null && m != null) {
         // ab hier in Bildschirmpixeln; die Unterkante sitzt knapp über dem Namen
         float w = i.w() * this.k * this.dev;
         float mid = (m.top() + m.bottom()) / 2.0F;
         float cy = (0.42F - (m.bottom() - m.top()) / 2.0F) * w;
         float big = w * (1.0F + gr * (i.w() > 100 ? 0.22F : 0.55F));
         int a = (int)(255 * Math.min(1.0F, (now - s.at()) / 250.0F));
         g.pose().pushMatrix();
         g.pose().translate(x, y + bob - gr * 4.0F);
         g.pose().scale(1.0F / this.dev, 1.0F / this.dev);
         if (gr > 0.0F && live) {
            int h = (int)(big * 0.80F);
            g.pose().pushMatrix();
            g.pose().translate(0.0F, cy);
            g.pose().scale(h / 128.0F, h / 128.0F);
            blit(g, HALO, new Shot(HALO, HALO, 256, 256, 128, 128, 0L), (int)(gr * (lit ? 0.75F : 0.2F) * a) << 24 | (here ? 0x50FF78 : 0xFFC94D));
            g.pose().popMatrix();
         }
         float yaw = 0.0F;
         g.pose().translate(0.0F, cy - mid * big);
         boolean drawn = false;
         if (gr > 0.0F && live) {
            Long from = this.since.computeIfAbsent(i, q -> now);
            yaw = gr * 0.72F * (float)Math.sin((now - from) / 1900.0);
            buf = (buf + 1) % BUFS.length;
            if (BUFS[buf] == null) {
               BUFS[buf] = new IsleMesh.Buf();
            }
            IsleMesh.Buf b = BUFS[buf];
            m.live(yaw, big, 1.0F, now % 3600000L / 1000.0F, a / 255.0F, b);
            if (!lit) {
               // passt nicht zur Suche: genauso abdunkeln wie die Standbilder
               for (int j = 0; j < b.n * 4; j++) {
                  int c = b.c[j];
                  b.c[j] = c & 0xFF000000 | (c >> 16 & 255) * 0x3C / 255 << 16 | (c >> 8 & 255) * 0x36 / 255 << 8 | (c & 255) * 0x60 / 255;
               }
            }
            drawn = Quads.draw(g, ATLAS, b.v, b.c, b.n);
         } else if (gr == 0.0F) {
            this.since.remove(i);
         }
         if (!drawn) {
            g.pose().pushMatrix();
            g.pose().scale(big / w, big / w);
            if (gr > 0.03F || here) {
               blit(g, s.glow(), s, here && gr < 0.5F ? 0xFF50FF78 : (int)(gr * a) << 24 | 0xFFC94D);
            }
            blit(g, s.id(), s, a << 24 | (lit ? 0xFFFFFF : 0x3C3660));
            g.pose().popMatrix();
         }
         if (lit && a == 255) {
            this.dust(g, m, yaw, big, now, gr);
         }
         g.pose().popMatrix();
      }

      // Name, dahinter die Zahl der Ziele
      int ly = this.labelY(i);
      String name = i.name();
      String cnt = i.warps().length > 1 ? String.valueOf(i.warps().length) : "";
      int tail = cnt.isEmpty() ? 0 : this.font.width(cnt) + 5;
      int nw = this.font.width(name) + 12 + tail;
      Boxes.hold();
      try {
         Theme.rrect(g, x - nw / 2, ly, nw, 13, 5, over ? 0xF0362A78 : 0xD0120E30);
         Theme.ring(g, x - nw / 2, ly, nw, 13, 5, here ? 0xFF7CFF9A : over ? Gui.GOLD : 0x607A4CFF);
      } finally {
         Boxes.release(g);
      }
      g.text(this.font, name, x - nw / 2 + 6, ly + 3, !lit ? Theme.DIM : over ? Gui.GOLD : Theme.TEXT, false);
      if (tail > 0) {
         g.text(this.font, cnt, x - nw / 2 + nw - 6 - this.font.width(cnt), ly + 3, lit ? AC : Theme.DIM, false);
      }
      if (here) {
         String t = "YOU ARE HERE";
         int tw = this.font.width(t) + 8;
         Theme.rrect(g, x - tw / 2, ly - 12, tw, 11, 4, 0xFF1E7A3C);
         g.text(this.font, t, x - tw / 2 + 4, ly - 10, 0xFFFFFFFF, false);
      }
      int hw = (int)(i.w() * this.k / 2.0F);
      int hy = y - (int)(hw * 1.15F);
      this.hits.add(new Hit(x - this.half(i), hy, this.half(i) * 2, ly + 13 - hy, () -> {
         if (this.pop != null && this.pop != i) {
            this.close();
         } else {
            this.warp(i.warps()[0]);
         }
      }, () -> {
         boolean same = this.pop == i;
         this.close();
         this.pop = same ? null : i;
         Fx.sound("ui.button.click", 1.6F, 0.25F);
      }));
   }

   /** Rauch, Funken, Schnee, Blätter und Gischt an den Quellen der Insel; Koordinaten in Bildschirmpixeln. */
   private void dust(GuiGraphicsExtractor g, IsleMesh m, float yaw, float width, long now, float gr) {
      float[] o = new float[3];
      int j = 0;
      for (IsleWorld.Fx e : m.world.fx) {
         j++;
         boolean falls = e.t().equals("snow") || e.t().equals("leaf");
         int n = 3 + (int)(gr * (falls || e.t().equals("spark") ? 12 : 5));
         float period = switch (e.t()) {
            case "smoke" -> 3800.0F;
            case "ember" -> 2300.0F;
            case "snow" -> 5200.0F;
            case "leaf" -> 6500.0F;
            case "mist" -> 1900.0F;
            default -> 2100.0F;
         };
         for (int p = 0; p < n; p++) {
            float h1 = IsleWorld.hash(p, j, 5);
            double run = now % 86400000L / period + h1;
            float t = (float)(run - Math.floor(run));
            int turn = (int)Math.floor(run) & 1023;
            float ax = (IsleWorld.hash(p, turn, j) * 2.0F - 1.0F) * e.r();
            float az = (IsleWorld.hash(turn, p, j + 40) * 2.0F - 1.0F) * e.r();
            float px = e.x() + ax;
            float py = e.y();
            float pz = e.z() + az;
            float al = (float)Math.sin(t * Math.PI);
            float size = 1.0F;
            switch (e.t()) {
               case "smoke" -> {
                  px = e.x() + ax * 0.4F + t * 3.0F;
                  pz = e.z() + az * 0.4F;
                  py += t * 9.0F;
                  size = 1.2F + t * 2.2F;
                  al *= 0.42F;
               }
               case "ember" -> {
                  py += t * 8.0F;
                  px += (float)Math.sin(t * 9.0F + p) * 0.8F;
                  size = 0.7F;
               }
               case "snow", "leaf" -> {
                  py += 8.0F - t * 18.0F;
                  px += (float)Math.sin(t * 7.0F + p) * 1.6F;
                  size = 0.7F;
                  al *= 0.9F;
               }
               case "mist" -> {
                  py += t * 2.5F;
                  size = 1.4F + t * 1.6F;
                  al *= 0.35F;
               }
               default -> {
                  py += IsleWorld.hash(p, turn, 77) * 5.0F + t;
                  size = 0.6F;
               }
            }
            m.point(yaw, px, py, pz, width, o);
            int d = Math.max(1, Math.round(size * m.block(width)));
            int x = Math.round(o[0]) - d / 2;
            int y = Math.round(o[1]) - d / 2;
            Boxes.add(x, y, x + d, y + d, (int)(255 * al) << 24 | e.rgb());
         }
      }
      Boxes.flush(g);
   }

   private void close() {
      this.pop = null;
      this.popArea = null;
   }

   private Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new Hit(x, y, w, h, r, null));
   }

   private void header(GuiGraphicsExtractor g, int mx, int my) {
      Theme.big(g, this.font, "Sky", 16, 14, 1.5F, Theme.GOLD);
      int x = 16 + (int)(this.font.width("Sky") * 1.5F);
      Theme.big(g, this.font, "Net", x, 14, 1.5F, Theme.TEXT);
      g.text(this.font, "WARPS", x + (int)(this.font.width("Net") * 1.5F) + 6, 18, AC, false);

      Theme.rrect(g, this.W / 2 - 110, 11, 220, 21, 7, 0xE8100C2B);
      Theme.ring(g, this.W / 2 - 110, 11, 220, 21, 7, this.query.isBlank() ? 0x907A4CFF : Gui.GOLD);
      g.text(this.font, "⌕", this.W / 2 - 103, 17, AC, false);

      String close = "Close";
      String orig = "Hypixel menu";
      int cx = this.W - 16 - this.font.width(close) - 16;
      Chrome.pill(g, this.font, cx, 13, close, false, AC, mx, my, this.adder(), this::onClose);
      cx -= this.font.width(orig) + 22;
      Chrome.pill(g, this.font, cx, 13, orig, false, AC, mx, my, this.adder(), WarpMenu::openOriginal);
   }

   /** Leiste unten: Favoriten mit den Tasten 1–9. */
   private void favorites(GuiGraphicsExtractor g, int mx, int my) {
      List<Warp> fav = WarpMenu.favorites();
      Isle at = this.pop != null ? this.pop : this.hover;
      String hint = this.pop != null ? "Click a spot to warp · ★ = favorite (keys 1-9) · Esc closes the list"
         : at != null ? "Click: warp to " + at.warps()[0].name() + " · Right-click: " + (at.warps().length > 1 ? "choose from " + at.warps().length + " spots" : "open list, ★ = favorite")
         : "Click an island to warp · right-click for all its spots · keys 1-9 = favorites";
      g.text(this.font, Theme.fit(this.font, hint, this.W - 32), (this.W - Math.min(this.W - 32, this.font.width(hint))) / 2, this.H - 12, 0xFF8E86B8, false);
      if (fav.isEmpty()) {
         return;
      }
      int pad = 24;
      int total = -5;
      for (Warp w : fav) {
         total += this.font.width(w.name()) + pad + 5;
      }
      // zu viele lange Namen: Text kürzen statt über den Rand zu laufen
      int cut = total > this.W - 32 ? (this.W - 32 + 5) / fav.size() - pad - 5 : 1000;
      int sum = -5;
      for (Warp w : fav) {
         sum += Math.min(cut, this.font.width(w.name())) + pad + 5;
      }
      int x = (this.W - sum) / 2;
      int y = this.H - 34;
      for (int n = 0; n < fav.size(); n++) {
         Warp w = fav.get(n);
         String name = Theme.fit(this.font, w.name(), cut);
         int bw = Math.min(cut, this.font.width(w.name())) + pad;
         boolean over = mx >= x && mx < x + bw && my >= y && my < y + 18;
         Theme.rrect(g, x, y, bw, 18, 6, over ? 0xF0362A78 : 0xE0160F38);
         Theme.ring(g, x, y, bw, 18, 6, over ? Gui.GOLD : 0x907A4CFF);
         g.text(this.font, String.valueOf(n + 1), x + 7, y + 5, Gui.GOLD, false);
         g.text(this.font, name, x + 17, y + 5, over ? 0xFFFFFFFF : Theme.TEXT, false);
         this.hits.add(new Hit(x, y, bw, 18, () -> this.warp(w), () -> this.star(w)));
         x += bw + 5;
      }
   }

   /** Rechtsklick auf eine Insel: alle Ziele, bleibt offen bis zum nächsten Klick daneben. */
   private void popup(GuiGraphicsExtractor g, Isle i, int mx, int my) {
      Warp[] ws = i.warps();
      int cols = ws.length > 5 ? 2 : 1;
      int rows = (ws.length + cols - 1) / cols;
      String title = i.name();
      int cw = 0;
      for (Warp w : ws) {
         cw = Math.max(cw, this.font.width(w.name()) + 40);
      }
      cw = Math.max(cw, (this.font.width(title) + 34 + cols - 1) / cols);
      int w = cw * cols + 8;
      int h = rows * 18 + 28;
      int x = Math.max(6, Math.min(this.W - w - 6, this.px(i) - w / 2));
      int y = this.labelY(i) + 16;
      if (y + h > this.H - 38) {
         y = Math.max(36, this.labelY(i) - 3 - h);
      }
      this.popArea = new Hit(x, y, w, h, null, null);
      this.hits.add(new Hit(x, y, w, h, () -> {
      }, () -> {
      }));
      Theme.rrect(g, x - 2, y - 2, w + 4, h + 4, 9, 0x70000000);
      Theme.rrect(g, x, y, w, h, 7, 0xFC1F174F, 0xFC0F0B2A);
      Theme.ring(g, x, y, w, h, 7, Gui.GOLD);
      g.text(this.font, title, x + 10, y + 8, Gui.GOLD, false);
      boolean cross = mx >= x + w - 20 && mx < x + w && my >= y && my < y + 20;
      g.text(this.font, "✕", x + w - 15, y + 8, cross ? 0xFFFFFFFF : Theme.MUTE, false);
      this.hits.add(new Hit(x + w - 20, y, 20, 20, this::close, this::close));
      g.fill(x + 8, y + 20, x + w - 8, y + 21, 0x607A4CFF);
      for (int n = 0; n < ws.length; n++) {
         Warp wp = ws[n];
         int rx = x + 4 + n / rows * cw;
         int ry = y + 24 + n % rows * 18;
         boolean over = mx >= rx && mx < rx + cw && my >= ry && my < ry + 18;
         boolean star = over && mx >= rx + cw - 20;
         if (over) {
            Theme.rrect(g, rx, ry, cw, 18, 5, 0x607A4CFF);
         }
         g.fill(rx + 7, ry + 8, rx + 10, ry + 11, over ? Gui.GOLD : AC);
         g.text(this.font, wp.name(), rx + 16, ry + 5, over && !star ? 0xFFFFFFFF : Theme.TEXT, false);
         boolean fav = WarpMenu.favorite(wp);
         g.text(this.font, fav ? "★" : "☆", rx + cw - 14, ry + 5, star ? 0xFFFFFFFF : fav ? Gui.GOLD : Theme.DIM, false);
         this.hits.add(new Hit(rx, ry, cw - 20, 18, () -> this.warp(wp), () -> this.star(wp)));
         this.hits.add(new Hit(rx + cw - 20, ry, 20, 18, () -> this.star(wp), () -> this.star(wp)));
      }
   }

   private void results(GuiGraphicsExtractor g, List<Warp> found, int mx, int my) {
      int n = Math.min(6, found.size());
      int x = this.W / 2 - 110;
      int y = 34;
      int h = Math.max(1, n) * 18 + 6;
      Theme.rrect(g, x, y, 220, h, 7, 0xFA1B1445, 0xFA0F0B2A);
      Theme.ring(g, x, y, 220, h, 7, 0xC07A4CFF);
      if (n == 0) {
         g.text(this.font, "No warp found", x + 10, y + 8, Theme.MUTE, false);
         return;
      }
      for (int j = 0; j < n; j++) {
         Warp w = found.get(j);
         int ry = y + 3 + j * 18;
         boolean over = mx >= x && mx < x + 220 && my >= ry && my < ry + 18;
         if (j == this.sel || over) {
            Theme.rrect(g, x + 3, ry, 214, 18, 5, j == this.sel ? 0x807A4CFF : 0x407A4CFF);
         }
         g.text(this.font, w.name(), x + 10, ry + 5, j == this.sel ? Gui.GOLD : Theme.TEXT, false);
         String isle = j == this.sel ? "Enter ⏎" : WarpMenu.isle(w).name();
         g.text(this.font, isle, x + 210 - this.font.width(isle), ry + 5, Theme.MUTE, false);
         this.hits.add(new Hit(x, ry, 220, 18, () -> this.warp(w), () -> this.star(w)));
      }
   }

   // ---------------- Eingaben ----------------

   private void warp(Warp w) {
      Fx.sound("ui.button.click", 1.4F, 0.35F);
      WarpMenu.go(w);
   }

   private void star(Warp w) {
      WarpMenu.toggle(w);
      Fx.sound("ui.button.click", 1.8F, 0.25F);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent re, boolean doubled) {
      MouseButtonEvent e = new MouseButtonEvent(re.x() * this.f, re.y() * this.f, re.buttonInfo());
      int b = net.skynet.compat.Mc.button(re);
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (h.at(e.x(), e.y())) {
            Runnable r = b == 0 ? h.left() : b == 1 ? h.right() : null;
            if (r != null) {
               r.run();
            }
            return true;
         }
      }
      this.close();
      return super.mouseClicked(e, doubled);
   }

   @Override
   public boolean keyPressed(KeyEvent e) {
      int key = e.key();
      if (key == InputConstants.KEY_ESCAPE && this.pop != null) {
         this.close();
         return true;
      }
      if (this.query.isBlank()) {
         List<Warp> fav = WarpMenu.favorites();
         int n = key - InputConstants.KEY_1;
         if (n >= 0 && n < 9 && n < fav.size()) {
            this.warp(fav.get(n));
            return true;
         }
      } else {
         List<Warp> found = WarpMenu.search(this.query);
         int n = Math.min(6, found.size());
         if (n > 0 && (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP)) {
            this.sel = Math.floorMod(this.sel + (key == InputConstants.KEY_DOWN ? 1 : -1), n);
            return true;
         }
         if (n > 0 && (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER)) {
            this.warp(found.get(Math.min(this.sel, n - 1)));
            return true;
         }
      }
      return super.keyPressed(e);
   }
}
