package net.skynet.qol;

/** Pixel-Zeichnen der Status-Kapseln ohne Minecraft-Abhängigkeit (die Vorschau nutzt denselben Code). */
public final class BarArt {
   public interface Px {
      void fill(int x0, int y0, int x1, int y1, int c);
   }

   public static final int H = 13;

   public static final int[] RED = {0xFFFF8A96, 0xFFF0283F, 0xFF9E0C24};
   public static final int[] GOLD = {0xFFFFF0A0, 0xFFFFC21A, 0xFFC27400};
   public static final int[] GREEN = {0xFFB4FFC8, 0xFF2ED65E, 0xFF0F7A32};
   public static final int[] BLUE = {0xFFA8DCFF, 0xFF2F7BFF, 0xFF1A3AB8};
   public static final int[] TEAL = {0xFFB0FFF2, 0xFF1FD9C0, 0xFF0A8C7E};

   private static final String[] HEART = {
      ".ooo.ooo.",
      "oLWLoRRRo",
      "oWLRRRRRo",
      "oRRRRRRRo",
      ".oRRRRRo.",
      "..oRRRo..",
      "...oRo...",
      "....o....",
   };
   private static final String[] QUILL = {
      ".....ooo.",
      "....oCCCo",
      "...oCCBBo",
      "..oCCBBo.",
      "..oCBBPo.",
      "..oBPPo..",
      ".oNoo....",
      "oNo......",
      "W........",
   };

   private BarArt() {
   }

