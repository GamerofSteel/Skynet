package net.skynet.hollows;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Reine Rechnung des Metal-Detector-Solvers (Mines of Divan), ohne Minecraft-Klassen, damit offline testbar.
 * Kandidat = {x, y, z, truhe, kx, ky, kz}: Messpunkt (Truhe + 1 Block hoch, Blockecke wie Hypixel)
 * und die Korrektur (kx, ky, kz) der geschätzten Minen-Mitte. Die Mitte aus Keeper-Hologrammen ist oft
 * 1–2 Blöcke daneben (v. a. in Y); deshalb wird die Korrektur mitgeraten und nach dem ersten Fund gemerkt.
 */
final class DivanMath {
   static final double TOL = 0.3;
   static final int R_XZ = 2;
   static final int R_Y_LO = -4;
   static final int R_Y_HI = 4;
   static final int[][] CHESTS = new int[][]{
      {-38, -22, 26}, {38, -22, -26}, {-40, -22, 18}, {-41, -20, 22}, {-5, -21, 16}, {40, -22, -30}, {-42, -20, -28},
      {-43, -22, -40}, {42, -19, -41}, {43, -21, -16}, {-1, -22, -20}, {6, -21, 28}, {7, -21, 11}, {7, -21, 22},
      {-12, -21, -44}, {12, -22, 31}, {12, -22, -22}, {12, -21, 7}, {12, -21, -43}, {-14, -21, 43}, {-14, -21, 22},
      {-17, -21, 20}, {-20, -22, 0}, {1, -21, 20}, {19, -22, 29}, {20, -22, 0}, {20, -21, -26}, {-23, -22, 40},
      {22, -21, -14}, {-24, -22, 12}, {23, -22, 26}, {23, -22, -39}, {24, -22, 27}, {25, -22, 17}, {29, -21, -44},
      {-31, -21, -12}, {-31, -21, -40}, {30, -21, -25}, {-32, -21, -40}, {-36, -20, 42}, {-37, -21, -14}, {-37, -21, -22}
   };

   private DivanMath() {
   }

   static boolean fits(int[] c, double px, double py, double pz, double d) {
      double dx = px - c[0];
      double dy = py - c[1];
      double dz = pz - c[2];
      return Math.abs(Math.sqrt(dx * dx + dy * dy + dz * dz) - d) < TOL;
   }

   /** Kandidaten aus bekannter Mitte; corr != null = gelernte Korrektur, sonst alle Korrekturen im Fenster. */
   static List<int[]> fromCenter(int[] center, int[] corr, double px, double py, double pz, double d) {
      List<int[]> l = new ArrayList<>();
      for (int i = 0; i < CHESTS.length; i++) {
         int[] o = CHESTS[i];
         for (int kx = -R_XZ; kx <= R_XZ; kx++) {
            for (int kz = -R_XZ; kz <= R_XZ; kz++) {
               for (int ky = R_Y_LO; ky <= R_Y_HI; ky++) {
                  if (corr != null && (kx != corr[0] || ky != corr[1] || kz != corr[2])) {
                     continue;
                  }
                  int[] c = new int[]{center[0] + o[0] + kx, center[1] + o[1] + 1 + ky, center[2] + o[2] + kz, i, kx, ky, kz};
                  if (fits(c, px, py, pz, d)) {
                     l.add(c);
                  }
               }
            }
         }
      }
      return l;
   }

   /** Ohne Mitte: Kugelschale um den Spieler, Truhen liegen etwa auf Bodenhöhe (bis 8 darunter, 3 darüber). */
   static List<int[]> around(double px, double py, double pz, double d) {
      List<int[]> l = new ArrayList<>();
      int bx = (int)Math.floor(px);
      int by = (int)Math.floor(py);
      int bz = (int)Math.floor(pz);
      int r = (int)Math.ceil(d) + 1;
      for (int x = -r; x <= r; x++) {
         for (int z = -r; z <= r; z++) {
            for (int y = -8; y <= 3; y++) {
               int[] c = new int[]{bx + x, by + y, bz + z, -1, 0, 0, 0};
               if (fits(c, px, py, pz, d)) {
                  l.add(c);
               }
            }
         }
      }
      return l;
   }

   static void filter(List<int[]> l, double px, double py, double pz, double d) {
      l.removeIf(c -> !fits(c, px, py, pz, d));
   }

   /** Eindeutige Korrektur aller Kandidaten (zum Merken), sonst null. */
   static int[] uniqueCorr(List<int[]> l) {
      int[] k = null;
      for (int[] c : l) {
         if (c[3] < 0) {
            return null;
         }
         if (k == null) {
            k = new int[]{c[4], c[5], c[6]};
         } else if (k[0] != c[4] || k[1] != c[5] || k[2] != c[6]) {
            return null;
         }
      }
      return k;
   }

   /** Größte Ausdehnung (Blöcke) der Kandidaten. */
   static int span(List<int[]> l) {
      if (l.isEmpty()) {
         return 0;
      }
      int[] mn = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
      int[] mx = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
      for (int[] c : l) {
         for (int a = 0; a < 3; a++) {
            mn[a] = Math.min(mn[a], c[a]);
            mx[a] = Math.max(mx[a], c[a]);
         }
      }
      return Math.max(mx[0] - mn[0], Math.max(mx[1] - mn[1], mx[2] - mn[2]));
   }

   /** Unterschiedliche Punkte (gleicher Ort mit anderer Korrektur zählt einmal). */
   static List<int[]> distinct(List<int[]> l) {
      List<int[]> out = new ArrayList<>();
      Set<Long> seen = new HashSet<>();
      for (int[] c : l) {
         if (seen.add(key(c))) {
            out.add(c);
         }
      }
      return out;
   }

   /** Anzeige: eine Stelle pro Spalte (gleiches X/Z) in mittlerer Höhe; die Tiefe ist ohne Höhenwechsel kaum messbar. */
   static List<int[]> collapse(List<int[]> l) {
      java.util.Map<Long, int[]> lohi = new java.util.LinkedHashMap<>();
      for (int[] c : l) {
         long k = ((long)c[0] << 32) ^ (c[2] & 0xFFFFFFFFL);
         int[] v = lohi.get(k);
         if (v == null) {
            lohi.put(k, new int[]{c[1], c[1]});
         } else {
            v[0] = Math.min(v[0], c[1]);
            v[1] = Math.max(v[1], c[1]);
         }
      }
      List<int[]> out = new ArrayList<>();
      for (int[] c : distinct(l)) {
         long k = ((long)c[0] << 32) ^ (c[2] & 0xFFFFFFFFL);
         int[] v = lohi.get(k);
         if (v != null && c[1] == Math.floorDiv(v[0] + v[1], 2)) {
            out.add(c);
            lohi.remove(k);
         }
      }
      for (int[] c : distinct(l)) {
         long k = ((long)c[0] << 32) ^ (c[2] & 0xFFFFFFFFL);
         if (lohi.remove(k) != null) {
            out.add(c);
         }
      }
      return out;
   }

   private static long key(int[] c) {
      return ((long)(c[0] & 0x1FFFFF) << 42) | ((long)(c[1] & 0x1FFFFF) << 21) | (c[2] & 0x1FFFFF);
   }
}
