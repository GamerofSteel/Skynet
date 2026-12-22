package net.skynet.money;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.common.Prices;

/** Transparentes Statistik-Fenster der aktiven Money-Methode (verschiebbar über MoneyMoveScreen). */
public final class MoneyHud {
   private MoneyHud() {
   }

   public static void render(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      if (!MoneyConfig.D.hud || mc.player == null || Tracker.active() == null || mc.gui.screen() instanceof MoneyMoveScreen
         || net.skynet.common.Overlays.editing()) {
         return;
      }
      int[] r = draw(g, mc.font, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), false);
      net.skynet.common.Sessions.drawn("money", r[0], r[1], r[2], r[3], MoneyConfig.D.hudScale);
   }

   static String coins(double v) {
      if (Double.isNaN(v)) {
         return "–";
      }
      try {
         return Prices.coins(v);
      } catch (Throwable e) {
         return String.format(Locale.ROOT, "%,.0f", v);
      }
   }

   static String num(double v) {
      if (Double.isNaN(v)) {
         return "–";
      }
      if (v >= 1_000_000) {
         return String.format(Locale.ROOT, "%.2fM", v / 1_000_000);
      }
      if (v >= 10_000) {
         return String.format(Locale.ROOT, "%.1fk", v / 1000);
      }
      return String.format(Locale.ROOT, "%,.0f", v);
   }

   static String time(long ms) {
      long s = ms / 1000L;
      return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
   }

   private static List<String> cache;
   private static long cacheAt = 0L;

   /** Werte nur 1× pro Sekunde neu berechnen (leistungsschonend), dazwischen den Zwischenspeicher zeichnen. */
   static List<String> lines(boolean preview) {
      long now = System.currentTimeMillis();
      if (!preview && cache != null && now - cacheAt < 1000L) {
         return cache;
      }
      List<String> l = build(preview);
      if (!preview) {
         cache = l;
         cacheAt = now;
      }
      return l;
   }

   private static List<String> build(boolean preview) {
      List<String> l = new ArrayList<>();
      MoneyConfig.Method m = Tracker.active();
      String name = m == null ? (preview ? "Red Sand" : "–") : m.name;
      l.add("§6§l" + name + (net.skynet.common.Sessions.paused("money") ? " §6(paused)" : Tracker.idle() ? " §8(paused)" : " §a●"));
      double c = Tracker.estCoins();
      double it = Tracker.estItems();
      l.add("§7Coins/h §6" + coins(Tracker.perHour(c)) + "  §7Items/h §f" + num(Tracker.perHour(it)));
      l.add("§7Session §6" + coins(c) + " §7· §f" + num(it) + " §7items · §f" + time(Tracker.activeMs));
      List<Map.Entry<String, Long>> top = Tracker.top(5);
      if (!top.isEmpty()) {
         l.add("");
      }
      for (Map.Entry<String, Long> e : top) {
         double p = Tracker.price(e.getKey());
         double ph = Tracker.perHour(e.getValue());
         l.add("§f" + e.getKey() + " §7×" + num(e.getValue()) + (Double.isNaN(ph) ? "" : " §8(" + num(ph) + "/h)")
            + (Double.isNaN(p) ? " §8no price" : " §6" + coins(p * e.getValue())));
      }
      if (top.isEmpty()) {
         l.add("§8Waiting for items…");
      }
      return l;
   }

   /** Zeichnet das Fenster und gibt {x, y, w, h} in GUI-Koordinaten zurück. */
   public static int[] draw(GuiGraphicsExtractor g, Font f, int sw, int sh, boolean preview) {
      List<String> l = lines(preview);
      int w = 140;
      for (String s : l) {
         w = Math.max(w, f.width(s) + 10);
      }
      int h = 6;
      for (String s : l) {
         h += s.isEmpty() ? 4 : 10;
      }
      int[] r = rect(sw, sh, w, h);
      float sc = MoneyConfig.D.hudScale;
      g.pose().pushMatrix();
      g.pose().translate(r[0], r[1]);
      g.pose().scale(sc, sc);
      g.fill(0, 0, w, h, 0x78101418);
      g.fill(0, 0, 2, h, 0xC0FFB627);
      int y = 4;
      for (String s : l) {
         if (s.isEmpty()) {
            g.fill(6, y + 1, w - 6, y + 2, 0x30FFFFFF);
            y += 4;
            continue;
         }
         g.text(f, s, 6, y, -1, true);
         y += 10;
      }
      g.pose().popMatrix();
      return r;
   }

   static int[] rect(int sw, int sh, int w, int h) {
      float sc = MoneyConfig.D.hudScale;
      int rw = Math.round(w * sc);
      int rh = Math.round(h * sc);
      int x = MoneyConfig.D.hudX < 0 ? 4 : Math.round(MoneyConfig.D.hudX * sw);
      int y = MoneyConfig.D.hudY < 0 ? sh / 2 - rh / 2 - 20 : Math.round(MoneyConfig.D.hudY * sh);
      x = Math.max(0, Math.min(sw - rw, x));
      y = Math.max(0, Math.min(sh - rh, y));
      return new int[]{x, y, rw, rh};
   }
}
