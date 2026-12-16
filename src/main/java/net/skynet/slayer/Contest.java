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
      String uuid = norm(mc.getUser().getProfileId().toString());
      String name = mc.getUser().getName();
      Config.D.contestSentAt = System.currentTimeMillis();
      Config.save();
      CompletableFuture.runAsync(() -> {
         try {
            // Startstand mitschicken: so zählt alles ab jetzt, auch wenn die Action erst später läuft
            String snap = "";
            try {
               String url = "https://sky.coflnet.com/api/profile/" + uuid + "/auto?maxAge="
                  + java.time.format.DateTimeFormatter.ISO_INSTANT.format(java.time.Instant.now().minusSeconds(60L).truncatedTo(java.time.temporal.ChronoUnit.SECONDS));
               HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("User-Agent", "SkyNet").GET().build(),
                  HttpResponse.BodyHandlers.ofString());
               if (r.statusCode() == 200) {
                  snap = encode(bosses(JsonParser.parseString(r.body()).getAsJsonObject()));
               }
            } catch (Exception ignored) {
            }
            String body = uuid + " " + name + (snap.isEmpty() ? "" : " " + snap);
            HttpRequest rq = HttpRequest.newBuilder(URI.create(INBOX)).timeout(Duration.ofSeconds(15)).header("User-Agent", "SkyNet")
               .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HTTP.send(rq, HttpResponse.BodyHandlers.discarding());
            loadedAt = 0L; // Fenster offen: gleich neu laden, damit man sich selbst sofort sieht
         } catch (Exception e) {
            Config.D.contestSentAt = 0L; // beim nächsten Kill nochmal
         }
      });
   }

   /** slayer.slayer_bosses aus einer Profil-Antwort oder null. */
   static JsonObject bosses(JsonObject m) {
      JsonObject sl = m != null && m.has("slayer") && m.get("slayer").isJsonObject() ? m.getAsJsonObject("slayer") : null;
      return sl != null && sl.has("slayer_bosses") && sl.get("slayer_bosses").isJsonObject() ? sl.getAsJsonObject("slayer_bosses") : null;
   }

   static int[] bossTiers(JsonObject sb, String key) {
      int[] out = new int[5];
      JsonObject b = sb != null && sb.has(key) && sb.get(key).isJsonObject() ? sb.getAsJsonObject(key) : null;
      for (int t = 0; t < 5 && b != null; t++) {
         String k = "boss_kills_tier_" + t;
         out[t] = b.has(k) ? b.get(k).getAsInt() : 0;
      }
      return out;
   }

   /** „z0,z1,z2,z3,z4;s0,…“ in KEYS-Reihenfolge. */
   static String encode(JsonObject sb) {
      if (sb == null) {
         return "";
      }
      StringBuilder s = new StringBuilder();
      for (int i = 0; i < KEYS.length; i++) {
         int[] t = bossTiers(sb, KEYS[i]);
         s.append(i > 0 ? ";" : "").append(t[0]).append(',').append(t[1]).append(',').append(t[2]).append(',').append(t[3]).append(',').append(t[4]);
      }
      return s.toString();
   }

   /** Gegenstück zu encode: [Slayer][Tier] oder null. */
   static int[][] decode(String s) {
      try {
         String[] sl = s.split(";");
         if (sl.length != KEYS.length) {
            return null;
         }
         int[][] out = new int[KEYS.length][5];
         for (int i = 0; i < sl.length; i++) {
            String[] t = sl[i].split(",");
            for (int k = 0; k < 5; k++) {
               out[i][k] = Integer.parseInt(t[k].trim());
            }
         }
         return out;
      } catch (Exception e) {
         return null;
      }
   }

   /** Anmeldung aus dem Briefkasten: noch nicht von der Action verarbeitet. */
   public record Signup(String uuid, String name, int[][] snap, long at) {
   }

   public static volatile List<Signup> signups = List.of();

   /** Anmeldungen der letzten 12 h direkt aus dem Briefkasten (neue Spieler erscheinen sofort). */
   static List<Signup> readInbox() {
      List<Signup> out = new ArrayList<>();
      try {
         HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(INBOX + "/json?poll=1&since=12h")).timeout(Duration.ofSeconds(15))
            .header("User-Agent", "SkyNet").GET().build(), HttpResponse.BodyHandlers.ofString());
         if (r.statusCode() != 200) {
            return signups;
         }
         for (String line : r.body().split("\n")) {
            Signup s = parseSignup(line);
            if (s != null) {
               out.removeIf(o -> o.uuid().equals(s.uuid()));
               out.add(s);
            }
         }
      } catch (Exception e) {
         return signups;
      }
      return out;
   }

   static Signup parseSignup(String line) {
      try {
         JsonObject ev = JsonParser.parseString(line).getAsJsonObject();
         if (!"message".equals(ev.get("event").getAsString())) {
            return null;
         }
         String[] p = ev.get("message").getAsString().trim().split("\\s+");
         if (p.length < 2 || !p[0].matches("[0-9a-f]{32}") || !p[1].matches("[A-Za-z0-9_]{2,16}")) {
            return null;
         }
         return new Signup(p[0], p[1], p.length >= 3 ? decode(p[2]) : null, ev.get("time").getAsLong() * 1000L);
      } catch (Exception e) {
         return null;
      }
   }

   /** Plausibel: höchstens 1 Boss pro 15 s seit dem Zeitpunkt t (+2 Puffer). Zu kleiner Startwert wird angehoben. */
   static int[] clampBase(int[] base, int[] cur, long sinceMs) {
      long lim = Math.max(0L, sinceMs) / 15000L + 2L;
      int[] b = base.clone();
      for (int t = 0; t < 5; t++) {
         if (cur[t] - b[t] > lim) {
            b[t] = (int)(cur[t] - lim);
         }
      }
      return b;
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
            // letzte Woche ändert sich kaum: höchstens alle 30 min (schont das GitHub-Limit von 60 Abrufen/h)
            if (last == null || System.currentTimeMillis() - lastAt > 1800000L) {
               last = fetch("last.json");
               lastAt = System.currentTimeMillis();
            }
            week = w;
            signups = readInbox();
            error = w == null ? "no data yet" : "";
         } catch (Exception e) {
            error = String.valueOf(e.getMessage());
         } finally {
            loadedAt = System.currentTimeMillis();
            loading = false;
         }
      });
   }

   private static volatile long lastAt;

   /** Erst über die GitHub-API (frisch), bei Limit/Fehler über raw.githubusercontent (bis ~5 min Cache). */
   static JsonObject fetch(String file) throws Exception {
      try {
         HttpRequest api = HttpRequest.newBuilder(URI.create("https://api.github.com/repos/GamerofSteel/Skynet/contents/" + file + "?ref=contest-data"))
            .timeout(Duration.ofSeconds(15)).header("User-Agent", "SkyNet").header("Accept", "application/vnd.github.raw").GET().build();
         HttpResponse<String> a = HTTP.send(api, HttpResponse.BodyHandlers.ofString());
         if (a.statusCode() == 200) {
            return JsonParser.parseString(a.body()).getAsJsonObject();
         }
         if (a.statusCode() == 404) {
            return null;
         }
      } catch (Exception ignored) {
      }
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

   /** Live-Kills (uuid → {slayer_bosses, Zeit}), nur solange das Fenster offen ist. */
   private static final java.util.Map<String, Object[]> LIVE = new java.util.concurrent.ConcurrentHashMap<>();
   private static volatile boolean liveRunning;

   public static String norm(String uuid) {
      return uuid == null ? "" : uuid.replace("-", "").toLowerCase(java.util.Locale.ROOT);
   }

   public static String myUuid() {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      return mc.getUser() == null || mc.getUser().getProfileId() == null ? "" : norm(mc.getUser().getProfileId().toString());
   }

   /** Aktuelle Kills der angezeigten Spieler direkt aus der Profil-API (≥ 60 s alt, nacheinander, eigener Account erzwungen frisch). */
   public static void live(List<String> uuids) {
      if (liveRunning) {
         return;
      }
      long now = System.currentTimeMillis();
      List<String> due = new ArrayList<>();
      for (String u : uuids) {
         Object[] v = LIVE.get(norm(u));
         if (v == null || now - (Long)v[1] >= 60000L) {
            due.add(norm(u));
         }
      }
      if (due.isEmpty()) {
         return;
      }
      liveRunning = true;
      String me = myUuid();
      CompletableFuture.runAsync(() -> {
         try {
            for (String u : due) {
               String url = "https://sky.coflnet.com/api/profile/" + u + "/auto";
               // immer frisch erzwingen: ohne maxAge liefert die Profil-API oft einen alten Stand (Punkte der anderen blieben 0)
               url += "?maxAge=" + java.time.format.DateTimeFormatter.ISO_INSTANT.format(java.time.Instant.now().minusSeconds((u.equals(me) ? 60L : 90L)).truncatedTo(java.time.temporal.ChronoUnit.SECONDS));
               try {
                  HttpRequest rq = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15)).header("User-Agent", "SkyNet").GET().build();
                  HttpResponse<String> r = HTTP.send(rq, HttpResponse.BodyHandlers.ofString());
                  if (r.statusCode() == 200) {
                     JsonObject m = JsonParser.parseString(r.body()).getAsJsonObject();
                     JsonObject sl = m.has("slayer") && m.get("slayer").isJsonObject() ? m.getAsJsonObject("slayer") : null;
                     JsonObject sb = sl != null && sl.has("slayer_bosses") && sl.get("slayer_bosses").isJsonObject() ? sl.getAsJsonObject("slayer_bosses") : null;
                     if (sb != null) {
                        LIVE.put(u, new Object[]{sb, System.currentTimeMillis()});
                     }
                  } else if (r.statusCode() == 429) {
                     break; // Limit: beim nächsten Mal weiter
                  }
                  Thread.sleep(400L);
               } catch (Exception ignored) {
               }
            }
         } finally {
            liveRunning = false;
         }
      });
   }

   /** Live-Kills je Tier für einen Slayer oder null. */
   static int[] liveTiers(String uuid, String key) {
      Object[] v = LIVE.get(norm(uuid));
      if (v == null) {
         return null;
      }
      JsonObject sb = (JsonObject)v[0];
      JsonObject b = sb.has(key) && sb.get(key).isJsonObject() ? sb.getAsJsonObject(key) : new JsonObject();
      int[] out = new int[5];
      for (int t = 0; t < 5; t++) {
         String k = "boss_kills_tier_" + t;
         out[t] = b.has(k) ? b.get(k).getAsInt() : 0;
      }
      return out;
   }

   public static boolean isLive(String uuid) {
      return LIVE.containsKey(norm(uuid));
   }

   /** Punkte = Σ (Tier) × neue Kills; nie negativ. */
   public static int points(int[] base, int[] cur) {
      int p = 0;
      for (int t = 0; t < 5; t++) {
         p += (1 << t) * Math.max(0, cur[t] - base[t]);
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
         int[] lv = liveTiers(p.get("uuid").getAsString(), key);
         if (lv != null) {
            boolean same = true; // gleiches Profil: live nie kleiner als der Datei-Stand
            for (int t = 0; t < 5; t++) {
               same &= lv[t] >= c[t];
            }
            if (same) {
               c = lv;
            }
         }
         int[] d = new int[5];
         for (int t = 0; t < 5; t++) {
            d[t] = Math.max(0, c[t] - b[t]);
         }
         out.add(new Entry(p.get("uuid").getAsString(), p.get("name").getAsString(), points(b, c), d, p.has("reset") && p.get("reset").getAsBoolean()));
      }
      return sorted(out);
   }

   /** Wie standings, plus frische Anmeldungen aus dem Briefkasten, die die Action noch nicht verarbeitet hat. */
   public static List<Entry> standings(JsonObject data, String key, boolean withSignups) {
      List<Entry> out = new ArrayList<>(standings(data, key));
      if (!withSignups || data == null) {
         return out;
      }
      java.util.Set<String> have = new java.util.HashSet<>();
      for (Entry e : out) {
         have.add(norm(e.uuid()));
      }
      int idx = java.util.Arrays.asList(KEYS).indexOf(key);
      long start = num(data, "start");
      long now = System.currentTimeMillis();
      for (Signup s : signups) {
         if (have.contains(s.uuid()) || s.at() < start) {
            continue;
         }
         int[] lv = liveTiers(s.uuid(), key);
         int[] b = s.snap() != null ? s.snap()[idx] : lv;
         if (b == null) {
            out.add(new Entry(s.uuid(), s.name(), 0, new int[5], false));
            continue;
         }
         int[] c = lv != null ? lv : b;
         b = clampBase(b, c, now - s.at());
         int[] d = new int[5];
         for (int t = 0; t < 5; t++) {
            d[t] = Math.max(0, c[t] - b[t]);
         }
         out.add(new Entry(s.uuid(), s.name(), points(b, c), d, false));
      }
      return sorted(out);
   }

   static List<Entry> sorted(List<Entry> out) {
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
