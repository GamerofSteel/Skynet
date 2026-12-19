package net.skynet.money;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.skynet.common.ItemData;

/** Alle Compact-Stufen eines Items (Red Sand → Enchanted Red Sand → Enchanted Red Sand Cube), damit Kompaktiertes mitzählt. */
public final class Compact {
   private static final String[][] CHAINS = {
      {"Red Sand", "Enchanted Red Sand", "Enchanted Red Sand Cube"},
      {"Sand", "Enchanted Sand"},
      {"Mithril", "Enchanted Mithril", "Refined Mithril"},
      {"Titanium", "Enchanted Titanium", "Refined Titanium"},
      {"Gravel", "Enchanted Gravel"},
      {"Flint", "Enchanted Flint"},
      {"Glacite", "Enchanted Glacite"},
      {"Tungsten", "Enchanted Tungsten"},
      {"Umber", "Enchanted Umber"},
      {"Hard Stone", "Enchanted Hard Stone", "Concentrated Stone"},
      {"Mycelium", "Enchanted Mycelium", "Enchanted Mycelium Cube"},
      {"End Stone", "Enchanted End Stone"},
      {"Cobblestone", "Enchanted Cobblestone"},
      {"Coal", "Enchanted Coal", "Enchanted Block of Coal"},
      {"Iron Ingot", "Enchanted Iron", "Enchanted Iron Block"},
      {"Gold Ingot", "Enchanted Gold", "Enchanted Gold Block"},
      {"Diamond", "Enchanted Diamond", "Enchanted Diamond Block"},
      {"Emerald", "Enchanted Emerald", "Enchanted Emerald Block"},
      {"Redstone", "Enchanted Redstone", "Enchanted Redstone Block"},
      {"Lapis Lazuli", "Enchanted Lapis Lazuli", "Enchanted Lapis Block"},
      {"Obsidian", "Enchanted Obsidian"},
      {"Ice", "Packed Ice", "Enchanted Ice", "Enchanted Packed Ice"},
      {"Snow Block", "Enchanted Snow Block"},
      {"Sulphur", "Enchanted Sulphur", "Enchanted Sulphur Cube"},
      {"Magma Cream", "Enchanted Magma Cream", "Whipped Magma Cream"},
      {"Netherrack", "Enchanted Netherrack"},
      {"Quartz", "Enchanted Quartz", "Enchanted Quartz Block"},
      {"Glowstone Dust", "Enchanted Glowstone Dust", "Enchanted Glowstone"},
      {"Ender Pearl", "Enchanted Ender Pearl", "Enchanted Eye of Ender"},
      {"Wheat", "Enchanted Wheat", "Enchanted Hay Bale", "Tightly-Tied Hay Bale"},
      {"Carrot", "Enchanted Carrot", "Enchanted Golden Carrot"},
      {"Potato", "Enchanted Potato", "Enchanted Baked Potato"},
      {"Pumpkin", "Enchanted Pumpkin", "Polished Pumpkin"},
      {"Melon Slice", "Enchanted Melon Slice", "Enchanted Melon"},
      {"Sugar Cane", "Enchanted Sugar", "Enchanted Sugar Cane"},
      {"Cactus", "Enchanted Cactus Green", "Enchanted Cactus"},
      {"Cocoa Beans", "Enchanted Cocoa Beans", "Enchanted Cookie"},
      {"Nether Wart", "Enchanted Nether Wart", "Mutant Nether Wart"},
      {"Red Mushroom", "Enchanted Red Mushroom", "Enchanted Red Mushroom Block"},
      {"Brown Mushroom", "Enchanted Brown Mushroom", "Enchanted Brown Mushroom Block"},
      {"Oak Log", "Enchanted Oak Log"},
      {"Spruce Log", "Enchanted Spruce Log"},
      {"Birch Log", "Enchanted Birch Log"},
      {"Jungle Log", "Enchanted Jungle Log"},
      {"Acacia Log", "Enchanted Acacia Log"},
      {"Dark Oak Log", "Enchanted Dark Oak Log"},
      {"Raw Fish", "Enchanted Raw Fish", "Enchanted Cooked Fish"},
      {"Raw Salmon", "Enchanted Raw Salmon", "Enchanted Cooked Salmon"},
      {"Pufferfish", "Enchanted Pufferfish"},
      {"Prismarine Shard", "Enchanted Prismarine Shard"},
      {"Prismarine Crystals", "Enchanted Prismarine Crystals"},
      {"Sponge", "Enchanted Sponge", "Enchanted Wet Sponge"},
      {"Rotten Flesh", "Enchanted Rotten Flesh"},
      {"Bone", "Enchanted Bone", "Enchanted Bone Block"},
      {"String", "Enchanted String"},
      {"Spider Eye", "Enchanted Spider Eye", "Enchanted Fermented Spider Eye"},
      {"Gunpowder", "Enchanted Gunpowder", "Enchanted Firework Rocket"},
      {"Slimeball", "Enchanted Slimeball", "Enchanted Slime Block"},
      {"Blaze Rod", "Enchanted Blaze Powder", "Enchanted Blaze Rod"},
      {"Ghast Tear", "Enchanted Ghast Tear"},
      {"Leather", "Enchanted Leather"},
      {"Raw Beef", "Enchanted Raw Beef"},
      {"Feather", "Enchanted Feather"},
      {"Raw Chicken", "Enchanted Raw Chicken", "Enchanted Egg", "Super Enchanted Egg"},
      {"Mutton", "Enchanted Mutton", "Enchanted Cooked Mutton"},
      {"Raw Rabbit", "Enchanted Raw Rabbit"},
      {"Rabbit Hide", "Enchanted Rabbit Hide"},
      {"Rabbit's Foot", "Enchanted Rabbit Foot"},
      {"Porkchop", "Enchanted Pork", "Enchanted Grilled Pork"},
      {"Clay", "Enchanted Clay", "Enchanted Clay Block"}
   };

