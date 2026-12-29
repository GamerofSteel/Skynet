package net.skynet.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.skynet.Fmt;
import net.skynet.Profiles;
import net.skynet.Store;

public class ComparePage extends Page {
   private static volatile Profiles.Prof A;
   private static volatile Profiles.Prof B;
   private static volatile boolean loading = false;
   private static volatile String status = "";
   private EditBox fa;
   private EditBox fb;
   private double scroll = 0.0;
   private int listTop;
   private int listH;
   private int contentH;

   @Override
   public String eyebrow() {
      return Fmt.tr("Duell", "Duel");
   }

   @Override
   public String titleA() {
      return Fmt.tr("Spieler-", "Player ");
   }

   @Override
   public String titleB() {
      return Fmt.tr("Vergleich", "Compare");
   }

   @Override
   public String subtitle() {
      return Fmt.tr("Aktive Profile zweier Spieler nebeneinander.", "Active profiles of two players side by side.");
   }

   @Override
   public List<Page.Chip> chips() {
      if (A != null && B != null) {
         int[] w = this.wins();
         return List.of(new Page.Chip(A.name(), String.valueOf(w[0]), -18905), new Page.Chip(B.name(), String.valueOf(w[1]), -10696449));
      } else {
         return List.of();
      }
   }

   @Override
   protected void init() {
      int fw = Math.max(80, (this.w - 20 - 110) / 2 - 6);
      Minecraft mc = Minecraft.getInstance();
      String me = mc.getUser() != null ? mc.getUser().getName() : "";
      this.fa = this.field(
         this.x + 10,
         this.y + 10,
         fw,
         Fmt.tr("Spieler 1 (Minecraft-Name)", "Player 1 (Minecraft name)"),
         Store.S.vsA.isEmpty() ? me : Store.S.vsA,
         v -> Store.S.vsA = v
      );
      this.fb = this.field(
         this.x + 16 + fw, this.y + 10, fw, Fmt.tr("Spieler 2 (Minecraft-Name)", "Player 2 (Minecraft name)"), Store.S.vsB, v -> Store.S.vsB = v
      );
   }

   private void go() {
      String a = this.fa.getValue().trim();
      String b = this.fb.getValue().trim();
      if (a.isEmpty() || b.isEmpty()) {
         status = Fmt.tr("§cBeide Namen eingeben.", "§cEnter both names.");
      } else if (!loading) {
         Store.save();
         loading = true;
         status = Fmt.tr("Lade beide Profile…", "Loading both profiles…");
         CompletableFuture<Profiles.Prof> pa = CompletableFuture.supplyAsync(() -> Profiles.fetch(a));
         CompletableFuture<Profiles.Prof> pb = CompletableFuture.supplyAsync(() -> Profiles.fetch(b));
         pa.<Profiles.Prof, Object>thenCombine(pb, (x1, x2) -> {
            A = x1;
            B = x2;
            long at = Math.min(Profiles.at(x1), Profiles.at(x2));
            status = at > 0L && System.currentTimeMillis() - at >= 60000L ? Fmt.tr("§8Ältester Stand: ", "§8Oldest data: ") + Profiles.age(at) : "";
            return null;
         }).exceptionally(e -> {
            status = "§c" + Profiles.grund(e);
            return null;
         }).whenComplete((r, e) -> loading = false);
         this.scroll = 0.0;
      }
   }

   private List<ComparePage.Line> lines() {
      List<ComparePage.Line> l = new ArrayList<>();
      l.add(new ComparePage.Line(Fmt.tr("Übersicht", "Overview"), 0.0, 0.0, false, true));
      l.add(new ComparePage.Line("SkyBlock-Level", A.sbLevel(), B.sbLevel(), false, false));
      l.add(new ComparePage.Line(Fmt.tr("Skill-Durchschnitt", "Skill average"), A.skillAvg(), B.skillAvg(), false, false));
      l.add(new ComparePage.Line("Catacombs", A.cataLevel(), B.cataLevel(), false, false));
      l.add(new ComparePage.Line("Magical Power", A.magicalPower(), B.magicalPower(), false, false));
      l.add(new ComparePage.Line("Fairy Souls", A.fairy(), B.fairy(), false, false));
      l.add(new ComparePage.Line("Purse", A.purse(), B.purse(), true, false));
      l.add(new ComparePage.Line("Bank", A.bank(), B.bank(), true, false));
      l.add(new ComparePage.Line(Fmt.tr("Item-Wert (ca.)", "Item value (approx.)"), Profiles.itemValue(A), Profiles.itemValue(B), true, false));
      l.add(new ComparePage.Line("Skills", 0.0, 0.0, false, true));

      for (Profiles.SkillLv sa : A.skills()) {
         double vb = 0.0;

         for (Profiles.SkillLv sb : B.skills()) {
            if (sb.key().equals(sa.key())) {
               vb = sb.level() + sb.progress();
            }
         }

         l.add(new ComparePage.Line(sa.name(), sa.level() + sa.progress(), vb, false, false));
      }

      l.add(new ComparePage.Line("Slayer", 0.0, 0.0, false, true));

      for (int i = 0; i < A.slayers().size() && i < B.slayers().size(); i++) {
         l.add(new ComparePage.Line(A.slayers().get(i).name(), A.slayers().get(i).level(), B.slayers().get(i).level(), false, false));
      }

      return l;
   }

   private int[] wins() {
      int a = 0;
      int b = 0;

      for (ComparePage.Line ln : this.lines()) {
         if (!ln.header()) {
            if (ln.a() > ln.b()) {
               a++;
            } else if (ln.b() > ln.a()) {
               b++;
            }
         }
      }

      return new int[]{a, b};
   }

