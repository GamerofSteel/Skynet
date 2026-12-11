package net.skynet;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class Accessories {
   private static final List<String> TIERS = List.of("COMMON", "UNCOMMON", "RARE", "EPIC", "LEGENDARY", "MYTHIC", "DIVINE", "SPECIAL", "VERY_SPECIAL");
   private static final Map<String, Integer> MP = Map.of(
      "COMMON", 3, "UNCOMMON", 5, "RARE", 8, "EPIC", 12, "LEGENDARY", 16, "MYTHIC", 22, "DIVINE", 22, "SPECIAL", 3, "VERY_SPECIAL", 5
   );
   private static final String[] SUFFIX = new String[]{" Talisman", " Ring", " Artifact", " Relic"};

   private Accessories() {
   }

   public static boolean isAccessory(String id) {
      Data.Item it = Data.items.get(id);
      return it != null && "ACCESSORY".equals(it.category());
   }

   public static String tier(String id, boolean recomb) {
      String t = Data.tier(id);
      if (t == null) {
         return null;
      }

      if (recomb) {
         int i = TIERS.indexOf(t);
         if (i >= 0 && i < 6) {
            t = TIERS.get(i + 1);
         }
      }

      return t;
   }

   public static int mp(String tier) {
      return tier == null ? 0 : MP.getOrDefault(tier, 0);
   }

   private static String family(String name) {
      for (String s : SUFFIX) {
         if (name.endsWith(s)) {
            return name.substring(0, name.length() - s.length()).toLowerCase(Locale.ROOT);
         }
      }

      return name.toLowerCase(Locale.ROOT);
   }

   private static int rank(String name) {
      for (int i = 0; i < SUFFIX.length; i++) {
         if (name.endsWith(SUFFIX[i])) {
            return i;
         }
      }

      return 0;
   }

   public static List<Accessories.Acc> owned(Profiles.Prof p) {
      Map<String, Accessories.Acc> best = new HashMap<>();

      for (Profiles.PItem it : p.items()) {
         if (isAccessory(it.id())) {
            String t = tier(it.id(), it.recomb());
            Accessories.Acc a = new Accessories.Acc(it.id(), Data.name(it.id()), t, mp(t), it.unit(), it.where(), it.recomb());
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

   public static List<Accessories.Acc> missing(Profiles.Prof p) {
      Map<String, Integer> famRank = new HashMap<>();
      Set<String> ids = new HashSet<>();

      for (Accessories.Acc a : owned(p)) {
         ids.add(a.id());
         String f = family(a.name());
         famRank.merge(f, rank(a.name()), Math::max);
      }

      List<Accessories.Acc> out = new ArrayList<>();

      for (Data.Item it : Data.items.values()) {
         if ("ACCESSORY".equals(it.category()) && !ids.contains(it.id())) {
            String f = family(it.name());
            Integer have = famRank.get(f);
            if (have == null || have < rank(it.name())) {
               String t = it.tier();
               out.add(
                  new Accessories.Acc(
                     it.id(), it.name(), t, mp(t), Data.value(it.id()), have == null ? Fmt.tr("neu", "new") : Fmt.tr("Upgrade", "upgrade"), false
                  )
               );
            }
         }
      }

      return out;
   }

   public record Acc(String id, String name, String tier, int mp, double price, String where, boolean recomb) {
      public double coinsPerMp() {
         return this.mp > 0 && this.price > 0.0 ? this.price / this.mp : Double.NaN;
      }
   }
}
