package net.skynet.common;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Eigener Zugriff aufs öffentliche NEU-Item-Repo (nur Kopf-Skins), Ersatz für Skyblockers ItemRepository.
 * Greift nur, wenn Skyblocker fehlt (26.4). Ergebnisse werden in config/skynet-neu-skins.json gemerkt,
 * damit Köpfe ab dem zweiten Start sofort da sind.
 */
final class NeuRepo {
   private static final String BASE = "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/items/";
   static final Pattern SKIN = Pattern.compile("Value:\\\\?\"([A-Za-z0-9+/=]{40,})\\\\?\"");
   /** ID → Skin (Base64); "" = kein Kopf oder ID gibt es nicht. */
   private static final Map<String, String> SKINS = new ConcurrentHashMap<>();
   private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
   private static volatile boolean loaded;
   private static volatile long dirtyAt;
   private static HttpClient http;

   private NeuRepo() {
   }

   /** Skin (Base64), "" = keiner, null = unbekannt (Abruf läuft dann im Hintergrund, done wird danach auf dem Client-Thread gerufen). */
   static String skin(String id, Consumer<String> done) {
      load();
      String s = SKINS.get(id);
      if (s == null) {
         fetch(id, done);
      }
      return s;
   }

   static boolean pending(String id) {
      return PENDING.contains(id);
   }

   private static void fetch(String id, Consumer<String> done) {
      if (!PENDING.add(id)) {
         return;
      }
      try {
         if (http == null) {
            http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NORMAL).build();
         }
         String file = URLEncoder.encode(id, StandardCharsets.UTF_8).replace("+", "%20");
         HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + file + ".json"))
            .timeout(Duration.ofSeconds(10))
            .header("User-Agent", "SkyNet")
            .GET()
            .build();
         http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).whenComplete((res, err) -> {
            // Netzfehler: nicht merken (nächster Versuch nach Ablauf von MISS); 200/404: Ergebnis merken
            boolean known = err == null && res != null && (res.statusCode() == 200 || res.statusCode() == 404);
            if (known) {
               SKINS.put(id, res.statusCode() == 200 ? skinOf(res.body()) : "");
               dirtyAt = System.currentTimeMillis();
            }
            finish(id, done);
         });
      } catch (Throwable t) {
         finish(id, done);
      }
   }

   private static void finish(String id, Consumer<String> done) {
      try {
         Minecraft.getInstance().execute(() -> {
            PENDING.remove(id);
            if (done != null) {
               done.accept(id);
            }
            save();
         });
      } catch (Throwable t) {
         PENDING.remove(id);
      }
   }

   /** Kopf-Skin (Base64) aus einer NEU-Item-JSON; "" wenn keiner drin ist. */
   static String skinOf(String json) {
      if (json == null) {
         return "";
      }
      Matcher m = SKIN.matcher(json);
      return m.find() ? m.group(1) : "";
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("skynet-neu-skins.json");
   }

   private static void load() {
      if (loaded) {
         return;
      }
      loaded = true;
      try {
         Path f = file();
         if (Files.exists(f)) {
            Map<String, String> m = new Gson().fromJson(Files.readString(f), new TypeToken<Map<String, String>>() {}.getType());
            if (m != null) {
               m.forEach((k, v) -> {
                  if (k != null && v != null) {
                     SKINS.putIfAbsent(k, v);
                  }
               });
            }
         }
      } catch (Throwable ignored) {
      }
   }

   /** Schreibt nur, wenn sich etwas geändert hat und kein Abruf mehr läuft (ein Schreibvorgang pro Abruf-Welle). */
   private static void save() {
      long d = dirtyAt;
      if (d == 0L || !PENDING.isEmpty()) {
         return;
      }
      dirtyAt = 0L;
      try {
         String json = new Gson().toJson(new TreeMap<>(SKINS));
         Path f = file();
         Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
         Files.writeString(tmp, json);
         Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      } catch (Throwable ignored) {
         dirtyAt = d;
      }
   }
}
