package net.skynet.common;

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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.loader.api.FabricLoader;

public final class ItemData {
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).followRedirects(Redirect.NORMAL).build();
   private static final Path CACHE = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("sb-items.json");
   private static final Map<String, String> NAME_TO_ID = new ConcurrentHashMap<>();
   private static final Map<String, String> ID_TO_NAME = new ConcurrentHashMap<>();
   private static final Map<String, String> TIER = new ConcurrentHashMap<>();
   private static final Map<String, String> LOOKUP = new ConcurrentHashMap<>();
   private static final Map<String, ItemData.Raw> RAW = new ConcurrentHashMap<>();
   private static final List<Runnable> ON_LOAD = new CopyOnWriteArrayList<>();
   private static volatile boolean loading = false;
   private static volatile boolean started = false;

   private ItemData() {
   }

   /** Anzahl Item-IDs, die passen (0 = Liste noch nicht geladen). */
   public static int count(java.util.function.Predicate<String> p) {
      return (int)ID_TO_NAME.keySet().stream().filter(p).count();
   }

   public static void onLoad(Runnable r) {
      ON_LOAD.add(r);
   }

   public static void load() {
      if (!loading && !started) {
         loading = true;
         started = true;
         CompletableFuture.runAsync(
            () -> {
               try {
                  if (Files.exists(CACHE)) {
                     parse(Files.readString(CACHE, StandardCharsets.UTF_8));
                  }
               } catch (Exception var5) {
               }

               try {
                  HttpResponse<String> r = HTTP.send(
                     HttpRequest.newBuilder(URI.create("https://api.hypixel.net/v2/resources/skyblock/items"))
                        .header("User-Agent", "SkyNet/1")
                        .timeout(Duration.ofSeconds(30L))
                        .GET()
                        .build(),
                     BodyHandlers.ofString()
                  );
                  if (r.statusCode() == 200) {
                     parse(r.body());
                     Files.createDirectories(CACHE.getParent());
                     Files.writeString(CACHE, r.body(), StandardCharsets.UTF_8);
                  } else {
                     started = false;
                  }
               } catch (Exception e) {
                  started = !RAW.isEmpty();
               } finally {
                  loading = false;
               }
            }
         );
      }
   }

   static String clean(String s) {
      return Theme.clean(s);
   }

   private static void parse(String body) {
      JsonObject o = JsonParser.parseString(body).getAsJsonObject();

      for (JsonElement e : o.getAsJsonArray("items")) {
         JsonObject it = e.getAsJsonObject();
         if (it.has("id") && it.has("name")) {
            String id = it.get("id").getAsString();
            String name = clean(it.get("name").getAsString());
            ID_TO_NAME.put(id, name);
            NAME_TO_ID.putIfAbsent(name.toLowerCase(Locale.ROOT), id);
            if (it.has("tier")) {
               TIER.put(id, it.get("tier").getAsString());
            }

            try {
               String mat = it.has("material") ? it.get("material").getAsString() : "";
               int dur = it.has("durability") ? it.get("durability").getAsInt() : 0;
               String skin = "";
               if (it.has("skin")) {
                  JsonElement s = it.get("skin");
                  skin = s.isJsonObject() ? (s.getAsJsonObject().has("value") ? s.getAsJsonObject().get("value").getAsString() : "") : s.getAsString();
               }

               String model = it.has("item_model") ? it.get("item_model").getAsString() : "";
               boolean glow = it.has("glowing") && it.get("glowing").getAsBoolean();
               int color = -1;
               if (it.has("color")) {
                  String[] c = it.get("color").getAsString().split(",");
                  if (c.length == 3) {
                     color = Integer.parseInt(c[0].trim()) << 16 | Integer.parseInt(c[1].trim()) << 8 | Integer.parseInt(c[2].trim());
                  }
               }

               RAW.put(id, new ItemData.Raw(mat, dur, skin, model, glow, color));
            } catch (Exception var15) {
            }
         }
      }

      LOOKUP.clear();

      for (Runnable r : ON_LOAD) {
         try {
            r.run();
         } catch (Exception var14) {
         }
      }
   }

   public static ItemData.Raw raw(String id) {
      return id == null ? null : RAW.get(id);
   }

   public static boolean loaded() {
      return !RAW.isEmpty();
   }

   /** Item-Namen (ohne Farbcodes), die q enthalten – kürzeste/Treffer am Anfang zuerst. */
   public static java.util.List<String> searchNames(String q, int max) {
      String n = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
      java.util.List<String> out = new java.util.ArrayList<>();
      if (n.length() < 2) {
         return out;
      }
      for (String v : ID_TO_NAME.values()) {
         String c = net.skynet.common.Theme.strip(v).trim();
         if (c.toLowerCase(Locale.ROOT).contains(n) && !out.contains(c)) {
            out.add(c);
         }
      }
      out.sort(java.util.Comparator.<String>comparingInt(x -> x.toLowerCase(Locale.ROOT).startsWith(n) ? 0 : 1).thenComparingInt(String::length).thenComparing(x -> x));
      return out.size() > max ? new java.util.ArrayList<>(out.subList(0, max)) : out;
   }

   /** Alle bekannten Items: ID → Name (leer, solange die Liste lädt). */
   public static Map<String, String> names() {
      return java.util.Collections.unmodifiableMap(ID_TO_NAME);
   }

   public static String name(String id) {
      return id == null ? null : ID_TO_NAME.get(id);
   }

   public static String idOf(String name, Map<String, Look> looks) {
      String n = clean(name).toLowerCase(Locale.ROOT);
      if (n.isEmpty()) {
         return "";
      }

      Look lk = looks == null ? null : looks.get(n);
      if (lk != null && lk.sbId != null && !lk.sbId.isEmpty()) {
         return lk.sbId;
      }

      String c = LOOKUP.get(n);
      if (c != null) {
         return c;
      }

      String id = NAME_TO_ID.get(n);
      if (id == null) {
         id = NAME_TO_ID.get(n + " i");
      }

      if (id == null) {
         for (Entry<String, String> e : NAME_TO_ID.entrySet()) {
            if (e.getKey().startsWith(n + " ")) {
               id = e.getValue();
               break;
            }
         }
      }

      if (id == null) {
         String guess = n.toUpperCase(Locale.ROOT).replace("'", "").replaceAll("[^A-Z0-9]+", "_").replaceAll("^_|_$", "");
         if (!NAME_TO_ID.isEmpty()) {
            LOOKUP.put(n, guess);
         }

         return guess;
      } else {
         LOOKUP.put(n, id);
         return id;
      }
   }

   public static String tier(String id) {
      return id == null ? "" : TIER.getOrDefault(id, "");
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

   public static String rankName(int rank) {
      if (rank >= 5) {
         return "GOLDEN DROP";
      }

      return switch (rank) {
         case 1 -> "RARE DROP";
         case 2 -> "VERY RARE DROP";
         case 3 -> "CRAZY RARE DROP";
         case 4 -> "PRAY TO RNGESUS";
         default -> "DROP";
      };
   }

   public record Raw(String material, int durability, String skin, String model, boolean glowing, int color) {
   }
}
