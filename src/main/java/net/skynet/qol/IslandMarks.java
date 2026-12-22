package net.skynet.qol;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Fx;
import net.skynet.common.Marks;
import net.skynet.common.Theme;
import net.skynet.common.World;
import net.skynet.compat.Pkt;

/** Versteckte Mobs, Pflanzen und Rätsel auf Galatea, im Torrhus Canyon, im End und auf den Farming Islands. */
public final class IslandMarks {
   private static final Pattern PELT = Pattern.compile("\\b(Trackable|Untrackable|Undetected|Endangered|Elusive) (Cow|Pig|Sheep|Rabbit|Chicken|Horse)\\b");
   private static final Map<String, Integer> PELT_COLOR = Map.of("Trackable", 0xFFFFFF, "Untrackable", 0x55FF55, "Undetected", 0x5555FF, "Endangered", 0xAA00AA, "Elusive", 0xFFAA00);
   /** Hinweis des Treasure Hunters → x, y, z */
   private static final String[][] CLUES = {{"small cave in the gorge", "258 70 -492"}, {"near a red sand rock", "357 82 -319"}, {"collects animals to experiment on", "259 184 -564"}, {"small house in the gorge", "297 87 -562"},
      {"best sheep in the world", "392 85 -372"}, {"odd looking mushroom on one of the ledges", "305 73 -557"}, {"small ruins out in the desert", "320 102 -471"}, {"dirt was kicked up by the water pool", "234 56 -410"},
      {"old stone structures in the Mushroom Gorge", "223 54 -503"}, {"where blue meets the ceiling and floor", "205 42 -527"}, {"haystack with a crop greener", "334 82 -389"}, {"single piece of tall grass", "283 76 -363"},
      {"cow skull near the village", "141 77 -397"}, {"melon patch inside a tunnel", "257 100 -569"}, {"near a farmer's cart", "155 90 -591"}, {"stone pillar made only of cobblestone", "122 66 -409"},
      {"smallest stone pillar in the oasis", "94 65 -455"}, {"mossy stone pillar in the oasis", "179 93 -537"}, {"weird looking mushroom", "182 44 -451"}, {"red sand near the bridge over the gorge", "306 105 -489"},
      {"near the well in the village", "170 77 -375"}, {"down near the lower oasis", "142 69 -448"}, {"cobblestone stepping stones", "188 77 -459"}};
   private static final String[][] FOODS = {{"from a cow", "Steak"}, {"meat from a fowl", "Cooked Chicken"}, {"red on the inside, green on the outside", "Melon Slice"}, {"a cooked potato", "Baked Potato"},
      {"a stew", "Rabbit Stew"}, {"a grilled meat", "Cooked Porkchop"}, {"red and crunchy", "Apple"}, {"made of wheat", "Bread"}};
   /** Torrhus-Tempel: Knopf je Farbe */
   private static final Map<DyeColor, BlockPos> BUTTONS = new EnumMap<>(DyeColor.class);
   private static final BlockPos[][] STATUES = {{new BlockPos(-618, 46, 248), new BlockPos(-616, 46, 248)}, {new BlockPos(-607, 46, 249), new BlockPos(-607, 46, 247)},
      {new BlockPos(-606, 46, 240), new BlockPos(-608, 46, 240)}, {new BlockPos(-617, 46, 241), new BlockPos(-617, 46, 239)}};
   private static final BlockPos GLASS = new BlockPos(-612, 42, 227);
   private static final BlockPos WHEEL = new BlockPos(-612, 47, 233);
   private static final Direction[] AROUND = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

   static {
      Object[] b = {DyeColor.BROWN, -611, 49, DyeColor.RED, -612, 49, DyeColor.ORANGE, -613, 49, DyeColor.YELLOW, -614, 48, DyeColor.LIME, -614, 47, DyeColor.GREEN, -614, 46,
         DyeColor.CYAN, -613, 45, DyeColor.LIGHT_BLUE, -612, 45, DyeColor.BLUE, -611, 45, DyeColor.PURPLE, -610, 46, DyeColor.MAGENTA, -610, 47, DyeColor.PINK, -610, 48};
      for (int i = 0; i < b.length; i += 3) {
         BUTTONS.put((DyeColor)b[i], new BlockPos((int)b[i + 1], (int)b[i + 2], 232));
      }
   }

