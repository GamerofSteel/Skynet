package net.skynet.diana;

import net.minecraft.client.Minecraft;

/** Lage des Diana-Kastens für andere Fenster, damit sie ihm ausweichen können. */
public final class HudSpot {
   private HudSpot() {
   }

   /** {x, y, w, h} in Einheiten der Skalierung scale; null = Kasten ist gerade nicht da. */
   public static int[] rect(float scale) {
      if (!Config.D.enabled || !Config.D.hud || !Burrows.active()) {
         return null;
      }
      Minecraft mc = Minecraft.getInstance();
      float s = (float)Math.min(1.0, Config.D.hudScale / (double)mc.getWindow().getGuiScale());
      int h = Hud.height(4);
      int[] at = Hud.position((int)(mc.getWindow().getGuiScaledWidth() / s), (int)(mc.getWindow().getGuiScaledHeight() / s), h);
      float k = s / scale;
      return new int[]{Math.round(at[0] * k), Math.round(at[1] * k), Math.round(200 * k), Math.round(h * k)};
   }
}