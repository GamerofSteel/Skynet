package net.skynet.dungeons;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class Nav {
   public static volatile List<double[]> route = new ArrayList<>();
   public static volatile boolean found = false;
   public static volatile boolean noPath = false;
   public static volatile int length = 0;
   private static Object lastTarget = null;
   private static long lastStart = Long.MIN_VALUE;
   private static long lastAt = 0L;
   private static final int MAX_NODES = 4000;
   private static final int MAX_RANGE = 48;
   private static final int[][] DIRS = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
   private static final int[][] DIAG = new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
   private static final Map<Long, Integer> CACHE = new HashMap<>();
   private static final int PASS = 1;
   private static final int SOLID = 2;
   private static final int CLIMB = 4;

   private Nav() {
   }

   static void reset() {
      route = new ArrayList<>();
      noPath = false;
      found = false;
      lastTarget = null;
   }

   public static void tick(Minecraft mc) {
      if (Config.D.secretNav && Dungeon.inDungeon && mc.level != null && mc.player != null) {
         Secrets.Secret t = Secrets.nearest();
         if (t == null) {
            reset();
         } else {
            BlockPos start = mc.player.blockPosition();
            Object key = t.data() != null
               ? t.data()
               : (t.ent() != null ? t.ent() : t.kind() + ":" + (int)Math.floor(t.x()) + "," + (int)Math.floor(t.y()) + "," + (int)Math.floor(t.z()));
            long now = System.currentTimeMillis();
            boolean moved = lastStart == Long.MIN_VALUE || BlockPos.of(lastStart).distManhattan(start) >= 2;
            if (!key.equals(lastTarget) || moved || now - lastAt >= 2000L) {
               lastTarget = key;
               lastStart = start.asLong();
               lastAt = now;
               search(mc, start, t);
            }
         }
      } else {
         reset();
      }
   }

   private static int info(Minecraft mc, int x, int y, int z) {
      long k = BlockPos.asLong(x, y, z);
      Integer v = CACHE.get(k);
      if (v != null) {
         return v;
      }

      BlockPos p = new BlockPos(x, y, z);
      BlockState st = mc.level.getBlockState(p);
      int f = 0;
      VoxelShape sh = st.getCollisionShape(mc.level, p);
      boolean empty = sh.isEmpty();
      double top = empty ? 0.0 : sh.max(Axis.Y);
      if (empty || top <= 0.2) {
         f |= 1;
      }

      if (!empty) {
         f |= 2;
      }

      if (st.is(BlockTags.CLIMBABLE)) {
         f |= 5;
      }

      String id = st.getBlock().getDescriptionId();
      if (id.contains("lava") || id.contains("fire")) {
         f &= -2;
      }

      CACHE.put(k, f);
      return f;
   }

   private static boolean pass(Minecraft mc, int x, int y, int z) {
      return (info(mc, x, y, z) & 1) != 0;
   }

   private static boolean stand(Minecraft mc, int x, int y, int z) {
      if (pass(mc, x, y, z) && pass(mc, x, y + 1, z)) {
         int below = info(mc, x, y - 1, z);
         int here = info(mc, x, y, z);
         return (below & 2) != 0 && (below & 1) == 0 || (here & 4) != 0 || (below & 4) != 0;
      } else {
         return false;
      }
   }

   private static void search(Minecraft mc, BlockPos start, Secrets.Secret t) {
      CACHE.clear();
      int sx = start.getX();
      int sy = start.getY();
      int sz = start.getZ();
      if (!stand(mc, sx, sy, sz)) {
         boolean ok = false;

         for (int d = 1; d <= 4 && !ok; d++) {
            if (stand(mc, sx, sy - d, sz)) {
               sy -= d;
               ok = true;
            }
         }

         if (!ok && stand(mc, sx, sy + 1, sz)) {
            sy++;
            ok = true;
         }

         if (!ok) {
            fail();
            return;
         }
      }

      double tx = t.lx();
      double ty = t.ly();
      double tz = t.lz();
      int gx = (int)Math.floor(tx);
      int gy = (int)Math.floor(ty);
      int gz = (int)Math.floor(tz);
      boolean bat = t.kind() == Secrets.Kind.BAT && t.ent() != null;
      boolean item = t.kind() == Secrets.Kind.ITEM
         || t.kind() == Secrets.Kind.BAT
         || t.kind() == Secrets.Kind.ENTRANCE
         || t.kind() == Secrets.Kind.STONK
         || t.kind() == Secrets.Kind.AOTV
         || t.kind() == Secrets.Kind.PEARL;
      PriorityQueue<Nav.Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.f(), b.f()));
      Map<Long, Double> g = new HashMap<>();
      Map<Long, Long> parent = new HashMap<>();
      long s = BlockPos.asLong(sx, sy, sz);
      g.put(s, 0.0);
      open.add(new Nav.Node(h(sx, sy, sz, tx, ty, tz), s));
      long goal = Long.MIN_VALUE;
      int expanded = 0;

      while (!open.isEmpty() && expanded < 4000) {
         Nav.Node cur = open.poll();
         long k = cur.k();
         BlockPos p = BlockPos.of(k);
         int x = p.getX();
         int y = p.getY();
         int z = p.getZ();
         double gc = g.getOrDefault(k, Double.MAX_VALUE);
         if (!(cur.f() - h(x, y, z, tx, ty, tz) > gc + 1.0E-6)) {
            expanded++;
            if (reached(x, y, z, gx, gy, gz, bat, item)) {
               goal = k;
               break;
            }

            for (int[] d : DIRS) {
               int nx = x + d[0];
               int nz = z + d[1];
               if (Math.abs(nx - sx) <= 48 && Math.abs(nz - sz) <= 48 && Secrets.inRoom(nx + 0.5, nz + 0.5)) {
                  if (stand(mc, nx, y, nz)) {
                     relax(open, g, parent, k, nx, y, nz, gc + 1.0 + wall(mc, nx, y, nz), tx, ty, tz);
                  } else if (stand(mc, nx, y + 1, nz) && pass(mc, x, y + 2, z)) {
                     relax(open, g, parent, k, nx, y + 1, nz, gc + 1.6, tx, ty, tz);
                  } else if (pass(mc, nx, y, nz) && pass(mc, nx, y + 1, nz)) {
                     for (int dd = 1; dd <= 4; dd++) {
                        if (stand(mc, nx, y - dd, nz)) {
                           relax(open, g, parent, k, nx, y - dd, nz, gc + 1.0 + dd * 0.4, tx, ty, tz);
                           break;
                        }

                        if (!pass(mc, nx, y - dd, nz)) {
                           break;
                        }
                     }
                  }
               }
            }

            for (int[] d : DIAG) {
               int nx = x + d[0];
               int nz = z + d[1];
               if (stand(mc, nx, y, nz) && pass(mc, nx, y, z) && pass(mc, nx, y + 1, z) && pass(mc, x, y, nz) && pass(mc, x, y + 1, nz)) {
                  relax(open, g, parent, k, nx, y, nz, gc + 1.414 + wall(mc, nx, y, nz), tx, ty, tz);
               }
            }

            if ((info(mc, x, y, z) & 4) != 0 && stand(mc, x, y + 1, z)) {
               relax(open, g, parent, k, x, y + 1, z, gc + 1.2, tx, ty, tz);
            }

            if ((info(mc, x, y - 1, z) & 4) != 0 && stand(mc, x, y - 1, z)) {
               relax(open, g, parent, k, x, y - 1, z, gc + 1.0, tx, ty, tz);
            }
         }
      }

      if (goal == Long.MIN_VALUE) {
         fail();
      } else {
         List<double[]> out = new ArrayList<>();

         for (Long c = goal; c != null; c = parent.get(c)) {
            BlockPos p = BlockPos.of(c);
            out.add(0, new double[]{p.getX() + 0.5, p.getY() + 0.05, p.getZ() + 0.5});
         }

         out = smooth(mc, out);
         out.add(new double[]{tx, Math.min(ty, out.get(out.size() - 1)[1] + 1.2), tz});
         route = out;
         length = out.size();
         found = true;
         noPath = false;
      }
   }

   private static double wall(Minecraft mc, int x, int y, int z) {
      int n = 0;

      for (int[] d : DIRS) {
         if (!pass(mc, x + d[0], y, z + d[1]) || !pass(mc, x + d[0], y + 1, z + d[1])) {
            n++;
         }
      }

      return n * 0.15;
   }

   private static List<double[]> smooth(Minecraft mc, List<double[]> pts) {
      if (pts.size() < 3) {
         return pts;
      }

      List<double[]> out = new ArrayList<>();
      int i = 0;
      out.add(pts.get(0));

      while (i < pts.size() - 1) {
         int j = Math.min(pts.size() - 1, i + 12);

         while (j > i + 1 && !straight(mc, pts.get(i), pts.get(j))) {
            j--;
         }

         out.add(pts.get(j));
         i = j;
      }

      return out;
   }

   private static boolean straight(Minecraft mc, double[] a, double[] b) {
      if (Math.abs(a[1] - b[1]) > 0.01) {
         return false;
      }

      int y = (int)Math.floor(a[1]);
      double len = Math.hypot(b[0] - a[0], b[2] - a[2]);
      int steps = (int)Math.ceil(len * 3.0);

      for (int k = 1; k < steps; k++) {
         double t = (double)k / steps;
         double x = a[0] + (b[0] - a[0]) * t;
         double z = a[2] + (b[2] - a[2]) * t;

         for (double ox = -0.3; ox <= 0.3; ox += 0.6) {
            for (double oz = -0.3; oz <= 0.3; oz += 0.6) {
               if (!stand(mc, (int)Math.floor(x + ox), y, (int)Math.floor(z + oz))) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   private static void fail() {
      route = new ArrayList<>();
      found = false;
      noPath = true;
      length = 0;
   }

   private static boolean reached(int x, int y, int z, int gx, int gy, int gz, boolean bat, boolean item) {
      int dx = Math.abs(x - gx);
      int dz = Math.abs(z - gz);
      int dy = gy - y;
      if (bat) {
         return dx <= 3 && dz <= 3 && dy >= -2 && dy <= 4;
      } else {
         return item ? dx <= 1 && dz <= 1 && dy >= -1 && dy <= 1 : dx <= 1 && dz <= 1 && dy >= -1 && dy <= 2 && (dx != 0 || dz != 0 || dy != 0);
      }
   }

   private static double h(int x, int y, int z, double tx, double ty, double tz) {
      double dx = x + 0.5 - tx;
      double dy = y - ty;
      double dz = z + 0.5 - tz;
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   private static void relax(
      PriorityQueue<Nav.Node> open, Map<Long, Double> g, Map<Long, Long> parent, long from, int x, int y, int z, double cost, double tx, double ty, double tz
   ) {
      long k = BlockPos.asLong(x, y, z);
      if (!(cost >= g.getOrDefault(k, Double.MAX_VALUE))) {
         g.put(k, cost);
         parent.put(k, from);
         open.add(new Nav.Node(cost + h(x, y, z, tx, ty, tz), k));
      }
   }

   private record Node(double f, long k) {
   }
}
