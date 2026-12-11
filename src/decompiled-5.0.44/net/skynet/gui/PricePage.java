package net.skynet.gui;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.PfPrices;
import net.skynet.SkyNetClient;
import net.skynet.Store;

public class PricePage extends TablePage {
   public PricePage() {
      this.sortCol = 1;
   }

   @Override
   public String eyebrow() {
      return Fmt.tr("Auktionshaus · Bazaar · NPC", "Auction house · bazaar · NPC");
   }

   @Override
   public String titleA() {
      return Fmt.tr("Preis-", "Price ");
   }

   @Override
   public String titleB() {
      return "Check";
   }

   @Override
   public String subtitle() {
      return Fmt.tr(
         "Alle Items auf einen Blick · Linksklick öffnet Bazaar/AH, Rechtsklick → Portfolio",
         "Every item at a glance · left-click opens bazaar/AH, right-click → portfolio"
      );
   }

   @Override
   public List<Page.Chip> chips() {
      return List.of(
         new Page.Chip("Items", String.valueOf(this.view.size()), -1446409),
         new Page.Chip("Lowest BIN", String.valueOf(Data.lbin.size()), -11410),
         new Page.Chip("Bazaar", String.valueOf(Data.bazaar.size()), -10696449)
      );
   }

   @Override
   protected int searchWidth() {
      return Math.min(260, this.w / 2);
   }

   @Override
   protected TablePage.Col[] cols() {
      return new TablePage.Col[]{
         new TablePage.Col("Item", 32, false),
         new TablePage.Col("Lowest BIN", 12, true),
         new TablePage.Col(Fmt.tr("Bazaar Kauf", "Bazaar buy"), 12, true),
         new TablePage.Col(Fmt.tr("Bazaar Verkauf", "Bazaar sell"), 12, true),
         new TablePage.Col("NPC", 10, true)
      };
   }

   @Override
   protected void fill(List<TablePage.Row> out) {
      Set<String> ids = new HashSet<>(Data.items.keySet());
      ids.addAll(Data.bazaar.keySet());
      ids.addAll(Data.lbin.keySet());

      for (String id : ids) {
         Double lb = Data.lbin.get(id);
         Data.Bz b = Data.bazaar.get(id);
         double npc = Data.npc(id);
         double l = lb == null ? Double.NaN : lb;
         double bb = b == null ? Double.NaN : b.buy();
         double bs = b == null ? Double.NaN : b.sell();
         if (l > 0.0 || bb > 0.0 || npc > 0.0) {
            TablePage.Row r = itemRow(5, id);
            r.set(1, l > 0.0 ? Fmt.coins(l) : "–", l > 0.0 ? l : Double.NaN, -11410)
               .set(2, bb > 0.0 ? Fmt.coins(bb) : "–", bb > 0.0 ? bb : Double.NaN, -1446409)
               .set(3, bs > 0.0 ? Fmt.coins(bs) : "–", bs > 0.0 ? bs : Double.NaN, -10696449)
               .set(4, npc > 0.0 ? Fmt.coins(npc) : "–", npc > 0.0 ? npc : Double.NaN, -7892824);
            out.add(r);
         }
      }
   }

   @Override
   protected List<Component> tip(TablePage.Row r) {
      boolean bz = Data.bazaar.containsKey((String)r.data);
      return List.of(
         Component.literal(r.cells[0]).withColor(r.colors[0]),
         Component.literal("§8" + r.data),
         Component.literal(
            bz
               ? Fmt.tr("§eLinksklick: im Bazaar öffnen", "§eLeft-click: open in bazaar")
               : Fmt.tr("§eLinksklick: Auktionssuche öffnen", "§eLeft-click: open auction search")
         ),
         Component.literal(Fmt.tr("§eRechtsklick: zum Portfolio hinzufügen", "§eRight-click: add to portfolio"))
      );
   }

   @Override
   protected void clicked(TablePage.Row r, int button) {
      String id = (String)r.data;
      if (button == 1) {
         Store.addToPortfolio(id, 1);
         PfPrices.refresh(false);
         SkyNetClient.msg("§a+1 " + r.cells[0] + Fmt.tr(" im Portfolio", " in your portfolio"));
      } else {
         SkyNetClient.run((Data.bazaar.containsKey(id) ? "bz " : "ahs ") + r.cells[0]);
      }
   }
}