   private static String island = "";
   private static Object level;
   private static int ticks;
   private static int step;
   /** Chunk → gefundene Pflanzen */
   private static final Map<Long, Map<BlockPos, Integer>> PLANTS = new HashMap<>();
   private static final Map<Entity, Object[]> MOBS = new HashMap<>();
   private static final Map<Vec3, Long> BUGS = new HashMap<>();
   private static final Map<BlockPos, Node> NODES = new HashMap<>();
   private static List<DyeColor> colors = List.of();
   private static BlockPos treasure;

   private static final class Node {
      final int[][] seen = new int[6][2];
      long at;
      long confirmed;
   }

   private IslandMarks() {
   }

   private static void clear() {
      PLANTS.clear();
      MOBS.clear();
      BUGS.clear();
      NODES.clear();
      colors = List.of();
      treasure = null;
   }

   static void onChat(String l) {
      if (!QolConfig.D.barnHelper) {
         return;
      }
      if (l.startsWith("[NPC] Treasure Hunter:")) {
         BlockPos p = clue(l);
         if (p != null) {
            treasure = p;
            Fx.msg("§6[SkyNet]", "§7Treasure at §e" + p.getX() + " " + p.getY() + " " + p.getZ());
         }
      } else if (l.startsWith("[NPC] Hungry Hiker:")) {
         String f = food(l);
         if (f != null) {
            Fx.msg("§6[SkyNet]", "§7The Hungry Hiker wants §e" + f);
         }
      }
   }

   static BlockPos clue(String l) {
      for (String[] c : CLUES) {
         if (l.contains(c[0])) {
            String[] n = c[1].split(" ");
            return new BlockPos(Integer.parseInt(n[0]), Integer.parseInt(n[1]), Integer.parseInt(n[2]));
         }
      }
      return null;
   }

   static String food(String l) {
      String s = l.toLowerCase(java.util.Locale.ROOT);
      for (String[] f : FOODS) {
         if (Pattern.compile("\\b" + Pattern.quote(f[0]) + "\\b").matcher(s).find()) {
            return f[1];
         }
      }
      return null;
   }

