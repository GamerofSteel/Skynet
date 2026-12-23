package net.skynet.crimson;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Marks;
import net.skynet.common.World;
import net.skynet.compat.Pkt;
import net.skynet.qol.Gui;

/** Hilfen fuer die sieben Dojo-Pruefungen (Crimson Isle). */
public final class Dojo {
   static final Pattern START = Pattern.compile("^\\s*Test of (\\w+) OBJECTIVES");
   static final Pattern END = Pattern.compile("^\\s*CHALLENGE (?:COMPLETED|FAILED)");
   /** Lebensdauer in ms: gruene Wolle (Mastery), Zombies (Force) */
   private static final long WOOL = 6550L;
   private static final long ZOMBIE = 10100L;
   private static final Map<String, Integer> SWORD = Map.of("Wood", 0xA5712B, "Iron", 0xD8D8D8, "Gold", 0xFFD700, "Diamond", 0x4DEBFF);

   static String test = "";
   private static long since;
   private static final net.skynet.common.Weak level = new net.skynet.common.Weak();
   private static final Map<BlockPos, Long> BLOCKS = new HashMap<>();
   private static final Map<Integer, Long> BORN = new HashMap<>();
   private static final Map<Integer, Vec3> STARTS = new HashMap<>();
   private static List<AABB> holes = List.of();
   private static Vec3 lead = Vec3.ZERO;
   private static Vec3 lastPos;
   private static int ticks;

   private Dojo() {
   }

   static void onChat(String l) {
      Matcher m = START.matcher(l);
      if (m.find()) {
         clear();
         test = m.group(1);
         since = System.currentTimeMillis();
      } else if (END.matcher(l).find()) {
         clear();
      }
   }

   private static void clear() {
      test = "";
      BLOCKS.clear();
      BORN.clear();
      STARTS.clear();
      holes = List.of();
      lastPos = null;
      lead = Vec3.ZERO;
   }

