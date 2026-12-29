package net.skynet.slayer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Weekly Slayer Contest. SkyNet zählt die eigenen Bosse selbst (Slayer.onChat) und meldet den Stand der Woche über ntfy.sh.
 * Die GitHub Action (contest/update.py) sammelt die Meldungen im Branch contest-data. Es werden keine Spielerprofile abgefragt.
 * Woche: ab Montag 00:00 UTC. Punkte je Boss: T1 1, T2 2, T3 4, T4 8, T5 16.
 * Meldung: "&lt;Woche&gt; &lt;UUID&gt; &lt;Name&gt; &lt;Gerät&gt; &lt;30 Zähler&gt;", immer der Gesamtstand der Woche auf diesem Gerät.
 * Je Gerät zählt der höchste Stand, mehrere Geräte eines Spielers werden addiert.
 */
public final class Contest {
   /** Reihenfolge der Zähler, gleich in contest/update.py: Slayer × 5 + Tier − 1 */
   public static final SlayerType[] TYPES = {
      SlayerType.REVENANT, SlayerType.TARANTULA, SlayerType.SVEN, SlayerType.VOIDGLOOM, SlayerType.INFERNO, SlayerType.RIFTSTALKER
   };
   static final int COUNTERS = TYPES.length * 5;
   private static String inbox = "https://ntfy.sh/skynet-contest-c2c0587ae3";
   private static String api = "https://api.github.com/repos/GamerofSteel/Skynet/contents/";
   private static String raw = "https://raw.githubusercontent.com/GamerofSteel/Skynet/contest-data/";
   private static final long WEEK = 7L * 86400000L;
   /** So lange nach Wochenende zählen Meldungen noch (auch in update.py) */
   private static final long LATE = 2L * 86400000L;
   /** Höchstens 1 Boss je 15 s seit Wochenstart, alles darüber ist erfunden (auch in update.py) */
   private static final long FASTEST = 15000L;
   private static final int MAX_DEVICES = 10;
   private static final int MAX_PLAYERS = 1000;
   private static final int MAX_BODY = 8 << 20;
   /** Melden: in einer Welt höchstens alle 15 min, im Hauptmenü früher (dort ist die Runde vorbei) */
   private static final long EVERY = 15L * 60000L;
   private static final long EVERY_MENU = 60000L;
   /** Auch ohne neue Bosse nochmal melden: ntfy.sh hebt Meldungen nur 12 h auf */
   private static final long AGAIN = 6L * 3600000L;
   private static final long RETRY = 10L * 60000L;
   /** Lesen, nur solange das Fenster offen ist: Briefkasten jede Minute, Dateien der Auswertung alle 15 min */
   private static final long POLL = 60000L;
   private static final long FILES = 15L * 60000L;
   private static final Pattern REPORT = Pattern.compile("(\\d{4}-W\\d{2}) ([0-9a-f]{32}) (\\w{1,16}) ([0-9a-f]{8}) (\\d{1,5}(?:,\\d{1,5}){29})");
   private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{6,32}");
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();

   // Melden (nur Client-Thread)
   private static String device;
   private static boolean sending;
   private static long lastSent;
   private static long nextTry;
   private static String sendError = "";

   // Lesen
   /** Woche + UUID → Spieler, nur im Lade-Thread */
   private static final Map<String, Player> PLAYERS = new HashMap<>();
   private static String lastId = "";
   private static long filesAt;
   private static volatile List<Player> shown = List.of();
   private static final Board[] BOARDS = new Board[2];
   public static volatile boolean loading;
   public static volatile long loadedAt;
   /** Leer = letzter Abruf ging */
   public static volatile String error = "";
   private static volatile long blockedUntil;

   private Contest() {
   }

   /** Ein Spieler einer Woche: Gerät → Zähler. Die Arrays werden nie verändert, nur ersetzt. */
   private record Player(String week, String uuid, String name, Map<String, int[]> devices) {
   }

   /** Zeile der Rangliste eines Slayers */
   public record Entry(String uuid, String name, int points, int[] perTier, boolean mine) {
   }

   /** Rangliste einer Woche: je Slayer (wie TYPES) absteigend nach Punkten */
   public record Board(long start, String week, List<List<Entry>> lists, long at) {
   }

