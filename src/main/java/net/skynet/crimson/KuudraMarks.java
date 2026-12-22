package net.skynet.crimson;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Giant;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Fx;
import net.skynet.common.Marks;
import net.skynet.common.World;
import net.skynet.qol.Gui;

/** Kuudra in der Welt: Supplies, Ballista, Fuel, Safe Spots, Perlenziele, Kuudra selbst, Bodenwarnung, Giftpfeile. */
final class KuudraMarks {
   private static final int[][] SAFE = {{-141, 77, -91}, {-141, 76, -90}, {-90, 77, -128}};
   private static final int[][] PEARLS = {{-43, 120, -149}, {-97, 157, -112}, {-70, 79, -134}, {-110, 155, -106}, {-105, 157, -100}, {-106, 165, -101}, {-134, 77, -138}, {-113, 77, -68}, {-67, 77, -122},
      {-85, 78, -128}, {-95, 161, -105}, {-26, 126, -111}, {-103, 160, -109}, {-65, 76, -87}, {-140, 78, -90}, {-130, 79, -113}, {-45, 135, -138}, {-35, 138, -124}};
   private static final List<BlockPos> CRATES = new ArrayList<>();
   private static final List<BlockPos> BUILD = new ArrayList<>();
   private static Entity kuudra;
   private static int ticks;
   private static boolean inside;
   private static int slot = -1;
   private static int danger;
   private static long dangerAt;

   private KuudraMarks() {
   }

   /** Riesen tragen die Kisten; sie liegt 4,5 Bloecke neben ihm auf Hoehe der Lava. */
   static BlockPos crate(double x, double z, float yaw) {
      double a = Math.toRadians(yaw + 115.0F);
      return BlockPos.containing(x + 4.5 * Math.cos(a), 75, z + 4.5 * Math.sin(a));
   }

   static void tick(Minecraft mc) {
      if (ticks++ % 10 == 0) {
         inside = World.area().startsWith("Kuudra's Hollow");
      }
      if (mc.player == null || mc.level == null || !inside) {
         CRATES.clear();
         BUILD.clear();
         kuudra = null;
         danger = 0;
         return;
      }
      CrimsonConfig.Data d = CrimsonConfig.D;
      if (ticks % 10 == 1) {
         CRATES.clear();
         BUILD.clear();
         kuudra = null;
         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof Giant g && g.getY() < 67) {
               CRATES.add(crate(g.getX(), g.getZ(), g.getYRot()));
            } else if (e instanceof MagmaCube m && m.getSize() == 30) {
               kuudra = m;
            } else if (e instanceof ArmorStand a && a.getName().getString().contains("SNEAK + PUNCH")) {
               BUILD.add(a.blockPosition());
            }
         }
      }
      if (d.kuudraWarnings) {
         warn(mc);
      }
      if (!d.kuudraMarks) {
         return;
      }
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         for (BlockPos b : CRATES) {
            Marks.block(b, 0xFF6464, true);
            Marks.label(mc, Vec3.atCenterOf(b).add(0, 1.2, 0), Kuudra.phase >= 2 ? "Fuel" : "Supply", 0xFF6464);
         }
         for (BlockPos b : BUILD) {
            Marks.block(b, 0x5CFF7A, true);
            Marks.label(mc, Vec3.atCenterOf(b).add(0, 1.2, 0), "Build", 0x5CFF7A);
         }
         if (kuudra != null) {
            Marks.box(kuudra.getBoundingBox(), 0xFF9A3C, 3.0F, true);
         }
         if (Kuudra.phase >= 0 && Kuudra.phase < 3) {
            for (int[] p : SAFE) {
               Marks.block(new BlockPos(p[0], p[1], p[2]), 0x55A0FF, false);
            }
            for (int[] p : PEARLS) {
               Marks.block(new BlockPos(p[0], p[1], p[2]), 0x39757D, false);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   /** Der Boden faerbt sich vor Kuudras Schlag von gruen nach rot; 0 = sicher, 6 = rot */
   static int level(BlockState s) {
      return s.is(Blocks.DYED_TERRACOTTA.green()) ? 1 : s.is(Blocks.DYED_TERRACOTTA.lime()) ? 2 : s.is(Blocks.DYED_TERRACOTTA.yellow()) ? 3
         : s.is(Blocks.DYED_TERRACOTTA.orange()) ? 4 : s.is(Blocks.DYED_TERRACOTTA.pink()) ? 5 : s.is(Blocks.DYED_TERRACOTTA.red()) ? 6 : 0;
   }

   private static void warn(Minecraft mc) {
      long now = System.currentTimeMillis();
      int l = 0;
      for (int i = 1; i <= 5 && l == 0; i++) {
         l = level(mc.level.getBlockState(mc.player.blockPosition().below(i)));
      }
      if (l != danger || l > 0 && now - dangerAt > 900L) {
         if (l > 0) {
            Fx.title(new String[]{"", "§2", "§a", "§e", "§6", "§d", "§c§l"}[l] + "DANGER", "", 20);
            if (l > danger) {
               Fx.sound("block.note_block.pling", 0.6F + l * 0.2F, 0.8F);
            }
         }
         danger = l;
         dangerAt = now;
      }
      int s = mc.player.getInventory().getSelectedSlot();
      if (s != slot) {
         slot = s;
         if (Kuudra.phase == 2 && s != 8 && mc.player.getInventory().getItem(s).getItem() instanceof BowItem) {
            int n = 0;
            for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
               ItemStack st = mc.player.getInventory().getItem(i);
               n += "TOXIC_ARROW_POISON".equals(Gui.sbId(st)) ? st.getCount() : 0;
            }
            if (n < 16) {
               Fx.title(n == 0 ? "§cNo Arrow Poison" : "§eLow Arrow Poison", n == 0 ? "" : "§7" + n + " left", 40);
            }
         }
      }
   }

   static String debug() {
      return "crates " + CRATES.size() + ", build " + BUILD.size() + ", kuudra " + (kuudra != null) + ", danger " + danger;
   }
}
