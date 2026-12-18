package net.skynet.bazaar;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.skynet.bazaar.Order.Status;
import net.skynet.bazaar.Order.Verdict;
import net.skynet.common.Theme;

/** Eigene Orders: aus dem Menü lesen, per Chat nachführen, mit dem Orderbuch vergleichen. Ohne Minecraft-Klassen, damit testbar. */
public final class Orders {
   static final Pattern TITLE = Pattern.compile("^(?:Co-op|Your) Bazaar Orders$");
   private static final Pattern NAME = Pattern.compile("^(BUY|SELL) (.+)$");
   private static final Pattern AMOUNT = Pattern.compile("^(?:Order|Offer) amount: ([\\d,]+)x$");
   private static final Pattern FILLED = Pattern.compile("^Filled: ([\\d.,]+[kKmM]?)/[\\d.,]+[kKmM]? \\(?([\\d.,]+)%\\)?!?$");
   static final Pattern UNIT = Pattern.compile("^(?:Price per unit|Unit price): ([\\d.,]+) coins$");
   /** bis zu dieser Unsicherheit gilt ein Preis als exakt (Bazaar-Schritt = 0,1) */
   static final double EXACT = 0.049;
   private static final Pattern CLAIM = Pattern.compile("^You have ([\\d,]+) (items?|coins) to claim!$");
   private static final Pattern BY = Pattern.compile("^By: (?:\\[[^\\]]+\\] )?(\\S+)$");

   private static final String NUM = "([\\d.,]+[kKmMbB]?)";
   private static final Pattern SETUP = Pattern.compile("^\\[Bazaar\\] (Buy Order|Sell Offer) Setup! ([\\d,]+)x\\s+(.+) for " + NUM + " coins\\.?$");
   private static final Pattern DONE = Pattern.compile("^\\[Bazaar\\] Your (co-op )?(Buy Order|Sell Offer) for ([\\d,]+)x\\s+(.+) was filled!$");
   private static final Pattern SOLD = Pattern.compile("^\\[Bazaar\\] Claimed " + NUM + " coins from selling ([\\d,]+)x\\s+(.+) at " + NUM + " each!$");
   private static final Pattern GOT = Pattern.compile("^\\[Bazaar\\] Claimed ([\\d,]+)x\\s+(.+) worth " + NUM + " coins bought for " + NUM + " each!$");
   private static final Pattern BACK_ITEM = Pattern.compile("^\\[Bazaar\\] Cancelled! Refunded ([\\d,]+)x\\s+(.+) from cancelling Sell Offer!$");
   private static final Pattern BACK_COINS = Pattern.compile("^\\[Bazaar\\] Cancelled! Refunded " + NUM + " coins from cancelling Buy Order!$");
   private static final Pattern FLIPPED = Pattern.compile("^\\[Bazaar\\] Order Flipped! ([\\d,]+)x\\s+(.+) for .*$");

   /** zuletzt in einem Bestätigungs-Menü gesehene Stückpreise: {Preis, Zeit} */
   private static final List<double[]> SEEN_PRICES = new ArrayList<>();

   private Orders() {
   }

   static List<Order> all() {
      return BzConfig.S.orders;
   }

   /** Was Overlay und Menü zeigen: Gefüllte und Unterbotene zuerst. */
   public static List<Order> shown() {
      List<Order> l = new ArrayList<>();
      for (Order o : all()) {
         if (o.own() || BzConfig.D.showCoop) {
            l.add(o);
         }
      }
      l.sort(Comparator.comparingInt((Order o) -> o.status().ordinal()).thenComparing(o -> o.name));
      return l;
   }

   static double num(String s) {
      String t = s.replace(",", "").toLowerCase(Locale.ROOT);
      double f = t.endsWith("k") ? 1.0E3 : (t.endsWith("m") ? 1.0E6 : (t.endsWith("b") ? 1.0E9 : 1.0));
      try {
         return Double.parseDouble(f == 1.0 ? t : t.substring(0, t.length() - 1)) * f;
      } catch (NumberFormatException e) {
         return 0.0;
      }
   }

   private static boolean exact(String s) {
      return !s.matches(".*[a-zA-Z]$");
   }

   // ---------------- Menü ----------------

