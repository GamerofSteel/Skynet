package net.skynet.slayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Drop-Chancen (Wiki, Basis ohne MF), automatisch auf den eigenen Verlauf geeicht (Faktor = beobachtet / erwartet,
 * enthält Magic Find), dazu Prognose, Pech-Meter, RNG-Meter-Simulation und Slayer-Vergleich.
 * Im RNG-Meter-Menü gelesene Werte (Config.meterGoal) haben Vorrang vor Schätzungen.
 */
public final class Odds {
   /** SLAYER|Item|minTier|Chance % (höchster Tier)|Chance % bei T4 (- = gleich) */
   private static final String TABLE = """
      REVENANT|Matcha Dye|1|0.001|0.0004
      REVENANT|Foul Flesh|2|10|-
      REVENANT|Undead Catalyst|2|1|-
      REVENANT|Revenant Catalyst|2|0.5|-
      REVENANT|Pestilence Rune|2|0.25|-
      REVENANT|Revenant Shard|3|1|-
      REVENANT|Smite VI|3|0.25|-
      REVENANT|Beheaded Horror|3|0.1|-
      REVENANT|Paragon Shard|4|0.2|0.1
      REVENANT|Snake Rune|4|0.15|-
      REVENANT|Festering Maggot|4|0.1|-
      REVENANT|Scythe Blade|4|0.2|0.1
      REVENANT|Revenant Viscera|5|10|-
      REVENANT|Shredded Sinew|5|0.1|-
      REVENANT|Severed Hand|5|0.075|-
      REVENANT|Warden Heart|5|0.02|-
      TARANTULA|Brick Red Dye|1|0.001|0.0004
      TARANTULA|Toxic Arrow Poison|2|5|-
      TARANTULA|Spider Catalyst|2|1|-
      TARANTULA|Bite Rune|2|0.25|-
      TARANTULA|Tarantula Catalyst|3|0.5|-
      TARANTULA|Bane of Arthropods VI|3|0.25|-
      TARANTULA|Fly Swatter|3|0.25|-
      TARANTULA|Tarantula Talisman|3|0.25|-
      TARANTULA|Paragon Shard|4|0.2|0.1
      TARANTULA|Darkness Within Rune|4|0.25|-
      TARANTULA|Vial of Venom|4|0.1|-
      TARANTULA|Digested Mosquito|4|0.1|-
      TARANTULA|Primordial Shard|5|1|-
      TARANTULA|Shriveled Wasp|5|0.2|-
      TARANTULA|Ensnared Snail|5|0.075|-
      TARANTULA|Primordial Eye|5|0.02|-
      TARANTULA|Tarantula Silk|5|5|-
      SVEN|Celeste Dye|1|0.001|0.0004
      SVEN|Hamster Wheel|2|5|-
      SVEN|Spirit Rune|2|0.25|-
      SVEN|Furball|3|1|-
      SVEN|Critical VI|3|0.25|-
      SVEN|Butcher VI|3|0.25|-
      SVEN|Red Claw Egg|3|0.2|-
      SVEN|Slayen't Ring|3|0.15|-
      SVEN|Paragon Shard|4|0.2|0.1
      SVEN|Couture Rune|4|0.15|-
      SVEN|Bowl of Fresh Air|4|0.1|-
      SVEN|Grizzly Salmon|4|0.1|-
      SVEN|Overflux Capacitor|4|0.1|-
      SVEN|Golden Tooth|5|10|-
      SVEN|Packmaster Shard|5|1|-
      SVEN|Ever Regenerating Heart|5|0.15|-
      SVEN|Nature Spirit|5|0.075|-
      SVEN|Pointy Eye|5|0.075|-
      SVEN|Soul of the Omega|5|0.03|-
      SVEN|Plasma Nucleus|5|0.02|-
      VOIDGLOOM|Byzantium Dye|1|0.0004|-
      VOIDGLOOM|Twilight Arrow Poison|2|5|-
      VOIDGLOOM|Summoning Eye|2|1|-
      VOIDGLOOM|Endersnake Rune|2|0.25|-
      VOIDGLOOM|Mana Steal I|3|2.5|-
      VOIDGLOOM|Transmission Tuner|3|2.5|-
      VOIDGLOOM|Null Atom|3|5|-
      VOIDGLOOM|Hazmat Enderman|3|1|-
      VOIDGLOOM|Big Brain III|3|0.25|-
      VOIDGLOOM|Pocket Espresso Machine|4|0.5|-
      VOIDGLOOM|Smarty Pants I|4|2|-
      VOIDGLOOM|End Rune|4|0.5|-
      VOIDGLOOM|Handy Blood Chalice|4|0.25|-
      VOIDGLOOM|Paragon Shard|4|0.1|-
      VOIDGLOOM|Sinful Dice|4|0.25|-
      VOIDGLOOM|Exceedingly Rare Ender Artifact Upgrade|4|0.05|-
      VOIDGLOOM|Etherwarp Merger|4|0.5|-
      VOIDGLOOM|Void Conqueror Enderman Skin|4|0.25|-
      VOIDGLOOM|Enchant Rune|4|0.075|-
      VOIDGLOOM|End Stone Idol|4|0.075|-
      VOIDGLOOM|Judgement Core|4|0.075|-
      INFERNO|Flame Dye|1|0.0004|-
      INFERNO|Enchanted Blaze Powder|2|5|-
      INFERNO|Bundle of Magma Arrows|2|5|-
      INFERNO|Lavatears Rune|2|2.5|-
      INFERNO|Mana Disintegrator|2|2.5|-
      INFERNO|Scorched Books|2|1|-
      INFERNO|Gabagool Distillate|2|5|-
      INFERNO|Kelvin Inverter|2|2.5|-
      INFERNO|Inferno Demonlord Shard|2|2|-
      INFERNO|Scorched Power Crystal|3|2.5|-
      INFERNO|Archfiend Dice|3|1|-
      INFERNO|Smoldering VI|3|0.25|-
      INFERNO|Paragon Shard|4|0.1|-
      INFERNO|Duplex I|4|2|-
      INFERNO|Fiery Burst Rune|4|0.25|-
      INFERNO|High Class Archfiend Dice|4|0.25|-
      INFERNO|Subzero Inverter|4|0.1|-
      INFERNO|Wilson's Engineering Plans|4|0.1|-
      INFERNO|Sharpness VII|4|0.05|-
      RIFTSTALKER|Sangria Dye|1|0.02|-
      RIFTSTALKER|Soultwist Rune|2|10|-
      RIFTSTALKER|Bubba Blister|2|7.5|-
      RIFTSTALKER|Fang-tastic Chocolate Chip|2|7.5|-
      RIFTSTALKER|Guardian Lucky Block|3|5|-
      RIFTSTALKER|McGrubber's Burger|4|2.5|-
      RIFTSTALKER|Unfanged Vampire Part|4|1|-
      """;

