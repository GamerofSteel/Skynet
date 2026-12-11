package net.skynet;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class PriceStats {
   private static final String CF = "https://sky.coflnet.com/api";
   private static final Pattern TAG = Pattern.compile("[A-Z0-9_]{2,64}");
   private static final long TTL = 600000L;
   private static final Map<String, PriceStats.Stats> CACHE = new ConcurrentHashMap<>();
   private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
   private static long lastStart = 0L;

   private PriceStats() {
   }

   public static boolean supported(String id) {
      return id != null && TAG.matcher(id).matches();
   }

   public static PriceStats.Stats get(String id) {
      if (id != null && TAG.matcher(id).matches()) {
         PriceStats.Stats s = CACHE.get(id);
         if (s != null && System.currentTimeMillis() - s.at < 600000L) {
            return s;
         }

         if (PENDING.contains(id)) {
            return s;
         }

         long now = System.currentTimeMillis();
         if (now - lastStart < 350L) {
            return s;
         }

         lastStart = now;
         PENDING.add(id);
         PriceStats.Stats n = new PriceStats.Stats();
         boolean ah = Data.lbin.containsKey(id) && !Data.bazaar.containsKey(id);
         CompletableFuture<Void> rec = Http.json("https://sky.coflnet.com/api/craft/recipe/" + id)
            .thenAccept(j -> n.recipe = parseRecipe(j))
            .exceptionally(e -> {
               n.recipe = Map.of();
               return null;
            });
         CompletableFuture<?> all = rec;
         if (ah) {
            CompletableFuture<Void> d = Http.json("https://sky.coflnet.com/api/item/price/" + id).thenAccept(j -> {
               JsonObject o = j.getAsJsonObject();
               n.avg1d = num(o, "mean");
               n.median1d = num(o, "median");
               n.vol1d = num(o, "volume");
            }).exceptionally(e -> null);
            CompletableFuture<Void> w = Http.json("https://sky.coflnet.com/api/item/price/" + id + "/history/week").thenAccept(j -> {
               double sum = 0.0;
               double vol = 0.0;

               for (JsonElement e : j.getAsJsonArray()) {
                  JsonObject o = e.getAsJsonObject();
                  double v = Math.max(0.0, num(o, "volume"));
                  double a = num(o, "avg");
                  if (v > 0.0 && a > 0.0) {
                     sum += a * v;
                     vol += v;
                  }
               }

               n.avg7d = vol > 0.0 ? sum / vol : -1.0;
            }).exceptionally(e -> null);
            CompletableFuture<Void> l = Http.json("https://sky.coflnet.com/api/auctions/tag/" + id + "/recent/overview").thenAccept(j -> {
               if (j.isJsonArray() && !j.getAsJsonArray().isEmpty()) {
                  n.last = num(j.getAsJsonArray().get(0).getAsJsonObject(), "price");
               }
            }).exceptionally(e -> null);
            all = CompletableFuture.allOf(rec, d, w, l);
         }

         all.whenComplete((v, e) -> {
            CACHE.put(id, n);
            PENDING.remove(id);
         });
         return s;
      } else {
         return null;
      }
   }

   private static Map<String, Integer> parseRecipe(JsonElement j) {
      Map<String, Integer> m = new LinkedHashMap<>();
      if (j != null && j.isJsonObject()) {
         for (Entry<String, JsonElement> e : j.getAsJsonObject().entrySet()) {
            if (e.getKey().matches("[A-C][1-3]") && e.getValue().isJsonPrimitive()) {
               String v = e.getValue().getAsString();
               if (!v.isBlank()) {
                  String[] p = v.split(":");
                  int n = 1;

                  try {
                     if (p.length > 1) {
                        n = Integer.parseInt(p[1].trim());
                     }
                  } catch (NumberFormatException var8) {
                  }

                  m.merge(p[0].trim(), n, Integer::sum);
               }
            }
         }

         return m;
      } else {
         return m;
      }
   }

   public static PriceStats.Cost craftCost(Map<String, Integer> recipe) {
      if (recipe != null && !recipe.isEmpty()) {
         double sum = 0.0;
         boolean ok = true;

         for (Entry<String, Integer> e : recipe.entrySet()) {
            double unit = unitPrice(e.getKey());
            if (unit <= 0.0) {
               ok = false;
            } else {
               sum += unit * e.getValue().intValue();
            }
         }

         return sum > 0.0 ? new PriceStats.Cost(sum, ok) : null;
      } else {
         return null;
      }
   }

   public static double unitPrice(String id) {
      Data.Bz bz = Data.bazaar.get(id);
      if (bz != null && bz.buy() > 0.0) {
         return bz.buy();
      }

      Double lb = Data.lbin.get(id);
      if (lb != null && lb > 0.0) {
         return lb;
      }

      double npc = Data.npc(id);
      return npc > 0.0 ? npc : -1.0;
   }

   public static double marketValue(String id) {
      Double lb = Data.lbin.get(id);
      if (lb != null && lb > 0.0) {
         return lb;
      }

      Data.Bz bz = Data.bazaar.get(id);
      return bz != null && bz.sell() > 0.0 ? bz.sell() : -1.0;
   }

   private static double num(JsonObject o, String k) {
      return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsDouble() : -1.0;
   }

   public record Cost(double total, boolean complete) {
   }

   public static final class Stats {
      public volatile double avg1d = -1.0;
      public volatile double median1d = -1.0;
      public volatile double vol1d = -1.0;
      public volatile double avg7d = -1.0;
      public volatile double last = -1.0;
      public volatile Map<String, Integer> recipe = null;
      final long at = System.currentTimeMillis();
   }
}
