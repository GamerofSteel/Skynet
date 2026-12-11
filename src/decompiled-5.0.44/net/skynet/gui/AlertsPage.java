package net.skynet.gui;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.skynet.Alerts;
import net.skynet.Data;
import net.skynet.Events;
import net.skynet.Fmt;
import net.skynet.Store;
import net.skynet.Store.PriceAlert;

public class AlertsPage extends Page {
   private static final int[] LEADS = new int[]{1, 3, 5, 10, 15, 30};
   private EditBox item;
   private EditBox price;
   private boolean above = false;
   private String msg = "";
   private double scrollL = 0.0;

   @Override
   public String eyebrow() {
      return Fmt.tr("Benachrichtigungen auf deinem Bildschirm", "Notifications on your screen");
   }

   @Override
   public String titleA() {
      return "Alerts";
   }

   @Override
   public String subtitle() {
      return Fmt.tr(
         "Vor einem Event/Firesale oder bei einem Zielpreis erscheint oben ein Hinweis – mit Ton und Chat-Nachricht",
         "Before an event/firesale or at a target price a banner appears at the top – with sound and chat message"
      );
   }

   @Override
   public List<Page.Chip> chips() {
      long n = Store.S.priceAlerts.stream().filter(a -> a.active).count();
      return List.of(
         new Page.Chip("Events", String.valueOf(Store.S.alarms.size()), -1446409), new Page.Chip(Fmt.tr("Preis", "Price"), String.valueOf(n), -18905)
      );
   }

   private int leftW() {
      return Math.max(260, (this.w - 10) / 2);
   }

   @Override
   protected void init() {
      int rx = this.x + this.leftW() + 10;
      this.item = this.field(rx + 10, this.y + 30, this.w - this.leftW() - 10 - 20, Fmt.tr("Item, z. B. Hyperion", "Item, e.g. Hyperion"), "", null);
      this.price = this.field(rx + 10, this.y + 54, 110, Fmt.tr("Preis, z. B. 900m", "Price, e.g. 900m"), "", null);
   }

