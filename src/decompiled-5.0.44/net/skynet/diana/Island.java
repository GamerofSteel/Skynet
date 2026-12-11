package net.skynet.diana;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;

public final class Island {
   private static String area = "";
   private static long checkedAt = 0L;

   private Island() {
   }

   public static String area() {
      long now = System.currentTimeMillis();
      if (now - checkedAt < 2000L) {
         return area;
      }

      checkedAt = now;
      Minecraft mc = Minecraft.getInstance();
      String found = "";

      try {
         if (mc.getConnection() != null) {
            for (PlayerInfo pi : mc.getConnection().getListedOnlinePlayers()) {
               if (pi.getTabListDisplayName() != null) {
                  String s = Theme.clean(pi.getTabListDisplayName().getString());
                  if (s.startsWith("Area: ")) {
                     found = s.substring(6).trim();
                     break;
                  }
               }
            }
         }
      } catch (Exception var7) {
      }

      area = found;
      return area;
   }

   public static boolean hub() {
      String a = area();
      return a.isEmpty() || a.equalsIgnoreCase("Hub");
   }
}
