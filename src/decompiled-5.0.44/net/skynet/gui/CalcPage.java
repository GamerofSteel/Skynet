package net.skynet.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.Profiles;

public class CalcPage extends Page {
   private static final double[] TAX = new double[]{1.25, 1.125, 1.0};
   private static final int CH = 150;
   private static String ahP = "";
   private static String ahB = "";
   private static String bzP = "";
   private static String bzQ = "1000";
   private static int taxIdx = 0;
   private EditBox fAhP;
   private EditBox fAhB;
   private EditBox fBzP;
   private EditBox fBzQ;
   private EditBox fFrom;
   private EditBox fTo;
   private static String lvFrom = "";
   private static String lvTo = "";
   private static int xpMode = 0;
   private static int skillIdx = 0;
   private static int rarity = 4;
   private static final String[] RAR = new String[]{"Common", "Uncommon", "Rare", "Epic", "Legendary", "Mythic"};
   private static final int[] RAR_OFF = new int[]{0, 6, 11, 16, 20, 20};
   private static final long[] PET = new long[]{
      100L,
      110L,
      120L,
      130L,
      145L,
      160L,
      175L,
      190L,
      210L,
      230L,
      250L,
      275L,
      300L,
      330L,
      360L,
      400L,
      440L,
      490L,
      540L,
      600L,
      660L,
      730L,
      800L,
      880L,
      960L,
      1050L,
      1150L,
      1260L,
      1380L,
      1510L,
      1650L,
      1800L,
      1960L,
      2130L,
      2310L,
      2500L,
      2700L,
      2920L,
      3160L,
      3420L,
      3700L,
      4000L,
      4350L,
      4750L,
      5200L,
      5700L,
      6300L,
      7000L,
      7800L,
      8700L,
      9700L,
      10800L,
      12000L,
      13300L,
      14700L,
      16200L,
      17800L,
      19500L,
      21300L,
      23200L,
      25200L,
      27400L,
      29800L,
      32400L,
      35200L,
      38200L,
      41400L,
      44800L,
      48400L,
      52200L,
      56200L,
      60400L,
      64800L,
      69400L,
      74200L,
      79200L,
      84700L,
      90700L,
      97200L,
      104200L,
      111700L,
      119700L,
      128200L,
      137200L,
      146700L,
      156700L,
      167700L,
      179700L,
      192700L,
      206700L,
      221700L,
      237700L,
      254700L,
      272700L,
      291700L,
      311700L,
      333700L,
      357700L,
      383700L,
      411700L,
      441700L,
      476700L,
      516700L,
      561700L,
      611700L,
      666700L,
      726700L,
      791700L,
      861700L,
      936700L,
      1016700L,
      1101700L,
      1191700L,
      1286700L,
      1386700L,
      1496700L,
      1616700L,
      1746700L,
      1886700L
   };

   private static List<String> skillKeys() {
      List<String> k = new ArrayList<>(Data.skills.keySet());
      Collections.sort(k);
      return k;
   }

   private static double totalXp(int lv) {
      if (lv <= 0) {
         return 0.0;
      }

      if (xpMode == 1) {
         double s = 0.0;

         for (int i = 0; i < lv - 1; i++) {
            s += PET[Math.min(PET.length - 1, RAR_OFF[rarity] + i)];
         }

         return s;
      } else {
         long[] cum = xpMode == 2 ? Profiles.CATA : null;
         if (xpMode == 0) {
            List<String> k = skillKeys();
            if (k.isEmpty()) {
               return -1.0;
            }

            cum = Data.skills.get(k.get(skillIdx % k.size())).cum();
         }

         return cum != null && lv - 1 < cum.length ? cum[lv - 1] : -1.0;
      }
   }

   private static int maxLv() {
      if (xpMode == 1) {
         return 100;
      }

      if (xpMode == 2) {
         return 50;
      }

      List<String> k = skillKeys();
      return k.isEmpty() ? 60 : Data.skills.get(k.get(skillIdx % k.size())).max();
   }

   @Override
   public String eyebrow() {
      return Fmt.tr("Werkzeuge", "Tools");
   }

