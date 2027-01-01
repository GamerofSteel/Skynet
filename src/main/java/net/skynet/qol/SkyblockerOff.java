package net.skynet.qol;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Die eingebaute Bibliothek läuft nur noch im Hintergrund (Dungeons, Crystal Hollows, Item-Daten). Alles, was SkyNet
 * selbst kann, wird dort beim Start abgeschaltet, ihr eigenes Einstellungsfenster öffnet stattdessen SkyNet Settings.
 */
public final class SkyblockerOff {
   private static final Logger LOG = LoggerFactory.getLogger("SkyNet");
   /** Pfad im Config-Baum, Wert (Boolean oder Enum-Name). */
   static final String[][] OFF = {
      // eigene UI-Elemente der Bibliothek
      {"uiAndVisuals.showConfigButton", "false"},
      {"uiAndVisuals.showCustomizeButton", "false"},
      {"general.enableTips", "false"},
      // SkyNet Inventar & QoL
      {"quickNav.enableQuickNav", "false"},
      {"general.itemInfoDisplay.itemRarityBackgrounds", "false"},
      {"uiAndVisuals.slotText.slotTextToggled", "false"},
      {"uiAndVisuals.slotText.slotTextMode", "DISABLED"},
      {"chat.hideAbility", "PASS"},
      {"chat.hideCombo", "PASS"},
      {"chat.hideHeal", "PASS"},
      {"chat.hideAOTE", "PASS"},
      {"chat.hideImplosion", "PASS"},
      {"chat.hideMoltenWave", "PASS"},
      {"chat.hideSpiritSceptre", "PASS"},
      {"chat.hideTeleportPad", "PASS"},
      {"chat.hideToggleSkyMall", "PASS"},
      {"chat.hideToggleLottery", "PASS"},
      {"chat.hideToggleBeekeeper", "PASS"},
      {"uiAndVisuals.chestValue.enableChestValue", "false"},
      {"uiAndVisuals.inventorySearch.enabled", "OFF"},
      {"general.wikiLookup.enableWikiLookup", "false"},
      {"uiAndVisuals.bars.enableBars", "false"},
      {"uiAndVisuals.bars.enableBarsRift", "false"},
      {"uiAndVisuals.itemCooldown.enableItemCooldowns", "false"},
      {"general.quiverWarning.enableQuiverWarning", "false"},
      {"general.quiverWarning.enableQuiverWarningInDungeons", "false"},
      {"general.quiverWarning.enableQuiverWarningAfterDungeon", "false"},
      {"mining.dwarvenMines.solveFetchur", "false"},
      {"mining.dwarvenMines.solvePuzzler", "false"},
      {"mining.commissionHighlight", "false"},
      {"mining.enableDrillFuel", "false"},
      {"uiAndVisuals.compactDamage.enabled", "false"},
      {"general.itemTooltip.dungeonQuality", "false"},
      {"general.itemTooltip.enableStackingEnchantProgress", "false"},
      {"general.itemTooltip.enableObtainedDate", "false"},
      // 139: Compactor/Deletor- und Storage-Vorschau kommen von SkyNet
      {"uiAndVisuals.compactorDeletorPreview", "false"},
      {"uiAndVisuals.backpackPreviewWithoutShift", "false"},
      // SkyNet Bazaar (eigene Markierungen)
      {"helpers.bazaar.enableBazaarHelper", "false"},
      {"helpers.bazaar.enableOrderTracker", "false"},
      // SkyNet Experiments / Slayer / Farming (eigene Solver, sonst doppelt)
      {"helpers.experiments.enableChronomatronSolver", "false"},
      {"helpers.experiments.enableSuperpairsSolver", "false"},
      {"helpers.experiments.enableUltrasequencerSolver", "false"},
      {"slayers.blazeSlayer.firePillarCountdown", "OFF"},
      {"slayers.blazeSlayer.attunementHighlights", "false"},
      {"slayers.vampireSlayer.enableHolyIceIndicator", "false"},
      {"slayers.vampireSlayer.enableSteakStakeIndicator", "false"},
      {"slayers.vampireSlayer.enableManiaIndicator", "false"},
      {"slayers.endermanSlayer.highlightBeacons", "false"},
      {"slayers.endermanSlayer.highlightNukekubiHeads", "false"},
      {"slayers.endermanSlayer.lazerTimer", "false"},
      {"farming.pestHighlighter.enabled", "false"},
      {"farming.visitorHelper.enabled", "false"},
      // SkyNet Foraging (eigene Sweep-Vorschau)
      {"foraging.sweepOverlay.enableSweepOverlay", "false"},
      {"foraging.sweepOverlay.enableThrownAbilityOverlay", "false"},
     // 175: alle Overlays der Bibliothek aus (siehe HUD)
      {"uiAndVisuals.bars.enableVanillaStyleManaBar", "false"},
      {"uiAndVisuals.healthBars.enabled", "false"},
      {"uiAndVisuals.tabHud.showVanillaTabByDefault", "true"},
      {"dungeons.dungeonMap.enableMap", "false"},
      {"dungeons.dungeonScore.enableScoreHUD", "false"},
      {"dungeons.terminalHud.enableTerminalHud", "false"},
      {"mining.crystalsHud.enabled", "false"},
      {"mining.crystalHollows.chestHighlighter", "false"},
      {"mining.dwarvenMines.enableCarpetHighlighter", "false"},
      {"mining.callMismyla", "false"},
      {"mining.redialOnBadSignal", "false"},
      {"uiAndVisuals.inputCalculator.enabled", "false"},
      {"uiAndVisuals.inputCalculator.closeSignsWithEnter", "false"},
      {"helpers.enableNewYearCakesHelper", "false"},
      {"helpers.enableWardrobeHelper", "false"},
      {"helpers.enableDateCalculator", "false"},
      {"helpers.enableAnvilHelper", "false"},
      {"helpers.enableAccessoriesHelperWidget", "false"},
      {"general.itemTooltip.enableEvolvingItemProgress", "false"},
      {"mining.commissionWaypoints.mode", "OFF"},
      {"mining.glacite.fossilSolver", "false"},
      {"dungeons.devices.solveSimonSays", "false"},
      {"dungeons.devices.solveLightsOn", "false"},
      {"dungeons.devices.solveArrowAlign", "false"},
      {"dungeons.devices.solveTargetPractice", "false"},
      {"dungeons.goldor.enableGoldorWaypoints", "false"},
      {"foraging.moongladeMarsh.solveForestTemplePuzzle", "false"},
      {"foraging.moongladeMarsh.enableLushlilacHighlighter", "false"},
      {"foraging.moongladeMarsh.enableSeaLumiesHighlighter", "false"},
      {"foraging.torrhusCanyon.solveDesertTemplePuzzles", "false"},
      {"foraging.torrhusCanyon.enableRubyVeilshroomHighlighter", "false"},
      {"foraging.torrhusCanyon.enableHoneyhiveHighlighter", "false"},
      {"hunting.moongladeMobs.highlightHideonleaf", "false"},
      {"hunting.moongladeMobs.highlightShellwise", "false"},
      {"hunting.moongladeMobs.highlightCoralot", "false"},
      {"hunting.moongladeMobs.highlightInvisibug", "false"},
      {"hunting.torrhusMobs.highlightHideonsun", "false"},
      {"hunting.torrhusMobs.highlightBlueJay", "false"},
      {"otherLocations.end.enableEnderNodeHelper", "false"},
      {"otherLocations.end.muteEndermanSounds", "false"},
      {"otherLocations.rift.mirrorverseWaypoints", "false"},
      {"otherLocations.rift.enigmaSoulWaypoints", "false"},
      {"otherLocations.spidersDen.relics.enableRelicsHelper", "false"},
      {"foraging.moongladeMarsh.enableTunerSolver", "false"},
      {"helpers.enableBitsTooltip", "false"},
      {"helpers.fairySouls.enableFairySoulsHelper", "false"},
      {"helpers.chocolateFactory.enableChocolateFactoryHelper", "false"},
      {"helpers.chocolateFactory.enableTimeTowerReminder", "false"},
      {"helpers.chocolateFactory.straySound", "false"},
      {"helpers.chocolateFactory.enableEggFinder", "false"},
      {"helpers.bazaar.enableReorderHelper", "false"},
      {"dungeons.croesusHelper", "false"},
      {"hunting.huntingBox.enabled", "false"},
      {"uiAndVisuals.waypoints.enableChatWaypoints", "false"},
      {"helpers.centuryRaffle.enableRaffleTaskHighlight", "false"},
      {"helpers.centuryRaffle.enableRaffleRewardHighlight", "false"},
      {"helpers.buildersWand.enableBuildersWandPreview", "false"},
      {"mining.pickobulusHelper.enablePickobulusHelper", "false"},
      {"dungeons.sellableItemsHighlighter", "false"},
      {"slayers.highlightUnclaimedRewards", "false"},
      {"uiAndVisuals.teleportOverlay.enableTeleportOverlays", "false"},
      {"helpers.bazaar.enableBazaarMax", "false"},
      {"hunting.moongladeMobs.silencePhantoms", "false"},
      {"hunting.safari.silencePhantoms", "false"},
      {"dungeons.theProfessor.fireFreezeStaffTimer", "false"},
      {"dungeons.theProfessor.floor3GuardianHealthDisplay", "false"},
      {"helpers.fishing.seaCreatureTimerNotification", "false"},
      {"helpers.fishing.seaCreatureCapNotification", "false"},
      {"helpers.carnival.catchAFishHelper", "false"},
      {"helpers.carnival.zombieShootoutHelper", "false"},
      {"helpers.greatSpookEvent.enableMathTeacherHelper", "false"},
      {"slayers.vampireSlayer.enableEffigyWaypoints", "false"},
      {"otherLocations.barn.enableGlowingMushroomHelper", "false"},
      {"hunting.floorDrops.highlightFloorDrops", "false"},
      {"dungeons.salvageHelper", "false"},
      {"otherLocations.barn.solveHungryHiker", "false"},
      {"otherLocations.barn.solveTreasureHunter", "false"},
      {"otherLocations.barn.enablePeltAnimalHighlighter", "false"},
      {"crimsonIsle.kuudra.supplyWaypoints", "false"},
      {"crimsonIsle.kuudra.fuelWaypoints", "false"},
      {"crimsonIsle.kuudra.ballistaBuildWaypoints", "false"},
      {"crimsonIsle.kuudra.safeSpotWaypoints", "false"},
      {"crimsonIsle.kuudra.pearlWaypoints", "false"},
      {"crimsonIsle.kuudra.noArrowPoisonWarning", "false"},
      {"crimsonIsle.kuudra.kuudraGlow", "false"},
      {"crimsonIsle.kuudra.dangerWarning", "false"},
      {"crimsonIsle.dojo.enableForceHelper", "false"},
      {"crimsonIsle.dojo.enableStaminaHelper", "false"},
      {"crimsonIsle.dojo.enableMasteryHelper", "false"},
      {"crimsonIsle.dojo.enableDisciplineHelper", "false"},
      {"crimsonIsle.dojo.enableSwiftnessHelper", "false"},
      {"crimsonIsle.dojo.enableControlHelper", "false"},
      {"crimsonIsle.dojo.enableTenacityHelper", "false"},
      {"mining.glacite.enableCorpseFinder", "false"},
      {"mining.glacite.enableParsingChatCorpseFinder", "false"},
      {"mining.crystalsWaypoints.wishingCompassSolver", "false"},
      {"mining.glacite.coldOverlay", "false"},
      {"slayers.enableHud", "false"},
      {"slayers.displayBossbar", "false"},
      {"slayers.highlightMinis", "OFF"},
      {"slayers.highlightBosses", "OFF"},
      {"slayers.miniBossSpawnAlert", "false"},
      {"slayers.bossSpawnAlert", "false"},
      {"helpers.fishing.fishingHookDisplay", "OFF"},
      {"general.specialEffects.rareDropEffects", "false"},
      {"general.specialEffects.rareDyeDropEffects", "false"}
   };
   /** HUD-Elemente der Bibliothek (Info-Fenster, Tab-Fenster, Karte, Score, Leisten, Titel). */
   static final String[] HUD = {
      "fancy_tab_hud", "fancy_tab", "dungeon_map", "dungeon_score", "fire_freeze_staff_timer", "fancy_status_bars",
      "vanilla_style_mana_bar_food", "vanilla_style_mana_bar_mount", "fishing_hook_display", "title_container"
   };
   private static long lastCheck = 0L;

