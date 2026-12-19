package net.skynet.slayer;

import static net.skynet.slayer.RevealScreen.a;
import static net.skynet.slayer.RevealScreen.clamp;
import static net.skynet.slayer.RevealScreen.disc;
import static net.skynet.slayer.RevealScreen.easeOut;
import static net.skynet.slayer.RevealScreen.glow;
import static net.skynet.slayer.RevealScreen.glow2;
import static net.skynet.slayer.RevealScreen.line;
import static net.skynet.slayer.RevealScreen.mix;
import static net.skynet.slayer.RevealScreen.poly;
import static net.skynet.slayer.RevealScreen.ring;
import static net.skynet.slayer.RevealScreen.rnd;
import static net.skynet.slayer.RevealScreen.star;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Slayer-eigene Effekte im Drop-Reveal: Szene während des Beschwörens + Explosion beim Aufdecken. */
final class SlayerFx {
   private SlayerFx() {
   }

   /** {Akzent, dunkel, dritte Farbe} je Slayer (Revenant … Riftstalker). */
   static final int[][] PAL = {
      {0xFF7CFF3A, 0xFF2A8A18, 0xFF4E6E34},
      {0xFFFF3B3B, 0xFF1A1414, 0xFFE8E8E8},
      {0xFFFFFFFF, 0xFFFF4040, 0xFFFFE070},
      {0xFFE05CFF, 0xFF1A0624, 0xFF7CF0FF},
      {0xFFFF8A1E, 0xFFFFD040, 0xFF7A1A00},
      {0xFFFF1E3C, 0xFF5A0010, 0xFFFF8090}
   };

   static int accent(int kind) {
      return PAL[Math.max(0, Math.min(5, kind))][0];
   }

   private static float sin(double v) {
      return (float)Math.sin(v);
   }

   private static float cos(double v) {
      return (float)Math.cos(v);
   }

   // ---------------------------------------------------------------- Beschwörung (Kiste wird bearbeitet)

   static void world(GuiGraphicsExtractor g, boolean stage, int kind, int w, int h, long t, float cx, float cy, float sp, long open, float kk, int kn) {
      float vis = sp <= 0.0F ? 0.0F : (open > 0L ? 1.0F - clamp(open / 1400.0F) : 1.0F);
      if (vis < 0.02F) {
         return;
      }

      float S = h / 240.0F;
      float gy = cy + 34.0F * S;
      float k1 = Math.min(1.0F, kk);
if (stage) {
   // die 3D-Bühne zeigt alles Körperliche, hier bleiben nur Effekte auf der Linse
   if (kind == 2 && k1 > 0.0F) {
      claws(g, cx, cy, 70.0F * S, kn % 2 == 0 ? 1.0F : -1.0F, 1.0F - k1, k1 * vis, S);
   } else if (kind == 3) {
      glitch(g, w, h, t, k1, vis, S);
   } else if (kind == 5) {
      bloodRain(g, w, h, t, k1, vis, S);
   }
   return;
}

switch (kind) {
   case 0 -> rev(g, t, cx, gy, sp, k1, vis, S);
         case 1 -> tara(g, w, h, t, cx, cy, sp, k1, vis, S);
         case 2 -> sven(g, w, h, t, cx, cy, gy, sp, k1, kn, vis, S);
         case 3 -> voidg(g, w, h, t, cx, cy, gy, sp, k1, vis, S);
         case 4 -> inferno(g, w, t, cx, gy, sp, k1, kn, vis, S);
         default -> rift(g, w, h, t, cx, cy, sp, k1, vis, S);
      }
   }

