package net.skynet.music;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Hud {
   private static final int PAD = 6;
   private static final int COVER = 40;
   private static final int GAP = 8;
   private static final int H = 52;
   private static final int MIN_TEXT = 110;
   private static final int MAX_TEXT = 170;

   private Hud() {
   }

   public static void render(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      if (Config.D.hud && !(mc.gui.screen() instanceof MusicScreen)) {
         Library l = MusicClient.active();
         Track t = l.now();
         if (t != null) {
            draw(g, mc, l, t, Config.D.hudSize / 100.0F, Config.D.hudCorner);
         }
      }
   }

   static void draw(GuiGraphicsExtractor g, Minecraft mc, Library l, Track t, float scale, int corner) {
      Font font = mc.font;
      boolean cover = Config.D.hudCover;
      int textW = Math.max(110, Math.min(170, Math.max(font.width(t.title()) + 14, font.width(t.artist()))));
      int w = 6 + (cover ? 48 : 0) + textW + 6;
      int h = 52;
      float sw = mc.getWindow().getGuiScaledWidth() / scale;
      float sh = mc.getWindow().getGuiScaledHeight() / scale;
      int x = corner % 2 == 0 ? 4 : (int)sw - w - 4;
      int y = corner < 2 ? 4 : (int)sh - h - 4;
      g.pose().pushMatrix();
      g.pose().scale(scale, scale);
      if (!net.skynet.common.Overlays.begin(g, "music", scale, x, y, w, h, sw, sh)) {
         g.pose().popMatrix();
         return;
      }
      Theme.box(g, x, y, w, h, Theme.alpha(-15789022, 230), Theme.alpha(l.color(), 136));
      int tx = x + 6;
      if (cover) {
         Cover.draw(g, t.art(), x + 6, y + 6, 40, l.color());
         tx += 48;
      }

      int ty = y + 6;
      g.text(font, Theme.fit(font, t.title(), textW - 14), tx, ty, -1446409, true);
      Theme.eq(g, tx + textW - 11, ty, 8, l.color(), l.playing());
      g.text(font, Theme.fit(font, t.artist(), textW), tx, ty + 11, -7892824, false);
      long pos = l.positionMs();
      long dur = Math.max(1L, t.durationMs());
      int ry = ty + 22;
      g.text(font, Theme.time(pos), tx, ry, -10656384, false);
      String d = Theme.time(dur);
      int dx = tx + textW - font.width(d);
      g.text(font, d, dx, ry, -10656384, false);
      if (!l.playing()) {
         int px = dx - 12;
         g.fill(px, ry, px + 2, ry + 7, -10656384);
         g.fill(px + 4, ry, px + 6, ry + 7, -10656384);
      }

      int by = y + h - 6 - 2;
      g.fill(tx, by, tx + textW, by + 2, -13945515);
      g.fill(tx, by, tx + (int)(textW * Math.min(1.0, (double)pos / dur)), by + 2, l.color());
      net.skynet.common.Overlays.end(g);
      g.pose().popMatrix();
   }
}
