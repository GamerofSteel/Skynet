package net.skynet;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Accessories eines Profils: was zaehlt, was fehlt, was bringt am meisten Magical Power pro Coin. */
public final class Accessories {
   private static final List<String> TIERS = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL", "VERY_SPECIAL");
   private static final Map<String, Integer> MP = Map.of(
      "COMMON", 3, "UNCOMMON", 5, "RARE", 8, "EPIC", 12, "LEGENDARY", 16, "MYTHIC", 22, "DIVINE", 22, "SPECIAL", 3, "VERY_SPECIAL", 5
   );
   private static final String[] SUFFIX = new String[]{" Talisman", " Ring", " Artifact", " Relic"};
   static final String RECOMB = "RECOMBOBULATOR_3000";
   /** ID -> Reihe und Stufe aus accessories.txt */
   private static Map<String, Spot> chains;
   private static final Set<String> GONE = new HashSet<>();

   private record Spot(String family, int rank) {
   }

   private Accessories() {
   }

   private static Map<String, Spot> chains() {
      if (chains == null) {
         Map<String, Spot> m = new HashMap<>();
         try (InputStream in = Accessories.class.getResourceAsStream("/assets/skynet/accessories.txt");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) {
               l = l.trim();
               if (l.isEmpty() || l.startsWith("#")) {
                  continue;
               }
               if (l.startsWith("-")) {
                  GONE.add(l.substring(1));
                  continue;
               }
               String[] ids = l.split(",");
               for (int i = 0; i < ids.length; i++) {
                  m.put(ids[i], new Spot("#" + ids[0], i));
               }
            }
         } catch (Exception ignored) {
         }
         chains = m;
      }
      return chains;
   }

   public static boolean isAccessory(String id) {
      Data.Item it = Data.items.get(id);
      return it != null && "ACCESSORY".equals(it.category());
   }

   public static String tier(String id, boolean recomb) {
      String t = Data.tier(id);
      return t != null && recomb ? up(t) : t;
   }

   private static String up(String t) {
      if (t.equals("SPECIAL")) {
         return "VERY_SPECIAL";
      }
      int i = TIERS.indexOf(t);
      return i >= 0 && i < 6 ? TIERS.get(i + 1) : t;
   }

   public static int mp(String tier) {
      return tier == null ? 0 : MP.getOrDefault(tier, 0);
   }

   /** Hegemony zaehlt doppelt, das Rift Prism immer 11. */
   static int mp(String id, String tier) {
      return "RIFT_PRISM".equals(id) ? 11 : "HEGEMONY_ARTIFACT".equals(id) ? mp(tier) * 2 : mp(tier);
   }

   /** Unbekannte (neue) Accessories: Reihe aus dem Namen. */
   private static Spot spot(String id, String name) {
      Spot s = chains().get(id);
      if (s != null) {
         return s;
      }
      for (int i = 0; i < SUFFIX.length; i++) {
         if (name.endsWith(SUFFIX[i])) {
            return new Spot(name.substring(0, name.length() - SUFFIX[i].length()).toLowerCase(Locale.ROOT), i);
         }
      }
      return new Spot(id, 0);
   }

   public static List<Accessories.Acc> owned(Profiles.Prof p) {
      Map<String, Accessories.Acc> best = new HashMap<>();

      for (Profiles.PItem it : p.items()) {
         if (isAccessory(it.id())) {
            String t = tier(it.id(), it.recomb());
            Accessories.Acc a = new Accessories.Acc(it.id(), Data.name(it.id()), t, mp(it.id(), t), it.unit(), it.where(), it.recomb());
            Accessories.Acc old = best.get(it.id());
            if (old == null || a.mp() > old.mp()) {
               best.put(it.id(), a);
            }
         }
      }

      List<Accessories.Acc> out = new ArrayList<>(best.values());
      out.sort((ax, b) -> Integer.compare(b.mp(), ax.mp()));
      return out;
   }

   /** Je Reihe das eine Teil, das zaehlt (hoechste Stufe). */
   static Map<String, Accessories.Acc> counting(List<Accessories.Acc> owned) {
      Map<String, Accessories.Acc> m = new HashMap<>();
      for (Accessories.Acc a : owned) {
         Spot s = spot(a.id(), a.name());
         Accessories.Acc o = m.get(s.family());
         if (o == null || spot(o.id(), o.name()).rank() < s.rank()) {
            m.put(s.family(), a);
         }
      }
      return m;
   }

   /** mp der Eintraege = Zugewinn gegenueber dem, was schon zaehlt. */
   public static List<Accessories.Acc> missing(Profiles.Prof p) {
      return missing(owned(p));
   }

   static List<Accessories.Acc> missing(List<Accessories.Acc> owned) {
      Map<String, Accessories.Acc> have = counting(owned);
      List<Accessories.Acc> out = new ArrayList<>();
      chains();

      for (Data.Item it : Data.items.values()) {
         if (!"ACCESSORY".equals(it.category()) || GONE.contains(it.id())) {
            continue;
         }
         Spot s = spot(it.id(), it.name());
         Accessories.Acc h = have.get(s.family());
         if (h != null && spot(h.id(), h.name()).rank() >= s.rank()) {
            continue;
         }
         int gain = mp(it.id(), it.tier()) - (h == null ? 0 : h.mp());
         if (h != null && gain <= 0) {
            continue;
         }
         out.add(new Accessories.Acc(it.id(), it.name(), it.tier(), gain, Data.value(it.id()), h == null ? Fmt.tr("neu", "new") : Fmt.tr("Upgrade", "upgrade"), false));
      }

      double rec = Data.value(RECOMB);
      for (Accessories.Acc h : have.values()) {
         if (!h.recomb() && h.tier() != null && !"RIFT_PRISM".equals(h.id())) {
            String t = up(h.tier());
            int gain = mp(h.id(), t) - h.mp();
            if (gain > 0) {
               out.add(new Accessories.Acc(h.id(), h.name(), t, gain, rec, "Recombobulator", true));
            }
         }
      }
      return out;
   }

   /** Guenstigster Weg zu +goal MP: {gewonnene MP, Coins, Anzahl}. Je Reihe hoechstens ein Kauf. */
   public static double[] plan(List<Accessories.Acc> missing, int goal) {
      List<Accessories.Acc> l = new ArrayList<>(missing);
      l.removeIf(a -> Double.isNaN(a.coinsPerMp()));
      l.sort(java.util.Comparator.comparingDouble(Accessories.Acc::coinsPerMp));
      Set<String> done = new HashSet<>();
      double[] r = new double[3];
      for (Accessories.Acc a : l) {
         if (r[0] >= goal) {
            break;
         }
         if (done.add(spot(a.id(), a.name()).family())) {
            r[0] += a.mp();
            r[1] += a.price();
            r[2]++;
         }
      }
      return r;
   }

   public record Acc(String id, String name, String tier, int mp, double price, String where, boolean recomb) {
      public double coinsPerMp() {
         return this.mp > 0 && this.price > 0.0 ? this.price / this.mp : Double.NaN;
      }
   }
}
