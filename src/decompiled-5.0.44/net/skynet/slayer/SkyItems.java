package net.skynet.slayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.skynet.common.ItemData;
import net.skynet.common.Prices;
import net.skynet.slayer.SlayerType.DropInfo;

public final class SkyItems {
   private static final Pattern BOOK = Pattern.compile("^(.+) ([IVX]+)$");

   private SkyItems() {
   }

   public static void load() {
      ItemData.load();
   }

   public static boolean loaded() {
      return ItemData.loaded();
   }

   public static String idOf(String name) {
      return ItemData.idOf(name, Config.D.looks);
   }

   public static String idOf(DropInfo d) {
      return d.fixedId() != null ? d.fixedId() : idOf(d.name());
   }

   private static int roman(String r) {
      return switch (r) {
         case "I" -> 1;
         case "II" -> 2;
         case "III" -> 3;
         case "IV" -> 4;
         case "V" -> 5;
         case "VI" -> 6;
         case "VII" -> 7;
         default -> 0;
      };
   }

   public static double price(String name, String id) {
      List<String> ids = new ArrayList<>();
      DropInfo di = SlayerType.info(name);
      if (di != null && "ENCHANTED_BOOK".equals(di.fixedId())) {
         Matcher m = BOOK.matcher(di.name());
         if (m.find()) {
            String ench = m.group(1).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
            ids.add("ENCHANTMENT_" + ench + "_" + roman(m.group(2)));
         }
      } else if (di != null && "RUNE".equals(di.fixedId())) {
         String r = di.name().toUpperCase(Locale.ROOT).replace(" RUNE", "").replaceAll("[^A-Z0-9]+", "_");
         ids.add(r + "_RUNE;1");
         ids.add(r + ";1");
      } else {
         if (id != null && !id.isEmpty() && !"ATTRIBUTE_SHARD".equals(id)) {
            ids.add(id);
         }

         if (di != null) {
            for (String c : di.coflIds()) {
               if (!c.startsWith("http")) {
                  ids.add(c);
               }
            }
         }

         ids.add(idOf(name));
      }

      for (String i : ids) {
         double v = Prices.value(i);
         if (!Double.isNaN(v) && v > 0.0) {
            return v;
         }
      }

      return Double.NaN;
   }

   public static String tier(String id) {
      return ItemData.tier(id);
   }

   public static int rarityColor(String id) {
      return ItemData.rarityColor(id);
   }

   public static int rankColor(int rank) {
      if (rank >= 5) {
         return Theme.gold(System.currentTimeMillis() / 700.0);
      }

      return switch (rank) {
         case 1, 2 -> -11184641;
         case 3 -> -43521;
         case 4 -> -5635926;
         default -> -5592406;
      };
   }

   public static String rankName(int rank) {
      return ItemData.rankName(rank);
   }
}
