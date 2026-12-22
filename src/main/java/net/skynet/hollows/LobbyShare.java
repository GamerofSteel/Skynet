package net.skynet.hollows;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/**
 * Teilt Crystal-Hollows-Wegpunkte zwischen SkyNet-Spielern derselben Lobby.
 * Weg: ntfy.sh (ohne Konto), ein Briefkasten pro Lobby. Gesendet werden nur Ort, Koordinaten und Startzeit der Lobby, kein Name.
 * Format: "1 <Startminute> <KIND> <x> <y> <z> <Genauigkeit>"
 */
public final class LobbyShare {
   static final String FROM = "SkyNet";
   private static final long POLL_MS = 45000L;
   /** So lange lebt eine Lobby hoechstens (26 SkyBlock-Tage zu 20 Minuten) */
   private static final long MAX_MIN = 26L * 20L;
   private static final long TOLERANCE_MIN = 20L;
   private static final int MAX_SEND = 30;
   private static final Map<String, String[]> KINDS = new HashMap<>();
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
   private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "SkyNet Lobby Share");
      t.setDaemon(true);
      return t;
   });
   private static final ConcurrentLinkedQueue<Object[]> INBOX = new ConcurrentLinkedQueue<>();
   private static final Map<String, Integer> KNOWN = new HashMap<>();
   private static String lobby = "";
   private static long nextPoll;
   private static int sent;
   private static volatile boolean busy;
   private static volatile String lastId = "";
   public static volatile String status = "–";

   private LobbyShare() {
   }

   public record Msg(long startMin, String kind, int x, int y, int z, int prec, long at) {
   }

   static String topic(String lobby) {
      try {
         byte[] h = MessageDigest.getInstance("SHA-256").digest(("skynet-ch:" + lobby).getBytes(StandardCharsets.UTF_8));
         return "https://ntfy.sh/skynet-ch-" + HexFormat.of().formatHex(h, 0, 12);
      } catch (Exception e) {
         throw new IllegalStateException(e);
      }
   }

   static String encode(Msg m) {
      return "1 " + m.startMin() + " " + m.kind() + " " + m.x() + " " + m.y() + " " + m.z() + " " + m.prec();
   }

   /** Eine Zeile aus dem Briefkasten; alles Unerwartete wird verworfen (jeder koennte dort schreiben). */
   static Msg parse(String line) {
      try {
         JsonObject ev = JsonParser.parseString(line).getAsJsonObject();
         if (!"message".equals(ev.get("event").getAsString())) {
            return null;
         }
         String[] p = ev.get("message").getAsString().split(" ");
         if (p.length != 7 || !p[0].equals("1") || !KINDS.containsKey(p[2])) {
            return null;
         }
         Msg m = new Msg(Long.parseLong(p[1]), p[2], Integer.parseInt(p[3]), Integer.parseInt(p[4]), Integer.parseInt(p[5]), Integer.parseInt(p[6]),
            ev.get("time").getAsLong() * 1000L);
         boolean inside = m.x() >= Hollows.MIN && m.x() <= Hollows.MAX && m.z() >= Hollows.MIN && m.z() <= Hollows.MAX && m.y() >= 20 && m.y() <= 200;
         return inside && m.prec() >= 1 && m.prec() <= 9 && Hollows.allowed(m.kind(), m.x(), m.y(), m.z()) ? m : null;
      } catch (Exception e) {
         return null;
      }
   }

   /** Lobbynamen werden wiederverwendet: gleiche Lobby nur, wenn auch die Startzeit passt. */
   static boolean sameLobby(Msg m, long startMin, long now) {
      if (m.startMin() > 0L && startMin > 0L) {
         return Math.abs(m.startMin() - startMin) <= TOLERANCE_MIN;
      }
      return now - m.at() < 2L * 3600000L;
   }

   /** Startminute der Lobby aus der Weltuhr, 0 = unbekannt. */
   static long startMin(long clockTicks, long now) {
      long min = clockTicks / 1200L;
      return clockTicks <= 0L || min > MAX_MIN + 60L ? 0L : now / 60000L - min;
   }

   static void tick(Minecraft mc) {
      if (!Config.D.lobbyShare || !Hollows.inHollows || Hollows.lobby.isEmpty() || mc.level == null) {
         return;
      }
      long now = System.currentTimeMillis();
      if (!Hollows.lobby.equals(lobby)) {
         lobby = Hollows.lobby;
         KNOWN.clear();
         INBOX.clear();
         lastId = "";
         sent = 0;
         nextPoll = 0L;
      }
      long start = startMin(mc.level.getOverworldClockTime(), now);
      Object[] in;
      while ((in = INBOX.poll()) != null) {
         Msg m = (Msg) in[1];
         if (in[0].equals(lobby)) {
            if (sameLobby(m, start, now)) {
               receive(m);
            } else {
               LoggerFactory.getLogger("SkyNet Hollows").info("Shared waypoint of an older lobby ignored: {} (start {}, here {})", m.kind(), m.startMin(), start);
            }
         }
      }
      for (Config.WP w : new ArrayList<>(Config.D.waypoints)) {
         // nur selbst Gefundenes weitergeben, nie Daten aus anderen Quellen
         boolean own = w.auto && (w.from == null || w.from.isEmpty() || Hollows.AUTO.equals(w.from));
         if (own && lobby.equals(w.lobby) && KINDS.containsKey(w.kind) && sent < MAX_SEND) {
            Integer k = KNOWN.get(w.kind);
            if (k == null || k < 4 && w.prec >= 4) {
               KNOWN.put(w.kind, w.prec);
               sent++;
               send(lobby, new Msg(start, w.kind, w.x, w.y, w.z, w.prec, now));
            }
         }
      }
      if (now >= nextPoll && !busy) {
         nextPoll = now + POLL_MS;
         poll(lobby);
      }
   }

   private static void receive(Msg m) {
      Integer k = KNOWN.get(m.kind());
      if (k == null || k < m.prec()) {
         KNOWN.put(m.kind(), m.prec());
      }
      Config.WP have = Hollows.find(m.kind());
      String[] n = KINDS.get(m.kind());
      if (have == null) {
         Config.WP w = new Config.WP(n[0], m.kind(), lobby, m.x(), m.y(), m.z(), (int) Long.parseLong(n[1]), true);
         w.prec = 2;
         w.from = FROM;
         Config.D.waypoints.add(w);
         Config.save();
         HollowsClient.msg(Theme.tr("§b✦ Wegpunkt gefunden: §f", "§b✦ Waypoint found: §f") + n[0] + " §8(" + m.x() + " " + m.y() + " " + m.z() + ")");
      } else if (have.prec <= 2 && m.prec() >= 4) {
         have.x = m.x();
         have.y = m.y();
         have.z = m.z();
         have.prec = 2;
         have.from = FROM;
         Config.save();
      }
   }

   private static HttpRequest.Builder request(String url) {
      return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15)).header("User-Agent", "SkyNet");
   }

   private static void send(String lb, Msg m) {
      POOL.execute(() -> {
         try {
            int code = post(lb, m);
            status = code == 200 ? "ok" : "HTTP " + code;
         } catch (Exception e) {
            status = e.getClass().getSimpleName();
         }
      });
   }

   static int post(String lb, Msg m) throws Exception {
      return HTTP.send(request(topic(lb)).POST(HttpRequest.BodyPublishers.ofString(encode(m))).build(), HttpResponse.BodyHandlers.discarding()).statusCode();
   }

   private static void poll(String lb) {
      busy = true;
      String since = lastId.isEmpty() ? "10h" : lastId;
      POOL.execute(() -> {
         try {
            String body = get(lb, since);
            if (body != null && lb.equals(lobby)) {
               for (Msg m : parseAll(body)) {
                  INBOX.add(new Object[]{lb, m});
               }
               String id = lastId(body);
               if (!id.isEmpty()) {
                  lastId = id;
               }
            }
            status = body == null ? "HTTP" : "ok";
         } catch (Exception e) {
            status = e.getClass().getSimpleName();
         } finally {
            busy = false;
         }
      });
   }

   static String get(String lb, String since) throws Exception {
      HttpResponse<String> r = HTTP.send(request(topic(lb) + "/json?poll=1&since=" + since).GET().build(), HttpResponse.BodyHandlers.ofString());
      return r.statusCode() == 200 ? r.body() : null;
   }

   /** Neueste Meldung je Ort, genaue Angaben vor ungefaehren. */
   static List<Msg> parseAll(String body) {
      Map<String, Msg> best = new HashMap<>();
      for (String line : body.split("\n")) {
         Msg m = parse(line);
         if (m != null) {
            best.merge(m.kind() + "@" + m.startMin() / 30L, m, (a, b) -> a.prec() >= 4 && b.prec() < 4 ? a : b);
         }
      }
      return new ArrayList<>(best.values());
   }

   static String lastId(String body) {
      String id = "";
      for (String line : body.split("\n")) {
         try {
            JsonObject ev = JsonParser.parseString(line).getAsJsonObject();
            if ("message".equals(ev.get("event").getAsString()) && ev.get("id").getAsString().matches("[A-Za-z0-9]{6,20}")) {
               id = ev.get("id").getAsString();
            }
         } catch (Exception ignored) {
         }
      }
      return id;
   }

   private static void kind(String kind, String name, int color) {
      KINDS.put(kind, new String[]{name, String.valueOf(color)});
   }

   static {
      kind("SAPPHIRE", "Sapphire · Lost Precursor City", Crystal.SAPPHIRE.color);
      kind("JADE", "Jade · Mines of Divan", Crystal.JADE.color);
      kind("AMETHYST", "Amethyst · Jungle Temple", Crystal.AMETHYST.color);
      kind("AMBER", "Amber · Goblin Queen's Den", Crystal.AMBER.color);
      kind("TOPAZ", "Topaz · Khazad-dûm (Bal)", Crystal.TOPAZ.color);
      kind("KING", "King Yolkar", -18905);
      kind("ODAWA", "Odawa", -13315175);
      kind("CORLEONE", "Boss Corleone", -303249);
      kind("KEY_GUARDIAN", "Key Guardian", -5796870);
      kind("XALX", "Xalx", -37930);
      kind("FAIRY", "Fairy Grotto", -37930);
      kind("DRAGON", "Golden Dragon · Dragon's Lair", -10390);
      kind("NPC_DOOR", "Kalhuiki Door Guardian · Jungle Temple", Crystal.AMETHYST.color);
      kind("NPC_ROBOT", "Professor Robot · Lost Precursor City", Crystal.SAPPHIRE.color);
   }
}
