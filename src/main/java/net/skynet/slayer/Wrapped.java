package net.skynet.slayer;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.skynet.common.DropLog;

/** Zahlen für SkyNet Wrapped: sammelt und rechnet, zeichnet nichts. */
final class Wrapped {
   /** Ein Drop oder eine Sammelzeile; at = 0: Zeitpunkt unbekannt, each = Preis pro Stück oder 0 */
   record Drop(String name, String id, String src, String from, int rank, long count, long at, double each, boolean own) {
      double worth() {
         return this.each * this.count;
      }
   }

   record Kill(SlayerType type, int tier, long at) {
   }

   record Part(String name, long n) {
   }

   static final class Data {
      long from;
      long to;
      long drops;
      double worth;
      final long[] byRank = new long[6];
      /** wertvollster einzelner Drop */
      Drop best;
      /** je Item zusammengezählt, größter Gesamtwert zuerst */
      List<Drop> top = List.of();
      /** je Item zusammengezählt, größter Stückpreis zuerst */
      List<Drop> show = List.of();
      List<Part> bosses = List.of();
      long bossTotal;
      SlayerType boss;
      long free;
      double saved;
      /** Anteil der Spieler mit weniger Glück (0..1) oder -1 */
      double luck = -1.0;
      double expected;
      long got;
      int luckKills;
      double mf;
      long burrows;
      long chains;
      long mobTotal;
      long dianaDrops;
      List<Part> mobs = List.of();
      long creatures;
      List<Part> fish = List.of();
      long loot;
      List<Part> floors = List.of();
      /** Drops je Uhrzeit */
      final int[] hours = new int[24];
      int timed;
      int peak;
      int days;
      int span;
      int streak;
      LocalDate bestDay;
      double bestDayWorth;
      long bestDayDrops;
      String title = "";
      String why = "";

      boolean empty() {
         return this.drops == 0L && this.bossTotal == 0L && this.burrows == 0L && this.creatures == 0L;
      }
   }

   /** Was die Module gespeichert haben */
   static final class Raw {
      final List<Drop> drops = new ArrayList<>();
      final List<Kill> kills = new ArrayList<>();
      final Map<SlayerType, Long> bosses = new HashMap<>();
      long free;
      double saved;
      /** Magic Find je Slayer, soweit schon eine Drop-Zeile damit im Chat stand */
      final Map<SlayerType, Double> mf = new HashMap<>();
      long burrows;
      long chains;
      final Map<String, Long> mobs = new HashMap<>();
      final Map<String, Long> fish = new HashMap<>();
      long creatures;
   }

   private static final Pattern MF = Pattern.compile("(?i)\\(\\+([\\d,.]+)%?[^()]*magic\\s*find\\)");

   private Wrapped() {
   }

   /** Magic Find aus einer Drop-Zeile oder 0 */
   static double mf(String line) {
      Matcher m = MF.matcher(line);
      if (!m.find()) {
         return 0.0;
      }
      try {
         return Double.parseDouble(m.group(1).replace(",", ""));
      } catch (NumberFormatException e) {
         return 0.0;
      }
   }

   private static void part(String what, Runnable r) {
      net.skynet.Safe.run("wrapped " + what, r);
   }

