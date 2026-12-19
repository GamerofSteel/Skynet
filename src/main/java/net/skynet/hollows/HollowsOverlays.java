package net.skynet.hollows;

import net.skynet.common.Overlays;

/** Crystal-Hollows-Anzeigen im Overlay-Editor. */
public final class HollowsOverlays {
   private static final String G = "Mining";

   private HollowsOverlays() {
   }

   private interface At {
      int[] rect(int vw, int vh);
   }

   private static Overlays.Drawer at(At a) {
      return (g, f, sw, sh) -> {
         float s = Hud.base();
         int[] r = a.rect((int)(sw / s), (int)(sh / s));
         return new Overlays.Part(new int[]{Math.round(r[0] * s), Math.round(r[1] * s), Math.round(r[2] * s), Math.round(r[3] * s)}, null);
      };
   }

   public static void register() {
      Overlays.free("hollows_map", "Crystal Hollows map", G, "minimap", () -> Config.D.minimap, v -> {
         Config.D.minimap = v;
         Config.save();
      }, at(Hud::mapRect));
      Overlays.free("hollows_timer", "Nucleus timer", G, "crystal run", () -> Config.D.timer, v -> {
         Config.D.timer = v;
         Config.save();
      }, at((vw, vh) -> Hud.timerRect(Config.D.minimap ? Hud.mapRect(vw, vh) : Hud.corner(vw, vh, 0, 0))));
      Overlays.free("hollows_divan", "Mines of Divan", G, "metal detector keeper", () -> Config.D.metalDetector, v -> {
         Config.D.metalDetector = v;
         Config.save();
      }, at((vw, vh) -> Hud.divanRect(vw)));
   }
}
