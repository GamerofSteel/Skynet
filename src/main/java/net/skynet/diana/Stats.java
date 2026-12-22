package net.skynet.diana;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Stats {
   private static final Pattern COINS = Pattern.compile("^[^:]*You dug out ([\\d,]{1,15}) coins!");
   private static final long IDLE = 120000L;
   public static int sBurrows;
   public static int sChains;
   public static int sMobs;
   public static long sCoins;
   public static long activeMs;
   public static long lastAt;
   public static final Map<MythMob, Integer> S_KILLS = new EnumMap<>(MythMob.class);

   static {
      net.skynet.common.Sessions.listen("diana", on -> {
         activeMs = active();
         lastAt = 0L;
      });
   }

   private Stats() {
   }

   private static void touch() {
      if (!run()) {
         return;
      }
      long now = System.currentTimeMillis();
      if (lastAt > 0L) {
         activeMs = activeMs + Math.min(now - lastAt, 120000L);
      }

      lastAt = now;
   }

   private static boolean run() {
      return !net.skynet.common.Sessions.paused("diana");
   }

   public static long active() {
      long now = System.currentTimeMillis();
      return activeMs + (lastAt > 0L ? Math.min(now - lastAt, 120000L) : 0L);
   }

   public static void burrow() {
      touch();
      if (run()) {
         sBurrows++;
      }
   }

   public static void chain() {
      if (run()) {
         sChains++;
      }
   }

   public static void mob(MythMob t) {
      touch();
      if (run()) {
         sMobs++;
         S_KILLS.merge(t, 1, Integer::sum);
      }

      for (MythMob r : MythMob.values()) {
         if (r.elusive()) {
            Config.D.since.merge(r.name(), 1, Integer::sum);
         }
      }

      if (t.elusive()) {
         int was = Config.D.since.getOrDefault(t.name(), 0);
         Config.D.lastSince.put(t.name(), Math.max(0, was - 1));
         Config.D.since.put(t.name(), 0);
      }
   }

   public static void onChat(String raw) {
      Matcher m = COINS.matcher(Theme.strip(raw));
      if (m.find()) {
         long c = Long.parseLong(m.group(1).replace(",", ""));
         if (run()) {
            sCoins += c;
         }
         Config.D.coins += c;
         Config.save();
      }
   }

   public static int since(MythMob t) {
      return Config.D.since.getOrDefault(t.name(), 0);
   }

   public static String perHour(int n) {
      long ms = active();
      return ms >= 60000L && n != 0 ? String.valueOf(Math.round(n * 3600000.0 / ms)) : "–";
   }

   public static String coins(long c) {
      if (c >= 1000000000L) {
         return String.format(Locale.ROOT, "%.2fB", c / 1.0E9);
      } else if (c >= 1000000L) {
         return String.format(Locale.ROOT, "%.2fM", c / 1000000.0);
      } else {
         return c >= 10000L ? String.format(Locale.ROOT, "%.1fk", c / 1000.0) : String.valueOf(c);
      }
   }

   public static void reset() {
      net.skynet.common.Sessions.clear("diana");
      sMobs = 0;
      sChains = 0;
      sBurrows = 0;
      lastAt = 0L;
      activeMs = 0L;
      sCoins = 0L;
      S_KILLS.clear();
   }
}
