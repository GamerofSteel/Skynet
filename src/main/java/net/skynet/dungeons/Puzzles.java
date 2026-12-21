package net.skynet.dungeons;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Prices;

public final class Puzzles {
   public static volatile String active = "";
   private static final String[] WEIRDO_TRUTH = new String[]{
      "The reward is not in my chest!",
      "At least one of them is lying, and the reward is not in",
      "My chest doesn't have the reward. We are all telling the truth",
      "My chest has the reward and I'm telling the truth",
      "The reward isn't in any of our chests",
      "Both of them are telling the truth."
   };
   private static volatile String weirdoAnswer = null;
   private static final Set<String> weirdoWrong = new HashSet<>();
   private static volatile Map<String, BlockPos> weirdoChests = new HashMap<>();
   private static final Pattern HP = Pattern.compile("([\\d,]+)/([\\d,]+)\\s*❤");
   private static volatile List<Puzzles.Blaze> blazes = new ArrayList<>();
   private static volatile Boolean blazeHigher = null;
   private static volatile String blazeHow = "";
   private static volatile List<BlockPos[]> beams = new ArrayList<>();
   private static long beamAt = 0L;
   private static final int[] BEAM_COLS = new int[]{-10696449, -37930, -10390, -13315175, -5796870, -24765};
   private static BlockPos beamCreeper = null;
   private static volatile Set<BlockPos> beamDone = new HashSet<>();
   /** Letzte noch nicht feste Paarung; zweimal gleich = fest. */
   private static String beamPending = "";
   private static volatile List<BlockPos> pads = new ArrayList<>();
   private static final Set<BlockPos> usedPads = Collections.synchronizedSet(new HashSet<>());
   private static volatile Set<BlockPos> padCands = new HashSet<>();
   private static double[] lastPos = null;
   private static long padScanAt = 0L;
   private static int padJumps = 0;
   private static volatile List<int[]> icePath = new ArrayList<>();
   private static volatile String iceKey = "";
   private static volatile int iceY = 0;
   private static int budget;

   private Puzzles() {
   }

   static void reset() {
      weirdoAnswer = null;
      weirdoWrong.clear();
      weirdoChests = new HashMap<>();
      blazes = new ArrayList<>();
      beams = new ArrayList<>();
      beamCreeper = null;
      beamPending = "";
      beamDone = new HashSet<>();
      pads = new ArrayList<>();
      usedPads.clear();
      padCands = new HashSet<>();
      padJumps = 0;
      icePath = new ArrayList<>();
      iceKey = "";
      lastPos = null;
      Puzzles2.reset();
      Quiz.refresh();
   }

   private static String room() {
      RoomMatcher.Match m = RoomMatcher.current;
      return m != null && m.matched() && m.name != null ? m.name : "";
   }

