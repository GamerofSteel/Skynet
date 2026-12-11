package net.skynet;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Safe {
   private static final Logger LOG = LoggerFactory.getLogger("SkyNet");
   private static final Map<String, Long> LAST = new ConcurrentHashMap<>();

   private Safe() {
   }

   public static void run(String where, Runnable r) {
      try {
         r.run();
      } catch (Throwable t) {
         report(where, t);
      }
   }

   public static <T> T get(String where, Supplier<T> s, T fallback) {
      try {
         return s.get();
      } catch (Throwable t) {
         report(where, t);
         return fallback;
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
