package net.skynet;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.skynet.common.Theme;
import net.skynet.dungeons.Dungeon;

public final class Perf {
   private static final double PLAYER = 1600.0;
   private static final double ITEM = 784.0;
   private static final double ORB = 256.0;
   private static volatile boolean skyblock = false;
   private static int ticks = 0;

   private Perf() {
   }

   public static void tick(Minecraft mc) {
      if (++ticks % 20 == 0) {
         boolean sb = false;

         try {
            if (mc.level != null) {
               Objective o = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
               sb = o != null && Theme.strip(o.getDisplayName().getString()).toUpperCase(Locale.ROOT).contains("SKYBLOCK");
            }
         } catch (Exception var3) {
         }

         skyblock = sb;
      }
   }

   public static boolean onSkyBlock() {
      return skyblock;
   }

   public static boolean cull(Entity e, double x, double y, double z) {
      if (!skyblock || !Store.S.fpsBoost) {
         return false;
      } else if (e instanceof ItemEntity) {
         return e.distanceToSqr(x, y, z) > 784.0;
      } else if (e instanceof ExperienceOrb) {
         return e.distanceToSqr(x, y, z) > 256.0;
      } else if (e instanceof Player p) {
         return p != Minecraft.getInstance().player && !Dungeon.inDungeon ? e.distanceToSqr(x, y, z) > 1600.0 : false;
      } else {
         return false;
      }
   }
}
