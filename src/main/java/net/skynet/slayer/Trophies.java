package net.skynet.slayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.skynet.common.DropLog;
import net.skynet.common.Prices;

/** Sammelt die besten Drops aller Module für die Trophäenhalle; hat selbst keinen Speicher. */
final class Trophies {
   /** each = Preis pro Stück oder 0; last = Zeitpunkt des letzten Drops oder 0 (unbekannt) */
   record Trophy(String name, String id, String src, String from, int rank, long count, long last, double each) {
      double worth() {
         return this.each * this.count;
      }
   }

   private static final int MAX = 40;
   private static final Map<String, Boolean> OK = new LinkedHashMap<>();

   private Trophies() {
   }

   /** Rang aus der Zeile im Chat, wie bei den Slayer-Drops */
   static int rank(String tier) {
      String t = tier == null ? "" : tier.toUpperCase(Locale.ROOT);
      if (t.contains("RNGESUS") || t.contains("INSANE")) {
         return 4;
      }
      return t.contains("CRAZY") || t.contains("OUTSTANDING") || t.contains("PET") ? 3 : t.contains("VERY") || t.contains("GREAT") ? 2 : 1;
   }

   static double price(String name, String id) {
      double v = Double.NaN;
      try {
         v = Prices.value(id);
         if (Double.isNaN(v) || v <= 0.0) {
            v = SkyItems.price(name, id);
         }
      } catch (RuntimeException ignored) {
         // Preise noch nicht geladen
      }
      return Double.isNaN(v) || v < 0.0 ? 0.0 : v;
   }

   private static String id(String name, String id) {
      String s = id == null || id.isEmpty() ? net.skynet.bazaar.ItemId.byName(name) : id;
      return s == null || s.isEmpty() ? SkyItems.idOf(name) : s;
   }

   private static void put(Map<String, Trophy> m, String name, String id, String src, String from, int rank, long count, long last, double each) {
      if (name == null || name.isBlank() || count <= 0L) {
         return;
      }
      String key = name.toLowerCase(Locale.ROOT);
      Trophy o = m.get(key);
      m.put(key, o == null ? new Trophy(name, id, src, from, rank, count, last, each)
         : new Trophy(o.name, o.id, o.src, o.last >= last ? o.from : from, Math.max(o.rank, rank), o.count + count, Math.max(o.last, last), o.each > 0.0 ? o.each : each));
   }

   private static void part(String what, Runnable r) {
      net.skynet.Safe.run("trophies " + what, r);
   }

   /** Beste zuerst: nach Preis, ohne Preis nach Seltenheit. src = null: alle Module */
   static List<Trophy> collect(String src) {
      Map<String, Trophy> m = new LinkedHashMap<>();
      if (src == null || src.equals("slayer")) {
         part("slayer", () -> {
            for (Config.Drop d : List.copyOf(Config.D.drops)) {
               double each = price(d.name, d.id);
               put(m, d.name, id(d.name, d.id), "slayer", pretty(d.slayer), d.rank, Math.max(1, d.count), d.at, each > 0.0 ? each : d.value / Math.max(1, d.count));
            }
         });
      }
      if (src == null || src.equals("dungeons")) {
         part("dungeons", () -> net.skynet.dungeons.Gamble.owned((name, id, rank, floor, n) -> put(m, name, id(name, id), "dungeons", floor, rank, n, 0L, price(name, id(name, id)))));
      }
      if (src == null || src.equals("diana")) {
         part("diana", () -> {
            for (net.skynet.diana.Config.Drop d : List.copyOf(net.skynet.diana.Config.D.drops)) {
               put(m, d.name, id(d.name, d.id), "diana", pretty(d.mob), d.rank, 1L, d.at, price(d.name, d.id));
            }
         });
      }
      for (String s : new String[]{"fishing", "mining", "farming", "foraging"}) {
         if (src == null || src.equals(s)) {
            part(s, () -> {
               for (DropLog.Entry e : List.copyOf(DropLog.map(s).values())) {
                  String id = id(e.name, null);
                  put(m, e.name, id, s, "", rank(e.tier), e.count, e.last, price(e.name, id));
               }
            });
         }
      }
      return pick(new ArrayList<>(m.values()));
   }

   /** Nur, was eine Trophäe wert ist; ist davon nichts da, das Beste aus dem Rest */
   static List<Trophy> pick(List<Trophy> all) {
      all.sort((a, b) -> a.each != b.each ? Double.compare(b.each, a.each) : Integer.compare(b.rank, a.rank));
      List<Trophy> l = all.stream().filter(t -> t.rank >= 3 || t.each >= 1_000_000.0).toList();
      if (l.size() < 5) {
         l = all.subList(0, Math.min(all.size(), 9));
      }
      return new ArrayList<>(l.subList(0, Math.min(l.size(), MAX)));
   }

   static String pretty(String s) {
      if (s == null || s.isEmpty()) {
         return "";
      }
      StringBuilder b = new StringBuilder();
      for (String w : s.toLowerCase(Locale.ROOT).split("[_ ]+")) {
         if (!w.isEmpty()) {
            b.append(b.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
         }
      }
      return b.toString();
   }
}
