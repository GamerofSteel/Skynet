package net.skynet.dungeons;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.InflaterInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

public final class RoomMatcher {
   private static final Map<String, Map<String, int[]>> ROOMS = new ConcurrentHashMap<>();
   private static final Map<String, JsonObject> SECRETS = new ConcurrentHashMap<>();
   private static volatile boolean loaded = false;
   public static volatile String loadInfo = "";
   private static final Map<Block, Byte> IDS = new IdentityHashMap<>();
   private static final String[] NUMERIC = new String[]{
      "minecraft:stone",
      "minecraft:diorite",
      "minecraft:polished_diorite",
      "minecraft:andesite",
      "minecraft:polished_andesite",
      "minecraft:grass_block",
      "minecraft:dirt",
      "minecraft:coarse_dirt",
      "minecraft:cobblestone",
      "minecraft:bedrock",
      "minecraft:oak_leaves",
      "minecraft:gray_wool",
      "minecraft:double_stone_slab",
      "minecraft:mossy_cobblestone",
      "minecraft:clay",
      "minecraft:stone_bricks",
      "minecraft:mossy_stone_bricks",
      "minecraft:chiseled_stone_bricks",
      "minecraft:gray_terracotta",
      "minecraft:cyan_terracotta",
      "minecraft:black_terracotta"
   };
   private static final Map<String, RoomMatcher.Match> MATCHES = new HashMap<>();
   public static volatile RoomMatcher.Match current = null;
   private static final Pattern NUM = Pattern.compile("^\\s*(\\d+(?:\\s*/\\s*\\d+)*)\\s*-");

   private RoomMatcher() {
   }

