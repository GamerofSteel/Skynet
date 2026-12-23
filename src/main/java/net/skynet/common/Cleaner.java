package net.skynet.common;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/** Entfernt Farbcodes und Sonderzeichen; Scoreboard, Tab-Liste und Namen wiederholen sich ständig, daher mit Speicher. */
public final class Cleaner {
   private static final int MAX = 4096;
   private final Pattern junk;
   private final Map<String, String> done = new ConcurrentHashMap<>();

   /** keep: Zeichen, die zusätzlich zu Buchstaben, Ziffern, Satzzeichen und Leerzeichen bleiben */
   public Cleaner(String keep) {
      this.junk = Pattern.compile("[^\\p{L}\\p{N}\\p{P}\\p{Zs}" + keep + "]");
   }

   public String of(String s) {
      if (s == null || s.isEmpty()) {
         return "";
      }
      String c = this.done.get(s);
      if (c == null) {
         c = this.junk.matcher(Theme.strip(s)).replaceAll("").trim();
         if (this.done.size() >= MAX) {
            this.done.clear();
         }
         this.done.put(s, c);
      }
      return c;
   }
}
