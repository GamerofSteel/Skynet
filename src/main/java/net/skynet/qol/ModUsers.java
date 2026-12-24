package net.skynet.qol;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.skynet.Fmt;
import net.skynet.Store;
import org.slf4j.LoggerFactory;

/**
 * SkyNet-Symbol vor dem Namen von Spielern, die den Mod auch benutzen: im Nametag und in der Tabliste.
 * Weg: ntfy.sh (ohne Konto), ein gemeinsamer Briefkasten für alle. Gesendet werden ein Hash der eigenen UUID (für den Nametag)
 * und einer des Namens (für die Tabliste, dort stehen auf Hypixel nur Platzhalter mit Text), keine Lobby.
 * Wer den Namen eines Spielers kennt, kann damit nachsehen, ob er SkyNet benutzt. Genau das macht auch der Mod.
 * Meldung: "1 &lt;UUID-Hash&gt;" mit dem Namens-Hash als Titel. "0 &lt;UUID-Hash&gt;" = abgemeldet, das schickt nur noch 5.0.215.
 */
public final class ModUsers {
   private static String inbox = "https://ntfy.sh/skynet-mod-users-4e81c0d7a6";
   private static final String DETAILS = "https://github.com/GamerofSteel/Skynet#what-skynet-shares";
   /** So lange hebt ntfy.sh eine Meldung auf */
   private static final long KEEP = 12L * 3600000L;
   /** Neu melden, lange bevor die letzte Meldung verfällt */
   private static final long AGAIN = 6L * 3600000L;
   private static final long POLL = 180000L;
   /** Nach einem Weltwechsel früher nachsehen, aber nicht bei jedem Warp */
   private static final long POLL_WORLD = 45000L;
   private static final long RETRY = 600000L;
   /** Länger darf nichts dauern. Das Zeitlimit von HttpRequest gilt nur, bis die Antwort anfängt. */
   private static final long STUCK = 60000L;
   /** Nummer des Hinweis-Textes: höher setzen, wenn mehr gesendet wird, dann kommt er einmal neu */
   private static final long NOTICE = 2L;
   private static final int MAX_USERS = 50000;
   private static final int MAX_BODY = 8 << 20;
   private static final Pattern MSG = Pattern.compile("([01]) ([0-9a-f]{20})");
   private static final Pattern HASH = Pattern.compile("[0-9a-f]{20}");
   private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{6,32}");
   /** Spielerzeile der Hypixel-Tabliste: "[312] Name ⚔", im Dungeon "[312] [MVP+] Name ⚔ (Mage XLVI)" */
   private static final Pattern ROW = Pattern.compile("\\[\\d{1,4}] (?:\\[[^\\]]{1,20}] )?(\\w{1,16})(?!\\w).*");
   private static final Component BADGE = Component.literal("\uE5A1")
      .withStyle(Style.EMPTY.withColor(0xFFFFFF).withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("skynet", "badge"))));
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
   private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "SkyNet Mod Users");
      t.setDaemon(true);
      return t;
   });

   /** UUID-Hash → neueste Meldung. Nur im POOL-Thread. */
   private static final Map<String, Seen> SEEN = new HashMap<>();
   private static String lastId = "";
   private static volatile Known known = Known.of(Set.of(), Set.of());
   private static volatile String pollState = "–";
   private static volatile String postState = "–";
   private static volatile boolean polling;
   private static volatile boolean posting;
   private static volatile boolean tagDrawn;
   private static volatile boolean rowDrawn;
   private static volatile long blockedUntil;
   /** Eigene Meldung liegt im Briefkasten: andere können das Symbol sehen */
   private static boolean listed;
   private static Future<?> pollJob;
   private static Future<?> postJob;
   private static Object level;
   private static long levelAt;
   private static long lastPoll;
   private static long nextPoll;
   private static long postAt;
   private static long nextPost;
   private static int ticks;

   private ModUsers() {
   }

   /** Eine Meldung: Zeit, an oder abgemeldet, Hash des Namens (leer bei 5.0.215) */
   private record Seen(long at, boolean on, String name) {
      /** Meldungen kommen manchmal vertauscht oder doppelt: die neuere gewinnt, bei gleicher Sekunde das Abmelden */
      static Seen newer(Seen a, Seen b) {
         if (a.at != b.at) {
            return a.at > b.at ? a : b;
         }
         return a.on != b.on ? a.on ? b : a : a.name.isEmpty() ? b : a;
      }
   }

   /** Bekannte Hashes, dazu je Spieler das Ergebnis, damit beim Zeichnen nichts gerechnet wird. */
   private record Known(Set<String> ids, Set<String> names, Map<UUID, Boolean> askedId, Map<String, Boolean> askedName) {
      static Known of(Set<String> ids, Set<String> names) {
         return new Known(ids, names, new ConcurrentHashMap<>(), new ConcurrentHashMap<>());
      }

      boolean has(UUID id) {
         if (id == null || id.version() != 4 || this.ids.isEmpty()) {
            return false; // NPCs haben auf Hypixel keine Version-4-UUID
         }
         Boolean b = this.askedId.get(id);
         if (b == null) {
            b = this.ids.contains(hash(id));
            this.askedId.put(id, b);
         }
         return b;
      }

      boolean has(String name) {
         if (name == null || this.names.isEmpty()) {
            return false;
         }
         Boolean b = this.askedName.get(name);
         if (b == null) {
            b = this.names.contains(hash(name));
            this.askedName.put(name, b);
         }
         return b;
      }
   }

   static String hash(UUID id) {
      return sha("skynet-user:" + id.toString().replace("-", ""));
   }

   static String hash(String name) {
      return sha("skynet-name:" + name);
   }

   private static String sha(String s) {
      try {
         return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)), 0, 10);
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }

   /** Nametag eines Spielers (NameTagMixin) */
   public static Component mark(UUID id, Component name) {
      tagDrawn = true;
      return name != null && known.has(id) ? badge(name) : name;
   }

   /** Zeile der Tabliste, nur beim Zeichnen (TabListMixin): SkyHanni und SkyNet selbst lesen weiter den Text ohne Symbol. */
   public static Component markRow(PlayerInfo row, Component text) {
      rowDrawn = true;
      return text != null && uses(row) ? badge(text) : text;
   }

   private static Component badge(Component name) {
      return Component.empty().append(BADGE).append(" ").append(name);
   }

   /** Der eigene Name bekommt das Symbol, sobald die eigene Meldung raus ist: so sieht man, dass andere es sehen können. */
   private static boolean uses(PlayerInfo row) {
      String name = rowName(row);
      if (name != null && name.equalsIgnoreCase(Minecraft.getInstance().getUser().getName())) {
         return listed;
      }
      return known.has(name) || known.has(row.getProfile().id());
   }

   /** Spielername einer Tablisten-Zeile oder null. Auf Hypixel sind die Zeilen Platzhalter, der Name steht hinter dem Level. */
   static String rowName(PlayerInfo row) {
      Component c = row.getTabListDisplayName();
      if (c == null) {
         return row.getProfile().name();
      }
      Matcher m = ROW.matcher(Gui.strip(c.getString()));
      return m.matches() ? m.group(1) : null;
   }

   static void tick(Minecraft mc) {
      if (++ticks % 20 != 0) {
         return;
      }
      long now = System.currentTimeMillis();
      unstick(now);
      if (mc.level == null || mc.player == null || mc.getConnection() == null) {
         level = null;
         return;
      }
      if (mc.level != level) {
         level = mc.level;
         levelAt = now;
         nextPoll = Math.min(nextPoll, Math.max(now, lastPoll + POLL_WORLD));
      }
      if (now - levelAt < 5000L || !onHypixel(mc)) {
         return;
      }
      Store.State s = Store.S;
      UUID me = mc.getUser().getProfileId();
      if (me != null && me.version() == 4) {
         String mine = hash(me) + " " + hash(mc.getUser().getName());
         long ago = now - s.modUsersSentAt;
         listed = mine.equals(s.modUsersSentFor) && ago >= 0L && ago < KEEP;
         if (!posting && now >= nextPost) {
            if (s.modUsersNotice < NOTICE) {
               // erst sagen, was gesendet wird, dann erst senden
               s.modUsersNotice = NOTICE;
               Store.save();
               nextPost = now + 60000L;
               notice(mc);
            } else if (!listed || ago >= AGAIN) {
               postAt = now;
               post(mine);
            }
         }
      }
      if (!polling && now >= nextPoll && now >= blockedUntil && others(mc)) {
         lastPoll = now;
         nextPoll = now + POLL;
         poll();
      }
   }

   /** Verbindung hängt (Standby, Funkloch): abbrechen, sonst kommt bis zum Neustart nichts mehr durch. */
   private static void unstick(long now) {
      if (polling && now - lastPoll > STUCK) {
         pollJob.cancel(true);
         polling = false;
         pollState = "Timeout";
      }
      if (posting && now - postAt > STUCK) {
         postJob.cancel(true);
         posting = false;
         postState = "Timeout";
         nextPost = now + RETRY;
      }
   }

   private static boolean onHypixel(Minecraft mc) {
      return Gui.inSkyBlock() || mc.getCurrentServer() != null && mc.getCurrentServer().ip != null
         && mc.getCurrentServer().ip.toLowerCase(Locale.ROOT).contains("hypixel.net");
   }

   /** Andere Spieler in der Nähe oder in der Tabliste? Allein auf der Insel muss niemand nachsehen. */
   private static boolean others(Minecraft mc) {
      for (Player p : mc.level.players()) {
         if (p != mc.player && p.getUUID().version() == 4) {
            return true;
         }
      }
      String me = mc.getUser().getName();
      for (PlayerInfo row : mc.getConnection().getListedOnlinePlayers()) {
         String n = rowName(row);
         if (n != null && !n.equalsIgnoreCase(me)) {
            return true;
         }
      }
      return false;
   }

   private static HttpRequest.Builder request(String path) {
      return HttpRequest.newBuilder(URI.create(inbox + path)).timeout(Duration.ofSeconds(20L)).header("User-Agent", "SkyNet");
   }

   /** @param mine "UUID-Hash Namens-Hash" */
   private static void post(String mine) {
      posting = true;
      String[] h = mine.split(" ");
      postJob = POOL.submit(() -> {
         int code = 0;
         String err = "";
         try {
            code = HTTP.send(request("").header("Firebase", "no").header("Title", h[1]).POST(HttpRequest.BodyPublishers.ofString("1 " + h[0])).build(),
               HttpResponse.BodyHandlers.discarding()).statusCode();
         } catch (Exception e) {
            err = e.getClass().getSimpleName();
         }
         boolean ok = code == 200;
         postState = ok ? "ok" : code == 0 ? err : "HTTP " + code;
         Minecraft.getInstance().execute(() -> {
            long now = System.currentTimeMillis();
            if (ok) {
               Store.S.modUsersSentFor = mine;
               Store.S.modUsersSentAt = now;
               Store.save();
               nextPost = now + 5000L;
            } else {
               nextPost = now + RETRY; // nicht als gesendet merken
            }
            posting = false;
         });
      });
   }

   private static void poll() {
      polling = true;
      pollJob = POOL.submit(() -> {
         try {
            HttpResponse<InputStream> r = HTTP.send(request("/json?poll=1&since=" + (lastId.isEmpty() ? "12h" : lastId)).GET().build(),
               HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = r.body()) {
               if (r.statusCode() == 200) {
                  read(new String(in.readNBytes(MAX_BODY), StandardCharsets.UTF_8), System.currentTimeMillis());
                  pollState = "ok";
               } else {
                  pollState = "HTTP " + r.statusCode();
                  blockedUntil = System.currentTimeMillis() + RETRY;
               }
            }
         } catch (Exception e) {
            pollState = e.getClass().getSimpleName();
         } finally {
            polling = false;
         }
      });
   }

   /** Antwort von ntfy: eine JSON-Zeile je Meldung. Jeder könnte dort schreiben, deshalb zählt nur das genaue Format. */
   static void read(String body, long now) {
      for (String line : body.split("\n")) {
         if (line.isBlank()) {
            continue;
         }
         try {
            JsonObject o = JsonParser.parseString(line).getAsJsonObject();
            if (!"message".equals(o.get("event").getAsString())) {
               continue;
            }
            String id = o.get("id").getAsString();
            if (ID.matcher(id).matches()) {
               lastId = id;
            }
            Matcher m = MSG.matcher(o.get("message").getAsString());
            if (m.matches() && (SEEN.size() < MAX_USERS || SEEN.containsKey(m.group(2)))) {
               String title = o.has("title") ? o.get("title").getAsString() : "";
               SEEN.merge(m.group(2), new Seen(o.get("time").getAsLong() * 1000L, m.group(1).equals("1"), HASH.matcher(title).matches() ? title : ""), Seen::newer);
            }
         } catch (RuntimeException ignored) {
            // kaputte Zeile
         }
      }
      SEEN.values().removeIf(x -> now - x.at() > KEEP);
      Set<String> ids = new HashSet<>();
      Set<String> names = new HashSet<>();
      SEEN.forEach((h, x) -> {
         if (x.on()) {
            ids.add(h);
            if (!x.name().isEmpty()) {
               names.add(x.name());
            }
         }
      });
      if (!ids.equals(known.ids()) || !names.equals(known.names())) {
         known = Known.of(ids, names);
      }
   }

   private static void notice(Minecraft mc) {
      String tip = Fmt.tr("Mehr wird für das Symbol nicht gesendet, auch nicht deine Lobby.\nWer deinen Namen kennt, kann nachsehen, ob du SkyNet benutzt.\n§eKlick: alles, was SkyNet teilt",
         "Nothing else is sent for the symbol, not even your lobby.\nAnyone who knows your name can check whether you use SkyNet.\n§eClick: everything SkyNet shares");
      mc.player.sendSystemMessage(Component.literal("§6[SkyNet] §7" + Fmt.tr("Spieler mit SkyNet haben jetzt ", "Players with SkyNet now have ")).append(BADGE)
         .append(Component.literal("§7" + Fmt.tr(" vor dem Namen, über dem Kopf und in der Tabliste. Andere sehen es auch bei dir. Dafür sendet SkyNet einen Hash deiner Spieler-ID und deines Namens über ntfy.sh. ",
            " in front of their name, above the head and in the tab list. Others see it on you too. For this SkyNet sends a hash of your player ID and your name through ntfy.sh. ")))
         .append(Component.literal("§e§n[Details]").withStyle(st -> st.withClickEvent(new ClickEvent.OpenUrl(URI.create(DETAILS)))
            .withHoverEvent(new HoverEvent.ShowText(Component.literal("§7" + tip))))));
   }

   private static void say(String text) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.sendSystemMessage(Component.literal("§6[SkyNet] §7" + text));
      }
   }

   /** /skynet users: wer hier SkyNet benutzt, und ob Lesen, Senden, Nametag und Tabliste funktionieren. */
   private static void info() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || mc.getConnection() == null) {
         return;
      }
      Known k = known;
      String me = mc.getUser().getName();
      Set<String> here = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
      int rows = 0;
      String own = "";
      for (PlayerInfo row : mc.getConnection().getListedOnlinePlayers()) {
         String n = rowName(row);
         if (n != null) {
            rows++;
            if (n.equalsIgnoreCase(me)) {
               own = "ok";
            } else if (uses(row)) {
               here.add(n);
            }
         } else if (own.isEmpty() && row.getTabListDisplayName().getString().contains(me)) {
            own = row.getTabListDisplayName().getString();
         }
      }
      for (PlayerInfo p : mc.getConnection().getOnlinePlayers()) {
         if (k.has(p.getProfile().id())) {
            here.add(p.getProfile().name());
         }
      }
      for (Player p : mc.level.players()) {
         if (k.has(p.getUUID())) {
            here.add(p.getGameProfile().name());
         }
      }
      here.remove(me);
      if (!own.equals("ok") && !own.isEmpty()) { // anderes Format als gedacht: eigene Zeile ins Log, damit man es anpassen kann
         LoggerFactory.getLogger("SkyNet").info("[SkyNet] Unknown tab list row: {}", own);
      }
      say(here.isEmpty() ? Fmt.tr("Hier benutzt gerade sonst niemand SkyNet.", "Nobody else here is using SkyNet right now.")
         : Fmt.tr("Benutzen hier auch SkyNet: ", "Also using SkyNet here: ") + "§f" + String.join("§7, §f", here.stream().limit(20L).toList()) + (here.size() > 20 ? " §7+" + (here.size() - 20) : ""));
      say(Fmt.tr("Gesehen in den letzten 12 h: ", "Seen in the last 12 h: ") + "§f" + k.ids().size() + "§7 · " + Fmt.tr("Dein Symbol: ", "Your symbol: ")
         + (listed ? "§a" + Fmt.tr("für andere sichtbar", "visible to others") : "§e" + Fmt.tr("noch nicht gesendet", "not sent yet")));
      say("§8" + Fmt.tr("Lesen ", "Read ") + pollState + " · " + Fmt.tr("Senden ", "Send ") + postState + " · Nametag " + (tagDrawn ? "ok" : "–") + " · " + Fmt.tr("Tabliste ", "Tab list ")
         + (rowDrawn ? "ok" : "–") + " (" + rows + Fmt.tr(" Spieler", " players") + (own.equals("ok") ? "" : Fmt.tr(", du fehlst", ", you are missing")) + ")");
   }

   static void register() {
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynet").then(ClientCommands.literal("users").executes(c -> {
         info();
         return 1;
      }))));
   }
}
