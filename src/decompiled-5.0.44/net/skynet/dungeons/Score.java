package net.skynet.dungeons;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.skynet.common.Party;

public final class Score {
   private static volatile boolean sent270 = false;
   private static volatile boolean sent300 = false;
   public static volatile Score.Parts last = new Score.Parts(0, 0, 0, 0, 0, 0, false);
   public static volatile boolean paulAuto = false;
   private static volatile long paulCheckedAt = 0L;

   private Score() {
   }

   static void reset() {
      sent300 = false;
      sent270 = false;
      last = new Score.Parts(0, 0, 0, 0, 0, 0, false);
   }

   public static double requiredSecrets() {
      if (Dungeon.master()) {
         return 100.0;
      }

      return switch (Dungeon.floorNum()) {
         case 0, 1 -> 30.0;
         case 2 -> 40.0;
         case 3 -> 50.0;
         case 4 -> 60.0;
         case 5 -> 70.0;
         case 6 -> 85.0;
         default -> 100.0;
      };
   }

   public static int timeLimit() {
      int f = Dungeon.floorNum();
      if (Dungeon.master()) {
         return f == 6 ? 600 : (f == 7 ? 840 : 480);
      }

      return switch (f) {
         case 4, 6 -> 720;
         default -> 600;
         case 7 -> 840;
      };
   }

   static int speed(int sec, int limit) {
      if (sec >= 0 && sec > limit) {
         double p = (sec - limit) * 100.0 / limit;
         double s;
         if (p <= 20.0) {
            s = 100.0 - p / 2.0;
         } else if (p <= 40.0) {
            s = 90.0 - (p - 20.0) / 4.0;
         } else if (p <= 50.0) {
            s = 85.0 - (p - 40.0) / 5.0;
         } else if (p <= 60.0) {
            s = 83.0 - (p - 50.0) / 6.0;
         } else {
            s = 81.333 - (p - 60.0) / 7.0;
         }

         return (int)Math.max(0.0, Math.floor(s));
      } else {
         return 100;
      }
   }

   public static Score.Parts compute() {
      int completed = Math.max(0, Dungeon.completedRooms);
      int total;
      if (Dungeon.clearedPct > 0 && completed > 0) {
         total = (int)Math.round(completed * 100.0 / Dungeon.clearedPct);
      } else {
         total = DungeonMap.roomCount() > 0 ? DungeonMap.roomCount() : 36;
      }

      total = Math.max(1, total);
      int rooms = Math.min(total, completed + (Dungeon.bloodCleared ? 0 : 1) + (Dungeon.inBoss ? 0 : 1));
      double ratio = Math.min(1.0, (double)rooms / total);
      int deathPen = Math.max(0, 2 * Dungeon.deaths - (Config.D.spiritPet && Dungeon.deaths > 0 ? 1 : 0));
      int puzzlePen = 10 * Math.max(0, Dungeon.puzzlesTotal - Dungeon.puzzlesDone);
      int skill = 20 + Math.max(0, Math.min(80, (int)Math.floor(80.0 * ratio) - puzzlePen - deathPen));
      double sp = Math.max(0.0, Dungeon.secretsPct);
      int explore = (int)Math.floor(60.0 * ratio) + (int)Math.floor(Math.min(40.0, 40.0 * sp / requiredSecrets()));
      int speed = speed(Dungeon.elapsedSec, timeLimit());
      int bonus = Math.min(5, Dungeon.crypts) + (Dungeon.mimicKilled && Dungeon.floorNum() >= 6 ? 2 : 0) + (Dungeon.princeKilled ? 1 : 0) + (paul() ? 10 : 0);
      boolean valid = Dungeon.inDungeon && Dungeon.secretsPct >= 0.0 && Dungeon.completedRooms >= 0;
      return new Score.Parts(skill, explore, speed, bonus, skill + explore + speed + bonus, total, valid);
   }

   public static boolean paul() {
      return Config.D.paul || paulAuto;
   }

