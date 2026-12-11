package net.skynet.gui;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.skynet.Fmt;
import net.skynet.PfPrices;
import net.skynet.Profiles;
import net.skynet.Store;
import net.skynet.Store.Pos;
import net.skynet.Store.Snap;

public class ProgressPage extends Page {
   private static final long AUTO = 21600000L;
   private static final long DAY = 86400000L;
   private static int metric = 0;
   private static int range = 1;
   private static boolean wantSnap = false;
   private static long wantAt = 0L;
   private EditBox gName;
   private EditBox gCoins;
   private String msg = "";

   private static String[] metrics() {
      return new String[]{"Coins", Fmt.tr("Item-Wert", "Item value"), "Portfolio", Fmt.tr("Skill-Ø", "Skill avg"), "SB-Level", "Catacombs"};
   }

   private static double val(Snap s, int m) {
      return switch (m) {
         case 0 -> s.coins;
         case 1 -> s.items;
         case 2 -> s.portfolio;
         case 3 -> s.skillAvg;
         case 4 -> s.sbLevel;
         default -> s.cata;
      };
   }

   private static boolean coinMetric(int m) {
      return m <= 2;
   }

   private static String fmt(double v, int m) {
      return coinMetric(m) ? Fmt.coins(v) : String.format(Locale.ROOT, "%.2f", v);
   }

   @Override
   public String eyebrow() {
      return Fmt.tr("Dein Verlauf", "Your history");
   }

   @Override
   public String titleA() {
      return Fmt.tr("Fort", "Prog");
   }

   @Override
   public String titleB() {
      return Fmt.tr("schritt", "ress");
   }

   @Override
   public String subtitle() {
      List<Snap> l = Store.S.snaps;
      if (l.isEmpty()) {
         return Profiles.mineLoading
            ? Fmt.tr("Lade dein Profil…", "Loading your profile…")
            : Fmt.tr("Noch keine Messpunkte – der erste wird gleich gespeichert.", "No data points yet – the first one is saved shortly.");
      }

      Snap last = l.get(l.size() - 1);
      return l.size()
         + Fmt.tr(" Messpunkte · zuletzt ", " data points · last ")
         + DateFormat.getDateTimeInstance(3, 3).format(new Date(last.t))
         + Fmt.tr(" · automatisch alle 6 Stunden", " · automatically every 6 hours");
   }

   @Override
   protected void init() {
      Profiles.loadMine(false);
      int gy = this.y + this.h - 60;
      int nw = Math.max(90, Math.min(200, this.w / 3));
      this.gName = this.field(this.x + 10, gy + 28, nw, Fmt.tr("Ziel, z. B. Hyperion", "Goal, e.g. Hyperion"), Store.S.goalName, v -> Store.S.goalName = v);
      this.gCoins = this.field(
         this.x + 18 + nw, gy + 28, 110, Fmt.tr("Preis, z. B. 1.2b", "Price, e.g. 1.2b"), Store.S.goalCoins > 0.0 ? Fmt.coins(Store.S.goalCoins) : "", null
      );
   }

   private static double portfolioValue() {
      double s = 0.0;

      for (Pos p : Store.S.portfolio) {
         double v = PfPrices.price(p.id);
         if (v > 0.0) {
            s += v * p.qty;
         }
      }

      return s;
   }

   private static void snap() {
      Profiles.Prof p = Profiles.mine;
      if (p != null) {
         List<Snap> l = Store.S.snaps;
         if (l.isEmpty() || System.currentTimeMillis() - l.get(l.size() - 1).t >= 60000L) {
            Snap s = new Snap();
            s.t = System.currentTimeMillis();
            s.coins = p.purse() + p.bank();
            s.items = Profiles.itemValue(p);
            s.portfolio = portfolioValue();
            s.skillAvg = p.skillAvg();
            s.sbLevel = p.sbLevel();
            s.cata = p.cataLevel();
            l.add(s);
            if (l.size() > 1000) {
               l.remove(0);
            }

            Store.save();
         }
      }
   }

   private void autoSnap() {
      List<Snap> l = Store.S.snaps;
      long last = l.isEmpty() ? 0L : l.get(l.size() - 1).t;
      if (wantSnap && !Profiles.mineLoading && Profiles.mine != null && Profiles.mineAt >= wantAt) {
         wantSnap = false;
         snap();
         this.msg = "§a✔ " + Fmt.tr("Messpunkt gespeichert", "Data point saved");
      } else if (!wantSnap && Profiles.mine != null && Profiles.mineAt > last && System.currentTimeMillis() - last > 21600000L) {
         snap();
      }
   }

