package net.skynet.accessory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Rechnet aus, was fehlt, welche Upgrades gehen und was ein Punkt Accessory Power (MP) dabei kostet. Je Reihe zählt nur die höchste
 * Stufe; Vorstufen eines vorhandenen Teils tauchen deshalb nie auf. Ohne Minecraft-Klassen, damit man es ohne Spiel prüfen kann.
 */
public final class AccCalc {
   public static final String RECOMB = "RECOMBOBULATOR_3000";
   public static final String THUNDER = "THUNDER_IN_A_BOTTLE";
   private static final String COIN = "SKYBLOCK_COIN";
   private static final List<String> TIERS = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE");
   private static final Map<String, Integer> MP = Map.of("COMMON", 3, "UNCOMMON", 5, "RARE", 8, "EPIC", 12, "LEGENDARY", 16, "MYTHIC", 22, "DIVINE", 22,
      "SPECIAL", 3, "VERY_SPECIAL", 5);
   /** Kram aus der Welt ohne Marktpreis: kostet praktisch nichts. */
   private static final Set<String> CHEAP = Set.of("BREAD", "CHEST", "COOKED_BEEF", "LAVA_BUCKET", "LEAVES", "MILK_BUCKET", "GOLD_SWORD", "BUILDER_LETTUCE",
      "BUILDER_ONION", "CHEESE_FUEL");

   /** Preise, Namen und die Liste aller Accessoires kommen von außen. */
   public interface Market {
      /** Sofortkauf (Bazaar oder Lowest BIN) in Coins, &lt;= 0 = gerade nicht zu kaufen. */
      double buy(String id);

      String name(String id);

      /** Grundseltenheit, null = unbekannt. */
      String tier(String id);

      Collection<String> all();

      /** Ist der Händler gerade da? */
      default boolean open(String npc) {
         return true;
      }
   }

   /** Ein vorhandenes Teil. bag = liegt in der Tasche (nur dann zählt es), charge = fehlende Gewitterflaschen bis zur nächsten Seltenheit. */
   public record Own(String id, String tier, boolean recomb, int mp, boolean bag, int charge) {
   }

   public enum Kind {
      FREE, NEW, UPGRADE, RECOMB, CHARGE
   }

   /** Zutat eines Weges; coins = Preis der ganzen Menge, -1 = kein Coin-Preis, have = hast du schon. */
   public record Part(String id, double count, double coins, boolean have) {
   }

   /** how: b kaufen, c Werkbank, f Forge, a Amboss, n Händler, r Recombobulator, i aus dem Inventar. extra = was keinen Coin-Preis hat. */
   public record Cost(double coins, Map<String, Double> extra, char how, String who, List<Part> parts, boolean recomb) {
      public boolean known() {
         return this.extra.isEmpty();
      }
   }

   /** Ein Vorschlag. tier = Seltenheit danach, cost = null: gerade nirgends zu bekommen. */
   public record Step(Kind kind, String id, String name, String tier, int gain, Cost cost, Own from, String family) {
      /** Coins pro MP, NaN ohne Coin-Preis. */
      public double perMp() {
         return this.cost != null && this.cost.known() && this.gain > 0 ? this.cost.coins / this.gain : Double.NaN;
      }

      public boolean priced() {
         return this.cost != null && this.cost.known();
      }
   }

   /** power = was die Tasche gerade bringt, idle = Teile in der Tasche, die wegen einer besseren Stufe nichts zählen. */
   public record Result(int power, List<Step> steps, List<Own> counting, List<Own> idle) {
      public int count(Kind k) {
         int n = 0;
         for (Step s : this.steps) {
            n += s.kind == k ? 1 : 0;
         }
         return n;
      }
   }

   private final Market market;

   public AccCalc(Market market) {
      this.market = market;
   }

   // ---------- Seltenheit und Power ----------

   public static String up(String t) {
      if ("SPECIAL".equals(t)) {
         return "VERY_SPECIAL";
      }
      int i = TIERS.indexOf(t);
      return i >= 0 && i < TIERS.size() - 1 ? TIERS.get(i + 1) : t;
   }

