package net.skynet.bazaar;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.Fmt;
import net.skynet.bazaar.Order.Status;
import net.skynet.common.HudBox;
import net.skynet.gui.Theme;

/** Bazaar-Overlay: eigene Orders mit Füllstand und die Top-3-Flips. Zeilen sind bei offenem Chat anklickbar. */
public final class Overlay {
   /** Ziel je Zeile: Order, Flip oder null. Wird zusammen mit den Zeilen gebaut. */
   private static List<Object> targets = List.of();
   private static HudBox box;

   private Overlay() {
   }

   static void register() {
      box = HudBox.register("bazaar", "Bazaar", BazaarScreen.AC, 1.0F, 0.01F, () -> BzConfig.D.hudPos, BzConfig::save, Overlay::visible, Overlay::lines);
      box.reserve = () -> net.skynet.Modules.on("hollows") ? net.skynet.hollows.CommsHud.mapSpace(false) : 0;
   }

   static boolean visible() {
      return BzConfig.D.hud && net.skynet.qol.Gui.inSkyBlock() && (BzConfig.D.showWhenEmpty || !Orders.shown().isEmpty());
   }

   static void render(GuiGraphicsExtractor g) {
      box.render(g);
   }

   static String color(Status s) {
      return switch (s) {
         case FILLED -> "§6";
         case TOP -> "§a";
         case MATCHED, GONE -> "§e";
         case BEHIND, EXPIRED -> "§c";
         default -> "§8";
      };
   }

   /** Kurzer Status, z. B. „undercut −0.1“. */
   static String label(Order o) {
      return switch (o.status()) {
         case FILLED -> "filled, claim it";
         case EXPIRED -> "expired";
         case BEHIND -> (o.sell ? "undercut" : "outbid") + " by " + diff(Math.abs(o.price - o.verdict.best()));
         case MATCHED -> "price matched";
         case TOP -> o.sell ? "lowest offer" : "highest order";
         case GONE -> "maybe filled";
         case WAIT -> o.err > Orders.EXACT ? "open Manage Orders once" : "checking…";
         default -> o.price <= 0.0 ? "open Manage Orders once" : "no price data";
      };
   }

   static String diff(double d) {
      return d < 1000.0 ? String.format(java.util.Locale.US, "%.1f", d) : Fmt.coins(d);
   }

   static String bar(double p, int n) {
      int k = (int)Math.round(p * n);
      if (p > 0.0 && k == 0) {
         k = 1;
      }
      if (p < 1.0 && k == n) {
         k = n - 1;
      }
      return "§a" + "|".repeat(k) + "§8" + "|".repeat(n - k);
   }

   static String count(Order o) {
      return (o.estimated() ? "~" : "") + Fmt.num(o.shownFilled()) + "/" + Fmt.num(o.amount);
   }