   public static void tick(Minecraft mc) {
      if (Config.D.puzzles && Dungeon.inDungeon && mc.level != null && mc.player != null) {
         String r = room();

         active = switch (r) {
            case "three-chests" -> "Three Weirdos";
            case "blaze-room-1-high", "blaze-room-1-low" -> "Higher or Lower";
            case "creeper-room" -> "Creeper Beams";
            case "teleport-pad-room" -> "Teleport Maze";
            case "ice-path" -> "Ice Fill";
            case "boxes-room" -> "Boulder";
            case "ice-silverfish-room" -> "Ice Path";
            case "tic-tac-toe-1" -> "Tic Tac Toe";
            case "water-puzzle" -> "Water Board";
            case "trivia-room" -> "Quiz";
            default -> "";
         };
         boolean blazeRoom = r.startsWith("blaze-room") || active.isEmpty() && !Dungeon.inBoss && puzzleBlazesNearby(mc) >= 6;
         if (blazeRoom) {
            active = "Higher or Lower";
            r = "blaze-room";
         } else {
            blazeReset();
         }

         if (active.isEmpty() && !Dungeon.inBoss) {
            BlockPos feet = mc.player.blockPosition();
            Block at = mc.level.getBlockState(feet).getBlock();
            Block under = mc.level.getBlockState(feet.below()).getBlock();
            if (at != Blocks.END_PORTAL_FRAME && under != Blocks.END_PORTAL_FRAME) {
               if ((under == Blocks.ICE || under == Blocks.PACKED_ICE) && !mobNearby(mc, "Silverfish", 24.0)) {
                  active = "Ice Fill";
                  r = "ice-path";
               } else if (mobNearby(mc, "Creeper", 16.0)) {
                  active = "Creeper Beams";
                  r = "creeper-room";
               }
            } else {
               active = "Teleport Maze";
               r = "teleport-pad-room";
            }
         }

         RoomMatcher.Match rm = RoomMatcher.matched(r);

         try {
            switch (r) {
               case "three-chests":
                  weirdosTick(mc);
                  break;
               case "blaze-room":
                  blazeTick(mc);
                  break;
               case "creeper-room":
                  creeperTick(mc);
                  break;
               case "teleport-pad-room":
                  padsTick(mc);
                  break;
               case "ice-path":
                  iceTick(mc);
                  break;
               case "boxes-room":
                  if (rm != null) {
                     Puzzles2.boulderTick(mc, rm);
                  }
                  break;
               case "ice-silverfish-room":
                  if (rm != null) {
                     Puzzles2.iceTick(mc, rm);
                  }
                  break;
               case "tic-tac-toe-1":
                  if (rm != null) {
                     Puzzles2.tttTick(mc, rm);
                  }
                  break;
               case "water-puzzle":
                  if (rm != null) {
                     Puzzles2.waterTick(mc, rm);
                  }
            }
         } catch (Exception var6) {
         }
      } else {
         active = "";
      }
   }

   public static void fastTick(Minecraft mc) {
      if (mc.player != null) {
         double[] now = new double[]{mc.player.getX(), mc.player.getY(), mc.player.getZ()};
         if (lastPos != null && (room().equals("teleport-pad-room") || "Teleport Maze".equals(active))) {
            double d = Math.sqrt(Math.pow(now[0] - lastPos[0], 2.0) + Math.pow(now[2] - lastPos[2], 2.0));
            if (d > 4.0 && d < 60.0 && (pads.isEmpty() || nearestPad(lastPos) != null && nearestPad(now) != null)) {
               padJump(mc, lastPos, now);
            }
         }

         lastPos = now;
      }
   }

   public static void onChat(String raw) {
      if (Dungeon.inDungeon) {
         Puzzles2.quizChat(raw);
      }

      String s = Theme.clean(raw);
      if (s.startsWith("[NPC] ") && Dungeon.inDungeon && !Dungeon.inBoss) {
         int c = s.indexOf(58);
         if (c < 0) {
            return;
         }

         String name = s.substring(6, c).trim();
         String text = s.substring(c + 1).trim();
         if (name.equals("Mort") || name.isEmpty()) {
            return;
         }

         boolean truth = weirdoTruth(text);
         Minecraft mc = Minecraft.getInstance();
         mc.execute(
            () -> {
               if (mc.level != null && mc.player != null) {
                  BlockPos chest = weirdoChest(mc, name);
                  // Die richtigen Sätze sind eindeutig: auch melden, wenn die Truhe noch nicht geladen ist (weirdosTick findet sie später).
                  if (chest != null || truth) {
                     if (chest != null) {
                        Map<String, BlockPos> m = new HashMap<>(weirdoChests);
                        m.put(name, chest);
                        weirdoChests = m;
                     }

                     if (truth) {
                        if (name.equals(weirdoAnswer)) {
                           return;
                        }

                        weirdoAnswer = name;
                        DungeonsClient.msg(
                           Theme.tr("§aThree Weirdos: §fdie Truhe von §a", "§aThree Weirdos: §fopen §a") + name + Theme.tr(" §fist richtig.", "§f's chest.")
                        );
                     } else {
                        weirdoWrong.add(name);
                     }
                  }
               }
            }
         );
      }
   }

   /** Sagt dieser Satz, dass die eigene Truhe die richtige ist? Hypixel schreibt mal „them's“, mal „them is“. */
   static boolean weirdoTruth(String text) {
      String t = text.replace('’', '\'').replace("them's", "them is");

      for (String a : WEIRDO_TRUTH) {
         if (t.contains(a)) {
            return true;
         }
      }

      return false;
   }

