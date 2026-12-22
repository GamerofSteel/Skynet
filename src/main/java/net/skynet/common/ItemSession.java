package net.skynet.common;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Zählt gesammelte Items (gefiltert) aus [Sacks]-Hovers und Inventar-Zuwachs, wie money.Tracker, aber als Instanz:
 * Mining, Farming und Fishing haben je eine eigene Session. Zeit läuft nur, solange in den letzten idleMs etwas reinkam.
 */
public final class ItemSession {
   private static final Map<String, Double> PRICE = new HashMap<>();
   private static final Map<String, Long> PRICE_AT = new HashMap<>();
   private final Predicate<String> filter;
   /** Name in {@link Sessions}, "" = nicht pausierbar */
   private final String id;
   private final long idleMs;
   public final Map<String, Long> counts = new LinkedHashMap<>();
   private final Map<String, long[]> deposit = new HashMap<>();
   private final ArrayDeque<double[]> snap = new ArrayDeque<>();
   private final SackLedger ledger = new SackLedger();
   private long lastTouch = 0L;
   private long resetAt = 0L;
   private Map<String, Integer> inv = null;
   private boolean screenWasOpen = false;
   public long activeMs = 0L;
   public long lastGain = 0L;
   private long lastTick = 0L;
   private long activeAtGain = 0L;
   private double gapEma = 0.0;
   private int ticks = 0;
   /** Extra-Coins (z. B. Corpse-Loot), zählen in Coins/h mit */
   public double extraCoins = 0.0;
   public boolean inventory = true;

   public ItemSession(Predicate<String> filter, long idleMs) {
      this("", filter, idleMs);
   }

   public ItemSession(String id, Predicate<String> filter, long idleMs) {
      this.id = id;
      this.filter = filter;
      this.idleMs = idleMs;
   }

   private boolean held() {
      return Sessions.paused(this.id);
   }

   public void reset() {
      Sessions.clear(this.id);
      this.counts.clear();
      this.deposit.clear();
      this.ledger.clear();
      this.lastTouch = 0L;
      this.resetAt = System.currentTimeMillis();
      this.snap.clear();
      this.inv = null;
      this.activeMs = 0L;
      this.lastGain = 0L;
      this.activeAtGain = 0L;
      this.gapEma = 0.0;
      this.extraCoins = 0.0;
   }

   public static double price(String item) {
      long now = System.currentTimeMillis();
      Long at = PRICE_AT.get(item);
      if (at == null || now - at > 300_000L) {
         double v = Double.NaN;
         try {
            String id = ItemData.idOf(item, null);
            if (id != null && !id.isEmpty()) {
               v = Prices.value(id);
            }
         } catch (Throwable ignored) {
         }
         if (v <= 0.0) {
            v = Double.NaN;
         }
         PRICE.put(item, v);
         PRICE_AT.put(item, Double.isNaN(v) ? now - 240_000L : now);
      }
      return PRICE.getOrDefault(item, Double.NaN);
   }

   /** Zuwachs (n > 0) oder Umwandlung (n < 0). Gibt die tatsächliche Änderung zurück. */
   public long gain(String item, long n) {
      if (this.held()) {
         return 0L;
      }
      return this.gain(item, n, true);
   }

   /** live = false: Nachzügler von vor dem Insel-Wechsel, zählt mit, startet aber weder Uhr noch Fenster. */
   private long gain(String item, long n, boolean live) {
      if (!this.filter.test(item)) {
         return 0L;
      }
      long now = System.currentTimeMillis();
      if (n > 0 && (this.lastGain == 0L || now - this.lastGain >= 500L)) {
         this.snap.addLast(new double[]{this.activeMs, this.coins(), this.items()});
         while (this.snap.size() > 6) {
            this.snap.removeFirst();
         }
      }
      long before = this.counts.getOrDefault(item, 0L);
      long after = Math.max(0L, before + n);
      long d = after - before;
      if (d == 0L) {
         return 0L;
      }
      this.counts.put(item, after);
      if (n > 0 && live) {
         this.markActive(now);
      }
      return d;
   }