   private String fmt(ComparePage.Line l, double v) {
      if (l.coins()) {
         return Fmt.coins(v);
      } else {
         return v == Math.rint(v) ? Fmt.num(v) : String.format(Locale.ROOT, "%.2f", v);
      }
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      this.hits.clear();
      Theme.card(g, this.x, this.y, this.w, 38);
      this.drawField(g, this.fa, "1");
      this.drawField(g, this.fb, "2");
      int bx = this.fb.getX() + this.fb.getWidth() + 10;
      this.pill(g, bx, this.y + 10, loading ? Fmt.tr("Lädt…", "Loading…") : Fmt.tr("Vergleichen", "Compare"), true, mx, my, this::go);
      int cy = this.y + 46;
      if (!status.isEmpty()) {
         g.text(this.font, status, this.x + 2, cy, -7892824, false);
      }

      if (A != null && B != null) {
         if (!status.isEmpty()) {
            cy += 14;
         }

         int ch = this.y + this.h - cy;
         Theme.card(g, this.x, cy, this.w, ch);
         int c1 = this.x + this.w * 42 / 100;
         int c2 = this.x + this.w * 71 / 100;
         int cr = this.x + this.w - 14;
         g.text(this.font, Fmt.tr("Wert", "Stat"), this.x + 14, cy + 10, -10656384, false);
         Theme.big(g, this.font, A.name(), c2 - 14 - (int)(this.font.width(A.name()) * 1.2F), cy + 8, 1.2F, -18905);
         Theme.big(g, this.font, B.name(), cr - (int)(this.font.width(B.name()) * 1.2F), cy + 8, 1.2F, -10696449);
         g.fill(this.x + 10, cy + 24, this.x + this.w - 10, cy + 25, -14735552);
         this.listTop = cy + 28;
         this.listH = ch - 32;
         List<ComparePage.Line> ls = this.lines();
         this.contentH = ls.size() * 14;
         this.scroll = Math.max(0.0, Math.min(this.scroll, Math.max(0, this.contentH - this.listH)));
         g.enableScissor(this.x + 1, this.listTop, this.x + this.w - 1, this.listTop + this.listH);
         int ry = this.listTop - (int)this.scroll;

         for (ComparePage.Line ln : ls) {
            if (ry > this.listTop - 14 && ry < this.listTop + this.listH) {
               if (ln.header()) {
                  Theme.spaced(g, this.font, ln.label().toUpperCase(Locale.ROOT), this.x + 14, ry + 4, -7892824, 1);
               } else {
                  boolean aw = ln.a() > ln.b();
                  boolean bw = ln.b() > ln.a();
                  if (over(mx, my, this.x + 6, ry, this.w - 12, 14)) {
                     Theme.round(g, this.x + 6, ry, this.w - 12, 14, 184549375);
                  }

                  g.text(this.font, ln.label(), this.x + 14, ry + 3, -1446409, false);
                  String va = this.fmt(ln, ln.a());
                  String vb = this.fmt(ln, ln.b());
                  g.text(this.font, va, c2 - 14 - this.font.width(va), ry + 3, aw ? -13315175 : -7892824, false);
                  g.text(this.font, vb, cr - this.font.width(vb), ry + 3, bw ? -13315175 : -7892824, false);
                  double tot = Math.abs(ln.a()) + Math.abs(ln.b());
                  if (tot > 0.0) {
                     int bw0 = c2 - 60 - c1;
                     if (bw0 > 30) {
                        int split = (int)(bw0 * Math.abs(ln.a()) / tot);
                        g.fill(c1, ry + 6, c1 + split, ry + 8, Theme.alpha(-18905, 170));
                        g.fill(c1 + split, ry + 6, c1 + bw0, ry + 8, Theme.alpha(-10696449, 170));
                     }
                  }
               }
            }

            ry += 14;
         }

         g.disableScissor();
         int[] wn = this.wins();
         int scx = this.x + 14 + this.font.width(Fmt.tr("Wert", "Stat")) + 14;
         int nameL = c2 - 14 - (int)(this.font.width(A.name()) * 1.2F);
         String sa = String.valueOf(wn[0]);
         String sb2 = String.valueOf(wn[1]);
         int sw = this.font.width(sa) + this.font.width(" : ") + this.font.width(sb2);
         if (scx + sw + 10 < nameL) {
            g.text(this.font, sa, scx, cy + 10, wn[0] >= wn[1] ? -18905 : -7892824, true);
            g.text(this.font, " : ", scx + this.font.width(sa), cy + 10, -10656384, false);
            g.text(this.font, sb2, scx + this.font.width(sa) + this.font.width(" : "), cy + 10, wn[1] >= wn[0] ? -10696449 : -7892824, true);
         }
      } else {
         if (status.isEmpty()) {
            g.text(
               this.font,
               Fmt.tr("Zwei Minecraft-Namen eingeben und auf „Vergleichen“ klicken.", "Enter two Minecraft names and click \"Compare\"."),
               this.x + 2,
               cy,
               -10656384,
               false
            );
         }
      }
   }

   @Override
   public boolean click(double mx, double my, int button) {
      return this.clickHits(mx, my);
   }

   @Override
   public boolean scroll(double mx, double my, double v) {
      if (A != null && !(my < this.listTop)) {
         this.scroll = Math.max(0.0, Math.min(this.scroll - v * 28.0, Math.max(0, this.contentH - this.listH)));
         return true;
      } else {
         return false;
      }
   }

   private record Line(String label, double a, double b, boolean coins, boolean header) {
   }
}