   /** Nach dem Start aufrufen (dann hat die Bibliothek alles angemeldet): zeichnet danach nichts mehr auf den Bildschirm. */
   public static int removeHud() {
      int n = 0;
      if (mgr() == null) {
         return n;
      }
      for (String id : HUD) {
         try {
            net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.removeElement(net.minecraft.resources.Identifier.fromNamespaceAndPath("skyblocker", id));
            n++;
         } catch (IllegalArgumentException e) {
            LOG.warn("SkyNet: background overlay {} not found", id);
         }
      }
      return n;
   }

   private SkyblockerOff() {
   }

   private static Class<?> mgr() {
      try {
         return Class.forName("de.hysky.skyblocker.config.SkyblockerConfigManager");
      } catch (Throwable t) {
         return null;
      }
   }

   /** Feld am Pfad holen: {Besitzer, Feld} oder null. */
   static Object[] resolve(Object root, String path) {
      try {
         String[] p = path.split("\\.");
         Object o = root;
         for (int i = 0; i < p.length - 1; i++) {
            o = o.getClass().getField(p[i]).get(o);
            if (o == null) {
               return null;
            }
         }
         Field f = o.getClass().getField(p[p.length - 1]);
         return new Object[]{o, f};
      } catch (Throwable t) {
         return null;
      }
   }