   /** Power einer Seltenheit; Hegemony zählt doppelt. */
   public static int power(String id, String tier) {
      int p = tier == null ? 0 : MP.getOrDefault(tier, 0);
      return "HEGEMONY_ARTIFACT".equals(id) ? p * 2 : p;
   }

   public String tier(String id) {
      String t = this.market.tier(id);
      if (t == null || t.isEmpty()) {
         t = AccData.info(id).tier();
      }
      return t == null ? "COMMON" : t;
   }

   private AccData.Spot spot(String id) {
      return AccData.spot(id, this.market.name(id));
   }

   // ---------- Auswertung ----------

   /** Je Reihe das eine Teil, das zählt: höchste Stufe, bei Gleichstand mehr Power. */
   Map<String, Own> best(Collection<Own> owned, boolean bagOnly) {
      Map<String, Own> m = new LinkedHashMap<>();
      for (Own o : owned) {
         if (bagOnly && !o.bag) {
            continue;
         }
         AccData.Spot s = this.spot(o.id);
         Own b = m.get(s.family());
         if (b == null || this.better(o, s.rank(), b)) {
            m.put(s.family(), o);
         }
      }
      return m;
   }

   private boolean better(Own o, int rank, Own than) {
      int r = this.spot(than.id).rank();
      return rank != r ? rank > r : o.mp != than.mp ? o.mp > than.mp : o.bag && !than.bag;
   }

   public Result run(Collection<Own> owned) {
      Map<String, Own> have = this.best(owned, false);
      Map<String, Own> bag = this.best(owned, true);
      int power = 0;
      for (Own o : bag.values()) {
         power += o.mp;
      }
      List<Own> idle = new ArrayList<>();
      for (Own o : owned) {
         if (o.bag && bag.get(this.spot(o.id).family()) != o) {
            idle.add(o);
         }
      }
      Map<String, Map<String, Integer>> stock = this.stock(owned);
      Map<String, Step> perFamily = new LinkedHashMap<>();
      List<Step> out = new ArrayList<>();
      for (Map.Entry<String, Own> e : have.entrySet()) {
         Own o = e.getValue();
         Own b = bag.get(e.getKey());
         int gain = o.mp - (b == null ? 0 : b.mp);
         if (!o.bag && gain > 0) {
            out.add(new Step(Kind.FREE, o.id, this.market.name(o.id), o.tier, gain, new Cost(0.0, Map.of(), 'i', "", List.of(), false), b, e.getKey()));
         }
      }
      for (String id : this.market.all()) {
         if (AccData.gone(id)) {
            continue;
         }
         AccData.Spot s = this.spot(id);
         Step st = this.step(id, s, have.get(s.family()), stock.getOrDefault(s.family(), Map.of()));
         if (st == null || st.cost == null && !AccData.known(id)) {
            continue; // unbekanntes Teil ohne Angebot: vermutlich noch nicht im Spiel
         }
         Step old = perFamily.get(s.family());
         if (old == null || this.prefer(st, s.rank(), old)) {
            perFamily.put(s.family(), st);
         }
      }
      out.addAll(perFamily.values());
      double rec = this.market.buy(RECOMB);
      for (Map.Entry<String, Own> e : have.entrySet()) {
         Own o = e.getValue();
         if (!o.recomb && o.mp > 0 && !AccData.info(o.id).noRecomb()) {
            String t = up(o.tier);
            int gain = power(o.id, t) - power(o.id, o.tier);
            if (gain > 0) {
               Cost c = rec > 0.0 ? new Cost(rec, Map.of(), 'r', "", List.of(new Part(RECOMB, 1, rec, false)), true) : null;
               out.add(new Step(Kind.RECOMB, o.id, this.market.name(o.id), t, gain, c, o, e.getKey()));
            }
         }
         if (o.charge > 0) {
            String t = up(o.tier);
            int gain = power(o.id, t) - power(o.id, o.tier);
            if (gain > 0) {
               double p = this.market.buy(THUNDER);
               Cost c = p > 0.0 ? new Cost(p * o.charge, Map.of(), 'a', "", List.of(new Part(THUNDER, o.charge, p * o.charge, false)), false)
                  : new Cost(0.0, Map.of(THUNDER, (double)o.charge), 'a', "", List.of(new Part(THUNDER, o.charge, -1.0, false)), false);
               out.add(new Step(Kind.CHARGE, o.id, this.market.name(o.id), t, gain, c, o, e.getKey()));
            }
         }
      }
      out.sort(ORDER);
      return new Result(power, out, new ArrayList<>(bag.values()), idle);
   }

