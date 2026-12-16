package net.skynet.slayer;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Weekly Slayer Contest: liest week.json / last.json aus dem Branch contest-data (geschrieben von der GitHub Action,
 * Quelle: Boss-Kills je Tier aus der Profil-API). Nur lesen, nichts senden. Punkte: Tier 1 = 1 … Tier 5 = 5 pro Boss.
 */
public final class Contest {
   public static final String BASE = "https://raw.githubusercontent.com/GamerofSteel/Skynet/contest-data/";
   /** API-Schlüssel je Slayer, gleiche Reihenfolge wie SlayerType */
   public static final String[] KEYS = {"zombie", "spider", "wolf", "enderman", "blaze", "vampire"};
   public static final SlayerType[] TYPES = {
      SlayerType.REVENANT, SlayerType.TARANTULA, SlayerType.SVEN, SlayerType.VOIDGLOOM, SlayerType.INFERNO, SlayerType.RIFTSTALKER
   };
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
   private static final long FRESH_MS = 120000L;

   public static volatile JsonObject week;
   public static volatile JsonObject last;
   public static volatile long loadedAt;
   public static volatile boolean loading;
   public static volatile String error = "";

   private Contest() {
   }

   public record Entry(String uuid, String name, int points, int[] perTier, boolean reset) {
   }

   /** Öffentlicher Briefkasten (ntfy.sh, ohne Konto): die GitHub Action liest Anmeldungen von hier. */
   public static final String INBOX = "https://ntfy.sh/skynet-slayer-contest-7f3a9c2e";

   /** Nach einem Slayer-Kill: Name + UUID melden, höchstens alle 20 h. Kein Chat, kein Befehl. */
   public static void register() {
      if (!Config.D.weeklyContest || System.currentTimeMillis() - Config.D.contestSentAt < 72000000L) {
         return;
      }
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      if (mc.getUser() == null || mc.getUser().getProfileId() == null) {
         return;
      }
      String body = mc.getUser().getProfileId().toString().replace("-", "") + " " + mc.getUser().getName();
      Config.D.contestSentAt = System.currentTimeMillis();
      Config.save();
      CompletableFuture.runAsync(() -> {
         try {
            HttpRequest rq = HttpRequest.newBuilder(URI.create(INBOX)).timeout(Duration.ofSeconds(15)).header("User-Agent", "SkyNet")
               .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HTTP.send(rq, HttpResponse.BodyHandlers.discarding());
         } catch (Exception e) {
            Config.D.contestSentAt = 0L; // beim nächsten Kill nochmal
         }
      });
   }

   /** Laden, wenn älter als 2 min (nur wenn das Fenster offen ist). */
   public static void refresh(boolean force) {
      if (loading || !force && System.currentTimeMillis() - loadedAt < FRESH_MS) {
         return;
      }
      loading = true;
      CompletableFuture.runAsync(() -> {
         try {
            JsonObject w = fetch("week.json");
            JsonObject l = fetch("last.json");
            week = w;
            last = l;
            error = w == null ? "no data yet" : "";
         } catch (Exception e) {
            error = String.valueOf(e.getMessage());
         } finally {
            loadedAt = System.currentTimeMillis();
            loading = false;
         }
      });
   }

   static JsonObject fetch(String file) throws Exception {
      HttpRequest rq = HttpRequest.newBuilder(URI.create(BASE + file + "?t=" + System.currentTimeMillis() / 60000L))
         .timeout(Duration.ofSeconds(15)).header("User-Agent", "SkyNet").GET().build();
      HttpResponse<String> r = HTTP.send(rq, HttpResponse.BodyHandlers.ofString());
      if (r.statusCode() == 404) {
         return null;
      }
      if (r.statusCode() != 200) {
         throw new IllegalStateException("HTTP " + r.statusCode());
      }
      return JsonParser.parseString(r.body()).getAsJsonObject();
   }

   static int[] tiers(JsonObject o, String key) {
      int[] out = new int[5];
      if (o != null && o.has(key) && o.get(key).isJsonArray()) {
         JsonArray a = o.getAsJsonArray(key);
         for (int i = 0; i < 5 && i < a.size(); i++) {
            out[i] = a.get(i).getAsInt();
         }
      }
      return out;
   }

   /** Punkte = Σ (Tier) × neue Kills; nie negativ. */
   public static int points(int[] base, int[] cur) {
      int p = 0;
      for (int t = 0; t < 5; t++) {
         p += (t + 1) * Math.max(0, cur[t] - base[t]);
      }
      return p;
   }

   /** Rangliste eines Slayers (absteigend nach Punkten, dann Name). */
   public static List<Entry> standings(JsonObject data, String key) {
      List<Entry> out = new ArrayList<>();
      if (data == null || !data.has("players")) {
         return out;
      }
      for (JsonElement e : data.getAsJsonArray("players")) {
         JsonObject p = e.getAsJsonObject();
         int[] b = tiers(p.getAsJsonObject("base"), key);
         int[] c = tiers(p.getAsJsonObject("cur"), key);
         int[] d = new int[5];
         for (int t = 0; t < 5; t++) {
            d[t] = Math.max(0, c[t] - b[t]);
         }
         out.add(new Entry(p.get("uuid").getAsString(), p.get("name").getAsString(), points(b, c), d, p.has("reset") && p.get("reset").getAsBoolean()));
      }
      out.sort((a, b) -> a.points() != b.points() ? Integer.compare(b.points(), a.points()) : a.name().compareToIgnoreCase(b.name()));
      return out;
   }

   public static long num(JsonObject o, String k) {
      return o != null && o.has(k) ? o.get(k).getAsLong() : 0L;
   }

   /** Restzeit bis Wochenende (Mo 00:00 UTC) als „3T 4h“. */
   public static String left(JsonObject data, long now) {
      long end = num(data, "start") + 7L * 86400000L;
      long ms = Math.max(0L, end - now);
      long h = ms / 3600000L;
      return h >= 24 ? h / 24 + "d " + h % 24 + "h" : h + "h " + ms / 60000L % 60 + "m";
   }
}
