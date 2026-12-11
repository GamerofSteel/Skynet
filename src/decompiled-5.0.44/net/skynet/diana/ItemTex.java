package net.skynet.diana;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.skynet.common.LocalIcons;

public final class ItemTex {
   static final net.skynet.common.ItemTex I = new net.skynet.common.ItemTex(MythMob::info, () -> Config.D.looks, Config::save, LocalIcons.DIANA, () -> {
      List<String> ids = new ArrayList<>();

      for (MythMob t : MythMob.values()) {
         for (MythMob.DropInfo d : t.allDrops()) {
            ids.addAll(d.coflIds());
         }

         ids.add(t.iconId);
      }

      return ids;
   });

   private ItemTex() {
   }

   public static void clearCache() {
      I.clearCache();
   }

   public static ItemStack stack(String id, String name) {
      return I.stack(id, name);
   }

   public static void capture(String nameLower, ItemStack st) {
      I.capture(nameLower, st);
   }

   public static void prefetch() {
      I.prefetch();
   }

   public static String source(String id, String name) {
      return I.source(id, name);
   }

   public static void draw(GuiGraphicsExtractor g, String id, String name, int x, int y, int size, int color) {
      I.draw(g, id, name, x, y, size, color);
   }
}