   private void addAlert() {
      String id = Data.findId(this.item.getValue());
      double p = Fmt.parseCoins(this.price.getValue());
      if (id == null) {
         this.msg = Fmt.tr("§cItem nicht gefunden", "§cItem not found");
      } else if (!(p > 0.0)) {
         this.msg = Fmt.tr("§cPreis fehlt", "§cPrice missing");
      } else {
         Store.S.priceAlerts.add(new PriceAlert(id, this.above, p));
         Store.save();
         this.msg = "§a✔ " + Data.name(id) + (this.above ? Fmt.tr(" über ", " above ") : Fmt.tr(" unter ", " below ")) + Fmt.coins(p);
         this.item.setValue("");
         this.price.setValue("");
      }
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      this.hits.clear();
      long now = System.currentTimeMillis();
      int lw = this.leftW();
      Theme.card(g, this.x, this.y, lw, this.h);
      g.text(this.font, Fmt.tr("EVENT- & FIRESALE-ALERTS", "EVENT & FIRESALE ALERTS"), this.x + 10, this.y + 12, -10656384, false);
      boolean all = Store.S.alarms.contains("firesale:*");
      int ty = this.y + 28;
      this.toggle(g, this.x + 10, ty, Fmt.tr("Alle Firesales", "All firesales"), all, mx, my, () -> {
         if (!Store.S.alarms.remove("firesale:*")) {
            Store.S.alarms.add("firesale:*");
         }

         Store.save();
      });
      int li = 0;

      while (li < LEADS.length && LEADS[li] != Store.S.alarmLead) {
         li++;
      }

      String[] opts = new String[LEADS.length];

      for (int i = 0; i < LEADS.length; i++) {
         opts[i] = LEADS[i] + "m";
      }

      int segW = 4;

      for (String o : opts) {
         segW += this.font.width(o) + 16;
      }

      this.seg(g, this.x + lw - 10 - segW, ty, opts, li, mx, my, ix -> {
         Store.S.alarmLead = LEADS[ix];
         Store.save();
      });
      ty += 26;
      Data.FireSale next = null;

      for (Data.FireSale f : Data.firesales) {
         if (f.end() > now && (next == null || f.start() < next.start())) {
            next = f;
         }
      }

      Theme.box(g, this.x + 10, ty, lw - 20, 34, -15393746, Theme.alpha(-18905, 153));
      g.fill(this.x + 11, ty + 2, this.x + 13, ty + 32, -18905);
      if (next != null) {
         Icons.draw(g, next.id(), this.x + 18, ty + 9, -18905);
         boolean run = now >= next.start();
         g.text(
            this.font,
            Theme.fit(this.font, Fmt.tr("Nächster Firesale: ", "Next firesale: ") + Data.name(next.id()), lw - 60),
            this.x + 40,
            ty + 7,
            -11410,
            false
         );
         g.text(
            this.font,
            (run ? Fmt.tr("läuft · noch ", "live · ") + Fmt.dur(next.end() - now) : Fmt.tr("startet in ", "starts in ") + Fmt.dur(next.start() - now))
               + " · "
               + next.amount()
               + Fmt.tr(" Stück · ", " units · ")
               + next.price()
               + " Gems",
            this.x + 40,
            ty + 19,
            -7892824,
            false
         );
      } else {
         g.text(this.font, Fmt.tr("Gerade ist kein Firesale angekündigt.", "No firesale announced right now."), this.x + 18, ty + 13, -7892824, false);
      }

      int listTop = ty + 42;
      int listH = this.y + this.h - 8 - listTop;
      int RH = 22;
      List<Events.Ev> evs = Events.list(now);
      this.scrollL = Math.max(0.0, Math.min(this.scrollL, Math.max(0, evs.size() * RH - listH)));
      g.enableScissor(this.x + 1, listTop, this.x + lw - 1, listTop + listH);

      for (int i = 0; i < evs.size(); i++) {
         Events.Ev e = evs.get(i);
         int ry = listTop + i * RH - (int)this.scrollL;
         if (ry > listTop + listH) {
            break;
         }

         boolean on = Alerts.wants(e.key());
         boolean run = e.running(now);
         boolean hov = over(mx, my, this.x + 10, ry, lw - 20, RH - 3) && my >= listTop && my < listTop + listH;
         Theme.box(g, this.x + 10, ry, lw - 20, RH - 3, hov ? -15393746 : Theme.alpha(-15393746, 128), on ? Theme.alpha(-18905, 153) : -14735552);
         String cd = run ? Fmt.tr("läuft", "live") : "in " + Fmt.dur(e.start() - now);
         g.text(
            this.font,
            Theme.fit(this.font, e.name(), lw - 80 - this.font.width(cd)),
            this.x + 18,
            ry + 6,
            e.key().startsWith("firesale:") ? -11410 : -1446409,
            false
         );
         g.text(this.font, cd, this.x + lw - 44 - this.font.width(cd), ry + 6, run ? -13315175 : -7892824, false);
         g.centeredText(this.font, on ? "●" : "○", this.x + lw - 26, ry + 6, on ? -18905 : -10656384);
         if (my >= listTop && my < listTop + listH) {
            String k = e.key();
            this.hits.add(new Page.Hit(this.x + 10, ry, lw - 20, RH - 3, () -> {
               if (!Store.S.alarms.remove(k)) {
                  Store.S.alarms.add(k);
               }

               Store.save();
            }));
         }
      }

      g.disableScissor();
      int rx = this.x + lw + 10;
      int rw = this.w - lw - 10;
      Theme.card(g, rx, this.y, rw, this.h);
      g.fill(rx + 1, this.y + 1, rx + rw - 1, this.y + 3, -10696449);
      g.text(this.font, Fmt.tr("PREIS-ALERTS", "PRICE ALERTS"), rx + 10, this.y + 12, -10656384, false);
      this.drawField(g, this.item, "⌕");
      this.drawField(g, this.price, "¢");
      int px = rx + 10 + 110 + 6;
      px += this.seg(
            g, px, this.y + 54, new String[]{Fmt.tr("Unter", "Below"), Fmt.tr("Über", "Above")}, this.above ? 1 : 0, mx, my, ix -> this.above = ix == 1
         )
         + 6;
      this.pill(g, px, this.y + 54, Fmt.tr("+ Alert", "+ Alert"), true, mx, my, this::addAlert);
      if (!this.msg.isEmpty()) {
         g.text(this.font, Theme.fit(this.font, this.msg, rw - 20), rx + 10, this.y + 78, -1446409, false);
      }

      int ay = this.y + 94;
      if (Store.S.priceAlerts.isEmpty()) {
         g.text(
            this.font,
            Fmt.tr("§7Noch keine Preis-Alerts. Beispiel: Hyperion · Unter · 900m", "§7No price alerts yet. Example: Hyperion · Below · 900m"),
            rx + 10,
            ay + 4,
            -7892824,
            false
         );
      }

      for (int i = 0; i < Store.S.priceAlerts.size(); i++) {
         PriceAlert a = Store.S.priceAlerts.get(i);
         if (ay + 26 > this.y + this.h - 6) {
            break;
         }

         double cur = Alerts.currentPrice(a.id);
         Theme.box(g, rx + 10, ay, rw - 20, 24, Theme.alpha(-15393746, 153), a.active ? -13945515 : Theme.alpha(-13315175, 136));
         Icons.draw(g, a.id, rx + 16, ay + 4, -7892824);
         String cond = (a.above ? Fmt.tr("über ", "above ") : Fmt.tr("unter ", "below ")) + Fmt.coins(a.price);
         g.text(this.font, Theme.fit(this.font, Data.name(a.id), rw - 190), rx + 38, ay + 4, Theme.rarity(Data.tier(a.id)), false);
         g.text(this.font, cond + " · " + Fmt.tr("jetzt ", "now ") + Fmt.coins(cur), rx + 38, ay + 14, -7892824, false);
         String st = a.active ? Fmt.tr("aktiv", "active") : Fmt.tr("✔ ausgelöst", "✔ triggered");
         int bx = rx + rw - 10 - 18;
         int idx = i;
         this.pill(g, bx - 4, ay + 3, "✕", false, mx, my, () -> {
            Store.S.priceAlerts.remove(idx);
            Store.save();
         });
         if (!a.active) {
            this.pill(g, bx - 30, ay + 3, "↺", false, mx, my, () -> {
               a.active = true;
               Store.save();
            });
         }

         g.text(this.font, st, bx - (a.active ? 8 : 34) - this.font.width(st), ay + 8, a.active ? -11410 : -13315175, false);
         ay += 28;
      }
   }

   @Override
   public boolean click(double mx, double my, int button) {
      return this.clickHits(mx, my);
   }

   @Override
   public boolean scroll(double mx, double my, double v) {
      if (mx < this.x + this.leftW()) {
         this.scrollL -= v * 22.0;
      }

      return true;
   }
}
