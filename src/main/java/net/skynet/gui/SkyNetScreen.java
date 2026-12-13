package net.skynet.gui;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.Store;

public class SkyNetScreen extends Screen {
   public static final List<String> TAB_KEYS = List.of(
      "skins",
      "preis",
      "portfolio",
      "bazaar",
      "npc",
      "craft",
      "events",
      "rechner",
      "profil",
      "vergleich",
      "finder",
      "fortschritt",
      "ah",
      "geld",
      "alerts",
      "einstellungen",
      "stats"
   );
   private static final int HERO_H = 58;
   private static final int NAV_Y = 90;
   private final Page[] pages = new Page[]{
      new SkinMarketPage(),
      new PricePage(),
      new PortfolioPage(),
      new BazaarPage(),
      new NpcPage(),
      new CraftPage(),
      new EventsPage(),
      new CalcPage(),
      new ProfilePage(),
      new ComparePage(),
      new FinderPage(),
      new ProgressPage(),
      new AhFlipPage(),
      new MoneyPage(),
      new AlertsPage(),
      new SettingsPage(),
      new StatsPage()
   };
   private int tab;
   private int SIDE = 150;
   private int navH = 22;
   private float f = 1.0F;
   private int W;
   private int H;
   private long tabAt = System.currentTimeMillis();
   private static final String[][] ICONS = new String[][]{
      {".........", ".....####", "......###", ".....#.##", "#...#...#", ".#.#.....", "..#......", ".........", "........."},
      {"....#####", "...#....#", "..#..##.#", ".#...##.#", "#.......#", ".#.....#.", "..#...#..", "...#.#...", "....#...."},
      {"...###...", ".##.#.##.", ".#..#..#.", "#...#...#", "#...#####", "#.......#", ".#.....#.", ".##...##.", "...###..."},
      {"..#......", ".##......", "#########", ".##......", "..#...#..", "......##.", "#########", "......##.", "......#.."},
      {"..#####..", ".#.....#.", "#...#...#", "#..###..#", "#...#...#", "#..###..#", "#...#...#", ".#.....#.", "..#####.."},
      {"......##.", ".....#..#", ".....#.#.", "....###..", "...###...", "..###....", ".###.....", "###......", ".#......."},
      {"#########", "#.#...#.#", "#########", "#.......#", "#.#.#.#.#", "#.......#", "#.#.#.#.#", "#.......#", "#########"},
      {".#######.", ".#.....#.", ".#######.", ".#.#.#.#.", ".#######.", ".#.#.#.#.", ".#######.", ".#.#.#.#.", ".#######."},
      {"...###...", "..#...#..", "..#...#..", "...###...", ".........", "..#####..", ".#.....#.", "#.......#", "#.......#"},
      {".##...##.", "#..#.#..#", "#..#.#..#", ".##...##.", ".........", ".####.###", "#....#...", "#....#...", "#....#..."},
      {"######...", "#....#...", "######...", "#....###.", "#...#...#", "#...#...#", "#####...#", ".....###.", "........#"},
      {"#........", "#.......#", "#......#.", "#..#..#..", "#.#.##...", "##.......", "#........", "#........", "#########"},
      {"....#....", "#########", "#...#...#", "#...#...#", "##..#..##", "....#....", "....#....", "..#####..", "........."},
      {"...###...", "....#....", "..#####..", ".#.....#.", "#...#...#", "#..###..#", "#...#...#", ".#.....#.", "..#####.."},
      {"....#....", "...###...", "..#...#..", "..#...#..", "..#...#..", ".#.....#.", "#########", ".........", "...###..."},
      {"...#.#...", ".#.###.#.", "..#...#..", "##.....##", ".#..#..#.", "##.....##", "..#...#..", ".#.###.#.", "...#.#..."},
      {".......##", ".......##", "....##.##", "....##.##", ".##.##.##", ".##.##.##", "##.##.##.", "##.##.##.", "#########"}
   };
   private static final String[] SEARCH = new String[]{
      "..###....", ".#...#...", "#.....#..", "#.....#..", "#.....#..", ".#...#...", "..####...", "......##.", ".......##"
   };

   public SkyNetScreen(int tab) {
      super(Component.literal("SkyNet"));
      this.tab = Math.max(0, Math.min(tab, this.pages.length - 1));
   }