   private static void rev(GuiGraphicsExtractor g, long t, float cx, float gy, float sp, float k1, float vis, float S) {
      int gc = PAL[0][0];
      glow2(g, cx, gy, 160.0F * S, 24.0F * S, gc, (int)(80.0F * vis));

      for (int i = 0; i < 10; i++) {
         float side = i % 2 == 0 ? -1.0F : 1.0F;
         float x = cx + side * (34.0F + i / 2 * 24.0F + rnd(i * 7 + 1) * 10.0F) * S;
         float em = clamp(sp * 1.8F - i * 0.11F);
         if (em <= 0.0F) {
            continue;
         }

         float rise = easeOut(em);
         if (em < 0.45F) {
            float f = em / 0.45F;
            for (int k = 0; k < 7; k++) {
               float dx = (rnd(i * 31 + k) - 0.5F) * 28.0F * S * f;
               float dy = -rnd(i * 31 + k + 9) * 30.0F * S * f * (1.0F - f) * 3.0F;
               int s = Math.max(1, (int)(2.0F * S));
               g.fill((int)(x + dx), (int)(gy + dy), (int)(x + dx) + s, (int)(gy + dy) + s, a(0xFF3A2A1A, vis * (1.0F - f)));
            }
         }

         float sway = sin(t / 260.0 + i) * 0.18F;
         float len = (22.0F + rnd(i * 7 + 2) * 16.0F) * S * rise;
         float tx = x + sway * len;
         float ty = gy - len;
         line(g, x, gy, tx, ty, 6.0F * S, a(PAL[0][2], vis));
         line(g, x - 1.5F * S, gy, tx - 1.5F * S, ty, 1.6F * S, a(0xFF6A8A48, vis));
         line(g, x - 3.5F * S, gy - len * 0.3F, x + 3.5F * S + sway * len * 0.3F, gy - len * 0.36F, 2.2F * S, a(0xFF4A3A2A, vis));
         disc(g, tx, ty, 4.5F * S, a(0xFF587A3C, vis));
         float grab = Math.max(0.5F + 0.5F * sin(t / 180.0 + i * 1.7), k1);

         for (int f = 0; f < 4; f++) {
            double an = -Math.PI / 2 + (f - 1.5) * (0.5 - 0.3 * grab) + sway;
            float fl = (7.0F - grab * 3.0F) * S;
            float fx = tx + cos(an) * fl;
            float fy = ty - 2.0F * S + sin(an) * fl;
            line(g, tx, ty - 2.0F * S, fx, fy, 1.8F * S, a(0xFF587A3C, vis));
            g.fill((int)fx, (int)fy, (int)fx + 1, (int)fy + 1, a(0xFF1E2A14, vis));
         }
      }

      for (int i = 0; i < 30; i++) {
         float ph = (t / 1000.0F * (0.35F + rnd(i + 50) * 0.5F) + rnd(i + 60)) % 1.0F;
         float x = cx + (rnd(i + 70) - 0.5F) * 280.0F * S + sin(t / 400.0 + i) * 4.0F * S;
         float y = gy - ph * 100.0F * S;
         float r = (1.2F + rnd(i + 80) * 2.4F) * S * (1.0F - ph * 0.5F);
         disc(g, x, y, r, a(gc, 0.55F * vis * (1.0F - ph)));
         g.fill((int)(x - r * 0.4F), (int)(y - r * 0.5F), (int)(x - r * 0.4F) + 1, (int)(y - r * 0.5F) + 1, a(-1, 0.7F * vis * (1.0F - ph)));
      }

      if (k1 > 0.0F) {
         float u = 1.0F - k1;
         ring(g, cx, gy, 20.0F * S + u * 130.0F * S, 5.0F * S + u * 26.0F * S, 2.5F * S, a(gc, 0.7F * k1 * vis));
      }
   }

   private static void tara(GuiGraphicsExtractor g, int w, int h, long t, float cx, float cy, float sp, float k1, float vis, float S) {
      float grow = easeOut(clamp(sp * 1.5F));
      float vib = k1 * 3.0F * S;
      int n = 12;
      float[] ax = new float[n];
      float[] ay = new float[n];

      for (int i = 0; i < n; i++) {
         double an = Math.PI * 0.85 + i * Math.PI * 1.3 / (n - 1);
         ax[i] = cx + cos(an) * w * 0.62F;
         ay[i] = cy + sin(an) * h * 0.72F;
      }

      int wc = a(PAL[1][2], 0.3F * vis);

      for (int i = 0; i < n; i++) {
         float ex = ax[i] + (cx - ax[i]) * grow * 0.86F;
         float ey = ay[i] + (cy - ay[i]) * grow * 0.86F;
         line(g, ax[i], ay[i], ex + sin(t / 45.0 + i) * vib, ey, 1.0F, wc);
      }

      for (int r = 1; r <= 6; r++) {
         float f = r / 7.0F;
         if (grow < f) {
            continue;
         }

         for (int i = 0; i < n - 1; i++) {
            float x0 = ax[i] + (cx - ax[i]) * f;
            float y0 = ay[i] + (cy - ay[i]) * f;
            float x1 = ax[i + 1] + (cx - ax[i + 1]) * f;
            float y1 = ay[i + 1] + (cy - ay[i + 1]) * f;
            float mx = (x0 + x1) / 2.0F;
            float my = (y0 + y1) / 2.0F + (4.0F + vib) * S * (1.0F - f);
            line(g, x0, y0, mx, my, 1.0F, wc);
            line(g, mx, my, x1, y1, 1.0F, wc);
         }
      }

      for (int i = 0; i < 5; i++) {
         float x = cx + (i - 2) * 64.0F * S + sin(t / 900.0 + i) * 6.0F * S;
         float drop = easeOut(clamp(sp * 1.4F - i * 0.14F));
         float y = -10.0F + (cy - 46.0F * S - rnd(i) * 34.0F * S + 10.0F) * drop + sin(t / 300.0 + i * 2) * 3.0F * S;
         line(g, x, -2.0F, x, y, 1.0F, a(PAL[1][2], 0.5F * vis));
         spider(g, x, y, (4.5F + rnd(i + 3) * 2.5F) * S, t + i * 97L, vis);
      }
   }