   // ===== Woche =====

   /** Montag 00:00 UTC der Woche, in der t liegt (der 1.1.1970 war ein Donnerstag). */
   static long start(long t) {
      return Math.floorDiv(t + 3L * 86400000L, WEEK) * WEEK - 3L * 86400000L;
   }

   /** ISO-Woche, zum Beispiel 2026-W53. */
   static String week(long start) {
      LocalDate d = Instant.ofEpochMilli(start).atZone(ZoneOffset.UTC).toLocalDate();
      return String.format(Locale.ROOT, "%d-W%02d", d.get(IsoFields.WEEK_BASED_YEAR), d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
   }

   /** Restzeit der Woche als „3d 4h“. */
   public static String left(long start, long now) {
      long ms = Math.max(0L, start + WEEK - now);
      long h = ms / 3600000L;
      return h >= 24L ? h / 24L + "d " + h % 24L + "h" : h + "h " + ms / 60000L % 60L + "m";
   }

   // ===== Zählen =====

   public static String myUuid() {
      Minecraft mc = Minecraft.getInstance();
      UUID id = mc.getUser() == null ? null : mc.getUser().getProfileId();
      return id == null ? "" : id.toString().replace("-", "");
   }

   /** Ein eigener Boss ist tot. Aufrufen, bevor er in Config.D.kills steht. */
   static void count(SlayerType type, int tier) {
      int i = index(type == null ? "" : type.name(), tier);
      if (i >= 0 && !myUuid().isEmpty()) {
         current(System.currentTimeMillis()).kills[i]++;
         Config.save();
      }
   }

   private static int index(String type, int tier) {
      for (int i = 0; i < TYPES.length; i++) {
         if (TYPES[i].name().equals(type)) {
            return tier < 1 || tier > 5 ? -1 : i * 5 + tier - 1;
         }
      }
      return -1;
   }

   /** Eigener Zähler dieser Woche. Der allererste fängt mit den Bossen an, die SkyNet diese Woche schon gespeichert hat. */
   private static Config.ContestCount current(long now) {
      Config.ContestCount c = own(start(now));
      if (c == null) {
         c = new Config.ContestCount();
         c.start = start(now);
         c.uuid = myUuid();
         c.device = device();
         if (Config.D.contest.isEmpty()) {
            for (Config.Kill k : Config.D.kills) {
               int i = index(k.slayer, k.tier);
               if (i >= 0 && k.at >= c.start) {
                  c.kills[i]++;
               }
            }
         }
         long old = c.start - WEEK;
         Config.D.contest.removeIf(o -> o.start < old);
         Config.D.contest.add(c);
         Config.save();
      }
      c.name = Minecraft.getInstance().getUser().getName();
      return c;
   }

   private static Config.ContestCount own(long start) {
      String me = myUuid();
      for (Config.ContestCount c : Config.D.contest) {
         if (c.start == start && c.uuid.equals(me) && c.device.equals(device())) {
            return c;
         }
      }
      return null;
   }

   /** Nummer dieser Installation. Ordner und PC gehören dazu: eine kopierte Config zählt von null an statt doppelt. */
   static String device() {
      if (device == null) {
         if (Config.D.contestId.isEmpty()) {
            Config.D.contestId = UUID.randomUUID().toString();
            Config.save();
         }
         device = String.format("%08x", (Config.D.contestId + FabricLoader.getInstance().getGameDir().toAbsolutePath() + System.getenv("COMPUTERNAME")).hashCode());
      }
      return device;
   }

   private static int sum(int[] kills) {
      return Arrays.stream(kills).sum();
   }

   private static int[] max(int[] a, int[] b) {
      int[] out = a.clone();
      for (int i = 0; i < out.length; i++) {
         out[i] = Math.max(a[i], b[i]);
      }
      return out;
   }

   // ===== Melden =====

   static String message(Config.ContestCount c) {
      StringBuilder s = new StringBuilder(week(c.start)).append(' ').append(c.uuid).append(' ').append(c.name).append(' ').append(c.device);
      for (int i = 0; i < COUNTERS; i++) {
         s.append(i == 0 ? ' ' : ',').append(c.kills[i]);
      }
      return s.toString();
   }

   /** Darf diese Zählung raus? Nur eigene, von echten Accounts (UUID Version 4) und nicht zu spät. */
   private static boolean valid(Config.ContestCount c, long now) {
      return sum(c.kills) > 0 && now < c.start + WEEK + LATE && c.uuid.charAt(12) == '4' && c.device.equals(device());
   }

   /** Jede Sekunde aus dem Client-Tick, auch im Hauptmenü. */
   static void tick(Minecraft mc) {
      if (!Config.D.weeklyContest || myUuid().isEmpty()) {
         return;
      }
      long now = System.currentTimeMillis();
      current(now);
      if (sending || now < nextTry || now - lastSent < (mc.level == null ? EVERY_MENU : EVERY)) {
         return;
      }
      for (Config.ContestCount c : Config.D.contest) {
         int sum = sum(c.kills);
         if (valid(c, now) && (sum > c.sent || now - c.sentAt >= AGAIN)) {
            sending = true;
            post(c).whenComplete((code, e) -> mc.execute(() -> {
               sent(c, sum, code == null ? e : null, code == null ? 0 : code);
               sending = false;
            }));
            return;
         }
      }
   }

   /** Beim Beenden: was noch nicht gemeldet ist, höchstens 2 s lang versuchen. Sonst geht es beim nächsten Start raus. */
   static void quit() {
      long now = System.currentTimeMillis();
      if (!Config.D.weeklyContest || now < nextTry) {
         return;
      }
      for (Config.ContestCount c : Config.D.contest) {
         int sum = sum(c.kills);
         if (valid(c, now) && sum > c.sent) {
            try {
               sent(c, sum, null, post(c).get(2L, TimeUnit.SECONDS));
            } catch (Exception e) {
               return;
            }
         }
      }
   }

   private static CompletableFuture<Integer> post(Config.ContestCount c) {
      return HTTP.sendAsync(HttpRequest.newBuilder(URI.create(inbox)).timeout(Duration.ofSeconds(20L)).header("User-Agent", "SkyNet").header("Firebase", "no")
         .POST(HttpRequest.BodyPublishers.ofString(message(c))).build(), HttpResponse.BodyHandlers.discarding()).orTimeout(30L, TimeUnit.SECONDS).thenApply(HttpResponse::statusCode);
   }

   private static void sent(Config.ContestCount c, int sum, Throwable e, int code) {
      long now = System.currentTimeMillis();
      if (code == 200) {
         c.sent = sum;
         c.sentAt = now;
         lastSent = now;
         sendError = "";
         Config.save();
      } else { // nicht als gemeldet merken
         nextTry = now + RETRY;
         sendError = e == null ? "HTTP " + code : reason(e);
      }
   }

   private static String reason(Throwable e) {
      Throwable t = e.getCause() != null ? e.getCause() : e;
      return t.getMessage() != null && t.getMessage().startsWith("HTTP ") ? t.getMessage() : t.getClass().getSimpleName();
   }

   /** Für das Fenster: sind die eigenen Punkte schon bei den anderen? */
   public static String status(long now) {
      Config.ContestCount c = own(start(now));
      if (!Config.D.weeklyContest || c == null) {
         return Theme.tr("Du machst nicht mit", "You are not taking part");
      }
      int sum = sum(c.kills);
      if (sum == 0) {
         return Theme.tr("Dein erster Boss bringt dich in die Rangliste", "Your first boss puts you on the ranking");
      }
      if (sum <= c.sent) {
         return Theme.tr("Deine Punkte sind gemeldet (vor " + (now - c.sentAt) / 60000L + " min)", "Your points were sent " + (now - c.sentAt) / 60000L + " min ago");
      }
      long min = Math.max(0L, Math.max(nextTry, lastSent + EVERY) - now + 59999L) / 60000L;
      if (!sendError.isEmpty() && now < nextTry) {
         return Theme.tr("Melden ging nicht (" + sendError + "), neuer Versuch in " + min + " min", "Sending failed (" + sendError + "), next try in " + min + " min");
      }
      return min == 0L ? Theme.tr("Deine Punkte werden gerade gemeldet", "Sending your points")
         : Theme.tr("Neue Punkte gehen in " + min + " min an die anderen", "New points go out to the others in " + min + " min");
   }

   // ===== Lesen =====

   /** Vom Fenster in jedem Bild: lädt höchstens einmal pro Minute. */
   public static void refresh() {
      long now = System.currentTimeMillis();
      if (loading || now - loadedAt < POLL) {
         return;
      }
      loading = true;
      CompletableFuture.runAsync(() -> {
         try {
            error = load(now);
         } catch (Throwable e) {
            error = reason(e);
         } finally {
            loadedAt = System.currentTimeMillis();
            loading = false;
         }
      });
   }

   /** Dateien der Auswertung, dazu alles, was seitdem im Briefkasten liegt. Fällt eins aus, zählt das andere. Zurück: Fehler oder leer. */
   private static String load(long now) {
      long start = start(now);
      String cur = week(start);
      String prev = week(start - WEEK);
      PLAYERS.values().removeIf(p -> !p.week.equals(cur) && !p.week.equals(prev));
      String err = "";
      long updated = 0L;
      if (now - filesAt >= FILES) {
         try {
            updated = Math.max(file("contest.json"), file("contest-last.json"));
            filesAt = now;
         } catch (Exception e) {
            err = reason(e);
         }
      }
      if (now >= blockedUntil) {
         try {
            String since = !lastId.isEmpty() ? lastId : now - updated < 12L * 3600000L ? String.valueOf(updated / 1000L - 300L) : "12h";
            String body = get(inbox + "/json?poll=1&since=" + since);
            for (String line : body == null ? new String[0] : body.split("\n")) {
               line(line, start);
            }
         } catch (Exception e) {
            err = reason(e);
            if (err.equals("HTTP 429")) {
               blockedUntil = now + RETRY;
            }
         }
      }
      List<Player> out = new ArrayList<>();
      for (Player p : PLAYERS.values()) {
         out.add(new Player(p.week, p.uuid, p.name, Map.copyOf(p.devices)));
      }
      shown = out;
      return err;
   }

   /** Eine Datei der Auswertung übernehmen. Zurück: Zeit der Auswertung, 0 = gibt es nicht. */
   private static long file(String name) throws Exception {
      String s;
      try {
         s = get(api + name + "?ref=contest-data", "Accept", "application/vnd.github.raw");
      } catch (Exception e) { // GitHub erlaubt nur 60 Abrufe pro Stunde
         s = get(raw + name + "?t=" + System.currentTimeMillis() / 60000L);
      }
      if (s == null) {
         return 0L;
      }
      JsonObject o = JsonParser.parseString(s).getAsJsonObject();
      for (JsonElement e : o.getAsJsonArray("players")) {
         JsonObject p = e.getAsJsonObject();
         for (Map.Entry<String, JsonElement> d : p.getAsJsonObject("dev").entrySet()) {
            add(o.get("week").getAsString(), p.get("uuid").getAsString(), p.get("name").getAsString(), d.getKey(), decode(d.getValue().getAsString()), Long.MAX_VALUE);
         }
      }
      return o.get("updated").getAsLong();
   }

   /** Eine JSON-Zeile von ntfy.sh. Dort kann jeder schreiben, deshalb zählt nur das genaue Format in der richtigen Woche. */
   private static void line(String line, long start) {
      try {
         JsonObject o = JsonParser.parseString(line).getAsJsonObject();
         if (!"message".equals(o.get("event").getAsString())) {
            return;
         }
         if (ID.matcher(o.get("id").getAsString()).matches()) {
            lastId = o.get("id").getAsString();
         }
         Matcher m = REPORT.matcher(o.get("message").getAsString());
         if (!m.matches()) {
            return;
         }
         for (long from : new long[]{start, start - WEEK}) {
            long since = o.get("time").getAsLong() * 1000L - from;
            if (m.group(1).equals(week(from)) && since >= 0L && since < WEEK + LATE) {
               add(m.group(1), m.group(2), m.group(3), m.group(4), decode(m.group(5)), Math.min(since, WEEK) / FASTEST + 2L);
            }
         }
      } catch (RuntimeException ignored) {
         // kaputte Zeile
      }
   }

   /** Je Gerät der höchste Stand. Käme der Spieler damit über limit Bosse, wird die Meldung verworfen. */
   private static void add(String week, String uuid, String name, String dev, int[] kills, long limit) {
      Player p = PLAYERS.get(week + uuid);
      int[] now = p != null && p.devices.containsKey(dev) ? max(p.devices.get(dev), kills) : kills;
      long total = sum(now);
      if (p != null) {
         for (Map.Entry<String, int[]> d : p.devices.entrySet()) {
            total += d.getKey().equals(dev) ? 0 : sum(d.getValue());
         }
      }
      if (total > limit || p != null && !p.devices.containsKey(dev) && p.devices.size() >= MAX_DEVICES) {
         return;
      }
      if (p == null) {
         if (PLAYERS.size() >= MAX_PLAYERS) {
            return;
         }
         p = new Player(week, uuid, name, new HashMap<>());
         PLAYERS.put(week + uuid, p);
      }
      p.devices.put(dev, now);
   }

   private static int[] decode(String s) {
      int[] out = Arrays.stream(s.split(",")).mapToInt(Integer::parseInt).toArray();
      if (out.length != COUNTERS) {
         throw new IllegalArgumentException(s);
      }
      return out;
   }

   /** Text oder null bei 404. Nach 30 s ist Schluss: das Zeitlimit von HttpRequest gilt nur, bis die Antwort anfängt. */
   private static String get(String url, String... header) throws Exception {
      HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15L)).header("User-Agent", "SkyNet");
      if (header.length > 0) {
         b.headers(header);
      }
      CompletableFuture<HttpResponse<String>> f = HTTP.sendAsync(b.build(), HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofString(), MAX_BODY));
      try {
         HttpResponse<String> r = f.get(30L, TimeUnit.SECONDS);
         if (r.statusCode() != 200 && r.statusCode() != 404) {
            throw new IOException("HTTP " + r.statusCode());
         }
         return r.statusCode() == 404 ? null : r.body();
      } finally {
         f.cancel(true);
      }
   }

   // ===== Rangliste =====

   /** Rangliste dieser oder letzter Woche, der eigene Stand kommt direkt aus dem Zähler. Zweimal pro Sekunde neu. */
   public static Board board(boolean last) {
      long now = System.currentTimeMillis();
      Board b = BOARDS[last ? 1 : 0];
      if (b == null || Math.abs(now - b.at) >= 500L) {
         b = build(start(now) - (last ? WEEK : 0L), now);
         BOARDS[last ? 1 : 0] = b;
      }
      return b;
   }

   private static Board build(long start, long now) {
      String week = week(start);
      String me = myUuid();
      Config.ContestCount own = Config.D.weeklyContest ? own(start) : null;
      List<List<Entry>> lists = new ArrayList<>();
      for (int i = 0; i < TYPES.length; i++) {
         lists.add(new ArrayList<>());
      }
      boolean found = false;
      for (Player p : shown) {
         if (!p.week.equals(week)) {
            continue;
         }
         boolean mine = p.uuid.equals(me);
         Map<String, int[]> dev = p.devices;
         if (mine && own != null) {
            dev = new HashMap<>(dev);
            dev.merge(own.device, own.kills, Contest::max);
         }
         int[] kills = new int[COUNTERS];
         for (int[] k : dev.values()) {
            for (int i = 0; i < COUNTERS; i++) {
               kills[i] += k[i];
            }
         }
         rows(lists, p.uuid, p.name, kills, mine);
         found |= mine;
      }
      if (!found && own != null && (start == start(now) || sum(own.kills) > 0)) {
         rows(lists, me, own.name, own.kills, true);
      }
      for (List<Entry> l : lists) {
         l.sort((a, b) -> a.points != b.points ? Integer.compare(b.points, a.points) : a.name.compareToIgnoreCase(b.name));
      }
      return new Board(start, week, lists, now);
   }

   private static void rows(List<List<Entry>> lists, String uuid, String name, int[] kills, boolean mine) {
      for (int i = 0; i < TYPES.length; i++) {
         int[] t = Arrays.copyOfRange(kills, i * 5, i * 5 + 5);
         lists.get(i).add(new Entry(uuid, name, points(t), t, mine));
      }
   }

   static int points(int[] perTier) {
      int p = 0;
      for (int t = 0; t < 5; t++) {
         p += perTier[t] << t;
      }
      return p;
   }
}