   /** Ein Slot des Order-Menüs, null wenn es keine Order ist. me = eigener Name (Co-op-Zeile „By:“). */
   static Order parse(String name, List<String> lore, String me) {
      Matcher m = NAME.matcher(Theme.strip(name).trim());
      if (!m.matches()) {
         return null;
      }
      Order o = new Order();
      o.sell = m.group(1).equals("SELL");
      o.name = Theme.clean(m.group(2));
      double pct = -1.0;
      boolean coins = false;
      for (String raw : lore) {
         String l = Theme.strip(raw).trim();
         if ((m = AMOUNT.matcher(l)).matches()) {
            o.amount = (long)num(m.group(1));
         } else if ((m = FILLED.matcher(l)).matches()) {
            o.filled = Math.round(num(m.group(1)));
            pct = num(m.group(2));
         } else if ((m = UNIT.matcher(l)).matches()) {
            o.price = num(m.group(1));
         } else if ((m = CLAIM.matcher(l)).matches()) {
            o.toClaim = (long)num(m.group(1));
            coins = m.group(2).equals("coins");
         } else if ((m = BY.matcher(l)).matches()) {
            o.owner = m.group(1).equalsIgnoreCase(me) ? "" : m.group(1);
         } else if (l.equals("Expired!")) {
            o.expired = true;
         }
      }
      if (o.amount <= 0) {
         return null;
      }
      o.done = pct >= 100.0;
      o.filled = o.done ? o.amount : Math.min(o.filled, o.amount);
      if (coins) {
         // Sell Offers zeigen abholbare Coins, hier in Stück umgerechnet
         o.toClaim = o.price > 0.0 ? Math.round(o.toClaim / (o.price * (1.0 - BzConfig.S.tax))) : 0L;
      }
      o.claimed = Math.max(0L, o.filled - o.toClaim);
      return o;
   }

   /** Menü-Stand übernehmen: ersetzt die Liste, behält aber bekannte Zeiten und schon gemeldete Alarme. */
   static void fromMenu(List<Order> menu, long now) {
      List<Order> old = new ArrayList<>(all());
      for (Order n : menu) {
         n.seen = now;
         n.since = now;
         Order hit = null;
         for (Order o : old) {
            if (o.sell == n.sell && o.amount == n.amount && Ids.key(o.name).equals(Ids.key(n.name)) && o.samePrice(n.price, 0.0)) {
               hit = o;
               break;
            }
         }
         if (hit != null) {
            old.remove(hit);
            n.since = hit.since;
            n.alerted = hit.alerted;
            n.verdict = hit.err > 0.0 ? null : hit.verdict;
         }
      }
      BzConfig.S.orders = new ArrayList<>(menu);
      BzConfig.S.menuSeen = now;
      BzConfig.saveState();
   }

   /** Stückpreis aus einem Bestätigungs-Menü merken (macht den gerundeten Chat-Preis exakt). */
   static void sawPrice(double p, long now) {
      SEEN_PRICES.removeIf(d -> now - d[1] > 120_000L || d[0] == p);
      SEEN_PRICES.add(new double[]{p, now});
   }

   // ---------------- Chat ----------------

   private static List<Order> find(boolean sell, String name) {
      List<Order> l = new ArrayList<>();
      for (Order o : all()) {
         if (o.sell == sell && Ids.key(o.name).equals(Ids.key(name))) {
            l.add(o);
         }
      }
      return l;
   }

   /** Chat-Zeile auswerten; gibt die Order zurück, die sich geändert hat (sonst null). */
   static Order chat(String line, long now) {
      String l = Theme.strip(line).trim();
      if (!l.startsWith("[Bazaar]")) {
         return null;
      }
      Order r = chat0(l, now);
      if (r != null) {
         BzConfig.saveState();
      }
      return r;
   }

