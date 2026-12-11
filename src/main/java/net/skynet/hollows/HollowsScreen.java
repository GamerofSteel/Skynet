package net.skynet.hollows;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.UiScale;

public class HollowsScreen extends Screen {
   private final List<HollowsScreen.Hit> hits = new ArrayList<>();
   private float f = 1.0F;
   private int W;
   private int H;
   private double wpScroll = 0.0;

   public HollowsScreen() {
      super(Component.literal("SkyNet Crystal Hollows"));
   }

   protected void init() {
      double gui = this.minecraft.getWindow().getGuiScale();
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
      g.fill(0, 0, this.width, this.height, -184088305);
      long now = System.currentTimeMillis();
      Crystal[] cs = Crystal.values();

      for (int i = 0; i < cs.length; i++) {
         int x0 = this.width * i / cs.length;
         int x1 = this.width * (i + 1) / cs.length;
         float pu = (float)(0.5 + 0.5 * Math.sin(now / 1200.0 + i));
         g.fillGradient(x0, 0, x1, 70, Theme.alpha(cs[i].color, (int)(16.0F + 16.0F * pu)), Theme.alpha(cs[i].color, 0));
      }

      Random r = new Random(11L);

      for (int i = 0; i < 50; i++) {
         float sx = r.nextFloat() * this.width;
         float sp = 6.0F + r.nextFloat() * 14.0F;
         float ph = r.nextFloat() * 1000.0F;
         float y = this.height - ((float)now / 1000.0F * sp + ph * 3.0F) % (this.height + 20);
         float x = sx + (float)Math.sin(now / 1600.0 + ph) * 5.0F;
         int a = (int)(50.0 + 70.0 * Math.abs(Math.sin(now / 650.0 + ph)));
         int c = Theme.alpha(cs[i % cs.length].color, a);
         g.fill((int)x, (int)y, (int)x + 1, (int)y + 3, c);
         g.fill((int)x - 1, (int)y + 1, (int)x + 2, (int)y + 2, c);
      }
   }

