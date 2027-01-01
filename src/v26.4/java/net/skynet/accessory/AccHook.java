package net.skynet.accessory;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.skynet.Safe;

/** Zeichnet das Fenster über den Slots, aber unter dem Item-Tooltip. Eigene Fassung je Minecraft-Version. */
final class AccHook {
   private AccHook() {
   }

   static void draw(AbstractContainerScreen<?> acs) {
      ScreenEvents.afterForeground(acs).register((sc, g) -> {
         int mx = g.mouseX();
         int my = g.mouseY();
         Safe.run("accessories", () -> {
         org.joml.Matrix3x2fStack pose = g.pose();
         pose.pushMatrix();
         // falls Minecraft hier noch auf die Kiste verschoben ist: zurück auf Bildschirm-Koordinaten
         pose.translate(-pose.m20(), -pose.m21());
         try {
            AccPanel.draw(acs, g, mx, my);
         } finally {
            pose.popMatrix();
         }
      });
      });
   }
}