   static void tick(Minecraft mc) {
      if (mc.level == null || mc.player == null) {
         return;
      }
      if (level != mc.level) {
         level = mc.level;
         clear();
         island = "";
      }
      if (ticks++ % 20 == 0) {
         island = World.island();
      }
      QolConfig.Data d = QolConfig.D;
      boolean gal = island.equals("Galatea"), tor = island.startsWith("Torrhus");
      boolean end = island.equals("The End") && d.enderNodes, barn = island.equals("The Farming Islands") && d.barnHelper;
      if (!gal && !tor && !end && !barn) {
         return;
      }
      if (d.hiddenPlants && (gal || tor)) {
         scan(mc, gal);
      }
      if (ticks % 10 == 1) {
         mobs(mc, gal && d.hiddenMobs, tor && d.hiddenMobs, barn);
      }
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         if (d.hiddenPlants) {
            for (Map<BlockPos, Integer> m : PLANTS.values()) {
               for (Map.Entry<BlockPos, Integer> e : m.entrySet()) {
                  if (e.getKey().closerThan(mc.player.blockPosition(), 64)) {
                     Marks.block(e.getKey(), e.getValue(), true);
                  }
               }
            }
         }
         for (Map.Entry<Entity, Object[]> e : MOBS.entrySet()) {
            if (e.getKey().isAlive()) {
               int col = (int)e.getValue()[1];
               Marks.box(e.getKey().getBoundingBox(), col, 3.0F, true);
               Marks.text(mc, e.getKey().position().add(0, e.getKey().getBbHeight() + 0.6, 0), (String)e.getValue()[0], col, 0.8F);
            }
         }
         long now = System.currentTimeMillis();
         BUGS.values().removeIf(t -> now - t > 500L);
         BUGS.keySet().forEach(v -> Marks.box(AABB.ofSize(v, 1, 1, 1), 0xFF60FF, 2.5F, true));
         if (end) {
            nodes(mc, now);
         }
         if (treasure != null && barn) {
            Marks.block(treasure, 0xFFD23F, true);
            Marks.label(mc, Vec3.atCenterOf(treasure).add(0, 1.2, 0), "Treasure", 0xFFD23F);
            if (mc.player.distanceToSqr(Vec3.atCenterOf(treasure)) < 9) {
               treasure = null;
            }
         }
         if (d.templePuzzles && gal && mc.player.distanceToSqr(-636, 62, 80) < 900) {
            terracotta(mc);
         }
         if (d.templePuzzles && tor && mc.player.distanceToSqr(-612, 46, 238) < 1600) {
            desert(mc);
         }
      } catch (Throwable ignored) {
      }
   }

   /** Ein Teil der Chunks je Tick; leere Abschnitte erkennt das Spiel an der Blockliste, das ist billig. */
   private static void scan(Minecraft mc, boolean gal) {
      int r = 4, side = r * 2 + 1;
      Predicate<BlockState> want = gal ? s -> s.is(Blocks.FLOWERING_AZALEA) || s.is(Blocks.SEA_PICKLE) && s.getValue(SeaPickleBlock.PICKLES) >= QolConfig.D.seaLumiesMin
         : s -> s.is(Blocks.CRIMSON_FUNGUS) || s.is(Blocks.BEE_NEST) && s.getValue(BeehiveBlock.HONEY_LEVEL) == 5;
      int px = mc.player.chunkPosition().x(), pz = mc.player.chunkPosition().z();
      for (int n = 0; n < 3; n++) {
         int k = step++ % (side * side);
         int cx = px - r + k % side, cz = pz - r + k / side;
         Map<BlockPos, Integer> found = new HashMap<>();
         mc.level.getChunk(cx, cz).findBlocks(want, (p, s) -> {
            if (!s.is(Blocks.BEE_NEST) || !mc.level.getBlockState(p.above()).is(Blocks.BIRCH_FENCE)) {
               found.put(p.immutable(), s.is(Blocks.FLOWERING_AZALEA) ? 0xFF50D0 : s.is(Blocks.SEA_PICKLE) ? 0x30E0E0 : s.is(Blocks.CRIMSON_FUNGUS) ? 0xC050FF : 0x60A0FF);
            }
         });
         long key = (long)cx << 32 | cz & 0xFFFFFFFFL;
         if (found.isEmpty()) {
            PLANTS.remove(key);
         } else {
            PLANTS.put(key, found);
         }
      }
      if (step % 500 < 3) {
         PLANTS.keySet().removeIf(k -> Math.abs((int)(k >> 32) - px) > r + 1 || Math.abs((int)(long)k - pz) > r + 1);
      }
   }

   private static void mobs(Minecraft mc, boolean gal, boolean tor, boolean barn) {
      MOBS.clear();
      for (Entity e : mc.level.entitiesForRendering()) {
         if (gal) {
            if (e instanceof Shulker s && s.getColor() == DyeColor.GREEN) {
               MOBS.put(e, new Object[]{"Hideonleaf", 0x50FF70});
            } else if (e instanceof Turtle) {
               MOBS.put(e, new Object[]{"Shellwise", 0x40E0A0});
            } else if (e instanceof Axolotl) {
               MOBS.put(e, new Object[]{"Coralot", 0xFF80C0});
            }
         } else if (tor) {
            if (e instanceof Shulker s && (s.getColor() == DyeColor.YELLOW || s.getColor() == DyeColor.ORANGE || s.getColor() == DyeColor.BROWN)) {
               MOBS.put(e, new Object[]{"Hideonsun", 0xFFD23F});
            } else if (e instanceof Parrot p && p.getVariant() == Parrot.Variant.BLUE) {
               MOBS.put(e, new Object[]{"Blue Jay", 0x60A0FF});
            }
         } else if (barn && e instanceof ArmorStand) {
            Matcher m = PELT.matcher(Theme.strip(e.getName().getString()));
            if (m.find()) {
               Entity body = null;
               for (Entity o : mc.level.getEntities(e, e.getBoundingBox().inflate(0.6, 2.5, 0.6))) {
                  if (o instanceof LivingEntity && !(o instanceof ArmorStand) && o != mc.player) {
                     body = o;
                  }
               }
               MOBS.put(body == null ? e : body, new Object[]{m.group(), PELT_COLOR.get(m.group(1))});
            }
         }
      }
   }

   public static void onParticle(ClientboundLevelParticlesPacket packet) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null || mc.player == null) {
         return;
      }
      boolean gal = island.equals("Galatea") && QolConfig.D.hiddenMobs, end = island.equals("The End") && QolConfig.D.enderNodes;
      if (!gal && !end) {
         return;
      }
      Pkt p = Pkt.of(packet);
      Vec3 at = new Vec3(p.x(), p.y(), p.z());
      Object t = p.type().getType();
      if (gal && t == ParticleTypes.CRIT) {
         if (mc.level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, 1, 1, 1)).isEmpty() && !pet(mc, at)) {
            BUGS.keySet().removeIf(v -> v.distanceToSqr(at) <= 9);
            BUGS.put(at, System.currentTimeMillis());
         }
      } else if (end && (t == ParticleTypes.PORTAL || t == ParticleTypes.WITCH)) {
         Object[] f = face(at);
         if (f != null) {
            Node n = NODES.computeIfAbsent((BlockPos)f[0], k -> new Node());
            n.at = System.currentTimeMillis();
            n.seen[((Direction)f[1]).ordinal()][t == ParticleTypes.PORTAL ? 0 : 1]++;
         }
      }
   }

   /** Haustiere funkeln auch: Armor Stand mit Namen und leerer Hand. */
   private static boolean pet(Minecraft mc, Vec3 at) {
      ArmorStand best = null;
      for (ArmorStand a : mc.level.getEntitiesOfClass(ArmorStand.class, AABB.ofSize(at, 10, 10, 10))) {
         if (best == null || a.distanceToSqr(at) < best.distanceToSqr(at)) {
            best = a;
         }
      }
      return best != null && !best.hasItemInSlot(EquipmentSlot.MAINHAND) && best.getCustomName() != null;
   }

   /** Ender Nodes funkeln einen Viertelblock vor jeder freien Seite: {Block, Seite} oder null. */
   static Object[] face(Vec3 p) {
      double[] v = {p.x, p.y, p.z};
      for (int a : new int[]{1, 0, 2}) {
         double m = v[a] - Math.floor(v[a]);
         boolean plus = Math.abs(m - 0.25) < 1.0E-4, minus = Math.abs(m - 0.75) < 1.0E-4;
         if (plus || minus) {
            double[] w = v.clone();
            w[a] += plus ? -1 : 1;
            Direction d = a == 1 ? plus ? Direction.UP : Direction.DOWN : a == 0 ? plus ? Direction.EAST : Direction.WEST : plus ? Direction.SOUTH : Direction.NORTH;
            return new Object[]{BlockPos.containing(w[0], w[1], w[2]), d};
         }
      }
      return null;
   }

   private static void nodes(Minecraft mc, long now) {
      NODES.values().removeIf(n -> now - n.at > 5000L && now - n.confirmed > 5000L);
      for (Map.Entry<BlockPos, Node> e : NODES.entrySet()) {
         Node n = e.getValue();
         if (now - n.confirmed > 2000L) {
            int free = 0;
            boolean ok = true;
            for (Direction d : Direction.values()) {
               if (mc.level.getBlockState(e.getKey().relative(d)).isAir()) {
                  free++;
                  ok &= n.seen[d.ordinal()][0] >= 5 && n.seen[d.ordinal()][1] >= 5;
               }
            }
            if (ok && free > 0) {
               n.confirmed = now;
               for (int[] s : n.seen) {
                  Arrays.fill(s, 0);
               }
            }
         }
         if (now - n.confirmed < 5000L) {
            Marks.block(e.getKey(), 0x40E0FF, true);
            Marks.label(mc, Vec3.atCenterOf(e.getKey()).add(0, 1.1, 0), "Ender Node", 0x40E0FF);
         }
      }
   }

   /** Galatea-Tempel: Drehungen je Bodenplatte, plus = im Uhrzeigersinn. */
   private static void terracotta(Minecraft mc) {
      int i = 0;
      for (int x = -633; x >= -640; x--) {
         for (int y = 66; y >= 65; y--, i++) {
            Direction w = facing(mc.level, new BlockPos(x, y, 85));
            BlockPos floor = new BlockPos(-633 - i / 2, 59, i % 2 == 0 ? 76 : 75);
            Direction f = facing(mc.level, floor);
            if (w != null && f != null) {
               int n = turns(f, want(w));
               if (n != 0) {
                  Marks.text(mc, Vec3.atCenterOf(floor).add(0, 0.9, 0), (n > 0 ? "+" : "") + n, 0x40C4FF, 1.0F);
               }
            }
         }
      }
   }

   private static Direction facing(Level l, BlockPos p) {
      BlockState s = l.getBlockState(p);
      return s.is(Blocks.GLAZED_TERRACOTTA.orange()) ? s.getValue(BlockStateProperties.HORIZONTAL_FACING) : null;
   }

   static Direction want(Direction wall) {
      return switch (wall) {
         case NORTH -> Direction.WEST;
         case EAST -> Direction.SOUTH;
         case SOUTH -> Direction.EAST;
         default -> Direction.NORTH;
      };
   }

   static int turns(Direction from, Direction to) {
      int n = 0;
      for (Direction d = from; d != to; d = d.getClockWise()) {
         n++;
      }
      return n == 3 ? -1 : n;
   }

   private static void desert(Minecraft mc) {
      if (ticks % 40 == 0 || colors.isEmpty()) {
         colors = glass(mc.level);
      }
      if (!mc.level.getBlockState(WHEEL).isAir()) {
         for (int i = 0; i < colors.size(); i++) {
            BlockPos b = BUTTONS.get(colors.get(i));
            if (b != null) {
               Marks.text(mc, Vec3.atCenterOf(b).add(0, 0, 0.5), "" + (i + 1), 0xFFFFFF, 1.6F);
            }
         }
      }
      for (BlockPos[] s : STATUES) {
         Vec3 a = Vec3.atCenterOf(s[0]), b = Vec3.atCenterOf(s[1]), dir = b.subtract(a).normalize(), side = new Vec3(-dir.z, 0, dir.x);
         Marks.line(a, b, 0xFFFFFF);
         Marks.line(b, b.subtract(dir.scale(0.6)).add(side.scale(0.4)), 0xFFFFFF);
         Marks.line(b, b.subtract(dir.scale(0.6)).subtract(side.scale(0.4)), 0xFFFFFF);
      }
   }

   /** Farben des Glasbodens, die seltenste zuerst. */
   static List<DyeColor> glass(Level l) {
      Map<DyeColor, Integer> n = new EnumMap<>(DyeColor.class);
      Set<BlockPos> seen = new HashSet<>(Set.of(GLASS));
      ArrayDeque<BlockPos> q = new ArrayDeque<>(seen);
      while (!q.isEmpty() && seen.size() < 4000) {
         BlockPos p = q.poll();
         String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(p).getBlock()).getPath();
         for (DyeColor c : BUTTONS.keySet()) {
            if (id.equals(c.getSerializedName() + "_stained_glass")) {
               n.merge(c, 1, Integer::sum);
            }
         }
         for (Direction d : AROUND) {
            BlockPos o = p.relative(d);
            if (l.getBlockState(o).getBlock() instanceof StainedGlassBlock && seen.add(o)) {
               q.add(o);
            }
         }
      }
      List<DyeColor> out = new ArrayList<>(n.keySet());
      out.sort(java.util.Comparator.comparing(n::get));
      return out;
   }

   public static String debug() {
      int n = PLANTS.values().stream().mapToInt(Map::size).sum();
      long now = System.currentTimeMillis();
      return "island " + island + ", plants " + n + ", mobs " + MOBS.size() + ", bugs " + BUGS.size() + ", nodes " + NODES.values().stream().filter(x -> now - x.confirmed < 5000L).count() + ", colors " + colors.size();
   }
}