   static void spider(GuiGraphicsExtractor g, float x, float y, float r, long t, float vis) {
      int body = a(PAL[1][1], vis);
      float lw = Math.max(1.0F, r / 4.0F);

      for (int l = 0; l < 8; l++) {
         float side = l < 4 ? -1.0F : 1.0F;
         int k = l % 4;
         float wig = sin(t / 90.0 + l * 1.3) * 0.25F;
         double an = side < 0.0F ? Math.PI - (k - 1.5) * 0.45 + wig : (k - 1.5) * 0.45 + wig;
         float kx = x + cos(an) * r * 1.5F;
         float ky = y + sin(an) * r * 0.9F - r * 0.7F;
         line(g, x, y, kx, ky, lw, body);
         line(g, kx, ky, kx + side * r * 0.5F, ky + r * 1.3F, lw * 0.8F, body);
      }

      disc(g, x, y + r * 0.9F, r * 1.1F, a(0xFF2E2020, vis));
      disc(g, x, y, r * 0.75F, body);
      glow(g, x, y - r * 0.2F, r * 1.4F, PAL[1][0], (int)(90.0F * vis));
      g.fill((int)(x - r * 0.45F), (int)(y - r * 0.3F), (int)(x - r * 0.45F) + 1, (int)(y - r * 0.3F) + 1, a(PAL[1][0], vis));
      g.fill((int)(x + r * 0.35F), (int)(y - r * 0.3F), (int)(x + r * 0.35F) + 1, (int)(y - r * 0.3F) + 1, a(PAL[1][0], vis));
   }

   private static void sven(GuiGraphicsExtractor g, int w, int h, long t, float cx, float cy, float gy, float sp, float k1, int kn, float vis, float S) {
      float rise = easeOut(clamp(sp * 1.3F));
      float mx = w * 0.8F;
      float my = h * 0.2F + (1.0F - rise) * 50.0F * S;
      glow(g, mx, my, 46.0F * S, 0xFFDDE8FF, (int)(130.0F * vis * rise));
      disc(g, mx, my, 17.0F * S, a(0xFFF2F4FF, vis * rise));
      disc(g, mx - 5.0F * S, my - 4.0F * S, 3.5F * S, a(0xFFC8D0E0, vis * rise));
      disc(g, mx + 6.0F * S, my + 3.0F * S, 2.5F * S, a(0xFFC8D0E0, vis * rise));
      disc(g, mx - 1.0F * S, my + 7.0F * S, 2.0F * S, a(0xFFC8D0E0, vis * rise));

      for (int i = 0; i < 3; i++) {
         float u = (t / 1100.0F + i / 3.0F) % 1.0F;
         ring(g, mx, my, (20.0F + u * 90.0F) * S, (20.0F + u * 90.0F) * S, 1.5F * S, a(0xFFDDE8FF, 0.35F * (1.0F - u) * vis * rise));
      }

      for (int i = 0; i < 8; i++) {
         float side = i % 2 == 0 ? -1.0F : 1.0F;
         float ex = cx + side * (90.0F + i / 2 * 28.0F + rnd(i + 200) * 14.0F) * S;
         float ey = gy - (8.0F + rnd(i + 210) * 30.0F) * S;
         long per = 1400L + i * 170L;
         boolean open = (t + i * 313L) % per > 160L && sp * 1.6F > i * 0.15F;
         if (open) {
            glow(g, ex, ey, 6.0F * S, 0xFFFFE070, (int)(110.0F * vis));
            int s = Math.max(1, (int)(1.6F * S));
            g.fill((int)(ex - 3.0F * S), (int)ey, (int)(ex - 3.0F * S) + s, (int)ey + s, a(0xFFFFF0A0, vis));
            g.fill((int)(ex + 2.0F * S), (int)ey, (int)(ex + 2.0F * S) + s, (int)ey + s, a(0xFFFFF0A0, vis));
         }
      }

      if (k1 > 0.0F) {
         claws(g, cx, cy, 70.0F * S, kn % 2 == 0 ? 1.0F : -1.0F, 1.0F - k1, k1 * vis, S);
      }
   }

   /** Drei Krallenspuren, u = Fortschritt 0..1, al = Deckkraft. */
   private static void claws(GuiGraphicsExtractor g, float cx, float cy, float len, float dir, float u, float al, float S) {
      float p = clamp(u * 4.0F);

      for (int s = 0; s < 3; s++) {
         float o = (s - 1) * 11.0F * S;
         float x0 = cx - len * dir + o;
         float y0 = cy - len * 0.8F;
         float x1 = cx + len * dir + o;
         float y1 = cy + len * 0.7F;
         float ex = x0 + (x1 - x0) * p;
         float ey = y0 + (y1 - y0) * p;
         line(g, x0, y0, ex, ey, 6.0F * S, a(PAL[2][1], 0.45F * al));
         line(g, x0, y0, ex, ey, 2.2F * S, a(mix(-1, PAL[2][1], u), al));
      }
   }

