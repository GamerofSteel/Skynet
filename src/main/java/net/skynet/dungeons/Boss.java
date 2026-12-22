package net.skynet.dungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Fx;
import net.skynet.common.Marks;
import net.skynet.common.Theme;

/** F3/M3 The Professor: Leben der Guardians groß lesbar, Countdown für den Fire Freeze Staff. */
public final class Boss {
   static final Pattern NAME = Pattern.compile("^(?:[^\\w] ?)?(\\w+ Guardian|The Professor) ([\\d.,]+[kMB]?(?:/[\\d.,]+[kMB]?)?)\\D{0,4}$");
   private static final AABB ROOM = new AABB(34, 65, -32, -32, 100, 36);
   private static final long FREEZE = 5700L;
   private static boolean fight;
   private static long freezeAt;
   private static int ticks;
   private static Object level;

   private Boss() {
   }

   static void onChat(String l) {
      if (l.startsWith("[BOSS] The Professor: I was burdened with terrible news recently")) {
         fight = true;
      } else if (l.startsWith("[BOSS] The Professor: Oh? You found my Guardians' one weakness?")) {
         freezeAt = System.currentTimeMillis() + FREEZE;
      } else if (l.contains("EXTRA STATS")) {
         fight = false;
      }
   }

   /** {Name, Leben} oder null */
   static String[] parse(String s) {
      Matcher m = NAME.matcher(s.trim());
      return m.matches() ? new String[]{m.group(1), m.group(2)} : null;
   }

   static void tick(Minecraft mc) {
      if (mc.level != level) {
         level = mc.level;
         fight = false;
         freezeAt = 0L;
      }
      if (mc.level == null || mc.player == null || !Config.D.professor) {
         return;
      }
      ticks++;
      if (freezeAt > 0L) {
         long left = freezeAt - System.currentTimeMillis();
         if (left <= 0L) {
            freezeAt = 0L;
            Fx.title("§c§lFIRE FREEZE NOW", "", 25);
            Fx.sound("block.note_block.pling", 2.0F, 1.0F);
         } else if (ticks % 2 == 0) {
            Fx.title("§e" + String.format(Locale.ROOT, "%.1f", left / 1000.0), "§7Fire Freeze Staff", 5);
            mc.gui.hud.setTimes(0, 8, 4); // sonst blendet jeder Schritt neu ein
         }
      }
      if (!fight || !ROOM.contains(mc.player.position())) {
         return;
      }
      List<Entity> g = new ArrayList<>(mc.level.getEntitiesOfClass(Guardian.class, ROOM));
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         for (Entity e : g) {
            for (ArmorStand a : mc.level.getEntitiesOfClass(ArmorStand.class, e.getBoundingBox().inflate(1, 2, 1))) {
               String[] n = a.hasCustomName() ? parse(Theme.strip(a.getCustomName().getString())) : null;
               if (n != null) {
                  Vec3 p = e.position().add(0, e.getBbHeight() + 1.6, 0);
                  Marks.text(mc, p, n[0] + " " + n[1], 0x55FF55, 1.8F);
                  break;
               }
            }
         }
      } catch (Throwable ignored) {
      }
   }
}
