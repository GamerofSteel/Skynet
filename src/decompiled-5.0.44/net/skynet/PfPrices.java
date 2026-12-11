package net.skynet;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.skynet.Store.Pos;

public final class PfPrices {
   private static final String CF = "https://sky.coflnet.com/api";
   private static final long MONTH = 2592000000L;
   public static final Map<String, PfPrices.P> PRICES = new ConcurrentHashMap<>();
   private static final Map<String, Long> AT = new ConcurrentHashMap<>();
   private static volatile boolean running = false;
   public static volatile int version = 0;
   public static volatile int progress = 0;
   public static volatile int total = 0;

   private PfPrices() {
   }

   public static boolean running() {
      return running;
   }

   public static double price(String id) {
      PfPrices.P p = PRICES.get(id);
      return p != null && p.price() > 0.0 ? p.price() : Data.value(id);
   }

   public static void invalidate() {
      AT.clear();
   }

   public static synchronized void refresh(boolean force) {
      if (!running) {
         List<String> ids = new ArrayList<>();

         for (Pos p : Store.S.portfolio) {
            if (!ids.contains(p.id)) {
               ids.add(p.id);
            }
         }

         long now = System.currentTimeMillis();
         ids.removeIf(id -> !force && AT.containsKey(id) && now - AT.get(id) < 600000L);
         if (!ids.isEmpty()) {
            running = true;
            total = ids.size();
            progress = 0;
            Thread t = new Thread(() -> {
               try {
                  for (String id : ids) {
                     try {
                        load(id);
                     } catch (Exception var8) {
                     }

                     AT.put(id, System.currentTimeMillis());
                     progress++;
                     version++;
                     Thread.sleep(120L);
                  }
               } catch (InterruptedException var9) {
               } finally {
                  running = false;
                  version++;
               }
            }, "SkyNet-Portfolio");
            t.setDaemon(true);
            t.start();
         }
      }
   }

   private static long time(String iso) {
      if (iso == null) {
         return 0L;
      }

      try {
         return !iso.endsWith("Z") && !iso.contains("+")
            ? LocalDateTime.parse(iso.length() > 19 ? iso.substring(0, 19) : iso).toInstant(ZoneOffset.UTC).toEpochMilli()
            : Instant.parse(iso.endsWith("Z") ? iso : iso).toEpochMilli();
      } catch (Exception e) {
         return 0L;
      }
   }

   private static double num(JsonObject o, String k) {
      JsonElement e = o.get(k);
      return e != null && !e.isJsonNull() ? e.getAsDouble() : 0.0;
   }

   private static void load(String id) throws Exception {
      String e = URLEncoder.encode(id, StandardCharsets.UTF_8);
      boolean onlyBin = Store.S.onlyBin;
      long lim = System.currentTimeMillis() - 2592000000L;
      double price = 0.0;
      long t = 0L;
      boolean bin = false;
      String src = null;

      try {
         List<double[]> all = new ArrayList<>();

         for (int pg = 0; pg < 10; pg++) {
            JsonElement d;
            try {
               d = Http.json("https://sky.coflnet.com/api/auctions/tag/" + e + "/sold?page=" + pg + "&pageSize=100").join();
            } catch (Exception ex) {
               break;
            }

            if (!d.isJsonArray()) {
               break;
            }

            JsonArray a = d.getAsJsonArray();
            List<double[]> m = new ArrayList<>();

            for (JsonElement x : a) {
               JsonObject o = x.getAsJsonObject();
               double hb = num(o, "highestBidAmount");
               double sb = num(o, "startingBid");
               double c = Math.max(1.0, num(o, "count"));
               double p = (hb > 0.0 ? hb : sb) / c;
               long tt = time(o.has("end") ? o.get("end").getAsString() : null);
               boolean isBin = o.has("bin") && !o.get("bin").isJsonNull() && o.get("bin").getAsBoolean();
               if (p >= 1000.0 && tt > 0L) {
                  m.add(new double[]{tt, p, isBin ? 1.0 : 0.0});
               }
            }

            all.addAll(m);
            if (a.size() < 100) {
               break;
            }

            if (m.size() <= 1 || !(m.get(0)[0] < m.get(m.size() - 1)[0])) {
               boolean binRecent = all.stream().anyMatch(vx -> vx[2] == 1.0 && vx[0] >= lim);
               double minT = m.stream().mapToDouble(vx -> vx[0]).min().orElse(Double.MAX_VALUE);
               if (binRecent || minT < lim) {
                  break;
               }
            }
         }

         all.sort((a, b) -> Double.compare(b[0], a[0]));
         double[] pick = null;
         if (onlyBin) {
            for (double[] v : all) {
               if (v[2] == 1.0 && v[0] >= lim) {
                  pick = v;
                  break;
               }
            }
         } else if (!all.isEmpty()) {
            pick = all.get(0);
         }

         if (pick != null) {
            price = pick[1];
            t = (long)pick[0];
            bin = pick[2] == 1.0;
            src = "sold";
         }
      } catch (Exception var32) {
      }

      double d1 = Double.NaN;
      double d7 = Double.NaN;
      double d30 = Double.NaN;

      try {
         JsonElement h = Http.json("https://sky.coflnet.com/api/item/price/" + e + "/history/full").join();
         if (h.isJsonArray()) {
            List<double[]> pts = new ArrayList<>();

            for (JsonElement x : h.getAsJsonArray()) {
               JsonObject o = x.getAsJsonObject();
               double avg = num(o, "avg");
               long tt = time(o.has("time") ? o.get("time").getAsString() : null);
               if (avg >= 1000.0 && tt > 0L) {
                  pts.add(new double[]{tt, avg});
               }
            }

            pts.sort((a, b) -> Double.compare(a[0], b[0]));
            List<double[]> clean = clean(pts);
            if (!clean.isEmpty()) {
               double[] last = clean.get(clean.size() - 1);
               if (price <= 0.0 && !onlyBin) {
                  price = last[1];
                  t = (long)last[0];
                  src = "hist";
               }

               d1 = change(clean, 1);
               d7 = change(clean, 7);
               d30 = change(clean, 30);
            }
         }
      } catch (Exception var30) {
      }

      if (price > 0.0) {
         PRICES.put(id, new PfPrices.P(price, t, src, bin, d1, d7, d30));
      } else {
         PRICES.remove(id);
      }
   }

   private static List<double[]> clean(List<double[]> v) {
      List<double[]> out = new ArrayList<>();

      for (int i = 0; i < v.size(); i++) {
         int a = Math.max(0, i - 3);
         int b = Math.min(v.size(), i + 4);
         double[] win = new double[b - a];

         for (int k = a; k < b; k++) {
            win[k - a] = v.get(k)[1];
         }

         Arrays.sort(win);
         double m = win.length % 2 == 1 ? win[win.length / 2] : (win[win.length / 2 - 1] + win[win.length / 2]) / 2.0;
         double p = v.get(i)[1];
         if (p >= m / 3.0 && p <= m * 3.0) {
            out.add(v.get(i));
         }
      }

      return out;
   }

   private static double change(List<double[]> pts, int days) {
      double[] last = pts.get(pts.size() - 1);
      double target = last[0] - days * 8.64E7;
      double[] ref = null;

      for (double[] p : pts) {
         if (p[0] <= target) {
            ref = p;
         }
      }

      return ref != null && ref != last && !(ref[1] <= 0.0) ? (last[1] / ref[1] - 1.0) * 100.0 : Double.NaN;
   }

   public record P(double price, long t, String src, boolean bin, double d1, double d7, double d30) {
   }
}