   private static BlockPos weirdoChest(Minecraft mc, String name) {
      for (Entity e : mc.level.entitiesForRendering()) {
         String en = entityName(e);
         if (!(e.distanceToSqr(mc.player) > 576.0) && (en.equals(name) || en.endsWith(" " + name) || en.startsWith(name + " "))) {
            BlockPos chest = nearestChest(mc, e.blockPosition(), 2);
            if (chest == null) {
               chest = nearestChest(mc, e.blockPosition().below(), 2);
            }

            if (chest == null) {
               chest = nearestChest(mc, e.blockPosition().below(2), 2);
            }

            if (chest != null) {
               return chest;
            }
         }
      }

      return null;
   }

   public static void draw(GuiGraphicsExtractor g, Font f) {
      if (!weirdoChests.isEmpty() && !"Three Weirdos".equals(active)) {
         try {
            weirdosDraw(g, f);
         } catch (Exception var5) {
         }
      }

      if (!active.isEmpty()) {
         try {
            switch (active) {
               case "Three Weirdos":
                  weirdosDraw(g, f);
                  break;
               case "Higher or Lower":
                  blazeDraw(g, f);
                  break;
               case "Creeper Beams":
                  creeperDraw(g);
                  break;
               case "Teleport Maze":
                  padsDraw(g, f);
                  break;
               case "Ice Fill":
                  iceDraw(g);
                  break;
               case "Boulder":
                  Puzzles2.boulderDraw(g, f);
                  break;
               case "Ice Path":
                  Puzzles2.iceDraw(g, f);
                  break;
               case "Tic Tac Toe":
                  Puzzles2.tttDraw(g, f);
                  break;
               case "Water Board":
                  Puzzles2.waterDraw(g, f);
                  break;
               case "Quiz":
                  Puzzles2.quizDraw(g, f);
            }
         } catch (Exception var4) {
         }
      }
   }

   private static void weirdosTick(Minecraft mc) {
      Map<String, BlockPos> out = new HashMap<>(weirdoChests);
      Set<String> names = new HashSet<>(weirdoWrong);
      if (weirdoAnswer != null) {
         names.add(weirdoAnswer);
      }

      for (Entity e : mc.level.entitiesForRendering()) {
         String n = entityName(e);
         if (!n.isEmpty() && names.contains(n) && !out.containsKey(n)) {
            BlockPos chest = nearestChest(mc, e.blockPosition(), 3);
            if (chest != null) {
               out.put(n, chest);
            }
         }
      }

      weirdoChests = out;
   }

