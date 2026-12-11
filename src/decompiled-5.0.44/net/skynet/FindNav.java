package net.skynet;

import java.lang.reflect.Field;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.skynet.gui.Theme;

public final class FindNav {
   private static volatile String id;
   private static volatile String uuid;
   private static volatile String label;
   private static volatile long until = 0L;
   private static Field leftF;
   private static Field topF;

   private FindNav() {
   }

   public static void register() {
      ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
         if (screen instanceof AbstractContainerScreen<?> acs) {
            ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> draw(acs, g));
         }
      });
   }

   public static void go(Profiles.PItem it, Profiles.Cont c) {
      id = it.id();
      uuid = it.uuid();
      label = it.where();
      until = System.currentTimeMillis() + 25000L;
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         String key = c == null ? it.cont() : c.key();
         if (!key.equals("inv") && !key.equals("armor")) {
            if (c == null || c.command().isEmpty()) {
               mc.gui.setScreen(null);
               SkyNetClient.msg(Fmt.tr("§7Öffne §f", "§7Open §f") + label + Fmt.tr(" §7– der Slot leuchtet dann grün.", " §7– the slot will glow green."));
               return;
            }

            SkyNetClient.run(c.command());
         } else {
            mc.gui.setScreen(new InventoryScreen(mc.player));
         }

         SkyNetClient.msg(Fmt.tr("§a→ §f", "§a→ §f") + it.name() + " §7· " + label);
      }
   }

   private static int field(AbstractContainerScreen<?> s, String name, int fallback) {
      try {
         Field f = name.equals("leftPos") ? leftF : topF;
         if (f == null) {
            f = AbstractContainerScreen.class.getDeclaredField(name);
            f.setAccessible(true);
            if (name.equals("leftPos")) {
               leftF = f;
            } else {
               topF = f;
            }
         }

         return f.getInt(s);
      } catch (Exception e) {
         return fallback;
      }
   }

   private static boolean matches(ItemStack st) {
      if (st.isEmpty()) {
         return false;
      } else {
         CustomData cd = st.get(DataComponents.CUSTOM_DATA);
         if (cd == null) {
            return false;
         } else {
            return uuid != null && !uuid.isEmpty() ? uuid.equals(cd.copyTag().getStringOr("uuid", "")) : id != null && id.equals(SkyNetClient.skyblockId(st));
         }
      }
   }

   private static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      long now = System.currentTimeMillis();
      if (id != null && now <= until) {
         int left = field(s, "leftPos", (s.width - 176) / 2);
         int top = field(s, "topPos", (s.height - 166) / 2);
         g.nextStratum();
         float pulse = (float)(0.5 + 0.5 * Math.sin(now / 160.0));
         int a = 96 + (int)(159.0F * pulse);
         boolean found = false;

         for (Slot sl : s.getMenu().slots) {
            if (matches(sl.getItem())) {
               found = true;
               int x = left + sl.x;
               int y = top + sl.y;
               g.fill(x - 2, y - 2, x + 18, y + 18, Theme.alpha(-13315175, a / 3));
               g.fill(x - 2, y - 2, x + 18, y - 1, Theme.alpha(-13315175, a));
               g.fill(x - 2, y + 17, x + 18, y + 18, Theme.alpha(-13315175, a));
               g.fill(x - 2, y - 2, x - 1, y + 18, Theme.alpha(-13315175, a));
               g.fill(x + 17, y - 2, x + 18, y + 18, Theme.alpha(-13315175, a));
               g.text(Minecraft.getInstance().font, "▼", x + 5, y - 11, Theme.alpha(-13315175, 255), true);
            }
         }

         String msg = found ? "§a✔ " + Fmt.tr("Hier ist dein Item", "Here is your item") : "§e" + Fmt.tr("Suche: ", "Looking for: ") + label;
         int tw = Minecraft.getInstance().font.width(Fmt.stripColor(msg));
         g.text(Minecraft.getInstance().font, msg, s.width / 2 - tw / 2, Math.max(2, top - 24), -1, true);
      }
   }
}
