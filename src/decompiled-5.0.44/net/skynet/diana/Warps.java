package net.skynet.diana;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public final class Warps {
   public static volatile Warps.Suggestion current = null;
   private static long usedAt = 0L;

   private Warps() {
   }

   public static void tick(Minecraft mc) {
      current = null;
      if (mc.player != null && Config.D.warpHelper && Burrows.active() && Island.hub()) {
         Burrows.Target t = Burrows.target();
         if (t != null) {
            Vec3 me = mc.player.position();
            double toTarget = Math.sqrt(t.pos().distToCenterSqr(me));
            Warps.Warp best = null;
            double bd = Double.MAX_VALUE;

            for (Warps.Warp w : Warps.Warp.values()) {
               if (!Config.D.warpOff.contains(w.name())) {
                  double d = Math.sqrt(w.pos.distSqr(t.pos())) + w.extra;
                  if (d < bd) {
                     bd = d;
                     best = w;
                  }
               }
            }

            if (best != null) {
               int saved = (int)Math.round(toTarget - bd);
               if (saved > Config.D.warpMinSave) {
                  current = new Warps.Suggestion(best, saved);
               }
            }
         }
      }
   }

   public static void use() {
      Minecraft mc = Minecraft.getInstance();
      Warps.Suggestion s = current;
      long now = System.currentTimeMillis();
      if (s != null && mc.getConnection() != null && now - usedAt >= 1000L) {
         usedAt = now;
         mc.getConnection().sendCommand("warp " + s.warp().command);
         DianaClient.msg(Theme.tr("§7Warp nach §b", "§7Warping to §b") + s.warp().display + Theme.tr(" §8(spart ", " §8(saves ") + s.saved() + "m)");
      }
   }

   public record Suggestion(Warps.Warp warp, int saved) {
   }

   public enum Warp {
      HUB("Hub", "hub", new BlockPos(-3, 70, -70), 2),
      CASTLE("Castle", "castle", new BlockPos(-250, 130, 45), 10),
      CRYPT("Crypt", "crypt", new BlockPos(-190, 74, -88), 15),
      DA("Dark Auction", "da", new BlockPos(91, 74, 173), 2),
      MUSEUM("Museum", "museum", new BlockPos(-75, 76, 81), 2),
      WIZARD("Wizard", "wizard", new BlockPos(42, 122, 69), 5);

      public final String display;
      public final String command;
      public final BlockPos pos;
      public final int extra;

      Warp(String d, String c, BlockPos p, int e) {
         this.display = d;
         this.command = c;
         this.pos = p;
         this.extra = e;
      }
   }
}
