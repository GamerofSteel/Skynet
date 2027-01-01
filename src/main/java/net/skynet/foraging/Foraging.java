package net.skynet.foraging;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Chat;
import net.skynet.common.Fx;
import net.skynet.common.HudCard;
import net.skynet.common.ItemSession;
import net.skynet.common.World;
import net.skynet.foraging.TreePlan.Kind;
import net.skynet.foraging.TreePlan.Plan;
import net.skynet.foraging.TreePlan.Step;
import net.skynet.foraging.TreePlan.Tree;
import net.skynet.qol.Gui;

/** Foraging: Sweep-Vorschau, bester Block, Baumsolver, Session. Gerechnet wird in {@link TreePlan}. */
public final class Foraging {
   enum Zone {
      NONE, HUB, PARK, GALATEA, TORRHUS, ISLAND
   }

   public static final ItemSession SESSION = new ItemSession("foraging", Foraging::counts, 60_000L);
   static int trees = 0;

   private static final Pattern TAB_SWEEP = Pattern.compile("Sweep:\\s*[^\\d\\s]{0,3}\\s*([\\d,]+(?:\\.\\d+)?)");
   private static final Pattern DETAILS = Pattern.compile("^Sweep Details: ([\\d,.]+)\\D* Sweep");
   private static final Pattern TOUGH = Pattern.compile("^(.+?) Toughness: ([\\d.,]+)\\D+?([\\d.,]+) Logs");
   private static final Pattern THROW = Pattern.compile("^Axe throw: -(\\d+)% Sweep ([\\d.,]+) Logs");
   private static final Pattern STYLE = Pattern.compile("^Wrong Style: -(\\d+)% Sweep ([\\d.,]+) Logs\\s*(.*)$");
   private static final Pattern TIMBER = Pattern.compile("^TIMBER! You felled the entire (.+?) Tree!");
   private static final Pattern WOOD = Pattern.compile(".*\\b(?:Log|Logs|Wood)$");
   private static final Set<String> EXTRA = Set.of("Tender Wood", "Vinesap", "Lushlilac", "Enchanted Lushlilac", "Sea Lumies", "Enchanted Sea Lumies",
      "Mangcore", "Figstone", "Deep Root");
   private static final Set<String> THROWN = Set.of("JUNGLE_AXE", "TREECAPITATOR_AXE", "FIG_AXE", "FIGSTONE_AXE", "HELIX_CHOPPER");
   /** Größter Baum, der eingesammelt wird */
   private static final int CAP = 3000;

