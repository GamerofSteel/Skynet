package net.skynet.gui;

import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Theme {
   public static final int BG = -184088305;
   public static final int SIDE = -16118505;
   public static final int CARD = -15789022;
   public static final int CARD2 = -15393746;
   public static final int LINE = -14735552;
   public static final int LINE2 = -13945515;
   public static final int TEXT = -1446409;
   public static final int MUTE = -7892824;
   public static final int DIM = -10656384;
   public static final int GOLD = -18905;
   public static final int GOLD2 = -11410;
   public static final int UP = -13315175;
   public static final int DOWN = -303249;
   public static final int AQUA = -10696449;
   public static final int PURPLE = -5796870;
   public static final int INK = -16316145;
   public static final int FIELD = -16118246;
   public static final int ON_GOLD = -14412032;
   public static final int R = 5;
   private static final Map<String, Integer> RARITY = Map.of(
      "COMMON",
      -1446409,
      "UNCOMMON",
      -13315175,
      "RARE",
      -10715905,
      "EPIC",
      -5796870,
      "LEGENDARY",
      -18905,
      "MYTHIC",
      -37930,
      "DIVINE",
      -10696449,
      "SPECIAL",
      -303249,
      "VERY_SPECIAL",
      -303249,
      "SUPREME",
      -303249
   );

   private Theme() {
   }

   public static int rarity(String tier) {
      return tier == null ? -1446409 : RARITY.getOrDefault(tier, -1446409);
   }

   public static int sign(double v) {
      return Double.isNaN(v) ? -7892824 : (v >= 0.0 ? -13315175 : -303249);
   }

   public static int alpha(int c, int a) {
      return Math.max(0, Math.min(255, a)) << 24 | c & 16777215;
   }

   public static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int aa = a >>> 24;
      int ra = a >> 16 & 0xFF;
      int ga = a >> 8 & 0xFF;
      int ba = a & 0xFF;
      int ab = b >>> 24;
      int rb = b >> 16 & 0xFF;
      int gb = b >> 8 & 0xFF;
      int bb = b & 0xFF;
      return (int)(aa + (ab - aa) * t) << 24 | (int)(ra + (rb - ra) * t) << 16 | (int)(ga + (gb - ga) * t) << 8 | (int)(ba + (bb - ba) * t);
   }

   public static String fit(Font f, String s, int w) {
      if (s == null) {
         return "";
      }

      if (f.width(s) <= w) {
         return s;
      }

      while (!s.isEmpty() && f.width(s + "…") > w) {
         s = s.substring(0, s.length() - 1);
      }

      return s + "…";
   }

   private static int inset(int i, int h, int r) {
      int k = i < r ? i : (i >= h - r ? h - 1 - i : -1);
      if (k < 0) {
         return 0;
      }

      double d = r - k - 0.5;
      return (int)Math.round(r - Math.sqrt(Math.max(0.0, r * r - d * d)));
   }

   private static int clampR(int w, int h, int r) {
      return Math.max(0, Math.min(r, Math.min(w, h) / 2));
   }

   public static void rrect(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int top, int bottom) {
      if (w > 0 && h > 0) {
         r = clampR(w, h, r);

         for (int i = 0; i < r; i++) {
            int in = inset(i, h, r);
            Boxes.add(x + in, y + i, x + w - in, y + i + 1, mix(top, bottom, (float)i / Math.max(1, h - 1)));
            int j = h - 1 - i;
            Boxes.add(x + in, y + j, x + w - in, y + j + 1, mix(top, bottom, (float)j / Math.max(1, h - 1)));
         }

         if (h - 2 * r > 0) {
            if (top == bottom) {
               Boxes.add(x, y + r, x + w, y + h - r, top);
            } else {
               Boxes.add(x, y + r, x + w, y + h - r, mix(top, bottom, (float)r / h), mix(top, bottom, (float)(h - r) / h));
            }
         }
         Boxes.flush(g);
      }
   }

   public static void rrect(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int c) {
      rrect(g, x, y, w, h, r, c, c);
   }

   public static void ring(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int c) {
      if (w >= 3 && h >= 3) {
         r = clampR(w, h, r);
         int ri = Math.max(0, r - 1);
         int hi = h - 2;

         for (int i = 0; i < h; i++) {
            boolean mid = i > r && i < h - 1 - r;
            if (mid) {
               int end = h - 1 - r;
               Boxes.flush(g); // Ecken und Seiten getrennt: ein Element über den ganzen Rahmen läge über dem Inhalt
               Boxes.add(x, y + i, x + 1, y + end, c);
               Boxes.add(x + w - 1, y + i, x + w, y + end, c);
               Boxes.each(g);
               i = end - 1;
            } else {
               int a = x + inset(i, h, r);
               int b = x + w - inset(i, h, r);
               int ii = i - 1;
               if (ii >= 0 && ii < hi) {
                  int cIn = x + 1 + inset(ii, hi, ri);
                  int dIn = x + w - 1 - inset(ii, hi, ri);
                  if (cIn > a) {
                     Boxes.add(a, y + i, cIn, y + i + 1, c);
                  }

                  if (b > dIn) {
                     Boxes.add(dIn, y + i, b, y + i + 1, c);
                  }
               } else {
                  Boxes.add(a, y + i, b, y + i + 1, c);
               }
            }
         }
      } else {
         Boxes.add(x, y, x + w, y + h, c);
      }
      Boxes.flush(g);
   }

   public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int bg, int border) {
      int r = Math.min(4, h / 3);
      if (bg == border) {
         rrect(g, x, y, w, h, r, bg);
      } else {
         Boxes.hold();
         try {
            rrect(g, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), bg);
            ring(g, x, y, w, h, r, border);
         } finally {
            Boxes.release(g);
         }
      }
   }

   public static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int bg) {
      rrect(g, x, y, w, h, Math.min(4, h / 3), bg);
   }

   public static void pill(GuiGraphicsExtractor g, int x, int y, int w, int h, int bg, int border) {
      if (bg == border) {
         rrect(g, x, y, w, h, h / 2, bg);
      } else {
         Boxes.hold();
         try {
            rrect(g, x + 1, y + 1, w - 2, h - 2, h / 2 - 1, bg);
            ring(g, x, y, w, h, h / 2, border);
         } finally {
            Boxes.release(g);
         }
      }
   }

   public static void card(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      Boxes.hold();
      try {
         for (int k = 1; k <= 3; k++) {
            rrect(g, x + 2, y + 2 + k, w - 4, h, 5, alpha(-16777216, 40));
         }

      rrect(g, x + 1, y + 1, w - 2, h - 2, 4, -15393746, -15789022);
      ring(g, x, y, w, h, 5, -14735552);
      } finally {
         Boxes.release(g);
      }
   }

   public static int cardHead(GuiGraphicsExtractor g, Font f, int x, int y, String icon, int color, String title) {
      rrect(g, x, y, 14, 14, 3, alpha(color, 31));
      g.text(f, icon, x + 7 - f.width(icon) / 2, y + 3, color, false);
      g.text(f, title, x + 20, y + 3, -1446409, false);
      return 20 + f.width(title);
   }

   public static void hgrad(GuiGraphicsExtractor g, int x, int y, int w, int h, int left, int right) {
      int steps = Math.max(1, Math.min(64, w / 4));

      for (int i = 0; i < steps; i++) {
         int a = x + w * i / steps;
         int b = x + w * (i + 1) / steps;
         Boxes.add(a, y, b, y + h, mix(left, right, (float)i / Math.max(1, steps - 1)));
      }
      Boxes.flush(g);
   }

   public static int spaced(GuiGraphicsExtractor g, Font f, String s, int x, int y, int color, int gap) {
      int cx = x;
      int i = 0;

      while (i < s.length()) {
         int cp = s.codePointAt(i);
         String ch = new String(Character.toChars(cp));
         g.text(f, ch, cx, y, color, false);
         cx += f.width(ch) + gap;
         i += Character.charCount(cp);
      }

      return cx - x;
   }

   public static int spacedWidth(Font f, String s, int gap) {
      return f.width(s) + Math.max(0, s.codePointCount(0, s.length()) - 1) * gap;
   }

   public static void bitmap(GuiGraphicsExtractor g, String[] rows, int x, int y, int color) {
      for (int r = 0; r < rows.length; r++) {
         String row = rows[r];
         int c = 0;

         while (c < row.length()) {
            if (row.charAt(c) != '#') {
               c++;
            } else {
               int s = c;

               while (c < row.length() && row.charAt(c) == '#') {
                  c++;
               }

               Boxes.add(x + s, y + r, x + c, y + r + 1, color);
            }
         }
      }
      Boxes.flush(g);
   }

   public static void big(GuiGraphicsExtractor g, Font f, String s, int x, int y, float scale, int color) {
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(scale, scale);
      g.text(f, s, 0, 0, color, true);
      g.pose().popMatrix();
   }
}
