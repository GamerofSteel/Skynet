package net.skynet.dungeons;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.skynet.common.ItemData;

/**
 * Oruo-Quiz (Blessing of Time). Zahlenfragen werden live beantwortet statt aus einer festen Liste:
 * Minions = Hypixels Item-Liste, Fairy Souls = NEU-Repo. Danach die eigene Liste (quiz.json, aus dem GitHub-Repo nachladbar), zuletzt Skytils.
 * Es wird nur eine Antwort gezeigt, die wirklich zur Auswahl steht; sonst landet die Frage in config/skynet/quiz-unknown.txt.
 */
public final class Quiz {
   private static final String OWN_URL = "https://raw.githubusercontent.com/GamerofSteel/Skynet/main/src/main/resources/assets/skynet_dungeons/quiz.json";
   private static final String SOULS_URL = "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/constants/fairy_souls.json";
   private static final String SKYTILS_URL = "https://raw.githubusercontent.com/Skytils/SkytilsMod-Data/main/solvers/oruotrivia.json";
   private static final long REFRESH = 6L * 3600000L;
   private static final long RETRY = 300000L;
   private static final Pattern HEADER = Pattern.compile("^(?:Question #\\d+|Final Question)$");
   private static final Pattern NUMBER = Pattern.compile("\\d+");
   private static final Pattern SOULS_IN = Pattern.compile("how many fairy souls are there in (?:the )?(.+)");
   /** NEU-Schlüssel → Inselname in der Frage (normalisiert, ohne „the“). */
   private static final Map<String, String> ISLANDS = Map.ofEntries(
      Map.entry("hub", "hub"), Map.entry("combat_1", "spiders den"), Map.entry("crimson_isle", "crimson isle"), Map.entry("combat_3", "end"),
      Map.entry("foraging_1", "park"), Map.entry("foraging_2", "galatea"), Map.entry("farming_1", "farming islands"), Map.entry("mining_1", "gold mine"),
      Map.entry("mining_2", "deep caverns"), Map.entry("mining_3", "dwarven mines"), Map.entry("winter", "jerrys workshop"),
      Map.entry("dungeon_hub", "dungeon hub"), Map.entry("fishing_1", "backwater bayou"), Map.entry("lotus_atoll", "lotus atoll"), Map.entry("foraging_3", "torrhus canyon")
   );

   private static volatile Map<String, List<String>> own = Map.of();
   private static volatile Map<String, List<String>> skytils = Map.of();
   private static volatile Map<String, Integer> souls = Map.of();
   private static volatile boolean loading = false;
   private static volatile long nextLoad = 0L;

   private static StringBuilder question = null;
   private static final List<String> OPTIONS = new ArrayList<>();

   private Quiz() {
   }

   /** Ergebnis nach der dritten Antwort; index -1 = keine sichere Antwort. */
   public record Result(String question, List<String> options, int index) {
      public String letter() {
         return this.index < 0 ? "" : String.valueOf((char)(0x24D0 + this.index));
      }

      public String answer() {
         return this.index < 0 ? "" : this.options.get(this.index);
      }
   }

   static void reset() {
      question = null;
      OPTIONS.clear();
   }

   /** Eine Chat-Zeile. Lange Fragen kommen auf mehrere Zeilen verteilt („…who sells stained“ / „glass?“) und werden zusammengesetzt. */
   static Result feed(String raw) {
      String s = net.skynet.common.Theme.strip(raw).trim();
      if (HEADER.matcher(s).matches()) {
         question = new StringBuilder();
         OPTIONS.clear();
         return null;
      }

      if (s.isEmpty()) {
         return null;
      }

      int idx = s.charAt(0) - 0x24D0;
      if (idx >= 0 && idx <= 2 && s.length() > 1) {
         if (question == null || question.isEmpty() || OPTIONS.size() != idx) {
            return null;
         }

         OPTIONS.add(s.substring(1).trim());
         if (OPTIONS.size() < 3) {
            return null;
         }

         String q = question.toString();
         List<String> opts = List.copyOf(OPTIONS);
         reset();
         return new Result(q, opts, pick(opts, candidates(q)));
      }

      // Nur zwischen Kopfzeile und erster Antwort sammeln; andere Chat-Zeilen (Spieler, NPCs) haben einen Doppelpunkt.
      if (question != null && OPTIONS.isEmpty() && question.indexOf("?") < 0 && !s.contains(":")) {
         if (!question.isEmpty()) {
            question.append(' ');
         }

         question.append(s);
      }

      return null;
   }

   static String norm(String s) {
      return s.toLowerCase(Locale.ROOT).replaceAll("['’`]", "").replaceAll("\\s+", " ").replaceAll("[?!.\\s]+$", "").trim();
   }

   /** Mögliche Antworten, beste Quelle zuerst. */
   static List<List<String>> candidates(String question) {
      String q = norm(question);
      List<List<String>> out = new ArrayList<>();
      if (q.equals("what skyblock year is it")) {
         out.add(List.of("Year " + Puzzles2.skyblockYear()));
      } else if (q.equals("how many unique minions are there")) {
         int n = ItemData.count(id -> id.endsWith("_GENERATOR_1"));
         if (n > 0) {
            out.add(List.of(String.valueOf(n)));
         }
      } else if (q.equals("how many total fairy souls are there")) {
         addNumber(out, souls.get("total"));
      } else {
         Matcher m = SOULS_IN.matcher(q);
         if (m.matches()) {
            addNumber(out, souls.get(m.group(1)));
         }
      }

      for (Map<String, List<String>> src : List.of(own, skytils)) {
         List<String> l = src.get(q);
         if (l != null) {
            out.add(l);
         }
      }

      return out;
   }

