package net.skynet.qol;

/** Pixel-Zeichnen der Status-Kapseln ohne Minecraft-Abhängigkeit (die Vorschau nutzt denselben Code). */
public final class BarArt {
   public interface Px {
      void fill(int x0, int y0, int x1, int y1, int c);
   }

   public static final int H = 9;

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

   /** Schlanker Balken im SkyNet-Panel-Stil: dunkle Spur mit farbigem Rand, Füllung a (dahinter b) mit Lichtkante. */
   public static void bar(Px p, int x, int y, int w, float a, int[] ca, float b, int[] cb) {
      int h = H;
      int r = 4;
      rrect(p, x, y + 1, w, h, r, 0x50000000);
      rrect(p, x, y, w, h, r, 0xF01A1240, 0xF00E0A2A);
      int iw = w - 2;
      int fa = Math.round(iw * Math.max(0.0F, Math.min(1.0F, a)));
      int fb = Math.round(iw * Math.max(0.0F, Math.min(1.0F - Math.min(1.0F, a), b)));
      int fw = fa + fb;
      if (fb > 0) {
         rrect(p, x + 1, y + 1, fw, h - 2, r - 1, cb[0], cb[1], cb[2]);
      }
      if (fa > 0) {
         rrect(p, x + 1, y + 1, fa, h - 2, r - 1, ca[0], ca[1], ca[2]);
      }
      if (fw > 5) {
         p.fill(x + 3, y + 1, x + fw - 1, y + 2, alpha(0xFFFFFFFF, 0x50));
      }
      ring(p, x, y, w, h, r, alpha(ca[1], 0xB0));
   }

   /** 1-px-Rand eines abgerundeten Rechtecks. */
   public static void ring(Px p, int x, int y, int w, int h, int r, int c) {
      r = Math.min(r, Math.min(w, h) / 2);
      for (int i = 0; i < h; i++) {
         int in = inset(i, h, r);
         if (i == 0 || i == h - 1) {
            p.fill(x + in, y + i, x + w - in, y + i + 1, c);
            continue;
         }
         int up = inset(i - 1, h, r);
         int dn = inset(i + 1, h, r);
         int l = Math.max(1, Math.max(up, dn) - in);
         p.fill(x + in, y + i, x + in + l, y + i + 1, c);
         p.fill(x + w - in - l, y + i, x + w - in, y + i + 1, c);
      }
   }

   public static final int HEART_ICON = 0;
   public static final int MANA_ICON = 1;
   public static final int SHIELD_ICON = 2;

   private static final String[] SHIELD = {
      ".ooooooo.",
      "oLRRRRRRo",
      "oLRRRRRRo",
      "oRRRRRRRo",
      "oRRRRRRRo",
      ".oRRRRRo.",
      "..oRRRo..",
      "...ooo...",
   };

   /** 9×8/9 Pixel-Icon. */
   public static void icon(Px p, int kind, int x, int y, int[] pal) {
      sprite(p, kind == HEART_ICON ? HEART : kind == MANA_ICON ? QUILL : SHIELD, x, y, pal);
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
