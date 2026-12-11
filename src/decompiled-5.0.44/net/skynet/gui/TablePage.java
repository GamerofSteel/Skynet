package net.skynet.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.skynet.Data;
import net.skynet.Fmt;

public abstract class TablePage extends Page {
   protected static final int RH = 18;
   protected static final int HH = 18;
   protected static final int PAD = 8;
   protected final List<TablePage.Row> rows = new ArrayList<>();
   protected List<TablePage.Row> view = new ArrayList<>();
   protected int sortCol = 0;
   protected int sortDir = -1;
   protected double scroll = 0.0;
   protected EditBox search;
   protected String query = "";
   private int seenVersion = -1;
   private int tableY;
   private int listH;
   private TablePage.Row hover;

   protected abstract TablePage.Col[] cols();

   protected abstract void fill(List<TablePage.Row> var1);

   protected List<Component> tip(TablePage.Row r) {
      return null;
   }

   protected void clicked(TablePage.Row r, int button) {
   }

   protected void controls(GuiGraphicsExtractor g, int cx, int cy, int mx, int my) {
   }

   protected int aboveSpace() {
      return 0;
   }

   protected void renderAbove(GuiGraphicsExtractor g, int ax, int ay, int aw, int mx, int my) {
   }

   protected String footer() {
      return null;
   }

   protected String emptyText() {
      return Fmt.tr("Keine Einträge mit diesen Filtern.", "No entries with these filters.");
   }

   protected int searchWidth() {
      return Math.min(170, this.w / 3);
   }

   @Override
   protected void init() {
      int cy = this.y + this.aboveSpace() + 8;
      this.search = this.field(this.x + 8, cy, this.searchWidth(), Fmt.tr("Item suchen…", "Search item…"), this.query, v -> {
         this.query = v;
         this.scroll = 0.0;
         this.applyFilter();
      });
      this.initExtra(cy);
      this.rebuild();
   }

   protected void initExtra(int cy) {
   }

   protected void rebuild() {
      this.rows.clear();
      this.fill(this.rows);
      this.applyFilter();
      this.seenVersion = Data.version;
   }

   protected void applyFilter() {
      String q = this.query.trim().toLowerCase(Locale.ROOT);
      List<TablePage.Row> v = new ArrayList<>();

      for (TablePage.Row r : this.rows) {
         if (q.isEmpty() || r.search.contains(q)) {
            v.add(r);
         }
      }

      int c = this.sortCol;
      int d = this.sortDir;
      Comparator<TablePage.Row> cmp = (a, b) -> {
         double ka = c >= 0 && c < a.keys.length ? a.keys[c] : Double.NaN;
         double kb = c >= 0 && c < b.keys.length ? b.keys[c] : Double.NaN;
         if (Double.isNaN(ka) && Double.isNaN(kb)) {
            String sa = c >= 0 && c < a.cells.length && a.cells[c] != null ? a.cells[c] : "";
            String sb = c >= 0 && c < b.cells.length && b.cells[c] != null ? b.cells[c] : "";
            return d * sa.compareToIgnoreCase(sb);
         } else if (Double.isNaN(ka)) {
            return 1;
         } else {
            return Double.isNaN(kb) ? -1 : d * Double.compare(ka, kb);
         }
      };
      v.sort(cmp);
      this.view = v;
      this.clampScroll();
   }

   private void clampScroll() {
      double max = Math.max(0, this.view.size() * 18 - this.listH);
      this.scroll = Math.max(0.0, Math.min(this.scroll, max));
   }

   private int[] colX(int tx, int tw) {
      TablePage.Col[] cs = this.cols();
      int total = 0;

      for (TablePage.Col c : cs) {
         total += c.weight();
      }

      int[] xs = new int[cs.length + 1];
      int acc = 0;

      for (int i = 0; i < cs.length; i++) {
         xs[i] = tx + acc * tw / total;
         acc += cs[i].weight();
      }

      xs[cs.length] = tx + tw;
      return xs;
   }

