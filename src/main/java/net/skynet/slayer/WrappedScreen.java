package net.skynet.slayer;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Fenster für SkyNet Wrapped (/skynet wrapped); gezeichnet wird in WrappedShow. */
public class WrappedScreen extends Screen {
   final WrappedShow show = new WrappedShow(this::onClose);
   private float f = 1.0F;

   public WrappedScreen() {
      super(Component.literal("SkyNet Wrapped"));
   }

   @Override
   protected void init() {
      // füllt das Fenster immer aus, egal welche GUI-Größe eingestellt ist
      var w = this.minecraft.getWindow();
      double x = Math.min(w.getWidth() / 760.0, w.getHeight() / 420.0);
      this.f = (float)(w.getGuiScale() / (x < 2.0 ? Math.max(0.5, x) : Math.floor(x)));
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {
      g.fill(0, 0, this.width, this.height, 0xFF07050F);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
      g.pose().pushMatrix();
      g.pose().scale(1.0F / this.f, 1.0F / this.f);
      this.show.draw(g, this.font, (int)Math.ceil(this.width * this.f), (int)Math.ceil(this.height * this.f), (int)(mx * this.f), (int)(my * this.f));
      g.pose().popMatrix();
      super.extractRenderState(g, mx, my, pt);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
      return this.show.click(e.x() * this.f, e.y() * this.f);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double h, double v) {
      this.show.scroll(v != 0.0 ? v : -h);
      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent e) {
      return this.show.key(e.key()) || super.keyPressed(e);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}