   @SuppressWarnings({"unchecked", "rawtypes"})
   static Object value(Field f, String v) {
      Class<?> t = f.getType();
      if (t == boolean.class || t == Boolean.class) {
         return Boolean.parseBoolean(v);
      }
      if (t.isEnum()) {
         return Enum.valueOf((Class<? extends Enum>)t, v);
      }
      return null;
   }

   /** Welche Pfade noch nicht stimmen. */
   static List<String[]> todo(Object cfg) {
      List<String[]> out = new ArrayList<>();
      for (String[] d : OFF) {
         Object[] r = resolve(cfg, d[0]);
         if (r == null) {
            continue;
         }
         try {
            Field f = (Field)r[1];
            Object want = value(f, d[1]);
            if (want != null && !want.equals(f.get(r[0]))) {
               out.add(d);
            }
         } catch (Throwable ignored) {
         }
      }
      return out;
   }

   /** Beim Start und danach alle 30 s prüfen (falls etwas den Wert zurücksetzt). */
   public static void apply() {
      Class<?> m = mgr();
      if (m == null) {
         return;
      }
      try {
         Object cfg = m.getMethod("get").invoke(null);
         List<String[]> todo = todo(cfg);
         if (todo.isEmpty()) {
            return;
         }
         Consumer<Object> fix = c -> {
            for (String[] d : todo) {
               Object[] r = resolve(c, d[0]);
               if (r != null) {
                  try {
                     Field f = (Field)r[1];
                     f.set(r[0], value(f, d[1]));
                  } catch (Throwable ignored) {
                  }
               }
            }
         };
         try {
            m.getMethod("update", Consumer.class).invoke(null, fix);
         } catch (NoSuchMethodException e) {
            fix.accept(cfg);
         }
         LOG.info("SkyNet: switched {} background features to SkyNet", todo.size());
      } catch (Throwable t) {
         LOG.warn("SkyNet: could not adjust background library settings", t);
      }
   }

