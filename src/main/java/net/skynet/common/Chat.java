package net.skynet.common;

import java.util.regex.Pattern;

/** Gemeinsame Chat-Helfer: Spieler-/Party-/Gilden-/Privat-Chat erkennen, damit nur Systemmeldungen auslösen. */
public final class Chat {
   /** „[280] [MVP+] Name: …“, „[280] ❂ [MVP+] Name: …“ (Emblem), „♲ Name [GUILD]: …“, „Name: …“ */
   private static final Pattern PLAYER = Pattern.compile("^(?:(?:\\[[^\\]]{1,24}\\]|[^\\w\\s\\[]{1,2})\\s*){0,5}[A-Za-z0-9_]{2,16}(?: \\[[^\\]]{1,10}\\])?: .*");

   private Chat() {
   }

   /** true = Zeile wurde von einem Spieler geschrieben (alle Kanäle, Handel). */
   public static boolean isPlayer(String line) {
      String l = Theme.strip(line).trim();
      if (l.startsWith("Party >") || l.startsWith("Guild >") || l.startsWith("Officer >") || l.startsWith("Co-op >")
         || l.startsWith("From ") || l.startsWith("To ")) {
         return true;
      }
      if (l.startsWith("[NPC]") || l.startsWith("[SkyNet") || l.startsWith("[Sacks]")) {
         return false;
      }
      return PLAYER.matcher(l).matches();
   }

   public static long num(String s) {
      String n = s == null ? "" : s.replaceAll("[^0-9]", "");
      if (n.isEmpty() || n.length() > 15) {
         return 0L;
      }
      return Long.parseLong(n);
   }
}
