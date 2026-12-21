package net.skynet.common;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.OverlayList;
import org.slf4j.LoggerFactory;

/** /skynet overlay: alle Overlays mit Suche und Schaltern in einer Liste, auf dem Schirm frei verschiebbar. */
public class OverlayScreen extends Screen {
   private static final int PW = 172;
   private static final int ROW = 14;
   private static final int HEAD = 40;
   private static final int FOOT = 62;
   private static final int SNAP = 4;
   private static boolean right = true;
   private static String query = "";

   private final Screen parent;
   private final List<Overlays.Entry> all;
   private final Map<Overlays.Entry, int[]> rects = new LinkedHashMap<>();
   private final Set<String> broken = new HashSet<>();
   private final List<Hit> hits = new ArrayList<>();
   private final Map<Overlays.Entry, int[]> dragFrom = new LinkedHashMap<>();
   private Overlays.Entry sel;
   private String solo = "Status bars";
   private EditBox search;
   private boolean hidden = false;
   private boolean moving = false;
   private double grabX;
   private double grabY;
   private int guideX = -1;
   private int guideY = -1;
   private int scroll = 0;
   private int listH = 0;
   private long resetAsk = 0L;

   private record Hit(int x, int y, int w, int h, Runnable run) {
      boolean in(double px, double py) {
         return px >= this.x && px < this.x + this.w && py >= this.y && py < this.y + this.h;
      }
   }

   public OverlayScreen(Screen parent) {
      super(Component.literal("SkyNet Overlays"));
      this.parent = parent;
      OverlayList.load();
      this.all = Overlays.all();
   }

   public boolean isPauseScreen() {
      return false;
   }

   private int px() {
      return right ? this.width - PW - 4 : 4;
   }

