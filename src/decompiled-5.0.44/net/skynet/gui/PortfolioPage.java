package net.skynet.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.PfPrices;
import net.skynet.SkyNetClient;
import net.skynet.Store;
import net.skynet.Store.Pos;

public class PortfolioPage extends TablePage {
   private static final int[] PAL = new int[]{-18905, -10696449, -13315175, -5796870, -37930, -303249, -10715905};
   private String selected;
   private EditBox qty;
   private EditBox buy;
   private int fullW;
   private int sideW;
   private int sideX;
   private int seenPf = -1;
   private long invAt = 0L;
   private double invValue = 0.0;

   public PortfolioPage() {
      this.sortCol = 6;
   }

   @Override
   public String eyebrow() {
      return Fmt.tr("Purse · Gesamtwert deiner Skins", "Purse · total value of your skins");
   }

   @Override
   public String titleA() {
      return Fmt.tr("Dein ", "Your ");
   }

   @Override
   public String titleB() {
      return "Portfolio";
   }

   @Override
   public String title() {
      return "Portfolio";
   }

   @Override
   public String subtitle() {
      return PfPrices.running()
         ? Fmt.tr("Aktualisiere Preise… ", "Updating prices… ") + PfPrices.progress + " / " + PfPrices.total
         : Fmt.tr(
            "Kiste mit Skins öffnen → „Add to Portfolio“ · Preise = letzter Verkauf, wie auf der Webseite",
            "Open a chest with skins → “Add to Portfolio” · prices = last sale, like on the website"
         );
   }

   @Override
   protected int aboveSpace() {
      return 46;
   }

   @Override
   protected int searchWidth() {
      return Math.min(120, this.w / 4);
   }

   @Override
   protected void init() {
      this.fullW = this.w;
      this.sideW = this.fullW >= 540 ? Math.min(240, this.fullW * 3 / 10) : 0;
      this.w = this.fullW - (this.sideW > 0 ? this.sideW + 10 : 0);
      this.sideX = this.x + this.w + 10;
      super.init();
      PfPrices.refresh(false);
   }

   @Override
   protected TablePage.Col[] cols() {
      return new TablePage.Col[]{
         new TablePage.Col("Item", 24, false),
         new TablePage.Col(Fmt.tr("Anz.", "Qty"), 5, true),
         new TablePage.Col(Fmt.tr("Kauf", "Buy"), 9, true),
         new TablePage.Col(Fmt.tr("Preis", "Price"), 10, true),
         new TablePage.Col("24 h", 9, true),
         new TablePage.Col(Fmt.tr("7 T", "7 d"), 9, true),
         new TablePage.Col(Fmt.tr("Wert", "Value"), 10, true),
         new TablePage.Col(Fmt.tr("Gewinn", "Profit"), 11, true)
      };
   }

   private int fieldsX() {
      return this.x + 8 + this.searchWidth() + 8;
   }

   @Override
   protected void initExtra(int cy) {
      int fx = this.fieldsX();
      this.qty = this.field(fx, cy, 50, Fmt.tr("Anz.", "Qty"), "", null);
      this.buy = this.field(fx + 54, cy, 84, Fmt.tr("Kaufpreis", "Buy price"), "", null);
      this.fillBoxes();
   }

   private Pos sel() {
      if (this.selected == null) {
         return null;
      }

      for (Pos p : Store.S.portfolio) {
         if (p.id.equals(this.selected)) {
            return p;
         }
      }

      return null;
   }

   private void fillBoxes() {
      Pos p = this.sel();
      this.qty.visible = this.buy.visible = p != null;
      this.qty.setValue(p == null ? "" : String.valueOf(p.qty));
      this.buy.setValue(p != null && !(p.buy < 0.0) ? Fmt.coins(p.buy).replace(",", ".") : "");
   }

