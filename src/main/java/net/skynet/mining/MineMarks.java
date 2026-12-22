package net.skynet.mining;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Marks;
import net.skynet.common.World;
import net.skynet.compat.Pkt;
import net.skynet.hollows.Comms;
import net.skynet.qol.Gui;

/** Markierungen in den Minen: Commission-Orte, Emissaries, gefundene Corpses, Schatztruhen der Crystal Hollows. */
public final class MineMarks {
   record Mark(String text, BlockPos pos, int color) {
   }

   private static final Map<String, BlockPos> DWARVEN = Map.of(
      "Lava Springs", new BlockPos(60, 197, -15), "Cliffside Veins", new BlockPos(40, 128, 40), "Rampart's Quarry", new BlockPos(-100, 150, -20),
      "Upper Mines", new BlockPos(-130, 174, -50), "Royal Mines", new BlockPos(130, 154, 30), "Glacite Walker", new BlockPos(0, 128, 150));
   private static final int[][] EMISSARIES = {{58, 198, -8}, {42, 134, 22}, {-72, 153, -10}, {-132, 174, -50}, {171, 150, 31}, {-37, 200, -131}, {89, 198, -92}};
   private static final Map<String, int[][]> GLACITE = Map.of(
      "Aquamarine", new int[][]{{20, 136, 370}, {-14, 132, 386}, {6, 137, 411}, {50, 117, 302}},
      "Onyx", new int[][]{{4, 127, 307}, {-3, 139, 434}, {77, 118, 411}, {-68, 130, 404}},
      "Peridot", new int[][]{{66, 144, 284}, {94, 154, 284}, {-62, 147, 303}, {-77, 119, 283}, {87, 122, 394}, {-73, 122, 456}},
      "Citrine", new int[][]{{-86, 143, 261}, {74, 150, 327}, {63, 137, 343}, {38, 119, 386}, {55, 150, 400}, {-45, 127, 415}, {-60, 144, 424}, {-54, 132, 410}});
   private static final Map<String, Integer> GEM = Map.of("Aquamarine", 0xFF4FA8E8, "Onyx", 0xFFB0A8B8, "Peridot", 0xFF8CD85A, "Citrine", 0xFFD89A4A);
   private static final Map<String, String> HELMETS = Map.of("LAPIS_ARMOR_HELMET", "Lapis", "ARMOR_OF_YOG_HELMET", "Umber", "MINERAL_HELMET", "Tungsten", "VANGUARD_HELMET", "Vanguard");
   private static final Map<String, Integer> CORPSE = Map.of("Lapis", 0xFF5C7CFF, "Umber", 0xFFFF9A3C, "Tungsten", 0xFFC8D0DC, "Vanguard", 0xFF5CF0FF);
   private static final Pattern COORDS = Pattern.compile("x: (-?\\d+), y: (\\d+), z: (-?\\d+)");

   private static final class Corpse {
      String type;
      BlockPos pos;
      boolean done;
   }

   private static final List<Corpse> CORPSES = new ArrayList<>();
   private static final Map<BlockPos, Long> CHESTS = new HashMap<>();
   private static final Set<BlockPos> OLD = new HashSet<>();
   /** Teppiche der Commission-Gebiete (Mithril darunter) */
   private static List<BlockPos> carpets = List.of();
   private static List<Mark> marks = List.of();
   private static Object level;
   private static String island = "";
   private static long chestMsg;
   private static Vec3 aim;
   private static long aimAt;
   private static int ticks;

   private MineMarks() {
   }

