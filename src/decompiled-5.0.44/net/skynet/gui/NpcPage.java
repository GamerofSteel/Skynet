package net.skynet.gui;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.SkyNetClient;

public class NpcPage extends TablePage {
   private static final double[] MIN = new double[]{0.0, 1000.0, 10000.0, 100000.0};
   private boolean order = false;
   private int minIdx = 1;

   public NpcPage() {
      this.sortCol = 6;
   }

   @Override
   public String eyebrow() {
      return "Bazaar → NPC";
   }

   @Override
   public String titleA() {
      return "NPC-";
   }

   @Override
   public String titleB() {
      return "Flips";
   }

   @Override
   public String subtitle() {
      return Fmt.tr("Im Bazaar kaufen, an einen beliebigen NPC verkaufen", "Buy on the bazaar, sell to any NPC");
   }

   @Override
   public List<Page.Chip> chips() {
      double best = this.view.stream().mapToDouble(r -> r.keys[6]).max().orElse(Double.NaN);
      double top10 = this.view.stream().mapToDouble(r -> r.keys[6]).sorted().skip(Math.max(0, this.view.size() - 10)).sum();
      return List.of(
         new Page.Chip(Fmt.tr("Bester Flip", "Best flip"), Fmt.signed(best) + Fmt.tr("/Tag", "/day"), -13315175),
         new Page.Chip(Fmt.tr("Top 10 zusammen", "Top 10 combined"), Fmt.signed(top10), -13315175)
      );
   }

   @Override
   protected TablePage.Col[] cols() {
      return new TablePage.Col[]{
         new TablePage.Col("Item", 30, false),
         new TablePage.Col(Fmt.tr("Kauf", "Cost"), 10, true),
         new TablePage.Col("NPC", 10, true),
         new TablePage.Col(Fmt.tr("Gew./Stk", "Profit/u"), 11, true),
         new TablePage.Col("%", 9, true),
         new TablePage.Col("Vol.", 9, true),
         new TablePage.Col(Fmt.tr("Gew./Tag", "Profit/d"), 12, true)
      };
   }

   @Override
   protected void controls(GuiGraphicsExtractor g, int cx, int cy, int mx, int my) {
      int sw = this.seg(g, cx, cy, new String[]{Fmt.tr("Sofort", "Instant"), "Order"}, this.order ? 1 : 0, mx, my, i -> {
         this.order = i == 1;
         this.rebuild();
      });
      this.seg(g, cx + sw + 4, cy, new String[]{Fmt.tr("Alle", "All"), "1k+", "10k+", "100k+"}, this.minIdx, mx, my, i -> {
         this.minIdx = i;
         this.rebuild();
      });
   }

   @Override
   protected void fill(List<TablePage.Row> out) {
      for (Data.Bz b : Data.bazaar.values()) {
         double npc = Data.npc(b.id());
         double cost = this.order ? b.sell() : b.buy();
         if (npc > 0.0 && cost > 0.0 && !(npc <= cost)) {
            double pr = npc - cost;
            double vol = b.daily();
            if (!(vol < MIN[this.minIdx])) {
               TablePage.Row r = itemRow(7, b.id());
               r.set(1, Fmt.coins(cost), cost, -1446409)
                  .set(2, Fmt.coins(npc), npc, -10696449)
                  .set(3, Fmt.signed(pr), pr, -13315175)
                  .set(4, Fmt.pct(pr / cost * 100.0), pr / cost * 100.0, -13315175)
                  .set(5, Fmt.coins(vol), vol, -7892824)
                  .set(6, Fmt.signed(pr * vol), pr * vol, -13315175);
               out.add(r);
            }
         }
      }
   }

   @Override
   protected List<Component> tip(TablePage.Row r) {
      return List.of(
         Component.literal(r.cells[0]).withColor(r.colors[0]),
         Component.literal(Fmt.tr("§7Kaufen für §f", "§7Buy for §f") + r.cells[1] + Fmt.tr(" §7→ an NPC für §b", " §7→ sell to NPC for §b") + r.cells[2]),
         Component.literal(Fmt.tr("§eKlick: im Bazaar öffnen (/bz)", "§eClick: open in bazaar (/bz)"))
      );
   }

   @Override
   protected void clicked(TablePage.Row r, int button) {
      SkyNetClient.run("bz " + r.cells[0]);
   }

   @Override
   protected String footer() {
      return Fmt.tr("Verkaufen über jeden Händler oder das Trades-Menü", "Sell via any merchant or the trades menu");
   }
}
