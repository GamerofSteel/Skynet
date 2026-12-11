package net.skynet.hollows;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;

public final class NucleusLoot {
   private static final List<String> GEMS = List.of("ruby", "amethyst", "jade", "amber", "sapphire", "topaz");
   public static final Map<String, Integer> POOL = new LinkedHashMap<>();
   public static final Map<String, Integer> REEL = new LinkedHashMap<>();
   public static final Map<String, Integer> TEASE = new LinkedHashMap<>();
   public static final int TOTAL;
   public static final int REEL_TOTAL;
   public static final Set<String> GUARANTEED;

   private NucleusLoot() {
   }

   public static int weightOf(String id) {
      return POOL.getOrDefault(id, 100000);
   }

   public static int glowLevel(String id) {
      int w = weightOf(id);
      int lv = w <= 60 ? 3 : (w <= 820 ? 2 : (w <= 2500 ? 1 : 0));
      int r = SkyItems.rarityRank(id);
      if (r >= 4) {
         lv = Math.max(lv, 2);
      }

      return lv;
   }

   public static String roll(Map<String, Integer> table, int total, ThreadLocalRandom r) {
      int x = r.nextInt(total);

      for (Entry<String, Integer> e : table.entrySet()) {
         x -= e.getValue();
         if (x < 0) {
            return e.getKey();
         }
      }

      return table.keySet().iterator().next();
   }

   public static String nameAlias(String lower) {
      if (lower.equals("fortune iv") || lower.equals("enchanted book (fortune iv)") || lower.equals("enchanted book")) {
         return "ENCHANTMENT_FORTUNE_4";
      } else if (lower.equals("lapidary i") || lower.equals("enchanted book (lapidary i)")) {
         return "ENCHANTMENT_LAPIDARY_1";
      } else if (lower.equals("quick claw")) {
         return "PET_ITEM_QUICK_CLAW";
      } else if (lower.equals("jade dye")) {
         return "DYE_JADE";
      } else if (lower.equals("gold essence")) {
         return "ESSENCE_GOLD";
      } else if (lower.equals("diamond essence")) {
         return "ESSENCE_DIAMOND";
      } else if (lower.equals("pickonimbus 2000")) {
         return "PICKONIMBUS";
      } else if (lower.equals("divan's alloy")) {
         return "DIVAN_ALLOY";
      } else {
         return lower.equals("bob-omb") ? "BOB_OMB" : null;
      }
   }

   public static String guessId(String lower) {
      String s = lower.replace(" gemstone", " gem").replace("'", "").replace("-", "_").replace(" ", "_").toUpperCase(Locale.ROOT);
      return s.isEmpty() ? null : s;
   }

   public static String prettyName(String id) {
      if (id.equals("ENCHANTMENT_FORTUNE_4")) {
         return "Enchanted Book (Fortune IV)";
      }

      if (id.equals("PET_ITEM_QUICK_CLAW")) {
         return "Quick Claw";
      }

      if (id.equals("DYE_JADE")) {
         return "Jade Dye";
      }

      if (id.equals("PICKONIMBUS")) {
         return "Pickonimbus 2000";
      }

      if (id.equals("DIVAN_ALLOY")) {
         return "Divan's Alloy";
      }

      StringBuilder b = new StringBuilder();

      for (String p : id.replace("_GEM", "_GEMSTONE").split("_")) {
         if (!p.isEmpty()) {
            if (b.length() > 0) {
               b.append(' ');
            }

            b.append(p.charAt(0)).append(p.substring(1).toLowerCase(Locale.ROOT));
         }
      }

      return b.toString();
   }

   public static String fallbackTier(String id) {
      if (id.startsWith("FLAWLESS_")) {
         return "EPIC";
      }

      if (id.startsWith("FINE_")) {
         return "RARE";
      }

      if (id.startsWith("FLAWED_")) {
         return "UNCOMMON";
      }

      return switch (id) {
         case "DYE_JADE", "DIVAN_ALLOY" -> "LEGENDARY";
         case "PET_ITEM_QUICK_CLAW", "CLAW_FOSSIL", "HELIX", "PREHISTORIC_EGG", "PRECIOUS_PEARL" -> "EPIC";
         case "RECALL_POTION", "GEMSTONE_MIXTURE", "DIVAN_FRAGMENT", "TREASURITE", "JADERALD", "RUBY_CRYSTAL", "JASPER_CRYSTAL" -> "RARE";
         case "WISHING_COMPASS", "PICKONIMBUS", "OIL_BARREL", "BOB_OMB" -> "UNCOMMON";
         default -> "COMMON";
      };
   }

   static {
      for (String g : GEMS) {
         String G = g.toUpperCase(Locale.ROOT);
         POOL.put("FLAWED_" + G + "_GEM", 20202);
         POOL.put("FINE_" + G + "_GEM", 491);
         POOL.put("FLAWLESS_" + G + "_GEM", 8);
      }

      POOL.put("FLAWED_JASPER_GEM", 57986);
      POOL.put("FINE_JASPER_GEM", 655);
      POOL.put("FLAWLESS_JASPER_GEM", 16);
      POOL.put("BOB_OMB", 39313);
      POOL.put("OIL_BARREL", 32761);
      POOL.put("PICKONIMBUS", 32761);
      POOL.put("DIVAN_FRAGMENT", 19656);
      POOL.put("PREHISTORIC_EGG", 16380);
      POOL.put("HELIX", 13104);
      POOL.put("RUBY_CRYSTAL", 8190);
      POOL.put("JASPER_CRYSTAL", 8190);
      POOL.put("TREASURITE", 7207);
      POOL.put("JADERALD", 4750);
      POOL.put("ESSENCE_GOLD", 2457);
      POOL.put("ESSENCE_DIAMOND", 2457);
      POOL.put("GEMSTONE_MIXTURE", 2293);
      POOL.put("ENCHANTMENT_FORTUNE_4", 2293);
      POOL.put("CLAW_FOSSIL", 1630);
      POOL.put("WISHING_COMPASS", 1638);
      POOL.put("PRECIOUS_PEARL", 1638);
      POOL.put("RECALL_POTION", 819);
      POOL.put("PET_ITEM_QUICK_CLAW", 164);
      POOL.put("DIVAN_ALLOY", 59);
      POOL.put("DYE_JADE", 2);
      int t = 0;
      int rt = 0;

      for (Entry<String, Integer> e : POOL.entrySet()) {
         t += e.getValue();
         int r = Math.max(1, (int)Math.sqrt(e.getValue().intValue()));
         REEL.put(e.getKey(), r);
         rt += r;
      }

      TOTAL = t;
      REEL_TOTAL = rt;
      TEASE.put("DIVAN_ALLOY", 60);
      TEASE.put("DYE_JADE", 15);
      TEASE.put("PET_ITEM_QUICK_CLAW", 10);
      TEASE.put("FLAWLESS_JASPER_GEM", 5);

      for (String g : GEMS) {
         TEASE.put("FLAWLESS_" + g.toUpperCase(Locale.ROOT) + "_GEM", 2);
      }

      Set<String> gu = new HashSet<>();

      for (String g : new String[]{"ruby", "amethyst", "jade", "amber", "sapphire", "topaz", "jasper", "opal"}) {
         gu.add("FINE_" + g.toUpperCase(Locale.ROOT) + "_GEM");
      }

      GUARANTEED = Set.copyOf(gu);
   }
}
