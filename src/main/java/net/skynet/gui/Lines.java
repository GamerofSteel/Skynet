package net.skynet.gui;

import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.compat.Quads;

/**
 * Sammelt Linien und Lichtsäulen der Welt-Markierungen und gibt sie als ein GUI-Element ab; einzeln waren es je
 * Burrow-Kasten 24 Elemente, die Minecraft alle einsortieren muss. Nur im Render-Thread nutzen.
 * Zwischen begin() und end() wird gesammelt, sonst sofort gezeichnet. Vor Text oder Flächen darüber: flush().
 */
public final class Lines {
   private static float[] v = new float[64 * 8];
   private static int[] c = new int[64 * 4];
   private static int n = 0;
   private static boolean open = false;
   /** false = alles einzeln zeichnen (nur zum Vergleichen im Test) */
   public static boolean batch = true;

   private Lines() {
   }

   public static void begin() {
      n = 0;
      open = true;
   }

   public static void end(GuiGraphicsExtractor g) {
      open = false;
      flush(g);
   }

   /** Linie der Breite w, mindestens 1 px lang. */
   public static void line(GuiGraphicsExtractor g, double x0, double y0, double x1, double y1, double w, int col) {
      if (col >>> 24 == 0) {
         return;
      }
      double dx = x1 - x0;
      double dy = y1 - y0;
      double len = Math.hypot(dx, dy);
      if (len < 1.0E-6) {
         dx = 1.0;
         dy = 0.0;
      } else {
         dx /= len;
         dy /= len;
      }
      if (len < 1.0) {
         x1 = x0 + dx;
         y1 = y0 + dy;
      }
      double nx = -dy * w / 2.0;
      double ny = dx * w / 2.0;
      quad(x0 - nx, y0 - ny, x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, col, col);
      if (!open) {
         flush(g);
      }
   }

   /** Rechteck mit Verlauf von oben (top) nach unten (bottom). */
   public static void rect(GuiGraphicsExtractor g, double x0, double y0, double x1, double y1, int top, int bottom) {
      if (x1 <= x0 || y1 <= y0 || top >>> 24 == 0 && bottom >>> 24 == 0) {
         return;
      }
      quad(x0, y0, x0, y1, x1, y1, x1, y0, top, bottom);
      if (!open) {
         flush(g);
      }
   }

   /** Freies Viereck, Ecken gegen den Uhrzeigersinn (für Flächen im Raum). */
   public static void quad(GuiGraphicsExtractor g, double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy, int col) {
      quad(ax, ay, bx, by, cx, cy, dx, dy, col, col);
      if (!open) {
         flush(g);
      }
   }

   /** Ecken gegen den Uhrzeigersinn; a gilt für Ecke 1 und 4, b für 2 und 3. */
   private static void quad(double ax, double ay, double bx, double by, double cx, double cy, double dx, double dy, int a, int b) {
      int o = n * 8;
      if (o == v.length) {
         v = Arrays.copyOf(v, o * 2);
         c = Arrays.copyOf(c, c.length * 2);
      }
      v[o] = (float)ax;
      v[o + 1] = (float)ay;
      v[o + 2] = (float)bx;
      v[o + 3] = (float)by;
      v[o + 4] = (float)cx;
      v[o + 5] = (float)cy;
      v[o + 6] = (float)dx;
      v[o + 7] = (float)dy;
      int k = n * 4;
      c[k] = a;
      c[k + 1] = b;
      c[k + 2] = b;
      c[k + 3] = a;
      n++;
   }

   public static void flush(GuiGraphicsExtractor g) {
      int k = n;
      n = 0;
      if (k == 0 || batch && Quads.shapes(g, Arrays.copyOf(v, k * 8), Arrays.copyOf(c, k * 4), k)) {
         return;
      }
      for (int i = 0; i < k; i++) {
         single(g, i * 8, i * 4);
      }
   }

   private static void single(GuiGraphicsExtractor g, int o, int k) {
      if (v[o] == v[o + 2] && v[o + 1] == v[o + 7]) {
         g.fillGradient((int)v[o], (int)v[o + 1], (int)v[o + 4], (int)v[o + 5], c[k], c[k + 1]);
         return;
      }
      float dx = v[o + 6] - v[o];
      float dy = v[o + 7] - v[o + 1];
      float w = (float)Math.hypot(v[o + 2] - v[o], v[o + 3] - v[o + 1]);
      g.pose().pushMatrix();
      g.pose().translate(v[o], v[o + 1]);
      g.pose().rotate((float)Math.atan2(dy, dx));
      g.fill(0, 0, Math.max(1, (int)Math.round(Math.hypot(dx, dy))), Math.max(1, Math.round(w)), c[k]);
      g.pose().popMatrix();
   }
}
