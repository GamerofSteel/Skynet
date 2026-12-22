package net.skynet.hollows;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Commissions aus der Tab-Liste und ihr Tempo. Ohne Minecraft-Klassen, damit testbar; Anzeige in {@link CommsHud}. */
public final class Comms {
   private static final Pattern LINE = Pattern.compile("^(.+?): (DONE|[\\d.,]+%)$");
   private static final Pattern DONE = Pattern.compile("^(.+?) Commission Complete!.*$");
   /** Wortlaut im Menü nicht belegt, daher großzügig: „400 HOTM Exp“, „+400 Heart of the Mountain XP“ … */
   private static final Pattern XP = Pattern.compile("(?i)([\\d,]+)x? (?:HOTM|Heart of the Mountain) (?:Exp|XP|Experience)");
   /** so lange ohne Fortschritt zählt als Pause */
   static final long IDLE = 5 * 60_000L;
   /** Chat und Tab-Liste melden dieselbe Commission kurz nacheinander */
   private static final long SAME = 30_000L;

   /** pct 0–100, 100 = fertig */
   public record Entry(String name, double pct) {
      public boolean done() {
         return this.pct >= 100.0;
      }
   }

   private List<Entry> entries = List.of();
   private final Map<String, Double> last = new HashMap<>();
   private final Map<String, Long> doneAt = new HashMap<>();
   private long activeMs = 0L;
   private long lastEvent = 0L;
   private int done = 0;

   /** Block „Commissions:“ aus der sortierten Tab-Liste; null = Widget fehlt. */
   public static List<Entry> parse(List<String> tab) {
      int i = -1;
      for (int k = 0; k < tab.size(); k++) {
         if (tab.get(k).trim().equals("Commissions:")) {
            i = k;
            break;
         }
      }
      if (i < 0) {
         return null;
      }
      List<Entry> l = new ArrayList<>();
      for (int k = i + 1; k < tab.size() && l.size() < 8; k++) {
         String s = tab.get(k).trim();
         if (s.equals("Info")) {
            continue; // Spaltenkopf, wenn der Block über zwei Spalten geht
         }
         Matcher m = LINE.matcher(s);
         if (!m.matches()) {
            break;
         }
         String v = m.group(2);
         double p = 100.0;
         if (!v.equals("DONE")) {
            try {
               p = Math.min(100.0, Double.parseDouble(v.substring(0, v.length() - 1).replace(",", "")));
            } catch (NumberFormatException e) {
               break;
            }
         }
         l.add(new Entry(m.group(1).trim(), p));
      }
      return l;
   }

   private static String key(String n) {
      return n.trim().toLowerCase(Locale.ROOT);
   }

   /** Neuer Tab-Stand. */
   void update(List<Entry> now, long t) {
      if (now == null || now.isEmpty()) {
         return; // Tab-Liste baut sich nach einem Serverwechsel erst auf
      }
      boolean moved = this.lastEvent == 0L;
      for (Entry e : now) {
         Double old = this.last.get(key(e.name));
         if (old != null && e.pct > old) {
            moved = true;
            if (e.done()) {
               this.complete(e.name, t);
            }
         }
      }
      this.last.clear();
      for (Entry e : now) {
         this.last.put(key(e.name), e.pct);
      }
      this.entries = List.copyOf(now);
      if (moved) {
         this.event(t);
      }
   }

   /** true = Zeile meldet eine fertige Commission */
   boolean chat(String plain, long t) {
      Matcher m = DONE.matcher(plain.trim());
      if (!m.matches()) {
         return false;
      }
      this.complete(m.group(1), t);
      this.event(t);
      return true;
   }

   private void complete(String name, long t) {
      Long at = this.doneAt.get(key(name));
      if (at == null || t - at > SAME) {
         this.done++;
      }
      this.doneAt.put(key(name), t);
   }

   private void event(long t) {
      this.activeMs = this.active(t);
      this.lastEvent = t;
   }

   /** Aktive Zeit; eine Lücke über IDLE zählt gar nicht mit. */
   long active(long t) {
      long gap = this.lastEvent == 0L ? 0L : t - this.lastEvent;
      return this.activeMs + (gap > 0L && gap <= IDLE ? gap : 0L);
   }

   boolean paused(long t) {
      return this.lastEvent > 0L && t - this.lastEvent > IDLE;
   }

   int done() {
      return this.done;
   }

   List<Entry> entries() {
      return this.entries;
   }

   /** Durchschnitt pro Commission in ms, 0 = noch keine fertig */
   long avg(long t) {
      return this.done == 0 ? 0L : this.active(t) / this.done;
   }

   double xpPerHour(long t, int xp) {
      long a = this.avg(t);
      return a <= 0L ? 0.0 : 3_600_000.0 / a * xp;
   }

   void reset() {
      this.last.clear();
      this.doneAt.clear();
      this.activeMs = 0L;
      this.lastEvent = 0L;
      this.done = 0;
   }

   /** HotM-XP aus einer Menüzeile, 0 = keine */
   static int xp(String line) {
      Matcher m = XP.matcher(line);
      if (!m.find()) {
         return 0;
      }
      String n = m.group(1).replace(",", "");
      return n.isEmpty() || n.length() > 6 ? 0 : Integer.parseInt(n);
   }
}