   private void addHand() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         ItemStack st = mc.player.getMainHandItem();
         String id = SkyNetClient.skyblockId(st);
         if (id == null) {
            SkyNetClient.msg(Fmt.tr("§cNimm ein SkyBlock-Item in die Hand.", "§cHold a SkyBlock item in your hand."));
         } else {
            CustomData cd = st.get(DataComponents.CUSTOM_DATA);
            String uuid = cd == null ? "" : cd.copyTag().getStringOr("uuid", "");
            if (!uuid.isEmpty()) {
               if (!Store.addUnique(id, uuid)) {
                  SkyNetClient.msg(Fmt.tr("§7Dieses Item ist schon im Portfolio.", "§7This item is already in your portfolio."));
               }
            } else {
               Store.addToPortfolio(id, Math.max(1, st.getCount()));
            }

            Store.save();
            this.selected = id;
            PfPrices.refresh(false);
            this.rebuild();
            this.fillBoxes();
         }
      }
   }

   private void saveSel() {
      Pos p = this.sel();
      if (p != null) {
         try {
            p.qty = Math.max(1, Integer.parseInt(this.qty.getValue().trim()));
         } catch (NumberFormatException var4) {
         }

         double b = Fmt.parseCoins(this.buy.getValue());
         p.buy = Double.isNaN(b) ? -1.0 : b;
         Store.save();
         this.rebuild();
      }
   }

   private void removeSel() {
      Store.S.portfolio.removeIf(p -> p.id.equals(this.selected));
      Store.save();
      this.selected = null;
      this.rebuild();
      this.fillBoxes();
   }

   @Override
   protected void controls(GuiGraphicsExtractor g, int cx, int cy, int mx, int my) {
      if (this.sel() != null) {
         this.drawField(g, this.qty, "#");
         this.drawField(g, this.buy, "¢");
         int px = this.fieldsX() + 54 + 88;
         px += this.pill(g, px, cy, Fmt.tr("✔ Speichern", "✔ Save"), true, mx, my, this::saveSel) + 4;
         px += this.pill(g, px, cy, "✕", false, mx, my, this::removeSel) + 4;
         px += this.pill(g, px, cy, Fmt.tr("Abbrechen", "Cancel"), false, mx, my, () -> {
            this.selected = null;
            this.rebuild();
            this.fillBoxes();
         }) + 4;
      } else {
         int px = cx;
         px += this.pill(g, px, cy, "+ Hand", true, mx, my, this::addHand) + 4;
         px += this.toggle(g, px, cy, Fmt.tr("Nur BIN", "BIN only"), Store.S.onlyBin, mx, my, () -> {
            Store.S.onlyBin = !Store.S.onlyBin;
            Store.save();
            PfPrices.invalidate();
            PfPrices.refresh(true);
         }) + 4;
         this.pill(g, px, cy, PfPrices.running() ? "…" : "↻", false, mx, my, () -> PfPrices.refresh(true));
      }
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      if (this.seenPf != PfPrices.version) {
         this.seenPf = PfPrices.version;
         this.rebuild();
      }

      super.render(g, mx, my);
      if (this.sideW > 0) {
         this.renderSide(g, mx, my);
      }
   }

   @Override
   protected void fill(List<TablePage.Row> out) {
      for (Pos p : Store.S.portfolio) {
         PfPrices.P pp = PfPrices.PRICES.get(p.id);
         double price = PfPrices.price(p.id);
         double val = price * p.qty;
         TablePage.Row r = itemRow(8, p.id);
         String tier = Data.tier(p.id);
         if (tier != null) {
            r.badge = tier.replace('_', ' ');
         }

         if (p.id.equals(this.selected)) {
            r.cells[0] = "» " + r.cells[0];
         }

         double d1 = pp == null ? Double.NaN : pp.d1();
         double d7 = pp == null ? Double.NaN : pp.d7();
         r.set(1, String.valueOf(p.qty), p.qty, -1446409)
            .set(2, p.buy >= 0.0 ? Fmt.coins(p.buy) : "–", p.buy >= 0.0 ? p.buy : Double.NaN, -7892824)
            .set(3, (price > 0.0 ? Fmt.coins(price) : "–") + (pp != null && "hist".equals(pp.src()) ? "*" : ""), price > 0.0 ? price : Double.NaN, -1446409)
            .set(4, Fmt.pct(d1), d1, Theme.sign(d1))
            .set(5, Fmt.pct(d7), d7, Theme.sign(d7))
            .set(6, price > 0.0 ? Fmt.coins(val) : "–", price > 0.0 ? val : Double.NaN, -11410);
         if (p.buy >= 0.0 && price > 0.0) {
            double gain = (price - p.buy) * p.qty;
            r.set(7, Fmt.signed(gain), gain, Theme.sign(gain));
         } else {
            r.set(7, "–", Double.NaN, -7892824);
         }

         out.add(r);
      }
   }

   @Override
   protected void clicked(TablePage.Row r, int button) {
      this.selected = (String)r.data;
      this.rebuild();
      this.fillBoxes();
   }

   @Override
   protected List<Component> tip(TablePage.Row r) {
      String id = (String)r.data;
      PfPrices.P p = PfPrices.PRICES.get(id);
      List<Component> l = new ArrayList<>();
      l.add(Component.literal(r.cells[0]).withColor(r.colors[0]));
      if (p == null) {
         l.add(
            Component.literal(
               PfPrices.running()
                  ? Fmt.tr("§7Preis wird geladen…", "§7Loading price…")
                  : Fmt.tr("§7Kein Verkauf gefunden – Marktwert", "§7No sale found – market value")
            )
         );
      } else if ("hist".equals(p.src())) {
         l.add(
            Component.literal(
               Fmt.tr("§7Kein Verkauf gefunden, letzter bereinigter Verlaufspreis vor ", "§7No sale found, last cleaned history price ")
                  + ago(p.t())
                  + ": §f"
                  + Fmt.num(p.price())
            )
         );
      } else {
         l.add(
            Component.literal(
               Fmt.tr("§7Letzter Verkauf (", "§7Last sale (")
                  + (p.bin() ? "BIN" : Fmt.tr("Auktion", "auction"))
                  + Fmt.tr(") vor ", ") ")
                  + ago(p.t())
                  + ": §f"
                  + Fmt.num(p.price())
            )
         );
      }

      Pos pos = null;

      for (Pos q : Store.S.portfolio) {
         if (q.id.equals(id)) {
            pos = q;
         }
      }

      if (pos != null && pos.buy > 0.0 && p != null) {
         l.add(
            Component.literal(
               Fmt.tr("§7Gewinn seit Kauf: ", "§7Profit since buy: ")
                  + (p.price() >= pos.buy ? "§a" : "§c")
                  + Fmt.signed((p.price() - pos.buy) * pos.qty)
                  + " ("
                  + Fmt.pct((p.price() / pos.buy - 1.0) * 100.0)
                  + ")"
            )
         );
      }

      if (p != null) {
         l.add(
            Component.literal(
               "§7Δ 24 h §f"
                  + Fmt.pct(p.d1())
                  + " §8· §7"
                  + Fmt.tr("7 T §f", "7 d §f")
                  + Fmt.pct(p.d7())
                  + " §8· §7"
                  + Fmt.tr("30 T §f", "30 d §f")
                  + Fmt.pct(p.d30())
            )
         );
      }

      l.add(Component.literal(Fmt.tr("§eKlick: Anzahl & Kaufpreis bearbeiten", "§eClick: edit quantity & buy price")));
      return l;
   }

   private static String ago(long t) {
      long m = Math.max(0L, (System.currentTimeMillis() - t) / 60000L);
      return m < 60L ? m + " min" : (m < 1440L ? m / 60L + " h" : m / 1440L + Fmt.tr(" Tagen", " days"));
   }

   @Override
   protected String emptyText() {
      return Fmt.tr(
         "Noch leer – öffne eine Kiste mit Skins und klick oben auf „Add to Portfolio“", "Empty – open a chest with skins and click “Add to Portfolio”"
      );
   }

   @Override
   protected String footer() {
      return Fmt.tr("* = kein Verkauf, Preis aus Verlauf", "* = no sale, price from history");
   }

   private PortfolioPage.Sum sum() {
      double tot = 0.0;
      double cost = 0.0;
      double gain = 0.0;
      double c1 = 0.0;
      double c7 = 0.0;
      double c30 = 0.0;

      for (Pos p : Store.S.portfolio) {
         double price = PfPrices.price(p.id);
         if (price > 0.0) {
            double val = price * p.qty;
            tot += val;
            if (p.buy >= 0.0) {
               cost += p.buy * p.qty;
               gain += (price - p.buy) * p.qty;
            }

            PfPrices.P pp = PfPrices.PRICES.get(p.id);
            if (pp != null) {
               if (!Double.isNaN(pp.d1())) {
                  c1 += val - val / (1.0 + pp.d1() / 100.0);
               }

               if (!Double.isNaN(pp.d7())) {
                  c7 += val - val / (1.0 + pp.d7() / 100.0);
               }

               if (!Double.isNaN(pp.d30())) {
                  c30 += val - val / (1.0 + pp.d30() / 100.0);
               }
            }
         }
      }

      return new PortfolioPage.Sum(tot, cost, gain, c1, c7, c30);
   }

   private static String chg(double c, double tot) {
      return tot <= 0.0 ? "–" : Fmt.signed(c) + " (" + Fmt.pct(c / Math.max(1.0, tot - c) * 100.0) + ")";
   }

   @Override
   protected void renderAbove(GuiGraphicsExtractor g, int ax, int ay, int aw, int mx, int my) {
      PortfolioPage.Sum s0 = this.sum();
      this.scanInventory();
      int W = this.fullW;
      int gap = 6;
      int purseW = Math.max(130, W / 5);
      int tw = (W - purseW - gap * 4) / 4;
      Theme.box(g, ax, ay, purseW, 40, -15789022, Theme.alpha(-18905, 102));
      g.text(this.font, Fmt.tr("PURSE", "PURSE"), ax + 8, ay + 6, -10656384, false);
      Theme.big(g, this.font, Fmt.coins(s0.tot()), ax + 8, ay + 17, 1.6F, -18905);
      g.text(this.font, "Coins", ax + 12 + (int)(this.font.width(Fmt.coins(s0.tot())) * 1.6F), ay + 23, -7892824, false);
      int tx = ax + purseW + gap;
      this.tile40(g, tx, ay, tw, Fmt.tr("24 Stunden", "24 hours"), chg(s0.c1(), s0.tot()), Theme.sign(s0.c1()));
      int var13;
      this.tile40(g, var13 = tx + tw + gap, ay, tw, Fmt.tr("7 Tage", "7 days"), chg(s0.c7(), s0.tot()), Theme.sign(s0.c7()));
      this.tile40(g, tx = var13 + tw + gap, ay, tw, Fmt.tr("30 Tage", "30 days"), chg(s0.c30(), s0.tot()), Theme.sign(s0.c30()));
      tx += tw + gap;
      this.tile40(
         g,
         tx,
         ay,
         ax + W - tx,
         Fmt.tr("Seit Kauf", "Since buy"),
         s0.cost() > 0.0 ? Fmt.signed(s0.gain()) + " (" + Fmt.pct(s0.gain() / s0.cost() * 100.0) + ")" : "–",
         s0.cost() > 0.0 ? Theme.sign(s0.gain()) : -7892824
      );
   }

   private void tile40(GuiGraphicsExtractor g, int tx, int ty, int tw, String label, String value, int color) {
      Theme.card(g, tx, ty, tw, 40);
      g.text(this.font, Theme.fit(this.font, label, tw - 14), tx + 7, ty + 7, -7892824, false);
      g.text(this.font, Theme.fit(this.font, value, tw - 14), tx + 7, ty + 22, color, false);
   }

   private void scanInventory() {
      long now = System.currentTimeMillis();
      if (now - this.invAt >= 2000L) {
         this.invAt = now;
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null) {
            Inventory inv = mc.player.getInventory();
            double v = 0.0;

            for (int i = 0; i < inv.getContainerSize(); i++) {
               ItemStack st = inv.getItem(i);
               String id = SkyNetClient.skyblockId(st);
               if (id != null) {
                  double p = Data.value(id);
                  if (p > 0.0) {
                     v += p * st.getCount();
                  }
               }
            }

            this.invValue = v;
         }
      }
   }

   private void renderSide(GuiGraphicsExtractor g, int mx, int my) {
      int sy = this.y + this.aboveSpace();
      int sh = this.h - this.aboveSpace();

      record E(String id, String name, double val, double d7, double gain, double gainPct, int color) {
      }

      List<E> es = new ArrayList<>();
      double tot = 0.0;

      for (Pos p : Store.S.portfolio) {
         double price = PfPrices.price(p.id);
         if (price > 0.0) {
            PfPrices.P pp = PfPrices.PRICES.get(p.id);
            double val = price * p.qty;
            tot += val;
            es.add(
               new E(
                  p.id,
                  Data.name(p.id),
                  val,
                  pp == null ? Double.NaN : pp.d7(),
                  p.buy >= 0.0 ? (price - p.buy) * p.qty : Double.NaN,
                  p.buy > 0.0 ? (price / p.buy - 1.0) * 100.0 : Double.NaN,
                  Theme.rarity(Data.tier(p.id))
               )
            );
         }
      }

      es.sort(Comparator.comparingDouble(E::val).reversed());
      int ch1 = Math.min(150, sh / 2 - 4);
      Theme.card(g, this.sideX, sy, this.sideW, ch1);
      g.text(this.font, Fmt.tr("Verteilung", "Allocation"), this.sideX + 10, sy + 9, -1446409, false);
      g.text(
         this.font, Fmt.tr("nach Wert", "by value"), this.sideX + this.sideW - 10 - this.font.width(Fmt.tr("nach Wert", "by value")), sy + 9, -10656384, false
      );
      int bx = this.sideX + 10;
      int bw = this.sideW - 20;
      int by = sy + 24;
      Theme.round(g, bx, by, bw, 8, -15393746);
      int acc = 0;
      int shown = Math.min(6, es.size());
      double rest = tot;

      for (int i = 0; i < shown && tot > 0.0; i++) {
         int segW = (int)Math.round(bw * es.get(i).val() / tot);
         if (segW > 0) {
            g.fill(bx + acc, by, Math.min(bx + bw, bx + acc + segW), by + 8, PAL[i % PAL.length]);
         }

         acc += segW;
         rest -= es.get(i).val();
      }

      if (rest > 0.0 && acc < bw) {
         g.fill(bx + acc, by, bx + bw, by + 8, -13945515);
      }

      int ly = by + 16;

      for (int i = 0; i < shown && ly < sy + ch1 - 10; i++) {
         E e = es.get(i);
         Theme.round(g, bx, ly + 1, 6, 6, PAL[i % PAL.length]);
         String pct = String.format(Locale.ROOT, "%.1f %%", e.val() / tot * 100.0);
         g.text(this.font, Theme.fit(this.font, e.name(), bw - 20 - this.font.width(pct)), bx + 10, ly, -1446409, false);
         g.text(this.font, pct, bx + bw - this.font.width(pct), ly, -7892824, false);
         ly += 11;
      }

      if (es.size() > shown && ly < sy + ch1 - 10) {
         Theme.round(g, bx, ly + 1, 6, 6, -13945515);
         String pct = String.format(Locale.ROOT, "%.1f %%", rest / tot * 100.0);
         g.text(this.font, Fmt.tr("Sonstige (", "Other (") + (es.size() - shown) + ")", bx + 10, ly, -7892824, false);
         g.text(this.font, pct, bx + bw - this.font.width(pct), ly, -7892824, false);
      }

      if (es.isEmpty()) {
         g.text(this.font, "–", bx, by + 16, -10656384, false);
      }

      int y2 = sy + ch1 + 8;
      int ch2 = (sh - ch1 - 8 - 8) / 2;
      List<E> mv = new ArrayList<>(es);
      mv.removeIf(e -> Double.isNaN(e.d7()));
      mv.sort(Comparator.<E>comparingDouble(e -> Math.abs(e.d7())).reversed());
      this.listCard(
         g,
         this.sideX,
         y2,
         this.sideW,
         ch2,
         Fmt.tr("Top-Mover", "Top movers"),
         Fmt.tr("7 Tage", "7 days"),
         mv.stream().map(e -> new String[]{e.id(), e.name(), Fmt.pct(e.d7()), String.valueOf(e.d7())}).toList()
      );
      List<E> byGain = new ArrayList<>(es);
      byGain.removeIf(e -> Double.isNaN(e.gain()));
      byGain.sort(Comparator.comparingDouble(E::gain).reversed());
      List<E> trades = new ArrayList<>();

      for (int i = 0; i < byGain.size() && trades.size() < 3; i++) {
         trades.add(byGain.get(i));
      }

      for (int i = byGain.size() - 1; i >= 0 && trades.size() < 6; i--) {
         if (!trades.contains(byGain.get(i))) {
            trades.add(byGain.get(i));
         }
      }

      this.listCard(
         g,
         this.sideX,
         y2 + ch2 + 8,
         this.sideW,
         ch2,
         Fmt.tr("Beste & schlechteste Trades", "Best & worst trades"),
         Fmt.tr("seit Kauf", "since buy"),
         trades.stream().map(e -> new String[]{e.id(), e.name(), Fmt.signed(e.gain()), String.valueOf(e.gain())}).toList()
      );
   }

   private void listCard(GuiGraphicsExtractor g, int cx, int cy, int cw, int chh, String title, String hint, List<String[]> items) {
      Theme.card(g, cx, cy, cw, chh);
      g.text(this.font, Theme.fit(this.font, title, cw - 30 - this.font.width(hint)), cx + 10, cy + 9, -1446409, false);
      g.text(this.font, hint, cx + cw - 10 - this.font.width(hint), cy + 9, -10656384, false);
      int ly = cy + 24;
      if (items.isEmpty()) {
         g.text(this.font, Fmt.tr("Noch keine Daten", "No data yet"), cx + 10, ly, -10656384, false);
      }

      for (String[] it : items) {
         if (ly + 16 > cy + chh - 4) {
            break;
         }

         Icons.draw(g, it[0], cx + 8, ly - 4, -7892824);
         double v = Double.parseDouble(it[3]);
         g.text(this.font, Theme.fit(this.font, it[1], cw - 46 - this.font.width(it[2])), cx + 28, ly, -1446409, false);
         g.text(this.font, it[2], cx + cw - 10 - this.font.width(it[2]), ly, Theme.sign(v), false);
         ly += 18;
      }
   }

   private record Sum(double tot, double cost, double gain, double c1, double c7, double c30) {
   }
}
