package net.skynet.hollows;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.skynet.Modules;
import net.skynet.hollows.Config.WP;
import org.slf4j.LoggerFactory;

public final class SkyblockerBridge {
   private static final Map<String, SkyblockerBridge.Kind> KINDS = Map.ofEntries(
      Map.entry("LOST_PRECURSOR_CITY", new SkyblockerBridge.Kind("SAPPHIRE", "Sapphire · Lost Precursor City", Crystal.SAPPHIRE.color)),
      Map.entry("MINES_OF_DIVAN", new SkyblockerBridge.Kind("JADE", "Jade · Mines of Divan", Crystal.JADE.color)),
      Map.entry("JUNGLE_TEMPLE", new SkyblockerBridge.Kind("AMETHYST", "Amethyst · Jungle Temple", Crystal.AMETHYST.color)),
      Map.entry("GOBLIN_QUEENS_DEN", new SkyblockerBridge.Kind("AMBER", "Amber · Goblin Queen's Den", Crystal.AMBER.color)),
      Map.entry("KHAZAD_DUM", new SkyblockerBridge.Kind("TOPAZ", "Topaz · Khazad-dûm (Bal)", Crystal.TOPAZ.color)),
      Map.entry("KING_YOLKAR", new SkyblockerBridge.Kind("KING", "King Yolkar", -18905)),
      Map.entry("ODAWA", new SkyblockerBridge.Kind("ODAWA", "Odawa", -13315175)),
      Map.entry("CORLEONE", new SkyblockerBridge.Kind("CORLEONE", "Boss Corleone", -303249)),
      Map.entry("KEY_GUARDIAN", new SkyblockerBridge.Kind("KEY_GUARDIAN", "Key Guardian", -5796870)),
      Map.entry("XALX", new SkyblockerBridge.Kind("XALX", "Xalx", -37930)),
      Map.entry("FAIRY_GROTTO", new SkyblockerBridge.Kind("FAIRY", "Fairy Grotto", -37930)),
      Map.entry("DRAGONS_LAIR", new SkyblockerBridge.Kind("DRAGON", "Golden Dragon · Dragon's Lair", -10390))
   );
   private static final int PREC = 2;
   public static final String FROM = "Skyblocker";
   private static boolean tried = false;
   private static Field activeWaypoints;
   private static Field pos;
   private static Method category;
   public static volatile String status = "";
   public static volatile int lastCount = 0;
   private static Method cfgGet;
   private static Method cfgUpdate;
   private static Field fMining;
   private static Field fWaypoints;
   private static Field fEnabled;
   private static boolean cfgTried = false;
   private static final String[][] DUPLICATES = new String[][]{
      {"skynet_hollows", "mining.crystalsHud.enabled", "false"},
      {"skynet_hollows", "mining.crystalHollows.metalDetectorHelper", "false"},
      {"skynet_dungeons", "dungeons.dungeonMap.enableMap", "false"},
      {"skynet_dungeons", "dungeons.secretWaypoints.enableSecretWaypoints", "false"},
      {"skynet_dungeons", "dungeons.doorHighlight.enableDoorHighlight", "false"},
      {"skynet_dungeons", "dungeons.puzzleSolvers.solveTicTacToe", "false"},
      {"skynet_dungeons", "dungeons.puzzleSolvers.solveThreeWeirdos", "false"},
      {"skynet_dungeons", "dungeons.puzzleSolvers.creeperSolver", "false"},
      {"skynet_dungeons", "dungeons.puzzleSolvers.solveWaterboard", "false"},
      {"skynet_dungeons", "dungeons.puzzleSolvers.blazeSolver", "false"},
      {"skynet_dungeons", "dungeons.puzzleSolvers.solveBoulder", "false"},
      {"skynet_dungeons", "dungeons.puzzleSolvers.solveIceFill", "false"},
      {"skynet_dungeons", "dungeons.puzzleSolvers.solveSilverfish", "false"},
      {"skynet_dungeons", "dungeons.puzzleSolvers.solveTrivia", "false"},
      {"skynet_dungeons", "dungeons.puzzleSolvers.solveTeleportMaze", "false"},
      {"skynet_dungeons", "dungeons.terminals.solveColor", "false"},
      {"skynet_dungeons", "dungeons.terminals.solveSameColor", "false"},
      {"skynet_dungeons", "dungeons.terminals.solveOrder", "false"},
      {"skynet_dungeons", "dungeons.terminals.solveStartsWith", "false"},
      {"skynet_dungeons", "dungeons.dungeonScore.enableScoreHUD", "false"},
      {"skynet_dungeons", "dungeons.dungeonScore.enableDungeonScore270Message", "false"},
      {"skynet_dungeons", "dungeons.dungeonScore.enableDungeonScore270Title", "false"},
      {"skynet_dungeons", "dungeons.dungeonScore.enableDungeonScore270Sound", "false"},
      {"skynet_dungeons", "dungeons.dungeonScore.enableDungeonScore300Message", "false"},
      {"skynet_dungeons", "dungeons.dungeonScore.enableDungeonScore300Title", "false"},
      {"skynet_dungeons", "dungeons.dungeonScore.enableDungeonScore300Sound", "false"},
      {"skynet_dungeons", "dungeons.dungeonChestProfit.enableProfitCalculator", "false"},
      {"skynet_dungeons", "dungeons.dungeonChestProfit.croesusProfit", "false"},
      {"skynet_slayer", "slayers.highlightBosses", "OFF"},
      {"skynet_slayer", "slayers.highlightMinis", "OFF"},
      {"skynet_slayer", "slayers.miniBossSpawnAlert", "false"},
      {"skynet_slayer", "slayers.alertOtherMinibosses", "false"},
      {"skynet_slayer", "slayers.enableHud", "false"},
      {"skynet_slayer", "slayers.slainTime", "false"},
      {"skynet_slayer", "slayers.displayBossbar", "false"},
      {"skynet_financials", "general.itemTooltip.enableNPCPrice", "false"},
      {"skynet_financials", "general.itemTooltip.enableGeorgePrice", "false"},
      {"skynet_financials", "general.itemTooltip.enableMotesPrice", "false"},
      {"skynet_financials", "general.itemTooltip.enableAvgBIN", "false"},
      {"skynet_financials", "general.itemTooltip.enableLowestBIN", "false"},
      {"skynet_financials", "general.itemTooltip.enableBazaarPrice", "false"},
      {"skynet_financials", "general.itemTooltip.enableCraftingCost", "OFF"},
      {"skynet_financials", "general.itemTooltip.enableEstimatedItemValue", "false"},
      {"skynet_financials", "general.itemTooltip.showEssenceCost", "false"},
      {"skynet_financials", "general.itemTooltip.enableMuseumInfo", "false"},
      {"skynet", "mining.crystalsWaypoints.shareFairyGrotto", "false"},
      {"skynet", "mining.glacite.autoShareCorpses", "false"},
      {"skynet", "dungeons.batMessage.sendBatMessage", "false"},
      {"skynet", "dungeons.mimicMessage.sendMimicMessage", "false"},
      {"skynet", "dungeons.princeMessage.sendPrinceMessage", "false"},
      {"skynet", "dungeons.leapOverlay.enableLeapMessage", "false"},
      {"skynet", "dungeons.dungeonScore.enableDungeonScore270Message", "false"},
      {"skynet", "dungeons.dungeonScore.enableDungeonScore300Message", "false"},
      {"skynet", "dungeons.dungeonScore.enableDungeonCryptsMessage", "false"},
      {"skynet", "slayers.callMaddox.sendMessageOnFail", "false"},
      {"skynet", "slayers.callMaddox.sendMessageOnKill", "false"},
      {"skynet", "helpers.chocolateFactory.sendEggFoundMessages", "false"},
      {"skynet", "otherLocations.barn.enableCallTrevorMessage", "false"},
      {"skynet", "general.itemProtection.displayChatNotification", "false"},
      {"skynet", "chat.skyblockXpMessages", "false"}
   };
   private static volatile String prefix = null;
   private static final String[][] DUP_WIDGETS = new String[][]{{"skynet_hollows", "hud_crystals"}};
   private static boolean widgetsCheckedInHollows = false;

