package net.skynet.common;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.network.chat.Component;

/**
 * Drop-Übersicht für Mining/Farming/Fishing: „RARE DROP!“, „PET DROP!“, „GOOD/GREAT/OUTSTANDING CATCH!“ usw.
 * werden dem gerade aktiven Skill zugeordnet (Fang-Meldung/angeln → Fishing, Garden → Farming, Minen → Mining).
 */
public final class DropLog {
   /** Ein Drop-Typ (Lebenszeit). */
   public static final class Entry {
      public String name = "";
      public String tier = "";
      public long count = 0L;
      public long last = 0L;
   }

   static final Pattern DROP = Pattern.compile(
      "^(?:[^\\p{L}\\p{N}\\s]{1,2}\\s+)?((?:VERY |CRAZY |INSANE |SUPER |)RARE DROP!|PET DROP!|PRAY TO RNGESUS DROP!|RNGESUS INCARNATE DROP!|(?:GOOD|GREAT|OUTSTANDING) CATCH!|LOOT SHARE)\\s+(.+)$"
   );
   private static final Pattern COUNT_PRE = Pattern.compile("^(\\d[\\d,]*)x\\s+(.+)$");
   private static final Pattern COUNT_POST = Pattern.compile("^(.+?)\\s+x(\\d[\\d,]*)$");
   /** Sitzung: Skill → (Item → Anzahl). */
   public static final Map<String, Map<String, Long>> SESSION = new LinkedHashMap<>();

   private DropLog() {
   }

   public static void register() {
      ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
         if (!overlay) {
            net.skynet.Safe.run("drop log", () -> onChat(message));
         }
      });
   }

   /** {tier, item, count} oder null. */
   public static String[] parse(String raw) {
      String s = Theme.strip(raw).replace(' ', ' ').trim();
      if (Chat.isPlayer(s)) {
         return null;
      }
      Matcher m = DROP.matcher(s);
      if (!m.matches() || m.group(1).equals("LOOT SHARE")) {
         return null;
      }
      String tier = m.group(1).replace("!", "").trim();
      String item = m.group(2).trim();
      item = item.replaceFirst("^You (?:found|caught) (?:an? |the )?", "");
      item = item.replaceAll("\\s*\\((?:\\+\\d+% )?[^)]*(?:Magic Find|Pet Luck|Pet Growth|Sea Creature)[^)]*\\)", "");
      if (item.startsWith("(") && item.indexOf(41) > 1) {
         // „RARE DROP! (Scythe Blade)“: hier steht der Name selbst in der Klammer
         item = item.substring(1, item.indexOf(41)) + item.substring(item.indexOf(41) + 1);
      }
      item = item.replaceAll("\\s*\\([^)]*\\)\\s*$", "");
      item = item.replaceAll("[.!]+$", "").trim();
      long n = 1L;
      Matcher c = COUNT_PRE.matcher(item);
      if (c.matches()) {
         n = Long.parseLong(c.group(1).replace(",", ""));
         item = c.group(2);
      } else {
         c = COUNT_POST.matcher(item);
         if (c.matches()) {
            item = c.group(1);
            n = Long.parseLong(c.group(2).replace(",", ""));
         }
      }
      return item.isEmpty() || item.length() > 48 ? null : new String[]{tier, item.trim(), String.valueOf(n)};
   }

   /** Welchem Skill gehört der Drop gerade? null = keinem. */
   static String skillFor(String tier) {
      if (tier.endsWith("CATCH") || !net.skynet.fishing.Fishing.idle()) {
         return "fishing";
      }
      if (World.inGarden()) {
         return "farming";
      }
      if (net.skynet.Modules.on("foraging") && net.skynet.foraging.Foraging.inForaging()) {
         return "foraging";
      }
      if (World.inMines()) {
         return "mining";
      }
      return null;
   }

   public static Map<String, Entry> map(String skill) {
      return switch (skill) {
         case "farming" -> net.skynet.farming.FarmingConfig.D.drops;
         case "fishing" -> net.skynet.fishing.FishingConfig.D.drops;
         case "foraging" -> net.skynet.foraging.ForagingConfig.D.drops;
         default -> net.skynet.mining.MiningConfig.D.drops;
      };
   }

   static void onChat(Component msg) {
      String[] p = parse(msg.getString());
      if (p == null) {
         return;
      }
      String skill = skillFor(p[0]);
      if (skill == null) {
         return;
      }
      record(skill, p[0], p[1], Long.parseLong(p[2]));
      if (skill.equals("fishing")) {
         net.skynet.fishing.FishGamble.onDrop(p[0], p[1]);
      }
   }

   public static void record(String skill, String tier, String item, long n) {
      Map<String, Entry> m = map(skill);
      Entry e = m.computeIfAbsent(item, k -> new Entry());
      e.name = item;
      e.tier = tier;
      e.count += n;
      e.last = System.currentTimeMillis();
      if (!Sessions.paused(skill)) {
         SESSION.computeIfAbsent(skill, k -> new LinkedHashMap<>()).merge(item, n, Long::sum);
      }
      switch (skill) {
         case "farming" -> net.skynet.farming.FarmingConfig.save();
         case "fishing" -> net.skynet.fishing.FishingConfig.save();
         case "foraging" -> net.skynet.foraging.ForagingConfig.save();
         default -> net.skynet.mining.MiningConfig.save();
      }
   }

   /** Farbe je Seltenheits-Stufe. */
   public static String color(String tier) {
      if (tier.contains("RNGESUS")) {
         return "§d";
      } else if (tier.startsWith("CRAZY") || tier.startsWith("INSANE")) {
         return "§c";
      } else if (tier.startsWith("VERY") || tier.startsWith("OUTSTANDING")) {
         return "§5";
      } else if (tier.startsWith("PET")) {
         return "§6";
      } else if (tier.startsWith("GREAT")) {
         return "§9";
      } else {
         return "§a";
      }
   }
}
