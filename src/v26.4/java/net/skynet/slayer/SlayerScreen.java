package net.skynet.slayer;

import net.skynet.gui.Boxes;
import com.mojang.blaze3d.platform.InputConstants;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.Fmt;
import net.skynet.Profiles;
import net.skynet.UiScale;

public class SlayerScreen extends Screen {
   private static final SimpleDateFormat DATE = new SimpleDateFormat("dd.MM. HH:mm");
   private final List<SlayerScreen.Hit> hits = new ArrayList<>();
   private int tab = 0;
   private double scroll = 0.0;
   private int maxScroll = 0;
   private double setScroll = 0.0;
   private int setMax = 0;
   private float f = 1.0F;
   private int W;
   private int H;
   /** offene Einstellungs-Bereiche (mehrere gleichzeitig) */
   private static final java.util.Set<Integer> OPEN = new java.util.HashSet<>(java.util.Set.of(2));
   private List<MfForge.Row> mfRows;
   private Object mfFor;
   private long mfAt;

   public SlayerScreen() {
      super(Component.literal("SkyNet Slayer"));
   }

   protected void init() {
      double gui = this.minecraft.getWindow().getGuiScale();
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      net.skynet.common.Chrome.background(g, this.width, this.height, AC);
   }

   private static final int AC = -1750963;
   private final long opened = System.currentTimeMillis();

