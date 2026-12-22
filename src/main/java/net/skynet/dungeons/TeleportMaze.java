package net.skynet.dungeons;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Marks;

/**
 * Teleport Maze: nach jedem Sprung schaut man in Richtung des richtigen Pads. Jeder Sprung gibt so eine Linie, das Ziel liegt
 * auf allen. Position und Blick kommen direkt aus dem Paket ({@link #moved}), gezeichnet wird in der Welt (Gizmos), nichts im HUD.
 */
public final class TeleportMaze {
   record Pad(BlockPos pos, int cell, boolean gate) {
   }

   /** Ein Sprung: Ankunft und Blickrichtung; look = false, wenn der Server den Blick nicht gesetzt hat */
   record Jump(double x, double z, double fx, double fz) {
   }

   /** Pads im Raum (x, z; Höhe 69): je Zelle vier, dazu Eingang und Ausgang auf x = 15 */
   private static final int[][] PADS = {
      {15, 12}, {15, 14},
      {4, 6}, {10, 6}, {4, 12}, {10, 12}, {20, 6}, {26, 6}, {20, 12}, {26, 12},
      {4, 14}, {10, 14}, {4, 20}, {10, 20}, {20, 14}, {26, 14}, {20, 20}, {26, 20},
      {4, 22}, {10, 22}, {4, 28}, {10, 28}, {12, 22}, {18, 22}, {12, 28}, {18, 28}, {20, 22}, {26, 22}, {20, 28}, {26, 28}
   };
   private static final int GREEN = 0x3DFF7A, YELLOW = 0xFFD23D, RED = 0xE0405A, BLUE = 0x4FB8FF;
   /** so weit darf das Pad neben der Blicklinie liegen (Blöcke) */
   private static final double OFF = 1.5;

   private static List<Pad> pads = List.of();
   private static boolean exact = false;
   private static long scanAt = 0L;
   private static final List<Jump> JUMPS = new ArrayList<>();
   private static final Set<Pad> USED = new HashSet<>();
   /** gelernte Wege: Pad → Pad, bei dem man ankommt */
   private static final Map<Pad, Pad> LINKS = new HashMap<>();
   private static List<Pad> best = List.of();
   private static Pad via = null;
   private static double fromX, fromZ;
   private static String last = "none";

   private TeleportMaze() {
   }

   static void reset() {
      pads = List.of();
      exact = false;
      JUMPS.clear();
      USED.clear();
      LINKS.clear();
      best = List.of();
      via = null;
      last = "none";
   }

   private static boolean here() {
      return Config.D.puzzles && Dungeon.inDungeon && "Teleport Maze".equals(Puzzles.active);
   }

   static int cell(int x, int z) {
      return (x - 4) / 8 * 3 + (z - 6) / 8;
   }

   // ---------- Pads ----------

   private static void find(Minecraft mc) {
      RoomMatcher.Match m = RoomMatcher.matched("teleport-pad-room");
      if (m != null && !exact) {
         List<Pad> l = new ArrayList<>();
         for (int[] p : PADS) {
            l.add(new Pad(RoomMatcher.world(m, p[0], 69, p[1]), cell(p[0], p[1]), p[0] == 15));
         }
         if (USED.isEmpty()) {
            pads = List.copyOf(l);
            exact = true;
         } else { // schon gesprungen, bevor der Raum erkannt war: Gemerktes umhängen
            pads = List.copyOf(l);
            exact = true;
            Set<Pad> u = new HashSet<>();
            USED.forEach(o -> u.add(nearest(o.pos.getX() + 0.5, o.pos.getZ() + 0.5, 3.0)));
            u.remove(null);
            USED.clear();
            USED.addAll(u);
            LINKS.clear();
            solve();
         }
      }
      long now = System.currentTimeMillis();
      if (exact || pads.size() >= PADS.length || now - scanAt < 1000L) {
         return;
      }
      // Raum (noch) nicht erkannt: nur sein 31×31-Feld absuchen, und nur, bis alle Pads da sind
      scanAt = now;
      BlockPos c = mc.player.blockPosition();
      int x0 = Math.floorDiv(c.getX() + 200, 32) * 32 - 200, z0 = Math.floorDiv(c.getZ() + 200, 32) * 32 - 200;
      List<Pad> l = new ArrayList<>(pads);
      BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
      for (int x = x0; x < x0 + 31; x++) {
         for (int z = z0; z < z0 + 31; z++) {
            for (int y = c.getY() - 2; y <= c.getY() + 1; y++) {
               if (mc.level.getBlockState(p.set(x, y, z)).getBlock() == Blocks.END_PORTAL_FRAME) {
                  BlockPos at = p.immutable();
                  if (l.stream().noneMatch(o -> o.pos.equals(at))) {
                     l.add(new Pad(at, -1, false));
                  }
               }
            }
         }
      }
      pads = List.copyOf(l);
   }

