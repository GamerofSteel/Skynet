package net.skynet.gui;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.PfPrices;
import net.skynet.Profiles;
import net.skynet.Store;
import net.skynet.Store.Pos;
import net.skynet.Store.Snap;

/**
 * Wert des Portfolios über die Zeit und ein Sparziel. Die Punkte entstehen nur aus der eigenen Item-Liste und Marktpreisen.
 * Werte aus dem Spielerprofil (Coins, Skills, Level) werden nicht mehr mitgeschrieben, Hypixels API-Regeln erlauben das nicht.
 * Ältere Punkte bleiben in der Datei, gezeigt wird davon nur der Portfolio-Wert.
 */
public class ProgressPage extends Page {
   private static final long AUTO = 21600000L;
   /** so viele Punkte dieser Seite werden behalten, ältere Punkte mit Profilwerten zählen nicht mit */
   private static final int MAX = 1000;
   private static int range = 1;
   private boolean wantSnap = false;
   private long nextTry = 0L;
   private EditBox gName;
   private EditBox gCoins;
   private String msg = "";

   @Override
   public String eyebrow() {
      return Fmt.tr("Dein Portfolio", "Your portfolio");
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
      List<Snap> l = points(0L);
      if (l.isEmpty()) {
         return Fmt.tr("Zeigt, wie sich der Wert deines Portfolios entwickelt.", "Shows how the value of your portfolio develops.");
      }

      Snap last = l.get(l.size() - 1);
      return l.size()
         + Fmt.tr(" Messpunkte · zuletzt ", " data points · last ")
         + DateFormat.getDateTimeInstance(3, 3).format(new Date(last.t))
         + Fmt.tr(" · alle 6 Stunden, solange die Seite offen ist", " · every 6 hours while this page is open");
   }

