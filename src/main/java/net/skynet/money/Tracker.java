package net.skynet.money;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.skynet.common.ItemData;
import net.skynet.common.Prices;
import net.skynet.common.Theme;

/**
 * Zählt die Items der aktiven Money-Methode aus zwei Quellen:
 * - [Sacks]-Meldung (Hover „+N Name (… Sack)“) → Items, die direkt in den Sack gehen.
 * - Inventar: Zuwachs der passenden Items (nur ohne offenes Menü; Umwandeln/Kompaktieren im selben Schritt wird verrechnet).
 * Coins = Menge × Bazaar-Preis (Prices). Zeit läuft nur, solange in den letzten 90 s etwas reinkam.
 */
public final class Tracker {
   private static final Pattern SACK = Pattern.compile("^\\s*([+-][\\d,]+)x?\\s+(.+?)\\s*(?:\\(.*\\))?\\s*$");
   private static final long IDLE = 90_000L;
   /** Session: Item-Name → Menge */
   static final Map<String, Long> COUNTS = new LinkedHashMap<>();
   private static final Map<String, Double> PRICE = new HashMap<>();
   private static final Map<String, Long> PRICE_AT = new HashMap<>();
   private static Map<String, Integer> inv = null;
   /** Aus dem Inventar verschwundene, schon gezählte Items (→ Sack eingelagert): die nächste [Sacks]-Meldung dafür nicht nochmal zählen. */
   private static final Map<String, long[]> DEPOSIT = new HashMap<>();
   private static boolean screenWasOpen = false;
   static long activeMs = 0L;
   static long lastGain = 0L;
   private static long lastTick = 0L;
   /** activeMs beim letzten Zuwachs und mittlerer Abstand der Zuwächse (Sack-Meldungen kommen gebündelt) */
   private static long activeAtGain = 0L;
   private static double gapEma = 0.0;
   /** Stände vor den letzten Sack-Bündeln {activeMs, Coins, Items} → aktuelle Rate (letzte ~5 Bündel) */
   private static final java.util.ArrayDeque<double[]> SNAP = new java.util.ArrayDeque<>();
   private static int ticks = 0;
   /** zuletzt Items einer anderen (nicht aktiven) Methode gesehen → für Auto-Erkennung */
   private static final Map<String, Long> SEEN = new HashMap<>();

   private Tracker() {
   }

   public static MoneyConfig.Method active() {
      return MoneyConfig.find(MoneyConfig.D.active);
   }

   static boolean matches(MoneyConfig.Method m, String item) {
      String n = item.toLowerCase(Locale.ROOT).trim();
      for (String p : m.items) {
         if (p == null || p.isBlank()) {
            continue;
         }
         String q = p.trim().toLowerCase(Locale.ROOT);
         if (q.startsWith("=") ? n.equals(q.substring(1).trim()) : n.contains(q)) {
            return true;
         }
      }
      return false;
   }

   public static void start(MoneyConfig.Method m) {
      stop();
      MoneyConfig.D.active = m == null ? "" : m.name;
      if (m != null) {
         m.sessions++;
      }
      COUNTS.clear();
      activeMs = 0L;
      lastGain = 0L;
      activeAtGain = 0L;
      gapEma = 0.0;
      SNAP.clear();
      DEPOSIT.clear();
      inv = null;
      MoneyConfig.save();
   }

   public static void stop() {
      MoneyConfig.D.active = "";
      inv = null;
      MoneyConfig.save();
   }

   public static void resetSession() {
      COUNTS.clear();
      activeMs = 0L;
      lastGain = 0L;
      activeAtGain = 0L;
      gapEma = 0.0;
      SNAP.clear();
      DEPOSIT.clear();
      inv = null;
   }

   /** Ein Zuwachs (n > 0) oder eine Umwandlung (n < 0) eines Items. */
   private static void gain(String item, long n) {
      MoneyConfig.Method m = active();
      long now = System.currentTimeMillis();
      if (m == null || !matches(m, item)) {
         if (n > 0 && MoneyConfig.D.auto) {
            autoDetect(item, now);
         }
         m = active();
         if (m == null || !matches(m, item)) {
            return;
         }
      }
      if (n > 0 && (lastGain == 0L || now - lastGain >= 500L)) {
         // neues Bündel: Stand davor merken
         SNAP.addLast(new double[]{activeMs, sessionCoins(), sessionItems()});
         while (SNAP.size() > 6) {
            SNAP.removeFirst();
         }
      }
      long before = COUNTS.getOrDefault(item, 0L);
      long after = Math.max(0L, before + n);
      long d = after - before;
      if (d == 0L) {
         return;
      }
      COUNTS.put(item, after);
      double p = price(item);
      m.totalItems += d;
      if (!Double.isNaN(p)) {
         m.totalCoins += d * p;
      }
      if (n > 0) {
         long gap = now - lastGain;
         if (lastGain > 0L && gap >= 500L && gap < IDLE) {
            gapEma = gapEma <= 0.0 ? gap : gapEma * 0.7 + gap * 0.3;
         }
         if (gap >= 500L || lastGain == 0L) {
            activeAtGain = activeMs;
         }
         lastGain = now;
      }
      MoneyConfig.save();
   }