   /** Aktivität ohne Item (z. B. Powder, Corpse) – hält die Uhr am Laufen. */
   public void markActive(long now) {
      if (this.held()) {
         this.lastTouch = now;
         return;
      }
      long gap = now - this.lastGain;
      if (this.lastGain > 0L && gap >= 500L && gap < this.idleMs) {
         this.gapEma = this.gapEma <= 0.0 ? gap : this.gapEma * 0.7 + gap * 0.3;
      }
      if (gap >= 500L || this.lastGain == 0L) {
         this.activeAtGain = this.activeMs;
      }
      this.lastGain = now;
   }

  /** Spieler arbeitet gerade (Schlag, Baum gefällt): hält Uhr und Fenster am Laufen, ohne die Sack-Takte zu verfälschen. */
   public void touch() {
      this.lastTouch = System.currentTimeMillis();
   }

   private boolean quiet(long ms) {
      long last = Math.max(this.lastGain, this.lastTouch);
      return last == 0L || System.currentTimeMillis() - last > ms || last < World.levelAt();
   }

   /** In den letzten ms etwas gesammelt, und zwar auf dieser Insel. */
   public boolean recent(long ms) {
      return !this.quiet(ms);
   }

   public double coins() {
      double s = this.extraCoins;
      for (Map.Entry<String, Long> e : this.counts.entrySet()) {
         double p = price(e.getKey());
         if (!Double.isNaN(p)) {
            s += p * e.getValue();
         }
      }
      return s;
   }

   /** Gesammelte Menge in Grund-Items (ein Enchanted Fig Log = 160 Stämme), damit Kompaktieren sie nicht verändert. */
   public long items() {
      long s = 0L;
      for (Map.Entry<String, Long> e : this.counts.entrySet()) {
         s += e.getValue() * net.skynet.money.Compact.units(e.getKey());
      }
      return s;
   }

   public long items(Predicate<String> which) {
      long s = 0L;
      for (Map.Entry<String, Long> e : this.counts.entrySet()) {
         if (which.test(e.getKey())) {
            s += e.getValue() * net.skynet.money.Compact.units(e.getKey());
         }
      }
      return s;
   }

   public double perHour(double v) {
      return this.activeMs < 20_000L ? Double.NaN : v * 3_600_000.0 / this.activeMs;
   }

   public boolean idle() {
      return this.quiet(this.idleMs);
   }

   private double est(double v, int k) {
      if (this.idle() || v <= 0.0 || this.snap.isEmpty()) {
         return v;
      }
      double[] o = this.snap.peekFirst();
      double dt = this.activeAtGain - o[0];
      double rate;
      if (dt >= 5000.0) {
         rate = (v - o[k]) / dt;
      } else if (this.activeAtGain > 0L) {
         rate = v / this.activeAtGain;
      } else {
         return v;
      }
      double cap = this.gapEma > 0.0 ? Math.min(this.gapEma, 60_000.0) : 30_000.0;
      long since = this.activeMs - this.activeAtGain;
      if (since > cap * 1.5) {
         return v;
      }
      return v + Math.max(0.0, rate) * Math.max(0L, Math.min(since, (long)cap));
   }

   /** Geschätzte Session-Coins jetzt (läuft zwischen den gebündelten Sack-Meldungen flüssig weiter). */
   public double estCoins() {
      return this.est(this.coins(), 1);
   }

   public double estItems() {
      return this.est(this.items(), 2);
   }

   public void onChat(Component msg) {
      SackLedger.Msg m = SackLedger.read(msg, System.currentTimeMillis());
      if (m != null) {
         this.sacks(m);
      }
   }

   void sacks(SackLedger.Msg m) {
      if (m.mostlyBefore(this.resetAt)) {
         return;
      }
      // Gesammelt in der Pause: zählt nicht. Eine Meldung über die Zeit davor zählt noch.
      if (Sessions.skipped(this.id, (m.from() + m.at()) / 2L)) {
         this.touch();
         return;
      }
      boolean live = m.from() >= World.levelAt() && !this.held();
      Map<String, Long> spent = this.ledger.spent(m);
      for (Map.Entry<String, Long> a : m.added().entrySet()) {
         String item = a.getKey();
         long n = a.getValue();
         long[] dep = this.deposit.get(item);
         if (dep != null) {
            long take = m.at() - dep[1] < 120_000L ? Math.min(n, dep[0]) : 0L;
            dep[0] -= take;
            n -= take;
            if (dep[0] <= 0L || take == 0L) {
               this.deposit.remove(item);
            }
         }
         if (n > 0L) {
            this.gain(item, n, live);
         }
      }
      for (Map.Entry<String, Long> e : spent.entrySet()) {
         this.gain(e.getKey(), -e.getValue(), false);
      }
   }

