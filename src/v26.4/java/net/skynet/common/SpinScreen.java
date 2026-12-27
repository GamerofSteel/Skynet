package net.skynet.common;

import net.skynet.gui.Boxes;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

public abstract class SpinScreen extends Screen implements Cinematic {
   private final SpinScreen.Settings set;
   private static final int CARDS = 50;
   private static final int WIN = 40;
   private static final int SPACING = 104;
   private static final int CARD_W = 98;
   private static final int CARD_H = 86;
   private static final int OVERSHOOT = 14;
   private static final long INTRO = 950L;
   private static final long SETTLE = 380L;
   private final SpinScreen.Card[] cards = new SpinScreen.Card[50];
   private final SpinScreen.Drop drop;
   private final SpinScreen.Kind type;
   private final int randomOffset;
   private int glow;
   private final long durationMs;
   private long start;
   private final long seed;
   private int lastTick = -1;
   private long finishedAt = -1L;
   private long tickFlashAt = 0L;
   private boolean playedWin = false;
   private boolean closing = false;
   private boolean playedOpen = false;
   private final int mode;
   private static final int WHEEL_N = 12;
   private static final int ROWS = 9;
   private final SpinScreen.Card[] wheel = new SpinScreen.Card[12];
   /** Plinko: Entscheidungs-Reihen (Fächer = PN + 1). */
   private static final int PN = 12;
   private static final int PSP = 24;
   private static final int RH = 17;
   private final SpinScreen.Card[] slots = new SpinScreen.Card[PN + 1];
   private final boolean[] rights = new boolean[PN];
   private int teaseSide;
   private final int wheelWin;
   private final int plinkoWin;
   private final double wheelStart;
   private final double wheelDelta;
   private int lastSeg = Integer.MIN_VALUE;
   private long pegFlashAt = 0L;
   private int pegRow = -1;
   private int pegCol = -1;
   private static final int SP = 28;
   private static final int ROW_H = 22;
   private static final int MYST_RANK = -1;
   private boolean songStarted = false;
   private boolean mysteryChecked = false;
   private boolean mysteryOn = false;
   private static final String MYSTERY = "?";
   private boolean askedNext = false;
   private boolean handedOff = false;
   private static final long HANDOFF_MS = 2000L;
   private int miniW = 0;
   private int miniH = 0;
   private boolean miniDone = false;

   /** Takt-Sounds: jeder Schlag genau einmal, egal wie viele Bilder pro Sekunde laufen. */
   private final long[] beats = new long[]{0L, 0L, 2L};

   private boolean beat(int i, long n) {
      if (n <= this.beats[i]) {
         return false;
      }
      this.beats[i] = n;
      return true;
   }

   protected abstract int rankColor(int var1);

   protected abstract String idOf(DropLike var1);

   protected abstract void drawItem(GuiGraphicsExtractor var1, String var2, String var3, int var4, int var5, int var6, int var7);

   protected abstract void onFinished(String var1);

   protected abstract int minRollRank();

   protected abstract String brand();

   protected abstract int accent();

   protected SpinScreen(String title, SpinScreen.Drop drop, SpinScreen.Kind type, SpinScreen.Settings set) {
      this(title, drop, type, set, ThreadLocalRandom.current().nextLong());
   }

   protected SpinScreen(String title, SpinScreen.Drop drop, SpinScreen.Kind type, SpinScreen.Settings set, long seed) {
      super(Component.literal(title));
      this.drop = drop;
      this.type = type;
      this.set = set;
      this.seed = seed;
      Random r = new Random(seed);

      for (int i = 0; i < 50; i++) {
         this.cards[i] = this.roll(r, 0);
      }

      this.sprinkle(r);
      this.cards[40] = new SpinScreen.Card(drop.id(), drop.name(), drop.rank());
      if (r.nextInt(100) < set.teaseChance()) {
         this.cards[r.nextInt(4) == 0 ? 39 : 41] = this.roll(r, 3);
      }

      this.randomOffset = r.nextInt(-36, 37);
      this.mode = set.gambleMode() == 3 ? r.nextInt(3) : Math.max(0, Math.min(2, set.gambleMode()));
      long base = Math.max(3, Math.min(15, set.spinSec())) * 1000L;
      this.durationMs = this.mode == 2 ? Math.max(4800L, Math.min(base, 7500L)) : base;

      for (int i = 0; i < 12; i++) {
         this.wheel[i] = this.roll(r, 0);
      }

      this.wheelWin = r.nextInt(12);
      this.wheel[this.wheelWin] = this.cards[40];
      if (r.nextInt(100) < set.teaseChance()) {
         this.wheel[(this.wheelWin + (r.nextBoolean() ? 1 : 11)) % 12] = this.roll(r, 3);
      }

      for (int k = 0; k < 2; k++) {
         int i = r.nextInt(12);
         if (i != this.wheelWin) {
            this.wheel[i] = this.roll(r, 3);
         }
      }

      double seg = Math.PI / 6;
      this.wheelStart = r.nextDouble() * Math.PI * 2.0;
      double jitter = (r.nextDouble() - 0.5) * seg * 0.7;
      double end = (-Math.PI / 2) - this.wheelWin * seg + jitter;
      double delta = ((end - this.wheelStart) % (Math.PI * 2) + (Math.PI * 4)) % (Math.PI * 2);
      this.wheelDelta = delta + (Math.PI * 2) * (5 + r.nextInt(2));
      this.plinkoWin = 1 + r.nextInt(PN - 1);
      // Köder: ein seltener Nachbar; der Ball läuft bis zum letzten Stift genau auf die Kante zu und kippt dann weg
      this.teaseSide = r.nextInt(100) < set.teaseChance() ? (r.nextBoolean() ? 1 : -1) : 0;
      boolean last = this.teaseSide > 0 ? false : (this.teaseSide < 0 ? true : r.nextBoolean());
      int need = this.plinkoWin - (last ? 1 : 0);
      List<Boolean> path = new ArrayList<>();

      for (int i = 0; i < PN - 1; i++) {
         path.add(i < need);
      }

      Collections.shuffle(path, new Random(r.nextLong()));

      for (int i = 0; i < PN - 1; i++) {
         this.rights[i] = path.get(i);
      }

      this.rights[PN - 1] = last;

      for (int i = 0; i <= PN; i++) {
         this.slots[i] = this.roll(r, 0);
      }

      this.slots[this.plinkoWin] = this.cards[40];
      if (this.teaseSide != 0) {
         this.slots[this.plinkoWin + this.teaseSide] = this.roll(r, 3);
      }

      this.start = System.nanoTime();
      this.glow = Math.max(0, Math.min(3, drop.rank() - 1));
   }

