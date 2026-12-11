package net.skynet.hollows;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.skynet.Data;

public final class SkyItems {
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).followRedirects(Redirect.NORMAL).build();
   private static final Path CACHE = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("sb-items.json");
   private static final Map<String, String> NAME_TO_ID = new ConcurrentHashMap<>();
   private static final Map<String, String> ID_TO_NAME = new ConcurrentHashMap<>();
   private static final Map<String, String> TIER = new ConcurrentHashMap<>();
   private static final Map<String, Double> PRICE = new ConcurrentHashMap<>();
   private static volatile boolean loading = false;
   private static volatile long pricesAt = 0L;

   private SkyItems() {
   }

   private static String get(String url) throws Exception {
      HttpResponse<String> r = HTTP.send(
         HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "SkyNet-Hollows/3").timeout(Duration.ofSeconds(30L)).GET().build(),
         BodyHandlers.ofString()
      );
      if (r.statusCode() != 200) {
         throw new IllegalStateException("HTTP " + r.statusCode());
      } else {
         return r.body();
      }
   }

   public static void load() {
      if (!loading) {
         loading = true;
         CompletableFuture.runAsync(() -> {
            try {
               if (Files.exists(CACHE)) {
                  parse(Files.readString(CACHE, StandardCharsets.UTF_8));
               }
            } catch (Exception var7) {
            }

            try {
               String body = get("https://api.hypixel.net/v2/resources/skyblock/items");
               parse(body);
               Files.createDirectories(CACHE.getParent());
               Files.writeString(CACHE, body, StandardCharsets.UTF_8);
            } catch (Exception var5) {
            } finally {
               loading = false;
            }
         });
      }
   }

   private static void parse(String body) {
      JsonObject o = JsonParser.parseString(body).getAsJsonObject();

      for (JsonElement e : o.getAsJsonArray("items")) {
         JsonObject it = e.getAsJsonObject();
         if (it.has("id") && it.has("name")) {
            String id = it.get("id").getAsString();
            String name = Hollows.clean(it.get("name").getAsString());
            ID_TO_NAME.put(id, name);
            NAME_TO_ID.putIfAbsent(name.toLowerCase(Locale.ROOT), id);
            if (it.has("tier")) {
               TIER.put(id, it.get("tier").getAsString());
            }
         }
      }
   }

   public static String idOf(String name) {
      String n = Hollows.clean(name).trim().toLowerCase(Locale.ROOT);
      String id = NucleusLoot.nameAlias(n);
      if (id != null) {
         return id;
      }

      id = NAME_TO_ID.get(n);
      return id != null ? id : NucleusLoot.guessId(n);
   }

   public static String nameOf(String id) {
      String n = ID_TO_NAME.get(id);
      return n != null ? n : NucleusLoot.prettyName(id);
   }

   public static String tier(String id) {
      String t = TIER.get(id);
      return t != null ? t : NucleusLoot.fallbackTier(id);
   }

   public static int rarityColor(String id) {
      return switch (tier(id)) {
         case "UNCOMMON" -> -11141291;
         case "RARE" -> -11184641;
         case "EPIC" -> -5635926;
         case "LEGENDARY" -> -22016;
         case "MYTHIC" -> -43521;
         case "DIVINE" -> -11141121;
         case "SPECIAL", "VERY_SPECIAL", "SUPREME" -> -43691;
         default -> -1;
      };
   }

   public static int rarityRank(String id) {
      return switch (tier(id)) {
         case "UNCOMMON" -> 1;
         case "RARE" -> 2;
         case "EPIC" -> 3;
         case "LEGENDARY" -> 4;
         case "MYTHIC", "DIVINE", "SPECIAL", "VERY_SPECIAL", "SUPREME" -> 5;
         default -> 0;
      };
   }

   public static CompletableFuture<Void> loadPrices() {
      if (System.currentTimeMillis() - pricesAt < 600000L && !PRICE.isEmpty()) {
         return CompletableFuture.completedFuture(null);
      } else if (!Data.bazaar.isEmpty()) {
         Data.bazaar.forEach((k, b) -> {
            if (b.buy() > 0.0) {
               PRICE.put(k, b.buy());
            }
         });
         Data.lbin.forEach(PRICE::putIfAbsent);
         pricesAt = System.currentTimeMillis();
         return CompletableFuture.completedFuture(null);
      } else {
         return CompletableFuture.runAsync(() -> {
            try {
               JsonObject p = JsonParser.parseString(get("https://api.hypixel.net/v2/skyblock/bazaar")).getAsJsonObject().getAsJsonObject("products");

               for (Entry<String, JsonElement> e : p.entrySet()) {
                  JsonObject q = e.getValue().getAsJsonObject().getAsJsonObject("quick_status");
                  if (q != null && q.has("buyPrice")) {
                     PRICE.put(e.getKey(), q.get("buyPrice").getAsDouble());
                  }
               }
            } catch (Exception var5) {
            }

            try {
               JsonObject l = JsonParser.parseString(get("https://moulberry.codes/lowestbin.json")).getAsJsonObject();

               for (Entry<String, JsonElement> e : l.entrySet()) {
                  PRICE.putIfAbsent(e.getKey(), e.getValue().getAsDouble());
               }
            } catch (Exception var4) {
            }

            pricesAt = System.currentTimeMillis();
         });
      }
   }

   public static double price(String id) {
      Double v = PRICE.get(id);
      return v == null ? -1.0 : v;
   }
}
