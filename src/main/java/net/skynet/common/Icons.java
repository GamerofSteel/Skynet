package net.skynet.common;

/**
 * Hypixel schickt Symbole inzwischen als eigene Font-Zeichen (U+E000 bis U+F8FF) statt ⏣ ❤ ✯ und Co.
 * Hier werden sie wieder zu den alten Zeichen, damit Chat, Scoreboard, Tab-Liste, Namensschilder und
 * Item-Texte überall gleich gelesen werden. Unbekannte (z. B. der Mob-Typ vor dem Namen) fallen weg.
 */
public final class Icons {
   private static final char FIRST = '\uE000';
   private static final char LAST = '\uF8FF';
   private static final char[] OLD = new char[256];

   static {
      put(0xE001, '⚔'); // Attack Speed
      put(0xE002, '๑'); // Ability Damage
      put(0xE003, '✎'); // Intelligence
      put(0xE004, '⚡'); // Mana Regen
      put(0xE006, '❄'); // Cold Resistance
      put(0xE007, '☠'); // Crit Damage
      put(0xE008, '❈'); // Defense
      put(0xE009, '⚓'); // Double Hook Chance
      put(0xE00B, '⫽'); // Ferocity
      put(0xE00C, '☂'); // Fishing Speed
      put(0xE00D, '❁'); // Strength
      put(0xE010, '❤'); // Health
      put(0xE011, '❣'); // Health Regen
      put(0xE012, '♨'); // Heat Resistance
      put(0xE013, '♣'); // Pet Growth, früher Pet Luck
      put(0xE014, '☄'); // Mending
      put(0xE015, '⸕'); // Mining Speed
      put(0xE017, 'ʬ'); // Overflow Mana
      put(0xE018, 'ൠ'); // Pest
      put(0xE019, 'ൠ'); // Bonus Pest Chance
      put(0xE01A, '✯'); // Magic Find
      put(0xE01C, '✧'); // Pristine
      put(0xE01F, '♥'); // Hearts
      put(0xE020, 'ф'); // Rift Time, Gebiet im Rift
      put(0xE021, 'α'); // Sea Creature Chance
      put(0xE022, '✦'); // Speed
      put(0xE023, '∮'); // Sweep
      put(0xE025, '⛃'); // Treasure Chance
      put(0xE027, '❂'); // True Defense
      put(0xE028, '♨'); // Vitality
      put(0xE02A, '♔'); // Trophy Chance
      put(0xE02C, '☣'); // Crit Chance
      put(0xE050, '❁'); // Damage
      put(0xE051, '☘'); // Farming Fortune
      put(0xE053, '☘'); // Mining Fortune
      put(0xE054, '☘'); // Foraging Fortune
      put(0xE05B, '☘'); // Hunting Fortune
      put(0xE067, '⏣'); // Gebiet
      put(0xE068, '⚚'); // Starred-Version eines Items
      put(0xE07F, 'ൠ'); // Pest (viele)
   }

   private Icons() {
   }

   private static void put(int icon, char old) {
      OLD[icon - FIRST] = old;
   }

   private static boolean is(char c) {
      return c >= FIRST && c <= LAST;
   }

   /** Derselbe Text mit den alten Symbolen. Ohne Font-Zeichen kommt der Text unverändert zurück. */
   public static String plain(String s) {
      if (s == null) {
         return "";
      }
      int n = s.length();
      int i = 0;
      while (i < n && !is(s.charAt(i))) {
         i++;
      }
      if (i == n) {
         return s;
      }
      StringBuilder b = new StringBuilder(n).append(s, 0, i);
      for (; i < n; i++) {
         char c = s.charAt(i);
         if (!is(c)) {
            b.append(c);
            continue;
         }
         char old = c - FIRST < OLD.length ? OLD[c - FIRST] : 0;
         if (old != 0) {
            b.append(old);
         } else if ((b.length() == 0 || b.charAt(b.length() - 1) == ' ') && i + 1 < n && s.charAt(i + 1) == ' ') {
            i++; // kein doppeltes Leerzeichen, wo das Symbol stand
         }
      }
      return b.toString();
   }
}