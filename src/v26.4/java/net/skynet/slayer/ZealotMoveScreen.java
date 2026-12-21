package net.skynet.slayer;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Special-Zealot-Fenster verschieben (Ziehen), Größe (Mausrad), R = zurücksetzen, ESC = fertig. */
public class ZealotMoveScreen extends Screen {
   private int[] rect = new int[4];
   private boolean drag = false;
   private double gx;
   private double gy;

   public ZealotMoveScreen() {
      super(Component.literal("Special Zealot HUD"));
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, 0x70000000);
   }

   public void extractRenderState(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      this.rect = ZealotTracker.draw(g, this.font, this.width, this.height);
      int x = this.rect[0], y = this.rect[1], w = this.rect[2], h = this.rect[3];
      boolean hot = this.drag || mx >= x && mx < x + w && my >= y && my < y + h;
      int c = hot ? 0xFFFFB627 : 0x60FFFFFF;
      g.fill(x - 1, y - 1, x + w + 1, y, c);
      g.fill(x - 1, y + h, x + w + 1, y + h + 1, c);
      g.fill(x - 1, y, x, y + h, c);
      g.fill(x + w, y, x + w + 1, y + h, c);
      String lbl = "Special Zealot · " + Math.round(Config.D.zealotScale * 100.0F) + "%";
      g.text(this.font, lbl, x, y > 12 ? y - 11 : y + h + 3, c, true);
      String t = "Drag = move · Scroll = size · R = reset · ESC = done";
      g.text(this.font, t, this.width / 2 - this.font.width(t) / 2, this.height - 20, -1, true);
      super.extractRenderState(g);
   }

   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      int[] r = this.rect;
      if (e.x() >= r[0] && e.x() < r[0] + r[2] && e.y() >= r[1] && e.y() < r[1] + r[3]) {
         this.drag = true;
         this.gx = e.x() - r[0];
         this.gy = e.y() - r[1];
         return true;
      }
      return super.mouseClicked(e, doubled);
   }

   public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
      if (!this.drag) {
         return super.mouseDragged(e, dx, dy);
      }
      Config.D.zealotX = (float)Math.max(0.0, Math.min(1.0, (e.x() - this.gx) / this.width));
      Config.D.zealotY = (float)Math.max(0.0, Math.min(1.0, (e.y() - this.gy) / this.height));
      return true;
   }

   public boolean mouseReleased(MouseButtonEvent e) {
      if (this.drag) {
         this.drag = false;
         Config.save();
         return true;
      }
      return super.mouseReleased(e);
   }

   public boolean mouseScrolled(double mx, double my, double h, double v) {
      if (v != 0.0) {
         Config.D.zealotScale = Math.max(0.5F, Math.min(3.0F, Math.round((Config.D.zealotScale + (v > 0 ? 0.1F : -0.1F)) * 10.0F) / 10.0F));
         Config.save();
      }
      return true;
   }

   public boolean keyPressed(KeyEvent e) {
      if (e.key() == InputConstants.KEY_R) {
         Config.D.zealotX = -1.0F;
         Config.D.zealotY = -1.0F;
         Config.D.zealotScale = 1.0F;
         Config.save();
         return true;
      }
      return super.keyPressed(e);
   }

   public void onClose() {
      Config.save();
      super.onClose();
   }
}
