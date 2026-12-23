package net.skynet.slayer;

import com.mojang.blaze3d.platform.InputConstants;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.common.Chrome;
import net.skynet.common.Fx;
import net.skynet.common.Prices;
import net.skynet.compat.Grab;
import net.skynet.gui.Boxes;
import net.skynet.gui.SkinView;

/** Zeichnet und steuert die Seiten von SkyNet Wrapped; WrappedScreen reicht nur Bild und Eingaben durch. */
final class WrappedShow {
   private static final int GOLD = 0xFFFFD166;
   private static final int WHITE = 0xFFF6F7FF;
   private static final int SOFT = 0xFFD3D9EC;
   private static final int DIM = 0xFF97A1BE;
   private static final int BLACK = 0xFF000000;
   private static final int[] RANK = {0xFF7A8BB5, 0xFF6FA8FF, 0xFF5B6BFF, 0xFFFF5FE0, 0xFFB14CFF, 0xFFFFC23D};
   private static final String[] RANK_NAME = {"", "Rare", "Very rare", "Crazy rare", "RNGesus", "Golden"};
   private static final float[] BOSS_H = {5.6F, 4.2F, 4.6F, 6.6F, 5.6F, 5.8F};
   private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
   private static final DateTimeFormatter DAY_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
   private static final DateTimeFormatter WEEKDAY = DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.ENGLISH);
   private static final long WIPE = 640L;

   enum Page {
      INTRO(7500, 0xFF9A6BFF),
      DROPS(8000, 0xFF4FD1FF),
      BEST(9000, 0xFFFFD166),
      PODIUM(8500, 0xFFFF8A5B),
      BOSSES(9000, 0xFF3DDC84),
      LUCK(10000, 0xFF5BE49B),
      DUNGEONS(8500, 0xFFFF5B6E),
      DIANA(9000, 0xFFFFB347),
      FISHING(9000, 0xFF3FD0D4),
      CLOCK(9500, 0xFF8C9BFF),
      TITLE(8000, 0xFFFF6FB5),
      SUMMARY(0, 0xFF9A6BFF),
      EMPTY(0, 0xFF9A6BFF);

      final long ms;
      final int color;

      Page(long ms, int color) {
         this.ms = ms;
         this.color = color;
      }
   }

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }

   /** nur für Tests: fremde Spielfigur */
   static String skin = null;

   private Wrapped.Data d;
   private final List<Page> pages = new ArrayList<>();
   private final List<Hit> hits = new ArrayList<>();
   private final Runnable close;
   private int at = 0;
   private int to = -1;
   private double wipe = 0.0;
   private double page = 0.0;
   private double was = 0.0;
   private boolean paused = false;
   private long last = System.nanoTime();
   private long opened = System.currentTimeMillis();
   private long lastTick = 0L;
   private boolean shoot = false;
   private long flash = 0L;
   private String note = "";
   private long noteAt = 0L;

   private GuiGraphicsExtractor g;
   private Font font;
   private int W;
   private int H;
   private float cx;
   /** linker und rechter Rand des Inhalts, auf breiten Bildschirmen nicht ganz außen */
   private float l;
   private float r;
   /** Sekunden für Bewegungen, die auch in der Pause weiterlaufen */
   private double s;
   private long t;
   private int ac;

   WrappedShow(Runnable close) {
      this.close = close;
      this.load();
      this.enter();
   }

   private void load() {
      Page cur = this.pages.isEmpty() ? null : this.pages.get(this.at);
      this.d = Wrapped.collect();
      this.pages.clear();
      if (this.d.empty()) {
         this.pages.add(Page.EMPTY);
         this.at = 0;
         return;
      }
      this.pages.add(Page.INTRO);
      this.add(Page.DROPS, this.d.drops > 0L);
      this.add(Page.BEST, this.d.best != null);
      this.add(Page.PODIUM, this.d.top.size() >= 3 && this.d.top.get(2).worth() > 0.0);
      this.add(Page.BOSSES, this.d.boss != null && this.d.bossTotal >= 5L);
      this.add(Page.LUCK, this.d.luck >= 0.0);
      this.add(Page.DUNGEONS, this.d.loot >= 5L && floor(this.d.floors) > 0);
      this.add(Page.DIANA, this.d.burrows >= 10L);
      this.add(Page.FISHING, this.d.creatures >= 10L);
      this.add(Page.CLOCK, this.d.timed >= 20);
      this.pages.add(Page.TITLE);
      this.pages.add(Page.SUMMARY);
      this.at = Math.max(0, this.pages.indexOf(cur));
   }

   private void add(Page p, boolean on) {
      if (on) {
         this.pages.add(p);
      }
   }

   List<Page> pages() {
      return this.pages;
   }

   /** Direkt auf eine Seite springen, dort nach ms Millisekunden stehen bleiben (für Tests) */
   void hold(Page p, long ms) {
      this.at = Math.max(0, this.pages.indexOf(p));
      this.to = -1;
      this.page = this.was = ms;
      this.paused = true;
   }

   // ------------------------------------------------------------------ Ablauf und Eingaben

   private void go(int i) {
      if (i >= 0 && i < this.pages.size() && this.to < 0 && i != this.at) {
         this.to = i;
         this.wipe = 0.0;
         this.paused = false;
         Fx.sound("block.amethyst_block.resonate", 0.9F, 0.7F);
      }
   }

   private void enter() {
      switch (this.pages.get(this.at)) {
         case INTRO -> Fx.sound("block.note_block.chime", 0.8F, 0.6F);
         case PODIUM, TITLE -> Fx.sound("entity.firework_rocket.launch", 1.0F, 0.4F);
         case SUMMARY -> Fx.sound("ui.toast.challenge_complete", 1.2F, 0.35F);
         default -> Fx.sound("block.note_block.bell", 1.0F, 0.35F);
      }
   }

   boolean click(double mx, double my) {
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (mx >= h.x && mx < h.x + h.w && my >= h.y && my < h.y + h.h) {
            h.r.run();
            return true;
         }
      }
      Page p = this.pages.get(this.at);
      if (p != Page.SUMMARY && p != Page.EMPTY) {
         this.go(this.at + (mx < this.W * 0.28 ? -1 : 1));
      }
      return true;
   }

   boolean key(int k) {
      if (k == InputConstants.KEY_RIGHT || k == InputConstants.KEY_D) {
         this.go(this.at + 1);
      } else if (k == InputConstants.KEY_LEFT || k == InputConstants.KEY_A) {
         this.go(this.at - 1);
      } else if (k == InputConstants.KEY_SPACE) {
         this.paused = !this.paused;
      } else if (k == InputConstants.KEY_C) {
         this.shoot = true;
      } else {
         return false;
      }
      return true;
   }

   void scroll(double v) {
      this.go(this.at - (int)Math.signum(v));
   }

   void draw(GuiGraphicsExtractor g, Font font, int W, int H, int mx, int my) {
      long now = System.nanoTime();
      double dt = Math.min(100.0, (now - this.last) / 1000000.0);
      this.last = now;
      this.g = g;
      this.font = font;
      this.W = W;
      this.H = H;
      this.cx = W / 2.0F;
      float u = Math.min(W, 960);
      this.l = this.cx - u / 2.0F + u * 0.07F;
      this.r = this.cx + u / 2.0F - u * 0.07F;
      this.s = (System.currentTimeMillis() - this.opened) / 1000.0;
      this.hits.clear();
      boolean bare = this.shoot;
      this.shoot = false;
      if (this.to >= 0) {
         double before = this.wipe;
         this.wipe += dt;
         if (before < WIPE / 2.0 && this.wipe >= WIPE / 2.0) {
            this.at = this.to;
            this.page = this.was = 0.0;
            this.enter();
         }
         if (this.wipe >= WIPE) {
            this.to = -1;
         }
      }
      Page p = this.pages.get(this.at);
      this.was = this.page;
      if (!this.paused && !(this.to >= 0 && this.wipe < WIPE / 2.0)) {
         this.page += dt;
      }
      if (p.ms > 0L && this.page >= p.ms && this.to < 0 && !this.paused) {
         this.go(this.at + 1);
      }
      this.t = (long)this.page;
      this.ac = p == Page.BOSSES ? this.d.boss.color | BLACK : p.color;
      try {
         switch (p) {
            case INTRO -> this.intro();
            case DROPS -> this.drops();
            case BEST -> this.best();
            case PODIUM -> this.podium();
            case BOSSES -> this.bosses();
            case LUCK -> this.luck();
            case DUNGEONS -> this.dungeons();
            case DIANA -> this.diana();
            case FISHING -> this.fishing();
            case CLOCK -> this.clock();
            case TITLE -> this.title();
            case SUMMARY -> this.summary(mx, my, bare);
            default -> this.nothing(mx, my);
         }
      } catch (RuntimeException e) {
         this.skip(p, e);
         return;
      }
      g.nextStratum();
      if (this.to >= 0) {
         this.wipe();
      }
      if (bare) {
         // läuft vor dem nächsten Bild: dann ist dieses ohne Knöpfe fertig gezeichnet
         Minecraft.getInstance().schedule(this::save);
         return;
      }
      g.nextStratum();
      this.controls(p, mx, my);
   }

   /** Seite mit Fehler: ins Log schreiben und auslassen, statt das Spiel abstürzen zu lassen */
   private void skip(Page p, RuntimeException e) {
      net.skynet.Safe.run("wrapped " + p, () -> {
         throw e;
      });
      for (int i = 0; i < 4; i++) {
         Boxes.release(this.g);
      }
      this.pages.remove(p);
      this.at = Math.max(0, Math.min(this.at, this.pages.size() - 1));
      this.to = -1;
      this.page = this.was = 0.0;
      if (this.pages.isEmpty()) {
         this.close.run();
      }
   }

   private void controls(Page p, int mx, int my) {
      if (p == Page.EMPTY) {
         return;
      }
      int n = this.pages.size();
      float x0 = this.cx - Math.min(this.W - 24, 620) / 2.0F, w = Math.min(this.W - 24, 620) / (float)n;
      Boxes.hold();
      for (int i = 0; i < n; i++) {
         int a = Math.round(x0 + i * w), b = Math.round(x0 + (i + 1) * w) - 4;
         float k = i < this.at ? 1.0F : i > this.at ? 0.0F : p.ms == 0L ? 1.0F : (float)Math.min(1.0, this.page / p.ms);
         Boxes.add(a, 10, b, 13, 0x48FFFFFF);
         Boxes.add(a, 10, a + Math.round((b - a) * k), 13, 0xF0FFFFFF);
         int to = i;
         this.hits.add(new Hit(a, 4, b - a + 4, 15, () -> this.go(to)));
      }
      Boxes.release(this.g);
      long since = System.currentTimeMillis() - this.opened;
      if (this.paused) {
         this.text("PAUSED", this.cx, 19, 1.0F, WHITE, 0.5F);
      } else if (p != Page.SUMMARY && since < 9000L) {
         this.text("Click or → next   ← back   Space pause   C copy this page", this.cx, this.H - 14, 1.0F, RevealScreen.a(WHITE, 0.6F * RevealScreen.clamp((9000L - since) / 800.0F)), 0.5F);
      }
      float f = 1.0F - RevealScreen.clamp((System.currentTimeMillis() - this.flash) / 380.0F);
      if (f > 0.0F) {
         this.g.fill(0, 0, this.W, this.H, RevealScreen.a(-1, 0.7F * f));
      }
      long age = System.currentTimeMillis() - this.noteAt;
      if (!this.note.isEmpty() && age < 4200L) {
         float k = RevealScreen.easeOut(RevealScreen.clamp(age / 220.0F)) * RevealScreen.clamp((4200L - age) / 300.0F);
         int nw = this.font.width(this.note) + 24, nx = Math.round(this.cx) - nw / 2, ny = Math.round(28 - 14 * (1.0F - k));
         net.skynet.common.Theme.box(this.g, nx, ny, nw, 20, RevealScreen.a(0xFF10131F, 0.95F * k), RevealScreen.a(0xFF5BE49B, 0.8F * k));
         this.text(this.note, this.cx, ny + 6, 1.0F, RevealScreen.a(WHITE, k), 0.5F);
      }
   }

   /** Übergang: Kacheln in der Farbe der nächsten Seite wachsen zu und wieder auf */
   private void wipe() {
      double half = WIPE / 2.0;
      boolean in = this.wipe < half;
      double k = in ? this.wipe / half : (this.wipe - half) / half;
      int c = this.pages.get(this.to).color, n = Math.max(12, this.W / 52), m = Math.max(7, this.H / 52);
      float tw = this.W / (float)n, th = this.H / (float)m;
      Boxes.hold();
      for (int y = 0; y < m; y++) {
         for (int x = 0; x < n; x++) {
            float wait = 0.55F * ((float)x / n * 0.7F + RevealScreen.rnd(x * 31 + y * 7 + 5) * 0.3F);
            float v = RevealScreen.clamp((float)(k - wait) / 0.42F);
            v = in ? RevealScreen.easeOut(v) : 1.0F - v * v;
            if (v > 0.0F) {
               float hx = tw / 2.0F * v, hy = th / 2.0F * v, mx = (x + 0.5F) * tw, my = (y + 0.5F) * th;
               int col = RevealScreen.mix(c, 0xFF0B0A18, 0.62F + 0.22F * RevealScreen.rnd(x * 13 + y * 57));
               Boxes.add((int)Math.floor(mx - hx), (int)Math.floor(my - hy), (int)Math.ceil(mx + hx), (int)Math.ceil(my + hy), col);
            }
         }
      }
      Boxes.release(this.g);
   }

   // ------------------------------------------------------------------ Bausteine

   private float in(long from, long dur) {
      return RevealScreen.clamp((this.t - from) / (float)dur);
   }

   private float ease(long from, long dur) {
      return RevealScreen.easeOut(this.in(from, dur));
   }

   /** genau einmal wahr, wenn die Seite ms Millisekunden alt wird */
   private boolean now(long ms) {
      return this.was < ms && this.page >= ms;
   }

   private double up(double v, long from, long dur) {
      float k = this.in(from, dur);
      long now = System.currentTimeMillis();
      if (k > 0.0F && k < 1.0F && now - this.lastTick > 75L && !this.paused) {
         this.lastTick = now;
         Fx.sound("block.note_block.hat", 0.9F + 0.9F * k, 0.16F);
      }
      return v * RevealScreen.easeOut(k);
   }

   private static int a(int c, float k) {
      return RevealScreen.a(c, k);
   }

   private static int mix(int a, int b, float k) {
      return RevealScreen.mix(a, b, k);
   }

   private static float rnd(int i) {
      return RevealScreen.rnd(i);
   }

   private void text(String s, float x, float y, float k, int c, float align) {
      if (c >>> 24 < 8) {
         return; // fast durchsichtige Schrift zeichnet Minecraft sonst deckend
      }
      this.g.pose().pushMatrix();
      this.g.pose().translate(x - this.font.width(s) * k * align, y);
      this.g.pose().scale(k, k);
      this.g.text(this.font, s, 0, 0, c, true);
      this.g.pose().popMatrix();
   }

   private void raw(String s, float x, float y, float k, int c) {
      if (c >>> 24 >= 8) {
         this.g.pose().pushMatrix();
         this.g.pose().translate(x, y);
         this.g.pose().scale(k, k);
         this.g.text(this.font, s, 0, 0, c, false);
         this.g.pose().popMatrix();
      }
   }

   /** Große Schrift mit Tiefe, oben heller als unten; gibt die Breite zurück */
   private float big(String s, float x, float y, float k, int c, float align, float al) {
      float w = this.font.width(s) * k, x0 = x - w * align;
      if (al < 0.03F) {
         return w;
      }
      int deep = mix(c, 0xFF05030C, 0.68F), n = Math.max(2, Math.round(k * 0.85F));
      for (int i = n; i >= 1; i--) {
         this.raw(s, x0 + i, y + i, k, a(i == n ? 0xFF05030C : deep, i == n ? al * 0.55F : al));
      }
      this.raw(s, x0, y, k, a(c, al));
      if (al > 0.97F) {
         this.g.enableScissor((int)x0 - 2, (int)y - 2, (int)(x0 + w) + 4, Math.round(y + 3.5F * k));
         this.raw(s, x0, y, k, mix(c, -1, 0.42F));
         this.g.disableScissor();
      }
      return w;
   }

   /** Buchstaben fallen einzeln herunter */
   private void fall(String s, float x, float y, float k, int c, long from) {
      for (int i = 0; i < s.length(); i++) {
         String ch = s.substring(i, i + 1);
         float q = this.in(from + i * 75L, 420L);
         if (q > 0.0F) {
            this.big(ch, x, y - (1.0F - RevealScreen.easeOutBack(q)) * 70.0F, k, c, 0.0F, RevealScreen.clamp(q * 2.5F));
         }
         x += this.font.width(ch) * k;
      }
   }

   /** Schrift, die ab from von links hereinrutscht */
   private void slide(String s, float x, float y, float k, int c, float align, long from) {
      float q = this.ease(from, 420L);
      this.text(s, x - (1.0F - q) * 24.0F, y, k, a(c, q), align);
   }

   private float fit(String s, float k, float w) {
      return Math.min(k, w / Math.max(1, this.font.width(s)));
   }

   private void glow(float x, float y, float rx, float ry, int c, float k) {
      RevealScreen.glow2(this.g, x, y, rx, ry, c, (int)(255.0F * RevealScreen.clamp(k)));
   }

   private void back(int top, int bottom) {
      this.g.fillGradient(0, 0, this.W, this.H, top, bottom);
      float b = (float)this.s;
      this.glow(this.W * (0.18F + 0.06F * (float)Math.sin(b * 0.31F)), this.H * (0.2F + 0.08F * (float)Math.cos(b * 0.27F)), this.W * 0.46F, this.H * 0.7F, this.ac, 0.3F);
      this.glow(this.W * (0.86F + 0.05F * (float)Math.cos(b * 0.23F)), this.H * (0.85F + 0.07F * (float)Math.sin(b * 0.35F)), this.W * 0.42F, this.H * 0.62F, this.ac, 0.26F);
   }

   /** Kreis mit feinen Stufen, auch wenn er groß ist */
   private void disc(float x, float y, float q, int c) {
      Boxes.hold();
      for (int i = (int)-q; i < q; i += 2) {
         float hw = (float)Math.sqrt(Math.max(0.0F, q * q - (i + 1) * (i + 1)));
         Boxes.add(Math.round(x - hw), Math.round(y) + i, Math.round(x + hw), Math.round(y) + i + 2, c);
      }
      Boxes.release(this.g);
   }

   /** Schwebende Würfel */
   private void cubes(int n, int c, float al, int seed) {
      Boxes.hold();
      for (int i = 0; i < n; i++) {
         float z = 0.3F + 0.7F * rnd(seed + i * 5), size = 5 + 17 * z, way = this.H + size * 5;
         float y = this.H + size * 2 - (float)((rnd(seed + i * 7 + 1) * way + this.s * (7 + 17 * z)) % way);
         float x = rnd(seed + i * 11 + 2) * this.W + (float)Math.sin(this.s * 0.5 + i) * 9.0F;
         this.cube(x, y, size, mix(c, i % 3 == 0 ? -1 : BLACK, 0.22F), al * z);
      }
      Boxes.release(this.g);
   }

   /** Würfel von schräg oben, x/y = Mitte der Deckfläche */
   private void cube(float x, float y, float q, int c, float al) {
      float h = q * 0.5F, v = q * 1.1F;
      RevealScreen.poly(this.g, a(mix(c, -1, 0.3F), al), x, y - h, x + q, y, x, y + h, x - q, y);
      RevealScreen.poly(this.g, a(mix(c, BLACK, 0.15F), al), x - q, y, x, y + h, x, y + h + v, x - q, y + v);
      RevealScreen.poly(this.g, a(mix(c, BLACK, 0.42F), al), x, y + h, x + q, y, x + q, y + v, x, y + h + v);
   }

   /** Drehende Strahlen hinter einem Mittelpunkt */
   private void rays(float x, float y, int n, int c, float al) {
      float len = this.W * 0.75F, step = (float)(Math.PI * 2.0 / n), b = (float)(this.s * 0.12 % (Math.PI * 2.0));
      Boxes.hold();
      for (int i = 0; i < n; i++) {
         float w = b + i * step;
         RevealScreen.poly(this.g, a(c, al), x, y, x + (float)Math.cos(w) * len, y + (float)Math.sin(w) * len,
            x + (float)Math.cos(w + step * 0.5F) * len, y + (float)Math.sin(w + step * 0.5F) * len);
      }
      Boxes.release(this.g);
   }

   private void confetti(int n, long from, int seed) {
      if (this.t < from) {
         return;
      }
      float b = (this.t - from) / 1000.0F;
      Boxes.hold();
      for (int i = 0; i < n; i++) {
         float x = rnd(seed + i) * this.W + (float)Math.sin(b * 2.2F + i) * 14.0F, y = -20 - rnd(seed + i * 3 + 1) * this.H * 0.9F + b * (70 + 90 * rnd(seed + i * 5));
         if (y > this.H) {
            y = y % (this.H + 20);
         }
         int q = 2 + i % 3, wide = 1 + (int)Math.abs(q * 1.5F * Math.cos(b * 5.0F + i * 1.3F));
         Boxes.add((int)x, (int)y, (int)x + wide, (int)y + q, a(RANK[1 + i % 5], 0.95F));
      }
      Boxes.release(this.g);
   }

   /** Boden aus Blöcken, nach vorn größer */
   private void ground(float y, int top, int side, int seed) {
      Boxes.hold();
      float q = 22.0F, yy = y;
      for (int row = 0; yy < this.H; row++) {
         int x0 = -(int)(rnd(seed + row * 3) * q);
         for (int i = 0; x0 + i * q < this.W; i++) {
            int a = Math.round(x0 + i * q), b = Math.round(x0 + (i + 1) * q), y0 = Math.round(yy), y1 = Math.round(yy + q * 0.72F);
            float n = rnd(seed + row * 97 + i * 7);
            int c = mix(row == 0 ? top : mix(top, side, Math.min(1.0F, 0.35F + row * 0.3F)), BLACK, 0.1F + 0.26F * n + row * 0.05F);
            Boxes.add(a, y0, b, y1, c, mix(c, BLACK, 0.22F));
            Boxes.add(a, y0, b, y0 + 1, a(-1, row == 0 ? 0.3F : 0.1F));
            Boxes.add(b - 1, y0, b, y1, a(BLACK, 0.28F));
            for (int k = 0; k < 3; k++) { // Körnung
               int px = a + 2 + (int)(rnd(seed + i * 31 + k * 5 + row) * (q - 6)), py = y0 + 2 + (int)(rnd(seed + i * 17 + k * 3 + row) * (q * 0.72F - 5));
               Boxes.add(px, py, px + 3, py + 2, a(k == 0 ? -1 : BLACK, 0.09F));
            }
         }
         yy += q * 0.72F;
         q *= 1.32F;
      }
      Boxes.release(this.g);
   }

   private void item(Wrapped.Drop x, float px, float py, float size, float yaw, float al, float rim) {
      int c = RANK[Math.max(1, Math.min(5, x.rank()))];
      if (al > 0.02F && !Item3D.of(x.id(), x.name()).draw(this.g, px, py, size, yaw, 0.2F, 0.0F, al, c, rim, System.currentTimeMillis()) && al > 0.5F) {
         int q = Math.max(8, Math.round(size * 0.8F));
         ItemTex.draw(this.g, x.id(), x.name(), Math.round(px) - q / 2, Math.round(py) - q / 2, q, c);
      }
   }

   private float turn(double speed, double off) {
      return (float)((this.s * speed + off) % (Math.PI * 2.0));
   }

   private static String uuid() {
      if (skin != null) {
         return skin;
      }
      try {
         return Minecraft.getInstance().getUser().getProfileId().toString().replace("-", "");
      } catch (RuntimeException e) {
         return null;
      }
   }

   /** Eigene Spielfigur; ist der Skin nicht da, der beste Drop */
   private void figure(float x, float feet, float h, float yaw, float swing) {
      String id = uuid();
      if (id != null && SkinView.ready(id)) {
         SkinView.draw(this.g, id, Math.round(x), Math.round(feet), h / 34.0F, yaw, 0.1F, swing); // 0 = Gesicht nach vorn
      } else if (this.d.best != null) {
         this.item(this.d.best, x, feet - h * 0.5F, h * 0.62F, this.turn(0.8, 0.0), 1.0F, 0.5F);
      }
   }

   /** Runde Bühne */
   private void plate(float x, float y, float q, int c, float al) {
      RevealScreen.ellipse(this.g, x, y + 9, q * 1.12F, q * 0.26F, a(BLACK, 0.45F * al));
      Boxes.hold();
      RevealScreen.ellipse(this.g, x, y + 7, q, q * 0.2F, a(mix(c, BLACK, 0.72F), al));
      RevealScreen.ellipse(this.g, x, y, q, q * 0.2F, a(mix(c, BLACK, 0.3F), al));
      RevealScreen.ellipse(this.g, x, y, q * 0.95F, q * 0.185F, a(mix(c, BLACK, 0.58F), al));
      Boxes.release(this.g);
      this.glow(x, y, q * 0.9F, q * 0.24F, c, 0.55F * al);
   }

   private void boss(int kind, float height, float x, float feet, float px, float yaw, float hit, float rise) {
      Voxel.Model m = Voxel.boss(kind, false);
      Voxel.pose(m, kind, (float)(this.s % 3600.0), rise, hit);
      float z = 13.0F, f = px * z / height, hor = feet - 2.2F * f / z;
      Voxel.Light v = new Voxel.Light();
      v.amb = 0.52F;
      v.dif = 0.62F;
      v.pc = this.ac;
      v.px = -2.5F;
      v.py = 3.0F;
      v.pz = z - 4.0F;
      v.pi = 0.7F + hit;
      v.rim = 0.45F;
      v.rimC = this.ac;
      float s = height / m.height;
      Voxel.draw(this.g, m, (a, b, c, o) -> {
         o[0] = a;
         o[1] = b - 2.2F;
         o[2] = c;
      }, f, x, hor, 0.0F, -height * 1.05F * (1.0F - rise), z, yaw, s, v, -1.0F, kind * 131, this.eyes);
   }

   private final float[] eyes = new float[64];

   /** Balkenliste, breitester Balken = erster Eintrag */
   private void bars(List<Wrapped.Part> list, int max, float x, float y, float w, Function<String, String> name, ToIntFunction<String> color, long from) {
      int n = Math.min(max, list.size());
      float top = n == 0 ? 1.0F : list.get(0).n();
      for (int i = 0; i < n; i++) {
         Wrapped.Part p = list.get(i);
         float k = this.ease(from + i * 130L, 700L), yy = y + i * 25;
         int c = color.applyAsInt(p.name());
         String num = Wrapped.number(Math.round(p.n() * (double)k));
         this.text(net.skynet.common.Theme.fit(this.font, name.apply(p.name()), (int)w - 60), x, yy, 1.0F, a(WHITE, k), 0.0F);
         this.text(num, x + w, yy, 1.0F, a(mix(c, -1, 0.35F), k), 1.0F);
         int x0 = Math.round(x), yb = Math.round(yy + 11), x1 = Math.round(x + Math.max(3.0F, w * p.n() / top * k));
         Boxes.hold();
         Boxes.add(x0, yb, Math.round(x + w), yb + 7, a(BLACK, 0.4F * k));
         Boxes.add(x0, yb, x1, yb + 7, a(mix(c, -1, 0.15F), k), a(mix(c, BLACK, 0.2F), k));
         Boxes.add(x0, yb, x1, yb + 1, a(-1, 0.45F * k));
         Boxes.release(this.g);
      }
   }

   private static String pretty(String s) {
      return Trophies.pretty(s);
   }

   private static String coins(double v) {
      return v >= 1.0E9 ? String.format(Locale.ROOT, "%.2fB", v / 1.0E9) : v >= 1.0E8 ? String.format(Locale.ROOT, "%.0fM", v / 1000000.0) : v >= 1.0E7 ? String.format(Locale.ROOT, "%.1fM", v / 1000000.0) : Prices.coins(v);
   }

   private String range(boolean year) {
      if (this.d.from == 0L) {
         return "All time";
      }
      ZoneId z = ZoneId.systemDefault();
      String b = (year ? DAY_YEAR : DAY).format(Instant.ofEpochMilli(this.d.to).atZone(z)), a = DAY.format(Instant.ofEpochMilli(this.d.from).atZone(z));
      return b.startsWith(a) ? b : a + " – " + b;
   }

   private void pill(String s, float x, float y, int c, float align, float al) {
      int w = this.font.width(s) + 18, x0 = Math.round(x - w * align), y0 = Math.round(y);
      net.skynet.common.Theme.round(this.g, x0, y0, w, 17, a(c, 0.9F * al));
      this.raw(s, x0 + 9, y0 + 5, 1.0F, a(0xFF120C22, al));
   }

   // ------------------------------------------------------------------ Seiten

   private void intro() {
      float hor = this.H * 0.66F;
      this.g.fillGradient(0, 0, this.W, (int)hor, 0xFF1B0B4A, 0xFF7A2FB0);
      this.g.fillGradient(0, (int)hor, this.W, this.H, 0xFF24104F, 0xFF07040F);
      Boxes.hold();
      for (int i = 0; i < 70; i++) {
         float tw = 0.35F + 0.65F * (float)Math.abs(Math.sin(this.s * (0.6 + rnd(i) * 0.9) + i));
         int x = (int)(rnd(i * 3 + 900) * this.W), y = (int)(rnd(i * 5 + 901) * hor * 0.8F);
         Boxes.add(x, y, x + 1 + i % 2, y + 1 + i % 2, a(-1, 0.7F * tw));
      }
      Boxes.release(this.g);
      float fx = this.r - (this.r - this.l) * 0.235F, feet = this.H * 0.815F, fh = this.H * 0.52F;
      // Sonne mit Streifen hinter der Figur
      float q = this.H * 0.29F, up = this.ease(0L, 1300L), sy = hor - q * 0.45F + (1.0F - up) * q * 1.4F;
      this.glow(fx, sy, q * 2.4F, q * 2.0F, 0xFFFF7AC8, 0.5F * up);
      this.g.enableScissor(0, 0, this.W, (int)hor);
      Boxes.hold();
      for (int y = (int)-q; y < q; y += 3) {
         float hw = (float)Math.sqrt(Math.max(0.0F, q * q - y * y)), k = (y + q) / (2.0F * q);
         if (k < 0.52F || (int)(y + this.s * 6.0) / 3 % 4 != 0) {
            Boxes.add(Math.round(fx - hw), Math.round(sy + y), Math.round(fx + hw), Math.round(sy + y) + 3, mix(0xFFFFE08A, 0xFFFF4FA0, k));
         }
      }
      Boxes.release(this.g);
      this.g.disableScissor();
      // Gitterboden, läuft auf den Betrachter zu
      float run = (float)(this.s * 0.55 % 1.0);
      Boxes.hold();
      for (int i = 0; i < 14; i++) {
         float k = (i + run) / 14.0F, y = hor + (this.H - hor) * k * k;
         Boxes.add(0, (int)y, this.W, (int)y + 1 + (int)(k * 1.6F), a(0xFFFF7AE0, 0.18F + 0.5F * k));
      }
      Boxes.add(0, (int)hor, this.W, (int)hor + 1, 0xE0FFB0F0);
      Boxes.release(this.g);
      for (int i = -16; i <= 16; i++) {
         RevealScreen.line(this.g, this.cx + i * 26, hor, this.cx + i * 150, this.H, 1.0F, a(0xFFFF7AE0, 0.38F));
      }
      this.g.nextStratum();
      this.plate(fx, feet, 92, 0xFFB07CFF, 1.0F);
      this.orbit(fx, feet - fh * 0.45F, false);
      this.figure(fx, feet, fh, (float)Math.sin(this.s * 0.8) * 0.5F, (float)Math.sin(this.s * 2.6) * 0.35F);
      this.g.nextStratum();
      this.orbit(fx, feet - fh * 0.45F, true);
      this.g.nextStratum();
      float k = Math.min(8.4F, (this.r - this.l) * 0.5F / this.font.width("WRAPPED")), y = this.H * 0.27F;
      this.slide("YOUR", this.l + 3, y - 22, 2.0F, SOFT, 0.0F, 60L);
      this.fall("SKYNET", this.l, y, k, WHITE, 160L);
      this.fall("WRAPPED", this.l, y + k * 9.6F, k, GOLD, 520L);
      float b = this.ease(1500L, 500L), yy = y + k * 19.8F;
      this.pill(this.range(true), this.l + 2, yy, GOLD, 0.0F, b);
      this.slide("Everything SkyNet saw you do,", this.l + 3, yy + 28, 1.0F, SOFT, 0.0F, 1750L);
      this.slide("in about a minute.", this.l + 3, yy + 40, 1.0F, SOFT, 0.0F, 1850L);
   }

   private void orbit(float x, float y, boolean front) {
      int n = Math.min(8, this.d.show.size());
      float q = this.ease(500L, 1200L);
      for (int i = 0; i < n; i++) {
         double w = this.s * 0.55 + i * Math.PI * 2.0 / n;
         float z = (float)Math.sin(w);
         if (z > 0.0F == front) {
            this.item(this.d.show.get(i), x + (float)Math.cos(w) * 150 * q, y + z * 34 * q + (float)Math.sin(this.s * 1.3 + i) * 4.0F, 32 + 13 * z, this.turn(1.1, i), q * (0.78F + 0.22F * z), 0.35F);
         }
      }
   }

   private void drops() {
      this.back(0xFF0E3A66, 0xFF061022);
      this.g.nextStratum();
      int n = this.d.show.size();
      for (int i = 0; i < 20 && n > 0; i++) { // Regen aus den eigenen Drops, hinten klein und blass
         float z = i / 19.0F, size = 20 + 34 * z, way = this.H + size * 2;
         float x = (i * 0.618F + rnd(i + 60) * 0.1F) % 1.0F * this.W, y = -size + (float)((rnd(i * 3 + 61) * way + this.s * (26 + 52 * z)) % way);
         float mid = RevealScreen.clamp(Math.abs(x - this.cx) / (this.W * 0.3F));
         this.item(this.d.show.get(i % n), x, y, size, this.turn(0.6 + z, i), (0.35F + 0.65F * z) * (0.28F + 0.72F * mid), 0.2F);
      }
      this.g.nextStratum();
      this.glow(this.cx, this.H * 0.45F, this.W * 0.36F, this.H * 0.5F, 0xFF040A18, 0.95F);
      this.g.nextStratum();
      this.slide("YOU PULLED", this.cx, this.H * 0.15F, 2.0F, SOFT, 0.5F, 150L);
      String full = Wrapped.number(this.d.drops), num = Wrapped.number(Math.round(this.up(this.d.drops, 350L, 1700L)));
      float k = this.fit(full, 11.0F, (this.r - this.l) * 0.7F), y = this.H * 0.215F;
      this.big(num, this.cx, y, k, 0xFF7FE0FF, 0.5F, this.in(350L, 200L));
      this.slide(this.d.drops == 1L ? "drop" : "drops", this.cx, y + k * 9.2F, 2.0F, SOFT, 0.5F, 700L);
      if (this.d.worth >= 100000.0) {
         float q = this.ease(1900L, 500L);
         this.big(coins(this.up(this.d.worth, 1900L, 1300L)) + " coins", this.cx, this.H * 0.565F, 3.0F, GOLD, 0.5F, q);
         if (this.d.span >= 3) {
            this.slide("That is " + coins(this.d.worth / this.d.span) + " a day.", this.cx, this.H * 0.565F + 33, 1.0F, SOFT, 0.5F, 2900L);
         }
      }
      // nach Seltenheit
      float w = Math.min(560.0F, (this.r - this.l) * 0.86F), x = this.cx - w / 2.0F, yb = this.H * 0.76F, q = this.ease(2600L, 1200L);
      long sum = Math.max(1L, this.d.drops);
      Boxes.hold();
      Boxes.add((int)x - 2, (int)yb - 2, (int)(x + w) + 2, (int)yb + 18, a(BLACK, 0.5F * q));
      float px = x;
      for (int i = 1; i <= 5; i++) {
         if (this.d.byRank[i] > 0L) {
            float pw = Math.max(5.0F, w * this.d.byRank[i] / sum) * q;
            pw = Math.min(pw, x + w - px);
            Boxes.add(Math.round(px), (int)yb, Math.round(px + pw), (int)yb + 16, a(mix(RANK[i], -1, 0.18F), q), a(mix(RANK[i], BLACK, 0.18F), q));
            Boxes.add(Math.round(px), (int)yb, Math.round(px + pw), (int)yb + 2, a(-1, 0.4F * q));
            px += pw;
         }
      }
      Boxes.release(this.g);
      int c = 0, k0 = 0;
      for (int i = 1; i <= 5; i++) {
         c += this.d.byRank[i] > 0L ? 1 : 0;
      }
      for (int i = 1; i <= 5; i++) {
         if (this.d.byRank[i] > 0L) {
            float lx = x + w * (k0 + 0.5F) / c, v = this.ease(3000L + k0 * 160L, 400L);
            this.text(Wrapped.number(this.d.byRank[i]), lx, yb + 25, 1.5F, a(mix(RANK[i], -1, 0.3F), v), 0.5F);
            this.text(RANK_NAME[i], lx, yb + 40, 1.0F, a(SOFT, 0.85F * v), 0.5F);
            k0++;
         }
      }
   }

   private void best() {
      Wrapped.Drop b = this.d.best;
      int c = RANK[Math.max(1, Math.min(5, b.rank()))];
      long show = 1700L;
      float on = this.in(show, 260L), y = this.H * 0.66F, x = this.cx;
      this.g.fillGradient(0, 0, this.W, this.H, 0xFF120E1E, 0xFF050409);
      if (on > 0.0F) {
         this.glow(x, this.H * 0.4F, this.W * 0.6F, this.H * 0.75F, c, 0.42F * on);
         this.rays(x, this.H * 0.4F, 14, mix(c, -1, 0.3F), 0.085F * on);
      }
      // Lichtkegel
      float cone = this.ease(150L, 700L);
      RevealScreen.poly(this.g, a(mix(c, -1, 0.6F), 0.07F * cone), x - 16, 0, x + 16, 0, x + 112, y - 30, x - 112, y - 30);
      RevealScreen.poly(this.g, a(-1, 0.06F * cone), x - 8, 0, x + 8, 0, x + 66, y - 30, x - 66, y - 30);
      this.g.nextStratum();
      float hop = on > 0.0F ? RevealScreen.easeOutBack(this.in(show, 520L)) : 0.0F, size = this.H * 0.31F;
      TrophyScreen.block(this.g, x, y, 82, 42, 1.0F, c, 1.0F, on);
      this.g.nextStratum();
      float iy = y - 52 - size * 0.5F + (float)Math.sin(this.s * 1.4) * 3.0F;
      if (on > 0.0F) {
         this.glow(x, iy, size * 0.95F, size * 0.95F, c, 0.55F);
         this.item(b, x, iy, size * hop, this.turn(0.9, 0.0) + (1.0F - this.ease(show, 1500L)) * 9.0F, 1.0F, 0.55F);
      } else {
         float beat = 1.0F + 0.06F * (float)Math.sin(this.t / 90.0);
         this.big("?", x, iy - 34, 9.0F * beat, 0xFF55607E, 0.5F, 1.0F);
      }
      this.g.nextStratum();
      this.slide("YOUR BIGGEST SINGLE DROP", x, this.H * 0.075F, 2.0F, SOFT, 0.5F, 150L);
      if (on > 0.0F) {
         String n = net.skynet.common.Theme.clean(b.name());
         float k = this.fit(n, 4.2F, (this.r - this.l) * 0.86F), q = this.in(show, 220L);
         this.big(n, x, this.H * 0.735F, k * (1.0F + 0.5F * (1.0F - RevealScreen.easeOut(q))), mix(c, -1, 0.12F), 0.5F, q);
         float yy = this.H * 0.735F + k * 9.0F + 7;
         this.big(coins(this.up(b.each(), show + 500L, 1200L)) + " coins", x, yy, 2.0F, GOLD, 0.5F, this.in(show + 500L, 250L));
         this.slide(this.origin(b), x, yy + 25, 1.0F, SOFT, 0.5F, show + 1500L);
         String same = this.cookies(b.each());
         if (same != null) {
            this.slide(same, x, yy + 38, 1.0F, DIM, 0.5F, show + 2300L);
         }
         if (on < 1.0F) {
            this.g.fill(0, 0, this.W, this.H, a(-1, 0.8F * (1.0F - on)));
         }
      }
      if (this.now(show)) {
         Fx.sound("ui.toast.challenge_complete", 1.35F, 0.5F);
      }
   }

   private String origin(Wrapped.Drop b) {
      String from = b.src().equals("slayer") && !b.from().isEmpty() ? SlayerType.valueOf(b.from()).display : b.from().isEmpty() ? pretty(b.src()) : pretty(b.from());
      return "from " + from + (b.at() > 0L ? " on " + WEEKDAY.format(Instant.ofEpochMilli(b.at()).atZone(ZoneId.systemDefault())) : "");
   }

   private String cookies(double v) {
      double one = Trophies.price("Booster Cookie", "BOOSTER_COOKIE");
      return one > 0.0 && v >= one * 1.5 ? String.format(Locale.ROOT, "Enough for %.1f Booster Cookies.", v / one) : null;
   }

   private void podium() {
      this.back(0xFF5A1E2E, 0xFF160713);
      this.rays(this.cx, this.H * 0.95F, 18, this.ac, 0.06F);
      this.cubes(9, this.ac, 0.35F, 300);
      this.g.nextStratum();
      float base = this.H * 0.9F, gap = Math.min(212.0F, (this.r - this.l) * 0.3F);
      double max = this.d.top.get(0).worth();
      int[] place = {1, 0, 2}; // links Silber, Mitte Gold, rechts Bronze
      int[] col = {0xFFFFC93D, 0xFFC9D4EA, 0xFFE08A4A};
      for (int i = 0; i < 3; i++) {
         int p = place[i];
         Wrapped.Drop b = this.d.top.get(p);
         long from = 700L + (2 - p) * 750L;
         float q = RevealScreen.easeOutBack(this.in(from, 560L)), x = this.cx + (i - 1) * gap;
         float ph = this.H * (0.17F + 0.21F * (float)Math.sqrt(b.worth() / max)) * Math.max(0.0F, q);
         if (this.t < from) {
            continue;
         }
         if (this.now(from)) {
            Fx.sound("block.note_block.pling", 0.8F + 0.27F * (2 - p), 0.5F);
         }
         this.glow(x, base - ph, gap * 0.62F, this.H * 0.36F, col[p], 0.3F);
         TrophyScreen.block(this.g, x, base, gap * 0.385F, ph, 1.0F, col[p], 1.0F, 0.8F);
         this.g.nextStratum();
         float size = this.H * (p == 0 ? 0.235F : 0.19F), hop = this.in(from + 260L, 480L);
         float iy = base - ph - size * 0.62F - 6 - (1.0F - RevealScreen.easeOut(hop)) * 60.0F + (float)Math.sin(this.s * 1.5 + i) * 2.5F;
         this.item(b, x, iy, size, this.turn(0.8, i), RevealScreen.clamp(hop * 2.0F), 0.4F);
         this.g.nextStratum();
         float al = this.ease(from + 500L, 400L);
         String n = net.skynet.common.Theme.clean(b.name());
         float k = Math.max(0.9F, this.fit(n, 1.3F, gap * 0.74F));
         this.big(String.valueOf(p + 1), x, base - ph + 13, 3.2F, col[p], 0.5F, al);
         this.text(net.skynet.common.Theme.fit(this.font, n, (int)(gap * 0.74F / k)), x, base - ph + 47, k, a(WHITE, al), 0.5F);
         this.text(coins(b.worth()), x, base - ph + 61, 1.3F, a(GOLD, al), 0.5F);
         if (b.count() > 1L) {
            this.text(Wrapped.number(b.count()) + "×", x, base - ph + 76, 1.0F, a(SOFT, al), 0.5F);
         }
      }
      this.confetti(90, 2700L, 500);
      this.g.nextStratum();
      this.slide("WHAT PAID THE BILLS", this.cx, this.H * 0.075F, 3.0F, WHITE, 0.5F, 100L);
      double three = this.d.top.get(0).worth() + this.d.top.get(1).worth() + this.d.top.get(2).worth();
      if (this.d.worth > 0.0) {
         this.slide(String.format(Locale.ROOT, "Three items made %.0f%% of all your drop money.", three / this.d.worth * 100.0), this.cx, this.H * 0.075F + 32, 1.0F, SOFT, 0.5F, 3000L);
      }
   }

   /** Boss rechts, Zahl und Balken links */
   private void arena(int kind, float height, String head, long n, String unit, List<Wrapped.Part> list, Function<String, String> name, ToIntFunction<String> color, String extra) {
      this.g.fillGradient(0, 0, this.W, this.H, mix(this.ac, 0xFF07060E, 0.76F), 0xFF07060E);
      float bx = this.r - (this.r - this.l) * 0.215F, feet = this.H * 0.84F;
      this.glow(bx, this.H * 0.45F, this.W * 0.34F, this.H * 0.62F, this.ac, 0.5F);
      this.rays(bx, this.H * 0.46F, 12, this.ac, 0.05F);
      this.ground(this.H * 0.775F, mix(this.ac, 0xFF1A1626, 0.72F), 0xFF0D0A16, kind * 40 + 3);
      Boxes.hold();
      for (int i = 0; i < 40; i++) { // Glut
         float way = this.H * 0.8F, y = this.H * 0.85F - (float)((rnd(i) * way + this.s * (12 + 26 * rnd(i + 50))) % way), x = this.cx * 0.7F + rnd(i + 90) * this.W * 0.7F + (float)Math.sin(this.s + i) * 10.0F;
         int q = 1 + i % 3;
         Boxes.add((int)x, (int)y, (int)x + q, (int)y + q, a(mix(this.ac, -1, 0.4F), 0.75F * RevealScreen.clamp(y / (this.H * 0.5F))));
      }
      Boxes.release(this.g);
      this.g.nextStratum();
      RevealScreen.ellipse(this.g, bx, feet + 3, this.H * 0.2F, this.H * 0.035F, a(BLACK, 0.55F));
      float hit = this.t > 500L && this.t < 2400L ? (float)Math.pow(1.0 - (this.t % 210L) / 210.0, 2.0) : 0.0F;
      this.boss(kind, height, bx, feet, this.H * 0.5F, 0.35F + 0.22F * (float)Math.sin(this.s * 0.7), hit * 0.8F, this.ease(0L, 900L));
      this.g.nextStratum();
      float y = this.H * 0.135F, w = (this.r - this.l) * 0.47F;
      this.slide(head, this.l, y, 2.0F, SOFT, 0.0F, 150L);
      float k = this.fit(Wrapped.number(n), 9.5F, w);
      this.big(Wrapped.number(Math.round(this.up(n, 450L, 1900L))), this.l, y + 26, k, mix(this.ac, -1, 0.25F), 0.0F, this.in(450L, 200L));
      float yy = y + 26 + k * 9.0F + 6;
      this.slide(unit, this.l + 1, yy, this.fit(unit, 2.0F, w), WHITE, 0.0F, 800L);
      yy += 30;
      if (extra != null) {
         this.slide(extra, this.l + 1, yy, this.fit(extra, 1.0F, w), GOLD, 0.0F, 3400L);
         yy += 20;
      }
      if (list.size() > 1) {
         this.bars(list, (int)Math.max(2.0F, Math.min(6.0F, (this.H * 0.95F - yy) / 25.0F)), this.l, yy + 4, w, name, color, 1900L);
      }
   }

   private void bosses() {
      SlayerType b = this.d.boss;
      String extra = this.d.saved >= 1000.0 && this.d.free > 0L ? Wrapped.number(this.d.free) + (this.d.free == 1L ? " cocoon boss" : " cocoon bosses") + " saved you " + coins(this.d.saved) + " coins" : null;
      boolean one = this.d.bosses.size() == 1;
      this.arena(b.ordinal(), BOSS_H[b.ordinal()], "YOU DEFEATED", this.d.bossTotal, one ? b.display + " bosses" : "slayer bosses, mostly " + b.display, this.d.bosses,
         s -> SlayerType.valueOf(s).display, s -> SlayerType.valueOf(s).color | BLACK, extra);
   }

   private static int floor(List<Wrapped.Part> l) {
      String s = l.isEmpty() ? "" : l.get(0).name();
      return s.matches("[FM][1-7]") ? s.charAt(1) - '0' : 0;
   }

   private void dungeons() {
      this.arena(10 + floor(this.d.floors), 6.0F, "YOU LOOTED", this.d.loot, "dungeon drops, mostly on " + this.d.floors.get(0).name(), this.d.floors,
         s -> (s.startsWith("M") ? "Master Floor " : "Floor ") + s.substring(1), s -> s.startsWith("M") ? 0xFFFF5B6E : 0xFFFFA45B, null);
   }

   private void luck() {
      int n = Math.max(1, Math.min(99, (int)Math.round(this.d.luck * 100.0)));
      boolean good = n >= 50;
      this.ac = good ? 0xFF5BE49B : 0xFFFF7A6B;
      this.back(good ? 0xFF0C4A3A : 0xFF4A1822, 0xFF070B14);
      this.cubes(12, this.ac, 0.3F, 700);
      this.g.nextStratum();
      this.slide(good ? "YOU WERE LUCKIER THAN" : "THE RNG OWES YOU. LUCKIER THAN ONLY", this.cx, this.H * 0.09F, 2.0F, SOFT, 0.5F, 150L);
      long run = 2300L;
      int lit = (int)Math.floor(this.up(n, 700L, run) + 0.001);
      float w1 = this.font.width(String.valueOf(n)) * 9.0F, w2 = this.font.width("of 100 players") * 2.0F, x = this.cx - (w1 + 16 + w2) / 2.0F, y = this.H * 0.15F;
      this.big(String.valueOf(lit), x + w1, y, 9.0F, this.ac, 1.0F, this.in(500L, 250L));
      this.slide("of 100 players", x + w1 + 18, y + 44, 2.0F, WHITE, 0.0F, 600L);
      // die 100 Spieler
      int u = this.H >= 440 ? 2 : 1;
      float sx = 12.6F * u, sy = 17.0F * u, x0 = this.cx - sx * 10.0F + sx / 2.0F - 4 * u, y0 = this.H * 0.375F;
      Boxes.hold();
      for (int i = 0; i < 100; i++) {
         float q = RevealScreen.easeOutBack(this.in(150L + i * 5L, 300L));
         boolean on = i < lit, now = i == lit - 1 && this.t < 700L + run;
         float px = x0 + i % 20 * sx, py = y0 + i / 20 * sy + (1.0F - q) * 10.0F - (now ? 4 : 0) - (on ? (float)Math.max(0.0, Math.sin(this.s * 5.0 - i * 0.5)) * 2.0F : 0.0F);
         this.guy(px, py, u, on ? i : -1, RevealScreen.clamp(q));
      }
      Boxes.release(this.g);
      float yy = y0 + sy * 5.0F + 10;
      int kills = this.d.luckKills;
      this.slide("Imagine 100 players with your last " + Wrapped.number(kills) + " bosses and your +" + Math.round(this.d.mf) + " Magic Find.", this.cx, yy, 1.0F, SOFT, 0.5F, 3300L);
      this.slide("You got " + this.d.got + " rare drops, average would be " + String.format(Locale.ROOT, "%.1f", this.d.expected) + ".", this.cx, yy + 14, 1.5F, WHITE, 0.5F, 3900L);
      this.slide("Estimate from the wiki drop chances, only slayer drops of 1% and below.", this.cx, yy + 33, 1.0F, DIM, 0.5F, 4500L);
   }

   /** Kleiner Spieler, 8 × 14 Einheiten; i &lt; 0: noch grau */
   private void guy(float x, float y, int u, int i, float al) {
      int px = Math.round(x), py = Math.round(y);
      int skin = i < 0 ? 0xFF4A5468 : 0xFFE7B08A, hair = i < 0 ? 0xFF3A4356 : new int[]{0xFF5A3A22, 0xFF2B2B33, 0xFFC98A3A, 0xFF8A3B2A}[i * 7 % 4];
      int shirt = i < 0 ? 0xFF3A4356 : mix(this.ac, new int[]{0xFFFFFFFF, 0xFF1E7FD0, 0xFFFFD166, 0xFF0B3B2E}[i * 5 % 4], 0.3F), legs = i < 0 ? 0xFF2E3546 : 0xFF33407A;
      al *= i < 0 ? 0.75F : 1.0F;
      this.bit(px + 2 * u, py, 4 * u, 4 * u, a(skin, al));
      this.bit(px + 2 * u, py, 4 * u, u, a(hair, al));
      if (i >= 0) {
         this.bit(px + 2 * u + u / 2, py + 2 * u, Math.max(1, u / 2 + 1), 1, a(0xFF22304A, al));
         this.bit(px + 5 * u - u / 2, py + 2 * u, Math.max(1, u / 2 + 1), 1, a(0xFF22304A, al));
      }
      this.bit(px + 2 * u, py + 4 * u, 4 * u, 5 * u, a(shirt, al));
      this.bit(px, py + 4 * u, 2 * u, 5 * u, a(mix(shirt, BLACK, 0.18F), al));
      this.bit(px + 6 * u, py + 4 * u, 2 * u, 5 * u, a(mix(shirt, BLACK, 0.3F), al));
      this.bit(px + 2 * u, py + 9 * u, 2 * u, 5 * u, a(legs, al));
      this.bit(px + 4 * u, py + 9 * u, 2 * u, 5 * u, a(mix(legs, BLACK, 0.2F), al));
   }

   private void bit(int x, int y, int w, int h, int c) {
      Boxes.add(x, y, x + w, y + h, c);
   }

   private void hills(float y, float amp, double f, double off, int top, int bottom) {
      int q = 8;
      for (int x = 0; x < this.W; x += q) {
         double v = x * f + off;
         int h = Math.round((float)(Math.sin(v) * 0.6 + Math.sin(v * 2.3 + 1.0) * 0.3 + Math.sin(v * 5.1) * 0.1) * amp / 5.0F) * 5;
         Boxes.add(x, (int)y - h, x + q, this.H, top, bottom);
         Boxes.add(x, (int)y - h, x + q, (int)y - h + 2, 0x22FFFFFF);
      }
   }

   private void diana() {
      this.g.fillGradient(0, 0, this.W, (int)(this.H * 0.8F), 0xFF1A2A5E, 0xFFF0995A);
      float sx = this.W * 0.62F, sy = this.H * 0.56F;
      this.glow(sx, sy, this.H * 0.75F, this.H * 0.6F, 0xFFFFD98A, 0.75F);
      this.disc(sx, sy, this.H * 0.085F, 0xFFFFF0C0);
      Boxes.hold();
      this.hills(this.H * 0.62F, 26, 0.012, this.s * 0.012, 0xFF8A5A78, 0xFF6A4468);
      this.hills(this.H * 0.70F, 22, 0.017, 2.0 + this.s * 0.02, 0xFF56486A, 0xFF3A3450);
      this.hills(this.H * 0.765F, 14, 0.023, 4.0 + this.s * 0.03, 0xFF2F4A44, 0xFF1E302E);
      Boxes.release(this.g);
      this.ground(this.H * 0.8F, 0xFF5FA03C, 0xFF6B4A2E, 77);
      this.g.nextStratum();
      // Burrows: Strahl, Loch, fliegende Erde
      long step = 430L;
      int holes = (int)Math.min(14L, Math.max(0L, (this.t - 400L) / step) + 1L);
      for (int i = 0; i < holes && this.t > 400L; i++) {
         float age = this.t - 400L - i * step, x = this.W * (0.06F + 0.88F * ((i * 0.618F + 0.17F) % 1.0F)), y = this.H * (0.845F + 0.10F * rnd(i + 40)), q = 0.8F + (y / this.H - 0.84F) * 5.0F;
         float beam = RevealScreen.clamp(age / 160.0F) * RevealScreen.clamp((1500.0F - age) / 500.0F);
         if (beam > 0.0F) {
            int c = i % 4 == 0 ? 0xFFFF7A5B : i % 4 == 1 ? 0xFFFFD166 : i % 4 == 2 ? 0xFF7CFF9A : 0xFFFFB347;
            Boxes.hold();
            Boxes.add((int)(x - 5 * q), 0, (int)(x + 5 * q), (int)y, a(c, 0.02F), a(c, 0.42F * beam));
            Boxes.add((int)(x - 2 * q), 0, (int)(x + 2 * q), (int)y, a(-1, 0.02F), a(mix(c, -1, 0.6F), 0.8F * beam));
            Boxes.release(this.g);
            this.glow(x, y, 34 * q, 14 * q, c, 0.8F * beam);
         }
         float open = RevealScreen.easeOut(RevealScreen.clamp((age - 250.0F) / 300.0F));
         RevealScreen.ellipse(this.g, x, y, 17 * q * open, 5.5F * q * open, 0xFF4A3220);
         RevealScreen.ellipse(this.g, x, y + 1, 12.5F * q * open, 3.8F * q * open, 0xFF140C08);
         if (age > 250.0F && age < 1250.0F) {
            float b = (age - 250.0F) / 1000.0F;
            Boxes.hold();
            for (int k = 0; k < 16; k++) {
               float px = x + (rnd(i * 50 + k) - 0.5F) * 110 * b * q, py = y - (90 * b - 130 * b * b) * (0.5F + rnd(i * 50 + k + 20)) * q;
               int z = 2 + k % 3;
               Boxes.add((int)px, (int)py, (int)px + z, (int)py + z, a(k % 3 == 0 ? 0xFF6FB046 : 0xFF7A5434, 1.0F - b * b));
            }
            Boxes.release(this.g);
         }
      }
      this.g.nextStratum();
      this.glow(this.l + 150, this.H * 0.3F, 330, this.H * 0.42F, 0xFF0B1030, 0.75F);
      float y = this.H * 0.12F, w = (this.r - this.l) * 0.5F;
      this.g.nextStratum();
      this.slide("DIANA HAD YOU DIGGING", this.l, y, 2.0F, SOFT, 0.0F, 150L);
      float k = this.fit(Wrapped.number(this.d.burrows), 9.5F, w);
      this.big(Wrapped.number(Math.round(this.up(this.d.burrows, 450L, 2000L))), this.l, y + 26, k, 0xFFFFC463, 0.0F, this.in(450L, 200L));
      float yy = y + 26 + k * 9.0F + 6;
      this.slide("burrows", this.l + 1, yy, 2.0F, WHITE, 0.0F, 800L);
      List<String> facts = new ArrayList<>();
      if (this.d.chains > 0L) {
         facts.add(Wrapped.number(this.d.chains) + " finished chains");
      }
      if (this.d.dianaDrops > 0L) {
         facts.add(Wrapped.count(this.d.dianaDrops, "drop"));
      }
      this.slide(String.join("  ·  ", facts), this.l + 1, yy + 26, 1.0F, SOFT, 0.0F, 2300L);
      this.list("MOBS YOU MET", this.d.mobs, this.d.mobTotal, 0xFFFFB347, 2300L);
   }

   /** Kasten rechts oben mit den fünf häufigsten */
   private void list(String head, List<Wrapped.Part> l, long total, int c, long from) {
      if (l.isEmpty()) {
         return;
      }
      int n = Math.min(5, l.size()), w = (int)((this.r - this.l) * 0.36F), x = (int)this.r - w, y = (int)(this.H * 0.115F);
      float q = this.ease(from - 200L, 400L);
      if (q > 0.0F) {
         net.skynet.common.Theme.box(this.g, x - 12, y - 10, w + 24, n * 25 + 34, a(0xFF080A18, 0.72F * q), a(c, 0.5F * q));
         this.g.nextStratum();
         this.text(head, x, y, 1.0F, a(c, q), 0.0F);
         this.text(Wrapped.number(total), x + w, y, 1.0F, a(SOFT, q), 1.0F);
         this.bars(l, 5, x, y + 17, w, WrappedShow::pretty, s -> c, from);
      }
   }

   private void fishing() {
      this.g.fillGradient(0, 0, this.W, this.H, 0xFF1E8FB4, 0xFF031022);
      float top = this.H * 0.075F;
      Boxes.hold();
      for (int i = 0; i < 7; i++) { // Licht von oben
         float x = this.W * (0.08F + i * 0.15F) + (float)Math.sin(this.s * 0.4 + i * 1.7) * 26, w = 24 + 26 * rnd(i + 5), al = 0.05F + 0.035F * (float)Math.sin(this.s * 0.7 + i * 2.1);
         RevealScreen.poly(this.g, a(0xFFC8FFF4, al), x, top, x + w, top, x + w * 2.4F - 90, this.H, x - 90 - w, this.H);
      }
      for (int x = 0; x < this.W; x += 6) { // Wasseroberfläche
         int h = Math.round((float)(Math.sin(x * 0.03 + this.s * 1.6) * 3.0 + Math.sin(x * 0.071 - this.s * 1.1) * 2.0));
         Boxes.add(x, 0, x + 6, (int)top + h, 0xFF7FD6EA, 0xFFBDF3F5);
         Boxes.add(x, (int)top + h, x + 6, (int)top + h + 2, 0xD0FFFFFF);
      }
      Boxes.release(this.g);
      this.ground(this.H * 0.9F, 0xFF3C6A66, 0xFF16302F, 210);
      Boxes.hold();
      for (int i = 0; i < 13; i++) { // Seegras
         int x = (int)(this.W * (0.03F + 0.94F * rnd(i * 3 + 700)) + 0.5F), n = 5 + (int)(rnd(i + 710) * 9);
         for (int k = 0; k < n; k++) {
            int dx = Math.round((float)Math.sin(this.s * 1.2 + i + k * 0.45) * k * 0.9F), y = (int)(this.H * 0.925F) - k * 8;
            Boxes.add(x + dx, y - 8, x + dx + 5, y, mix(0xFF1E6A48, 0xFF56C077, k / (float)n));
            if (k % 2 == 0) {
               Boxes.add(x + dx + (k % 4 == 0 ? 5 : -4), y - 6, x + dx + (k % 4 == 0 ? 9 : 0), y - 3, 0xFF2E8A5A);
            }
         }
      }
      for (int i = 0; i < 46; i++) { // Blasen
         float way = this.H * 0.86F, y = this.H * 0.93F - (float)((rnd(i + 20) * way + this.s * (14 + 30 * rnd(i + 21))) % way), x = rnd(i * 3 + 22) * this.W + (float)Math.sin(this.s * 1.5 + i) * 5.0F;
         int q = 2 + i % 4;
         Boxes.add((int)x, (int)y, (int)x + q, (int)y + q, 0x50D8FFFF);
         Boxes.add((int)x, (int)y, (int)x + 1, (int)y + 1, 0xC0FFFFFF);
      }
      int[] cols = {0xFFFF9A4A, 0xFF7FA8FF, 0xFFFFD166, 0xFFB57CFF, 0xFFFF6F8A, 0xFF6FE3C0};
      for (int i = 0; i < 17; i++) { // Schwarm
         float z = 0.4F + 0.6F * rnd(i + 300), way = this.W + 160, sp = 26 + 46 * z;
         boolean left = i % 3 == 0;
         float x = (float)((rnd(i * 5 + 301) * way + this.s * sp) % way) - 80, y = this.H * (0.2F + 0.66F * rnd(i * 7 + 302)) + (float)Math.sin(this.s * 1.8 + i) * 5.0F;
         this.fish(left ? this.W - x : x, y, 1.0F + 2.2F * z, cols[i % cols.length], left, 0.35F + 0.5F * z, i);
      }
      Boxes.release(this.g);
      this.g.nextStratum();
      this.glow(this.l + 150, this.H * 0.36F, 330, this.H * 0.42F, 0xFF02202E, 0.8F);
      this.g.nextStratum();
      float y = this.H * 0.16F, w = (this.r - this.l) * 0.5F;
      this.slide("YOU REELED IN", this.l, y, 2.0F, SOFT, 0.0F, 150L);
      float k = this.fit(Wrapped.number(this.d.creatures), 9.5F, w);
      this.big(Wrapped.number(Math.round(this.up(this.d.creatures, 450L, 2000L))), this.l, y + 26, k, 0xFF7FF0E8, 0.0F, this.in(450L, 200L));
      float yy = y + 26 + k * 9.0F + 6;
      this.slide("sea creatures", this.l + 1, yy, 2.0F, WHITE, 0.0F, 800L);
      if (!this.d.fish.isEmpty()) {
         this.slide("Nobody bit more often than the " + pretty(this.d.fish.get(0).name()) + ".", this.l + 1, yy + 26, 1.0F, SOFT, 0.0F, 2300L);
      }
      this.list("TOP CATCHES", this.d.fish, this.d.creatures, 0xFF3FD0D4, 2300L);
   }

   private void fish(float x, float y, float q, int c, boolean left, float al, int i) {
      int d = left ? -1 : 1;
      float wag = (float)Math.sin(this.s * 9.0 + i) * q;
      this.span(x, d, -7 * q, -4 * q, y - 3 * q + wag, 6 * q, a(mix(c, BLACK, 0.25F), al));
      this.span(x, d, -4 * q, 4 * q, y - 2.5F * q, 5 * q, a(c, al));
      this.span(x, d, 4 * q, 6 * q, y - 1.5F * q, 3 * q, a(mix(c, -1, 0.2F), al));
      this.span(x, d, -2 * q, 2 * q, y - 4 * q, 1.6F * q, a(mix(c, BLACK, 0.2F), al));
      this.span(x, d, -4 * q, 4 * q, y + 1.2F * q, 1.3F * q, a(mix(c, -1, 0.45F), al));
      this.span(x, d, 3 * q, 4.2F * q, y - 1.4F * q, 1.3F * q, a(0xFF0A1020, al));
   }

   private void span(float x, int d, float a, float b, float y, float h, int c) {
      float x0 = x + a * d, x1 = x + b * d;
      Boxes.add(Math.round(Math.min(x0, x1)), Math.round(y), Math.round(Math.max(x0, x1)), Math.round(y + h), c);
   }

   private void clock() {
      int h = this.d.peak;
      boolean night = h < 6 || h >= 20;
      this.ac = night ? 0xFF9AA8FF : 0xFFFFD166;
      this.g.fillGradient(0, 0, this.W, this.H, night ? 0xFF060A26 : 0xFF17508E, night ? 0xFF2A2360 : 0xFF6FA6CF);
      if (night) {
         Boxes.hold();
         for (int i = 0; i < 130; i++) {
            float tw = 0.3F + 0.7F * (float)Math.abs(Math.sin(this.s * (0.5 + rnd(i)) + i));
            int x = (int)(rnd(i * 3) * this.W), y = (int)(rnd(i * 5 + 1) * this.H), q = i % 11 == 0 ? 2 : 1;
            Boxes.add(x, y, x + q, y + q, a(i % 7 == 0 ? 0xFFFFE6B0 : -1, 0.85F * tw));
         }
         Boxes.release(this.g);
      } else {
         Boxes.hold();
         for (int i = 0; i < 6; i++) { // Wolken aus Blöcken
            float way = this.W + 260, x = (float)((rnd(i + 3) * way + this.s * (5 + 6 * rnd(i))) % way) - 130, y = this.H * (0.08F + 0.8F * rnd(i * 3 + 9));
            for (int k = 0; k < 6; k++) {
               int bx = (int)(x + k * 18), bh = 10 + (int)(rnd(i * 9 + k) * 22);
               Boxes.add(bx, (int)y - bh, bx + 18, (int)y + 8, 0x26FFFFFF);
            }
         }
         Boxes.release(this.g);
         this.glow(this.l + 120, this.H * 0.4F, 330, this.H * 0.62F, 0xFF0A2A56, 0.75F);
      }
      float px = this.r - (this.r - this.l) * 0.25F, py = this.H * 0.52F, r0 = this.H * 0.115F, r1 = this.H * 0.345F;
      this.glow(px, py, r1 * 1.7F, r1 * 1.7F, night ? 0xFF6F7BFF : 0xFFFFE9A8, 0.4F);
      this.g.nextStratum();
      this.disc(px, py, r1 + 9, 0x50060818);
      RevealScreen.ring(this.g, px, py, r1 + 9, r1 + 9, 1.5F, a(this.ac, 0.6F));
      this.g.nextStratum();
      int max = Math.max(1, this.d.hours[h]);
      Boxes.hold();
      for (int i = 0; i < 24; i++) {
         float k = RevealScreen.easeOutBack(this.in(500L + i * 60L, 380L)), v = this.d.hours[i] / (float)max, len = Math.max(2.0F, (r1 - r0) * v) * Math.max(0.0F, k);
         double m = i / 24.0 * Math.PI * 2.0 - Math.PI / 2.0 + Math.PI / 24.0, e = Math.PI / 24.0 * 0.76;
         int c = i == h ? GOLD : mix(mix(this.ac, 0xFF23306E, 0.55F), this.ac, v);
         float a0 = r0, b0 = r0 + len;
         RevealScreen.poly(this.g, a(c, i == h ? 1.0F : 0.92F), px + (float)Math.cos(m - e) * a0, py + (float)Math.sin(m - e) * a0, px + (float)Math.cos(m - e) * b0, py + (float)Math.sin(m - e) * b0,
            px + (float)Math.cos(m + e) * b0, py + (float)Math.sin(m + e) * b0, px + (float)Math.cos(m + e) * a0, py + (float)Math.sin(m + e) * a0);
      }
      Boxes.release(this.g);
      // Sonne oder Mond in der Mitte
      float q = r0 * 0.62F;
      if (night) {
         this.disc(px, py, q, 0xFFF3EFD0);
         Boxes.hold();
         RevealScreen.disc(this.g, px - q * 0.3F, py - q * 0.25F, q * 0.2F, 0xFFD8D2AE);
         RevealScreen.disc(this.g, px + q * 0.35F, py + q * 0.2F, q * 0.26F, 0xFFD8D2AE);
         RevealScreen.disc(this.g, px - q * 0.1F, py + q * 0.5F, q * 0.15F, 0xFFD8D2AE);
         Boxes.release(this.g);
      } else {
         this.rays(px, py, q);
         this.disc(px, py, q * 0.75F, 0xFFFFE27A);
      }
      for (int i = 0; i < 24; i += 6) {
         double m = i / 24.0 * Math.PI * 2.0 - Math.PI / 2.0;
         this.text(String.valueOf(i), px + (float)Math.cos(m) * (r1 + 19), py + (float)Math.sin(m) * (r1 + 19) - 4, 1.0F, SOFT, 0.5F);
      }
      this.g.nextStratum();
      float y = this.H * 0.15F;
      this.slide("YOUR LUCKY HOUR", this.l, y, 2.0F, SOFT, 0.0F, 150L);
      float k = this.in(1700L, 380L);
      this.big(Wrapped.clock(h), this.l, y + 27, 9.0F, GOLD, 0.0F, k);
      this.slide(Wrapped.number(this.d.hours[h]) + " of your drops fell between " + Wrapped.clock(h) + " and " + Wrapped.clock((h + 1) % 24) + ".", this.l + 1, y + 118, 1.0F, SOFT, 0.0F, 2200L);
      float yy = y + 146;
      if (this.d.bestDay != null) {
         this.fact("BEST DAY", WEEKDAY.format(this.d.bestDay), (this.d.bestDayWorth > 0.0 ? coins(this.d.bestDayWorth) + " coins in " : "") + Wrapped.count(this.d.bestDayDrops, "drop"), yy, 2900L);
         yy += 50;
      }
      if (this.d.streak >= 2) {
         this.fact("LONGEST STREAK", this.d.streak + " days in a row", "with drops on " + this.d.days + " of " + this.d.span + " days", yy, 3500L);
      }
   }

   /** Zacken um die Sonne */
   private void rays(float x, float y, float q) {
      Boxes.hold();
      for (int i = 0; i < 8; i++) {
         double w = i * Math.PI / 4.0 + this.s * 0.3;
         int px = Math.round(x + (float)Math.cos(w) * q * 1.12F), py = Math.round(y + (float)Math.sin(w) * q * 1.12F);
         Boxes.add(px - 2, py - 2, px + 3, py + 3, 0xFFFFC84A);
      }
      Boxes.release(this.g);
   }

   private void fact(String head, String big, String small, float y, long from) {
      float q = this.ease(from, 420L);
      this.g.fill((int)this.l, (int)y, (int)this.l + 3, (int)(y + 38 * q), a(this.ac, q));
      this.slide(head, this.l + 12, y, 1.0F, this.ac, 0.0F, from);
      this.slide(big, this.l + 12, y + 11, 1.6F, WHITE, 0.0F, from + 80L);
      this.slide(small, this.l + 12, y + 28, 1.0F, SOFT, 0.0F, from + 160L);
   }

   private void title() {
      this.back(0xFF6A1F5E, 0xFF14061C);
      this.rays(this.cx, this.H * 0.42F, 16, 0xFFFFD0F0, 0.075F);
      this.cubes(10, this.ac, 0.4F, 900);
      this.g.nextStratum();
      float feet = this.H * 0.665F, fh = this.H * 0.41F, in = RevealScreen.easeOutBack(this.in(250L, 600L));
      this.plate(this.cx, feet, 84, this.ac, 1.0F);
      if (this.t > 250L) {
         this.figure(this.cx, feet, fh * Math.max(0.05F, in), (float)(this.t < 1900L ? (1.0F - this.ease(250L, 1650L)) * 12.0F : 0.0F) + (float)Math.sin(this.s * 0.9) * 0.3F, (float)Math.sin(this.s * 2.2) * 0.2F);
      }
      this.confetti(110, 1900L, 1200);
      this.g.nextStratum();
      this.slide("YOUR SKYBLOCK TITLE", this.cx, this.H * 0.085F, 2.0F, SOFT, 0.5F, 100L);
      String n = this.d.title;
      float k = this.fit(n, 5.0F, (this.r - this.l) * 0.96F), q = this.in(1700L, 260L), y = this.H * 0.755F;
      float z = k * (1.0F + 1.1F * (1.0F - q) * (1.0F - q));
      this.big(n, this.cx, y - (z - k) * 4.0F, z, 0xFFFFE08A, 0.5F, q);
      if (this.now(1700L)) {
         Fx.sound("entity.player.levelup", 1.1F, 0.45F);
      }
      this.slide(this.d.why, this.cx, y + k * 9.0F + 14, this.fit(this.d.why, 1.4F, (this.r - this.l) * 0.96F), SOFT, 0.5F, 2300L);
   }

   private void summary(int mx, int my, boolean bare) {
      this.back(0xFF2C1470, 0xFF080512);
      this.cubes(14, this.ac, 0.3F, 1500);
      this.g.nextStratum();
      int w = Math.min(760, this.W - 60), h = Math.min(368, this.H - 74), x = Math.round(this.cx) - w / 2, y = bare ? (this.H - h) / 2 : Math.max(24, (this.H - h) / 2 - 10);
      this.glow(this.cx, y + h * 0.5F, w * 0.62F, h * 0.75F, this.ac, 0.35F);
      net.skynet.common.Theme.box(this.g, x, y, w, h, 0xE60E0A20, a(GOLD, 0.75F));
      this.g.fillGradient(x + 2, y + 2, x + w - 2, y + 58, 0x30FFD166, 0x00FFD166);
      this.g.nextStratum();
      this.big("SKYNET", x + 20, y + 16, 3.0F, WHITE, 0.0F, 1.0F);
      this.big("WRAPPED", x + 26 + this.font.width("SKYNET") * 3.0F, y + 16, 3.0F, GOLD, 0.0F, 1.0F);
      this.pill(this.range(true), x + w - 18, y + 19, GOLD, 1.0F, 1.0F);
      // links die Figur mit dem Titel
      int lw = Math.min(196, w / 4 + 8);
      float fx = x + 18 + lw / 2.0F, feet = y + h - 74;
      this.g.fillGradient(x + 16, y + 56, x + 16 + lw, y + h - 16, 0x309A6BFF, 0x109A6BFF);
      this.glow(fx, feet - 70, lw * 0.55F, 110, this.ac, 0.5F);
      this.plate(fx, feet, lw * 0.32F, this.ac, 1.0F);
      this.figure(fx, feet, Math.min(170.0F, h * 0.47F), (float)Math.sin(this.s * 0.7) * 0.45F, (float)Math.sin(this.s * 2.2) * 0.2F);
      this.g.nextStratum();
      String[] ti = wrap(this.d.title);
      for (int i = 0; i < ti.length; i++) {
         float k = this.fit(ti[i], 1.7F, lw - 14);
         this.text(ti[i], fx, y + h - 50 + i * 16, k, 0xFFFFE08A, 0.5F);
      }
      // rechts die Zahlen
      List<String[]> tiles = this.tiles();
      int gx = x + 16 + lw + 12, gw = x + w - 16 - gx, cols = 3, n = Math.min(6, tiles.size()), tw = (gw - 16) / cols, th = 62;
      int[] cs = {0xFF4FD1FF, 0xFFFFD166, 0xFF3DDC84, 0xFFFF8A5B, 0xFFFFB347, 0xFFB57CFF};
      for (int i = 0; i < n; i++) {
         String[] v = tiles.get(i);
         int bx = gx + i % cols * (tw + 8), by = y + 56 + i / cols * (th + 8), c = cs[i % cs.length];
         net.skynet.common.Theme.box(this.g, bx, by, tw, th, 0xB0141028, a(c, 0.45F));
         this.g.fill(bx + 1, by + 3, bx + 3, by + th - 3, c);
         this.text(v[0], bx + 11, by + 9, 1.0F, mix(c, -1, 0.25F), 0.0F);
         this.text(v[1], bx + 11, by + 22, this.fit(v[1], 2.4F, tw - 20), WHITE, 0.0F);
         this.text(net.skynet.common.Theme.fit(this.font, v[2], tw - 18), bx + 11, by + 47, 1.0F, SOFT, 0.0F);
      }
      int rows = (n + cols - 1) / cols, dy = y + 56 + rows * (th + 8), dh = y + h - 16 - dy, m = Math.min(5, this.d.top.size());
      if (m > 0 && dh > 60) {
         net.skynet.common.Theme.box(this.g, gx, dy, gw, dh, 0xB0141028, a(GOLD, 0.35F));
         this.text("TOP DROPS", gx + 11, dy + 9, 1.0F, GOLD, 0.0F);
         this.g.nextStratum();
         for (int i = 0; i < m; i++) {
            Wrapped.Drop b = this.d.top.get(i);
            float ix = gx + gw * (i + 0.5F) / m, size = Math.min(Math.min(92.0F, gw / (float)m * 0.92F), dh - 56), iy = dy + (dh - 12) / 2.0F;
            if (Item3D.of(b.id(), b.name()).mode().equals("head")) {
               size *= 0.84F; // Würfel sind über Eck breiter als flache Items
            }
            this.glow(ix, iy, size * 0.75F, size * 0.75F, RANK[Math.max(1, Math.min(5, b.rank()))], 0.5F);
            this.item(b, ix, iy, size, this.turn(0.8, i), 1.0F, 0.4F);
            this.text(net.skynet.common.Theme.fit(this.font, net.skynet.common.Theme.clean(b.name()), gw / m - 8), ix, dy + dh - 27, 1.0F, WHITE, 0.5F);
            this.text((b.count() > 1L ? b.count() + "× " : "") + (b.worth() > 0.0 ? coins(b.worth()) : ""), ix, dy + dh - 15, 1.0F, GOLD, 0.5F);
         }
      }
      if (!bare) {
         int by = Math.min(this.H - 26, y + h + 9);
         String[] ls = {"Copy as image", "Watch again", "Close"};
         Runnable[] rs = {() -> this.shoot = true, () -> this.go(0), this.close};
         int bw = 12;
         for (String q : ls) {
            bw += this.font.width(q) + 16 + 6;
         }
         int bx = Math.round(this.cx) - bw / 2 + 6;
         for (int i = 0; i < ls.length; i++) {
            bx += Chrome.pill(this.g, this.font, bx, by, ls[i], i == 0, GOLD, mx, my, (hx, hy, hw, hh, r) -> this.hits.add(new Hit(hx, hy, hw, hh, r)), rs[i]) + 6;
         }
      }
   }

   /** Titel auf zwei Zeilen: „The Midnight“ / „Gravekeeper“ */
   private static String[] wrap(String s) {
      String[] w = s.split(" ");
      if (w.length < 3) {
         return new String[]{s};
      }
      return new String[]{w[0] + " " + w[1], String.join(" ", java.util.Arrays.copyOfRange(w, 2, w.length))};
   }

   private List<String[]> tiles() {
      List<String[]> o = new ArrayList<>();
      if (this.d.drops > 0L) {
         o.add(new String[]{"DROPS", Wrapped.number(this.d.drops), this.d.worth > 0.0 ? "worth " + coins(this.d.worth) + " coins" : ""});
      }
      if (this.d.best != null) {
         o.add(new String[]{"BEST DROP", coins(this.d.best.each()), net.skynet.common.Theme.clean(this.d.best.name())});
      }
      if (this.d.bossTotal > 0L) {
         o.add(new String[]{"SLAYER BOSSES", Wrapped.number(this.d.bossTotal), "mostly " + this.d.boss.display});
      }
      if (this.d.luck >= 0.0) {
         o.add(new String[]{"LUCKIER THAN", Math.max(1, Math.min(99, Math.round(this.d.luck * 100.0))) + " of 100", "players, last " + Wrapped.number(this.d.luckKills) + " bosses"});
      }
      if (this.d.burrows > 0L) {
         o.add(new String[]{"BURROWS", Wrapped.number(this.d.burrows), Wrapped.number(this.d.mobTotal) + " Diana mobs"});
      }
      if (this.d.creatures > 0L) {
         o.add(new String[]{"SEA CREATURES", Wrapped.number(this.d.creatures), this.d.fish.isEmpty() ? "" : "mostly " + pretty(this.d.fish.get(0).name())});
      }
      if (this.d.loot > 0L) {
         String f = this.d.floors.isEmpty() ? "" : this.d.floors.get(0).name();
         o.add(new String[]{"DUNGEON DROPS", Wrapped.number(this.d.loot), f.isEmpty() ? "" : "mostly " + f});
      }
      if (this.d.bestDay != null) {
         o.add(new String[]{"BEST DAY", DAY.format(this.d.bestDay), this.d.bestDayWorth > 0.0 ? coins(this.d.bestDayWorth) + " coins" : Wrapped.count(this.d.bestDayDrops, "drop")});
      }
      if (this.d.timed >= 20) {
         o.add(new String[]{"LUCKY HOUR", Wrapped.clock(this.d.peak), Wrapped.count(this.d.hours[this.d.peak], "drop")});
      }
      return o;
   }

   private void nothing(int mx, int my) {
      this.back(0xFF2C1470, 0xFF080512);
      this.cubes(16, this.ac, 0.4F, 11);
      this.g.nextStratum();
      this.big("NOTHING TO UNWRAP YET", this.cx, this.H * 0.4F, this.fit("NOTHING TO UNWRAP YET", 3.4F, this.r - this.l), WHITE, 0.5F, 1.0F);
      this.text("Play a bit with SkyNet running. Slayers, Diana, dungeons and fishing all end up in here.", this.cx, this.H * 0.4F + 42, 1.0F, SOFT, 0.5F);
      Chrome.pill(this.g, this.font, Math.round(this.cx) - (this.font.width("Close") + 16) / 2, (int)(this.H * 0.4F) + 66, "Close", true, GOLD, mx, my, (hx, hy, hw, hh, r) -> this.hits.add(new Hit(hx, hy, hw, hh, r)), this.close);
   }

   // ------------------------------------------------------------------ Bild speichern

   private void save() {
      Path dir = Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");
      Path f = dir.resolve("skynet-wrapped-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss")) + ".png");
      this.flash = System.currentTimeMillis();
      Fx.sound("ui.loom.take_result", 1.3F, 0.7F);
      boolean ok = Grab.frame((px, w, h, done) -> {
         Thread th = new Thread(() -> {
            String say;
            try {
               BufferedImage img;
               try {
                  img = image(px, w, h);
               } finally {
                  done.run();
               }
               Files.createDirectories(dir);
               ImageIO.write(img, "png", f.toFile());
               say = SessionCard.copy(f) ? "Copied. Paste it into Discord with Ctrl+V." : "Saved as " + f.getFileName();
            } catch (Exception e) {
               say = "Could not save the image: " + e.getMessage();
            }
            this.say(say);
         }, "SkyNet Wrapped image");
         th.setDaemon(true);
         th.start();
      });
      if (!ok) {
         this.say("Could not read the image from the graphics card.");
      }
   }

   private void say(String s) {
      Minecraft.getInstance().execute(() -> {
         this.note = s;
         this.noteAt = System.currentTimeMillis();
      });
   }

   /** Grafikkarte: RGBA, unterste Zeile zuerst */
   static BufferedImage image(ByteBuffer px, int w, int h) {
      BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
      int[] row = new int[w];
      for (int y = 0; y < h; y++) {
         int o = (h - 1 - y) * w * 4;
         for (int x = 0; x < w; x++, o += 4) {
            row[x] = (px.get(o) & 0xFF) << 16 | (px.get(o + 1) & 0xFF) << 8 | px.get(o + 2) & 0xFF;
         }
         img.setRGB(0, y, w, 1, row, 0, w);
      }
      return img;
   }
}