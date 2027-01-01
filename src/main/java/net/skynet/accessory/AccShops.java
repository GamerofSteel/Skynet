package net.skynet.accessory;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import net.skynet.Events;

/** Händler, die nur bei einem Event da sind. Außerhalb davon zählt der Preis im Auktionshaus. */
final class AccShops {
   private static final long DAY = 1200000L;
   private static final Map<String, String> EVENT = Map.of("Fear Mongerer", "Spooky Festival", "Baker", "New Year Celebration", "Pig Shop", "Year of the Pig",
      "Tyashoi Alchemist", "The Great Spook", "Feast Baker Scott", "Finnegan's Grand Feast", "Bingo", "Bingo Event", "Einary", "Jerry's Workshop");

   private AccShops() {
   }

   /** Event, zu dem der Händler da ist; leer = immer. */
   static String event(String npc) {
      return EVENT.getOrDefault(npc, "");
   }

   static boolean open(String npc, long now) {
      if (!EVENT.containsKey(npc)) {
         return true;
      }
      int day = (int)(Math.floorMod(now - Events.SB0, 372L * DAY) / DAY); // Tag im SkyBlock-Jahr, 31 je Monat
      LocalDate real = LocalDate.ofEpochDay(Math.floorDiv(now, 86400000L));
      return switch (npc) {
         case "Fear Mongerer" -> day >= 242 && day <= 250; // Autumn 29–31, dazu je eine Stunde davor und danach
         case "Baker" -> day >= 369; // Late Winter 29–31
         case "Tyashoi Alchemist" -> real.getMonthValue() == 10;
         case "Einary" -> real.getMonthValue() == 12;
         case "Bingo" -> real.getDayOfMonth() <= 7;
         default -> false; // hängt vom Jahr oder vom Bürgermeister ab
      };
   }
}