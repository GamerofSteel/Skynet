package net.skynet.slayer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.Safe;
import net.skynet.common.Overlays;

/** Slayer-Anzeigen im Overlay-Editor. */
public final class SlayerOverlays {
   private static final String G = "Slayer";

   private SlayerOverlays() {
   }

   private static int[] hintRect(int sw, int sh) {
      return new int[]{sw / 2 - 130, sh / 2 - 48, 260, 33};
   }

   /** Anweisungen über dem Fadenkreuz (Sven, Voidgloom). */
   static void hints(GuiGraphicsExtractor g, String name, Runnable draw) {
      Minecraft mc = Minecraft.getInstance();
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      int[] r = hintRect(sw, sh);
      if (Overlays.begin(g, "slayer_hints", 1.0F, r[0], r[1], r[2], r[3], sw, sh)) {
         Safe.run(name, draw);
         Overlays.end(g);
      }
   }

   public static void register() {
      Overlays.add("slayer_stats", "Slayer stats", G, "panel level xp", () -> Config.D.statsPanel, v -> Config.D.statsPanel = v,
         Overlays.view(Hud::base, (g, f, vw, vh) -> Hud.draw(g, f, 0, vw, vh, null, true), (x, y) -> {
            Config.D.statsX = x;
            Config.D.statsY = y;
            return true;
         }, () -> Hud.scaleOf(0), s -> Hud.setScale(0, s), () -> {
            Config.D.statsX = -1.0F;
            Config.D.statsY = -1.0F;
            Config.D.statsScale = 1.0F;
         }, Config::save));
      Overlays.add("slayer_quest", "Slayer quest + session", G, "boss progress profit chart", () -> Config.D.hud, v -> Config.D.hud = v,
         Overlays.view(Hud::base, (g, f, vw, vh) -> {
            int[] sz = Hud.size(f, 0, true);
            return Hud.draw(g, f, 1, vw, vh, Config.D.statsPanel ? Hud.position(0, vw, vh, sz[0], sz[1], null) : null, true);
         }, (x, y) -> {
            Config.D.questX = x;
            Config.D.questY = y;
            return true;
         }, () -> Hud.scaleOf(1), s -> Hud.setScale(1, s), () -> {
            Config.D.questX = -1.0F;
            Config.D.questY = -1.0F;
            Config.D.questScale = 1.0F;
         }, Config::save));
      Overlays.free("slayer_bossbar", "Boss bar", G, "health hp progress", () -> Config.D.bossBar, v -> {
         Config.D.bossBar = v;
         Config.save();
      }, (g, f, sw, sh) -> {
         float s = Hud.base();
         return new Overlays.Part(new int[]{Math.round((sw - 182 * s) / 2), Math.round(4 * s), Math.round(182 * s), Math.round(36 * s)}, null);
      });
      Overlays.free("slayer_hints", "Boss instructions", G, "sven voidgloom wolf laser hitshield text", null, null,
         (g, f, sw, sh) -> new Overlays.Part(hintRect(sw, sh), null));
      Overlays.free("slayer_blaze", "Blaze solver", G, "dagger attunement inferno demonlord fire pillar", () -> Config.D.blazeSolver, v -> {
         Config.D.blazeSolver = v;
         Config.save();
      }, (g, f, sw, sh) -> new Overlays.Part(BlazeHud.rect(sw, sh), () -> BlazeHud.preview(g, f)));
      Overlays.free("slayer_vampire", "Vampire solver", G, "steak holy ice twinclaws mania riftstalker", () -> Config.D.vampireSolver, v -> {
         Config.D.vampireSolver = v;
         Config.save();
      }, (g, f, sw, sh) -> new Overlays.Part(VampireSolver.rect(sw, sh), () -> VampireSolver.paint(g, f, new VampireSolver.Cue("TWINCLAWS", "Get your Holy Ice ready", 0xFFFFC23D, 2.1, 3.0))));
      Overlays.add("slayer_mini", "Mini-Spin", G, "gamble party drop", () -> true, v -> {
      }, Overlays.view(Hud::base, (g, f, vw, vh) -> Hud.draw(g, f, 2, vw, vh, null, true), (x, y) -> {
         Config.D.miniX = x;
         Config.D.miniY = y;
         return true;
      }, () -> Hud.scaleOf(2), s -> Hud.setScale(2, s), () -> {
         Config.D.miniX = -1.0F;
         Config.D.miniY = -1.0F;
         Config.D.miniScale = 1.0F;
      }, Config::save));
      Overlays.add("slayer_zealot", "Special Zealot", G, "end tracker eyes", () -> Config.D.zealotHud, v -> Config.D.zealotHud = v,
         Overlays.view(() -> 1.0F, ZealotTracker::draw, (x, y) -> {
            Config.D.zealotX = x;
            Config.D.zealotY = y;
            return true;
         }, () -> Config.D.zealotScale, s -> Config.D.zealotScale = s, () -> {
            Config.D.zealotX = -1.0F;
            Config.D.zealotY = -1.0F;
            Config.D.zealotScale = 1.0F;
         }, Config::save));
   }
}
