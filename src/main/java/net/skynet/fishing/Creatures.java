package net.skynet.fishing;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.skynet.common.Fx;

/** Eigene lebende Sea Creatures: Hinweis am Limit und kurz bevor sie verschwinden. */
public final class Creatures {
   /** Hypixel laesst sie nach etwa sechs Minuten verschwinden */
   static final long WARN = 5 * 60_000L;

   private record Wait(String name, long until, int left) {
   }

   private static final List<Wait> WAIT = new ArrayList<>();
   private static final Map<Entity, Long> ALIVE = new LinkedHashMap<>();
   private static final Set<Integer> KNOWN = new HashSet<>();
   private static boolean capped;
   private static boolean warned;
   private static int ticks;
   private static Object level;

   private Creatures() {
   }

   /** eigene Fangmeldung; das Namensschild erscheint gleich danach */
   static void caught(String name, int n) {
      WAIT.add(new Wait(name, System.currentTimeMillis() + 5000L, n));
   }

   static void tick(Minecraft mc) {
      if (mc.level != level) {
         level = mc.level;
         WAIT.clear();
         ALIVE.clear();
         KNOWN.clear();
         capped = warned = false;
      }
      if (mc.level == null || mc.player == null || ++ticks % 5 != 0 || WAIT.isEmpty() && ALIVE.isEmpty()) {
         return;
      }
      long t = System.currentTimeMillis();
      WAIT.removeIf(w -> t > w.until || w.left <= 0);
      if (!WAIT.isEmpty()) {
         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ArmorStand && e.hasCustomName() && e.distanceToSqr(mc.player) < 40 * 40 && !KNOWN.contains(e.getId())) {
               String n = e.getCustomName().getString();
               for (int i = 0; i < WAIT.size(); i++) {
                  Wait w = WAIT.get(i);
                  if (w.left > 0 && n.contains(w.name)) {
                     KNOWN.add(e.getId());
                     ALIVE.put(e, t);
                     WAIT.set(i, new Wait(w.name, w.until, w.left - 1));
                     break;
                  }
               }
            }
         }
      }
      ALIVE.keySet().removeIf(Entity::isRemoved);
      FishingConfig.Data d = FishingConfig.D;
      int n = ALIVE.size();
      if (n >= d.creatureCap) {
         if (!capped && d.creatureAlerts) {
            Fx.title("§c§lSEA CREATURE CAP", "§7" + n + " of yours are alive", 50);
            Fx.sound("block.note_block.pling", 0.8F, 1.0F);
         }
         capped = true;
      } else if (n < d.creatureCap - 1) {
         capped = false;
      }
      boolean old = n > 0 && t - ALIVE.values().iterator().next() >= WARN;
      if (old && !warned && d.creatureAlerts) {
         Fx.title("§6§lKILL SEA CREATURES", "§7The oldest one despawns in about a minute", 50);
         Fx.sound("block.note_block.pling", 1.2F, 1.0F);
      }
      warned = old;
   }

   public static String debug() {
      return "creatures " + ALIVE.size() + ", waiting " + WAIT.size() + ", capped " + capped;
   }
}
