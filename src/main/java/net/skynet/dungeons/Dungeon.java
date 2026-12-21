package net.skynet.dungeons;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

public final class Dungeon {
   public static final int ORIGIN = -200;
   public static final int CELL = 32;
   public static final int GRID = 6;
   public static volatile boolean inDungeon = false;
   public static volatile String floor = "";
   public static volatile int clearedPct = -1;
   public static volatile int elapsedSec = -1;
   public static volatile int completedRooms = -1;
   public static volatile int crypts = 0;
   public static volatile int deaths = 0;
   public static volatile int puzzlesTotal = 0;
   public static volatile int puzzlesDone = 0;
   public static volatile int puzzlesFailed = 0;
   public static volatile double secretsPct = -1.0;
   public static volatile int roomFound = -1;
   public static volatile int roomTotal = -1;
   public static volatile long roomAt = 0L;
   public static volatile boolean bloodOpened = false;
   public static volatile boolean bloodCleared = false;
   /** Spieler stand selbst schon im Blood Room (ab dann Blood-Pfad/-Tuer ausblenden). */
   public static volatile boolean bloodEntered = false;
   public static volatile boolean inBoss = false;
   public static volatile boolean mimicKilled = false;
   public static volatile boolean princeKilled = false;
   public static volatile int entranceX = -1;
   public static volatile int entranceZ = -1;
   public static volatile String debug = "";
   private static Object runLevel = null;
   private static final Pattern FLOOR = Pattern.compile("The Catacombs \\((E|F[1-7]|M[1-7])\\)");
   private static final Pattern CLEARED = Pattern.compile("Cleared:\\s*(\\d+)%");
   private static final Pattern TIME_H = Pattern.compile("(\\d+)h");
   private static final Pattern TIME_M = Pattern.compile("(\\d+)m");
   private static final Pattern TIME_S = Pattern.compile("(\\d+)s");
   private static final Pattern SECRETS_PCT = Pattern.compile("Secrets Found:\\s*([\\d.]+)%");
   private static final Pattern COMPLETED = Pattern.compile("Completed Rooms:\\s*(\\d+)");
   private static final Pattern CRYPTS = Pattern.compile("Crypts:\\s*(\\d+)");
   private static final Pattern DEATHS = Pattern.compile("Deaths:\\s*\\(?(\\d+)\\)?");
   private static final Pattern PUZZLES = Pattern.compile("Puzzles:\\s*\\((\\d+)\\)");
   private static final Pattern ROOM = Pattern.compile("(\\d+)/(\\d+) Secrets");

   private Dungeon() {
   }

   public static int cellX(double x) {
      return (int)Math.floor((x - -200.0) / 32.0);
   }

   public static int cellZ(double z) {
      return (int)Math.floor((z - -200.0) / 32.0);
   }

   public static boolean inGrid(int cx, int cz) {
      return cx >= 0 && cz >= 0 && cx < 6 && cz < 6;
   }

   public static int centerX(int cx) {
      return -185 + cx * 32;
   }

   public static int centerZ(int cz) {
      return -185 + cz * 32;
   }

   private static void reset() {
      floor = "";
      completedRooms = -1;
      elapsedSec = -1;
      clearedPct = -1;
      puzzlesFailed = 0;
      puzzlesDone = 0;
      puzzlesTotal = 0;
      deaths = 0;
      crypts = 0;
      secretsPct = -1.0;
      roomTotal = -1;
      roomFound = -1;
      princeKilled = false;
      mimicKilled = false;
      inBoss = false;
      bloodCleared = false;
      bloodOpened = false;
      bloodEntered = false;
      entranceZ = -1;
      entranceX = -1;
      DungeonMap.reset();
      Doors.reset();
      Secrets.reset();
      Nav.reset();
      RoomMatcher.reset();
      RunStats.reset();
      Puzzles.reset();
      Livid.reset();
      Minimap.reset();
      Score.reset();
   }

   public static void tick(Minecraft mc) {
      if (mc.level != null && mc.player != null) {
         if (mc.level != runLevel) {
            runLevel = mc.level;
            reset();
         }

         String fl = "";
         int cleared = clearedPct;
         int time = elapsedSec;
         int lines = 0;

         try {
            Scoreboard sb = mc.level.getScoreboard();
            Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
            if (obj != null) {
               for (PlayerScoreEntry e : sb.listPlayerScores(obj)) {
                  PlayerTeam t = sb.getPlayersTeam(e.owner());
                  String line;
                  if (t != null) {
                     line = t.getPlayerPrefix().getString() + e.owner() + t.getPlayerSuffix().getString();
                  } else {
                     line = e.display() != null ? e.display().getString() : e.owner();
                  }

                  if (e.display() != null && t != null && Theme.clean(line).length() < 3) {
                     line = e.display().getString();
                  }

                  line = Theme.clean(line);
                  lines++;
                  Matcher m = FLOOR.matcher(line);
                  if (m.find()) {
                     fl = m.group(1);
                  }

                  m = CLEARED.matcher(line);
                  if (m.find()) {
                     cleared = Integer.parseInt(m.group(1));
                  }

                  if (line.startsWith("Time Elapsed")) {
                     time = parseTime(line.substring(line.indexOf(58) + 1));
                  }
               }
            }
         } catch (Exception var12) {
         }

         boolean was = inDungeon;
         inDungeon = !fl.isEmpty();
         if (!inDungeon) {
            debug = Theme.tr("Kein Dungeon (Scoreboard: ", "No dungeon (scoreboard: ") + lines + Theme.tr(" Zeilen)", " lines)");
         } else {
            floor = fl;
            clearedPct = cleared;
            elapsedSec = time;
            if (!was || entranceX < 0) {
               int cx = cellX(mc.player.getX());
               int cz = cellZ(mc.player.getZ());
               if (inGrid(cx, cz) && entranceX < 0 && (time < 0 || time < 30)) {
                  entranceX = cx;
                  entranceZ = cz;
               }
            }

            // Erst wenn man selbst im Blood Room stand, duerfen Pfad/Tuer-Marker weg.
            if (!bloodEntered && DungeonMap.isBlood(cellX(mc.player.getX()), cellZ(mc.player.getZ()))) {
               bloodEntered = true;
            }

            readTab(mc);
            debug = "Floor "
               + floor
               + " · Cleared "
               + (clearedPct < 0 ? "–" : clearedPct + "%")
               + " · Secrets "
               + (secretsPct < 0.0 ? "–" : secretsPct + "%")
               + " · "
               + Theme.tr("Räume ", "Rooms ")
               + (completedRooms < 0 ? "–" : completedRooms)
               + " · Crypts "
               + crypts;
         }
      } else {
         inDungeon = false;
      }
   }

