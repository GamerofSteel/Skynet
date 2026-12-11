package net.skynet.hollows;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.hollows.Config.WP;

public final class Minimap {
   private static final int JUNGLE = -14718139;
   private static final int MITHRIL = -14787981;
   private static final int GOBLIN = -8760296;
   private static final int PRECURSOR = -13746292;
   private static final int NUCLEUS = -9744456;

   private Minimap() {
   }

   private static int mx(int x, double wx, int size) {
      return x + (int)Math.round((wx - 202.0) / 621.0 * size);
   }

   public static void draw(GuiGraphicsExtractor g, int x, int y, int size, boolean labels) {
      draw(g, x, y, size, labels, 1.0F);
   }

   public static void draw(GuiGraphicsExtractor g, int x, int y, int size, boolean labels, float op) {
      Minecraft mc = Minecraft.getInstance();
      Font f = mc.font;
      int h = size / 2;
      int ra = (int)(204.0F * op);
      Theme.box(g, x - 3, y - 3, size + 6, size + 6, Theme.alpha(-15789022, (int)(232.0F * op)), Theme.alpha(-18905, (int)(153.0F * Math.max(0.4F, op))));
      g.fill(x, y, x + h, y + h, Theme.alpha(-14718139, ra));
      g.fill(x + h, y, x + size, y + h, Theme.alpha(-14787981, ra));
      g.fill(x, y + h, x + h, y + size, Theme.alpha(-8760296, ra));
      g.fill(x + h, y + h, x + size, y + size, Theme.alpha(-13746292, ra));

      for (int i = 1; i < 4; i++) {
         g.fill(x + size * i / 4, y, x + size * i / 4 + 1, y + size, 587202559);
         g.fill(x, y + size * i / 4, x + size, y + size * i / 4 + 1, 587202559);
      }

      int nr = Math.max(4, size * 70 / 621);
      int ncx = mx(x, 513.0, size);
      int ncy = mx(y, 513.0, size);
      Theme.round(g, ncx - nr, ncy - nr, nr * 2, nr * 2, Theme.alpha(-9744456, (int)(238.0F * Math.max(0.5F, op))));
      if (labels) {
         float s = size >= 200 ? 1.0F : 0.75F;
         label(g, f, "Jungle", x + h / 2, y + 5, s, -1719737680);
         label(g, f, "Mithril Deposits", x + h + h / 2, y + 5, s, -1717838603);
         label(g, f, "Goblin Holdout", x + h / 2, y + size - 12, s, -1711288454);
         label(g, f, "Precursor Remnants", x + h + h / 2, y + size - 12, s, -1716009985);
      }

      for (WP w : Hollows.displayed()) {
         int px = mx(x, w.x, size);
         int py = mx(y, w.z, size);
         if (px >= x && py >= y && px <= x + size && py <= y + size) {
            boolean done = false;

            for (Crystal c : Crystal.values()) {
               if (c.name().equals(w.kind) && Hollows.STATES.get(c) == Crystal.State.PLACED) {
                  done = true;
               }
            }

            int r = size >= 200 ? 4 : 3;
            g.fill(px - r - 1, py - r - 1, px + r + 1, py + r + 1, -16316145);
            g.fill(px - r, py - r, px + r, py + r, done ? Theme.alpha(w.color, 119) : w.color);
            if (w.approx) {
               g.fill(px - r + 2, py - r + 2, px + r - 2, py + r - 2, -16316145);
            }

            if (done) {
               g.text(f, "✔", px - 3, py - 4, -1, true);
            }

            if (labels && size >= 160) {
               String shortName = "NUCLEUS".equals(w.kind) ? "Nucleus" : w.name.split(" · ")[0];
               int tw = f.width(shortName);
               int lx = px + r + 3 + tw > x + size - 2 ? px - r - 3 - tw : px + r + 3;
               g.text(f, shortName, lx, py - 4, -1446409, true);
            }
         }
      }

      if (mc.player != null) {
         double wx = mc.player.getX();
         double wz = mc.player.getZ();
         int px = Math.max(x, Math.min(x + size, mx(x, wx, size)));
         int py = Math.max(y, Math.min(y + size, mx(y, wz, size)));
         double yaw = Math.toRadians(mc.player.getYRot());
         double dx = -Math.sin(yaw);
         double dz = Math.cos(yaw);

         for (int i = 0; i <= 7; i++) {
            int ax = px + (int)Math.round(dx * i);
            int ay = py + (int)Math.round(dz * i);
            g.fill(ax - 1, ay - 1, ax + 1, ay + 1, -1);
         }

         g.fill(px - 3, py - 3, px + 3, py + 3, -16316145);
         g.fill(px - 2, py - 2, px + 2, py + 2, -18905);
         if (mc.player.getY() < 64.0) {
            g.text(f, "§c▼ Magma Fields", x + 3, y + size - 10, -1, true);
         }
      }
   }

   private static void label(GuiGraphicsExtractor g, Font f, String s, int cx, int cy, float scale, int color) {
      g.pose().pushMatrix();
      g.pose().translate(cx, cy);
      g.pose().scale(scale, scale);
      g.text(f, s, -f.width(s) / 2, 0, color, true);
      g.pose().popMatrix();
   }

   public static int[] hud(GuiGraphicsExtractor g, int vw, int vh) {
      int size = Math.max(40, Config.D.mapPx / Math.max(1, Config.D.hudScale));
      int textH = Config.D.mapCoords ? 22 : 0;
      int[] b = Hud.corner(vw, vh, size, size + textH);
      int x = b[0];
      int y = b[1];
      draw(g, x, y, size, Config.D.mapLabels, Config.D.mapOpacity / 100.0F);
      if (Config.D.mapCoords) {
         Minecraft mc = Minecraft.getInstance();
         Font f = mc.font;
         String z = Hollows.zone.isEmpty() && mc.player != null ? Hollows.regionAt(mc.player.getX(), mc.player.getY(), mc.player.getZ()) : Hollows.zone;
         String coords = mc.player == null ? "" : mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ();
         int ty = y + size + 5;
         boolean right = Config.D.mapCorner == 0 || Config.D.mapCorner == 2;
         String zf = Theme.fit(f, z, size);
         g.text(f, zf, right ? x + size - f.width(zf) : x, ty, -10390, true);
         g.text(f, coords, right ? x + size - f.width(coords) : x, ty + 10, -7892824, true);
      }

      return new int[]{x, y, size, size + textH};
   }

   public static String hint() {
      return Theme.tr("Karte der Crystal Hollows", "Crystal Hollows map");
   }
}
