package net.skynet.bazaar;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.Fmt;
import net.skynet.UiScale;
import net.skynet.bazaar.Order.Status;
import net.skynet.common.Chrome;
import net.skynet.common.HudMoveScreen;
import net.skynet.common.ItemTex;
import net.skynet.common.SbItems;
import net.skynet.gui.Theme;

/** Bazaar-Menü im Modul-Look: links Flips, Mitte eigene Orders, rechts Overlay- und Alarm-Schalter. */
public class BazaarScreen extends Screen {
   public static final int AC = 0xFFFF9F43;
   private static final int[] BUDGETS = {5, 10, 25, 50, 100, 250, 500, 1000};
   private final List<Hit> hits = new ArrayList<>();
   private final long opened = System.currentTimeMillis();
   private double scrollO;
   private double scrollF;
   private int maxO;
   private int maxF;
   private int split;
   private float f = 1.0F;
   private int W;
   private int H;

   public BazaarScreen() {
      super(Component.literal("SkyNet Bazaar"));
   }

   @Override
   protected void init() {
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      Chrome.background(g, this.width, this.height, AC);
   }

   private Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new Hit(x, y, w, h, r));
   }

   private static String ago(long at) {
      return at <= 0L ? "never" : Fmt.dur(Math.max(0L, System.currentTimeMillis() - at)) + " ago";
   }

   private void icon(GuiGraphicsExtractor g, String id, String name, int x, int y) {
      ItemStack st = id == null || id.startsWith("ENCHANTMENT_") ? Chrome.stack(Items.ENCHANTED_BOOK) : SbItems.forId(id);
      if (st == null) {
         st = SbItems.pack(name);
      }
      if (st == null) {
         st = Chrome.stack(id != null && id.startsWith("SHARD_") ? Items.PRISMARINE_SHARD : Items.PAPER);
      }
      if (!st.isEmpty()) {
         ItemTex.fitItem(g, st, x, y, 16);
      }
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - Chrome.ease(this.opened)) * 14.0F);
      List<Order> orders = Orders.shown();
      int behind = 0, filled = 0;
      for (Order o : orders) {
         behind += o.status() == Status.BEHIND ? 1 : 0;
         filled += o.done ? 1 : 0;
      }
      Book.Snap s = Book.get();
      String status = Book.error() != null ? "§c" + Book.error()
         : (s == null ? "§7Loading prices…" : "§7Prices from " + ago(s.updated()) + " · your tax " + String.format(java.util.Locale.US, "%.3f%%", BzConfig.S.tax * 100.0));
      Chrome.header(g, this.font, this.W, "bazaar", Chrome.stack(Items.GOLD_INGOT), "Bazaar", "Orders · undercut alert · flips", AC, status,
         new String[][]{{"Orders", String.valueOf(orders.size())}, {"Filled", String.valueOf(filled)}, {"Beaten", String.valueOf(behind)}}, mx, my, this.adder());
      List<Object[]> extra = new ArrayList<>();
      extra.add(new Object[]{"Go to my orders", (Runnable)() -> Nav.toOrder(null)});
      extra.add(new Object[]{"Move overlay", (Runnable)() -> this.minecraft.gui.setScreen(new HudMoveScreen(this, "bazaar"))});
      Chrome.footer(g, this.font, this.W, this.H, AC, mx, my, this.adder(), "bazaar", extra, this::onClose);
      Chrome.Cols C = Chrome.cols(this.W, this.H);
      this.split = C.mx;
      this.flips(g, C.lx, C.top, C.lw, C.ch, mx, my);
      this.orders(g, C.mx, C.top, C.mw, C.ch, orders, s, mx, my);
      this.options(g, C.rx, C.top, C.rw, C.ch, mx, my);
      g.pose().popMatrix();
   }

   private static boolean in(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private void right(GuiGraphicsExtractor g, String t, int right, int y, int col) {
      g.text(this.font, t, right - this.font.width(net.skynet.common.Theme.strip(t)), y, col, false);
   }

   private void orders(GuiGraphicsExtractor g, int x, int y, int w, int h, List<Order> orders, Book.Snap s, int mx, int my) {
      Chrome.card(g, this.font, x, y, w, h, "Your orders", AC);
      this.right(g, "read " + ago(BzConfig.S.menuSeen), x + w - 10, y + 9, -10656384);
      int top = y + 26, viewH = h - 32, rh = 42;
      if (orders.isEmpty()) {
         g.text(this.font, BzConfig.S.menuSeen == 0L ? "Open Manage Orders in the Bazaar once," : "No open orders.", x + 12, top + 6, -1446409, false);
         g.text(this.font, BzConfig.S.menuSeen == 0L ? "then SkyNet knows all your orders." : "New ones show up here by themselves.", x + 12, top + 18, -7892824, false);
         return;
      }
      int used = orders.size() * rh;
      this.maxO = Math.max(0, used - viewH);
      this.scrollO = Math.max(0.0, Math.min(this.scrollO, this.maxO));
      g.enableScissor(x + 1, top, x + w - 1, top + viewH);
      for (int i = 0; i < orders.size(); i++) {
         Order o = orders.get(i);
         int ry = top + i * rh - (int)this.scrollO;
         if (ry + rh < top || ry > top + viewH) {
            continue;
         }
         int bx = x + 8, bw = w - 22;
         boolean hov = in(mx, my, bx, ry, bw, rh - 4) && my >= top && my < top + viewH;
         int col = Nav.argb(o.status()) == 0 ? -10656384 : Nav.argb(o.status());
         Theme.box(g, bx, ry, bw, rh - 4, hov ? -14735552 : -15393746, hov ? Theme.alpha(AC, 170) : -14735552);
         g.fill(bx + 1, ry + 3, bx + 3, ry + rh - 7, col);
         this.icon(g, s == null ? null : s.ids().id(o.name), o.name, bx + 8, ry + 5);
         String pct = (o.estimated() ? "~" : "") + (int)Math.floor(o.progress() * 100.0) + "%";
         int rx = bx + bw - 8, pw = this.font.width(pct);
         String tag = o.sell ? "SELL" : "BUY";
         g.text(this.font, tag, bx + 30, ry + 5, o.sell ? AC : Theme.UP, false);
         int nx = bx + 34 + this.font.width(tag);
         g.text(this.font, net.skynet.common.Theme.fit(this.font, o.name + (o.own() ? "" : " (" + o.owner + ")"), rx - pw - 8 - nx), nx, ry + 5, -1446409, false);
         this.right(g, pct, rx, ry + 5, o.done ? -10390 : -1446409);
         String cnt = Overlay.count(o) + (o.price > 0.0 ? " · " + (o.err > Orders.EXACT ? "~" + Fmt.coins(o.price) : BazaarClient.price(o.price)) + " each" : "");
         String st = Overlay.label(o) + (o.status() == Status.BEHIND ? " · " + Fmt.num(o.verdict.ahead()) + " ahead" : "");
         int sw = this.font.width(st);
         if (o.price > 0.0 && this.font.width(cnt) > rx - sw - 8 - (bx + 30)) {
            cnt = Overlay.count(o) + " · " + Fmt.coins(o.price);
         }
         g.text(this.font, net.skynet.common.Theme.fit(this.font, cnt, rx - sw - 8 - (bx + 30)), bx + 30, ry + 16, -7892824, false);
         this.right(g, st, rx, ry + 16, col);
         int pbw = rx - (bx + 30);
         Theme.round(g, bx + 30, ry + 28, pbw, 4, -13945515);
         if (o.progress() > 0.0) {
            Theme.round(g, bx + 30, ry + 28, Math.max(3, (int)(pbw * o.progress())), 4, o.done ? Theme.GOLD : Theme.UP);
         }
         int hy = Math.max(top, ry), hh = Math.min(top + viewH, ry + rh - 4) - hy;
         if (hh > 0) {
            this.hits.add(new Hit(bx, hy, bw, hh, () -> Nav.toOrder(o)));
         }
      }
      g.disableScissor();
      Chrome.scrollbar(g, x + w - 6, top, viewH, this.scrollO, used, AC);
   }

   private void flips(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
      Chrome.card(g, this.font, x, y, w, h, "Top flips", AC);
      String bl = "Budget " + (BzConfig.D.flipBudget >= 1000 ? BzConfig.D.flipBudget / 1000 + "B" : BzConfig.D.flipBudget + "M");
      int bw0 = this.font.width(bl) + 12, bx0 = x + w - 8 - bw0;
      boolean bh = in(mx, my, bx0, y + 5, bw0, 14);
      Theme.box(g, bx0, y + 5, bw0, 14, bh ? -14735552 : -15393746, bh ? AC : -13945515);
      g.text(this.font, bl, bx0 + 6, y + 8, -1446409, false);
      this.hits.add(new Hit(bx0, y + 5, bw0, 14, () -> {
         int n = BUDGETS[0];
         for (int b : BUDGETS) {
            if (b > BzConfig.D.flipBudget) {
               n = b;
               break;
            }
         }
         BzConfig.D.flipBudget = n;
         BzConfig.save();
      }));
      List<Flips.Flip> l = Flips.list();
      int top = y + 26, viewH = h - 46, rh = 34;
      if (l.isEmpty()) {
         g.text(this.font, Book.error() != null ? Book.error() : "Loading prices…", x + 12, top + 6, -7892824, false);
         return;
      }
      int used = l.size() * rh;
      this.maxF = Math.max(0, used - viewH);
      this.scrollF = Math.max(0.0, Math.min(this.scrollF, this.maxF));
      g.enableScissor(x + 1, top, x + w - 1, top + viewH);
      for (int i = 0; i < l.size(); i++) {
         Flips.Flip v = l.get(i);
         int ry = top + i * rh - (int)this.scrollF;
         if (ry + rh < top || ry > top + viewH) {
            continue;
         }
         int bx = x + 8, bw = w - 22, rx = bx + bw - 7;
         boolean hov = in(mx, my, bx, ry, bw, rh - 3) && my >= top && my < top + viewH;
         Theme.box(g, bx, ry, bw, rh - 3, hov ? -14735552 : -15393746, hov || i < 3 ? Theme.alpha(AC, i < 3 ? 190 : 120) : -14735552);
         this.icon(g, v.id(), v.name(), bx + 5, ry + 7);
         String ph = "+" + Fmt.coins(v.perHour()) + "/h";
         g.text(this.font, net.skynet.common.Theme.fit(this.font, v.name(), rx - this.font.width(ph) - 6 - (bx + 26)), bx + 26, ry + 5, -1446409, false);
         this.right(g, ph, rx, ry + 5, Theme.UP);
         String pc = Fmt.pct(v.pct());
         g.text(this.font, net.skynet.common.Theme.fit(this.font, Fmt.coins(v.buyAt()) + " → " + Fmt.coins(v.sellAt()) + " · " + Fmt.coins(v.hourly()) + "/h", rx - this.font.width(pc) - 6 - (bx + 26)),
            bx + 26, ry + 17, -7892824, false);
         this.right(g, pc, rx, ry + 17, AC);
         int hy = Math.max(top, ry), hh = Math.min(top + viewH, ry + rh - 3) - hy;
         if (hh > 0) {
            this.hits.add(new Hit(bx, hy, bw, hh, () -> Nav.search(v.name())));
         }
      }
      g.disableScissor();
      Chrome.scrollbar(g, x + w - 6, top, viewH, this.scrollF, used, AC);
      g.text(this.font, net.skynet.common.Theme.fit(this.font, "Estimate: 10% of the trades, after tax", w - 24), x + 12, y + h - 15, -10656384, false);
   }

   private void options(GuiGraphicsExtractor g, int x, int y, int w, int h, int mx, int my) {
      Chrome.card(g, this.font, x, y, w, h, "Overlay & alerts", AC);
      BzConfig.Data d = BzConfig.D;
      int ix = x + 12, iw = w - 24, ry = y + 28;
      Object[][] rows = {
         {"Overlay", "Your orders in the corner", d.hud, (Runnable)() -> d.hud = !d.hud},
         {"Top 3 flips", "Show them in the overlay", d.showFlips, (Runnable)() -> d.showFlips = !d.showFlips},
         {"Undercut alert", "When someone beats your price", d.undercutAlert, (Runnable)() -> d.undercutAlert = !d.undercutAlert},
         {"Alert title", "Big text on screen", d.alertTitle, (Runnable)() -> d.alertTitle = !d.alertTitle},
         {"Alert sound", "Bell when beaten", d.alertSound, (Runnable)() -> d.alertSound = !d.alertSound},
         {"Mark in menu", "Red = beaten, green = best", d.highlight, (Runnable)() -> d.highlight = !d.highlight},
         {"Compact", "One line per order", d.compact, (Runnable)() -> d.compact = !d.compact},
         {"Co-op orders", "Include co-op members", d.showCoop, (Runnable)() -> d.showCoop = !d.showCoop},
         {"Show when empty", "Keep overlay without orders", d.showWhenEmpty, (Runnable)() -> d.showWhenEmpty = !d.showWhenEmpty}
      };
      int step = Math.max(17, Math.min(32, (h - 34) / rows.length));
      boolean sub = step >= 28;
      for (Object[] r : rows) {
         boolean on = (Boolean)r[2];
         boolean hov = in(mx, my, ix - 4, ry - 3, iw + 8, step - 3);
         Chrome.rowBox(g, ix - 4, ry - 3, iw + 8, step - 3, on, hov, AC);
         g.text(this.font, (String)r[0], ix + 2, sub ? ry + 1 : ry - 3 + (step - 3 - 8) / 2, -1446409, false);
         if (sub) {
            g.text(this.font, net.skynet.common.Theme.fit(this.font, (String)r[1], iw - 34), ix + 2, ry + 12, -10656384, false);
         }
         Chrome.switchAt(g, ix + iw - 22, ry - 3 + (step - 3 - 10) / 2, on, true, AC);
         Runnable act = (Runnable)r[3];
         this.hits.add(new Hit(ix - 4, ry - 3, iw + 8, step - 3, () -> {
            act.run();
            BzConfig.save();
         }));
         ry += step;
      }
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      double mx = e.x() * this.f;
      double my = e.y() * this.f;
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }
      return super.mouseClicked(e, doubled);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double v) {
      if (mx * this.f < this.split) {
         this.scrollF = Math.max(0.0, Math.min(this.maxF, this.scrollF - v * 30.0));
      } else {
         this.scrollO = Math.max(0.0, Math.min(this.maxO, this.scrollO - v * 30.0));
      }
      return true;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }
}