   public static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = 0;
      for (int s = 0; s < 32; s += 8) {
         int ca = a >>> s & 0xFF;
         int cb = b >>> s & 0xFF;
         r |= ((int)(ca + (cb - ca) * t + 0.5F) & 0xFF) << s;
      }
      return r;
   }

   public static int alpha(int c, int a) {
      return c & 0xFFFFFF | Math.max(0, Math.min(255, a)) << 24;
   }

   private static int inset(int i, int h, int r) {
      if (r <= 0) {
         return 0;
      }
      double dy = i < r ? r - (i + 0.5) : (i >= h - r ? i + 0.5 - (h - r) : 0.0);
      return dy <= 0.0 ? 0 : (int)Math.round(r - Math.sqrt(Math.max(0.0, r * r - dy * dy)));
   }

   /** Abgerundetes Rechteck mit Verlauf über 2 oder 3 Farben (von oben nach unten). */
   public static void rrect(Px p, int x, int y, int w, int h, int r, int... cols) {
      if (w <= 0 || h <= 0) {
         return;
      }
      r = Math.min(r, Math.min(w, h) / 2);
      for (int i = 0; i < h; i++) {
         float t = h == 1 ? 0.0F : (float)i / (h - 1);
         int c;
         if (cols.length == 1) {
            c = cols[0];
         } else if (cols.length == 2) {
            c = mix(cols[0], cols[1], t);
         } else {
            c = t < 0.5F ? mix(cols[0], cols[1], t * 2.0F) : mix(cols[1], cols[2], (t - 0.5F) * 2.0F);
         }
         int in = inset(i, h, r);
         if (w - 2 * in > 0) {
            p.fill(x + in, y + i, x + w - in, y + i + 1, c);
         }
      }
   }

   /**
    * Kristall-Kapsel: Glow, metallische lila Fassung, Glasröhre, Flüssigkeit in 3-Ton-Verlauf (a, dahinter b),
    * Glanz, Lichtkante am Füllstand, schräger Schimmer und Funkeln.
    */
   public static void capsule(Px p, int x, int y, int w, float a, int[] ca, float b, int[] cb, long now) {
      int h = H;
      int r = h / 2;
      float pulse = 0.5F + 0.5F * (float)Math.sin(now / 700.0);
      // Glow und Schatten
      rrect(p, x - 3, y - 3, w + 6, h + 6, r + 3, alpha(0xFF9B5CFF, (int)(0x18 + 0x18 * pulse)));
      rrect(p, x - 2, y - 2, w + 4, h + 4, r + 2, alpha(0xFFB07CFF, (int)(0x30 + 0x28 * pulse)));
      rrect(p, x - 1, y + 2, w + 2, h, r, 0x60000000);
      // Fassung: helles Metall oben, dunkel unten
      rrect(p, x - 1, y - 1, w + 2, h + 2, r + 1, 0xFFE6D2FF, 0xFF8A5CF0, 0xFF3A1D8C);
      rrect(p, x, y, w, h, r, 0xFF140A30);
      // Glasröhre
      rrect(p, x + 1, y + 1, w - 2, h - 2, r - 1, 0xFF05030E, 0xFF120B2C, 0xFF24174E);
      int iw = w - 2;
      int fa = Math.round(iw * Math.max(0.0F, Math.min(1.0F, a)));
      int fb = Math.round(iw * Math.max(0.0F, Math.min(1.0F - Math.min(1.0F, a), b)));
      int fw = fa + fb;
      if (fb > 0) {
         rrect(p, x + 1, y + 1, fw, h - 2, r - 1, cb);
      }
      if (fa > 0) {
         rrect(p, x + 1, y + 1, fa, h - 2, r - 1, ca);
      }
      if (fw > 2) {
         // Glanz auf der Flüssigkeit
         rrect(p, x + 2, y + 2, fw - 2, 4, 2, alpha(0xFFFFFFFF, 0xA0), alpha(0xFFFFFFFF, 0x10));
         // Reflex unten
         if (fw > 8) {
            p.fill(x + 5, y + h - 3, x + fw - 3, y + h - 2, alpha(0xFFFFFFFF, 0x38));
         }
         // Lichtkante am Füllstand
         if (fw < iw - 1) {
            int ex = x + 1 + fw;
            p.fill(ex - 1, y + 3, ex, y + h - 3, alpha(0xFFFFFFFF, 0xB0));
            p.fill(ex - 3, y + 3, ex - 1, y + h - 3, alpha(0xFFFFFFFF, 0x30));
         }
         // schräger Schimmer, alle 3 s
         long cyc = now % 3000L;
         int sx = x - 16 + (int)(cyc * (w + 32) / 1800L);
         for (int i = 1; i < h - 1; i++) {
            int off = sx + (h - i) / 2;
            int s0 = Math.max(x + 2, off);
            int s1 = Math.min(x + fw, off + 4);
            if (s1 > s0) {
               p.fill(s0, y + i, s1, y + i + 1, alpha(0xFFFFFFFF, 0x50));
            }
         }
      }
      // Glas über der ganzen Röhre
      rrect(p, x + 3, y + 1, w - 6, 2, 1, alpha(0xFFFFFFFF, 0x48), alpha(0xFFFFFFFF, 0x14));
      // Funkeln auf der Fassung
      int sa = (int)(0xFF * Math.max(0.0, Math.sin(now / 450.0)));
      if (sa > 20) {
         int fx = x + w - r - 3;
         p.fill(fx, y - 2, fx + 1, y + 1, alpha(0xFFFFFFFF, sa));
         p.fill(fx - 1, y - 1, fx + 2, y, alpha(0xFFFFFFFF, sa));
      }
   }

   /** Rundes Icon-Fach mit Kristallfassung, Mittelpunkt (cx, cy). */
   public static void badge(Px p, int cx, int cy, boolean heart, int[] pal, long now) {
      int s = 17;
      int bx = cx - s / 2;
      int by = cy - s / 2;
      float pulse = 0.5F + 0.5F * (float)Math.sin(now / 700.0);
      rrect(p, bx - 1, by - 1, s + 2, s + 2, 9, alpha(pal[1], (int)(0x28 + 0x28 * pulse)));
      rrect(p, bx, by + 1, s, s, 8, 0x60000000);
      rrect(p, bx, by, s, s, 8, 0xFFE6D2FF, 0xFF8A5CF0, 0xFF3A1D8C);
      rrect(p, bx + 1, by + 1, s - 2, s - 2, 7, 0xFF2A1A5C, 0xFF140C34, 0xFF080418);
      rrect(p, bx + 3, by + 3, s - 6, s - 6, 5, alpha(pal[1], 0x40), alpha(pal[1], 0x10));
      if (heart) {
         sprite(p, HEART, bx + 4, by + 5, pal);
      } else {
         sprite(p, QUILL, bx + 4, by + 4, pal);
      }
      rrect(p, bx + 4, by + 2, s - 8, 3, 2, alpha(0xFFFFFFFF, 0x60), alpha(0xFFFFFFFF, 0x08));
   }

   private static void sprite(Px p, String[] rows, int x, int y, int[] pal) {
      for (int j = 0; j < rows.length; j++) {
         float t = (float)j / (rows.length - 1);
         int main = t < 0.5F ? mix(pal[0], pal[1], t * 2.0F) : mix(pal[1], pal[2], (t - 0.5F) * 2.0F);
         for (int i = 0; i < rows[j].length(); i++) {
            int c = switch (rows[j].charAt(i)) {
               case 'o' -> 0xFF12061E;
               case 'R' -> main;
               case 'L' -> mix(pal[0], 0xFFFFFFFF, 0.3F);
               case 'W' -> 0xFFFFFFFF;
               case 'N' -> 0xFFFFD45A;
               case 'C' -> 0xFFB8FBFF;
               case 'B' -> 0xFF4A8CFF;
               case 'P' -> 0xFFA46CFF;
               default -> 0;
            };
            if (c != 0) {
               p.fill(x + i, y + j, x + i + 1, y + j + 1, c);
            }
         }
      }
   }
}