   static Data collect() {
      Raw r = new Raw();
      Map<String, Object[]> known = new HashMap<>(); // Name -> ID und Preis, sonst tausendfach nachgeschlagen
      part("slayer", () -> {
         for (Config.Drop d : List.copyOf(Config.D.drops)) {
            Object[] k = known.computeIfAbsent(d.name + "|" + d.id, x -> look(d.name, d.id));
            int n = Math.max(1, d.count);
            double each = d.value > 0.0 ? d.value / n : (Double)k[1];
            SlayerType t = type(d.slayer);
            r.drops.add(new Drop(d.name, (String)k[0], "slayer", t == null ? "" : t.name(), d.rank, n, d.manual ? 0L : d.at, each, !d.manual));
         }
         for (Config.Kill k : List.copyOf(Config.D.kills)) {
            SlayerType t = type(k.slayer);
            if (t != null && k.at > 0L) {
               r.kills.add(new Kill(t, k.tier, k.at));
            }
         }
         for (Map.Entry<String, Integer> e : Map.copyOf(Config.D.killCount).entrySet()) {
            SlayerType t = type(e.getKey());
            if (t != null) {
               r.bosses.merge(t, (long)e.getValue(), Long::sum);
            }
         }
         for (int n : Config.D.cocoonCount.values()) {
            r.free += n;
         }
         for (long n : Config.D.cocoonSaved.values()) {
            r.saved += n;
         }
         for (Map.Entry<String, Double> e : Map.copyOf(Config.D.mfSeen).entrySet()) {
            SlayerType t = type(e.getKey());
            if (t != null && e.getValue() > 0.0) {
               r.mf.put(t, e.getValue());
            }
         }
      });
      part("diana", () -> {
         net.skynet.diana.Config.Data c = net.skynet.diana.Config.D;
         for (net.skynet.diana.Config.Drop d : List.copyOf(c.drops)) {
            Object[] k = known.computeIfAbsent(d.name + "|" + d.id, x -> look(d.name, d.id));
            r.drops.add(new Drop(d.name, (String)k[0], "diana", d.mob == null ? "" : d.mob, d.rank, 1L, d.manual ? 0L : d.at, (Double)k[1], !d.manual));
         }
         r.burrows = c.burrows;
         r.chains = c.chains;
         for (Map.Entry<String, Integer> e : Map.copyOf(c.kills).entrySet()) {
            r.mobs.merge(e.getKey(), (long)e.getValue(), Long::sum);
         }
      });
      part("fishing", () -> {
         net.skynet.fishing.FishingConfig.Data c = net.skynet.fishing.FishingConfig.D;
         r.creatures = c.total;
         r.fish.putAll(Map.copyOf(c.caught));
      });
      part("dungeons", () -> net.skynet.dungeons.Gamble.owned((name, id, rank, floor, n) -> {
         Object[] k = known.computeIfAbsent(name + "|" + id, x -> look(name, id));
         r.drops.add(new Drop(name, (String)k[0], "dungeons", floor, rank, n, 0L, (Double)k[1], true));
      }));
      for (String s : new String[]{"fishing", "mining", "farming", "foraging"}) {
         part(s, () -> {
            for (DropLog.Entry e : List.copyOf(DropLog.map(s).values())) {
               Object[] k = known.computeIfAbsent(e.name + "|", x -> look(e.name, null));
               r.drops.add(new Drop(e.name, (String)k[0], s, "", Trophies.rank(e.tier), e.count, 0L, (Double)k[1], true));
            }
         });
      }
      return build(r, ZoneId.systemDefault());
   }

   private static Object[] look(String name, String id) {
      String i = Trophies.id(name, id);
      return new Object[]{i, Trophies.price(name, i)};
   }

   private static SlayerType type(String s) {
      try {
         return s == null || s.isEmpty() ? null : SlayerType.valueOf(s);
      } catch (IllegalArgumentException e) {
         return null;
      }
   }