   private static Pad nearest(double x, double z, double max) {
      Pad b = null;
      double d = max * max;
      for (Pad p : pads) {
         double dx = p.pos.getX() + 0.5 - x, dz = p.pos.getZ() + 0.5 - z, q = dx * dx + dz * dz;
         if (q < d) {
            d = q;
            b = p;
         }
      }
      return b;
   }

   // ---------- Sprünge ----------

   /** Vor dem Paket: Stelle, an der man noch steht */
   public static void before(double x, double z) {
      fromX = x;
      fromZ = z;
   }

   /** Der Server hat den Spieler versetzt. look = das Paket setzt auch die Blickrichtung */
   public static void moved(double x, double z, float yaw, boolean look) {
      if (here()) {
         jump(fromX, fromZ, x, z, yaw, look);
      }
   }

   static void jump(double ax, double az, double x, double z, float yaw, boolean look) {
      Pad a = nearest(ax, az, 3.0), b = nearest(x, z, 3.0);
      last = String.format(java.util.Locale.ROOT, "%.1f %.1f -> %.1f %.1f yaw %.1f look %s pads %d%s", ax, az, x, z, yaw, look, pads.size(), exact ? " exact" : "");
      if (a == null || b == null || a.equals(b)) {
         return;
      }
      USED.add(a);
      USED.add(b);
      LINKS.put(a, b);
      if (look && !b.gate) {
         double r = Math.toRadians(yaw);
         JUMPS.add(new Jump(x, z, -Math.sin(r), Math.cos(r)));
      }
      solve();
   }

   /** Abstand des Pads von der Blicklinie, unendlich wenn es dahinter liegt */
   static double off(Jump j, BlockPos p) {
      double dx = p.getX() + 0.5 - j.x, dz = p.getZ() + 0.5 - j.z;
      return dx * j.fx + dz * j.fz < 1.0 ? Double.POSITIVE_INFINITY : Math.abs(dx * j.fz - dz * j.fx);
   }

   private static void solve() {
      List<Pad> open = new ArrayList<>();
      for (Pad p : pads) {
         if (!p.gate && !USED.contains(p)) {
            open.add(p);
         }
      }
      int most = 0;
      Map<Pad, Integer> hits = new HashMap<>();
      for (Pad p : open) {
         int n = 0;
         for (Jump j : JUMPS) {
            n += off(j, p.pos) <= OFF ? 1 : 0;
         }
         hits.put(p, n);
         most = Math.max(most, n);
      }
      List<Pad> l = new ArrayList<>();
      // ein einzelner Sprung darf danebenliegen, sonst trägt die Richtung nicht
      if (most > 0 && most >= JUMPS.size() - 1) {
         for (Pad p : open) {
            if (hits.get(p) == most) {
               l.add(p);
            }
         }
      } else if (open.size() <= 3 && pads.size() >= PADS.length) {
         l = open; // Rest durch Ausschluss
      }
      best = List.copyOf(l);
      via = null;
   }