   private static void voidg(GuiGraphicsExtractor g, int w, int h, long t, float cx, float cy, float gy, float sp, float k1, float vis, float S) {
      float op = easeOut(clamp(sp * 1.3F));
      float rx = cx;
      float ry = cy - 74.0F * S;
      float H = 110.0F * S * op;
      float W = 13.0F * S * op * (1.0F + 0.15F * sin(t / 90.0));
      glow2(g, rx, ry, 48.0F * S * op, H * 0.7F, PAL[3][0], (int)(160.0F * vis));
      int m = 14;
      float[] pts = new float[m * 4];

      for (int i = 0; i < m; i++) {
         float f = (float)i / (m - 1);
         float y = ry - H / 2.0F + H * f;
         float prof = sin(f * Math.PI);
         float jag = (rnd(i + (int)(t / 120L) * 17) - 0.5F) * 4.0F * S * prof;
         pts[i * 2] = rx + W * prof + jag;
         pts[i * 2 + 1] = y;
         pts[(m * 2 - 1 - i) * 2] = rx - W * prof - jag;
         pts[(m * 2 - 1 - i) * 2 + 1] = y;
      }

      if (H > 2.0F) {
         poly(g, a(PAL[3][0], 0.9F * vis), pts);

         for (int i = 0; i < pts.length; i += 2) {
            pts[i] = rx + (pts[i] - rx) * 0.7F;
         }

         poly(g, a(PAL[3][1], vis), pts);
      }

      for (int i = 0; i < 36; i++) {
         float u = (t / 1700.0F * (0.7F + rnd(i + 300) * 0.6F) + rnd(i + 310)) % 1.0F;
         double an = rnd(i + 320) * Math.PI * 2 + u * 5.0F;
         float R = (1.0F - u) * 130.0F * S * op;
         float px = rx + cos(an) * R;
         float py = ry + sin(an) * R * 0.6F;
         int c = i % 3 == 0 ? PAL[3][2] : PAL[3][0];
         int s = Math.max(1, (int)(2.0F * S));
         g.fill((int)px, (int)py, (int)px + s, (int)py + s, a(c, vis * (0.3F + 0.7F * u)));
      }

      for (int i = 0; i < 4; i++) {
         float bx = cx + (i < 2 ? -1 : 1) * (i % 2 == 0 ? 95.0F : 155.0F) * S;
         float on = clamp(sp * 2.0F - i * 0.2F);
         if (on <= 0.0F) {
            continue;
         }

         float pulse = 0.6F + 0.4F * sin(t / 160.0 + i);
         int bw = Math.max(1, (int)(3.0F * S));
         g.fillGradient((int)bx - bw, 0, (int)bx + bw, (int)gy, a(PAL[3][0], 0.0F), a(PAL[3][0], 0.55F * pulse * on * vis));
         g.fillGradient((int)bx - 1, 0, (int)bx + 1, (int)gy, a(-1, 0.0F), a(-1, 0.7F * on * vis));
         glow(g, bx, gy, 12.0F * S, PAL[3][0], (int)(150.0F * on * vis));
      }

      glitch(g, w, h, t, k1, vis, S);
   }

   private static void glitch(GuiGraphicsExtractor g, int w, int h, long t, float k1, float vis, float S) {
      if (k1 > 0.25F) {
         int fr = (int)(t / 40L);

         for (int i = 0; i < 6; i++) {
            float y = rnd(fr * 7 + i) * h;
            float bh = (2.0F + rnd(fr * 7 + i + 3) * 6.0F) * S;
            float off = (rnd(fr * 7 + i + 5) - 0.5F) * 30.0F * S;
            g.fill((int)off, (int)y, (int)(w + off), (int)(y + bh), a(i % 2 == 0 ? PAL[3][0] : PAL[3][2], 0.22F * k1 * vis));
         }
      }
   }

   private static void inferno(GuiGraphicsExtractor g, int w, long t, float cx, float gy, float sp, float k1, int kn, float vis, float S) {
      float gr = easeOut(clamp(sp * 1.4F));

      for (int c = 0; c < 8; c++) {
         float side = c % 2 == 0 ? -1.0F : 1.0F;
         float L = (60.0F + rnd(c + 400) * 110.0F) * S * gr;
         float x = cx;
         float y = gy;
         int seg = 7;

         for (int s = 1; s <= seg; s++) {
            float f = (float)s / seg;
            float nx = cx + side * L * f;
            float ny = gy + (rnd(c * 19 + s) - 0.5F) * 10.0F * S + (c / 2 - 1.5F) * 4.0F * S * f;
            line(g, x, y, nx, ny, 4.0F * S, a(PAL[4][0], 0.35F * vis));
            line(g, x, y, nx, ny, 1.4F * S, a(PAL[4][1], vis * (0.7F + 0.3F * sin(t / 120.0 + c + s))));
            x = nx;
            y = ny;
         }
      }

      if (k1 > 0.0F) {
         float px = cx + (rnd(kn * 13 + 7) - 0.5F) * 260.0F * S;
         pillar(g, px, gy, 100.0F * S * easeOut(Math.min(1.0F, (1.0F - k1) * 3.0F + 0.2F)), k1 * vis, t, S);
      }

      for (int i = 0; i < 46; i++) {
         float u = (t / 1300.0F * (0.5F + rnd(i + 450) * 0.8F) + rnd(i + 460)) % 1.0F;
         float x = cx + (rnd(i + 470) - 0.5F) * w * 0.9F + sin(t / 300.0 + i) * 8.0F * S * u;
         float y = gy - u * 150.0F * S;
         int c = u < 0.4F ? PAL[4][1] : PAL[4][0];
         int s = Math.max(1, (int)(1.6F * S));
         g.fill((int)x, (int)y, (int)x + s, (int)y + s, a(c, vis * (1.0F - u)));
      }

      glow2(g, cx, gy, 170.0F * S, 26.0F * S, PAL[4][0], (int)(90.0F * vis * gr));
   }

