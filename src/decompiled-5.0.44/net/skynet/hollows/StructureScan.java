package net.skynet.hollows;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.skynet.hollows.Hollows.Spot;

public final class StructureScan {
   private static final String BARRIER_ID = "minecraft:barrier";
   private static final int NUC_MIN = 29;
   private static final int NUC_MAX = 35;
   private static final int MIN_IN = 3000;
   private static final int MIN_BG = 12000;
   private static final int CHUNKS_PER_TICK = 3;
   private static final int MIN_CHUNK = 30;
   private static final int MIN_AREA = 90;
   private static final Map<String, Map<Long, long[]>> HITS = new HashMap<>();
   private static Map<String, Set<Block>> sig = new HashMap<>();
   private static Set<Block> anySig = new HashSet<>();
   private static long sigAt = 0L;
   private static long lastLearn = 0L;
   private static long lastSave = 0L;
   private static int cursor = 0;
   private static List<long[]> order = new ArrayList<>();
   private static String scanLobby = "";

   private StructureScan() {
   }

   public static void reset() {
      HITS.clear();
      cursor = 0;
      order = new ArrayList<>();
   }

   private static List<String> zones() {
      List<String> z = new ArrayList<>();

      for (Spot s : Hollows.SPOTS) {
         z.add(s.zone());
      }

      return z;
   }

   public static String learnedInfo() {
      rebuildSig();
      int ok = 0;

      for (String z : zones()) {
         if (learned(z)) {
            ok++;
         }
      }

      return ok + "/" + zones().size();
   }

   public static boolean learned(String zone) {
      return sig.containsKey(zone) && !sig.get(zone).isEmpty();
   }

   private static String id(Block b) {
      return BuiltInRegistries.BLOCK.getKey(b).toString();
   }

   static void learn(Minecraft mc, String zone) {
      long now = System.currentTimeMillis();
      if (now - lastLearn >= 2000L && mc.level != null && mc.player != null) {
         lastLearn = now;
         boolean structure = zones().contains(zone);
         Map<String, Integer> into = structure ? Config.D.sigIn.computeIfAbsent(zone, k -> new HashMap<>()) : Config.D.sigBg;
         BlockPos p = mc.player.blockPosition();
         int r = structure ? 8 : 10;
         int step = structure ? 1 : 2;

         for (int dx = -r; dx <= r; dx += step) {
            for (int dy = -r; dy <= r; dy += step) {
               for (int dz = -r; dz <= r; dz += step) {
                  BlockState st = mc.level.getBlockState(p.offset(dx, dy, dz));
                  if (!st.isAir()) {
                     into.merge(id(st.getBlock()), 1, Integer::sum);
                  }
               }
            }
         }

         cap(into);
         if (now - lastSave > 60000L) {
            Config.save();
            lastSave = now;
         }

         sigAt = 0L;
      }
   }

   private static void cap(Map<String, Integer> m) {
      long tot = 0L;

      for (int v : m.values()) {
         tot += v;
      }

      if (tot > 2000000L) {
         m.replaceAll((k, vx) -> vx / 2);
      }
   }

   private static void rebuildSig() {
      if (System.currentTimeMillis() - sigAt >= 10000L) {
         sigAt = System.currentTimeMillis();
         Map<String, Set<Block>> out = new HashMap<>();
         Set<Block> any = new HashSet<>();

         for (String z : zones()) {
            Map<String, Integer> in = Config.D.sigIn.get(z);
            if (in != null) {
               long inTot = in.values().stream().mapToLong(Integer::longValue).sum();
               Map<String, Long> bg = new HashMap<>();

               for (Entry<String, Integer> e : Config.D.sigBg.entrySet()) {
                  bg.merge(e.getKey(), (long)e.getValue().intValue(), Long::sum);
               }

               for (Entry<String, Map<String, Integer>> o : Config.D.sigIn.entrySet()) {
                  if (!o.getKey().equals(z)) {
                     for (Entry<String, Integer> e : o.getValue().entrySet()) {
                        bg.merge(e.getKey(), (long)e.getValue().intValue(), Long::sum);
                     }
                  }
               }

               long bgTot = bg.values().stream().mapToLong(Long::longValue).sum();
               if (inTot >= 3000L && bgTot >= 12000L) {
                  List<Entry<String, Integer>> cand = new ArrayList<>(in.entrySet());
                  cand.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
                  Set<Block> s = new HashSet<>();

                  for (Entry<String, Integer> e : cand) {
                     double share = (double)e.getValue().intValue() / inTot;
                     double bshare = (double)bg.getOrDefault(e.getKey(), 0L).longValue() / bgTot;
                     boolean barrier = e.getKey().equals("minecraft:barrier");
                     if (!(share < (barrier ? 5.0E-4 : 0.01)) && !(share / (bshare + (barrier ? 2.0E-5 : 5.0E-4)) < 12.0)) {
                        Identifier idf = Identifier.tryParse(e.getKey());
                        if (idf != null && BuiltInRegistries.BLOCK.containsKey(idf)) {
                           s.add(BuiltInRegistries.BLOCK.getValue(idf));
                           if (s.size() >= 4) {
                              break;
                           }
                        }
                     }
                  }

                  if (!s.isEmpty()) {
                     out.put(z, s);
                     any.addAll(s);
                  }
               }
            }
         }

         sig = out;
         anySig = any;
      }
   }