   private List<Snap> inRange() {
      long from = range == 0 ? System.currentTimeMillis() - 604800000L : (range == 1 ? System.currentTimeMillis() - 2592000000L : 0L);
      List<Snap> l = new ArrayList<>();

      for (Snap s : Store.S.snaps) {
         if (s.t >= from) {
            l.add(s);
         }
      }

      return l;
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      this.hits.clear();
      this.autoSnap();
      int sx = this.x;
      sx += this.seg(g, sx, this.y, metrics(), metric, mx, my, i -> metric = i) + 8;
      this.seg(g, sx, this.y, new String[]{"7 T", "30 T", Fmt.tr("Alle", "All")}, range, mx, my, i -> range = i);
      String bl = Profiles.mineLoading && wantSnap ? Fmt.tr("Lädt…", "Loading…") : Fmt.tr("Messpunkt jetzt speichern", "Save data point now");
      this.pill(g, this.x + this.w - this.font.width(bl) - 16, this.y, bl, true, mx, my, () -> {
         wantSnap = true;
         wantAt = System.currentTimeMillis();
         this.msg = "";
         Profiles.loadMine(true);
      });
      int cy = this.y + 26;
      int ch = this.y + this.h - 70 - cy;
      Theme.card(g, this.x, cy, this.w, ch);
      List<Snap> l = this.inRange();
      int tw = (this.w - 20 - 18) / 4;
      String[] lab = new String[]{
         Fmt.tr("Aktuell", "Current"), Fmt.tr("Veränderung", "Change"), Fmt.tr("in Prozent", "in percent"), Fmt.tr("Messpunkte", "Data points")
      };
      double cur = l.isEmpty() ? Double.NaN : val(l.get(l.size() - 1), metric);
      double first = l.isEmpty() ? Double.NaN : val(l.get(0), metric);
      double d = cur - first;
      String[] vals = new String[]{
         l.isEmpty() ? "–" : fmt(cur, metric),
         l.size() < 2 ? "–" : (d >= 0.0 ? "+" : "") + fmt(d, metric),
         l.size() >= 2 && first != 0.0 ? Fmt.pct(d / Math.abs(first) * 100.0) : "–",
         String.valueOf(l.size())
      };
      int[] cols = new int[]{-1446409, Theme.sign(l.size() < 2 ? Double.NaN : d), Theme.sign(l.size() < 2 ? Double.NaN : d), -7892824};

      for (int i = 0; i < 4; i++) {
         this.tile(g, this.x + 10 + i * (tw + 6), cy + 10, tw, lab[i], vals[i], cols[i]);
      }

      int gx = this.x + 14;
      int gy = cy + 56;
      int gw = this.w - 28;
      int gh = ch - 66;
      if (gh > 30) {
         this.chart(g, l, gx, gy, gw, gh, mx, my);
      }

      if (!this.msg.isEmpty()) {
         g.text(this.font, this.msg, this.x + this.w - 10 - this.font.width(Fmt.stripColor(this.msg)), cy + ch - 12, -7892824, false);
      }

      int goalY = this.y + this.h - 60;
      Theme.card(g, this.x, goalY, this.w, 60);
      Theme.cardHead(g, this.font, this.x + 10, goalY + 7, "◎", -18905, Fmt.tr("Sparziel", "Savings goal"));
      String q = Fmt.tr("Wann kannst du es dir leisten?", "When can you afford it?");
      g.text(this.font, q, this.x + this.w - 10 - this.font.width(q), goalY + 10, -10656384, false);
      this.drawField(g, this.gName, "★");
      this.drawField(g, this.gCoins, "¢");
      int sbx = this.gCoins.getX() + this.gCoins.getWidth() + 10;
      this.pill(g, sbx, goalY + 28 - 5, Fmt.tr("Speichern", "Save"), true, mx, my, () -> {
         double c = Fmt.parseCoins(this.gCoins.getValue());
         Store.S.goalCoins = c > 0.0 ? c : 0.0;
         Store.save();
      });
      this.goal(
         g,
         sbx + this.font.width(Fmt.tr("Speichern", "Save")) + 26,
         goalY + 22,
         this.x + this.w - 10 - (sbx + this.font.width(Fmt.tr("Speichern", "Save")) + 26)
      );
   }

