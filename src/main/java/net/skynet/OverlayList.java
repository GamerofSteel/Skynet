package net.skynet;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.skynet.bazaar.BzConfig;
import net.skynet.common.HudBox;
import net.skynet.common.Overlays;
import net.skynet.farming.FarmingConfig;
import net.skynet.fishing.FishingConfig;
import net.skynet.foraging.ForagingConfig;
import net.skynet.mining.MiningConfig;
import net.skynet.money.MoneyConfig;
import net.skynet.money.MoneyHud;
import net.skynet.qol.PetHud;
import net.skynet.qol.Popups;
import net.skynet.qol.QolConfig;
import net.skynet.qol.StatusBars;

/** Meldet alle Overlays der aktiven Module beim Editor an, in der Reihenfolge der Liste. */
public final class OverlayList {
   private static boolean loaded = false;

   private OverlayList() {
   }

   public static void load() {
      if (loaded) {
         return;
      }
      loaded = true;
      for (String[] p : StatusBars.PARTS) {
         Overlays.free(p[0], p[1], "Status bars", p[2], () -> QolConfig.D.statusBars, v -> QolConfig.D.statusBars = v,
            (g, f, sw, sh) -> StatusBars.preview(p[0], g, f, sw, sh));
      }
      Overlays.free("pet", "Active pet", "General", "level", () -> QolConfig.D.petDisplay, v -> QolConfig.D.petDisplay = v, PetHud::preview);
      Overlays.free("pickup", "Item pickup log", "General", "items inventory added", () -> QolConfig.D.pickupLog, v -> QolConfig.D.pickupLog = v, net.skynet.qol.PickupLog::preview);
      module("dungeons", net.skynet.dungeons.DungeonsOverlays::popup); // zuerst = liegt im Editor unter den kleineren Popups
      Overlays.free(Popups.TITLES, "Popup titles", "Popups", "big text miniboss fragment pest sea creature undercut quiver warning hypixel", null, null,
         Popups::preview);
      Overlays.free("alert", "Alerts", "Popups", "alarm timer price notification", null, null,
         (g, f, sw, sh) -> new Overlays.Part(new int[]{sw / 2 - 80, 12, 160, 34}, null));
      module("slayer", net.skynet.slayer.SlayerOverlays::register);
      module("dungeons", net.skynet.dungeons.DungeonsOverlays::register);
      box("mining", "Mining", () -> MiningConfig.D.hud, v -> MiningConfig.D.hud = v);
      box("commissions", "Mining", () -> net.skynet.hollows.Config.D.commissions, v -> net.skynet.hollows.Config.D.commissions = v);
      module("hollows", net.skynet.hollows.HollowsOverlays::register);
      box("farming", "Skills", () -> FarmingConfig.D.hud, v -> FarmingConfig.D.hud = v);
      box("garden", "Skills", () -> FarmingConfig.D.gardenHud, v -> FarmingConfig.D.gardenHud = v);
      box("crimson", "Skills", () -> net.skynet.crimson.CrimsonConfig.D.hud, v -> net.skynet.crimson.CrimsonConfig.D.hud = v);
      box("hoppity", "Skills", () -> net.skynet.hoppity.HoppityConfig.D.hud, v -> net.skynet.hoppity.HoppityConfig.D.hud = v);
      box("rift", "Skills", () -> net.skynet.hoppity.HoppityConfig.D.riftHud, v -> net.skynet.hoppity.HoppityConfig.D.riftHud = v);
      box("fishing", "Skills", () -> FishingConfig.D.hud, v -> FishingConfig.D.hud = v);
      box("foraging", "Skills", () -> ForagingConfig.D.hud, v -> ForagingConfig.D.hud = v);
      module("diana", net.skynet.diana.DianaOverlays::register);
      module("money", () -> Overlays.add("money", "Money method", "Money", "profit coins hour", () -> MoneyConfig.D.hud, v -> MoneyConfig.D.hud = v,
         Overlays.view(() -> 1.0F, (g, f, sw, sh) -> MoneyHud.draw(g, f, sw, sh, true), (x, y) -> {
            MoneyConfig.D.hudX = x;
            MoneyConfig.D.hudY = y;
            return true;
         }, () -> MoneyConfig.D.hudScale, s -> MoneyConfig.D.hudScale = s, () -> {
            MoneyConfig.D.hudX = -1.0F;
            MoneyConfig.D.hudY = -1.0F;
            MoneyConfig.D.hudScale = 1.0F;
         }, MoneyConfig::save)));
      box("bazaar", "Money", () -> BzConfig.D.hud, v -> BzConfig.D.hud = v);
      module("music", () -> Overlays.free("music", "Music player", "Music", "spotify song", () -> net.skynet.music.Config.D.hud, v -> {
         net.skynet.music.Config.D.hud = v;
         net.skynet.music.Config.save();
      }, (g, f, sw, sh) -> {
         float s = net.skynet.music.Config.D.hudSize / 100.0F;
         int c = net.skynet.music.Config.D.hudCorner;
         int w = Math.round((net.skynet.music.Config.D.hudCover ? 170 : 122) * s);
         int h = Math.round(52 * s);
         int m = Math.round(4 * s);
         return new Overlays.Part(new int[]{c % 2 == 0 ? m : sw - w - m, c < 2 ? m : sh - h - m, w, h}, null);
      }));
   }

   private static void module(String id, Runnable r) {
      if (Modules.on(id)) {
         Safe.run("overlays " + id, r);
      }
   }

   /** Fenster sind nur da, wenn ihr Modul läuft. */
   private static void box(String id, String group, BooleanSupplier on, Consumer<Boolean> set) {
      for (HudBox b : HudBox.ALL) {
         if (b.id.equals(id)) {
            Overlays.box(b, group, "window session", on, set);
         }
      }
   }
}