   public record Base(SlayerType t, String name, int minTier, double top, double t4) {
   }

   private static final Map<String, Base> BASE = new HashMap<>();
   private static final Map<SlayerType, List<Base>> BY_TYPE = new HashMap<>();

   static {
      for (String line : TABLE.strip().split("\n")) {
         String[] p = line.strip().split("\\|");
         SlayerType t = SlayerType.valueOf(p[0]);
         double top = Double.parseDouble(p[3]) / 100.0;
         double t4 = p[4].equals("-") ? top : Double.parseDouble(p[4]) / 100.0;
         Base b = new Base(t, p[1], Integer.parseInt(p[2]), top, t4);
         BASE.put(key(t, p[1]), b);
         BY_TYPE.computeIfAbsent(t, k -> new ArrayList<>()).add(b);
      }
   }

   private Odds() {
   }

   static String key(SlayerType t, String name) {
      return t.name() + "|" + name.toLowerCase(Locale.ROOT);
   }

   public static List<Base> table(SlayerType t) {
      return BY_TYPE.getOrDefault(t, List.of());
   }

   public static Base base(SlayerType t, String name) {
      return t == null || name == null ? null : BASE.get(key(t, name));
   }

   /** Höchster Tier des Slayers (Voidgloom/Inferno: T4). */
   public static int topTier(SlayerType t) {
      return t == SlayerType.VOIDGLOOM || t == SlayerType.INFERNO ? 4 : 5;
   }

