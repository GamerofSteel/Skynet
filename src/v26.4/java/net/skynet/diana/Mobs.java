package net.skynet.diana;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

public final class Mobs {
   public static volatile List<Mobs.Target> targets = List.of();
   public static volatile MythMob lastMob = null;
   public static volatile long lastMobAt = 0L;
   private static final Pattern HP = Pattern.compile("([\\d.,]+[kKmMbB]?)(?:/[\\d.,]+[kKmMbB]?)?❤");
   private static final Pattern DUG_MOB = Pattern.compile("You dug out (?:an? )?(.+?)!");
   private static final Set<Integer> SEEN = new HashSet<>();
   private static Object lastLevel = null;

   private Mobs() {
   }

   public static void onChat(String raw) {
      String s = Theme.clean(raw);
      Matcher m = DUG_MOB.matcher(s);
      if (m.find() && !s.contains("Griffin Burrow") && !s.contains("coins")) {
         MythMob t = MythMob.fromTag(m.group(1));
         if (t != null) {
            lastMob = t;
            lastMobAt = System.currentTimeMillis();
            Burrows.lastActivity = lastMobAt;
            Config.D.kills.merge(t.name(), 1, Integer::sum);
            Stats.mob(t);
            Config.save();
            if (t.elusive()) {
               Share.offer(t);
            }
         }
      }
   }

   public static void tick(Minecraft mc) {
      if (mc.level != null && mc.player != null && Config.D.enabled && Burrows.active()) {
         if (mc.level != lastLevel) {
            lastLevel = mc.level;
            SEEN.clear();
         }

         List<Entity> tags = new ArrayList<>();
         List<LivingEntity> mobs = new ArrayList<>();

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e != mc.player && !e.isRemoved()) {
               if (e.getCustomName() == null || !(e instanceof ArmorStand) && e instanceof LivingEntity) {
                  if (e instanceof LivingEntity le
                     && !(e instanceof ArmorStand)
                     && le.isAlive()
                     && !(e instanceof Player p && mc.getConnection() != null && mc.getConnection().getPlayerInfo(p.getUUID()) != null)) {
                     mobs.add(le);
                  }
               } else {
                  tags.add(e);
               }
            }
         }

         List<Mobs.Target> out = new ArrayList<>();

         for (Entity t : tags) {
            String raw = Theme.strip(t.getCustomName().getString());
            String clean = Theme.clean(raw);
            MythMob type = MythMob.fromTag(clean);
            if (type != null && type.isMob()) {
               Matcher m = HP.matcher(raw.replace(" ", ""));
               String hp = m.find() ? m.group(1) : "";
               LivingEntity mob = below(t, mobs);
               Mobs.Target tg = new Mobs.Target(
                  type, mob != null ? mob : t, clean.replaceAll("\\s*[\\d.,]+[kKmMbB]?(?:/[\\d.,]+[kKmMbB]?)?\\s*$", "").trim(), hp
               );
               out.add(tg);
               if (SEEN.add(t.getId())) {
                  lastMob = type;
                  lastMobAt = System.currentTimeMillis();
                  if (type.elusive() && Config.D.rareAlert && t.distanceToSqr(mc.player) < 1600.0) {
                     alert(mc, tg);
                  }
               }
            }
         }

         targets = out;
      } else {
         targets = List.of();
      }
   }

   private static LivingEntity below(Entity stand, List<LivingEntity> mobs) {
      LivingEntity best = null;
      double bd = Double.MAX_VALUE;

      for (LivingEntity m : mobs) {
         double dx = m.getX() - stand.getX();
         double dz = m.getZ() - stand.getZ();
         double hd = dx * dx + dz * dz;
         if (!(hd > 4.0)) {
            double dy = stand.getY() - m.getY();
            if (!(dy < -0.5) && !(dy > m.getBbHeight() + 3.5)) {
               double sc = hd + Math.abs(dy - m.getBbHeight()) * 0.5;
               if (sc < bd) {
                  bd = sc;
                  best = m;
               }
            }
         }
      }

      return best;
   }

   private static void alert(Minecraft mc, Mobs.Target t) {
      try {
         mc.gui.hud.setTimes(3, 40, 10);
         mc.gui.hud.setSubtitle(Component.literal("§f" + t.name()));
         mc.gui.hud.setTitle(Component.literal(Theme.tr("§d§lSELTENER MOB!", "§d§lRARE MOB!")));
      } catch (Exception var3) {
      }

      mc.player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F, 1.8F);
      mc.player.playSound(SoundEvents.PLAYER_LEVELUP, 0.6F, 1.4F);
   }

   public record Target(MythMob type, Entity mob, String name, String hp) {
   }
}