   static Data build(Raw r, ZoneId zone) {
      Data d = new Data();
      Map<String, Drop> sum = new LinkedHashMap<>();
      Map<LocalDate, double[]> byDay = new TreeMap<>();
      Map<String, Long> floors = new HashMap<>();
      for (Drop x : r.drops) {
         if (x.name == null || x.name.isBlank() || x.count <= 0L) {
            continue;
         }
         d.drops += x.count;
         d.worth += x.worth();
         d.byRank[Math.max(1, Math.min(5, x.rank))] += x.count;
         if (x.each > 0.0 && (d.best == null || x.each > d.best.each)) {
            d.best = x;
         }
         sum.merge(x.name.toLowerCase(Locale.ROOT), x, Wrapped::add);
         if (x.src.equals("diana")) {
            d.dianaDrops += x.count;
         } else if (x.src.equals("dungeons")) {
            d.loot += x.count;
            floors.merge(x.from, x.count, Long::sum);
         }
         if (x.at > 0L) {
            ZonedDateTime z = Instant.ofEpochMilli(x.at).atZone(zone);
            d.hours[z.getHour()]++;
            d.timed++;
            double[] v = byDay.computeIfAbsent(z.toLocalDate(), k -> new double[2]);
            v[0] += x.worth();
            v[1] += x.count;
            d.from = d.from == 0L ? x.at : Math.min(d.from, x.at);
            d.to = Math.max(d.to, x.at);
         }
      }
      for (Kill k : r.kills) {
         d.from = d.from == 0L ? k.at : Math.min(d.from, k.at);
         d.to = Math.max(d.to, k.at);
      }
      List<Drop> all = new ArrayList<>(sum.values());
      all.sort(Comparator.comparingDouble(Drop::worth).thenComparingInt(Drop::rank).reversed());
      d.top = List.copyOf(all.subList(0, Math.min(5, all.size())));
      all.sort(Comparator.comparingDouble(Drop::each).thenComparingInt(Drop::rank).reversed());
      d.show = List.copyOf(all.subList(0, Math.min(14, all.size())));

      List<Part> bosses = new ArrayList<>();
      for (Map.Entry<SlayerType, Long> e : r.bosses.entrySet()) {
         if (e.getValue() > 0L) {
            bosses.add(new Part(e.getKey().name(), e.getValue()));
            d.bossTotal += e.getValue();
         }
      }
      d.bosses = sorted(bosses);
      d.boss = d.bosses.isEmpty() ? null : type(d.bosses.get(0).name);
      d.free = r.free;
      d.saved = r.saved;
      d.burrows = r.burrows;
      d.chains = r.chains;
      d.mobs = sorted(parts(r.mobs));
      d.mobTotal = d.mobs.stream().mapToLong(Part::n).sum();
      d.fish = sorted(parts(r.fish));
      d.creatures = Math.max(r.creatures, d.fish.stream().mapToLong(Part::n).sum());
      d.floors = sorted(parts(floors));
      days(d, byDay);
      luck(d, r);
      title(d);
      return d;
   }

   private static Drop add(Drop a, Drop b) {
      long n = a.count + b.count;
      return new Drop(a.name, a.id == null || a.id.isEmpty() ? b.id : a.id, a.src, a.from, Math.max(a.rank, b.rank), n, Math.max(a.at, b.at), (a.worth() + b.worth()) / n, a.own);
   }

   private static List<Part> parts(Map<String, Long> m) {
      List<Part> l = new ArrayList<>();
      for (Map.Entry<String, Long> e : m.entrySet()) {
         if (e.getKey() != null && !e.getKey().isBlank() && e.getValue() != null && e.getValue() > 0L) {
            l.add(new Part(e.getKey(), e.getValue()));
         }
      }
      return l;
   }

   private static List<Part> sorted(List<Part> l) {
      l.sort(Comparator.comparingLong(Part::n).reversed().thenComparing(Part::name));
      return List.copyOf(l);
   }

   private static void days(Data d, Map<LocalDate, double[]> byDay) {
      for (int h = 0; h < 24; h++) {
         if (d.hours[h] > d.hours[d.peak]) {
            d.peak = h;
         }
      }
      LocalDate last = null;
      int run = 0;
      for (Map.Entry<LocalDate, double[]> e : byDay.entrySet()) {
         run = last != null && last.plusDays(1L).equals(e.getKey()) ? run + 1 : 1;
         last = e.getKey();
         d.streak = Math.max(d.streak, run);
         double[] v = e.getValue();
         if (d.bestDay == null || v[0] > d.bestDayWorth || v[0] == d.bestDayWorth && v[1] > d.bestDayDrops) {
            d.bestDay = e.getKey();
            d.bestDayWorth = v[0];
            d.bestDayDrops = (long)v[1];
         }
      }
      d.days = byDay.size();
      if (last != null) {
         LocalDate first = byDay.keySet().iterator().next();
         d.span = (int)ChronoUnit.DAYS.between(first, last) + 1;
      }
   }