   static void pillar(GuiGraphicsExtractor g, float x, float gy, float hgt, float al, long t, float S) {
      glow2(g, x, gy - hgt * 0.5F, 22.0F * S, hgt * 0.6F, PAL[4][0], (int)(170.0F * al));

      for (int i = 0; i < 14; i++) {
         float f = i / 14.0F;
         float y = gy - hgt * f;
         float r = (9.0F - 6.0F * f) * S * (0.8F + 0.3F * sin(t / 50.0 + i * 1.7));
         float dx = sin(t / 80.0 + i) * 3.0F * S * f;
         int c = mix(PAL[4][1], PAL[4][2], f);
         disc(g, x + dx, y, r, a(c, al * (1.0F - f * 0.6F)));
      }

      disc(g, x, gy - 4.0F * S, 5.0F * S, a(0xFFFFF4C0, al));
   }

   private static void bloodRain(GuiGraphicsExtractor g, int w, int h, long t, float k1, float vis, float S) {
      for (int i = 0; i < 60; i++) {
         float u = (t / 700.0F * (0.8F + rnd(i + 500) * 0.6F) + rnd(i + 510)) % 1.0F;
         float x = rnd(i + 520) * w;
         float y = u * (h + 20) - 10.0F;
         line(g, x, y, x - 1.0F * S, y + 7.0F * S, 1.0F, a(PAL[5][0], 0.45F * vis));
      }

      float beat = (float)Math.pow(Math.max(0.0, Math.sin(t / 1000.0 * Math.PI * 2.0 * 1.3)), 10.0);
      float pv = Math.max(beat * 0.7F, k1) * vis;
      if (pv > 0.02F) {
         int bh = (int)(h * 0.22F);
         g.fillGradient(0, 0, w, bh, a(PAL[5][1], 0.75F * pv), a(PAL[5][1], 0.0F));
         g.fillGradient(0, h - bh, w, h, a(PAL[5][1], 0.0F), a(PAL[5][1], 0.75F * pv));

         for (int i = 0; i < 10; i++) {
            int x = (int)(w * 0.12F * (1.0F - i / 10.0F));
            g.fill(x, 0, x + 1 + (int)(w * 0.012F), h, a(PAL[5][1], 0.08F * pv));
            g.fill(w - x - 1 - (int)(w * 0.012F), 0, w - x, h, a(PAL[5][1], 0.08F * pv));
         }
      }

   }

   private static void rift(GuiGraphicsExtractor g, int w, int h, long t, float cx, float cy, float sp, float k1, float vis, float S) {
      bloodRain(g, w, h, t, k1, vis, S);
      float op = easeOut(clamp(sp * 1.5F));

      for (int i = 0; i < 7; i++) {
         double an = i * Math.PI * 2 / 7 + t / 900.0;
         float z = sin(an);
         float ox = cx + cos(an) * 80.0F * S * op;
         float oy = cy - 14.0F * S + z * 18.0F * S * op;
         float r = (3.0F + z * 1.2F) * S;
         glow(g, ox, oy, r * 3.0F, PAL[5][0], (int)(120.0F * vis * op));
         disc(g, ox, oy, r, a(PAL[5][0], vis * op));
         g.fill((int)(ox - r * 0.4F), (int)(oy - r * 0.4F), (int)(ox - r * 0.4F) + 1, (int)(oy - r * 0.4F) + 1, a(-1, vis * op));
      }

      for (int i = 0; i < 6; i++) {
         float u = (t / 3400.0F * (0.7F + rnd(i + 540) * 0.5F) + rnd(i + 550)) % 1.0F;
         float bx = -0.1F * w + u * w * 1.2F;
         float by = h * (0.12F + rnd(i + 560) * 0.25F) + sin(t / 260.0 + i) * 6.0F * S;
         bat(g, i % 2 == 0 ? bx : w - bx, by, (3.0F + rnd(i + 570) * 2.0F) * S, t + i * 77L, vis);
      }
   }

   private static void bat(GuiGraphicsExtractor g, float x, float y, float r, long t, float vis) {
      float flap = sin(t / 55.0) * r * 0.9F;
      int c = a(0xFF140608, vis);
      line(g, x, y, x - r * 2.0F, y - flap, Math.max(1.0F, r * 0.5F), c);
      line(g, x, y, x + r * 2.0F, y - flap, Math.max(1.0F, r * 0.5F), c);
      disc(g, x, y, r * 0.6F, c);
      g.fill((int)x, (int)y, (int)x + 1, (int)y + 1, a(PAL[5][0], vis));
   }