   static void tick(Minecraft mc) {
      if (Config.D.structureScan && Hollows.inHollows && mc.level != null && mc.player != null) {
         rebuildSig();
         if (!anySig.isEmpty()) {
            if (!Hollows.lobby.equals(scanLobby)) {
               scanLobby = Hollows.lobby;
               reset();
            }

            if (cursor >= order.size()) {
               buildOrder(mc);
            }

            for (int i = 0; i < 3 && cursor < order.size(); cursor++) {
               scanChunk(mc, order.get(cursor));
               i++;
            }

            if (cursor >= order.size()) {
               evaluate();
            }
         }
      }
   }

   private static void buildOrder(Minecraft mc) {
      int pcx = mc.player.blockPosition().getX() >> 4;
      int pcz = mc.player.blockPosition().getZ() >> 4;
      int rd = mc.options.getEffectiveRenderDistance();
      List<long[]> l = new ArrayList<>();

      for (int dx = -rd; dx <= rd; dx++) {
         for (int dz = -rd; dz <= rd; dz++) {
            int cx = pcx + dx;
            int cz = pcz + dz;
            if (cx >= 12 && cx <= 51 && cz >= 12 && cz <= 51) {
               l.add(new long[]{cx, cz, (long)dx * dx + (long)dz * dz});
            }
         }
      }

      l.sort((a, b) -> Long.compare(a[2], b[2]));
      order = l;
      cursor = 0;
   }

   private static void scanChunk(Minecraft mc, long[] c) {
      int cx = (int)c[0];
      int cz = (int)c[1];
      if (cx < 29 || cx > 35 || cz < 29 || cz > 35) {
         LevelChunk ch = mc.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
         if (ch != null) {
            long key = (long)cx << 32 | cz & 4294967295L;
            Map<String, long[]> found = new HashMap<>();
            LevelChunkSection[] secs = ch.getSections();

            for (int si = 0; si < secs.length; si++) {
               LevelChunkSection s = secs[si];
               if (s != null && !s.hasOnlyAir() && s.maybeHas(st -> anySig.contains(st.getBlock()))) {
                  int by = mc.level.getSectionYFromSectionIndex(si) << 4;

                  for (int y = 0; y < 16; y++) {
                     for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                           Block b = s.getBlockState(x, y, z).getBlock();
                           if (anySig.contains(b)) {
                              for (Entry<String, Set<Block>> e : sig.entrySet()) {
                                 if (e.getValue().contains(b)) {
                                    long[] a = found.computeIfAbsent(e.getKey(), k -> new long[4]);
                                    int wgt = b == Blocks.BARRIER ? 10 : 1;
                                    a[0] += wgt;
                                    a[1] += (long)wgt * ((cx << 4) + x);
                                    a[2] += (long)wgt * (by + y);
                                    a[3] += (long)wgt * ((cz << 4) + z);
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }

            for (String z : sig.keySet()) {
               Map<Long, long[]> m = HITS.computeIfAbsent(z, k -> new HashMap<>());
               long[] a = found.get(z);
               if (a != null && a[0] != 0L) {
                  m.put(key, a);
               } else {
                  m.remove(key);
               }
            }
         }
      }
   }

   private static void evaluate() {
      for (Entry<String, Map<Long, long[]>> e : HITS.entrySet()) {
         String zone = e.getKey();
         Map<Long, long[]> m = e.getValue();
         Spot sp = null;

         for (Spot s : Hollows.SPOTS) {
            if (s.zone().equals(zone)) {
               sp = s;
            }
         }

         if (sp != null) {
            List<long[]> cands = new ArrayList<>();

            for (Entry<Long, long[]> c : m.entrySet()) {
               if (c.getValue()[0] >= 30L) {
                  int cx = (int)(c.getKey() >> 32);
                  int cz = (int)c.getKey().longValue();
                  long[] sum = new long[6];

                  for (int dx = -1; dx <= 1; dx++) {
                     for (int dz = -1; dz <= 1; dz++) {
                        long[] a = m.get((long)(cx + dx) << 32 | cz + dz & 4294967295L);
                        if (a != null) {
                           for (int i = 0; i < 4; i++) {
                              sum[i] += a[i];
                           }
                        }
                     }
                  }

                  sum[4] = cx;
                  sum[5] = cz;
                  if (sum[0] >= 90L && Hollows.allowed(sp.kind(), (int)(sum[1] / sum[0]), (int)(sum[2] / sum[0]), (int)(sum[3] / sum[0]))) {
                     cands.add(sum);
                  }
               }
            }

            if (!cands.isEmpty()) {
               cands.sort((ax, b) -> Long.compare(b[0], ax[0]));
               long[] best = cands.get(0);
               long second = 0L;

               for (long[] c : cands) {
                  if (Math.abs(c[4] - best[4]) > 3L || Math.abs(c[5] - best[5]) > 3L) {
                     second = c[0];
                     break;
                  }
               }

               if (second <= 0L || !(best[0] < second * 1.8)) {
                  Hollows.upsert(
                     sp.kind(),
                     sp.name(),
                     sp.color(),
                     (int)(best[1] / best[0]),
                     (int)(best[2] / best[0]),
                     (int)(best[3] / best[0]),
                     3,
                     Theme.tr("vermutet aus Blöcken", "suspected from blocks")
                  );
               }
            }
         }
      }
   }
}