   /**
    * Wie viele von 100 Spielern hätten mit denselben Bossen weniger seltene Drops? Gerechnet mit den Grundchancen aus dem
    * Wiki und Magic Find, nicht mit Odds.chance: das ist auf die eigenen Drops geeicht und ergäbe immer etwa 50.
    */
   private static void luck(Data d, Raw r) {
      long since = Long.MAX_VALUE;
      for (Kill k : r.kills) {
         since = Math.min(since, k.at);
      }
      double lambda = 0.0, sum = 0.0;
      int n = 0;
      for (Kill k : r.kills) {
         Double mf = r.mf.get(k.type);
         if (mf == null) {
            continue;
         }
         n++;
         sum += mf;
         for (Odds.Base b : Odds.table(k.type)) {
            double p = k.tier < b.minTier() ? 0.0 : Odds.baseAt(b, k.tier);
            if (p > 0.0 && p <= RARE) {
               lambda += p * (1.0 + mf / 100.0);
            }
         }
      }
      long got = 0L;
      for (Drop x : r.drops) {
         SlayerType t = x.src.equals("slayer") && x.own && x.at >= since ? type(x.from) : null;
         Odds.Base b = t == null || !r.mf.containsKey(t) ? null : Odds.base(t, x.name);
         if (b != null && b.top() <= RARE) {
            got++; // Drops zählen, nicht Stück: „2x Revenant Shard“ ist einmal Glück
         }
      }
      if (n >= 50 && lambda >= 2.0) {
         d.expected = lambda;
         d.got = got;
         d.luckKills = n;
         d.mf = sum / n;
         d.luck = below(got, lambda);
      }
   }

   private static final double RARE = 0.01;

   /** Anteil einer Poisson-Verteilung unter k, Gleichstand halb gezählt */
   static double below(long k, double lambda) {
      double p = Math.exp(-lambda);
      double s = 0.0;
      for (long i = 0L; i < k; i++) {
         s += p;
         p *= lambda / (i + 1L);
      }
      return Math.max(0.0, Math.min(1.0, s + p / 2.0));
   }

   private static void title(Data d) {
      // grobe Minuten je Tätigkeit, nur um die wichtigste zu finden
      double slayer = d.bossTotal * 1.5, diana = d.burrows * 0.3, fishing = d.creatures * 0.4, dungeons = d.loot * 8.0;
      double max = Math.max(Math.max(slayer, diana), Math.max(fishing, dungeons));
      String who, why;
      if (max <= 0.0) {
         who = "Loot Goblin";
         why = count(d.drops, "drop") + " and still counting";
      } else if (max == slayer) {
         who = switch (d.boss) {
            case REVENANT -> "Gravekeeper";
            case TARANTULA -> "Web Burner";
            case SVEN -> "Pack Leader";
            case VOIDGLOOM -> "Void Walker";
            case INFERNO -> "Flame Tamer";
            default -> "Vampire Hunter";
         };
         why = d.boss.display + " fell " + (d.bosses.get(0).n == 1L ? "once" : number(d.bosses.get(0).n) + " times");
      } else if (max == diana) {
         who = "Burrow Hunter";
         why = count(d.burrows, "burrow") + " had no chance";
      } else if (max == fishing) {
         who = "Deep Sea Legend";
         why = count(d.creatures, "sea creature") + " took the bait";
      } else {
         who = "Dungeon Master";
         why = count(d.loot, "dungeon drop") + " made it home";
      }
      if (d.timed >= 20) {
         int h = d.peak;
         String when = h < 5 || h >= 22 ? "Midnight" : h < 10 ? "Dawn" : h < 17 ? "Daylight" : "Evening";
         d.title = "The " + when + " " + who;
         d.why = why + ", and " + clock(h) + " was your lucky hour.";
      } else {
         d.title = "The " + who;
         d.why = why + ".";
      }
   }

   static String clock(int h) {
      return (h < 10 ? "0" : "") + h + ":00";
   }

   /** „1 drop“, „1,204 drops“ */
   static String count(long n, String one) {
      return number(n) + " " + one + (n == 1L ? "" : "s");
   }

   static String number(long n) {
      return String.format(Locale.ROOT, "%,d", n);
   }
}
