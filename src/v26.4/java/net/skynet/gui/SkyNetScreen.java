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
   private static final int[][] GROUPS = new int[][]{{0, 1, 2, 3, 12, 5, 10}, {8, 9, 11, 16, 13}, {4, 6, 7, 14}, {15}};
   private static final String[] GROUP_DE = new String[]{"MARKT", "SPIELER", "WERKZEUGE", "SYSTEM"};
   private static final String[] GROUP_EN = new String[]{"MARKET", "PLAYER", "TOOLS", "SYSTEM"};
   private static final int[] GROUP_C = new int[]{0xFFFFC938, 0xFF38D8FF, 0xFFB57CFF, 0xFF8F89C4};
   private final int[] rowY = new int[17];
   private final int[] hdrY = new int[4];
   private final float[] hov = new float[17];

   /** Höhe der Gruppen-Überschriften. In kleinen Fenstern niedriger, sonst läge der letzte Eintrag unter „Live“. */
   private int hdrH() {
      int room = (this.H - this.navTop() - this.footH() - 2 - 13 * this.pages.length) / GROUPS.length - 3;
      return this.compact() ? 4 : Math.max(8, Math.min(14, room));
   }

   private void layoutNav() {
      int y = this.navTop();
      for (int gI = 0; gI < GROUPS.length; gI++) {
         this.hdrY[gI] = y;
         y += this.hdrH();
         for (int i : GROUPS[gI]) {
            this.rowY[i] = y;
            y += this.navH;
         }
         y += 3;
      }
   }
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

   // Socials: Knopf neben „Live“, klappt die Links nach oben auf
   static final String[] SOCIAL_URL = new String[]{
      "https://github.com/GamerofSteel/Skynet", "https://discord.gg/wuz99tdWyT", "https://modrinth.com/mod/skynet-skyblock"
   };
   private static final String[] SOCIAL = new String[]{"GitHub", "Discord", "Modrinth"};
   private static final String[] SOCIAL_SUB = new String[]{"Releases", "Community", "Download"};
   private static final int[] SOCIAL_C = new int[]{0xFFE6EDF3, 0xFF8D99FF, 0xFF1BD96A};
   private static final String[][] SOCIAL_ICON = new String[][]{
      {".#.......#.", ".###...###.", ".#########.", "###########", "##..###..##", "##..###..##", "###########", ".#########.", "...#####...", "##.#####...", ".#######..."},
      {"...........", "..##...##..", ".#########.", ".#########.", "###########", "##..###..##", "##..###..##", "###########", "###########", ".##.....##.", "..........."},
      {"...#####...", ".##.....##.", ".#..###..#.", "#..#...#..#", "#.#...#.#.#", "#.#..#..#.#", "#.#.#...#.#", "#..#...#..#", ".#..###..#.", ".##.....##.", "...#####..."}
   };
   private static final String[] SHARE = new String[]{
      ".......##", "......###", "...###.##", ".###.....", "###......", ".###.....", "...###.##", "......###", ".......##"
   };
   private boolean socials = false;
   private int copied = -1;
   private long copiedAt = 0L;
   static java.util.function.Consumer<String> openLink = net.skynet.compat.Mc::openUri;
   static java.util.function.Consumer<String> copyLink = u -> net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(u);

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
      return this.W < 620 || this.H < 410; // sonst passen die Einträge der Leiste nicht untereinander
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
      // „Groß“ darf enger sein, aber nur so weit, dass die schmale Leiste noch ganz hineinpasst
      double minW = Store.S.uiSize > 0 ? 480.0 : 760.0;
      double minH = Store.S.uiSize > 0 ? 340.0 : 420.0;
      if (winW / eff < minW || winH / eff < minH) {
         eff = Math.max(1.0, Math.min(eff, Math.min(winW / minW, winH / minH)));
      }

      this.f = (float)(gui / eff);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   private int navTop() {
      return this.compact() ? 46 : 90;
   }

   private int footH() {
      return this.compact() ? 44 : 66;
   }

   /** Lage von Knopf und aufgeklapptem Fenster: {x, y, Breite, Höhe} */
   int[] socialBtn() {
      return this.compact() ? new int[]{6, this.H - 41, this.SIDE - 12, 18} : new int[]{80, this.H - 64, this.SIDE - 90, 26};
   }

   int[] socialBox() {
      int h = SOCIAL.length * 20 + 7;
      return this.compact() ? new int[]{this.SIDE + 4, this.H - 8 - h, 138, h} : new int[]{10, this.H - 68 - h, this.SIDE - 20, h};
   }

   private static boolean in(int[] r, double x, double y) {
      return x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3];
   }

   /** Link unter der Maus, -1 = keiner */
   int socialAt(double x, double y) {
      int[] b = this.socialBox();
      return this.socials && in(new int[]{b[0] + 4, b[1] + 4, b[2] - 8, SOCIAL.length * 20}, x, y) ? (int)((y - b[1] - 4) / 20.0) : -1;
   }

   private void socialButton(GuiGraphicsExtractor g, int mx, int my) {
      int[] b = this.socialBtn();
      boolean h = this.socials || in(b, mx, my);
      boolean cp = this.compact();
      Theme.box(g, b[0], b[1], b[2], b[3], h ? -15393746 : -15789022, h ? 0xFF8D99FF : cp ? -13945515 : -14735552);
      int x = b[0] + (b[2] - (cp ? 9 : 14 + this.font.width("Socials"))) / 2;
      Theme.bitmap(g, SHARE, x, b[1] + (b[3] - 9) / 2, h ? 0xFFFFFFFF : 0xFF8D99FF);
      if (!cp) {
         g.text(this.font, "Socials", x + 14, b[1] + (b[3] - 8) / 2, h ? 0xFFFFFFFF : -1446409, false);
      } else if (h && !this.socials) {
         this.tooltip(g, List.of(Component.literal("Socials")), mx, my);
      }
   }

   private void socialPopup(GuiGraphicsExtractor g, int mx, int my) {
      int[] b = this.socialBox();
      int hit = this.socialAt(mx, my);
      Theme.rrect(g, b[0] - 2, b[1] - 2, b[2] + 4, b[3] + 5, 6, 0x70000000);
      Theme.box(g, b[0], b[1], b[2], b[3], -15789022, 0xFF8D99FF);
      for (int i = 0; i < SOCIAL.length; i++) {
         int y = b[1] + 4 + i * 20;
         boolean h = i == hit;
         int c = SOCIAL_C[i];
         if (h) {
            Theme.rrect(g, b[0] + 4, y, b[2] - 8, 19, 4, Theme.alpha(c, 46));
         }
         Theme.rrect(g, b[0] + 6, y + 1, 17, 17, 4, Theme.alpha(c, h ? 80 : 38));
         Theme.bitmap(g, SOCIAL_ICON[i], b[0] + 9, y + 4, c);
         g.text(this.font, SOCIAL[i], b[0] + 29, y + 6, h ? 0xFFFFFFFF : -1446409, false);
         boolean done = this.copied == i && System.currentTimeMillis() - this.copiedAt < 1500L;
         String sub = done ? Fmt.tr("kopiert", "copied") : SOCIAL_SUB[i];
         g.text(this.font, sub, b[0] + b[2] - 9 - this.font.width(sub), y + 6, done ? 0xFF34D399 : -7892824, false);
      }
      if (hit >= 0) {
         this.tooltip(g, List.of(
            Component.literal(SOCIAL_URL[hit].substring(8)),
            Component.literal(Fmt.tr("§7Klick: öffnen · Rechtsklick: kopieren", "§7Click: open · Right click: copy"))
         ), mx, my);
      }
   }

   @Override
   protected void init() {
      this.computeScale();
      this.SIDE = this.compact() ? 36 : 158;
      this.navH = Math.max(13, Math.min(22, (this.H - this.navTop() - this.footH() - 8 - GROUPS.length * (this.hdrH() + 3)) / this.pages.length));
      this.layoutNav();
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
   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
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
         float yy = this.H - (now % 3600000L / 1000.0F * speed + ph * 3.0F) % (this.H + 20);
         float xx = sx + (float)Math.sin(now / 1700.0 + ph) * 5.0F;
         int a = (int)(40.0 + 50.0 * Math.abs(Math.sin(now / 700.0 + ph)));
         Boxes.add((int)xx, (int)yy, (int)xx + 1 + (i % 4 == 0 ? 1 : 0), (int)yy + 1 + (i % 4 == 0 ? 1 : 0), Theme.alpha(sp[i % 3], a));
      }

      Boxes.flush(g);
      g.fillGradient(0, 0, this.SIDE, this.H, 0xFF0B0822, 0xFF170C38);
      g.fillGradient(0, this.H - 140, this.SIDE, this.H, 0, Theme.alpha(0xFF7A4CFF, 38));
      int gy = (int)(now / 12L % (this.H + 200)) - 100;
      g.fillGradient(this.SIDE, gy, this.SIDE + 1, gy + 100, 16758311, -1996507609);
      g.fill(this.SIDE, 0, this.SIDE + 1, this.H, -14735552);
      g.pose().popMatrix();
   }

   private void logo(GuiGraphicsExtractor g, int x, int y) {
      Mystic.tex(g, Mystic.logoNow(), x - 2, y - 2, 28, 28, 192, 192, -1);
   }

   private void brand(GuiGraphicsExtractor g, int x, int y) {
      Mystic.tex(g, Mystic.wordNow(), x - 25, y - 7, 130, 27, Mystic.WORD_W, Mystic.WORD_H, -1);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      int px = mx;
      int py = my;
      if (this.socials && in(this.socialBox(), mx, my)) {
         mx = -9999; // was hinter den Links liegt, reagiert nicht
         my = -9999;
      }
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
      long nowN = System.currentTimeMillis();

      for (int gI = 0; gI < GROUPS.length; gI++) {
         int gc = GROUP_C[gI];
         if (!cp) {
            int hy = this.hdrY[gI] - 2 + Math.min(2, (this.hdrH() - 8) / 2);
            Theme.spaced(g, this.font, Fmt.tr(GROUP_DE[gI], GROUP_EN[gI]), 14, hy + 2, Theme.alpha(gc, 190), 1);
            Theme.hgrad(g, 14 + Theme.spacedWidth(this.font, Fmt.tr(GROUP_DE[gI], GROUP_EN[gI]), 1) + 6, hy + 6, this.SIDE - 14 - 14 - Theme.spacedWidth(this.font, Fmt.tr(GROUP_DE[gI], GROUP_EN[gI]), 1) - 6, 1, Theme.alpha(gc, 110), Theme.alpha(gc, 0));
         } else if (gI > 0) {
            g.fill(6, this.hdrY[gI] + 1, this.SIDE - 6, this.hdrY[gI] + 2, Theme.alpha(gc, 70));
         }
         for (int i : GROUPS[gI]) {
            int ny = this.rowY[i];
            int nh = this.navH - 2;
            boolean on = i == this.tab;
            boolean hv = mx >= bx && mx < bx + bw && my >= ny && my < ny + nh;
            this.hov[i] += ((hv ? 1.0F : 0.0F) - this.hov[i]) * 0.3F;
            float t = this.hov[i];
            int slide = (int)(t * 2.0F);
            if (on) {
               float pu = (float)(0.5 + 0.5 * Math.sin(nowN / 600.0));
               Theme.rrect(g, bx, ny, bw, nh, 5, Theme.alpha(gc, 40));
               Theme.hgrad(g, bx + 1, ny + 1, bw - 2, nh - 2, Theme.alpha(gc, 70), Theme.alpha(gc, 6));
               Theme.ring(g, bx, ny, bw, nh, 5, Theme.alpha(gc, 150));
               g.fill(bx - 1, ny + 3, bx + 2, ny + nh - 3, gc);
               Theme.rrect(g, bx - 3, ny + 2, 6, nh - 4, 3, Theme.alpha(gc, (int)(40.0F + 50.0F * pu)));
            } else if (t > 0.02F) {
               Theme.rrect(g, bx, ny, bw, nh, 5, Theme.alpha(gc, (int)(34.0F * t)));
            }
            int ts = Math.min(nh - 2, 18);
            int tx = cp ? this.SIDE / 2 - ts / 2 : bx + 6 + slide;
            int ty2 = ny + (nh - ts) / 2;
            Theme.rrect(g, tx, ty2, ts, ts, 4, Theme.alpha(gc, on ? 120 : (int)(34.0F + 60.0F * t)));
            Theme.ring(g, tx, ty2, ts, ts, 4, Theme.alpha(gc, on ? 230 : (int)(70.0F + 120.0F * t)));
            Theme.bitmap(g, ICONS[i], tx + (ts - 9) / 2, ty2 + (ts - 9) / 2, on ? 0xFFFFFFFF : Theme.mix(gc, 0xFFFFFFFF, t * 0.6F));
            if (cp) {
               if (hv) {
                  hoverTab = this.pages[i].title();
               }
            } else {
               int lc = on ? 0xFFFFE6A7 : Theme.mix(0xFFB9B3E0, 0xFFFFFFFF, t);
               g.text(this.font, Theme.fit(this.font, this.pages[i].title(), bw - ts - 22), tx + ts + 7, ny + (nh - 8) / 2, lc, on);
               if (on) {
                  g.text(this.font, "›", bx + bw - 10, ny + (nh - 8) / 2, gc, false);
               } else if (t > 0.3F) {
                  g.text(this.font, "›", bx + bw - 10 + (int)((1.0F - t) * 3.0F), ny + (nh - 8) / 2, Theme.alpha(gc, (int)(255.0F * t)), false);
               }
            }
         }
      }

      if (hoverTab != null) {
         this.tooltip(g, List.of(Component.literal(hoverTab)), mx, my);
      }

      String st;
      String time = null;
      int sc;
      if (Data.loading()) {
         st = Fmt.tr("lädt…", "loading…");
         sc = -18905;
      } else if (Data.error != null && Data.bazaar.isEmpty()) {
         st = "offline";
         sc = -303249;
      } else if (Data.updatedAt > 0L) {
         time = DateFormat.getTimeInstance(2).format(new Date(Data.updatedAt));
         st = Fmt.tr("Stand ", "Updated ") + time;
         sc = -13315175;
      } else {
         st = "–";
         sc = -7892824;
      }

      float blink = (float)(0.55 + 0.45 * Math.sin(System.currentTimeMillis() / 400.0));
      if (cp) {
         Theme.rrect(g, this.SIDE / 2 - 3, this.H - 14, 6, 6, 3, Theme.alpha(sc, (int)(255.0F * blink)));
         if (mx >= 0 && mx < this.SIDE && my >= this.H - 22) {
            this.tooltip(g, List.of(Component.literal(st)), mx, my);
         }
         this.socialButton(g, px, py);
      } else {
         int ly = this.H - 64;
         Theme.box(g, 10, ly, 66, 26, -15789022, -14735552);
         Theme.rrect(g, 17, ly + 6, 5, 5, 2, Theme.alpha(sc, (int)(255.0F * blink)));
         g.text(this.font, "Live", 26, ly + 5, -1446409, false);
         g.text(this.font, Theme.fit(this.font, time == null ? st : time, 56), 17, ly + 15, -10656384, false);
         if (mx >= 10 && mx < 76 && my >= ly && my < ly + 26) {
            this.tooltip(g, List.of(Component.literal(st)), mx, my);
         }
         this.socialButton(g, px, py);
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
      super.extractRenderState(g);
      if (this.socials) {
         g.nextStratum();
         this.socialPopup(g, px, py);
      }
      g.pose().popMatrix();
   }

   private static void dashed(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
      for (int i = 3; i < w - 3; i += 4) {
         Boxes.add(x + i, y, x + Math.min(w - 3, i + 2), y + 1, c);
         Boxes.add(x + i, y + h - 1, x + Math.min(w - 3, i + 2), y + h, c);
      }

      for (int j = 3; j < h - 3; j += 4) {
         Boxes.add(x, y + j, x + 1, y + Math.min(h - 3, j + 2), c);
         Boxes.add(x + w - 1, y + j, x + w, y + Math.min(h - 3, j + 2), c);
      }

      Boxes.add(x + 1, y + 1, x + 3, y + 2, c);
      Boxes.add(x + 1, y + 1, x + 2, y + 3, c);
      Boxes.add(x + w - 3, y + 1, x + w - 1, y + 2, c);
      Boxes.add(x + w - 2, y + 1, x + w - 1, y + 3, c);
      Boxes.add(x + 1, y + h - 2, x + 3, y + h - 1, c);
      Boxes.add(x + 1, y + h - 3, x + 2, y + h - 1, c);
      Boxes.add(x + w - 3, y + h - 2, x + w - 1, y + h - 1, c);
      Boxes.add(x + w - 2, y + h - 3, x + w - 1, y + h - 1, c);
      Boxes.flush(g);
   }

   private MouseButtonEvent v(MouseButtonEvent e) {
      return new MouseButtonEvent(e.x() * this.f, e.y() * this.f, e.buttonInfo());
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent re, boolean doubled) {
      MouseButtonEvent e = this.v(re);
      if (this.socials) {
         int hit = this.socialAt(e.x(), e.y());
         if (hit >= 0 && net.skynet.compat.Mc.button(e) == 1) {
            copyLink.accept(SOCIAL_URL[hit]);
            this.copied = hit;
            this.copiedAt = System.currentTimeMillis();
         } else if (hit >= 0) {
            this.socials = false;
            openLink.accept(SOCIAL_URL[hit]);
         } else if (!in(this.socialBox(), e.x(), e.y())) {
            this.socials = false;
         }
         return true;
      }
      if (in(this.socialBtn(), e.x(), e.y())) {
         this.socials = true;
         return true;
      }
      if (e.x() < this.SIDE) {
         boolean cp = this.compact();
         int sy = cp ? 32 : 62;
         int top = this.navTop();
         if (e.y() >= sy && e.y() < sy + 20) {
            this.switchTab(TAB_KEYS.indexOf("preis"));
            return true;
         } else {
            int hit = -1;
            for (int k = 0; k < this.pages.length; k++) {
               if (e.y() >= this.rowY[k] && e.y() < this.rowY[k] + this.navH) {
                  hit = k;
               }
            }
            if (hit >= 0) {
               this.switchTab(hit);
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
         return this.pages[this.tab].click(e.x(), e.y(), net.skynet.compat.Mc.button(e));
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