   @Override
   public void render(GuiGraphicsExtractor g, int mx, int my) {
      if (this.seenVersion != Data.version) {
         this.rebuild();
      }

      this.hits.clear();
      int above = this.aboveSpace();
      if (above > 0) {
         this.renderAbove(g, this.x, this.y, this.w, mx, my);
      }

      int cy0 = this.y + above;
      int ch = this.h - above;
      Theme.card(g, this.x, cy0, this.w, ch);
      int cy = cy0 + 8;
      this.drawField(g, this.search, "⌕");
      this.controls(g, this.x + 8 + this.searchWidth() + 8, cy, mx, my);
      int tx = this.x + 8;
      int tw = this.w - 16 - 4;
      this.tableY = cy + 26;
      TablePage.Col[] cs = this.cols();
      int[] xs = this.colX(tx, tw);
      g.fill(this.x + 1, this.tableY, this.x + this.w - 1, this.tableY + 18, -15393746);
      g.fill(this.x + 1, this.tableY + 18 - 1, this.x + this.w - 1, this.tableY + 18, -14735552);

      for (int i = 0; i < cs.length; i++) {
         boolean on = i == this.sortCol;
         String n = cs[i].name().toUpperCase(Locale.ROOT) + (on ? (this.sortDir < 0 ? " ▼" : " ▲") : "");
         int cw = xs[i + 1] - xs[i] - 8;
         n = Theme.fit(this.font, n, cw);
         int lx = cs[i].right() ? xs[i + 1] - 4 - this.font.width(n) : xs[i] + (i == 0 ? 24 : 4);
         boolean hov = over(mx, my, xs[i], this.tableY, xs[i + 1] - xs[i], 18);
         g.text(this.font, n, lx, this.tableY + 5, on ? -18905 : (hov ? -1446409 : -10656384), false);
         int col = i;
         this.hits.add(new Page.Hit(xs[i], this.tableY, xs[i + 1] - xs[i], 18, () -> {
            if (this.sortCol == col) {
               this.sortDir = -this.sortDir;
            } else {
               this.sortCol = col;
               this.sortDir = col == 0 ? 1 : -1;
            }

            this.applyFilter();
         }));
      }

      int top = this.tableY + 18;
      this.listH = cy0 + ch - 16 - top;
      this.clampScroll();
      this.hover = null;
      g.enableScissor(this.x + 1, top, this.x + this.w - 1, top + this.listH);
      int first = (int)(this.scroll / 18.0);

      for (int i = first; i < this.view.size(); i++) {
         int ry = top + i * 18 - (int)this.scroll;
         if (ry > top + this.listH) {
            break;
         }

         TablePage.Row r = this.view.get(i);
         boolean hov = over(mx, my, this.x, ry, this.w, 18) && my >= top && my < top + this.listH;
         if (hov) {
            this.hover = r;
            g.fill(this.x + 1, ry, this.x + this.w - 1, ry + 18, -15393746);
         }

         g.fill(this.x + 2, ry + 3, this.x + 4, ry + 18 - 3, Theme.alpha(r.colors[0], hov ? 255 : 170));
         g.fill(this.x + 8, ry + 18 - 1, this.x + this.w - 8, ry + 18, Theme.alpha(-14735552, 144));
         if (r.icon != null) {
            Icons.draw(g, r.icon, tx, ry + 1, r.colors[0]);
         }

         for (int c = 0; c < cs.length; c++) {
            String t = r.cells[c] == null ? "–" : r.cells[c];
            int cw = xs[c + 1] - xs[c] - (c == 0 ? 28 : 8);
            int bw = c == 0 && r.badge != null ? this.font.width(r.badge) + 8 : 0;
            if (bw > 0 && this.font.width(t) + bw + 6 > cw) {
               bw = 0;
            }

            t = Theme.fit(this.font, t, cw - (bw > 0 ? bw + 6 : 0));
            int lx = cs[c].right() ? xs[c + 1] - 4 - this.font.width(t) : xs[c] + (c == 0 ? 24 : 4);
            g.text(this.font, t, lx, ry + 5, r.colors[c], false);
            if (bw > 0) {
               int bx = lx + this.font.width(t) + 6;
               g.fill(bx, ry + 3, bx + bw, ry + 15, Theme.alpha(r.colors[0], 42));
               g.fill(bx, ry + 3, bx + 1, ry + 15, Theme.alpha(r.colors[0], 144));
               g.text(this.font, r.badge, bx + 4, ry + 5, r.colors[0], false);
            }
         }
      }

      g.disableScissor();
      int total = this.view.size() * 18;
      if (total > this.listH && this.listH > 0) {
         int bh = Math.max(20, this.listH * this.listH / total);
         int by = top + (int)((this.listH - bh) * (this.scroll / (total - this.listH)));
         Theme.round(g, this.x + this.w - 6, by, 3, bh, -13945515);
      }

      if (this.view.isEmpty()) {
         g.centeredText(
            this.font,
            Data.loading() && this.rows.isEmpty() ? Fmt.tr("Lade Daten…", "Loading data…") : this.emptyText(),
            this.x + this.w / 2,
            top + 24,
            -7892824
         );
      }

      String f = this.footer();
      String info = this.view.size() + " " + Fmt.tr("Einträge", "entries") + (f == null ? "" : "  ·  " + f);
      g.text(this.font, Theme.fit(this.font, info, this.w - 16), this.x + 8, cy0 + ch - 12, -10656384, false);
      if (this.hover != null) {
         List<Component> t = this.tip(this.hover);
         if (t != null && !t.isEmpty()) {
            this.s.tooltip(g, t, mx, my);
         }
      }
   }

   @Override
   public boolean click(double mx, double my, int button) {
      if (this.clickHits(mx, my)) {
         return true;
      } else if (this.hover != null) {
         this.clicked(this.hover, button);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean scroll(double mx, double my, double v) {
      this.scroll -= v * 18.0 * 2.0;
      this.clampScroll();
      return true;
   }

   protected static TablePage.Row itemRow(int n, String id) {
      TablePage.Row r = new TablePage.Row(n);
      String name = Data.name(id);
      r.set(0, name, Double.NaN, Theme.rarity(Data.tier(id)));
      r.search = (name + " " + id).toLowerCase(Locale.ROOT);
      r.data = id;
      r.icon = id;
      return r;
   }

   protected Page.Chip countChip(String label) {
      return new Page.Chip(label, String.valueOf(this.view.size()), -1446409);
   }

   public record Col(String name, int weight, boolean right) {
   }

   public static final class Row {
      public final String[] cells;
      public final int[] colors;
      public final double[] keys;
      public String search = "";
      public String icon;
      public String badge;
      public Object data;

      public Row(int n) {
         this.cells = new String[n];
         this.colors = new int[n];
         this.keys = new double[n];
         Arrays.fill(this.colors, -1446409);
         Arrays.fill(this.keys, Double.NaN);
      }

      public TablePage.Row set(int i, String text, double key, int color) {
         this.cells[i] = text;
         this.keys[i] = key;
         this.colors[i] = color;
         return this;
      }
   }
}
