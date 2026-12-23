package net.skynet.music;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("skynet-music.json");
   public static Config.Data D = new Config.Data();

   private Config() {
   }

   public static synchronized void load() {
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

      D.volume = Math.max(0, Math.min(100, D.volume));
      D.hudCorner = Math.max(0, Math.min(3, D.hudCorner));
      D.bass = Math.max(0, Math.min(4, D.bass));
      D.treble = Math.max(-2, Math.min(2, D.treble));
      if (D.volStep != 2 && D.volStep != 5 && D.volStep != 10) {
         D.volStep = 5;
      }

      D.speed = Math.max(50, Math.min(150, D.speed == 0 ? 100 : D.speed));
      if (D.spinSongs == null) {
         D.spinSongs = new HashMap<>();
      }

      D.spinSongs.values().removeIf(s -> s == null || s.id == null);
      if (D.hudSize < 50 || D.hudSize > 200) {
         D.hudSize = 100;
      }

      D.source = D.source == 1 ? 1 : 0;
      if (D.spClientId == null) {
         D.spClientId = "";
      }

      if (D.scClientId == null) {
         D.scClientId = "";
      }

      if (D.scSecret == null) {
         D.scSecret = "";
      }

      if (D.outDevice == null) {
         D.outDevice = "";
      }
   }

   public static synchronized void save() {
      net.skynet.common.JsonFile.soon(FILE, () -> {
         synchronized (Config.class) {
            return GSON.toJson(D);
         }
      });
   }

   public static final class Data {
      public int source = 0;
      public String spClientId = "";
      public String spAccess = "";
      public String spRefresh = "";
      public long spExpires = 0L;
      public String spUser = "";
      public String scClientId = "";
      public String scSecret = "";
      public String scAccess = "";
      public String scRefresh = "";
      public long scExpires = 0L;
      public String scUser = "";
      public int volume = 70;
      public boolean followMcMusic = false;
      public boolean muteMcMusic = true;
      public boolean skipPreviews = true;
      public boolean muteAllMc = false;
      public int bass = 0;
      public int treble = 0;
      public int volStep = 5;
      public int speed = 100;
      public Map<String, Config.SpinSong> spinSongs = new HashMap<>();
      public String outDevice = "";
      public boolean hud = true;
      public int hudCorner = 0;
      public boolean hudCover = true;
      public int hudSize = 100;
      public boolean announce = false;
   }

   public static final class SpinSong {
      public int source;
      public String id;
      public String title = "";
      public long startMs;
      public long durationMs;
   }
}
