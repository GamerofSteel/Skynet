package net.skynet.diana;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.common.Prices;

public class DianaScreen extends Screen {
   private static final SimpleDateFormat DATE = new SimpleDateFormat("dd.MM. HH:mm");
   private final List<DianaScreen.Hit> hits = new ArrayList<>();
   private float f = 1.0F;
   private int W;
   private int H;
   private static int tab = 0;
   private double scrollL = 0.0;
   private double scrollR = 0.0;
   private int maxL = 0;
   private int maxR = 0;
   private int splitX = 0;
   private static int dropView = 0;

   public DianaScreen() {
      super(Component.literal("SkyNet Diana"));
   }

   protected void init() {
      double gui = this.minecraft.getWindow().getGuiScale();
      this.f = net.skynet.UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      net.skynet.common.Chrome.background(g, this.width, this.height, AC);
   }

   private boolean over(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private int pill(GuiGraphicsExtractor g, int x, int y, String label, int mx, int my, Runnable r) {
      int w = this.font.width(label) + 16;
      boolean hov = this.over(mx, my, x, y, w, 18);
      Theme.box(g, x, y, w, 18, hov ? -14735552 : -15393746, hov ? -12724596 : -13945515);
      g.text(this.font, label, x + 8, y + 5, hov ? -1446409 : -7892824, false);
      this.hits.add(new DianaScreen.Hit(x, y, w, 18, r));
      return w;
   }

   private void sw(GuiGraphicsExtractor g, int x, int y, boolean on) {
      Theme.round(g, x, y, 24, 12, on ? Theme.alpha(-12724596, 204) : -13945515);
      Theme.round(g, on ? x + 13 : x + 1, y + 1, 10, 10, on ? -1446409 : -7892824);
   }

   private int row(GuiGraphicsExtractor g, int x, int y, int w, String name, String desc, BooleanSupplier on, Runnable flip, int mx, int my) {
      boolean hov = this.over(mx, my, x, y, w, 24);
      if (hov) {
         Theme.round(g, x - 4, y - 2, w + 8, 26, Theme.alpha(-15393746, 255));
      }

      boolean v = on.getAsBoolean();
      g.text(this.font, Theme.fit(this.font, name, w - 34), x, y + 2, v ? -1446409 : -7892824, false);
      g.text(this.font, Theme.fit(this.font, desc, w - 40), x, y + 13, -10656384, false);
      this.sw(g, x + w - 26, y + 5, v);
      this.hits.add(new DianaScreen.Hit(x - 4, y - 2, w + 8, 26, () -> {
         flip.run();
         Config.save();
      }));
      return 28;
   }

   private int stepRow(GuiGraphicsExtractor g, int x, int y, int w, String name, String desc, String val, Runnable minus, Runnable plus, int mx, int my) {
      int vw = Math.max(this.font.width(val), this.font.width("0000"));
      int bx = x + w - (22 + vw + 4 + 18);
      g.text(this.font, Theme.fit(this.font, name, bx - x - 6), x, y + 2, -1446409, false);
      g.text(this.font, Theme.fit(this.font, desc, bx - x - 8), x, y + 13, -10656384, false);
      this.pill(g, bx, y + 2, "−", mx, my, () -> {
         minus.run();
         Config.save();
      });
      g.text(this.font, val, bx + 22 + (vw - this.font.width(val)) / 2, y + 7, -10390, false);
      this.pill(g, bx + 22 + vw + 4, y + 2, "+", mx, my, () -> {
         plus.run();
         Config.save();
      });
      return 28;
   }

   private int seg(GuiGraphicsExtractor g, int x, int y, int pad, String[] opts, int sel, IntConsumer on) {
      int total = 4;

      for (String o : opts) {
         total += this.font.width(o) + pad;
      }

      Theme.box(g, x, y, total, 18, -15789022, -14735552);
      int cx = x + 2;

      for (int i = 0; i < opts.length; i++) {
         int ow = this.font.width(opts[i]) + pad;
         if (i == sel) {
            Theme.round(g, cx, y + 2, ow, 14, -12724596);
         }

         g.text(this.font, opts[i], cx + pad / 2, y + 5, i == sel ? -16316145 : -7892824, false);
         int idx = i;
         this.hits.add(new DianaScreen.Hit(cx, y + 2, ow, 14, () -> {
            on.accept(idx);
            Config.save();
         }));
         cx += ow;
      }

      return total;
   }

   private int segRow(GuiGraphicsExtractor g, int x, int y, int w, String name, String desc, String[] opts, int sel, IntConsumer on) {
      int total = 4;

      for (String o : opts) {
         total += this.font.width(o) + 16;
      }

      if (this.font.width(name) + total + 12 > w) {
         // schmale Spalte: Auswahl unter den Text
         g.text(this.font, Theme.fit(this.font, name, w), x, y + 2, -1446409, false);
         g.text(this.font, Theme.fit(this.font, desc, w), x, y + 13, -10656384, false);
         // Abstände verkleinern statt über den Rand zu laufen
         int pad = Math.max(2, Math.min(16, (w - 4 - (total - 4 - 16 * opts.length)) / opts.length));
         this.seg(g, x, y + 25, pad, opts, sel, on);
         return 48;
      }
      g.text(this.font, name, x, y + 2, -1446409, false);
      g.text(this.font, Theme.fit(this.font, desc, w - total - 10), x, y + 13, -10656384, false);
      this.seg(g, x + w - total, y + 2, 16, opts, sel, on);
      return 28;
   }

   private int head(GuiGraphicsExtractor g, int x, int y, String t) {
      g.text(this.font, t.toUpperCase(Locale.ROOT), x, y, -12724596, false);
      g.fill(x + this.font.width(t.toUpperCase(Locale.ROOT)) + 6, y + 4, x + 400, y + 5, Theme.alpha(-13945515, 128));
      return 14;
   }

   private void bigStat(GuiGraphicsExtractor g, int x, int y, int w, String label, String val, String sub, int col) {
      Theme.box(g, x, y, w, 40, -15393746, -14735552);
      g.fill(x + 2, y + 2, x + 4, y + 38, col);
      g.text(this.font, label, x + 10, y + 6, -10656384, false);
      Theme.big(g, this.font, val, x + 10, y + 18, 1.4F, -1446409);
      if (sub != null) {
         g.text(
            this.font,
            "§8" + Theme.fit(this.font, sub, w - 20 - (int)(this.font.width(val) * 1.4F)),
            x + w - 8 - Math.min(this.font.width(sub), w - 20 - (int)(this.font.width(val) * 1.4F)),
            y + 22,
            -1446409,
            false
         );
      }
   }

   private static final int AC = -12724596;
   private final long opened = System.currentTimeMillis();
   private double setScroll = 0.0;
   private int setX;
   private int setY;
   private int setW;
   private int setH;
   private int midX;
   private int midY;
   private int midW;
   private int midH;

   private net.skynet.common.Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new DianaScreen.Hit(x, y, w, h, r));
   }

   private int group(GuiGraphicsExtractor g, int x, int y, int w, String t) {
      y += 4;
      g.text(this.font, "§l" + t, x, y, AC, false);
      g.fill(x, y + 11, x + w, y + 12, Theme.alpha(AC, 70));
      return y + 18;
   }

   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      net.skynet.common.Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - net.skynet.common.Chrome.ease(this.opened)) * 14.0F);
      long kills = 0L;
      for (int v : Config.D.kills.values()) {
         kills += v;
      }
      String area = Island.area();
      String status = (Config.D.enabled ? Theme.tr("§a● AN", "§a● ON") : Theme.tr("§c● AUS", "§c● OFF"))
         + " §8· §7"
         + (area.isEmpty() ? "?" : area)
         + (Pet.current == null ? "" : " §8· " + (Pet.griffin() ? "§a" : "§c") + (Pet.current.isEmpty() ? Theme.tr("kein Pet", "no pet") : Pet.current));
      net.skynet.common.Chrome.header(g, this.font, this.W, "diana", net.skynet.common.Chrome.stack(net.minecraft.world.item.Items.GOLDEN_SHOVEL),
         "Diana", Theme.tr("Mythologisches Ritual · Burrows · Drops", "Mythological ritual · burrows · drops"), AC, status,
         new String[][]{{"Burrows", String.valueOf(Config.D.burrows)}, {"Mobs", String.valueOf(kills)}, {"Coins", "+" + Stats.coins(Stats.sCoins)}},
         mx, my, this.adder());
      List<Object[]> foot = new ArrayList<>();
      foot.add(new Object[]{Theme.tr("↺ Sitzung zurücksetzen", "↺ Reset session"), (Runnable)Stats::reset});
      foot.add(new Object[]{Config.D.enabled ? Theme.tr("Diana: §aAN", "Diana: §aON") : Theme.tr("Diana: §cAUS", "Diana: §cOFF"), (Runnable)() -> {
         Config.D.enabled = !Config.D.enabled;
         if (!Config.D.enabled) {
            Burrows.clear();
         }
         Config.save();
      }});
      net.skynet.common.Chrome.footer(g, this.font, this.W, this.H, AC, mx, my, this.adder(), "diana", foot, this::onClose);
      net.skynet.common.Chrome.Cols C = net.skynet.common.Chrome.cols(this.W, this.H);
      int top = C.top;
      int ch = C.ch;

      // ---- Links: Live-Session ----
      this.card(g, C.lx, top, C.lw, ch, AC, Theme.tr("Live-Session", "Live session"));
      this.overview(g, C.lx + 12, top + 24, C.lw - 24, top + ch, mx, my);
      g.text(this.font, "§8" + Theme.tr("Taste ", "Key ") + DianaClient.openKeyName() + " §7· /skynetdi", C.lx + 12, top + ch - 24, -1446409, false);
      g.text(this.font, "§8" + Theme.fit(this.font, Burrows.debug, C.lw - 24), C.lx + 12, top + ch - 13, -1446409, false);

      // ---- Mitte: Mobs & Drops ----
      this.card(g, C.mx, top, C.mw, ch, -18905, Theme.tr("Mobs & Drops", "Mobs & drops"));
      String[] views = new String[]{"Mobs", Theme.tr("Kompakt", "Compact"), Theme.tr("Alle", "All"), Theme.tr("Verlauf", "History")};
      net.skynet.common.Chrome.subTabs(g, this.font, C.mx + C.mw, top, views, Math.max(0, Math.min(3, dropView)), AC, mx, my, this.adder(), k -> {
         dropView = k;
         this.scrollL = 0.0;
         this.scrollR = 0.0;
      });
      this.midX = C.mx;
      this.midY = top + 24;
      this.midW = C.mw;
      this.midH = ch - 28;
      this.drops(g, C.mx + 12, top + 26, C.mw - 24, top + ch - 6, mx, my);

      // ---- Rechts: alle Einstellungen untereinander ----
      this.card(g, C.rx, top, C.rw, ch, -18905, Theme.tr("Einstellungen", "Settings"));
      this.setX = C.rx;
      this.setY = top + 22;
      this.setW = C.rw;
      this.setH = ch - 26;
      int hs = this.hits.size();
      g.enableScissor(C.rx + 2, this.setY, C.rx + C.rw - 2, this.setY + this.setH);
      int sx = C.rx + 14;
      int sw = C.rw - 30;
      int sy = this.setY + 2 - (int)this.setScroll;
      sy = this.group(g, sx - 4, sy, sw + 8, "Burrows");
      sy = this.burrows(g, sx, sy, sw, mx, my) + 4;
      sy = this.group(g, sx - 4, sy, sw + 8, Theme.tr("Mobs & Teilen", "Mobs & sharing"));
      sy = this.mobs(g, sx, sy, sw, mx, my) + 4;
      sy = this.group(g, sx - 4, sy, sw + 8, "Warp");
      sy = this.warp(g, sx, sy, sw, mx, my) + 4;
      sy = this.group(g, sx - 4, sy, sw + 8, Theme.tr("Kasten (HUD)", "HUD box"));
      sy = this.hudTab(g, sx, sy, sw, mx, my) + 4;
      sy = this.group(g, sx - 4, sy, sw + 8, "Gambling");
      sy = this.spin(g, sx, sy, sw, sx + sw, mx, my) + 4;
      g.disableScissor();
      for (int ix = this.hits.size() - 1; ix >= hs; ix--) {
         DianaScreen.Hit h = this.hits.get(ix);
         if (h.y() < this.setY || h.y() + h.h() > this.setY + this.setH) {
            this.hits.remove(ix);
         }
      }
      int used = sy + (int)this.setScroll - this.setY;
      this.setScroll = Math.max(0.0, Math.min(this.setScroll, Math.max(0, used - this.setH + 6)));
      net.skynet.common.Chrome.scrollbar(g, C.rx + C.rw - 5, this.setY, this.setH, this.setScroll, used, AC);
      g.pose().popMatrix();
      super.extractRenderState(g);
   }

   private void card(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent, String title) {
      net.skynet.common.Chrome.card(g, this.font, x, y, w, h, title, accent);
   }

   /** Live-Session (schmale linke Spalte). */
   private void overview(GuiGraphicsExtractor g, int x, int y, int w, int bottom, int mx, int my) {
      int bw = (w - 6) / 2;
      long kills = 0L;
      for (int v : Config.D.kills.values()) {
         kills += v;
      }
      this.bigStat(g, x, y, bw, "Burrows", String.valueOf(Config.D.burrows), Config.D.chains + Theme.tr(" Ketten", " chains"), AC);
      this.bigStat(g, x + bw + 6, y, bw, "Mobs", String.valueOf(kills), Stats.sMobs + Theme.tr(" heute", " session"), -303249);
      y += 46;
      this.bigStat(g, x, y, bw, "Coins", Stats.coins(Config.D.coins), "+" + Stats.coins(Stats.sCoins), -18905);
      this.bigStat(g, x + bw + 6, y, bw, Theme.tr("Sitzung", "Session"), Theme.time(Stats.active()), Stats.perHour(Stats.sBurrows) + "/h", -10696449);
      y += 50;
      y += this.head(g, x, y, Theme.tr("Sitzung", "Session"));
      String[][] rows = new String[][]{
         {"Burrows", Stats.sBurrows + " §8(" + Stats.perHour(Stats.sBurrows) + "/h)"},
         {"Mobs", Stats.sMobs + " §8(" + Stats.perHour(Stats.sMobs) + "/h)"},
         {Theme.tr("Ketten", "Chains"), String.valueOf(Stats.sChains)},
         {"Coins", Stats.coins(Stats.sCoins)},
         {Theme.tr("Aktive Zeit", "Active time"), Theme.time(Stats.active())}
      };
      for (String[] r : rows) {
         g.text(this.font, r[0], x, y, -7892824, false);
         g.text(this.font, r[1], x + w - this.font.width(Theme.strip(r[1])), y, -1446409, false);
         y += 12;
      }
      y += 4;
      y += this.head(g, x, y, Theme.tr("Seltene Mobs", "Rare mobs"));
      int cw2 = (w - 6) / 2;
      int k = 0;
      for (MythMob t : MythMob.values()) {
         if (t.elusive()) {
            int bx = x + k % 2 * (cw2 + 6);
            int by = y + k / 2 * 34;
            if (by + 30 > bottom - 28) {
               break;
            }
            Theme.box(g, bx, by, cw2, 30, -15393746, -14735552);
            g.fill(bx + 2, by + 2, bx + 4, by + 28, t.color);
            g.text(this.font, Theme.fit(this.font, t.display, cw2 - 14), bx + 9, by + 5, t.color, false);
            Theme.big(g, this.font, String.valueOf(Config.D.kills.getOrDefault(t.name(), 0)), bx + 9, by + 16, 1.2F, -1446409);
            String s = "+" + Stats.S_KILLS.getOrDefault(t, 0);
            g.text(this.font, "§8" + s, bx + cw2 - 6 - this.font.width(s), by + 18, -1446409, false);
            k++;
         }
      }
   }

   /** Mitte: 0 Mobs, 1 Kompakt, 2 Alle (nachtragen), 3 Verlauf. */
   private void drops(GuiGraphicsExtractor g, int x, int y0, int w, int bottom, int mx, int my) {
      int top = y0;
      int lw = w;
      this.splitX = Integer.MAX_VALUE;
      if (dropView <= 0) {
         int y = top;
         for (MythMob t : MythMob.values()) {
            if (!t.isMob()) {
               continue;
            }
            int n = Config.D.kills.getOrDefault(t.name(), 0);
            int sN = Stats.S_KILLS.getOrDefault(t, 0);
            Theme.round(g, x, y, w, 18, Theme.alpha(t.color, t.elusive() ? 34 : 16));
            g.fill(x, y + 2, x + 2, y + 16, t.color);
            ItemTex.draw(g, t.iconId, null, x + 5, y + 1, 16, t.color);
            String c = "§f" + n + (sN > 0 ? " §a+" + sN : "");
            g.text(this.font, c, x + w - 6 - this.font.width(Theme.strip(c)), y + 5, -1446409, false);
            g.text(this.font, Theme.fit(this.font, t.display, w - 80), x + 25, y + 5, t.elusive() ? t.color : -1446409, false);
            y += 20;
         }
         return;
      }
      if (dropView == 1) {
         this.compact(g, x, top, lw, bottom);
         return;
      }
      if (dropView == 2) {
         int cellW = 168;
         int cellH = 22;
         int cols = Math.max(1, (lw + 6) / (cellW + 6));
         cellW = (lw - (cols - 1) * 6) / cols;
         g.enableScissor(x, top, x + lw, bottom);
         int y = top - (int)this.scrollL;
         int hitStart = this.hits.size();
         for (MythMob t : MythMob.values()) {
            List<MythMob.DropInfo> list = new ArrayList<>(t.allDrops());
            list.sort((a, b) -> b.rank() - a.rank());
            int total = 0;
            for (MythMob.DropInfo di : list) {
               total += Drops.count(t, di.name());
            }
            ItemTex.draw(g, t.iconId, null, x, y, 16, t.color);
            g.text(this.font, t.isMob() ? t.display : "Treasure", x + 20, y + 4, t.color, true);
            String sum = total + " Drops" + (t.isMob() ? " · " + Config.D.kills.getOrDefault(t.name(), 0) + "x" : "");
            g.text(this.font, sum, x + lw - this.font.width(sum), y + 4, -7892824, false);
            y += 22;
            for (int i = 0; i < list.size(); i++) {
               MythMob.DropInfo di = list.get(i);
               int cx = x + i % cols * (cellW + 6);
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
               g.text(this.font, Theme.fit(this.font, di.name(), bx - 12 - this.font.width(cnt) - (cx + 25)), cx + 25, cy + 7, n > 0 ? rc : Theme.alpha(rc, 144), false);
               boolean visible = cy + cellH > top && cy < bottom;
               for (int k = 0; k < 2; k++) {
                  int bxx = bx + k * (btn + 2);
                  int byy = cy + (cellH - btn) / 2;
                  boolean hov = visible && this.over(mx, my, bxx, byy, btn, btn);
                  Theme.box(g, bxx, byy, btn, btn, hov ? -14735552 : -15393746, -13945515);
                  g.centeredText(this.font, k == 0 ? "−" : "+", bxx + btn / 2 + 1, byy + 3, hov ? -1446409 : -7892824);
                  if (visible) {
                     int dlt = k == 0 ? -1 : 1;
                     this.hits.add(new DianaScreen.Hit(bxx, byy, btn, btn, () -> Drops.adjust(t, di, dlt)));
                  }
               }
            }
            y += (list.size() + cols - 1) / cols * (cellH + 4) + 10;
         }
         g.disableScissor();
         for (int i = this.hits.size() - 1; i >= hitStart; i--) {
            DianaScreen.Hit ht = this.hits.get(i);
            if (ht.y() + ht.h() <= top || ht.y() >= bottom) {
               this.hits.remove(i);
            }
         }
         this.maxL = Math.max(0, y + (int)this.scrollL - bottom);
         if (this.scrollL > this.maxL) {
            this.scrollL = this.maxL;
         }
         return;
      }
      // Verlauf
      int rx = x;
      int rw = w;
      List<Config.Drop> ds = new ArrayList<>();
      for (int k = Config.D.drops.size() - 1; k >= 0; k--) {
         Config.Drop d = Config.D.drops.get(k);
         if (d.rank >= 1 && !d.manual) {
            ds.add(d);
         }
      }
      int rtop = y0 + this.head(g, rx, y0, Theme.tr("Verlauf", "History") + " · " + ds.size());
      SimpleDateFormat df = DATE;
      g.enableScissor(rx, rtop, rx + rw, bottom);
      int dy = rtop - (int)this.scrollR;
      for (Config.Drop d : ds) {
         if (dy + 26 > rtop && dy < bottom) {
            int rc = SkyItems.rankColor(d.rank);
            Theme.round(g, rx, dy, rw, 24, Theme.alpha(rc, 24));
            g.fill(rx, dy + 1, rx + 2, dy + 23, rc);
            ItemTex.draw(g, d.id, d.name, rx + 5, dy + 4, 16, rc);
            g.text(this.font, Theme.fit(this.font, d.name, rw - 30), rx + 25, dy + 3, rc, false);
            MythMob mob = null;
            try {
               mob = MythMob.valueOf(d.mob);
            } catch (Exception ignored) {
            }
            String who = mob == null ? "" : (mob.isMob() ? mob.display : "Treasure");
            String when = df.format(new Date(d.at));
            g.text(this.font, Theme.fit(this.font, who, rw - 40 - this.font.width(when)), rx + 25, dy + 13, -10656384, false);
            g.text(this.font, when, rx + rw - 4 - this.font.width(when), dy + 13, -10656384, false);
         }
         dy += 26;
      }
      if (ds.isEmpty()) {
         g.text(this.font, Theme.tr("§8Noch keine seltenen Drops – viel Glück!", "§8No rare drops yet – good luck!"), rx, rtop + 4, -10656384, false);
      }
      g.disableScissor();
      this.maxR = Math.max(0, dy + (int)this.scrollR - bottom);
      if (this.scrollR > this.maxR) {
         this.scrollR = this.maxR;
      }
   }

   private static String priceId(MythMob.DropInfo di) {
      if (di.name().equals("Chimera I")) {
         return "ENCHANTMENT_ULTIMATE_CHIMERA_1";
      } else if (di.name().equals("Looting VII")) {
         return "ENCHANTMENT_LOOTING_7";
      } else {
         return !di.name().endsWith(" Dye") && !di.name().endsWith(" Shard") ? SkyItems.idOf(di) : di.coflId();
      }
   }

   private void compact(GuiGraphicsExtractor g, int x, int top, int w, int bottom) {
      record Row(MythMob.DropInfo di, int n, double each) {
      }

      Map<String, Row> m = new LinkedHashMap<>();

      for (MythMob t : MythMob.values()) {
         for (MythMob.DropInfo di : t.allDrops()) {
            if (!m.containsKey(di.name())) {
               int n = 0;

               for (Config.Drop d : Config.D.drops) {
                  if (d.name.equalsIgnoreCase(di.name())) {
                     n++;
                  }
               }

               m.put(di.name(), new Row(di, n, Prices.value(priceId(di))));
            }
         }
      }

      List<Row> rows = new ArrayList<>();

      for (Row r : m.values()) {
         if (r.n() > 0) {
            rows.add(r);
         }
      }

      rows.sort((a, b) -> {
         double va = Double.isNaN(a.each()) ? -1.0 : a.each();
         double vb = Double.isNaN(b.each()) ? -1.0 : b.each();
         if (va != vb) {
            return Double.compare(vb, va);
         } else {
            return a.di().rank() != b.di().rank() ? b.di().rank() - a.di().rank() : b.n() - a.n();
         }
      });
      double sum = 0.0;

      for (Row r : rows) {
         if (!Double.isNaN(r.each())) {
            sum += r.each() * r.n();
         }
      }

      g.enableScissor(x, top, x + w, bottom - 14);
      int y = top - (int)this.scrollL;

      for (int i = 0; i < rows.size(); i++) {
         Row r = rows.get(i);
         if (y + 20 > top && y < bottom) {
            int rc = SkyItems.rankColor(r.di().rank());
            if (i % 2 == 0) {
               Theme.round(g, x, y, w, 18, Theme.alpha(-15393746, 192));
            }

            g.fill(x, y + 2, x + 2, y + 16, rc);
            ItemTex.draw(g, SkyItems.idOf(r.di()), r.di().name(), x + 6, y + 1, 16, rc);
            String val = Double.isNaN(r.each()) ? "§8–" : "§6" + Prices.coins(r.each() * r.n());
            String cnt = "§7x§f" + r.n();
            int vw = this.font.width(Theme.strip(val));
            int cw = this.font.width(Theme.strip(cnt));
            g.text(this.font, val, x + w - 6 - vw, y + 5, -1446409, false);
            g.text(this.font, cnt, x + w - 16 - vw - cw, y + 5, -1446409, false);
            g.text(this.font, Theme.fit(this.font, r.di().name(), w - 46 - vw - cw), x + 26, y + 5, rc, false);
         }

         y += 20;
      }

      if (rows.isEmpty()) {
         g.text(this.font, Theme.tr("§8Noch keine Drops – viel Glück!", "§8No drops yet – good luck!"), x, top + 4, -10656384, false);
      }

      g.disableScissor();
      this.maxL = Math.max(0, y + (int)this.scrollL - (bottom - 14));
      if (this.scrollL > this.maxL) {
         this.scrollL = this.maxL;
      }

      String tot = Theme.tr("Gesamtwert ", "Total value ")
         + "§6"
         + Prices.coins(sum)
         + (Prices.ready() ? "" : Theme.tr(" §8(Preise laden…)", " §8(loading prices…)"));
      g.fill(x, bottom - 15, x + w, bottom - 14, Theme.alpha(-13945515, 128));
      g.text(this.font, tot, x, bottom - 9, -7892824, false);
   }

   public boolean mouseScrolled(double mx, double my, double h, double v) {
      double sx = mx * this.f;
      double sy = my * this.f;
      if (sx >= this.setX && sx < this.setX + this.setW && sy >= this.setY && sy < this.setY + this.setH) {
         this.setScroll = Math.max(0.0, this.setScroll - v * 24.0);
      } else if (sx >= this.midX && sx < this.midX + this.midW) {
         if (dropView == 3) {
            this.scrollR = Math.max(0.0, Math.min(this.maxR, this.scrollR - v * 30.0));
         } else {
            this.scrollL = Math.max(0.0, Math.min(this.maxL, this.scrollL - v * 30.0));
         }
      }
      return true;
   }
   private int burrows(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
      y += this.head(g, x, y, Theme.tr("Anzeige", "Display"));
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Burrows anzeigen", "Show burrows"),
         Theme.tr("Exakte Burrows (Start grün, Mob rot, Treasure gold) und Schätzungen", "Exact burrows (start green, mob red, treasure gold) and guesses"),
         () -> Config.D.guide,
         () -> Config.D.guide = !Config.D.guide,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Linie zum nächsten", "Line to nearest"),
         Theme.tr("Vom Fadenkreuz zum nächstgelegenen Ziel", "From your crosshair to the nearest target"),
         () -> Config.D.tracer,
         () -> Config.D.tracer = !Config.D.tracer,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Lichtstrahl", "Beacon beam"),
         Theme.tr("Über Burrows und Schätzungen", "Above burrows and guesses"),
         () -> Config.D.beam,
         () -> Config.D.beam = !Config.D.beam,
         mx,
         my
      );
      y += this.stepRow(
         g,
         x,
         y,
         w,
         Theme.tr("Strahl ab", "Beam from"),
         Theme.tr("Erst ab dieser Entfernung (Blöcke)", "Only beyond this distance (blocks)"),
         String.valueOf(Config.D.beamFrom),
         () -> Config.D.beamFrom = Math.max(0, Config.D.beamFrom - 5),
         () -> Config.D.beamFrom = Math.min(100, Config.D.beamFrom + 5),
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Nur im Hub", "Hub only"),
         Theme.tr("Auf anderen Inseln nichts anzeigen", "Show nothing on other islands"),
         () -> Config.D.onlyHub,
         () -> Config.D.onlyHub = !Config.D.onlyHub,
         mx,
         my
      );
      y += 4;
      y += this.head(g, x, y, Theme.tr("Schätzungen", "Guesses"));
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Echo-Schätzung", "Echo guess"),
         Theme.tr("Aus den Partikeln nach dem Spaten-Rechtsklick", "From the particles after a spade right click"),
         () -> Config.D.showEcho,
         () -> Config.D.showEcho = !Config.D.showEcho,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Ersatz-Kandidaten", "Sub guesses"),
         Theme.tr("Weitere mögliche Stellen eines Pfeils grau zeigen", "Show other possible spots of an arrow in gray"),
         () -> Config.D.showSubGuesses,
         () -> Config.D.showSubGuesses = !Config.D.showSubGuesses,
         mx,
         my
      );
      y += this.stepRow(
         g,
         x,
         y,
         w,
         Theme.tr("Kandidaten je Pfeil", "Candidates per arrow"),
         Theme.tr("Leer? Dann rückt die Schätzung vor", "Empty? The guess moves on"),
         String.valueOf(Config.D.subGuesses + 1),
         () -> Config.D.subGuesses = Math.max(0, Config.D.subGuesses - 1),
         () -> Config.D.subGuesses = Math.min(6, Config.D.subGuesses + 1),
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Alte Schätzungen behalten", "Keep old guesses"),
         Theme.tr("Aus = nur der neueste Pfeil zählt (empfohlen)", "Off = only the newest arrow counts (recommended)"),
         () -> Config.D.keepOldGuesses,
         () -> Config.D.keepOldGuesses = !Config.D.keepOldGuesses,
         mx,
         my
      );
      if (Config.D.keepOldGuesses) {
         y += this.stepRow(
            g,
            x,
            y,
            w,
            Theme.tr("Behalten für", "Keep for"),
            Theme.tr("Minuten", "Minutes"),
            Config.D.guessMinutes + "m",
            () -> Config.D.guessMinutes = Math.max(1, Config.D.guessMinutes - 5),
            () -> Config.D.guessMinutes = Math.min(60, Config.D.guessMinutes + 5),
            mx,
            my
         );
      }

      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Andere Mods aus", "Turn off other mods"),
         Theme.tr("Burrow-Anzeigen anderer Mods abschalten", "Disable other mods' burrow displays"),
         () -> Config.D.disableOthers,
         () -> Config.D.disableOthers = !Config.D.disableOthers,
         mx,
         my
      );
      this.pill(g, x, y + 4, Theme.tr("Burrows zurücksetzen", "Reset burrows"), mx, my, () -> {
         Burrows.clear();
         Share.clear();
      });
      return y + 28;
   }

   private int mobs(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
      y += this.head(g, x, y, "Mobs");
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Mobs umranden", "Outline mobs"),
         Theme.tr("Rahmen, Name und HP über allen Diana-Mobs", "Box, name and HP above all Diana mobs"),
         () -> Config.D.markMobs,
         () -> Config.D.markMobs = !Config.D.markMobs,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Alarm bei seltenen", "Rare mob alert"),
         "Inquisitor, Sphinx, Manticore, King Minos: " + Theme.tr("Titel + Ton", "title + sound"),
         () -> Config.D.rareAlert,
         () -> Config.D.rareAlert = !Config.D.rareAlert,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Sphinx-Antwort", "Sphinx solver"),
         Theme.tr("Richtige Antwort im Chat und Menü grün", "Correct answer green in chat and menu"),
         () -> Config.D.sphinxSolver,
         () -> Config.D.sphinxSolver = !Config.D.sphinxSolver,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Griffin-Pet-Warnung", "Griffin pet warning"),
         Theme.tr("Titel, wenn du mit Spaten ohne Griffin gräbst", "Title when digging with a spade but no Griffin"),
         () -> Config.D.petWarn,
         () -> Config.D.petWarn = !Config.D.petWarn,
         mx,
         my
      );
      y += 4;
      y += this.head(g, x, y, Theme.tr("Teilen (Party)", "Sharing (party)"));
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Geteilte Mobs anzeigen", "Show shared mobs"),
         Theme.tr("Koordinaten aus dem Chat als Wegpunkt mit Strahl", "Chat coordinates as a waypoint with beam"),
         () -> Config.D.shareReceive,
         () -> Config.D.shareReceive = !Config.D.shareReceive,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Nur Diana-Mobs", "Diana mobs only"),
         Theme.tr("Koordinaten ohne Mob-Namen ignorieren", "Ignore coordinates without a mob name"),
         () -> Config.D.shareOnlyRare,
         () -> Config.D.shareOnlyRare = !Config.D.shareOnlyRare,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Linie zuerst zu geteilten", "Focus shared mobs"),
         Theme.tr("Geteilte seltene Mobs haben bei der Linie Vorrang", "The line prefers shared rare mobs"),
         () -> Config.D.focusRare,
         () -> Config.D.focusRare = !Config.D.focusRare,
         mx,
         my
      );
      y += this.stepRow(
         g,
         x,
         y,
         w,
         Theme.tr("Wegpunkt-Dauer", "Waypoint time"),
         Theme.tr("Sekunden", "Seconds"),
         Config.D.shareSec + "s",
         () -> Config.D.shareSec = Math.max(15, Config.D.shareSec - 15),
         () -> Config.D.shareSec = Math.min(300, Config.D.shareSec + 15),
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Automatisch teilen", "Auto share"),
         Theme.tr("Eigene seltene Mobs sofort in den Party-Chat (sonst Taste ", "Post your own rare mobs to party chat at once (otherwise key ")
            + DianaClient.shareKeyName()
            + ")",
         () -> Config.D.autoShare,
         () -> Config.D.autoShare = !Config.D.autoShare,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Eigene Drops teilen", "Share my drops"),
         Theme.tr("Meldet Diana-Drops im Party-Chat, Mitspieler mit SkyNet sehen deinen Roll", "Posts Diana drops in party chat, members with SkyNet see your roll"),
         () -> Config.D.partyDrops,
         () -> Config.D.partyDrops = !Config.D.partyDrops,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Party-Drops empfangen", "Receive party drops"),
         Theme.tr("Slayer- und Diana-Rolls der anderen als kleines Fenster", "Slayer and Diana rolls of the others in a small window"),
         () -> net.skynet.slayer.Config.D.partyRolls,
         () -> {
            net.skynet.slayer.Config.D.partyRolls = !net.skynet.slayer.Config.D.partyRolls;
            net.skynet.slayer.Config.save();
         },
         mx,
         my
      );
      return y;
   }

   private int warp(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
      y += this.head(g, x, y, Theme.tr("Warp-Helfer", "Warp helper"));
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Warp vorschlagen", "Suggest warp"),
         Theme.tr("Kasten zeigt den Warp, Taste ", "Box shows the warp, key ") + DianaClient.warpKeyName() + Theme.tr(" tippt /warp", " types /warp"),
         () -> Config.D.warpHelper,
         () -> Config.D.warpHelper = !Config.D.warpHelper,
         mx,
         my
      );
      y += this.stepRow(
         g,
         x,
         y,
         w,
         Theme.tr("Mindest-Ersparnis", "Minimum saving"),
         Theme.tr("Blöcke, ab denen sich ein Warp lohnt", "Blocks before a warp is worth it"),
         Config.D.warpMinSave + "m",
         () -> Config.D.warpMinSave = Math.max(0, Config.D.warpMinSave - 5),
         () -> Config.D.warpMinSave = Math.min(200, Config.D.warpMinSave + 5),
         mx,
         my
      );
      y += 4;
      y += this.head(g, x, y, Theme.tr("Freigeschaltete Warps", "Unlocked warps"));

      for (Warps.Warp wp : Warps.Warp.values()) {
         String desc = "/warp " + wp.command + " §8· " + wp.pos.getX() + " " + wp.pos.getY() + " " + wp.pos.getZ();
         y += this.row(g, x, y, w, wp.display, desc, () -> !Config.D.warpOff.contains(wp.name()), () -> {
            if (!Config.D.warpOff.remove(wp.name())) {
               Config.D.warpOff.add(wp.name());
            }
         }, mx, my);
      }

      Warps.Suggestion s = Warps.current;
      g.text(
         this.font,
         s == null
            ? Theme.tr("§8Gerade lohnt sich kein Warp.", "§8No warp is worth it right now.")
            : "§b" + s.warp().display + Theme.tr(" §7spart ", " §7saves ") + s.saved() + "m",
         x,
         y + 6,
         -1446409,
         false
      );
      return y + 20;
   }

   private int hudTab(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my) {
      y += this.head(g, x, y, Theme.tr("Diana-Kasten", "Diana box"));
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Kasten zeigen", "Show box"),
         Theme.tr("Nur mit Spaten in der Hand oder kurz nach einem Burrow", "Only while holding a spade or right after a burrow"),
         () -> Config.D.hud,
         () -> Config.D.hud = !Config.D.hud,
         mx,
         my
      );
      y += this.segRow(
         g,
         x,
         y,
         w,
         Theme.tr("Ecke", "Corner"),
         Theme.tr("Oder frei verschieben", "Or move it freely"),
         new String[]{"↖", "↗", "↙", "↘"},
         Config.D.hudCorner,
         k -> {
            Config.D.hudCorner = k;
            Config.D.hudX = -1.0F;
            Config.D.hudY = -1.0F;
         }
      );
      y += this.segRow(
         g,
         x,
         y,
         w,
         Theme.tr("Größe", "Size"),
         Theme.tr("Unabhängig von der GUI-Größe", "Independent of GUI scale"),
         new String[]{"1", "2", "3", "4"},
         Config.D.hudScale - 1,
         k -> Config.D.hudScale = k + 1
      );
      this.pill(g, x, y, Theme.tr("Kasten verschieben", "Move box"), mx, my, () -> this.minecraft.gui.setScreen(new HudMoveScreen(this)));
      y += 26;
      y += this.head(g, x, y, Theme.tr("Abschnitte", "Sections"));
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Ziel", "Target"),
         Theme.tr("Großer Pfeil, Typ, Entfernung, Höhe", "Big arrow, type, distance, height"),
         () -> Config.D.hudTarget,
         () -> Config.D.hudTarget = !Config.D.hudTarget,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         "Warp",
         Theme.tr("Vorgeschlagener Warp mit Taste", "Suggested warp with key"),
         () -> Config.D.hudWarp,
         () -> Config.D.hudWarp = !Config.D.hudWarp,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Sitzung", "Session"),
         Theme.tr("Burrows, Mobs, Coins und pro Stunde", "Burrows, mobs, coins and per hour"),
         () -> Config.D.hudSession,
         () -> Config.D.hudSession = !Config.D.hudSession,
         mx,
         my
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Seltene Mobs", "Rare mobs"),
         Theme.tr("Wie oft Inquisitor, Sphinx, Manticore, King Minos", "How often Inquisitor, Sphinx, Manticore, King Minos"),
         () -> Config.D.hudSince,
         () -> Config.D.hudSince = !Config.D.hudSince,
         mx,
         my
      );
      this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Seltene Drops", "Rare drops"),
         Theme.tr("Die vier seltensten Drops", "Your four rarest drops"),
         () -> Config.D.hudDrops,
         () -> Config.D.hudDrops = !Config.D.hudDrops,
         mx,
         my
      );
      return y + 28;
   }

   private int spin(GuiGraphicsExtractor g, int x, int y, int w, int right, int mx, int my) {
      y += this.head(g, x, y, "Gambling");
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Gambling an", "Gambling on"),
         Theme.tr("Seltener Drop → Animation, die genau auf dem Drop landet", "Rare drop → animation that lands on that drop"),
         () -> Config.D.spin,
         () -> Config.D.spin = !Config.D.spin,
         mx,
         my
      );
      y += this.segRow(
         g,
         x,
         y,
         w,
         Theme.tr("Art", "Style"),
         Theme.tr("Mixed = jedes Mal zufällig", "Mixed = random each time"),
         new String[]{"Case", Theme.tr("Rad", "Wheel"), "Plinko", "Mixed"},
         Config.D.gambleMode,
         k -> Config.D.gambleMode = k
      );
      y += this.segRow(
         g,
         x,
         y,
         w,
         Theme.tr("Mob-Drops ab", "Mob drops from"),
         "",
         new String[]{"RARE", "VERY", "CRAZY", "RNGESUS"},
         Math.min(4, Config.D.minRank) - 1,
         k -> Config.D.minRank = k + 1
      );
      int spd = Config.D.spinSec <= 3 ? 3 : (Config.D.spinSec <= 5 ? 2 : (Config.D.spinSec <= 8 ? 1 : 0));
      y += this.segRow(
         g,
         x,
         y,
         w,
         Theme.tr("Tempo", "Speed"),
         Theme.tr("R überspringt immer", "R always skips"),
         new String[]{Theme.tr("Langsam", "Slow"), "Normal", Theme.tr("Schnell", "Fast"), "Turbo"},
         spd,
         k -> Config.D.spinSec = new int[]{11, 7, 5, 3}[k]
      );
      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Treasure-Gambling", "Treasure gambling"),
         Theme.tr("Auch Loot aus Treasure-Burrows drehen", "Also spin loot from treasure burrows"),
         () -> Config.D.spinTreasure,
         () -> Config.D.spinTreasure = !Config.D.spinTreasure,
         mx,
         my
      );
      if (Config.D.spinTreasure) {
         y += this.segRow(
            g,
            x,
            y,
            w,
            Theme.tr("Treasure ab", "Treasure from"),
            "Fragment · Braided · Fish",
            new String[]{"RARE", "VERY", "RNGESUS", "GOLD"},
            Config.D.treasureMinRank <= 1 ? 0 : (Config.D.treasureMinRank <= 3 ? 1 : (Config.D.treasureMinRank == 4 ? 2 : 3)),
            k -> Config.D.treasureMinRank = new int[]{1, 2, 4, 5}[k]
         );
      }

      y += this.row(
         g,
         x,
         y,
         w,
         Theme.tr("Chat aus beim Spin", "Hide chat on spin"),
         Theme.tr("Chat ausblenden, solange es dreht", "Hide chat while it spins"),
         () -> Config.D.hideChatOnSpin,
         () -> Config.D.hideChatOnSpin = !Config.D.hideChatOnSpin,
         mx,
         my
      );
      y += this.stepRow(
         g,
         x,
         y,
         w,
         Theme.tr("Automatisch zu", "Auto close"),
         Theme.tr("Sekunden nach dem Stopp (ESC = nur von Hand)", "Seconds after it stops (ESC = manual only)"),
         Config.D.autoCloseSec == 0 ? "ESC" : Config.D.autoCloseSec + "s",
         () -> Config.D.autoCloseSec = Math.max(0, Config.D.autoCloseSec - 1),
         () -> Config.D.autoCloseSec = Math.min(15, Config.D.autoCloseSec + 1),
         mx,
         my
      );
      y += 4;
      y += this.head(g, x, y, Theme.tr("Testen", "Test"));
      int px = x;

      for (MythMob t : MythMob.values()) {
         String lbl = t.isMob() ? t.display : "Treasure";
         int pw = this.font.width(lbl) + 16;
         if (px + pw > right) {
            px = x;
            y += 22;
         }

         px += this.pill(g, px, y, lbl, mx, my, () -> {
            this.onClose();
            Drops.simulate(t);
         }) + 4;
      }
      return y + 24;
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      double mx = e.x() * this.f;
      double my = e.y() * this.f;

      for (int i = this.hits.size() - 1; i >= 0; i--) {
         DianaScreen.Hit h = this.hits.get(i);
         if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }

      return super.mouseClicked(e, doubled);
   }

   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }
}
