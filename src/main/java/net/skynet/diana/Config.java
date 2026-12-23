package net.skynet.diana;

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
import net.skynet.common.Look;

public final class Config {
   // kompakt: der Drop-Verlauf macht die Datei groß, sie wird während der Jagd laufend gespeichert
   private static final Gson GSON = new GsonBuilder().create();
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("skynet-diana.json");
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

      if (D.drops == null) {
         D.drops = new ArrayList<>();
      }

      if (D.kills == null) {
         D.kills = new HashMap<>();
      }

      if (D.looks == null) {
         D.looks = new HashMap<>();
      }

      if (D.cfgVersion < 21) {
         D.showSubGuesses = false;
         D.keepOldGuesses = false;
         D.cfgVersion = 21;
      }

      if (D.warpOff == null) {
         D.warpOff = new ArrayList<>();
      }

      if (D.since == null) {
         D.since = new HashMap<>();
      }

      if (D.lastSince == null) {
         D.lastSince = new HashMap<>();
      }

      D.guessMinutes = Math.max(1, Math.min(60, D.guessMinutes == 0 ? 30 : D.guessMinutes));
      D.maxGuesses = Math.max(1, Math.min(30, D.maxGuesses == 0 ? 12 : D.maxGuesses));
      D.subGuesses = Math.max(0, Math.min(6, D.subGuesses));
      D.warpMinSave = Math.max(0, Math.min(200, D.warpMinSave));
      D.shareSec = Math.max(15, Math.min(300, D.shareSec == 0 ? 75 : D.shareSec));
      D.beamFrom = Math.max(0, Math.min(100, D.beamFrom));
      D.minRank = Math.max(1, Math.min(5, D.minRank));
      D.spinSec = Math.max(3, Math.min(15, D.spinSec));
      D.teaseChance = Math.max(0, Math.min(100, D.teaseChance));
      D.autoCloseSec = Math.max(0, Math.min(15, D.autoCloseSec));
      D.hudCorner = Math.max(0, Math.min(3, D.hudCorner));
      D.gambleMode = Math.max(0, Math.min(3, D.gambleMode));
      D.treasureMinRank = Math.max(1, Math.min(5, D.treasureMinRank));
      if (D.hudScale < 1 || D.hudScale > 4) {
         D.hudScale = 2;
      }

      while (D.drops.size() > 5000) {
         D.drops.remove(D.drops.size() - 1);
      }
   }

   public static void save() {
      net.skynet.common.JsonFile.soon(FILE, () -> GSON.toJson(D));
   }

   /** Ohne die 3 s Sammelzeit, z. B. nach einem Drop. */
   static void saveNow() {
      save();
      net.skynet.common.JsonFile.now(FILE);
   }

   public static final class Data {
      public boolean enabled = true;
      public boolean disableOthers = true;
      public boolean compass = true;
      public boolean showEcho = true;
      public float hudX = -1.0F;
      public float hudY = -1.0F;
      public boolean guide = true;
      public boolean beam = true;
      public boolean tracer = true;
      public boolean markMobs = true;
      public boolean rareAlert = true;
      public boolean hud = true;
      public int hudCorner = 1;
      public int hudScale = 2;
      public boolean spin = true;
      public boolean hideChatOnSpin = true;
      public boolean spinTreasure = true;
      public int gambleMode = 0;
      public int treasureMinRank = 2;
      public boolean sphinxSolver = true;
      public int minRank = 3;
      public int spinSec = 7;
      public int teaseChance = 30;
      public int autoCloseSec = 6;
      public List<Config.Drop> drops = new ArrayList<>();
      public Map<String, Integer> kills = new HashMap<>();
      public int burrows;
      public int chains;
      public Map<String, Look> looks = new HashMap<>();
      public boolean onlyHub = true;
      public int guessMinutes = 30;
      public int maxGuesses = 12;
      public int subGuesses = 3;
      public boolean showSubGuesses = true;
      public boolean keepOldGuesses = false;
      public int cfgVersion = 0;
      public boolean showDistance = true;
      public int beamFrom = 10;
      public boolean focusRare = true;
      public boolean warpHelper = true;
      public int warpMinSave = 10;
      public List<String> warpOff = new ArrayList<>();
      public boolean shareReceive = true;
      public boolean shareOnlyRare = false;
      public boolean autoShare = false;
      /** Eigene Drops in den Party-Chat; Mitspieler mit SkyNet sehen denselben Spin */
      public boolean partyDrops = false;
      public int shareSec = 75;
      public boolean petWarn = true;
      public boolean hudTarget = true;
      public boolean hudWarp = true;
      public boolean hudSession = true;
      public boolean hudSince = true;
      public boolean hudDrops = true;
      public long coins;
      public Map<String, Integer> since = new HashMap<>();
      public Map<String, Integer> lastSince = new HashMap<>();
   }

   public static final class Drop {
      public String name = "";
      public String id = "";
      public String mob = "";
      public int rank;
      public long at;
      public boolean manual;

      public Drop() {
      }

      public Drop(String name, String id, String mob, int rank) {
         this.name = name;
         this.id = id;
         this.mob = mob;
         this.rank = rank;
         this.at = System.currentTimeMillis();
      }
   }
}
