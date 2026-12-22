package net.skynet.music;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Theme {
   public static final int BG = -184088305;
   public static final int SIDE = -16118506;
   public static final int CARD = -15789022;
   public static final int CARD2 = -15393746;
   public static final int FIELD = -16052454;
   public static final int LINE = -14735552;
   public static final int LINE2 = -13945515;
   public static final int TEXT = -1446409;
   public static final int MUTE = -7892824;
   public static final int DIM = -10656384;
   public static final int GOLD = -18905;
   public static final int GOLD2 = -10390;
   public static final int UP = -13315175;
   public static final int DOWN = -303249;
   public static final int AQUA = -10696449;
   public static final int PURPLE = -5796870;
   public static final int INK = -16316145;
   public static final int SPOTIFY = -14756000;
   public static final int SOUNDCLOUD = -43776;

   private Theme() {
   }

   public static int alpha(int c, int a) {
      return Math.max(0, Math.min(255, a)) << 24 | c & 16777215;
   }

   public static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = (int)((a >> 16 & 0xFF) * (1.0F - t) + (b >> 16 & 0xFF) * t);
      int gg = (int)((a >> 8 & 0xFF) * (1.0F - t) + (b >> 8 & 0xFF) * t);
      int bb = (int)((a & 0xFF) * (1.0F - t) + (b & 0xFF) * t);
      int aa = (int)((a >>> 24 & 0xFF) * (1.0F - t) + (b >>> 24 & 0xFF) * t);
      return aa << 24 | r << 16 | gg << 8 | bb;
   }

   public static boolean de() {
      Minecraft mc = Minecraft.getInstance();
      return false; // Mod komplett auf Englisch (User-Wunsch), unabhängig von der MC-Sprache
   }

   public static String tr(String de, String en) {
      return de() ? de : en;
   }

   public static String fit(Font f, String s, int w) {
      if (s == null) {
         return "";
      }

      if (f.width(s) <= w) {
         return s;
      }

      return net.skynet.common.FitText.cut(f, s, w);
   }

   public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int bg, int border) {
      if (w >= 4 && h >= 4) {
         net.skynet.gui.Boxes.add(x + 2, y, x + w - 2, y + 1, border);
         net.skynet.gui.Boxes.add(x + 2, y + h - 1, x + w - 2, y + h, border);
         net.skynet.gui.Boxes.add(x, y + 2, x + 1, y + h - 2, border);
         net.skynet.gui.Boxes.add(x + w - 1, y + 2, x + w, y + h - 2, border);
         net.skynet.gui.Boxes.add(x + 1, y + 1, x + 2, y + 2, border);
         net.skynet.gui.Boxes.add(x + w - 2, y + 1, x + w - 1, y + 2, border);
         net.skynet.gui.Boxes.add(x + 1, y + h - 2, x + 2, y + h - 1, border);
         net.skynet.gui.Boxes.add(x + w - 2, y + h - 2, x + w - 1, y + h - 1, border);
         net.skynet.gui.Boxes.add(x + 2, y + 1, x + w - 2, y + h - 1, bg);
         net.skynet.gui.Boxes.add(x + 1, y + 2, x + 2, y + h - 2, bg);
         net.skynet.gui.Boxes.add(x + w - 2, y + 2, x + w - 1, y + h - 2, bg);
      } else {
         net.skynet.gui.Boxes.add(x, y, x + w, y + h, bg);
      }
      net.skynet.gui.Boxes.flush(g);
   }

   public static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
      if (w >= 3 && h >= 3) {
         net.skynet.gui.Boxes.add(x + 1, y, x + w - 1, y + 1, c);
         net.skynet.gui.Boxes.add(x, y + 1, x + w, y + h - 1, c);
         net.skynet.gui.Boxes.add(x + 1, y + h - 1, x + w - 1, y + h, c);
      } else {
         net.skynet.gui.Boxes.add(x, y, x + w, y + h, c);
      }
      net.skynet.gui.Boxes.flush(g);
   }

   public static void big(GuiGraphicsExtractor g, Font f, String s, int x, int y, float scale, int color) {
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(scale, scale);
      g.text(f, s, 0, 0, color, true);
      g.pose().popMatrix();
   }

   public static String time(long ms) {
      long s = Math.max(0L, ms / 1000L);
      return s >= 3600L ? String.format("%d:%02d:%02d", s / 3600L, s % 3600L / 60L, s % 60L) : String.format("%d:%02d", s / 60L, s % 60L);
   }

   public static void eq(GuiGraphicsExtractor g, int x, int y, int h, int color, boolean playing) {
      long now = System.currentTimeMillis();

      for (int i = 0; i < 4; i++) {
         double v = playing ? 0.3 + 0.7 * Math.abs(Math.sin(now / (180.0 + i * 47) + i * 1.7)) : 0.25;
         int bh = Math.max(1, (int)(h * v));
         g.fill(x + i * 3, y + h - bh, x + i * 3 + 2, y + h, color);
      }
   }
}
