package net.skynet.dungeons;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.common.Overlays;

/** Dungeon-Anzeigen im Overlay-Editor. */
public final class DungeonsOverlays {
   private static final String G = "Dungeons";

   private DungeonsOverlays() {
   }

   private static int[] maskRect(int sw, int sh) {
      return new int[]{sw / 2 - 80, sh / 2 + 14, 160, 9};
   }

   static void masks(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      int[] r = maskRect(sw, sh);
      if (Overlays.begin(g, "dungeon_masks", 1.0F, r[0], r[1], r[2], r[3], sw, sh)) {
         Extras.hud(g);
         Overlays.end(g);
      }
   }

   private static void box(int i, String id, String title, String words, java.util.function.BooleanSupplier on, java.util.function.Consumer<Boolean> set) {
      Overlays.add(id, title, G, words, on, set, Overlays.view(Hud::base, (g, f, vw, vh) -> {
         int[] r = Hud.layout(vw, vh, true)[i];
         if (r != null) {
            // drawBoxes zeichnet alle drei Kästen, hier soll nur der eigene erscheinen
            g.enableScissor(r[0], r[1], r[0] + r[2], r[1] + r[3]);
            Hud.drawBoxes(g, Minecraft.getInstance(), vw, vh, true);
            g.disableScissor();
         }
         return r;
      }, (x, y) -> {
         Hud.setPos(i, x, y);
         return true;
      }, () -> Hud.scaleOf(i), s -> Hud.setScale(i, s), () -> {
         Hud.setPos(i, -1.0F, -1.0F);
         Hud.setScale(i, 1.0F);
      }, Config::save));
   }

   /** Steht bei den Popups, nicht bei den Dungeon-Fenstern. */
   public static void popup() {
      Overlays.free("dungeon_summary", "Dungeon run summary", "Popups", "score secrets end", null, null, (g, f, sw, sh) -> {
         float s = Hud.base();
         int[] r = Hud.summaryRect((int)(sw / s));
         return new Overlays.Part(new int[]{Math.round(r[0] * s), Math.round(r[1] * s), Math.round(r[2] * s), Math.round(r[3] * s)}, null);
      });
   }

   public static void register() {
      box(0, "dungeon_map", "Dungeon map", "minimap rooms", () -> Config.D.minimap, v -> Config.D.minimap = v);
      box(1, "dungeon_score", "Score", "s+ points", () -> Config.D.score, v -> Config.D.score = v);
      box(2, "dungeon_secrets", "Secrets", "room", () -> Config.D.secrets, v -> Config.D.secrets = v);
      Overlays.free("dungeon_masks", "Mask timers", G, "bonzo spirit phoenix cooldown", () -> Config.D.maskTimers, v -> {
         Config.D.maskTimers = v;
         Config.save();
      }, (g, f, sw, sh) -> {
         String t = "§6Bonzo §72:31 §8· §fSpirit §70:24";
         int[] r = maskRect(sw, sh);
         return new Overlays.Part(r, () -> g.text(f, t, r[0] + (r[2] - f.width(t)) / 2, r[1], -1, true));
      });
   }
}
