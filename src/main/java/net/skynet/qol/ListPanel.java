package net.skynet.qol;

import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.skynet.Safe;
import net.skynet.common.Overlays;
import net.skynet.common.Weak;
import net.skynet.compat.Mc;

/**
 * Liste neben einem Menü: Kopf, Zeilen mit Tooltip und Klick, Fußzeile. Verschiebbar im Overlay-Editor, Mausrad blättert,
 * wird bei wenig Platz kleiner. Wer es nutzt, liefert nur den Inhalt.
 */
public abstract class ListPanel<T> {
   public static final int W = 196;
   public static final int ROW = 22;
   private static final int HEAD = 34;
   private static final int GREY = 0xFF8D99AE;

   /** x, y, h im Maßstab base. */
   private record Geo(float base, float x, float y, int h, int rows, float sw, float sh) {
   }

   private final String id;
   private final String title;
   private final int ac;
   private final Weak shownOn = new Weak();
   private Geo geo;
   private List<T> visible = List.of();
   private int from;

   protected ListPanel(String id, String title, int ac) {
      this.id = id;
      this.title = title;
      this.ac = ac;
   }

   /** Gehört das Fenster zu diesem Menü? */
   protected abstract boolean on(AbstractContainerScreen<?> s);

   /** Läuft vor dem Zeichnen, auch wenn das Fenster aus ist: Menü lesen, Slots markieren. */
   protected abstract void before(AbstractContainerScreen<?> s, GuiGraphicsExtractor g);

   protected abstract boolean enabled();

   protected abstract List<T> rows();

   /** Rechts oben, darunter links und rechts. */
   protected abstract String[] head();

   /** Hinweis über den Zeilen, leer = keiner. */
   protected abstract String warning();

   /** Steht statt der Zeilen da, wenn es keine gibt. */
   protected abstract String empty();

   /** Rechts unten. */
   protected abstract String foot();

   protected abstract void row(GuiGraphicsExtractor g, Font f, T t, int y);

   protected abstract List<Component> tip(T t);

   protected abstract void click(T t, int button);

   protected void headClick() {
   }

   /** Maus über einer Zeile: passenden Slot zeigen. */
   protected void hover(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, T t) {
   }

   /** Bei jedem Menü einmal aufrufen. */
   public final void attach(Screen screen) {
      if (screen instanceof AbstractContainerScreen<?> acs && !Gui.foreign(screen)) {
         PanelHook.draw(acs, this.id, (g, mx, my) -> this.draw(acs, g, mx, my));
         ScreenMouseEvents.allowMouseClick(screen).register((sc, e) -> Safe.get(this.id + " click", () -> !this.clicked(acs, e.x(), e.y(), Mc.button(e)), true));
         ScreenMouseEvents.allowMouseScroll(screen).register((sc, x, y, sx, sy) -> Safe.get(this.id + " scroll", () -> !this.scrolled(acs, x, y, sy), true));
      }
   }

   /** Platz im Overlay-Editor, wenn das Fenster gerade nicht offen ist. */
   public static Overlays.Part sample(int sw, int sh) {
      int left = (sw - 176) / 2;
      int x = left + 180 + W <= sw ? left + 180 : Math.max(2, left - 4 - W);
      return new Overlays.Part(new int[]{x, Math.max(0, (sh - 222) / 2) + (x > left ? 24 : 0), W, HEAD + ROW * 6 + 16}, null);
   }

   /** Rechts neben dem Menü unter der Suche, sonst links. */
   private static Geo place(AbstractContainerScreen<?> s, int count, boolean warn) {
      int l = Gui.left(s);
      int r = l + Gui.width(s);
      int roomR = s.width - r - 6;
      int roomL = l - 6;
      boolean right = roomR >= W || roomR >= roomL;
      float base = Math.min(1.0F, (right ? roomR : roomL) / (float)W);
      if (base < 0.45F) {
         return null;
      }
      float y = Gui.top(s) + (right ? 24 : 0);
      int fixed = HEAD + 16 + (warn ? 12 : 0);
      int rows = Math.max(1, Math.min(8, (int)(((s.height - 4 - y) / base - fixed) / ROW)));
      rows = Math.min(rows, Math.max(1, count));
      float x = right ? r + 4 : l - 4 - W * base;
      return new Geo(base, x / base, y / base, fixed + rows * ROW, rows, s.width / base, s.height / base);
   }

