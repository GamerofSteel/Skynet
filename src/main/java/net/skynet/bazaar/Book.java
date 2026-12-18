package net.skynet.bazaar;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.skynet.Data;
import net.skynet.Http;
import org.slf4j.LoggerFactory;

/** Orderbuch der Bazaar-API: echte Spitze (nicht quick_status, das ist ein Mittelwert) und Stufen der eigenen Items. */
public final class Book {
   private static final String URL = "https://api.hypixel.net/v2/skyblock/bazaar";
   private static volatile Snap snap;
   private static volatile boolean loading = false;
   private static volatile long triedAt = 0L;
   private static long firstWant = 0L;
   private static volatile String error;

   private Book() {
   }

   /** ask = günstigstes Sell Offer, bid = höchste Buy Order; Wochenmengen: buyWeek = Instant-Käufe, sellWeek = Instant-Verkäufe. */
   public record Prod(double ask, double bid, double buyWeek, double sellWeek) {
      public double hourly() {
         return Math.min(this.buyWeek, this.sellWeek) / 168.0;
      }
   }

   /** Stufen: {Preis, Menge, Orders}, beste zuerst */
   public record Levels(double[][] asks, double[][] bids) {
   }

   public record Snap(long updated, long loaded, Map<String, Prod> prods, Map<String, Levels> levels, Ids ids) {
   }

   public static Snap get() {
      return snap;
   }

   public static String error() {
      return error;
   }

   /** Nachladen, wenn der Stand älter als maxAge ist (frühestens alle 30 s). */
   public static void want(long maxAge) {
      long now = System.currentTimeMillis();
      Snap s = snap;
      if (loading || now - triedAt < 30_000L || s != null && now - s.loaded < maxAge) {
         return;
      }
      if (firstWant == 0L) {
         firstWant = now;
      }
      // Item-Namen kommen aus derselben Startabfrage, kurz darauf warten
      if (Data.items.isEmpty() && now - firstWant < 45_000L) {
         return;
      }
      loading = true;
      triedAt = now;
      Set<String> names = new HashSet<>();
      for (Order o : BzConfig.S.orders) {
         names.add(o.name);
      }
      Map<String, String> items = new HashMap<>();
      for (Data.Item i : Data.items.values()) {
         items.put(i.id(), i.name());
      }
      Http.read(URL, r -> parse(r, items, names, System.currentTimeMillis())).whenComplete((n, t) -> {
         if (n != null && !n.prods.isEmpty()) {
            snap = n;
            error = null;
         } else {
            error = "Bazaar API not reachable";
            if (t != null) {
               LoggerFactory.getLogger("SkyNet").warn("Bazaar: {}", t.toString());
            }
         }
         loading = false;
      });
   }

   static Snap parse(JsonReader r, Map<String, String> items, Set<String> watchNames, long now) throws IOException {
      Map<String, Prod> prods = new HashMap<>();
      Map<String, Levels> all = new HashMap<>();
      long updated = 0L;
      r.beginObject();
      while (r.hasNext()) {
         switch (r.nextName()) {
            case "lastUpdated" -> updated = r.nextLong();
            case "products" -> {
               r.beginObject();
               while (r.hasNext()) {
                  String id = r.nextName();
                  double[] week = new double[2];
                  double[][] asks = {}, bids = {};
                  r.beginObject();
                  while (r.hasNext()) {
                     switch (r.nextName()) {
                        // aus Sicht des Instant-Käufers benannt: buy_summary = Sell Offers
                        case "buy_summary" -> asks = side(r);
                        case "sell_summary" -> bids = side(r);
                        case "quick_status" -> {
                           r.beginObject();
                           while (r.hasNext()) {
                              String k = r.nextName();
                              if (k.equals("buyMovingWeek")) {
                                 week[0] = r.nextDouble();
                              } else if (k.equals("sellMovingWeek")) {
                                 week[1] = r.nextDouble();
                              } else {
                                 r.skipValue();
                              }
                           }
                           r.endObject();
                        }
                        default -> r.skipValue();
                     }
                  }
                  r.endObject();
                  prods.put(id, new Prod(asks.length == 0 ? 0.0 : asks[0][0], bids.length == 0 ? 0.0 : bids[0][0], week[0], week[1]));
                  all.put(id, new Levels(asks, bids));
               }
               r.endObject();
            }
            default -> r.skipValue();
         }
      }
      r.endObject();
      Ids ids = new Ids(prods.keySet(), items);
      Map<String, Levels> lv = new HashMap<>();
      for (String n : watchNames) {
         String id = ids.id(n);
         if (id != null && all.containsKey(id)) {
            lv.put(id, all.get(id));
         }
      }
      return new Snap(updated, now, Map.copyOf(prods), Map.copyOf(lv), ids);
   }

   private static double[][] side(JsonReader r) throws IOException {
      List<double[]> l = new java.util.ArrayList<>();
      r.beginArray();
      while (r.hasNext()) {
         double[] d = new double[3];
         r.beginObject();
         while (r.hasNext()) {
            String k = r.nextName();
            if (r.peek() != JsonToken.NUMBER) {
               r.skipValue();
               continue;
            }
            double v = r.nextDouble();
            switch (k) {
               case "pricePerUnit" -> d[0] = v;
               case "amount" -> d[1] = v;
               case "orders" -> d[2] = v;
               default -> {
               }
            }
         }
         r.endObject();
         l.add(d);
      }
      r.endArray();
      return l.toArray(new double[0][]);
   }
}
