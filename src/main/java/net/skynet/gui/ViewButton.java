package net.skynet.gui;

import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.Fmt;
import net.skynet.Profiles;
import net.skynet.SkyNetClient;
import net.skynet.common.Slots;

/**
 * Rechtsklick auf einen Spieler: im Profil-Menue erscheint unter „Selected Emblem“ ein SkyNet-Knopf.
 * Klick = SkyNet View (Profil + 3D-Skin dieses Spielers). Nur Anzeige, kein Befehl wird gesendet.
 */
public final class ViewButton {
   private static String lastName = null;
   private static long lastAt = 0L;

   private ViewButton() {
   }

   public static void register() {
      UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
         try {
            if (world.isClientSide() && entity instanceof Player p && p != player) {
               lastName = p.getName().getString();
               lastAt = System.currentTimeMillis();
            }
         } catch (Throwable t) {
         }
         return InteractionResult.PASS;
      });
      ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
         if (screen instanceof AbstractContainerScreen<?> acs) {
            Button b = Button.builder(Component.literal(""), x -> {
               String n = target(acs);
               if (n != null) {
                  SkyNetClient.viewPlayer(n);
               }
            }).bounds(-100, -100, 18, 18).build();
            b.visible = false;
            Screens.getWidgets(screen).add(b);
            ScreenEvents.afterExtract(screen).register((sc, g, mx, my, pt) -> net.skynet.Safe.run("view button", () -> place(acs, b, g, mx, my)));
         }
      });
   }

   private static String strip(String s) {
      return s == null ? "" : s.replaceAll("§.", "").trim();
   }

   private static Slot emblem(AbstractContainerScreen<?> acs) {
      for (Slot sl : acs.getMenu().slots) {
         ItemStack it = sl.getItem();
         if (it != null && !it.isEmpty() && strip(it.getHoverName().getString()).toLowerCase(Locale.ROOT).contains("emblem")) {
            return sl;
         }
      }
      return null;
   }

   /** Name des Spielers: zuletzt per Rechtsklick angeklickt, sonst ein Name aus dem Menue-Titel. */
   private static String target(AbstractContainerScreen<?> acs) {
      if (lastName != null && System.currentTimeMillis() - lastAt < 20000L) {
         return strip(lastName);
      }
      String title = strip(acs.getTitle().getString());
      for (String n : SkyNetClient.onlineNames()) {
         if (title.contains(n)) {
            return n;
         }
      }
      return null;
   }

   private static void place(AbstractContainerScreen<?> acs, Button b, GuiGraphicsExtractor g, int mx, int my) {
      Slot em = emblem(acs);
      if (em == null) {
         b.visible = false;
         b.setX(-100);
         b.setY(-100);
         return;
      }
      int x = Slots.left(acs) + em.x - 1;
      int y = Slots.top(acs) + em.y + 17;
      b.setX(x);
      b.setY(y);
      b.visible = true;
      b.active = true;
      boolean hov = mx >= x && mx < x + 18 && my >= y && my < y + 18;
      long now = System.currentTimeMillis();
      float pu = (float)(0.5 + 0.5 * Math.sin(now / 450.0));
      Font f = Minecraft.getInstance().font;
      Theme.rrect(g, x - 1, y - 1, 20, 20, 4, Theme.alpha(0xFFB57CFF, (int)((hov ? 140.0F : 50.0F + 40.0F * pu))));
      Theme.box(g, x, y, 18, 18, hov ? 0xFF2B1A6E : 0xFF150F38, hov ? 0xFFFFC938 : 0xFF7A4CFF);
      Mystic.tex(g, Mystic.logoNow(), x + 2, y + 2, 14, 14, 192, 192, -1);
      if (hov) {
         String n = target(acs);
         List<Component> tip = n == null
            ? List.of(Component.literal("§6SkyNet View"), Component.literal(Fmt.tr("§cSpielername nicht erkannt", "§cPlayer name not recognised")))
            : List.of(
               Component.literal("§6SkyNet View"),
               Component.literal(Fmt.tr("§7Profil und 3D-Skin von §f", "§7Profile and 3D skin of §f") + n),
               Component.literal(Fmt.tr("§eKlick zum Ansehen", "§eClick to view"))
            );
         g.setComponentTooltipForNextFrame(f, tip, mx, my);
         b.active = n != null;
      }
   }
}