   // ---------------------------------------------------------------- Aufdecken

   static void reveal(GuiGraphicsExtractor g, boolean stage, int kind, boolean gold, int w, int h, long t, float cx, float cy, long rv) {
      if (rv < 0L || rv > 2000L) {
         return;
      }

      float S = h / 240.0F;
      float u = rv / 2000.0F;
      float k = 1.0F - u;
      float ts = rv / 1000.0F;
      int c0 = PAL[kind][0];
      switch (kind) {
         case 0 -> {
            ring(g, cx, cy, easeOut(u) * w * 0.6F, easeOut(u) * w * 0.18F, 3.0F * S, a(c0, k));
            splash(g, cx, cy, ts, 40, c0, PAL[0][1], k, S, 0);
         }
         case 1 -> {
            float L = easeOut(Math.min(1.0F, u * 3.0F)) * w * 0.75F;
            int n = 16;

            for (int i = 0; i < n; i++) {
               double an = i * Math.PI * 2 / n;
               line(g, cx, cy, cx + cos(an) * L, cy + sin(an) * L * 0.75F, 1.2F, a(PAL[1][2], 0.7F * k));
            }

            for (int r = 1; r <= 6; r++) {
               float R = L * r / 6.5F;
               ring(g, cx, cy, R, R * 0.75F, 1.0F, a(PAL[1][2], 0.5F * k));
            }

            for (int i = 0; i < 14 && !stage; i++) {
               double an = rnd(i + 600) * Math.PI * 2;
               float d = easeOut(u) * (90.0F + rnd(i + 610) * 160.0F) * S;
               spider(g, cx + cos(an) * d, cy + sin(an) * d * 0.7F, 2.6F * S, t + i * 41L, k);
            }
         }
         case 2 -> {
            for (int s = 0; s < 3; s++) {
               float p = clamp(rv / 200.0F - s * 0.25F);
               float o = (s - 1) * 34.0F * S;
               float x0 = w * 0.2F + o;
               float x1 = w * 0.8F + o;
               float ex = x0 + (x1 - x0) * p;
               float ey = -10.0F + (h + 20) * p;
               line(g, x0, -10.0F, ex, ey, 12.0F * S, a(PAL[2][1], 0.5F * k));
               line(g, x0, -10.0F, ex, ey, 4.0F * S, a(mix(-1, PAL[2][1], u * 1.5F), k));
            }

            float R = easeOut(u) * w * 0.55F;
            ring(g, cx, cy, R, R * 0.5F, 2.5F * S, a(-1, 0.6F * k));
         }
         case 3 -> {
            if (rv < 320L) {
               float R = (1.0F - rv / 320.0F) * w * 0.5F;
               ring(g, cx, cy, R, R * 0.6F, 3.0F * S, a(c0, 0.9F));
            } else {
               float v = (rv - 320L) / 1680.0F;
               float R = easeOut(v) * w * 0.6F;
               ring(g, cx, cy, R, R * 0.6F, 4.0F * S, a(c0, 1.0F - v));
               ring(g, cx, cy, R * 0.8F, R * 0.48F, 2.0F * S, a(PAL[3][2], 1.0F - v));
               int bw = (int)(26.0F * S * (1.0F - v));
               g.fillGradient((int)cx - bw, 0, (int)cx + bw, (int)cy, a(c0, 0.0F), a(c0, 0.6F * (1.0F - v)));

               for (int i = 0; i < 24; i++) {
                  double an = rnd(i + 650) * Math.PI * 2;
                  float d = easeOut(v) * (80.0F + rnd(i + 660) * 200.0F) * S;
                  int s = Math.max(1, (int)(2.5F * S));
                  float px = cx + cos(an) * d;
                  float py = cy + sin(an) * d * 0.6F;
                  g.fill((int)px, (int)py, (int)px + s, (int)py + s, a(i % 2 == 0 ? c0 : PAL[3][2], 1.0F - v));
               }
            }
         }
         case 4 -> {
            float R = easeOut(u) * w * 0.5F;

            for (int i = 0; i < 30; i++) {
               double an = i * Math.PI * 2 / 30;
               float fl = (16.0F + 8.0F * sin(t / 60.0 + i)) * S * k;
               float x0 = cx + cos(an) * R;
               float y0 = cy + sin(an) * R * 0.55F;
               float x1 = cx + cos(an) * (R + fl);
               float y1 = cy + sin(an) * (R + fl) * 0.55F - fl * 0.4F;
               line(g, x0, y0, x1, y1, 5.0F * S * k, a(PAL[4][0], k));
               line(g, x0, y0, (x0 + x1) / 2.0F, (y0 + y1) / 2.0F, 2.0F * S * k, a(PAL[4][1], k));
            }

            splash(g, cx, cy, ts, 30, PAL[4][1], PAL[4][0], k, S, 1);
         }
         default -> {
            splash(g, cx, cy, ts, 44, c0, PAL[5][1], k, S, 2);
            float bite = clamp(1.0F - rv / 900.0F);
            if (bite > 0.0F) {
               for (int f = -1; f <= 1; f += 2) {
                  float fx = cx + f * 9.0F * S;
                  float fy = cy - 40.0F * S;
                  poly(g, a(-1, bite), fx - 3.0F * S, fy, fx + 3.0F * S, fy, fx, fy + 11.0F * S);
                  line(g, fx, fy + 11.0F * S, fx, fy + 11.0F * S + (1.0F - bite) * 22.0F * S, 2.0F * S, a(c0, bite));
                  disc(g, fx, fy + 11.0F * S + (1.0F - bite) * 22.0F * S, 2.2F * S, a(c0, bite));
               }
            }
         }
      }

      if (gold) {
         float R = easeOut(u) * w * 0.45F;
         ring(g, cx, cy, R, R * 0.45F, 2.0F * S, a(0xFFFFD040, k));

         for (int i = 0; i < 12; i++) {
            double an = i * Math.PI / 6 + u * 2.0F;
            star(g, cx + cos(an) * R, cy + sin(an) * R * 0.45F, 3.0F * S, a(0xFFFFF0A0, k));
         }
      }
   }

