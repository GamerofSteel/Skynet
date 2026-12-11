package net.skynet.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.SkyNetClient;

public class CraftPage extends TablePage {
   private static final double[] MIN = new double[]{0.0, 1.0, 5.0, 20.0};
   private int minIdx = 1;
   private boolean order = false;
   private boolean noReq = false;

   public CraftPage() {
      this.sortCol = 3;
   }

   @Override
   public String eyebrow() {
      return Fmt.tr("Bazaar → Crafting → Auktionshaus", "Bazaar → crafting → auction house");
   }

   @Override
   public String titleA() {
      return "Craft-";
   }

   @Override
   public String titleB() {
      return "Flips";
   }

   @Override
   public String subtitle() {
      return Fmt.tr("Gewinn nach AH-Gebühren · Maus über eine Zeile zeigt die Zutaten", "Profit after AH fees · hover a row to see the ingredients");
   }

   @Override
   public List<Page.Chip> chips() {
      TablePage.Row best = null;

      for (TablePage.Row r : this.view) {
         if (best == null || r.keys[3] * r.keys[5] > best.keys[3] * best.keys[5]) {
            best = r;
         }
      }

      return List.of(
         new Page.Chip(Fmt.tr("Profitabel", "Profitable"), String.valueOf(this.view.size()), -1446409),
         new Page.Chip(
            Fmt.tr("Bester/Tag", "Best/day"),
            best == null ? "–" : Theme.fit(this.font, best.cells[0], 90) + " " + Fmt.signed(best.keys[3] * best.keys[5]),
            -13315175
         )
      );
   }

   @Override
   protected TablePage.Col[] cols() {
      return new TablePage.Col[]{
         new TablePage.Col("Item", 28, false),
         new TablePage.Col(Fmt.tr("Kosten", "Cost"), 10, true),
         new TablePage.Col(Fmt.tr("Verkauf", "Sale"), 10, true),
         new TablePage.Col(Fmt.tr("Gewinn", "Profit"), 11, true),
         new TablePage.Col("%", 9, true),
         new TablePage.Col(Fmt.tr("/Tag", "/day"), 7, true),
         new TablePage.Col(Fmt.tr("Benötigt", "Requires"), 16, false)
      };
   }

   @Override
   protected void controls(GuiGraphicsExtractor g, int cx, int cy, int mx, int my) {
      int a = this.seg(g, cx, cy, new String[]{Fmt.tr("Sofort", "Instant"), "Order"}, this.order ? 1 : 0, mx, my, i -> {
         this.order = i == 1;
         this.rebuild();
      });
      int b = this.seg(g, cx + a + 4, cy, new String[]{Fmt.tr("Alle", "All"), "1+", "5+", "20+"}, this.minIdx, mx, my, i -> {
         this.minIdx = i;
         this.rebuild();
      });
      String lbl = Fmt.tr("Ohne Anford.", "No req.");
      if (cx + a + b + 8 + this.font.width(lbl) + 28 <= this.x + this.w - 8) {
         this.toggle(g, cx + a + b + 8, cy, lbl, this.noReq, mx, my, () -> {
            this.noReq = !this.noReq;
            this.rebuild();
         });
      }
   }

   static double sellOf(Data.Craft c) {
      return c.median() > 0.0 ? Math.min(c.sell(), c.median()) : c.sell();
   }

   @Override
   protected void fill(List<TablePage.Row> out) {
      for (Data.Craft c : Data.crafts) {
         double cost = this.order ? c.orderCost() : c.cost();
         double sell = sellOf(c);
         if (cost > 0.0 && sell > 0.0) {
            double pr = sell - Data.ahFee(sell) - cost;
            double vol = Double.isNaN(c.volume()) ? 0.0 : c.volume();
            if (!(pr <= 0.0) && !(vol < MIN[this.minIdx]) && (!this.noReq || c.req().isEmpty())) {
               TablePage.Row r = new TablePage.Row(7);
               r.set(0, c.name(), Double.NaN, Theme.rarity(c.tier()));
               r.search = (c.name() + " " + c.id()).toLowerCase(Locale.ROOT);
               r.data = c;
               r.icon = c.id();
               r.set(1, Fmt.coins(cost), cost, -1446409)
                  .set(2, Fmt.coins(sell), sell, -10696449)
                  .set(3, Fmt.signed(pr), pr, -13315175)
                  .set(4, Fmt.pct(pr / cost * 100.0), pr / cost * 100.0, -13315175)
                  .set(5, Fmt.coins(vol), vol, -7892824)
                  .set(6, c.req().isEmpty() ? "–" : c.req(), Double.NaN, -10656384);
               out.add(r);
            }
         }
      }
   }

   @Override
   protected List<Component> tip(TablePage.Row r) {
      Data.Craft c = (Data.Craft)r.data;
      List<Component> l = new ArrayList<>();
      l.add(Component.literal(c.name()).withColor(r.colors[0]));
      l.add(Component.literal(Fmt.tr("§7Zutaten:", "§7Ingredients:")));

      for (Data.Ing i : c.ingredients()) {
         String src = "npc".equals(i.type()) ? "§aNPC" : ("craft".equals(i.type()) ? Fmt.tr("§6selbst craften", "§6craft it") : "§bBazaar/AH");
         String forge = i.forgeSec() > 0 ? " §6⏱ Forge " + Math.round(i.forgeSec() / 3600.0) + " h" : "";
         l.add(
            Component.literal(
               " §f" + i.count() + "× " + Data.name(i.id()) + " §8[" + src + "§8]" + forge + " §7" + Fmt.coins(this.order ? i.orderCost() : i.cost())
            )
         );
      }

      double sell = sellOf(c);
      double cost = this.order ? c.orderCost() : c.cost();
      l.add(
         Component.literal(
            Fmt.tr("§7Verkauf ", "§7Sale ")
               + Fmt.coins(sell)
               + Fmt.tr(" − Gebühren ", " − fees ")
               + Fmt.coins(Data.ahFee(sell))
               + Fmt.tr(" − Zutaten ", " − ingredients ")
               + Fmt.coins(cost)
               + " = §a"
               + Fmt.signed(sell - Data.ahFee(sell) - cost)
         )
      );
      l.add(Component.literal("§8Lowest BIN " + Fmt.coins(c.sell()) + " · Median " + Fmt.coins(c.median())));
      if (!c.req().isEmpty()) {
         l.add(Component.literal(Fmt.tr("§cBenötigt: ", "§cRequires: ") + c.req()));
      }

      l.add(Component.literal(Fmt.tr("§eKlick: Rezept im Spiel öffnen (/viewrecipe)", "§eClick: open recipe in game (/viewrecipe)")));
      return l;
   }

   @Override
   protected void clicked(TablePage.Row r, int button) {
      SkyNetClient.run("viewrecipe " + ((Data.Craft)r.data).id());
   }

   @Override
   protected String footer() {
      return Fmt.tr("Verkauf = kleinerer Wert aus Lowest BIN und Median", "Sale = lower of lowest BIN and median");
   }
}
