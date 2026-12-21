package net.skynet.dungeons;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class HudEditScreen extends Screen {
   private final Screen parent;
   private int dragging = -1;
   private int hover = -1;
   private double grabX;
   private double grabY;

   public HudEditScreen(Screen parent) {
      super(Component.literal("Dungeons HUD"));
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
      g.fill(0, 0, this.width, this.height, 1610612736);
   }

   private int at(double mx, double my) {
      int[][] r = Hud.layout(this.vw(), this.vh(), true);

      for (int i = 2; i >= 0; i--) {
         if (r[i] != null && mx >= r[i][0] && mx < r[i][0] + r[i][2] && my >= r[i][1] && my < r[i][1] + r[i][3]) {
            return i;
         }
      }

      return -1;
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      float s = Hud.base();
      this.hover = this.dragging >= 0 ? this.dragging : this.at(mx / s, my / s);
      g.pose().pushMatrix();
      g.pose().scale(s, s);
      int[][] r = Hud.drawBoxes(g, Minecraft.getInstance(), this.vw(), this.vh(), true);

      for (int i = 0; i < 3; i++) {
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
            float[] p = Hud.posOf(i);
            String lbl = Hud.name(i) + " · " + Math.round(Hud.scaleOf(i) * 100.0F) + "%" + (p[0] < 0.0F ? Theme.tr(" · auto", " · auto") : "");
            int lw = this.font.width(lbl);
            int lx = x + w + 6 + lw + 4 <= this.vw() ? x + w + 6 : x - 6 - lw;
            int ly = y + 2;
            g.fill(lx - 3, ly - 2, lx + lw + 3, ly + 10, -1073741824);
            g.text(this.font, lbl, lx, ly, c, true);
         }
      }

      g.pose().popMatrix();
      String t = Theme.tr("Ziehen = verschieben · Mausrad = Größe · R = zurücksetzen · ESC = fertig", "Drag = move · Scroll = size · R = reset · ESC = done");
      g.text(this.font, t, this.width / 2 - this.font.width(t) / 2, this.height - 20, -1, true);
      super.extractRenderState(g);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      float s = Hud.base();
      double mx = e.x() / s;
      double my = e.y() / s;
      int i = this.at(mx, my);
      if (i >= 0) {
         int[] r = Hud.layout(this.vw(), this.vh(), true)[i];
         this.dragging = i;
         this.grabX = mx - r[0];
         this.grabY = my - r[1];
         return true;
      } else {
         return super.mouseClicked(e, doubled);
      }
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
      if (this.dragging < 0) {
         return super.mouseDragged(e, dx, dy);
      }

      float s = Hud.base();
      double x = e.x() / s - this.grabX;
      double y = e.y() / s - this.grabY;
      int[] r = Hud.layout(this.vw(), this.vh(), true)[this.dragging];
      if (r != null) {
         if (Math.abs(x) < 6.0) {
            x = 0.0;
         }

         if (Math.abs(y) < 6.0) {
            y = 0.0;
         }

         if (Math.abs(x + r[2] - this.vw()) < 6.0) {
            x = this.vw() - r[2];
         }

         if (Math.abs(y + r[3] - this.vh()) < 6.0) {
            y = this.vh() - r[3];
         }
      }

      Hud.setPos(this.dragging, (float)Math.max(0.0, Math.min(1.0, x / this.vw())), (float)Math.max(0.0, Math.min(1.0, y / this.vh())));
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
         Hud.setScale(i, Math.round((Hud.scaleOf(i) + (v > 0.0 ? 0.1F : -0.1F)) * 10.0F) / 10.0F);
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

      for (int i = 0; i < 3; i++) {
         if (this.hover < 0 || i == this.hover) {
            Hud.setPos(i, -1.0F, -1.0F);
            Hud.setScale(i, 1.0F);
         }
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