   /** Erst das Günstigste pro MP, dann was andere Währungen kostet, zuletzt was es nicht zu kaufen gibt. */
   public static final Comparator<Step> ORDER = Comparator.comparingInt((Step s) -> s.priced() ? 0 : s.cost != null ? 1 : 2)
      .thenComparingDouble(s -> s.priced() ? s.perMp() : 0.0).thenComparing(s -> -s.gain).thenComparing(Step::name);

   private boolean prefer(Step a, int rank, Step b) {
      int ga = a.priced() ? 0 : a.cost != null ? 1 : 2;
      int gb = b.priced() ? 0 : b.cost != null ? 1 : 2;
      if (ga != gb) {
         return ga < gb;
      }
      if (ga == 0 && a.perMp() != b.perMp()) {
         return a.perMp() < b.perMp();
      }
      return rank < this.spot(b.id).rank();
   }

   /** Alle höheren Stufen derselben Reihe mit Preis, für die Einzelansicht. */
   public List<Step> ladder(String family, Collection<Own> owned) {
      Own h = this.best(owned, false).get(family);
      Map<String, Integer> stock = this.stock(owned).getOrDefault(family, Map.of());
      List<Step> out = new ArrayList<>();
      for (String id : AccData.ladder(family)) {
         Step s = this.step(id, this.spot(id), h, stock);
         if (s != null) {
            out.add(s);
         }
      }
      return out;
   }

   /** Vorhandene Stücke je Reihe: dürfen beim Herstellen der nächsten Stufe verbraucht werden. */
   private Map<String, Map<String, Integer>> stock(Collection<Own> owned) {
      Map<String, Map<String, Integer>> m = new HashMap<>();
      for (Own o : owned) {
         m.computeIfAbsent(this.spot(o.id).family(), k -> new HashMap<>()).merge(o.id, 1, Integer::sum);
      }
      return m;
   }

   // ---------- Preise ----------

   private record Opt(Cost cost, Map<String, Integer> rest) {
   }

   /** Der günstigste Weg zu diesem Teil, null = schon vorhanden, von einer besseren Stufe abgedeckt oder kein Zugewinn. */
   private Step step(String id, AccData.Spot s, Own h, Map<String, Integer> stock) {
      if (h != null && this.spot(h.id).rank() >= s.rank()) {
         return null;
      }
      String name = this.market.name(id);
      String base = this.tier(id);
      boolean canRecomb = !AccData.info(id).noRecomb();
      int now = h == null ? 0 : h.mp;
      Kind kind = h == null ? Kind.NEW : Kind.UPGRADE;
      Step best = null;
      for (Opt o : this.options(id, stock, Set.of())) {
         boolean uses = h != null && o.rest.getOrDefault(h.id, 0) < stock.getOrDefault(h.id, 0);
         // beim Herstellen aus dem eigenen Teil bleibt der Recombobulator erhalten, beim Neukauf nicht
         String after = uses && h.recomb && canRecomb ? up(base) : base;
         int gain = power(id, after) - now;
         if (gain > 0) {
            best = cheaper(best, new Step(kind, id, name, after, gain, o.cost, h, s.family()));
         }
         double rec = this.market.buy(RECOMB);
         if (h != null && h.recomb && !uses && canRecomb && rec > 0.0) {
            int g2 = power(id, up(base)) - now;
            if (g2 > 0) {
               List<Part> parts = new ArrayList<>(o.cost.parts);
               if (parts.isEmpty()) {
                  parts.add(new Part(id, 1, o.cost.coins, false));
               }
               parts.add(new Part(RECOMB, 1, rec, false));
               best = cheaper(best, new Step(kind, id, name, up(base), g2, new Cost(o.cost.coins + rec, o.cost.extra, o.cost.how, o.cost.who, parts, true), h, s.family()));
            }
         }
      }
      if (best != null) {
         return best;
      }
      String top = h != null && h.recomb && canRecomb ? up(base) : base;
      int gain = power(id, top) - now;
      return gain > 0 ? new Step(kind, id, name, top, gain, null, h, s.family()) : null;
   }