   /** Slayer-XP (= RNG-Meter-XP) pro Kill. */
   public static double xpPerKill(SlayerType t, int tier) {
      int[] xp = t == SlayerType.RIFTSTALKER ? new int[]{10, 25, 60, 120, 150} : new int[]{5, 25, 100, 500, 1500};
      return xp[Math.max(0, Math.min(4, tier - 1))];
   }

   /** Meist gespielter Tier aus dem Kill-Verlauf (sonst höchster). */
   public static int tier(SlayerType t) {
      return (int)cached("t" + t.name(), () -> tier0(t));
   }

   static int tier0(SlayerType t) {
      int[] n = new int[6];
      for (Config.Kill k : new ArrayList<>(Config.D.kills)) {
         if (k != null && t.name().equals(k.slayer) && k.tier >= 1 && k.tier <= 5) {
            n[k.tier]++;
         }
      }
      int best = topTier(t);
      int max = 0;
      for (int i = 1; i <= 5; i++) {
         if (n[i] > max) {
            max = n[i];
            best = i;
         }
      }
      return best;
   }

   static double baseAt(Base b, int tier) {
      if (tier < b.minTier()) {
         return 0.0;
      }
      return tier >= 5 || b.t4() == b.top() ? b.top() : b.t4();
   }

   private static final Map<String, double[]> CACHE = new HashMap<>();

   /** 5 s Cache: Faktor und Tier laufen jeden Frame durch Kill- und Drop-Listen. */
   private static double cached(String k, java.util.function.DoubleSupplier f) {
      long now = System.currentTimeMillis();
      synchronized (CACHE) {
         double[] c = CACHE.get(k);
         if (c != null && now - (long)c[1] < 5000L) {
            return c[0];
         }
      }
      double v = f.getAsDouble();
      synchronized (CACHE) {
         CACHE.put(k, new double[]{v, now});
      }
      return v;
   }

   private static final Map<String, Object[]> OBJ = new HashMap<>();

   /** 5 s Cache für Listen (Meter-Simulation, Vergleich): sonst jeden Frame neu. */
   @SuppressWarnings("unchecked")
   private static <T> T cachedObj(String k, java.util.function.Supplier<T> f) {
      long now = System.currentTimeMillis();
      synchronized (OBJ) {
         Object[] c = OBJ.get(k);
         if (c != null && now - (Long)c[1] < 5000L) {
            return (T)c[0];
         }
      }
      T v = f.get();
      synchronized (OBJ) {
         OBJ.put(k, new Object[]{v, now});
      }
      return v;
   }

   public static void invalidate() {
      synchronized (OBJ) {
         OBJ.clear();
      }
      synchronized (CACHE) {
         CACHE.clear();
      }
   }

   /** Beobachtet / erwartet über alle Tabellen-Drops (ohne manuell nachgetragene): enthält MF. 1.0 bei zu wenig Daten. */
   public static double factor(SlayerType t) {
      return cached("f" + t.name(), () -> factor0(t));
   }

   static double factor0(SlayerType t) {
      int kills = Slayer.kills(t);
      if (kills < 50) {
         return 1.0;
      }
      int tier = tier(t);
      double expected = 0.0;
      int seen = 0;
      for (Base b : table(t)) {
         double p = baseAt(b, tier);
         if (p <= 0.0 || p > 0.01) {
            continue; // nur seltene Drops (≤ 1 %): um die geht es in Prognose und Pech-Meter
         }
         expected += p * kills;
         for (Config.Drop d : new ArrayList<>(Config.D.drops)) {
            if (d != null && !d.manual && t.name().equals(d.slayer) && d.name.equalsIgnoreCase(b.name())) {
               seen++;
            }
         }
      }
      if (expected < 8.0 || seen < 5) {
         return 1.0;
      }
      return Math.max(1.0, Math.min(6.0, seen / expected));
   }