   private static final ExecutorService POOL = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "SkyNet-Foraging");
      t.setDaemon(true);
      t.setPriority(Thread.MIN_PRIORITY + 1);
      return t;
   });

   // Alles nur im Client-Thread, außer result/busy (Rechen-Thread)
   static Tree tree;
   private static Level level;
   static volatile Result result;
   private static volatile boolean busy = false;
   private static Vec3 solvedFrom;
   private static Tree solvedTree;
   private static String solvedWith = "";
   private static int ticks = 0;
   static double sweep = -1.0;
   private static double chatSweep = -1.0;
   static Zone zone = Zone.NONE;
   /** Vorschau des anvisierten Blocks */
   static List<BlockPos> aimed = List.of();
   static boolean aimedWrong = false;
   private static boolean aimedThrown = false;
   private static BlockPos aimedAt;
   private static int aimedCount = 0;
   private static Tree thrownTree;
   private static int thrownTick = 0;
   // Abgleich Vorhersage ↔ Spiel
   private static Tree checkTree;
   private static BlockPos hitBlock;
   private static int checkIn = 0;
   private static int checkWant = 0;
   private static String styleHint = "";
   private static long styleAt = 0L;
   static boolean debug = false;

   record Result(Tree tree, Plan plan) {
   }

   private Foraging() {
   }

   static boolean counts(String item) {
      String n = item.trim();
      return EXTRA.contains(n) || WOOD.matcher(n).matches();
   }

   public static void reset() {
      SESSION.reset();
      trees = 0;
   }

   static Zone zoneOf(String island) {
      String i = island.toLowerCase(Locale.ROOT).trim();
      if (i.contains("galatea") || i.contains("moonglade")) {
         return Zone.GALATEA;
      } else if (i.contains("torrhus")) {
         return Zone.TORRHUS;
      } else if (i.equals("hub")) {
         return Zone.HUB;
      } else if (i.equals("the park")) {
         return Zone.PARK;
      } else if (i.equals("private island")) {
         return Zone.ISLAND;
      }
      return Zone.NONE;
   }

   /** Reine Holz-Inseln (dort gehören Drops und Fenster zu Foraging). */
   public static boolean inForaging() {
      Zone z = zoneOf(World.island());
      return z == Zone.PARK || z == Zone.GALATEA || z == Zone.TORRHUS;
   }

   static boolean active() {
      return ForagingConfig.D.autoHide ? SESSION.recent(45_000L) : inForaging() || !SESSION.idle();
   }

   /** Sweep aus Tab-Zeilen, -1 = nicht sichtbar. */
   static double parseSweep(List<String> tab) {
      for (String l : tab) {
         Matcher m = TAB_SWEEP.matcher(l);
         if (m.find()) {
            return num(m.group(1));
         }
      }
      return -1.0;
   }

   private static double num(String s) {
      try {
         return Double.parseDouble(s.replace(",", ""));
      } catch (NumberFormatException e) {
         return -1.0;
      }
   }

   private static double readSweep() {
      if (ForagingConfig.D.manualSweep > 0) {
         return ForagingConfig.D.manualSweep;
      }
      double t = parseSweep(World.tab());
      return t >= 0.0 ? t : chatSweep;
   }

   static Plan plan() {
      Result r = result;
      return r != null && r.tree == tree ? r.plan : null;
   }

   // ---------------- Welt ----------------

   private static Kind kind(BlockState st) {
      return switch (zone) {
         case GALATEA -> st.is(Blocks.STRIPPED_SPRUCE_LOG) || st.is(Blocks.STRIPPED_SPRUCE_WOOD) ? Kind.FIG
            : st.is(Blocks.MANGROVE_LOG) || st.is(Blocks.MANGROVE_WOOD) ? Kind.MANGROVE : null;
         case TORRHUS -> st.is(Blocks.STRIPPED_BIRCH_LOG) || st.is(Blocks.STRIPPED_BIRCH_WOOD) || red(st) ? Kind.HELIX : null;
         case HUB -> st.is(Blocks.OAK_LOG) || st.is(Blocks.OAK_WOOD) ? Kind.PLAIN : null;
         case PARK, ISLAND -> st.is(BlockTags.LOGS) ? Kind.PLAIN : null;
         case NONE -> null;
      };
   }

   private static boolean red(BlockState st) {
      return st.is(Blocks.STRIPPED_MANGROVE_LOG) || st.is(Blocks.STRIPPED_MANGROVE_WOOD);
   }

   private static boolean[] flags(List<Boolean> l) {
      boolean[] b = new boolean[l.size()];
      for (int i = 0; i < b.length; i++) {
         b[i] = l.get(i);
      }
      return b;
   }

   /** Ganzen Baum ab einem Stamm einsammeln. needLeaves: Holzhäuser nicht als Baum nehmen. */
   private static Tree flood(Level lv, BlockPos seed, boolean needLeaves) {
      Kind k = kind(lv.getBlockState(seed));
      if (k == null) {
         return null;
      }
      List<int[]> pos = new ArrayList<>();
      List<Boolean> red = new ArrayList<>();
      List<Boolean> open = new ArrayList<>();
      Set<Long> seen = new HashSet<>();
      ArrayDeque<BlockPos> q = new ArrayDeque<>();
      q.add(seed.immutable());
      seen.add(seed.asLong());
      boolean leaves = false;
      while (!q.isEmpty() && pos.size() < CAP) {
         BlockPos p = q.poll();
         pos.add(new int[]{p.getX(), p.getY(), p.getZ()});
         red.add(red(lv.getBlockState(p)));
         boolean free = false;
         for (Direction d : Direction.values()) {
            BlockState s = lv.getBlockState(p.relative(d));
            boolean leaf = s.is(BlockTags.LEAVES);
            leaves |= leaf;
            free |= leaf || s.isAir() || kind(s) == null && !net.skynet.compat.Mc.solid(s);
         }
         open.add(free);
         for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
               for (int dz = -1; dz <= 1; dz++) {
                  BlockPos o = p.offset(dx, dy, dz);
                  if (!seen.contains(o.asLong()) && kind(lv.getBlockState(o)) == k) {
                     seen.add(o.asLong());
                     q.add(o);
                  }
               }
            }
         }
      }
      return needLeaves && !leaves && k == Kind.PLAIN ? null : new Tree(k, pos, flags(red), flags(open), null);
   }

   static BlockPos pos(Tree t, int i) {
      return new BlockPos(t.x[i], t.y[i], t.z[i]);
   }

   private static int standing(Level lv, Tree t) {
      int c = 0;
      for (int i = 0; i < t.n; i++) {
         if (kind(lv.getBlockState(pos(t, i))) == t.kind) {
            c++;
         }
      }
      return c;
   }

   /** Derselbe Baum ohne die gehackten Stämme. Bruchstücke und die Stamm/Ast-Einteilung bleiben erhalten. */
   private static Tree remaining(Level lv, Tree t) {
      List<int[]> pos = new ArrayList<>();
      List<Boolean> red = new ArrayList<>();
      List<Boolean> open = new ArrayList<>();
      for (int i = 0; i < t.n; i++) {
         BlockState st = lv.getBlockState(pos(t, i));
         if (kind(st) == t.kind) {
            boolean free = t.open[i];
            for (int j : t.faces[i]) {
               free = free || lv.getBlockState(pos(t, j)).isAir();
            }
            pos.add(new int[]{t.x[i], t.y[i], t.z[i]});
            red.add(red(st));
            open.add(free);
         }
      }
      return pos.isEmpty() ? null : new Tree(t.kind, pos, flags(red), flags(open), t);
   }

   private static BlockPos nearestLog(Level lv, Vec3 eye, int r) {
      BlockPos c = BlockPos.containing(eye);
      BlockPos best = null;
      double bd = Double.MAX_VALUE;
      for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
         double d = p.distToCenterSqr(eye);
         if (d < bd && kind(lv.getBlockState(p)) != null) {
            bd = d;
            best = p.immutable();
         }
      }
      return best;
   }

   private static double distance(Tree t, int i, Vec3 e) {
      double dx = Math.max(0.0, Math.max(t.x[i] - e.x, e.x - t.x[i] - 1.0));
      double dy = Math.max(0.0, Math.max(t.y[i] - e.y, e.y - t.y[i] - 1.0));
      double dz = Math.max(0.0, Math.max(t.z[i] - e.z, e.z - t.z[i] - 1.0));
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   /** Trifft das Fadenkreuz den Block von hier aus? Prüft die Seiten, die zum Auge zeigen. */
   private static boolean visible(Minecraft mc, Vec3 eye, BlockPos p, double reach) {
      Vec3 c = Vec3.atCenterOf(p);
      for (Direction d : Direction.values()) {
         Vec3 n = new Vec3(d.getStepX(), d.getStepY(), d.getStepZ());
         Vec3 face = c.add(n.scale(0.5));
         if (eye.subtract(face).dot(n) <= 0.0 || eye.distanceTo(face) > reach) {
            continue;
         }
         BlockHitResult h = mc.level.clip(new ClipContext(eye, c.add(n.scale(0.45)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
         if (h.getType() == HitResult.Type.BLOCK && h.getBlockPos().equals(p)) {
            return true;
         }
      }
      return false;
   }

   /** Flugbahn der geworfenen Axt: erster Stamm, den sie trifft. */
   private static BlockPos thrownAt(Level lv, Vec3 eye, Vec3 look, float pitch) {
      double p = Math.abs(pitch / 90.0);
      double drop = (1.0 - p) * (2.65 + 2.51827 * p - 2.43475 * p * p + 1.22748 * p * p * p) / 1000.0;
      for (int i = 0; i < 50; i++) {
         BlockPos b = BlockPos.containing(eye.add(look.scale(i)).subtract(0.0, drop * i * i, 0.0));
         BlockState st = lv.getBlockState(b);
         if (kind(st) != null) {
            return b;
         }
         if (!st.isAir() && !st.is(BlockTags.LEAVES) && net.skynet.compat.Mc.solid(st)) {
            return null;
         }
      }
      return null;
   }

   // ---------------- Tick ----------------

   private static void clear() {
      tree = null;
      result = null;
      solvedTree = null;
      thrownTree = null;
      aimed = List.of();
      aimedWrong = false;
      aimedAt = null;
      checkTree = null;
   }

   static void tick(Minecraft mc) {
      SESSION.inventory = ForagingConfig.D.inventory;
      SESSION.tick(mc, inForaging());
      ticks++;
      if (mc.player == null || mc.level == null) {
         clear();
         level = null;
         return;
      }
      if (mc.level != level) {
         clear();
         level = mc.level;
      }
      ForagingConfig.Data d = ForagingConfig.D;
      zone = zoneOf(World.island());
      if (zone == Zone.NONE) {
         clear();
         return;
      }
      if (ticks % 10 == 0) {
         sweep = readSweep();
      }
      ItemStack held = mc.player.getMainHandItem();
      boolean canThrow = THROWN.contains(Gui.sbId(held));
      boolean any = d.sweepPreview || d.throwPreview || d.bestBlock || d.treeSolver;
      if (!any || sweep < 0.0 || d.onlyWithAxe && !canThrow && !held.is(ItemTags.AXES)) {
         clear();
         return;
      }
      Level lv = mc.level;
      Vec3 eye = mc.player.getEyePosition();
      check(lv);
      BlockPos at = mc.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK ? h.getBlockPos() : null;
      boolean thrown = false;
      if (at == null && d.throwPreview && canThrow) {
         at = thrownAt(lv, eye, mc.player.getViewVector(1.0F), mc.player.getXRot());
         thrown = at != null;
      }
      if (at != null && kind(lv.getBlockState(at)) == null) {
         at = null;
      }
      follow(lv, eye, thrown ? null : at);
      aim(lv, at, thrown);
      if (d.bestBlock || d.treeSolver) {
         solve(mc, eye, mc.player.blockInteractionRange());
      }
      draw(mc);
   }

   /** Den Baum festhalten, an dem gerade gearbeitet wird. */
   private static void follow(Level lv, Vec3 eye, BlockPos at) {
      if (tree != null && ticks % 4 == 0 && standing(lv, tree) < tree.n) {
         tree = remaining(lv, tree);
      }
      if (at != null) {
         if (tree == null || tree.at(at.getX(), at.getY(), at.getZ()) < 0) {
            tree = flood(lv, at, false);
         }
         return;
      }
      if (ticks % 10 != 0) {
         return;
      }
      double near = Double.MAX_VALUE;
      for (int i = 0; tree != null && i < tree.n; i++) {
         near = Math.min(near, distance(tree, i, eye));
      }
      if (near > 10.0) {
         BlockPos n = nearestLog(lv, eye, 6);
         tree = n == null ? null : flood(lv, n, true);
      }
   }

   /** Vorschau: welche Stämme der anvisierte Schlag mitnimmt. */
   private static void aim(Level lv, BlockPos at, boolean thrown) {
      aimed = List.of();
      aimedWrong = false;
      aimedThrown = thrown;
      aimedAt = at;
      if (at == null) {
         return;
      }
      Tree t = tree;
      if (thrown && (t == null || t.at(at.getX(), at.getY(), at.getZ()) < 0)) {
         // Baum am Wurfziel, höchstens alle 5 Ticks neu eingesammelt
         if (thrownTree == null || ticks - thrownTick > 5 || thrownTree.at(at.getX(), at.getY(), at.getZ()) < 0) {
            thrownTree = flood(lv, at, false);
            thrownTick = ticks;
         }
         t = thrownTree;
      }
      int idx = t == null ? -1 : t.at(at.getX(), at.getY(), at.getZ());
      if (idx < 0) {
         return;
      }
      boolean[] all = new boolean[t.n];
      Arrays.fill(all, true);
      aimedWrong = TreePlan.rank(t.kind, t.part[idx]) > TreePlan.phase(t, all);
      double s = thrown ? sweep * (1.0 - ForagingConfig.D.throwPenalty / 100.0) : sweep;
      // Stamm/Äste bei Fig und Mangrove sind nur geschätzt: Abzug dort nicht in die Vorschau einrechnen
      if (aimedWrong && t.kind == Kind.HELIX) {
         s *= TreePlan.WRONG_STYLE;
      }
      List<BlockPos> l = new ArrayList<>();
      for (int i : TreePlan.spread(t, all, idx, TreePlan.logs(t.kind, s))) {
         l.add(pos(t, i));
      }
      aimed = l;
      aimedCount = l.size();
   }

   /** Nach einem Schlag: wie viele Stämme sind wirklich weg? Abweichungen landen in der Log-Datei. */
   private static void check(Level lv) {
      if (checkTree != null) {
         if (--checkIn <= 0) {
            int gone = checkTree.n - standing(lv, checkTree);
            if (gone > 0) {
               SESSION.touch();
            }
            if (debug || gone != checkWant) {
               log("hit " + checkTree.kind + " sweep " + fmt(sweep) + " at " + hitBlock.toShortString() + " (" + partAt(checkTree, hitBlock) + "): expected "
                  + checkWant + ", gone " + gone);
            }
            checkTree = null;
         }
         return;
      }
      if (aimedAt != null && !aimedThrown && tree != null && tree.at(aimedAt.getX(), aimedAt.getY(), aimedAt.getZ()) >= 0
         && kind(lv.getBlockState(aimedAt)) == null) {
         checkTree = tree;
         hitBlock = aimedAt;
         checkWant = aimedCount;
         checkIn = 6;
      }
   }

   private static String partAt(Tree t, BlockPos p) {
      int i = t.at(p.getX(), p.getY(), p.getZ());
      return i < 0 ? "?" : TreePlan.part(t.kind, t.part[i]);
   }

   private static void solve(Minecraft mc, Vec3 eye, double reach) {
      Tree t = tree;
      if (t == null || busy) {
         return;
      }
      boolean full = ForagingConfig.D.treeSolver;
      String with = full + "|" + sweep;
      boolean moved = solvedFrom == null || solvedFrom.distanceToSqr(eye) > 0.16;
      boolean changed = t != solvedTree || !with.equals(solvedWith);
      if (!changed && (!moved || ticks % 5 != 0)) {
         return;
      }
      Plan old = plan();
      int keep = old == null || old.steps().isEmpty() ? -1 : old.steps().get(0).block();
      if (!changed && keep >= 0 && pos(t, keep).equals(aimedAt) && mc.options.keyAttack.isDown()) {
         return; // Ziel nicht wegziehen, während es abgebaut wird
      }
      double[] access = new double[t.n];
      for (int i = 0; i < t.n; i++) {
         double dist = t.open[i] ? distance(t, i, eye) : Double.MAX_VALUE;
         if (dist > reach + (full ? 24.0 : 0.0)) {
            access[i] = Double.POSITIVE_INFINITY;
         } else if (dist <= reach && visible(mc, eye, pos(t, i), reach)) {
            access[i] = i == keep ? -0.15 : 0.0;
         } else {
            access[i] = full ? 0.5 + 0.25 * Math.max(0.0, dist - reach) : Double.POSITIVE_INFINITY;
         }
      }
      solvedFrom = eye;
      solvedTree = t;
      solvedWith = with;
      double s = sweep;
      busy = true;
      POOL.execute(() -> {
         try {
            result = new Result(t, TreePlan.solve(t, s, access, full ? 5 : 1));
         } catch (Throwable e) {
            org.slf4j.LoggerFactory.getLogger("SkyNet").warn("SkyNet: tree solver failed", e);
         } finally {
            busy = false;
         }
      });
   }

   // ---------------- Zeichnen ----------------

   private static void box(BlockPos p, double grow, int rgb, int opacity, float width, boolean top) {
      int fill = Math.round(255 * opacity / 100.0F) << 24 | rgb & 0xFFFFFF;
      GizmoProperties g = Gizmos.cuboid(new AABB(p).inflate(grow), GizmoStyle.strokeAndFill(0xFF000000 | rgb, width, fill));
      if (top) {
         g.setAlwaysOnTop();
      }
   }

   private static void draw(Minecraft mc) {
      ForagingConfig.Data d = ForagingConfig.D;
      Plan p = d.bestBlock || d.treeSolver ? plan() : null;
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         Set<BlockPos> marked = new HashSet<>();
         int show = p == null ? 0 : d.treeSolver ? Math.min(d.solverSteps, p.steps().size()) : 1;
         for (int i = 0; i < show; i++) {
            Step s = p.steps().get(i);
            BlockPos b = pos(tree, s.block());
            if (kind(mc.level.getBlockState(b)) == null) {
               continue;
            }
            marked.add(b);
            box(b, 0.012, d.bestColor, i == 0 ? d.bestOpacity : Math.max(5, d.bestOpacity / 4), i == 0 ? 4.0F : 2.0F, d.seeThrough);
            if (d.blockLabels) {
               int n = s.logs().length;
               String txt = i > 0 ? String.valueOf(i + 1) : (d.treeSolver ? "1 · " : "") + n + (n == 1 ? " log" : " logs");
               GizmoProperties g = Gizmos.billboardText(txt, Vec3.atCenterOf(b).add(0.0, 0.85, 0.0),
                  TextGizmo.Style.forColorAndCentered(0xFF000000 | d.bestColor).withScale(i == 0 ? 0.6F : 0.5F));
               if (d.seeThrough) {
                  g.setAlwaysOnTop();
               }
            }
         }
         if (aimedThrown ? d.throwPreview : d.sweepPreview) {
            // nur Außenflächen, die zum Auge zeigen: eine ruhige Hülle statt vieler Gitter übereinander
            Set<BlockPos> all = new HashSet<>(aimed);
            Vec3 eye = mc.player.getEyePosition();
            int rgb = d.previewColor & 0xFFFFFF;
            GizmoStyle style = GizmoStyle.strokeAndFill(0xFF000000 | rgb, 1.5F, Math.round(255 * d.previewOpacity / 100.0F) << 24 | rgb);
            for (BlockPos b : aimed) {
               if (marked.contains(b)) {
                  continue;
               }
               AABB box = new AABB(b).inflate(0.004);
               Vec3 lo = new Vec3(box.minX, box.minY, box.minZ);
               Vec3 hi = new Vec3(box.maxX, box.maxY, box.maxZ);
               for (Direction f : Direction.values()) {
                  Vec3 n = new Vec3(f.getStepX(), f.getStepY(), f.getStepZ());
                  if (all.contains(b.relative(f)) || eye.subtract(Vec3.atCenterOf(b).add(n.scale(0.5))).dot(n) <= 0.0) {
                     continue;
                  }
                  GizmoProperties g = Gizmos.rect(lo, hi, f, style);
                  if (d.seeThrough) {
                     g.setAlwaysOnTop();
                  }
               }
            }
         }
      }
   }

   // ---------------- Chat ----------------

   public static void onChat(Component msg) {
      String raw = net.skynet.common.Theme.strip(msg.getString());
      if (Chat.isPlayer(raw)) {
         return;
      }
      SESSION.onChat(msg);
      for (String part : raw.split("\n")) {
         line(part.trim());
      }
   }

   static void line(String s) {
      Matcher m = DETAILS.matcher(s);
      if (m.find()) {
         chatSweep = num(m.group(1));
         SESSION.touch();
         log(s);
         return;
      }
      if (TOUGH.matcher(s).find()) {
         log(s);
         return;
      }
      m = THROW.matcher(s);
      if (m.find()) {
         int p = Integer.parseInt(m.group(1));
         if (p <= 100 && p != ForagingConfig.D.throwPenalty) {
            ForagingConfig.D.throwPenalty = p;
            ForagingConfig.save();
         }
         log(s);
         return;
      }
      m = STYLE.matcher(s);
      if (m.find()) {
         styleHint = m.group(3).replace("!", "").trim();
         styleAt = System.currentTimeMillis();
         log(s + (checkTree == null ? "" : "   <- " + hitBlock.toShortString() + " taken as " + partAt(checkTree, hitBlock)));
         return;
      }
      if (TIMBER.matcher(s).find()) {
         if (!net.skynet.common.Sessions.paused("foraging")) {
            trees++;
         }
         ForagingConfig.D.treesFelled++;
         ForagingConfig.save();
         SESSION.touch();
      }
   }

   private static void log(String s) {
      POOL.execute(() -> {
         try {
            Path p = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("foraging-log.txt");
            Files.createDirectories(p.getParent());
            if (Files.exists(p) && Files.size(p) > 200_000L) {
               Files.delete(p);
            }
            Files.writeString(p, java.time.LocalTime.now().withNano(0) + "  " + s + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE,
               StandardOpenOption.APPEND);
         } catch (Throwable ignored) {
         }
      });
   }

   /** /skynetfo tree: aktuellen Baum und Plan in die Log-Datei schreiben, dazu jeden Schlag mitloggen. */
   static void dump() {
      debug = true;
      Tree t = tree;
      if (t == null) {
         Fx.msg("§6[SkyNet Foraging]", "§7No tree detected (hold your axe next to one). Island §f" + World.island() + " §7· zone §f" + zone + " §7· Sweep §f"
            + fmt(sweep));
         return;
      }
      StringBuilder b = new StringBuilder("tree " + t.kind + " logs " + t.n + " sweep " + fmt(sweep) + "\n");
      for (int i = 0; i < t.n; i++) {
         b.append(t.x[i]).append(' ').append(t.y[i]).append(' ').append(t.z[i]).append(' ').append(TreePlan.part(t.kind, t.part[i]))
            .append(' ').append(level == null ? "" : level.getBlockState(pos(t, i))).append('\n');
      }
      Plan p = plan();
      if (p != null) {
         for (Step s : p.steps()) {
            b.append("hit ").append(pos(t, s.block()).toShortString()).append(" logs ").append(s.logs().length).append(s.wrongStyle() ? " wrong style" : "")
               .append('\n');
         }
      }
      log(b.toString());
      Fx.msg("§6[SkyNet Foraging]", "§f" + t.kind.label + " §7tree · §f" + t.n + " §7logs · Sweep §f" + fmt(sweep) + " §7= §f" + TreePlan.logs(t.kind, sweep)
         + " §7per hit. Saved to config/skynet/foraging-log.txt, hits are logged until restart.");
   }

   static String fmt(double v) {
      return v < 0 ? "?" : v == Math.rint(v) ? String.valueOf((long)v) : String.format(Locale.ROOT, "%.1f", v);
   }

   /** Welcher Teil jetzt dran ist, "" = egal. */
   static String nextPart(Tree t) {
      if (t.kind == Kind.PLAIN) {
         return "";
      }
      int best = 0;
      for (int i = 1; i < t.n; i++) {
         if (TreePlan.rank(t.kind, t.part[i]) < TreePlan.rank(t.kind, t.part[best])) {
            best = i;
         }
      }
      return TreePlan.part(t.kind, t.part[best]);
   }

   // ---------------- Fenster ----------------

  static HudCard card(boolean preview) {
      ItemSession s = SESSION;
      boolean full = ForagingConfig.D.treeSolver;
      HudCard c = new HudCard("Foraging", HudCard.item("TREECAPITATOR_AXE", net.minecraft.world.item.Items.GOLDEN_AXE), ForagingScreen.ACCENT)
         .sub(trees + (trees == 1 ? " tree" : " trees") + " · " + ItemSession.time(s.activeMs)).live(!s.idle());
      double coins = s.estCoins();
      double logs = s.estItems();
      net.minecraft.world.item.ItemStack log = net.skynet.common.Chrome.stack(net.minecraft.world.item.Items.STRIPPED_SPRUCE_LOG);
      c.tiles(HudCard.Glyph.COIN, ItemSession.coinsFmt(s.perHour(coins)), "Coins/h", HudCard.GOLD, log, ItemSession.num(s.perHour(logs)), "Logs/h", 0xFFE0B27A);
      Tree t = tree;
      if (sweep < 0.0) {
         c.banner("Sweep not in your tab list (/tab)", HudCard.RED);
      } else if (t != null) {
         int n = TreePlan.logs(t.kind, sweep);
         int next = TreePlan.nextAt(t.kind, sweep);
         c.wide(HudCard.Glyph.SWEEP, fmt(sweep), "Sweep", n + (n == 1 ? " log per hit" : " logs per hit"), next < 0 ? "maximum" : "+1 log at " + next,
            next < 0 ? 1.0 : sweep / next, HudCard.SWEEP);
         Plan p = plan();
         String part = nextPart(t);
         c.row(log(t), t.kind.label, 0xFFF2F5FA, t.n + (t.n == 1 ? " log left" : " logs left"), full && p != null ? "~" + p.hits() + (p.hits() == 1 ? " hit" : " hits") : "", 0xFFFFE066);
         if (aimedWrong && !aimed.isEmpty()) {
            c.banner("Wrong style: " + part + " first", HudCard.RED);
         } else if (full && !part.isEmpty()) {
            c.row(null, "Now", 0xFF8D99AE, "", part, 0xFFFFE066);
         }
      } else {
         c.wide(HudCard.Glyph.SWEEP, fmt(sweep), "Sweep", "", "", -1.0, HudCard.SWEEP);
      }
      if (System.currentTimeMillis() - styleAt < 4000L && !styleHint.isEmpty()) {
         c.banner(styleHint, HudCard.RED);
      }
      List<Map.Entry<String, Long>> top = s.top(Math.max(0, Math.min(10, ForagingConfig.D.topItems)));
      if (!top.isEmpty()) {
         c.section("Session " + ItemSession.coinsFmt(coins));
      } else if (preview || s.idle()) {
         c.note("Chop a tree to start…");
      }
     for (Map.Entry<String, Long> e : top) {
         double p = ItemSession.price(e.getKey());
         c.row(HudCard.named(e.getKey()), e.getKey(), 0xFFF2F5FA, "x" + ItemSession.num(e.getValue()), Double.isNaN(p) ? "" : ItemSession.coinsFmt(p * e.getValue()), HudCard.GOLD);
      }
      return c;
   }

   private static net.minecraft.world.item.ItemStack log(Tree t) {
      return net.skynet.common.Chrome.stack(switch (t.kind) {
         case FIG -> net.minecraft.world.item.Items.STRIPPED_SPRUCE_LOG;
         case MANGROVE -> net.minecraft.world.item.Items.MANGROVE_LOG;
         case HELIX -> net.minecraft.world.item.Items.STRIPPED_BIRCH_LOG;
         default -> net.minecraft.world.item.Items.OAK_LOG;
      });
   }
}
