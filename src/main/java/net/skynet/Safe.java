package net.skynet;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Safe {
   private static final Logger LOG = LoggerFactory.getLogger("SkyNet");
   private static final Map<String, Long> LAST = new ConcurrentHashMap<>();
   /** Leistungsmessung je Bereich: {Nanos, Aufrufe, Spitze} im aktuellen Fenster. */
   private static final Map<String, long[]> PERF = new ConcurrentHashMap<>();
   private static volatile long perfAt = System.currentTimeMillis();
   private static final long WINDOW = 15000L;

   /** Bis wann (System.nanoTime) eine Fishing-Animation den Bildschirm für sich hat. */
   public static long sceneUntil;

   private Safe() {
   }

   /** Fenster, die während einer Fishing-Animation Pause haben. Warnungen, Leben und Pet bleiben sichtbar. */
   private static boolean covered(String where) {
      if (System.nanoTime() - sceneUntil > 0L) {
         sceneUntil = 0L;
         return false;
      }
      return where.endsWith(" hud") && switch (where) {
         case "fishing hud", "alerts hud", "status bars hud", "pet hud", "cooldown hud", "join hud" -> false;
         case "slayer hud" -> net.skynet.slayer.Hud.mini == null && net.skynet.slayer.Hud.miniReveal == null;
         default -> true;
      };
   }

   public static void run(String where, Runnable r) {
      if (sceneUntil != 0L && covered(where)) {
         return;
      }
      long t0 = System.nanoTime();
      try {
         r.run();
      } catch (Throwable t) {
         report(where, t);
      } finally {
         took(where, t0);
      }
   }

   public static <T> T get(String where, Supplier<T> s, T fallback) {
      long t0 = System.nanoTime();
      try {
         return s.get();
      } catch (Throwable t) {
         report(where, t);
         return fallback;
      } finally {
         took(where, t0);
      }
   }

   /** Zeit seit t0 (System.nanoTime) dem Bereich zuschreiben; alle 15 s Bericht nach config/skynet/perf.txt. */
   public static void took(String where, long t0) {
      long dt = System.nanoTime() - t0;
      long[] v = PERF.computeIfAbsent(where, k -> new long[3]);
      synchronized (v) {
         v[0] += dt;
         v[1]++;
         v[2] = Math.max(v[2], dt);
      }
      long now = System.currentTimeMillis();
      if (now - perfAt >= WINDOW) {
         perfAt = now;
         flush(now);
      }
   }

   private static void flush(long now) {
      try {
         List<Object[]> rows = new ArrayList<>();
         for (Map.Entry<String, long[]> e : PERF.entrySet()) {
            long[] v = e.getValue();
            synchronized (v) {
               rows.add(new Object[]{e.getKey(), v[0], v[1], v[2]});
               v[0] = v[1] = v[2] = 0L;
            }
         }
         rows.sort((a, b) -> Long.compare((Long)b[1], (Long)a[1]));
         int fps = 0;
         try {
            fps = net.minecraft.client.Minecraft.getInstance().getFps();
         } catch (Throwable ignored) {
         }
         StringBuilder sb = new StringBuilder();
         sb.append("== ").append(new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date(now))).append("  FPS ").append(fps)
            .append("  (ms pro Sekunde · Aufrufe/s · Spitze ms)\n");
         int n = 0;
         for (Object[] r : rows) {
            double msPerSec = (Long)r[1] / 1e6 / (WINDOW / 1000.0);
            if (n >= 12 || msPerSec < 0.2) {
               break;
            }
            sb.append(String.format(java.util.Locale.ROOT, "%8.1f  %6.0f/s  %6.2f  %s%n", msPerSec, (Long)r[2] / (WINDOW / 1000.0), (Long)r[3] / 1e6, r[0]));
            n++;
         }
         java.nio.file.Path p = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("perf.txt");
         net.skynet.common.JsonFile.append(p, sb.toString(), 300_000L, false);
      } catch (Throwable ignored) {
      }
   }

   private static void report(String where, Throwable t) {
      if (t instanceof VirtualMachineError) {
         throw (VirtualMachineError)t;
      }

      long now = System.currentTimeMillis();
      Long last = LAST.get(where);
      if (last == null || now - last >= 60000L) {
         LAST.put(where, now);
         LOG.warn("Error in {} (ignored, SkyNet keeps running)", where, t);
      }
   }
}
