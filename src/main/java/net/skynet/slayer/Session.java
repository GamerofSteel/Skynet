package net.skynet.slayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.common.Sessions;

/**
 * Profit-Verlauf der laufenden Sitzung (seit Spielstart oder /skynets session).
 * Gezählt wird nur aktive Slayer-Zeit (Pausen > 2 min zählen nicht) → ehrliche Coins/h.
 * Profit = Summe der Ereignisse (Drops netto, Sack-Drops, − Quest-Kosten) seit Sitzungsbeginn.
 */
public final class Session {
   private static final long SAMPLE_MS = 15000L;
   private static final int MAX_POINTS = 240;
   /** [aktive ms, Sitzungsprofit] */
   private static final List<double[]> POINTS = new ArrayList<>();
   private static double profit = 0.0;
   private static long activeMs = 0L;
   private static long lastTick = 0L;
   private static long lastSample = 0L;
   /** Bosse dieser Sitzung je Slayer, ohne die aus Pausen ("" = Slayer nicht erkannt). Einziger Zähler: Anzeige und Reset hängen beide daran. */
   private static final Map<String, Integer> KILLS = new HashMap<>();
   /** Slayer-XP dieser Bosse */
   private static long xp = 0L;
   /** Cocoon (The Primordial): Bosse und dadurch gesparte Quest-Kosten */
   private static int cocoons = 0;
   private static long saved = 0L;
   /** Beginn der Sitzung (Spielstart oder /skynets session). */
   public static volatile long startAt = System.currentTimeMillis();

   private Session() {
   }

   /** Ein besiegter Boss (t = null: Slayer nicht erkannt). In der Pause zählt er nicht mit. */
   static synchronized void kill(SlayerType t, long gain) {
      if (!Sessions.paused("slayer")) {
         KILLS.merge(t == null ? "" : t.name(), 1, Integer::sum);
         xp += gain;
      }
   }

   static synchronized void cocoon(long coins) {
      if (!Sessions.paused("slayer")) {
         cocoons++;
         saved += coins;
      }
   }

   public static synchronized void reset() {
      Sessions.clear("slayer");
      startAt = System.currentTimeMillis();
      POINTS.clear();
      profit = 0.0;
      activeMs = 0L;
      lastSample = 0L;
      KILLS.clear();
      xp = 0L;
      cocoons = 0;
      saved = 0L;
   }

   /** Jeden Frame aus dem HUD; rechnet höchstens alle 15 s neu. */
   public static synchronized void update() {
      long now = System.currentTimeMillis();
      boolean active = Slayer.recentlyActive() && !Slayer.idle() && !Sessions.paused("slayer");
      long dt = lastTick == 0L ? 0L : now - lastTick;
      lastTick = now;
      // Nur echte Spielzeit: große Lücken (Pause, Alt-Tab-Freeze) nicht mitzählen.
      if (active && dt > 0L && dt < 120000L) {
         activeMs += dt;
      }
      if (now - lastSample < SAMPLE_MS && !POINTS.isEmpty() || !active && !POINTS.isEmpty()) {
         return;
      }
      lastSample = now;
      sample();
   }

   /**
    * Ereignis: + Drop-Wert (netto, zum Drop-Zeitpunkt) oder − Quest-Kosten.
    * Ereignisbasiert statt „Gesamtprofit jetzt minus Start“: schwankende Preise und spät geladene Preislisten verfälschen so nichts.
    */
   public static synchronized void add(double coins) {
      if (!Sessions.paused("slayer")) {
         addNow(coins);
      }
   }

   /** Auch in der Pause: Drop von davor, der erst nach dem Reveal gezählt wird. */
   static synchronized void addNow(double coins) {
      if (Double.isNaN(coins) || coins == 0.0) {
         return;
      }
      profit += coins;
      sample();
   }

   private static void sample() {
      POINTS.add(new double[]{activeMs, profit});
      if (POINTS.size() > MAX_POINTS) {
         // Auflösung halbieren, Anfang und Ende bleiben.
         for (int i = POINTS.size() - 2; i > 0; i -= 2) {
            POINTS.remove(i);
         }
      }
   }