   private static void readTab(Minecraft mc) {
      if (mc.getConnection() != null) {
         int total = puzzlesTotal;
         int done = 0;
         int failed = 0;
         boolean puzzleBlock = false;

         try {
            for (PlayerInfo pi : mc.getConnection().getListedOnlinePlayers()) {
               Component d = pi.getTabListDisplayName();
               if (d != null) {
                  String s = Theme.clean(d.getString());
                  if (s.isEmpty()) {
                     puzzleBlock = false;
                  } else {
                     Matcher m;
                     if ((m = SECRETS_PCT.matcher(s)).find()) {
                        secretsPct = Double.parseDouble(m.group(1));
                     }

                     if ((m = COMPLETED.matcher(s)).find()) {
                        completedRooms = Integer.parseInt(m.group(1));
                     }

                     if ((m = CRYPTS.matcher(s)).find()) {
                        crypts = Integer.parseInt(m.group(1));
                     }

                     if (s.contains("Deaths") && (m = DEATHS.matcher(s)).find()) {
                        deaths = Integer.parseInt(m.group(1));
                     }

                     if ((m = PUZZLES.matcher(s)).find()) {
                        total = Integer.parseInt(m.group(1));
                        puzzleBlock = true;
                     } else if (s.contains("[✔]")) {
                        done++;
                     } else if (s.contains("[✖]")) {
                        failed++;
                     }
                  }
               }
            }
         } catch (Exception var10) {
         }

         puzzlesTotal = total;
         puzzlesDone = done;
         puzzlesFailed = failed;
      }
   }

   static int parseTime(String s) {
      int t = 0;
      Matcher m;
      if ((m = TIME_H.matcher(s)).find()) {
         t += Integer.parseInt(m.group(1)) * 3600;
      }

      if ((m = TIME_M.matcher(s)).find()) {
         t += Integer.parseInt(m.group(1)) * 60;
      }

      if ((m = TIME_S.matcher(s)).find()) {
         t += Integer.parseInt(m.group(1));
      }

      return t;
   }

   public static void onActionBar(String raw) {
      Matcher m = ROOM.matcher(Theme.clean(raw));
      if (m.find()) {
         roomFound = Integer.parseInt(m.group(1));
         roomTotal = Integer.parseInt(m.group(2));
         roomAt = System.currentTimeMillis();
         Secrets.onRoomCount(roomFound, roomTotal);
      }
   }

   public static boolean roomCountFresh() {
      return System.currentTimeMillis() - roomAt < 2500L;
   }

   public static void onChat(String raw) {
      RunStats.onChat(raw);
      Puzzles.onChat(raw);
      String s = Theme.clean(raw);
      if (inDungeon) {
         Extras.onChat(s);
         Livid.onChat(s);
      }

      if (s.startsWith("[BOSS] The Watcher:")) {
         if (!bloodOpened) {
            bloodOpened = true;
            DungeonMap.onBloodOpened();
         }

         if (s.contains("You have proven yourself")) {
            bloodCleared = true;
         }
      } else if (s.startsWith("[BOSS] ") && inDungeon) {
         inBoss = true;
      }

      if (s.contains("A Prince falls")) {
         princeKilled = true;
      }

      String low = s.toLowerCase(Locale.ROOT);
      if (low.contains("mimic") && (low.contains("dead") || low.contains("killed"))) {
         mimicKilled = true;
      }

      if (s.contains("That chest has already been searched")) {
         Secrets.onChestAlreadySearched();
      }

      if (s.startsWith("That chest is locked")) {
         Secrets.onChestLocked();
      }

      if (s.contains("found a Wither Essence")) {
         Secrets.onEssenceFound();
      }
   }

   public static int floorNum() {
      if (floor.length() < 2) {
         return 0;
      }

      try {
         return Integer.parseInt(floor.substring(1));
      } catch (Exception e) {
         return 0;
      }
   }

   public static boolean master() {
      return floor.startsWith("M");
   }
}