   private SkyblockerBridge() {
   }

   public static boolean installed() {
      return FabricLoader.getInstance().isModLoaded("skyblocker");
   }

   public static void probe() {
      boolean ok = init();
      LoggerFactory.getLogger("SkyNet Hollows").info("Skyblocker bridge: {} ({})", ok ? "ready" : "off", status);
   }

   private static synchronized boolean init() {
      if (tried) {
         return activeWaypoints != null;
      }

      tried = true;
      if (!installed()) {
         status = Theme.tr("Scan nicht verfügbar", "Scan unavailable");
         return false;
      }

      try {
         ClassLoader cl = SkyblockerBridge.class.getClassLoader();
         Class<?> mgr = Class.forName("de.hysky.skyblocker.skyblock.dwarven.CrystalsLocationsManager", false, cl);
         activeWaypoints = mgr.getDeclaredField("activeWaypoints");
         activeWaypoints.setAccessible(true);
         Class<?> label = Class.forName("de.hysky.skyblocker.skyblock.dwarven.MiningLocationLabel", false, cl);
         category = label.getMethod("category");
         pos = Class.forName("de.hysky.skyblocker.utils.waypoint.Waypoint", false, cl).getField("pos");
         status = Theme.tr("verbunden", "connected");
         return true;
      } catch (Throwable t) {
         activeWaypoints = null;
         status = Theme.tr("Scan nicht kompatibel", "Scan not compatible");
         LoggerFactory.getLogger("SkyNet Hollows").warn("Skyblocker bridge failed", t);
         return false;
      }
   }

