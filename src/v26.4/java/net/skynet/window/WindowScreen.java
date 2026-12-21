package net.skynet.window;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.skynet.Fmt;
import net.skynet.Safe;
import net.skynet.common.Chrome;
import net.skynet.common.Fx;
import net.skynet.gui.Theme;

/** /skynet window: Platz aufziehen, verschieben, Größe ändern; offenes Fenster hineinziehen oder aus der Liste wählen. */
public class WindowScreen extends Screen {
   private record Hit(int x, int y, int w, int h, Runnable run) {
   }

   private static final int PW = 280;
   private static final int MOVE = 1;
   private static final int SIZE = 2;
   private static final int NEW = 3;
   private final List<Hit> hits = new ArrayList<>();
   private List<Win.Entry> windows = List.of();
   private long listed;
   private int scroll;
   private int[] panel = new int[4];
   private int mode;
   private double gx;
   private double gy;

   public WindowScreen() {
      super(Component.literal("SkyNet Window"));
      Dock.armed = Dock.supported();
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, 0x50000000);
   }

   private int[] rect() {
      return Zone.pixels(Dock.zone(), new int[]{0, 0, this.width, this.height});
   }

   private void apply(double x, double y, double w, double h) {
      Dock.set(Zone.clamp((float)(x / this.width), (float)(y / this.height), (float)(w / this.width), (float)(h / this.height)));
   }

   /** Beim Aufziehen an der Bildmitte stoppen statt wegzuspringen. */
   private void stretch(double x, double y, double w, double h) {
      float[] z = Zone.cut((float)(x / this.width), (float)(y / this.height), (float)(w / this.width), (float)(h / this.height));
      if (z != null) {
         Dock.set(Zone.clamp(z[0], z[1], z[2], z[3]));
      }
   }

   private void corner(boolean right, boolean bottom) {
      Dock.set(Zone.clamp(right ? 1.0F : 0.0F, bottom ? 1.0F : 0.0F, Dock.D.w, Dock.D.h));
      Dock.save();
   }

   private void size(float f) {
      float[] z = Dock.zone();
      float w = z[2] * f;
      float h = z[3] * f;
      // die nächste Ecke bleibt stehen
      Dock.set(Zone.clamp(z[0] + z[2] / 2 > 0.5F ? z[0] + z[2] - w : z[0], z[1] + z[3] / 2 > 0.5F ? z[1] + z[3] - h : z[1], w, h));
      Dock.save();
   }

   /** Rahmen auf Video-Format bringen, sonst zeigt YouTube schwarze Balken. Die nächste Ecke bleibt stehen. */
   private void wide() {
      float[] z = Dock.zone();
      float k = this.width * 9.0F / 16.0F / this.height;
      float h = Math.min(1.0F, z[2] * k);
      float w = h / k;
      Dock.set(Zone.clamp(z[0] + z[2] / 2 > 0.5F ? z[0] + z[2] - w : z[0], z[1] + z[3] / 2 > 0.5F ? z[1] + z[3] - h : z[1], w, h));
      Dock.save();
   }

   public void extractRenderState(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      this.hits.clear();
      if (Dock.supported() && System.currentTimeMillis() - this.listed > 1000L) {
         this.listed = System.currentTimeMillis();
         this.windows = Dock.windows();
      }
      int[] r = this.rect();
      Dock.frame(g, r, this.mode != 0);
      g.fill(r[0] + r[2] - 8, r[1] + r[3] - 8, r[0] + r[2], r[1] + r[3], Dock.AC);
      if (!Dock.isDocked()) {
         String t = Theme.fit(this.font, Fmt.tr("Browser hier hineinziehen", "Drag your browser in here"), r[2] - 8);
         g.text(this.font, t, r[0] + r[2] / 2 - this.font.width(t) / 2, r[1] + r[3] / 2 - 4, -1, true);
      }
      this.panel(g, mx, my);
      super.extractRenderState(g);
   }

   private void panel(GuiGraphicsExtractor g, int mx, int my) {
      int w = Math.min(PW, this.width - 8);
      int rows = Math.max(2, Math.min(7, (this.height - 140) / 15));
      int h = 124 + rows * 15;
      // Karte auf die Seite, auf der der Platz nicht liegt
      int x = Dock.D.x + Dock.D.w / 2 > 0.5F ? 8 : this.width - w - 8;
      int y = Math.max(4, (this.height - h) / 2);
      this.panel = new int[]{x, y, w, h};
      Chrome.Hits add = (hx, hy, hw, hh, run) -> this.hits.add(new Hit(hx, hy, hw, hh, run));
      Chrome.card(g, this.font, x, y, w, h, "SkyNet Window", Dock.AC);
      int ix = x + 10;
      int iw = w - 20;
      int cy = y + 24;
      if (!Dock.supported()) {
         g.text(this.font, Fmt.tr("§cNur unter Windows verfügbar.", "§cOnly available on Windows."), ix, cy, -1, false);
         return;
      }
      String[] help = Dock.isDocked()
         ? new String[]{"§a● §f" + Dock.title(), Fmt.tr("§7Vollbild im Browser = nur das Video im Rahmen", "§7Fullscreen in the browser = only the video here")}
         : new String[]{Fmt.tr("§7F11, dann den Browser in den Rahmen ziehen,", "§7Press F11 and drag your browser into the frame,"),
            Fmt.tr("§7oder hier ein offenes Fenster anklicken:", "§7or click an open window here:")};
      for (String s : help) {
         g.text(this.font, Theme.fit(this.font, s, iw), ix, cy, -1, false);
         cy += 11;
      }
      cy += 4;
      this.scroll = Math.max(0, Math.min(this.windows.size() - rows, this.scroll));
      Chrome.scrollbar(g, ix + iw + 3, cy, rows * 15, this.scroll * 15, this.windows.size() * 15, Dock.AC);
      for (int i = 0; i < rows; i++) {
         if (i + this.scroll < this.windows.size()) {
            Win.Entry e = this.windows.get(i + this.scroll);
            boolean hov = mx >= ix && mx < ix + iw && my >= cy && my < cy + 14;
            Chrome.rowBox(g, ix, cy, iw, 14, false, hov, Dock.AC);
            g.text(this.font, Theme.fit(this.font, (hov ? "§f" : "§7") + e.title(), iw - 12), ix + 6, cy + 3, -1, false);
            add.add(ix, cy, iw, 14, () -> Safe.run("window dock", () -> Dock.dock(e.hwnd())));
         }
         cy += 15;
      }
      cy += 5;
      int bx = ix;
      String[] arrows = {"↖", "↗", "↙", "↘"};
      for (int i = 0; i < 4; i++) {
         boolean right = i % 2 == 1;
         boolean bottom = i > 1;
         bx += Chrome.pill(g, this.font, bx, cy, arrows[i], false, Dock.AC, mx, my, add, () -> this.corner(right, bottom)) + 4;
      }
      bx += Chrome.pill(g, this.font, bx, cy, "-", false, Dock.AC, mx, my, add, () -> this.size(0.9F)) + 4;
      bx += Chrome.pill(g, this.font, bx, cy, "+", false, Dock.AC, mx, my, add, () -> this.size(1.1F)) + 4;
      Chrome.pill(g, this.font, bx, cy, "16:9", false, Dock.AC, mx, my, add, this::wide);
      cy += 22;
      bx = ix;
      if (Dock.isDocked()) {
         bx += Chrome.pill(g, this.font, bx, cy, Fmt.tr("Lösen", "Release"), false, Dock.AC, mx, my, add,
            () -> Safe.run("window release", () -> Dock.release(true))) + 4;
      }
      bx += Chrome.pill(g, this.font, bx, cy, Fmt.tr("Aus", "Turn off"), false, Dock.AC, mx, my, add, () -> {
         Safe.run("window release", Dock::remove);
         this.onClose();
      }) + 4;
      Chrome.pill(g, this.font, bx, cy, Fmt.tr("Fertig", "Done"), true, Dock.AC, mx, my, add, this::onClose);
      g.text(this.font, Theme.fit(this.font, Fmt.tr("§8Rahmen ziehen · Ecke = Größe · leere Fläche = neu", "§8Drag frame · corner = size · empty area = new"), iw),
         ix, cy + 23, -1, false);
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      for (Hit h : List.copyOf(this.hits)) {
         if (e.x() >= h.x && e.x() < h.x + h.w && e.y() >= h.y && e.y() < h.y + h.h) {
            Fx.sound("ui.button.click", 1.2F, 0.3F);
            h.run.run();
            return true;
         }
      }
      if (!Dock.supported() || Zone.inside(this.panel, (int)e.x(), (int)e.y())) {
         return true;
      }
      int[] r = this.rect();
      if (!Zone.inside(r, (int)e.x(), (int)e.y())) {
         this.mode = NEW;
         this.gx = e.x();
         this.gy = e.y();
      } else if (e.x() > r[0] + r[2] - 12 && e.y() > r[1] + r[3] - 12) {
         this.mode = SIZE;
         this.gx = r[0] + r[2] - e.x();
         this.gy = r[1] + r[3] - e.y();
      } else {
         this.mode = MOVE;
         this.gx = e.x() - r[0];
         this.gy = e.y() - r[1];
      }
      return true;
   }

   public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
      int[] r = this.rect();
      switch (this.mode) {
         case MOVE -> this.apply(e.x() - this.gx, e.y() - this.gy, r[2], r[3]);
         case SIZE -> this.stretch(r[0], r[1], Math.min(this.width - r[0], e.x() + this.gx - r[0]), Math.min(this.height - r[1], e.y() + this.gy - r[1]));
         case NEW -> {
            // erst ab etwas Weg, damit ein einzelner Klick den Platz nicht verkleinert
            if (Math.abs(e.x() - this.gx) > 8 && Math.abs(e.y() - this.gy) > 8) {
               this.stretch(Math.min(e.x(), this.gx), Math.min(e.y(), this.gy), Math.abs(e.x() - this.gx), Math.abs(e.y() - this.gy));
            }
         }
         default -> {
            return super.mouseDragged(e, dx, dy);
         }
      }
      return true;
   }

   public boolean mouseReleased(MouseButtonEvent e) {
      if (this.mode != 0) {
         this.mode = 0;
         Dock.save();
         return true;
      }
      return super.mouseReleased(e);
   }

   public boolean mouseScrolled(double mx, double my, double h, double v) {
      if (Zone.inside(this.panel, (int)mx, (int)my)) {
         this.scroll -= (int)Math.signum(v);
      } else if (v != 0.0) {
         this.size(v > 0 ? 1.05F : 0.95F);
      }
      return true;
   }
}