   /** Drops dieser Sitzung (ohne noch verdeckte Spin-Drops), neueste zuerst. */
   public static List<Config.Drop> drops() {
      List<Config.Drop> out = new ArrayList<>();
      for (Config.Drop d : new ArrayList<>(Config.D.drops)) {
         if (d != null && d.at >= startAt && !Sessions.skipped("slayer", d.at) && !d.manual && !Drops.veiled(d)) {
            out.add(d);
         }
      }
      out.sort((a, b) -> Long.compare(b.at, a.at));
      return out;
   }

   /** Ein Kill so kurz nach dem Drop ist der Boss, aus dem der Drop kam (nach einem Cocoon gut 5 s). */
   private static final long OWN_KILL = 10_000L;

   /** Drop ab Rang 1/3/4/5: Kill-Stand merken. */
   public static void markDrop(SlayerType t, int rank) {
      // Drop kommt vor „SLAYER QUEST COMPLETE“ → dieser Kill wird gleich noch gezählt
      int pending = Slayer.killPending() ? 1 : 0;
      for (int r : new int[]{1, 3, 4, 5}) {
         if (rank >= r) {
            mark(t.name() + ":" + r, Slayer.kills(t) + pending, false);
         }
      }
   }

   private static void mark(String key, int kills, boolean guess) {
      Config.D.dropAtKill.put(key, kills);
      if (guess) {
         Config.D.dropAtGuess.add(key);
      } else {
         Config.D.dropAtGuess.remove(key);
      }
   }

   /** Gemerkte Kill-Stände eines Slayers verwerfen (Drop entfernt, Rang geändert), since rechnet sie dann neu aus. */
   static void forget(String slayer) {
      String pre = slayer + ":";
      Config.D.dropAtKill.keySet().removeIf(k -> k.startsWith(pre));
      Config.D.dropAtGuess.removeIf(k -> k.startsWith(pre));
   }

   private static String num(int n, boolean guess) {
      return (guess ? "≈" : "") + String.format(Locale.ROOT, "%,d", Math.max(0, n));
   }

   /**
    * Bosse seit dem letzten Drop mit Rang ≥ minRank, nie gedroppt → alle Kills. „≈“ = geschätzt, weil der Drop älter ist als der
    * Kill-Verlauf (500 Bosse, alle Slayer zusammen). „12+“ oder „?“ = auch dafür zu wenig Daten.
    */
   public static String since(SlayerType t, int minRank) {
      String key = t.name() + ":" + minRank;
      Integer at = Config.D.dropAtKill.get(key);
      if (at != null) {
         return num(Slayer.kills(t) - at, Config.D.dropAtGuess.contains(key));
      }
      long last = 0L;
      for (Config.Drop d : new ArrayList<>(Config.D.drops)) {
         if (d != null && !d.manual && t.name().equals(d.slayer) && d.rank >= minRank && !Drops.veiled(d)) {
            last = Math.max(last, d.at);
         }
      }
      if (last == 0L) {
         return num(Slayer.kills(t), false);
      }
      int n = 0;
      int total = 0;
      long first = Long.MAX_VALUE; // Anfang des Verlaufs, egal welcher Slayer: davor fehlen Bosse
      for (Config.Kill k : new ArrayList<>(Config.D.kills)) {
         if (k == null) {
            continue;
         }
         first = Math.min(first, k.at);
         if (t.name().equals(k.slayer)) {
            total++;
            if (k.at - last > OWN_KILL) {
               n++;
            }
         }
      }
      int older = Slayer.kills(t) - total; // Bosse, die nicht mehr im Verlauf stehen
      boolean guess = older > 0 && first - last > OWN_KILL;
      if (guess) {
         int more = missing(t, last, first, older);
         if (more < 0) {
            return total == 0 ? "?" : n + "+";
         }
         n += more;
      }
      // festhalten, damit es ab jetzt genau weiterzählt
      mark(key, Slayer.kills(t) - n, guess);
      return num(n, guess);
   }