   private void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, int mx, int my) {
      if (!this.on(s) || !Gui.inSkyBlock()) {
         return;
      }
      this.before(s, g);
      if (!this.enabled()) {
         this.geo = null;
         return;
      }
      List<T> all = this.rows();
      String warn = this.warning();
      Geo p = place(s, all.size(), !warn.isEmpty());
      this.geo = p;
      this.shownOn.set(s);
      if (p == null) {
         return;
      }
      this.from = Math.max(0, Math.min(this.from, all.size() - p.rows));
      this.visible = all.subList(this.from, Math.min(all.size(), this.from + p.rows));
      T hover = null;
      g.pose().pushMatrix();
      g.pose().scale(p.base, p.base);
      try {
         if (Overlays.begin(g, this.id, p.base, p.x, p.y, W, p.h, p.sw, p.sh)) {
            try {
               g.pose().translate(p.x, p.y);
               double[] at = this.local(mx, my);
               hover = this.body(g, Minecraft.getInstance().font, all.size(), warn, p, (int)Math.floor(at[0]), (int)Math.floor(at[1]));
            } finally {
               Overlays.end(g);
            }
         } else {
            this.geo = null;
         }
      } finally {
         g.pose().popMatrix();
      }
      if (hover != null) {
         g.setComponentTooltipForNextFrame(Minecraft.getInstance().font, this.tip(hover), mx, my);
         this.hover(s, g, hover);
      }
   }

   private T body(GuiGraphicsExtractor g, Font f, int total, String warn, Geo p, int mx, int my) {
      new SidePanel(this.title, this.ac).paint(g, f, W, p.h);
      String[] h = this.head();
      g.text(f, "§l" + h[0], W - 7 - f.width("§l" + h[0]), 5, 0xFFFFC23D, true);
      g.text(f, h[1], 7, 21, -1, false);
      boolean onHead = mx >= 3 && mx < W - 3 && my >= 18 && my < 31;
      g.text(f, h[2], W - 7 - f.width(h[2]), 21, onHead ? 0xFFF2F5FA : GREY, false);
      int y = HEAD;
      if (!warn.isEmpty()) {
         g.text(f, fit(f, warn, W - 14), 7, y, 0xFFFFC23D, false);
         y += 12;
      }
      T hover = null;
      if (this.visible.isEmpty()) {
         g.text(f, fit(f, this.empty(), W - 14), 7, y + 6, GREY, false);
      }
      for (T t : this.visible) {
         if (mx >= 3 && mx < W - 3 && my >= y && my < y + ROW) {
            hover = t;
            g.fill(3, y - 1, W - 3, y + ROW - 2, 0x26FFFFFF);
         }
         this.row(g, f, t, y);
         y += ROW;
      }
      String pages = total > p.rows ? (this.from + 1) + "–" + Math.min(total, this.from + p.rows) + " / " + total + " ⇅" : "";
      g.text(f, pages, 7, p.h - 13, GREY, false);
      String foot = this.foot();
      g.text(f, foot, W - 7 - f.width(foot), p.h - 13, GREY, false);
      return hover;
   }

   protected static String fit(Font f, String s, int w) {
      return net.skynet.gui.Theme.fit(f, s, w);
   }

   // ---------- Maus ----------

   private double[] local(double mx, double my) {
      double[] at = Overlays.inside(this.id, mx, my, this.geo.base, this.geo.x, this.geo.y, W, this.geo.h, this.geo.sw, this.geo.sh);
      return new double[]{at[0] - this.geo.x, at[1] - this.geo.y};
   }

   /** Maus in Fenster-Koordinaten, null = daneben oder Fenster nicht zu sehen. */
   private double[] over(AbstractContainerScreen<?> s, double mx, double my) {
      if (this.geo == null || !this.shownOn.is(s) || !this.on(s)) {
         return null;
      }
      double[] at = this.local(mx, my);
      return at[0] >= 0 && at[0] < W && at[1] >= 0 && at[1] < this.geo.h ? at : null;
   }

   /** true = Klick gehört dem Fenster. */
   private boolean clicked(AbstractContainerScreen<?> s, double mx, double my, int button) {
      double[] at = this.over(s, mx, my);
      if (at == null) {
         return false;
      }
      int top = this.geo.h - 16 - this.geo.rows * ROW;
      int i = (int)Math.floor((at[1] - top) / ROW);
      if (at[1] >= top && i < this.visible.size()) {
         this.click(this.visible.get(i), button);
      } else if (at[1] >= 18 && at[1] < 31 && button == 0) {
         this.headClick();
         this.from = 0;
      }
      return true;
   }

   private boolean scrolled(AbstractContainerScreen<?> s, double mx, double my, double dy) {
      if (this.over(s, mx, my) == null) {
         return false;
      }
      this.from = Math.max(0, this.from - (int)Math.signum(dy) * 2);
      return true;
   }
}