   /** Jeden Client-Tick aufrufen. counting = Bereich aktiv (z. B. in den Minen). */
   public void tick(Minecraft mc, boolean counting) {
      long now = System.currentTimeMillis();
      if (this.lastTick > 0L && !this.idle() && !this.held()) {
         this.activeMs += Math.min(1000L, now - this.lastTick);
      }
      this.lastTick = now;
      if (mc.player == null || !this.inventory || ++this.ticks % 10 != 0) {
         return;
      }
      if (!counting || this.held()) {
         this.inv = null;
         return;
      }
      if (mc.gui.screen() != null) {
         this.screenWasOpen = true;
         return;
      }
      Map<String, Integer> cur = new HashMap<>();
      var items = mc.player.getInventory().getNonEquipmentItems();
      for (int i = 0; i < items.size(); i++) {
         ItemStack st = items.get(i);
         if (!st.isEmpty()) {
            String name = SackLedger.name(st.getHoverName().getString());
            if (!name.isEmpty() && this.filter.test(name)) {
               cur.merge(name, st.getCount(), Integer::sum);
            }
         }
      }
      if (this.inv == null || this.screenWasOpen) {
         if (this.inv != null) {
            this.deposits(this.inv, cur);
         }
         this.inv = cur;
         this.screenWasOpen = false;
         return;
      }
      for (Map.Entry<String, Integer> e : cur.entrySet()) {
         int d = e.getValue() - this.inv.getOrDefault(e.getKey(), 0);
         if (d > 0) {
            this.gain(e.getKey(), d);
            this.ledger.up(e.getKey(), d, now);
         }
      }
      // Abgänge (Kompaktieren, in den Sack gewandert): abziehen, die [Sacks]-Meldung bzw. das kompaktierte Item zählt wieder
      for (Map.Entry<String, Integer> e : this.inv.entrySet()) {
         int d = cur.getOrDefault(e.getKey(), 0) - e.getValue();
         if (d < 0 && this.counts.containsKey(e.getKey())) {
            this.gain(e.getKey(), d);
         }
      }
      this.inv = cur;
   }

   private void deposits(Map<String, Integer> was, Map<String, Integer> now) {
      long t = System.currentTimeMillis();
      for (Map.Entry<String, Integer> e : was.entrySet()) {
         int d = e.getValue() - now.getOrDefault(e.getKey(), 0);
         if (d > 0 && this.counts.containsKey(e.getKey())) {
            long[] dep = this.deposit.computeIfAbsent(e.getKey(), k -> new long[]{0L, t});
            if (t - dep[1] > 120_000L) {
               dep[0] = 0L;
            }
            dep[0] += d;
            dep[1] = t;
         }
      }
   }

   public List<Map.Entry<String, Long>> top(int n) {
      List<Map.Entry<String, Long>> l = new ArrayList<>(this.counts.entrySet());
      l.removeIf(e -> e.getValue() <= 0L);
      l.sort((a, b) -> {
         double va = price(a.getKey());
         double vb = price(b.getKey());
         va = Double.isNaN(va) ? 0 : va * a.getValue();
         vb = Double.isNaN(vb) ? 0 : vb * b.getValue();
         return va != vb ? Double.compare(vb, va) : Long.compare(b.getValue(), a.getValue());
      });
      return l.size() > n ? l.subList(0, n) : l;
   }

   // ---- Formatierung ----

   public static String coinsFmt(double v) {
      if (Double.isNaN(v)) {
         return "–";
      }
      try {
         return Prices.coins(v);
      } catch (Throwable e) {
         return String.format(java.util.Locale.ROOT, "%,.0f", v);
      }
   }

   public static String num(double v) {
      if (Double.isNaN(v)) {
         return "–";
      }
      if (Math.abs(v) >= 1_000_000) {
         return String.format(java.util.Locale.ROOT, "%.2fM", v / 1_000_000);
      }
      if (Math.abs(v) >= 10_000) {
         return String.format(java.util.Locale.ROOT, "%.1fk", v / 1000);
      }
      return String.format(java.util.Locale.ROOT, "%,.0f", v);
   }

   public static String time(long ms) {
      long s = ms / 1000L;
      return String.format(java.util.Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
   }
}
