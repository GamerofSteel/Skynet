package net.skynet.dungeons;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("skynet-dungeons.json");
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
      } catch (Exception var1) {
         net.skynet.common.JsonFile.broken(FILE, var1);
      }

      if (D.essenceTex == null) {
         D.essenceTex = new ArrayList<>();
      }

      if (D.msg270 == null || D.msg270.isBlank()) {
         D.msg270 = (new Config.Data()).msg270;
      }

      if (D.msg300 == null || D.msg300.isBlank()) {
         D.msg300 = (new Config.Data()).msg300;
      }

      if (D.hudScale < 1 || D.hudScale > 4) {
         D.hudScale = 2;
      }

      if (D.mapPx < 72 || D.mapPx > 240) {
         D.mapPx = 120;
      }

      if (D.drops == null) {
         D.drops = new java.util.HashMap<>();
      }

      D.minRank = Math.max(1, Math.min(5, D.minRank));
      D.corner = Math.max(0, Math.min(3, D.corner));
      D.mapScale = clampScale(D.mapScale);
      D.scoreScale = clampScale(D.scoreScale);
      D.secScale = clampScale(D.secScale);
      D.secretRange = Math.max(10, Math.min(120, D.secretRange));
      D.starColor = Math.max(0, Math.min(5, D.starColor));
      if (D.version < 2) {
         D.witherDoorGlow = true;
         D.secretNav = true;
         D.mapHeads = true;
         if (D.mapPx < 150) {
            D.mapPx = 150;
         }

         D.version = 2;
         save();
      }

      if (D.version < 3) {
         D.essenceTex.clear();
         D.version = 3;
         save();
      }
   }

   static float clampScale(float v) {
      return !(v < 0.4F) && !(v > 3.0F) && !Float.isNaN(v) ? v : 1.0F;
   }

   public static void save() {
      try {
         net.skynet.common.JsonFile.write(FILE, GSON.toJson(D));
      } catch (Exception var1) {
      }
   }

   public static final class Data {
      public boolean secrets = true;
      public boolean showCollected = false;
      public boolean secretsNearbyRooms = false;
      public boolean allSkulls = false;
      public int secretRange = 40;
      public boolean secretBeam = true;
      public boolean secretTracer = true;
      public boolean bloodPath = true;
      public boolean hidePathWhenOpen = true;
      public boolean bloodDoorGlow = true;
      public boolean witherDoorGlow = true;
      public boolean secretNav = true;
      public boolean mapHeads = true;
      public boolean puzzles = true;
      public boolean terminals = true;
      public boolean chestProfit = true;
      public boolean gamble = true;
      public boolean gambleReveal = true;
      public boolean gambleSPlus = true;
      public int minRank = 2;
      public java.util.Map<String, java.util.Map<String, Integer>> drops = new java.util.HashMap<>();
      public List<String> essenceTex = new ArrayList<>();
      public int version = 0;
      public boolean minimap = true;
      public int mapPx = 150;
      public boolean score = true;
      public boolean alert270 = true;
      public boolean alert300 = true;
      public boolean partyChat = true;
      public String msg270 = "SkyNet » 270 Score erreicht! (S)";
      public String msg300 = "SkyNet » 300 Score erreicht! (S+)";
      public boolean paul = false;
      public boolean spiritPet = false;
      public int corner = 0;
      public int hudScale = 2;
      public float mapX = -1.0F;
      public float mapY = -1.0F;
      public float scoreX = -1.0F;
      public float scoreY = -1.0F;
      public float secX = -1.0F;
      public float secY = -1.0F;
      public float mapScale = 1.0F;
      public float scoreScale = 1.0F;
      public float secScale = 1.0F;
      public boolean onlyInParty = true;
      public boolean secretClicked = true;
      public boolean keyHighlight = true;
      public boolean maskTimers = true;
      /** F3: Leben der Guardians, Countdown für den Fire Freeze Staff */
      public boolean professor = true;
      public boolean bloodDoneAlert = true;
      public boolean secretBoxes = true;
      public boolean starredMobs = true;
      public int starColor = 0;
      public boolean starFill = true;
      public boolean terminalWaypoints = true;
      public boolean deviceSolver = true;
   }
}