   /** Update-Hinweise der Bibliothek abschalten (SkyNet liefert sie fest mit, Updates kommen mit SkyNet). */
   public static void muteUpdates() {
      try {
         java.nio.file.Path p = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("skyblocker").resolve("update_notifications_v2.json");
         if (java.nio.file.Files.exists(p)) {
            String s = java.nio.file.Files.readString(p);
            String t = s.replaceAll("\"enabled\"\\s*:\\s*true", "\"enabled\": false");
            if (!t.equals(s)) {
               java.nio.file.Files.writeString(p, t);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   /** Tick: Einstellungsfenster der Bibliothek durch SkyNet Settings ersetzen, alle 30 s nachprüfen. */
   static void tick(Minecraft mc) {
      Screen s = mc.gui.screen();
      if (s != null) {
         String n = s.getClass().getName();
         if (n.startsWith("dev.isxander.yacl3.") || n.startsWith("de.hysky.skyblocker.config.")) {
            mc.gui.setScreen(new net.skynet.gui.SkyNetSettings(null, null));
            return;
         }
      }
      long now = System.currentTimeMillis();
      if (now - lastCheck > 30_000L) {
         lastCheck = now;
         apply();
      }
   }

   /** Removes every root command whose code lives in the bundled library (its own /command and aliases). */
   static int hideCommands(com.mojang.brigadier.CommandDispatcher<?> d) {
      int n = 0;
      try {
         var root = d.getRoot();
         List<String> drop = new ArrayList<>();
         for (var c : root.getChildren()) {
            if (c.getName().toLowerCase().startsWith("skyblocker") || foreign(c, new java.util.HashSet<>())) drop.add(c.getName());
         }
         for (String name : drop) {
            for (String f : new String[]{"children", "literals", "arguments"}) {
               Field fl = com.mojang.brigadier.tree.CommandNode.class.getDeclaredField(f);
               fl.setAccessible(true);
               ((java.util.Map<?, ?>) fl.get(root)).remove(name);
            }
            n++;
         }
      } catch (Throwable t) {
         LOG.warn("command cleanup failed: {}", t.toString());
      }
      return n;
   }

   static boolean foreign(com.mojang.brigadier.tree.CommandNode<?> node, java.util.Set<Object> seen) {
      if (node == null || !seen.add(node)) return false;
      if (lib(node.getCommand()) || lib(node.getRequirement()) || lib(node.getRedirectModifier())) return true;
      if (node.getRedirect() != null && foreign(node.getRedirect(), seen)) return true;
      for (var c : node.getChildren()) if (foreign(c, seen)) return true;
      return false;
   }

   private static boolean lib(Object o) {
      return o != null && o.getClass().getName().startsWith("de.hysky.skyblocker");
   }
}