   @Override
   public String titleA() {
      return "";
   }

   @Override
   public String titleB() {
      return Fmt.tr("Rechner", "Calculator");
   }

   @Override
   public String subtitle() {
      return Fmt.tr("Preise wie 450m, 1.5b oder 250k funktionieren überall.", "Prices like 450m, 1.5b or 250k work everywhere.");
   }

   private int cols() {
      return this.w >= 640 ? 3 : (this.w >= 420 ? 2 : 1);
   }

   private int cw() {
      return (this.w - (this.cols() - 1) * 10) / this.cols();
   }

   private int cx(int i) {
      return this.x + i % this.cols() * (this.cw() + 10);
   }

   private int cy(int i) {
      return this.y + i / this.cols() * 160;
   }

   @Override
   protected void init() {
      int half = (this.cw() - 30) / 2;
      this.fAhP = this.field(this.cx(0) + 10, this.cy(0) + 38, half, Fmt.tr("z. B. 120m", "e.g. 120m"), ahP, v -> ahP = v);
      this.fAhB = this.field(this.cx(0) + 20 + half, this.cy(0) + 38, half, Fmt.tr("z. B. 100m", "e.g. 100m"), ahB, v -> ahB = v);
      this.fBzP = this.field(this.cx(1) + 10, this.cy(1) + 38, half, Fmt.tr("z. B. 1.2k", "e.g. 1.2k"), bzP, v -> bzP = v);
      this.fBzQ = this.field(this.cx(1) + 20 + half, this.cy(1) + 38, half, "1000", bzQ, v -> bzQ = v);
      this.fFrom = this.field(this.cx(3) + 10, this.cy(3) + 86, half, Fmt.tr("z. B. 25", "e.g. 25"), lvFrom, v -> lvFrom = v);
      this.fTo = this.field(this.cx(3) + 20 + half, this.cy(3) + 86, half, Fmt.tr("z. B. 50", "e.g. 50"), lvTo, v -> lvTo = v);
   }

   private static int lv(String s) {
      try {
         return Integer.parseInt(s.trim());
      } catch (Exception e) {
         return -1;
      }
   }

   private void xpCard(GuiGraphicsExtractor g, int mx, int my) {
      int cw = this.cw();
      int x3 = this.cx(3);
      int y3 = this.cy(3);
      Theme.card(g, x3, y3, cw, 150);
      Theme.cardHead(g, this.font, x3 + 10, y3 + 9, "✦", -13315175, Fmt.tr("XP-Rechner", "XP calculator"));
      this.seg(g, x3 + 10, y3 + 26, new String[]{"Skill", "Pet", "Catacombs"}, xpMode, mx, my, i -> xpMode = i);
      if (xpMode == 0) {
         List<String> k = skillKeys();
         String nm = k.isEmpty() ? Fmt.tr("Lade Skills…", "Loading skills…") : Data.skills.get(k.get(skillIdx % k.size())).name();
         this.pill(g, x3 + 10, y3 + 48, "◀ " + nm + " ▶", false, mx, my, () -> skillIdx = (skillIdx + 1) % Math.max(1, skillKeys().size()));
      } else if (xpMode == 1) {
         String[] s = new String[]{"C", "U", "R", "E", "L", "M"};
         int w = this.seg(g, x3 + 10, y3 + 48, s, rarity, mx, my, i -> rarity = i);
         g.text(this.font, RAR[rarity], x3 + 18 + w, y3 + 53, -7892824, false);
      }

      g.text(this.font, Fmt.tr("Von Level", "From level"), this.fFrom.getX() - 18, this.fFrom.getY() - 17, -7892824, false);
      this.drawField(g, this.fFrom, "#");
      g.text(this.font, Fmt.tr("Bis Level", "To level"), this.fTo.getX() - 18, this.fTo.getY() - 17, -7892824, false);
      this.drawField(g, this.fTo, "#");
      int a = Math.max(0, lv(lvFrom));
      int b = lv(lvTo);
      int max = maxLv();
      int ry = y3 + 108;
      if (b > 0) {
         b = Math.min(b, max);
         double ta = totalXp(a);
         double tb = totalXp(b);
         if (ta >= 0.0 && tb >= 0.0) {
            ry = this.row(g, x3 + 10, ry, cw - 20, Fmt.tr("XP benötigt", "XP needed"), Fmt.num(Math.max(0.0, tb - ta)), -13315175);
            this.row(g, x3 + 10, ry, cw - 20, Fmt.tr("Gesamt-XP für Level ", "Total XP for level ") + b, Fmt.num(tb), -1446409);
         } else {
            g.text(this.font, Fmt.tr("Keine Daten", "No data"), x3 + 10, ry, -10656384, false);
         }
      } else {
         g.text(this.font, Fmt.tr("Ziel-Level eingeben… (max ", "Enter target level… (max ") + max + ")", x3 + 10, ry, -10656384, false);
      }
   }

