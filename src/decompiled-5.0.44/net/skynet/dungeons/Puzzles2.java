package net.skynet.dungeons;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;

public final class Puzzles2 {
   private static long boulderKey = -1L;
   private static volatile List<double[]> boulderPath = List.of();
   private static volatile BlockPos boulderButton = null;
   private static volatile boolean boulderNoSolution = false;
   private static String iceKey = "";
   private static volatile List<double[]> icePath = List.of();
   private static volatile BlockPos tttTarget = null;
   private static final Puzzles2.Lever[] LEVERS = new Puzzles2.Lever[]{
      new Puzzles2.Lever("coal", 20, 61, 10, -303249),
      new Puzzles2.Lever("gold", 20, 61, 15, -10390),
      new Puzzles2.Lever("quartz", 20, 61, 20, -2564890),
      new Puzzles2.Lever("diamond", 10, 61, 20, -10690074),
      new Puzzles2.Lever("emerald", 10, 61, 15, -13315175),
      new Puzzles2.Lever("terracotta", 10, 61, 10, -24765),
      new Puzzles2.Lever("water", 15, 60, 5, -10696449)
   };
   private static JsonObject WATER = null;
   private static volatile int waterVariant = 0;
   private static volatile String waterDoors = "";
   private static volatile long waterStart = 0L;
   private static final Map<String, Integer> LEVER_USES = new ConcurrentHashMap<>();
   private static final Map<String, List<String>> ANSWERS = new ConcurrentHashMap<>();
   private static volatile boolean answersLoading = false;
   private static volatile String quizLetter = null;
   private static volatile List<String> quizSolutions = List.of();
   private static final Path CACHE = FabricLoader.getInstance().getConfigDir().resolve("skynet-dungeons-quiz.json");
   private static volatile String quizAnswer = "";
   private static BlockPos quizButton = null;
   private static BlockPos quizBlock = null;
   private static String quizButtonFor = null;
   private static long quizSearchAt = 0L;

   private Puzzles2() {
   }

   static void reset() {
      boulderKey = -1L;
      boulderPath = List.of();
      boulderButton = null;
      iceKey = "";
      icePath = List.of();
      tttTarget = null;
      waterVariant = 0;
      waterDoors = "";
      waterStart = 0L;
      LEVER_USES.clear();
      quizLetter = null;
      quizSolutions = List.of();
   }

   private static int bx(int r) {
      return 24 - 3 * r;
   }

   private static int bz(int c) {
      return c == 6 ? 6 : 24 - 3 * c;
   }

   static void boulderTick(Minecraft mc, RoomMatcher.Match m) {
      long mask = 0L;

      for (int c = 0; c < 6; c++) {
         for (int r = 0; r < 7; r++) {
            Block b = mc.level.getBlockState(RoomMatcher.world(m, bx(r), 65, bz(c))).getBlock();
            if (b == Blocks.BIRCH_PLANKS || b == Blocks.JUNGLE_PLANKS) {
               mask |= 1L << c * 7 + r;
            }
         }
      }

      if (mask != boulderKey) {
         boulderKey = mask;
         List<int[]> path = solveBoulder(mask);
         boulderNoSolution = path == null;
         if (path == null) {
            boulderPath = List.of();
            boulderButton = null;
         } else {
            List<double[]> pts = new ArrayList<>();

            for (int[] p : path) {
               BlockPos w = RoomMatcher.world(m, bx(p[1]), 64, bz(p[0]));
               pts.add(new double[]{w.getX() + 0.5, 65.05, w.getZ() + 0.5});
            }

            boulderPath = pts;
            BlockPos btn = null;

            for (int i = 1; i < path.size() && btn == null; i++) {
               BlockPos a = RoomMatcher.world(m, bx(path.get(i - 1)[1]), 65, bz(path.get(i - 1)[0]));
               BlockPos b = RoomMatcher.world(m, bx(path.get(i)[1]), 65, bz(path.get(i)[0]));
               int steps = Math.max(Math.abs(b.getX() - a.getX()), Math.abs(b.getZ() - a.getZ()));

               for (int s = 0; s <= steps && btn == null; s++) {
                  BlockPos q = new BlockPos(a.getX() + Integer.signum(b.getX() - a.getX()) * s, 65, a.getZ() + Integer.signum(b.getZ() - a.getZ()) * s);
                  if (mc.level.getBlockState(q).getBlock() == Blocks.STONE_BUTTON) {
                     btn = q;
                  }
               }
            }

            boulderButton = btn;
         }
      }
   }