   static List<Pad> answer() {
      return best;
   }

   /** Pad in dieser Zelle, das über bekannte Wege zur Zelle des Ziels führt; null = Ziel ist hier oder Weg unbekannt */
   static Pad way(int cell, Pad goal) {
      if (cell < 0 || goal.cell < 0 || cell == goal.cell) {
         return null;
      }
      Map<Integer, Pad> first = new HashMap<>();
      ArrayDeque<Integer> q = new ArrayDeque<>();
      q.add(cell);
      first.put(cell, null);
      while (!q.isEmpty()) {
         int c = q.poll();
         for (Map.Entry<Pad, Pad> e : LINKS.entrySet()) {
            int to = e.getValue().cell;
            if (e.getKey().cell == c && !first.containsKey(to)) {
               Pad f = c == cell ? e.getKey() : first.get(c);
               if (to == goal.cell) {
                  return f;
               }
               first.put(to, f);
               q.add(to);
            }
         }
      }
      return null;
   }

   // ---------- Anzeige ----------

   private static AABB top(BlockPos p, double grow, double h) {
      return new AABB(p.getX() - grow, p.getY() + 0.82, p.getZ() - grow, p.getX() + 1 + grow, p.getY() + 0.82 + h, p.getZ() + 1 + grow);
   }

   private static void plate(BlockPos p, int color, int fill, double h, boolean through) {
      var g = Gizmos.cuboid(top(p, 0.0, h), GizmoStyle.strokeAndFill(0xFF000000 | color, 2.5F, fill << 24 | color));
      if (through) {
         g.setAlwaysOnTop();
      }
   }

   private static void column(BlockPos p, int color, double h) {
      Vec3 a = new Vec3(p.getX() + 0.5, p.getY() + 0.9, p.getZ() + 0.5);
      Marks.line(a, a.add(0.0, h, 0.0), color);
   }

   /** Jeden Tick; Gizmos bleiben bis zum nächsten Tick stehen, pro Frame kostet das nichts */
   static void tick(Minecraft mc) {
      if (!here() || mc.level == null || mc.player == null) {
         return;
      }
      find(mc);
      if (USED.isEmpty() && best.isEmpty()) {
         return;
      }
      Vec3 me = mc.player.position();
      List<Pad> l = best;
      Pad goal = l.size() == 1 ? l.get(0) : null;
      Pad near = nearest(me.x, me.z, 6.5);
      via = goal == null || near == null ? null : way(near.cell, goal);
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         for (Pad p : USED) { // nur in der eigenen Zelle, der Rest ist ohnehin hinter Wänden
            if (!p.equals(via) && p.pos.distToCenterSqr(me) < 121.0) {
               plate(p.pos, RED, 0x60, 0.03, false);
            }
         }
         if (goal != null) {
            plate(goal.pos, GREEN, 0x70, 0.12, true);
            column(goal.pos, GREEN, 9.0);
            Marks.label(mc, Vec3.atCenterOf(goal.pos).add(0.0, 1.6, 0.0), Theme.tr("✔ Dieses Pad", "✔ This pad"), GREEN);
         } else {
            for (Pad p : l) {
               plate(p.pos, YELLOW, 0x48, 0.08, true);
               if (l.size() <= 4) {
                  Marks.text(mc, Vec3.atCenterOf(p.pos).add(0.0, 1.4, 0.0), "?", YELLOW, 1.2F);
               }
            }
         }
         if (via != null) {
            plate(via.pos, BLUE, 0x60, 0.1, true);
            Marks.text(mc, Vec3.atCenterOf(via.pos).add(0.0, 1.4, 0.0), Theme.tr("Zum Ziel", "Way there"), BLUE, 0.9F);
         }
      } catch (Throwable ignored) {
      }
   }

   public static String debug() {
      return "maze used " + USED.size() + ", lines " + JUMPS.size() + ", left " + best.size() + ", " + last;
   }
}
