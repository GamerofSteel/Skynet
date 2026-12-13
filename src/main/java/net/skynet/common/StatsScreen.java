package net.skynet.common;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.Fmt;
import net.skynet.UiScale;
import net.skynet.gui.StatsPage;
import net.skynet.gui.Theme;

/**
 * Stats-Menü im Look der Modul-Menüs (Chrome: Kopf mit Modul-Leiste, Karten, Fußleiste). Zeigt alle gespeicherten
 * Tracker als Karten in der Farbe ihres Moduls, gemauert in 2–3 Spalten, scrollbar. Daten: {@link StatsPage#build()}.
 */
public class StatsScreen extends Screen {
   private static final int AC = -11930;
   private final List<Hit> hits = new ArrayList<>();
   private final long opened = System.currentTimeMillis();
   private List<StatsPage.Sec> secs = List.of();
   private long builtAt;
   private double scroll;
   private int maxScroll;
   private float f = 1.0F;
   private int W;
   private int H;

   public StatsScreen() {
      super(Component.literal("SkyNet Stats"));
   }

   @Override
   protected void init() {
      this.f = UiScale.factor(this.minecraft, 450.0, 820, 440);
      this.W = (int)(this.width * this.f);
      this.H = (int)(this.height * this.f);
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
      Chrome.background(g, this.width, this.height, AC);
   }

   private Chrome.Hits adder() {
      return (x, y, w, h, r) -> this.hits.add(new Hit(x, y, w, h, r));
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int rmx, int rmy, float pt) {
      int mx = (int)(rmx * this.f);
      int my = (int)(rmy * this.f);
      this.hits.clear();
      long now = System.currentTimeMillis();
      if (now - this.builtAt > 2000L) {
         this.secs = StatsPage.build();
         this.builtAt = now;
      }
      Chrome.begin(g, this.f, this.opened);
      my -= (int)((1.0F - Chrome.ease(this.opened)) * 14.0F);
      int filled = 0;
      for (StatsPage.Sec s : this.secs) {
         if (!s.rows().isEmpty()) {
            filled++;
         }
      }
      Chrome.header(g, this.font, this.W, "stats", new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.WRITABLE_BOOK),
         "Stats", Fmt.tr("Alle Tracker · ein Ort", "All trackers · one place"), AC,
         Fmt.tr("Gespeicherte Werte aller Module §8· §7live aktualisiert", "Saved values of every module §8· §7live updated"),
         new String[][]{{Fmt.tr("Tracker", "Trackers"), filled + "/" + this.secs.size()}},
         mx, my, this.adder());
      Chrome.footer(g, this.font, this.W, this.H, AC, mx, my, this.adder(), null, null, this::onClose);

      int top = Chrome.TOP;
      int viewH = this.H - 40 - top;
      int left = 16, gap = 12;
      int cols = this.W >= 900 ? 3 : 2;
      int cw = (this.W - 32 - gap * (cols - 1)) / cols;
      int[] colY = new int[cols];
      this.scroll = Math.max(0.0, Math.min(this.scroll, this.maxScroll));
      g.enableScissor(0, top - 2, this.W, top + viewH);
      for (StatsPage.Sec s : this.secs) {
         int c = 0;
         for (int i = 1; i < cols; i++) {
            if (colY[i] < colY[c]) {
               c = i;
            }
         }
         int rows = Math.max(1, s.rows().size());
         int ch = 28 + rows * 12 + 6;
         int cx = left + c * (cw + gap);
         int cy = top + colY[c] - (int)this.scroll;
         if (cy + ch > top - 2 && cy < top + viewH) {
            this.card(g, s, cx, cy, cw, ch);
         }
         colY[c] += ch + gap;
      }
      g.disableScissor();
      int used = 0;
      for (int v : colY) {
         used = Math.max(used, v);
      }
      this.maxScroll = Math.max(0, used - viewH);
      Chrome.scrollbar(g, this.W - 8, top, viewH, this.scroll, used, AC);
      g.pose().popMatrix();
   }

   private void card(GuiGraphicsExtractor g, StatsPage.Sec s, int x, int y, int w, int h) {
      int ac = s.color();
      for (String[] m : ModuleTabs.MODS) {
         if (m[0].equals(s.id())) {
            ac = Integer.parseInt(m[2]);
         }
      }
      Chrome.card(g, this.font, x, y, w, h, s.title(), ac);
      int ry = y + 28;
      if (s.rows().isEmpty()) {
         g.text(this.font, Fmt.tr("Noch nichts getrackt", "Nothing tracked yet"), x + 12, ry, -10656384, false);
         return;
      }
      for (StatsPage.Row r : s.rows()) {
         boolean sub = r.label().startsWith("  ");
         String label = sub ? r.label().substring(2) : r.label();
         int lx = x + (sub ? 20 : 12);
         if (sub) {
            g.fill(x + 13, ry + 3, x + 16, ry + 4, Theme.alpha(ac, 160));
         }
         int vw = this.font.width(r.value());
         g.text(this.font, Theme.fit(this.font, label, x + w - 12 - vw - 8 - lx), lx, ry, sub ? -7892824 : -1446409, false);
         g.text(this.font, r.value(), x + w - 12 - vw, ry, r.color(), false);
         ry += 12;
      }
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      double mx = e.x() * this.f;
      double my = e.y() * this.f;
      for (int i = this.hits.size() - 1; i >= 0; i--) {
         Hit h = this.hits.get(i);
         if (mx >= h.x() && mx < h.x() + h.w() && my >= h.y() && my < h.y() + h.h()) {
            h.r().run();
            return true;
         }
      }
      return super.mouseClicked(e, doubled);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double v) {
      this.scroll = Math.max(0.0, Math.min(this.maxScroll, this.scroll - v * 30.0));
      return true;
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private record Hit(int x, int y, int w, int h, Runnable r) {
   }
}
