package net.skynet.gui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.PfPrices;
import net.skynet.SkinMarket;
import net.skynet.SkyNetClient;
import net.skynet.Store;

public class SkinMarketPage extends Page {
   private static int win = 1;
   private static boolean up = true;
   private static final String[] WIN = new String[]{"24 h", "7 T", "30 T"};
   private String hoverId;
   private int lastButton = 0;

   @Override
   public String eyebrow() {
      return Fmt.tr("Alle Skins · ", "All skins · ")
         + new String[]{Fmt.tr("letzte 24 Stunden", "last 24 hours"), Fmt.tr("letzte 7 Tage", "last 7 days"), Fmt.tr("letzte 30 Tage", "last 30 days")}[win];
   }

   @Override
   public String titleA() {
      return "Top-";
   }

   @Override
   public String titleB() {
      return "Mover";
   }

   @Override
   public String subtitle() {
      if (SkinMarket.running()) {
         return Fmt.tr("Lade Skins… ", "Loading skins… ") + SkinMarket.progress + " / " + SkinMarket.total;
      }

      int n = SkinMarket.DATA.size();
      return n == 0
         ? (Data.lbin.isEmpty() ? Fmt.tr("Warte auf Marktdaten…", "Waiting for market data…") : Fmt.tr("Keine Skins zum Analysieren.", "No skins to analyse."))
         : n
            + Fmt.tr(
               " Skins mit Preisverlauf · Klick öffnet die Auktionssuche, Rechtsklick → Portfolio",
               " skins with price history · click opens auction search, right-click → portfolio"
            );
   }

   @Override
   public List<Page.Chip> chips() {
      List<SkinMarket.M> l = this.valid();
      long ups = l.stream().filter(m -> m.ch()[win] > 0.0).count();
      return List.of(
         new Page.Chip("Skins", String.valueOf(l.size()), -1446409),
         new Page.Chip("▲", String.valueOf(ups), -13315175),
         new Page.Chip("▼", String.valueOf(l.size() - ups), -303249)
      );
   }

   @Override
   protected void init() {
      SkinMarket.refresh(false);
   }

   private List<SkinMarket.M> valid() {
      List<SkinMarket.M> l = new ArrayList<>();

      for (SkinMarket.M m : SkinMarket.DATA.values()) {
         if (!Double.isNaN(m.ch()[win])) {
            l.add(m);
         }
      }

      return l;
   }

