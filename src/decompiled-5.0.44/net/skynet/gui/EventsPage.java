package net.skynet.gui;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.skynet.Alerts;
import net.skynet.Data;
import net.skynet.Events;
import net.skynet.Fmt;
import net.skynet.Store;

public class EventsPage extends Page {
   private static final int[] LEADS = new int[]{1, 3, 5, 10, 15, 30};
   private static final int RH = 30;
   private double scroll = 0.0;
   private int listTop;
   private int listH;
   private int total;

   @Override
   public String eyebrow() {
      return Fmt.tr("SkyBlock-Kalender · ", "SkyBlock calendar · ") + Events.date(System.currentTimeMillis());
   }

   @Override
   public String titleA() {
      return "Events & ";
   }

   @Override
   public String titleB() {
      return "Mayor";
   }

   @Override
   public String title() {
      return "Events";
   }

   @Override
   public String subtitle() {
      return Fmt.tr(
         "Klick auf die Glocke stellt den Wecker: Chat-Nachricht + Ton vor dem Start", "Click the bell to set an alarm: chat message + sound before it starts"
      );
   }

   @Override
   public List<Page.Chip> chips() {
      return List.of(
         new Page.Chip("Mayor", Data.mayor == null ? "–" : Data.mayor, -18905),
         new Page.Chip(Fmt.tr("Wecker", "Alarms"), String.valueOf(Store.S.alarms.size()), -1446409)
      );
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      this.hits.clear();
      long now = System.currentTimeMillis();
      int leftW = Math.max(200, this.w * 2 / 5);
      int gap = 10;
      Theme.card(g, this.x, this.y, leftW, this.h);
      g.text(this.font, Fmt.tr("AKTUELLER MAYOR", "CURRENT MAYOR"), this.x + 10, this.y + 12, -10656384, false);
      Theme.big(g, this.font, Data.mayor == null ? "…" : Data.mayor, this.x + 10, this.y + 24, 1.5F, -18905);
      int py = this.y + 42;
      if (Data.minister != null) {
         g.text(this.font, "§7Minister: §e" + Data.minister, this.x + 10, py, -1446409, false);
         py += 14;
      }

      List<Data.Candidate> cands = Data.candidates;
      int elecH = cands.isEmpty() ? 26 : 26 + cands.size() * 17;
      int perkBottom = this.y + this.h - elecH - 6;

      for (Data.Perk p : Data.perks) {
         if (py > perkBottom - 12) {
            break;
         }

         g.text(this.font, Theme.fit(this.font, "§6◆ " + p.name(), leftW - 20), this.x + 10, py, -1446409, false);
         py += 11;
         List<FormattedCharSequence> ls = this.font.split(Component.literal("§7" + (p.desc() == null ? "" : p.desc())), leftW - 26);
         Iterator lead = ls.iterator();

         while (true) {
            if (lead.hasNext()) {
               FormattedCharSequence l = (FormattedCharSequence)lead.next();
               if (py <= perkBottom - 10) {
                  g.text(this.font, l, this.x + 16, py, -7892824, false);
                  py += 10;
                  continue;
               }
            }

            py += 4;
            break;
         }
      }

      this.election(g, this.x, this.y + this.h - elecH, leftW, elecH, cands, mx, my);
      int ex = this.x + leftW + gap;
      int ew = this.w - leftW - gap;
      Theme.card(g, ex, this.y, ew, this.h);
      int lx = ex + 10;
      String lead = Fmt.tr("Wecker ", "Alarm ") + Store.S.alarmLead + " min";
      int lw = this.font.width(lead) + 16;
      g.text(this.font, Theme.fit(this.font, Fmt.tr("NÄCHSTE EVENTS", "UPCOMING"), ew - lw - 28), ex + 10, this.y + 10, -10656384, false);
      this.pill(g, ex + ew - 10 - lw, this.y + 5, lead, false, mx, my, () -> {
         int ix = 0;

         while (ix < LEADS.length && LEADS[ix] != Store.S.alarmLead) {
            ix++;
         }

         Store.S.alarmLead = LEADS[(ix + 1) % LEADS.length];
         Store.save();
      });
      List<Events.Ev> evs = Events.list(now);
      this.listTop = this.y + 28;
      this.listH = this.y + this.h - 6 - this.listTop;
      this.total = evs.size() * 30;
      this.scroll = Math.max(0.0, Math.min(this.scroll, Math.max(0, this.total - this.listH)));
      g.enableScissor(ex + 1, this.listTop, ex + ew - 1, this.listTop + this.listH);

      for (int i = 0; i < evs.size(); i++) {
         Events.Ev e = evs.get(i);
         int ry = this.listTop + i * 30 - (int)this.scroll;
         if (ry > this.listTop + this.listH) {
            break;
         }

         int rw = ew - 20;
         boolean run = e.running(now);
         boolean al = Alerts.wants(e.key());
         boolean hov = over(mx, my, lx, ry, rw, 26) && my >= this.listTop && my < this.listTop + this.listH;
         Theme.box(g, lx, ry, rw, 26, hov ? -15393746 : Theme.alpha(-15393746, 153), run ? Theme.alpha(-13315175, 136) : -14735552);
         String cd = run ? Fmt.tr("LÄUFT · ", "LIVE · ") + Fmt.dur(e.end() - now) : "in " + Fmt.dur(e.start() - now);
         int nameW = rw - 46 - this.font.width(cd);
         g.text(this.font, Theme.fit(this.font, e.name(), nameW), lx + 8, ry + 4, run ? -13315175 : -1446409, false);
         g.text(this.font, Theme.fit(this.font, e.sub(), nameW), lx + 8, ry + 15, -10656384, false);
         g.text(this.font, cd, lx + rw - 36 - this.font.width(cd), ry + 9, run ? -13315175 : -11410, false);
         int bx = lx + rw - 28;
         int by = ry + 4;
         Theme.box(g, bx, by, 20, 18, al ? Theme.alpha(-18905, 64) : -15789022, al ? -18905 : -13945515);
         g.centeredText(this.font, al ? "●" : "○", bx + 10, by + 5, al ? -18905 : -10656384);
         if (my >= this.listTop && my < this.listTop + this.listH) {
            String k = e.key();
            this.hits.add(new Page.Hit(bx, by, 20, 18, () -> {
               if (!Store.S.alarms.remove(k)) {
                  Store.S.alarms.add(k);
               }

               Store.save();
            }));
         }
      }

      g.disableScissor();
   }