   protected void init() {
      this.search = new EditBox(this.font, this.px() + 6, 22, PW - 12, 14, Component.literal("Search"));
      this.search.setHint(Component.literal("Search overlays…").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
      this.search.setValue(query);
      this.search.setResponder(s -> {
         query = s;
         this.scroll = 0;
      });
      this.addRenderableWidget(this.search);
   }

   private boolean listed(Overlays.Entry e) {
      return query.isBlank() || e.matches(query);
   }

   private boolean shown(Overlays.Entry e) {
      return !this.broken.contains(e.id) && (e == this.sel || this.listed(e) && (!query.isBlank() || this.solo == null || this.solo.equals(e.group)) && on(e));
   }

   private static boolean on(Overlays.Entry e) {
      try {
         return e.on.getAsBoolean();
      } catch (Throwable t) {
         return false;
      }
   }

   // ---------------- Zeichnen ----------------

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, 0x70000000);
   }

   public void extractRenderState(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      this.rects.clear();
      this.hits.clear();
      for (Overlays.Entry e : this.all) {
         if (e != this.sel && this.shown(e)) {
            this.preview(g, e);
         }
      }
      if (this.sel != null && this.shown(this.sel)) {
         this.preview(g, this.sel);
      }
      boolean panel = !this.hidden && !this.moving;
      Overlays.Entry hot = this.moving || panel && this.overPanel(mx, my) ? null : this.at(mx, my);
      for (Map.Entry<Overlays.Entry, int[]> e : this.rects.entrySet()) {
         boolean act = e.getKey() == this.sel || this.dragFrom.containsKey(e.getKey());
         this.frame(g, e.getValue(), act ? Theme.GOLD : e.getKey() == hot ? 0xFFFFFFFF : 0x50FFFFFF);
      }
      if (this.guideX >= 0) {
         g.fill(this.guideX, 0, this.guideX + 1, this.height, 0x90FFB627);
      }
      if (this.guideY >= 0) {
         g.fill(0, this.guideY, this.width, this.guideY + 1, 0x90FFB627);
      }
      Overlays.Entry name = hot != null ? hot : this.sel;
      int[] r = name == null ? null : this.rects.get(name);
      if (r != null) {
         float sc = name.view.scale();
         this.tag(g, name.title + (sc > 0.0F ? " · " + Math.round(sc * 100.0F) + "%" : ""), r);
      }
      this.search.setVisible(panel);
      if (panel) {
         this.panel(g, mx, my);
      } else if (this.hidden) {
         String t = "H = show list";
         g.text(this.font, t, this.width / 2 - this.font.width(t) / 2, 4, 0xB0FFFFFF, true);
      }
      super.extractRenderState(g);
   }

   private void preview(GuiGraphicsExtractor g, Overlays.Entry e) {
      try {
         int[] r = e.view.draw(g, this.font, this.width, this.height);
         if (r != null && r[2] > 0 && r[3] > 0) {
            this.rects.put(e, r);
         }
      } catch (Throwable t) {
         this.broken.add(e.id);
         LoggerFactory.getLogger("SkyNet").warn("overlay preview {}", e.id, t);
      }
   }

   private void frame(GuiGraphicsExtractor g, int[] r, int c) {
      g.fill(r[0] - 1, r[1] - 1, r[0] + r[2] + 1, r[1], c);
      g.fill(r[0] - 1, r[1] + r[3], r[0] + r[2] + 1, r[1] + r[3] + 1, c);
      g.fill(r[0] - 1, r[1], r[0], r[1] + r[3], c);
      g.fill(r[0] + r[2], r[1], r[0] + r[2] + 1, r[1] + r[3], c);
   }

   private void tag(GuiGraphicsExtractor g, String t, int[] r) {
      int w = this.font.width(t) + 6;
      int x = Math.max(0, Math.min(this.width - w, r[0] - 1));
      int y = r[1] >= 14 ? r[1] - 13 : Math.min(this.height - 11, r[1] + r[3] + 2);
      g.fill(x, y, x + w, y + 11, 0xE0101420);
      g.text(this.font, t, x + 3, y + 2, Theme.GOLD2, false);
   }

   private boolean overPanel(double mx, double my) {
      return mx >= this.px() && mx < this.px() + PW && my >= 4 && my < this.height - 4;
   }

   private void panel(GuiGraphicsExtractor g, int mx, int my) {
      int x = this.px();
      int bottom = this.height - 4;
      Theme.box(g, x, 4, PW, bottom - 4, 0xF2101420, Theme.LINE2);
      g.text(this.font, "§lOverlays", x + 7, 10, Theme.GOLD2, true);
      this.button(g, x + PW - 60, 8, 26, "Hide", mx, my, () -> this.hidden = true);
      this.button(g, x + PW - 31, 8, 25, right ? "◀" : "▶", mx, my, () -> {
         right = !right;
         this.rebuildWidgets();
      });

      int top = HEAD;
      int end = bottom - FOOT;
      List<Object> rows = new ArrayList<>();
      String grp = null;
      for (Overlays.Entry e : this.all) {
         if (this.listed(e)) {
            if (!e.group.equals(grp)) {
               grp = e.group;
               rows.add(grp);
            }
            rows.add(e);
         }
      }
      this.listH = rows.size() * ROW;
      this.scroll = Math.max(0, Math.min(this.scroll, this.listH - (end - top)));
      g.enableScissor(x + 1, top, x + PW - 1, end);
      int y = top - this.scroll;
      for (Object o : rows) {
         if (y + ROW > top && y < end) {
            boolean over = mx >= x + 2 && mx < x + PW - 2 && my >= Math.max(top, y) && my < Math.min(end, y + ROW);
            if (o instanceof Overlays.Entry e) {
               this.row(g, e, x, y, over, mx, top, end);
            } else {
               String n = (String)o;
               boolean s = n.equals(this.solo);
               g.text(this.font, n.toUpperCase(java.util.Locale.ROOT), x + 7, y + 4, s ? Theme.GOLD : over ? Theme.TEXT : Theme.MUTE, false);
               String only = s ? "show all" : "only";
               if (s || over) {
                  g.text(this.font, only, x + PW - 8 - this.font.width(only), y + 4, s ? Theme.GOLD : Theme.MUTE, false);
               }
               this.hit(x + 2, y, PW - 4, ROW, top, end, () -> this.solo = s ? null : n);
            }
         }
         y += ROW;
      }
      if (rows.isEmpty()) {
         g.text(this.font, "Nothing found", x + 8, top + 6, Theme.MUTE, false);
      }
      g.disableScissor();
      if (this.listH > end - top) {
         int bh = Math.max(12, (end - top) * (end - top) / this.listH);
         int by = top + (end - top - bh) * this.scroll / Math.max(1, this.listH - (end - top));
         g.fill(x + PW - 3, by, x + PW - 1, by + bh, 0x80FFFFFF);
      }
      this.foot(g, x, end, mx, my);
   }

   private void row(GuiGraphicsExtractor g, Overlays.Entry e, int x, int y, boolean over, int mx, int top, int end) {
      boolean on = on(e);
      if (e == this.sel || over) {
         g.fill(x + 3, y, x + PW - 4, y + ROW - 1, e == this.sel ? 0x40FFB627 : 0x20FFFFFF);
      }
      g.text(this.font, Theme.fit(this.font, e.title, PW - 46), x + 10, y + 3, on ? Theme.TEXT : Theme.DIM, false);
      int tx = x + PW - 30;
      Theme.round(g, tx, y + 2, 20, 9, on ? Theme.UP : 0xFF3A4358);
      g.fill(on ? tx + 12 : tx + 2, y + 4, on ? tx + 18 : tx + 8, y + 9, 0xFFFFFFFF);
      this.hit(tx - 3, y, 28, ROW, top, end, () -> {
         e.set.accept(!on(e));
         e.view.save();
      });
      this.hit(x + 2, y, PW - 36, ROW, top, end, () -> {
         this.sel = e == this.sel ? null : e;
         if (this.sel != null && this.solo != null) {
            this.solo = e.group;
         }
      });
   }

   private void foot(GuiGraphicsExtractor g, int x, int y, int mx, int my) {
      g.fill(x + 4, y, x + PW - 4, y + 1, Theme.LINE2);
      Overlays.Entry e = this.sel;
      int[] r = e == null ? null : this.rects.get(e);
      if (e != null) {
         float sc = e.view.scale();
         String info = r == null ? "not visible" : r[0] + ", " + r[1] + (sc > 0.0F ? " · " + Math.round(sc * 100.0F) + "%" : "");
         g.text(this.font, info, x + PW - 7 - this.font.width(info), y + 5, Theme.MUTE, false);
         g.text(this.font, Theme.fit(this.font, e.title, PW - 22 - this.font.width(info)), x + 7, y + 5, Theme.GOLD2, false);
         int bx = x + 6;
         if (sc > 0.0F) {
            this.button(g, bx, y + 17, 18, "–", mx, my, () -> this.zoom(e, -0.1F));
            this.button(g, bx + 21, y + 17, 18, "+", mx, my, () -> this.zoom(e, 0.1F));
            bx += 42;
         }
         if (r != null) {
            this.button(g, bx, y + 17, 46, "Center", mx, my, () -> {
               e.view.move((this.width - r[2]) / 2, r[1], this.width, this.height);
               e.view.save();
            });
         }
         this.button(g, x + PW - 50, y + 17, 44, "Reset", mx, my, () -> this.reset(e));
      } else {
         g.text(this.font, "Drag = move · Wheel = size", x + 7, y + 5, Theme.MUTE, false);
         g.text(this.font, "Shift + drag = whole group", x + 7, y + 17, Theme.MUTE, false);
      }
      g.text(this.font, "Arrows · R = reset · H = hide", x + 7, y + 33, Theme.DIM, false);
      boolean ask = System.currentTimeMillis() - this.resetAsk < 3000L;
      this.button(g, x + 6, y + 44, PW - 12, ask ? "§cClick again to reset everything" : "Reset all positions", mx, my, () -> {
         if (ask) {
            this.all.forEach(this::reset);
            this.resetAsk = 0L;
         } else {
            this.resetAsk = System.currentTimeMillis();
         }
      });
   }

   private void button(GuiGraphicsExtractor g, int x, int y, int w, String t, int mx, int my, Runnable run) {
      boolean over = mx >= x && mx < x + w && my >= y && my < y + 12;
      Theme.round(g, x, y, w, 12, over ? 0xFF3A4660 : 0xFF232B3D);
      g.text(this.font, t, x + (w - this.font.width(t)) / 2, y + 2, Theme.TEXT, false);
      this.hits.add(new Hit(x, y, w, 12, run));
   }

   private void hit(int x, int y, int w, int h, int top, int end, Runnable run) {
      int y0 = Math.max(top, y);
      int y1 = Math.min(end, y + h);
      if (y1 > y0) {
         this.hits.add(new Hit(x, y0, w, y1 - y0, run));
      }
   }

   // ---------------- Bedienen ----------------

   private void reset(Overlays.Entry e) {
      e.view.reset();
      e.view.save();
   }

   private void zoom(Overlays.Entry e, float by) {
      float s = e.view.scale();
      if (s > 0.0F) {
         e.view.scale(Math.max(0.5F, Math.min(3.0F, Math.round((s + by) * 10.0F) / 10.0F)));
         e.view.save();
      }
   }

   /** Ausgewähltes zuerst, sonst das kleinste Overlay unter der Maus (große verdecken so keine kleinen). */
   private Overlays.Entry at(double x, double y) {
      Overlays.Entry best = null;
      int area = Integer.MAX_VALUE;
      for (Map.Entry<Overlays.Entry, int[]> e : this.rects.entrySet()) {
         int[] r = e.getValue();
         if (x >= r[0] - 1 && x <= r[0] + r[2] && y >= r[1] - 1 && y <= r[1] + r[3]) {
            if (e.getKey() == this.sel) {
               return this.sel;
            }
            if (r[2] * r[3] < area) {
               area = r[2] * r[3];
               best = e.getKey();
            }
         }
      }
      return best;
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      if (!this.hidden && this.overPanel(e.x(), e.y())) {
         if (super.mouseClicked(e, doubled)) {
            return true;
         }
         this.setFocused(null);
         for (Hit h : this.hits) {
            if (h.in(e.x(), e.y())) {
               h.run.run();
               break;
            }
         }
         return true;
      }
      this.setFocused(null);
      Overlays.Entry o = this.at(e.x(), e.y());
      this.sel = o;
      this.dragFrom.clear();
      if (o != null) {
         boolean group = this.minecraft.hasShiftDown();
         for (Map.Entry<Overlays.Entry, int[]> r : this.rects.entrySet()) {
            if (r.getKey() == o || group && r.getKey().group.equals(o.group)) {
               this.dragFrom.put(r.getKey(), r.getValue().clone());
            }
         }
         this.grabX = e.x();
         this.grabY = e.y();
      }
      return true;
   }

   public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
      if (this.dragFrom.isEmpty()) {
         return super.mouseDragged(e, dx, dy);
      }
      int mx = (int)Math.round(e.x() - this.grabX);
      int my = (int)Math.round(e.y() - this.grabY);
      if (!this.moving && Math.abs(mx) + Math.abs(my) < 2) {
         return true;
      }
      this.moving = true;
      this.guideX = -1;
      this.guideY = -1;
      if (this.dragFrom.size() == 1) {
         int[] r = this.dragFrom.values().iterator().next();
         int[] sx = snap(r[0] + mx, r[2], this.width);
         int[] sy = snap(r[1] + my, r[3], this.height);
         mx = sx[0] - r[0];
         my = sy[0] - r[1];
         this.guideX = sx[1];
         this.guideY = sy[1];
      }
      this.shift(mx, my);
      return true;
   }

   /** {Position, Hilfslinie oder -1}: rastet an Rändern und Mitte ein. */
   static int[] snap(int p, int size, int full) {
      if (Math.abs(p) <= SNAP) {
         return new int[]{0, 0};
      }
      if (Math.abs(p + size - full) <= SNAP) {
         return new int[]{full - size, full - 1};
      }
      if (Math.abs(p + size / 2 - full / 2) <= SNAP) {
         return new int[]{(full - size) / 2, full / 2};
      }
      return new int[]{p, -1};
   }

   /** Alle gegriffenen Overlays gemeinsam bewegen, ohne dass eines den Schirm verlässt (Abstände bleiben). */
   private void shift(int mx, int my) {
      for (int[] r : this.dragFrom.values()) {
         mx = Math.max(Math.min(0, -r[0]), Math.min(Math.max(0, this.width - r[0] - r[2]), mx));
         my = Math.max(Math.min(0, -r[1]), Math.min(Math.max(0, this.height - r[1] - r[3]), my));
      }
      for (Map.Entry<Overlays.Entry, int[]> o : this.dragFrom.entrySet()) {
         o.getKey().view.move(o.getValue()[0] + mx, o.getValue()[1] + my, this.width, this.height);
      }
   }

   private void drop() {
      this.dragFrom.keySet().forEach(o -> o.view.save());
      this.dragFrom.clear();
      this.moving = false;
      this.guideX = -1;
      this.guideY = -1;
   }

   public boolean mouseReleased(MouseButtonEvent e) {
      if (!this.dragFrom.isEmpty()) {
         if (this.moving) {
            this.drop();
         } else {
            this.dragFrom.clear();
         }
         return true;
      }
      return super.mouseReleased(e);
   }

   public boolean mouseScrolled(double mx, double my, double h, double v) {
      if (!this.hidden && this.overPanel(mx, my)) {
         this.scroll -= (int)Math.round(v * ROW * 2);
         return true;
      }
      Overlays.Entry o = this.at(mx, my);
      if (o != null && v != 0.0) {
         this.zoom(o, v > 0.0 ? 0.1F : -0.1F);
      }
      return true;
   }

   public boolean keyPressed(KeyEvent e) {
      if (this.search.isFocused() && this.search.isVisible()) {
         return super.keyPressed(e);
      }
      int k = e.key();
      if (k == InputConstants.KEY_H) {
         this.hidden = !this.hidden;
         return true;
      }
      if (this.sel != null && k == InputConstants.KEY_R) {
         this.reset(this.sel);
         return true;
      }
      int dx = k == InputConstants.KEY_LEFT ? -1 : k == InputConstants.KEY_RIGHT ? 1 : 0;
      int dy = k == InputConstants.KEY_UP ? -1 : k == InputConstants.KEY_DOWN ? 1 : 0;
      int[] r = this.sel == null ? null : this.rects.get(this.sel);
      if (r != null && (dx != 0 || dy != 0)) {
         int n = this.minecraft.hasShiftDown() ? 10 : 1;
         this.dragFrom.clear();
         this.dragFrom.put(this.sel, r);
         this.shift(dx * n, dy * n);
         this.drop();
         return true;
      }
      return super.keyPressed(e);
   }

   public void onClose() {
      this.drop();
      this.minecraft.gui.setScreen(this.parent);
   }
}
