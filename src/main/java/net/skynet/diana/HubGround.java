package net.skynet.diana;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Merkt sich, wo im Hub Gras mit freiem Platz darüber liegt (nur dort gibt es Burrows). So lassen sich auch Guesses
 * prüfen, deren Chunk gerade nicht geladen ist. config/skynet/diana-ground.bin, wird beim Herumlaufen gefüllt.
 */
final class HubGround {
   private static final int MIN_Y = 30;
   private static final int MAGIC = 0x534E4431;
   /** Chunk → sortierte Plätze (y − 30) · 256 + z · 16 + x */
   private static final Map<Long, char[]> KNOWN = new ConcurrentHashMap<>();
   private static final Map<Long, Boolean> SCANNED = new ConcurrentHashMap<>();
   private static volatile boolean loaded;
   private static boolean dirty;
   private static long savedAt;
   private static int spiral;

   private HubGround() {
   }

   private static long key(int cx, int cz) {
      return (long)cx << 32 | cz & 0xFFFFFFFFL;
   }

   /** 1 = passt, 0 = passt nicht, -1 = unbekannt. */
   static int check(ClientLevel level, int x, int y, int z) {
      BlockPos p = new BlockPos(x, y, z);
      if (level.hasChunkAt(p)) {
         return Burrows.validGround(level, p) ? 1 : 0;
      }
      char[] c = KNOWN.get(key(x >> 4, z >> 4));
      if (c == null || y < MIN_Y || y > MIN_Y + 255) {
         return -1;
      }
      return Arrays.binarySearch(c, (char)((y - MIN_Y) * 256 + (z & 15) * 16 + (x & 15))) >= 0 ? 1 : 0;
   }

   static int chunks() {
      return KNOWN.size();
   }

   static void newWorld() {
      SCANNED.clear();
      spiral = 0;
   }

   /** Höchstens ein Chunk je Aufruf, vom Spieler aus nach außen. */
   static void tick(Minecraft mc) {
      if (!loaded) {
         loaded = true;
         CompletableFuture.runAsync(HubGround::load);
      }
      int pcx = mc.player.blockPosition().getX() >> 4;
      int pcz = mc.player.blockPosition().getZ() >> 4;
      int r = 12;
      int side = 2 * r + 1;
      for (int i = 0; i < 40; i++) {
         int s = spiral++ % (side * side);
         int cx = pcx + s % side - r;
         int cz = pcz + s / side - r;
         long k = key(cx, cz);
         if (!SCANNED.containsKey(k) && mc.level.hasChunkAt(new BlockPos(cx * 16 + 8, 70, cz * 16 + 8))) {
            SCANNED.put(k, true);
            scan(mc.level, cx, cz, k);
            break;
         }
      }
      long now = System.currentTimeMillis();
      if (dirty && now - savedAt > 60000L) {
         dirty = false;
         savedAt = now;
         CompletableFuture.runAsync(HubGround::save);
      }
   }

   private static void scan(ClientLevel level, int cx, int cz, long k) {
      char[] out = new char[1024];
      int n = 0;
      BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
      int top = MIN_Y;
      for (int i = 0; i < 256; i++) {
         top = Math.max(top, level.getHeight(Heightmap.Types.WORLD_SURFACE, cx * 16 + (i & 15), cz * 16 + (i >> 4)));
      }
      top = Math.min(top, MIN_Y + 255);
      for (int y = MIN_Y; y <= top; y++) {
         for (int i = 0; i < 256; i++) {
            p.set(cx * 16 + (i & 15), y, cz * 16 + (i >> 4));
            if (Burrows.validGround(level, p)) {
               if (n == out.length) {
                  out = Arrays.copyOf(out, n * 2);
               }
               out[n++] = (char)((y - MIN_Y) * 256 + i);
            }
         }
      }
      char[] c = Arrays.copyOf(out, n);
      if (!Arrays.equals(c, KNOWN.put(k, c))) {
         dirty = true;
      }
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("diana-ground.bin");
   }

   private static synchronized void load() {
      try {
         Path f = file();
         if (!Files.exists(f)) {
            return;
         }
         try (DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(f)))) {
            if (in.readInt() != MAGIC) {
               return;
            }
            int n = in.readInt();
            for (int i = 0; i < n && i < 10000; i++) {
               long k = in.readLong();
               char[] c = new char[in.readUnsignedShort()];
               for (int j = 0; j < c.length; j++) {
                  c[j] = in.readChar();
               }
               KNOWN.putIfAbsent(k, c);
            }
         }
      } catch (Exception e) {
         org.slf4j.LoggerFactory.getLogger("SkyNet").warn("Could not read diana-ground.bin, it is rebuilt while you play", e);
      }
   }

   private static synchronized void save() {
      try {
         Path f = file();
         Files.createDirectories(f.getParent());
         Path tmp = f.resolveSibling("diana-ground.bin.tmp");
         Map<Long, char[]> all = Map.copyOf(KNOWN);
         try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp)))) {
            out.writeInt(MAGIC);
            out.writeInt(all.size());
            for (Map.Entry<Long, char[]> e : all.entrySet()) {
               out.writeLong(e.getKey());
               out.writeShort(e.getValue().length);
               for (char c : e.getValue()) {
                  out.writeChar(c);
               }
            }
         }
         Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception e) {
         org.slf4j.LoggerFactory.getLogger("SkyNet").warn("Could not save diana-ground.bin", e);
      }
   }
}
