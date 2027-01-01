package net.skynet.common;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class Theme {
   public static final int BG = -184088305;
   public static final int CARD = -15789022;
   public static final int CARD2 = -15393746;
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
   private static final Pattern CODES = Pattern.compile("§.");
   private static final Pattern ODD = Pattern.compile("[^\\p{L}\\p{N}\\p{P}\\p{Zs}]");
   private static final Pattern SPACES = Pattern.compile("\\s+");
   private static final Map<String, String> CLEAN = new ConcurrentHashMap<>();

   protected Theme() {
   }

   public static int alpha(int c, int a) {
      return Math.max(0, Math.min(255, a)) << 24 | c & 16777215;
   }

   public static boolean de() {
      Minecraft mc = Minecraft.getInstance();
      return false; // Mod komplett auf Englisch (User-Wunsch), unabhängig von der MC-Sprache
   }

   public static String tr(String de, String en) {
      return de() ? de : en;
   }

   /** Ohne Farbcodes und mit den alten Symbolen statt Hypixels neuen Font-Zeichen (siehe Icons). */
   public static String strip(String s) {
      return s == null ? "" : Icons.plain(s.indexOf(167) < 0 ? s : CODES.matcher(s).replaceAll(""));
   }

   public static String clean(String s) {
      if (s != null && !s.isEmpty()) {
         String c = CLEAN.get(s);
         if (c != null) {
            return c;
         }

         c = SPACES.matcher(ODD.matcher(strip(s)).replaceAll("")).replaceAll(" ").trim();
         if (CLEAN.size() > 4096) {
            CLEAN.clear();
         }

         CLEAN.put(s, c);
         return c;
      } else {
         return "";
      }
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
         net.skynet.gui.Boxes.add(x + 2, y, x + w - 2, y + h, border);
         net.skynet.gui.Boxes.add(x + 1, y + 1, x + w - 1, y + h - 1, border);
         net.skynet.gui.Boxes.add(x, y + 2, x + w, y + h - 2, border);
         net.skynet.gui.Boxes.add(x + 2, y + 1, x + w - 2, y + h - 1, bg);
         net.skynet.gui.Boxes.add(x + 1, y + 2, x + w - 1, y + h - 2, bg);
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

   public static void bigCentered(GuiGraphicsExtractor g, Font f, String s, int cx, int y, float scale, int color) {
      big(g, f, s, cx - (int)(f.width(s) * scale / 2.0F), y, scale, color);
   }

   public static String time(long ms) {
      long s = Math.max(0L, ms / 1000L);
      return s >= 3600L ? String.format("%d:%02d:%02d", s / 3600L, s % 3600L / 60L, s % 60L) : String.format("%d:%02d", s / 60L, s % 60L);
   }

   public static String secs(long ms) {
      if (ms <= 0L) {
         return "–";
      }

      double s = ms / 1000.0;
      return s < 60.0 ? String.format(Locale.ROOT, "%.1fs", s) : String.format(Locale.ROOT, "%d:%04.1f", (int)(s / 60.0), s % 60.0);
   }

   public static int hue(double h) {
      h = (h % 1.0 + 1.0) % 1.0 * 6.0;
      int i = (int)h;
      double f = h - i;
      int q = (int)(255.0 * (1.0 - f));
      int u = (int)(255.0 * f);
      int[][] c = new int[][]{{255, u, 0}, {q, 255, 0}, {0, 255, u}, {0, q, 255}, {u, 0, 255}, {255, 0, q}};
      int[] v = c[Math.min(5, i)];
      return 0xFF000000 | v[0] << 16 | v[1] << 8 | v[2];
   }

   public static int gold(double t) {
      double s = 0.5 + 0.5 * Math.sin(t * Math.PI * 2.0);
      int r = 255;
      int g = (int)(170.0 + 75.0 * s);
      int b = (int)(20.0 + 150.0 * s * s);
      return 0xFF000000 | r << 16 | g << 8 | b;
   }
}