   static void tick(Minecraft mc) {
      if (test.isEmpty() || mc.player == null || mc.level == null) {
         return;
      }
      if (!level.is(mc.level)) {
         boolean fresh = level.unset();
         level.set(mc.level);
         if (!fresh && System.currentTimeMillis() - since > 5000L) {
            clear();
            return;
         }
      }
      if (!CrimsonConfig.D.dojoHelper || System.currentTimeMillis() - since > 300_000L) {
         return;
      }
      ticks++;
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         switch (test) {
            case "Force" -> force(mc);
            case "Discipline" -> discipline(mc);
            case "Mastery" -> wool(mc, true);
            case "Swiftness" -> wool(mc, false);
            case "Stamina" -> stamina(mc);
            case "Control" -> control(mc);
            case "Tenacity" -> tenacity(mc);
            default -> {
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private static List<Entity> near(Minecraft mc, double r) {
      List<Entity> l = new ArrayList<>();
      for (Entity e : mc.level.entitiesForRendering()) {
         if (e != mc.player && e.closerThan(mc.player, r)) {
            l.add(e);
         }
      }
      return l;
   }

   /** Namensschild ueber dem Mob, auch wenn es ein eigener Armor Stand ist. */
   private static String name(Entity mob, List<Entity> all) {
      StringBuilder s = new StringBuilder(String.join(" ", World.names(mob)));
      for (Entity e : all) {
         if (e instanceof ArmorStand && e.distanceToSqr(mob.getX(), e.getY(), mob.getZ()) < 0.5 && Math.abs(e.getY() - mob.getY()) < 3.5) {
            s.append(' ').append(String.join(" ", World.names(e)));
         }
      }
      return s.toString();
   }

   /** Minuspunkte rot, sonst gruen, mit Restzeit. */
   private static void force(Minecraft mc) {
      long now = System.currentTimeMillis();
      List<Entity> all = near(mc, 40);
      for (Entity e : all) {
         if (!(e instanceof Zombie)) {
            continue;
         }
         boolean bad = name(e, all).contains("-");
         double left = Math.max(0, ZOMBIE - (now - BORN.computeIfAbsent(e.getId(), k -> now))) / 1000.0;
         Marks.box(e.getBoundingBox(), bad ? 0xFF4040 : 0x50FF70, 2.5F, false);
         if (!bad) {
            Marks.text(mc, e.position().add(0, 2.9, 0), String.format(Locale.ROOT, "%.1f", left), left > 5 ? 0x50FF70 : left > 2.5 ? 0xFFE050 : 0xFF5050, 1.0F);
         }
      }
   }

   /** Welches Schwert der Zombie braucht; das passende in der Hand leuchtet hell. */
   private static void discipline(Minecraft mc) {
      String held = Gui.sbId(mc.player.getMainHandItem());
      List<Entity> all = near(mc, 40);
      for (Entity e : all) {
         if (e instanceof Zombie) {
            String n = name(e, all);
            for (Map.Entry<String, Integer> s : SWORD.entrySet()) {
               if (n.contains(s.getKey())) {
                  boolean fits = held != null && held.startsWith(s.getKey().toUpperCase(Locale.ROOT));
                  Marks.box(e.getBoundingBox(), s.getValue(), fits ? 5.0F : 1.5F, false);
                  Marks.text(mc, e.position().add(0, 2.9, 0), (fits ? "HIT " : "") + s.getKey(), s.getValue(), 0.9F);
               }
            }
         }
      }
   }

   private static void wool(Minecraft mc, boolean shoot) {
      long now = System.currentTimeMillis();
      BlockPos me = mc.player.blockPosition();
      int r = shoot ? 24 : 14, h = shoot ? 12 : 6;
      Set<BlockPos> seen = new HashSet<>();
      for (BlockPos b : BlockPos.betweenClosed(me.offset(-r, -h, -r), me.offset(r, h, r))) {
         var st = mc.level.getBlockState(b);
         if (st.is(Blocks.WOOL.lime())) {
            BlockPos p = b.immutable();
            BLOCKS.putIfAbsent(p, now);
            seen.add(p);
         } else if (shoot && !st.isAir() && BLOCKS.containsKey(b)) {
            seen.add(b.immutable()); // gelb/rot: laeuft noch
         }
      }
      BLOCKS.keySet().retainAll(seen);
      if (!shoot) {
         BLOCKS.keySet().forEach(b -> Marks.block(b, 0x50FF70, true));
         return;
      }
      BlockPos first = BLOCKS.entrySet().stream().min(Comparator.comparingLong(Map.Entry::getValue)).map(Map.Entry::getKey).orElse(null);
      for (Map.Entry<BlockPos, Long> e : BLOCKS.entrySet()) {
         Vec3 at = Vec3.atCenterOf(e.getKey());
         // Pfeil fliegt rund 60 Bloecke pro Sekunde
         double left = (WOOL - (now - e.getValue()) - ping(mc) - at.distanceTo(mc.player.getEyePosition()) * 1000.0 / 60.0) / 1000.0;
         boolean next = e.getKey().equals(first);
         Marks.block(e.getKey(), next ? 0x50FF70 : 0xFFC040, true);
         Marks.text(mc, at.add(0, 1.1, 0), left <= 0 ? "SHOOT" : String.format(Locale.ROOT, "%.2f", left), left <= 0 ? 0x50FF70 : 0xFFFFFF, next ? 1.2F : 0.8F);
      }
   }

   private static int ping(Minecraft mc) {
      try {
         int p = mc.getConnection().getPlayerInfo(mc.player.getUUID()).getLatency();
         return p > 0 && p < 1000 ? p : 80;
      } catch (Throwable t) {
         return 80;
      }
   }

   /** Wo das Wither-Skelett gleich ist, wenn der Server den Blick bekommt. */
   private static void control(Minecraft mc) {
      WitherSkeleton w = null;
      for (Entity e : near(mc, 50)) {
         if (e instanceof WitherSkeleton s && (w == null || s.distanceTo(mc.player) < w.distanceTo(mc.player))) {
            w = s;
         }
      }
      if (w == null) {
         lastPos = null;
         return;
      }
      Vec3 now = w.position();
      Vec3 v = lastPos == null ? Vec3.ZERO : now.subtract(lastPos).multiply(1, 0.1, 1);
      lastPos = now;
      // geglaettet, sonst zittert das Ziel
      lead = lead.scale(0.6).add(v.scale(0.4 * (2 + ping(mc) / 50.0)));
      Vec3 aim = w.getEyePosition().add(lead);
      AABB box = AABB.ofSize(aim, 1, 1, 1);
      Vec3 eye = mc.player.getEyePosition();
      boolean on = box.clip(eye, eye.add(mc.player.getLookAngle().scale(40))).isPresent();
      Marks.box(box, on ? 0x50FF70 : 0xFF4040, 3.0F, true);
   }

   /** Loecher in den Waenden. */
   private static void stamina(Minecraft mc) {
      if (ticks % 3 == 0) {
         BlockPos me = mc.player.blockPosition();
         Set<BlockPos> wall = new HashSet<>();
         for (BlockPos b : BlockPos.betweenClosed(me.offset(-15, -6, -15), me.offset(15, 8, 15))) {
            if (mc.level.getBlockState(b).is(Blocks.CHISELED_STONE_BRICKS)) {
               wall.add(b.immutable());
            }
         }
         holes = holes(wall);
      }
      for (AABB b : holes) {
         Marks.box(b, 0x50FF70, 3.0F, true);
      }
   }

   /** Mindestens 13 Steine in einer Ebene = Wand; Luft zwischen Steinen derselben Reihe = Loch. */
   static List<AABB> holes(Set<BlockPos> wall) {
      List<AABB> out = new ArrayList<>();
      for (int axis = 0; axis < 2; axis++) {
         boolean x = axis == 0;
         Map<Integer, List<BlockPos>> planes = new HashMap<>();
         for (BlockPos b : wall) {
            planes.computeIfAbsent(x ? b.getX() : b.getZ(), k -> new ArrayList<>()).add(b);
         }
         for (Map.Entry<Integer, List<BlockPos>> e : planes.entrySet()) {
            if (e.getValue().size() < 13) {
               continue;
            }
            int lo = 9999999, hi = -9999999, bottom = 9999999, top = -9999999;
            for (BlockPos b : e.getValue()) {
               int s = x ? b.getZ() : b.getX();
               lo = Math.min(lo, s);
               hi = Math.max(hi, s);
               bottom = Math.min(bottom, b.getY());
               top = Math.max(top, b.getY());
            }
            if (hi - lo < 4 || top == bottom) { // quer geschnittene Wand
               continue;
            }
            Set<Long> free = new HashSet<>();
            for (int s = lo; s <= hi; s++) {
               for (int y = bottom; y <= top; y++) {
                  if (!wall.contains(x ? new BlockPos(e.getKey(), y, s) : new BlockPos(s, y, e.getKey()))) {
                     free.add(key(s, y));
                  }
               }
            }
            while (!free.isEmpty()) {
               java.util.ArrayDeque<Long> q = new java.util.ArrayDeque<>(List.of(free.iterator().next()));
               free.remove(q.peek());
               int a0 = 9999999, a1 = -9999999, y0 = 9999999, y1 = -9999999;
               while (!q.isEmpty()) {
                  long k = q.poll();
                  int s = (int)(k >> 32), y = (int)k;
                  a0 = Math.min(a0, s);
                  a1 = Math.max(a1, s);
                  y0 = Math.min(y0, y);
                  y1 = Math.max(y1, y);
                  for (long n : new long[]{key(s + 1, y), key(s - 1, y), key(s, y + 1), key(s, y - 1)}) {
                     if (free.remove(n)) {
                        q.add(n);
                     }
                  }
               }
               out.add(x ? new AABB(e.getKey(), y0, a0, e.getKey() + 1, y1 + 1, a1 + 1) : new AABB(a0, y0, e.getKey(), a1 + 1, y1 + 1, e.getKey() + 1));
            }
         }
      }
      return out;
   }

   private static long key(int s, int y) {
      return (long)s << 32 | y & 0xFFFFFFFFL;
   }

   /** Flugbahn der Feuerbaelle bis zum Einschlag. */
   private static void tenacity(Minecraft mc) {
      for (Entity e : near(mc, 50)) {
         if (!(e instanceof ArmorStand)) {
            continue;
         }
         Vec3 from = STARTS.computeIfAbsent(e.getId(), k -> e.position());
         Vec3 dir = e.position().subtract(from);
         if (dir.length() < 0.6 || !BORN.containsKey(e.getId())) {
            continue;
         }
         Vec3 a = e.position().add(0, 1.6, 0), b = a.add(dir.normalize().scale(100));
         HitResult hit = mc.level.clip(new ClipContext(a, b, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, mc.player));
         Marks.line(a, hit.getLocation(), 0xFF6A30);
         if (hit.getType() == HitResult.Type.BLOCK) {
            Marks.block(((BlockHitResult)hit).getBlockPos(), 0xFF4040, true);
         }
      }
   }

   /** Tenacity: nur Armor Stands mit Flammen sind Feuerbaelle. */
   public static void onParticle(ClientboundLevelParticlesPacket packet) {
      Minecraft mc = Minecraft.getInstance();
      if (!test.equals("Tenacity") || mc.level == null || mc.player == null) {
         return;
      }
      Pkt p = Pkt.of(packet);
      if (p.type().getType() != ParticleTypes.FLAME) {
         return;
      }
      Entity best = null;
      double d = 9;
      for (Entity e : near(mc, 50)) {
         if (e instanceof ArmorStand && e.distanceToSqr(p.x(), p.y() - 1.6, p.z()) < d) {
            d = e.distanceToSqr(p.x(), p.y() - 1.6, p.z());
            best = e;
         }
      }
      if (best != null) {
         BORN.putIfAbsent(best.getId(), System.currentTimeMillis());
      }
   }

   static String debug() {
      return "test '" + test + "', wool " + BLOCKS.size() + ", holes " + holes.size() + ", mobs " + BORN.size();
   }
}
