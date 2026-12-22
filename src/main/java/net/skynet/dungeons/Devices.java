package net.skynet.dungeons;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Marks;

/** F7/M7 Phase 3: Terminals, Geräte und Hebel als Wegpunkte, dazu Hilfen für die vier Geräte. */
public final class Devices {
   static final Pattern DONE = Pattern.compile("^(\\w{1,16}) (activated a terminal|completed a device|activated a lever)! \\((\\d)/(\\d)\\)$");
   /** Abschnitt, Art (0 Terminal, 1 Gerät, 2 Hebel), x, y, z */
   private static final int[][] SPOTS = {{0, 1, 110, 121, 91}, {0, 0, 111, 113, 73}, {0, 0, 111, 119, 79}, {0, 0, 89, 112, 92}, {0, 0, 89, 122, 101}, {0, 2, 106, 124, 113}, {0, 2, 94, 124, 113},
      {1, 1, 60, 132, 143}, {1, 0, 68, 109, 121}, {1, 0, 59, 120, 122}, {1, 0, 47, 109, 121}, {1, 0, 40, 124, 122}, {1, 0, 39, 108, 143}, {1, 2, 27, 124, 127}, {1, 2, 23, 132, 138},
      {2, 1, 0, 120, 77}, {2, 0, -3, 109, 112}, {2, 0, -3, 119, 93}, {2, 0, 19, 123, 93}, {2, 0, -3, 109, 77}, {2, 2, 14, 122, 55}, {2, 2, 2, 122, 55},
      {3, 1, 63, 127, 35}, {3, 0, 41, 109, 29}, {3, 0, 44, 121, 29}, {3, 0, 67, 109, 29}, {3, 0, 72, 115, 48}, {3, 2, 86, 128, 46}, {3, 2, 84, 121, 34}};
   private static final String[] KIND = {"Terminal", "Device", "Lever"};
   private static final int[] COLOR = {0x50FF70, 0xFFC040, 0x60C0FF};
   private static final BlockPos[] LEVERS = {new BlockPos(62, 136, 142), new BlockPos(58, 136, 142), new BlockPos(60, 135, 142), new BlockPos(60, 134, 142), new BlockPos(62, 133, 142), new BlockPos(58, 133, 142)};
   private static final BlockPos PLATE = new BlockPos(63, 127, 35);

   /** -1 = nicht in Phase 3 */
   static int section = -1;
   private static boolean gate;
   private static boolean full;
   private static final Set<Integer> GONE = new HashSet<>();
   private static Object level;
   /** Simon Says */
   static final List<BlockPos> SIMON = new ArrayList<>();
   private static final Set<BlockPos> LIT = new HashSet<>();
   static int pressed;
   private static boolean buttons;
   /** Schießstand */
   private static final Set<BlockPos> SHOT = new HashSet<>();
   private static BlockPos target;
   private static final int[] ARROWS = new int[25];
   private static int ticks;

   private Devices() {
   }

   static void reset() {
      section = -1;
      gate = false;
      full = false;
      GONE.clear();
      SIMON.clear();
      LIT.clear();
      pressed = 0;
      buttons = false;
      SHOT.clear();
      target = null;
      Arrays.fill(ARROWS, 0);
   }

