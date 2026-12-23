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
            b.setVisible(false);
            b.setAlpha(0.0F); // nur die eigene Pille ist sichtbar, der Vanilla-Knopf bleibt klickbar, aber unsichtbar
            Screens.getWidgets(screen).add(b);
            // afterForeground: vor dem Item-Tooltip zeichnen, damit der Knopf ihn nicht verdeckt (Pose dort = Menü-Ursprung)
            ScreenEvents.afterForeground(screen).register((sc, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks(); net.skynet.Safe.run("view button", () -> {
               org.joml.Matrix3x2fStack pose = g.pose();
               float tx = pose.m20();
               float ty = pose.m21();
               pose.pushMatrix();
               pose.translate(-tx, -ty);
               try {
                  place(acs, b, g, mx, my);
               } finally {
                  pose.popMatrix();
               }
            }); });
         }
      });
   }

   private static String strip(String s) {
      return net.skynet.common.Theme.strip(s).trim();
   }

   private static int emScreen;
   private static int emIndex = -1;
   private static long emAt;

   /** Das Emblem nur alle 0,25 s suchen, nicht in jedem Bild über alle Slots. */
   private static Slot emblem(AbstractContainerScreen<?> acs) {
      long now = System.currentTimeMillis();
      int id = System.identityHashCode(acs);
      if (id != emScreen || now - emAt > 250L) {
         emScreen = id;
         emAt = now;
         Slot found = findEmblem(acs);
         emIndex = found == null ? -1 : acs.getMenu().slots.indexOf(found);
      }
      return emIndex >= 0 && emIndex < acs.getMenu().slots.size() ? acs.getMenu().slots.get(emIndex) : null;
   }

   private static Slot findEmblem(AbstractContainerScreen<?> acs) {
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

   /** true, wenn das Rechteck kein Item im Menue und nichts ausserhalb des Bildschirms verdeckt. */
   private static boolean free(AbstractContainerScreen<?> acs, int l, int t, int x, int y, int w, int h) {
      Minecraft mc = Minecraft.getInstance();
      if (x < 2 || y < 2 || x + w > mc.getWindow().getGuiScaledWidth() - 2 || y + h > mc.getWindow().getGuiScaledHeight() - 2) {
         return false;
      }
      if (net.skynet.qol.QuickNav.occupied(acs, x, y, w, h)) {
         return false; // Quick-Nav-Reiter, Lupe und Suchfeld nicht verdecken (sie würden auch den Klick schlucken)
      }
      for (Slot sl : acs.getMenu().slots) {
         int sx = l + sl.x - 1;
         int sy = t + sl.y - 1;
         if (sx < x + w && sx + 18 > x && sy < y + h && sy + 18 > y) {
            ItemStack it = sl.getItem();
            if (it != null && !it.isEmpty() && !isFiller(it)) {
               return false;
            }
         }
      }
      return true;
   }

   /** Glasscheiben-Fueller im Hypixel-Menue zaehlen als leer. */
   private static boolean isFiller(ItemStack it) {
      String n = strip(it.getHoverName().getString());
      return n.isEmpty() && it.getItem().toString().contains("glass_pane");
   }

   private static void place(AbstractContainerScreen<?> acs, Button b, GuiGraphicsExtractor g, int mx, int my) {
      Slot em = emblem(acs);
      if (em == null) {
         b.setVisible(false);
         b.setX(-100);
         b.setY(-100);
         return;
      }
      Font f = Minecraft.getInstance().font;
      // Ein Knopf: Logo + „Open Profile“, damit klar ist, was er macht
      String lbl = "Open Profile";
      int w = 18 + f.width(lbl) + 6;
      int h = 18;
      int l = Slots.left(acs);
      int t = Slots.top(acs);
      int ex = l + em.x - 1;
      int ey = t + em.y - 1;
      // Platz suchen, der keine Items im Menue verdeckt: unter, ueber, rechts, links vom Emblem
      int[][] cand = {
         {ex + 9 - w / 2, ey + 18}, {ex + 9 - w / 2, ey - 18}, {ex + 18, ey}, {ex - w, ey},
         {ex + 9 - w / 2, ey + 36}, {l - w - 4, ey}
      };
      int x = cand[cand.length - 1][0]; // Notfall: links neben dem Menü
      int y = cand[cand.length - 1][1];
      for (int[] c : cand) {
         if (free(acs, l, t, c[0], c[1], w, h)) {
            x = c[0];
            y = c[1];
            break;
         }
      }
      b.setX(x);
      b.setY(y);
      b.setWidth(w);
      b.setVisible(true);
      b.active = true;
      boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
      long now = System.currentTimeMillis();
      float pu = (float)(0.5 + 0.5 * Math.sin(now / 450.0));
      Boxes.hold();
      try {
         Theme.rrect(g, x - 1, y - 1, w + 2, h + 2, 6, Theme.alpha(0xFFB57CFF, (int)((hov ? 140.0F : 50.0F + 40.0F * pu))));
         Theme.rrect(g, x, y, w, h, 5, hov ? 0xFF2B1A6E : 0xFF1A1240, hov ? 0xFF1E1352 : 0xFF0E0A2A);
         Theme.ring(g, x, y, w, h, 5, hov ? 0xFFFFC938 : 0xFF7A4CFF);
      } finally {
         Boxes.release(g);
      }
      Mystic.tex(g, Mystic.logoNow(), x + 2, y + 2, 14, 14, 192, 192, -1);
      g.text(f, lbl, x + 18, y + 5, hov ? 0xFFFFE08A : 0xFFE9DDFF, true);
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
