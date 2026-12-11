package net.skynet.gui;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.SkyNetClient;

public class AhFlipPage extends TablePage {
   private static final double[] MIN = new double[]{1.0, 3.0, 10.0, 30.0};
   private static final double[] BUDGET = new double[]{Double.MAX_VALUE, 1.0E7, 5.0E7, 2.5E8};
   private int minIdx = 1;
   private int budIdx = 0;

   public AhFlipPage() {
      this.sortCol = 4;
   }

   @Override
   public String eyebrow() {
      return Fmt.tr("Lowest BIN kaufen → zum Median wieder einstellen", "Buy lowest BIN → relist at median");
   }

   @Override
   public String titleA() {
      return "AH-";
   }

   @Override
   public String titleB() {
      return "Flipper";
   }

   @Override
   public String title() {
      return "AH-Flipper";
   }

   @Override
   public String subtitle() {
      return Fmt.tr("Gewinn nach AH-Gebühren · Klick öffnet die Auktionssuche (/ahs)", "Profit after AH fees · click opens the auction search (/ahs)");
   }

   @Override
   public List<Page.Chip> chips() {
      double best = this.view.stream().mapToDouble(r -> r.keys[4]).max().orElse(Double.NaN);
      return List.of(new Page.Chip("Flips", String.valueOf(this.view.size()), -1446409), new Page.Chip(Fmt.tr("Bester", "Best"), Fmt.signed(best), -13315175));
   }

   @Override
   protected TablePage.Col[] cols() {
      return new TablePage.Col[]{
         new TablePage.Col("Item", 30, false),
         new TablePage.Col("Lowest BIN", 11, true),
         new TablePage.Col("Median", 11, true),
         new TablePage.Col(Fmt.tr("Abstand", "Gap"), 8, true),
         new TablePage.Col(Fmt.tr("Gewinn", "Profit"), 11, true),
         new TablePage.Col(Fmt.tr("Verk./Tag", "Sales/d"), 9, true),
         new TablePage.Col(Fmt.tr("Gew./Tag", "Profit/d"), 12, true)
      };
   }

   @Override
   protected void controls(GuiGraphicsExtractor g, int cx, int cy, int mx, int my) {
      int a = this.seg(g, cx, cy, new String[]{"1+", "3+", "10+", "30+"}, this.minIdx, mx, my, i -> {
         this.minIdx = i;
         this.rebuild();
      });
      this.seg(g, cx + a + 4, cy, new String[]{Fmt.tr("Jedes Budget", "Any budget"), "≤10M", "≤50M", "≤250M"}, this.budIdx, mx, my, i -> {
         this.budIdx = i;
         this.rebuild();
      });
   }

   @Override
   protected void fill(List<TablePage.Row> out) {
      Set<String> seen = new HashSet<>();

      for (Data.Craft c : Data.crafts) {
         if (seen.add(c.id())) {
            Double lb = Data.lbin.get(c.id());
            double med = c.median();
            double vol = Double.isNaN(c.volume()) ? 0.0 : c.volume();
            if (lb != null && lb > 0.0 && med > 0.0 && !(vol < MIN[this.minIdx]) && !(lb > BUDGET[this.budIdx]) && !Data.bazaar.containsKey(c.id())) {
               double pr = med - Data.ahFee(med) - lb;
               double gap = (1.0 - lb / med) * 100.0;
               if (!(pr < 50000.0) && !(gap < 5.0)) {
                  TablePage.Row r = itemRow(7, c.id());
                  r.set(0, c.name(), Double.NaN, Theme.rarity(c.tier()));
                  r.search = (c.name() + " " + c.id()).toLowerCase(Locale.ROOT);
                  r.data = c;
                  r.set(1, Fmt.coins(lb), lb, -1446409)
                     .set(2, Fmt.coins(med), med, -10696449)
                     .set(3, "-" + Math.round(gap) + "%", gap, -11410)
                     .set(4, Fmt.signed(pr), pr, -13315175)
                     .set(5, Fmt.coins(vol), vol, -7892824)
                     .set(6, Fmt.signed(pr * vol), pr * vol, -13315175);
                  out.add(r);
               }
            }
         }
      }
   }

   @Override
   protected List<Component> tip(TablePage.Row r) {
      Data.Craft c = (Data.Craft)r.data;
      return List.of(
         Component.literal(c.name()).withColor(r.colors[0]),
         Component.literal(Fmt.tr("§7Kaufen für §f", "§7Buy for §f") + r.cells[1] + Fmt.tr(" §7(niedrigster BIN)", " §7(lowest BIN)")),
         Component.literal(
            Fmt.tr("§7Wieder einstellen für ca. §b", "§7Relist for about §b") + r.cells[2] + Fmt.tr(" §7(Median der Verkäufe)", " §7(median of sales)")
         ),
         Component.literal(Fmt.tr("§7Gewinn nach Gebühren: §a", "§7Profit after fees: §a") + r.cells[4]),
         Component.literal(
            Fmt.tr("§8Prüfe vor dem Kauf Verzauberungen/Sterne – sie verändern den Preis.", "§8Check enchants/stars before buying – they change the price.")
         ),
         Component.literal(Fmt.tr("§eKlick: Auktionssuche öffnen", "§eClick: open auction search"))
      );
   }

   @Override
   protected void clicked(TablePage.Row r, int button) {
      SkyNetClient.run("ahs " + ((Data.Craft)r.data).name());
   }

   @Override
   protected String footer() {
      return Fmt.tr("Median = typischer Verkaufspreis der letzten Tage (Coflnet)", "Median = typical sale price of recent days (Coflnet)");
   }
}