   private static List<int[]> solveBoulder(long boxes) {
      PriorityQueue<Puzzles2.BState> q = new PriorityQueue<>((a, bx) -> Integer.compare(cost(a), cost(bx)));
      Set<String> seen = new HashSet<>();

      for (int r = 0; r < 7; r++) {
         List<int[]> p = new ArrayList<>();
         p.add(new int[]{6, r});
         q.add(new Puzzles2.BState(boxes, 6, r, 0, p));
      }

      int[][] dirs = new int[][]{{-1, 0}, {0, -1}, {0, 1}, {1, 0}};
      int n = 0;

      while (!q.isEmpty() && n++ < 10000) {
         Puzzles2.BState s = q.poll();
         if (s.pc() == 0) {
            return s.path();
         }

         if (seen.add(s.boxes() + ":" + s.pc() + ":" + s.pr())) {
            for (int[] d : dirs) {
               int nc = s.pc() + d[0];
               int nr = s.pr() + d[1];
               if (nc >= 0 && nc <= 6 && nr >= 0 && nr <= 6) {
                  long b = s.boxes();
                  int moved = s.moved();
                  if (nc < 6 && (b >> nc * 7 + nr & 1L) != 0L) {
                     int tc = nc + d[0];
                     int tr = nr + d[1];
                     if (tc < 0 || tc > 5 || tr < 0 || tr > 6 || (b >> tc * 7 + tr & 1L) != 0L) {
                        continue;
                     }

                     b = b & ~(1L << nc * 7 + nr) | 1L << tc * 7 + tr;
                     moved++;
                  }

                  List<int[]> p = new ArrayList<>(s.path());
                  p.add(new int[]{nc, nr});
                  q.add(new Puzzles2.BState(b, nc, nr, moved, p));
               }
            }
         }
      }

      return null;
   }

   private static int cost(Puzzles2.BState s) {
      return s.path().size() + 2 * s.moved() + s.pc() + Math.abs(s.pr() - 3);
   }

   static void boulderDraw(GuiGraphicsExtractor g, Font f) {
      List<double[]> p = boulderPath;

      for (int i = 1; i < p.size(); i++) {
         Markers.wline(g, p.get(i - 1)[0], p.get(i - 1)[1], p.get(i - 1)[2], p.get(i)[0], p.get(i)[1], p.get(i)[2], 2, -520118461);
      }

      BlockPos b = boulderButton;
      if (b != null) {
         Markers.outline(g, b.getX(), b.getY(), b.getZ(), b.getX() + 1, b.getY() + 1, b.getZ() + 1, -303249);
         Markers.label(g, f, b.getX() + 0.5, b.getY() + 1.4, b.getZ() + 0.5, Theme.tr("§cHier drücken", "§cPress here"), -303249);
      } else if (boulderNoSolution) {
         Minecraft mc = Minecraft.getInstance();
         Markers.label(
            g,
            f,
            mc.player.getX(),
            mc.player.getY() + 2.5,
            mc.player.getZ(),
            Theme.tr("§7Boulder: keine Lösung gefunden", "§7Boulder: no solution found"),
            -7892824
         );
      }
   }