   // ---------------------------------------------------------------- Hero-Finale (hinter dem Item, solange es steht)

   static void hero(GuiGraphicsExtractor g, int kind, boolean gold, int w, int h, long t, float cx, float cy, float S, long age, float fade) {
      float in = easeOut(clamp(age / 700.0F)) * fade;
      if (in < 0.02F) {
         return;
      }

      float U = h / 240.0F;
      int c0 = PAL[kind][0];
      switch (kind) {
         case 0 -> {
            glow2(g, cx, cy, S * 1.3F, S * 1.1F, c0, (int)(110.0F * in));

            for (int i = 0; i < 9; i++) {
               float x = cx + (i - 4) * S * 0.16F;
               float len = (0.25F + 0.3F * rnd(i + 900)) * S * (0.6F + 0.4F * sin(t / 500.0 + i));
               float y = cy + S * 0.34F;
               line(g, x, y, x, y + len, 3.0F * U, a(c0, 0.8F * in));
               disc(g, x, y + len, 2.6F * U, a(c0, in));
               g.fill((int)(x - 0.8F * U), (int)(y + len - 1.0F * U), (int)(x - 0.8F * U) + 1, (int)(y + len - 1.0F * U) + 1, a(-1, in));
            }

            for (int i = 0; i < 6; i++) {
               float u = (t / 2200.0F + i / 6.0F) % 1.0F;
               float x = cx + sin(t / 700.0 + i * 2) * S * 0.6F;
               float y = cy + S * 0.3F - u * S * 1.4F;
               skull(g, x, y, (3.0F + 2.0F * u) * U, a(PAL[0][0], 0.5F * in * (1.0F - u)));
            }
         }
         case 1 -> {
            float[][] corners = {{0, 0}, {w, 0}, {0, h}, {w, h}, {w / 2.0F, 0}};

            for (int i = 0; i < corners.length; i++) {
               float tx = cx + (corners[i][0] - cx) * 0.12F;
               float ty = cy + (corners[i][1] - cy) * 0.12F;
               line(g, corners[i][0], corners[i][1], tx, ty, 1.2F, a(PAL[1][2], 0.45F * in));
               float u = (t / 1600.0F + i * 0.21F) % 1.0F;
               spider(g, corners[i][0] + (tx - corners[i][0]) * u, corners[i][1] + (ty - corners[i][1]) * u, 3.2F * U, t + i * 50L, in);
            }

            for (int r = 1; r <= 3; r++) {
               ring(g, cx, cy, S * (0.5F + r * 0.22F), S * (0.5F + r * 0.22F), 1.0F, a(PAL[1][2], 0.25F * in));
            }

            glow(g, cx, cy, S, PAL[1][0], (int)(80.0F * in));
         }
         case 2 -> {
            float mr = S * 0.95F;
            glow(g, cx, cy, mr * 1.5F, 0xFFDDE8FF, (int)(150.0F * in));
            disc(g, cx, cy, mr, a(0xFFE8EEFF, 0.28F * in));
            ring(g, cx, cy, mr, mr, 2.0F * U, a(-1, 0.6F * in));

            for (int i = 0; i < 3; i++) {
               float u = (t / 1300.0F + i / 3.0F) % 1.0F;
               ring(g, cx, cy, mr * (1.0F + u * 1.2F), mr * (1.0F + u * 1.2F), 1.5F * U, a(0xFFDDE8FF, 0.5F * (1.0F - u) * in));
            }

            float sc = clamp((age - 200L) / 300.0F);
            if (sc > 0.0F) {
               claws(g, cx, cy, S * 1.2F, 1.0F, sc, 0.55F * in, U);
            }
         }
         case 3 -> {
            float R = S * 1.05F;
            float spin = t / 900.0F;

            for (int k = 0; k < 3; k++) {
               float rr = R * (1.0F - k * 0.18F);
               ring(g, cx, cy, rr, rr * 0.38F, (3.0F - k) * U, a(k == 1 ? PAL[3][2] : c0, (0.75F - k * 0.15F) * in));
            }

            glow2(g, cx, cy, R * 1.1F, R * 0.5F, PAL[3][1], (int)(200.0F * in));

            for (int i = 0; i < 40; i++) {
               double an = rnd(i + 950) * Math.PI * 2 + spin * (0.6 + rnd(i + 960));
               float d = R * (0.4F + 0.7F * rnd(i + 970));
               int s = Math.max(1, (int)(2.0F * U));
               float px = cx + cos(an) * d;
               float py = cy + sin(an) * d * 0.38F;
               g.fill((int)px, (int)py, (int)px + s, (int)py + s, a(i % 3 == 0 ? PAL[3][2] : c0, in * (0.5F + 0.5F * sin(t / 120.0 + i))));
            }
         }
         case 4 -> {
            for (int i = 0; i < 64; i++) {
               float u = (t / 1400.0F + rnd(i + 980)) % 1.0F;
               double an = i * 0.7 + t / 260.0;
               float r = S * (0.35F + 0.55F * u);
               float px = cx + cos(an) * r;
               float py = cy + S * 0.4F - u * S * 1.6F + sin(an) * r * 0.25F;
               float rr = (3.5F - 2.5F * u) * U;
               disc(g, px, py, rr, a(mix(PAL[4][1], PAL[4][2], u), in * (1.0F - u)));
            }

            glow2(g, cx, cy, S * 1.2F, S * 1.3F, PAL[4][0], (int)(130.0F * in));
         }
         default -> {
            float mr = S * 0.9F;
            glow(g, cx, cy, mr * 1.6F, PAL[5][0], (int)(140.0F * in));
            disc(g, cx, cy, mr, a(PAL[5][1], 0.55F * in));
            ring(g, cx, cy, mr, mr, 2.0F * U, a(PAL[5][0], 0.8F * in));
            float beat = (float)Math.pow(Math.max(0.0, Math.sin(t / 1000.0 * Math.PI * 2.0 * 1.2)), 8.0);
            ring(g, cx, cy, mr * (1.0F + 0.25F * beat), mr * (1.0F + 0.25F * beat), 3.0F * U, a(PAL[5][0], beat * in));

            for (int i = 0; i < 8; i++) {
               double an = i * Math.PI / 4 + t / 1100.0;
               float px = cx + cos(an) * S * 1.15F;
               float py = cy + sin(an) * S * 0.45F;
               glow(g, px, py, 7.0F * U, PAL[5][0], (int)(150.0F * in));
               disc(g, px, py, 2.4F * U, a(PAL[5][0], in));
            }
         }
      }

      if (gold) {
         for (int i = 0; i < 24; i++) {
            float u = (t / 1800.0F + rnd(i + 990)) % 1.0F;
            float px = cx + (rnd(i + 991) - 0.5F) * S * 2.6F;
            float py = cy - S * 1.2F + u * S * 2.4F;
            star(g, px, py, 1.5F + 1.5F * sin(t / 90.0 + i), a(0xFFFFD040, in * (1.0F - u)));
         }
      }
   }

