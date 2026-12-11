package net.skynet.dungeons;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class Secrets {
   private static final UUID ESSENCE_ID = UUID.fromString("e0f3e929-869e-3dca-9504-54c666ee6f23");
   private static final UUID KEY_ID = UUID.fromString("fed95410-aba1-39df-9b95-1d4f361eb66e");
   public static volatile List<Secrets.Secret> list = new ArrayList<>();
   public static volatile Set<Long> roomCells = new HashSet<>();
   public static volatile String entityInfo = "";
   public static volatile String roomSource = "";
   private static final Set<BlockPos> CLICKED = new HashSet<>();
   public static final Map<Integer, int[]> ROOM_COUNTS = new HashMap<>();
   public static final List<String> SKULL_DEBUG = new ArrayList<>();
   private static Map<BlockPos, String> lastSkulls = new HashMap<>();
   private static volatile long learnUntil = 0L;
   private static volatile boolean sureEssence = false;
   private static volatile BlockPos lastClicked = null;
   private static volatile long lastClickedAt = 0L;
   private static final Set<String> DONE = Collections.synchronizedSet(new HashSet<>());
   private static final Map<String, Long> SEEN = new ConcurrentHashMap<>();
   private static final Map<String, Long> NEAR = new ConcurrentHashMap<>();
   private static int lastFound = -1;
   private static int newlyDone = 0;
   private static long creditAt = 0L;
   private static String lastRoom = "";

   private Secrets() {
   }

   static void reset() {
      list = new ArrayList<>();
      roomCells = new HashSet<>();
      synchronized (CLICKED) {
         CLICKED.clear();
      }

      synchronized (ROOM_COUNTS) {
         ROOM_COUNTS.clear();
      }

      lastSkulls = new HashMap<>();
      sureEssence = false;
      DONE.clear();
      SEEN.clear();
      NEAR.clear();
      lastFound = -1;
      newlyDone = 0;
      lastRoom = "";
   }

   public static void onUse(BlockPos pos) {
      if (Dungeon.inDungeon) {
         synchronized (CLICKED) {
            CLICKED.add(pos.immutable());
         }

         lastClicked = pos.immutable();
         lastClickedAt = System.currentTimeMillis();
      }
   }

   static void onChestAlreadySearched() {
   }

   static void onChestLocked() {
      BlockPos p = lastClicked;
      if (p != null && System.currentTimeMillis() - lastClickedAt <= 2000L) {
         synchronized (CLICKED) {
            CLICKED.remove(p);
         }

         lastClicked = null;
      }
   }

   static void onEssenceFound() {
      learnUntil = System.currentTimeMillis() + 3000L;
   }

   static void onRoomCount(int found, int total) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         int g = DungeonMap.group(Dungeon.cellX(mc.player.getX()), Dungeon.cellZ(mc.player.getZ()));
         if (g >= 0) {
            synchronized (ROOM_COUNTS) {
               ROOM_COUNTS.put(g, new int[]{found, total});
            }
         }
      }
   }

   public static boolean roomDone() {
      return Dungeon.roomCountFresh() && Dungeon.roomTotal > 0 && Dungeon.roomFound >= Dungeon.roomTotal;
   }

   private static long ck(int x, int z) {
      return (long)x << 32 | z & 4294967295L;
   }

   public static boolean inRoom(double x, double z) {
      return roomCells.contains(ck(Dungeon.cellX(x), Dungeon.cellZ(z)));
   }

   private static Set<Long> currentRoom(int pcx, int pcz) {
      Set<Long> s = new HashSet<>();
      List<int[]> fromMap = Minimap.roomCells(pcx, pcz);
      if (fromMap != null && !fromMap.isEmpty()) {
         roomSource = Theme.tr("Karte", "map");

         for (int[] c : fromMap) {
            s.add(ck(c[0], c[1]));
         }

         return s;
      } else {
         if (DungeonMap.group(pcx, pcz) < 0) {
            roomSource = Theme.tr("Feld", "cell");
            s.add(ck(pcx, pcz));
            return s;
         }

         roomSource = "Scan";

         for (int[] c : DungeonMap.roomCells(pcx, pcz)) {
            s.add(ck(c[0], c[1]));
         }

         return s;
      }
   }

   public static void fastTick(Minecraft mc) {
      if (mc.level != null && !list.isEmpty()) {
         boolean changed = false;
         List<Secrets.Secret> keep = new ArrayList<>(list.size());

         for (Secrets.Secret s : list) {
            boolean drop = false;
            if (s.pos() != null && !s.collected()) {
               BlockEntity be = mc.level.getBlockEntity(s.pos());
               if (s.kind() != Secrets.Kind.CHEST && s.kind() != Secrets.Kind.MIMIC) {
                  if ((s.kind() == Secrets.Kind.ESSENCE || s.kind() == Secrets.Kind.KEY || s.kind() == Secrets.Kind.SKULL)
                     && !(be instanceof SkullBlockEntity)
                     && mc.level.hasChunkAt(s.pos())
                     && (s.data() == null || SEEN.containsKey(s.data()) && skullNear(mc, s.pos()) == null)) {
                     drop = true;
                     if (s.data() != null) {
                        if (DONE.add(s.data())) {
                           credit();
                        }
                     } else {
                        RunStats.creditSecret(s.pos(), "wither", 6.0);
                     }
                  }
               } else if (be instanceof ChestBlockEntity c && c.getOpenNess(0.0F) > 0.02F) {
                  onUse(s.pos());
                  drop = true;
                  if (s.data() == null) {
                     RunStats.creditSecret(s.pos(), "chest", 6.0);
                  }
               }
            }

            if (s.gone() && s.data() == null) {
               drop = true;
               RunStats.creditSecret(
                  BlockPos.containing(s.ent().getX(), s.ent().getY(), s.ent().getZ()),
                  s.kind() == Secrets.Kind.BAT ? "bat" : "item",
                  s.kind() == Secrets.Kind.BAT ? 12.0 : 4.0
               );
            }

            if (drop) {
               changed = true;
            } else {
               keep.add(s);
            }
         }

         if (changed) {
            list = renumber(keep, mc);
         }
      }
   }

   public static void tick(Minecraft mc) {
      if (Dungeon.inDungeon && Config.D.secrets && mc.level != null && mc.player != null) {
         int pcx = Dungeon.cellX(mc.player.getX());
         int pcz = Dungeon.cellZ(mc.player.getZ());
         if (Dungeon.inGrid(pcx, pcz) && !Dungeon.inBoss) {
            Set<Long> cells = currentRoom(pcx, pcz);
            if (Config.D.secretsNearbyRooms) {
               for (int i = 0; i < 6; i++) {
                  for (int j = 0; j < 6; j++) {
                     if (DungeonMap.isRoom(i, j) && Math.abs(i - pcx) + Math.abs(j - pcz) <= 1) {
                        cells.add(ck(i, j));
                     }
                  }
               }
            }

            roomCells = cells;
            double px = mc.player.getX();
            double py = mc.player.getY();
            double pz = mc.player.getZ();
            List<Secrets.Secret> out = new ArrayList<>();
            List<String> dbg = new ArrayList<>();
            Set<BlockPos> seenChests = new HashSet<>();
            Map<BlockPos, String> skulls = new HashMap<>();
            Set<BlockPos> clicked;
            synchronized (CLICKED) {
               clicked = new HashSet<>(CLICKED);
            }

            boolean done = roomDone();
            RoomMatcher.Match rm = RoomMatcher.current;
            if (rm != null && rm.matched() && !rm.secrets.isEmpty()) {
               list = dataRoute(mc, rm, clicked, done);
               entityInfo = Theme.tr("Raum erkannt: ", "Room matched: ")
                  + (rm.display != null ? rm.display : rm.name)
                  + " · "
                  + rm.secrets.size()
                  + Theme.tr(" Einträge", " entries");
               lastSkulls = new HashMap<>();
            } else {
               Set<Long> chunks = new HashSet<>();

               for (long c : cells) {
                  int cx = (int)(c >> 32);
                  int cz = (int)c;
                  int x0 = -200 + cx * 32;
                  int z0 = -200 + cz * 32;

                  for (int a = x0 >> 4; a <= x0 + 31 >> 4; a++) {
                     for (int b = z0 >> 4; b <= z0 + 31 >> 4; b++) {
                        chunks.add(ck(a, b));
                     }
                  }
               }

               List<Object[]> guess = new ArrayList<>();

               label276:
               for (long c : chunks) {
                  LevelChunk ch = mc.level.getChunkSource().getChunk((int)(c >> 32), (int)c, ChunkStatus.FULL, false);
                  if (ch != null) {
                     Iterator var53 = new ArrayList<>(ch.getBlockEntities().values()).iterator();

                     while (true) {
                        Secrets.Kind k;
                        boolean got;
                        BlockPos p;
                        double d;
                        while (true) {
                           if (!var53.hasNext()) {
                              continue label276;
                           }

                           BlockEntity be = (BlockEntity)var53.next();
                           p = be.getBlockPos();
                           if (inRoom(p.getX() + 0.5, p.getZ() + 0.5)) {
                              d = Math.sqrt(p.distToCenterSqr(px, py, pz));
                              k = null;
                              got = clicked.contains(p);
                              if (!(be instanceof ChestBlockEntity) || !Puzzles.isWeirdoChest(mc, p)) {
                                 if (be instanceof ChestBlockEntity chest) {
                                    boolean twin = false;

                                    for (BlockPos o : new BlockPos[]{p.east(), p.west(), p.north(), p.south()}) {
                                       if (seenChests.contains(o)) {
                                          twin = true;
                                       }

                                       if (clicked.contains(o)) {
                                          got = true;
                                       }
                                    }

                                    seenChests.add(p);
                                    if (twin) {
                                       continue;
                                    }

                                    k = be instanceof TrappedChestBlockEntity && Dungeon.floorNum() >= 6 ? Secrets.Kind.MIMIC : Secrets.Kind.CHEST;

                                    try {
                                       if (chest.getOpenNess(0.0F) > 0.02F) {
                                          got = true;
                                          onUse(p);
                                       }
                                    } catch (Exception var39) {
                                    }
                                    break;
                                 }

                                 if (!(be instanceof SkullBlockEntity sk)) {
                                    break;
                                 }

                                 String[] pr = profile(sk);
                                 skulls.put(p, pr[1]);
                                 if (!pr[0].equals(ESSENCE_ID.toString()) && (!Config.D.essenceTex.contains(pr[1]) || pr[1].isEmpty())) {
                                    if (pr[0].equals(KEY_ID.toString())) {
                                       k = Secrets.Kind.KEY;
                                    } else if (Config.D.allSkulls) {
                                       k = Secrets.Kind.SKULL;
                                    } else if (!pr[1].isEmpty() && mc.level.getBlockState(p).getBlock() == Blocks.PLAYER_HEAD) {
                                       guess.add(new Object[]{p, d});
                                    }
                                 } else {
                                    k = Secrets.Kind.ESSENCE;
                                    sureEssence = true;
                                 }

                                 if (d < 12.0 && dbg.size() < 10) {
                                    dbg.add(p.getX() + " " + p.getY() + " " + p.getZ() + " §8id " + pr[0] + " tex " + pr[1]);
                                 }
                                 break;
                              }
                           }
                        }

                        if (k != null && (!got && !done || Config.D.showCollected)) {
                           out.add(new Secrets.Secret(k, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, k.label, got || done, d, null, p.immutable(), 0, null));
                        }
                     }
                  }
               }

               learn(skulls);
               int items = 0;
               int bats = 0;
               int all = 0;

               try {
                  for (Entity e : mc.level.entitiesForRendering()) {
                     all++;

                     try {
                        if (e != mc.player && !e.isRemoved()) {
                           boolean item = e instanceof ItemEntity && secretItem(mc, e);
                           boolean bat = !item && (e instanceof Bat || "bat".equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath()));
                           if ((item || bat) && inRoom(e.getX(), e.getZ())) {
                              double d = Math.sqrt(e.distanceToSqr(px, py, pz));
                              if (item) {
                                 items++;
                                 String n = Theme.clean(((ItemEntity)e).getItem().getHoverName().getString());
                                 out.add(
                                    new Secrets.Secret(
                                       Secrets.Kind.ITEM,
                                       e.getX(),
                                       e.getY() + 0.3,
                                       e.getZ(),
                                       n.isEmpty() ? Secrets.Kind.ITEM.label : n,
                                       false,
                                       d,
                                       e,
                                       null,
                                       0,
                                       null
                                    )
                                 );
                              } else if (e.isAlive()) {
                                 bats++;
                                 out.add(
                                    new Secrets.Secret(Secrets.Kind.BAT, e.getX(), e.getY() + 0.4, e.getZ(), Secrets.Kind.BAT.label, false, d, e, null, 0, null)
                                 );
                              }
                           }
                        }
                     } catch (Exception var41) {
                     }
                  }
               } catch (Exception var42) {
               }

               entityInfo = all
                  + " Entities · "
                  + items
                  + " Items · "
                  + bats
                  + " Bats · "
                  + Theme.tr("Raum aus ", "room from ")
                  + roomSource
                  + " ("
                  + cells.size()
                  + Theme.tr(" Felder)", " cells)");
               list = renumber(out, mc);
               synchronized (SKULL_DEBUG) {
                  SKULL_DEBUG.clear();
                  SKULL_DEBUG.addAll(dbg);
               }
            }
         } else {
            list = new ArrayList<>();
         }
      } else {
         list = new ArrayList<>();
      }
   }

   private static Secrets.Kind kindOf(String cat) {
      return switch (cat) {
         case "chest" -> Secrets.Kind.CHEST;
         case "item" -> Secrets.Kind.ITEM;
         case "bat" -> Secrets.Kind.BAT;
         case "wither" -> Secrets.Kind.ESSENCE;
         case "key" -> Secrets.Kind.KEY;
         case "entrance" -> Secrets.Kind.ENTRANCE;
         case "superboom" -> Secrets.Kind.SUPERBOOM;
         case "stonk" -> Secrets.Kind.STONK;
         case "lever" -> Secrets.Kind.LEVER;
         case "aotv" -> Secrets.Kind.AOTV;
         case "pearl" -> Secrets.Kind.PEARL;
         default -> Secrets.Kind.SKULL;
      };
   }

   private static List<Secrets.Secret> dataRoute(Minecraft mc, RoomMatcher.Match rm, Set<BlockPos> clicked, boolean roomDone) {
      double px = mc.player.getX();
      double py = mc.player.getY();
      double pz = mc.player.getZ();
      List<Entity> items = new ArrayList<>();
      List<Entity> allBats = new ArrayList<>();

      try {
         for (Entity e : mc.level.entitiesForRendering()) {
            if (!e.isRemoved()) {
               if (e instanceof ItemEntity) {
                  if (inRoom(e.getX(), e.getZ()) && secretItem(mc, e)) {
                     items.add(e);
                  }
               } else if (e.isAlive() && (e instanceof Bat || "bat".equals(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath()))) {
                  allBats.add(e);
               }
            }
         }
      } catch (Exception var34) {
      }

      List<Entity> bats = new ArrayList<>();

      for (Entity b : allBats) {
         boolean mine = inRoom(b.getX(), b.getZ());
         if (!mine) {
            for (RoomMatcher.DataSecret s : rm.secrets) {
               if (s.category().equals("bat") && s.pos().distToCenterSqr(b.getX(), b.getY(), b.getZ()) < 400.0) {
                  mine = true;
                  break;
               }
            }
         }

         if (mine) {
            bats.add(b);
         }
      }

      List<RoomMatcher.DataSecret> openBats = new ArrayList<>();

      for (RoomMatcher.DataSecret s : rm.secrets) {
         if (s.category().equals("bat") && !roomDone && !DONE.contains(rm.name + "|" + s.index())) {
            openBats.add(s);
         }
      }

      Set<String> batGone = new HashSet<>();
      if (!openBats.isEmpty() && bats.size() < openBats.size()) {
         boolean everSeen = false;

         for (RoomMatcher.DataSecret s : openBats) {
            if (SEEN.containsKey(rm.name + "|" + s.index())) {
               everSeen = true;
            }
         }

         double pd = Double.MAX_VALUE;

         for (RoomMatcher.DataSecret s : openBats) {
            pd = Math.min(pd, Math.sqrt(s.pos().distToCenterSqr(px, py, pz)));
         }

         if (everSeen && pd < 32.0) {
            List<RoomMatcher.DataSecret> byFar = new ArrayList<>(openBats);
            byFar.sort((a, b) -> Double.compare(batDist(bats, b.pos()), batDist(bats, a.pos())));

            for (int k = 0; k < openBats.size() - bats.size(); k++) {
               batGone.add(rm.name + "|" + byFar.get(k).index());
            }
         }
      }

      Set<Integer> openNums = new HashSet<>();

      for (RoomMatcher.DataSecret s : rm.secrets) {
         if (s.main()) {
            String key = rm.name + "|" + s.index();
            boolean d = roomDone || DONE.contains(key);
            if (!d) {
               BlockPos p = s.pos();
               double dist = Math.sqrt(p.distToCenterSqr(px, py, pz));
               long now = System.currentTimeMillis();
               switch (s.category()) {
                  case "chest":
                     boolean got = false;

                     for (BlockPos q : new BlockPos[]{p, p.east(), p.west(), p.north(), p.south()}) {
                        if (clicked.contains(q)) {
                           got = true;
                        }

                        if (mc.level.getBlockEntity(q) instanceof ChestBlockEntity c && c.getOpenNess(0.0F) > 0.02F) {
                           got = true;
                        }
                     }

                     if (got) {
                        d = true;
                     }
                     break;
                  case "wither":
                  case "key":
                     if (mc.level.hasChunkAt(p)) {
                        if (skullNear(mc, p) != null) {
                           SEEN.put(key, now);
                           NEAR.remove(key);
                        } else {
                           d = goneOrChecked(key, dist, 48.0, now);
                        }
                     }
                     break;
                  case "item":
                     if (near(items, p, 4.0) != null) {
                        SEEN.put(key, now);
                        NEAR.remove(key);
                     } else {
                        d = goneOrChecked(key, dist, 24.0, now);
                     }
                     break;
                  case "bat":
                     if (batGone.contains(key)) {
                        d = true;
                     } else if (!bats.isEmpty()) {
                        SEEN.put(key, now);
                        NEAR.remove(key);
                     } else if (!SEEN.containsKey(key)) {
                        d = goneOrChecked(key, dist, 20.0, now);
                     }
               }

               if (d && DONE.add(key)) {
                  credit();
                  String var70;
                  String var10001 = var70 = s.category();

                  RunStats.creditSecret(p, var10001, switch (var70) {
                     case "item" -> 4.0;
                     case "bat" -> 16.0;
                     default -> 6.0;
                  });
               }
            }

            if (!d) {
               for (int n : s.num()) {
                  openNums.add(n);
               }
            }
         }
      }

      if (!rm.name.equals(lastRoom)) {
         lastRoom = rm.name;
         lastFound = -1;
         newlyDone = 0;
      }

      if (System.currentTimeMillis() - creditAt > 6000L) {
         newlyDone = 0;
      }

      if (Dungeon.roomCountFresh() && Dungeon.roomFound >= 0) {
         int found = Dungeon.roomFound;
         if (lastFound >= 0 && found > lastFound && !roomDone) {
            int rise = found - lastFound;
            int use = Math.min(rise, newlyDone);
            newlyDone -= use;
            int missing = rise - use;
            long nowB = System.currentTimeMillis();

            for (int k = 0; k < missing; k++) {
               RoomMatcher.DataSecret best = null;
               double bd = 9.0;

               for (RoomMatcher.DataSecret s : rm.secrets) {
                  String key = rm.name + "|" + s.index();
                  if (s.main() && !DONE.contains(key) && (s.category().equals("item") || s.category().equals("wither") || s.category().equals("key"))) {
                     Long seenAt = SEEN.get(key);
                     if (seenAt == null || nowB - seenAt >= 1500L) {
                        double dd = s.pos().distToCenterSqr(px, py, pz);
                        if (dd < bd) {
                           bd = dd;
                           best = s;
                        }
                     }
                  }
               }

               if (best == null) {
                  break;
               }

               DONE.add(rm.name + "|" + best.index());

               for (int n : best.num()) {
                  openNums.remove(n);
               }
            }
         }

         lastFound = found;
      }

      List<Secrets.Secret> out = new ArrayList<>();
      int order = 1;

      for (RoomMatcher.DataSecret s : rm.secrets) {
         String key = rm.name + "|" + s.index();
         boolean d = roomDone || DONE.contains(key);
         BlockPos p = s.pos();
         double dist = Math.sqrt(p.distToCenterSqr(px, py, pz));
         if (!s.main() && !d) {
            boolean anyOpen = s.num().length == 0;

            for (int n : s.num()) {
               if (openNums.contains(n)) {
                  anyOpen = true;
               }
            }

            boolean var10000;
            label279: {
               if (dist < 2.2) {
                  switch (s.category()) {
                     case "entrance":
                     case "stonk":
                     case "aotv":
                     case "pearl":
                        var10000 = true;
                        break label279;
                  }
               }

               var10000 = false;
            }

            boolean passed = var10000;
            if (s.category().equals("lever")) {
               passed |= leverFlipped(mc, p, clicked);
            }

            if (s.category().equals("superboom") && mc.level.hasChunkAt(p)) {
               passed |= mc.level.getBlockState(p).isAir();
            }

            if (!anyOpen || passed) {
               d = true;
               DONE.add(key);
            }
         }

         if (!d || Config.D.showCollected) {
            Secrets.Kind k = kindOf(s.category());
            Entity ent = k == Secrets.Kind.ITEM ? near(items, p, 3.0) : (k == Secrets.Kind.BAT && !bats.isEmpty() ? nearest(bats, p) : null);
            out.add(new Secrets.Secret(k, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, s.name(), d, dist, ent, p, d ? 0 : order++, key));
         }
      }

      return out;
   }

   private static void credit() {
      newlyDone++;
      creditAt = System.currentTimeMillis();
   }

   private static boolean goneOrChecked(String key, double dist, double range, long now) {
      if (SEEN.containsKey(key)) {
         return dist < range;
      } else if (dist <= 4.0) {
         long t = NEAR.computeIfAbsent(key, k -> now);
         return now - t > 3000L;
      } else {
         NEAR.remove(key);
         return false;
      }
   }

   private static boolean leverFlipped(Minecraft mc, BlockPos p, Set<BlockPos> clicked) {
      for (int dx = -1; dx <= 1; dx++) {
         for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
               BlockPos q = p.offset(dx, dy, dz);
               BlockState st = mc.level.getBlockState(q);
               if (st.getBlock() instanceof LeverBlock && (clicked.contains(q) || st.getValue(LeverBlock.POWERED))) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static BlockPos leverAt(Minecraft mc, BlockPos p) {
      if (mc.level == null) {
         return p;
      }

      for (int dx = -1; dx <= 1; dx++) {
         for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
               BlockPos q = p.offset(dx, dy, dz);
               if (mc.level.getBlockState(q).getBlock() instanceof LeverBlock) {
                  return q;
               }
            }
         }
      }

      return p;
   }

   private static BlockPos skullNear(Minecraft mc, BlockPos p) {
      for (int dx = -1; dx <= 1; dx++) {
         for (int dy = -1; dy <= 1; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
               BlockPos q = p.offset(dx, dy, dz);
               if (mc.level.getBlockEntity(q) instanceof SkullBlockEntity) {
                  return q;
               }
            }
         }
      }

      return null;
   }

   private static Entity near(List<Entity> l, BlockPos p, double r) {
      Entity best = null;
      double bd = r * r;

      for (Entity e : l) {
         double d = p.distToCenterSqr(e.getX(), e.getY(), e.getZ());
         if (d <= bd) {
            bd = d;
            best = e;
         }
      }

      return best;
   }

   private static Entity nearest(List<Entity> l, BlockPos p) {
      return near(l, p, 1000.0);
   }

   private static boolean secretItem(Minecraft mc, Entity e) {
      if (!e.isPassenger() && !e.isVehicle()) {
         String n = ((ItemEntity)e).getItem().getHoverName().getString().toLowerCase(Locale.ROOT);
         return n.contains("silverfish")
            ? false
            : mc.level
               .getEntitiesOfClass(LivingEntity.class, e.getBoundingBox().inflate(0.8), l -> !(l instanceof ArmorStand) && !(l instanceof Player))
               .isEmpty();
      } else {
         return false;
      }
   }

   private static double batDist(List<Entity> bats, BlockPos p) {
      double b = Double.MAX_VALUE;

      for (Entity e : bats) {
         b = Math.min(b, p.distToCenterSqr(e.getX(), e.getY(), e.getZ()));
      }

      return b;
   }

   private static List<Secrets.Secret> renumber(List<Secrets.Secret> in, Minecraft mc) {
      if (!in.isEmpty() && in.get(0).data() != null) {
         List<Secrets.Secret> out = new ArrayList<>();
         int n = 1;

         for (Secrets.Secret s : in) {
            out.add(s.withOrder(s.collected() ? 0 : n++));
         }

         return out;
      } else {
         List<Secrets.Secret> open = new ArrayList<>();
         List<Secrets.Secret> rest = new ArrayList<>();

         for (Secrets.Secret s : in) {
            (!s.collected() && s.kind() != Secrets.Kind.MIMIC ? open : rest).add(s);
         }

         List<Secrets.Secret> out = new ArrayList<>();
         double cx = mc.player != null ? mc.player.getX() : 0.0;
         double cy = mc.player != null ? mc.player.getY() : 0.0;
         double cz = mc.player != null ? mc.player.getZ() : 0.0;
         int n = 1;

         while (!open.isEmpty()) {
            Secrets.Secret best = null;
            double bd = Double.MAX_VALUE;

            for (Secrets.Secret s : open) {
               double d = Math.pow(s.lx() - cx, 2.0) + 4.0 * Math.pow(s.ly() - cy, 2.0) + Math.pow(s.lz() - cz, 2.0);
               if (d < bd) {
                  bd = d;
                  best = s;
               }
            }

            open.remove(best);
            out.add(best.withOrder(n++));
            cx = best.lx();
            cy = best.ly();
            cz = best.lz();
         }

         for (Secrets.Secret s : rest) {
            out.add(s.withOrder(0));
         }

         return out;
      }
   }

   private static void learn(Map<BlockPos, String> now) {
      if (System.currentTimeMillis() < learnUntil) {
         Minecraft mc = Minecraft.getInstance();
         Entry<BlockPos, String> gone = null;
         int count = 0;

         for (Entry<BlockPos, String> e : lastSkulls.entrySet()) {
            if (!now.containsKey(e.getKey())
               && !e.getValue().isEmpty()
               && !Config.D.essenceTex.contains(e.getValue())
               && mc.level != null
               && mc.level.hasChunkAt(e.getKey())) {
               Block b = mc.level.getBlockState(e.getKey()).getBlock();
               if (b != Blocks.PLAYER_HEAD && b != Blocks.PLAYER_WALL_HEAD) {
                  gone = e;
                  count++;
               }
            }
         }

         if (count == 1) {
            Entry<BlockPos, String> e = gone;
            Config.D.essenceTex.add(e.getValue());
            Config.save();
            sureEssence = true;
            learnUntil = 0L;
            DungeonsClient.msg(Theme.tr("§dWither Essence gelernt §7– wird ab jetzt sicher erkannt.", "§dLearned Wither Essence §7– now detected reliably."));
         }
      }

      lastSkulls = now;
   }

   private static String[] profile(SkullBlockEntity sk) {
      String id = "";
      String tex = "";

      try {
         ResolvableProfile rp = sk.getOwnerProfile();
         if (rp != null) {
            GameProfile gp = rp.partialProfile();
            if (gp != null) {
               if (gp.id() != null) {
                  id = gp.id().toString();
               }

               for (Property pr : gp.properties().get("textures")) {
                  String v = pr.value();
                  if (v != null && v.length() > 20) {
                     tex = Integer.toHexString(textureKey(v).hashCode());
                     break;
                  }
               }
            }
         }
      } catch (Exception var8) {
      }

      return new String[]{id, tex};
   }

   private static String textureKey(String b64) {
      try {
         String js = new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
         int i = js.indexOf("texture/");
         if (i < 0) {
            return js;
         }

         int j = i + 8;

         while (j < js.length() && Character.isLetterOrDigit(js.charAt(j))) {
            j++;
         }

         return js.substring(i + 8, j);
      } catch (Exception e) {
         return b64;
      }
   }

   public static Secrets.Secret nearest() {
      for (Secrets.Secret s : list) {
         if (s.order() == 1 && !s.gone()) {
            return s;
         }
      }

      for (Secrets.Secret s : list) {
         if (s.order() > 0 && !s.gone()) {
            return s;
         }
      }

      return null;
   }

   public static int openCount() {
      int n = 0;

      for (Secrets.Secret s : list) {
         if (s.order() > 0) {
            n++;
         }
      }

      return n;
   }

   public static String roomLine() {
      if (Dungeon.roomCountFresh() && Dungeon.roomTotal >= 0) {
         String c = Dungeon.roomFound >= Dungeon.roomTotal ? "§a" : "§e";
         return c + Dungeon.roomFound + "/" + Dungeon.roomTotal + Theme.tr(" Secrets im Raum", " secrets in room");
      } else {
         return Theme.tr("§7Keine Secrets in diesem Raum", "§7No secrets in this room");
      }
   }

   public enum Kind {
      CHEST(-18905, "Chest"),
      MIMIC(-1750963, "Mimic?"),
      ESSENCE(-3703297, "Wither Essence"),
      KEY(-41892, "Redstone Key"),
      ITEM(-10696449, "Item"),
      BAT(-2056112, "Bat"),
      SKULL(-7892824, "Skull"),
      ENTRANCE(-8588646, "Entrance"),
      SUPERBOOM(-34243, "Superboom"),
      STONK(-5195576, "Stonk"),
      LEVER(-661917, "Lever"),
      AOTV(-9775617, "AOTV"),
      PEARL(-11542336, "Pearl");

      public final int color;
      public final String label;

      Kind(int c, String l) {
         this.color = c;
         this.label = l;
      }
   }

   public record Secret(
      Secrets.Kind kind, double x, double y, double z, String name, boolean collected, double dist, Entity ent, BlockPos pos, int order, String data
   ) {
      public double lx() {
         return this.ent != null && !this.ent.isRemoved() ? this.ent.getX() : this.x;
      }

      public double ly() {
         return this.ent != null && !this.ent.isRemoved() ? this.ent.getY() + (this.kind == Secrets.Kind.BAT ? 0.4 : 0.3) : this.y;
      }

      public double lz() {
         return this.ent != null && !this.ent.isRemoved() ? this.ent.getZ() : this.z;
      }

      public boolean gone() {
         return this.ent != null && (this.ent.isRemoved() || !this.ent.isAlive());
      }

      Secrets.Secret withOrder(int o) {
         return new Secrets.Secret(this.kind, this.x, this.y, this.z, this.name, this.collected, this.dist, this.ent, this.pos, o, this.data);
      }
   }
}
