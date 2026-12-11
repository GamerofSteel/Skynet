package net.skynet.diana;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Party;

public final class Share {
   private static final Pattern COORDS = Pattern.compile(
      "^(?:(?:Party|Co-op|Guild) > )?(?:\\[[^\\]]+\\] )*([A-Za-z0-9_]{1,16})(?: [^\\s:]{1,3})?: x: (-?\\d{1,5}),? y: (-?\\d{1,4}),? z: (-?\\d{1,5})\\s*(.*)$"
   );
   private static final List<Share.Waypoint> LIST = new ArrayList<>();
   public static volatile List<Share.Waypoint> waypoints = List.of();
   public static volatile MythMob offerMob = null;
   public static volatile BlockPos offerPos = null;
   public static volatile long offerAt = 0L;
   private static long sentAt = 0L;

   private Share() {
   }

   public static void onChat(String raw) {
      if (Config.D.enabled && Config.D.shareReceive) {
         String s = Theme.strip(raw).trim();
         Matcher m = COORDS.matcher(s);
         if (m.matches()) {
            Minecraft mc = Minecraft.getInstance();
            String who = m.group(1);
            if (mc.player == null || !who.equalsIgnoreCase(mc.player.getGameProfile().name())) {
               String rest = m.group(5).replaceFirst("^[|\\-:]\\s*", "").trim();
               MythMob t = MythMob.fromTag(rest);
               if (t != null || !Config.D.shareOnlyRare) {
                  String mob = t != null ? t.display : (rest.isEmpty() ? Theme.tr("Wegpunkt", "Waypoint") : rest);
                  BlockPos p = new BlockPos(Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)));
                  LIST.removeIf(w -> w.from().equalsIgnoreCase(who));
                  LIST.add(new Share.Waypoint(who, mob, p, System.currentTimeMillis()));
                  waypoints = List.copyOf(LIST);
                  Burrows.lastActivity = System.currentTimeMillis();
                  if (mc.player != null) {
                     try {
                        mc.gui.hud.setTimes(3, 40, 10);
                        mc.gui.hud.setSubtitle(Component.literal("§7" + Theme.tr("von ", "from ") + "§f" + who));
                        mc.gui.hud.setTitle(Component.literal("§d§l" + mob.toUpperCase(Locale.ROOT)));
                     } catch (Exception var10) {
                     }

                     mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F, 1.0F);
                  }
               }
            }
         }
      }
   }

   public static void tick(Minecraft mc) {
      if (mc.player != null) {
         long now = System.currentTimeMillis();
         Vec3 me = mc.player.position();
         boolean changed = LIST.removeIf(w -> now - w.at() > Config.D.shareSec * 1000L || w.pos().distToCenterSqr(me) < 9.0);
         if (changed) {
            waypoints = List.copyOf(LIST);
         }

         if (offerMob != null && now - offerAt > 60000L) {
            offerMob = null;
         }
      }
   }

   public static Share.Waypoint nearest(Vec3 me) {
      Share.Waypoint best = null;
      double bd = Double.MAX_VALUE;

      for (Share.Waypoint w : waypoints) {
         double d = w.pos().distToCenterSqr(me);
         if (d < bd) {
            bd = d;
            best = w;
         }
      }

      return best;
   }

   public static void offer(MythMob t) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && t.elusive()) {
         offerMob = t;
         offerPos = mc.player.blockPosition();
         offerAt = System.currentTimeMillis();
         if (Config.D.autoShare && Party.in) {
            send();
         } else {
            DianaClient.msg(
               Theme.tr(
                  "§d" + t.display + "! §7Taste §f[" + DianaClient.shareKeyName() + "]§7 teilt deine Position mit der Party.",
                  "§d" + t.display + "! §7Press §f[" + DianaClient.shareKeyName() + "]§7 to share your position with your party."
               )
            );
         }
      }
   }

   public static void send() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.getConnection() != null) {
         long now = System.currentTimeMillis();
         if (now - sentAt >= 5000L) {
            MythMob t = offerMob;
            BlockPos p = offerPos != null && t != null ? offerPos : mc.player.blockPosition();
            String mob = t != null ? t.display : "Minos Inquisitor";
            mc.getConnection().sendCommand("pc x: " + p.getX() + ", y: " + p.getY() + ", z: " + p.getZ() + " | " + mob);
            sentAt = now;
            offerMob = null;
         }
      }
   }

   public static void clear() {
      LIST.clear();
      waypoints = List.of();
   }

   public record Waypoint(String from, String mob, BlockPos pos, long at) {
   }
}
