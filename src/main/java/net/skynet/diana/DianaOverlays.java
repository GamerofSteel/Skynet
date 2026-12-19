package net.skynet.diana;

import net.minecraft.client.Minecraft;
import net.skynet.common.Overlays;

/** Diana-Kasten im Overlay-Editor. */
public final class DianaOverlays {
   private DianaOverlays() {
   }

   public static void register() {
      Overlays.add("diana", "Mythological Ritual", "Diana", "burrow griffin drops", () -> Config.D.hud, v -> Config.D.hud = v,
         Overlays.view(() -> (float)Math.min(1.0, Config.D.hudScale / (double)Minecraft.getInstance().getWindow().getGuiScale()), (g, f, vw, vh) -> {
            int h = Math.max(60, Hud.height(4));
            int[] p = Hud.position(vw, vh, h);
            Theme.box(g, p[0], p[1], 200, h, Theme.alpha(-15789022, 224), -12724596);
            g.text(f, "Mythological Ritual", p[0] + 8, p[1] + 8, -12724596, true);
            return new int[]{p[0], p[1], 200, h};
         }, (x, y) -> {
            Config.D.hudX = x;
            Config.D.hudY = y;
            return true;
         }, null, null, () -> {
            Config.D.hudX = -1.0F;
            Config.D.hudY = -1.0F;
         }, Config::save));
   }
}