   private int row(GuiGraphicsExtractor g, int rx, int ry, int rw, String label, String value, int color) {
      g.text(this.font, label, rx, ry, -7892824, false);
      g.text(this.font, value, rx + rw - this.font.width(value), ry, color, false);
      return ry + 13;
   }

   private void label(GuiGraphicsExtractor g, EditBox e, String text) {
      g.text(this.font, text, e.getX() - 18, e.getY() - 17, -7892824, false);
      this.drawField(g, e, "¢");
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      this.hits.clear();
      int cw = this.cw();
      int x0 = this.cx(0);
      int y0 = this.cy(0);
      Theme.card(g, x0, y0, cw, 150);
      Theme.cardHead(g, this.font, x0 + 10, y0 + 9, "⚖", -18905, Fmt.tr("AH-Verkauf (BIN)", "AH sale (BIN)"));
      this.label(g, this.fAhP, Fmt.tr("Verkaufspreis", "Sell price"));
      this.label(g, this.fAhB, Fmt.tr("Kaufpreis (optional)", "Buy price (optional)"));
      int ry = y0 + 66;
      g.fill(x0 + 10, ry - 4, x0 + cw - 10, ry - 3, -14735552);
      double p = Fmt.parseCoins(ahP);
      double b = Fmt.parseCoins(ahB);
      if (p > 0.0) {
         double fee = Data.ahFee(p);
         double net = p - fee;
         ry = this.row(g, x0 + 10, ry + 2, cw - 20, Fmt.tr("Gebühren (Listing + Abholung)", "Fees (listing + claim)"), "-" + Fmt.coins(fee), -303249);
         ry = this.row(g, x0 + 10, ry, cw - 20, Fmt.tr("Du bekommst", "You receive"), Fmt.coins(net), -1446409);
         if (b > 0.0) {
            double pr = net - b;
            ry = this.row(g, x0 + 10, ry, cw - 20, Fmt.tr("Gewinn", "Profit"), Fmt.signed(pr) + "  (" + Fmt.pct(pr / b * 100.0) + ")", Theme.sign(pr));
         }

         g.text(
            this.font,
            Theme.fit(
               this.font,
               Fmt.tr("Steuer: 1 % <10M · 2 % <100M · 2,5 % darüber, +1 % Abholung ab 1M", "Tax: 1 % <10M · 2 % <100M · 2.5 % above, +1 % claim from 1M"),
               cw - 20
            ),
            x0 + 10,
            y0 + 150 - 14,
            -10656384,
            false
         );
      } else {
         g.text(this.font, Fmt.tr("Verkaufspreis eingeben…", "Enter a sell price…"), x0 + 10, ry + 2, -10656384, false);
      }

      int x1 = this.cx(1);
      int y1 = this.cy(1);
      Theme.card(g, x1, y1, cw, 150);
      Theme.cardHead(g, this.font, x1 + 10, y1 + 9, "⇄", -10696449, Fmt.tr("Bazaar-Verkauf", "Bazaar sale"));
      this.label(g, this.fBzP, Fmt.tr("Preis pro Stück", "Price per unit"));
      this.label(g, this.fBzQ, Fmt.tr("Menge", "Amount"));
      String[] t = new String[]{"1,25 %", "1,125 %", "1 %"};
      this.seg(g, x1 + 10, y1 + 60, t, taxIdx, mx, my, i -> taxIdx = i);
      ry = y1 + 88;
      g.fill(x1 + 10, ry - 4, x1 + cw - 10, ry - 3, -14735552);
      double bp = Fmt.parseCoins(bzP);
      double q = Fmt.parseCoins(bzQ);
      if (bp > 0.0 && q > 0.0) {
         double gross = bp * q;
         double tax = gross * TAX[taxIdx] / 100.0;
         ry = this.row(g, x1 + 10, ry + 2, cw - 20, Fmt.tr("Brutto", "Gross"), Fmt.coins(gross), -1446409);
         ry = this.row(g, x1 + 10, ry, cw - 20, Fmt.tr("Steuer", "Tax"), "-" + Fmt.coins(tax), -303249);
         this.row(g, x1 + 10, ry, cw - 20, Fmt.tr("Du bekommst", "You receive"), Fmt.coins(gross - tax), -13315175);
      } else {
         g.text(this.font, Fmt.tr("Preis und Menge eingeben…", "Enter price and amount…"), x1 + 10, ry + 2, -10656384, false);
      }

      g.text(
         this.font,
         Theme.fit(this.font, Fmt.tr("1,125 % / 1 % mit Bazaar Flipper I / II", "1.125 % / 1 % with Bazaar Flipper I / II"), cw - 20),
         x1 + 10,
         y1 + 150 - 14,
         -10656384,
         false
      );
      int x2 = this.cx(2);
      int y2 = this.cy(2);
      Theme.card(g, x2, y2, cw, 150);
      Theme.cardHead(g, this.font, x2 + 10, y2 + 9, "●", -11410, "Booster Cookie");
      Data.Bz ck = Data.bazaar.get("BOOSTER_COOKIE");
      ry = y2 + 32;
      if (ck != null && ck.buy() > 0.0) {
         double c = ck.buy();
         Icons.draw(g, "BOOSTER_COOKIE", x2 + 10, ry, -18905);
         Theme.big(g, this.font, Fmt.coins(c), x2 + 32, ry + 2, 1.5F, -11410);
         ry += 26;
         ry = this.row(g, x2 + 10, ry, cw - 20, Fmt.tr("Sofort-Kauf (Bazaar)", "Instant buy (bazaar)"), Fmt.coins(c), -1446409);
         ry = this.row(g, x2 + 10, ry, cw - 20, Fmt.tr("Sofort-Verkauf", "Instant sell"), Fmt.coins(ck.sell()), -10696449);
         ry = this.row(g, x2 + 10, ry, cw - 20, Fmt.tr("Pro Tag (4 Tage)", "Per day (4 days)"), Fmt.coins(c / 4.0), -1446409);
         ry = this.row(g, x2 + 10, ry, cw - 20, Fmt.tr("Pro Monat (~7,5 Cookies)", "Per month (~7.5 cookies)"), Fmt.coins(c * 7.5), -1446409);
         this.row(g, x2 + 10, ry, cw - 20, Fmt.tr("Coins pro Bit (4.800 Bits)", "Coins per bit (4,800 bits)"), Fmt.coins(c / 4800.0), -7892824);
      } else {
         g.text(
            this.font,
            Data.loading() ? Fmt.tr("Lade Cookie-Preis…", "Loading cookie price…") : Fmt.tr("Kein Bazaar-Preis verfügbar", "No bazaar price available"),
            x2 + 10,
            ry,
            -10656384,
            false
         );
      }

      this.xpCard(g, mx, my);
   }

   @Override
   public boolean click(double mx, double my, int button) {
      return this.clickHits(mx, my);
   }

   @Override
   public List<Page.Chip> chips() {
      Data.Bz ck = Data.bazaar.get("BOOSTER_COOKIE");
      return ck == null ? List.of() : List.of(new Page.Chip("Cookie", Fmt.coins(ck.buy()), -11410));
   }
}
