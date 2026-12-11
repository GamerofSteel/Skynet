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
      {"Melon", "Enchanted Melon", "Enchanted Melon Block"},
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

   private Compact() {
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
