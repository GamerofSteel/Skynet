package net.skynet.slayer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.skynet.common.Party;

public final class PlayerXp {
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();
   private static final Map<String, Map<SlayerType, Long>> BY_NAME = new ConcurrentHashMap<>();
   private static final Map<String, SlayerType> DOING = new ConcurrentHashMap<>();
   private static final Map<UUID, Long> FETCHED = new ConcurrentHashMap<>();
   private static volatile long lastRequest = 0L;
   private static volatile long apiBlockedUntil = 0L;
   public static volatile String apiStatus = "";
   private static final Pattern PARTY_XP = Pattern.compile("^Party > (?:\\[[^\\]]+\\] )?([A-Za-z0-9_]{1,16})\\s*[^:]*: \\[SkyNet\\] XP ([A-Z]+) (\\d{1,15})$");
   private static long lastSent = 0L;
   private static String lastSentKey = "";

   private PlayerXp() {
   }

   public static void share(SlayerType t) {
      if (t != null && Config.D.partySend && Config.D.xpTags && Party.in) {
         Config.Stat s = Config.stat(t);
         if (s.xp >= 0L) {
            long now = System.currentTimeMillis();
            String key = t.name();
            if (!key.equals(lastSentKey) || now - lastSent >= 300000L) {
               lastSent = now;
               lastSentKey = key;
               Minecraft mc = Minecraft.getInstance();
               if (mc.getConnection() != null) {
                  try {
                     mc.getConnection().sendCommand("pc [SkyNet] XP " + t.name() + " " + s.xp);
                  } catch (Exception var7) {
                  }
               }
            }
         }
      }
   }

   public static boolean onChat(String line) {
      if (line.startsWith("Party >") && line.contains("[SkyNet] XP ")) {
         Matcher m = PARTY_XP.matcher(line.trim());
         if (!m.matches()) {
            return false;
         }

         SlayerType t;
         try {
            t = SlayerType.valueOf(m.group(2));
         } catch (Exception e) {
            return true;
         }

         String n = m.group(1).toLowerCase(Locale.ROOT);
         BY_NAME.computeIfAbsent(n, k -> new ConcurrentHashMap<>()).put(t, Long.parseLong(m.group(3)));
         DOING.put(n, t);
         return true;
      } else {
         return false;
      }
   }

   public static long xp(Player p, SlayerType t) {
      Minecraft mc = Minecraft.getInstance();
      if (p == mc.player) {
         return Config.stat(t).xp;
      }

      Map<SlayerType, Long> m = BY_NAME.get(p.getName().getString().toLowerCase(Locale.ROOT));
      if (m == null || !m.containsKey(t)) {
         request(p);
      }

      return m == null ? -1L : m.getOrDefault(t, -1L);
   }

   public static SlayerType doing(Player p) {
      Minecraft mc = Minecraft.getInstance();
      String n = p.getName().getString();

      for (Entities.Target tg : Entities.targets) {
         if (tg.kind != Entities.Kind.MINIBOSS && tg.type != null && tg.owner.equalsIgnoreCase(n)) {
            return tg.type;
         }
      }

      if (p == mc.player) {
         return Slayer.type != null ? Slayer.type : Slayer.lastType;
      } else {
         SlayerType d = DOING.get(n.toLowerCase(Locale.ROOT));
         if (d != null) {
            return d;
         } else {
            return Slayer.type != null ? Slayer.type : Slayer.lastType;
         }
      }
   }

   private static void request(Player p) {
      UUID id = p.getUUID();
      if (id.version() == 4) {
         long now = System.currentTimeMillis();
         Long last = FETCHED.get(id);
         if (last == null || now - last >= 900000L) {
            if (now >= apiBlockedUntil && now - lastRequest >= 1200L) {
               lastRequest = now;
               FETCHED.put(id, now);
               String name = p.getName().getString().toLowerCase(Locale.ROOT);
               String uuid = id.toString().replace("-", "");
               CompletableFuture.runAsync(
                  () -> {
                     try {
                        HttpResponse<String> r = HTTP.send(
                           HttpRequest.newBuilder(URI.create("https://sky.coflnet.com/api/profile/" + uuid + "/auto"))
                              .header("User-Agent", "SkyNet-Mod/2.0")
                              .header("Accept", "application/json")
                              .timeout(Duration.ofSeconds(20L))
                              .GET()
                              .build(),
                           BodyHandlers.ofString()
                        );
                        if (r.statusCode() == 429) {
                           apiStatus = "Rate-Limit";
                           apiBlockedUntil = System.currentTimeMillis() + 60000L;
                           FETCHED.remove(id);
                           return;
                        }

                        if (r.statusCode() != 200) {
                           apiStatus = "HTTP " + r.statusCode();
                           FETCHED.put(id, System.currentTimeMillis() - 720000L);
                           return;
                        }

                        JsonElement root = JsonParser.parseString(r.body());
                        if (!root.isJsonObject()) {
                           return;
                        }

                        JsonObject o = root.getAsJsonObject();
                        JsonObject bosses = o.has("slayer") && o.get("slayer").isJsonObject() ? o.getAsJsonObject("slayer") : null;
                        bosses = bosses != null && bosses.has("slayer_bosses") && bosses.get("slayer_bosses").isJsonObject()
                           ? bosses.getAsJsonObject("slayer_bosses")
                           : null;
                        Map<SlayerType, Long> map = BY_NAME.computeIfAbsent(name, k -> new ConcurrentHashMap<>());

                        for (SlayerType t : SlayerType.values()) {
                           String key = t.mob.toLowerCase(Locale.ROOT);
                           JsonObject b = bosses != null && bosses.has(key) && bosses.get(key).isJsonObject() ? bosses.getAsJsonObject(key) : null;
                           map.put(t, b != null && b.has("xp") && !b.get("xp").isJsonNull() ? b.get("xp").getAsLong() : 0L);
                        }

                        apiStatus = "ok";
                     } catch (Exception e) {
                        apiStatus = "Error: " + e.getClass().getSimpleName();
                     }
                  }
               );
            }
         }
      }
   }

   public static int level(SlayerType t, long xp) {
      int lv = 0;

      for (long need : t.levels()) {
         if (xp >= need) {
            lv++;
         }
      }

      return lv;
   }
}
