package net.skynet.diana;

import net.skynet.common.ItemData;

public final class SkyItems {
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

   public static String idOf(MythMob.DropInfo d) {
      return d.fixedId() != null ? d.fixedId() : idOf(d.name());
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
         case 2 -> -11184641;
         case 3 -> -43521;
         case 4 -> -5635926;
         default -> -11155201;
      };
   }

   public static String rankName(int rank) {
      return ItemData.rankName(rank);
   }
}