   private static boolean cfgInit() {
      if (cfgTried) {
         return cfgGet != null;
      }

      cfgTried = true;

      try {
         ClassLoader cl = SkyblockerBridge.class.getClassLoader();
         Class<?> mgr = Class.forName("de.hysky.skyblocker.config.SkyblockerConfigManager", false, cl);
         cfgGet = mgr.getMethod("get");
         cfgUpdate = mgr.getMethod("update", Consumer.class);
         fMining = Class.forName("de.hysky.skyblocker.config.SkyblockerConfig", false, cl).getField("mining");
         Class<?> mining = Class.forName("de.hysky.skyblocker.config.configs.MiningConfig", false, cl);
         fWaypoints = mining.getField("crystalsWaypoints");
         fEnabled = Class.forName("de.hysky.skyblocker.config.configs.MiningConfig$CrystalsWaypoints", false, cl).getField("enabled");
         return true;
      } catch (Throwable t) {
         cfgGet = null;
         LoggerFactory.getLogger("SkyNet Hollows").warn("Skyblocker config not accessible", t);
         return false;
      }
   }

   public static String chatPrefix() {
      String p = prefix;
      if (p != null) {
         return p;
      }

      try {
         Class<?> c = Class.forName("de.hysky.skyblocker.utils.Constants", false, SkyblockerBridge.class.getClassLoader());
         Object sup = c.getField("PREFIX").get(null);
         Object comp = ((Supplier)sup).get();
         p = ((Component)comp).getString().strip();
      } catch (Throwable t) {
         p = "";
      }

      if (p.isEmpty()) {
         p = "[Skyblocker]";
      }

      prefix = p;
      return p;
   }

   public static boolean hideChat(Component msg) {
      if (installed() && Config.D.muteSkyblockerChat && msg != null) {
         String s = msg.getString().stripLeading();
         return s.startsWith(chatPrefix()) || s.startsWith("[Skyblocker");
      } else {
         return false;
      }
   }

   private static Object[] resolve(Object cfg, String path) throws Exception {
      String[] parts = path.split("\\.");
      Object o = cfg;

      for (int i = 0; i < parts.length - 1; i++) {
         o = o.getClass().getField(parts[i]).get(o);
      }

      return new Object[]{o, o.getClass().getField(parts[parts.length - 1])};
   }

