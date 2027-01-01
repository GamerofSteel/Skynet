package net.skynet;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

public final class Modules {
   public static final String[][] ALL = new String[][]{
      {"dungeons", "SkyNet Dungeons", "Secret-Wege, alle Solver, Score, Karte", "Secret routes, all solvers, score, map", "/skynetd · J"},
      {"hollows", "SkyNet Crystal Hollows", "Nucleus-Runs, Karte, Waypoints", "Nucleus runs, map, waypoints", "/skynetch · K"},
      {"slayer", "SkyNet Slayer", "Boss-Markierung, HUD, RNG-Drops", "Boss highlight, HUD, RNG drops", "/skynets · N"},
      {"diana", "SkyNet Diana", "Burrows, Mythos-Mobs, Drops", "Burrows, mythological mobs, drops", "/skynetdi"},
      {"money", "SkyNet Money", "Money-Methoden: Collection/h, Coins/h je Methode", "Money methods: collection/h, coins/h per method", "/skynetmm · M"},
      {"mining", "SkyNet Mining", "Gemstones/h, Powder/h, Corpse-Profit", "Gemstones/h, powder/h, corpse profit", "/skynetmi"},
      {"farming", "SkyNet Farming", "Crops/h, Coins/h, Pest-Strahlen", "Crops/h, coins/h, pest beams", "/skynetfa"},
      {"fishing", "SkyNet Fishing", "Sea Creatures, Since-Zähler, Slot-Animation", "Sea creatures, catches since, slot animation", "/skynetfi"},
      {"foraging", "SkyNet Foraging", "Sweep-Vorschau, bester Block, Baumsolver", "Sweep preview, best block, tree solver", "/skynetfo"},
      {"experiments", "SkyNet Experiments", "Solver: Chronomatron, Ultrasequencer, Superpairs", "Solvers: Chronomatron, Ultrasequencer, Superpairs", "/skynetex"},
      {"accessories", "SkyNet Accessories", "Fehlende Accessoires, Upgrades, Preis pro MP", "Missing accessories, upgrades, price per MP", "/skynetac"},
      {"hunting", "SkyNet Hunting", "Attribute und Shards: günstigste nächste Stufe", "Attributes and shards: cheapest next level", "/skynethu"},
      {"crimson", "SkyNet Crimson Isle", "Kuudra-Zeiten, Truhen-Gewinn, Dojo, Trophy Fish", "Kuudra splits, chest profit, dojo, trophy fish", "/skynetci"},
      {"hoppity", "SkyNet Hoppity & Rift", "Schoko-Eier, Chocolate Factory, Rift-Zeit", "Chocolate eggs, factory, rift time", ""},
      {"bazaar", "SkyNet Bazaar", "Eigene Orders, Unterbieten-Alarm, Top-Flips", "Your orders, undercut alert, top flips", "/skynetbz"},
      {"music", "SkyNet Music", "Spotify & SoundCloud im Spiel", "Spotify & SoundCloud in game", "/skynetm · U"}
   };
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Map<String, Boolean> WANTED = new LinkedHashMap<>();
   private static final Map<String, Boolean> AT_START = new LinkedHashMap<>();
   private static boolean loaded = false;

   private Modules() {
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("skynet-modules.json");
   }

   private static synchronized void load() {
      if (!loaded) {
         loaded = true;

         for (String[] m : ALL) {
            WANTED.put(m[0], true);
         }

         try {
            Path f = file();
            if (Files.exists(f)) {
               JsonObject o = (JsonObject)GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), JsonObject.class);
               if (o != null) {
                  for (String[] m : ALL) {
                     if (o.has(m[0]) && o.get(m[0]).isJsonPrimitive()) {
                        WANTED.put(m[0], o.get(m[0]).getAsBoolean());
                     }
                  }
               }
            }
         } catch (Exception e) {
            LoggerFactory.getLogger("SkyNet").warn("Could not read skynet-modules.json, all parts stay on", e);
         }

         AT_START.putAll(WANTED);
      }
   }

   public static boolean on(String id) {
      load();
      return AT_START.getOrDefault(id, true);
   }

   public static boolean loadedMod(String modId) {
      if (modId == null) {
         return false;
      } else if (modId.equals("skynet") || modId.equals("skynet_financials")) {
         return true;
      } else {
         return modId.startsWith("skynet_") ? on(modId.substring(7)) : FabricLoader.getInstance().isModLoaded(modId);
      }
   }

   public static boolean wanted(String id) {
      load();
      return WANTED.getOrDefault(id, true);
   }

   public static synchronized void set(String id, boolean on) {
      load();
      WANTED.put(id, on);

      try {
         JsonObject o = new JsonObject();

         for (Entry<String, Boolean> e : WANTED.entrySet()) {
            o.addProperty(e.getKey(), e.getValue());
         }

         net.skynet.common.JsonFile.later(file(), GSON.toJson(o));
      } catch (Exception e) {
         LoggerFactory.getLogger("SkyNet").warn("Could not save skynet-modules.json", e);
      }
   }

   public static boolean restartNeeded() {
      load();

      for (String[] m : ALL) {
         if (wanted(m[0]) != on(m[0])) {
            return true;
         }
      }

      return false;
   }

   public static String version() {
      return FabricLoader.getInstance().getModContainer("skynet").map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
   }
}
