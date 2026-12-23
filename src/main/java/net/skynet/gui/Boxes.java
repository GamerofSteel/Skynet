package net.skynet.gui;

import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.compat.Quads;

/**
 * Sammelt einfarbige Flächen und gibt sie als ein einziges GUI-Element ab. Ein rundes Kästchen besteht aus 20–40 Zeilen;
 * einzeln muss Minecraft jede davon einsortieren, das kostet in vollen Menüs viel Zeit. Nur im Render-Thread nutzen.
 */
public final class Boxes {
   private static final int N = 6;
   private static int[] buf = new int[64 * N];
   private static int n = 0;
   private static int held = 0;
   /** false = alles einzeln zeichnen (nur zum Vergleichen im Test) */
   public static boolean batch = true;

   private Boxes() {
   }

   public static void add(int x0, int y0, int x1, int y1, int c) {
      add(x0, y0, x1, y1, c, c);
   }

   /** Verlauf von oben (top) nach unten (bottom) */
   public static void add(int x0, int y0, int x1, int y1, int top, int bottom) {
      if (x1 <= x0 || y1 <= y0 || (top >>> 24) == 0 && (bottom >>> 24) == 0) {
         return;
      }
      int o = n * N;
      if (o == buf.length) {
         buf = Arrays.copyOf(buf, o * 2);
      }
      buf[o] = x0;
      buf[o + 1] = y0;
      buf[o + 2] = x1;
      buf[o + 3] = y1;
      buf[o + 4] = top;
      buf[o + 5] = bottom;
      n++;
   }

   /** Ab hier alles zu einem Element sammeln, bis release() kommt. Dazwischen nur Flächen, keine Texte oder Items (try/finally!). */
   public static void hold() {
      held++;
   }

   public static void release(GuiGraphicsExtractor g) {
      held = Math.max(0, held - 1);
      flush(g);
   }

   public static void flush(GuiGraphicsExtractor g) {
      if (held > 0) {
         return;
      }
      int k = n;
      n = 0;
      if (k == 0 || k > 1 && batch && Quads.fills(g, Arrays.copyOf(buf, k * N), k)) {
         return;
      }
      draw(g, k);
   }

   /** Einzeln abgeben: für weit auseinander liegende Flächen, deren gemeinsamer Rahmen über anderem läge */
   static void each(GuiGraphicsExtractor g) {
      if (held > 0) {
         return;
      }
      int k = n;
      n = 0;
      draw(g, k);
   }

   private static void draw(GuiGraphicsExtractor g, int k) {
      for (int o = 0; o < k * N; o += N) {
         if (buf[o + 4] == buf[o + 5]) {
            g.fill(buf[o], buf[o + 1], buf[o + 2], buf[o + 3], buf[o + 4]);
         } else {
            g.fillGradient(buf[o], buf[o + 1], buf[o + 2], buf[o + 3], buf[o + 4], buf[o + 5]);
         }
      }
   }
}
