package net.skynet.qol;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.skynet.Safe;

/** Zeichnet ein Fenster über den Slots eines Menüs, aber unter dem Item-Tooltip. Eigene Fassung je Minecraft-Version. */
public final class PanelHook {
   private PanelHook() {
   }

   @FunctionalInterface
   public interface Painter {
      void paint(GuiGraphicsExtractor g, int mx, int my);
   }

   public static void draw(AbstractContainerScreen<?> acs, String name, Painter p) {
      ScreenEvents.afterForeground(acs).register((sc, g) -> {
         int mx = g.mouseX();
         int my = g.mouseY();
         Safe.run(name, () -> {
         org.joml.Matrix3x2fStack pose = g.pose();
         pose.pushMatrix();
         // falls Minecraft hier noch auf die Kiste verschoben ist: zurück auf Bildschirm-Koordinaten
         pose.translate(-pose.m20(), -pose.m21());
         try {
            p.paint(g, mx, my);
         } finally {
            pose.popMatrix();
         }
         });
      });
   }
}