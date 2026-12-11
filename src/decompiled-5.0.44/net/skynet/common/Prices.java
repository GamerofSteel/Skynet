package net.skynet.common;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.skynet.Data;

public final class Prices {
   private static volatile Map<String, Double> bazaar = Map.of();
   private static volatile Map<String, Double> lbin = Map.of();
   private static volatile long fetchedAt = 0L;
   private static volatile boolean fetching = false;
   public static volatile String source = "";

   private Prices() {
   }

   public static double value(String id) {
      if (id != null && !id.isEmpty()) {
         try {
            double v = Data.value(id);
            if (!Double.isNaN(v)) {
               source = "SkyNet";
               return v;
            }

            if (!Data.bazaar.isEmpty() && !Data.lbin.isEmpty()) {
               return Double.NaN;
            }
         } catch (Throwable var3) {
         }

         refreshIfOld();
         Double b = bazaar.get(id);
         if (b != null && b > 0.0) {
            source = "Bazaar / Coflnet";
            return b;
         } else {
            Double l = lbin.get(id);
            if (l != null && l > 0.0) {
               source = "Bazaar / Coflnet";
               return l;
            } else {
               return Double.NaN;
            }
         }
      } else {
         return Double.NaN;
      }
   }

   public static boolean ready() {
      return true;
   }

   private static void refreshIfOld() {
      if (!fetching && System.currentTimeMillis() - fetchedAt >= 600000L) {
         fetching = true;
         Thread t = new Thread(() -> {
            try {
               HttpClient c = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).followRedirects(Redirect.NORMAL).build();

               try {
                  Map<String, Double> bz = new HashMap<>();
                  JsonObject prod = get(c, "https://api.hypixel.net/v2/skyblock/bazaar").getAsJsonObject().getAsJsonObject("products");

                  for (Entry<String, JsonElement> e : prod.entrySet()) {
                     JsonObject q = e.getValue().getAsJsonObject().getAsJsonObject("quick_status");
                     if (q != null && q.has("sellPrice")) {
                        bz.put(e.getKey(), q.get("sellPrice").getAsDouble());
                     }
                  }

                  if (!bz.isEmpty()) {
                     bazaar = bz;
                  }
               } catch (Exception var15) {
               }

               Map<String, Double> lb = new HashMap<>();

               for (String url : new String[]{"https://moulberry.codes/lowestbin.json", "https://sky.coflnet.com/api/prices/neu"}) {
                  try {
                     JsonObject o = get(c, url).getAsJsonObject();

                     for (Entry<String, JsonElement> e : o.entrySet()) {
                        if (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isNumber()) {
                           lb.putIfAbsent(e.getKey(), e.getValue().getAsDouble());
                        }
                     }
                  } catch (Exception var14) {
                  }
               }

               if (!lb.isEmpty()) {
                  lbin = lb;
               }
            } catch (Exception var16) {
            } finally {
               fetchedAt = bazaar.isEmpty() && lbin.isEmpty() ? System.currentTimeMillis() - 540000L : System.currentTimeMillis();
               fetching = false;
            }
         }, "SkyNet-Prices");
         t.setDaemon(true);
         t.start();
      }
   }

   private static JsonElement get(HttpClient c, String url) throws Exception {
      HttpRequest r = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15L)).header("User-Agent", "SkyNet").GET().build();
      return JsonParser.parseString(c.send(r, BodyHandlers.ofString()).body());
   }

   public static String coins(double v) {
      double a = Math.abs(v);
      String s = a >= 1.0E9
         ? String.format(Locale.ROOT, "%.2fB", a / 1.0E9)
         : (
            a >= 1000000.0
               ? String.format(Locale.ROOT, "%.2fM", a / 1000000.0)
               : (a >= 1000.0 ? String.format(Locale.ROOT, "%.1fk", a / 1000.0) : String.format(Locale.ROOT, "%.0f", a))
         );
      return (v < 0.0 ? "-" : "") + s;
   }
}
