package net.skynet.slayer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class HudEditScreen extends Screen {
   private static final int MOVE = 0;
   private static final int CORNER = 1;
   private static final int EDGE = 2;
   private static final int HANDLE = 5;
   private static final int GRAB = 5;
   private final Screen parent;
   private int dragging = -1;
   private int hover = -1;
   private int mode = 0;
   private int corner = 0;
   private double grabX;
   private double grabY;
   private int[] startRect;
   private float startScale;
   private int startW;
   private int startH;

   public HudEditScreen(Screen parent) {
      super(Component.literal("Slayer HUD"));
      this.parent = parent;
   }

   private int vw() {
      return (int)(this.width / Hud.base());
   }

   private int vh() {
      return (int)(this.height / Hud.base());
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, 1879048192);
   }

   private int[][] rects() {
      int[] ss = Hud.size(this.font, 0, true);
      int[] qs = Hud.size(this.font, 1, true);
      int[] sr = Hud.position(0, this.vw(), this.vh(), ss[0], ss[1], null);
      int[] qr = Hud.position(1, this.vw(), this.vh(), qs[0], qs[1], sr);
      int[] ms = Hud.size(this.font, 2, true);
      int[] mr = Hud.position(2, this.vw(), this.vh(), ms[0], ms[1], null);
      return new int[][]{sr, qr, mr};
   }

   private int[] hit(double mx, double my) {
      int[][] r = this.rects();

      for (int i = r.length - 1; i >= 0; i--) {
         int x = r[i][0];
         int y = r[i][1];
         int w = r[i][2];
         int h = r[i][3];

         for (int c = 0; c < 4; c++) {
            int cx = c % 2 == 0 ? x : x + w;
            int cy = c < 2 ? y : y + h;
            if (Math.abs(mx - cx) <= 5.0 && Math.abs(my - cy) <= 5.0) {
               return new int[]{i, 1, c};
            }
         }

         if (i != 2 && my > y + 5 && my < y + h - 5) {
            if (Math.abs(mx - x) <= 4.0) {
               return new int[]{i, 2, 0};
            }

            if (Math.abs(mx - (x + w)) <= 4.0) {
               return new int[]{i, 2, 1};
            }
         }
      }

      for (int i = r.length - 1; i >= 0; i--) {
         if (mx >= r[i][0] && mx < r[i][0] + r[i][2] && my >= r[i][1] && my < r[i][1] + r[i][3]) {
            return new int[]{i, 0, 0};
         }
      }

      return null;
   }

   private int at(double mx, double my) {
      int[] h = this.hit(mx, my);
      return h == null ? -1 : h[0];
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      float s = Hud.base();
      double vx = mx / s;
      double vy = my / s;
      int[] h0 = this.dragging >= 0 ? null : this.hit(vx, vy);
      this.hover = this.dragging >= 0 ? this.dragging : (h0 == null ? -1 : h0[0]);
      g.pose().pushMatrix();
      g.pose().scale(s, s);
      int[] sr = Hud.draw(g, this.font, 0, this.vw(), this.vh(), null, true);
      int[] qr = Hud.draw(g, this.font, 1, this.vw(), this.vh(), sr, true);
      int[] mr = Hud.draw(g, this.font, 2, this.vw(), this.vh(), null, true);
      int[][] r = new int[][]{sr, qr, mr};
      String[] names = new String[]{"Stats", "Quest", "Mini-Spin"};

      for (int i = 0; i < r.length; i++) {
         if (r[i] != null) {
            boolean act = i == this.hover;
            int c = act ? -18905 : Theme.alpha(16777215, 96);
            int x = r[i][0];
            int y = r[i][1];
            int w = r[i][2];
            int h = r[i][3];
            g.fill(x - 1, y - 1, x + w + 1, y, c);
            g.fill(x - 1, y + h, x + w + 1, y + h + 1, c);
            g.fill(x - 1, y, x, y + h, c);
            g.fill(x + w, y, x + w + 1, y + h, c);
            int hc = act ? -1 : Theme.alpha(16777215, 160);

            for (int k = 0; k < 4; k++) {
               int cx = k % 2 == 0 ? x : x + w;
               int cy = k < 2 ? y : y + h;
               boolean hot = act && (this.dragging == i ? this.mode == 1 && this.corner == k : h0 != null && h0[1] == 1 && h0[2] == k);
               square(g, cx, cy, hot ? -18905 : hc);
            }

            for (int k = 0; k < (i == 2 ? 0 : 2); k++) {
               int cx = k == 0 ? x : x + w;
               int cy = y + h / 2;
               boolean hot = act && (this.dragging == i ? this.mode == 2 && this.corner == k : h0 != null && h0[1] == 2 && h0[2] == k);
               int col = hot ? -18905 : hc;
               g.fill(cx - 2, cy - 6, cx + 2, cy + 6, -16777216);
               g.fill(cx - 1, cy - 5, cx + 1, cy + 5, col);
            }

            String lbl = names[i] + " · " + Math.round(Hud.scaleOf(i) * 100.0F) + "% · " + Hud.widthOf(i) + "px";
            int ly = y > 14 ? y - 13 : y + h + 5;
            g.text(this.font, lbl, x, ly, c, true);
         }
      }

      g.pose().popMatrix();
      String t = Theme.tr(
         "Ziehen = verschieben · Ecken = Größe · Seiten = Breite · Mausrad = Größe · R = zurücksetzen · ESC = fertig",
         "Drag = move · Corners = size · Sides = width · Scroll = size · R = reset · ESC = done"
      );
      g.text(this.font, t, this.width / 2 - this.font.width(t) / 2, this.height - 20, -1, true);
      super.extractRenderState(g);
   }

   private static void square(GuiGraphicsExtractor g, int cx, int cy, int col) {
      int r = 3;
      g.fill(cx - r - 1, cy - r - 1, cx + r + 1, cy + r + 1, -16777216);
      g.fill(cx - r, cy - r, cx + r, cy + r, col);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      float s = Hud.base();
      double mx = e.x() / s;
      double my = e.y() / s;
      int[] h = this.hit(mx, my);
      if (h != null) {
         int[] r = this.rects()[h[0]];
         this.dragging = h[0];
         this.mode = h[1];
         this.corner = h[2];
         this.grabX = mx - r[0];
         this.grabY = my - r[1];
         this.startRect = r;
         this.startScale = Hud.scaleOf(h[0]);
         int[] sz = Hud.size(this.font, h[0], true);
         this.startW = sz[0];
         this.startH = sz[1];
         return true;
      } else {
         return super.mouseClicked(e, doubled);
      }
   }

   private void place(int el, double x, double y) {
      float fx = (float)Math.max(0.0, Math.min(1.0, x / this.vw()));
      float fy = (float)Math.max(0.0, Math.min(1.0, y / this.vh()));
      if (el == 0) {
         Config.D.statsX = fx;
         Config.D.statsY = fy;
      } else if (el == 2) {
         Config.D.miniX = fx;
         Config.D.miniY = fy;
      } else {
         Config.D.questX = fx;
         Config.D.questY = fy;
      }
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
      if (this.dragging < 0) {
         return super.mouseDragged(e, dx, dy);
      }

      float s = Hud.base();
      double mx = e.x() / s;
      double my = e.y() / s;
      int[] r = this.startRect;
      if (this.mode == 0) {
         this.place(this.dragging, mx - this.grabX, my - this.grabY);
      } else if (this.mode == 1) {
         boolean left = this.corner % 2 == 0;
         boolean top = this.corner < 2;
         double ax = left ? r[0] + r[2] : r[0];
         double ay = top ? r[1] + r[3] : r[1];
         double kw = Math.abs(mx - ax) / r[2];
         double kh = Math.abs(my - ay) / r[3];
         float sc = Math.max(0.4F, Math.min(3.0F, (float)(this.startScale * Math.max(kw, kh))));
         Hud.setScale(this.dragging, sc);
         double nw = this.startW * sc;
         double nh = this.startH * sc;
         this.place(this.dragging, left ? ax - nw : ax, top ? ay - nh : ay);
      } else {
         boolean left = this.corner == 0;
         double ax = left ? r[0] + r[2] : r[0];
         int w = (int)Math.round(Math.abs(mx - ax) / this.startScale);
         Hud.setWidth(this.dragging, w);
         double nw = Hud.widthOf(this.dragging) * this.startScale;
         this.place(this.dragging, left ? ax - nw : ax, r[1]);
      }

      return true;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent e) {
      if (this.dragging >= 0) {
         this.dragging = -1;
         Config.save();
         return true;
      } else {
         return super.mouseReleased(e);
      }
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double v) {
      float s = Hud.base();
      int i = this.at(mx / s, my / s);
      if (i >= 0 && v != 0.0) {
         float step = v > 0.0 ? 0.1F : -0.1F;
         Hud.setScale(i, Math.round((Hud.scaleOf(i) + step) * 10.0F) / 10.0F);
         Config.save();
         return true;
      } else {
         return true;
      }
   }

   @Override
   public boolean keyPressed(KeyEvent e) {
      if (e.key() != 82) {
         return super.keyPressed(e);
      }

      int i = this.hover;
      if (i == 0 || i < 0) {
         Config.D.statsX = -1.0F;
         Config.D.statsY = -1.0F;
         Config.D.statsScale = 1.0F;
         Config.D.statsW = 0;
      }

      if (i == 1 || i < 0) {
         Config.D.questX = -1.0F;
         Config.D.questY = -1.0F;
         Config.D.questScale = 1.0F;
         Config.D.questW = 0;
      }

      if (i == 2 || i < 0) {
         Config.D.miniX = -1.0F;
         Config.D.miniY = -1.0F;
         Config.D.miniScale = 1.0F;
      }

      Config.save();
      return true;
   }

   @Override
   public void onClose() {
      Config.save();
      Minecraft.getInstance().gui.setScreen(this.parent);
   }
}
