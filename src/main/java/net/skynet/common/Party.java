package net.skynet.common;

import net.minecraft.client.Minecraft;

public final class Party {
   public static volatile boolean in = false;

   private Party() {
   }

   /** Hypixel schickt Party-Meldungen als EINE Nachricht mit „-----“-Rahmen: jede Zeile einzeln prüfen. */
   public static void onChat(String raw) {
      if (raw != null) {
         for (String line : raw.split("\n")) {
            onLine(line);
         }
      }
   }

   private static void onLine(String raw) {
      {
         String s = raw.replaceAll("§.", "").replaceAll("\\s+", " ").trim();
         if (s.isEmpty() || s.startsWith("---")) {
            return;
         }

         if (s.startsWith("Party > ")
            || s.startsWith("Party Members (")
            || s.startsWith("Party Leader:")
            || s.startsWith("You have joined ") && s.contains("party")
            || s.endsWith(" joined the party.")
            || s.contains("Party Finder >") && s.contains("joined the dungeon group")
            || s.startsWith("The party was transferred to ")
            || s.contains(" has promoted ") && s.contains("Party")
            || s.startsWith("Party Moderators:")
            || s.startsWith("You'll be partying with:")) {
            in = true;
         }

         if (s.contains("not currently in a party")
            || s.contains("currently not in a party")
            || s.contains("You are not in a party")
            || s.startsWith("You left the party")
            || s.contains("party was disbanded")
            || s.contains("has disbanded the party")
            || s.startsWith("You have been kicked from the party")
            || s.contains("The party was disbanded")) {
            in = false;
         }
      }
   }

   private static boolean online = false;
   private static boolean hooked = false;
   private static long leftAt = 0L;
   private static boolean wasIn = false;
   private static long probeAt = 0L;
   private static volatile long hideUntil = 0L;

   /**
    * Nach einem Rejoin bleibt man auf Hypixel in der Party, bekommt aber keine Meldung dazu.
    * Daher: Zustand über den Disconnect merken und 4 s nach dem Join einmal still „/pl“ abfragen
    * (Antwort wird ausgeblendet und setzt „in“ über die normalen Muster).
    */
   public static void tick(Minecraft mc) {
      hook();
      long now = System.currentTimeMillis();
      boolean on = mc.getConnection() != null && mc.player != null;
      if (!on) {
         if (online) {
            online = false;
            wasIn = in;
            leftAt = now;
         }
         return;
      }
      if (!online) {
         online = true;
         // erst einmal den alten Zustand behalten (Partys überleben einen kurzen Rejoin), dann still prüfen
         in = wasIn && now - leftAt < 30 * 60_000L;
         probeAt = now + 4000L;
      }
      if (probeAt > 0L && now >= probeAt) {
         probeAt = 0L;
         try {
            hideUntil = now + 4000L;
            mc.getConnection().sendCommand("pl");
         } catch (Throwable e) {
            hideUntil = 0L;
         }
      }
   }

   /** Antwort auf die stille Abfrage ausblenden (Zustand wird trotzdem ausgewertet). */
   private static void hook() {
      if (hooked) {
         return;
      }
      hooked = true;
      net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
         if (overlay || System.currentTimeMillis() > hideUntil) {
            return true;
         }
         String s = message.getString().replaceAll("\u00a7.", "");
         boolean answer = s.contains("Party Members (") || s.contains("Party Leader:") || s.contains("not currently in a party")
            || s.contains("You are not in a party");
         if (answer) {
            onChat(message.getString());
            hideUntil = 0L;
            return false;
         }
         return true;
      });
   }
}
