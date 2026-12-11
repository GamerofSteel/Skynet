package net.skynet.diana;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Consumer;

public final class OtherMods {
   private static boolean toldSkyblocker = false;
   private static boolean toldSkyHanni = false;

   private OtherMods() {
   }

   public static void tick() {
      if (Config.D.enabled && Config.D.disableOthers && Burrows.active()) {
         try {
            skyblocker();
         } catch (Throwable var2) {
         }

         try {
            skyhanni();
         } catch (Throwable var1) {
         }
      }
   }

   private static void skyblocker() throws Exception {
      Class<?> mgr;
      try {
         mgr = Class.forName("de.hysky.skyblocker.config.SkyblockerConfigManager");
      } catch (ClassNotFoundException e) {
         return;
      }

      Object cfg = mgr.getMethod("get").invoke(null);
      Object myth = prop(prop(cfg, "helpers"), "mythologicalRitual");
      Field f = myth.getClass().getField("enableMythologicalRitualHelper");
      if (f.getBoolean(myth)) {
         Consumer<Object> off = c -> {
            try {
               Object m = prop(prop(c, "helpers"), "mythologicalRitual");
               m.getClass().getField("enableMythologicalRitualHelper").setBoolean(m, false);
            } catch (Exception var2x) {
            }
         };

         try {
            mgr.getMethod("update", Consumer.class).invoke(null, off);
         } catch (NoSuchMethodException e) {
            f.setBoolean(myth, false);
         }

         if (!toldSkyblocker) {
            toldSkyblocker = true;
            DianaClient.msg(
               Theme.tr("§7Skyblockers Diana-Hilfe ausgeschaltet, damit sich nichts überlagert.", "§7Turned off Skyblocker's Diana helper so nothing overlaps.")
            );
         }
      }
   }

   private static void skyhanni() throws Exception {
      Class<?> mod;
      try {
         mod = Class.forName("at.hannibal2.skyhanni.SkyHanniMod");
      } catch (ClassNotFoundException e) {
         return;
      }

      Object feature = mod.getField("feature").get(null);
      if (feature != null) {
         Object diana = prop(prop(feature, "event"), "diana");
         boolean changed = false;

         for (String n : new String[]{"guess", "lineToNext", "guessFromArrow", "multiGuesses", "renderSubGuesses", "burrowsNearbyDetection"}) {
            String cap = Character.toUpperCase(n.charAt(0)) + n.substring(1);

            try {
               Method get = diana.getClass().getMethod("get" + cap);
               Method set = diana.getClass().getMethod("set" + cap, boolean.class);
               if ((Boolean)get.invoke(diana)) {
                  set.invoke(diana, false);
                  changed = true;
               }
            } catch (NoSuchMethodException e) {
               try {
                  Field f = diana.getClass().getField(n);
                  if (f.getType() == boolean.class && f.getBoolean(diana)) {
                     f.setBoolean(diana, false);
                     changed = true;
                  }
               } catch (NoSuchFieldException var11) {
               }
            }
         }

         if (changed && !toldSkyHanni) {
            toldSkyHanni = true;
            DianaClient.msg(
               Theme.tr(
                  "§7SkyHannis Burrow-Anzeigen ausgeschaltet (Rare-Mob-Sharing bleibt an).",
                  "§7Turned off SkyHanni's burrow guesses (rare mob sharing stays on)."
               )
            );
         }
      }
   }

   private static Object prop(Object o, String name) throws Exception {
      String cap = Character.toUpperCase(name.charAt(0)) + name.substring(1);

      try {
         return o.getClass().getMethod("get" + cap).invoke(o);
      } catch (NoSuchMethodException e) {
         return o.getClass().getField(name).get(o);
      }
   }
}