   private static void skull(GuiGraphicsExtractor g, float x, float y, float r, int c) {
      disc(g, x, y, r, c);
      g.fill((int)(x - r * 0.6F), (int)(y + r * 0.6F), (int)(x + r * 0.6F), (int)(y + r * 1.1F), c);
      int e = c & 0xFF000000 | 0x101010;
      g.fill((int)(x - r * 0.55F), (int)(y - r * 0.1F), (int)(x - r * 0.15F), (int)(y + r * 0.3F), e);
      g.fill((int)(x + r * 0.15F), (int)(y - r * 0.1F), (int)(x + r * 0.55F), (int)(y + r * 0.3F), e);
   }

   /** Ballistische Spritzer (Schleim, Glut, Blut). */
   private static void splash(GuiGraphicsExtractor g, float cx, float cy, float ts, int n, int c0, int c1, float k, float S, int seed) {
      for (int i = 0; i < n; i++) {
         int q = i + seed * 1000 + 700;
         double an = rnd(q) * Math.PI * 2;
         float v = (90.0F + rnd(q + 1) * 170.0F) * S;
         float x = cx + cos(an) * v * ts;
         float y = cy + sin(an) * v * ts * 0.75F - 40.0F * S * ts + 170.0F * S * ts * ts;
         float r = (1.8F + rnd(q + 2) * 3.4F) * S;
         disc(g, x, y, r, a(i % 3 == 0 ? c1 : c0, k));
         g.fill((int)(x - r * 0.4F), (int)(y - r * 0.4F), (int)(x - r * 0.4F) + 1, (int)(y - r * 0.4F) + 1, a(-1, 0.8F * k));
      }
   }
}
