package net.skynet.qol;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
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
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.skynet.Fmt;
import net.skynet.Store;

/**
 * SkyNet-Symbol im Nametag von Spielern, die den Mod auch benutzen.
 * Weg: ntfy.sh (ohne Konto), ein gemeinsamer Briefkasten für alle. Gesendet wird nur ein Hash der eigenen UUID, kein Name, keine Lobby.
 * Wer die UUID eines Spielers kennt, kann damit nachsehen, ob er SkyNet benutzt. Genau das macht auch der Mod.
 * Meldung: "1 &lt;Hash&gt;" = benutzt SkyNet, "0 &lt;Hash&gt;" = hat die Anzeige abgeschaltet.
 */
public final class ModUsers {
   private static String inbox = "https://ntfy.sh/skynet-mod-users-4e81c0d7a6";
   /** So lange hebt ntfy.sh eine Meldung auf */
   private static final long KEEP = 12L * 3600000L;
   /** Neu melden, lange bevor die letzte Meldung verfällt */
   private static final long AGAIN = 6L * 3600000L;
   private static final long POLL = 180000L;
   /** Nach einem Weltwechsel früher nachsehen, aber nicht bei jedem Warp */
   private static final long POLL_WORLD = 45000L;
   private static final long RETRY = 600000L;
   private static final int MAX_USERS = 50000;
   private static final int MAX_BODY = 8 << 20;
   private static final Pattern MSG = Pattern.compile("([01]) ([0-9a-f]{20})");
   private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{6,32}");
   private static final Component BADGE = Component.literal("\uE5A1")
      .withStyle(Style.EMPTY.withColor(0xFFFFFF).withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("skynet", "badge"))));
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).build();
   private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "SkyNet Mod Users");
      t.setDaemon(true);
      return t;
   });

   /** Hash → Zeit der letzten Meldung, negativ = abgemeldet. Nur im POOL-Thread. */
   private static final Map<String, Long> SEEN = new HashMap<>();
   private static String lastId = "";
   private static volatile Known known = new Known(Set.of(), new ConcurrentHashMap<>());
   private static volatile String pollState = "–";
   private static volatile String postState = "–";
   private static volatile boolean polling;
   private static volatile boolean posting;
   private static volatile boolean hooked;
   private static volatile long blockedUntil;
   private static Object level;
   private static long levelAt;
   private static long lastPoll;
   private static long nextPoll;
   private static long nextPost;
   private static int ticks;

   private ModUsers() {
   }

   /** Bekannte Hashes, dazu je Spieler das Ergebnis, damit beim Zeichnen nichts gerechnet wird. */
   private record Known(Set<String> hashes, Map<UUID, Boolean> asked) {
      boolean has(UUID id) {
         if (id == null || id.version() != 4 || this.hashes.isEmpty()) {
            return false; // NPCs haben auf Hypixel keine Version-4-UUID
         }
         Boolean b = this.asked.get(id);
         if (b == null) {
            b = this.hashes.contains(hash(id));
            this.asked.put(id, b);
         }
         return b;
      }
   }

   static String hash(UUID id) {
      try {
         byte[] h = MessageDigest.getInstance("SHA-256").digest(("skynet-user:" + id.toString().replace("-", "").toLowerCase(Locale.ROOT)).getBytes(StandardCharsets.UTF_8));
         return HexFormat.of().formatHex(h, 0, 10);
      } catch (NoSuchAlgorithmException e) {
         throw new IllegalStateException(e);
      }
   }

   /** Nametag eines Spielers (NameTagMixin): Symbol vor den Namen, wenn er SkyNet benutzt. */
   public static Component mark(UUID id, Component name) {
      hooked = true;
      return name != null && Store.S.showModUsers && known.has(id) ? Component.empty().append(BADGE).append(" ").append(name) : name;
   }

   static void tick(Minecraft mc) {
      if (++ticks % 20 != 0) {
         return;
      }
      if (mc.level == null || mc.player == null) {
         level = null;
         return;
      }
      long now = System.currentTimeMillis();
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
      if (me != null && me.version() == 4 && !posting && now >= nextPost) {
         String mine = hash(me);
         long ago = now - s.modUsersSentAt;
         boolean listed = mine.equals(s.modUsersSentFor) && ago >= 0L && ago < KEEP;
         if (!s.showModUsers) {
            if (listed) {
               post(false, mine); // abgeschaltet: austragen, sonst sehen es andere noch bis zu 12 h
            }
         } else if (s.modUsersToldAt == 0L) {
            // erst sagen, was gesendet wird, dann erst senden: so bleibt Zeit zum Abschalten
            s.modUsersToldAt = now;
            Store.save();
            nextPost = now + 60000L;
            notice(mc);
         } else if (!listed || ago >= AGAIN) {
            post(true, mine);
         }
      }
      if (s.showModUsers && !polling && now >= nextPoll && now >= blockedUntil && others(mc)) {
         lastPoll = now;
         nextPoll = now + POLL;
         poll();
      }
   }

   private static boolean onHypixel(Minecraft mc) {
      return Gui.inSkyBlock() || mc.getCurrentServer() != null && mc.getCurrentServer().ip != null
         && mc.getCurrentServer().ip.toLowerCase(Locale.ROOT).contains("hypixel.net");
   }

   /** Andere echte Spieler in der Nähe? Allein auf der Insel muss niemand nachsehen. */
   private static boolean others(Minecraft mc) {
      for (Player p : mc.level.players()) {
         if (p != mc.player && p.getUUID().version() == 4) {
            return true;
         }
      }
      return false;
   }

   private static HttpRequest.Builder request(String path) {
      return HttpRequest.newBuilder(URI.create(inbox + path)).timeout(Duration.ofSeconds(20L)).header("User-Agent", "SkyNet");
   }

   private static void post(boolean on, String mine) {
      posting = true;
      POOL.execute(() -> {
         int code = 0;
         String err = "";
         try {
            code = HTTP.send(request("").header("Firebase", "no").POST(HttpRequest.BodyPublishers.ofString((on ? "1 " : "0 ") + mine)).build(),
               HttpResponse.BodyHandlers.discarding()).statusCode();
         } catch (Exception e) {
            err = e.getClass().getSimpleName();
         }
         boolean ok = code == 200;
         postState = ok ? "ok" : code == 0 ? err : "HTTP " + code;
         Minecraft.getInstance().execute(() -> {
            long now = System.currentTimeMillis();
            if (ok) {
               Store.S.modUsersSentFor = on ? mine : "";
               Store.S.modUsersSentAt = on ? now : 0L;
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
      POOL.execute(() -> {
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

   /**
    * Antwort von ntfy: eine JSON-Zeile je Meldung. Jeder könnte dort schreiben, deshalb zählt nur das genaue Format.
    * Meldungen kommen manchmal vertauscht oder doppelt: die neuere gewinnt, bei gleicher Sekunde das Abmelden.
    */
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
               long at = o.get("time").getAsLong() * 1000L;
               SEEN.merge(m.group(2), m.group(1).equals("1") ? at : -at,
                  (a, b) -> Math.abs(b) > Math.abs(a) || Math.abs(b) == Math.abs(a) && b < 0L ? b : a);
            }
         } catch (RuntimeException ignored) {
            // kaputte Zeile
         }
      }
      SEEN.values().removeIf(t -> now - Math.abs(t) > KEEP);
      Set<String> on = new HashSet<>();
      SEEN.forEach((h, t) -> {
         if (t > 0L) {
            on.add(h);
         }
      });
      if (!on.equals(known.hashes())) {
         known = new Known(on, new ConcurrentHashMap<>());
      }
   }

   private static void set(boolean on) {
      Store.S.showModUsers = on;
      if (on && Store.S.modUsersToldAt == 0L) {
         Store.S.modUsersToldAt = System.currentTimeMillis();
      }
      nextPost = 0L;
      Store.save();
      say(on ? Fmt.tr("SkyNet-Symbole sind an. Andere sehen deins in ein paar Minuten.", "SkyNet symbols are on. Others see yours in a few minutes.")
         : Fmt.tr("SkyNet-Symbole sind aus. Deins verschwindet bei anderen in ein paar Minuten.", "SkyNet symbols are off. Yours disappears for others in a few minutes."), null);
   }

   private static void notice(Minecraft mc) {
      mc.player.sendSystemMessage(Component.literal("§6[SkyNet] §7" + Fmt.tr("Neu: Spieler mit SkyNet haben jetzt ", "New: players with SkyNet now have ")).append(BADGE)
         .append(Component.literal("§7" + Fmt.tr(" im Nametag. Andere sehen es auch bei dir. ", " in their name tag. Others see it on you too. "))).append(button(false)));
   }

   private static Component button(boolean on) {
      String tip = on ? Fmt.tr("Symbole wieder anzeigen", "Show the symbols again")
         : Fmt.tr("Gesendet wird nur ein Hash deiner Spieler-ID über ntfy.sh, kein Name und keine Lobby.\nWer deine Spieler-ID kennt, kann damit nachsehen, ob du SkyNet benutzt.",
            "Only a hash of your player ID is sent through ntfy.sh, no name and no lobby.\nAnyone who knows your player ID can check whether you use SkyNet.");
      return Component.literal(on ? "§a§n[" + Fmt.tr("Einschalten", "Turn on") + "]" : "§e§n[" + Fmt.tr("Ausschalten", "Turn off") + "]")
         .withStyle(st -> st.withClickEvent(new ClickEvent.RunCommand("/skynet users " + (on ? "on" : "off"))).withHoverEvent(new HoverEvent.ShowText(Component.literal("§7" + tip))));
   }

   private static void say(String text, Component end) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         MutableComponent c = Component.literal("§6[SkyNet] §7" + text);
         mc.player.sendSystemMessage(end == null ? c : c.append(Component.literal(" ")).append(end));
      }
   }

   /** /skynet users: wer hier SkyNet benutzt, und ob Lesen, Senden und Nametag funktionieren. */
   private static void info() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || mc.getConnection() == null) {
         return;
      }
      if (!Store.S.showModUsers) {
         say(Fmt.tr("SkyNet-Symbole sind aus.", "SkyNet symbols are off."), button(true));
         return;
      }
      Known k = known;
      UUID me = mc.getUser().getProfileId();
      Set<String> here = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
      for (PlayerInfo p : mc.getConnection().getOnlinePlayers()) {
         add(here, k, me, p.getProfile());
      }
      for (Player p : mc.level.players()) {
         add(here, k, me, p.getGameProfile());
      }
      String names = String.join("§7, §f", here.stream().limit(20L).toList()) + (here.size() > 20 ? " §7+" + (here.size() - 20) : "");
      say(here.isEmpty() ? Fmt.tr("Hier benutzt gerade sonst niemand SkyNet.", "Nobody else here is using SkyNet right now.")
         : Fmt.tr("Benutzen hier auch SkyNet: ", "Also using SkyNet here: ") + "§f" + names, null);
      long sent = Store.S.modUsersSentAt;
      boolean listed = sent > 0L && System.currentTimeMillis() - sent < KEEP;
      say(Fmt.tr("Gesehen in den letzten 12 h: ", "Seen in the last 12 h: ") + "§f" + k.hashes().size() + "§7 · " + (listed
         ? Fmt.tr("Dein Symbol: ", "Your symbol: ") + "§a" + Fmt.tr("für andere sichtbar", "visible to others")
         : Fmt.tr("Dein Symbol: ", "Your symbol: ") + "§e" + Fmt.tr("noch nicht gesendet", "not sent yet")), button(false));
      say("§8" + Fmt.tr("Lesen ", "Read ") + pollState + " · " + Fmt.tr("Senden ", "Send ") + postState + " · Nametag " + (hooked ? "ok" : "–"), null);
   }

   private static void add(Set<String> out, Known k, UUID me, GameProfile p) {
      if (p != null && p.name() != null && !p.id().equals(me) && k.has(p.id())) {
         out.add(p.name());
      }
   }

   static void register() {
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynet").then(ClientCommands.literal("users").executes(c -> {
         info();
         return 1;
      }).then(ClientCommands.literal("on").executes(c -> {
         set(true);
         return 1;
      })).then(ClientCommands.literal("off").executes(c -> {
         set(false);
         return 1;
      })))));
   }
}