   static void iceTick(Minecraft mc, RoomMatcher.Match m) {
      boolean[][] wall = new boolean[17][17];
      StringBuilder key = new StringBuilder();

      for (int row = 0; row < 17; row++) {
         for (int col = 0; col < 17; col++) {
            wall[row][col] = !mc.level.getBlockState(RoomMatcher.world(m, 23 - col, 67, 24 - row)).isAir();
            key.append((char)(wall[row][col] ? '1' : '0'));
         }
      }

      Entity fish = null;

      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof Silverfish && e.isAlive() && Secrets.inRoom(e.getX(), e.getZ())) {
            fish = e;
            break;
         }
      }

      if (fish == null) {
         icePath = List.of();
      } else {
         int[] rp = RoomMatcher.rel(m, fish.blockPosition());
         int row = 24 - rp[2];
         int col = 23 - rp[0];
         if (row >= 0 && row <= 16 && col >= 0 && col <= 16) {
            key.append(':').append(row).append(',').append(col);
            if (!key.toString().equals(iceKey)) {
               iceKey = key.toString();
               Map<Integer, Integer> prev = new HashMap<>();
               ArrayDeque<Integer> q = new ArrayDeque<>();
               int start = row * 17 + col;
               int goal = -1;
               q.add(start);
               prev.put(start, -1);
               int[][] dirs = new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

               while (!q.isEmpty()) {
                  int c = q.poll();
                  int r0 = c / 17;
                  int c0 = c % 17;
                  if (r0 == 0 && c0 >= 7 && c0 <= 9) {
                     goal = c;
                     break;
                  }

                  for (int[] d : dirs) {
                     int r = r0;

                     int cc;
                     for (cc = c0; r + d[0] >= 0 && r + d[0] < 17 && cc + d[1] >= 0 && cc + d[1] < 17 && !wall[r + d[0]][cc + d[1]]; cc += d[1]) {
                        r += d[0];
                     }

                     int nk = r * 17 + cc;
                     if (!prev.containsKey(nk)) {
                        prev.put(nk, c);
                        q.add(nk);
                     }
                  }
               }

               List<double[]> pts = new ArrayList<>();

               for (int c = goal; c >= 0; c = prev.get(c)) {
                  BlockPos w = RoomMatcher.world(m, 23 - c % 17, 67, 24 - c / 17);
                  pts.add(0, new double[]{w.getX() + 0.5, 67.2, w.getZ() + 0.5});
               }

               icePath = goal < 0 ? List.of() : pts;
            }
         } else {
            icePath = List.of();
         }
      }
   }

   static void iceDraw(GuiGraphicsExtractor g, Font f) {
      List<double[]> p = icePath;

      for (int i = 1; i < p.size(); i++) {
         Markers.wline(g, p.get(i - 1)[0], p.get(i - 1)[1], p.get(i - 1)[2], p.get(i)[0], p.get(i)[1], p.get(i)[2], 2, i == 1 ? -251658241 : -520396945);
      }

      if (p.size() > 1) {
         Markers.label(g, f, p.get(1)[0], p.get(1)[1] + 1.0, p.get(1)[2], Theme.tr("§fSchlag ihn hierher", "§fHit it this way"), -303249);
      }
   }

   static void tttTick(Minecraft mc, RoomMatcher.Match m) {
      char[][] b = new char[3][3];

      for (char[] row : b) {
         Arrays.fill(row, ' ');
      }

      int count = 0;

      for (Entity e : mc.level.entitiesForRendering()) {
         if (e instanceof ItemFrame fr && fr.hasFramedMap() && Secrets.inRoom(e.getX(), e.getZ())) {
            int[] rp = RoomMatcher.rel(m, e.blockPosition());
            int row = 72 - rp[1];
            int col = 17 - rp[2];
            if (row >= 0 && row <= 2 && col >= 0 && col <= 2) {
               MapId id = fr.getFramedMapId(fr.getItem());
               MapItemSavedData d = id == null ? null : mc.level.getMapData(id);
               if (d != null && d.colors != null) {
                  int center = d.colors[8256] & 255;
                  if (center == 114) {
                     b[row][col] = 'X';
                     count++;
                  } else if (center == 33) {
                     b[row][col] = 'O';
                     count++;
                  }
               }
            }
         }
      }

      if (count != 9 && count % 2 != 0 && winner(b) == ' ') {
         int best = Integer.MIN_VALUE;
         int br = -1;
         int bc = -1;

         for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
               if (b[r][c] == ' ') {
                  b[r][c] = 'O';
                  int s = alphabeta(b, 0, Integer.MIN_VALUE, Integer.MAX_VALUE, false);
                  b[r][c] = ' ';
                  if (s > best) {
                     best = s;
                     br = r;
                     bc = c;
                  }
               }
            }
         }

         tttTarget = br < 0 ? null : RoomMatcher.world(m, 8, 72 - br, 17 - bc);
      } else {
         tttTarget = null;
      }
   }

   private static char winner(char[][] b) {
      for (int i = 0; i < 3; i++) {
         if (b[i][0] != ' ' && b[i][0] == b[i][1] && b[i][1] == b[i][2]) {
            return b[i][0];
         }

         if (b[0][i] != ' ' && b[0][i] == b[1][i] && b[1][i] == b[2][i]) {
            return b[0][i];
         }
      }

      return b[1][1] == ' ' || (b[0][0] != b[1][1] || b[1][1] != b[2][2]) && (b[0][2] != b[1][1] || b[1][1] != b[2][0]) ? ' ' : b[1][1];
   }

   private static int alphabeta(char[][] b, int depth, int a, int z, boolean oTurn) {
      char w = winner(b);
      if (w == 'O') {
         return 10 - depth;
      }

      if (w == 'X') {
         return depth - 10;
      }

      boolean full = true;

      for (char[] r : b) {
         for (char c : r) {
            if (c == ' ') {
               full = false;
            }
         }
      }

      if (full) {
         return 0;
      }

      int best = oTurn ? Integer.MIN_VALUE : Integer.MAX_VALUE;

      for (int r = 0; r < 3; r++) {
         for (int c = 0; c < 3; c++) {
            if (b[r][c] == ' ') {
               b[r][c] = (char)(oTurn ? 79 : 88);
               int s = alphabeta(b, depth + 1, a, z, !oTurn);
               b[r][c] = ' ';
               if (oTurn) {
                  best = Math.max(best, s);
                  a = Math.max(a, s);
               } else {
                  best = Math.min(best, s);
                  z = Math.min(z, s);
               }

               if (z <= a) {
                  return best;
               }
            }
         }
      }

      return best;
   }

   static void tttDraw(GuiGraphicsExtractor g, Font f) {
      BlockPos t = tttTarget;
      if (t != null) {
         Markers.outline(g, t.getX(), t.getY(), t.getZ(), t.getX() + 1, t.getY() + 1, t.getZ() + 1, -13315175);
         Markers.label(g, f, t.getX() + 0.5, t.getY() + 1.3, t.getZ() + 0.5, Theme.tr("§aBester Zug", "§aBest move"), -13315175);
      }
   }

   private static JsonObject water() {
      if (WATER == null) {
         try (InputStream in = Puzzles2.class.getResourceAsStream("/assets/skynet_dungeons/rooms/watertimes.json")) {
            WATER = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
         } catch (Exception e) {
            WATER = new JsonObject();
         }
      }

      return WATER;
   }

   private static String leverOf(Block b) {
      if (b == Blocks.COAL_BLOCK) {
         return "coal";
      } else if (b == Blocks.GOLD_BLOCK) {
         return "gold";
      } else if (b == Blocks.QUARTZ_BLOCK) {
         return "quartz";
      } else if (b == Blocks.DIAMOND_BLOCK) {
         return "diamond";
      } else if (b == Blocks.EMERALD_BLOCK) {
         return "emerald";
      } else {
         return b == Blocks.TERRACOTTA ? "terracotta" : null;
      }
   }

   static void waterTick(Minecraft mc, RoomMatcher.Match m) {
      Set<String> s = new HashSet<>();

      for (int x = 14; x <= 16; x++) {
         for (int y = 77; y <= 78; y++) {
            for (int z = 26; z <= 27; z++) {
               String l = leverOf(mc.level.getBlockState(RoomMatcher.world(m, x, y, z)).getBlock());
               if (l != null) {
                  s.add(l);
               }
            }
         }
      }

      int v = s.contains("gold") && s.contains("terracotta")
         ? 1
         : (
            s.contains("emerald") && s.contains("quartz")
               ? 2
               : (s.contains("quartz") && s.contains("diamond") ? 3 : (s.contains("gold") && s.contains("quartz") ? 4 : 0))
         );
      StringBuilder doors = new StringBuilder();

      for (int i = 0; i < 5; i++) {
         if (!mc.level.getBlockState(RoomMatcher.world(m, 15, 57, 19 - i)).isAir()) {
            doors.append(i);
         }
      }

      if (v != 0 && v != waterVariant) {
         LEVER_USES.clear();
         waterStart = 0L;
      }

      if (v != 0) {
         waterVariant = v;
      }

      if (doors.length() == 3 && waterStart == 0L) {
         waterDoors = doors.toString();
      }
   }

   public static void onUse(BlockPos pos) {
      RoomMatcher.Match m = RoomMatcher.matched("water-puzzle");
      if (m != null) {
         for (Puzzles2.Lever l : LEVERS) {
            if (RoomMatcher.world(m, l.x(), l.y(), l.z()).equals(pos)) {
               LEVER_USES.merge(l.name(), 1, Integer::sum);
               if (l.name().equals("water") && waterStart == 0L) {
                  waterStart = System.currentTimeMillis();
               }
            }
         }
      }
   }

   static void waterDraw(GuiGraphicsExtractor g, Font f) {
      RoomMatcher.Match m = RoomMatcher.matched("water-puzzle");
      if (m != null) {
         JsonObject v = water().getAsJsonObject(String.valueOf(waterVariant));
         if (v != null && v.has(waterDoors)) {
            JsonObject sol = v.getAsJsonObject(waterDoors);
            double elapsed = waterStart == 0L ? -1.0 : (System.currentTimeMillis() - waterStart) / 1000.0;
            List<Object[]> events = new ArrayList<>();

            for (Puzzles2.Lever l : LEVERS) {
               JsonElement e = sol.get(l.name());
               if (e != null) {
                  JsonArray arr = e.getAsJsonArray();
                  int used = LEVER_USES.getOrDefault(l.name(), 0);

                  for (int i = used; i < arr.size(); i++) {
                     events.add(new Object[]{l, arr.get(i).getAsDouble() + (l.name().equals("water") ? 0.001 : 0.0)});
                  }
               }
            }

            events.sort((a, b) -> Double.compare((Double)a[1], (Double)b[1]));
            Set<String> labelled = new HashSet<>();

            for (int i = 0; i < events.size(); i++) {
               Puzzles2.Lever l = (Puzzles2.Lever)events.get(i)[0];
               if (labelled.add(l.name())) {
                  double t = (Double)events.get(i)[1];
                  BlockPos p = RoomMatcher.world(m, l.x(), l.y(), l.z());
                  String txt;
                  if (elapsed < 0.0) {
                     txt = l.name().equals("water")
                        ? (i == 0 ? "§a§lCLICK" : "§c§lWAIT")
                        : (t <= 0.01 ? "§a§lCLICK" : "§e" + Theme.tr("nach Wasser", "after water"));
                  } else {
                     double rem = t - elapsed;
                     txt = rem <= 0.0 ? "§a§lCLICK" : String.format(Locale.ROOT, "§e%.2fs", rem);
                  }

                  boolean next = i == 0;
                  Markers.outline(g, p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 1, p.getZ() + 1, next ? -13315175 : l.color());
                  Markers.label(
                     g,
                     f,
                     p.getX() + 0.5,
                     p.getY() + 1.4,
                     p.getZ() + 0.5,
                     "§f" + Character.toUpperCase(l.name().charAt(0)) + l.name().substring(1) + " " + txt,
                     next ? -13315175 : l.color()
                  );
               }
            }

            if (events.isEmpty()) {
               Minecraft mc = Minecraft.getInstance();
               Markers.label(
                  g,
                  f,
                  mc.player.getX(),
                  mc.player.getY() + 2.5,
                  mc.player.getZ(),
                  Theme.tr("§aWater Board: alle Hebel gestellt", "§aWater Board: all levers done"),
                  -13315175
               );
            }
         } else {
            Minecraft mc = Minecraft.getInstance();
            Markers.label(
               g,
               f,
               mc.player.getX(),
               mc.player.getY() + 2.5,
               mc.player.getZ(),
               Theme.tr("§7Water Board: Variante wird gesucht…", "§7Water Board: detecting variant…"),
               -7892824
            );
         }
      }
   }

   public static void loadAnswers() {
      if (!answersLoading) {
         answersLoading = true;
         Thread t = new Thread(
            () -> {
               try {
                  if (Files.exists(CACHE)) {
                     parseAnswers(Files.readString(CACHE, StandardCharsets.UTF_8));
                  }
               } catch (Exception var4) {
               }

               try {
                  HttpClient c = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();
                  HttpRequest r = HttpRequest.newBuilder(URI.create("https://raw.githubusercontent.com/Skytils/SkytilsMod-Data/main/solvers/oruotrivia.json"))
                     .timeout(Duration.ofSeconds(15L))
                     .header("User-Agent", "SkyNet-Dungeons")
                     .GET()
                     .build();
                  String body = c.send(r, BodyHandlers.ofString()).body();
                  if (parseAnswers(body)) {
                     Files.writeString(CACHE, body, StandardCharsets.UTF_8);
                  }
               } catch (Exception var3) {
               }
            },
            "SkyNet-Dungeons-Quiz"
         );
         t.setDaemon(true);
         t.start();
      }
   }

   private static boolean parseAnswers(String json) {
      try {
         JsonObject o = JsonParser.parseString(json).getAsJsonObject();

         for (Entry<String, JsonElement> e : o.entrySet()) {
            if (e.getValue().isJsonArray()) {
               List<String> l = new ArrayList<>();

               for (JsonElement a : e.getValue().getAsJsonArray()) {
                  l.add(a.getAsString());
               }

               ANSWERS.put(e.getKey().trim(), l);
            }
         }

         return !o.entrySet().isEmpty();
      } catch (Exception e) {
         return false;
      }
   }

   static int skyblockYear() {
      return (int)Math.floor((System.currentTimeMillis() - 1560275700000L) / 4.464E8) + 1;
   }

   static void quizChat(String raw) {
      String s = raw.replaceAll("§.", "").trim();
      if (s.startsWith("[STATUE] Oruo the Omniscient:")) {
         if (s.contains("correctly") || s.contains("Yikes") || s.contains("hundred years")) {
            quizLetter = null;
            quizSolutions = List.of();
         }
      } else if (s.endsWith("?") && !s.contains(":")) {
         if (s.equals("What SkyBlock year is it?")) {
            quizSolutions = List.of("Year " + skyblockYear());
         } else {
            List<String> l = ANSWERS.get(s);
            quizSolutions = l == null ? List.of() : l;
         }

         quizLetter = null;
      } else {
         if (s.length() > 2 && (s.charAt(0) == 9424 || s.charAt(0) == 9425 || s.charAt(0) == 9426)) {
            String ans = s.substring(1).trim();

            for (String sol : quizSolutions) {
               if (ans.equalsIgnoreCase(sol.trim())) {
                  quizLetter = String.valueOf(s.charAt(0));
                  quizAnswer = ans;
               }
            }

            if (s.charAt(0) == 9426 && quizLetter != null) {
               String l = quizLetter;
               String a = quizAnswer;
               Minecraft.getInstance().execute(() -> DungeonsClient.msg(Theme.tr("§aQuiz-Antwort: §f", "§aQuiz answer: §f") + l + " " + a));
            }
         }
      }
   }

   static void quizDraw(GuiGraphicsExtractor g, Font f) {
      RoomMatcher.Match m = RoomMatcher.matched("trivia-room");
      String l = quizLetter;
      if (m != null && l != null) {
         int[] rp = switch (l) {
            case "ⓐ" -> new int[]{20, 70, 6};
            case "ⓑ" -> new int[]{15, 70, 9};
            default -> new int[]{10, 70, 6};
         };
         BlockPos p = RoomMatcher.world(m, rp[0], rp[1], rp[2]);
         Minecraft mc = Minecraft.getInstance();
         String key = l + "@" + p.asLong();
         long now = System.currentTimeMillis();
         if (mc.level != null && (!key.equals(quizButtonFor) || quizButton == null && now - quizSearchAt > 500L)) {
            findQuizButton(mc, p);
            quizButtonFor = key;
            quizSearchAt = now;
         }

         if (quizButton != null && mc.level != null) {
            BlockPos b = quizBlock;
            Markers.outline(g, b.getX(), b.getY(), b.getZ(), b.getX() + 1, b.getY() + 1, b.getZ() + 1, -13315175);

            AABB bb;
            try {
               bb = mc.level.getBlockState(quizButton).getShape(mc.level, quizButton).bounds().move(quizButton);
            } catch (Exception e) {
               bb = new AABB(quizButton);
            }

            Markers.outline(g, bb.minX, bb.minY, bb.minZ, bb.maxX, bb.maxY, bb.maxZ, -13315175);
            Markers.label(g, f, b.getX() + 0.5, b.getY() + 1.4, b.getZ() + 0.5, "§a✔ " + l, -13315175);
         } else {
            Markers.outline(g, p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 1, p.getZ() + 1, -13315175);
            Markers.label(g, f, p.getX() + 0.5, p.getY() + 1.4, p.getZ() + 0.5, "§a✔ " + l, -13315175);
         }
      }
   }

   private static void findQuizButton(Minecraft mc, BlockPos around) {
      quizBlock = null;
      quizButton = null;
      double bd = Double.MAX_VALUE;

      for (int dx = -3; dx <= 3; dx++) {
         for (int dy = -2; dy <= 3; dy++) {
            for (int dz = -3; dz <= 3; dz++) {
               BlockPos q = around.offset(dx, dy, dz);
               BlockState st = mc.level.getBlockState(q);
               if (st.getBlock() instanceof ButtonBlock) {
                  double d = q.distSqr(around);
                  if (!(d >= bd)) {
                     bd = d;
                     quizButton = q.immutable();
                     Direction facing = st.getValue(HorizontalDirectionalBlock.FACING);

                     quizBlock = switch ((AttachFace)st.getValue(FaceAttachedHorizontalDirectionalBlock.FACE)) {
                        case FLOOR -> q.below();
                        case CEILING -> q.above();
                        default -> q.relative(facing.getOpposite());
                     };
                  }
               }
            }
         }
      }
   }

   public static String quizInfo() {
      return ANSWERS.size() + Theme.tr(" Quiz-Antworten", " quiz answers");
   }

   private record BState(long boxes, int pc, int pr, int moved, List<int[]> path) {
   }

   private record Lever(String name, int x, int y, int z, int color) {
   }
}
