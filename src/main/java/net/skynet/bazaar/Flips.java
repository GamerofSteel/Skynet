package net.skynet.bazaar;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Flip-Rangliste: Buy Order 0,1 über dem Besten, Sell Offer 0,1 darunter, Steuer ab.
 * Geschätzt wird mit 10 % Anteil am Handel des Engpasses und dem eingestellten Budget je Stunde.
 */
public final class Flips {
   static final double SHARE = 0.10;
   private static Book.Snap forSnap;
   private static double forTax;
   private static double forBudget;
   private static List<Flip> cache = List.of();

   private Flips() {
   }

   public record Flip(String id, String name, double buyAt, double sellAt, double margin, double pct, double hourly, double perHour) {
   }

   public static List<Flip> list() {
      Book.Snap s = Book.get();
      double tax = BzConfig.S.tax, budget = Math.max(1, BzConfig.D.flipBudget) * 1.0E6;
      if (s != forSnap || tax != forTax || budget != forBudget) {
         forSnap = s;
         forTax = tax;
         forBudget = budget;
         cache = s == null ? List.of() : rank(s.prods(), s.ids(), tax, budget);
      }
      return cache;
   }

   static List<Flip> rank(Map<String, Book.Prod> prods, Ids ids, double tax, double budget) {
      List<Flip> l = new ArrayList<>();
      for (Map.Entry<String, Book.Prod> e : prods.entrySet()) {
         Book.Prod p = e.getValue();
         if (p.bid() <= 0.0 || p.ask() <= p.bid() || p.hourly() < 10.0) {
            continue;
         }
         double buyAt = p.bid() + 0.1, sellAt = p.ask() - 0.1;
         double margin = sellAt * (1.0 - tax) - buyAt;
         double pct = margin / buyAt * 100.0;
         // über 40 % Spanne ist fast immer ein leeres oder manipuliertes Orderbuch
         if (margin <= 0.0 || pct < 1.0 || pct > 40.0 || buyAt > budget) {
            continue;
         }
         double perHour = margin * Math.min(p.hourly() * SHARE, budget / buyAt);
         l.add(new Flip(e.getKey(), ids.name(e.getKey()), buyAt, sellAt, margin, pct, p.hourly(), perHour));
      }
      l.sort((a, b) -> Double.compare(b.perHour, a.perHour));
      return List.copyOf(l.subList(0, Math.min(40, l.size())));
   }
}
