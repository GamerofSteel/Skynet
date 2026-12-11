package net.skynet.farming;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Blendet Skyblockers Farming-HUD aus (Skala 0.001, kein Teilen durch 0), ohne Skyblocker selbst zu ändern oder zu entfernen.
 * Wird die Option abgeschaltet, kommt die Skala 1 zurück. Ohne Skyblocker passiert nichts.
 */
final class SkyblockerHud {
   private static boolean tried = false;
   private static Method instance;
   private static Field scale;
   private static Boolean applied = null;

   private SkyblockerHud() {
   }

   static void apply(boolean hide) {
      if (!tried) {
         tried = true;
         try {
            Class<?> w = Class.forName("de.hysky.skyblocker.skyblock.garden.FarmingHudWidget");
            instance = w.getMethod("getInstance");
            scale = Class.forName("de.hysky.skyblocker.skyblock.tabhud.widget.HudWidget").getDeclaredField("scale");
            scale.setAccessible(true);
         } catch (Throwable t) {
            instance = null;
         }
      }
      if (instance == null) {
         return;
      }
      try {
         Object o = instance.invoke(null);
         if (o == null) {
            return;
         }
         float cur = scale.getFloat(o);
         if (hide && cur > 0.01F) {
            scale.setFloat(o, 0.001F);
         } else if (!hide && cur <= 0.01F) {
            // auch nach Neustart (Skyblocker hat 0.001 gespeichert) wiederherstellen
            scale.setFloat(o, 1.0F);
         }
         applied = hide;
      } catch (Throwable ignored) {
      }
   }
}