   private static Step cheaper(Step a, Step b) {
      if (a == null) {
         return b;
      }
      if (a.priced() != b.priced()) {
         return a.priced() ? a : b;
      }
      return b.priced() && b.perMp() < a.perMp() ? b : a;
   }

   private List<Opt> options(String id, Map<String, Integer> stock, Set<String> path) {
      List<Opt> out = new ArrayList<>();
      double p = this.market.buy(id);
      if (p > 0.0) {
         out.add(new Opt(new Cost(p, Map.of(), 'b', "", List.of(), false), stock));
      }
      if (path.size() < 8) {
         for (AccData.Way w : AccData.info(id).ways()) {
            if (w.kind() == 'n' && !out.isEmpty() && !this.market.open(w.who())) {
               continue; // Händler gerade nicht da: dann zählt das Angebot
            }
            Opt o = this.way(id, w, stock, path);
            if (o != null) {
               out.add(o);
            }
         }
      }
      return out;
   }

   private Opt cheapest(String id, Map<String, Integer> stock, Set<String> path) {
      Opt best = null;
      for (Opt o : this.options(id, stock, path)) {
         if (best == null || o.cost.known() && !best.cost.known() || o.cost.known() == best.cost.known() && o.cost.coins < best.cost.coins) {
            best = o;
         }
      }
      return best;
   }

   private Opt way(String id, AccData.Way w, Map<String, Integer> stock, Set<String> path) {
      Set<String> deeper = new HashSet<>(path);
      if (!deeper.add(id)) {
         return null;
      }
      Map<String, Integer> rest = new HashMap<>(stock);
      Map<String, Double> extra = new LinkedHashMap<>();
      List<Part> parts = new ArrayList<>();
      double coins = 0.0;
      for (Map.Entry<String, Double> e : w.needs().entrySet()) {
         String i = e.getKey();
         double n = e.getValue();
         if (i.equals(COIN)) {
            coins += n;
            parts.add(new Part(i, n, n, false));
         } else if (i.startsWith("SKYBLOCK_")) {
            extra.merge(i, n, Double::sum);
            parts.add(new Part(i, n, -1.0, false));
         } else if (AccData.known(i)) {
            int have = Math.min((int)n, rest.getOrDefault(i, 0));
            if (have > 0) {
               rest.merge(i, -have, Integer::sum);
               parts.add(new Part(i, have, 0.0, true));
            }
            double sum = 0.0;
            boolean open = false;
            for (int k = have; k < (int)n; k++) {
               Opt o = this.cheapest(i, rest, deeper);
               if (o == null) {
                  extra.merge(i, 1.0, Double::sum);
                  open = true;
               } else {
                  sum += o.cost.coins;
                  rest = new HashMap<>(o.rest);
                  for (Map.Entry<String, Double> x : o.cost.extra.entrySet()) {
                     extra.merge(x.getKey(), x.getValue(), Double::sum);
                     open = true;
                  }
               }
            }
            if (n > have) {
               parts.add(new Part(i, n - have, open ? -1.0 : sum, false));
               coins += sum;
            }
         } else {
            double p = this.market.buy(i);
            if (p > 0.0) {
               coins += p * n;
               parts.add(new Part(i, n, p * n, false));
            } else if (CHEAP.contains(i)) {
               parts.add(new Part(i, n, 0.0, false));
            } else {
               extra.merge(i, n, Double::sum);
               parts.add(new Part(i, n, -1.0, false));
            }
         }
      }
      return new Opt(new Cost(coins, extra, w.kind(), w.who(), parts, false), rest);
   }
}