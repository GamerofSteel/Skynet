package net.skynet.money;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/** config/skynet-money.json: Money-Methoden, aktive Methode, HUD-Position. */
public final class MoneyConfig {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   public static MoneyConfig.Data D = new MoneyConfig.Data();
   private static long lastSave = 0L;
   private static boolean dirty = false;

   private MoneyConfig() {
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("skynet-money.json");
   }

   public static void load() {
      try {
         Path f = file();
         if (Files.exists(f)) {
            MoneyConfig.Data d = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), MoneyConfig.Data.class);
            if (d != null) {
               D = d;
            }
         }
      } catch (Exception e) {
         // kaputte Datei: Standard behalten
      }
      if (D.methods == null) {
         D.methods = new ArrayList<>();
      }
      D.methods.removeIf(m -> m == null || m.name == null);
      for (MoneyConfig.Method m : D.methods) {
         if (m.items == null) {
            m.items = new ArrayList<>();
         }
         if (m.alerts == null) {
            m.alerts = new ArrayList<>();
         }
      }
      if (D.hudScale < 0.5F || D.hudScale > 3.0F) {
         D.hudScale = 1.0F;
      }
   }

   public static void save() {
      dirty = true;
      long now = System.currentTimeMillis();
      if (now - lastSave > 2000L) {
         flush();
      }
   }

   public static void flush() {
      if (!dirty) {
         return;
      }
      dirty = false;
      lastSave = System.currentTimeMillis();
      try {
         Path f = file();
         Files.createDirectories(f.getParent());
         Path tmp = f.resolveSibling("skynet-money.json.tmp");
         Files.writeString(tmp, GSON.toJson(D), StandardCharsets.UTF_8);
         Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
      } catch (Exception e) {
         try {
            Files.writeString(file(), GSON.toJson(D), StandardCharsets.UTF_8);
         } catch (Exception ignored) {
         }
      }
   }

   public static MoneyConfig.Method find(String name) {
      if (name == null) {
         return null;
      }
      for (MoneyConfig.Method m : D.methods) {
         if (m.name.equalsIgnoreCase(name)) {
            return m;
         }
      }
      return null;
   }

   public static final class Data {
      public List<MoneyConfig.Method> methods = new ArrayList<>();
      /** Name der aktiven Methode ("" = keine) */
      public String active = "";
      /** Methode automatisch starten, sobald ihre Items reinkommen */
      public boolean auto = true;
      public boolean hud = true;
      public float hudX = -1.0F;
      public float hudY = -1.0F;
      public float hudScale = 1.0F;
      /** Inventar-Aufsammeln mitzählen (zusätzlich zu den Sacks) */
      public boolean inventory = true;
   }

   public static final class Method {
      public String name = "";
      /** Muster: Teil des Item-Namens (z. B. „Gemstone“) oder exakt mit „=“ davor (z. B. „=Sand“). */
      public List<String> items = new ArrayList<>();
      /** Alerts: Schlüssel aus MoneyAlerts.CATALOG oder „text:<Chat-Text>“ */
      public List<String> alerts = new ArrayList<>();
      public long totalItems = 0L;
      public double totalCoins = 0.0;
      public long totalMs = 0L;
      public long sessions = 0L;

      public Method() {
      }

      public Method(String name, String... items) {
         this.name = name;
         this.items = new ArrayList<>(List.of(items));
      }
   }
}