   private void goal(GuiGraphicsExtractor g, int gx, int gy, int gw) {
      if (gw >= 80) {
         double goal = Store.S.goalCoins;
         List<Snap> all = Store.S.snaps;
         if (!(goal > 0.0)) {
            g.text(this.font, Theme.fit(this.font, Fmt.tr("Ziel und Preis eingeben.", "Enter a goal and a price."), gw), gx, gy + 6, -10656384, false);
         } else if (all.isEmpty()) {
            g.text(this.font, Fmt.tr("Noch kein Messpunkt.", "No data point yet."), gx, gy + 6, -10656384, false);
         } else {
            Snap last = all.get(all.size() - 1);
            double have = last.coins;
            double p = Math.min(1.0, have / goal);
            g.fill(gx, gy + 2, gx + gw, gy + 6, -14735552);
            Theme.hgrad(g, gx, gy + 2, (int)(gw * p), 4, -18905, -13315175);
            String a = Fmt.coins(have) + " / " + Fmt.coins(goal) + " (" + String.format(Locale.ROOT, "%.0f%%", p * 100.0) + ")";
            g.text(this.font, Theme.fit(this.font, a, gw), gx, gy + 10, -1446409, false);
            String eta;
            if (have >= goal) {
               eta = "§a" + Fmt.tr("Schon drin – du kannst es dir leisten!", "Already there – you can afford it!");
            } else {
               Snap f = null;

               for (Snap s : all) {
                  if (last.t - s.t <= 2592000000L) {
                     f = s;
                     break;
                  }
               }

               double days = f == null ? 0.0 : (last.t - f.t) / 8.64E7;
               double rate = days >= 0.5 ? (last.coins - f.coins) / days : Double.NaN;
               if (!(rate > 0.0)) {
                  eta = "§7" + Fmt.tr("Noch kein Zuwachs gemessen – brauche mehr Messpunkte.", "No growth measured yet – needs more data points.");
               } else {
                  double need = (goal - have) / rate;
                  eta = "§7"
                     + Fmt.tr("Bei ", "At ")
                     + "§f"
                     + Fmt.coins(rate)
                     + Fmt.tr("§7/Tag in etwa §e", "§7/day in about §e")
                     + (need < 1.0 ? Fmt.tr("unter 1 Tag", "under 1 day") : Math.round(need) + Fmt.tr(" Tagen", " days"));
               }
            }

            g.text(this.font, Theme.fit(this.font, eta, gw), gx, gy + 22, -7892824, false);
         }
      }
   }

   private void chart(GuiGraphicsExtractor g, List<Snap> l, int gx, int gy, int gw, int gh, int mx, int my) {
      if (l.size() < 2) {
         g.text(
            this.font,
            Fmt.tr(
               "Noch zu wenige Messpunkte in diesem Zeitraum – SkyNet speichert alle 6 Stunden einen, oder per Knopf oben.",
               "Too few data points in this period – SkyNet saves one every 6 hours, or use the button above."
            ),
            gx,
            gy + gh / 2 - 4,
            -10656384,
            false
         );
      } else {
         double lo = Double.MAX_VALUE;
         double hi = -Double.MAX_VALUE;

         for (Snap s : l) {
            double v = val(s, metric);
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
         }

         if (hi - lo < 1.0E-9) {
            hi++;
            lo--;
         }

         double pad = (hi - lo) * 0.1;
         lo -= pad;
         hi += pad;
         long t0 = l.get(0).t;
         long t1 = l.get(l.size() - 1).t;
         int lx = gx + 44;
         int lw = gw - 44;

         for (int k = 0; k <= 3; k++) {
            int yy = gy + gh - gh * k / 3;
            g.fill(lx, yy, lx + lw, yy + 1, Theme.alpha(-14735552, 170));
            String lb = fmt(lo + (hi - lo) * k / 3.0, metric);
            g.text(this.font, lb, lx - 4 - this.font.width(lb), yy - 4, -10656384, false);
         }

         int prevX = -1;
         int prevY = -1;
         int[] px = new int[l.size()];
         int[] py = new int[l.size()];

         for (int i = 0; i < l.size(); i++) {
            px[i] = lx + (int)((double)(l.get(i).t - t0) / Math.max(1L, t1 - t0) * (lw - 1));
            py[i] = gy + gh - (int)((val(l.get(i), metric) - lo) / (hi - lo) * gh);
         }

         boolean upTrend = val(l.get(l.size() - 1), metric) >= val(l.get(0), metric);
         int line = upTrend ? -18905 : -303249;

         for (int i = 1; i < l.size(); i++) {
            int x0 = px[i - 1];
            int x1 = px[i];
            int y0 = py[i - 1];
            int y1 = py[i];

            for (int c = x0; c <= x1; c++) {
               float t = x1 == x0 ? 1.0F : (float)(c - x0) / (x1 - x0);
               int yy = Math.round(y0 + (y1 - y0) * t);
               g.fill(c, yy, c + 1, gy + gh, Theme.alpha(line, 34));
               if (prevX >= 0) {
                  g.fill(c, Math.min(prevY, yy), c + 1, Math.max(prevY, yy) + 1, line);
               }

               g.fill(c, yy, c + 1, yy + 2, line);
               prevX = c;
               prevY = yy;
            }
         }

         int best = -1;

         for (int i = 0; i < l.size(); i++) {
            if (Math.abs(mx - px[i]) <= 4 && my >= gy && my <= gy + gh) {
               best = i;
            }
         }

         if (best >= 0) {
            Theme.rrect(g, px[best] - 2, py[best] - 2, 5, 5, 2, -1446409);
            this.s
               .tooltip(
                  g,
                  List.of(
                     Component.literal(metrics()[metric] + ": " + fmt(val(l.get(best), metric), metric)),
                     Component.literal("§7" + DateFormat.getDateTimeInstance(3, 3).format(new Date(l.get(best).t)))
                  ),
                  mx,
                  my
               );
         }
      }
   }

   @Override
   public boolean click(double mx, double my, int button) {
      return this.clickHits(mx, my);
   }
}