   public static void loadAsync() {
      Thread t = new Thread(() -> {
         long t0 = System.currentTimeMillis();

         try {
            for (int i = 0; i < NUMERIC.length; i++) {
               Identifier id = Identifier.tryParse(NUMERIC[i]);
               if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) {
                  IDS.put(BuiltInRegistries.BLOCK.getValue(id), (byte)(i + 1));
               }
            }

            try (
               InputStream raw = RoomMatcher.class.getResourceAsStream("/assets/skynet_dungeons/rooms/rooms.bin");
               DataInputStream in = new DataInputStream(new BufferedInputStream(new InflaterInputStream(raw), 65536));
            ) {
               int n = in.readInt();

               for (int r = 0; r < n; r++) {
                  String shape = in.readUTF();
                  String name = in.readUTF();
                  int len = in.readInt();
                  if (len < 0 || len > 5000000) {
                     throw new IllegalStateException("bad room " + name);
                  }

                  int[] a = new int[len];

                  for (int k = 0; k < len; k++) {
                     a[k] = in.readInt();
                  }

                  ROOMS.computeIfAbsent(shape, s -> new ConcurrentHashMap<>()).put(name, a);
               }
            }

            try (InputStream raw = RoomMatcher.class.getResourceAsStream("/assets/skynet_dungeons/rooms/secrets.json")) {
               JsonObject o = JsonParser.parseReader(new InputStreamReader(raw, StandardCharsets.UTF_8)).getAsJsonObject();

               for (Entry<String, JsonElement> e : o.entrySet()) {
                  SECRETS.put(e.getKey(), e.getValue().getAsJsonObject());
               }
            }

            int rooms = 0;

            for (Map<String, int[]> m : ROOMS.values()) {
               rooms += m.size();
            }

            loadInfo = rooms + Theme.tr(" Räume geladen (", " rooms loaded (") + (System.currentTimeMillis() - t0) + " ms)";
            loaded = true;
         } catch (Exception e) {
            loadInfo = Theme.tr("Raumdaten fehlen: ", "Room data missing: ") + e;
         }
      }, "SkyNet-Dungeons-RoomData");
      t.setDaemon(true);
      t.start();
   }

   static void reset() {
      MATCHES.clear();
      current = null;
   }

   private static long ck(int x, int z) {
      return (long)x << 32 | z & 4294967295L;
   }

   public static void tick(Minecraft mc) {
      if (loaded && Dungeon.inDungeon && !Dungeon.inBoss && mc.player != null && mc.level != null) {
         int pcx = Dungeon.cellX(mc.player.getX());
         int pcz = Dungeon.cellZ(mc.player.getZ());
         if (!Dungeon.inGrid(pcx, pcz)) {
            current = null;
         } else {
            List<int[]> cells = Minimap.roomCells(pcx, pcz);
            if (cells != null && !cells.isEmpty()) {
               cells.sort((a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
               StringBuilder kb = new StringBuilder();

               for (int[] c : cells) {
                  kb.append(c[0]).append(',').append(c[1]).append(';');
               }

               String key = kb.toString();
               RoomMatcher.Match m = MATCHES.get(key);
               if (m == null) {
                  m = create(key, cells, Minimap.roomColor(pcx, pcz));
                  if (m == null) {
                     current = null;
                     return;
                  }

                  MATCHES.put(key, m);
               }

               current = m;
               if (m.state == 3 && System.currentTimeMillis() > m.retryAt) {
                  restart(m);
               }

               if (m.state == 0 || m.state == 1) {
                  scan(mc, m);
               }
            } else {
               current = null;
            }
         }
      } else {
         current = null;
      }
   }

   private static RoomMatcher.Match create(String key, List<int[]> cells, int color) {
      Set<Long> set = new HashSet<>();
      Set<Integer> xs = new HashSet<>();
      Set<Integer> zs = new HashSet<>();
      int minX = Integer.MAX_VALUE;
      int minZ = Integer.MAX_VALUE;
      int maxX = Integer.MIN_VALUE;
      int maxZ = Integer.MIN_VALUE;

      for (int[] c : cells) {
         set.add(ck(c[0], c[1]));
         xs.add(c[0]);
         zs.add(c[1]);
         int x = -200 + c[0] * 32;
         int z = -200 + c[1] * 32;
         minX = Math.min(minX, x);
         minZ = Math.min(minZ, z);
         maxX = Math.max(maxX, x);
         maxZ = Math.max(maxZ, z);
      }
      String folder = switch (color) {
         case 62 -> "trap";
         case 63 -> {
            switch (cells.size()) {
               case 1:
                  yield "1x1";
               case 2:
                  yield "1x2";
               case 3:
                  yield xs.size() == 2 && zs.size() == 2 ? "l-shape" : "1x3";
               case 4:
                  yield xs.size() == 2 && zs.size() == 2 ? "2x2" : "1x4";
               default:
                  yield null;
            }
         }
         case 66 -> "puzzle";
         case 74 -> "miniboss";
         default -> null;
      };
      if (folder != null && ROOMS.containsKey(folder)) {
         RoomMatcher.Match m = new RoomMatcher.Match(key, folder, set, minX, minZ, maxX, maxZ);
         restart(m);
         return m;
      } else {
         return null;
      }
   }

   private static void restart(RoomMatcher.Match m) {
      m.cand.clear();
      m.checked.clear();
      m.state = 0;
      m.confirm = 0;
      m.name = m.display = null;
      m.dir = null;
      m.secrets = List.of();
      List<String> all = new ArrayList<>(ROOMS.get(m.folder).keySet());

      for (RoomMatcher.Dir d : directions(m)) {
         m.cand.put(d, new ArrayList<>(all));
      }
   }

   private static RoomMatcher.Dir[] directions(RoomMatcher.Match m) {
      int nx = (m.maxX - m.minX) / 32 + 1;
      int nz = (m.maxZ - m.minZ) / 32 + 1;
      switch (m.folder) {
         case "1x2":
         case "1x3":
         case "1x4":
            return nx > 1 ? new RoomMatcher.Dir[]{RoomMatcher.Dir.NW, RoomMatcher.Dir.SE} : new RoomMatcher.Dir[]{RoomMatcher.Dir.NE, RoomMatcher.Dir.SW};
         case "l-shape":
            int ax = (m.minX - -200) / 32;
            int az = (m.minZ - -200) / 32;
            int bx = (m.maxX - -200) / 32;
            int bz = (m.maxZ - -200) / 32;
            if (!m.cells.contains(ck(ax, az))) {
               return new RoomMatcher.Dir[]{RoomMatcher.Dir.SW};
            } else if (!m.cells.contains(ck(ax, bz))) {
               return new RoomMatcher.Dir[]{RoomMatcher.Dir.SE};
            } else {
               if (!m.cells.contains(ck(bx, az))) {
                  return new RoomMatcher.Dir[]{RoomMatcher.Dir.NW};
               }

               return new RoomMatcher.Dir[]{RoomMatcher.Dir.NE};
            }
         default:
            return RoomMatcher.Dir.values();
      }
   }

   private static int[] corner(RoomMatcher.Match m, RoomMatcher.Dir d) {
      return switch (d) {
         case NW -> new int[]{m.minX, m.minZ};
         case NE -> new int[]{m.maxX + 30, m.minZ};
         case SW -> new int[]{m.minX, m.maxZ + 30};
         case SE -> new int[]{m.maxX + 30, m.maxZ + 30};
      };
   }

   private static int[] toRel(RoomMatcher.Dir d, int cx, int cz, int x, int z) {
      return switch (d) {
         case NW -> new int[]{x - cx, z - cz};
         case NE -> new int[]{z - cz, -x + cx};
         case SW -> new int[]{-z + cz, x - cx};
         case SE -> new int[]{-x + cx, -z + cz};
      };
   }

   public static BlockPos toWorld(RoomMatcher.Dir d, int cx, int cz, int x, int y, int z) {
      return switch (d) {
         case NW -> new BlockPos(x + cx, y, z + cz);
         case NE -> new BlockPos(-z + cx, y, x + cz);
         case SW -> new BlockPos(z + cx, y, -x + cz);
         case SE -> new BlockPos(-x + cx, y, -z + cz);
      };
   }

   public static BlockPos world(RoomMatcher.Match m, int x, int y, int z) {
      return toWorld(m.dir, m.cornerX, m.cornerZ, x, y, z);
   }

   public static int[] rel(RoomMatcher.Match m, BlockPos p) {
      int[] r = toRel(m.dir, m.cornerX, m.cornerZ, p.getX(), p.getZ());
      return new int[]{r[0], p.getY(), r[1]};
   }

   public static RoomMatcher.Match matched(String name) {
      RoomMatcher.Match m = current;
      return m != null && m.matched() && name.equals(m.name) && m.dir != null ? m : null;
   }

   private static boolean notInDoorway(int x, int y, int z) {
      if (y >= 66 && y <= 73) {
         int a = Math.floorMod(x - 8, 32);
         int b = Math.floorMod(z - 8, 32);
         return (a < 13 || a > 17 || b > 2 && b < 28) && (b < 13 || b > 17 || a > 2 && a < 28);
      } else {
         return true;
      }
   }

   private static void scan(Minecraft mc, RoomMatcher.Match m) {
      BlockPos p = mc.player.blockPosition();
      int budget = 250;

      for (int dy = -5; dy <= 5 && budget > 0; dy++) {
         for (int dx = -5; dx <= 5 && budget > 0; dx++) {
            for (int dz = -5; dz <= 5 && budget > 0; dz++) {
               int x = p.getX() + dx;
               int y = p.getY() + dy;
               int z = p.getZ() + dz;
               if (m.cells.contains(ck(Dungeon.cellX(x), Dungeon.cellZ(z))) && notInDoorway(x, y, z)) {
                  long k = BlockPos.asLong(x, y, z);
                  if (m.checked.add(k)) {
                     budget--;
                     Byte id = IDS.get(mc.level.getBlockState(new BlockPos(x, y, z)).getBlock());
                     if (id != null && check(m, x, y, z, id)) {
                        return;
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean check(RoomMatcher.Match m, int x, int y, int z, byte id) {
      Map<String, int[]> data = ROOMS.get(m.folder);
      int total = 0;

      for (Entry<RoomMatcher.Dir, List<String>> e : m.cand.entrySet()) {
         int[] c = corner(m, e.getKey());
         int[] r = toRel(e.getKey(), c[0], c[1], x, z);
         int enc = r[0] << 24 | y << 16 | r[1] << 8 | id;
         List<String> keep = new ArrayList<>();

         for (String room : e.getValue()) {
            if (Arrays.binarySearch(data.get(room), enc) >= 0) {
               keep.add(room);
            }
         }

         e.setValue(keep);
         total += keep.size();
      }

      if (total == 0) {
         m.state = 3;
         m.retryAt = System.currentTimeMillis() + 2500L;
         return true;
      }

      if (total == 1) {
         if (m.state == 0) {
            for (Entry<RoomMatcher.Dir, List<String>> e : m.cand.entrySet()) {
               if (e.getValue().size() == 1) {
                  m.dir = e.getKey();
                  m.name = e.getValue().get(0);
               }
            }

            int[] c = corner(m, m.dir);
            m.cornerX = c[0];
            m.cornerZ = c[1];
            m.secrets = secretsFor(m);
            m.state = 1;
            return false;
         }

         if (++m.confirm >= 10) {
            m.state = 2;
            return true;
         }
      }

      return false;
   }

   private static List<RoomMatcher.DataSecret> secretsFor(RoomMatcher.Match m) {
      JsonObject o = SECRETS.get(m.name);
      List<RoomMatcher.DataSecret> out = new ArrayList<>();
      if (o == null) {
         return out;
      }

      try {
         JsonObject room = o.getAsJsonObject("room");
         if (room.has("info") && room.getAsJsonObject("info").has("name")) {
            m.display = room.getAsJsonObject("info").get("name").getAsString();
         }

         JsonArray arr = room.getAsJsonArray("secrets");

         for (int i = 0; i < arr.size(); i++) {
            JsonObject s = arr.get(i).getAsJsonObject();
            String cat = s.get("category").getAsString().toLowerCase(Locale.ROOT);
            if (!cat.equals("fairysoul") && !cat.equals("prince") && !cat.equals("default")) {
               String name = s.get("secretName").getAsString();
               Matcher mm = NUM.matcher(name);
               int[] nums = new int[0];
               if (mm.find()) {
                  nums = Arrays.stream(mm.group(1).split("/")).map(String::trim).mapToInt(Integer::parseInt).toArray();
               }

               BlockPos w = toWorld(m.dir, m.cornerX, m.cornerZ, s.get("x").getAsInt(), s.get("y").getAsInt(), s.get("z").getAsInt());
               out.add(new RoomMatcher.DataSecret(cat, name, nums, i, w));
            }
         }
      } catch (Exception var12) {
      }

      out.sort(
         (a, b) -> a.first() != b.first()
            ? Integer.compare(a.first(), b.first())
            : (a.main() != b.main() ? (a.main() ? 1 : -1) : Integer.compare(a.index(), b.index()))
      );
      return out;
   }

   public static String status() {
      RoomMatcher.Match m = current;
      if (!loaded) {
         return loadInfo.isEmpty() ? Theme.tr("lädt…", "loading…") : loadInfo;
      }

      if (m == null) {
         return Theme.tr("kein Raum mit Secrets", "no secret room");
      }

      int left = 0;

      for (List<String> l : m.cand.values()) {
         left += l.size();
      }
      return switch (m.state) {
         case 0 -> Theme.tr("erkenne ", "matching ") + m.folder + " (" + left + Theme.tr(" möglich)", " left)");
         case 1, 2 -> "§a" + (m.display != null ? m.display : m.name) + " §7(" + m.folder + ", " + m.dir + ")";
         default -> Theme.tr("§cnicht erkannt, neuer Versuch…", "§cno match, retrying…");
      };
   }

   public record DataSecret(String category, String name, int[] num, int index, BlockPos pos) {
      public boolean main() {
         return switch (this.category) {
            case "chest", "item", "bat", "wither", "key" -> true;
            default -> false;
         };
      }

      public int first() {
         return this.num.length == 0 ? 999 : this.num[0];
      }
   }

   public enum Dir {
      NW,
      NE,
      SW,
      SE;
   }

   public static final class Match {
      final String key;
      final String folder;
      final Set<Long> cells;
      final int minX;
      final int minZ;
      final int maxX;
      final int maxZ;
      final Map<RoomMatcher.Dir, List<String>> cand = new HashMap<>();
      final Set<Long> checked = new HashSet<>();
      int state = 0;
      int confirm = 0;
      long retryAt = 0L;
      public String name = null;
      public String display = null;
      public RoomMatcher.Dir dir = null;
      public int cornerX;
      public int cornerZ;
      public List<RoomMatcher.DataSecret> secrets = List.of();

      Match(String key, String folder, Set<Long> cells, int minX, int minZ, int maxX, int maxZ) {
         this.key = key;
         this.folder = folder;
         this.cells = cells;
         this.minX = minX;
         this.minZ = minZ;
         this.maxX = maxX;
         this.maxZ = maxZ;
      }

      public boolean matched() {
         return this.state == 1 || this.state == 2;
      }
   }
}