   private void election(GuiGraphicsExtractor g, int cx, int cy, int cw, int ch, List<Data.Candidate> cands, int mx, int my) {
      g.fill(cx + 8, cy, cx + cw - 8, cy + 1, -14735552);
      String head = cands.isEmpty()
         ? Fmt.tr("WAHL", "ELECTION")
         : Fmt.tr("AKTUELLE WAHL", "CURRENT ELECTION") + (Data.electionYear > 0 ? " · " + Fmt.tr("Jahr ", "Year ") + Data.electionYear : "");
      g.text(this.font, head, cx + 10, cy + 8, -10656384, false);
      if (cands.isEmpty()) {
         g.text(
            this.font, Fmt.tr("§7Gerade läuft keine Wahl.", "§7No election running right now."), cx + 10 + this.font.width(head) + 8, cy + 8, -7892824, false
         );
      } else {
         long total = 0L;

         for (Data.Candidate c : cands) {
            total += c.votes();
         }

         int ry = cy + 22;
         int nameW = 0;

         for (Data.Candidate c : cands) {
            nameW = Math.max(nameW, this.font.width(c.name()));
         }

         nameW = Math.min(nameW, cw / 3);
         int barX = cx + 10 + nameW + 8;
         int barW = cw - (barX - cx) - 52;
         long now = System.currentTimeMillis();

         for (int i = 0; i < cands.size(); i++) {
            Data.Candidate c = cands.get(i);
            double pct = total > 0L ? c.votes() * 100.0 / total : 0.0;
            boolean lead = i == 0 && total > 0L;
            int col = lead ? -18905 : -10696449;
            g.text(this.font, Theme.fit(this.font, c.name(), nameW), cx + 10, ry + 2, lead ? -11410 : -1446409, false);
            Theme.rrect(g, barX, ry + 2, barW, 8, 3, Theme.alpha(-14735552, 255));
            int fw = Math.max(3, (int)(barW * pct / 100.0));
            Theme.rrect(g, barX, ry + 2, fw, 8, 3, Theme.alpha(col, 255), Theme.alpha(Theme.mix(col, -16777216, 0.3F), 255));
            if (lead) {
               int sx = (int)(now / 6L % (fw + 30)) - 15;
               if (sx > 0 && sx < fw - 4) {
                  g.fill(barX + sx, ry + 3, barX + sx + 4, ry + 9, 1358954495);
               }
            }

            String p = String.format(Locale.ROOT, "%.1f%%", pct);
            g.text(this.font, p, cx + cw - 10 - this.font.width(p), ry + 2, lead ? -11410 : -7892824, false);
            if (over(mx, my, cx + 8, ry, cw - 16, 14)) {
               List<Component> tip = new ArrayList<>();
               tip.add(Component.literal("§6" + c.name() + " §7· §f" + String.format(Locale.ROOT, "%,d", c.votes()) + Fmt.tr(" Stimmen", " votes")));

               for (String pk : c.perks()) {
                  tip.add(Component.literal("§7◆ " + pk));
               }

               this.s.tooltip(g, tip, mx, my);
            }

            ry += 17;
         }
      }
   }

   @Override
   public boolean click(double mx, double my, int button) {
      return this.clickHits(mx, my);
   }

   @Override
   public boolean scroll(double mx, double my, double v) {
      this.scroll -= v * 30.0;
      return true;
   }
}
