package net.skynet.window;

/** Geometrie des Window-Platzes: Anteile (0..1) der Minecraft-Fläche ↔ Pixel. Ohne Minecraft, damit testbar. */
final class Zone {
   static final float MIN = 0.08F;

   /** Halbe Breite der Sperrfläche um das Fadenkreuz: dort hält Minecraft den Mauszeiger, Klicks gingen sonst in den Browser. */
   private static final float MID = 0.02F;

   private static boolean free(float x, float y, float w, float h) {
      float e = 1.0E-4F;
      return x + w <= 0.5F - MID + e || x >= 0.5F + MID - e || y + h <= 0.5F - MID + e || y >= 0.5F + MID - e;
   }

   /** Größe kürzen, bis die Bildmitte frei ist (größte Restfläche); null, wenn zu wenig übrig bliebe. */
   static float[] cut(float x, float y, float w, float h) {
      if (free(x, y, w, h)) {
         return new float[]{x, y, w, h};
      }
      float a = 0.5F - MID;
      float b = 0.5F + MID;
      float[][] o = {{x, y, a - x, h}, {b, y, x + w - b, h}, {x, y, w, a - y}, {x, b, w, y + h - b}};
      float[] best = null;
      for (float[] r : o) {
         if (r[2] >= MIN && r[3] >= MIN && (best == null || r[2] * r[3] > best[2] * best[3])) {
            best = r;
         }
      }
      return best;
   }

   /** Auf dem kürzesten Weg von der Bildmitte wegschieben; null, wenn es in dieser Größe nicht geht. */
   private static float[] push(float x, float y, float w, float h) {
      if (free(x, y, w, h)) {
         return new float[]{x, y, w, h};
      }
      float a = 0.5F - MID;
      float b = 0.5F + MID;
      float[][] o = {{a - w, y, w, h}, {b, y, w, h}, {x, a - h, w, h}, {x, b, w, h}};
      float[] best = null;
      float way = Float.MAX_VALUE;
      for (float[] r : o) {
         float d = Math.abs(r[0] - x) + Math.abs(r[1] - y);
         if (r[0] >= 0.0F && r[1] >= 0.0F && r[0] + w <= 1.0F && r[1] + h <= 1.0F && d < way) {
            best = r;
            way = d;
         }
      }
      return best;
   }

   private Zone() {
   }

   /** Anteile {x, y, w, h} so begrenzen, dass der Platz ganz im Spiel und neben der Bildmitte liegt. */
   static float[] clamp(float x, float y, float w, float h) {
      w = Math.max(MIN, Math.min(1.0F, w));
      h = Math.max(MIN, Math.min(1.0F, h));
      x = Math.max(0.0F, Math.min(1.0F - w, x));
      y = Math.max(0.0F, Math.min(1.0F - h, y));
      float[] p = push(x, y, w, h);
      return p != null ? p : cut(x, y, w, h);
   }

   static int[] pixels(float[] z, int[] area) {
      return new int[]{
         area[0] + Math.round(z[0] * area[2]), area[1] + Math.round(z[1] * area[3]), Math.round(z[2] * area[2]), Math.round(z[3] * area[3])
      };
   }

   static float[] fractions(int[] r, int[] area) {
      return clamp((r[0] - area[0]) / (float)area[2], (r[1] - area[1]) / (float)area[3], r[2] / (float)area[2], r[3] / (float)area[3]);
   }

   /** Programme haben eine Mindestgröße: größeres Fenster an der nächsten Ecke ausrichten und im Spiel halten. */
   static int[] anchor(int[] want, int w, int h, int[] area) {
      int x = want[0] + want[2] / 2 > area[0] + area[2] / 2 ? want[0] + want[2] - w : want[0];
      int y = want[1] + want[3] / 2 > area[1] + area[3] / 2 ? want[1] + want[3] - h : want[1];
      x = Math.max(area[0], Math.min(area[0] + area[2] - w, x));
      y = Math.max(area[1], Math.min(area[1] + area[3] - h, y));
      float[] p = push((x - area[0]) / (float)area[2], (y - area[1]) / (float)area[3], w / (float)area[2], h / (float)area[3]);
      // passt es nirgends daneben (sehr kleines Spielfenster), bleibt es an der Ecke
      return p == null ? new int[]{x, y, w, h} : new int[]{area[0] + Math.round(p[0] * area[2]), area[1] + Math.round(p[1] * area[3]), w, h};
   }

   static boolean inside(int[] r, int x, int y) {
      return x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3];
   }

   static boolean near(int[] a, int[] b) {
      for (int i = 0; i < 4; i++) {
         if (Math.abs(a[i] - b[i]) > 2) {
            return false;
         }
      }
      return true;
   }
}
