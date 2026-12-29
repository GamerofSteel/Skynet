package net.skynet.slayer;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.skynet.common.Party;

/**
 * Slayer-XP über den Köpfen: die eigene aus dem Chat, die der Party-Mitglieder aus ihrer Party-Nachricht (nur wer SkyNet hat).
 * Von anderen Spielern werden keine Profile abgefragt.
 */
public final class PlayerXp {
   private static final Map<String, Map<SlayerType, Long>> BY_NAME = new ConcurrentHashMap<>();
   private static final Map<String, SlayerType> DOING = new ConcurrentHashMap<>();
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
