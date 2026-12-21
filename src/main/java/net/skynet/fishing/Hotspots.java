package net.skynet.fishing;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.skynet.common.Fx;
import net.skynet.common.World;
import net.skynet.qol.Gui;
import net.skynet.slayer.Markers;

/** Fishing Hotspots: Lichtsäule mit Bonus und Entfernung, Linie zum nächsten, Hinweis wenn er verschwindet. */
public final class Hotspots {
   record Spot(double x, double y, double z, String bonus, double dist) {
   }

   static List<Spot> near = List.of();
   private static int ticks = 0;
   private static long inAt = 0L;

   private Hotspots() {
   }

   static void tick(Minecraft mc) {
      if (++ticks % 10 != 0) {
         return;
      }
      if (!FishingConfig.D.hotspots || mc.level == null || mc.player == null || !rod(mc)) {
         near = List.of();
         return;
      }
      List<Spot> out = new ArrayList<>();
      List<Entity> tags = new ArrayList<>();
      for (Entity e : mc.level.entitiesForRendering()) {
         if (e.getCustomName() != null || e instanceof net.minecraft.world.entity.Display) {
            tags.add(e);
         }
      }
      for (Entity e : tags) {
         List<String> n = World.names(e);
         if (!n.contains("HOTSPOT")) {
            continue;
         }
         String bonus = n.stream().filter(s -> s.startsWith("+")).findFirst().orElse("");
         for (Entity o : tags) {
            if (bonus.isEmpty() && o != e && o.distanceToSqr(e) < 4.0) {
               bonus = World.names(o).stream().filter(s -> s.startsWith("+")).findFirst().orElse("");
            }
         }
         double d = e.distanceTo(mc.player);
         out.add(new Spot(e.getX(), e.getY() - 1.5, e.getZ(), bonus, d));
         if (d < 12.0) {
            inAt = System.currentTimeMillis();
         }
      }
      out.sort((a, b) -> Double.compare(a.dist, b.dist));
      near = out;
   }

   private static boolean rod(Minecraft mc) {
      return Gui.inSkyBlock() && mc.player.getMainHandItem().is(net.minecraft.world.item.Items.FISHING_ROD);
   }

   static void draw(GuiGraphicsExtractor g) {
      if (near.isEmpty() || Minecraft.getInstance().gui.screen() != null) {
         return;
      }
      Markers.begin();
      for (int i = 0; i < near.size(); i++) {
         Spot s = near.get(i);
         if (s.dist > 8.0) {
            Markers.point(g, s.x, s.y, s.z, 0xFFFF6FD0, "§dHotspot §f" + s.bonus + " §7" + Math.round(s.dist) + "m", i == 0 && s.dist > 15.0, true);
         }
      }
   }

   static void onChat(String l) {
      if (FishingConfig.D.hotspots && l.startsWith("The Fishing Hotspot faded away") && System.currentTimeMillis() - inAt < 120_000L) {
         Fx.title("§d§lHOTSPOT GONE", near.size() > 1 ? "§7Next one is marked" : "§7Look for a new one", 30);
         Fx.sound("block.note_block.bass", 1.0F, 1.0F);
      }
   }
}