   /** Chance pro Boss (0..1) für den eigenen Tier, mit Eich-Faktor. */
   public static double chance(SlayerType t, String name) {
      Base b = base(t, name);
      if (b == null) {
         return Double.NaN;
      }
      return Math.min(1.0, baseAt(b, tier(t)) * factor(t));
   }

   /** Rang laut SkyNet-Drop-Liste, sonst aus der Chance geschätzt (unbekannte Drops fielen sonst aus dem Pech-Meter). */
   public static int rank(SlayerType t, String name) {
      SlayerType.DropInfo di = SlayerType.info(name);
      if (di != null) {
         return di.rank();
      }
      Base b = base(t, name);
      double p = b == null ? 1.0 : b.top();
      return p <= 0.001 ? 4 : p <= 0.01 ? 3 : p <= 0.05 ? 2 : 1;
   }

   /** Summierte Chance aller Drops ab Rang minRank (nur Drops mit bekannter Chance). */
   public static double chanceRank(SlayerType t, int minRank) {
      double q = 1.0;
      for (Base b : table(t)) {
         if (rank(t, b.name()) >= minRank) {
            double p = chance(t, b.name());
            if (p > 0.0) {
               q *= 1.0 - p;
            }
         }
      }
      return 1.0 - q;
   }

   /** Pech-Meter: Anteil der Spieler, die nach n Bossen schon einen Drop hätten (0..1). */
   public static double unlucky(double p, long n) {
      if (!(p > 0.0) || n <= 0) {
         return 0.0;
      }
      return 1.0 - Math.pow(1.0 - p, n);
   }

   /** Wahrscheinlichkeit für mindestens einen Drop in k weiteren Bossen. */
   public static double within(double p, double k) {
      return !(p > 0.0) || k <= 0 ? 0.0 : 1.0 - Math.pow(1.0 - p, k);
   }

   /**
    * Erwartete Bosse bis zum Drop mit RNG-Meter: Chance steigt mit gespeicherter XP auf bis zu 3× (Basis × (1 + min(2·S/R, 2))),
    * bei voller Leiste garantiert. stored = schon gespeicherte XP.
    */
   public static double expectedWithMeter(double p, double goal, double xpPerKill, double stored) {
      if (!(p > 0.0) || !(goal > 0.0) || !(xpPerKill > 0.0)) {
         return Double.NaN;
      }
      double surv = 1.0;
      double e = 0.0;
      double s = Math.max(0.0, stored);
      for (int k = 0; k < 2000000 && surv > 1e-12; k++) {
         e += surv;
         if (s + xpPerKill >= goal) {
            break; // dieser Kill füllt die Leiste → garantiert
         }
         double pk = Math.min(1.0, p * (1.0 + Math.min(2.0 * s / goal, 2.0)));
         surv *= 1.0 - pk;
         s += xpPerKill;
      }
      return e;
   }

   /** Gelernte oder gewählte Meter-Anforderung (XP), sonst NaN. */
   public static double meterGoal(SlayerType t, String name) {
      Config.Stat s = Config.stat(t);
      if (name.equalsIgnoreCase(s.rngItem) && s.rngGoal > 0L) {
         return s.rngGoal;
      }
      Long g = Config.D.meterGoal == null ? null : Config.D.meterGoal.get(key(t, name));
      return g != null && g > 0L ? g : Double.NaN;
   }

