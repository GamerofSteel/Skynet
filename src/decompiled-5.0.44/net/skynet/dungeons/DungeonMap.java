package net.skynet.dungeons;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

public final class DungeonMap {
   public static final int N = 6;
   private static final int[][] cell = new int[6][6];
   private static final DungeonMap.Link[][] linkX = new DungeonMap.Link[6][6];
   private static final DungeonMap.Link[][] linkZ = new DungeonMap.Link[6][6];
   private static final DungeonMap.DoorType[][] doorX = new DungeonMap.DoorType[6][6];
   private static final DungeonMap.DoorType[][] doorZ = new DungeonMap.DoorType[6][6];
   private static final boolean[][] openX = new boolean[6][6];
   private static final boolean[][] openZ = new boolean[6][6];
   public static final DungeonMap.RoomType[][] TYPE = new DungeonMap.RoomType[6][6];
   private static final int[][] group = new int[6][6];
   private static int groups = 0;
   private static int bloodGroup = -1;
   public static volatile boolean bloodKnown = false;
   public static volatile List<int[]> path = new ArrayList<>();
   public static volatile List<double[]> pathPoints = new ArrayList<>();
   public static volatile int witherDoorsOnPath = 0;
   public static volatile int scannedCells = 0;
   private static int mapGX = -1;
   private static int mapGZ = -1;
   private static int mapRS = 0;

   private DungeonMap() {
   }

   public static void reset() {
      for (int i = 0; i < 6; i++) {
         for (int j = 0; j < 6; j++) {
            cell[i][j] = 0;
            linkX[i][j] = linkZ[i][j] = DungeonMap.Link.UNKNOWN;
            doorX[i][j] = doorZ[i][j] = null;
            openX[i][j] = openZ[i][j] = false;
            TYPE[i][j] = DungeonMap.RoomType.UNKNOWN;
            group[i][j] = -1;
         }
      }

      groups = 0;
      bloodGroup = -1;
      bloodKnown = false;
      path = new ArrayList<>();
      pathPoints = new ArrayList<>();
      witherDoorsOnPath = 0;
      scannedCells = 0;
      mapGZ = -1;
      mapGX = -1;
      mapRS = 0;
   }

   public static boolean isRoom(int x, int z) {
      return Dungeon.inGrid(x, z) && cell[x][z] == 2;
   }

   public static DungeonMap.Link linkX(int x, int z) {
      return x >= 0 && x < 5 && z >= 0 && z < 6 ? linkX[x][z] : DungeonMap.Link.NONE;
   }

   public static DungeonMap.Link linkZ(int x, int z) {
      return x >= 0 && x < 6 && z >= 0 && z < 5 ? linkZ[x][z] : DungeonMap.Link.NONE;
   }

   public static DungeonMap.DoorType doorX(int x, int z) {
      return doorX[x][z];
   }

   public static DungeonMap.DoorType doorZ(int x, int z) {
      return doorZ[x][z];
   }

   public static boolean openX(int x, int z) {
      return openX[x][z];
   }

   public static boolean openZ(int x, int z) {
      return openZ[x][z];
   }

   public static int group(int x, int z) {
      return Dungeon.inGrid(x, z) ? group[x][z] : -1;
   }

   public static boolean isBlood(int x, int z) {
      return Dungeon.inGrid(x, z) && group[x][z] >= 0 && group[x][z] == bloodGroup;
   }

   public static int roomCount() {
      return groups;
   }

   public static List<int[]> roomCells(int x, int z) {
      List<int[]> l = new ArrayList<>();
      int g = group(x, z);
      if (g < 0) {
         if (Dungeon.inGrid(x, z)) {
            l.add(new int[]{x, z});
         }

         return l;
      } else {
         for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 6; j++) {
               if (group[i][j] == g) {
                  l.add(new int[]{i, j});
               }
            }
         }

