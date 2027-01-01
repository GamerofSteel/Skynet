package net.skynet.slayer;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Rechenlogik des Blaze-Solvers ohne Minecraft: Schilder lesen und die nächste Aktion bestimmen. */
public final class BlazeLogic {
   /** Hellion-Shield-Farbe; dagger 0 = Firedust-Reihe (Ashen/Auric), 1 = Twilight-Reihe (Spirit/Crystal). */
   public enum Att {
      ASHEN(0, 0xFF9AA3B2, 0xFF4A505E),
      AURIC(0, 0xFFFFD23F, 0xFFB07A00),
      SPIRIT(1, 0xFFF6FAFF, 0xFFA9B7CC),
      CRYSTAL(1, 0xFF55E6FF, 0xFF0E8CB4);

      public final int dagger;
      public final int color;
      public final int dark;

      Att(int dagger, int color, int dark) {
         this.dagger = dagger;
         this.color = color;
         this.dark = dark;
      }

      public Att other() {
         return switch (this) {
            case ASHEN -> AURIC;
            case AURIC -> ASHEN;
            case SPIRIT -> CRYSTAL;
            case CRYSTAL -> SPIRIT;
         };
      }
   }

   public enum Act {
      /** richtiger Dolch, richtige Seite */
      HIT,
      /** richtiger Dolch, Rechtsklick wechselt die Seite */
      CLICK,
      /** anderer Dolch, steht schon richtig */
      SWAP,
      /** anderer Dolch und danach Rechtsklick */
      SWAP_CLICK,
      /** Dolch nicht in der Hotbar */
      MISSING,
      /** kein Schild oder Boss gerade unverwundbar */
      WAIT
   }

   /** att = null und immune = true: „IMMUNE“ (Dämonen leben noch). */
   public record Shield(Att att, int hits, boolean immune) {
   }

   public record Pillar(int seconds, int hits) {
   }

   public static final int MAX_HITS = 8;
   private static final Pattern SHIELD = Pattern.compile("\\b(ASHEN|SPIRIT|CRYSTAL|AURIC|IMMUNE)\\b(?:[^\\p{L}\\d]{1,4}(\\d+))?");
   private static final Pattern PILLAR = Pattern.compile("^(\\d+)s (\\d+) hits?$");
   private static final Pattern LORE = Pattern.compile("^Attuned: (Ashen|Auric|Spirit|Crystal)\\b");
   private static final String[][] NAMES = {
      {"Firedust Dagger", "Kindlebane Dagger", "Pyrochaos Dagger"},
      {"Twilight Dagger", "Mawdredge Dagger", "Deathripper Dagger"}
   };
   private static final String[][] IDS = {
      {"FIREDUST_DAGGER", "BURSTFIRE_DAGGER", "HEARTFIRE_DAGGER"},
      {"MAWDUST_DAGGER", "BURSTMAW_DAGGER", "HEARTMAW_DAGGER"}
   };

   private BlazeLogic() {
   }

   /** Ⓠ → Q usw. (Namen der Dämonen sind in Kreis-Buchstaben geschrieben). */
   public static String plain(String s) {
      StringBuilder b = new StringBuilder(s.length());
      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         b.append(c >= 'Ⓐ' && c <= 'Ⓩ' ? (char)('A' + c - 'Ⓐ') : c);
      }
      return b.toString();
   }

   /** „Boss“, „Quazii“, „Typhoeus“ oder null. */
   public static String mob(String tag) {
      String t = plain(tag).toUpperCase(Locale.ROOT);
      return t.contains("QUAZII") ? "Quazii" : t.contains("TYPHOEUS") ? "Typhoeus" : t.contains("INFERNO DEMONLORD") ? "Boss" : null;
   }

   public static Shield shield(String tag) {
      Matcher m = SHIELD.matcher(tag);
      if (!m.find()) {
         return null;
      }
      if (m.group(1).equals("IMMUNE")) {
         return new Shield(null, 0, true);
      }
      return new Shield(Att.valueOf(m.group(1)), m.group(2) == null ? -1 : Math.min(MAX_HITS, Integer.parseInt(m.group(2))), false);
   }

   public static Pillar pillar(String tag) {
      Matcher m = PILLAR.matcher(tag.trim());
      return m.matches() ? new Pillar(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))) : null;
   }

   /** Dolch-Reihe aus Item-Name oder ID, -1 = kein Blaze-Dolch. */
   public static int dagger(String name, String id) {
      for (int d = 0; d < 2; d++) {
         for (int i = 0; i < 3; i++) {
            if (name.contains(NAMES[d][i]) || IDS[d][i].equals(id)) {
               return d;
            }
         }
      }
      return -1;
   }

   public static Att lore(String line) {
      Matcher m = LORE.matcher(line.trim());
      return m.find() ? Att.valueOf(m.group(1).toUpperCase(Locale.ROOT)) : null;
   }

   /** Titel nach dem Rechtsklick: genau der Name der Seite. */
   public static Att title(String s) {
      String t = s.trim();
      for (Att a : Att.values()) {
         if (a.name().equals(t)) {
            return a;
         }
      }
      return null;
   }

   /** Seite am Item-Material erkennen (Stein, Gold, Eisen, Diamant), falls die Lore nichts sagt. */
   public static Att material(int dagger, String itemPath) {
      if (dagger == 0) {
         return itemPath.startsWith("golden_") ? Att.AURIC : itemPath.startsWith("stone_") ? Att.ASHEN : null;
      }
      return itemPath.startsWith("diamond_") ? Att.CRYSTAL : itemPath.startsWith("iron_") ? Att.SPIRIT : null;
   }

   /**
    * @param held  Dolch in der Hand (0/1), sonst -1
    * @param slots Hotbar-Platz je Dolch, -1 = nicht dabei
    * @param modes aktive Seite je Dolch, null = unbekannt
    */
   public static Act act(Att need, int held, int[] slots, Att[] modes) {
      if (need == null) {
         return Act.WAIT;
      }
      int d = need.dagger;
      if (held == d) {
         return modes[d] == need || modes[d] == null ? Act.HIT : Act.CLICK;
      }
      if (slots[d] < 0) {
         return Act.MISSING;
      }
      return modes[d] == need || modes[d] == null ? Act.SWAP : Act.SWAP_CLICK;
   }

   /** Note nach dem Kampf: wie oft der falsche Dolch getroffen hat. */
   public static String grade(int wrong) {
      return wrong == 0 ? "S+" : wrong <= 3 ? "S" : wrong <= 8 ? "A" : wrong <= 16 ? "B" : "C";
   }
}