   private static final String[] GEMS = {"Rough ", "Flawed ", "Fine ", "Flawless ", "Perfect "};
   /** Item (klein) → Stufe in seiner Kette */
   private static final java.util.Map<String, Integer> TIER = new java.util.HashMap<>();
   private static final java.util.Map<String, Integer> CHAIN = new java.util.HashMap<>();

   static {
      for (int c = 0; c < CHAINS.length; c++) {
         for (int i = 0; i < CHAINS[c].length; i++) {
            TIER.putIfAbsent(CHAINS[c][i].toLowerCase(Locale.ROOT), i);
            CHAIN.putIfAbsent(CHAINS[c][i].toLowerCase(Locale.ROOT), c);
         }
      }
   }

   private Compact() {
   }

   private static int gem(String n) {
      if (n.endsWith(" Gemstone")) {
         for (int i = 0; i < GEMS.length; i++) {
            if (n.startsWith(GEMS[i])) {
               return i;
            }
         }
      }
      return -1;
   }

   private static long pow(long b, int e) {
      long r = 1L;
      for (int i = 0; i < e; i++) {
         r *= b;
      }
      return r;
   }

   /** Wie viele Grund-Items in einem stecken (Compactor: 160 je Stufe). Fig Log 1, Enchanted Fig Log 160. */
   public static long units(String item) {
      int g = gem(item);
      if (g >= 0) {
         return pow(80L, g);
      }
      String l = item.toLowerCase(Locale.ROOT);
      Integer t = TIER.get(l);
      if (t != null) {
         if (CHAINS[CHAIN.get(l)][0].equals("Ice")) {
            return t == 0 ? 1L : t == 1 ? 9L : pow(160L, t - 1);
         }
         return pow(160L, t);
      }
      if (l.startsWith("enchanted ")) {
         return l.endsWith(" block") || l.endsWith(" cube") ? 25_600L : 160L;
      }
      return 1L;
   }

   /** Wie viele „from“ in einem „to“ stecken, 0 = „to“ entsteht nicht durch Kompaktieren aus „from“. */
   public static long ratio(String from, String to) {
      int a = gem(from);
      int b = gem(to);
      if (a >= 0 || b >= 0) {
         return a >= 0 && b > a && from.substring(GEMS[a].length()).equals(to.substring(GEMS[b].length())) ? pow(80L, b - a) : 0L;
      }
      String f = from.toLowerCase(Locale.ROOT);
      String t = to.toLowerCase(Locale.ROOT);
      boolean same = CHAIN.containsKey(f) ? CHAIN.get(f).equals(CHAIN.get(t))
         : t.equals("enchanted " + f) || t.equals("enchanted " + f + " block") || t.equals("enchanted " + f + " cube")
            || f.startsWith("enchanted ") && (t.equals(f + " block") || t.equals(f + " cube"));
      long uf = units(from);
      long ut = units(to);
      return same && ut > uf ? ut / uf : 0L;
   }

   private static String base(String p) {
      String s = p == null ? "" : p.trim();
      return s.startsWith("=") ? s.substring(1).trim() : s;
   }

   private static boolean has(List<String> items, String n) {
      for (String p : items) {
         if (base(p).equalsIgnoreCase(n)) {
            return true;
         }
      }
      return false;
   }

   /** Alle Stufen zu einem Item: feste Ketten, sonst „Enchanted X“ / „Enchanted X Block“ / „… Cube“, sofern es das Item gibt. */
   public static List<String> variants(String item) {
      String b = base(item);
      List<String> out = new ArrayList<>();
      for (String[] c : CHAINS) {
         for (String n : c) {
            if (n.equalsIgnoreCase(b)) {
               out.addAll(List.of(c));
               return out;
            }
         }
      }
      if (b.length() < 3 || b.toLowerCase(Locale.ROOT).startsWith("enchanted ")) {
         return out;
      }
      for (String n : new String[]{"Enchanted " + b, "Enchanted " + b + " Block", "Enchanted " + b + " Cube", "Refined " + b}) {
         if (exists(n)) {
            out.add(n);
         }
      }
      return out;
   }

   private static boolean exists(String n) {
      try {
         for (String s : ItemData.searchNames(n, 20)) {
            if (s.equalsIgnoreCase(n)) {
               return true;
            }
         }
      } catch (Throwable ignored) {
      }
      return false;
   }

   /** Ergänzt fehlende Stufen in der Methode. true = etwas hinzugefügt. */
   public static boolean expand(MoneyConfig.Method m) {
      if (m == null || m.items == null) {
         return false;
      }
      boolean changed = false;
      for (String p : new ArrayList<>(m.items)) {
         for (String v : variants(p)) {
            if (!has(m.items, v)) {
               m.items.add("=" + v);
               changed = true;
            }
         }
      }
      return changed;
   }
}
