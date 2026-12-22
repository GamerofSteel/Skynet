package net.skynet.money;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.common.ItemData;
import net.skynet.common.Theme;

/** SkyNet Money: Money-Methoden anlegen, Items zuordnen, Tracking starten, Statistik. */
public class MoneyScreen extends Screen {
   private static final int ACC = 0xFFFFB627;
   private static final int TXT = 0xFFE9EDF7;
   private static final int DIM = 0xFF8A93A8;
   private static final int FAINT = 0xFF5D6680;
   private static final int PANEL = 0xF0151A22;
   private static final int LINE = 0xFF2A3140;
   private static final String[][] PRESETS = {
      {"Red Sand", "Red Sand"},
      {"Gemstones", "Gemstone"},
      {"Mithril", "Mithril", "Titanium"},
      {"Gravel & Flint", "Gravel", "Flint"},
      {"Glacite", "Glacite"},
      {"Tungsten & Umber", "Tungsten", "Umber"},
      {"Sand", "=Sand", "=Enchanted Sand"},
      {"Hard Stone", "Hard Stone"},
      {"Mycelium", "Mycelium"},
      {"End Stone", "End Stone"}
   };
   private static int sel = 0;
   private final List<Hit> hits = new ArrayList<>();
   private EditBox nameBox;
   private EditBox addBox;
   private EditBox alertBox;
   private String addText = "";
   private String alertText = "";
   /** Methoden, deren Compact-Stufen schon ergänzt wurden (einmal pro Spielstart) */
   private static final java.util.Set<MoneyConfig.Method> EXPANDED = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
   private int lx, lw, rx, rw, top;

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }

   public MoneyScreen() {
      super(Component.literal("SkyNet Money"));
   }

   public boolean isPauseScreen() {
      return false;
   }

   private MoneyConfig.Method selected() {
      List<MoneyConfig.Method> l = MoneyConfig.D.methods;
      if (l.isEmpty()) {
         return null;
      }
      sel = Math.max(0, Math.min(l.size() - 1, sel));
      MoneyConfig.Method m = l.get(sel);
      if (EXPANDED.add(m) && Compact.expand(m)) {
         MoneyConfig.save();
      }
      return m;
   }

   // ---- Layout im gemeinsamen Look (virtuelle Koordinaten wie alle Modul-Menüs) ----
   private float f = 1.0F;
   private int W;
   private int H;
   private net.skynet.common.Chrome.Cols C;
   private final long opened = System.currentTimeMillis();
   private int vmx;
   private int vmy;

   private void layout() {
      this.f = net.skynet.UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
      this.C = net.skynet.common.Chrome.cols(this.W, this.H);
      this.top = this.C.top;
      this.lx = this.C.lx;
      this.lw = this.C.lw;
      // rx/rw = mittlere Karte (gewählte Methode)
      this.rx = this.C.mx;
      this.rw = this.C.mw;
   }

   private net.skynet.common.Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new Hit(x, y, w, h, r));
   }

   protected void init() {
      this.layout();
      MoneyConfig.Method m = this.selected();
      if (m != null) {
         this.nameBox = this.box(this.rx + 10, this.top + 36, this.rw - 20, "Method name", m.name, v -> {
            String n = v.trim();
            MoneyConfig.Method cur = this.selected();
            if (cur != null && !n.isEmpty() && (MoneyConfig.find(n) == null || MoneyConfig.find(n) == cur)) {
               if (MoneyConfig.D.active.equalsIgnoreCase(cur.name)) {
                  MoneyConfig.D.active = n;
               }
               cur.name = n;
               MoneyConfig.save();
            }
         });
         this.addBox = this.box(this.rx + 10, this.addY(m), this.rw - 76, "Add item, e.g. Red Sand  (=Sand = exact)", this.addText, v -> this.addText = v);
         this.alertBox = this.box(this.C.rx + 10, this.top + this.C.ch - 52, this.C.rw - 20, "Custom alert: text from chat", this.alertText, v -> this.alertText = v);
      } else {
         this.nameBox = null;
         this.addBox = null;
         this.alertBox = null;
      }
   }

   private int addY(MoneyConfig.Method m) {
      // Zeile unter der Item-Chip-Liste
      return this.top + 99 + this.chipRows(m) * 18;
   }

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      net.skynet.common.Chrome.background(g, this.width, this.height, ACC);
   }

   public void extractRenderState(GuiGraphicsExtractor g) { int rmx = g.mouseX(); int rmy = g.mouseY(); float pt = g.partialTicks();
      this.hits.clear();
      this.layout();
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      net.skynet.common.Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - net.skynet.common.Chrome.ease(this.opened)) * 14.0F);
      this.vmx = mx;
      this.vmy = my;
      MoneyConfig.Method act = Tracker.active();
      boolean anyRun = act != null;
      double sc0 = anyRun ? Tracker.estCoins() : Double.NaN;
      String st = act == null ? "§7No method running" : "§a● §f" + act.name + (Tracker.idle() ? " §8(paused)" : " §7tracking");
      net.skynet.common.Chrome.header(g, this.font, this.W, "money", net.skynet.common.Chrome.stack(net.minecraft.world.item.Items.GOLD_INGOT),
         "Money", "Money methods · collection & coins per hour", ACC, st,
         new String[][]{{"Methods", String.valueOf(MoneyConfig.D.methods.size())}, {"Coins/h", anyRun ? MoneyHud.coins(Tracker.perHour(sc0)) : "–"}},
         mx, my, this.adder());
      List<Object[]> foot = new ArrayList<>();
      foot.add(new Object[]{"↺ Reset session", (Runnable)Tracker::resetSession});
      foot.add(new Object[]{"✥ Move HUD", (Runnable)() -> this.minecraft.gui.setScreen(new MoneyMoveScreen(this))});
      net.skynet.common.Chrome.footer(g, this.font, this.W, this.H, ACC, mx, my, this.adder(), "money", foot, this::onClose);
      int top = this.top;
      int ch = this.C.ch;
      int bottom = top + ch;

      // ---- links: Methoden ----
      net.skynet.common.Chrome.card(g, this.font, this.lx, top, this.lw, ch, "Methods", ACC);
      int y = top + 24;
      List<MoneyConfig.Method> ms = MoneyConfig.D.methods;
      if (ms.isEmpty()) {
         g.text(this.font, "§8None yet – pick a preset", this.lx + 10, y + 2, FAINT, false);
         y += 16;
      }
      for (int i = 0; i < ms.size(); i++) {
         MoneyConfig.Method m = ms.get(i);
         boolean isSel = i == sel;
         boolean hov = this.over(mx, my, this.lx + 6, y, this.lw - 12, 24);
         if (isSel || hov) {
            Theme.round(g, this.lx + 6, y, this.lw - 12, 24, isSel ? 0xFF232A38 : 0xFF1A202B);
         }
         if (isSel) {
            g.fill(this.lx + 6, y + 3, this.lx + 8, y + 21, ACC);
         }
         boolean running = act == m;
         Theme.round(g, this.lx + 12, y + 9, 6, 6, running ? (Tracker.idle() ? 0xFFB0B040 : 0xFF3CFF5A) : 0xFF3A4252);
         g.text(this.font, Theme.fit(this.font, m.name, this.lw - 40), this.lx + 23, y + 4, isSel ? TXT : DIM, false);
         double life = m.totalMs > 60_000L ? m.totalCoins * 3_600_000.0 / m.totalMs : Double.NaN;
         g.text(this.font, Theme.fit(this.font, Double.isNaN(life) ? "§8no data yet" : "§6" + MoneyHud.coins(life) + "§8/h · " + MoneyHud.time(m.totalMs), this.lw - 40), this.lx + 23, y + 14, FAINT, false);
         int idx = i;
         this.hits.add(new Hit(this.lx + 6, y, this.lw - 12, 24, () -> {
            sel = idx;
            this.addText = "";
            this.rebuild();
         }));
         y += 26;
      }
      y += 4;
      this.pill(g, this.lx + 10, y, "+ New method", 1, mx, my, () -> {
         String n = "Method " + (MoneyConfig.D.methods.size() + 1);
         MoneyConfig.D.methods.add(new MoneyConfig.Method(n));
         sel = MoneyConfig.D.methods.size() - 1;
         MoneyConfig.save();
         this.rebuild();
      });
      y += 26;
      g.text(this.font, "PRESETS", this.lx + 10, y, FAINT, false);
      y += 12;
      int px = this.lx + 10;
      for (String[] p : PRESETS) {
         int pw = this.font.width(p[0]) + 14;
         if (px + pw > this.lx + this.lw - 8) {
            px = this.lx + 10;
            y += 19;
         }
         if (y > bottom - 20) {
            break;
         }
         px += this.pill(g, px, y, p[0], 0, mx, my, () -> {
            MoneyConfig.Method ex = MoneyConfig.find(p[0]);
            if (ex == null) {
               ex = new MoneyConfig.Method(p[0], java.util.Arrays.copyOfRange(p, 1, p.length));
               Compact.expand(ex);
               MoneyConfig.D.methods.add(ex);
               MoneyConfig.save();
            }
            sel = MoneyConfig.D.methods.indexOf(ex);
            this.rebuild();
         }) + 4;
      }

      // ---- Mitte: gewählte Methode ----
      MoneyConfig.Method m = this.selected();
      net.skynet.common.Chrome.card(g, this.font, this.rx, top, this.rw, ch, m == null ? "Method" : m.name, -18905);
      // ---- rechts: Einstellungen & Alerts ----
      int sx = this.C.rx;
      int sw = this.C.rw;
      net.skynet.common.Chrome.card(g, this.font, sx, top, sw, ch, "Settings & alerts", -18905);
      int ty = top + 24;
      ty = this.vt(g, sx + 10, ty, sw - 20, "Auto-detect", MoneyConfig.D.auto, mx, my, () -> MoneyConfig.D.auto = !MoneyConfig.D.auto);
      ty = this.vt(g, sx + 10, ty, sw - 20, "Count inventory", MoneyConfig.D.inventory, mx, my, () -> MoneyConfig.D.inventory = !MoneyConfig.D.inventory);
      ty = this.vt(g, sx + 10, ty, sw - 20, "Show HUD", MoneyConfig.D.hud, mx, my, () -> MoneyConfig.D.hud = !MoneyConfig.D.hud);
      if (m == null) {
         g.text(this.font, Theme.fit(this.font, "Create a method on the left or pick a preset.", this.rw - 20), this.rx + 12, top + 28, DIM, false);
         g.text(this.font, Theme.fit(this.font, "Then add the items you farm.", this.rw - 20), this.rx + 12, top + 40, FAINT, false);
         g.text(this.font, Theme.fit(this.font, "SkyNet counts them from sacks + inventory.", this.rw - 20), this.rx + 12, top + 52, FAINT, false);
         g.pose().popMatrix();
         return;
      }
      g.text(this.font, "NAME", this.rx + 10, top + 25, FAINT, false);
      this.field(g, this.nameBox);
      boolean running = act == m;
      int bx = this.rx + 10;
      int by = top + 60;
      bx += this.pill(g, bx, by, running ? "■ Stop" : "▶ Start tracking", 1, mx, my, () -> {
         if (Tracker.active() == m) {
            Tracker.stop();
         } else {
            Tracker.start(m);
         }
      }) + 4;
      if (running) {
         bx += this.pill(g, bx, by, "Reset session", 0, mx, my, Tracker::resetSession) + 4;
      }
      this.pill(g, bx, by, "Delete", 2, mx, my, () -> {
         if (Tracker.active() == m) {
            Tracker.stop();
         }
         MoneyConfig.D.methods.remove(m);
         sel = Math.max(0, sel - 1);
         MoneyConfig.save();
         this.rebuild();
      });

      // Items
      y = top + 84;
      g.text(this.font, Theme.fit(this.font, "TRACKED ITEMS §8– part of the name counts, =Name = exact", this.rw - 20), this.rx + 10, y, FAINT, false);
      y += 15;
      int ix = this.rx + 10;
      if (m.items.isEmpty()) {
         g.text(this.font, "§8No items yet – add one below", ix, y + 4, FAINT, false);
      }
      for (String p : new ArrayList<>(m.items)) {
         int cw = this.font.width(p) + 22;
         if (ix + cw > this.rx + this.rw - 10 && ix > this.rx + 10) {
            ix = this.rx + 10;
            y += 18;
         }
         boolean hov = this.over(mx, my, ix, y, cw, 15);
         Theme.round(g, ix, y, cw, 15, hov ? 0xFF3A2228 : 0xFF243042);
         g.text(this.font, p, ix + 6, y + 4, TXT, false);
         g.text(this.font, "✕", ix + cw - 11, y + 4, hov ? 0xFFFF6070 : FAINT, false);
         this.hits.add(new Hit(ix, y, cw, 15, () -> {
            m.items.remove(p);
            MoneyConfig.save();
            this.rebuild();
         }));
         ix += cw + 4;
      }
      // Hinzufügen
      this.field(g, this.addBox);
      int ay = this.addY(m);
      if (this.addBox != null) {
         this.pill(g, this.rx + this.rw - 10 - this.font.width("+ Add") - 14, ay + 2, "+ Add", 1, mx, my, this::addCurrent);
      }
      y = ay + 24;
      List<String> sug = ItemData.searchNames(this.addText, 12);
      if (!sug.isEmpty()) {
         g.text(this.font, "SUGGESTIONS", this.rx + 10, y, FAINT, false);
         y += 11;
         int sgx = this.rx + 10;
         for (String s2 : sug) {
            int sw2 = this.font.width(s2) + 12;
            if (sgx + sw2 > this.rx + this.rw - 10) {
               sgx = this.rx + 10;
               y += 17;
               if (y > bottom - 90) {
                  break;
               }
            }
            sgx += this.pill(g, sgx, y, s2, 0, mx, my, () -> this.addItem(s2)) + 4;
         }
         y += 22;
      }

      // Statistik
      y = Math.max(y + 4, ay + 30);
      int cw3 = (this.rw - 20 - 8) / 3;
      double sc = running ? Tracker.estCoins() : Double.NaN;
      double si = running ? Tracker.estItems() : 0.0;
      String[][] tiles = {
         {"COINS/H", running ? MoneyHud.coins(Tracker.perHour(sc)) : "–"},
         {"ITEMS/H", running ? MoneyHud.num(Tracker.perHour(si)) : "–"},
         {"SESSION", running ? MoneyHud.coins(sc) + " · " + MoneyHud.time(Tracker.activeMs) : "off"}
      };
      for (int k = 0; k < 3; k++) {
         int tx = this.rx + 10 + k * (cw3 + 4);
         Theme.box(g, tx, y, cw3, 30, 0xFF0F131A, k == 0 ? Theme.alpha(ACC, 150) : LINE);
         g.text(this.font, tiles[k][0], tx + 6, y + 5, FAINT, false);
         g.text(this.font, Theme.fit(this.font, tiles[k][1], cw3 - 12), tx + 6, y + 17, k == 0 ? ACC : TXT, false);
      }
      y += 38;
      if (running) {
         for (Map.Entry<String, Long> e : Tracker.top(6)) {
            if (y > bottom - 28) {
               break;
            }
            double p = Tracker.price(e.getKey());
            String r = "×" + MoneyHud.num(e.getValue()) + "  " + (Double.isNaN(p) ? "§8no price" : "§6" + MoneyHud.coins(p * e.getValue()));
            int rwid = this.font.width(Theme.strip(r));
            g.text(this.font, Theme.fit(this.font, e.getKey(), this.rw - 34 - rwid), this.rx + 14, y, TXT, false);
            g.text(this.font, r, this.rx + this.rw - 14 - rwid, y, DIM, false);
            y += 11;
         }
      }
      double life = m.totalMs > 60_000L ? m.totalCoins * 3_600_000.0 / m.totalMs : Double.NaN;
      g.text(this.font, Theme.fit(this.font, "§7All time: §6" + MoneyHud.coins(m.totalCoins) + " §7· §f" + MoneyHud.num(m.totalItems) + " §7items · §f"
         + MoneyHud.time(m.totalMs) + " §7· §6" + (Double.isNaN(life) ? "–" : MoneyHud.coins(life)) + "§7/h", this.rw - 20), this.rx + 10, bottom - 14, DIM, false);

      // Alerts (rechte Karte)
      ty += 6;
      g.text(this.font, "§l" + "ALERTS", sx + 10, ty, ACC, false);
      g.fill(sx + 10, ty + 11, sx + sw - 10, ty + 12, Theme.alpha(ACC, 70));
      ty += 15;
      g.text(this.font, Theme.fit(this.font, "§8While this method runs: title + sound.", sw - 20), sx + 10, ty, FAINT, false);
      ty += 12;
      int ax = sx + 10;
      int ay2 = ty;
      int alertBottom = top + ch - 58;
      for (String k : this.alertKeys(m)) {
         String lab = this.alertLabel(m, k);
         int w = this.font.width(lab) + 14;
         if (ax + w > sx + sw - 10 && ax > sx + 10) {
            ax = sx + 10;
            ay2 += 19;
         }
         if (ay2 > alertBottom - 16) {
            break;
         }
         boolean on = m.alerts.contains(k);
         ax += this.pill(g, ax, ay2, lab, on ? 1 : 0, mx, my, () -> {
            if (!m.alerts.remove(k)) {
               m.alerts.add(k);
            }
            MoneyConfig.save();
            this.rebuild();
         }) + 4;
      }
      this.field(g, this.alertBox);
      if (this.alertBox != null) {
         int py = top + ch - 26;
         int pw = this.pill(g, sx + 10, py, "+ Add alert", 1, mx, my, this::addAlert);
         this.pill(g, sx + 10 + pw + 4, py, "Test", 0, mx, my, () -> MoneyAlerts.fire("Alert test", m.name));
      }
      for (net.minecraft.client.gui.components.EditBox e : new net.minecraft.client.gui.components.EditBox[]{this.nameBox, this.addBox, this.alertBox}) {
         if (e != null) {
            e.extractRenderState(g);
         }
      }
      g.pose().popMatrix();
   }

   /** Schalter-Zeile (Look der Skill-Menüs). */
   private int vt(GuiGraphicsExtractor g, int x, int y, int w, String label, boolean on, int mx, int my, Runnable r) {
      boolean hov = this.over(mx, my, x, y, w, 18);
      net.skynet.common.Chrome.rowBox(g, x, y, w, 18, on, hov, ACC);
      net.skynet.common.Chrome.switchAt(g, x + w - 26, y + 4, on, true, ACC);
      g.text(this.font, Theme.fit(this.font, label, w - 36), x + 7, y + 5, on ? TXT : DIM, false);
      this.hits.add(new Hit(x, y, w, 18, () -> {
         r.run();
         MoneyConfig.save();
      }));
      return y + 21;
   }

   private String alertLabel(MoneyConfig.Method m, String key) {
      if (key.startsWith("text:")) {
         return "\u201e" + key.substring(5) + "\u201c \u2715";
      }
      String[] c = MoneyAlerts.entry(key);
      return (m.alerts.contains(key) ? "\u2714 " : "") + (c == null ? key : c[1]);
   }

   private List<String> alertKeys(MoneyConfig.Method m) {
      List<String> k = new ArrayList<>();
      for (String[] c : MoneyAlerts.CATALOG) {
         k.add(c[0]);
      }
      for (String a : m.alerts) {
         if (a.startsWith("text:")) {
            k.add(a);
         }
      }
      return k;
   }

   private int alertRows(MoneyConfig.Method m) {
      int x = 0;
      int rows = 1;
      int max = this.rw - 20;
      for (String k : this.alertKeys(m)) {
         int w = this.font.width(this.alertLabel(m, k)) + 14;
         if (x + w > max && x > 0) {
            rows++;
            x = 0;
         }
         x += w + 4;
      }
      return rows;
   }

   private int alertTop(MoneyConfig.Method m) {
      return this.height - 12 - 52 - 14 - this.alertRows(m) * 19;
   }

   private int chipRows(MoneyConfig.Method m) {
      int x = 0;
      int rows = 1;
      int max = this.rw - 20;
      for (String p : m.items) {
         int cw = this.font.width(p) + 22;
         if (x + cw > max && x > 0) {
            rows++;
            x = 0;
         }
         x += cw + 4;
      }
      return rows;
   }

   private EditBox box(int x, int y, int w, String hint, String value, java.util.function.Consumer<String> on) {
      EditBox e = new EditBox(this.font, x + 6, y + 5, w - 12, 10, Component.literal(hint));
      e.setBordered(false);
      e.setMaxLength(80);
      e.setTextColor(TXT);
      e.setHint(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY));
      e.setValue(value == null ? "" : value);
      e.setResponder(on);
      return this.addWidget(e);
   }

   private void rebuild() {
      this.clearWidgets();
      this.init();
   }

   private boolean over(int mx, int my, int x, int y, int w, int h) {
      return mx >= x && mx < x + w && my >= y && my < y + h;
   }

   private int pill(GuiGraphicsExtractor g, int x, int y, String label, int style, int mx, int my, Runnable r) {
      int w = this.font.width(label) + 14;
      boolean hov = this.over(mx, my, x, y, w, 16);
      int bg = switch (style) {
         case 1 -> hov ? 0xFFFFC85A : ACC;
         case 2 -> hov ? 0xFF8A2030 : 0xFF5A1622;
         default -> hov ? 0xFF2C3444 : 0xFF1E2430;
      };
      Theme.round(g, x, y, w, 16, bg);
      g.text(this.font, label, x + 7, y + 4, style == 1 ? 0xFF101010 : (hov ? TXT : DIM), false);
      this.hits.add(new Hit(x, y, w, 16, r));
      return w;
   }

   private void toggle(GuiGraphicsExtractor g, int x, int y, String label, boolean on, int mx, int my, Runnable r) {
      int w = this.font.width(label) + 34;
      boolean hov = this.over(mx, my, x, y, w, 14);
      Theme.round(g, x, y + 1, 22, 12, on ? ACC : 0xFF2A3140);
      Theme.round(g, on ? x + 12 : x + 2, y + 3, 8, 8, on ? 0xFF101010 : DIM);
      g.text(this.font, label, x + 27, y + 3, hov ? TXT : DIM, false);
      this.hits.add(new Hit(x, y, w, 14, () -> {
         r.run();
         MoneyConfig.save();
      }));
   }

   private void field(GuiGraphicsExtractor g, EditBox e) {
      if (e != null) {
         int x = e.getX() - 6;
         int y = e.getY() - 5;
         Theme.box(g, x, y, e.getWidth() + 12, 20, 0xFF0F131A, e.isFocused() ? ACC : LINE);
      }
   }

   private void addAlert() {
      MoneyConfig.Method m = this.selected();
      String v = this.alertText == null ? "" : this.alertText.trim();
      if (m == null || v.length() < 3) {
         return;
      }
      String k = "text:" + v;
      if (!m.alerts.contains(k)) {
         m.alerts.add(k);
      }
      this.alertText = "";
      MoneyConfig.save();
      this.rebuild();
   }

   private void addCurrent() {
      this.addItem(this.addText);
   }

   private void addItem(String raw) {
      MoneyConfig.Method m = this.selected();
      String v = raw == null ? "" : raw.trim();
      if (m == null || v.isEmpty()) {
         return;
      }
      for (String p : m.items) {
         if (p.equalsIgnoreCase(v)) {
            return;
         }
      }
      m.items.add(v);
      Compact.expand(m);
      this.addText = "";
      MoneyConfig.save();
      this.rebuild();
      if (this.addBox != null) {
         this.setFocused(this.addBox);
      }
   }

   /** Mausposition in die virtuellen Menü-Koordinaten umrechnen (Eingabefelder liegen dort). */
   private MouseButtonEvent virt(MouseButtonEvent e) {
      return new MouseButtonEvent(e.x() * this.f, e.y() * this.f, e.buttonInfo());
   }

   public boolean mouseClicked(MouseButtonEvent e0, boolean doubled) {
      MouseButtonEvent e = this.virt(e0);
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (e.x() >= h.x() && e.x() < h.x() + h.w() && e.y() >= h.y() && e.y() < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }
      return super.mouseClicked(e, doubled);
   }

   public boolean mouseReleased(MouseButtonEvent e) {
      return super.mouseReleased(this.virt(e));
   }

   public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
      return super.mouseDragged(this.virt(e), dx * this.f, dy * this.f);
   }

   public boolean keyPressed(KeyEvent e) {
      if ((e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_NUMPADENTER) && this.addBox != null && this.addBox.isFocused()) {
         this.addCurrent();
         return true;
      }
      if ((e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_NUMPADENTER) && this.alertBox != null && this.alertBox.isFocused()) {
         this.addAlert();
         return true;
      }
      return super.keyPressed(e);
   }

   public void onClose() {
      MoneyConfig.flush();
      super.onClose();
   }

   static String lower(String s) {
      return s.toLowerCase(Locale.ROOT);
   }
}
