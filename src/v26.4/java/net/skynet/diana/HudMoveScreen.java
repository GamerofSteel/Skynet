package net.skynet.diana;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class HudMoveScreen extends Screen {
   private final Screen parent;
   private boolean dragging = false;
   private double grabX;
   private double grabY;

   public HudMoveScreen(Screen parent) {
      super(Component.literal("Diana HUD"));
      this.parent = parent;
   }

   private float scale() {
      Minecraft mc = Minecraft.getInstance();
      return (float)Math.min(1.0, Config.D.hudScale / (double)mc.getWindow().getGuiScale());
   }

   private int vw() {
      return (int)(this.width / this.scale());
   }

   private int vh() {
      return (int)(this.height / this.scale());
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      g.fill(0, 0, this.width, this.height, Integer.MIN_VALUE);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g) { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks();
      float s = this.scale();
      int h = Hud.height(4);
      int[] xy = Hud.position(this.vw(), this.vh(), h);
      g.pose().pushMatrix();
      g.pose().scale(s, s);
      Theme.box(g, xy[0], xy[1], 200, h, Theme.alpha(-15789022, 224), this.dragging ? -18905 : -12724596);
      g.text(this.font, "Mythological Ritual", xy[0] + 8, xy[1] + 8, -12724596, true);
      g.text(this.font, Theme.tr("§7Ziehen zum Verschieben", "§7Drag to move"), xy[0] + 8, xy[1] + 22, -1446409, false);
      g.pose().popMatrix();
      String t = Theme.tr("Kasten mit der Maus verschieben · R = Ecke oben rechts · ESC = fertig", "Drag the box · R = top right corner · ESC = done");
      g.text(this.font, t, this.width / 2 - this.font.width(t) / 2, this.height - 20, -1, true);
      super.extractRenderState(g);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      float s = this.scale();
      int[] xy = Hud.position(this.vw(), this.vh(), Hud.height(4));
      double mx = e.x() / s;
      double my = e.y() / s;
      if (mx >= xy[0] && mx < xy[0] + 200 && my >= xy[1] && my < xy[1] + Hud.height(4)) {
         this.dragging = true;
         this.grabX = mx - xy[0];
         this.grabY = my - xy[1];
         return true;
      } else {
         return super.mouseClicked(e, doubled);
      }
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
      if (!this.dragging) {
         return super.mouseDragged(e, dx, dy);
      }

      float s = this.scale();
      double mx = e.x() / s;
      double my = e.y() / s;
      Config.D.hudX = (float)Math.max(0.0, Math.min(1.0, (mx - this.grabX) / this.vw()));
      Config.D.hudY = (float)Math.max(0.0, Math.min(1.0, (my - this.grabY) / this.vh()));
      return true;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent e) {
      if (this.dragging) {
         this.dragging = false;
         Config.save();
         return true;
      } else {
         return super.mouseReleased(e);
      }
   }

   @Override
   public boolean keyPressed(KeyEvent e) {
      if (e.key() == 82) {
         Config.D.hudX = -1.0F;
         Config.D.hudY = -1.0F;
         Config.D.hudCorner = 1;
         Config.save();
         return true;
      } else {
         return super.keyPressed(e);
      }
   }

   @Override
   public void onClose() {
      Config.save();
      Minecraft.getInstance().gui.setScreen(this.parent);
   }
}
