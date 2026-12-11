package net.skynet;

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
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;

public final class SkinMarket {
   private static final String CF = "https://sky.coflnet.com/api";
   public static final Map<String, SkinMarket.M> DATA = new ConcurrentHashMap<>();
   private static volatile boolean running = false;
   private static volatile long doneAt = 0L;
   public static volatile int progress = 0;
   public static volatile int total = 0;
   public static volatile int version = 0;

   private SkinMarket() {
   }

   public static boolean running() {
      return running;
   }

   public static List<String> skins() {
      List<String> l = new ArrayList<>();

      for (Entry<String, Double> e : Data.lbin.entrySet()) {
         if (e.getValue() != null && e.getValue() > 0.0 && Skins.byId(e.getKey())) {
            l.add(e.getKey());
         }
      }

      l.sort((a, b) -> Double.compare(Data.lbin.getOrDefault(b, 0.0), Data.lbin.getOrDefault(a, 0.0)));
      return l;
   }

   public static synchronized void refresh(boolean force) {
      if (!running) {
         if (force || doneAt <= 0L || System.currentTimeMillis() - doneAt >= 900000L) {
            List<String> ids = skins();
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

                        progress++;
                        version++;
                        Thread.sleep(150L);
                     }

                     doneAt = System.currentTimeMillis();
                  } catch (InterruptedException var9) {
                  } finally {
                     running = false;
                     version++;
                  }
               }, "SkyNet-SkinMarket");
               t.setDaemon(true);
               t.start();
            }
         }
      }
   }

   private static long time(String iso) {
      if (iso == null) {
         return 0L;
      }

      try {
         return iso.endsWith("Z")
            ? Instant.parse(iso).toEpochMilli()
            : LocalDateTime.parse(iso.length() > 19 ? iso.substring(0, 19) : iso).toInstant(ZoneOffset.UTC).toEpochMilli();
      } catch (Exception e) {
         return 0L;
      }
   }

   private static double num(JsonObject o, String k) {
      JsonElement e = o.get(k);
      return e != null && !e.isJsonNull() ? e.getAsDouble() : 0.0;
   }

   private static void load(String id) {
      JsonElement h = Http.json("https://sky.coflnet.com/api/item/price/" + URLEncoder.encode(id, StandardCharsets.UTF_8) + "/history/month").join();
      if (h.isJsonArray()) {
         List<double[]> pts = new ArrayList<>();

         for (JsonElement x : h.getAsJsonArray()) {
            JsonObject o = x.getAsJsonObject();
            double avg = num(o, "avg");
            long t = time(o.has("time") && !o.get("time").isJsonNull() ? o.get("time").getAsString() : null);
            if (avg >= 1000.0 && t > 0L) {
               pts.add(new double[]{t, avg, num(o, "volume")});
            }
         }

         pts.sort((a, b) -> Double.compare(a[0], b[0]));
         List<double[]> c = clean(pts);
         if (!c.isEmpty()) {
            double[] last = c.get(c.size() - 1);
            double vol = 0.0;

            for (double[] p : c) {
               if (p[0] >= last[0] - 6.048E8) {
                  vol += p[2];
               }
            }

            DATA.put(id, new SkinMarket.M(id, last[1], new double[]{change(c, 1), change(c, 7), change(c, 30)}, vol));
         }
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

      if (ref == null && days == 30 && pts.size() > 1) {
         ref = pts.get(0);
      }

      return ref != null && ref != last && !(ref[1] <= 0.0) ? (last[1] / ref[1] - 1.0) * 100.0 : Double.NaN;
   }

   public record M(String id, double price, double[] ch, double vol) {
   }
}