   static boolean isWeirdoChest(Minecraft mc, BlockPos p) {
      if (!"three-chests".equals(room()) && !weirdoChests.containsValue(p)) {
         for (Entity e : mc.level.getEntitiesOfClass(ArmorStand.class, new AABB(p).inflate(2.5, 3.0, 2.5), a -> a.hasCustomName())) {
            if (e.getCustomName() != null && Theme.clean(e.getCustomName().getString()).contains("CLICK")) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   private static void weirdosDraw(GuiGraphicsExtractor g, Font f) {
      Minecraft mc = Minecraft.getInstance();

      for (Entry<String, BlockPos> e : weirdoChests.entrySet()) {
         BlockPos p = e.getValue();
         if ((mc.player == null || !(p.distToCenterSqr(mc.player.getX(), mc.player.getY(), mc.player.getZ()) > 2304.0))
            && (mc.level == null || mc.level.getBlockEntity(p) instanceof ChestBlockEntity)) {
            boolean right = e.getKey().equals(weirdoAnswer);
            int col = right ? -13315175 : -303249;
            if (Config.D.secretBoxes) {
               Markers.fillBox(g, p.getX() + 0.06, p.getY(), p.getZ() + 0.06, p.getX() + 0.94, p.getY() + 0.88, p.getZ() + 0.94, right ? -12852406 : -53200);
               Markers.tag(
                  g,
                  f,
                  p.getX() + 0.5,
                  p.getY() + 1.3,
                  p.getZ() + 0.5,
                  right ? Theme.tr("§a✔ Richtig", "§a✔ Correct") : Theme.tr("§c✖ Falsch", "§c✖ Wrong"),
                  "§7" + e.getKey()
               );
            } else {
               Markers.outline(g, p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 1, p.getZ() + 1, col);
               if (right) {
                  Markers.label(
                     g, f, p.getX() + 0.5, p.getY() + 1.6, p.getZ() + 0.5, Theme.tr("§a✔ Richtige Truhe §7(", "§a✔ Correct chest §7(") + e.getKey() + ")", col
                  );
               }
            }
         }
      }
   }

   private static void blazeReset() {
      blazeHigher = null;
      blazeHow = "";
   }

   private static int puzzleBlazesNearby(Minecraft mc) {
      int n = 0;

      for (Entity e : mc.level.entitiesForRendering()) {
         Component c = e.getCustomName();
         if (c != null && !(e.distanceToSqr(mc.player) > 1600.0)) {
            String raw = c.getString().replaceAll("§.", "");
            if (raw.contains("Blaze") && HP.matcher(raw).find()) {
               n++;
            }
         }
      }

      return n;
   }

   private static void blazeDirection(Minecraft mc, List<Puzzles.Blaze> l) {
      if (!l.isEmpty() && (blazeHigher == null || blazeHow.startsWith("~"))) {
         List<Double> ys = new ArrayList<>();

         for (Puzzles.Blaze b : l) {
            ys.add(b.e().getY());
         }

         ys.sort(Double::compare);
         double med = ys.get(ys.size() / 2);
         if (Math.abs(med - 69.0) < 1.5) {
            blazeHigher = med >= 69.0;
            blazeHow = "~" + Theme.tr("Blazes auf Bodenhöhe", "blazes at floor level");
         } else {
            blazeHigher = med > 69.0;
            blazeHow = Theme.tr("Blazes ", "blazes ") + (blazeHigher ? Theme.tr("oben", "above floor") : Theme.tr("unten", "below floor"));
         }
      }
   }

   private static void blazeTick(Minecraft mc) {
      List<Entity> real = new ArrayList<>();
      List<Object[]> tags = new ArrayList<>();

      for (Entity e : mc.level.entitiesForRendering()) {
         if (e.isAlive()) {
            if (e.getClass().getSimpleName().contains("Blaze")) {
               real.add(e);
            }

            Component c = e.getCustomName();
            if (c != null) {
               String raw = c.getString().replaceAll("§.", "");
               if (raw.contains("Blaze")) {
                  Matcher m = HP.matcher(raw);
                  if (m.find()) {
                     tags.add(new Object[]{e, Integer.parseInt(m.group(1).replace(",", ""))});
                  }
               }
            }
         }
      }

      List<Puzzles.Blaze> out = new ArrayList<>();

      for (Object[] t : tags) {
         Entity tag = (Entity)t[0];
         Entity body = tag;
         double bd = 9.0;

         for (Entity r : real) {
            double d = Math.pow(r.getX() - tag.getX(), 2.0) + Math.pow(r.getZ() - tag.getZ(), 2.0) + Math.pow(r.getY() - (tag.getY() - 2.0), 2.0);
            if (d < bd) {
               bd = d;
               body = r;
            }
         }

         out.add(new Puzzles.Blaze(body, (Integer)t[1]));
      }

      blazeDirection(mc, out);
      boolean higher = blazeHigher == null || blazeHigher;
      out.sort((a, b) -> higher ? Integer.compare(a.hp(), b.hp()) : Integer.compare(b.hp(), a.hp()));
      blazes = out;
   }

   private static void blazeDraw(GuiGraphicsExtractor g, Font f) {
      List<Puzzles.Blaze> l = blazes;
      int[] cols = new int[]{-13315175, -10390, -24765};
      String mode = blazeHigher == null
         ? Theme.tr("§7Richtung wird erkannt…", "§7detecting direction…")
         : (blazeHigher ? Theme.tr("§b▲ Niedrigste zuerst", "§b▲ Lowest first") : Theme.tr("§6▼ Höchste zuerst", "§6▼ Highest first"));
      if (Config.D.secretBoxes) {
         for (int i = 0; i < Math.min(2, l.size()); i++) {
            Entity e = l.get(i).e();
            AABB b = e.getBoundingBox().inflate(0.1);
            String hp = Prices.coins(l.get(i).hp()) + " ❤";
            if (i == 0) {
               Markers.fillBox(g, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, -12852406);
               Markers.tag(
                  g,
                  f,
                  e.getX(),
                  b.maxY + 0.5,
                  e.getZ(),
                  "§a1 - " + Theme.tr("Schlagen", "Hit"),
                  "§e" + hp + " §8· " + (blazeHigher == null ? "§7?" : (blazeHigher ? "§b▲" : "§6▼"))
               );
            } else {
               Markers.outline(g, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, -11717);
               Markers.tag(g, f, e.getX(), b.maxY + 0.5, e.getZ(), "§e2 - " + Theme.tr("Danach", "Next"), "§7" + hp);
               Entity p = l.get(0).e();
               Markers.wline(g, p.getX(), p.getY() + 0.9, p.getZ(), e.getX(), e.getY() + 0.9, e.getZ(), 1, -1862282693);
            }
         }
      } else {
         for (int i = 0; i < Math.min(3, l.size()); i++) {
            Entity e = l.get(i).e();
            AABB b = e.getBoundingBox();
            Markers.outline(g, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, cols[i]);
            if (i == 0) {
               Markers.label(g, f, e.getX(), b.maxY + 1.3, e.getZ(), mode + " §8(" + blazeHow.replace("~", "") + ")", cols[0]);
            }

            Markers.label(
               g, f, e.getX(), b.maxY + 0.6, e.getZ(), (i == 0 ? "§a§l1 " : "§e" + (i + 1) + " ") + "§7" + Prices.coins(l.get(i).hp()) + " ❤", cols[i]
            );
            if (i > 0) {
               Entity p = l.get(i - 1).e();
               Markers.wline(g, p.getX(), p.getY() + 0.9, p.getZ(), e.getX(), e.getY() + 0.9, e.getZ(), 1, Theme.alpha(cols[i], 176));
            }
         }
      }
   }

   private static void creeperTick(Minecraft mc) {
      if (System.currentTimeMillis() - beamAt >= 500L) {
         beamAt = System.currentTimeMillis();
         // Feste Loesung: bleibt, bis man den Raum verlaesst (> 40 Bloecke) oder der Run neu startet.
         if (beamCreeper != null && !beams.isEmpty()) {
            if (mc.player.blockPosition().distSqr(beamCreeper) > 1600.0) {
               beams = new ArrayList<>();
               beamDone = new HashSet<>();
               beamCreeper = null;
               beamPending = "";
            } else {
               Set<BlockPos> done = new HashSet<>();
               for (BlockPos[] b : beams) {
                  if (mc.level.getBlockState(b[0]).getBlock() != Blocks.SEA_LANTERN || mc.level.getBlockState(b[1]).getBlock() != Blocks.SEA_LANTERN) {
                     done.add(b[0]);
                  }
               }
               beamDone = done;
            }
            return;
         }

         Entity creeper = null;
         double best = 400.0;

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof Creeper) {
               double d = e.distanceToSqr(mc.player);
               if (d < best) {
                  best = d;
                  creeper = e;
               }
            }
         }

         if (creeper == null) {
            if (mc.player.blockPosition().distSqr(beamCreeper == null ? BlockPos.ZERO : beamCreeper) > 1600.0) {
               beams = new ArrayList<>();
               beamCreeper = null;
            }
         } else {
            BlockPos c = creeper.blockPosition();
            {
               AABB box = creeper.getBoundingBox().inflate(0.15);
               double cx = creeper.getX();
               double cy = creeper.getY() + 0.85;
               double cz = creeper.getZ();
               List<BlockPos> lan = new ArrayList<>();

               for (int dx = -16; dx <= 16; dx++) {
                  for (int dz = -16; dz <= 16; dz++) {
                     for (int dy = -6; dy <= 16; dy++) {
                        BlockPos p = c.offset(dx, dy, dz);
                        if (mc.level.getBlockState(p).getBlock() == Blocks.SEA_LANTERN) {
                           lan.add(p);
                        }
                     }
                  }
               }

               if (lan.size() >= 2) {
                  List<Object[]> cand = new ArrayList<>();

                  for (int i = 0; i < lan.size(); i++) {
                     for (int j = i + 1; j < lan.size(); j++) {
                        BlockPos a = lan.get(i);
                        BlockPos b = lan.get(j);
                        if (!((a.getX() + 0.5 - cx) * (b.getX() + 0.5 - cx) + (a.getZ() + 0.5 - cz) * (b.getZ() + 0.5 - cz) >= 0.0)
                           && !box.clip(Vec3.atCenterOf(a), Vec3.atCenterOf(b)).isEmpty()) {
                           cand.add(new Object[]{segDist(a, b, cx, cy, cz), a, b});
                        }
                     }
                  }

                  cand.sort((ax, bx) -> Double.compare((Double)ax[0], (Double)bx[0]));
                  Set<BlockPos> used = new HashSet<>();
                  List<BlockPos[]> out = new ArrayList<>();

                  for (Object[] o : cand) {
                     BlockPos a = (BlockPos)o[1];
                     BlockPos b = (BlockPos)o[2];
                     if (!used.contains(a) && !used.contains(b)) {
                        used.add(a);
                        used.add(b);
                        out.add(new BlockPos[]{a, b});
                     }
                  }

                  beams = out;
                  beamDone = new HashSet<>();
                  // Fest bei >= 4 Paaren sofort, sonst wenn die Paarung zweimal hintereinander gleich ist (Teil schon geloest).
                  String k = beamKey(out);
                  beamCreeper = !out.isEmpty() && (out.size() >= 4 || k.equals(beamPending)) ? c : null;
                  beamPending = k;
               }
            }
         }
      }
   }

   static String beamKey(List<BlockPos[]> l) {
      StringBuilder sb = new StringBuilder();
      for (BlockPos[] b : l) {
         sb.append(b[0].asLong()).append('-').append(b[1].asLong()).append(';');
      }
      return sb.toString();
   }

   private static double segDist(BlockPos a, BlockPos b, double px, double py, double pz) {
      double ax = a.getX() + 0.5;
      double ay = a.getY() + 0.5;
      double az = a.getZ() + 0.5;
      double bx = b.getX() + 0.5;
      double by = b.getY() + 0.5;
      double bz = b.getZ() + 0.5;
      double vx = bx - ax;
      double vy = by - ay;
      double vz = bz - az;
      double wx = px - ax;
      double wy = py - ay;
      double wz = pz - az;
      double t = Math.max(0.0, Math.min(1.0, (wx * vx + wy * vy + wz * vz) / (vx * vx + vy * vy + vz * vz)));
      double qx = ax + vx * t - px;
      double qy = ay + vy * t - py;
      double qz = az + vz * t - pz;
      return Math.sqrt(qx * qx + qy * qy + qz * qz);
   }

   private static void creeperDraw(GuiGraphicsExtractor g) {
      List<BlockPos[]> l = beams;
      Set<BlockPos> done = beamDone;

      for (int i = 0; i < l.size(); i++) {
         int col = BEAM_COLS[i % BEAM_COLS.length];
         BlockPos a = l.get(i)[0];
         BlockPos b = l.get(i)[1];
         if (!done.contains(a)) {
            Markers.outline(g, a.getX(), a.getY(), a.getZ(), a.getX() + 1, a.getY() + 1, a.getZ() + 1, col);
            Markers.outline(g, b.getX(), b.getY(), b.getZ(), b.getX() + 1, b.getY() + 1, b.getZ() + 1, col);
            Markers.wline(g, a.getX() + 0.5, a.getY() + 0.5, a.getZ() + 0.5, b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 2, Theme.alpha(col, 192));
         }
      }
   }

   private static void padsTick(Minecraft mc) {
      long now = System.currentTimeMillis();
      if (now - padScanAt >= (pads.size() >= 20 ? 3000 : 1000)) {
         padScanAt = now;
         List<BlockPos> out = new ArrayList<>();
         BlockPos c = mc.player.blockPosition();

         for (int dx = -34; dx <= 34; dx++) {
            for (int dz = -34; dz <= 34; dz++) {
               for (int dy = -3; dy <= 3; dy++) {
                  BlockPos p = c.offset(dx, dy, dz);
                  if (mc.level.getBlockState(p).getBlock() == Blocks.END_PORTAL_FRAME && Secrets.inRoom(p.getX() + 0.5, p.getZ() + 0.5)) {
                     out.add(p.immutable());
                  }
               }
            }
         }

         if (out.size() >= pads.size()) {
            pads = out;
         }
      }
   }

   private static void padJump(Minecraft mc, double[] from, double[] to) {
      BlockPos a = nearestPad(from);
      BlockPos b = nearestPad(to);
      if (a != null) {
         usedPads.add(a);
      }

      if (b != null) {
         usedPads.add(b);
      }

      double yaw = Math.toRadians(mc.player.getYRot());
      double fx = -Math.sin(yaw);
      double fz = Math.cos(yaw);
      Set<BlockPos> now = new HashSet<>();

      for (BlockPos p : pads) {
         if (!usedPads.contains(p)) {
            double dx = p.getX() + 0.5 - to[0];
            double dz = p.getZ() + 0.5 - to[2];
            double len = Math.hypot(dx, dz);
            if (!(len < 3.0)) {
               double cos = (dx * fx + dz * fz) / len;
               if (cos > Math.cos(Math.toRadians(6.0))) {
                  now.add(p);
               }
            }
         }
      }

      Set<BlockPos> prev = padCands;
      Set<BlockPos> inter = new HashSet<>(prev);
      inter.retainAll(now);
      padCands = !prev.isEmpty() && !inter.isEmpty() ? inter : now;
      padCands.removeIf(usedPads::contains);
      padJumps++;
   }

   private static BlockPos nearestPad(double[] p) {
      BlockPos best = null;
      double bd = 6.25;

      for (BlockPos b : pads) {
         double d = Math.pow(b.getX() + 0.5 - p[0], 2.0) + Math.pow(b.getZ() + 0.5 - p[2], 2.0);
         if (d < bd) {
            bd = d;
            best = b;
         }
      }

      return best;
   }

   private static void padsDraw(GuiGraphicsExtractor g, Font f) {
      synchronized (usedPads) {
         for (BlockPos p : usedPads) {
            Markers.outline(g, p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 0.8, p.getZ() + 1, -303249);
         }
      }

      Set<BlockPos> c = padCands;
      boolean sure = c.size() == 1;

      for (BlockPos p : c) {
         int col = sure ? -13315175 : -10390;
         Markers.outline(g, p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 0.8, p.getZ() + 1, col);
         if (sure) {
            Markers.label(g, f, p.getX() + 0.5, p.getY() + 1.6, p.getZ() + 0.5, Theme.tr("§a§l✔ Dieses Pad", "§a§l✔ This pad"), col);
            Markers.wline(g, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, p.getX() + 0.5, p.getY() + 12, p.getZ() + 0.5, 3, Theme.alpha(col, 144));
         }
      }

      if (!sure && c.size() > 1) {
         BlockPos p = c.iterator().next();
         Markers.label(g, f, p.getX() + 0.5, p.getY() + 1.6, p.getZ() + 0.5, "§e" + c.size() + Theme.tr(" mögliche Pads", " possible pads"), -10390);
      }
   }

   private static void iceTick(Minecraft mc) {
      BlockPos feet = mc.player.blockPosition();
      int y = feet.getY() - 1;
      Block under = mc.level.getBlockState(new BlockPos(feet.getX(), y, feet.getZ())).getBlock();
      if (under != Blocks.ICE && under != Blocks.PACKED_ICE) {
         icePath = new ArrayList<>();
         iceKey = "";
      } else {
         Set<Long> ice = new HashSet<>();
         ArrayDeque<int[]> q = new ArrayDeque<>();
         Set<Long> seen = new HashSet<>();
         q.add(new int[]{feet.getX(), feet.getZ()});
         seen.add(key(feet.getX(), feet.getZ()));

         while (!q.isEmpty() && seen.size() < 200) {
            int[] c = q.poll();

            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
               int nx = c[0] + d[0];
               int nz = c[1] + d[1];
               long k = key(nx, nz);
               if (!seen.contains(k)
                  && mc.level.getBlockState(new BlockPos(nx, y, nz)).getBlock() == Blocks.ICE
                  && mc.level.getBlockState(new BlockPos(nx, y + 1, nz)).isAir()) {
                  seen.add(k);
                  ice.add(k);
                  q.add(new int[]{nx, nz});
               }
            }
         }

         String k = feet.getX() + "," + feet.getZ() + ":" + ice.size();
         if (!k.equals(iceKey)) {
            iceKey = k;
            iceY = y + 1;
            List<int[]> path = new ArrayList<>();
            path.add(new int[]{feet.getX(), feet.getZ()});
            budget = 60000;
            icePath = ice.isEmpty() ? new ArrayList<>() : (dfs(path, ice) ? path : new ArrayList<>());
         }
      }
   }

