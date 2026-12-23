package net.skynet.common;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

/**
 * Belegte Flächen auf dem HUD in GUI-Pixeln. Ein nie verschobenes {@link HudBox}-Fenster rückt damit neben oder unter andere
 * Fenster, statt sie zu überdecken. Rang 0 steht fest, höhere Ränge weichen allen niedrigeren aus; so schieben sich zwei
 * Fenster nie gegenseitig hin und her.
 */
public final class Spots {
   private static final int GAP = 4;
   /** So lange gilt ein Fenster nach dem letzten Zeichnen als sichtbar. */
   private static final long FRESH = 500L;
   /** So lange muss die Standardstelle frei sein, bevor ein Fenster dorthin zurückkehrt. */
   private static final long BACK = 1000L;

   private static final class Spot {
      final int[] r = new int[4];
      int rank;
      long at;
   }

   /** Ausweichstelle eines Fensters, bleibt stehen, solange sie frei ist. */
   private static final class Kept {
      int x;
      int y;
      long clearAt = 0L;
      /** kein Platz gefunden: bis dahin nicht neu suchen */
      long noneUntil = 0L;
   }

   private static final Map<String, Spot> USED = new HashMap<>();
   private static final Map<String, Kept> KEPT = new HashMap<>();

   private Spots() {
   }

   /** Bei jedem Zeichnen melden: r = {x, y, w, h}, s = Umrechnung in GUI-Pixel, null = gerade nicht da. */
   public static void used(String id, int rank, int[] r, float s) {
      if (r != null) {
         used(id, rank, r, s, System.currentTimeMillis());
      }
   }

   static void used(String id, int rank, int[] r, float s, long now) {
      Spot o = USED.computeIfAbsent(id, k -> new Spot());
      for (int i = 0; i < 4; i++) {
         o.r[i] = Math.round(r[i] * s);
      }
      o.rank = rank;
      o.at = now;
   }

   /**
    * Rückt r = {x, y, w, h} von der Standardstelle zur nächsten freien. menu = ein Menü ist offen: Slayer und Diana zeichnen dann nicht,
    * deshalb bleibt alles stehen. soft = Fläche, die beim Suchen frei bleiben soll, wenn es geht ({@link #soft}).
    */
   static void place(String id, int rank, int[] r, int sw, int sh, boolean menu, long now, Supplier<int[]> soft) {
      Kept k = KEPT.get(id);
      if (menu) {
         if (k != null && k.noneUntil == 0L) {
            k.clearAt = 0L;
            r[0] = Math.max(0, Math.min(sw - r[2], k.x));
            r[1] = Math.max(0, Math.min(sh - r[3], k.y));
         }
         return;
      }
      List<int[]> taken = new ArrayList<>();
      for (Spot s : USED.values()) {
         if (s.rank < rank && now - s.at < FRESH) {
            taken.add(s.r);
         }
      }
      boolean home = clear(r[0], r[1], r, taken);
      if (home && k == null) {
         return;
      }
      if (k != null && k.noneUntil != 0L) {
         if (!home && now < k.noneUntil) {
            return;
         }
         KEPT.remove(id);
         k = null;
         if (home) {
            return;
         }
      }
      if (k != null && fits(k.x, k.y, r[2], r[3], sw, sh, right(r, sw)) && clear(k.x, k.y, r, taken)) {
         if (!home) {
            k.clearAt = 0L;
         } else if (k.clearAt == 0L) {
            k.clearAt = now;
         } else if (now - k.clearAt >= BACK) {
            KEPT.remove(id);
            return;
         }
         r[0] = k.x;
         r[1] = k.y;
         return;
      }
      if (home) {
         KEPT.remove(id);
         return;
      }
      int[] at = free(r, taken, soft.get(), sw, sh);
      if (at == null) {
         at = free(r, taken, null, sw, sh);
      }
      k = new Kept();
      KEPT.put(id, k);
      if (at == null) {
         k.noneUntil = now + FRESH;
         return;
      }
      k.x = r[0] = at[0];
      k.y = r[1] = at[1];
   }

   /** Freie Stelle {x, y} mit dem kürzesten Weg von r, null = kein Platz. */
   static int[] free(int[] r, List<int[]> taken, int[] soft, int sw, int sh) {
      List<int[]> all = new ArrayList<>(taken);
      if (soft != null) {
         all.add(soft);
      }
      boolean right = right(r, sw);
      int[] best = null;
      int dist = Integer.MAX_VALUE;
      for (int i = -1; i < all.size(); i++) {
         int x = i < 0 ? r[0] : right ? all.get(i)[0] - r[2] - GAP : all.get(i)[0] + all.get(i)[2] + GAP;
         for (int k = -1; k < all.size() * 2; k++) {
            int[] o = k < 0 ? null : all.get(k / 2);
            int y = o == null ? r[1] : k % 2 == 0 ? o[1] + o[3] + GAP : o[1] - r[3] - GAP;
            int d = Math.abs(x - r[0]) + Math.abs(y - r[1]);
            if (d < dist && fits(x, y, r[2], r[3], sw, sh, right) && clear(x, y, r, all)) {
               dist = d;
               best = new int[]{x, y};
            }
         }
      }
      return best;
   }

   private static boolean right(int[] r, int sw) {
      return r[0] + r[2] / 2 > sw / 2;
   }

   private static boolean clear(int x, int y, int[] r, List<int[]> taken) {
      for (int[] o : taken) {
         if (x < o[0] + o[2] && x + r[2] > o[0] && y < o[1] + o[3] && y + r[3] > o[1]) {
            return false;
         }
      }
      return true;
   }

   /** Ganz auf dem Schirm, auf der eigenen Seite und nicht in der Mitte (oben Boss-Leiste, unten Hotbar, dazwischen Fadenkreuz). */
   private static boolean fits(int x, int y, int w, int h, int sw, int sh, boolean right) {
      int mid = y < 45 || y + h > sh - 60 ? 110 : 20;
      return x >= 0 && y >= 0 && x + w <= sw && y + h <= sh && (right ? x >= sw / 2 + mid : x + w <= sw / 2 - mid);
   }

   /** Rechts das Scoreboard (Lage wie bei Minecraft), links der Chat. */
   static int[] soft(boolean right, int sw, int sh) {
      if (!right) {
         return new int[]{0, sh - 130, 330, 130};
      }
      List<String> l = World.sidebar();
      if (l.isEmpty()) {
         return null;
      }
      Font f = Minecraft.getInstance().font;
      int w = 60;
      for (String s : l) {
         w = Math.max(w, f.width(s));
      }
      int n = Math.min(15, l.size());
      return new int[]{sw - w - 8, sh / 2 + n * 3 - n * 9 - 10, w + 8, n * 9 + 10};
   }
}