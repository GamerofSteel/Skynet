package net.skynet.hollows;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("skynet-hollows.json");
   public static Config.Data D = new Config.Data();

   private Config() {
   }

   public static void load() {
      try {
         if (Files.exists(FILE)) {
            Config.Data d = (Config.Data)GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), Config.Data.class);
            if (d != null) {
               D = d;
            }
         }

         if (D.waypoints == null) {
            D.waypoints = new ArrayList<>();
         }

         if (D.runs == null) {
            D.runs = new ArrayList<>();
         }

         if (D.sigIn == null) {
            D.sigIn = new HashMap<>();
         }

         if (D.sigBg == null) {
            D.sigBg = new HashMap<>();
         }

         if (D.commsPos == null) {
            D.commsPos = new net.skynet.common.HudBox.Pos();
         }

         if (D.npcSkins == null) {
            D.npcSkins = new HashMap<>();
         }

         if (D.markerRange < 1000) {
            D.markerRange = 1000;
         }

         if (D.hudScale < 1 || D.hudScale > 4) {
            D.hudScale = 2;
         }

         if (D.mapPx < 80 || D.mapPx > 400) {
            D.mapPx = 180;
         }

         if (D.spinSec < 3 || D.spinSec > 15) {
            D.spinSec = 7;
         }

         D.teaseChance = Math.max(0, Math.min(100, D.teaseChance));
         D.autoCloseSec = Math.max(0, Math.min(15, D.autoCloseSec));
         D.gambleMode = D.gambleMode == 1 ? 1 : 0;
         long lim = System.currentTimeMillis() - 172800000L;
         D.waypoints.removeIf(w -> w.at < lim);
         D.waypoints.removeIf(w -> w.prec == 3);
      } catch (Exception var2) {
         net.skynet.common.JsonFile.broken(FILE, var2);
      }
   }

   public static void save() {
      try {
         net.skynet.common.JsonFile.write(FILE, GSON.toJson(D));
      } catch (Exception var1) {
      }
   }

   public static long best() {
      return D.runs.stream().mapToLong(r -> r.ms).filter(v -> v > 0L).min().orElse(0L);
   }

   public static long avg() {
      return (long)D.runs.stream().mapToLong(r -> r.ms).filter(v -> v > 0L).average().orElse(0.0);
   }

   public static final class Data {
      public boolean minimap = true;
      public boolean markers = true;
      public boolean timer = true;
      public boolean spin = true;
      public boolean mapAlways = false;
      public boolean chatWaypoints = true;
      /** Wegpunkte anonym mit SkyNet-Spielern derselben Lobby teilen */
      public boolean lobbyShare = true;
      /** Wishing-Compass-Rechner */
      public boolean compass = true;
      public boolean skyblockerBridge = true;
      public boolean hideSkyblockerDup = true;
      public int mapSize = 1;
      public int mapPx = 180;
      public int mapCorner = 0;
      public int mapOpacity = 85;
      public boolean mapLabels = false;
      public boolean mapCoords = true;
      public boolean alwaysWaypoints = false;
      public boolean beams = true;
      public int hudScale = 2;
      public int markerRange = 1000;
      public int spinSec = 7;
      public int teases = 1;
      public int gambleMode = 0;
      public int teaseChance = 30;
      public int autoCloseSec = 6;
      public boolean approxRegions = false;
      public boolean metalDetector = true;
      public boolean divanGuide = true;
      public boolean divanFocus = true;
      public boolean muteSkyblockerChat = true;
      public boolean structureScan = true;
      /** Commissions-Fenster in den Hollows */
      public boolean commissions = true;
      /** auch in den Dwarven Mines und Glacite Tunnels */
      public boolean commissionsInDwarvenMines = false;
      /** HotM-XP pro Commission, aus dem Menü gelernt, 0 = unbekannt */
      public int commissionHotmXp = 0;
      public net.skynet.common.HudBox.Pos commsPos = new net.skynet.common.HudBox.Pos();
      public Map<String, Map<String, Integer>> sigIn = new HashMap<>();
      public Map<String, Integer> sigBg = new HashMap<>();
      public Map<String, String> npcSkins = new HashMap<>();
      public List<Config.WP> waypoints = new ArrayList<>();
      public List<Config.Run> runs = new ArrayList<>();
   }

   public static final class Run {
      public long ms;
      public long at;

      public Run() {
      }

      public Run(long ms, long at) {
         this.ms = ms;
         this.at = at;
      }
   }

   public static final class WP {
      public String name;
      public String kind;
      public String lobby;
      public int x;
      public int y;
      public int z;
      public int color;
      public boolean auto;
      public long at = System.currentTimeMillis();
      public String from = "";
      public transient boolean approx = false;
      public int prec = 1;

      public WP() {
      }

      public WP(String name, String kind, String lobby, int x, int y, int z, int color, boolean auto) {
         this.name = name;
         this.kind = kind;
         this.lobby = lobby;
         this.x = x;
         this.y = y;
         this.z = z;
         this.color = color;
         this.auto = auto;
      }
   }
}