   private static double abs(SkinMarket.M m, int w) {
      double p = m.ch()[w];
      return m.price() - m.price() / (1.0 + p / 100.0);
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      this.hits.clear();
      this.hoverId = null;
      int sx = this.x;
      sx += this.seg(g, sx, this.y, WIN, win, mx, my, i -> win = i) + 8;
      sx += this.seg(
            g, sx, this.y, new String[]{"▲ " + Fmt.tr("Gewinner", "Gainers"), "▼ " + Fmt.tr("Verlierer", "Losers")}, up ? 0 : 1, mx, my, i -> up = i == 0
         )
         + 8;
      this.pill(g, sx, this.y, "↻ " + Fmt.tr("Neu laden", "Reload"), false, mx, my, () -> SkinMarket.refresh(true));
      if (SkinMarket.running() && SkinMarket.total > 0) {
         g.fill(this.x, this.y + 22, this.x + this.w, this.y + 24, -14735552);
         Theme.hgrad(g, this.x, this.y + 22, (int)((double)(this.w * SkinMarket.progress) / SkinMarket.total), 2, -18905, -10696449);
      }

      List<SkinMarket.M> l = this.valid();
      int cy = this.y + 30;
      int cw = (this.w - 10) / 2;
      int ch = Math.min(150, Math.max(90, (this.h - 40) / 2));
      int sign = up ? 1 : -1;
      List<SkinMarket.M> byAbs = new ArrayList<>(l);
      List<SkinMarket.M> byPct = new ArrayList<>(l);
      byAbs.removeIf(mxx -> sign * mxx.ch()[win] <= 0.0);
      byPct.removeIf(mxx -> sign * mxx.ch()[win] <= 0.0);
      byAbs.sort(Comparator.comparingDouble(mxx -> -sign * abs(mxx, win)));
      byPct.sort(Comparator.comparingDouble(mxx -> -sign * mxx.ch()[win]));
      this.movers(
         g,
         this.x,
         cy,
         cw,
         ch,
         up ? "▲" : "▼",
         up ? Fmt.tr("Größter Wertzuwachs", "Biggest value gain") : Fmt.tr("Größter Wertverlust", "Biggest value loss"),
         Fmt.tr("Coins pro Stück", "Coins per unit"),
         byAbs,
         true,
         mx,
         my
      );
      this.movers(
         g,
         this.x + cw + 10,
         cy,
         cw,
         ch,
         "%",
         up ? Fmt.tr("Stärkster Anstieg", "Strongest rise") : Fmt.tr("Stärkster Fall", "Strongest drop"),
         Fmt.tr("in Prozent", "in percent"),
         byPct,
         false,
         mx,
         my
      );
      int hy = cy + ch + 10;
      int hh = this.y + this.h - hy;
      if (hh >= 60) {
         this.heat(g, this.x, hy, this.w, hh, l, mx, my);
      }

      if (this.hoverId != null) {
         SkinMarket.M m = SkinMarket.DATA.get(this.hoverId);
         List<Component> tip = new ArrayList<>();
         tip.add(
            Component.literal(Data.name(this.hoverId))
               .withColor(Theme.rarity(Data.items.containsKey(this.hoverId) ? Data.items.get(this.hoverId).tier() : null))
         );
         if (m != null) {
            tip.add(
               Component.literal(
                  Fmt.tr("§7Ø-Preis: §f", "§7Avg price: §f")
                     + Fmt.coins(m.price())
                     + Fmt.tr("  §7Lowest BIN: §6", "  §7Lowest BIN: §6")
                     + Fmt.coins(Data.lbin.getOrDefault(this.hoverId, Double.NaN))
               )
            );
            tip.add(
               Component.literal(
                  "§724 h "
                     + col(m.ch()[0])
                     + Fmt.pct(m.ch()[0])
                     + "  §77 T "
                     + col(m.ch()[1])
                     + Fmt.pct(m.ch()[1])
                     + "  §730 T "
                     + col(m.ch()[2])
                     + Fmt.pct(m.ch()[2])
               )
            );
            tip.add(Component.literal(Fmt.tr("§7Verkäufe 7 T: §f", "§7Sales 7 d: §f") + Fmt.num(m.vol())));
         }

         tip.add(Component.literal(Fmt.tr("§eKlick: Auktionssuche · Rechtsklick: zum Portfolio", "§eClick: auction search · right-click: to portfolio")));
         this.s.tooltip(g, tip, mx, my);
      }
   }

   private static String col(double v) {
      return Double.isNaN(v) ? "§8" : (v >= 0.0 ? "§a" : "§c");
   }

   private void movers(
      GuiGraphicsExtractor g, int cx, int cy, int cw, int ch, String icon, String title, String unit, List<SkinMarket.M> list, boolean coins, int mx, int my
   ) {
      Theme.card(g, cx, cy, cw, ch);
      int colr = up ? -13315175 : -303249;
      Theme.cardHead(g, this.font, cx + 10, cy + 9, icon, colr, title);
      g.text(this.font, unit, cx + cw - 10 - this.font.width(unit), cy + 12, -10656384, false);
      int ry = cy + 30;
      int n = Math.max(0, (ch - 36) / 18);
      if (list.isEmpty()) {
         String e = SkinMarket.running()
            ? Fmt.tr("Wird geladen…", "Loading…")
            : (
               up
                  ? Fmt.tr("Kein Skin ist in diesem Zeitraum gestiegen.", "No skin rose in this period.")
                  : Fmt.tr("Kein Skin ist in diesem Zeitraum gefallen.", "No skin fell in this period.")
            );
         g.text(this.font, Theme.fit(this.font, e, cw - 20), cx + 10, ry + 4, -7892824, false);
      } else {
         for (int i = 0; i < Math.min(n, list.size()); i++) {
            SkinMarket.M m = list.get(i);
            boolean hov = over(mx, my, cx + 4, ry - 1, cw - 8, 18);
            if (hov) {
               Theme.round(g, cx + 4, ry - 1, cw - 8, 18, 268435455);
               this.hoverId = m.id();
            }

            g.text(this.font, String.valueOf(i + 1), cx + 10, ry + 4, -10656384, false);
            Icons.draw(g, m.id(), cx + 22, ry, -7892824);
            String val = coins ? Fmt.signed(abs(m, win)) : Fmt.pct(m.ch()[win]);
            int vw = this.font.width(val);
            String pr = Fmt.coins(m.price());
            int pw = this.font.width(pr);
            g.text(this.font, Theme.fit(this.font, Data.name(m.id()), cw - 60 - vw - pw - 12), cx + 42, ry + 4, -1446409, false);
            g.text(this.font, pr, cx + cw - 14 - vw - 8 - pw, ry + 4, -7892824, false);
            Theme.pill(g, cx + cw - 16 - vw - 4, ry + 1, vw + 8, 14, Theme.alpha(colr, 31), Theme.alpha(colr, 31));
            g.text(this.font, val, cx + cw - 12 - vw - 4, ry + 4, colr, false);
            String id = m.id();
            this.hits.add(new Page.Hit(cx + 4, ry - 1, cw - 8, 18, () -> this.open(id)));
            ry += 18;
         }
      }
   }