   private net.skynet.common.Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new SlayerScreen.Hit(x, y, w, h, r));
   }

   public boolean keyPressed(net.minecraft.client.input.KeyEvent e) {
      if (e.key() == InputConstants.KEY_ESCAPE) {
         this.onClose();
         return true;
      }
      return super.keyPressed(e);
   }

   private boolean over(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private int pill(GuiGraphicsExtractor g, int x, int y, String label, boolean primary, int mx, int my, Runnable r) {
      return net.skynet.common.Chrome.pill(g, this.font, x, y, label, primary, AC, mx, my, this.adder(), r);
   }

   private int section(GuiGraphicsExtractor g, int x, int y, int w, String title, String icon) {
      g.text(this.font, icon, x, y, -18905, false);
      String t = title.toUpperCase(Locale.ROOT);
      g.text(this.font, t, x + this.font.width(icon) + 5, y, -10390, false);
      int lx = x + this.font.width(icon) + 5 + this.font.width(t) + 6;
      if (lx < x + w) {
         g.fill(lx, y + 4, x + w, y + 5, Theme.alpha(-13945515, 176));
      }

      return y + 14;
   }

   private int fold(GuiGraphicsExtractor g, int x, int y, int w, int idx, String title, String icon, String sum, int mx, int my) {
      boolean open = OPEN.contains(idx);
      boolean hov = this.over(mx, my, x - 4, y, w + 8, 20);
      Theme.round(g, x - 4, y, w + 8, 20, !open && !hov ? Theme.alpha(-15393746, 112) : -15393746);
      if (open) {
         g.fill(x - 4, y + 2, x - 2, y + 18, -18905);
      }

      Theme.round(g, x, y + 3, 14, 14, Theme.alpha(-18905, open ? 60 : 34));
      icon(g, idx, x + 2, y + 5, open ? -10390 : -18905);
      String t = title.toUpperCase(Locale.ROOT);
      g.text(this.font, t, x + 19, y + 6, open ? -10390 : -1446409, false);
      int sx0 = x + 27 + this.font.width(t);
      String s = Theme.fit(this.font, sum.startsWith(" · ") ? sum.substring(3) : sum, Math.max(0, x + w - 14 - sx0));
      g.text(this.font, s, sx0, y + 6, -10656384, false);
      mask(g, open ? CHEV_DOWN : CHEV_RIGHT, x + w - 9, y + 7, hov ? -10390 : -7892824);
      this.hits.add(new SlayerScreen.Hit(x - 4, y, w + 8, 20, () -> {
         if (open) {
            OPEN.remove(idx);
         } else {
            OPEN.add(idx);
         }
      }));
      return y + (open ? 26 : 23);
   }

   private static final String[] CHEV_RIGHT = {"x....", ".x...", "..x..", ".x...", "x...."};
   private static final String[] CHEV_DOWN = {"x...x", ".x.x.", "..x..", ".....", "....."};
   /** 10×10-Pixel-Icons je Bereich (scharf statt Unicode-Zeichen). */
   private static final String[][] ICONS = {
      {"...xx.....", ".xx..xx...", ".x....x...", "x..xx..x..", "x..xx..x..", ".x....x...", ".xx..xx...", "...xx.....", "..........", ".........."},
      {"xxxxxxxxx.", "x.......x.", "x.xx....x.", "x.......x.", "x.xxxx..x.", "xxxxxxxxx.", "....x.....", "..xxxxx...", "..........", ".........."},
      {".xxxxxxx..", "x.......x.", "x.x...x.x.", "x.......x.", "x...x...x.", "x.......x.", "x.x...x.x.", "x.......x.", ".xxxxxxx..", ".........."},
      {"....x.....", "....x.....", "...xxx....", "xxxxxxxxx.", ".xxxxxxx..", "..xxxxx...", "..xx.xx...", ".xx...xx..", "..........", ".........."},
      {".xx...xx..", "x..x.x..x.", "x..x.x..x.", ".xx...xx..", "..........", "xxxx.xxxx.", "xxxx.xxxx.", "xxxx.xxxx.", "..........", ".........."},
      {".x........", ".xxx......", ".xxxxx....", ".xxxxxxx..", ".xxxxx....", ".xxx......", ".x........", "..........", "..........", ".........."},
      {"....x.....", "...x.x....", "..x...x...", ".x..x..x..", "x..xxx..x.", ".x..x..x..", "..x...x...", "...x.x....", "....x.....", ".........."}
   };

   private static void icon(GuiGraphicsExtractor g, int idx, int x, int y, int col) {
      if (idx >= 0 && idx < ICONS.length) {
         mask(g, ICONS[idx], x, y, col);
      }
   }

   private static void mask(GuiGraphicsExtractor g, String[] m, int x, int y, int col) {
      for (int r = 0; r < m.length; r++) {
         String row = m[r];
         int c = 0;
         while (c < row.length()) {
            if (row.charAt(c) != 'x') {
               c++;
               continue;
            }
            int s0 = c;
            while (c < row.length() && row.charAt(c) == 'x') {
               c++;
            }
            Boxes.add(x + s0, y + r, x + c, y + r + 1, col);
         }
      }
      Boxes.flush(g);
   }

   private void switchAt(GuiGraphicsExtractor g, int x, int y, boolean on, boolean enabled) {
      net.skynet.common.Chrome.switchAt(g, x + 1, y + 1, on, enabled, AC);
   }

   private int rowBase(GuiGraphicsExtractor g, int x, int y, int w, String label, String desc, boolean enabled, boolean hov, int ctrlW) {
      int h = 26;
      net.skynet.common.Chrome.rowBox(g, x - 4, y, w + 8, h - 2, false, hov && enabled, AC);

      int tw = w - ctrlW - 8;
      if (label.startsWith("↳ ")) {
         label = label.substring(2);
         int lc = Theme.alpha(-18905, enabled ? 150 : 70);
         g.fill(x - 6, y - 2, x - 5, y + 7, lc);
         g.fill(x - 6, y + 6, x - 1, y + 7, lc);
      }
      g.text(this.font, Theme.fit(this.font, label, tw), x + 2, y + 3, enabled ? -1446409 : -10656384, false);
      g.text(this.font, Theme.fit(this.font, desc, tw), x + 2, y + 14, enabled ? -10656384 : Theme.alpha(-10656384, 128), false);
      return h;
   }

   private int optRow(GuiGraphicsExtractor g, int x, int y, int w, String label, String desc, boolean on, boolean enabled, int mx, int my, Runnable r) {
      boolean hov = this.over(mx, my, x - 4, y, w + 8, 24);
      int h = this.rowBase(g, x, y, w, label, desc, enabled, hov, 26);
      this.switchAt(g, x + w - 24, y + 6, on, enabled);
      if (enabled) {
         this.hits.add(new SlayerScreen.Hit(x - 4, y, w + 8, h - 2, () -> {
            r.run();
            Config.save();
         }));
      }

      return y + h;
   }

   private int segWidth(String[] opts) {
      int total = 4;

      for (String o : opts) {
         total += this.font.width(o) + 12;
      }

      return total;
   }

   private int segRow(GuiGraphicsExtractor g, int x, int y, int w, String label, String desc, String[] opts, int sel, boolean enabled, IntConsumer on) {
      int sum = this.segWidth(opts) - 4 - opts.length * 12;
      // schmale Spalte: Abstände verkleinern statt über den Rand zu laufen
      int pad = Math.max(2, Math.min(12, (w - 6 - sum) / opts.length));
      int sw = 4 + sum + pad * opts.length;
      boolean below = sw + Math.max(this.font.width(label), 60) + 16 > w;
      int h = this.rowBase(g, x, y, w, label, desc, enabled, false, below ? 0 : sw);
      int bx = below ? x + 2 : x + w - sw;
      int by = below ? y + h - 2 : y + 3;
      Theme.box(g, bx, by, sw, 18, -15393746, -14735552);
      int cx = bx + 2;

      for (int i = 0; i < opts.length; i++) {
         int ow = this.font.width(opts[i]) + pad;
         if (i == sel) {
            Theme.round(g, cx, by + 2, ow, 14, enabled ? -18905 : -13945515);
         }

         g.text(this.font, opts[i], cx + pad / 2, by + 5, i == sel ? -16316145 : (enabled ? -7892824 : -10656384), false);
         int idx = i;
         if (enabled) {
            this.hits.add(new SlayerScreen.Hit(cx, by + 2, ow, 14, () -> {
               on.accept(idx);
               Config.save();
            }));
         }

         cx += ow;
      }

      return y + h + (below ? 20 : 0);
   }

   private int stepRow(GuiGraphicsExtractor g, int x, int y, int w, String label, String desc, String val, int mx, int my, Runnable minus, Runnable plus) {
      int vw = Math.max(this.font.width(val), this.font.width("ESC")) + 8;
      int cw = 18 + vw + 18;
      int h = this.rowBase(g, x, y, w, label, desc, true, false, cw);
      int cx = x + w - cw;
      int cy = y + 3;
      Theme.box(g, cx, cy, cw, 18, -15393746, -14735552);

      for (int k = 0; k < 2; k++) {
         int bx = k == 0 ? cx : cx + cw - 18;
         boolean hv = this.over(mx, my, bx, cy, 18, 18);
         if (hv) {
            Theme.round(g, bx + 1, cy + 1, 16, 16, -13945515);
         }

         g.centeredText(this.font, k == 0 ? "−" : "+", bx + 9, cy + 5, hv ? -10390 : -7892824);
         Runnable rr = k == 0 ? minus : plus;
         this.hits.add(new SlayerScreen.Hit(bx, cy, 18, 18, () -> {
            rr.run();
            Config.save();
         }));
      }

      g.centeredText(this.font, val, cx + cw / 2, cy + 5, -10390);
      return y + h;
   }

   private void card(GuiGraphicsExtractor g, int x, int y, int w, int h, String title, int accent) {
      net.skynet.common.Chrome.card(g, this.font, x, y, w, h, title, accent);
   }

   private void row(GuiGraphicsExtractor g, int x, int y, int w, String k, String v) {
      String val = Theme.fit(this.font, v, w * 2 / 3);
      g.text(this.font, Theme.fit(this.font, k, w - this.font.width(val) - 6), x, y, -7892824, false);
      g.text(this.font, val, x + w - this.font.width(val), y, -1446409, false);
   }

   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      long perf0 = System.nanoTime();
      this.render0(g, rmx, rmy, pt);
      net.skynet.Safe.took("screen: slayer menu tab " + this.tab, perf0);
   }

   private void render0(GuiGraphicsExtractor g, int rmx, int rmy, float pt) {
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      net.skynet.common.Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - net.skynet.common.Chrome.ease(this.opened)) * 14.0F);
      SlayerType t0 = Slayer.type != null ? Slayer.type : Slayer.lastType;
      double pr0 = Session.profit();
      double ph0 = Session.perHour(pr0);
      net.skynet.common.Chrome.header(g, this.font, this.W, "slayer", net.skynet.common.Chrome.stack(net.minecraft.world.item.Items.DIAMOND_SWORD),
         "Slayer", Theme.tr("Boss · Minibosse · RNG", "Boss · minibosses · RNG"), AC,
         Slayer.questActive ? (t0 == null ? "Quest" : t0.display + " " + Slayer.roman(Slayer.tier)) + " §8· §7" + Theme.tr("Quest aktiv", "quest active") : Theme.tr("§7Keine Quest aktiv", "§7No quest active"),
         new String[][]{{"Profit", (pr0 < 0 ? "-" : "") + Slayer.fmt(Math.abs(pr0))}, {"Coins/h", Double.isNaN(ph0) ? "–" : Slayer.fmt(ph0)}, {"Drops", String.valueOf(Config.D.drops.size())}},
         mx, my, this.adder());
      java.util.List<Object[]> foot = new java.util.ArrayList<>();
      foot.add(new Object[]{"★ Weekly Contest", (Runnable)() -> this.minecraft.gui.setScreen(new ContestScreen(this))});
      foot.add(new Object[]{Theme.tr("↺ Session zurücksetzen", "↺ Reset session"), (Runnable)Session::reset});
      foot.add(new Object[]{Theme.tr("✥ HUD bearbeiten", "✥ Edit HUD"), (Runnable)() -> this.minecraft.gui.setScreen(new HudEditScreen(this))});
      net.skynet.common.Chrome.footer(g, this.font, this.W, this.H, AC, mx, my, this.adder(), "slayer", foot, this::onClose);
      String[] tabs = new String[]{Theme.tr("RNG-Drops", "RNG drops"), Theme.tr("Alle Drops", "All drops"), Theme.tr("MF-Schmiede", "MF Forge"), "Session", Theme.tr("Analyse", "Analysis")};
      net.skynet.common.Chrome.Cols C = net.skynet.common.Chrome.cols(this.W, this.H);
      int top = C.top;
      // Alle Drops / MF-Schmiede: breite Karte über Live + Mitte, Einstellungen bleiben rechts
      if (this.tab == 4) {
         this.analysisTab(g, C.lx, top, C.lw + 12 + C.mw, C.ch, mx, my);
      } else if (this.tab == 3) {
         this.sessionTab(g, C.lx, top, C.lw + 12 + C.mw, C.ch, mx, my);
      } else if (this.tab == 2) {
         this.mfTab(g, C.lx, top, C.lw + 12 + C.mw, C.ch, mx, my);
      } else if (this.tab == 1) {
         this.dropsTab(g, C.lx, top, C.lw + 12 + C.mw, C.ch, mx, my);
      }
      {
         int lw = C.lw;
         int rw = C.rw;
         int lx = C.lx;
         int rx = C.rx;
         int ch = C.ch;
         SlayerType t = t0;
         int i = 0;
         if (this.tab == 0) {
         this.card(g, lx, top, lw, ch, Theme.tr("Live-Status", "Live status"), t != null ? t.color : -1750963);
         int x = lx + 12;
         int y = top + 26;
         int iw = lw - 24;
         int tc = t != null ? t.color : -1750963;
         Theme.round(g, x, y - 2, iw, 26, Theme.alpha(tc, 30));
         g.fill(x, y, x + 2, y + 22, tc);
         String head = t == null ? "Slayer" : t.display + (Slayer.questActive ? " " + Slayer.roman(Slayer.tier) : "");
         Theme.big(g, this.font, head, x + 8, y + 1, 1.3F, -1446409);
         boolean live = Slayer.questActive;
         int dot = live ? (Slayer.status == Slayer.Status.BOSS ? -1750963 : 0xFF3CFF5A) : -10656384;
         Theme.round(g, x + 8, y + 15, 5, 5, dot);
         String sub = live ? Theme.tr("Quest aktiv", "Quest active") : Theme.tr("Keine Quest aktiv", "No quest active");
         g.text(this.font, sub, x + 16, y + 14, -7892824, false);
         y += 32;

         String status = switch (Slayer.status) {
            case GRINDING -> Slayer.progress.isEmpty() ? Theme.tr("Mobs töten", "Killing mobs") : Slayer.progress;
            case BOSS -> Theme.tr("Boss ist da!", "Boss spawned!");
            case SLAIN -> Theme.tr("Boss besiegt", "Boss slain");
            default -> "–";
         };
         this.row(g, x, y, iw, "Status", status);
         y += 12;
         Entities.Target b = Entities.ownBoss;
         this.row(
            g,
            x,
            y,
            iw,
            Theme.tr("Dein Boss", "Your boss"),
            b == null ? "–" : b.name + (b.hp.isEmpty() ? "" : " · " + b.hp) + (b.timer.isEmpty() ? "" : " · " + b.timer)
         );
         y += 12;
         this.row(g, x, y, iw, Theme.tr("Kills (gesamt / Sitzung)", "Kills (total / session)"), Slayer.kills(t) + " / " + Slayer.sessionKills);
         y += 12;
         if (t != null) {
            Config.Stat s = Config.stat(t);
            String lv = s.level < 0
               ? "–"
               : "LVL "
                  + s.level
                  + (s.xp >= 0L ? String.format(Locale.ROOT, " · %,d XP", s.xp) : "")
                  + (s.maxed ? " · MAX" : (s.toNext >= 0L ? String.format(Locale.ROOT, Theme.tr(" · noch %,d", " · %,d to go"), s.toNext) : ""));
            this.row(g, x, y, iw, "Slayer-XP", lv);
            y += 12;
         }

         this.row(g, x, y, iw, Theme.tr("Letzter Kill", "Last kill"), Theme.secs(Slayer.lastKillMs));
         y += 12;
         this.row(
            g,
            x,
            y,
            iw,
            Theme.tr("Ø / Bestzeit (diese Stufe)", "Avg / best (this tier)"),
            Theme.secs(Slayer.avgKill(t, Slayer.tier)) + " / " + Theme.secs(Slayer.bestKill(t, Slayer.tier))
         );
         y += 12;
         Config.Stat rs = t == null ? null : Config.stat(t);
         if (rs != null && rs.rngGoal > 0L && rs.rngStored >= 0L) {
            double k = Math.min(1.0, rs.rngStored / (double)rs.rngGoal);
            String lbl = "RNG Meter" + (rs.rngItem == null || rs.rngItem.isEmpty() ? "" : " · " + rs.rngItem);
            this.row(g, x, y, iw, Theme.fit(this.font, lbl, iw - 40), String.format(Locale.ROOT, "%.1f%%", k * 100.0));
            y += 11;
            Theme.round(g, x, y, iw, 4, Theme.alpha(-13945515, 200));
            Theme.round(g, x, y, Math.max(4, (int)(iw * k)), 4, k >= 1.0 ? 0xFF3CFF5A : -18905);
            y += 9;
         } else {
            this.row(g, x, y, iw, "RNG Meter", Slayer.rngMeter.isEmpty() ? "–" : Slayer.rngMeter + " XP");
            y += 12;
         }

         // Session auf einen Blick
         y += 4;
         int tw3 = (iw - 8) / 3;
         double pr = Session.profit();
         double ph = Session.perHour(pr);
         double kh = Session.perHour(Session.kills());
         String[][] tiles = {
            {Theme.tr("Profit", "Profit"), (pr < 0 ? "-" : "") + Slayer.fmt(Math.abs(pr))},
            {Theme.tr("Coins/h", "Coins/h"), Double.isNaN(ph) ? "–" : Slayer.fmt(ph)},
            {Theme.tr("Bosse/h", "Bosses/h"), Double.isNaN(kh) ? "–" : String.format(Locale.ROOT, "%.1f", kh)}
         };
         for (int k = 0; k < 3; k++) {
            int bx = x + k * (tw3 + 4);
            Theme.box(g, bx, y, tw3, 26, -15393746, -14735552);
            g.text(this.font, tiles[k][0], bx + 5, y + 4, -10656384, false);
            int vc = k == 0 ? (pr < 0 ? -1750963 : 0xFF3CFF5A) : -1446409;
            g.text(this.font, Theme.fit(this.font, tiles[k][1], tw3 - 10), bx + 5, y + 15, vc, false);
         }
         y += 32;
         if (!Slayer.slayerLevel.isEmpty()) {
            g.text(this.font, Theme.fit(this.font, Slayer.slayerLevel, iw), x, y, -7892824, false);
            y += 12;
         }

         // Mitte: RNG-Drops
         this.card(g, C.mx, top, C.mw, ch, "", -18905); // Titel steht schon im gewählten Reiter (5 Reiter überdeckten ihn sonst)
         x = C.mx + 12;
         y = top + 26;
         iw = C.mw - 24;
         g.text(this.font, Theme.tr("RNG-DROPS", "RNG DROPS"), x, y, -10656384, false);
         String cnt = Config.D.drops.size() + Theme.tr(" gesamt", " total");
         g.text(this.font, cnt, x + iw - this.font.width(cnt), y, -10656384, false);
         y += 12;
         List<Config.Drop> ds = Config.D.drops;
         SimpleDateFormat df = DATE;
         int maxRows = Math.max(0, (top + ch - 12 - y) / 20);
         if (ds.isEmpty()) {
            g.text(this.font, Theme.tr("§8Noch keine – viel Glück!", "§8None yet – good luck!"), x, y + 4, -10656384, false);
         }

         i = ds.size() - 1;

         for (int n = 0; i >= 0 && n < maxRows; n++) {
            Config.Drop d = ds.get(i);
            int rc = SkyItems.rankColor(d.rank);
            Theme.round(g, x, y, iw, 18, Theme.alpha(rc, 24));
            g.fill(x, y + 1, x + 2, y + 17, rc);
            ItemTex.draw(g, d.id, d.name, x + 5, y + 1, 16, rc);
            g.text(this.font, Theme.fit(this.font, d.name, iw - 120), x + 25, y + 5, -1446409, false);
            String r = SkyItems.rankName(d.rank).replace(" DROP", "") + " §8" + (d.manual ? Theme.tr("nachgetragen", "added") : df.format(new Date(d.at)));
            g.text(this.font, r, x + iw - 4 - this.font.width(Theme.strip(r)), y + 5, rc, false);
            y += 20;
            i--;
         }

         }
         // Unter-Tabs in der Kopfzeile der Mitte bzw. der breiten Karte
         net.skynet.common.Chrome.subTabs(g, this.font, this.tab == 0 ? C.mx + C.mw : C.mx + C.mw, top, tabs, this.tab, AC, mx, my, this.adder(), ti -> {
            this.tab = ti;
            this.scroll = 0.0;
            if (ti == 2) {
               Profiles.loadMine(false);
            }
         });
         this.card(g, rx, top, rw, ch, Theme.tr("Einstellungen", "Settings"), -18905);
         i = top + 20;
         int clipBot = top + ch - 4;
         int hitStart = this.hits.size();
         g.enableScissor(rx + 1, i, rx + rw - 1, clipBot);
         int sx = rx + 12;
         int sy = top + 26 - (int)this.setScroll;
         int sw = rw - 24 - (this.setMax > 0 ? 6 : 0);
         String on = Theme.tr("an", "on");
         String off = Theme.tr("aus", "off");
         String[] modes = new String[]{"Case", Theme.tr("Glücksrad", "Wheel"), "Plinko", "Mixed"};
         sy = this.fold(
            g,
            sx,
            sy,
            sw,
            0,
            Theme.tr("Markierungen", "Markers"),
            "◆",
            (Config.D.markOwnBoss ? Theme.tr("Boss", "Boss") : "")
               + (Config.D.markMinibosses ? " · Minibosse" : "")
               + (Config.D.beam ? Theme.tr(" · Strahl", " · beam") : ""),
            mx,
            my
         );
         if (OPEN.contains(0)) {
            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Eigenen Boss markieren", "Highlight your boss"),
               Theme.tr("Umrandet deinen Slayer-Boss (auch durch Wände)", "Outlines your slayer boss (also through walls)"),
               Config.D.markOwnBoss,
               true,
               mx,
               my,
               () -> Config.D.markOwnBoss = !Config.D.markOwnBoss
            );
            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Bosse anderer Spieler", "Other players' bosses"),
               Theme.tr("Markiert auch fremde Slayer-Bosse", "Also marks other players' bosses"),
               Config.D.markOtherBosses,
               true,
               mx,
               my,
               () -> Config.D.markOtherBosses = !Config.D.markOtherBosses
            );
            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Lichtstrahl", "Light beam"),
               Theme.tr("Strahl in den Himmel über dem Boss", "Beam into the sky above the boss"),
               Config.D.beam,
               true,
               mx,
               my,
               () -> Config.D.beam = !Config.D.beam
            );
            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Namensschilder", "Name labels"),
               Theme.tr("HP und Name über markierten Mobs", "HP and name above marked mobs"),
               Config.D.labels,
               true,
               mx,
               my,
               () -> Config.D.labels = !Config.D.labels
            );
            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Minibosse markieren", "Highlight minibosses"),
               Theme.tr("Umrandet Minibosse in der Nähe", "Outlines minibosses nearby"),
               Config.D.markMinibosses,
               true,
               mx,
               my,
               () -> Config.D.markMinibosses = !Config.D.markMinibosses
            );
            if (Config.D.markMinibosses) {
               sy = this.optRow(
                  g,
                  sx + 10,
                  sy,
                  sw - 10,
                  Theme.tr("↳ Miniboss-Alarm", "↳ Miniboss alert"),
                  Theme.tr("Titel und Sound, wenn einer spawnt", "Title and sound when one spawns"),
                  Config.D.minibossAlert,
                  true,
                  mx,
                  my,
                  () -> Config.D.minibossAlert = !Config.D.minibossAlert
               );
               sy = this.optRow(
                  g,
                  sx + 10,
                  sy,
                  sw - 10,
                  Theme.tr("↳ Linie zum Miniboss", "↳ Line to miniboss"),
                  Theme.tr("Vom Fadenkreuz zum Miniboss", "From your crosshair to the miniboss"),
                  Config.D.minibossTracer,
                  true,
                  mx,
                  my,
                  () -> Config.D.minibossTracer = !Config.D.minibossTracer
               );
            }

            sy += 6;
         }

         sy = this.fold(
            g,
            sx,
            sy,
            sw,
            1,
            "HUD",
            "▣",
            (Config.D.statsPanel ? "Stats" : "")
               + (Config.D.hud ? Theme.tr(" · Quest", " · quest") : "")
               + Theme.tr(" · Größe ", " · size ")
               + Config.D.hudScale,
            mx,
            my
         );
         if (OPEN.contains(1)) {
            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Stats-Panel", "Stats panel"),
               Theme.tr("Level, XP, Kills und Drops oben rechts", "Level, XP, kills and drops in the top right"),
               Config.D.statsPanel,
               true,
               mx,
               my,
               () -> Config.D.statsPanel = !Config.D.statsPanel
            );
            if (Config.D.statsPanel) {
               sy = this.optRow(
                  g,
                  sx + 10,
                  sy,
                  sw - 10,
                  Theme.tr("↳ Auch ohne Quest", "↳ Also without a quest"),
                  Theme.tr("Panel bleibt sichtbar, wenn keine Quest läuft", "Panel stays visible with no active quest"),
                  Config.D.statsAlways,
                  true,
                  mx,
                  my,
                  () -> Config.D.statsAlways = !Config.D.statsAlways
               );
            }

            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Boss-Leiste oben", "Boss bar on top"),
               Theme.tr("Boss-HP oben in der Mitte, sonst Quest-Fortschritt", "Boss HP top center, otherwise quest progress"),
               Config.D.bossBar,
               true,
               mx,
               my,
               () -> Config.D.bossBar = !Config.D.bossBar
            );
            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Session-Chart", "Session chart"),
               Theme.tr("Profit-Verlauf, Coins/h und Bosse/h unter dem Quest-Kasten", "Profit curve, coins/h and bosses/h below the quest box"),
               Config.D.profitChart,
               true,
               mx,
               my,
               () -> Config.D.profitChart = !Config.D.profitChart
            );
            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Slayer-Deko", "Slayer decor"),
               Theme.tr("Zombieköpfe, Spinnennetze, Flammen … je nach Slayer", "Zombie heads, cobwebs, flames … per slayer"),
               Config.D.hudDeco,
               true,
               mx,
               my,
               () -> Config.D.hudDeco = !Config.D.hudDeco
            );

            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Quest-Kasten", "Quest box"),
               Theme.tr("Fortschritt der aktuellen Quest", "Progress of the current quest"),
               Config.D.hud,
               true,
               mx,
               my,
               () -> Config.D.hud = !Config.D.hud
            );
            if (Config.D.hud) {
               sy = this.segRow(
                  g,
                  sx + 10,
                  sy,
                  sw - 10,
                  Theme.tr("↳ Ecke", "↳ Corner"),
                  Theme.tr("Wo der Quest-Kasten sitzt", "Where the quest box sits"),
                  new String[]{"↖", "↗", "↙", "↘"},
                  Config.D.hudCorner,
                  true,
                  ix -> Config.D.hudCorner = ix
               );
            }

            sy = this.stepRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Größe", "Size"),
               Theme.tr("Skalierung von Panel und Kasten (1–4)", "Scale of panel and box (1–4)"),
               String.valueOf(Config.D.hudScale),
               mx,
               my,
               () -> Config.D.hudScale = Math.max(1, Config.D.hudScale - 1),
               () -> Config.D.hudScale = Math.min(4, Config.D.hudScale + 1)
            );
            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Bei Pause ausblenden", "Hide when idle"),
               Theme.tr("Versteckt das HUD, wenn du länger nichts für die Quest tust", "Hides the HUD when you stop working on the quest"),
               Config.D.hideIdle,
               true,
               mx,
               my,
               () -> Config.D.hideIdle = !Config.D.hideIdle
            );
            sy += 6;
         }

         boolean sp = Config.D.spin;
         sy = this.fold(
            g,
            sx,
            sy,
            sw,
            2,
            Theme.tr("RNG-Spin", "RNG spin"),
            "✦",
            !sp
               ? off
               : modes[Math.max(0, Math.min(3, Config.D.gambleMode))]
                  + " · "
                  + Config.D.spinSec
                  + " s · "
                  + Theme.tr("ab ", "from ")
                  + new String[]{"RARE", "VERY", "CRAZY", "RNGESUS"}[Math.max(0, Math.min(3, Config.D.minRank - 1))]
                  + (Config.D.minRankBy.isEmpty() ? "" : Theme.tr(" · je Slayer", " · per slayer")),
            mx,
            my
         );
         if (OPEN.contains(2)) {
            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Spin bei RNG-Drops", "Spin on RNG drops"),
               Theme.tr("Glücksspiel-Animation, wenn du einen seltenen Drop bekommst", "Gambling animation when you get a rare drop"),
               sp,
               true,
               mx,
               my,
               () -> Config.D.spin = !Config.D.spin
            );
            if (sp) {
               sy = this.segRow(
                  g,
                  sx,
                  sy,
                  sw,
                  Theme.tr("Animation", "Animation"),
                  Theme.tr("Mixed = jedes Mal zufällig", "Mixed = random each time"),
                  modes,
                  Config.D.gambleMode,
                  true,
                  ix -> Config.D.gambleMode = ix
               );
               sy = this.segRow(
                  g,
                  sx,
                  sy,
                  sw,
                  Theme.tr("Ab Seltenheit", "From rarity"),
                  Theme.tr("Nur so seltene oder seltenere Drops drehen", "Only drops this rare or rarer spin"),
                  new String[]{"RARE", "VERY", "CRAZY", "RNGESUS"},
                  Config.D.minRank - 1,
                  true,
                  ix -> Config.D.minRank = ix + 1
               );
               g.text(this.font, Theme.tr("JE SLAYER", "PER SLAYER"), sx + 2, sy + 2, -10656384, false);
               sy += 13;
               String[] per = {"Global", "RARE", "VERY", "CRAZY", "RNG"};
               for (SlayerType st3 : SlayerType.values()) {
                  Integer cur = Config.D.minRankBy.get(st3.name());
                  int selIx = cur == null ? 0 : Math.max(0, Math.min(4, cur));
                  sy = this.segRow(
                     g,
                     sx + 10,
                     sy,
                     sw - 10,
                     "↳ " + st3.mob,
                     selIx == 0 ? Theme.tr("wie global", "same as global") : Theme.tr("eigene Schwelle", "own threshold"),
                     per,
                     selIx,
                     true,
                     ix -> {
                        if (ix == 0) {
                           Config.D.minRankBy.remove(st3.name());
                        } else {
                           Config.D.minRankBy.put(st3.name(), ix);
                        }
                     }
                  );
               }
               sy = this.stepRow(
                  g,
                  sx,
                  sy,
                  sw,
                  Theme.tr("Dauer", "Length"),
                  Theme.tr("Sekunden, bis das Ergebnis steht", "Seconds until the result"),
                  Config.D.spinSec + " s",
                  mx,
                  my,
                  () -> Config.D.spinSec = Math.max(3, Config.D.spinSec - 1),
                  () -> Config.D.spinSec = Math.min(15, Config.D.spinSec + 1)
               );
               sy = this.stepRow(
                  g,
                  sx,
                  sy,
                  sw,
                  Theme.tr("Teaser-Chance", "Tease chance"),
                  Theme.tr("Wie oft ein besserer Drop knapp neben dem Gewinn liegt", "How often a better drop lands just next to the win"),
                  Config.D.teaseChance + " %",
                  mx,
                  my,
                  () -> Config.D.teaseChance = Math.max(0, Config.D.teaseChance - 10),
                  () -> Config.D.teaseChance = Math.min(100, Config.D.teaseChance + 10)
               );
               sy = this.stepRow(
                  g,
                  sx,
                  sy,
                  sw,
                  Theme.tr("Automatisch schließen", "Auto close"),
                  Theme.tr("Sekunden nach dem Ergebnis (ESC = nur von Hand)", "Seconds after the result (ESC = manually only)"),
                  Config.D.autoCloseSec == 0 ? "ESC" : Config.D.autoCloseSec + " s",
                  mx,
                  my,
                  () -> Config.D.autoCloseSec = Math.max(0, Config.D.autoCloseSec - 1),
                  () -> Config.D.autoCloseSec = Math.min(15, Config.D.autoCloseSec + 1)
               );
               sy = this.optRow(
                  g,
                  sx,
                  sy,
                  sw,
                  Theme.tr("Chat ausblenden", "Hide chat"),
                  Theme.tr("Kein Chat während des Spins (keine Spoiler)", "No chat while spinning (no spoilers)"),
                  Config.D.hideChatOnSpin,
                  true,
                  mx,
                  my,
                  () -> Config.D.hideChatOnSpin = !Config.D.hideChatOnSpin
               );
            }

            sy += 6;
         }

         sy = this.fold(
            g,
            sx,
            sy,
            sw,
            3,
            Theme.tr("Show & Mystery", "Show & mystery"),
            "★",
            sp && Config.D.reveal
               ? "Show"
                  + (Config.D.mystery ? " · ?" + (Config.D.mysteryWin ? Theme.tr(" = Gewinn", " = win") : Theme.tr(" mit Teasern", " with teasers")) : "")
               : off,
            mx,
            my
         );
         if (OPEN.contains(3)) {
            if (!sp) {
               g.text(
                  this.font, Theme.tr("§8Erst „Spin bei RNG-Drops“ einschalten.", "§8Turn on \"Spin on RNG drops\" first."), sx + 2, sy + 2, -10656384, false
               );
            }

            if (!sp) {
               sy += 14;
            }

            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("RNGesus-/Golden-Show", "RNGesus/Golden show"),
               Theme.tr("Nach dem Spin eigene 3D-Szene je Slayer (R = weiter)", "After the spin: own 3D scene per slayer (R = skip)"),
               Config.D.reveal,
               sp,
               mx,
               my,
               () -> Config.D.reveal = !Config.D.reveal
            );
            if (sp && Config.D.reveal) {
               sy = this.optRow(
                  g,
                  sx + 10,
                  sy,
                  sw - 10,
                  Theme.tr("↳ Mystery-Spin (?)", "↳ Mystery spin (?)"),
                  Theme.tr("Bei jedem Spin sind RNGesus-/Golden-Drops „?“; ziehst du selbst einen, landet der Spin auf „?“", "On every spin RNGesus/golden drops show as \"?\"; if you hit one, the spin lands on \"?\""),
                  Config.D.mystery,
                  true,
                  mx,
                  my,
                  () -> Config.D.mystery = !Config.D.mystery
               );
               if (Config.D.mystery) {
                  sy = this.optRow(
                     g,
                     sx + 20,
                     sy,
                     sw - 20,
                     Theme.tr("↳ Spin landet auf „?“", "↳ Spin lands on \"?\""),
                     Theme.tr("An: Gewinn ist „?“, erst die Show verrät ihn. Aus: „?“ nur als Köder", "On: the win is \"?\", the show reveals it. Off: \"?\" only as bait"),
                     Config.D.mysteryWin,
                     true,
                     mx,
                     my,
                     () -> Config.D.mysteryWin = !Config.D.mysteryWin
                  );
               }
            }

            sy += 6;
         }

         sy = this.fold(
            g,
            sx,
            sy,
            sw,
            4,
            "Party",
            "♟",
            Theme.tr("Teilen ", "share ") + (Config.D.partySend ? on : off) + Theme.tr(" · Empfangen ", " · receive ") + (Config.D.partyRolls ? on : off),
            mx,
            my
         );
         if (OPEN.contains(4)) {
            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Eigene Drops teilen", "Share my drops"),
               Theme.tr("Meldet RNG-Drops im Party-Chat – Mitspieler sehen deinen Spin 1:1", "Posts RNG drops in party chat – members see your spin 1:1"),
               Config.D.partySend,
               true,
               mx,
               my,
               () -> Config.D.partySend = !Config.D.partySend
            );
            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Party-Drops empfangen", "Receive party drops"),
               Theme.tr("Spin, wenn ein Mitspieler mit SkyNet etwas dropt", "Spin when a member with SkyNet gets a drop"),
               Config.D.partyRolls,
               true,
               mx,
               my,
               () -> Config.D.partyRolls = !Config.D.partyRolls
            );
            if (Config.D.partyRolls) {
               sy = this.optRow(
                  g,
                  sx + 10,
                  sy,
                  sw - 10,
                  Theme.tr("↳ Mini-Spin", "↳ Mini spin"),
                  Theme.tr("Während deines Bosses klein im HUD statt Vollbild", "During your boss: small in the HUD instead of full screen"),
                  Config.D.miniSpin,
                  true,
                  mx,
                  my,
                  () -> Config.D.miniSpin = !Config.D.miniSpin
               );
               if (Config.D.miniSpin) {
                  sy = this.optRow(
                     g,
                     sx + 20,
                     sy,
                     sw - 20,
                     Theme.tr("↳ Immer klein", "↳ Always small"),
                     Theme.tr("Party-Drops immer klein (deine eigenen bleiben Vollbild)", "Party drops always small (your own stay full screen)"),
                     Config.D.miniAlways,
                     true,
                     mx,
                     my,
                     () -> Config.D.miniAlways = !Config.D.miniAlways
                  );
               }
            }

            sy = this.optRow(
               g,
               sx,
               sy,
               sw,
               Theme.tr("Slayer-XP über Köpfen", "Slayer XP above heads"),
               Theme.tr("Deine (3rd Person) und die von Party-Mitgliedern mit SkyNet", "Yours (3rd person) and party members with SkyNet"),
               Config.D.xpTags,
               true,
               mx,
               my,
               () -> Config.D.xpTags = !Config.D.xpTags
            );
            sy += 6;
         }

         sy = this.fold(
            g,
            sx,
            sy,
            sw,
            6,
            "Solver & Tracker",
            "",
            (Config.D.svenSolver ? "Sven" : "") + (Config.D.voidSolver ? " · Voidgloom" : "") + (Config.D.zealotHud ? " · Zealot" : ""),
            mx,
            my
         );
         if (OPEN.contains(6)) {
            sy = this.optRow(g, sx, sy, sw, "Sven T5 solver", Theme.tr("Zeigt, welchen Wolf du schlagen musst (Strahl, Kreis, Glow)", "Shows which wolf to hit (beam, circle, glow)"),
               Config.D.svenSolver, true, mx, my, () -> Config.D.svenSolver = !Config.D.svenSolver);
            sy = this.optRow(g, sx, sy, sw, "Voidgloom solver", Theme.tr("Beacons, Nukekubi-Köpfe, Hitshield und Laser-Phase", "Beacons, Nukekubi heads, hitshield and laser phase"),
               Config.D.voidSolver, true, mx, my, () -> Config.D.voidSolver = !Config.D.voidSolver);
            sy = this.optRow(g, sx, sy, sw, "Special Zealot tracker", Theme.tr("Kills seit Special, Chance, Eyes/h – erscheint beim Zealot-Farmen", "Kills since special, chance, eyes/h – shows while farming zealots"),
               Config.D.zealotHud, true, mx, my, () -> Config.D.zealotHud = !Config.D.zealotHud);
            if (Config.D.zealotHud) {
               this.pill(g, sx + 2, sy + 2, Theme.tr("Zealot-Fenster verschieben", "Move zealot window"), false, mx, my, () -> this.minecraft.gui.setScreen(new ZealotMoveScreen()));
               sy += 24;
            }
            sy += 6;
         }

         sy = this.fold(g, sx, sy, sw, 5, Theme.tr("Spin testen", "Test spin"), "▶", Theme.tr("Probedrop je Slayer", "Sample drop per slayer"), mx, my);
         if (OPEN.contains(5)) {
            int px = sx;

            for (SlayerType st2 : SlayerType.values()) {
               String lbl = st2.mob;
               int pw = this.font.width(lbl) + 16;
               if (px + pw > rx + rw - 12) {
                  px = sx;
                  sy += 22;
               }

               px += this.pill(g, px, sy, lbl, false, mx, my, () -> {
                  this.onClose();
                  Drops.simulate(st2);
               }) + 4;
            }

            sy += 22;
         }

         sy += 30;
         if (sy < top + ch - 24) {
            g.text(this.font, "§8" + Slayer.debug, sx, top + ch - 24, -10656384, false);
            g.text(this.font, "§8" + Entities.info, sx, top + ch - 13, -10656384, false);
         }

         g.disableScissor();
         this.setMax = Math.max(0, sy - 8 + (int)this.setScroll - clipBot);
         if (this.setScroll > this.setMax) {
            this.setScroll = this.setMax;
         }

         for (int ix = this.hits.size() - 1; ix >= hitStart; ix--) {
            SlayerScreen.Hit h = this.hits.get(ix);
            if (h.y() < i || h.y() + h.h() > clipBot) {
               this.hits.remove(ix);
            }
         }

         if (this.setMax > 0) {
            int track = clipBot - i - 8;
            int th = Math.max(16, track * track / (track + this.setMax));
            int ty = i + 4 + (int)((track - th) * (this.setScroll / this.setMax));
            g.fill(rx + rw - 6, i + 4, rx + rw - 4, clipBot - 4, Theme.alpha(-13945515, 96));
            g.fill(rx + rw - 6, ty, rx + rw - 4, ty + th, Theme.alpha(-18905, 170));
         }

         g.pose().popMatrix();
         super.extractRenderState(g);
      }
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      double mx = e.x() * this.f;
      double my = e.y() * this.f;

      for (int i = this.hits.size() - 1; i >= 0; i--) {
         SlayerScreen.Hit h = this.hits.get(i);
         if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }

      return super.mouseClicked(e, doubled);
   }

   public boolean mouseScrolled(double mx, double my, double h, double v) {
      net.skynet.common.Chrome.Cols C = net.skynet.common.Chrome.cols(this.W, this.H);
      if (this.tab == 0 || mx * this.f >= C.rx) {
         this.setScroll = Math.max(0.0, Math.min(this.setMax, this.setScroll - v * 30.0));
         return true;
      }

      if (this.tab != 1 && this.tab != 2 && this.tab != 3 && this.tab != 4) {
         return super.mouseScrolled(mx, my, h, v);
      }

      this.scroll = Math.max(0.0, Math.min(this.maxScroll, this.scroll - v * 30.0));
      return true;
   }

   private void mfIcon(GuiGraphicsExtractor g, String id, String name, String alt, int x, int y, int size) {
      if (alt != null && ItemTex.source(id, name) == null) {
         net.minecraft.resources.Identifier rid = net.minecraft.resources.Identifier.tryParse(alt.contains(":") ? alt : "minecraft:" + alt);
         if (rid != null && net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(rid)) {
            net.minecraft.world.item.ItemStack st = new net.minecraft.world.item.ItemStack(
               (net.minecraft.world.item.Item)net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(rid)
            );
            if (alt.contains("enchanted_book")) {
               st.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            }

            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().scale(size / 16.0F, size / 16.0F);
            g.item(st, 0, 0);
            g.pose().popMatrix();
            return;
         }
      }

      ItemTex.draw(g, id, name, x, y, size, -1446409);
   }

   private void mfTab(GuiGraphicsExtractor g, int x0, int y0, int w, int h, int mx, int my) {
      Profiles.Prof p = Profiles.mine;
      long nowMs = System.currentTimeMillis();
      if (this.mfRows == null || this.mfFor != p || nowMs - this.mfAt >= 2000L) {
         this.mfRows = MfForge.rows(p);
         this.mfFor = p;
         this.mfAt = nowMs;
      }

      String st = Profiles.mineLoading ? Theme.tr(" · lade Profil…", " · loading profile…") : (p == null ? " · " + Profiles.mineStatus : "");
      this.card(g, x0, y0, w, h, Theme.tr("Billigstes MF zuerst", "Cheapest MF first") + st, -1750963);
      int cx0 = x0 + 12;
      int iw = w - 24;
      // Zusammenfassung
      double got = 0.0;
      double open = 0.0;
      MfForge.Row best = null;

      for (MfForge.Row r : this.mfRows) {
         if (r.have()) {
            got += r.mf();
         } else if (r.group() != 1) {
            open += r.mf();
            if (r.perMf() < Double.MAX_VALUE && (best == null || r.perMf() < best.perMf())) {
               best = r;
            }
         }
      }

      int sy = y0 + 24;
      Theme.round(g, cx0, sy, iw, 18, Theme.alpha(-1750963, 18));
      String s1 = Theme.tr("Aktiv/erledigt: ", "Active/done: ") + "§b+" + MfForge.fmt(got) + " MF";
      String s2 = Theme.tr("§7  ·  noch möglich: ", "§7  ·  still possible: ") + "§b+" + MfForge.fmt(open) + " MF";
      String s3 = best == null ? "" : Theme.tr("§7  ·  bester Deal: §6", "§7  ·  best deal: §6") + best.name() + " §8(" + Fmt.coins(best.perMf()) + "/MF)";
      String age = Theme.tr("Profil: ", "Profile: ") + Profiles.mineLabel();
      int aw = this.font.width(age) + 16;
      net.skynet.common.Chrome.pill(g, this.font, cx0 + iw - aw, sy, age, false, AC, mx, my, this.adder(), () -> Profiles.loadMine(true));
      g.text(this.font, Theme.fit(this.font, s1 + s2 + s3, iw - 18 - aw), cx0 + 6, sy + 5, -1446409, false);
      int cMf = cx0 + iw - 340;
      int cCost = cx0 + iw - 285;
      int cPer = cx0 + iw - 220;
      int cSt = cx0 + iw - 140;
      int head = sy + 24;
      g.text(this.font, Theme.tr("Quelle", "Source"), cx0 + 24, head, -10656384, false);
      g.text(this.font, "+MF", cMf, head, -10656384, false);
      g.text(this.font, Theme.tr("Kosten", "Cost"), cCost, head, -10656384, false);
      g.text(this.font, "Coins / MF", cPer, head, -18905, false);
      g.text(this.font, "Status", cSt, head, -10656384, false);
      int top = head + 12;
      int bottom = y0 + h - 8;
      g.enableScissor(cx0, top, cx0 + iw, bottom);
      int y = top - (int)this.scroll;
      int sec = -1;
      String[] secName = new String[]{
         Theme.tr("FEHLT NOCH · billigstes zuerst", "MISSING · cheapest first"),
         Theme.tr("ZEITLICH · Cookie & Tränke", "TIMED · cookie & potions"),
         Theme.tr("ERLEDIGT", "DONE")
      };
      int[] secCol = new int[]{-1750963, -18905, -11141291};

      for (MfForge.Row r : this.mfRows) {
         int s = MfForge.section(r);
         if (s != sec) {
            sec = s;
            y += 4;
            if (y + 10 > top && y < bottom) {
               int lw = this.font.width(secName[s]) + 6;
               g.text(this.font, secName[s], cx0, y, secCol[s], false);
               g.fill(cx0 + lw, y + 4, cx0 + iw, y + 5, Theme.alpha(secCol[s], 70));
            }

            y += 13;
         }

         boolean pieces = r.pieces() != null && !r.pieces().isEmpty();
         int rh = pieces ? 36 : 24;
         if (y + rh > top && y < bottom) {
            boolean done = s == 2;
            int stateCol = switch (r.state()) {
               case 1 -> -11141291;
               case 2 -> -18905;
               case 3 -> -11141291;
               default -> r.slayerOnly() ? -1750963 : -10656384;
            };
            Theme.round(g, cx0, y, iw, rh - 3, Theme.alpha(done ? -7892824 : stateCol, done ? 10 : 20));
            // Verbrauchbare Items: ganze Zeile anklickbar = manuell abhaken (API liefert die Felder nicht)
            if (MfForge.toggleable(r) && y >= top && y + rh - 3 <= bottom) {
               String tid = r.id();
               this.hits.add(new SlayerScreen.Hit(cx0, y, iw, rh - 3, () -> {
                  MfForge.toggleManual(tid);
                  this.mfRows = null;
               }));
               if (mx >= cx0 && mx < cx0 + iw && my >= y && my < y + rh - 3) {
                  Theme.round(g, cx0, y, iw, rh - 3, Theme.alpha(-1, 14));
               }
            }
            g.fill(cx0, y + 1, cx0 + 2, y + rh - 4, Theme.alpha(stateCol, done ? 110 : 255));
            this.mfIcon(g, r.id(), r.name(), r.alt(), cx0 + 5, y + 2, 16);
            int nc = done ? -7892824 : (r.slayerOnly() ? -1750963 : -1446409);
            int nameW = cMf - cx0 - 32;
            String nm = r.name() + (r.slayerOnly() ? Theme.tr(" §8· nur Slayer", " §8· slayer only") : "");
            g.text(this.font, Theme.fit(this.font, nm, nameW), cx0 + 25, y + 2, nc, false);
            g.text(this.font, Theme.fit(this.font, r.note(), nameW), cx0 + 25, y + 11, -10656384, false);
            if (pieces) {
               int px = cx0 + 25;

               for (MfForge.Piece pc : r.pieces()) {
                  String lvl = pc.level() < 0 ? "–" : (pc.level() >= 5 ? "V ✔" : (pc.level() > 0 ? pc.level() + "" : "✖"));
                  int lc = pc.level() < 0 ? -10656384 : (pc.level() >= 5 ? -11141291 : (pc.level() > 0 ? -18905 : -43691));
                  if (pc.id() != null) {
                     ItemTex.draw(g, pc.id(), pc.name(), px, y + 21, 10, lc);
                  } else {
                     Theme.round(g, px, y + 21, 10, 10, Theme.alpha(-10656384, 40));
                  }

                  String t = pc.slot() + " " + lvl;
                  g.text(this.font, t, px + 12, y + 22, lc, false);
                  px += 14 + this.font.width(t) + 10;
               }
            }

            g.text(this.font, "+" + MfForge.fmt(r.mf()), cMf, y + 7, done ? -10656384 : -10696449, false);
            g.text(this.font, r.coins() > 0.0 ? Fmt.coins(r.coins()) : "—", cCost, y + 7, -7892824, false);
            g.text(this.font, r.perMf() < Double.MAX_VALUE ? Fmt.coins(r.perMf()) : "—", cPer, y + 7, done ? -10656384 : -18905, false);
            String chip = r.status() == null || r.status().isEmpty()
               ? (r.state() == 0 ? Theme.tr("fehlt", "missing") : "")
               : r.status();
            if (!chip.isEmpty()) {
               chip = Theme.fit(this.font, chip, cx0 + iw - cSt - 14);
               int cw = this.font.width(chip) + 10;
               Theme.round(g, cSt, y + 4, cw, 13, Theme.alpha(stateCol, 46));
               g.text(this.font, chip, cSt + 5, y + 7, stateCol == -10656384 ? -7892824 : stateCol, false);
            }
         }

         y += rh;
      }

      g.disableScissor();
      this.maxScroll = Math.max(0, y + (int)this.scroll - bottom);
      if (this.scroll > this.maxScroll) {
         this.scroll = this.maxScroll;
      }

      String hint = Theme.tr(
         "Live: Tab-Liste (Cookie/Trank) & angezogene Rüstung · sonst Profil-API (bis 1 Min. alt) · Slayer-Kosten = Quest-Gebühren T4",
         "Live: tab list (cookie/potion) & worn armor · the rest from your profile (up to 6 h old) · slayer cost = T4 quest fees"
      );
      g.text(this.font, Theme.fit(this.font, hint, iw), cx0, y0 + h + 3, -10656384, false);
   }

   /** Session-Rückblick: Zeit, Kills, Profit, Drops dieser Sitzung samt Wert und „Bosse seit …“ je Slayer. */
   private SlayerType anaType;

   private static String oneIn(double p) {
      if (!(p > 0.0)) {
         return "–";
      }
      double n = 1.0 / p;
      return n < 10.0 ? String.format(java.util.Locale.ROOT, "1/%.1f", n) : "1/" + Slayer.fmt(Math.round(n));
   }

   private static String dur(double hours) {
      if (Double.isNaN(hours) || hours <= 0.0) {
         return "–";
      }
      if (hours < 1.0) {
         return Math.max(1, Math.round(hours * 60.0)) + "m";
      }
      if (hours < 48.0) {
         return String.format(java.util.Locale.ROOT, "%.1fh", hours);
      }
      return Math.round(hours / 24.0) + "d";
   }

   private int section(GuiGraphicsExtractor g, String lbl, int x, int y, int w) {
      g.text(this.font, lbl, x, y, -2263842, false);
      g.fill(x + this.font.width(lbl) + 6, y + 4, x + w, y + 5, Theme.alpha(-2263842, 90));
      return y + 14;
   }

   /** Analyse: Drop-Prognose, Pech-Meter, bester RNG-Meter (pro Slayer) und Slayer-Vergleich. */
   private void analysisTab(GuiGraphicsExtractor g, int x0, int y0, int w, int h, int mx, int my) {
      this.card(g, x0, y0, w, h, Theme.tr("Analyse · Chancen aus dem Wiki, mit deinen Drops geeicht", "Analysis · wiki odds, calibrated on your drops"), -1750963);
      int cx0 = x0 + 12;
      int top = y0 + 26;
      int bottom = y0 + h - 8;
      int iw = w - 24;
      List<SlayerType> played = new ArrayList<>();
      for (SlayerType t : SlayerType.values()) {
         if (Slayer.kills(t) > 0) {
            played.add(t);
         }
      }
      if (this.anaType == null || !played.contains(this.anaType)) {
         SlayerType m = SessionCard.mainSlayer();
         this.anaType = m != null && played.contains(m) ? m : (played.isEmpty() ? null : played.get(0));
      }
      g.enableScissor(cx0, top, cx0 + iw, bottom);
      int y = top - (int)this.scroll;
      if (this.anaType == null) {
         g.text(this.font, Theme.tr("§7Noch keine Slayer-Kills erfasst.", "§7No slayer kills recorded yet."), cx0, y + 2, -7892824, false);
         g.disableScissor();
         return;
      }
      // Slayer-Auswahl
      int bx = cx0;
      for (SlayerType t : played) {
         int bw = this.font.width(t.display) + 30;
         boolean sel = t == this.anaType;
         boolean hov = y >= top && this.over(mx, my, bx, y, bw, 20);
         Theme.round(g, bx, y, bw, 20, Theme.alpha(t.color, sel ? 70 : hov ? 40 : 18));
         if (sel) {
            g.fill(bx, y + 18, bx + bw, y + 20, t.color);
         }
         ItemTex.draw(g, t.iconId, null, bx + 4, y + 2, 16, t.color);
         g.text(this.font, t.display, bx + 24, y + 6, sel ? t.color : -7892824, sel);
         if (y >= top) {
            this.hits.add(new SlayerScreen.Hit(bx, y, bw, 20, () -> {
               this.anaType = t;
               this.scroll = 0.0;
            }));
         }
         bx += bw + 6;
      }
      y += 28;
      SlayerType t = this.anaType;
      int tier = Odds.tier(t);
      double f = Odds.factor(t);
      double kph = Odds.killsPerHour(t);
      String info = "T" + tier + " · " + Slayer.kills(t) + " Kills · "
         + (f > 1.0 ? Theme.tr("deine Chancen ≈ ", "your odds ≈ ") + String.format(java.util.Locale.ROOT, "%.2f", f) + Theme.tr("× Basis (inkl. Magic Find)", "× base (incl. Magic Find)")
            : Theme.tr("Basis-Chancen (zu wenig Daten zum Eichen)", "base odds (not enough data to calibrate)"))
         + (Double.isNaN(kph) ? "" : " · " + Math.round(kph) + Theme.tr(" Bosse/h", " bosses/h"));
      g.text(this.font, Theme.fit(this.font, info, iw), cx0, y, -7892824, false);
      y += 14;

      // Pech-Meter
      y = this.section(g, Theme.tr("PECH-METER", "BAD-LUCK METER"), cx0, y, iw);
      String[] heads = {Theme.tr("Irgendein Drop", "Any drop"), "Crazy Rare", "RNGesus", "Golden"};
      int[] ranks = {1, 3, 4, 5};
      int colW = (iw - 3 * 6) / 4;
      boolean guess = false;
      for (int c = 0; c < 4; c++) {
         int x = cx0 + c * (colW + 6);
         double p = Odds.chanceRank(t, ranks[c]);
         String v = Session.since(t, ranks[c]);
         guess |= p > 0.0 && v.startsWith("≈");
         long n = SessionCard.parse(v);
         int rc = c == 0 ? -1446409 : SkyItems.rankColor(ranks[c]);
         Theme.round(g, x, y, colW, 50, Theme.alpha(rc, 24));
         g.fill(x, y + 1, x + 2, y + 49, rc);
         g.text(this.font, heads[c], x + 7, y + 4, rc, false);
         if (!(p > 0.0)) {
            g.text(this.font, Theme.tr("§8kein solcher Drop", "§8no such drop"), x + 7, y + 20, -10656384, false);
            continue;
         }
         double u = n >= 0 ? Odds.unlucky(p, n) : 0.0;
         int uc = u < 0.5 ? -9765218 : (u < 0.8 ? -10390 : -38037);
         Theme.big(g, this.font, v, x + 7, y + 15, 1.15F, -1446409);
         String exp = "Ø " + Slayer.fmt(Math.round(1.0 / p));
         g.text(this.font, exp, x + colW - 6 - this.font.width(exp), y + 17, -7892824, false);
         int bw = colW - 14;
         g.fill(x + 7, y + 31, x + 7 + bw, y + 34, Theme.alpha(-1, 30));
         g.fill(x + 7, y + 31, x + 7 + Math.max(2, (int)(bw * u)), y + 34, uc);
         g.text(this.font, Theme.fit(this.font, Theme.tr("Pech: ", "Bad luck: ") + Math.round(u * 100.0) + "%", bw), x + 7, y + 38, uc, false);
      }
      y += 56;
      g.text(this.font, Theme.fit(this.font, Theme.tr("§8Pech = Anteil der Spieler, die nach so vielen Bossen schon einen Drop hätten · Ø = erwartete Bosse pro Drop",
         "§8Bad luck = share of players who would have a drop after this many bosses · Ø = expected bosses per drop"), iw), cx0, y, -10656384, false);
      if (guess) {
         y += 11;
         g.text(this.font, Theme.fit(this.font, Theme.tr("§8≈ = geschätzt, dieser Drop ist älter als die letzten 500 Bosse. Ab dem nächsten zählt die Mod genau",
            "§8≈ = estimated, that drop is older than the last 500 bosses. The next one is counted exactly"), iw), cx0, y, -10656384, false);
      }
      y += 14;

      // Drop-Prognose
      y = this.section(g, Theme.tr("DROP-PROGNOSE", "DROP FORECAST"), cx0, y, iw);
      int c1 = cx0 + Math.min(220, iw * 2 / 5);
      int cw = (cx0 + iw - c1) / 4;
      String[] ph = {Theme.tr("Chance", "Chance"), Theme.tr("Ø Bosse", "Avg bosses"), Theme.tr("Ø Zeit", "Avg time"), Theme.tr("nächste Std.", "next hour")};
      for (int c = 0; c < 4; c++) {
         g.text(this.font, ph[c], c1 + c * cw + cw - 6 - this.font.width(ph[c]), y, -7892824, false);
      }
      y += 12;
      List<Odds.Base> rows = new ArrayList<>();
      for (Odds.Base b : Odds.table(t)) {
         if (Odds.chance(t, b.name()) > 0.0) {
            rows.add(b);
         }
      }
      rows.sort((a, b) -> Double.compare(Odds.chance(t, a.name()), Odds.chance(t, b.name())));
      for (Odds.Base b : rows) {
         double p = Odds.chance(t, b.name());
         int rank = Math.max(1, Odds.rank(t, b.name()));
         int rc = SkyItems.rankColor(rank);
         Theme.round(g, cx0, y, iw, 18, Theme.alpha(rc, 18));
         g.fill(cx0, y + 1, cx0 + 2, y + 17, rc);
         ItemTex.draw(g, SkyItems.idOf(b.name()), b.name(), cx0 + 4, y + 1, 16, rc);
         g.text(this.font, Theme.fit(this.font, b.name(), c1 - cx0 - 30), cx0 + 24, y + 5, rc, false);
         String[] vals = {oneIn(p), Slayer.fmt(Math.round(1.0 / p)), Double.isNaN(kph) ? "–" : dur(1.0 / p / kph),
            Double.isNaN(kph) ? "–" : Math.round(Odds.within(p, kph) * 1000.0) / 10.0 + "%"};
         for (int c = 0; c < 4; c++) {
            g.text(this.font, vals[c], c1 + c * cw + cw - 6 - this.font.width(vals[c]), y + 5, c == 3 ? -10390 : -1446409, false);
         }
         y += 20;
      }
      y += 6;

      // Bester RNG-Meter
      y = this.section(g, Theme.tr("BESTER RNG-METER", "BEST RNG METER"), cx0, y, iw);
      List<Odds.MeterPick> picks = Odds.meterPicks(t);
      int shown = 0;
      boolean missingGoal = false;
      for (Odds.MeterPick mp : picks) {
         if (shown >= 6) {
            break;
         }
         shown++;
         int rc = SkyItems.rankColor(Math.max(1, Odds.rank(t, mp.base().name())));
         boolean best = shown == 1 && !Double.isNaN(mp.gainPerHour());
         Theme.round(g, cx0, y, iw, 18, Theme.alpha(best ? -10390 : rc, best ? 40 : 18));
         g.fill(cx0, y + 1, cx0 + 2, y + 17, best ? -10390 : rc);
         ItemTex.draw(g, SkyItems.idOf(mp.base().name()), mp.base().name(), cx0 + 4, y + 1, 16, rc);
         g.text(this.font, Theme.fit(this.font, (best ? "★ " : "") + mp.base().name(), c1 - cx0 - 30), cx0 + 24, y + 5, best ? -10390 : rc, false);
         String r;
         if (Double.isNaN(mp.goal())) {
            missingGoal = true;
            r = Theme.tr("§8Ziel unbekannt · Ø ", "§8goal unknown · avg ") + Slayer.fmt(Math.round(mp.eNo())) + Theme.tr(" Bosse", " bosses");
         } else {
            r = "Ø " + Slayer.fmt(Math.round(mp.eNo())) + " → " + Slayer.fmt(Math.round(mp.eMeter())) + Theme.tr(" Bosse", " bosses")
               + (Double.isNaN(mp.gainPerHour()) ? "" : " §8· §6+" + Slayer.fmt(mp.gainPerHour()) + "/h");
         }
         g.text(this.font, Theme.fit(this.font, r, cx0 + iw - c1), cx0 + iw - 6 - Math.min(this.font.width(r), cx0 + iw - c1), y + 5, -1446409, false);
         y += 20;
      }
      if (missingGoal) {
         g.text(this.font, Theme.fit(this.font, Theme.tr("§8Öffne einmal das RNG-Meter-Menü des Slayers, dann kennt SkyNet die XP-Ziele aller Drops.",
            "§8Open the slayer's RNG meter menu once so SkyNet learns every drop's XP goal."), iw), cx0, y, -10656384, false);
         y += 12;
      }
      y += 8;

      // Slayer-Vergleich
      y = this.section(g, Theme.tr("SLAYER-VERGLEICH · deine echten Zahlen", "SLAYER COMPARISON · your real numbers"), cx0, y, iw);
      List<Odds.Compare> cmp = Odds.compare();
      double maxH = 1.0;
      for (Odds.Compare c : cmp) {
         if (!Double.isNaN(c.perHour())) {
            maxH = Math.max(maxH, Math.abs(c.perHour()));
         }
      }
      String[] chd = {Theme.tr("Bosse/h", "Bosses/h"), Theme.tr("Profit/Boss", "Profit/boss"), "Coins/h"};
      int cc1 = cx0 + iw - 3 * 80;
      for (int c = 0; c < 3; c++) {
         g.text(this.font, chd[c], cc1 + c * 80 + 74 - this.font.width(chd[c]), y, -7892824, false);
      }
      y += 12;
      boolean first = true;
      for (Odds.Compare c : cmp) {
         int col = c.t().color;
         Theme.round(g, cx0, y, iw, 20, Theme.alpha(col, 20));
         if (!Double.isNaN(c.perHour()) && c.perHour() > 0.0) {
            int bw = (int)((cc1 - cx0 - 140) * Math.min(1.0, c.perHour() / maxH));
            g.fill(cx0 + 130, y + 8, cx0 + 130 + bw, y + 12, Theme.alpha(col, 160));
         }
         ItemTex.draw(g, c.t().iconId, null, cx0 + 4, y + 2, 16, col);
         g.text(this.font, (first && !Double.isNaN(c.perHour()) ? "★ " : "") + c.t().display + " T" + c.tier(), cx0 + 24, y + 6, col, true);
         String[] v = {Double.isNaN(c.kph()) ? "–" : String.valueOf(Math.round(c.kph())), (c.profitPerKill() < 0 ? "-" : "") + Slayer.fmt(Math.abs(c.profitPerKill())),
            Double.isNaN(c.perHour()) ? "–" : (c.perHour() < 0 ? "-" : "") + Slayer.fmt(Math.abs(c.perHour()))};
         for (int k = 0; k < 3; k++) {
            int vc = k == 2 ? (Double.isNaN(c.perHour()) || c.perHour() >= 0 ? -10390 : -38037) : -1446409;
            g.text(this.font, v[k], cc1 + k * 80 + 74 - this.font.width(v[k]), y + 6, vc, false);
         }
         first = false;
         y += 22;
      }
      g.text(this.font, Theme.fit(this.font, Theme.tr("§8Profit/Boss = alle Einnahmen − Quest-Kosten geteilt durch Kills · Bosse/h aus deinen echten Abständen zwischen Kills",
         "§8Profit/boss = all income − quest cost divided by kills · bosses/h from your real time between kills"), iw), cx0, y, -10656384, false);
      y += 14;

      g.disableScissor();
      this.maxScroll = Math.max(0, y + (int)this.scroll - bottom);
      if (this.scroll > this.maxScroll) {
         this.scroll = this.maxScroll;
      }
   }

   private void sessionTab(GuiGraphicsExtractor g, int x0, int y0, int w, int h, int mx, int my) {
      this.card(g, x0, y0, w, h, Theme.tr("Session · seit Spielstart bzw. /skynets session", "Session · since game start or /skynets session"), -1750963);
      int cx0 = x0 + 12;
      int top = y0 + 26;
      int bottom = y0 + h - 8;
      int iw = w - 24;
      g.enableScissor(cx0, top, cx0 + iw, bottom);
      int y = top - (int)this.scroll;

      // Session-Karte (Bild zum Teilen)
      {
         String bl = Theme.tr("✦ Session-Karte teilen", "✦ Share session card");
         int bw = this.font.width(bl) + 16;
         int bx = cx0 + iw - bw;
         boolean hov = y >= top && this.over(mx, my, bx, y, bw, 16);
         Theme.box(g, bx, y, bw, 16, hov ? Theme.alpha(-1750963, 90) : Theme.alpha(-1750963, 40), -1750963);
         g.text(this.font, bl, bx + 8, y + 4, hov ? -1 : -1446409, false);
         g.text(this.font, Theme.tr("§7Bild mit Drops, Profit und Pech-Meter · Strg+V in Discord", "§7Image with drops, profit and bad-luck meter · Ctrl+V in Discord"), cx0, y + 4, -7892824, false);
         if (y >= top) {
            this.hits.add(new SlayerScreen.Hit(bx, y, bw, 16, SessionCard::export));
         }
         y += 22;
      }

      // Kennzahlen
      List<Config.Drop> drops = Session.drops();
      double value = 0.0;
      for (Config.Drop d : drops) {
         if (d.value > 0.0) {
            value += d.value;
         }
      }
      double pr = Session.profit();
      double ph = Session.perHour(pr);
      long act = Session.activeMs() / 60000L;
      String[][] tiles = {
         {Theme.tr("Aktive Zeit", "Active time"), act >= 60 ? act / 60 + "h " + act % 60 + "m" : act + "m"},
         {"Kills", String.valueOf(Session.kills())},
         {"Drops", String.valueOf(drops.size())},
         {Theme.tr("Drop-Wert", "Drop value"), Slayer.fmt(value)},
         {"Profit", (pr < 0 ? "-" : "") + Slayer.fmt(Math.abs(pr))},
         {"Coins/h", Double.isNaN(ph) ? "–" : Slayer.fmt(ph)},
         {Theme.tr("Cocoon gespart", "Cocoon saved"), Slayer.sessionCocoons + "× · " + Slayer.fmt(Slayer.sessionSaved)}
      };
      int tw = (iw - (tiles.length - 1) * 6) / tiles.length;
      for (int i = 0; i < tiles.length; i++) {
         int tx = cx0 + i * (tw + 6);
         int col = i == 4 ? (pr < 0 ? -303249 : -13315175) : (i == 3 ? -10390 : -5796870);
         Theme.round(g, tx, y, tw, 30, Theme.alpha(col, 28));
         g.fill(tx, y + 1, tx + 2, y + 29, col);
         g.text(this.font, Theme.fit(this.font, tiles[i][0], tw - 10), tx + 7, y + 5, -7892824, false);
         Theme.big(g, this.font, Theme.fit(this.font, tiles[i][1], (int)((tw - 10) / 1.15F)), tx + 7, y + 16, 1.15F, -1446409);
      }
      y += 38;

      // Bosse seit dem letzten Drop
      String lbl = Theme.tr("BOSSE SEIT DEM LETZTEN …", "BOSSES SINCE LAST …");
      g.text(this.font, lbl, cx0, y, -2263842, false);
      g.fill(cx0 + this.font.width(lbl) + 6, y + 4, cx0 + iw, y + 5, Theme.alpha(-2263842, 90));
      y += 13;
      String[] heads = {Theme.tr("Drop", "Drop"), "Crazy Rare", "RNGesus", "Golden"};
      int[] ranks = {1, 3, 4, 5};
      int nameW = Math.min(150, iw / 3);
      int colW = (iw - nameW) / 4;
      for (int c = 0; c < 4; c++) {
         int hc = c == 0 ? -7892824 : SkyItems.rankColor(ranks[c]);
         g.text(this.font, heads[c], cx0 + nameW + c * colW + (colW - this.font.width(heads[c])) / 2, y, hc, false);
      }
      y += 12;
      int rows = 0;
      for (SlayerType t : SlayerType.values()) {
         if (Slayer.kills(t) <= 0) {
            continue;
         }
         rows++;
         Theme.round(g, cx0, y, iw, 28, Theme.alpha(t.color, 22));
         g.fill(cx0, y + 1, cx0 + 2, y + 27, t.color);
         ItemTex.draw(g, t.iconId, null, cx0 + 5, y + 6, 16, t.color);
         g.text(this.font, Theme.fit(this.font, t.display, nameW - 30), cx0 + 25, y + 10, t.color, true);
         for (int c = 0; c < 4; c++) {
            final int need = ranks[c];
            boolean has = c == 0 || t.allDrops().stream().anyMatch(d -> d.rank() >= need);
            String v = has ? Session.since(t, ranks[c]) : "–";
            int vc = has ? (c == 0 ? -1446409 : SkyItems.rankColor(ranks[c])) : -10656384;
            Theme.big(g, this.font, v, cx0 + nameW + c * colW + (int)((colW - this.font.width(v) * 1.1F) / 2), y + 3, 1.1F, vc);
            // Pech-Meter: so viel % der Spieler hätten nach so vielen Bossen schon einen Drop
            double pc = has ? Odds.chanceRank(t, ranks[c]) : 0.0;
            long nk = SessionCard.parse(v);
            if (pc > 0.0 && nk >= 0L) {
               double u = Odds.unlucky(pc, nk);
               String us = Theme.tr("Pech ", "Bad luck ") + Math.round(u * 100.0) + "%";
               int uc = u < 0.5 ? -9765218 : (u < 0.8 ? -10390 : -38037);
               g.text(this.font, us, cx0 + nameW + c * colW + (colW - this.font.width(us)) / 2, y + 15, uc, false);
            }
         }
         y += 31;
      }
      if (rows == 0) {
         g.text(this.font, Theme.tr("§7Noch keine Slayer-Kills erfasst.", "§7No slayer kills recorded yet."), cx0, y + 2, -7892824, false);
         y += 16;
      }
      y += 8;

      // Drops dieser Session (zusammengefasst)
      lbl = Theme.tr("DROPS DIESER SESSION", "DROPS THIS SESSION");
      g.text(this.font, lbl, cx0, y, -2263842, false);
      g.fill(cx0 + this.font.width(lbl) + 6, y + 4, cx0 + iw, y + 5, Theme.alpha(-2263842, 90));
      y += 13;
      java.util.Map<String, Object[]> agg = new java.util.LinkedHashMap<>();
      for (Config.Drop d : drops) {
         Object[] a = agg.computeIfAbsent(d.slayer + "|" + d.name, k -> new Object[]{d, 0, 0.0});
         a[1] = (Integer)a[1] + Math.max(1, d.count);
         a[2] = (Double)a[2] + Math.max(0.0, d.value);
      }
      List<Object[]> list = new ArrayList<>(agg.values());
      list.sort((a, b) -> {
         int r = ((Config.Drop)b[0]).rank - ((Config.Drop)a[0]).rank;
         return r != 0 ? r : Double.compare((Double)b[2], (Double)a[2]);
      });
      int cellW = 200;
      int cellH = 22;
      int cols = Math.max(1, (iw + 6) / (cellW + 6));
      cellW = (iw - (cols - 1) * 6) / cols;
      for (int i = 0; i < list.size(); i++) {
         Object[] a = list.get(i);
         Config.Drop d = (Config.Drop)a[0];
         int cx = cx0 + i % cols * (cellW + 6);
         int cy = y + i / cols * (cellH + 4);
         int rc = SkyItems.rankColor(d.rank);
         Theme.round(g, cx, cy, cellW, cellH, Theme.alpha(rc, 34));
         g.fill(cx, cy + 1, cx + 2, cy + cellH - 1, rc);
         ItemTex.draw(g, d.id, d.name, cx + 5, cy + 3, 16, rc);
         String cnt = "x" + a[1];
         String val = (Double)a[2] > 0.0 ? Slayer.fmt((Double)a[2]) : "";
         int vw = this.font.width(val);
         g.text(this.font, val, cx + cellW - 6 - vw, cy + 7, -10390, false);
         g.text(this.font, cnt, cx + cellW - 12 - vw - this.font.width(cnt), cy + 7, -1446409, false);
         g.text(this.font, Theme.fit(this.font, d.name, cellW - 50 - vw - this.font.width(cnt)), cx + 25, cy + 7, rc, false);
      }
      y += (list.size() + cols - 1) / cols * (cellH + 4);
      if (list.isEmpty()) {
         g.text(this.font, Theme.tr("§7In dieser Session noch keine Drops.", "§7No drops this session yet."), cx0, y + 2, -7892824, false);
         y += 16;
      }
      y += 8;

      // Profit-Verlauf
      lbl = Theme.tr("PROFIT-VERLAUF", "PROFIT OVER TIME");
      g.text(this.font, lbl, cx0, y, -2263842, false);
      g.fill(cx0 + this.font.width(lbl) + 6, y + 4, cx0 + iw, y + 5, Theme.alpha(-2263842, 90));
      y += 13;
      Session.draw(g, cx0, y, iw, 60);
      y += 68;

      g.disableScissor();
      this.maxScroll = Math.max(0, y + (int)this.scroll - bottom);
      if (this.scroll > this.maxScroll) {
         this.scroll = this.maxScroll;
      }
   }

   private void dropsTab(GuiGraphicsExtractor g, int x0, int y0, int w, int h, int mx, int my) {
      this.card(g, x0, y0, w, h, Theme.tr("Alle Drops · −/+ nachtragen", "All drops · −/+ add old"), -1750963);
      int cx0 = x0 + 12;
      int top = y0 + 26;
      int bottom = y0 + h - 8;
      int iw = w - 24;
      int cellW = 168;
      int cellH = 22;
      int cols = Math.max(1, (iw + 6) / (cellW + 6));
      cellW = (iw - (cols - 1) * 6) / cols;
      g.enableScissor(cx0, top, cx0 + iw, bottom);
      int y = top - (int)this.scroll;
      int hitStart = this.hits.size();

      for (SlayerType t : SlayerType.values()) {
         List<SlayerType.DropInfo> list = new ArrayList<>();

         for (SlayerType.DropInfo di : t.drops) {
            if (di.rank() >= 1) {
               list.add(di);
            }
         }

         for (Config.Drop d : Config.D.drops) {
            if (d.slayer.equals(t.name())) {
               boolean known = false;

               for (SlayerType.DropInfo di : list) {
                  if (di.name().equalsIgnoreCase(d.name)) {
                     known = true;
                     break;
                  }
               }

               if (!known) {
                  list.add(new SlayerType.DropInfo(d.name, d.rank, null, null, null));
               }
            }
         }

         // Dyes immer ganz oben (seltenste Drops), danach nach Rang.
         list.sort((a, b) -> {
            boolean da = a.name().endsWith(" Dye");
            boolean db = b.name().endsWith(" Dye");
            if (da != db) {
               return da ? -1 : 1;
            }

            return b.rank() - a.rank();
         });
         int total = 0;

         for (SlayerType.DropInfo di : list) {
            total += Drops.count(t, di.name());
         }

         ItemTex.draw(g, t.iconId, null, cx0, y, 16, t.color);
         g.text(this.font, t.display, cx0 + 20, y + 4, t.color, true);
         String sum = total + Theme.tr(" Drops · ", " drops · ") + Slayer.kills(t) + " Kills";
         g.text(this.font, sum, cx0 + iw - this.font.width(sum), y + 4, -7892824, false);
         y += 22;

         for (int i = 0; i < list.size(); i++) {
            SlayerType.DropInfo di = list.get(i);
            int cx = cx0 + i % cols * (cellW + 6);
            int cy = y + i / cols * (cellH + 4);
            int n = Drops.count(t, di.name());
            int rc = SkyItems.rankColor(di.rank());
            Theme.round(g, cx, cy, cellW, cellH, Theme.alpha(rc, n > 0 ? 34 : 12));
            g.fill(cx, cy + 1, cx + 2, cy + cellH - 1, Theme.alpha(rc, n > 0 ? 255 : 96));
            ItemTex.draw(g, SkyItems.idOf(di), di.name(), cx + 5, cy + 3, 16, rc);
            String cnt = "x" + n;
            int btn = 13;
            int bx = cx + cellW - 4 - btn * 2 - 2;
            g.text(this.font, cnt, bx - 6 - this.font.width(cnt), cy + 7, n > 0 ? -1446409 : -10656384, false);
            g.text(
               this.font,
               Theme.fit(this.font, di.name(), bx - 12 - this.font.width(cnt) - (cx + 25)),
               cx + 25,
               cy + 7,
               n > 0 ? rc : Theme.alpha(rc, 144),
               false
            );
            boolean visible = cy + cellH > top && cy < bottom;

            for (int k = 0; k < 2; k++) {
               int bxx = bx + k * (btn + 2);
               int byy = cy + (cellH - btn) / 2;
               boolean hov = visible && this.over(mx, my, bxx, byy, btn, btn);
               Theme.box(g, bxx, byy, btn, btn, hov ? -14735552 : -15393746, -13945515);
               g.centeredText(this.font, k == 0 ? "−" : "+", bxx + btn / 2 + 1, byy + 3, hov ? -1446409 : -7892824);
               if (visible) {
                  int dlt = k == 0 ? -1 : 1;
                  this.hits.add(new SlayerScreen.Hit(bxx, byy, btn, btn, () -> Drops.adjust(t, di, dlt)));
               }
            }
         }

         y += (list.size() + cols - 1) / cols * (cellH + 4);
         Fragments.Frag fr = Fragments.of(t);
         if (fr != null) {
            // Strich + eigene Kategorie: Fragments sind keine RNG-Drops, zählen aber zum Profit.
            String lbl = Theme.tr("FRAGMENTS · kein RNG-Drop, zählt zum Profit", "FRAGMENTS · not an RNG drop, counts as profit");
            int lw = this.font.width(lbl) + 6;
            g.text(this.font, lbl, cx0, y, -2263842, false);
            g.fill(cx0 + lw, y + 4, cx0 + iw, y + 5, Theme.alpha(-2263842, 90));
            y += 12;
            int n = Fragments.count(t);
            int rc = -2263842;
            int cx = cx0;
            int cy = y;
            Theme.round(g, cx, cy, cellW, cellH, Theme.alpha(rc, n > 0 ? 34 : 12));
            g.fill(cx, cy + 1, cx + 2, cy + cellH - 1, Theme.alpha(rc, n > 0 ? 255 : 96));
            ItemTex.draw(g, SkyItems.idOf(fr.name()), fr.name(), cx + 5, cy + 3, 16, rc);
            String cnt = "x" + n;
            int btn = 13;
            int bx = cx + cellW - 4 - btn * 2 - 2;
            g.text(this.font, cnt, bx - 6 - this.font.width(cnt), cy + 7, n > 0 ? -1446409 : -10656384, false);
            g.text(this.font, Theme.fit(this.font, fr.name(), bx - 12 - this.font.width(cnt) - (cx + 25)), cx + 25, cy + 7, n > 0 ? rc : Theme.alpha(rc, 144), false);
            double[] fv = Fragments.value(t);
            if (fv[0] > 0.0 && cols > 1) {
               g.text(this.font, Theme.tr("Wert: ", "Value: ") + Fmt.coins(fv[0]), cx + cellW + 10, cy + 7, -10390, false);
            }

            boolean visible = cy + cellH > top && cy < bottom;

            for (int k = 0; k < 2; k++) {
               int bxx = bx + k * (btn + 2);
               int byy = cy + (cellH - btn) / 2;
               boolean hov = visible && this.over(mx, my, bxx, byy, btn, btn);
               Theme.box(g, bxx, byy, btn, btn, hov ? -14735552 : -15393746, -13945515);
               g.centeredText(this.font, k == 0 ? "−" : "+", bxx + btn / 2 + 1, byy + 3, hov ? -1446409 : -7892824);
               if (visible) {
                  int dlt = k == 0 ? -1 : 1;
                  SlayerType tt = t;
                  this.hits.add(new SlayerScreen.Hit(bxx, byy, btn, btn, () -> Fragments.adjust(tt, dlt)));
               }
            }

            y += cellH + 4;
         }

         y += 12;
      }

      g.disableScissor();

      for (int i = this.hits.size() - 1; i >= hitStart; i--) {
         SlayerScreen.Hit ht = this.hits.get(i);
         if (ht.y() + ht.h() <= top || ht.y() >= bottom) {
            this.hits.remove(i);
         }
      }

      this.maxScroll = Math.max(0, y + (int)this.scroll - bottom);
      if (this.scroll > this.maxScroll) {
         this.scroll = this.maxScroll;
      }

      String hint = Theme.tr(
         "Mausrad = scrollen · Hypixel speichert keinen Drop-Verlauf – ältere Drops hier von Hand eintragen",
         "Scroll to browse · Hypixel keeps no drop history – add older drops here by hand"
      );
      g.text(this.font, Theme.fit(this.font, hint, iw), cx0, y0 + h - 2 - 9 + 12, -10656384, false);
   }

   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }
}