   static void tick(Minecraft mc) {
      if (mc.level == null || mc.player == null) {
         return;
      }
      if (mc.level != level) {
         level = mc.level;
         CORPSES.clear();
         CHESTS.clear();
         OLD.clear();
         marks = List.of();
         carpets = List.of();
         island = "";
         aim = null;
      }
      if (ticks++ % 10 == 0) {
         island = World.inMines() ? World.island() : "";
         marks = island.isEmpty() || !MiningConfig.D.commissionMarks ? List.of() : commissions(Comms.parse(World.tab()), World.area(), hasPigeon(mc));
         if (ticks % 20 == 1) {
            carpets = island.equals("Dwarven Mines") && MiningConfig.D.carpets ? carpets(mc) : List.of();
         }
         if (island.contains("Mineshaft") && MiningConfig.D.corpseFinder) {
            corpses(mc);
         }
      }
      if (island.isEmpty()) {
         return;
      }
      if (island.contains("Crystal Hollows") && MiningConfig.D.chestFinder) {
         chests(mc);
      }
      if (marks.isEmpty() && CORPSES.isEmpty() && CHESTS.isEmpty() && carpets.isEmpty()) {
         return;
      }
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         for (Mark m : marks) {
            Marks.label(mc, Vec3.atCenterOf(m.pos()).add(0, 1, 0), m.text(), m.color());
         }
         for (Corpse k : CORPSES) {
            if (!k.done) {
               int col = CORPSE.getOrDefault(k.type, -1);
               Gizmos.cuboid(new AABB(k.pos), GizmoStyle.strokeAndFill(col, 2.5F, col & 0xFFFFFF | 0x40000000)).setAlwaysOnTop();
               Marks.label(mc, Vec3.atCenterOf(k.pos).add(0, 1.2, 0), k.type + " Corpse", col);
            }
         }
         for (BlockPos b : carpets) {
            Gizmos.cuboid(new AABB(b.getX(), b.getY(), b.getZ(), b.getX() + 1, b.getY() + 0.07, b.getZ() + 1), GizmoStyle.strokeAndFill(0xFFFF5A5A, 1.5F, 0x50FF5A5A));
         }
         for (BlockPos b : CHESTS.keySet()) {
            Gizmos.cuboid(new AABB(b).inflate(0.01), GizmoStyle.strokeAndFill(0xFFFFC938, 3.0F, 0x40FFC938)).setAlwaysOnTop();
         }
         if (aim != null && System.currentTimeMillis() - aimAt < 2500L && !CHESTS.isEmpty()) {
            Gizmos.cuboid(AABB.ofSize(aim, 0.14, 0.14, 0.14), GizmoStyle.strokeAndFill(0xFF50FF70, 2.0F, 0xC050FF70)).setAlwaysOnTop();
         }
      } catch (Throwable ignored) {
      }
   }

   /** Orte fuer offene Commissions; fertige zeigen die Emissaries. */
   static List<Mark> commissions(List<Comms.Entry> list, String area, boolean pigeon) {
      List<Mark> out = new ArrayList<>();
      if (list == null) {
         return out;
      }
      boolean glacite = area.contains("Glacite") || area.contains("Base Camp") || area.contains("Great Glacite Lake");
      boolean done = false;
      for (Comms.Entry e : list) {
         if (e.done()) {
            done = true;
            continue;
         }
         if (glacite) {
            GLACITE.forEach((gem, at) -> {
               if (e.name().contains(gem)) {
                  for (int[] p : at) {
                     out.add(new Mark(gem, new BlockPos(p[0], p[1], p[2]), GEM.get(gem)));
                  }
               }
            });
         } else {
            DWARVEN.forEach((n, p) -> {
               if (e.name().contains(n) && out.stream().noneMatch(m -> m.pos().equals(p))) {
                  out.add(new Mark(n, p, e.name().contains("Titanium") ? 0xFFE0E0E0 : 0xFF50E0B0));
               }
            });
         }
      }
      if (done && !pigeon) {
         if (glacite) {
            out.add(new Mark("Base Camp - claim commission", new BlockPos(-7, 126, 229), 0xFFFFC938));
         } else {
            for (int[] p : EMISSARIES) {
               out.add(new Mark("Emissary", new BlockPos(p[0], p[1], p[2]), 0xFFFFC938));
            }
         }
      }
      return out;
   }

   private static boolean hasPigeon(Minecraft mc) {
      for (ItemStack s : mc.player.getInventory().getNonEquipmentItems()) {
         if ("ROYAL_PIGEON".equals(Gui.sbId(s))) {
            return true;
         }
      }
      return false;
   }

   /** Nur Corpses, die man wirklich sieht (freie Sichtlinie). */
   private static void corpses(Minecraft mc) {
      for (Entity e : mc.level.entitiesForRendering()) {
         if (!(e instanceof ArmorStand a) || a.hasCustomName() || a.isInvisible()) {
            continue;
         }
         String type = HELMETS.get(Gui.sbId(a.getItemBySlot(EquipmentSlot.HEAD)));
         if (type == null || near(a.blockPosition().above(), 3) != null || !mc.player.hasLineOfSight(a)) {
            continue;
         }
         Corpse c = new Corpse();
         c.type = type;
         c.pos = a.blockPosition().above();
         CORPSES.add(c);
         String at = "x: " + c.pos.getX() + ", y: " + c.pos.getY() + ", z: " + c.pos.getZ();
         mc.player.sendSystemMessage(Component.literal("§b[SkyNet Mining] §7Found a §f" + type + " Corpse §8(" + at + ") §a§l[SHARE]")
            .withStyle(s -> s.withClickEvent(new ClickEvent.SuggestCommand("/pc " + at + " (" + type + " Corpse)"))));
      }
   }

   private static Corpse near(BlockPos p, double r) {
      Corpse best = null;
      for (Corpse c : CORPSES) {
         if (c.pos.distSqr(p) <= r * r && (best == null || c.pos.distSqr(p) < best.pos.distSqr(p))) {
            best = c;
         }
      }
      return best;
   }

   static void onChat(String l) {
      if (l.equals("You uncovered a treasure chest!")) {
         chestMsg = System.currentTimeMillis();
      }
      if (!island.contains("Mineshaft") || Minecraft.getInstance().player == null) {
         return;
      }
      if (l.endsWith("CORPSE LOOT!")) {
         Corpse c = near(Minecraft.getInstance().player.blockPosition(), 8);
         if (c != null) {
            c.done = true;
         }
         return;
      }
      Matcher m = COORDS.matcher(l);
      if (l.contains("Corpse") && l.contains(":") && !l.contains("[SkyNet") && m.find()) {
         BlockPos p = new BlockPos(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
         if (near(p, 4) == null && CORPSES.size() < 30) {
            Corpse c = new Corpse();
            c.pos = p;
            c.type = CORPSE.keySet().stream().filter(t -> l.contains(t)).findFirst().orElse("Shared");
            CORPSES.add(c);
         }
      }
   }

   private static List<BlockPos> carpets(Minecraft mc) {
      List<BlockPos> l = new ArrayList<>();
      BlockPos me = mc.player.blockPosition();
      for (BlockPos b : BlockPos.betweenClosed(me.offset(-15, -15, -15), me.offset(15, 15, 15))) {
         var st = mc.level.getBlockState(b);
         if ((st.is(Blocks.CARPET.gray()) || st.is(Blocks.CARPET.lightGray()) || st.is(Blocks.CARPET.lightBlue())) && !mc.level.getBlockState(b.below()).is(Blocks.SEA_LANTERN) && l.size() < 400) {
            l.add(b.immutable());
         }
      }
      return l;
   }

   private static void chests(Minecraft mc) {
      long now = System.currentTimeMillis();
      BlockPos me = mc.player.blockPosition();
      if (now - chestMsg < 3000L && ticks % 4 == 0) {
         for (BlockPos b : BlockPos.betweenClosed(me.offset(-9, -7, -9), me.offset(9, 9, 9))) {
            if (mc.level.getBlockState(b).is(Blocks.CHEST) && !OLD.contains(b) && !CHESTS.containsKey(b)) {
               CHESTS.put(b.immutable(), now);
            }
         }
      }
      for (Iterator<Map.Entry<BlockPos, Long>> it = CHESTS.entrySet().iterator(); it.hasNext(); ) {
         Map.Entry<BlockPos, Long> e = it.next();
         boolean gone = !mc.level.getBlockState(e.getKey()).is(Blocks.CHEST);
         if (gone || now - e.getValue() > 90_000L || e.getKey().distSqr(me) > 60 * 60) {
            if (!gone) {
               OLD.add(e.getKey());
            }
            it.remove();
         }
      }
   }

   /** Schloss knacken: Hypixel zeigt mit CRIT-Partikeln, wohin man schauen muss. */
   public static void onParticle(ClientboundLevelParticlesPacket packet) {
      if (CHESTS.isEmpty() || !MiningConfig.D.chestFinder) {
         return;
      }
      Pkt p = Pkt.of(packet);
      if (p.type().getType() != ParticleTypes.CRIT) {
         return;
      }
      Vec3 at = new Vec3(p.x(), p.y(), p.z());
      for (BlockPos b : CHESTS.keySet()) {
         if (new AABB(b).inflate(0.3).contains(at)) {
            aim = at;
            aimAt = System.currentTimeMillis();
         }
      }
   }

   static String debug() {
      return "marks " + marks.size() + ", corpses " + CORPSES.size() + ", chests " + CHESTS.size() + ", carpets " + carpets.size() + ", island " + island;
   }
}
