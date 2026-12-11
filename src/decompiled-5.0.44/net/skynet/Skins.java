package net.skynet;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

public final class Skins {
   private Skins() {
   }

   public static boolean byId(String id) {
      if (id == null) {
         return false;
      } else {
         String u = id.toUpperCase(Locale.ROOT);
         if (!u.contains("SKIN") && !u.endsWith("_PERSONALITY")) {
            Data.Item it = Data.items.get(id);
            return it != null && "COSMETIC".equals(it.category());
         } else {
            return true;
         }
      }
   }

   private static boolean byLoreText(List<String> lines) {
      for (String raw : lines) {
         String s = Fmt.stripColor(raw).trim().toUpperCase(Locale.ROOT);
         if (s.contains("COSMETIC") || s.contains("SKIN") && (s.contains("APPLIED") || s.contains("APPLY"))) {
            return true;
         }
      }

      return false;
   }

   public static boolean isSkin(ItemStack st, String id) {
      if (id == null) {
         return false;
      }

      if (byId(id)) {
         return true;
      }

      ItemLore lore = st.get(DataComponents.LORE);
      return lore == null ? false : byLoreText(lore.lines().stream().map(Component::getString).toList());
   }

   public static boolean isSkin(CompoundTag tag, String id) {
      if (id == null) {
         return false;
      }

      if (byId(id)) {
         return true;
      }

      ListTag lore = tag.getCompoundOrEmpty("display").getListOrEmpty("Lore");
      List<String> lines = new ArrayList<>();

      for (int i = 0; i < lore.size(); i++) {
         lines.add(lore.getStringOr(i, ""));
      }

      return byLoreText(lines);
   }
}