   /** Startet automatisch die Methode, deren Items gerade reinkommen (2 Treffer in 60 s), wenn nichts läuft oder die aktive ruht. */
   private static void autoDetect(String item, long now) {
      MoneyConfig.Method cur = active();
      if (cur != null && now - lastGain < 60_000L) {
         return;
      }
      for (MoneyConfig.Method m : MoneyConfig.D.methods) {
         if (m != cur && matches(m, item)) {
            Long prev = SEEN.put(m.name, now);
            if (prev != null && now - prev < 60_000L) {
               start(m);
               MoneyClient.msg("§7Money method §f" + m.name + " §7started automatically. §8(/skynetmm)");
            }
            return;
         }
      }
   }

   static double price(String item) {
      long now = System.currentTimeMillis();
      Long at = PRICE_AT.get(item);
      if (at == null || now - at > 300_000L) {
         double v = Double.NaN;
         try {
            String id = ItemData.idOf(item, null);
            if (id != null && !id.isEmpty()) {
               v = Prices.value(id);
            }
         } catch (Throwable ignored) {
         }
         PRICE.put(item, v);
         PRICE_AT.put(item, Double.isNaN(v) ? now - 240_000L : now);
      }
      return PRICE.getOrDefault(item, Double.NaN);
   }

   public static double sessionCoins() {
      double s = 0.0;
      for (Map.Entry<String, Long> e : COUNTS.entrySet()) {
         double p = price(e.getKey());
         if (!Double.isNaN(p)) {
            s += p * e.getValue();
         }
      }
      return s;
   }

   public static long sessionItems() {
      long s = 0L;
      for (long v : COUNTS.values()) {
         s += v;
      }
      return s;
   }

   public static double perHour(double v) {
      return activeMs < 20_000L ? Double.NaN : v * 3_600_000.0 / activeMs;
   }

   /**
    * Geschätzter Stand jetzt: zwischen zwei Sack-Meldungen wird mit der bisherigen Rate weitergezählt
    * (höchstens bis zum üblichen Abstand), damit Coins/h und Items/h jede Sekunde flüssig laufen statt zu springen.
    */
   private static double est(double v, int k) {
      if (idle() || v <= 0.0 || SNAP.isEmpty()) {
         return v;
      }
      double[] o = SNAP.peekFirst();
      double dt = activeAtGain - o[0];
      double rate;
      if (dt >= 5000.0) {
         rate = (v - o[k]) / dt; // aktuelle Rate der letzten Bündel
      } else if (activeAtGain > 0L) {
         rate = v / activeAtGain;
      } else {
         return v;
      }
      double cap = gapEma > 0.0 ? Math.min(gapEma, 60_000.0) : 30_000.0;
      long since = activeMs - activeAtGain;
      if (since > cap * 1.5) {
         return v; // erwartetes Bündel kam nicht → wohl aufgehört: nichts mehr dazuschätzen
      }
      long extra = Math.max(0L, Math.min(since, (long)cap));
      return v + Math.max(0.0, rate) * extra;
   }

   /** Geschätzte Session-Coins jetzt (steigt jede Sekunde mit). */
   public static double estCoins() {
      return est(sessionCoins(), 1);
   }

   public static double estItems() {
      return est(sessionItems(), 2);
   }

   public static boolean idle() {
      return lastGain == 0L || System.currentTimeMillis() - lastGain > IDLE;
   }

   // ---------------- Quellen ----------------