   /** Typische Zykluszeit pro Boss (ms): Median der Abstände aufeinanderfolgender Kills (< 10 min). */
   public static long cycleMs(SlayerType t) {
      List<Long> at = new ArrayList<>();
      for (Config.Kill k : new ArrayList<>(Config.D.kills)) {
         if (k != null && t.name().equals(k.slayer) && k.at > 0L) {
            at.add(k.at);
         }
      }
      at.sort(Long::compare);
      List<Long> gaps = new ArrayList<>();
      for (int i = 1; i < at.size(); i++) {
         long d = at.get(i) - at.get(i - 1);
         if (d > 5000L && d < 600000L) {
            gaps.add(d);
         }
      }
      if (gaps.size() < 3) {
         return -1L;
      }
      gaps.sort(Long::compare);
      return gaps.get(gaps.size() / 2);
   }

   /** Bosse pro Stunde (NaN ohne Daten). */
   public static double killsPerHour(SlayerType t) {
      long c = (long)cached("c" + t.name(), () -> cycleMs(t));
      return c > 0L ? 3600000.0 / c : Double.NaN;
   }

   public record MeterPick(Base base, double price, double p, double eNo, double eMeter, double gainPerHour, double goal) {
   }

   /** Bester RNG-Meter: Mehrwert pro Stunde gegenüber ohne Meter, absteigend. Nur Drops mit bekanntem Preis und Ziel. */
   public static List<MeterPick> meterPicks(SlayerType t) {
      return cachedObj("m" + t.name(), () -> meterPicks0(t));
   }

   static List<MeterPick> meterPicks0(SlayerType t) {
      List<MeterPick> out = new ArrayList<>();
      int tier = tier(t);
      double xp = xpPerKill(t, tier);
      double kph = killsPerHour(t);
      for (Base b : table(t)) {
         double p = chance(t, b.name());
         if (!(p > 0.0) || p >= 0.05) {
            continue; // häufige Drops lohnen keinen Meter
         }
         double goal = meterGoal(t, b.name());
         double price = SkyItems.price(b.name(), SkyItems.idOf(b.name()));
         double eNo = 1.0 / p;
         double eM = expectedWithMeter(p, goal, xp, 0.0);
         double gain = Double.isNaN(eM) || Double.isNaN(price) || Double.isNaN(kph) ? Double.NaN : price * (1.0 / eM - p) * kph;
         out.add(new MeterPick(b, price, p, eNo, eM, gain, goal));
      }
      out.sort((a, c) -> {
         boolean na = Double.isNaN(a.gainPerHour());
         boolean nc = Double.isNaN(c.gainPerHour());
         if (na != nc) {
            return na ? 1 : -1;
         }
         if (na) {
            double va = Double.isNaN(a.price()) ? 0.0 : a.price() * a.p();
            double vc = Double.isNaN(c.price()) ? 0.0 : c.price() * c.p();
            return Double.compare(vc, va);
         }
         return Double.compare(c.gainPerHour(), a.gainPerHour());
      });
      return out;
   }

   public record Compare(SlayerType t, int tier, int kills, double kph, double profitPerKill, double perHour) {
   }

   /** Slayer-Vergleich aus eigenen Daten: Profit pro Boss (Einnahmen − Kosten, gesamt) × Bosse pro Stunde. */
   public static List<Compare> compare() {
      return cachedObj("cmp", Odds::compare0);
   }

   static List<Compare> compare0() {
      List<Compare> out = new ArrayList<>();
      for (SlayerType t : SlayerType.values()) {
         int kills = Slayer.kills(t);
         if (kills <= 0) {
            continue;
         }
         double[] m = Profit.money(t);
         double ppk = (m[1] - m[0]) / kills;
         double kph = killsPerHour(t);
         out.add(new Compare(t, tier(t), kills, kph, ppk, Double.isNaN(kph) ? Double.NaN : ppk * kph));
      }
      out.sort((a, b) -> {
         double va = Double.isNaN(a.perHour()) ? -1e18 : a.perHour();
         double vb = Double.isNaN(b.perHour()) ? -1e18 : b.perHour();
         return Double.compare(vb, va);
      });
      return out;
   }
}