   private static Order chat0(String l, long now) {
      Matcher m;
      if ((m = SETUP.matcher(l)).matches()) {
         Order o = new Order();
         o.sell = m.group(1).startsWith("Sell");
         o.amount = (long)num(m.group(2));
         o.name = Theme.clean(m.group(3));
         o.since = now;
         o.seen = now;
         if (o.amount > 0) {
            price(o, m.group(4), now);
            all().add(o);
            return o;
         }
         return null;
      }
      if ((m = DONE.matcher(l)).matches()) {
         boolean coop = m.group(1) != null;
         long n = (long)num(m.group(3));
         Order best = null;
         for (Order o : find(m.group(2).startsWith("Sell"), m.group(4))) {
            if (o.amount == n && !o.done && (o.own() != coop) && (best == null || ahead(o, best))) {
               best = o;
            }
         }
         if (best != null) {
            best.done = true;
            best.filled = best.amount;
            best.toClaim = Math.max(1L, best.amount - best.claimed);
         }
         return best;
      }
      if ((m = SOLD.matcher(l)).matches()) {
         double coins = num(m.group(1)), each = num(m.group(4));
         long n = (long)num(m.group(2));
         if (exact(m.group(1)) && exact(m.group(4))) {
            learnTax(coins, n * each, each);
         }
         return claim(true, m.group(3), n, each);
      }
      if ((m = GOT.matcher(l)).matches()) {
         return claim(false, m.group(2), (long)num(m.group(1)), num(m.group(4)));
      }
      if ((m = BACK_ITEM.matcher(l)).matches()) {
         long n = (long)num(m.group(1));
         List<Order> c = find(true, m.group(2));
         c.removeIf(o -> o.done);
         return drop(c, o -> o.amount - Math.max(o.filled, o.claimed) == n);
      }
      if ((m = BACK_COINS.matcher(l)).matches()) {
         double coins = num(m.group(1));
         List<Order> c = new ArrayList<>();
         for (Order o : all()) {
            if (!o.sell && !o.done) {
               c.add(o);
            }
         }
         return drop(c, o -> {
            double left = (o.amount - Math.max(o.filled, o.claimed)) * o.price;
            return Math.abs(left - coins) <= Math.max(1.5, left * 1.0E-9);
         });
      }
      if ((m = FLIPPED.matcher(l)).matches()) {
         long n = (long)num(m.group(1));
         List<Order> c = find(false, m.group(2));
         Order o = drop(c, x -> x.amount == n || x.toClaim == n);
         Order s = new Order();
         s.sell = true;
         s.name = Theme.clean(m.group(2));
         s.amount = n;
         s.since = now;
         s.seen = now;
         if (n > 0) {
            all().add(s);
            return s;
         }
         return o;
      }
      return null;
   }

   /** Welche von zwei gleichen Orders zuerst gefüllt wird (bessere Spitze). */
   private static boolean ahead(Order a, Order b) {
      return a.sell ? a.price < b.price : a.price > b.price;
   }

   /** Eindeutig passende Order entfernen; passt keine genau, nur dann, wenn es überhaupt nur eine gibt. */
   private static Order drop(List<Order> c, java.util.function.Predicate<Order> fits) {
      List<Order> f = c.stream().filter(fits).toList();
      Order o = !f.isEmpty() ? f.get(0) : (c.size() == 1 ? c.get(0) : null);
      if (o != null) {
         all().remove(o);
      }
      return o;
   }

   private static Order claim(boolean sell, String name, long n, double each) {
      Order best = null;
      double bd = 0.0;
      for (Order o : find(sell, name)) {
         double d = o.price <= 0.0 ? each * 0.5 : Math.abs(o.price - each);
         if (d <= Math.max(o.eps() + 0.6, each * 0.005) && (best == null || d < bd) || o.price <= 0.0 && best == null) {
            best = o;
            bd = d;
         }
      }
      if (best == null) {
         return null;
      }
      best.claimed += n;
      best.toClaim = Math.max(0L, best.toClaim - n);
      // filled aus dem Menü enthält frühere Abholungen, claimed zählt nur, was der Chat gezeigt hat
      if (best.done && best.toClaim == 0L || best.claimed >= best.amount) {
         all().remove(best);
      } else {
         best.filled = Math.max(best.filled, best.claimed);
      }
      return best;
   }

   static void learnTax(double net, double gross, double each) {
      // kleine Stückpreise sind im Chat gerundet und würden auf die falsche Stufe einrasten
      if (gross < 1.0E6 || each < 200_000.0 || net <= 0.0 || net > gross) {
         return;
      }
      // echte Stufen liegen auf 0,025-%-Schritten; Rundung der Coins wegkürzen
      double t = 1.0 - net / gross, snap = Math.round(t / 0.00025) * 0.00025;
      if (t < 0.08 && Math.abs(t - snap) < 5.0E-6) {
         BzConfig.S.tax = snap;
         BzConfig.S.taxLearned = true;
      }
   }

   /** Passt ein Stückpreis zur Chat-Summe? Verkauf: Summe ist nach Steuer. */
   private static boolean fits(double p, Order o, double sum, double round, double tax) {
      double want = p * o.amount * (o.sell ? 1.0 - tax : 1.0);
      // der Chat schneidet Nachkommastellen ab, der echte Wert liegt also nie darunter
      return want >= sum - 0.06 && want <= sum + round;
   }