   public static void onChat(Component msg) {
      String plain = Theme.strip(msg.getString());
      if (!plain.contains("[Sacks]")) {
         return;
      }
      List<String> hovers = new ArrayList<>();
      msg.visit((Style st, String s) -> {
         HoverEvent h = st.getHoverEvent();
         if (h instanceof HoverEvent.ShowText(Component v)) {
            String txt = v.getString();
            if (!hovers.contains(txt)) {
               hovers.add(txt);
            }
         }
         return Optional.empty();
      }, Style.EMPTY);
      for (String h : hovers) {
         boolean removed = false;
         for (String line : h.split("\n")) {
            String l = Theme.strip(line).replace(' ', ' ').trim();
            if (l.startsWith("Removed items")) {
               removed = true;
            } else if (l.startsWith("Added items")) {
               removed = false;
            }
            Matcher m = SACK.matcher(l);
            if (!m.matches() || removed || m.group(1).startsWith("-")) {
               continue; // Entnahmen (Sack → Inventar) zählen nicht, sonst doppelt mit dem Inventar
            }
            long n = Long.parseLong(m.group(1).substring(1).replace(",", ""));
            String item = m.group(2).trim();
            long[] dep = DEPOSIT.get(item);
            if (dep != null) {
               long take = System.currentTimeMillis() - dep[1] < 120_000L ? Math.min(n, dep[0]) : 0L;
               dep[0] -= take;
               n -= take;
               if (dep[0] <= 0L || take == 0L) {
                  DEPOSIT.remove(item);
               }
            }
            if (n > 0L) {
               gain(item, n);
            }
         }
      }
   }

   public static void tick(Minecraft mc) {
      long now = System.currentTimeMillis();
      MoneyConfig.Method m = active();
      if (lastTick > 0L && m != null && !idle()) {
         long d = Math.min(1000L, now - lastTick);
         activeMs += d;
         m.totalMs += d;
      }
      lastTick = now;
      if (mc.player == null || !MoneyConfig.D.inventory || ++ticks % 10 != 0) {
         return;
      }
      // Inventar: nur ohne offenes Menü; nach dem Schließen neu einlesen (Truhe, Sack, Handel …)
      if (mc.gui.screen() != null) {
         screenWasOpen = true;
         return;
      }
      Map<String, Integer> cur = new HashMap<>();
      var items = mc.player.getInventory().getNonEquipmentItems();
      for (int i = 0; i < items.size(); i++) {
         ItemStack st = items.get(i);
         if (!st.isEmpty()) {
            String name = Theme.strip(st.getHoverName().getString()).trim();
            if (!name.isEmpty() && !name.startsWith("SkyBlock Menu")) {
               cur.merge(name, st.getCount(), Integer::sum);
            }
         }
      }
      if (inv == null || screenWasOpen) {
         if (inv != null) {
            deposits(inv, cur);
         }
         inv = cur;
         screenWasOpen = false;
         return;
      }
      // Erst Zuwächse, dann im selben Schritt verschwundene (Kompaktieren) verrechnen
      boolean any = false;
      for (Map.Entry<String, Integer> e : cur.entrySet()) {
         int d = e.getValue() - inv.getOrDefault(e.getKey(), 0);
         if (d > 0) {
            gain(e.getKey(), d);
            any = true;
         }
      }
      if (any) {
         for (Map.Entry<String, Integer> e : inv.entrySet()) {
            int d = cur.getOrDefault(e.getKey(), 0) - e.getValue();
            if (d < 0 && COUNTS.containsKey(e.getKey())) {
               gain(e.getKey(), d);
            }
         }
      } else {
         // weniger ohne Zuwachs (ohne Menü): in den Sack gewandert / dort kompaktiert → abziehen, die [Sacks]-Meldung zählt es wieder
         for (Map.Entry<String, Integer> e : inv.entrySet()) {
            int d = cur.getOrDefault(e.getKey(), 0) - e.getValue();
            if (d < 0 && COUNTS.containsKey(e.getKey())) {
               gain(e.getKey(), d);
            }
         }
      }
      inv = cur;
   }

   private static void deposits(Map<String, Integer> was, Map<String, Integer> now) {
      long t = System.currentTimeMillis();
      for (Map.Entry<String, Integer> e : was.entrySet()) {
         int d = e.getValue() - now.getOrDefault(e.getKey(), 0);
         if (d > 0 && COUNTS.containsKey(e.getKey())) {
            long[] dep = DEPOSIT.computeIfAbsent(e.getKey(), k -> new long[]{0L, t});
            if (t - dep[1] > 120_000L) {
               dep[0] = 0L;
            }
            dep[0] += d;
            dep[1] = t;
         }
      }
   }

   public static List<Map.Entry<String, Long>> top(int n) {
      List<Map.Entry<String, Long>> l = new ArrayList<>(COUNTS.entrySet());
      l.removeIf(e -> e.getValue() <= 0L);
      l.sort((a, b) -> {
         double va = price(a.getKey());
         double vb = price(b.getKey());
         va = Double.isNaN(va) ? 0 : va * a.getValue();
         vb = Double.isNaN(vb) ? 0 : vb * b.getValue();
         return va != vb ? Double.compare(vb, va) : Long.compare(b.getValue(), a.getValue());
      });
      return l.size() > n ? l.subList(0, n) : l;
   }
}
