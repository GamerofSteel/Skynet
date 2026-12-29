package net.skynet.gui;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.skynet.Data;
import net.skynet.FindNav;
import net.skynet.Fmt;
import net.skynet.Profiles;
import net.skynet.SkyNetClient;

public class MoneyPage extends TablePage {
   private long scanAt = 0L;
   private double total = 0.0;
   private final Map<String, Set<String>> places = new HashMap<>();
   private final Map<String, String> rowId = new HashMap<>();
   private final Map<String, Profiles.PItem> first = new HashMap<>();
   private List<Profiles.Cont> conts = List.of();

   public MoneyPage() {
      this.sortCol = 5;
   }

   @Override
   public String eyebrow() {
      return Fmt.tr("Ender Chest · Backpacks · Tresor", "Ender chest · backpacks · vault");
   }

   @Override
   public String titleA() {
      return Fmt.tr("Verstecktes ", "Hidden ");
   }

   @Override
   public String titleB() {
      return Fmt.tr("Geld", "Money");
   }

   @Override
   public String title() {
      return Fmt.tr("Verstecktes Geld", "Hidden money");
   }

   @Override
   public String subtitle() {
      return Fmt.tr(
         "Was deine Items gerade wert sind · Klick öffnet Bazaar bzw. Auktionssuche",
         "What your items are worth right now · click opens bazaar or auction search"
      );
   }

   @Override
   public List<Page.Chip> chips() {
      return List.of(
         new Page.Chip(Fmt.tr("Gesamt", "Total"), Fmt.coins(this.total), -18905), new Page.Chip("Items", String.valueOf(this.view.size()), -1446409)
      );
   }

   @Override
   protected TablePage.Col[] cols() {
      return new TablePage.Col[]{
         new TablePage.Col("Item", 32, false),
         new TablePage.Col(Fmt.tr("Anz.", "Qty"), 7, true),
         new TablePage.Col("Bazaar", 11, true),
         new TablePage.Col("Lowest BIN", 11, true),
         new TablePage.Col("NPC", 10, true),
         new TablePage.Col(Fmt.tr("Bester Wert", "Best value"), 13, true),
         new TablePage.Col(Fmt.tr("Wo verkaufen", "Where to sell"), 12, false)
      };
   }

   @Override
   protected void init() {
      super.init();
      if (Minecraft.getInstance().player != null) {
         Profiles.loadMine(false);
      }
   }

   @Override
   protected void controls(GuiGraphicsExtractor g, int cx, int cy, int mx, int my) {
      String l = Profiles.mineLabel();
      this.pill(g, this.x + this.w - 8 - this.font.width(l) - 16, cy, l, false, mx, my, () -> Profiles.loadMine(true));
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      if (System.currentTimeMillis() - this.scanAt > 2000L) {
         this.scanAt = System.currentTimeMillis();
         this.rebuild();
      }

      super.render(g, mx, my);
   }