   private void heat(GuiGraphicsExtractor g, int cx, int cy, int cw, int ch, List<SkinMarket.M> l, int mx, int my) {
      Theme.card(g, cx, cy, cw, ch);
      Theme.cardHead(g, this.font, cx + 10, cy + 9, "▦", -10696449, Fmt.tr("Markt-Heatmap", "Market heatmap"));
      List<SkinMarket.M> act = new ArrayList<>(l);
      act.removeIf(mxx -> mxx.vol() <= 0.0);
      act.sort(Comparator.comparingDouble(mxx -> -mxx.vol()));
      String info = WIN[win] + " · " + act.size() + Fmt.tr(" Skins mit Handel · grün gestiegen, rot gefallen", " skins with trades · green rose, red fell");
      g.text(this.font, Theme.fit(this.font, info, cw - 160), cx + cw - 10 - Math.min(this.font.width(info), cw - 160), cy + 12, -10656384, false);
      int ts = 24;
      int gap = 3;
      int cols = Math.max(1, (cw - 20 + gap) / (ts + gap));
      int rows = Math.max(0, (ch - 36 + gap) / (ts + gap));
      if (act.isEmpty()) {
         g.text(this.font, Fmt.tr("Keine Handelsdaten in diesem Zeitraum.", "No trading data in this period."), cx + 10, cy + 34, -7892824, false);
      } else {
         for (int i = 0; i < Math.min(act.size(), cols * rows); i++) {
            SkinMarket.M m = act.get(i);
            int tx = cx + 10 + i % cols * (ts + gap);
            int ty = cy + 30 + i / cols * (ts + gap);
            double p = m.ch()[win];
            float k = (float)Math.min(1.0, Math.abs(p) / 25.0);
            int base = p >= 0.0 ? -13315175 : -303249;
            int bg = Theme.mix(-15393746, Theme.mix(-16777216, base, 0.45F), 0.25F + 0.75F * k);
            boolean hov = over(mx, my, tx, ty, ts, ts);
            Theme.box(g, tx, ty, ts, ts, bg, hov ? -1446409 : Theme.alpha(base, 85));
            Icons.draw(g, m.id(), tx + 4, ty + 4, -7892824);
            if (hov) {
               this.hoverId = m.id();
            }

            String id = m.id();
            this.hits.add(new Page.Hit(tx, ty, ts, ts, () -> this.open(id)));
         }
      }
   }

   private void open(String id) {
      if (this.lastButton == 1) {
         Store.addToPortfolio(id, 1);
         PfPrices.refresh(false);
         SkyNetClient.msg("§a+1 " + Data.name(id) + Fmt.tr(" im Portfolio", " in your portfolio"));
      } else {
         SkyNetClient.run("ahs " + Data.name(id));
      }
   }

   @Override
   public boolean click(double mx, double my, int button) {
      this.lastButton = button;
      return this.clickHits(mx, my);
   }
}
