package net.skynet.gui;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.network.chat.Component;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.Modules;
import net.skynet.Store;

/** Mystischer SkyBlock-Look fuer Hauptmenue, Multiplayer- und Singleplayer-Auswahl. */
public final class TitleSkin {
   private static long opened = 0L;
   private static final Map<AbstractWidget, float[]> HOVER = new WeakHashMap<>();

   private TitleSkin() {
   }

   public static void register() {
      ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
         if (screen instanceof TitleScreen) {
            opened = System.currentTimeMillis();
            ensureHypixel(client);
            Screens.getWidgets(screen)
               .add(Button.builder(Component.literal("◆ SkyNet"), b -> Minecraft.getInstance().gui.setScreen(new SkyNetScreen(Store.S.lastTab))).bounds(w - 86, 6, 80, 20).build());
            ScreenEvents.afterExtract(screen).register((s, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks(); net.skynet.Safe.run("title skin", () -> title(s, g, mx, my, pt)); });
         } else if (client.level == null && (screen instanceof JoinMultiplayerScreen || screen instanceof SelectWorldScreen)) {
            opened = System.currentTimeMillis();
            ScreenEvents.afterBackground(screen).register((s, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks(); net.skynet.Safe.run("menu bg", () -> {
               long now = System.currentTimeMillis();
               float in = Math.min(1.0F, (float)(now - opened) / 350.0F);
               Mystic.background(g, s.width, s.height, now, (int)(255.0F * in));
               g.fillGradient(0, 0, s.width, s.height, Theme.alpha(0xFF04050F, 70), Theme.alpha(0xFF0A0722, 130));
               for (AbstractWidget wd : Screens.getWidgets(s)) {
                  if (wd instanceof AbstractSelectionList<?>) {
                     panel(g, wd, now, in);
                  }
               }
            }); });
            ScreenEvents.afterExtract(screen).register((s, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks(); net.skynet.Safe.run("menu skin", () -> {
               long now = System.currentTimeMillis();
               float in = Math.min(1.0F, (float)(now - opened) / 350.0F);
               int A = (int)(255.0F * in);
               for (AbstractWidget wd : Screens.getWidgets(s)) {
                  if (wd instanceof AbstractSelectionList<?>) {
                     frame(g, wd, now, in);
                  }
               }
               Mystic.logo(g, 24.0F, 3.0F, 30.0F, now, A);
               Mystic.wordmark(g, 24.0F + 15.0F + 62.0F, 8.0F, 124.0F, A);
               buttons(s, g, mx, my);
            }); });
         }
      });
   }

   /** Dunkle Glasplatte hinter der Server-/Weltliste. */
   private static void panel(GuiGraphicsExtractor g, AbstractWidget wd, long now, float in) {
      int x = wd.getX();
      int y = wd.getY();
      int w = wd.getWidth();
      int h = wd.getHeight();
      Theme.rrect(g, x - 5, y - 3, w + 10, h + 6, 7, Theme.alpha(0xFF0A0722, (int)(190.0F * in)));
      g.fillGradient(x - 3, y - 1, x + w + 3, y + h / 3, Theme.alpha(0xFF3A2290, (int)(60.0F * in)), Theme.alpha(0xFF3A2290, 0));
      g.fillGradient(x - 3, y + h - h / 4, x + w + 3, y + h + 1, Theme.alpha(0xFF1A6AA8, 0), Theme.alpha(0xFF1A6AA8, (int)(46.0F * in)));
   }

   /** Leuchtender Rahmen mit wanderndem Licht und Eck-Edelsteinen. */
   private static void frame(GuiGraphicsExtractor g, AbstractWidget wd, long now, float in) {
      int x = wd.getX() - 5;
      int y = wd.getY() - 3;
      int w = wd.getWidth() + 10;
      int h = wd.getHeight() + 6;
      int A = (int)(255.0F * in);
      Theme.ring(g, x, y, w, h, 7, Theme.alpha(0xFF5B3FB0, A));
      Theme.ring(g, x - 1, y - 1, w + 2, h + 2, 8, Theme.alpha(0xFF7A4CFF, (int)(60.0F * in)));
      int seg = 70;
      int px = (int)(now / 9L % (w + seg * 2)) - seg;
      int x0 = Math.max(x + 6, x + px);
      int x1 = Math.min(x + w - 6, x + px + seg);
      if (x1 > x0) {
         Theme.hgrad(g, x0, y, x1 - x0, 1, Theme.alpha(0xFF38D8FF, A), Theme.alpha(0xFFFFC938, A));
      }
      int qx = x + w - px - seg;
      int y0 = Math.max(x + 6, qx);
      int y1 = Math.min(x + w - 6, qx + seg);
      if (y1 > y0) {
         Theme.hgrad(g, y0, y + h - 1, y1 - y0, 1, Theme.alpha(0xFFFFC938, A), Theme.alpha(0xFF38D8FF, A));
      }
      float pu = (float)(0.5 + 0.5 * Math.sin(now / 600.0));
      int gc = Theme.alpha(Theme.mix(0xFFFFC938, 0xFFFFE6A7, pu), A);
      for (int[] c : new int[][]{{x, y}, {x + w - 1, y}, {x, y + h - 1}, {x + w - 1, y + h - 1}}) {
         g.fill(c[0] - 2, c[1], c[0] + 3, c[1] + 1, gc);
         g.fill(c[0], c[1] - 2, c[0] + 1, c[1] + 3, gc);
         g.fill(c[0] - 1, c[1] - 1, c[0] + 2, c[1] + 2, Theme.alpha(0xFFFFFFFF, A));
      }
   }

   /** Hypixel einmalig in die Serverliste eintragen (nur eintragen, nie verbinden). */
   private static void ensureHypixel(Minecraft mc) {
      if (Store.S.hypixelAdded) {
         return;
      }
      try {
         ServerList list = new ServerList(mc);
         list.load();
         boolean has = false;
         for (int i = 0; i < list.size(); i++) {
            ServerData d = list.get(i);
            if (d.ip != null && d.ip.toLowerCase(Locale.ROOT).contains("hypixel.net")) {
               has = true;
            }
         }
         if (!has) {
            list.add(new ServerData("Hypixel", "mc.hypixel.net", ServerData.Type.OTHER), false);
            list.save();
         }
         Store.S.hypixelAdded = true;
         Store.save();
      } catch (Throwable t) {
      }
   }

   private static void title(Screen s, GuiGraphicsExtractor g, int mx, int my, float pt) {
      Font f = Minecraft.getInstance().font;
      int w = s.width;
      int h = s.height;
      long now = System.currentTimeMillis();
      float in = Math.min(1.0F, (float)(now - opened) / 600.0F);
      int A = (int)(255.0F * in);

      Mystic.background(g, w, h, now, 255);
      float free = w / 2.0F - 115.0F;
      float size = Math.min(h * 0.6F, free * 0.95F / 0.885F);
      if (size > 70.0F) {
         Mystic.island(g, w / 2.0F + 115.0F + free / 2.0F, h * 0.5F, size, now, A);
      }
      g.fillGradient(0, 0, w, 36, Theme.alpha(0xFF04050F, (int)(120.0F * in)), 0);
      g.fillGradient(0, h - 40, w, h, 0, Theme.alpha(0xFF04050F, (int)(150.0F * in)));

      int top = h;
      for (AbstractWidget wd : Screens.getWidgets(s)) {
         if (wd.isVisible() && wd instanceof AbstractButton && wd.getWidth() > 100) {
            top = Math.min(top, wd.getY());
         }
      }
      float zone = Math.max(60.0F, top - 6.0F);
      float ww = Math.min(w * 0.62F, 300.0F);
      float wh = ww * Mystic.WORD_H / Mystic.WORD_W;
      float total = wh + 12.0F;
      if (total > zone - 4.0F) {
         float k = (zone - 4.0F) / total;
         ww *= k;
         wh *= k;
         total = zone - 4.0F;
      }
      float y0 = Math.max(2.0F, (zone - total) / 2.0F) + (1.0F - in) * -14.0F;
      Mystic.wordmark(g, w / 2.0F, y0, ww, A);
      String tag = Fmt.tr("SkyBlock Mod", "SkyBlock Mod") + "  ·  v" + Modules.version();
      g.text(f, tag, w / 2 - f.width(tag) / 2, (int)(y0 + wh * 0.76F), Theme.alpha(0xFFB9B3E0, A), false);

      buttons(s, g, mx, my);
      for (AbstractWidget wd : Screens.getWidgets(s)) {
         if (wd.isVisible() && !(wd instanceof AbstractButton && wd.getWidth() > 24 && wd.getHeight() >= 14)) {
            wd.extractRenderState(g);
         }
      }
      liveCard(s, g, f, now, in);
      String l = "Minecraft " + net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("minecraft").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
      g.text(f, l, 6, h - 12, Theme.alpha(0xFF8F89C4, A), false);
      String rr = "© Mojang AB";
      g.text(f, rr, w - f.width(rr) - 6, h - 12, Theme.alpha(0xFF8F89C4, A), false);
   }

   private static void buttons(Screen s, GuiGraphicsExtractor g, int mx, int my) {
      Font f = Minecraft.getInstance().font;
      long now = System.currentTimeMillis();
      int i = 0;
      for (AbstractWidget w : Screens.getWidgets(s)) {
         if (w.isVisible() && w instanceof AbstractButton && w.getWidth() > 24 && w.getHeight() >= 14) {
            int x = w.getX();
            int y = w.getY();
            int bw = w.getWidth();
            int bh = w.getHeight();
            boolean hov = w.active && mx >= x && mx < x + bw && my >= y && my < y + bh;
            boolean sky = w.getMessage().getString().contains("SkyNet");
            float[] hp = HOVER.computeIfAbsent(w, k -> new float[1]);
            hp[0] += ((hov ? 1.0F : 0.0F) - hp[0]) * 0.25F;
            float t = hp[0];
            float in = Math.max(0.0F, Math.min(1.0F, (float)(now - opened - i * 50) / 350.0F));
            int A = (int)(255.0F * in);
            int bg = sky ? Theme.mix(0xFF2B1A6E, 0xFF40258F, t) : Theme.mix(0xFF150F38, 0xFF281A66, t);
            int border = !w.active ? 0xFF2A2650 : Theme.mix(sky ? 0xFFB57CFF : 0xFF5B3FB0, 0xFFFFC938, t);
            g.fill(x + 2, y + bh, x + bw - 2, y + bh + 2, Theme.alpha(0xFF000000, (int)(90.0F * in)));
            if (sky) {
               float pu = (float)(0.5 + 0.5 * Math.sin(now / 500.0));
               Theme.ring(g, x - 2, y - 2, bw + 4, bh + 4, 5, Theme.alpha(0xFFB57CFF, (int)((48.0F + 64.0F * pu) * in)));
            }
            Theme.box(g, x, y, bw, bh, Theme.alpha(bg, (int)(238.0F * in)), Theme.alpha(border, A));
            g.fillGradient(x + 2, y + 2, x + bw - 2, y + bh / 2, Theme.alpha(0xFFFFFFFF, (int)(16.0F * in)), Theme.alpha(0xFFFFFFFF, 0));
            int fw = (int)((bw - 4) * t);
            if (fw > 0) {
               Theme.hgrad(g, x + 2, y + bh - 4, fw, 2, Theme.alpha(0xFF38D8FF, (int)(200.0F * in)), Theme.alpha(0xFFFFC938, (int)(200.0F * in)));
            }
            int ah = (int)((bh - 8) * (0.35F + 0.65F * t));
            g.fill(x + 3, y + bh / 2 - ah / 2, x + 5, y + bh / 2 + ah / 2, Theme.alpha(w.active ? 0xFFB57CFF : 0xFF3A3470, A));
            String label = w.getMessage().getString();
            int col = !w.active ? 0xFF6B6699 : Theme.mix(sky ? 0xFFE9D5FF : 0xFFE4E0FF, 0xFFFFE6A7, t);
            int lx = x + bw / 2 - f.width(label) / 2 + (int)(t * 2.0F);
            g.text(f, Theme.fit(f, label, bw - 14), Math.max(x + 8, lx), y + (bh - 8) / 2, Theme.alpha(col, A), true);
            i++;
         }
      }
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
         if (wd.isVisible() && wd.getY() + wd.getHeight() > h / 2) {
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
         cy = 8;
      }
      cx += (int)((1.0F - in) * -40.0F);
      Theme.rrect(g, cx + 2, cy + 3, cw, ch, 6, Theme.alpha(0xFF000000, (int)(90.0F * in)));
      Theme.rrect(g, cx, cy, cw, ch, 6, Theme.alpha(0xFF150F38, (int)(232.0F * in)), Theme.alpha(0xFF0C0824, (int)(232.0F * in)));
      Theme.ring(g, cx, cy, cw, ch, 6, Theme.alpha(0xFF5B3FB0, A));
      Theme.hgrad(g, cx + 6, cy + 1, cw - 12, 1, Theme.alpha(0xFF38D8FF, A), Theme.alpha(0xFFFFC938, A / 2));
      int dc = live ? 0xFF33DD99 : (Data.loading() ? 0xFFFFC938 : 0xFFFF5555);
      float pr = (float)(now % 1600L) / 1600.0F;
      int rr = 3 + (int)(pr * 5.0F);
      Theme.rrect(g, cx + 10 - rr, cy + 10 - rr, rr * 2 + 1, rr * 2 + 1, rr, Theme.alpha(dc, (int)(112.0F * (1.0F - pr) * in)));
      Theme.rrect(g, cx + 8, cy + 8, 5, 5, 2, Theme.alpha(dc, A));
      g.text(f, title, cx + 18, cy + 7, Theme.alpha(0xFFE4E0FF, A), true);
      g.fill(cx + 8, cy + 19, cx + cw - 8, cy + 20, Theme.alpha(0xFF2A2650, A));
      g.text(f, "♛", cx + 8, cy + 24, Theme.alpha(0xFFFFC938, A), false);
      g.text(f, "Mayor", cx + 18, cy + 24, Theme.alpha(0xFF8F89C4, A), false);
      g.text(f, mayor, cx + cw - 8 - f.width(mayor), cy + 24, Theme.alpha(0xFFFFE6A7, A), false);
      g.text(f, "●", cx + 8, cy + 35, Theme.alpha(0xFFD0A040, A), false);
      g.text(f, "Cookie", cx + 18, cy + 35, Theme.alpha(0xFF8F89C4, A), false);
      g.text(f, cookie, cx + cw - 8 - f.width(cookie), cy + 35, Theme.alpha(0xFFFFC938, A), false);
   }
}
