package net.skynet.gui;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.SkyNetClient;

public class BazaarPage extends TablePage {
   private static final double[] MIN = new double[]{0.0, 1000.0, 10000.0, 100000.0};
   private int minIdx = 1;

   public BazaarPage() {
      this.sortCol = 6;
   }

   @Override
   public String eyebrow() {
      return Fmt.tr("Kauf-Order → Verkaufs-Angebot", "Buy order → sell offer");
   }

   @Override
   public String titleA() {
      return "Bazaar-";
   }

   @Override
   public String titleB() {
      return "Flips";
   }

   @Override
   public String subtitle() {
      return Fmt.tr("Marge nach 1,25 % Steuer · Gewinn/Tag = theoretisches Maximum", "Margin after 1.25 % tax · profit/day = theoretical maximum");
   }

   @Override
   public List<Page.Chip> chips() {
      double best = this.view.isEmpty() ? Double.NaN : this.view.stream().mapToDouble(r -> r.keys[6]).max().orElse(Double.NaN);
      return List.of(
         new Page.Chip(Fmt.tr("Flips", "Flips"), String.valueOf(this.view.size()), -1446409),
         new Page.Chip(Fmt.tr("Bester/Tag", "Best/day"), Fmt.signed(best), -13315175),
         new Page.Chip(Fmt.tr("Steuer", "Tax"), "1,25 %", -18905)
      );
   }

   @Override
   protected TablePage.Col[] cols() {
      return new TablePage.Col[]{
         new TablePage.Col("Item", 30, false),
         new TablePage.Col("Order", 10, true),
         new TablePage.Col(Fmt.tr("Angebot", "Offer"), 10, true),
         new TablePage.Col(Fmt.tr("Marge", "Margin"), 10, true),
         new TablePage.Col("%", 9, true),
         new TablePage.Col("Vol.", 9, true),
         new TablePage.Col(Fmt.tr("Gew./Tag", "Profit/d"), 12, true)
      };
   }

   @Override
   protected void controls(GuiGraphicsExtractor g, int cx, int cy, int mx, int my) {
      String[] o = new String[]{Fmt.tr("Alle", "All"), "1k+", "10k+", "100k+"};
      this.seg(g, cx, cy, o, this.minIdx, mx, my, i -> {
         this.minIdx = i;
         this.rebuild();
      });
   }

   @Override
   protected void fill(List<TablePage.Row> out) {
      for (Data.Bz b : Data.bazaar.values()) {
         if (b.buy() > 0.0 && b.sell() > 0.0) {
            double margin = b.buy() * 0.9875 - b.sell();
            double vol = b.daily();
            if (!(margin <= 0.0) && !(vol < MIN[this.minIdx])) {
               TablePage.Row r = itemRow(7, b.id());
               r.set(1, Fmt.coins(b.sell()), b.sell(), -1446409)
                  .set(2, Fmt.coins(b.buy()), b.buy(), -10696449)
                  .set(3, Fmt.signed(margin), margin, -13315175)
                  .set(4, Fmt.pct(margin / b.sell() * 100.0), margin / b.sell() * 100.0, -13315175)
                  .set(5, Fmt.coins(vol), vol, -7892824)
                  .set(6, Fmt.signed(margin * vol), margin * vol, -13315175);
               out.add(r);
            }
         }
      }
   }

   @Override
   protected List<Component> tip(TablePage.Row r) {
      Data.Bz b = Data.bazaar.get((String)r.data);
      return b == null
         ? null
         : List.of(
            Component.literal(r.cells[0]).withColor(r.colors[0]),
            Component.literal(
               Fmt.tr("§7Kauf-Order bei §f", "§7Buy order at §f") + Fmt.coins(b.sell()) + Fmt.tr(" §8(Sofort-Verkaufspreis)", " §8(instant sell price)")
            ),
            Component.literal(
               Fmt.tr("§7Verkaufs-Angebot bei §b", "§7Sell offer at §b") + Fmt.coins(b.buy()) + Fmt.tr(" §8(Sofort-Kaufpreis)", " §8(instant buy price)")
            ),
            Component.literal(Fmt.tr("§7Gewinn pro Stück: §a", "§7Profit per unit: §a") + Fmt.signed(b.buy() * 0.9875 - b.sell())),
            Component.literal(
               Fmt.tr("§7Pro Woche gekauft / verkauft: §f", "§7Bought / sold per week: §f") + Fmt.coins(b.buyWeek()) + " / " + Fmt.coins(b.sellWeek())
            ),
            Component.literal(Fmt.tr("§eKlick: im Bazaar öffnen (/bz)", "§eClick: open in bazaar (/bz)"))
         );
   }

   @Override
   protected void clicked(TablePage.Row r, int button) {
      SkyNetClient.run("bz " + r.cells[0]);
   }
}