   private static long key(int x, int z) {
      return (long)x << 32 | z & 4294967295L;
   }

   private static boolean dfs(List<int[]> path, Set<Long> left) {
      if (left.isEmpty()) {
         return true;
      }

      if (--budget < 0) {
         return false;
      }

      int[] c = path.get(path.size() - 1);
      List<int[]> next = new ArrayList<>();

      for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
         int nx = c[0] + d[0];
         int nz = c[1] + d[1];
         if (left.contains(key(nx, nz))) {
            next.add(new int[]{nx, nz, degree(nx, nz, left)});
         }
      }

      next.sort((a, b) -> Integer.compare(a[2], b[2]));

      for (int[] n : next) {
         long k = key(n[0], n[1]);
         left.remove(k);
         path.add(new int[]{n[0], n[1]});
         if (dfs(path, left)) {
            return true;
         }

         path.remove(path.size() - 1);
         left.add(k);
      }

      return false;
   }

   private static int degree(int x, int z, Set<Long> left) {
      int n = 0;

      for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
         if (left.contains(key(x + d[0], z + d[1]))) {
            n++;
         }
      }

      return n;
   }

   private static void iceDraw(GuiGraphicsExtractor g) {
      List<int[]> p = icePath;

      for (int i = 1; i < p.size(); i++) {
         int[] a = p.get(i - 1);
         int[] b = p.get(i);
         Markers.wline(g, a[0] + 0.5, iceY + 0.05, a[1] + 0.5, b[0] + 0.5, iceY + 0.05, b[1] + 0.5, 2, Theme.alpha(i < 2 ? -1 : -10696449, 224));
      }
   }

   private static boolean mobNearby(Minecraft mc, String cls, double r) {
      for (Entity e : mc.level.entitiesForRendering()) {
         if (e.isAlive() && e.getClass().getSimpleName().contains(cls) && e.distanceToSqr(mc.player) < r * r) {
            return true;
         }
      }

      return false;
   }

   private static String entityName(Entity e) {
      try {
         Component c = e.getCustomName();
         String s = c != null ? c.getString() : e.getName().getString();
         return Theme.clean(s);
      } catch (Exception ex) {
         return "";
      }
   }

   private static BlockPos nearestChest(Minecraft mc, BlockPos around, int r) {
      BlockPos best = null;
      double bd = Double.MAX_VALUE;

      for (int cx = around.getX() - r >> 4; cx <= around.getX() + r >> 4; cx++) {
         for (int cz = around.getZ() - r >> 4; cz <= around.getZ() + r >> 4; cz++) {
            LevelChunk ch = mc.level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false);
            if (ch != null) {
               for (BlockEntity be : ch.getBlockEntities().values()) {
                  if (be instanceof ChestBlockEntity) {
                     BlockPos p = be.getBlockPos();
                     double d = p.distSqr(around);
                     if (d <= r * r + 2 && d < bd) {
                        bd = d;
                        best = p;
                     }
                  }
               }
            }
         }
      }

      return best;
   }

   private record Blaze(Entity e, int hp) {
   }
}
