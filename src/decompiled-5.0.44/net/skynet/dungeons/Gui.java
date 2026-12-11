package net.skynet.dungeons;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

public final class Gui {
   private static Field LEFT;
   private static Field TOP;
   private static Field IW;
   private static Field IH;

   private Gui() {
   }

   private static int field(AbstractContainerScreen<?> s, String name, int fallback) {
      try {
         Field f = switch (name) {
            case "leftPos" -> LEFT;
            case "topPos" -> TOP;
            case "imageWidth" -> IW;
            default -> IH;
         };
         if (f == null) {
            f = AbstractContainerScreen.class.getDeclaredField(name);
            f.setAccessible(true);
            switch (name) {
               case "leftPos":
                  LEFT = f;
                  break;
               case "topPos":
                  TOP = f;
                  break;
               case "imageWidth":
                  IW = f;
                  break;
               default:
                  IH = f;
            }
         }

         return f.getInt(s);
      } catch (Throwable t) {
         return fallback;
      }
   }

   public static int left(AbstractContainerScreen<?> s) {
      return field(s, "leftPos", (s.width - 176) / 2);
   }

   public static int top(AbstractContainerScreen<?> s) {
      return field(s, "topPos", (s.height - 222) / 2);
   }

   public static int width(AbstractContainerScreen<?> s) {
      return field(s, "imageWidth", 176);
   }

   public static int height(AbstractContainerScreen<?> s) {
      return field(s, "imageHeight", 222);
   }

   public static List<Slot> chestSlots(AbstractContainerScreen<?> s) {
      List<Slot> all = s.getMenu().slots;
      List<Slot> out = new ArrayList<>();
      int n = Math.max(0, all.size() - 36);

      for (int i = 0; i < n; i++) {
         out.add(all.get(i));
      }

      return out;
   }

   public static void mark(GuiGraphicsExtractor g, AbstractContainerScreen<?> s, Slot slot, int color) {
      int x = left(s) + slot.x;
      int y = top(s) + slot.y;
      g.fill(x, y, x + 16, y + 16, color);
   }

   public static void frame(GuiGraphicsExtractor g, AbstractContainerScreen<?> s, Slot slot, int color) {
      int x = left(s) + slot.x - 1;
      int y = top(s) + slot.y - 1;
      g.fill(x, y, x + 18, y + 1, color);
      g.fill(x, y + 17, x + 18, y + 18, color);
      g.fill(x, y, x + 1, y + 18, color);
      g.fill(x + 17, y, x + 18, y + 18, color);
   }

   public static String title(AbstractContainerScreen<?> s) {
      return Theme.clean(s.getTitle().getString());
   }

   public static String name(ItemStack st) {
      return Theme.clean(st.getHoverName().getString());
   }

   public static String itemId(ItemStack st) {
      return BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
   }

   public static List<String> lore(ItemStack st) {
      List<String> l = new ArrayList<>();
      ItemLore lore = st.get(DataComponents.LORE);
      if (lore != null) {
         for (Component c : lore.lines()) {
            l.add(Theme.clean(c.getString()));
         }
      }

      return l;
   }

   public static String skyblockId(ItemStack st) {
      CustomData cd = st.get(DataComponents.CUSTOM_DATA);
      if (cd != null && !cd.isEmpty()) {
         CompoundTag t = cd.copyTag();
         String id = t.getStringOr("id", "");
         if (id.equals("ENCHANTED_BOOK")) {
            CompoundTag en = t.getCompoundOrEmpty("enchantments");
            Iterator var5 = en.keySet().iterator();
            if (var5.hasNext()) {
               String k = (String)var5.next();
               return "ENCHANTMENT_" + k.toUpperCase(Locale.ROOT) + "_" + en.getIntOr(k, 1);
            }
         }

         return id.isEmpty() ? null : id;
      } else {
         return null;
      }
   }
}
