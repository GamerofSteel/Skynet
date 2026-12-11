package net.skynet.gui;

import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.Modules;
import net.skynet.Store;

public final class TitleSkin {
   private static final int[] SPARK = new int[]{-18905, -10696449, -5796870, -13315175, -37930};
   private static long opened = 0L;
   private static final Map<AbstractWidget, float[]> HOVER = new WeakHashMap<>();

   private TitleSkin() {
   }

   public static void register() {
      ScreenEvents.AFTER_INIT
         .register(
            (client, screen, w, h) -> {
               if (screen instanceof TitleScreen) {
                  opened = System.currentTimeMillis();
                  Screens.getWidgets(screen)
                     .add(
                        Button.builder(Component.literal("◆ SkyNet"), b -> Minecraft.getInstance().gui.setScreen(new SkyNetScreen(Store.S.lastTab)))
                           .bounds(w - 86, 6, 80, 20)
                           .build()
                     );
                  ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> {
                     draw(s, g);
                     buttons(s, g, mx, my);
                  });
               }
            }
         );
   }

   private static void buttons(Screen s, GuiGraphicsExtractor g, int mx, int my) {
      Font f = Minecraft.getInstance().font;
      long now = System.currentTimeMillis();
      int i = 0;

      for (AbstractWidget w : Screens.getWidgets(s)) {
         if (w.visible && w.getWidth() > 24 && w.getHeight() >= 14) {
            int x = w.getX();
            int y = w.getY();
            int bw = w.getWidth();
            int bh = w.getHeight();
            boolean hov = w.active && mx >= x && mx < x + bw && my >= y && my < y + bh;
            boolean sky = w.getMessage().getString().contains("SkyNet");
            float[] hp = HOVER.computeIfAbsent(w, k -> new float[1]);
            hp[0] += ((hov ? 1.0F : 0.0F) - hp[0]) * 0.25F;
            float t = hp[0];
            float in = Math.max(0.0F, Math.min(1.0F, (float)(now - opened - i * 60) / 400.0F));
            int A = (int)(255.0F * in);
            int bg = sky ? Theme.mix(-12965370, -10862838, t) : Theme.mix(-15789022, -15393746, t);
            int border = !w.active ? -14735552 : Theme.mix(sky ? -4684260 : -13945515, -18905, t);
            g.fill(x + 2, y + bh, x + bw - 2, y + bh + 2, Theme.alpha(-16777216, (int)(80.0F * in)));
            if (sky) {
               float pu = (float)(0.5 + 0.5 * Math.sin(now / 500.0));
               Theme.ring(g, x - 2, y - 2, bw + 4, bh + 4, 5, Theme.alpha(-18905, (int)((48.0F + 64.0F * pu) * in)));
               Theme.ring(g, x - 3, y - 3, bw + 6, bh + 6, 6, Theme.alpha(-18905, (int)((16.0F + 32.0F * pu) * in)));
            }

            Theme.box(g, x, y, bw, bh, Theme.alpha(bg, (int)(242.0F * in)), Theme.alpha(border, A));
            g.fillGradient(x + 2, y + 2, x + bw - 2, y + bh / 2, Theme.alpha(-1, (int)(14.0F * in)), Theme.alpha(-1, 0));
            int fw = (int)((bw - 4) * t);
            if (fw > 0) {
               g.fillGradient(x + 2, y + 2, x + 2 + fw, y + bh - 2, Theme.alpha(-18905, (int)(38.0F * in)), Theme.alpha(-18905, (int)(8.0F * in)));
            }

            int ah = (int)((bh - 8) * (0.35F + 0.65F * t));
            g.fill(x + 3, y + bh / 2 - ah / 2, x + 5, y + bh / 2 + ah / 2, Theme.alpha(w.active ? -18905 : -10656384, A));
            if (t > 0.5F) {
               int sx = (int)(now / 4L % (bw + 40)) - 20;
               if (sx > 3 && sx < bw - 13) {
                  g.fill(x + sx, y + 2, x + sx + 1, y + bh - 2, Theme.alpha(-1, (int)(64.0F * t)));
               }
            }

            String label = w.getMessage().getString();
            int col = !w.active ? -10656384 : Theme.mix(sky ? -11410 : -1446409, -11410, t);
            int lx = x + bw / 2 - f.width(label) / 2 + (int)(t * 2.0F);
            g.text(f, Theme.fit(f, label, bw - 14), Math.max(x + 8, lx), y + (bh - 8) / 2, Theme.alpha(col, A), true);
            i++;
         }
      }
   }

   private static void draw(Screen s, GuiGraphicsExtractor g) {
      Font f = Minecraft.getInstance().font;
      int w = s.width;
      int h = s.height;
      long now = System.currentTimeMillis();
      float in = Math.min(1.0F, (float)(now - opened) / 700.0F);
      int A = (int)(255.0F * in);
      g.fillGradient(0, 0, w, 40, Theme.alpha(-16316145, (int)(144.0F * in)), 461071);
      g.fillGradient(0, h - 50, w, h, 461071, Theme.alpha(-16316145, (int)(160.0F * in)));
      int[] aur = new int[]{-18905, -10696449, -5796870};

      for (int k = 0; k < 3; k++) {
         double ph = now / (5200.0 + k * 1300) + k * 2.1;
         int bx = (int)((0.5 + 0.5 * Math.sin(ph)) * (w * 0.7)) - w / 6;
         int bw = w / 2;
         int a = (int)((22.0 + 12.0 * Math.sin(ph * 1.7)) * in);

         for (int sgm = 0; sgm < 8; sgm++) {
            float fx = sgm / 8.0F;
            float edge = (float)Math.sin(Math.PI * (fx + 0.0625));
            g.fillGradient(
               bx + (int)(bw * fx), 0, bx + (int)(bw * (fx + 0.125F)) + 1, 70 + k * 10, Theme.alpha(aur[k], (int)(a * edge)), Theme.alpha(aur[k], 0)
            );
         }
      }

      Random r = new Random(42L);

      for (int i = 0; i < 46; i++) {
         float sx = r.nextFloat() * w;
         float speed = 8.0F + r.nextFloat() * 18.0F;
         float phase = r.nextFloat() * 1000.0F;
         float y = h - ((float)now / 1000.0F * speed + phase * 3.0F) % (h + 20);
         float x = sx + (float)Math.sin(now / 1500.0 + phase) * 6.0F;
         int col = SPARK[i % SPARK.length];
         float tw = (float)(0.4 + 0.6 * Math.abs(Math.sin(now / 600.0 + phase)));
         int a = (int)(A * 0.55F * tw);
         int sz = 1 + (i % 3 == 0 ? 1 : 0);
         g.fill((int)x, (int)y, (int)x + sz, (int)y + sz, Theme.alpha(col, a));
         if (sz > 1) {
            g.fill((int)x - 1, (int)y + 1, (int)x + 3, (int)y + 2, Theme.alpha(col, a / 3));
         }
      }

      for (int i = 0; i < 7; i++) {
         float sx = r.nextFloat() * w;
         float sy = r.nextFloat() * h * 0.6F;
         float ph = r.nextFloat() * 6.28F;
         double tw = Math.pow(Math.max(0.0, Math.sin(now / 900.0 + ph)), 8.0);
         if (!(tw < 0.05)) {
            int a = (int)(A * 0.8 * tw);
            int c = SPARK[i % SPARK.length];
            g.fill((int)sx - 2, (int)sy, (int)sx + 3, (int)sy + 1, Theme.alpha(c, a / 2));
            g.fill((int)sx, (int)sy - 2, (int)sx + 1, (int)sy + 3, Theme.alpha(c, a / 2));
            g.fill((int)sx, (int)sy, (int)sx + 1, (int)sy + 1, Theme.alpha(-1, a));
         }
      }

      int lx = 8 + (int)((1.0F - in) * -30.0F);
      float breath = (float)(0.5 + 0.5 * Math.sin(now / 900.0));

      for (int k = 3; k >= 1; k--) {
         Theme.rrect(g, lx - k * 2, 8 - k * 2, 24 + k * 4, 24 + k * 4, 6 + k * 2, Theme.alpha(-10696449, (int)((12.0F + 12.0F * breath) * in)));
      }

      logo(g, lx, 8);
      brand(g, f, lx + 30, 9);
      String ver = "v" + Modules.version();
      g.text(f, Fmt.tr("SkyBlock-Toolkit ", "SkyBlock toolkit ") + ver, lx + 30, 22, Theme.alpha(-7892824, A), false);
      liveCard(s, g, f, now, in);
   }

   private static void liveCard(Screen s, GuiGraphicsExtractor g, Font f, long now, float in) {
      int A = (int)(255.0F * in);
      boolean live = Data.updatedAt > 0L && !Data.bazaar.isEmpty();
      String title = live ? "SkyNet Live" : (Data.loading() ? Fmt.tr("SkyNet lädt…", "SkyNet loading…") : "SkyNet offline");
      String mayor = Data.mayor == null ? "–" : Data.mayor;
      Data.Bz ck = Data.bazaar.get("BOOSTER_COOKIE");
      String cookie = ck == null ? "–" : Fmt.coins(ck.buy());
      int cw = Math.max(f.width(title) + 30, Math.max(f.width("Mayor  " + mayor), f.width("Cookie  " + cookie)) + 26);
      int ch = 46;
      int left = s.width;
      int h = s.height;

      for (AbstractWidget wd : Screens.getWidgets(s)) {
         if (wd.visible && wd.getY() + wd.getHeight() > h / 2) {
            left = Math.min(left, wd.getX());
         }
      }

      int cx;
      int cy;
      if (left - 14 >= cw) {
         cx = 6;
         cy = h - 14 - ch - 10;
      } else {
         cx = 8;
         cy = 40;
      }

      cx += (int)((1.0F - in) * -40.0F);
      Theme.rrect(g, cx + 2, cy + 3, cw, ch, 6, Theme.alpha(-16777216, (int)(80.0F * in)));
      Theme.rrect(g, cx, cy, cw, ch, 6, Theme.alpha(-15459538, (int)(230.0F * in)), Theme.alpha(-16052454, (int)(230.0F * in)));
      Theme.ring(g, cx, cy, cw, ch, 6, Theme.alpha(-13945515, A));
      Theme.hgrad(g, cx + 6, cy + 1, cw - 12, 1, Theme.alpha(-18905, A), Theme.alpha(-10696449, A / 3));
      int sx = (int)(now / 9L % (cw + 60)) - 30;
      if (sx > 6 && sx < cw - 26) {
         g.fill(cx + sx, cy + 1, cx + sx + 20, cy + 2, Theme.alpha(-1, (int)(144.0F * in)));
      }

      int dc = live ? -13315175 : (Data.loading() ? -18905 : -303249);
      float pr = (float)(now % 1600L) / 1600.0F;
      int rr = 3 + (int)(pr * 5.0F);
      Theme.rrect(g, cx + 10 - rr, cy + 10 - rr, rr * 2 + 1, rr * 2 + 1, rr, Theme.alpha(dc, (int)(112.0F * (1.0F - pr) * in)));
      Theme.rrect(g, cx + 8, cy + 8, 5, 5, 2, Theme.alpha(dc, A));
      g.text(f, title, cx + 18, cy + 7, Theme.alpha(-1446409, A), true);
      g.fill(cx + 8, cy + 19, cx + cw - 8, cy + 20, Theme.alpha(-14735552, A));
      g.text(f, "♛", cx + 8, cy + 24, Theme.alpha(-18905, A), false);
      g.text(f, "Mayor", cx + 18, cy + 24, Theme.alpha(-7892824, A), false);
      g.text(f, mayor, cx + cw - 8 - f.width(mayor), cy + 24, Theme.alpha(-11410, A), false);
      g.text(f, "●", cx + 8, cy + 35, Theme.alpha(-3766718, A), false);
      g.text(f, "Cookie", cx + 18, cy + 35, Theme.alpha(-7892824, A), false);
      g.text(f, cookie, cx + cw - 8 - f.width(cookie), cy + 35, Theme.alpha(-18905, A), false);
   }

   private static void logo(GuiGraphicsExtractor g, int x, int y) {
      Theme.rrect(g, x, y, 24, 24, 6, -13733928, -10696449);
      Theme.ring(g, x, y, 24, 24, 6, 872415231);
      g.fill(x + 8, y + 5, x + 10, y + 7, -855638017);
      g.fill(x + 7, y + 6, x + 13, y + 7, -855638017);
      g.fill(x + 4, y + 11, x + 20, y + 12, -10759333);
      g.fill(x + 4, y + 12, x + 20, y + 13, -12603841);
      g.fill(x + 5, y + 13, x + 19, y + 15, -7644629);
      g.fill(x + 7, y + 15, x + 17, y + 17, -7644629);
      g.fill(x + 9, y + 17, x + 15, y + 18, -9747936);
      g.fill(x + 15, y + 7, x + 17, y + 11, -9747936);
      g.fill(x + 13, y + 5, x + 19, y + 8, -13656508);
   }

   private static void brand(GuiGraphicsExtractor g, Font f, int x, int y) {
      String s = "SKYNET";
      int[] stops = new int[]{-11410, -18905, -2344, -10696449, -18905, -11410};
      double shift = System.currentTimeMillis() % 4000L / 4000.0;
      int cx = x;

      for (int i = 0; i < s.length(); i++) {
         double p = ((double)i / s.length() + shift) % 1.0 * (stops.length - 1);
         int a = (int)p;
         int col = Theme.mix(stops[a], stops[Math.min(stops.length - 1, a + 1)], (float)(p - a));
         String ch = s.substring(i, i + 1);
         Theme.big(g, f, ch, cx, y, 1.3F, col);
         cx += (int)(f.width(ch) * 1.3F) + 2;
      }
   }
}