         return l;
      }
   }

   public static void onBloodOpened() {
   }

   public static void tick(Minecraft mc) {
      if (Dungeon.inDungeon && mc.level != null && mc.player != null) {
         scan(mc);
         readMap(mc);
         buildGroups();
         findBlood();
         buildPath(mc);
      }
   }

   private static boolean loaded(Minecraft mc, int x, int z) {
      return mc.level.getChunkSource().getChunk(x >> 4, z >> 4, ChunkStatus.FULL, false) != null;
   }

   private static Block block(Minecraft mc, int x, int y, int z) {
      return mc.level.getBlockState(new BlockPos(x, y, z)).getBlock();
   }

   private static boolean air(Minecraft mc, int x, int y, int z) {
      return mc.level.getBlockState(new BlockPos(x, y, z)).isAir();
   }

   private static boolean columnAir(Minecraft mc, int x, int z) {
      for (int y = 140; y >= 12; y--) {
         if (!air(mc, x, y, z)) {
            return false;
         }
      }

      return true;
   }

   private static boolean isDoor(Minecraft mc, int x, int z) {
      boolean xp = air(mc, x + 4, 70, z);
      boolean xm = air(mc, x - 4, 70, z);
      boolean zp = air(mc, x, 70, z + 4);
      boolean zm = air(mc, x, 70, z - 4);
      return xp && xm && !zp && !zm || !xp && !xm && zp && zm;
   }

   private static DungeonMap.DoorType doorType(Minecraft mc, int x, int z) {
      Block b = block(mc, x, 69, z);
      if (b == Blocks.COAL_BLOCK) {
         return DungeonMap.DoorType.WITHER;
      } else {
         String id = BuiltInRegistries.BLOCK.getKey(b).getPath();
         if (id.equals("red_terracotta")) {
            return DungeonMap.DoorType.BLOOD;
         } else {
            return id.startsWith("infested") ? DungeonMap.DoorType.ENTRANCE : DungeonMap.DoorType.NORMAL;
         }
      }
   }

   private static void scan(Minecraft mc) {
      int seen = 0;

      for (int ci = 0; ci <= 10; ci++) {
         for (int cj = 0; cj <= 10; cj++) {
            int x = -185 + ci * 16;
            int z = -185 + cj * 16;
            boolean ei = (ci & 1) == 0;
            boolean ej = (cj & 1) == 0;
            if (ei && ej) {
               int a = ci / 2;
               int b = cj / 2;
               if (cell[a][b] != 0) {
                  seen++;
               } else if (loaded(mc, x, z)) {
                  cell[a][b] = columnAir(mc, x, z) ? 1 : 2;
                  seen++;
               }
            } else if (ei != ej) {
               boolean horiz = !ei;
               int a = ci / 2;
               int b = cj / 2;
               DungeonMap.Link[][] L = horiz ? linkX : linkZ;
               DungeonMap.DoorType[][] D = horiz ? doorX : doorZ;
               boolean[][] O = horiz ? openX : openZ;
               if (L[a][b] != DungeonMap.Link.NONE && L[a][b] != DungeonMap.Link.SAME && loaded(mc, x, z)) {
                  if (L[a][b] == DungeonMap.Link.DOOR) {
                     DungeonMap.DoorType t = doorType(mc, x, z);
                     if ((D[a][b] == DungeonMap.DoorType.WITHER || D[a][b] == DungeonMap.DoorType.BLOOD) && t == DungeonMap.DoorType.NORMAL) {
                        O[a][b] = true;
                     } else if (t != DungeonMap.DoorType.NORMAL) {
                        D[a][b] = t;
                     }
                  } else if (columnAir(mc, x, z)) {
                     L[a][b] = DungeonMap.Link.NONE;
                  } else if (isDoor(mc, x, z)) {
                     L[a][b] = DungeonMap.Link.DOOR;
                     D[a][b] = doorType(mc, x, z);
                  } else {
                     L[a][b] = DungeonMap.Link.SAME;
                  }
               }
            }
         }
      }

      scannedCells = seen;
   }

   private static void readMap(Minecraft mc) {
      try {
         ItemStack st = mc.player.getInventory().getItem(8);
         if (st.isEmpty() || !(st.getItem() instanceof MapItem)) {
            return;
         }

         MapItemSavedData data = MapItem.getSavedData(st, mc.level);
         if (data == null || data.colors == null) {
            return;
         }

         byte[] c = data.colors;
         if (mapRS == 0) {
            calibrate(c);
         }

         if (mapRS == 0) {
            return;
         }

         int ex = Dungeon.entranceX;
         int ez = Dungeon.entranceZ;
         int step = mapRS + 4;
         if (ex < 0) {
            ex = mapGX / step;
            ez = mapGZ / step;
         }

         for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 6; j++) {
               int px = mapGX + (i - ex) * step + 2;
               int pz = mapGZ + (j - ez) * step + 2;
               if (px >= 0 && pz >= 0 && px < 128 && pz < 128) {
                  DungeonMap.RoomType t = switch (c[px + pz * 128] & 0xFF) {
                     case 18 -> DungeonMap.RoomType.BLOOD;
                     case 30 -> DungeonMap.RoomType.ENTRANCE;
                     case 62 -> DungeonMap.RoomType.TRAP;
                     case 63 -> DungeonMap.RoomType.NORMAL;
                     case 66 -> DungeonMap.RoomType.PUZZLE;
                     case 74 -> DungeonMap.RoomType.MINIBOSS;
                     case 82 -> DungeonMap.RoomType.FAIRY;
                     case 85 -> DungeonMap.RoomType.UNOPENED;
                     default -> null;
                  };
                  if (t != null && (t != DungeonMap.RoomType.UNOPENED || TYPE[i][j] == DungeonMap.RoomType.UNKNOWN)) {
                     TYPE[i][j] = t;
                  }
               }
            }
         }
      } catch (Exception var12) {
      }
   }

   private static void calibrate(byte[] c) {
      for (int z = 0; z < 128; z++) {
         for (int x = 0; x < 128; x++) {
            if ((c[x + z * 128] & 255) == 30 && (x <= 0 || (c[x - 1 + z * 128] & 255) != 30) && (z <= 0 || (c[x + (z - 1) * 128] & 255) != 30)) {
               int run = 0;

               while (x + run < 128 && (c[x + run + z * 128] & 255) == 30) {
                  run++;
               }

               if (run >= 10 && run <= 24) {
                  mapGX = x;
                  mapGZ = z;
                  mapRS = run;
                  return;
               }
            }
         }
      }
   }

   private static void buildGroups() {
      for (int i = 0; i < 6; i++) {
         for (int j = 0; j < 6; j++) {
            group[i][j] = -1;
         }
      }

      int g = 0;

      for (int i = 0; i < 6; i++) {
         for (int j = 0; j < 6; j++) {
            if (cell[i][j] == 2 && group[i][j] < 0) {
               ArrayDeque<int[]> q = new ArrayDeque<>();
               q.add(new int[]{i, j});
               group[i][j] = g;

               while (!q.isEmpty()) {
                  int[] p = q.poll();

                  for (int[] n : neighbours(p[0], p[1], true)) {
                     if (cell[n[0]][n[1]] == 2 && group[n[0]][n[1]] < 0) {
                        group[n[0]][n[1]] = g;
                        q.add(n);
                     }
                  }
               }

               g++;
            }
         }
      }

      groups = g;
   }

   private static List<int[]> neighbours(int x, int z, boolean sameOnly) {
      List<int[]> l = new ArrayList<>(4);
      add(l, x + 1, z, linkX(x, z), sameOnly);
      add(l, x - 1, z, linkX(x - 1, z), sameOnly);
      add(l, x, z + 1, linkZ(x, z), sameOnly);
      add(l, x, z - 1, linkZ(x, z - 1), sameOnly);
      return l;
   }

   private static void add(List<int[]> l, int x, int z, DungeonMap.Link k, boolean sameOnly) {
      if (Dungeon.inGrid(x, z) && cell[x][z] == 2) {
         if (k == DungeonMap.Link.SAME || !sameOnly && k == DungeonMap.Link.DOOR) {
            l.add(new int[]{x, z});
         }
      }
   }

   private static void findBlood() {
      bloodGroup = -1;
      bloodKnown = false;

      for (int i = 0; i < 6; i++) {
         for (int j = 0; j < 6; j++) {
            if (TYPE[i][j] == DungeonMap.RoomType.BLOOD && group[i][j] >= 0) {
               bloodGroup = group[i][j];
               bloodKnown = true;
               return;
            }
         }
      }

      int[] a = null;
      int[] b = null;

      for (int i = 0; i < 6; i++) {
         for (int j = 0; j < 6; j++) {
            if (linkX[i][j] == DungeonMap.Link.DOOR && doorX[i][j] == DungeonMap.DoorType.BLOOD) {
               a = new int[]{i, j};
               b = new int[]{i + 1, j};
            }

            if (linkZ[i][j] == DungeonMap.Link.DOOR && doorZ[i][j] == DungeonMap.DoorType.BLOOD) {
               a = new int[]{i, j};
               b = new int[]{i, j + 1};
            }
         }
      }

      if (a != null && group[a[0]][a[1]] >= 0 && group[b[0]][b[1]] >= 0) {
         int ex = Dungeon.entranceX;
         int ez = Dungeon.entranceZ;
         int[] side = null;
         if (Dungeon.inGrid(ex, ez) && group[ex][ez] >= 0) {
            boolean[][] seen = reach(ex, ez, a, b);
            boolean ra = seen[a[0]][a[1]];
            boolean rb = seen[b[0]][b[1]];
            if (ra && !rb) {
               side = b;
            } else if (rb && !ra) {
               side = a;
            }
         }

         if (side == null) {
            int da = doors(group[a[0]][a[1]]);
            int db = doors(group[b[0]][b[1]]);
            if (da != db) {
               side = da < db ? a : b;
            } else if (Dungeon.inGrid(ex, ez)) {
               side = Math.abs(a[0] - ex) + Math.abs(a[1] - ez) > Math.abs(b[0] - ex) + Math.abs(b[1] - ez) ? a : b;
            } else {
               side = b;
            }
         }

         bloodGroup = group[side[0]][side[1]];
         bloodKnown = true;
      }
   }

   private static boolean[][] reach(int x, int z, int[] a, int[] b) {
      boolean[][] seen = new boolean[6][6];
      ArrayDeque<int[]> q = new ArrayDeque<>();
      q.add(new int[]{x, z});
      seen[x][z] = true;

      while (!q.isEmpty()) {
         int[] p = q.poll();

         for (int[] n : neighbours(p[0], p[1], false)) {
            boolean blocked = p[0] == a[0] && p[1] == a[1] && n[0] == b[0] && n[1] == b[1] || p[0] == b[0] && p[1] == b[1] && n[0] == a[0] && n[1] == a[1];
            if (!blocked && !seen[n[0]][n[1]]) {
               seen[n[0]][n[1]] = true;
               q.add(n);
            }
         }
      }

      return seen;
   }

   private static int doors(int g) {
      int d = 0;

      for (int i = 0; i < 6; i++) {
         for (int j = 0; j < 6; j++) {
            if (linkX[i][j] == DungeonMap.Link.DOOR && group[i][j] == g != (i + 1 < 6 && group[i + 1][j] == g)) {
               d++;
            }

            if (linkZ[i][j] == DungeonMap.Link.DOOR && group[i][j] == g != (j + 1 < 6 && group[i][j + 1] == g)) {
               d++;
            }
         }
      }

      return d;
   }

   private static void buildPath(Minecraft mc) {
      List<int[]> p = new ArrayList<>();
      List<double[]> pts = new ArrayList<>();
      int wd = 0;
      int sx = Dungeon.cellX(mc.player.getX());
      int sz = Dungeon.cellZ(mc.player.getZ());
      if (!Dungeon.inGrid(sx, sz) || group[sx][sz] < 0) {
         sx = Dungeon.entranceX;
         sz = Dungeon.entranceZ;
      }

      if (bloodGroup >= 0 && Dungeon.inGrid(sx, sz) && group[sx][sz] >= 0 && !Dungeon.inBoss) {
         int[][] prev = new int[36][];
         boolean[][] seen = new boolean[6][6];
         ArrayDeque<int[]> q = new ArrayDeque<>();
         q.add(new int[]{sx, sz});
         seen[sx][sz] = true;
         int[] goal = null;

         while (!q.isEmpty()) {
            int[] c = q.poll();
            if (group[c[0]][c[1]] == bloodGroup) {
               goal = c;
               break;
            }

            for (int[] n : neighbours(c[0], c[1], false)) {
               if (!seen[n[0]][n[1]]) {
                  seen[n[0]][n[1]] = true;
                  prev[n[0] * 6 + n[1]] = c;
                  q.add(n);
               }
            }
         }

         if (goal != null) {
            for (int[] c = goal; c != null; c = prev[c[0] * 6 + c[1]]) {
               p.add(0, c);
            }

            pts.add(new double[]{mc.player.getX(), mc.player.getZ()});

            for (int k = 1; k < p.size(); k++) {
               int[] a = p.get(k - 1);
               int[] b = p.get(k);
               double mx = (Dungeon.centerX(a[0]) + Dungeon.centerX(b[0])) / 2.0 + 0.5;
               double mz = (Dungeon.centerZ(a[1]) + Dungeon.centerZ(b[1])) / 2.0 + 0.5;
               boolean door = a[0] != b[0]
                  ? linkX(Math.min(a[0], b[0]), a[1]) == DungeonMap.Link.DOOR
                  : linkZ(a[0], Math.min(a[1], b[1])) == DungeonMap.Link.DOOR;
               if (door) {
                  pts.add(new double[]{mx, mz});
                  DungeonMap.DoorType t = a[0] != b[0] ? doorX[Math.min(a[0], b[0])][a[1]] : doorZ[a[0]][Math.min(a[1], b[1])];
                  boolean open = a[0] != b[0] ? openX[Math.min(a[0], b[0])][a[1]] : openZ[a[0]][Math.min(a[1], b[1])];
                  if (t == DungeonMap.DoorType.WITHER && !open) {
                     wd++;
                  }
               }

               pts.add(new double[]{Dungeon.centerX(b[0]) + 0.5, Dungeon.centerZ(b[1]) + 0.5});
            }

            if (p.size() == 1) {
               pts.add(new double[]{Dungeon.centerX(goal[0]) + 0.5, Dungeon.centerZ(goal[1]) + 0.5});
            }
         }
      }

      path = p;
      pathPoints = pts;
      witherDoorsOnPath = wd;
   }

   public static double[] bloodCenter() {
      if (bloodGroup < 0) {
         return null;
      }

      double sx = 0.0;
      double sz = 0.0;
      int n = 0;

      for (int i = 0; i < 6; i++) {
         for (int j = 0; j < 6; j++) {
            if (group[i][j] == bloodGroup) {
               sx += Dungeon.centerX(i) + 0.5;
               sz += Dungeon.centerZ(j) + 0.5;
               n++;
            }
         }
      }

      return n == 0 ? null : new double[]{sx / n, sz / n};
   }

   public static String status() {
      return scannedCells + "/36 · " + groups + (Theme.de() ? " Räume" : " rooms") + " · Blood " + (bloodKnown ? "✔" : "?");
   }

   static {
      reset();
   }

   public enum DoorType {
      NORMAL,
      ENTRANCE,
      WITHER,
      BLOOD;
   }

   public enum Link {
      UNKNOWN,
      NONE,
      SAME,
      DOOR;
   }

   public enum RoomType {
      UNKNOWN(-9741755),
      NORMAL(-7706043),
      ENTRANCE(-13652389),
      BLOOD(-1750963),
      PUZZLE(-6595099),
      TRAP(-1012690),
      MINIBOSS(-1518790),
      FAIRY(-1017144),
      UNOPENED(-11907234);

      public final int color;

      RoomType(int c) {
         this.color = c;
      }
   }
}