   @Override
   protected void fill(List<TablePage.Row> out) {
      Minecraft mc = Minecraft.getInstance();
      this.total = 0.0;
      if (mc.player != null) {
         Profiles.Prof me = Profiles.mine;
         if (me != null) {
            Set<String> known = new HashSet<>();
            Inventory inv = mc.player.getInventory();

            for (int i = 0; i < inv.getContainerSize(); i++) {
               String id = SkyNetClient.skyblockId(inv.getItem(i));
               if (id != null) {
                  known.add(id);
               }
            }

            Map<String, Integer> counts = new LinkedHashMap<>();
            Map<String, Double> mod = new HashMap<>();
            this.places.clear();
            this.first.clear();
            this.conts = me.containers();

            for (Profiles.PItem it : me.items()) {
               String c = it.cont();
               boolean store = c.startsWith("ec") || c.startsWith("bp:") || c.equals("vault");
               if (!store) {
                  known.add(it.id());
               } else {
                  counts.merge(it.id(), it.count(), Integer::sum);
                  double u = it.unit();
                  if (u > 0.0) {
                     mod.merge(it.id(), u * it.count(), Double::sum);
                  }

                  this.places.computeIfAbsent(it.id(), k -> new LinkedHashSet<>()).add(it.where().replaceAll(" · Slot.*", ""));
                  this.first.putIfAbsent(it.id(), it);
               }
            }

            counts.keySet().removeIf(known::contains);

            for (Entry<String, Integer> en : counts.entrySet()) {
               String id = en.getKey();
               int n = en.getValue();
               Data.Bz b = Data.bazaar.get(id);
               Double lb = Data.lbin.get(id);
               double bz = b == null ? Double.NaN : b.sell();
               double l = lb == null ? Double.NaN : lb;
               double npc = Data.npc(id);
               double best = Double.NaN;
               String where = "–";
               if (bz > 0.0) {
                  best = bz * 0.9875;
                  where = "Bazaar";
               }

               if (l > 0.0 && (Double.isNaN(best) || l - Data.ahFee(l) > best)) {
                  best = l - Data.ahFee(l);
                  where = Fmt.tr("Auktionshaus", "Auction house");
               }

               if (npc > 0.0 && (Double.isNaN(best) || npc > best)) {
                  best = npc;
                  where = "NPC";
               }

               double m = mod.getOrDefault(id, 0.0) / n;
               if (m > (Double.isNaN(best) ? 0.0 : best) * 1.05) {
                  best = m;
                  if ("–".equals(where)) {
                     where = Fmt.tr("Auktionshaus", "Auction house");
                  }
               }

               if (best > 0.0) {
                  this.total += best * n;
                  TablePage.Row r = itemRow(7, id);
                  r.set(1, String.valueOf(n), n, -1446409)
                     .set(2, bz > 0.0 ? Fmt.coins(bz) : "–", bz > 0.0 ? bz : Double.NaN, -1446409)
                     .set(3, l > 0.0 ? Fmt.coins(l) : "–", l > 0.0 ? l : Double.NaN, -11410)
                     .set(4, npc > 0.0 ? Fmt.coins(npc) : "–", npc > 0.0 ? npc : Double.NaN, -7892824)
                     .set(5, Fmt.coins(best * n), best * n, -13315175)
                     .set(6, where, Double.NaN, "NPC".equals(where) ? -13315175 : ("Bazaar".equals(where) ? -10696449 : -18905));
                  this.rowId.put(r.cells[0], id);
                  out.add(r);
               }
            }
         }
      }
   }

   @Override
   protected List<Component> tip(TablePage.Row r) {
      Set<String> pl = this.places.get(this.rowId.get(r.cells[0]));
      return List.of(
         Component.literal(r.cells[0]).withColor(r.colors[0]),
         Component.literal(Fmt.tr("§7Liegt in: §f", "§7Stored in: §f") + (pl == null ? "–" : String.join(", ", pl))),
         Component.literal(Fmt.tr("§7Bester Erlös (nach Steuer/Gebühren): §a", "§7Best proceeds (after tax/fees): §a") + r.cells[5]),
         Component.literal(
            Fmt.tr("§eLinksklick: zum Item springen (Lager öffnet sich, Slot leuchtet)", "§eLeft-click: jump to the item (storage opens, slot glows)")
         ),
         Component.literal(
            "Bazaar".equals(r.cells[6])
               ? Fmt.tr("§eRechtsklick: im Bazaar öffnen", "§eRight-click: open in bazaar")
               : Fmt.tr("§eRechtsklick: Auktionssuche öffnen", "§eRight-click: open auction search")
         )
      );
   }

   @Override
   protected void clicked(TablePage.Row r, int button) {
      Profiles.PItem it = this.first.get(this.rowId.get(r.cells[0]));
      if (button == 0 && it != null) {
         Profiles.Cont c = this.conts.stream().filter(x -> x.key().equals(it.cont())).findFirst().orElse(null);
         FindNav.go(it, c);
      } else {
         SkyNetClient.run(("Bazaar".equals(r.cells[6]) ? "bz " : "ahs ") + Fmt.stripColor(r.cells[0]));
      }
   }

   @Override
   protected String emptyText() {
      if (Profiles.mine == null) {
         return Profiles.mineStatus.isEmpty() ? Fmt.tr("Lade deine Lager…", "Loading your storage…") : Profiles.mineStatus;
      } else {
         return Fmt.tr("Nichts Verstecktes in Ender Chest, Backpacks oder Tresor gefunden.", "Nothing hidden found in ender chest, backpacks or vault.");
      }
   }
}
