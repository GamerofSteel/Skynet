package net.skynet;

import net.minecraft.client.Minecraft;

public final class UiScale {
   private UiScale() {
   }

   public static float factor(Minecraft mc, double targetH, int minW, int minH) {
      double gui = mc.getWindow().getGuiScale();
      int winW = mc.getWindow().getWidth();
      int winH = mc.getWindow().getHeight();
      double eff = Math.max(1.0, Math.min(gui, Math.round(winH / targetH)));
      if (winW / eff < minW || winH / eff < minH) {
         eff = Math.max(1.0, Math.min(gui, Math.min((double)winW / minW, (double)winH / minH)));
      }

      return (float)(gui / eff);
   }
}