   /**
    * Wie viele der älteren Bosse nach dem Drop kamen, hochgerechnet aus dem Drop-Verlauf (der bleibt vollständig): Drops aller Ränge
    * verteilen sich gleichmäßig auf die Bosse. -1 = zu wenig Drops für eine Schätzung.
    */
   private static int missing(SlayerType t, long last, long first, int older) {
      int all = 0;
      int after = 0;
      for (Config.Drop d : new ArrayList<>(Config.D.drops)) {
         if (d != null && !d.manual && t.name().equals(d.slayer) && d.at > 0L && d.at < first) {
            all++;
            if (d.at > last) {
               after++;
            }
         }
      }
      return all < 20 ? -1 : (int)Math.round((double)older * after / all);
   }

   public static double profit() {
      return profit;
   }

   public static long activeMs() {
      return activeMs;
   }

   /** Alle Bosse dieser Sitzung, über alle Slayer */
   public static synchronized int kills() {
      int n = 0;
      for (int k : KILLS.values()) {
         n += k;
      }
      return n;
   }

   /** Bosse dieses Slayers in dieser Sitzung (null = alle) */
   public static synchronized int kills(SlayerType t) {
      return t == null ? kills() : KILLS.getOrDefault(t.name(), 0);
   }

   public static synchronized long xp() {
      return xp;
   }

   public static synchronized int cocoons() {
      return cocoons;
   }

   public static synchronized long saved() {
      return saved;
   }

   /** Pro Stunde, erst ab 2 min aktiver Zeit sinnvoll. */
   public static double perHour(double v) {
      return activeMs < 120000L ? Double.NaN : v * 3600000.0 / activeMs;
   }

   /** Flächen-Chart: grün über 0, rot darunter, Null-Linie grau. */
   public static synchronized void draw(GuiGraphicsExtractor g, int x, int y, int w, int h) {
      g.fill(x, y, x + w, y + h, Theme.alpha(-16777216, 90));
      if (POINTS.size() < 2) {
         return;
      }
      double tMax = Math.max(1.0, POINTS.get(POINTS.size() - 1)[0]);
      double lo = 0.0;
      double hi = 0.0;
      for (double[] p : POINTS) {
         lo = Math.min(lo, p[1]);
         hi = Math.max(hi, p[1]);
      }
      if (hi - lo < 1.0) {
         hi = lo + 1.0;
      }
      int zero = y + h - 1 - (int)((0.0 - lo) / (hi - lo) * (h - 2));
      int idx = 0;
      int prevY = -1;
      // 2-px-Spalten: halb so viele Rechtecke (jedes fill kostet im HUD spürbar Zeit), optisch gleich
      int step = 2;
      for (int c = 0; c < w; c += step) {
         int cw = Math.min(step, w - c);
         double tc = tMax * c / Math.max(1, w - 1);
         while (idx < POINTS.size() - 2 && POINTS.get(idx + 1)[0] < tc) {
            idx++;
         }
         double[] a = POINTS.get(idx);
         double[] b = POINTS.get(idx + 1);
         double k = b[0] > a[0] ? Math.max(0.0, Math.min(1.0, (tc - a[0]) / (b[0] - a[0]))) : 1.0;
         double v = a[1] + (b[1] - a[1]) * k;
         int py = y + h - 1 - (int)((v - lo) / (hi - lo) * (h - 2));
         boolean pos = v >= 0.0;
         int col = pos ? -13315175 : -43691;
         g.fill(x + c, Math.min(py, zero), x + c + cw, Math.max(py, zero) + 1, Theme.alpha(col, 70));
         int top = prevY < 0 ? py : Math.min(py, prevY);
         int bot = prevY < 0 ? py : Math.max(py, prevY);
         g.fill(x + c, top, x + c + cw, bot + 1, col);
         prevY = py;
      }
      g.fill(x, zero, x + w, zero + 1, Theme.alpha(-1, 60));
   }
}