   private static List<String> lines(boolean preview) {
      List<String> l = new ArrayList<>();
      List<Object> t = new ArrayList<>();
      List<Order> orders = Orders.shown();
      boolean demo = preview && orders.isEmpty();
      if (demo) {
         orders = demo();
      }
      int behind = 0;
      for (Order o : orders) {
         behind += o.status() == Status.BEHIND ? 1 : 0;
      }
      l.add("§6§lBazaar §7" + orders.size() + (orders.size() == 1 ? " order" : " orders") + (behind > 0 ? " §8· §c" + behind + " beaten" : ""));
      t.add("menu");
      var font = Minecraft.getInstance().font;
      int max = Math.max(1, BzConfig.D.maxOrders);
      for (int i = 0; i < orders.size() && i < max; i++) {
         Order o = orders.get(i);
         String side = o.sell ? "§6SELL " : "§aBUY ";
         String c = color(o.status());
         String pct = (int)Math.floor(o.progress() * 100.0) + "%";
         String name = Theme.fit(font, o.name, 120);
         if (BzConfig.D.compact) {
            l.add(c + "● " + side + "§f" + name + " §7" + (o.estimated() ? "~" : "") + pct);
            t.add(o);
         } else {
            l.add(side + "§f" + name + " §7" + count(o));
            t.add(o);
            l.add(bar(o.progress(), 30) + " §7" + pct + " " + c + label(o));
            t.add(o);
         }
      }
      if (orders.size() > max) {
         l.add("§8+" + (orders.size() - max) + " more");
         t.add("menu");
      }
      if (orders.isEmpty()) {
         l.add(BzConfig.S.menuSeen == 0L ? "§7Open Manage Orders once" : "§8No open orders");
         t.add("orders");
      }
      if (BzConfig.D.showFlips) {
         l.add("");
         t.add(null);
         l.add("§6Top flips §8(est. per hour)");
         t.add("menu");
         List<Flips.Flip> f = Flips.list();
         for (int i = 0; i < 3 && i < f.size(); i++) {
            Flips.Flip x = f.get(i);
            l.add("§7" + (i + 1) + ". §f" + Theme.fit(font, x.name(), 110) + " §a" + Fmt.coins(x.perHour()) + "/h §8" + Fmt.pct(x.pct()));
            t.add(x);
         }
         if (f.isEmpty()) {
            l.add("§8" + (Book.error() != null ? Book.error() : "Loading prices…"));
            t.add(null);
         }
      }
      if (!preview) {
         targets = t;
      }
      return l;
   }

   private static List<Order> demo() {
      List<Order> l = new ArrayList<>();
      Order a = new Order();
      a.sell = true;
      a.name = "Enchanted Red Sand Cube";
      a.amount = 149;
      a.filled = 74;
      a.price = 268366.0;
      a.verdict = new Order.Verdict(Status.BEHIND, 268365.9, 149, -1);
      Order b = new Order();
      b.name = "Tarantula Web";
      b.amount = 128;
      b.filled = 26;
      b.price = 722.9;
      b.verdict = new Order.Verdict(Status.TOP, 722.9, 0, -1);
      l.add(a);
      l.add(b);
      return l;
   }

   // ---------------- Maus (Chat offen) ----------------

   private static Object target(double mx, double my) {
      int i = visible() && box != null ? box.lineAt(mx, my) : -1;
      return i >= 0 && i < targets.size() ? targets.get(i) : null;
   }

   static void hover(GuiGraphicsExtractor g, int mx, int my) {
      Object t = target(mx, my);
      if (t == null) {
         return;
      }
      for (int i = 0; i < targets.size(); i++) {
         int[] r = targets.get(i) == t && (t != (Object)"menu" || i == box.lineAt(mx, my)) ? box.lineRect(i) : null;
         if (r != null) {
            g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], 0x30FFFFFF);
         }
      }
      String s = t instanceof Order ? "Click: go to this order" : (t instanceof Flips.Flip ? "Click: open in Bazaar" : (t.equals("orders") ? "Click: open your orders" : "Click: SkyNet Bazaar"));
      var f = Minecraft.getInstance().font;
      int w = f.width(s) + 8, sw = Minecraft.getInstance().getWindow().getGuiScaledWidth();
      int x = Math.max(2, Math.min(sw - w - 2, mx - w / 2)), y = my + 14;
      g.fill(x, y, x + w, y + 13, 0xE0101418);
      g.text(f, s, x + 4, y + 3, -18905, true);
   }

   /** true = Klick verbraucht */
   static boolean click(double mx, double my, int button) {
      Object t = button == 0 ? target(mx, my) : null;
      if (t == null) {
         return false;
      }
      if (t instanceof Order o) {
         Nav.toOrder(o);
      } else if (t instanceof Flips.Flip f) {
         Nav.search(f.name());
      } else if (t.equals("orders")) {
         Nav.toOrder(null);
      } else {
         BazaarClient.open();
      }
      return true;
   }
}