   @Override
   protected void init() {
      Profiles.loadMine(false);
      PfPrices.refresh(false);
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

   /** Preise da? Vorher wäre der Punkt zu niedrig oder 0 und bliebe als falscher Knick in der Kurve. */
   private static boolean pricesReady() {
      return Data.version > 0 && !PfPrices.running();
   }

   /** Punkt ohne Werte aus dem Spielerprofil, also von dieser Fassung der Seite. */
   private static boolean plain(Snap s) {
      return s.coins == 0.0 && s.items == 0.0 && s.skillAvg == 0.0 && s.sbLevel == 0.0 && s.cata == 0.0;
   }

   /** false: der letzte Punkt ist keine Minute alt oder das Portfolio ist nichts wert. */
   private static boolean snap() {
      double v = portfolioValue();
      List<Snap> l = Store.S.snaps;
      if (!(v > 0.0) || !l.isEmpty() && System.currentTimeMillis() - l.get(l.size() - 1).t < 60000L) {
         return false;
      }

      Snap s = new Snap();
      s.t = System.currentTimeMillis();
      s.portfolio = v;
      // Store.save liest die Liste unter derselben Sperre
      synchronized (Store.class) {
         l.add(s);
         int n = 0;
         int oldest = -1;

         for (int i = l.size() - 1; i >= 0; i--) {
            if (plain(l.get(i))) {
               n++;
               oldest = i;
            }
         }

         if (n > MAX) {
            l.remove(oldest);
         }
      }

      Store.save();
      return true;
   }

   private void autoSnap() {
      if (!Store.S.portfolio.isEmpty() && pricesReady()) {
         List<Snap> l = Store.S.snaps;
         if (this.wantSnap) {
            this.wantSnap = false;
            this.msg = snap()
               ? "§a✔ " + Fmt.tr("Messpunkt gespeichert", "Data point saved")
               : portfolioValue() > 0.0
                  ? Fmt.tr("Der letzte Punkt ist keine Minute alt.", "The last data point is less than a minute old.")
                  : Fmt.tr("Für deine Items gibt es gerade keine Preise.", "No prices for your items right now.");
         } else if (System.currentTimeMillis() >= this.nextTry && (l.isEmpty() || System.currentTimeMillis() - l.get(l.size() - 1).t > AUTO)) {
            // erst frische Preise holen, die Seite kann seit Stunden offen sein
            PfPrices.refresh(false);
            if (!PfPrices.running() && !snap()) {
               this.nextTry = System.currentTimeMillis() + 60000L;
            }
         }
      }
   }

   /** Punkte mit Portfolio-Wert ab einem Zeitpunkt; solche ohne Portfolio sähen wie ein Einbruch auf 0 aus. */
   private static List<Snap> points(long from) {
      List<Snap> l = new ArrayList<>();

      for (Snap s : Store.S.snaps) {
         if (s.t >= from && s.portfolio > 0.0) {
            l.add(s);
         }
      }

      return l;
   }

   private static List<Snap> inRange() {
      long now = System.currentTimeMillis();
      return points(range == 0 ? now - 604800000L : (range == 1 ? now - 2592000000L : 0L));
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      this.hits.clear();
      this.autoSnap();
      this.seg(g, this.x, this.y, new String[]{Fmt.tr("7 T", "7 D"), Fmt.tr("30 T", "30 D"), Fmt.tr("Alle", "All")}, range, mx, my, i -> range = i);
      boolean empty = Store.S.portfolio.isEmpty();
      if (!empty) {
         String bl = this.wantSnap ? Fmt.tr("Lädt Preise…", "Loading prices…") : Fmt.tr("Messpunkt jetzt speichern", "Save data point now");
         this.pill(g, this.x + this.w - this.font.width(bl) - 16, this.y, bl, true, mx, my, () -> {
            this.wantSnap = true;
            this.msg = "";
            PfPrices.refresh(false);
         });
      }

      int cy = this.y + 26;
      int ch = this.y + this.h - 70 - cy;
      Theme.card(g, this.x, cy, this.w, ch);
      List<Snap> l = inRange();
      int tw = (this.w - 20 - 18) / 4;
      String[] lab = new String[]{
         Fmt.tr("Zuletzt", "Latest"), Fmt.tr("Veränderung", "Change"), Fmt.tr("in Prozent", "in percent"), Fmt.tr("Messpunkte", "Data points")
      };
      double cur = l.isEmpty() ? Double.NaN : l.get(l.size() - 1).portfolio;
      double first = l.isEmpty() ? Double.NaN : l.get(0).portfolio;
      double d = cur - first;
      String[] vals = new String[]{
         l.isEmpty() ? "–" : Fmt.coins(cur),
         l.size() < 2 ? "–" : (d >= 0.0 ? "+" : "") + Fmt.coins(d),
         l.size() < 2 ? "–" : Fmt.pct(d / first * 100.0),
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
         if (l.size() >= 2) {
            this.chart(g, l, gx, gy, gw, gh, mx, my);
         } else {
            String hint = empty
               ? Fmt.tr("Dein Portfolio ist leer. Füge auf der Portfolio-Seite Items hinzu, dann beginnt hier die Kurve.", "Your portfolio is empty. Add items on the Portfolio page and the curve starts here.")
               : Fmt.tr("Noch zu wenige Messpunkte in diesem Zeitraum: Es kommt alle 6 Stunden einer dazu, oder per Knopf oben.", "Too few data points in this period: one is added every 6 hours, or use the button above.");
            g.text(this.font, Theme.fit(this.font, hint, gw), gx, gy + gh / 2 - 4, -10656384, false);
         }
      }

      if (!this.msg.isEmpty()) {
         g.text(this.font, this.msg, this.x + this.w - 10 - this.font.width(this.msg), cy + ch - 12, -7892824, false);
      }

      int goalY = this.y + this.h - 60;
      Theme.card(g, this.x, goalY, this.w, 60);
      Theme.cardHead(g, this.font, this.x + 10, goalY + 7, "◎", -18905, Fmt.tr("Sparziel", "Savings goal"));
      String q = Fmt.tr("Kontostand: ", "Balance: ") + Profiles.mineLabel();
      this.pill(g, this.x + this.w - 10 - this.font.width(q) - 16, goalY + 5, q, false, mx, my, () -> Profiles.loadMine(true));
      this.drawField(g, this.gName, "★");
      this.drawField(g, this.gCoins, "¢");
      int sbx = this.gCoins.getX() + this.gCoins.getWidth() + 10;
      this.pill(g, sbx, goalY + 28 - 5, Fmt.tr("Speichern", "Save"), true, mx, my, () -> {
         double c = Fmt.parseCoins(this.gCoins.getValue());
         Store.S.goalCoins = c > 0.0 ? c : 0.0;
         Store.save();
      });
      int rx = sbx + this.font.width(Fmt.tr("Speichern", "Save")) + 26;
      this.goal(g, rx, goalY + 26, this.x + this.w - 10 - rx);
   }

   private void goal(GuiGraphicsExtractor g, int gx, int gy, int gw) {
      if (gw >= 80) {
         double goal = Store.S.goalCoins;
         Profiles.Prof p = Profiles.mine;
         if (!(goal > 0.0)) {
            g.text(this.font, Theme.fit(this.font, Fmt.tr("Ziel und Preis eingeben.", "Enter a goal and a price."), gw), gx, gy + 6, -10656384, false);
         } else if (p == null) {
            String s = Profiles.mineStatus.isEmpty() ? Fmt.tr("Kontostand noch nicht geladen.", "Balance not loaded yet.") : Profiles.mineStatus;
            g.text(this.font, Theme.fit(this.font, s, gw), gx, gy + 6, -10656384, false);
         } else {
            double live = Profiles.livePurse();
            double have = (live >= 0.0 ? live : p.purse()) + p.bank();
            double part = Math.max(0.0, Math.min(1.0, have / goal));
            g.fill(gx, gy + 2, gx + gw, gy + 6, -14735552);
            Theme.hgrad(g, gx, gy + 2, (int)(gw * part), 4, -18905, -13315175);
            String a = Fmt.coins(have) + " / " + Fmt.coins(goal) + " (" + String.format(Locale.ROOT, "%.0f%%", Math.floor(part * 100.0)) + ")";
            g.text(this.font, Theme.fit(this.font, a, gw), gx, gy + 10, -1446409, false);
            String rest = have >= goal
               ? "§a" + Fmt.tr("Schon drin – du kannst es dir leisten!", "Already there – you can afford it!")
               : "§7" + Fmt.tr("Es fehlen noch ", "Still missing ") + "§f" + Fmt.coins(goal - have);
            g.text(this.font, Theme.fit(this.font, rest, gw), gx, gy + 21, -7892824, false);
         }
      }
   }

   private void chart(GuiGraphicsExtractor g, List<Snap> l, int gx, int gy, int gw, int gh, int mx, int my) {
      double lo = Double.MAX_VALUE;
      double hi = -Double.MAX_VALUE;

      for (Snap s : l) {
         lo = Math.min(lo, s.portfolio);
         hi = Math.max(hi, s.portfolio);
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
         String lb = Fmt.coins(lo + (hi - lo) * k / 3.0);
         g.text(this.font, lb, lx - 4 - this.font.width(lb), yy - 4, -10656384, false);
      }

      int prevX = -1;
      int prevY = -1;
      int[] px = new int[l.size()];
      int[] py = new int[l.size()];

      for (int i = 0; i < l.size(); i++) {
         px[i] = lx + (int)((double)(l.get(i).t - t0) / Math.max(1L, t1 - t0) * (lw - 1));
         py[i] = gy + gh - (int)((l.get(i).portfolio - lo) / (hi - lo) * gh);
      }

      int line = l.get(l.size() - 1).portfolio >= l.get(0).portfolio ? -18905 : -303249;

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
                  Component.literal("Portfolio: " + Fmt.coins(l.get(best).portfolio)),
                  Component.literal("§7" + DateFormat.getDateTimeInstance(3, 3).format(new Date(l.get(best).t)))
               ),
               mx,
               my
            );
      }
   }

   @Override
   public boolean click(double mx, double my, int button) {
      return this.clickHits(mx, my);
   }
}