   private static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int col) {
      for (int y = -r; y <= r; y++) {
         int hw = (int)Math.round(Math.sqrt(Math.max(0, r * r - y * y)));
         g.fill(cx - hw, cy + y, cx + hw + 1, cy + y + 1, col);
      }
   }

   private static int shade(int c, float k) {
      int r = (int)((c >> 16 & 0xFF) * k);
      int gr = (int)((c >> 8 & 0xFF) * k);
      int b = (int)((c & 0xFF) * k);
      return 0xFF000000 | r << 16 | gr << 8 | b;
   }

   private void board(GuiGraphicsExtractor g, int w, int h, long el, int col) {
      long sms = el - 950L;
      float t = Math.max(0.0F, Math.min(1.0F, (float)sms / (float)this.durationMs));
      boolean done = t >= 1.0F;
      if (done && this.finishedAt < 0L) {
         this.finishedAt = now();
      }

      long since = this.finishedAt < 0L ? 0L : now() - this.finishedAt;
      boolean settled = done && since >= 380L;
      long rs = settled ? since - 380L : 0L;
      float appear = easeOutBack(Math.min(1.0F, (float)sms / 380.0F));
      if (this.mode == 1) {
         this.wheel(g, w, h, t, done, since, appear);
      } else {
         this.plinko(g, w, h, t, done, since, appear);
      }

      int reelY = h / 2 - 43 + 8;
      if (settled) {
         g.fill(0, 0, w, h, Theme.alpha(-16777216, (int)(160.0F * Math.min(1.0F, (float)rs / 300.0F))));
         int wcx = w / 2;
         int wcy = reelY + 43;
         if (this.glow >= 1) {
            this.rays(g, wcx, wcy, Math.min(1.0F, (float)rs / 500.0F), col, this.glow);
         }

         this.winner(g, wcx, wcy, reelY, rs, col);
         if (!this.playedWin) {
            this.playedWin = true;
            this.winSounds();
         }

         if (this.glow >= 3 && rs > 400L && rs < 2400L && this.beat(0, rs / 400L)) {
            sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F + (float)(rs / 400L) * 0.15F, 0.8F);
         }

         if (this.glow >= 3 && rs > 300L && rs < 2600L && this.beat(1, rs / 550L)) {
            sound(SoundEvents.FIREWORK_ROCKET_BLAST, 0.9F + (float)(rs / 550L) * 0.1F, 0.6F);
         }

         if (this.glow >= 2) {
            this.burst(g, wcx, wcy, rs, col, this.glow);
         }

         if (this.glow >= 3) {
            this.confetti(g, w, h, rs);
         }

         this.reveal(g, w, h, reelY, rs, col);
         int ac = this.set.autoCloseSec();
         if (ac > 0 && this.miniW == 0 && !this.closing && rs > ac * 1000L) { // kleines Fenster schließt renderMini, sonst entfiele der Reveal
            this.closing = true;
            Minecraft.getInstance().execute(this::onClose);
         }

         if (this.glow >= 2 && rs < 300L) {
            g.fill(0, 0, w, h, Theme.alpha(col, (int)((this.glow >= 3 ? 176 : 112) * (1.0F - (float)rs / 300.0F))));
         }

         if (this.glow >= 3) {
            this.frame(g, w, h);
         }
      } else if (!done) {
         String sk = Theme.tr("R = überspringen", "R = skip");
         g.text(this.font, sk, w / 2 - this.font.width(sk) / 2, h - 18, -2136298838, false);
      }
   }

   private static int mixc(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = 0;
      for (int s = 0; s < 32; s += 8) {
         int ca = a >>> s & 0xFF;
         int cb = b >>> s & 0xFF;
         r |= ((int)(ca + (cb - ca) * t + 0.5F) & 0xFF) << s;
      }
      return r;
   }

   /** Kreis-Umriss (für Ringe/Wellen). */
   private static void ring(GuiGraphicsExtractor g, float cx, float cy, float r, int col) {
      int n = Math.max(12, (int)(r * 2.2F));
      for (int i = 0; i < n; i++) {
         double a = i * Math.PI * 2.0 / n;
         int x = Math.round(cx + (float)Math.cos(a) * r);
         int y = Math.round(cy + (float)Math.sin(a) * r);
         g.fill(x, y, x + 1, y + 1, col);
      }
   }

   /** Weiche Kugel mit Glanz (an Float-Position, damit sie ruckelfrei gleitet). */
   private static void ball(GuiGraphicsExtractor g, float x, float y, float r, int tint, float squash, int alpha) {
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(1.0F + squash * 0.25F, 1.0F - squash * 0.25F);
      int ir = Math.max(1, Math.round(r));
      disc(g, 0, 1, ir, Theme.alpha(0xFF000000, alpha / 3));
      disc(g, 0, 0, ir, Theme.alpha(mixc(0xFFFFFFFF, tint, 0.35F), alpha));
      disc(g, 1, 1, Math.max(1, ir - 2), Theme.alpha(mixc(tint, 0xFF000000, 0.15F), alpha));
      disc(g, 0, 0, Math.max(1, ir - 2), Theme.alpha(mixc(0xFFFFFFFF, tint, 0.2F), alpha));
      g.fill(-ir / 2 - 1, -ir / 2 - 1, -ir / 2 + 1, -ir / 2 + 1, Theme.alpha(0xFFFFFFFF, alpha));
      g.pose().popMatrix();
   }

   private void wheel(GuiGraphicsExtractor g, int w, int h, float t, boolean done, long since, float appear) {
      double seg = Math.PI / 6;
      double over = seg * 0.22;
      double ang;
      if (!done) {
         ang = this.wheelStart + easeOut(t) * (this.wheelDelta + over);
      } else {
         ang = this.wheelStart + this.wheelDelta + over * (1.0F - easeOutBack(Math.min(1.0F, (float)since / 380.0F)));
      }

      float speed = done ? 0.0F : (float)(4.2 * Math.pow(1.0F - t, 3.2));
      int under = (int)Math.floor(((-Math.PI / 2) - ang) / seg + 0.5);
      if (under != this.lastSeg) {
         if (this.lastSeg != Integer.MIN_VALUE && !done) {
            this.tickFlashAt = now();
            sound(
               (SoundEvent)SoundEvents.UI_BUTTON_CLICK.value(),
               1.6F + 0.6F * (1.0F - Math.min(1.0F, speed / 2.0F)),
               0.35F + 0.4F * (1.0F - Math.min(1.0F, speed / 2.0F))
            );
         }

         this.lastSeg = under;
      }

      int R = (int)(Math.max(60.0F, Math.min(h / 2.0F - 46.0F, 118.0F)) * Math.max(0.05F, appear));
      int cx = w / 2;
      int cy = h / 2 + 16;
      long nw = now();
      float pulse = (float)(0.5 + 0.5 * Math.sin(nw / 160.0));
      int tc = this.type.color();

      // Glow, Schatten, metallischer Goldrand in Stufen
      for (int k = 7; k >= 1; k--) {
         disc(g, cx, cy, R + 10 + k * 3, Theme.alpha(tc, 10 * (8 - k)));
      }
      disc(g, cx, cy + 3, R + 11, 0x70000000);
      disc(g, cx, cy, R + 11, 0xFF1A1206);
      disc(g, cx, cy, R + 10, 0xFF8A5A10);
      disc(g, cx, cy - 1, R + 9, 0xFFFFD36A);
      disc(g, cx, cy, R + 8, 0xFFE0A030);
      disc(g, cx, cy + 1, R + 7, 0xFFB07818);
      disc(g, cx, cy, R + 5, 0xFF2A1E08);
      disc(g, cx, cy, R + 3, 0xFF0B0716);
      float half = (float)Math.tan(seg / 2.0);
      boolean settled = done && since > 380L;

      // Segmente: einheitlicher Verlauf je Seltenheit (kein Wechsel-Schatten mehr, der Farben verfälscht)
      for (int i = 0; i < 12; i++) {
         SpinScreen.Card c = this.wheel[i];
         int rc = this.rc(c.rank());
         int inner = shade(rc, 0.16F);
         int outer = shade(rc, 0.62F);
         boolean win = settled && i == this.wheelWin;
         g.pose().pushMatrix();
         g.pose().translate(cx, cy);
         g.pose().rotate((float)(ang + i * seg));
         for (int x = 0; x < R; x++) {
            int hw = (int)(x * half) + 1;
            g.fill(x, -hw, x + 1, hw, mixc(inner, outer, (float)x / R));
         }
         // Glanz-Kante innen, Rangband außen
         int hwR = (int)(R * half);
         g.fill(R - 8, -hwR, R - 1, hwR, Theme.alpha(rc, 230));
         g.fill(R - 8, -hwR, R - 7, hwR, Theme.alpha(0xFFFFFFFF, 90));
         // Rang-Rauten (★-Ersatz): Anzahl = Rang, golden/RNGesus funkeln
         int rank = c.rank();
         if (rank >= 1) {
            int n = Math.min(5, rank);
            int px = R - 16;
            for (int p = 0; p < n; p++) {
               int py = (int)((p - (n - 1) / 2.0F) * 5.0F);
               int pc = rank >= 4 ? mixc(rc, 0xFFFFFFFF, 0.35F + 0.35F * (float)Math.sin(nw / 180.0 + p + i)) : mixc(rc, 0xFFFFFFFF, 0.3F);
               g.fill(px - 1, py, px + 2, py + 1, pc);
               g.fill(px, py - 1, px + 1, py + 2, pc);
            }
         }
         if (win) {
            for (int x = 0; x < R; x += 1) {
               int hw = (int)(x * half) + 1;
               g.fill(x, -hw, x + 1, hw, Theme.alpha(0xFFFFFFFF, (int)(26 + 34 * pulse)));
            }
         } else if (settled) {
            for (int x = 0; x < R; x += 1) {
               int hw = (int)(x * half) + 1;
               g.fill(x, -hw, x + 1, hw, 0x60000000);
            }
         }
         g.pose().popMatrix();
      }

      // Trennlinien (Gold) und Stifte am Rand
      for (int i = 0; i < 12; i++) {
         double a = ang + i * seg + seg / 2.0;
         g.pose().pushMatrix();
         g.pose().translate(cx, cy);
         g.pose().rotate((float)a);
         g.fill(4, 0, R, 1, 0xC0FFD36A);
         g.fill(4, 1, R, 2, 0x50000000);
         g.pose().popMatrix();
         int px = (int)Math.round(cx + Math.cos(a) * (R - 1));
         int py = (int)Math.round(cy + Math.sin(a) * (R - 1));
         disc(g, px, py + 1, 2, 0x80000000);
         disc(g, px, py, 2, 0xFFFFE6A0);
         g.fill(px - 1, py - 1, px, py, 0xFFFFFFFF);
      }

      // Icons (mit leichtem Schweif bei hoher Drehzahl)
      int is = Math.max(12, Math.min(24, R / 5));
      for (int i = 0; i < 12; i++) {
         SpinScreen.Card c = this.wheel[i];
         double a = ang + i * seg;
         if (speed > 0.8F) {
            for (int gh = 2; gh >= 1; gh--) {
               double ga = a - gh * Math.min(0.12, speed * 0.03);
               int gx = (int)(cx + Math.cos(ga) * R * 0.6);
               int gy = (int)(cy + Math.sin(ga) * R * 0.6);
               disc(g, gx, gy, is / 2 - 1, Theme.alpha(this.rc(c.rank()), 40 / gh));
            }
         }
         int ix = (int)(cx + Math.cos(a) * R * 0.6);
         int iy = (int)(cy + Math.sin(a) * R * 0.6);
         this.drawAny(g, c.id(), c.name(), ix - is / 2, iy - is / 2, is, this.rc(c.rank()));
      }

      // Lauflichter im Goldrand
      int bulbs = 24;
      for (int k = 0; k < bulbs; k++) {
         double a = k * Math.PI * 2.0 / bulbs;
         boolean on = done ? (nw / 250L + k) % 2L == 0L : (k + (int)((float)nw / Math.max(40.0F, 160.0F - speed * 30.0F))) % 3 == 0;
         int bx = (int)Math.round(cx + Math.cos(a) * (R + 7));
         int by = (int)Math.round(cy + Math.sin(a) * (R + 7));
         if (on) {
            disc(g, bx, by, 3, 0x50FFF2B0);
         }
         disc(g, bx, by, 1, on ? 0xFFFFFDE8 : 0xFF6B4A10);
      }

      // Nabe: Goldring, dunkler Kern, Icon, wandernder Glanz
      int hub = Math.max(10, R / 6);
      disc(g, cx, cy + 2, hub + 4, 0x70000000);
      disc(g, cx, cy, hub + 4, 0xFFB07818);
      disc(g, cx, cy - 1, hub + 3, 0xFFFFD36A);
      disc(g, cx, cy, hub + 2, 0xFFE0A030);
      disc(g, cx, cy, hub, 0xFF120A22);
      double ha = ang * 0.5;
      g.fill((int)(cx + Math.cos(ha) * (hub + 2)) - 1, (int)(cy + Math.sin(ha) * (hub + 2)) - 1, (int)(cx + Math.cos(ha) * (hub + 2)) + 1, (int)(cy + Math.sin(ha) * (hub + 2)) + 1, 0xFFFFFFFF);
      int hs = Math.max(10, hub + 2);
      this.drawItem(g, this.type.iconId(), null, cx - hs / 2, cy - hs / 2, hs, tc);

      // Zeiger: wird von den Stiften angestoßen und federt zurück
      double top = -Math.PI / 2;
      double near = Double.MAX_VALUE;
      for (int i = 0; i < 12; i++) {
         double d = Math.IEEEremainder(ang + i * seg + seg / 2.0 - top, Math.PI * 2);
         if (Math.abs(d) < Math.abs(near)) {
            near = d;
         }
      }
      float push = done ? 0.0F : (float)Math.max(0.0, 1.0 - Math.abs(near) / 0.16) * (near < 0 ? 1.0F : 0.4F);
      float fl = Math.max(0.0F, 1.0F - (float)(nw - this.tickFlashAt) / 120.0F);
      int py = cy - R - 8;
      int pc = done ? this.rc(this.shownRank()) : Theme.alpha(0xFFFFB627, 208 + (int)(47.0F * fl));
      g.pose().pushMatrix();
      g.pose().translate(cx, py - 6);
      g.pose().rotate(-push * 0.55F);
      tri(g, 0, 21, 12, true, 0xFF000000);
      tri(g, 0, 19, 10, true, 0xFFFFE6A0);
      tri(g, 0, 18, 8, true, pc);
      disc(g, 0, 2, 5, 0xFF2A1E08);
      disc(g, 0, 2, 4, 0xFFFFD36A);
      disc(g, 0, 2, 2, 0xFFFFFFFF);
      g.pose().popMatrix();
      if (done && since < 980L) {
         disc(g, cx, py - 4, 3 + (int)(pulse * 2.0F), Theme.alpha(pc, 192));
      }
   }

   /** Zeitgewicht je Plinko-Abschnitt: Einwurf, Reihen, die letzten beiden langsamer (Spannung). */
   private static float segWeight(int k) {
      if (k == 0) {
         return 1.3F;
      }
      if (k == PN) {
         return 2.4F;
      }
      return k == PN - 1 ? 1.7F : 1.0F;
   }

   private static float segTotal() {
      float s = 0.0F;
      for (int k = 0; k <= PN; k++) {
         s += segWeight(k);
      }
      return s;
   }

   /** Fortschritt t (0..1) → Abschnitt + Bruchteil als u = k + f. */
   private static float progress(float t) {
      float left = Math.max(0.0F, Math.min(1.0F, t)) * segTotal();
      for (int k = 0; k <= PN; k++) {
         float wk = segWeight(k);
         if (left <= wk) {
            return k + left / wk;
         }
         left -= wk;
      }
      return PN + 1;
   }

   private void plinko(GuiGraphicsExtractor g, int w, int h, float t, boolean done, long since, float appear) {
      int top = 26;
      int lastPeg = top + (PN - 1) * RH;
      int slotY = lastPeg + 24;
      int bw = (PN + 1) * PSP + 22;
      int boardH = slotY + 48;
      float sc = Math.min(Math.min(1.0F, (h - 70.0F) / boardH), (w - 20.0F) / bw) * Math.max(0.05F, appear);
      int cx = w / 2;
      int top0 = (int)(h / 2.0F - boardH * sc / 2.0F + 14);
      long nw = now();
      int tc = this.type.color();
      g.pose().pushMatrix();
      g.pose().translate(cx, top0);
      g.pose().scale(sc, sc);
      // Brett: Glas-Panel mit Glow und Lichtkante
      for (int k = 4; k >= 1; k--) {
         Theme.box(g, -bw / 2 - k * 2, -6 - k * 2, bw + k * 4, boardH + k * 4, Theme.alpha(tc, 10 * (5 - k)), Theme.alpha(tc, 10 * (5 - k)));
      }
      Theme.box(g, -bw / 2, -6, bw, boardH, 0xF00C0918, Theme.alpha(tc, 200));
      g.fillGradient(-bw / 2 + 1, -5, bw / 2 - 1, 40, Theme.alpha(tc, 56), Theme.alpha(tc, 0));
      g.fill(-bw / 2 + 4, -5, bw / 2 - 4, -4, 0x40FFFFFF);

      float u = done ? PN + 1 : progress(t);
      int k = Math.min(PN, (int)u);
      int[] rk = new int[PN + 1];
      for (int i = 0; i < PN; i++) {
         rk[i + 1] = rk[i] + (this.rights[i] ? 1 : 0);
      }

      if (!done && k != this.pegRow && k >= 1) {
         this.pegRow = k;
         this.pegCol = rk[k - 1];
         this.pegFlashAt = nw;
         float near = k >= PN - 1 ? 0.2F : 0.0F;
         sound((SoundEvent)SoundEvents.NOTE_BLOCK_HAT.value(), 1.0F + k * 0.07F, 0.55F + near);
         if (k >= PN - 1) {
            sound((SoundEvent)SoundEvents.NOTE_BLOCK_CHIME.value(), 1.3F + (k - PN + 1) * 0.25F, 0.35F);
         }
      }

      if (done && this.pegRow != PN + 1) {
         this.pegRow = PN + 1;
         sound((SoundEvent)SoundEvents.NOTE_BLOCK_BELL.value(), 1.4F, 0.9F);
         sound((SoundEvent)SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.8F);
      }

      // Stifte mit Glanz; getroffener Stift leuchtet und sendet eine Welle aus
      for (int r = 0; r < PN; r++) {
         for (int j = 0; j <= r; j++) {
            float px = pegX(r, j);
            int py = top + r * RH;
            boolean hit = r == this.pegRow - 1 && j == this.pegCol;
            long age = nw - this.pegFlashAt;
            if (hit && age < 420L) {
               float a = 1.0F - age / 420.0F;
               ring(g, px, py, 3.0F + (1.0F - a) * 9.0F, Theme.alpha(0xFFFFE6A0, (int)(200 * a)));
               disc(g, (int)px, py, 5, Theme.alpha(0xFFFFD36A, (int)(140 * a)));
            }
            disc(g, (int)px, py + 1, 2, 0x90000000);
            disc(g, (int)px, py, 2, hit && age < 260L ? 0xFFFFF2B0 : 0xFFB8B0D8);
            g.fill((int)px - 1, py - 1, (int)px, py, 0xFFFFFFFF);
         }
      }

      // Ball-Position (für Vorfreude-Glow im Fach darunter)
      float[] bp = this.ballAt(u, rk, top, slotY, done ? since : -1L);
      int hover = Math.round(bp[0] / PSP + PN / 2.0F);
      boolean low = bp[1] > lastPeg - RH;

      // Fächer mit Trennwänden
      for (int s = 0; s <= PN; s++) {
         SpinScreen.Card c = this.slots[s];
         int rc = this.rc(c.rank());
         int sx = (int)((s - PN / 2.0F) * PSP) - PSP / 2 + 1;
         boolean win = done && s == this.plinkoWin;
         boolean hov = !done && low && s == hover;
         int bwid = PSP - 2;
         if (win || hov) {
            for (int q = 1; q <= 4; q++) {
               g.fill(sx - q, slotY - q, sx + bwid + q, slotY + 34 + q, Theme.alpha(rc, (win ? 34 : 18) * (5 - q)));
            }
         }
         Theme.box(g, sx, slotY, bwid, 34, Theme.alpha(win ? shade(rc, 0.45F) : (hov ? shade(rc, 0.25F) : 0xFF120C22), win ? 255 : 220), Theme.alpha(rc, win ? 255 : 150));
         g.fillGradient(sx + 1, slotY + 1, sx + bwid - 1, slotY + 12, 0x30FFFFFF, 0x00FFFFFF);
         g.fill(sx + 1, slotY + 31, sx + bwid - 1, slotY + 33, rc);
         this.drawAny(g, c.id(), c.name(), sx + bwid / 2 - 8, slotY + 8, 16, rc);
         if (s < PN) {
            int wx = sx + bwid + 1;
            g.fill(wx - 1, slotY - 8, wx + 1, slotY + 34, 0xFF2A2240);
            g.fill(wx - 1, slotY - 8, wx, slotY + 34, 0xFF6A5C9A);
         }
      }

      // Schweif + Kugel (Float-Positionen → flüssig)
      int tint = mixc(tc, 0xFFFFE6A0, 0.5F);
      if (!done) {
         for (int tr = 7; tr >= 1; tr--) {
            float uu = Math.max(0.0F, u - tr * 0.045F);
            float[] p = this.ballAt(uu, rk, top, slotY, -1L);
            ball(g, p[0], p[1], 4.5F - tr * 0.35F, tint, 0.0F, (int)(90 - tr * 11));
         }
      }
      float f = u - (int)u;
      float squash = !done && (int)u >= 1 && f < 0.12F ? (1.0F - f / 0.12F) : 0.0F;
      if (done && since < 160L) {
         squash = 1.0F - since / 160.0F;
      }
      ball(g, bp[0], bp[1], 5.0F, tint, squash, 255);
      g.pose().popMatrix();
   }

   /** Kugel auf Wurfparabeln zwischen den Stiften (konstante Seitwärts-, beschleunigte Fallbewegung). */
   private float[] ballAt(float u, int[] rk, int top, int slotY, long landed) {
      float binX = (this.plinkoWin - PN / 2.0F) * PSP;
      float binY = slotY + 22;
      if (u >= PN + 1) {
         float y = binY;
         if (landed >= 0L && landed < 650L) {
            float k = landed / 650.0F;
            y -= (float)Math.abs(Math.sin(k * Math.PI * 3.0)) * 7.0F * (1.0F - k) * (1.0F - k);
         }
         return new float[]{binX, y};
      }
      int k = (int)u;
      float f = u - k;
      float x0;
      float y0;
      float x1;
      float y1;
      float hop;
      if (k == 0) {
         x0 = 0.0F;
         y0 = -4.0F;
         x1 = pegX(0, rk[0]);
         y1 = top - 7;
         hop = 0.0F;
      } else if (k < PN) {
         x0 = pegX(k - 1, rk[k - 1]);
         y0 = top + (k - 1) * RH - 7;
         x1 = pegX(k, rk[k]);
         y1 = top + k * RH - 7;
         hop = 5.0F + ((k * 7 + this.plinkoWin * 3) % 5);
      } else {
         x0 = pegX(PN - 1, rk[PN - 1]);
         y0 = top + (PN - 1) * RH - 7;
         x1 = binX;
         y1 = binY;
         hop = 7.0F;
      }
      // Wurfparabel: y = y0 - hop·f + (Δy + hop)·f², x gleichmäßig (leicht geglättet an den Enden)
      float xs = f + 0.12F * (float)Math.sin(f * Math.PI * 2.0) / (float)(Math.PI * 2.0) * -1.0F;
      float x = x0 + (x1 - x0) * xs;
      float y = y0 - hop * f + (y1 - y0 + hop) * f * f;
      return new float[]{x, y};
   }

   private static float pegX(int r, int c) {
      return (c - r / 2.0F) * PSP;
   }

   private int fx(double h) {
      return this.mysteryOn ? mystCol(h) : (this.drop.rank() >= 5 ? Theme.gold(h * 3.0) : Theme.hue(h));
   }

   private static int mystCol(double h) {
      float k = 0.5F + 0.5F * (float)Math.sin(h * 6.0);
      int v = (int)(150.0F + 105.0F * k);
      int b = Math.min(255, v + 25);
      return 0xFF000000 | v << 16 | v << 8 | b;
   }

   private int rc(int rank) {
      return rank == -1 ? mystCol(now() / 700.0) : this.rankColor(rank);
   }

   private int shownRank() {
      return this.mysteryOn ? -1 : this.drop.rank();
   }

   private static String stars(int rank) {
      return rank == -1 ? "? ? ?" : "★".repeat(Math.max(1, rank));
   }

   public void removed() {
      super.removed();
      this.onFinished(this.drop.name());
      if (this.songStarted && !this.handedOff) {
         SpinHooks.end();
         Clip.end(this.finishedAt > 0L && !this.mysteryOn); // noch „???“ = der Drop war nie zu sehen
      }
   }

   protected boolean mystery() {
      return false;
   }

   protected boolean mysteryOnlyWin() {
      return false;
   }

   private void checkMystery() {
      if (!this.mysteryChecked) {
         this.mysteryChecked = true;
         // Modus an → „?“-Felder bei JEDEM Roll (sonst verrät ihr Fehlen, dass nichts Seltenes kommt).
         if (this.mystery()) {
            SpinScreen.Card q = new SpinScreen.Card("?", "???", -1);
            // beide Modi (auch „Spin landet auf ?“): RNGesus/Golden sind nie offen sichtbar
            {
               SpinScreen.Card c40 = this.cards[40], cw = this.wheel[this.wheelWin], cp = this.slots[this.plinkoWin];
               for (int i = 0; i < 50; i++) {
                  if (tease(this.cards[i], Math.abs(i - 40) == 1)) {
                     this.cards[i] = q;
                  }
               }

               for (int i = 0; i < 12; i++) {
                  if (tease(this.wheel[i], i == (this.wheelWin + 1) % 12 || i == (this.wheelWin + 12 - 1) % 12)) {
                     this.wheel[i] = q;
                  }
               }

               for (int i = 0; i <= PN; i++) {
                  if (tease(this.slots[i], Math.abs(i - this.plinkoWin) == 1)) {
                     this.slots[i] = q;
                  }
               }

               // RNGesus/Golden gewonnen → Spin landet auf „?“ (Auflösung danach per Reveal/unveil);
               // sonst ist „?“ nur Köder und der Gewinn bleibt das echte Item.
               if (this.drop.rank() >= 4) {
                  this.mysteryOn = true;
                  this.glow = 3;
                  this.setWin(q);
               } else {
                  this.cards[40] = c40;
                  this.wheel[this.wheelWin] = cw;
                  this.slots[this.plinkoWin] = cp;
                  this.mysteryOn = false;
                  this.glow = Math.max(0, Math.min(3, this.drop.rank() - 1));
               }
            }
         }
      }
   }

   private static boolean tease(SpinScreen.Card c, boolean nextToWin) {
      return c.rank() >= 4; // nur RNGesus/Golden werden zu „?“
   }

   private void setWin(SpinScreen.Card c) {
      this.cards[40] = c;
      this.wheel[this.wheelWin] = c;
      this.slots[this.plinkoWin] = c;
   }

   /** true, wenn nach dem Roll noch der große Reveal kommt (dann bleibt das ? bis dahin stehen). */
   protected boolean revealFollows() {
      return false;
   }

   /** Mini-Fenster: startet den Reveal im selben kleinen Fenster. */
   protected void miniReveal() {
   }

   private void unveil() {
      if (this.mysteryOn && !this.revealFollows() && this.finishedAt >= 0L && now() - this.finishedAt >= 1500L) {
         this.mysteryOn = false;
         this.glow = Math.max(0, Math.min(3, this.drop.rank() - 1));
         this.setWin(new SpinScreen.Card(this.drop.id(), this.drop.name(), this.drop.rank()));
         sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 1.0F);
      }
   }

   private String shownName() {
      return this.mysteryOn ? "???" : this.drop.name();
   }

   private String shownId() {
      return this.mysteryOn ? "?" : this.drop.id();
   }

   private void drawAny(GuiGraphicsExtractor g, String id, String name, int x, int y, int size, int color) {
      if (!"?".equals(id)) {
         this.drawItem(g, id, name, x, y, size, color);
      } else {
         double t = now() / 260.0;
         float sh = 0.5F + 0.5F * (float)Math.sin(now() / 330.0);
         int c = 0xFF000000 | (int)(225.0F + 30.0F * sh) << 16 | (int)(225.0F + 30.0F * sh) << 8 | 0xFF;
         float sc = size * 0.8F / 7.0F * (1.0F + 0.05F * (float)Math.sin(t));
         g.pose().pushMatrix();
         g.pose().translate(x + size / 2.0F, y + size / 2.0F);
         g.pose().rotate(0.09F * (float)Math.sin(t * 0.7));
         g.pose().scale(sc, sc);
         g.pose().translate(-2.5F, -3.5F);
         int edge = 0xFF000000 | (int)(70.0F + 40.0F * sh) << 16 | 10752 | (int)(150.0F + 60.0F * sh);

         for (int i = 0; i < 8; i++) {
            double an = i * Math.PI / 4.0;
            g.pose().pushMatrix();
            g.pose().translate((float)Math.cos(an) * 0.45F, (float)Math.sin(an) * 0.45F);
            g.text(this.font, "?", 0, 0, edge, false);
            g.pose().popMatrix();
         }

         g.text(this.font, "?", 0, 0, c, false);
         g.pose().popMatrix();
      }
   }

   protected Screen afterWin() {
      return null;
   }

   private boolean handOff() {
      if (!this.askedNext && this.miniW <= 0) {
         this.askedNext = true;
         Screen n = this.afterWin();
         if (n == null) {
            return false;
         }

         this.handedOff = true;
         Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.setScreen(n));
         return true;
      } else {
         return false;
      }
   }

   protected void init() {
      super.init();
      if (!this.songStarted) {
         this.songStarted = true;
         SpinHooks.start(this.brand().toUpperCase(Locale.ROOT).contains("DIANA") ? "diana" : "slayer");
         if (!this.isParty()) {
            Clip.begin(this.drop.name(), this.drop.rank());
         }
      }
   }

   private SpinScreen.Card roll(Random r, int minRank) {
      List<DropLike> pool = new ArrayList<>();

      for (DropLike d : this.type.drops()) {
         if (d.rank() >= Math.max(this.minRollRank(), minRank) && !d.name().equalsIgnoreCase(this.drop.name())) {
            pool.add(d);
         }
      }

      if (pool.isEmpty()) {
         pool = new ArrayList<>(this.type.drops());
      }

      int total = 0;

      for (DropLike d : pool) {
         total += d.reelWeight();
      }

      int x = r.nextInt(Math.max(1, total));
      DropLike pick = pool.get(0);

      for (DropLike d : pool) {
         x -= d.reelWeight();
         if (x < 0) {
            pick = d;
            break;
         }
      }

      return new SpinScreen.Card(this.idOf(pick), pick.name(), pick.rank());
   }

   private void sprinkle(Random r) {
      List<Integer> idx = new ArrayList<>();

      for (int i = 6; i < 34; i++) {
         idx.add(i);
      }

      Collections.shuffle(idx, new Random(r.nextLong()));
      int n = 2 + r.nextInt(3);

      for (int i = 0; i < n; i++) {
         this.cards[idx.get(i)] = this.roll(r, 3);
      }
   }

   private static float easeOut(float t) {
      return 1.0F - (float)Math.pow(1.0F - t, 4.2);
   }

   private static float easeOutBack(float t) {
      float c1 = 1.70158F;
      float c3 = c1 + 1.0F;
      return 1.0F + c3 * (float)Math.pow(t - 1.0F, 3.0) + c1 * (float)Math.pow(t - 1.0F, 2.0);
   }

   private static long now() {
      return System.currentTimeMillis();
   }

   private long elapsed() {
      return Math.max(0L, (System.nanoTime() - this.start) / 1000000L);
   }

   private static void sound(SoundEvent s, float pitch, float vol) {
      Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(s), pitch, vol));
   }

   public boolean isPauseScreen() {
      return false;
   }

   public SpinScreen asMini(int virtualW, int virtualH) {
      this.miniW = virtualW;
      this.miniH = virtualH;
      return this;
   }

   public boolean miniDone() {
      return this.miniDone;
   }

   private void superRender(GuiGraphicsExtractor g, int mx, int my, float pt) {
      if (this.miniW == 0) {
         super.extractRenderState(g);
      }
   }

   public void renderMini(GuiGraphicsExtractor g, float pt) {
      if (!this.miniDone) {
         this.noMouse = true;
         try {
            this.extractRenderState(g);
         } finally {
            this.noMouse = false;
         }
         if (this.finishedAt > 0L && this.revealFollows() && now() - this.finishedAt > 2000L) {
            this.miniDone = true;
            this.handedOff = true;
            this.miniReveal();
            return;
         }

         if (this.finishedAt > 0L && now() - this.finishedAt > Math.max(3, this.set.autoCloseSec()) * 1000L) {
            this.onClose();
         }
      }
   }

   public void onClose() {
      if (this.miniW > 0) {
         if (!this.miniDone) {
            this.miniDone = true;
            this.onFinished(this.drop.name());
         }
      } else if (this.finishedAt <= 0L || !this.handOff()) {
         super.onClose();
      }
   }

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
   }

   public boolean isParty() {
      return this.drop.from() != null;
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      return true;
   }

   public boolean keyPressed(KeyEvent e) {
      if (e.key() != InputConstants.KEY_R) {
         return super.keyPressed(e);
      }

      long el = this.elapsed();
      if (this.finishedAt < 0L && el < 950L + this.durationMs) {
         this.start = this.start - (950L + this.durationMs - el) * 1000000L;
         this.playedOpen = true;
      } else if (this.finishedAt > 0L) {
         this.handOff();
      }

      return true;
   }

   /** 26.4: Mini-Ansicht ohne Maus (früher mx/my = -1). */
   private boolean noMouse;

   public void extractRenderState(GuiGraphicsExtractor g) { int mx = this.noMouse ? -1 : g.mouseX(); int my = this.noMouse ? -1 : g.mouseY(); float pt = g.partialTicks();
      int w = this.miniW > 0 ? this.miniW : g.guiWidth();
      int h = this.miniW > 0 ? this.miniH : g.guiHeight();
      if (this.miniW == 0) {
         Clip.draw();
      }
      this.checkMystery();
      this.unveil();
      long el = this.elapsed();
      if (this.miniW == 0 && this.finishedAt > 0L && now() - this.finishedAt > 2000L) {
         this.handOff();
      }

      int col = this.glow >= 3 ? this.fx(now() / 900.0) : this.rc(this.shownRank());
      float fadeIn = Math.min(1.0F, (float)el / 250.0F);
      g.fill(0, 0, w, h, Theme.alpha(-16777216, (int)(160.0F * fadeIn)));
      g.fillGradient(0, 0, w, h / 2, Theme.alpha(this.type.color(), (int)(56.0F * fadeIn)), Theme.alpha(this.type.color(), 0));
      g.fillGradient(0, h / 2, w, h, Theme.alpha(-16777216, 0), Theme.alpha(this.type.color(), (int)(32.0F * fadeIn)));
      Theme.bigCentered(g, this.font, this.brand(), w / 2, 20, 2.0F, this.accent());
      Theme.bigCentered(g, this.font, this.type.display().toUpperCase(Locale.ROOT), w / 2, 40, 1.2F, this.type.color());
      if (this.isParty()) {
         Theme.bigCentered(g, this.font, Theme.tr("Party-Drop von ", "Party drop from ") + this.drop.from(), w / 2, 54, 1.1F, -10696449);
      }

      if (el < 950L) {
         this.intro(g, w, h, el);
         this.superRender(g, mx, my, pt);
      } else {
         if (!this.playedOpen) {
            this.playedOpen = true;
            sound(SoundEvents.ENDER_CHEST_OPEN, 1.2F, 1.0F);
         }

         if (this.mode != 0) {
            this.board(g, w, h, el, col);
            this.superRender(g, mx, my, pt);
         } else {
            long sms = el - 950L;
            float t = Math.max(0.0F, Math.min(1.0F, (float)sms / (float)this.durationMs));
            float target = 4160 + this.randomOffset;
            boolean done = t >= 1.0F;
            if (done && this.finishedAt < 0L) {
               this.finishedAt = now();
            }

            long since = this.finishedAt < 0L ? 0L : now() - this.finishedAt;
            float pos;
            if (!done) {
               pos = easeOut(t) * (target + 14.0F);
            } else {
               pos = target + 14.0F * (1.0F - easeOutBack(Math.min(1.0F, (float)since / 380.0F)));
            }

            boolean settled = done && since >= 380L;
            long rs = settled ? since - 380L : 0L;
            float speed = done ? 0.0F : (float)(4.2 * Math.pow(1.0F - t, 3.2));
            int idx = (int)((pos + 49.0F) / 104.0F);
            if (idx > this.lastTick && !done) {
               this.lastTick = idx;
               this.tickFlashAt = now();
               sound(
                  (SoundEvent)SoundEvents.UI_BUTTON_CLICK.value(),
                  1.6F + 0.6F * (1.0F - Math.min(1.0F, speed / 2.0F)),
                  0.35F + 0.4F * (1.0F - Math.min(1.0F, speed / 2.0F))
               );
            }

            int sx = 0;
            int sy = 0;
            if (settled && this.glow >= 2 && rs < 450L) {
               float a = (this.glow >= 3 ? 8.0F : 4.0F) * (1.0F - (float)rs / 450.0F);
               sx = (int)(Math.sin(rs * 0.12) * a);
               sy = (int)(Math.cos(rs * 0.15) * a * 0.6F);
            }

            float slideIn = Math.min(1.0F, (float)sms / 260.0F);
            int slideX = (int)((1.0F - easeOut(slideIn)) * w * 0.6F);
            int reelY = h / 2 - 43 + 8 + sy;
            float baseX = w / 2.0F - 49.0F - pos + sx + slideX;
            g.fill(0, reelY - 10, w, reelY + 86 + 10, 1610612736);
            g.fill(0, reelY - 11, w, reelY - 10, Theme.alpha(this.type.color(), 128));
            g.fill(0, reelY + 86 + 10, w, reelY + 86 + 11, Theme.alpha(this.type.color(), 128));
            int wcx = (int)(baseX + 4160.0F + 49.0F);
            int wcy = reelY + 43;
            if (settled && this.glow >= 1) {
               this.rays(g, wcx, wcy, Math.min(1.0F, (float)rs / 500.0F), col, this.glow);
            }

            for (int i = 0; i < 50; i++) {
               float x = baseX + i * 104;
               if (!(x < -104.0F) && !(x > w + 104) && (!settled || i != 40)) {
                  this.card(g, this.cards[i], (int)x, reelY, settled ? 85 : 255, 0, speed);
               }
            }

            if (speed > 0.4F) {
               this.streaks(g, w, reelY, speed);
            }

            vignette(g, w, reelY);
            float fl = Math.max(0.0F, 1.0F - (float)(now() - this.tickFlashAt) / 120.0F);
            int mc = settled ? col : Theme.alpha(-18905, 192 + (int)(63.0F * fl));
            int cx = w / 2 + sx;
            g.fill(cx - 1, reelY - 8, cx + 1, reelY + 86 + 8, Theme.alpha(mc, settled ? 96 : 176));
            if (fl > 0.0F) {
               g.fill(cx - 3, reelY - 8, cx + 3, reelY + 86 + 8, Theme.alpha(-10390, (int)(64.0F * fl)));
            }

            tri(g, cx, reelY - 9, 7, true, mc);
            tri(g, cx, reelY + 86 + 9, 7, false, mc);
            if (settled) {
               this.winner(g, wcx, wcy, reelY, rs, col);
               if (!this.playedWin) {
                  this.playedWin = true;
                  this.winSounds();
               }

               if (this.glow >= 3 && rs > 400L && rs < 2400L && this.beat(0, rs / 400L)) {
                  sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2F + (float)(rs / 400L) * 0.15F, 0.8F);
               }

               if (this.glow >= 3 && rs > 300L && rs < 2600L && this.beat(1, rs / 550L)) {
                  sound(SoundEvents.FIREWORK_ROCKET_BLAST, 0.9F + (float)(rs / 550L) * 0.1F, 0.6F);
               }

               if (this.glow >= 2) {
                  this.burst(g, wcx, wcy, rs, col, this.glow);
               }

               if (this.glow >= 3) {
                  this.confetti(g, w, h, rs);
               }

               this.reveal(g, w, h, reelY, rs, col);
               int ac = this.set.autoCloseSec();
               if (ac > 0 && this.miniW == 0 && !this.closing && rs > ac * 1000L) { // kleines Fenster schließt renderMini, sonst entfiele der Reveal
                  this.closing = true;
                  Minecraft.getInstance().execute(this::onClose);
               }

               if (this.glow >= 2 && rs < 300L) {
                  g.fill(0, 0, w, h, Theme.alpha(col, (int)((this.glow >= 3 ? 176 : 112) * (1.0F - (float)rs / 300.0F))));
               }

               if (this.glow >= 3) {
                  this.frame(g, w, h);
               }
            } else if (!done) {
               String sk = Theme.tr("R = überspringen", "R = skip");
               g.text(this.font, sk, w / 2 - this.font.width(sk) / 2, reelY + 86 + 24, -2136298838, false);
            }

            this.superRender(g, mx, my, pt);
         }
      }
   }

   private void intro(GuiGraphicsExtractor g, int w, int h, long el) {
      float drop = Math.min(1.0F, (float)el / 380.0F);
      float y = h / 2.0F - 40.0F - (1.0F - easeOutBack(drop)) * 120.0F;
      float shake = el > 380L ? (float)(el - 380L) / 520.0F : 0.0F;
      int dx = (int)(Math.sin(el * 0.09) * 6.0 * shake * shake);
      int rot = 0;
      float burst = el > 820L ? (float)(el - 820L) / 130.0F : 0.0F;
      float s = 1.0F + burst * 0.5F;
      int bw = (int)(90.0F * s);
      int bh = (int)(70.0F * s);
      int x0 = w / 2 - bw / 2 + dx;
      int y0 = (int)y - bh / 2 + 40;
      int a = (int)(255.0F * (1.0F - burst));

      for (int k = 8; k >= 1; k--) {
         g.fill(x0 - k, y0 - k, x0 + bw + k, y0 + bh + k, Theme.alpha(this.type.color(), (int)(16 * (9 - k) / 8.0F * (0.4F + shake))));
      }

      Theme.box(g, x0, y0, bw, bh, Theme.alpha(-15393746, a), Theme.alpha(this.type.color(), a));
      g.fill(x0 + 2, y0 + bh / 3, x0 + bw - 2, y0 + bh / 3 + 3, Theme.alpha(-18905, a));
      g.fill(x0 + bw / 2 - 5, y0 + bh / 3 - 3, x0 + bw / 2 + 5, y0 + bh / 3 + 8, Theme.alpha(-10390, a));
      if (a > 40) {
         this.drawItem(g, this.type.iconId(), null, x0 + bw / 2 - 16, y0 + bh / 3 + 12, 32, this.type.color());
      }

      String q = Theme.tr("Öffne Drop…", "Opening drop…");
      g.text(this.font, q, w / 2 - this.font.width(q) / 2, y0 + bh + 14, Theme.alpha(16777215, Math.max(0, a - 40)), true);
      if (burst > 0.0F) {
         g.fill(0, 0, w, h, Theme.alpha(-1, (int)(144.0F * burst)));
      }

      if (rot == 0 && el > 380L && this.beat(2, el / 140L)) {
         sound((SoundEvent)SoundEvents.UI_BUTTON_CLICK.value(), 0.7F + shake * 0.8F, 0.4F);
      }
   }

   private void card(GuiGraphicsExtractor g, SpinScreen.Card c, int x, int y, int a, int winCol, float speed) {
      int rc = this.rc(c.rank());
      Theme.box(g, x, y, 98, 86, Theme.alpha(-15460314, (int)(232 * a / 255.0F)), Theme.alpha(rc, (int)(144 * a / 255.0F)));
      g.fillGradient(x + 1, y + 86 - 34, x + 98 - 1, y + 86 - 4, Theme.alpha(rc, 0), Theme.alpha(rc, (int)(112 * a / 255.0F)));
      g.fill(x + 2, y + 86 - 4, x + 98 - 2, y + 86 - 1, Theme.alpha(rc, a));
      if (winCol != 0) {
         g.fill(x, y, x + 98, y + 1, winCol);
         g.fill(x, y, x + 1, y + 86, winCol);
         g.fill(x + 98 - 1, y, x + 98, y + 86, winCol);
      }

      this.drawAny(g, c.id(), c.name(), x + 49 - 24, y + 6, 48, rc);
      String stars = stars(c.rank());
      g.text(this.font, stars, x + 98 - 5 - this.font.width(stars), y + 4, Theme.alpha(rc, a), false);
      if (speed < 1.2F) {
         String n = Theme.fit(this.font, c.name(), 120);
         g.pose().pushMatrix();
         g.pose().translate(x + 49.0F, y + 86 - 15);
         g.pose().scale(0.75F, 0.75F);
         g.text(this.font, n, -this.font.width(n) / 2, 0, Theme.alpha(16777215, (int)(a * (1.0F - speed / 1.2F))), true);
         g.pose().popMatrix();
      }

      if (a < 255) {
         g.fill(x, y, x + 98, y + 86, Theme.alpha(-16777216, (255 - a) * 2 / 3));
      }
   }

   private void winner(GuiGraphicsExtractor g, int cx, int cy, int reelY, long rs, int col) {
      float pop = easeOutBack(Math.min(1.0F, (float)rs / 420.0F));
      float s = 1.0F + 0.32F * pop;
      float lift = -10.0F * pop;
      g.pose().pushMatrix();
      g.pose().translate(cx, cy + lift);
      g.pose().scale(s, s);
      int x = -49;
      int y = -43;
      float pu = (float)(0.5 + 0.5 * Math.sin(now() / 180.0));

      for (int k = 7; k >= 1; k--) {
         g.fill(x - k, y - k, x + 98 + k, y + 86 + k, Theme.alpha(col, (int)((20.0F + 34.0F * pu) * (8 - k) / 7.0F * (this.glow >= 2 ? 1.6F : 1.0F))));
      }

      int rc = this.rc(this.shownRank());
      Theme.box(g, x, y, 98, 86, -267118554, col);
      g.fillGradient(x + 1, y + 86 - 40, x + 98 - 1, y + 86 - 4, Theme.alpha(rc, 0), Theme.alpha(rc, 144));
      g.fill(x + 2, y + 86 - 4, x + 98 - 2, y + 86 - 1, col);
      float spin = Math.min(1.0F, (float)rs / 700.0F);
      float sxItem = (float)Math.cos(easeOut(spin) * Math.PI * 2.0);
      float bob = spin >= 1.0F ? (float)Math.sin((rs - 700L) / 260.0) * 2.5F : 0.0F;
      g.pose().pushMatrix();
      g.pose().translate(0.0F, y + 6 + 24 + bob);
      g.pose().scale(Math.max(0.06F, Math.abs(sxItem)), 1.0F);
      this.drawAny(g, this.shownId(), this.shownName(), -24, -24, 48, rc);
      g.pose().popMatrix();
      String stars = stars(this.shownRank());
      g.text(this.font, stars, x + 98 - 5 - this.font.width(stars), y + 4, col, false);
      String n = Theme.fit(this.font, this.shownName(), 120);
      g.pose().pushMatrix();
      g.pose().translate(0.0F, y + 86 - 15);
      g.pose().scale(0.75F, 0.75F);
      g.text(this.font, n, -this.font.width(n) / 2, 0, -1, true);
      g.pose().popMatrix();
      g.pose().popMatrix();
      int gw = (int)(98.0F * s);
      int gh = (int)(86.0F * s);
      int gx = cx - gw / 2;
      int gy = (int)(cy + lift) - gh / 2;
      long ph = rs % 1600L;
      if (ph < 600L) {
         g.enableScissor(gx, gy, gx + gw, gy + gh);
         int sxp = gx - 30 + (int)((float)((gw + 60) * ph) / 600.0F);

         for (int i = 0; i < gh; i += 2) {
            int off = (gh - i) / 3;
            g.fill(sxp + off, gy + i, sxp + off + 10, gy + i + 2, 1358954495);
            g.fill(sxp + off + 3, gy + i, sxp + off + 6, gy + i + 2, 1895825407);
         }

         g.disableScissor();
      }
   }

   private void reveal(GuiGraphicsExtractor g, int w, int h, int reelY, long rs, int col) {
      float in = easeOutBack(Math.min(1.0F, (float)rs / 450.0F));
      int ny = reelY - 52 - (int)((1.0F - in) * 20.0F);
      float s = Math.max(0.01F, 2.2F * in);
      if (this.glow >= 2) {
         s *= 1.0F + 0.05F * (float)Math.sin(now() / 120.0);
      }

      s = Math.min(s, (w - 20.0F) / Math.max(1, this.font.width(this.shownName())));
      Theme.bigCentered(g, this.font, this.shownName(), w / 2, ny, s, col);
      String b = this.mysteryOn ? "MYSTERY DROP!" : ItemData.rankName(this.drop.rank()) + "!";
      if (this.glow >= 3) {
         b = "★ " + b + " ★";
      }

      float bs = 1.3F + (this.glow >= 2 ? 0.12F * (float)Math.sin(now() / 140.0) : 0.0F);
      Theme.bigCentered(g, this.font, b, w / 2, ny - 18, bs * in, this.glow >= 3 ? this.fx(now() / 600.0) : col);
      int ly = reelY + 86 + 34;
      List<String> info = new ArrayList<>();
      if (this.isParty()) {
         info.add(Theme.tr("§b", "§b") + this.drop.from() + Theme.tr(" §7hat das gedroppt!", " §7got this drop!"));
      } else if (!this.mysteryOn) {
         if (this.drop.first()) {
            info.add(Theme.tr("§6§lERSTER DROP!", "§6§lFIRST DROP!"));
         } else if (this.drop.count() > 1) {
            info.add(Theme.tr("§7Dein §f", "§7Your §f") + this.drop.count() + Theme.tr(". Drop davon", ". drop of this"));
         }
      }

      if (rs > 300L) {
         for (String s2 : info) {
            g.text(this.font, s2, w / 2 - this.font.width(Theme.strip(s2)) / 2, ly, -1, true);
            ly += 11;
         }
      }

      String esc = Theme.tr("ESC zum Schließen", "Press ESC to close");
      g.text(this.font, esc, w / 2 - this.font.width(esc) / 2, ly + 4, -7829368, true);
   }

   private void winSounds() {
      sound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.0F);
      if (this.glow >= 1) {
         sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.0F);
      }

      if (this.glow >= 2) {
         sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE.value(), 1.0F, 0.8F);
         sound(SoundEvents.EXPERIENCE_ORB_PICKUP, 2.0F, 1.0F);
      }

      if (this.glow >= 3) {
         sound(SoundEvents.TOTEM_USE, 1.1F, 0.7F);
         sound(SoundEvents.FIREWORK_ROCKET_TWINKLE, 1.0F, 1.0F);
      }
   }

   private static void tri(GuiGraphicsExtractor g, int cx, int y, int r, boolean down, int c) {
      for (int i = 0; i < r; i++) {
         int yy = down ? y - r + i : y + r - i - 1;
         g.fill(cx - (r - i), yy, cx + (r - i) + 1, yy + 1, c);
      }
   }

   private void streaks(GuiGraphicsExtractor g, int w, int reelY, float speed) {
      Random r = new Random(now() / 40L ^ this.seed);
      int n = (int)(6.0F + speed * 6.0F);

      for (int k = 0; k < n; k++) {
         int y = reelY + r.nextInt(86);
         int len = (int)(40.0F + r.nextInt(120) * Math.min(1.0F, speed / 2.0F));
         int x = r.nextInt(Math.max(1, w));
         Boxes.add(x, y, x + len, y + 1, Theme.alpha(16777215, (int)(Math.min(1.0F, speed / 3.0F) * 64.0F)));
      }
      Boxes.flush(g);
   }

   private static void vignette(GuiGraphicsExtractor g, int w, int reelY) {
      int strips = 14;
      int sw = Math.max(4, w / 5 / strips);

      for (int i = 0; i < strips; i++) {
         int a = (int)(192.0F * (1.0F - (float)i / strips));
         Boxes.add(i * sw, reelY - 10, (i + 1) * sw, reelY + 86 + 10, Theme.alpha(-16777216, a / 3));
         Boxes.add(w - (i + 1) * sw, reelY - 10, w - i * sw, reelY + 86 + 10, Theme.alpha(-16777216, a / 3));
      }
      Boxes.flush(g);
   }

   private void rays(GuiGraphicsExtractor g, int cx, int cy, float grow, int col, int lvl) {
      int n = lvl >= 3 ? 20 : (lvl >= 2 ? 14 : 8);
      int len = (int)((lvl >= 3 ? 230 : (lvl >= 2 ? 170 : 110)) * grow);
      g.pose().pushMatrix();
      g.pose().translate(cx, cy);
      g.pose().rotate((float)(now() / 2200.0));

      for (int k = 0; k < n; k++) {
         g.pose().pushMatrix();
         g.pose().rotate((float)(k * Math.PI * 2.0 / n));
         int segs = 8;

         for (int j = 0; j < segs; j++) {
            int x0 = 40 + j * len / segs;
            int x1 = 40 + (j + 1) * len / segs;
            int hw = 1 + j * (k % 2 == 0 ? 3 : 1);
            g.fill(x0, -hw, x1, hw, Theme.alpha(lvl >= 3 ? this.fx((double)k / n + now() / 3000.0) : col, (int)((float)(48 * (segs - j)) / segs)));
         }

         g.pose().popMatrix();
      }

      g.pose().popMatrix();
   }

   private void burst(GuiGraphicsExtractor g, int cx, int cy, long since, int col, int lvl) {
      if (since <= 2200L) {
         float s = (float)since / 1000.0F;
         Random r = new Random(this.seed);
         int n = lvl >= 3 ? 140 : 70;

         for (int k = 0; k < n; k++) {
            double ang = r.nextDouble() * Math.PI * 2.0;
            double v = 80.0 + r.nextDouble() * (lvl >= 3 ? 280 : 180);
            float life = 1.0F + r.nextFloat();
            int c = lvl >= 3 ? this.fx(r.nextDouble()) : (r.nextInt(3) == 0 ? -1 : col);
            int size = 1 + r.nextInt(3);
            if (!(s > life)) {
               int px = (int)(cx + Math.cos(ang) * v * s);
               int py = (int)(cy + Math.sin(ang) * v * s * 0.8 + 120.0F * s * s);
               g.fill(px, py, px + size, py + size, Theme.alpha(c, (int)(255.0F * (1.0F - s / life))));
            }
         }
      }
   }

   private void confetti(GuiGraphicsExtractor g, int w, int h, long since) {
      Random r = new Random(this.seed ^ 77L);

      for (int k = 0; k < 90; k++) {
         float x0 = r.nextFloat() * w;
         float sp = 40.0F + r.nextFloat() * 90.0F;
         float ph = r.nextFloat() * 3.0F;
         float y = ((float)since / 1000.0F * sp + ph * h) % (h + 20) - 10.0F;
         float x = x0 + (float)Math.sin(since / 400.0 + ph * 5.0F) * 14.0F;
         int c = this.fx(r.nextDouble() + since / 4000.0);
         g.fill((int)x, (int)y, (int)x + 2 + k % 2, (int)y + 3, Theme.alpha(c, 224));
      }
   }

   private void frame(GuiGraphicsExtractor g, int w, int h) {
      float pu = (float)(0.5 + 0.5 * Math.sin(now() / 200.0));

      for (int k = 0; k < 6; k++) {
         int a = (int)((96.0F + 96.0F * pu) * (6 - k) / 6.0F);
         int c = Theme.alpha(this.fx(now() / 1500.0 + k * 0.05), a);
         g.fill(k, k, w - k, k + 1, c);
         g.fill(k, h - k - 1, w - k, h - k, c);
         g.fill(k, k, k + 1, h - k, c);
         g.fill(w - k - 1, k, w - k, h - k, c);
      }
   }

   private record Card(String id, String name, int rank) {
   }

   public record Drop(String name, String id, int rank, int count, boolean first, String from) {
   }

   public record Kind(String display, int color, String iconId, List<? extends DropLike> drops) {
   }

   public record Settings(int teaseChance, int gambleMode, int spinSec, int autoCloseSec) {
   }
}
