package net.skynet.dungeons;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class Doors {
   private static final int Y0 = 67;
   private static final int Y1 = 74;
   private static final int CHUNKS_PER_TICK = 6;
   private static final int C0 = -13;
   private static final int C1 = 0;
   public static volatile Doors.Door blood = null;
   public static volatile List<Doors.Door> wither = new ArrayList<>();
   public static volatile String info = "";
   private static Set<Long> red = new HashSet<>();
   private static Set<Long> coal = new HashSet<>();
   private static int cursor = 0;
   private static int chunksSeen = 0;
   private static Block redTerracotta = null;

   private Doors() {
   }

   static void reset() {
      blood = null;
      wither = new ArrayList<>();
      info = "";
      red = new HashSet<>();
      coal = new HashSet<>();
      cursor = 0;
      chunksSeen = 0;
   }

   private static boolean isBlood(Block b) {
      if (redTerracotta == null) {
         redTerracotta = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("red_terracotta"));
         if (redTerracotta == null) {
            redTerracotta = Blocks.BARRIER;
         }
      }

      return b == redTerracotta;
   }

   public static void tick(Minecraft mc) {
      if (Dungeon.inDungeon && !Dungeon.inBoss && mc.level != null && mc.player != null) {
         if (!Dungeon.bloodEntered || Config.D.witherDoorGlow) {
            int side = 14;
            int total = side * side;

            for (int n = 0; n < 6; cursor++) {
               if (cursor >= total) {
                  evaluate();
                  cursor = 0;
                  red = new HashSet<>();
                  coal = new HashSet<>();
                  chunksSeen = 0;
               }

               int cx = -13 + cursor % side;
               int cz = -13 + cursor / side;
               LevelChunk ch = mc.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
               if (ch != null) {
                  chunksSeen++;
                  LevelChunkSection[] secs = ch.getSections();

                  for (int sy = 4; sy <= 4; sy++) {
                     int si = mc.level.getSectionIndexFromSectionY(sy);
                     if (si >= 0 && si < secs.length) {
                        LevelChunkSection s = secs[si];
                        if (s != null && !s.hasOnlyAir() && s.maybeHas(st -> st.getBlock() == Blocks.COAL_BLOCK || isBlood(st.getBlock()))) {
                           int by = sy << 4;

                           for (int wy = Math.max(67, by); wy <= Math.min(74, by + 15); wy++) {
                              for (int z = 0; z < 16; z++) {
                                 for (int x = 0; x < 16; x++) {
                                    Block b = s.getBlockState(x, wy - by, z).getBlock();
                                    if (b == Blocks.COAL_BLOCK) {
                                       coal.add(key((cx << 4) + x, wy, (cz << 4) + z));
                                    } else if (isBlood(b)) {
                                       red.add(key((cx << 4) + x, wy, (cz << 4) + z));
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               }

               n++;
            }
         }
      }
   }

   private static void evaluate() {
      Doors.Door best = null;

      for (Doors.Door d : clusters(red, true)) {
         if (best == null || d.size() > best.size()) {
            best = d;
         }
      }

      if (best != null) {
         blood = best;
      }

      if (Dungeon.bloodEntered) {
         blood = null;
      }

      wither = clusters(coal, false);
      info = chunksSeen
         + " Chunks · "
         + red.size()
         + Theme.tr(" rote Terrakotta", " red terracotta")
         + " · "
         + coal.size()
         + Theme.tr(" Kohle", " coal")
         + " · Blood-"
         + Theme.tr("Tür ", "door ")
         + (blood != null ? "✔ " + blood.minX() + " " + blood.minY() + " " + blood.minZ() : "?");
   }

   private static long key(int x, int y, int z) {
      return (long)(x + 30000) << 36 | (long)(z + 30000) << 12 | y & 4095;
   }

   private static int kx(long k) {
      return (int)(k >>> 36) - 30000;
   }

   private static int kz(long k) {
      return (int)(k >>> 12 & 16777215L) - 30000;
   }

   private static int ky(long k) {
      return (int)(k & 4095L);
   }

   private static List<Doors.Door> clusters(Set<Long> pts, boolean blood) {
      List<Doors.Door> out = new ArrayList<>();
      Set<Long> left = new HashSet<>(pts);
      int[][] dirs = new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

      while (!left.isEmpty()) {
         long start = left.iterator().next();
         left.remove(start);
         ArrayDeque<Long> q = new ArrayDeque<>();
         q.add(start);
         int n = 0;
         int x0 = Integer.MAX_VALUE;
         int y0 = Integer.MAX_VALUE;
         int z0 = Integer.MAX_VALUE;
         int x1 = Integer.MIN_VALUE;
         int y1 = Integer.MIN_VALUE;
         int z1 = Integer.MIN_VALUE;

         while (!q.isEmpty()) {
            long k = q.poll();
            int x = kx(k);
            int y = ky(k);
            int z = kz(k);
            n++;
            x0 = Math.min(x0, x);
            y0 = Math.min(y0, y);
            z0 = Math.min(z0, z);
            x1 = Math.max(x1, x);
            y1 = Math.max(y1, y);
            z1 = Math.max(z1, z);

            for (int[] d : dirs) {
               long nk = key(x + d[0], y + d[1], z + d[2]);
               if (left.remove(nk)) {
                  q.add(nk);
               }
            }
         }

         int dx = x1 - x0 + 1;
         int dy = y1 - y0 + 1;
         int dz = z1 - z0 + 1;
         if (n >= 4 && dy >= 2 && dx <= 7 && dz <= 7 && dy <= 7) {
            out.add(new Doors.Door(blood, x0, y0, z0, x1, y1, z1, n));
         }
      }

      return out;
   }

   public record Door(boolean blood, int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int size) {
      public double cx() {
         return (this.minX + this.maxX + 1) / 2.0;
      }

      public double cy() {
         return (this.minY + this.maxY + 1) / 2.0;
      }

      public double cz() {
         return (this.minZ + this.maxZ + 1) / 2.0;
      }
   }
}