   private boolean over(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private int pill(GuiGraphicsExtractor g, int x, int y, String label, boolean primary, int mx, int my, Runnable r) {
      return net.skynet.common.Chrome.pill(g, this.font, x, y, label, primary, AC, mx, my, this.adder(), r);
   }

   private int stepperWidth(String label, String widest) {
      return this.font.width(label) + 6 + this.font.width("−") + 16 + 4 + this.font.width(widest) + 4 + this.font.width("+") + 16;
   }

   private int stepper(GuiGraphicsExtractor g, int x, int y, String label, String val, String widest, int mx, int my, Runnable minus, Runnable plus) {
      g.text(this.font, label, x, y + 5, -7892824, false);
      int cx = x + this.font.width(label) + 6;
      cx += this.pill(g, cx, y, "−", false, mx, my, minus) + 4;
      int vw = Math.max(this.font.width(val), this.font.width(widest));
      g.text(this.font, val, cx + (vw - this.font.width(val)) / 2, y + 5, -10390, false);
      cx += vw + 4;
      cx += this.pill(g, cx, y, "+", false, mx, my, plus);
      return cx - x;
   }

   private int toggle(GuiGraphicsExtractor g, int x, int y, String label, boolean on, int mx, int my, Runnable r) {
      int w = this.font.width(label) + 28;
      boolean hov = this.over(mx, my, x, y, w, 18);
      Theme.box(g, x, y, w, 18, hov ? -15393746 : -15789022, on ? Theme.alpha(-18905, 153) : -14735552);
      Theme.box(g, x + 6, y + 5, 8, 8, on ? -18905 : -15393746, on ? -18905 : -13945515);
      g.text(this.font, label, x + 20, y + 5, on ? -1446409 : -7892824, false);
      this.hits.add(new HollowsScreen.Hit(x, y, w, 18, r));
      return w;
   }

   private int seg(GuiGraphicsExtractor g, int x, int y, String[] opts, int sel, int mx, int my, IntConsumer on) {
      int total = 4;

      for (String o : opts) {
         total += this.font.width(o) + 16;
      }

      Theme.box(g, x, y, total, 18, -15789022, -14735552);
      int cx = x + 2;

      for (int i = 0; i < opts.length; i++) {
         int ow = this.font.width(opts[i]) + 16;
         if (i == sel) {
            Theme.round(g, cx, y + 2, ow, 14, -18905);
         }

         g.text(this.font, opts[i], cx + 8, y + 5, i == sel ? -16316145 : -7892824, false);
         int idx = i;
         this.hits.add(new HollowsScreen.Hit(cx, y + 2, ow, 14, () -> on.accept(idx)));
         cx += ow;
      }

      return total;
   }

   private void card(GuiGraphicsExtractor g, int x, int y, int w, int h, String title, int accent) {
      net.skynet.common.Chrome.card(g, this.font, x, y, w, h, title, accent);
   }

   private static final int AC = -5796870;
   private final long opened = System.currentTimeMillis();
   private double setScroll = 0.0;
   private int setX;
   private int setY;
   private int setW;
   private int setH;

   private net.skynet.common.Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new HollowsScreen.Hit(x, y, w, h, r));
   }

   private boolean inSet(int mx, int my) {
      return mx >= this.setX && mx < this.setX + this.setW && my >= this.setY && my < this.setY + this.setH;
   }

   private int head(GuiGraphicsExtractor g, int x, int y, int w, String t) {
      y += 4;
      g.text(this.font, "§l" + t, x, y, AC, false);
      g.fill(x, y + 11, x + w, y + 12, Theme.alpha(AC, 70));
      return y + 16;
   }

   /** Schalter-Zeile über die ganze Breite (Look der Skill-Menüs). */
   private int vt(GuiGraphicsExtractor g, int x, int y, int w, String label, boolean on, int mx, int my, Runnable r) {
      boolean hov = this.over(mx, my, x, y, w, 18) && this.inSet(mx, my);
      net.skynet.common.Chrome.rowBox(g, x, y, w, 18, on, hov, AC);
      net.skynet.common.Chrome.switchAt(g, x + w - 26, y + 4, on, true, AC);
      g.text(this.font, Theme.fit(this.font, label, w - 36), x + 7, y + 5, on ? -1446409 : -7892824, false);
      this.hits.add(new HollowsScreen.Hit(x, y, w, 18, r));
      return y + 21;
   }

   private void sbtn(GuiGraphicsExtractor g, int bx, int y, String s, int mx, int my, Runnable r) {
      boolean hov = this.over(mx, my, bx, y + 2, 14, 14);
      Theme.box(g, bx, y + 2, 14, 14, hov ? Theme.alpha(AC, 120) : -15393746, -13945515);
      g.text(this.font, s, bx + 7 - this.font.width(s) / 2, y + 5, -1446409, false);
      this.hits.add(new HollowsScreen.Hit(bx, y + 2, 14, 14, r));
   }

   /** Zahlen-Zeile mit − / +. */
   private int vs(GuiGraphicsExtractor g, int x, int y, int w, String label, String val, int mx, int my, Runnable minus, Runnable plus) {
      boolean hov = this.over(mx, my, x, y, w, 18) && this.inSet(mx, my);
      net.skynet.common.Chrome.rowBox(g, x, y, w, 18, false, hov, AC);
      g.text(this.font, Theme.fit(this.font, label, w - 90), x + 7, y + 5, -1446409, false);
      int bx = x + w - 16;
      this.sbtn(g, bx, y, "+", mx, my, plus);
      int vw = Math.max(34, this.font.width(val) + 6);
      g.text(this.font, val, bx - 2 - vw / 2 - this.font.width(val) / 2, y + 5, Theme.mix(AC, -1, 0.35F), false);
      this.sbtn(g, bx - vw - 16, y, "−", mx, my, minus);
      return y + 21;
   }

   /** Auswahl-Zeile (Segmente rechts, bei Platzmangel darunter). */
   private int vseg(GuiGraphicsExtractor g, int x, int y, int w, String label, String[] opts, int sel, int mx, int my, IntConsumer on) {
      int sw = 4;
      for (String o : opts) {
         sw += this.font.width(o) + 12;
      }
      boolean below = this.font.width(label) + sw + 20 > w;
      int h = below ? 38 : 18;
      net.skynet.common.Chrome.rowBox(g, x, y, w, h, false, false, AC);
      g.text(this.font, label, x + 7, y + 5, -1446409, false);
      int bx = below ? x + 6 : x + w - sw - 3;
      int by = below ? y + 18 : y + 1;
      Theme.box(g, bx, by, sw, 16, -15393746, -14735552);
      int cx = bx + 2;
      for (int i = 0; i < opts.length; i++) {
         int ow = this.font.width(opts[i]) + 12;
         if (i == sel) {
            Theme.round(g, cx, by + 2, ow, 12, AC);
         }
         g.text(this.font, opts[i], cx + 6, by + 4, i == sel ? -16316145 : -7892824, false);
         int idx = i;
         this.hits.add(new HollowsScreen.Hit(cx, by + 2, ow, 12, () -> on.accept(idx)));
         cx += ow;
      }
      return y + h + 3;
   }

   public void extractRenderState(GuiGraphicsExtractor g, int rmx, int rmy, float pt) {
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      net.skynet.common.Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - net.skynet.common.Chrome.ease(this.opened)) * 14.0F);
      Minecraft mc = Minecraft.getInstance();
      List<Component> tip = null;
      String sub = Hollows.inHollows
         ? Theme.tr("§aIn den Crystal Hollows", "§aIn the Crystal Hollows")
            + " §7· "
            + (Hollows.zone.isEmpty() ? "–" : Hollows.zone)
            + (Hollows.lobby.isEmpty() ? "" : " §8· Lobby " + Hollows.lobby)
         : Theme.tr("§7Nicht in den Crystal Hollows – Wegpunkte & Minimap erscheinen dort automatisch", "§7Not in the Crystal Hollows – waypoints & minimap appear there automatically");
      String[][] chips = new String[][]{
         {Theme.tr("Runs", "Runs"), String.valueOf(Config.D.runs.size())},
         {Theme.tr("Bestzeit", "Best"), Config.best() > 0L ? Theme.time(Config.best()) : "–"},
         {Theme.tr("Schnitt", "Avg"), Config.avg() > 0L ? Theme.time(Config.avg()) : "–"},
         {"Run", Hollows.runStart > 0L ? Theme.time(System.currentTimeMillis() - Hollows.runStart) : "–"}
      };
      net.skynet.common.Chrome.header(g, this.font, this.W, "hollows", new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.AMETHYST_CLUSTER),
         "Hollows", "Crystal Hollows · Nucleus Runs", AC, sub, chips, mx, my, this.adder());
      List<Object[]> foot = new ArrayList<>();
      foot.add(new Object[]{Theme.tr("▶ Case-Opening testen", "▶ Test case opening"), (Runnable)() -> {
         this.onClose();
         Gamble.simulate();
      }});
      foot.add(new Object[]{Theme.tr("⏱ Run starten", "⏱ Start run"), (Runnable)() -> Hollows.runStart = System.currentTimeMillis()});
      net.skynet.common.Chrome.footer(g, this.font, this.W, this.H, AC, mx, my, this.adder(), "hollows", foot, this::onClose);
      net.skynet.common.Chrome.Cols C = net.skynet.common.Chrome.cols(this.W, this.H);
      int top = C.top;
      int ch = C.ch;
      int leftW = C.lw;
      int lx = C.lx;
      int mapX = C.mx;
      int mapW = C.mw;
      int rx = C.rx;
      int rightW = C.rw;

      // ---- Links: Crystals ----
      this.card(g, lx, top, leftW, ch, Theme.tr("Crystals · " + Hollows.placed() + "/5 platziert", "Crystals · " + Hollows.placed() + "/5 placed"), AC);
      int rowH = Math.min(58, (ch - 30) / 5);
      int ry = top + 24;
      for (Crystal c : Crystal.values()) {
         Crystal.State st = Hollows.STATES.get(c);
         boolean hov = this.over(mx, my, lx + 8, ry, leftW - 16, rowH - 4);
         Theme.box(
            g,
            lx + 8,
            ry,
            leftW - 16,
            rowH - 4,
            hov ? -15393746 : Theme.alpha(-15393746, 170),
            st == Crystal.State.PLACED ? Theme.alpha(-13315175, 153) : (st == Crystal.State.FOUND ? Theme.alpha(c.color, 153) : -14735552)
         );
         g.fill(lx + 9, ry + 2, lx + 11, ry + rowH - 6, c.color);
         WebIcons.draw(g, c.icon, lx + 16, ry + (rowH - 4) / 2 - 10, 20, c.color);
         g.text(this.font, c.name, lx + 42, ry + 6, c.color, true);
         String stTxt = st == Crystal.State.PLACED
            ? Theme.tr("✔ Platziert", "✔ Placed")
            : (st == Crystal.State.FOUND ? Theme.tr("● Gefunden", "● Found") : Theme.tr("○ Nicht gefunden", "○ Not found"));
         int stCol = st == Crystal.State.PLACED ? -13315175 : (st == Crystal.State.FOUND ? -10390 : -10656384);
         int sw0 = this.font.width(stTxt) + 12;
         Theme.box(g, lx + leftW - 16 - sw0 - 4, ry + 4, sw0, 13, -15789022, Theme.alpha(stCol, 170));
         g.text(this.font, stTxt, lx + leftW - 16 - sw0 + 2, ry + 7, stCol, false);
         g.text(this.font, Theme.fit(this.font, "§7" + c.zone + " §8· " + c.region, leftW - 70), lx + 42, ry + 18, -7892824, false);
         Config.WP wp = Hollows.waypointFor(c);
         String dist = wp == null
            ? Theme.tr("§8kein Wegpunkt – Gebiet einmal betreten", "§8no waypoint – enter the area once")
            : (mc.player == null ? "" : "§b" + Math.round(Math.sqrt(mc.player.distanceToSqr(wp.x, wp.y, wp.z))) + "m §8· " + wp.x + " " + wp.y + " " + wp.z);
         if (rowH >= 44) {
            g.text(this.font, Theme.fit(this.font, dist, leftW - 70), lx + 42, ry + 30, -1446409, false);
         }
         if (hov) {
            tip = List.of(Component.literal(c.name + " Crystal").withColor(c.color), Component.literal("§7" + c.how()));
         }
         ry += rowH;
      }

      // ---- Mitte: Karte + Wegpunkte ----
      int mapCH = Math.max(120, Math.min(ch - 110, mapW + 22));
      this.card(g, mapX, top, mapW, mapCH, Theme.tr("Karte", "Map"), -18905);
      int ms = Math.min(mapW - 24, mapCH - 40);
      Minimap.draw(g, mapX + (mapW - ms) / 2, top + 26, ms, true);
      g.text(
         this.font,
         Theme.fit(this.font, Theme.tr("§8Gold = du · Punkte = Wegpunkte · ✔ = platziert", "§8Gold = you · dots = waypoints · ✔ = placed"), mapW - 20),
         mapX + 10,
         top + mapCH - 11,
         -10656384,
         false
      );
      int wtop = top + mapCH + 10;
      int wpH = ch - mapCH - 10;
      this.card(g, mapX, wtop, mapW, wpH, Theme.tr("Wegpunkte dieser Lobby", "Waypoints in this lobby"), -10696449);
      int by = wtop + 22;
      int px = mapX + 10;
      px += this.pill(g, px, by, Theme.tr("+ Hier setzen", "+ Set here"), true, mx, my,
            () -> HollowsClient.addHere(Theme.tr("Wegpunkt ", "Waypoint ") + (Config.D.waypoints.size() + 1))) + 4;
      this.pill(g, px, by, Theme.tr("Lobby leeren", "Clear lobby"), false, mx, my, HollowsClient::clearLobby);
      List<Config.WP> wps = Hollows.waypoints();
      int listTop = by + 24;
      int listH = wtop + wpH - 6 - listTop;
      int wr = 22;
      this.wpScroll = Math.max(0.0, Math.min(this.wpScroll, Math.max(0, wps.size() * wr - listH)));
      g.enableScissor(mapX + 1, listTop, mapX + mapW - 1, listTop + Math.max(0, listH));
      for (int i = 0; i < wps.size(); i++) {
         Config.WP w = wps.get(i);
         int yy = listTop + i * wr - (int)this.wpScroll;
         if (yy > listTop + listH) {
            break;
         }
         Theme.box(g, mapX + 8, yy, mapW - 16, wr - 3, Theme.alpha(-15393746, 170), -14735552);
         g.fill(mapX + 9, yy + 2, mapX + 11, yy + wr - 5, w.color);
         String d = mc.player == null ? "" : Math.round(Math.sqrt(mc.player.distanceToSqr(w.x, w.y, w.z))) + "m";
         String nm = (w.approx ? "§7" : "")
            + w.name
            + (w.approx
               ? Theme.tr(" §8(ungefähr)", " §8(approx.)")
               : (w.prec >= 5
                  ? Theme.tr(" §a✔ exakt", " §a✔ exact")
                  : (w.prec == 4
                     ? Theme.tr(" §a✔ bestätigt", " §a✔ verified")
                     : (w.prec == 3 ? Theme.tr(" §b(vermutet)", " §b(suspected)") : (w.prec == 2 ? Theme.tr(" §7(Mitte, wird genauer)", " §7(center, refining)") : "")))))
            + (w.from != null && !w.from.isEmpty() && !w.name.contains(w.from) ? " §8· " + w.from : "");
         g.text(this.font, Theme.fit(this.font, nm, mapW - 96), mapX + 16, yy + 6, -1446409, false);
         g.text(this.font, d, mapX + mapW - 50 - this.font.width(d), yy + 6, -10696449, false);
         if (my >= listTop && my < listTop + listH && yy >= listTop - 4 && !w.approx) {
            Config.WP target = w;
            boolean hovS = this.over(mx, my, mapX + mapW - 44, yy + 2, 14, 14);
            g.text(this.font, "↗", mapX + mapW - 40, yy + 6, hovS ? -18905 : -10656384, false);
            this.hits.add(new HollowsScreen.Hit(mapX + mapW - 44, yy + 2, 14, 14, () -> SharedWaypoints.share(target)));
            if (hovS) {
               tip = List.of(Component.literal(Theme.tr("§eIn den Party-Chat schreiben (du schickst mit Enter ab)", "§eWrite into party chat (you send it with Enter)")));
            }
            if (!"NUCLEUS".equals(w.kind)) {
               boolean hov = this.over(mx, my, mapX + mapW - 26, yy + 2, 14, 14);
               g.text(this.font, "✕", mapX + mapW - 22, yy + 6, hov ? -303249 : -10656384, false);
               this.hits.add(new HollowsScreen.Hit(mapX + mapW - 26, yy + 2, 14, 14, () -> {
                  Config.D.waypoints.remove(target);
                  Config.save();
               }));
            }
         }
      }
      g.disableScissor();

      // ---- Rechts: Einstellungen (scrollbar, alle Optionen) ----
      this.card(g, rx, top, rightW, ch, Theme.tr("Einstellungen", "Settings"), -18905);
      this.setX = rx;
      this.setY = top + 22;
      this.setW = rightW;
      this.setH = ch - 26 - 26;
      int hs = this.hits.size();
      g.enableScissor(rx + 2, this.setY, rx + rightW - 2, this.setY + this.setH);
      int sx = rx + 10;
      int sw = rightW - 24;
      int sy = this.setY + 2 - (int)this.setScroll;
      Runnable save = Config::save;
      sy = this.head(g, sx, sy, sw, Theme.tr("Anzeige", "Display"));
      sy = this.vt(g, sx, sy, sw, "Minimap", Config.D.minimap, mx, my, () -> {
         Config.D.minimap = !Config.D.minimap;
         save.run();
      });
      sy = this.vt(g, sx, sy, sw, Theme.tr("Marker", "Markers"), Config.D.markers, mx, my, () -> {
         Config.D.markers = !Config.D.markers;
         save.run();
      });
      sy = this.vt(g, sx, sy, sw, Theme.tr("Strahlen", "Beams"), Config.D.beams, mx, my, () -> {
         Config.D.beams = !Config.D.beams;
         save.run();
      });
      sy = this.vt(g, sx, sy, sw, Theme.tr("Run-Timer", "Run timer"), Config.D.timer, mx, my, () -> {
         Config.D.timer = !Config.D.timer;
         save.run();
      });
      sy = this.vt(g, sx, sy, sw, Theme.tr("Wegpunkte immer anzeigen", "Always show waypoints"), Config.D.alwaysWaypoints, mx, my, () -> {
         Config.D.alwaysWaypoints = !Config.D.alwaysWaypoints;
         save.run();
      });

      sy = this.head(g, sx, sy, sw, Theme.tr("HUD-Karte im Spiel", "In-game HUD map"));
      sy = this.vs(g, sx, sy, sw, Theme.tr("Größe", "Size"), Config.D.mapPx + " px", mx, my, () -> {
         Config.D.mapPx = Math.max(80, Config.D.mapPx - 20);
         save.run();
      }, () -> {
         Config.D.mapPx = Math.min(400, Config.D.mapPx + 20);
         save.run();
      });
      int[] cmap = new int[]{1, 0, 3, 2};
      int csel = 0;
      for (int i = 0; i < 4; i++) {
         if (cmap[i] == Config.D.mapCorner) {
            csel = i;
         }
      }
      sy = this.vseg(g, sx, sy, sw, Theme.tr("Ecke", "Corner"), new String[]{"↖", "↗", "↙", "↘"}, csel, mx, my, i -> {
         Config.D.mapCorner = cmap[i];
         save.run();
      });
      int[] ops = new int[]{100, 85, 60, 40};
      int osel = 1;
      for (int i = 0; i < 4; i++) {
         if (ops[i] == Config.D.mapOpacity) {
            osel = i;
         }
      }
      sy = this.vseg(g, sx, sy, sw, Theme.tr("Deckkraft", "Opacity"), new String[]{"100%", "85%", "60%", "40%"}, osel, mx, my, i -> {
         Config.D.mapOpacity = ops[i];
         save.run();
      });
      sy = this.vseg(g, sx, sy, sw, Theme.tr("HUD-Größe", "HUD size"), new String[]{Theme.tr("Klein", "Small"), "Normal", Theme.tr("Groß", "Large")},
         Math.max(0, Math.min(2, Config.D.hudScale - 1)), mx, my, i -> {
            Config.D.hudScale = i + 1;
            save.run();
         });
      sy = this.vt(g, sx, sy, sw, Theme.tr("Beschriftung", "Labels"), Config.D.mapLabels, mx, my, () -> {
         Config.D.mapLabels = !Config.D.mapLabels;
         save.run();
      });
      sy = this.vt(g, sx, sy, sw, Theme.tr("Koordinaten", "Coordinates"), Config.D.mapCoords, mx, my, () -> {
         Config.D.mapCoords = !Config.D.mapCoords;
         save.run();
      });

      sy = this.head(g, sx, sy, sw, "Case-Opening");
      sy = this.vt(g, sx, sy, sw, Theme.tr("Case-Opening", "Case opening"), Config.D.spin, mx, my, () -> {
         Config.D.spin = !Config.D.spin;
         save.run();
      });
      sy = this.vs(g, sx, sy, sw, Theme.tr("Dauer", "Duration"), Config.D.spinSec + " s", mx, my, () -> {
         Config.D.spinSec = Math.max(3, Config.D.spinSec - 1);
         save.run();
      }, () -> {
         Config.D.spinSec = Math.min(15, Config.D.spinSec + 1);
         save.run();
      });
      sy = this.vs(g, sx, sy, sw, Theme.tr("Antäuschen", "Tease"), Config.D.teaseChance + " %", mx, my, () -> {
         Config.D.teaseChance = Math.max(0, Config.D.teaseChance - 10);
         save.run();
      }, () -> {
         Config.D.teaseChance = Math.min(100, Config.D.teaseChance + 10);
         save.run();
      });
      sy = this.vseg(g, sx, sy, sw, Theme.tr("Ziel", "Target"), new String[]{Theme.tr("Teuerstes", "Priciest"), Theme.tr("Seltenstes", "Rarest")},
         Config.D.gambleMode == 0 ? 0 : 1, mx, my, i -> {
            Config.D.gambleMode = i;
            save.run();
         });
      sy = this.vs(g, sx, sy, sw, Theme.tr("Schließen", "Close"), Config.D.autoCloseSec == 0 ? "ESC" : Config.D.autoCloseSec + " s", mx, my, () -> {
         Config.D.autoCloseSec = Math.max(0, Config.D.autoCloseSec - 1);
         save.run();
      }, () -> {
         Config.D.autoCloseSec = Math.min(15, Config.D.autoCloseSec + 1);
         save.run();
      });

      sy = this.head(g, sx, sy, sw, Theme.tr("Mines of Divan", "Mines of Divan"));
      sy = this.vt(g, sx, sy, sw, Theme.tr("Schatz-Finder (Divan)", "Treasure finder (Divan)"), Config.D.metalDetector, mx, my, () -> {
         Config.D.metalDetector = !Config.D.metalDetector;
         save.run();
      });
      sy = this.vt(g, sx, sy, sw, Theme.tr("Leitstrahl", "Guide beam"), Config.D.divanGuide, mx, my, () -> {
         Config.D.divanGuide = !Config.D.divanGuide;
         save.run();
      });
      sy = this.vt(g, sx, sy, sw, Theme.tr("In den Mines nur Schatz zeigen", "Only show treasure in the Mines"), Config.D.divanFocus, mx, my, () -> {
         Config.D.divanFocus = !Config.D.divanFocus;
         save.run();
      });

      sy = this.head(g, sx, sy, sw, Theme.tr("Wegpunkte & Skyblocker", "Waypoints & Skyblocker"));
      sy = this.vt(g, sx, sy, sw, Theme.tr("Geteilte Wegpunkte aus dem Chat", "Shared waypoints from chat"), Config.D.chatWaypoints, mx, my, () -> {
         Config.D.chatWaypoints = !Config.D.chatWaypoints;
         save.run();
      });
      sy = this.vt(g, sx, sy, sw, Theme.tr("Orte von Skyblocker übernehmen", "Use Skyblocker's locations"), Config.D.skyblockerBridge, mx, my, () -> {
         Config.D.skyblockerBridge = !Config.D.skyblockerBridge;
         save.run();
      });
      String sbs = !SkyblockerBridge.installed()
         ? Theme.tr("§8Skyblocker nicht installiert", "§8Skyblocker not installed")
         : (SkyblockerBridge.status.isEmpty()
            ? Theme.tr("§7Skyblocker bereit", "§7Skyblocker ready")
            : (!SkyblockerBridge.status.contains("nicht") && !SkyblockerBridge.status.contains("not") ? "§a" : "§c")
               + SkyblockerBridge.status
               + (SkyblockerBridge.lastCount > 0 ? " §7· " + SkyblockerBridge.lastCount + Theme.tr(" Orte", " places") : ""));
      g.text(this.font, Theme.fit(this.font, sbs, sw - 8), sx + 7, sy, -1446409, false);
      sy += 13;
      sy = this.vt(g, sx, sy, sw, Theme.tr("Skyblocker-Doppelungen aus", "Turn off Skyblocker duplicates"), Config.D.hideSkyblockerDup, mx, my, () -> {
         Config.D.hideSkyblockerDup = !Config.D.hideSkyblockerDup;
         save.run();
         if (Config.D.hideSkyblockerDup) {
            SkyblockerBridge.tuneSkyblocker();
         }
      });
      g.disableScissor();
      // Klickflächen außerhalb des sichtbaren Bereichs verwerfen
      for (int ix = this.hits.size() - 1; ix >= hs; ix--) {
         HollowsScreen.Hit h = this.hits.get(ix);
         if (h.y() < this.setY || h.y() + h.h() > this.setY + this.setH) {
            this.hits.remove(ix);
         }
      }
      int used = sy + (int)this.setScroll - this.setY;
      this.setScroll = Math.max(0.0, Math.min(this.setScroll, Math.max(0, used - this.setH + 6)));
      net.skynet.common.Chrome.scrollbar(g, rx + rightW - 5, this.setY, this.setH, this.setScroll, used, AC);
      g.text(
         this.font,
         Theme.fit(this.font, (Hollows.inHollows ? "§a● " : "§c● ") + Theme.tr("Erkennung: ", "Detection: ") + "§7" + Hollows.debug, rightW - 20),
         rx + 10,
         top + ch - 16,
         -1446409,
         false
      );
      if (tip != null) {
         g.setComponentTooltipForNextFrame(this.font, tip, rmx, rmy);
      }
      g.pose().popMatrix();
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      double mx = e.x() * this.f;
      double my = e.y() * this.f;

      for (int i = this.hits.size() - 1; i >= 0; i--) {
         HollowsScreen.Hit h = this.hits.get(i);
         if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }

      return super.mouseClicked(e, doubled);
   }

   public boolean mouseScrolled(double mx, double my, double h, double v) {
      if (this.inSet((int)(mx * this.f), (int)(my * this.f))) {
         this.setScroll = Math.max(0.0, this.setScroll - v * 24.0);
      } else {
         this.wpScroll -= v * 22.0;
      }
      return true;
   }

   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }
}
