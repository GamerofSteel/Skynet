package net.skynet.slayer;

import java.util.ArrayList;
import java.util.List;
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
   private static int killBase = -1;
   private static int pauseKills = 0;
   /** Beginn der Sitzung (Spielstart oder /skynets session). */
   public static volatile long startAt = System.currentTimeMillis();

   static {
      Sessions.listen("slayer", Session::onPause);
   }

   private Session() {
   }

   /** Bosse aus der Pause zählen nicht mit. */
   private static synchronized void onPause(boolean on) {
      if (on) {
         pauseKills = Slayer.sessionKills;
      } else {
         killBase = Math.max(0, killBase) + Math.max(0, Slayer.sessionKills - pauseKills);
      }
   }

   public static synchronized void reset() {
      Sessions.clear("slayer");
      startAt = System.currentTimeMillis();
      POINTS.clear();
      profit = 0.0;
      activeMs = 0L;
      lastSample = 0L;
      killBase = Slayer.sessionKills;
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
      if (killBase < 0) {
         killBase = Slayer.sessionKills;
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

   /**
    * Bosse seit dem letzten Drop mit Rang ≥ minRank (für diesen Slayer), aus Kill- und Drop-Verlauf.
    * Nie gedroppt → alle Kills. Reicht der Kill-Verlauf (500) nicht so weit zurück, endet der Text mit „+“.
    */
   /** Drop ab Rang 1/3/4/5: Kill-Stand merken. */
   public static void markDrop(SlayerType t, int rank) {
      if (Config.D.dropAtKill == null) {
         Config.D.dropAtKill = new java.util.HashMap<>();
      }
      // Drop kam vor „SLAYER QUEST COMPLETE“ (Boss lebt noch / gerade tot) → dieser Kill wird gleich noch gezählt
      int pending = Slayer.status == Slayer.Status.BOSS ? 1 : 0;
      for (int r : new int[]{1, 3, 4, 5}) {
         if (rank >= r) {
            Config.D.dropAtKill.put(t.name() + ":" + r, Slayer.kills(t) + pending);
         }
      }
   }

   public static String since(SlayerType t, int minRank) {
      Integer at = Config.D.dropAtKill == null ? null : Config.D.dropAtKill.get(t.name() + ":" + minRank);
      if (at != null) {
         return String.valueOf(Math.max(0, Slayer.kills(t) - at));
      }
      long last = 0L;
      for (Config.Drop d : new ArrayList<>(Config.D.drops)) {
         if (d != null && !d.manual && t.name().equals(d.slayer) && d.rank >= minRank && !Drops.veiled(d)) {
            last = Math.max(last, d.at);
         }
      }
      if (last == 0L) {
         return String.valueOf(Slayer.kills(t));
      }
      int n = 0;
      int total = 0;
      long oldest = Long.MAX_VALUE;
      for (Config.Kill k : new ArrayList<>(Config.D.kills)) {
         if (k != null && t.name().equals(k.slayer)) {
            oldest = Math.min(oldest, k.at);
            total++;
            if (k.at > last) {
               n++;
            }
         }
      }
      if (total == 0 && last > 0L) {
         return "?"; // keine Kills dieses Slayers mehr im Verlauf: unbekannt bis zum nächsten Drop
      }
      if (oldest > last && Config.D.kills.size() >= 500) {
         return n + "+";
      }
      // exakt aus dem Verlauf → Kill-Stand festhalten, damit es auch nach 500 Kills exakt bleibt
      if (Config.D.dropAtKill == null) {
         Config.D.dropAtKill = new java.util.HashMap<>();
      }
      Config.D.dropAtKill.put(t.name() + ":" + minRank, Slayer.kills(t) - n);
      return String.valueOf(n);
   }

   public static double profit() {
      return profit;
   }

   public static long activeMs() {
      return activeMs;
   }

   public static int kills() {
      int now = Sessions.paused("slayer") ? pauseKills : Slayer.sessionKills;
      return Math.max(0, now - Math.max(0, killBase));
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
