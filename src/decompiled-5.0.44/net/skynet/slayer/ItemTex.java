package net.skynet.slayer;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import net.skynet.common.LocalIcons;
import net.skynet.slayer.SlayerType.DropInfo;

public final class ItemTex {
   static final net.skynet.common.ItemTex I = new net.skynet.common.ItemTex(SlayerType::info, () -> Config.D.looks, Config::save, LocalIcons.SLAYER, () -> {
      List<String> ids = new ArrayList<>();

      for (SlayerType t : SlayerType.values()) {
         for (DropInfo d : t.allDrops()) {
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
