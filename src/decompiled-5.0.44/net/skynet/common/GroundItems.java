package net.skynet.common;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

public final class GroundItems {
   private static final Map<Integer, GroundItems.Entry> CACHE = new HashMap<>();

   private GroundItems() {
   }

   public static String name(ItemEntity e) {
      ItemStack st = e.getItem();
      if (st.isEmpty()) {
         return "";
      }

      GroundItems.Entry en = CACHE.get(e.getId());
      if (en != null && en.stack == st) {
         return en.name;
      }

      String n = Theme.clean(st.getHoverName().getString()).toLowerCase(Locale.ROOT);
      if (CACHE.size() > 1024) {
         CACHE.clear();
      }

      CACHE.put(e.getId(), new GroundItems.Entry(st, n));
      return n;
   }

   private record Entry(ItemStack stack, String name) {
   }
}