   private static boolean isOff(Object cfg, String path, String want) {
      try {
         Object[] r = resolve(cfg, path);
         Object v = ((Field)r[1]).get(r[0]);
         return want.equals("false") ? Boolean.FALSE.equals(v) : v instanceof Enum<?> e && e.name().equals(want);
      } catch (Throwable t) {
         return true;
      }
   }

   private static void setOff(Object cfg, String path, String want) {
      try {
         Object[] r = resolve(cfg, path);
         Field f = (Field)r[1];
         if (want.equals("false")) {
            f.setBoolean(r[0], false);
         } else {
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object ev = Enum.valueOf((Class) f.getType(), want);
            f.set(r[0], ev);
         }
      } catch (Throwable var5) {
      }
   }

   private static void removeDuplicateWidgets() {
      try {
         ClassLoader cl = SkyblockerBridge.class.getClassLoader();
         Class<?> wm = Class.forName("de.hysky.skyblocker.skyblock.tabhud.screenbuilder.WidgetManager", false, cl);
         Path file = (Path)wm.getField("FILE").get(null);
         if (!Files.exists(file)) {
            return;
         }

         JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
         JsonObject configs = root.getAsJsonObject("configs");
         if (configs == null) {
            return;
         }

         List<String> removed = new ArrayList<>();

         for (Entry<String, JsonElement> loc : configs.entrySet()) {
            if (loc.getValue().isJsonObject()) {
               for (Entry<String, JsonElement> layer : loc.getValue().getAsJsonObject().entrySet()) {
                  if (layer.getValue().isJsonObject()) {
                     JsonObject widgets = layer.getValue().getAsJsonObject().getAsJsonObject("widgets");
                     if (widgets != null) {
                        for (String[] w : DUP_WIDGETS) {
                           if (Modules.loadedMod(w[0]) && widgets.remove(w[1]) != null) {
                              removed.add(loc.getKey() + "." + layer.getKey() + "." + w[1]);
                           }
                        }
                     }
                  }
               }
            }
         }

         if (Modules.loadedMod("skynet_dungeons")) {
            try {
               JsonObject pos = configs.getAsJsonObject("dungeon")
                  .getAsJsonObject("hud")
                  .getAsJsonObject("widgets")
                  .getAsJsonObject("dungeon_splits")
                  .getAsJsonObject("position");
               JsonObject pa = pos.getAsJsonObject("parent_anchor");
               if (pa != null && "LEFT".equals(pa.get("h").getAsString()) && "CENTER".equals(pa.get("v").getAsString())) {
                  JsonObject a = new JsonObject();
                  a.addProperty("v", "TOP");
                  a.addProperty("h", "RIGHT");
                  pos.add("parent_anchor", a);
                  pos.add("this_anchor", a.deepCopy());
                  pos.addProperty("relative_x", -5);
                  pos.addProperty("relative_y", 5);
                  removed.add("dungeon_splits → top right");
               }
            } catch (Exception var15) {
            }
         }

         if (removed.isEmpty()) {
            return;
         }

         Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root));
         wm.getMethod("loadConfig").invoke(null);
         LoggerFactory.getLogger("SkyNet Hollows").info("Removed Skyblocker HUD widgets that SkyNet already shows: {}", String.join(", ", removed));
      } catch (Throwable t) {
         LoggerFactory.getLogger("SkyNet Hollows").warn("Could not adjust Skyblocker HUD widgets", t);
      }
   }

   public static void tuneSkyblocker() {
      if (installed() && Config.D.skyblockerBridge && Config.D.hideSkyblockerDup) {
         removeDuplicateWidgets();
         if (cfgInit()) {
            try {
               Object current = cfgGet.invoke(null);
               List<String[]> todo = new ArrayList<>();

               for (String[] d : DUPLICATES) {
                  if (Modules.loadedMod(d[0]) && !isOff(current, d[1], d[2])) {
                     todo.add(d);
                  }
               }

               if (todo.isEmpty()) {
                  return;
               }

               Consumer<Object> off = cfg -> {
                  for (String[] dx : todo) {
                     setOff(cfg, dx[1], dx[2]);
                  }
               };
               cfgUpdate.invoke(null, off);
               LoggerFactory.getLogger("SkyNet Hollows")
                  .info(
                     "Turned off {} Skyblocker features that SkyNet already has: {}",
                     todo.size(),
                     todo.stream().map(dx -> dx[1]).collect(Collectors.joining(", "))
                  );
            } catch (Throwable t) {
               LoggerFactory.getLogger("SkyNet Hollows").warn("Could not adjust Skyblocker settings", t);
            }
         }
      }
   }

   private static void setWaypoints(boolean on) {
      if (cfgInit()) {
         try {
            Object wp = fWaypoints.get(fMining.get(cfgGet.invoke(null)));
            if (fEnabled.getBoolean(wp) != on) {
               fEnabled.setBoolean(wp, on);
            }
         } catch (Throwable var2) {
         }
      }
   }

   public static void tickStart() {
      if (installed() && Config.D.skyblockerBridge) {
         setWaypoints(true);
      }
   }

   public static void tickEnd() {
      if (installed() && Config.D.skyblockerBridge && Config.D.hideSkyblockerDup && Hollows.inHollows) {
         setWaypoints(false);
      }
   }

   public static void tick() {
      if (Config.D.skyblockerBridge && Hollows.inHollows && !Hollows.lobby.isEmpty() && init()) {
         if (!widgetsCheckedInHollows && Config.D.hideSkyblockerDup) {
            widgetsCheckedInHollows = true;
            removeDuplicateWidgets();
         }

         Map<?, ?> map;
         try {
            map = (Map<?, ?>)activeWaypoints.get(null);
         } catch (Throwable t) {
            return;
         }

         if (map != null) {
            int n = 0;

            Object[] values;
            try {
               values = map.values().toArray();
            } catch (Throwable t) {
               return;
            }

            for (Object wp : values) {
               try {
                  if (category.invoke(wp) instanceof Enum<?> e) {
                     SkyblockerBridge.Kind k = KINDS.get(e.name());
                     if (k != null) {
                        BlockPos p = (BlockPos)pos.get(wp);
                        if (p != null) {
                           n++;
                           apply(k, p.getX(), p.getY(), p.getZ());
                        }
                     }
                  }
               } catch (Throwable var11) {
               }
            }

            lastCount = n;
         }
      }
   }

   private static void apply(SkyblockerBridge.Kind k, int x, int y, int z) {
      if (x >= 202 && x <= 823 && z >= 202 && z <= 823) {
         WP have = Hollows.find(k.kind());
         if (have == null) {
            WP w = new WP(k.name(), k.kind(), Hollows.lobby, x, y, z, k.color(), true);
            w.prec = 2;
            w.from = "Skyblocker";
            Config.D.waypoints.add(w);
            Config.save();
            HollowsClient.msg(Theme.tr("§b✦ Wegpunkt gefunden: §f", "§b✦ Waypoint found: §f") + k.name() + " §8(" + x + " " + y + " " + z + ")");
         } else if (have.prec <= 2) {
            int moved = Math.abs(have.x - x) + Math.abs(have.y - y) + Math.abs(have.z - z);
            if (!"Skyblocker".equals(have.from) || moved >= 2) {
               boolean wasOurs = !"Skyblocker".equals(have.from);
               have.x = x;
               have.y = y;
               have.z = z;
               have.prec = 2;
               have.from = "Skyblocker";
               have.name = k.name();
               Config.save();
               if (wasOurs || moved >= 8) {
                  HollowsClient.msg(
                     Theme.tr("§b✦ Wegpunkt genauer: §f", "§b✦ Waypoint refined: §f") + k.name() + " §8(" + x + " " + y + " " + z + ")"
                  );
               }
            }
         }
      }
   }

   private record Kind(String kind, String name, int color) {
   }
}