   public Font font() {
      return this.font;
   }

   public <T extends GuiEventListener & Renderable & NarratableEntry> T add(T widget) {
      return this.addRenderableWidget(widget);
   }

   public int real(double v) {
      return (int)Math.round(v / this.f);
   }

   public void tooltip(GuiGraphicsExtractor g, List<Component> lines, int vmx, int vmy) {
      g.setComponentTooltipForNextFrame(this.font, lines, this.real(vmx), this.real(vmy));
   }

   private boolean compact() {
      return this.W < 620;
   }

   private int cx() {
      return this.SIDE + 16;
   }

   private void computeScale() {
      double gui = this.minecraft.getWindow().getGuiScale();
      int winH = this.minecraft.getWindow().getHeight();
      int winW = this.minecraft.getWindow().getWidth();
      double eff = Math.round(winH / 450.0) + Store.S.uiSize;
      eff = Math.max(1.0, Math.min(gui, eff));
      if (Store.S.uiSize <= 0 && (winW / eff < 760.0 || winH / eff < 420.0)) {
         eff = Math.max(1.0, Math.min(eff, Math.min(winW / 760.0, winH / 420.0)));
      }

      this.f = (float)(gui / eff);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   private int navTop() {
      return this.compact() ? 46 : 90;
   }

   private int footH() {
      return this.compact() ? 22 : 66;
   }

   @Override
   protected void init() {
      this.computeScale();
      this.SIDE = this.compact() ? 36 : 158;
      this.navH = Math.max(14, Math.min(22, (this.H - this.navTop() - this.footH() - 8) / this.pages.length));
      this.pages[this.tab].attach(this, this.cx(), 66, this.W - this.cx() - 16, this.H - 58 - 22);
   }

   void switchTab(int i) {
      if (i >= 0 && i < TAB_KEYS.size() && TAB_KEYS.get(i).equals("stats")) {
         // Stats haben ein eigenes Menü im Modul-Look
         this.minecraft.gui.setScreen(new net.skynet.common.StatsScreen());
         return;
      }
      if (i != this.tab) {
         this.tab = i;
         this.tabAt = System.currentTimeMillis();
         Store.S.lastTab = i;
         Store.save();
         this.rebuildWidgets();
      }
   }

   public void relayout() {
      this.rebuildWidgets();
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
      g.fill(0, 0, this.width, this.height, -184088305);
      g.pose().pushMatrix();
      g.pose().scale(1.0F / this.f, 1.0F / this.f);
      g.fillGradient(this.SIDE, 0, this.W, 120, 352302631, 16758311);
      int half = this.SIDE + (this.W - this.SIDE) / 2;
      g.fillGradient(half, 0, this.W, 160, 274516223, 6080767);
      long now = System.currentTimeMillis();
      Random r = new Random(7L);
      int[] sp = new int[]{-18905, -10696449, -5796870};

      for (int i = 0; i < 34; i++) {
         float sx = this.SIDE + r.nextFloat() * (this.W - this.SIDE);
         float speed = 5.0F + r.nextFloat() * 12.0F;
         float ph = r.nextFloat() * 1000.0F;
         float yy = this.H - ((float)now / 1000.0F * speed + ph * 3.0F) % (this.H + 20);
         float xx = sx + (float)Math.sin(now / 1700.0 + ph) * 5.0F;
         int a = (int)(40.0 + 50.0 * Math.abs(Math.sin(now / 700.0 + ph)));
         g.fill((int)xx, (int)yy, (int)xx + 1 + (i % 4 == 0 ? 1 : 0), (int)yy + 1 + (i % 4 == 0 ? 1 : 0), Theme.alpha(sp[i % 3], a));
      }

      g.fill(0, 0, this.SIDE, this.H, -16118505);
      int gy = (int)(now / 12L % (this.H + 200)) - 100;
      g.fillGradient(this.SIDE, gy, this.SIDE + 1, gy + 100, 16758311, -1996507609);
      g.fill(this.SIDE, 0, this.SIDE + 1, this.H, -14735552);
      g.pose().popMatrix();
   }

   private void logo(GuiGraphicsExtractor g, int x, int y) {
      Theme.rrect(g, x, y, 24, 24, 6, -13733928, -10696449);
      Theme.ring(g, x, y, 24, 24, 6, 872415231);
      g.fill(x + 8, y + 5, x + 10, y + 7, -855638017);
      g.fill(x + 7, y + 6, x + 13, y + 7, -855638017);
      g.fill(x + 4, y + 11, x + 20, y + 12, -10759333);
      g.fill(x + 4, y + 12, x + 20, y + 13, -12603841);
      g.fill(x + 5, y + 13, x + 19, y + 15, -7644629);
      g.fill(x + 7, y + 15, x + 17, y + 17, -7644629);
      g.fill(x + 9, y + 17, x + 15, y + 18, -9747936);
      g.fill(x + 11, y + 18, x + 13, y + 19, -9747936);
      g.fill(x + 15, y + 7, x + 17, y + 11, -9747936);
      g.fill(x + 13, y + 5, x + 19, y + 8, -13656508);
   }

   private void brand(GuiGraphicsExtractor g, int x, int y) {
      String s = "SKYNET";
      int[] stops = new int[]{-11410, -18905, -2344, -10696449, -18905, -11410};
      double shift = System.currentTimeMillis() % 4000L / 4000.0;
      float scale = 1.6F;
      int cx = x;

      for (int i = 0; i < s.length(); i++) {
         double p = ((double)i / s.length() + shift) % 1.0 * (stops.length - 1);
         int a = (int)p;
         int col = Theme.mix(stops[a], stops[Math.min(stops.length - 1, a + 1)], (float)(p - a));
         String ch = s.substring(i, i + 1);
         Theme.big(g, this.font, ch, cx, y, scale, col);
         cx += (int)(this.font.width(ch) * scale) + 2;
      }
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int rmx, int rmy, float pt) {
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      g.pose().pushMatrix();
      g.pose().scale(1.0F / this.f, 1.0F / this.f);
      boolean cp = this.compact();
      String hoverTab = null;
      if (cp) {
         this.logo(g, 6, 10);
      } else {
         this.logo(g, 14, 14);
         this.brand(g, 46, 13);
         String tg = Fmt.tr("Dein SkyBlock-Toolkit", "Your SkyBlock toolkit");
         int tw = this.font.width(tg) + 12;
         Theme.pill(g, 45, 28, Math.min(tw, this.SIDE - 52), 13, Theme.alpha(-15789022, 204), -13945515);
         g.text(this.font, Theme.fit(this.font, tg, this.SIDE - 64), 51, 31, -7892824, false);
         Theme.spaced(g, this.font, Fmt.tr("MENÜ", "MENU"), 20, 50, -10656384, 1);
      }

      int sy = cp ? 32 : 62;
      int bx = cp ? 4 : 10;
      int bw = this.SIDE - bx * 2;
      boolean sh = mx >= bx && mx < bx + bw && my >= sy && my < sy + 20;
      dashed(g, bx, sy, bw, 20, sh ? -18905 : -13945515);
      if (cp) {
         Theme.bitmap(g, SEARCH, this.SIDE / 2 - 4, sy + 6, sh ? -1446409 : -7892824);
      } else {
         Theme.bitmap(g, SEARCH, bx + 9, sy + 6, -7892824);
         g.text(this.font, Fmt.tr("Suche", "Search"), bx + 24, sy + 6, sh ? -1446409 : -7892824, false);
         String k = Fmt.tr("Preis-Check", "Price check");
         int kw = this.font.width(k) + 8;
         Theme.box(g, bx + bw - kw - 6, sy + 4, kw, 12, -15789022, -13945515);
         g.text(this.font, k, bx + bw - kw - 2, sy + 6, -10656384, false);
      }

      if (cp && sh) {
         hoverTab = Fmt.tr("Suche", "Search");
      }

      int top = this.navTop();

      for (int i = 0; i < this.pages.length; i++) {
         int ny = top + i * this.navH;
         int nh = this.navH - 3;
         boolean on = i == this.tab;
         boolean hov = mx >= bx && mx < bx + bw && my >= ny && my < ny + nh;
         if (on) {
            Theme.rrect(g, bx + 1, ny + 1, bw - 2, nh - 2, 3, 654292519);
            Theme.rrect(g, bx + bw / 2, ny + 1, bw / 2 - 1, nh - 2, 3, 117421607);
            Theme.ring(g, bx, ny, bw, nh, 4, 1157608999);
         } else if (hov) {
            Theme.rrect(g, bx, ny, bw, nh, 4, 268435455);
         }

         int ic = on ? -11410 : (hov ? -1446409 : -7892824);
         int iy = ny + (nh - 9) / 2;
         if (cp) {
            Theme.bitmap(g, ICONS[i], this.SIDE / 2 - 4, iy, ic);
            if (hov) {
               hoverTab = this.pages[i].title();
            }
         } else {
            Theme.bitmap(g, ICONS[i], bx + 9, iy, ic);
            g.text(
               this.font, Theme.fit(this.font, this.pages[i].title(), bw - 34), bx + 24, ny + (nh - 8) / 2, on ? -11410 : (hov ? -1446409 : -7892824), false
            );
         }
      }

      if (hoverTab != null) {
         this.tooltip(g, List.of(Component.literal(hoverTab)), mx, my);
      }

      String st;
      int sc;
      if (Data.loading()) {
         st = Fmt.tr("lädt…", "loading…");
         sc = -18905;
      } else if (Data.error != null && Data.bazaar.isEmpty()) {
         st = "offline";
         sc = -303249;
      } else if (Data.updatedAt > 0L) {
         st = Fmt.tr("Stand ", "Updated ") + DateFormat.getTimeInstance(2).format(new Date(Data.updatedAt));
         sc = -13315175;
      } else {
         st = "–";
         sc = -7892824;
      }

      float blink = (float)(0.55 + 0.45 * Math.sin(System.currentTimeMillis() / 400.0));
      if (cp) {
         Theme.rrect(g, this.SIDE / 2 - 3, this.H - 14, 6, 6, 3, Theme.alpha(sc, (int)(255.0F * blink)));
         if (mx < this.SIDE && my >= this.H - 22) {
            this.tooltip(g, List.of(Component.literal(st)), mx, my);
         }
      } else {
         int ly = this.H - 64;
         Theme.box(g, 10, ly, this.SIDE - 20, 26, -15789022, -14735552);
         Theme.rrect(g, 17, ly + 6, 5, 5, 2, Theme.alpha(sc, (int)(255.0F * blink)));
         g.text(this.font, "Live", 26, ly + 5, -1446409, false);
         g.text(this.font, Theme.fit(this.font, st, this.SIDE - 36), 17, ly + 15, -10656384, false);
         int ay = this.H - 34;
         boolean ah = mx >= 10 && mx < this.SIDE - 10 && my >= ay && my < ay + 26;
         Theme.box(g, 10, ay, this.SIDE - 20, 26, ah ? -15393746 : -15789022, ah ? -13945515 : -14735552);
         String name = this.minecraft.getUser() != null ? this.minecraft.getUser().getName() : Fmt.tr("Gast", "Guest");
         Theme.rrect(g, 16, ay + 5, 16, 16, 8, -18905);
         String ini = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
         g.text(this.font, ini, 24 - this.font.width(ini) / 2, ay + 9, -14412032, false);
         g.text(this.font, Theme.fit(this.font, name, this.SIDE - 66), 38, ay + 5, -1446409, false);
         g.text(this.font, Theme.fit(this.font, Fmt.tr("SkyBlock-Profil", "SkyBlock profile"), this.SIDE - 66), 38, ay + 15, -10656384, false);
      }

      Page p = this.pages[this.tab];
      int hx = this.cx();
      String eb = p.eyebrow();
      if (!eb.isEmpty()) {
         Theme.spaced(g, this.font, Theme.fit(this.font, eb.toUpperCase(Locale.ROOT), this.W - hx - 30), hx, 10, -7892824, 1);
      }

      int ty = 22;
      int aw = this.font.width(p.titleA()) * 2;
      Theme.big(g, this.font, p.titleA(), hx, ty, 2.0F, -1446409);
      Theme.big(g, this.font, p.titleB(), hx + aw, ty, 2.0F, -18905);
      String sub = p.subtitle();
      int chipX = this.W - 16;
      List<Page.Chip> chips = p.chips();
      int titleEnd = hx + this.font.width(p.titleA() + p.titleB()) * 2 + 12;

      for (int i = chips.size() - 1; i >= 0; i--) {
         Page.Chip c = chips.get(i);
         int cw = this.font.width(c.label()) + this.font.width(c.value()) + 24;
         if (chipX - cw < titleEnd) {
            break;
         }

         chipX -= cw;
         Theme.pill(g, chipX, 22, cw, 18, -15789022, -14735552);
         g.text(this.font, c.label(), chipX + 9, 27, -7892824, false);
         g.text(this.font, c.value(), chipX + 15 + this.font.width(c.label()), 27, c.color(), false);
         chipX -= 6;
      }

      if (!sub.isEmpty()) {
         g.text(this.font, Theme.fit(this.font, sub, Math.max(40, this.W - hx - 16)), hx, ty + 22, -7892824, false);
      }

      int lw = this.W - hx - 16;
      g.fill(hx, 59, hx + lw, 61, -14735552);
      Theme.hgrad(g, hx, 59, lw, 2, -855656921, 1717356799);
      float slideT = Math.min(1.0F, (float)(System.currentTimeMillis() - this.tabAt) / 320.0F);
      float slide = (float)Math.pow(1.0F - slideT, 3.0) * 14.0F;
      g.pose().pushMatrix();
      g.pose().translate(0.0F, slide);
      p.render(g, mx, (int)(my - slide));
      g.pose().popMatrix();
      super.extractRenderState(g, mx, my, pt);
      g.pose().popMatrix();
   }

   private static void dashed(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
      for (int i = 3; i < w - 3; i += 4) {
         g.fill(x + i, y, x + Math.min(w - 3, i + 2), y + 1, c);
         g.fill(x + i, y + h - 1, x + Math.min(w - 3, i + 2), y + h, c);
      }

      for (int j = 3; j < h - 3; j += 4) {
         g.fill(x, y + j, x + 1, y + Math.min(h - 3, j + 2), c);
         g.fill(x + w - 1, y + j, x + w, y + Math.min(h - 3, j + 2), c);
      }

      g.fill(x + 1, y + 1, x + 3, y + 2, c);
      g.fill(x + 1, y + 1, x + 2, y + 3, c);
      g.fill(x + w - 3, y + 1, x + w - 1, y + 2, c);
      g.fill(x + w - 2, y + 1, x + w - 1, y + 3, c);
      g.fill(x + 1, y + h - 2, x + 3, y + h - 1, c);
      g.fill(x + 1, y + h - 3, x + 2, y + h - 1, c);
      g.fill(x + w - 3, y + h - 2, x + w - 1, y + h - 1, c);
      g.fill(x + w - 2, y + h - 3, x + w - 1, y + h - 1, c);
   }

   private MouseButtonEvent v(MouseButtonEvent e) {
      return new MouseButtonEvent(e.x() * this.f, e.y() * this.f, e.buttonInfo());
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent re, boolean doubled) {
      MouseButtonEvent e = this.v(re);
      if (e.x() < this.SIDE) {
         boolean cp = this.compact();
         int sy = cp ? 32 : 62;
         int top = this.navTop();
         if (e.y() >= sy && e.y() < sy + 20) {
            this.switchTab(TAB_KEYS.indexOf("preis"));
            return true;
         } else {
            int i = (int)Math.floor((e.y() - top) / this.navH);
            if (e.y() >= top && i >= 0 && i < this.pages.length) {
               this.switchTab(i);
               return true;
            } else if (!cp && e.y() >= this.H - 34 && e.y() < this.H - 8) {
               this.switchTab(TAB_KEYS.indexOf("profil"));
               return true;
            } else {
               return true;
            }
         }
      } else {
         if (super.mouseClicked(e, doubled)) {
            return true;
         }

         this.setFocused(null);
         return this.pages[this.tab].click(e.x(), e.y(), e.button());
      }
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent e) {
      return super.mouseReleased(this.v(e));
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
      MouseButtonEvent ve = this.v(e);
      return this.pages[this.tab].drag(ve.x(), ve.y(), dx * this.f, dy * this.f) ? true : super.mouseDragged(ve, dx * this.f, dy * this.f);
   }

   @Override
   public void mouseMoved(double mx, double my) {
      super.mouseMoved(mx * this.f, my * this.f);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double vv) {
      return this.pages[this.tab].scroll(mx * this.f, my * this.f, vv) || super.mouseScrolled(mx * this.f, my * this.f, h, vv);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