   static void checkPaul() {
      long now = System.currentTimeMillis();
      if (now - paulCheckedAt >= 1800000L) {
         paulCheckedAt = now;
         Thread t = new Thread(
            () -> {
               try {
                  HttpClient hc = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();
                  HttpRequest r = HttpRequest.newBuilder(URI.create("https://api.hypixel.net/v2/resources/skyblock/election"))
                     .timeout(Duration.ofSeconds(10L))
                     .header("User-Agent", "SkyNet-Dungeons")
                     .build();
                  String body = hc.send(r, BodyHandlers.ofString()).body();
                  JsonObject o = JsonParser.parseString(body).getAsJsonObject();
                  boolean found = false;
                  JsonObject mayor = o.getAsJsonObject("mayor");
                  if (mayor != null) {
                     found = ezpz(mayor);
                     JsonObject min = mayor.getAsJsonObject("minister");
                     if (!found && min != null) {
                        found = ezpz(min);
                     }
                  }

                  paulAuto = found;
               } catch (Exception e) {
                  paulCheckedAt = System.currentTimeMillis() - 1500000L;
               }
            },
            "SkyNet-Dungeons-Paul"
         );
         t.setDaemon(true);
         t.start();
      }
   }

   private static boolean ezpz(JsonObject m) {
      if (m.get("name") != null && "Paul".equalsIgnoreCase(m.get("name").getAsString())) {
         JsonElement perks = m.get("perks");
         if (perks != null) {
            for (JsonElement e : perks.getAsJsonArray()) {
               if (e.getAsJsonObject().get("name").getAsString().contains("EZPZ")) {
                  return true;
               }
            }

            return false;
         } else {
            JsonObject p = m.getAsJsonObject("perk");
            return p != null && p.get("name").getAsString().contains("EZPZ");
         }
      } else {
         return false;
      }
   }

   public static String rank(int s) {
      return s >= 300 ? "S+" : (s >= 270 ? "S" : (s >= 230 ? "A" : (s >= 160 ? "B" : (s >= 100 ? "C" : "D"))));
   }

   public static int rankColor(int s) {
      return s >= 300 ? -10390 : (s >= 270 ? -18905 : (s >= 230 ? -13315175 : (s >= 160 ? -10696449 : (s >= 100 ? -5796870 : -303249))));
   }

   public static void tick(Minecraft mc) {
      if (Dungeon.inDungeon) {
         checkPaul();
         detectMimic(mc);
         Score.Parts p = compute();
         last = p;
         if (p.valid()) {
            if (p.total() >= 300 && !sent300) {
               sent300 = true;
               sent270 = true;
               if (Config.D.alert300) {
                  alert(Config.D.msg300, "§6§lS+ · 300");
               }
            } else if (p.total() >= 270 && !sent270) {
               sent270 = true;
               if (Config.D.alert270) {
                  alert(Config.D.msg270, "§e§lS · 270");
               }
            }
         }
      }
   }

   static void alert(String text, String title) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         DungeonsClient.msg("§a" + text);
         DungeonsClient.title(title, Theme.tr("§7Score erreicht", "§7Score reached"));
         if (Config.D.partyChat && (Party.in || !Config.D.onlyInParty) && mc.getConnection() != null) {
            String clean = text.replaceAll("§.", "").replace('/', ' ').trim();
            if (!clean.isEmpty()) {
               mc.getConnection().sendCommand("pc " + clean);
            }
         }
      }
   }

   private static void detectMimic(Minecraft mc) {
      if (!Dungeon.mimicKilled && Dungeon.floorNum() >= 6 && mc.level != null) {
         try {
            for (Entity e : mc.level.entitiesForRendering()) {
               if (e instanceof LivingEntity le && le.isBaby() && le.isDeadOrDying() && e.getClass().getSimpleName().contains("Zombie")) {
                  Dungeon.mimicKilled = true;
                  DungeonsClient.msg(Theme.tr("§aMimic getötet §7(+2 Bonus)", "§aMimic killed §7(+2 bonus)"));
                  return;
               }
            }
         } catch (Exception var4) {
         }
      }
   }

   public record Parts(int skill, int explore, int speed, int bonus, int total, int totalRooms, boolean valid) {
   }
}