   private static void addNumber(List<List<String>> out, Integer n) {
      if (n != null) {
         out.add(List.of(String.valueOf(n)));
      }
   }

   /** Erste Quelle, die genau eine der angezeigten Antworten trifft. */
   static int pick(List<String> options, List<List<String>> sources) {
      for (List<String> src : sources) {
         int hit = -1;
         int hits = 0;
         for (int i = 0; i < options.size(); i++) {
            for (String a : src) {
               if (same(options.get(i), a)) {
                  hit = i;
                  hits++;
                  break;
               }
            }
         }

         if (hits == 1) {
            return hit;
         }
      }

      return -1;
   }

   private static boolean same(String option, String answer) {
      if (norm(option).equals(norm(answer))) {
         return true;
      }

      // „5“ passt zu „5 Fairy Souls“, „1 Fairy Soul“ zu „1 Fairy Souls“
      Matcher a = NUMBER.matcher(option);
      Matcher b = NUMBER.matcher(answer);
      return a.lookingAt() && b.lookingAt() && a.group().equals(b.group());
   }

   // ---------- Daten laden ----------

   static Map<String, List<String>> parseAnswers(String json) {
      Map<String, List<String>> m = new HashMap<>();
      for (Entry<String, JsonElement> e : JsonParser.parseString(json).getAsJsonObject().entrySet()) {
         if (e.getValue().isJsonArray()) {
            List<String> l = new ArrayList<>();
            e.getValue().getAsJsonArray().forEach(a -> l.add(a.getAsString()));
            m.put(norm(e.getKey()), l);
         }
      }

      return m;
   }

   static Map<String, Integer> parseSouls(String json) {
      JsonObject o = JsonParser.parseString(json).getAsJsonObject();
      Map<String, Integer> m = new HashMap<>();
      for (Entry<String, JsonElement> e : o.entrySet()) {
         String island = ISLANDS.get(e.getKey());
         if (island != null && e.getValue().isJsonArray() && !e.getValue().getAsJsonArray().isEmpty()) {
            m.put(island, e.getValue().getAsJsonArray().size());
            if (island.equals("gold mine")) { // heißt seit dem Umbau so
               m.put("golemforge", e.getValue().getAsJsonArray().size());
            }
         }
      }

      // Nicht aufsummieren: die Insel-Listen sind unvollständig (Rift u. a. fehlen).
      if (o.has("Max Souls")) {
         m.put("total", o.get("Max Souls").getAsInt());
      }

      return m;
   }

   private static void setOwn(String json) {
      Map<String, List<String>> m = parseAnswers(json);
      if (!m.isEmpty()) {
         own = m;
      }
   }

   private static void setSkytils(String json) {
      Map<String, List<String>> m = parseAnswers(json);
      if (!m.isEmpty()) {
         skytils = m;
      }
   }

   private static void setSouls(String json) {
      Map<String, Integer> m = parseSouls(json);
      if (!m.isEmpty()) {
         souls = m;
      }
   }

   private interface Sink {
      void accept(String s) throws Exception;
   }

   /** Beim Start und danach höchstens alle 6 h (beim Weltwechsel), damit die Antworten auch in langen Sitzungen aktuell bleiben. */
   public static void refresh() {
      if (loading || System.currentTimeMillis() < nextLoad) {
         return;
      }

      loading = true;
      Thread t = new Thread(() -> {
         try {
            load();
         } finally {
            loading = false;
         }
      }, "SkyNet-Dungeons-Quiz");
      t.setDaemon(true);
      t.start();
   }

   private static void load() {
      Path dir = FabricLoader.getInstance().getConfigDir().resolve("skynet");
      if (own.isEmpty()) {
         try (InputStream in = Quiz.class.getResourceAsStream("/assets/skynet_dungeons/quiz.json")) {
            setOwn(new String(in.readAllBytes(), StandardCharsets.UTF_8));
         } catch (Exception e) {
         }

         cached(dir.resolve("quiz-souls.json"), Quiz::setSouls);
         cached(dir.resolve("quiz-skytils.json"), Quiz::setSkytils);
      }

      ItemData.load();
      HttpClient c = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();
      boolean ok = fetch(c, SOULS_URL, dir.resolve("quiz-souls.json"), Quiz::setSouls);
      ok &= fetch(c, OWN_URL, null, Quiz::setOwn);
      ok &= fetch(c, SKYTILS_URL, dir.resolve("quiz-skytils.json"), Quiz::setSkytils);
      nextLoad = System.currentTimeMillis() + (ok ? REFRESH : RETRY);
   }

   private static void cached(Path p, Sink sink) {
      try {
         if (Files.exists(p)) {
            sink.accept(Files.readString(p, StandardCharsets.UTF_8));
         }
      } catch (Exception e) {
      }
   }

   private static boolean fetch(HttpClient c, String url, Path cache, Sink sink) {
      try {
         HttpRequest r = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15L)).header("User-Agent", "SkyNet-Dungeons").GET().build();
         HttpResponse<String> res = c.send(r, BodyHandlers.ofString());
         if (res.statusCode() != 200) {
            return false;
         }

         sink.accept(res.body());
         if (cache != null) {
            Files.createDirectories(cache.getParent());
            Files.writeString(cache, res.body(), StandardCharsets.UTF_8);
         }

         return true;
      } catch (Exception e) {
         return false;
      }
   }

   static int size() {
      return own.size();
   }

   /** Unbekannte Frage mit Auswahl festhalten, damit die Liste ergänzt werden kann. */
   static void logUnknown(Result r) {
      try {
         Path p = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("quiz-unknown.txt");
         net.skynet.common.JsonFile.append(p, r.question() + " | " + String.join(" | ", r.options()) + "\n", 500_000L, false);
      } catch (Exception e) {
      }
   }
}
