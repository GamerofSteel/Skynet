package net.skynet.hollows;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.common.Overlays;

public final class Hud {
   private Hud() {
   }

   public static boolean active() {
      return Hollows.inHollows || Config.D.alwaysWaypoints || Divan.inMines();
   }

   public static void render(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         double gui = mc.getWindow().getGuiScale();
         float s = (float)Math.min(1.0, Config.D.hudScale / gui);
         int vw = (int)(mc.getWindow().getGuiScaledWidth() / s);
         int vh = (int)(mc.getWindow().getGuiScaledHeight() / s);
         boolean screenOpen = mc.gui.screen() != null;
         g.pose().pushMatrix();
         g.pose().scale(s, s);
         if (active() && Config.D.markers && !screenOpen) {
            Markers.draw(g, vw, vh);
         }

         if ((active() || Config.D.mapAlways) && !screenOpen) {
            int[] box = Config.D.minimap ? mapRect(vw, vh) : corner(vw, vh, 0, 0);
            if (Config.D.minimap && Overlays.begin(g, "hollows_map", s, box[0], box[1], box[2], box[3], vw, vh)) {
               Minimap.hud(g, vw, vh);
               Overlays.end(g);
            }
            int[] t = timerRect(box);
            if (Config.D.timer && Overlays.begin(g, "hollows_timer", s, t[0], t[1], t[2], t[3], vw, vh)) {
               runBox(g, vw, vh, box);
               Overlays.end(g);
            }
         }

         if (Divan.inMines() && Config.D.metalDetector && !screenOpen) {
            int[] d = divanRect(vw);
            if (Overlays.begin(g, "hollows_divan", s, d[0], d[1], d[2], d[3], vw, vh)) {
               divanBox(g, mc, vw);
               Overlays.end(g);
            }
         }

         g.pose().popMatrix();
      }
   }

   static float base() {
      return (float)Math.min(1.0, Config.D.hudScale / (double)Minecraft.getInstance().getWindow().getGuiScale());
   }

   /** Gleiche Rechnung wie Minimap.hud */
   static int[] mapRect(int vw, int vh) {
      int size = Math.max(40, Config.D.mapPx / Math.max(1, Config.D.hudScale));
      return corner(vw, vh, size, size + (Config.D.mapCoords ? 22 : 0));
   }

   static int[] timerRect(int[] map) {
      int w = 102;
      int h = 44;
      boolean bottom = Config.D.mapCorner >= 2;
      boolean right = Config.D.mapCorner == 0 || Config.D.mapCorner == 2;
      int y = bottom ? map[1] - h - 6 : map[1] + map[3] + 6;
      if (map[2] == 0) {
         y = bottom ? map[1] + map[3] - h : map[1];
      }
      return new int[]{right ? map[0] + map[2] - w : map[0], y, w, h};
   }

   static int[] divanRect(int vw) {
      return new int[]{vw / 2 - 98, 34, 196, 28 + Divan.PARTS.length * 11};
   }

   private static void divanBox(GuiGraphicsExtractor g, Minecraft mc, int vw) {
      Font f = mc.font;
      boolean[] have = Divan.partsHeld();
      int w = 196;
      int h = 28 + Divan.PARTS.length * 11;
      int x = vw / 2 - w / 2;
      int y = 34;
      Theme.box(g, x, y, w, h, Theme.alpha(-15789022, 216), Theme.alpha(Crystal.JADE.color, 170));
      g.text(f, "✦ Mines of Divan", x + 8, y + 6, Crystal.JADE.color, true);
      String st = Divan.candidates() == 1
         ? Theme.tr("§aSchatz markiert", "§aTreasure marked")
         : (
            Divan.candidates() > 1
               ? "§e" + Divan.candidates() + Theme.tr(" Stellen", " spots")
               : (Divan.centerKnown() ? Theme.tr("§7Metal Detector halten", "§7Hold Metal Detector") : Theme.tr("§7Suche Keeper…", "§7Looking for Keepers…"))
         );
      g.text(f, st, x + w - 8 - f.width(Hollows.clean(st)), y + 6, -1446409, false);
      int ly = y + 19;

      for (int i = 0; i < Divan.PARTS.length; i++) {
         String n = (have[i] ? "§a✔ " : "§8✖ §7") + Divan.PARTS[i][0].replace("Scavenged ", "") + " §8→ Keeper of " + Divan.PARTS[i][1];
         g.text(f, n, x + 8, ly, -1446409, false);
         ly += 11;
      }
   }

   public static int[] corner(int vw, int vh, int w, int h) {
      int m = 8;

      return switch (Config.D.mapCorner) {
         case 1 -> new int[]{m, m, w, h};
         case 2 -> new int[]{vw - w - m, vh - h - m - 40, w, h};
         case 3 -> new int[]{m, vh - h - m - 40, w, h};
         default -> new int[]{vw - w - m, m, w, h};
      };
   }

   private static void runBox(GuiGraphicsExtractor g, int vw, int vh, int[] map) {
      Font f = Minecraft.getInstance().font;
      int w = 102;
      int h = 44;
      boolean bottom = Config.D.mapCorner >= 2;
      boolean right = Config.D.mapCorner == 0 || Config.D.mapCorner == 2;
      int x = right ? map[0] + map[2] - w : map[0];
      int y = bottom ? map[1] - h - 6 : map[1] + map[3] + 6;
      if (map[2] == 0) {
         y = bottom ? map[1] + map[3] - h : map[1];
      }

      Theme.box(g, x, y, w, h, Theme.alpha(-15789022, 224), Theme.alpha(-13945515, 255));
      Crystal[] cs = Crystal.values();
      int seg = (w - 6) / cs.length;

      for (int i = 0; i < cs.length; i++) {
         boolean on = Hollows.STATES.get(cs[i]) == Crystal.State.PLACED;
         boolean found = Hollows.STATES.get(cs[i]) == Crystal.State.FOUND;
         g.fill(x + 3 + i * seg, y + 1, x + 3 + (i + 1) * seg - 1, y + 2, Theme.alpha(cs[i].color, on ? 255 : (found ? 153 : 51)));
      }

      if (Hollows.runStart > 0L) {
         int sx = (int)(System.currentTimeMillis() / 8L % (w + 40)) - 20;
         if (sx > 3 && sx < w - 13) {
            g.fill(x + sx, y + 1, x + sx + 10, y + 2, -1140850689);
         }
      }

      String t = Hollows.runStart > 0L ? Theme.time(System.currentTimeMillis() - Hollows.runStart) : Theme.tr("bereit", "ready");
      g.text(f, "NUCLEUS", x + 6, y + 5, -10656384, false);
      g.text(f, t, x + w - 6 - f.width(t), y + 5, Hollows.runStart > 0L ? -10390 : -7892824, true);
      int ix = x + 6;

      for (Crystal c : Crystal.values()) {
         Crystal.State st = Hollows.STATES.get(c);
         int bg = st == Crystal.State.PLACED ? Theme.alpha(c.color, 85) : (st == Crystal.State.FOUND ? Theme.alpha(c.color, 40) : 570886415);
         Theme.round(g, ix, y + 16, 16, 16, bg);
         if (st != Crystal.State.NOT_FOUND) {
            WebIcons.draw(g, c.icon, ix, y + 16, 16, c.color);
         } else {
            g.fill(ix + 6, y + 22, ix + 10, y + 26, Theme.alpha(c.color, 102));
         }

         if (st == Crystal.State.PLACED) {
            g.text(f, "✔", ix + 10, y + 26, -13315175, true);
         }

         ix += 18;
      }

      long best = Config.best();
      String b = "Best " + (best > 0L ? Theme.time(best) : "–") + " · " + Hollows.placed() + "/5";
      g.text(f, Theme.fit(f, b, w - 10), x + 6, y + h - 9, -7892824, false);
   }
}
