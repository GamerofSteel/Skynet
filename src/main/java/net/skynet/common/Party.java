package net.skynet.common;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.skynet.Store;

/**
 * Party-Erkennung rein passiv (Hypixel-konform, SkyNet sendet dafür KEINEN Befehl):
 * Chat-Meldungen, Tab-Liste („Party (n)“ / „Party: (n)“) und der gespeicherte Zustand über Rejoin/Neustart.
 * Tippt der Spieler selbst /pl, wird die Antwort normal mitgelesen.
 */
public final class Party {
   public static volatile boolean in = false;

   /** Hypixel wirft Offline-Mitglieder nach 5 min aus der Party; etwas Puffer. */
   private static final long REJOIN_KEEP = 6 * 60_000L;
   private static final Pattern TAB = Pattern.compile("^Party:? \\((\\d+)\\)");

   private static boolean online = false;
   private static long tabAt = 0L;
   private static long saveAt = 0L;

   private Party() {
   }

   /** Hypixel nimmt nur etwa einen Befehl pro Sekunde an, der zweite Drop im selben Moment ging sonst verloren. */
   private static final long GAP = 1300L;
   private static final int MAX_WAITING = 6;
   private static final Queue<String> WAITING = new ConcurrentLinkedQueue<>();
   private static long saidAt = 0L;

   /** Zeile in den Party-Chat, falls man in einer Party ist. Mehrere kurz hintereinander gehen mit Abstand raus. */
   public static void say(String text) {
      if (in && WAITING.size() < MAX_WAITING) {
         WAITING.add(text);
      }
   }

   private static void speak(Minecraft mc, long now) {
      if (WAITING.isEmpty()) {
         return;
      }
      if (!in) {
         WAITING.clear();
      } else if (now - saidAt >= GAP) {
         saidAt = now;
         mc.getConnection().sendCommand("pc " + WAITING.poll());
      }
   }

   /** Hypixel schickt Party-Meldungen als EINE Nachricht mit „-----“-Rahmen: jede Zeile einzeln prüfen. */
   public static void onChat(String raw) {
      if (raw != null) {
         for (String line : raw.split("\n")) {
            Boolean r = classify(line);
            if (r != null) {
               set(r);
            }
         }
      }
   }

   /** true = in Party, false = keine Party, null = nichts Neues. Öffentlich für Tests. */
   public static Boolean classify(String raw) {
      String s = raw.replaceAll("§.", "").replaceAll("\\s+", " ").trim();
      if (s.isEmpty() || s.startsWith("---")) {
         return null;
      }
      if (s.startsWith("Party > ")) {
         return true;
      }
      if (s.startsWith("Party Members (")
         || s.startsWith("Party Leader:")
         || s.startsWith("Party Moderators:")
         || s.startsWith("You'll be partying with:")) {
         return true;
      }
      // alles andere mit „Name: Text“ ist Spieler-Chat (All/Guild/Coop/DM) → nicht fälschbar machen
      if (s.contains(": ")) {
         return null;
      }
      if (s.contains("not currently in a party")
         || s.contains("currently not in a party")
         || s.contains("You are not in a party")
         || s.startsWith("You left the party")
         || s.contains("party was disbanded")
         || s.contains("has disbanded the party")
         || s.startsWith("You have been kicked from the party")
         || s.startsWith("You have been removed from the party")) {
         return false;
      }
      if (s.contains("invited you to join their party") || s.contains("has invited you")) {
         return null; // nur Einladung, noch nicht drin
      }
      if (s.startsWith("You have joined ") && s.contains("party")
         || s.endsWith(" joined the party.")
         || s.endsWith(" has left the party.")
         || s.endsWith(" has been removed from the party.")
         || s.contains(" was removed from your party because they disconnected")
         || s.contains(" invited ") && s.contains(" to the party!")
         || s.startsWith("Party Finder >") && (s.contains("joined the dungeon group") || s.contains("Your party has been queued"))
         || s.startsWith("The party was transferred to ")
         || s.contains(" has promoted ") && s.contains("Party")
         || s.contains(" has demoted ") && s.contains("Party")) {
         return true;
      }
      return null;
   }

   /** Tab-Zeile „Party (3)“ / „Party: (3)“ → Mitgliederzahl, sonst -1. Öffentlich für Tests. */
   public static int tabCount(String line) {
      Matcher m = TAB.matcher(line.trim());
      return m.find() ? Integer.parseInt(m.group(1)) : -1;
   }

   private static void set(boolean v) {
      in = v;
      remember(true);
   }

   private static void remember(boolean force) {
      long now = System.currentTimeMillis();
      if (!force && now - saveAt < 60_000L) {
         return;
      }
      saveAt = now;
      if (Store.S.partyIn != in || in) {
         Store.S.partyIn = in;
         Store.S.partySeenAt = now;
         Store.save();
      }
   }

   public static void tick(Minecraft mc) {
      long now = System.currentTimeMillis();
      boolean on = mc.getConnection() != null && mc.player != null;
      if (!on) {
         if (online) {
            online = false;
            remember(true); // Zeitpunkt des Verlassens merken
            WAITING.clear();
         }
         return;
      }
      if (!online) {
         online = true;
         // Partys überleben einen kurzen Rejoin/Neustart; danach korrigieren Chat/Tab den Zustand
         in = Store.S.partyIn && now - Store.S.partySeenAt < REJOIN_KEEP;
      }
      if (now - tabAt >= 2000L) {
         tabAt = now;
         for (String line : World.tab()) {
            int n = tabCount(line);
            if (n >= 0) {
               if ((n >= 2) != in) {
                  set(n >= 2);
               }
               break;
            }
         }
      }
      speak(mc, now);
      if (in) {
         remember(false); // „noch drin“ regelmäßig aktualisieren, damit der Rejoin-Puffer stimmt
      }
   }
}
