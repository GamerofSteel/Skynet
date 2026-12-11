package net.skynet.hollows;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.skynet.hollows.Config.WP;

public final class SharedWaypoints {
   private static final List<SharedWaypoints.Key> KEYS = List.of(
      new SharedWaypoints.Key(new String[]{"precursor", "sapphire", "professor", "robot"}, "SAPPHIRE", "Sapphire · Lost Precursor City", Crystal.SAPPHIRE.color),
      new SharedWaypoints.Key(new String[]{"divan", "jade", "keeper"}, "JADE", "Jade · Mines of Divan", Crystal.JADE.color),
      new SharedWaypoints.Key(new String[]{"temple", "amethyst"}, "AMETHYST", "Amethyst · Jungle Temple", Crystal.AMETHYST.color),
      new SharedWaypoints.Key(new String[]{"queen", "amber"}, "AMBER", "Amber · Goblin Queen's Den", Crystal.AMBER.color),
      new SharedWaypoints.Key(new String[]{"khazad", "topaz", " bal"}, "TOPAZ", "Topaz · Khazad-dûm (Bal)", Crystal.TOPAZ.color),
      new SharedWaypoints.Key(new String[]{"yolkar", " king "}, "KING", "King Yolkar", -18905),
      new SharedWaypoints.Key(new String[]{"odawa"}, "ODAWA", "Odawa", -13315175),
      new SharedWaypoints.Key(new String[]{"corleone"}, "CORLEONE", "Boss Corleone", -303249),
      new SharedWaypoints.Key(new String[]{"key guardian", "guardian"}, "KEY_GUARDIAN", "Key Guardian", -5796870),
      new SharedWaypoints.Key(new String[]{"xalx"}, "XALX", "Xalx", -37930),
      new SharedWaypoints.Key(new String[]{"grotto", "fairy"}, "FAIRY", "Fairy Grotto", -37930),
      new SharedWaypoints.Key(new String[]{"dragon", "lair"}, "DRAGON", "Golden Dragon · Dragon's Lair", -10390)
   );
   private static final Pattern XYZ = Pattern.compile("x\\s*[:=]?\\s*(-?\\d{1,4})[\\s,;|]+y\\s*[:=]?\\s*(-?\\d{1,3})[\\s,;|]+z\\s*[:=]?\\s*(-?\\d{1,4})", 2);
   private static final Pattern PLAIN = Pattern.compile("(?<![\\d.])(\\d{3})[\\s,]+(\\d{2,3})[\\s,]+(\\d{3})(?![\\d.])");
   private static final Pattern SENDER = Pattern.compile("(?:\\[[^\\]]+\\]\\s*)*([A-Za-z0-9_]{3,16})\\s*:");

   private SharedWaypoints() {
   }

   public static void onChat(String raw) {
      if (Config.D.chatWaypoints && Hollows.inHollows) {
         String s = Hollows.clean(raw);
         if (!s.contains("[SkyNet")) {
            Matcher m = XYZ.matcher(s);
            if (!m.find()) {
               m = PLAIN.matcher(s);
               if (!m.find()) {
                  return;
               }
            }

            int x = Integer.parseInt(m.group(1));
            int y = Integer.parseInt(m.group(2));
            int z = Integer.parseInt(m.group(3));
            if (x >= 202 && x <= 823 && z >= 202 && z <= 823 && y >= 0 && y <= 256) {
               String from = "";
               Matcher sm = SENDER.matcher(s);
               if (sm.find() && sm.start() < m.start()) {
                  from = sm.group(1);
               }

               Minecraft mc = Minecraft.getInstance();
               if (mc.player == null || !from.equalsIgnoreCase(mc.player.getGameProfile().name())) {
                  String low = s.toLowerCase(Locale.ROOT);
                  SharedWaypoints.Key key = null;

                  label104:
                  for (SharedWaypoints.Key k : KEYS) {
                     String[] color = k.words();
                     int wp = color.length;
                     int w = 0;

                     while (true) {
                        if (w < wp) {
                           String wx = color[w];
                           if (!low.contains(wx)) {
                              w++;
                              continue;
                           }

                           key = k;
                        }

                        if (key != null) {
                           break label104;
                        }
                        break;
                     }
                  }

                  String kind = key == null ? "SHARED" : key.kind();
                  String name = key == null ? Theme.tr("Geteilt", "Shared") + (from.isEmpty() ? "" : " · " + from) : key.name();
                  int color = key == null ? -10696449 : key.color();

                  for (WP w : Config.D.waypoints) {
                     if (Hollows.lobby.equals(w.lobby)) {
                        double d = Math.sqrt(Math.pow(w.x - x, 2.0) + Math.pow(w.y - y, 2.0) + Math.pow(w.z - z, 2.0));
                        if (d < 15.0 || key != null && kind.equals(w.kind)) {
                           return;
                        }
                     }
                  }

                  WP wp = new WP(name, kind, Hollows.lobby, x, y, z, color, true);
                  wp.from = from;
                  Config.D.waypoints.add(wp);
                  Config.save();
                  HollowsClient.msg(
                     Theme.tr("§b✦ Geteilter Wegpunkt: §f", "§b✦ Shared waypoint: §f")
                        + name
                        + (from.isEmpty() ? "" : Theme.tr(" §7von §f", " §7from §f") + from)
                        + " §8("
                        + x
                        + " "
                        + y
                        + " "
                        + z
                        + ")"
                  );
               }
            }
         }
      }
   }

   public static void share(WP w) {
      Minecraft mc = Minecraft.getInstance();
      String label = w.name.replace("§", "");
      mc.gui.setScreen(new ChatScreen("/pc x: " + w.x + ", y: " + w.y + ", z: " + w.z + " | " + label, false));
   }

   private record Key(String[] words, String kind, String name, int color) {
   }
}