   static void onChat(String l) {
      Gamble.onChat(l);
      if (l.startsWith("[BOSS] Storm: I should have known that I stood no chance")) {
         reset();
         section = 0;
      } else if (section < 0) {
         return;
      } else if (l.equals("The Core entrance is opening!")) {
         section = -1;
      } else if (l.equals("The gate has been destroyed!")) {
         gate = true;
         next();
      } else {
         Matcher m = DONE.matcher(l);
         if (m.matches()) {
            int kind = m.group(2).endsWith("terminal") ? 0 : m.group(2).endsWith("device") ? 1 : 2;
            Vec3 at = null;
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
               for (Player p : mc.level.players()) {
                  if (p.getGameProfile().name().equals(m.group(1))) {
                     at = p.position();
                  }
               }
            }
            done(kind, at);
            if (m.group(3).equals(m.group(4))) {
               full = true;
               next();
            }
         }
      }
   }

   private static void next() {
      if (full && gate) {
         section++;
         full = false;
         gate = false;
         GONE.clear();
         if (section > 3) {
            section = -1;
         }
      }
   }

   /** Der nächste offene Punkt dieser Art beim Spieler ist erledigt. */
   static void done(int kind, Vec3 at) {
      int best = -1;
      double d = 400; // weiter weg: Spieler ist schon woanders, lieber stehen lassen
      for (int i = 0; i < SPOTS.length && at != null; i++) {
         int[] s = SPOTS[i];
         double q = at.distanceToSqr(s[2] + 0.5, s[3] + 0.5, s[4] + 0.5);
         if (s[0] == section && s[1] == kind && !GONE.contains(i) && q < d) {
            d = q;
            best = i;
         }
      }
      if (best >= 0) {
         GONE.add(best);
      }
   }

   static int open() {
      int n = 0;
      for (int i = 0; i < SPOTS.length; i++) {
         n += SPOTS[i][0] == section && !GONE.contains(i) ? 1 : 0;
      }
      return n;
   }

   static void tick(Minecraft mc) {
      if (mc.level != level) {
         level = mc.level;
         reset();
      }
      if (mc.level == null || mc.player == null || !Dungeon.inDungeon || !Dungeon.floor.endsWith("7")) {
         return;
      }
      ticks++;
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         if (Config.D.terminalWaypoints && section >= 0) {
            for (int i = 0; i < SPOTS.length; i++) {
               int[] s = SPOTS[i];
               if (s[0] == section && !GONE.contains(i)) {
                  BlockPos p = new BlockPos(s[2], s[3], s[4]);
                  Marks.block(p, COLOR[s[1]], true);
                  Marks.label(mc, Vec3.atCenterOf(p).add(0, 1.1, 0), KIND[s[1]], COLOR[s[1]]);
               }
            }
         }
         if (Config.D.deviceSolver) {
            simon(mc);
            lights(mc);
            arrows(mc);
            targets(mc);
         }
      } catch (Throwable ignored) {
      }
   }

   private static boolean near(Minecraft mc, double x, double y, double z, double r) {
      return mc.player.distanceToSqr(x, y, z) < r * r;
   }

   /** Laternen leuchten nacheinander auf, danach die Knöpfe in derselben Reihenfolge. */
   private static void simon(Minecraft mc) {
      if (!near(mc, 110, 121, 93.5, 25)) {
         return;
      }
      boolean any = false;
      for (int y = 120; y <= 123; y++) {
         for (int z = 92; z <= 95; z++) {
            BlockPos p = new BlockPos(111, y, z);
            any |= mc.level.getBlockState(p.west()).is(Blocks.STONE_BUTTON);
            if (mc.level.getBlockState(p).is(Blocks.SEA_LANTERN)) {
               if (LIT.add(p) && !SIMON.contains(p.west())) {
                  SIMON.add(p.west());
               }
            } else {
               LIT.remove(p);
            }
         }
      }
      if (buttons && !any) { // Knöpfe weg = neue Reihenfolge
         SIMON.clear();
         SIMON.addAll(LIT.stream().map(BlockPos::west).toList());
         pressed = 0;
      }
      buttons = any;
      if (any) {
         for (int i = pressed; i < SIMON.size() && i < pressed + 3; i++) {
            Marks.block(SIMON.get(i), i == pressed ? 0x50FF70 : i == pressed + 1 ? 0xFFE040 : 0xFF6040, true);
         }
      }
   }

   /** Aus dem UseBlockCallback. */
   static void onUse(BlockPos p) {
      if (pressed < SIMON.size() && SIMON.get(pressed).equals(p)) {
         pressed++;
      }
   }

   private static void lights(Minecraft mc) {
      if (near(mc, 60, 133, 142, 20)) {
         for (BlockPos p : LEVERS) {
            BlockState s = mc.level.getBlockState(p);
            if (s.is(Blocks.LEVER) && !s.getValue(BlockStateProperties.POWERED)) {
               Marks.block(p, 0xFF4040, true);
            }
         }
      }
   }

   private static void arrows(Minecraft mc) {
      if (!near(mc, 0, 120, 77, 10)) {
         return;
      }
      List<ItemFrame> frames = new ArrayList<>();
      char[] grid = new char[25];
      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof ItemFrame f) {
            BlockPos p = f.blockPosition();
            if (p.getX() >= -3 && p.getX() <= -2 && p.getY() >= 120 && p.getY() <= 124 && p.getZ() >= 75 && p.getZ() <= 79) {
               ItemStack s = f.getItem();
               char k = s.is(Items.ARROW) ? 'a' : s.is(Items.WOOL.lime()) ? 's' : s.is(Items.WOOL.red()) ? 'e' : 0;
               if (k != 0) {
                  grid[index(p)] = k;
                  frames.add(f);
               }
            }
         }
      }
      if (ticks % 10 == 0 || ARROWS[0] == 0) {
         System.arraycopy(solve(grid), 0, ARROWS, 0, 25);
      }
      for (ItemFrame f : frames) {
         int want = ARROWS[index(f.blockPosition())];
         int n = want <= 0 ? 0 : (want + 8 - f.getRotation()) % 8;
         if (n > 0) {
            Marks.text(mc, f.position().add(0.3, -0.1, 0), "" + n, n < 3 ? 0x50FF70 : n < 6 ? 0xFFE040 : 0xFF6040, 1.6F);
         }
      }
   }

   private static int index(BlockPos p) {
      return (124 - p.getY()) * 5 + 79 - p.getZ();
   }

   /** 5x5: a = Pfeil, s = Start, e = Ziel. Ergebnis: Drehung 1 rechts, 3 runter, 5 links, 7 hoch; -1 = nichts. */
   static int[] solve(char[] g) {
      int[] out = new int[25];
      Arrays.fill(out, -1);
      ArrayDeque<Integer> q = new ArrayDeque<>();
      for (int i = 0; i < 25; i++) {
         if (g[i] == 'e') {
            q.add(i);
         }
      }
      while (!q.isEmpty()) {
         int i = q.poll();
         // Nachbar und die Drehung, mit der er auf i zeigt
         int[][] n = {{i % 5 > 0 ? i - 1 : -1, 1}, {i - 5, 3}, {i % 5 < 4 ? i + 1 : -1, 5}, {i + 5, 7}};
         for (int[] k : n) {
            if (k[0] >= 0 && k[0] < 25 && g[k[0]] == 'a' && out[k[0]] < 0) {
               out[k[0]] = k[1];
               q.add(k[0]);
            }
         }
      }
      return out;
   }

   private static void targets(Minecraft mc) {
      if (!near(mc, 64, 127, 40, 25)) {
         return;
      }
      BlockState plate = mc.level.getBlockState(PLATE);
      if (!plate.is(Blocks.LIGHT_WEIGHTED_PRESSURE_PLATE) || plate.getValue(BlockStateProperties.POWER) < 1) {
         SHOT.clear();
         target = null;
         return;
      }
      for (int x = 64; x <= 68; x += 2) {
         for (int y = 126; y <= 130; y += 2) {
            BlockPos p = new BlockPos(x, y, 50);
            if (mc.level.getBlockState(p).is(Blocks.EMERALD_BLOCK)) {
               if (target != null && !target.equals(p)) {
                  SHOT.add(target);
               }
               target = p;
               SHOT.remove(p);
            } else if (p.equals(target)) {
               SHOT.add(p);
               target = null;
            }
         }
      }
      SHOT.forEach(p -> Marks.block(p, 0xFF4040, false));
      if (target != null) {
         Marks.block(target, 0x50FF70, true);
      }
   }

   static String debug() {
      return "section " + section + ", open " + open() + ", simon " + SIMON.size() + "/" + pressed + ", shot " + SHOT.size() + ", arrow " + ARROWS[0];
   }
}
