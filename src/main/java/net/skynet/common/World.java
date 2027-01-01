package net.skynet.common;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/** Scoreboard, Tab-Liste und Ort (eigene Erkennung, ohne Skyblocker). Werte werden je 1 s zwischengespeichert. */
public final class World {
   private static List<String> side = List.of();
   private static List<String> tab = List.of();
   private static long sideAt = 0L;
   private static long tabAt = 0L;
   private static Field footer;
   private static Comparator<PlayerInfo> order;

   private static Object level;
   private static long levelAt = 0L;

   private World() {
   }

   /** Zeitpunkt des letzten Insel-/Lobby-Wechsels. */
   public static long levelAt() {
      Object l = Minecraft.getInstance() == null ? null : Minecraft.getInstance().level;
      if (l != level) {
         level = l;
         levelAt = System.currentTimeMillis();
      }
      return levelAt;
   }

   /** Sidebar-Zeilen ohne Farbcodes, von oben nach unten. */
   public static List<String> sidebar() {
      long now = System.currentTimeMillis();
      if (now - sideAt < 1000L) {
         return side;
      }
      sideAt = now;
      List<String> out = new ArrayList<>();
      Minecraft mc = Minecraft.getInstance();
      try {
         if (mc.level != null) {
            Scoreboard sb = mc.level.getScoreboard();
            Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (obj != null) {
               List<PlayerScoreEntry> es = new ArrayList<>(sb.listPlayerScores(obj));
               es.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed());
               for (PlayerScoreEntry e : es) {
                  PlayerTeam t = sb.getPlayersTeam(e.owner());
                  String line = t != null ? t.getPlayerPrefix().getString() + e.owner() + t.getPlayerSuffix().getString()
                     : (e.display() != null ? e.display().getString() : e.owner());
                  if (e.display() != null && Theme.strip(line).trim().length() < 3) {
                     line = e.display().getString();
                  }
                  out.add(Theme.strip(line).replace(' ', ' ').trim());
               }
            }
         }
      } catch (Throwable ignored) {
      }
      side = out;
      return out;
   }

   /** Reihenfolge wie auf dem Schirm, damit Zeilen unter ihrer Überschrift stehen. */
   @SuppressWarnings("unchecked")
   private static List<PlayerInfo> sorted(java.util.Collection<PlayerInfo> c) {
      List<PlayerInfo> l = new ArrayList<>(c);
      try {
         if (order == null) {
            Field f = PlayerTabOverlay.class.getDeclaredField("PLAYER_COMPARATOR");
            f.setAccessible(true);
            order = (Comparator<PlayerInfo>)f.get(null);
         }
         l.sort(order);
      } catch (Throwable ignored) {
      }
      return l;
   }

   /** Tab-Liste (Einträge + Fußzeile) ohne Farbcodes. */
   public static List<String> tab() {
      long now = System.currentTimeMillis();
      if (now - tabAt < 1000L) {
         return tab;
      }
      tabAt = now;
      List<String> out = new ArrayList<>();
      Minecraft mc = Minecraft.getInstance();
      try {
         if (mc.getConnection() != null) {
            for (PlayerInfo pi : sorted(mc.getConnection().getListedOnlinePlayers())) {
               if (pi.getTabListDisplayName() != null) {
                  String s = Theme.strip(pi.getTabListDisplayName().getString()).trim();
                  if (!s.isEmpty()) {
                     out.add(s);
                  }
               }
            }
         }
      } catch (Throwable ignored) {
      }
      try {
         if (footer == null) {
            footer = PlayerTabOverlay.class.getDeclaredField("footer");
            footer.setAccessible(true);
         }
         Component c = (Component)footer.get(mc.gui.hud.getTabList());
         if (c != null) {
            for (String s : Theme.strip(c.getString()).split("\n")) {
               if (!s.isBlank()) {
                  out.add(s.trim());
               }
            }
         }
      } catch (Throwable ignored) {
      }
      tab = out;
      return out;
   }

   /** Gebiet aus der Sidebar („⏣ The Garden“ → „The Garden“), sonst "". */
   public static String area() {
      return areaOf(sidebar());
   }

   static String areaOf(List<String> lines) {
      for (String l : lines) {
         int i = l.indexOf('⏣');
         if (i < 0) {
            i = l.indexOf('ф');
         }
         if (i >= 0) {
            return l.substring(i + 1).trim();
         }
      }
      return "";
   }

   /** Insel aus der Tab-Liste („Area: Garden“), sonst "". */
   public static String island() {
      for (String l : tab()) {
         if (l.startsWith("Area: ") || l.startsWith("Dungeon: ")) {
            return l.substring(l.indexOf(':') + 1).trim();
         }
      }
      return "";
   }

   public static boolean inGarden() {
      String a = area().toLowerCase(Locale.ROOT);
      return island().equalsIgnoreCase("Garden") || a.startsWith("the garden") || a.startsWith("plot");
   }

   public static boolean inMines() {
      String i = island().toLowerCase(Locale.ROOT);
      return i.contains("dwarven") || i.contains("crystal hollows") || i.contains("mineshaft") || i.contains("golemforge") || i.contains("gold mine") || i.contains("deep caverns");
   }

   /** Namensschilder eines Entities (Custom Name, Anzeigename, Text-Display-Zeilen), ohne Farbcodes. */
   public static List<String> names(net.minecraft.world.entity.Entity e) {
      List<String> l = new ArrayList<>(3);
      try {
         Component c = e.getCustomName();
         if (c != null) {
            l.add(Theme.strip(c.getString()).trim());
         }
      } catch (Throwable ignored) {
      }
      if (e instanceof net.minecraft.world.entity.Display) {
         java.lang.reflect.Method m = TEXT.computeIfAbsent(e.getClass(), World::textMethod);
         if (m != NONE) {
            try {
               if (m.invoke(e) instanceof Component c) {
                  for (String line : c.getString().split("\n")) {
                     String s = Theme.strip(line).trim();
                     if (!s.isEmpty() && !l.contains(s)) {
                        l.add(s);
                     }
                  }
               }
            } catch (Throwable ignored) {
            }
         }
      }
      return l;
   }

   private static final java.util.Map<Class<?>, java.lang.reflect.Method> TEXT = new java.util.concurrent.ConcurrentHashMap<>();
   private static final java.lang.reflect.Method NONE;

   static {
      java.lang.reflect.Method none = null;
      try {
         none = Object.class.getMethod("hashCode");
      } catch (Throwable ignored) {
      }
      NONE = none;
   }

   private static java.lang.reflect.Method textMethod(Class<?> type) {
      for (Class<?> k = type; k != null; k = k.getSuperclass()) {
         try {
            java.lang.reflect.Method m = k.getDeclaredMethod("getText");
            m.setAccessible(true);
            return m;
         } catch (Throwable ignored) {
         }
      }
      return NONE;
   }

   /** Zahl nach einem Präfix in der Tab-Liste, z. B. tabNumber("Gemstone:") → 1234567, sonst -1. */
   public static long tabNumber(String prefix) {
      for (String l : tab()) {
         if (l.startsWith(prefix)) {
            String n = l.substring(prefix.length()).replaceAll("[^0-9]", "");
            if (!n.isEmpty() && n.length() < 16) {
               return Long.parseLong(n);
            }
         }
      }
      return -1L;
   }
}