   private static void price(Order o, String total, long now) {
      double sum = num(total), tax = BzConfig.S.tax;
      double round = exact(total) ? (total.contains(".") ? 0.11 : 1.01) : sum * 0.005;
      // 1. exakt: ein im Menü gesehener Stückpreis, der zur Summe passt (erst mit der bekannten Steuer, sonst mit den üblichen Stufen)
      double[] taxes = !o.sell || BzConfig.S.taxLearned ? new double[]{tax, 0.0125, 0.01125, 0.01} : new double[]{0.0125, 0.01125, 0.01};
      for (double t : taxes) {
         Set<Double> hit = new HashSet<>();
         for (double[] s : SEEN_PRICES) {
            if (now - s[1] < 120_000L && fits(s[0], o, sum, round, t)) {
               hit.add(s[0]);
            }
         }
         if (hit.size() == 1) {
            o.price = hit.iterator().next();
            o.err = 0.0;
            if (o.sell && exact(total)) {
               learnTax(sum, o.price * o.amount, o.price);
            }
            return;
         }
         if (!o.sell) {
            break;
         }
      }
      // 2. aus der Summe gerechnet; unbekannte Steuer (1,0–1,25 %) macht den Preis entsprechend ungenau
      double f = o.sell ? 1.0 - tax : 1.0;
      o.price = sum / f / o.amount;
      o.err = round / f / o.amount + (o.sell && !BzConfig.S.taxLearned ? o.price * 0.003 : 0.0);
      if (o.err <= EXACT) {
         o.price = Math.round(o.price * 10.0) / 10.0; // der Bazaar rechnet in 0,1-Schritten
         o.err = 0.0;
      }
   }

   // ---------------- Orderbuch ----------------

   /** Alle Orders gegen den neuen Stand prüfen; gibt die zurück, die gerade unter-/überboten wurden. */
   static List<Order> check(Book.Snap s) {
      List<Order> fresh = new ArrayList<>();
      for (Order o : all()) {
         o.verdict = verdict(o, s, all());
         if (o.verdict.status() == Status.BEHIND && !o.done && !o.expired) {
            if (!o.alerted) {
               o.alerted = true;
               fresh.add(o);
            }
         } else if (o.verdict.status() == Status.TOP) {
            o.alerted = false;
         }
      }
      return fresh;
   }

   static Verdict verdict(Order o, Book.Snap s, List<Order> mine) {
      String id = s == null ? null : s.ids().id(o.name);
      Book.Levels lv = id == null ? null : s.levels().get(id);
      if (id == null || o.price <= 0.0) {
         return new Verdict(Status.UNKNOWN, 0.0, 0L, -1L);
      }
      // ungenauer Preis: 0,1 Unterschied wäre nicht erkennbar, also kein Urteil
      if (o.err > EXACT) {
         return new Verdict(Status.WAIT, 0.0, 0L, -1L);
      }
      // Stand muss sicher jünger sein als die Order selbst
      if (lv == null || s.updated() < o.since + 5_000L) {
         return new Verdict(Status.WAIT, 0.0, 0L, -1L);
      }
      double[][] side = o.sell ? lv.asks() : lv.bids();
      double e = o.eps();
      Set<Integer> own = new HashSet<>();
      for (Order m : mine) {
         if (m != o && m.sell == o.sell && !m.done && m.err == 0.0 && Ids.key(m.name).equals(Ids.key(o.name))) {
            for (int i = 0; i < side.length; i++) {
               if (side[i][2] <= 1.0 && Math.abs(side[i][0] - m.price) < 0.05) {
                  own.add(i);
               }
            }
         }
      }
      double best = 0.0;
      long ahead = 0L, live = -1L;
      boolean at = false, alone = false, deeper = false;
      for (int i = 0; i < side.length; i++) {
         double p = side[i][0], d = o.sell ? o.price - p : p - o.price;
         if (d > e) {
            if (!own.contains(i)) {
               best = best == 0.0 ? p : best;
               ahead += (long)side[i][1];
            }
         } else if (d >= -e) {
            at = true;
            alone = side[i][2] <= 1.0;
            if (alone && o.err == 0.0) {
               long left = (long)side[i][1];
               live = left <= o.amount ? o.amount - left : -1L;
            }
         } else {
            deeper = true;
         }
      }
      if (best > 0.0) {
         return new Verdict(Status.BEHIND, best, ahead, live);
      }
      if (at) {
         return new Verdict(alone ? Status.TOP : Status.MATCHED, o.price, 0L, live);
      }
      // an der eigenen Stelle steht nichts mehr, obwohl das Buch weitergeht
      return new Verdict(deeper || side.length == 0 ? Status.GONE : Status.WAIT, 0.0, 0L, -1L);
   }
}
