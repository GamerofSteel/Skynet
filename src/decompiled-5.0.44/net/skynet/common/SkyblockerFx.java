package net.skynet.common;

import java.util.function.Consumer;

public final class SkyblockerFx {
   private static long last = 0L;

   private SkyblockerFx() {
   }

   public static void tick() {
      long now = System.currentTimeMillis();
      if (now - last >= 5000L) {
         last = now;

         try {
            Class<?> mgr = Class.forName("de.hysky.skyblocker.config.SkyblockerConfigManager");
            Object cfg = mgr.getMethod("get").invoke(null);
            Object fx = fx(cfg);
            if (!fx.getClass().getField("rareDropEffects").getBoolean(fx) && !fx.getClass().getField("rareDyeDropEffects").getBoolean(fx)) {
               return;
            }

            Consumer<Object> off = c -> {
               try {
                  Object f = fx(c);
                  f.getClass().getField("rareDropEffects").setBoolean(f, false);
                  f.getClass().getField("rareDyeDropEffects").setBoolean(f, false);
               } catch (Exception var2x) {
               }
            };

            try {
               mgr.getMethod("update", Consumer.class).invoke(null, off);
            } catch (NoSuchMethodException e) {
               off.accept(cfg);
            }
         } catch (Throwable var8) {
         }
      }
   }

   private static Object fx(Object cfg) throws Exception {
      Object gen = cfg.getClass().getField("general").get(cfg);
      return gen.getClass().getField("specialEffects").get(gen);
   }
}
