package net.skynet.diana;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class Burrows {
   private static final Map<BlockPos, Burrows.Found> FOUND = new LinkedHashMap<>();
   public static volatile List<Burrows.Found> found = List.of();
   private static final List<Burrows.Guess> GUESSES = new ArrayList<>();
   public static volatile List<Burrows.Guess> guesses = List.of();
   private static Burrows.Guess echoGuess = null;
   public static volatile Vec3 arrowDir = null;
   public static volatile String arrowRange = "";
   public static volatile int chainPos = 0;
   public static volatile int chainLen = 0;
   public static volatile long lastActivity = 0L;
   public static volatile long spadeAt = 0L;
   public static volatile long burrowChatAt = 0L;
   public static volatile BlockPos lastDug = null;
   public static volatile String debug = "";
   private static Object lastLevel = null;
   private static final List<Burrows.P> ARROW = new ArrayList<>();
   private static final List<Burrows.P> ECHO = new ArrayList<>();
   private static int arrowColor = 0;
   private static int lastEchoCount = 0;
   private static int[] arrowRangeInts = null;
   private static long arrowFirstAt = 0L;
   private static final Pattern DUG = Pattern.compile("^[^:]*You dug out a Griffin Burrow!\\s*\\((\\d{1,4})/(\\d{1,4})\\)");
   private static final Pattern FINISHED = Pattern.compile("^[^:]*You finished the Griffin burrow chain!\\s*\\((\\d{1,4})/(\\d{1,4})\\)");

   private Burrows() {
   }

   public static boolean active() {
      if (!Config.D.enabled) {
         return false;
      } else {
         return Config.D.onlyHub && !Island.hub() ? false : holdingSpade() || System.currentTimeMillis() - lastActivity < 60000L;
      }
   }

   public static boolean holdingSpade() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return false;
      }

      String n = Theme.clean(mc.player.getMainHandItem().getHoverName().getString());
      return n.contains("Spade") && (n.contains("Ancestral") || n.contains("Archaic") || n.contains("Deific"));
   }

   public static void onSpadeUse() {
      spadeAt = System.currentTimeMillis();
      lastActivity = spadeAt;
      lastEchoCount = 0;
      if (echoGuess != null) {
         GUESSES.remove(echoGuess);
         echoGuess = null;
      }

      ECHO.clear();
      publish();
   }

   private static boolean near(float a, float b) {
      return Math.abs(a - b) < 0.006F;
   }

   public static void onParticle(ClientboundLevelParticlesPacket p) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && Config.D.enabled) {
         ParticleOptions o = p.getParticle();
         int count = p.getCount();
         float speed = p.getMaxSpeed();
         float ox = p.getXDist();
         float oy = p.getYDist();
         float oz = p.getZDist();
         long now = System.currentTimeMillis();
         int type = -2;
         if (o.getType() == ParticleTypes.ENCHANT && count == 5 && near(speed, 0.05F) && near(ox, 0.5F) && near(oy, 0.4F) && near(oz, 0.5F)) {
            type = -1;
         } else if (o.getType() == ParticleTypes.ENCHANTED_HIT && count == 4 && near(speed, 0.01F) && near(ox, 0.5F) && near(oy, 0.1F) && near(oz, 0.5F)) {
            type = 0;
         } else if (o.getType() == ParticleTypes.CRIT && count == 3 && near(speed, 0.01F) && near(ox, 0.5F) && near(oy, 0.1F) && near(oz, 0.5F)) {
            type = 1;
         } else if (o.getType() == ParticleTypes.DRIPPING_LAVA && count == 2 && near(speed, 0.01F) && near(ox, 0.35F) && near(oy, 0.1F) && near(oz, 0.35F)) {
            type = 2;
         }

         if (type >= -1) {
            BlockPos pos = BlockPos.containing(p.getX(), p.getY(), p.getZ()).below();
            Burrows.Found f = FOUND.computeIfAbsent(pos, Burrows.Found::new);
            if (type == -1) {
               f.enchant = true;
            } else {
               f.kind = Burrows.Kind.values()[type];
            }

            f.seen = now;
            lastActivity = now;
         } else if (o.getType() == ParticleTypes.DRIPPING_LAVA && count == 2 && near(speed, -0.5F) && now - spadeAt < 3000L) {
            Burrows.P n = new Burrows.P(p.getX(), p.getY(), p.getZ());
            if (ECHO.isEmpty() || !(dist(ECHO.get(ECHO.size() - 1), n) > 3.0)) {
               for (Burrows.P q : ECHO) {
                  if (dist(q, n) < 0.01) {
                     return;
                  }
               }

               ECHO.add(n);
            }
         } else {
            if (o.getType() == ParticleTypes.DUST && count == 0 && near(speed, 1.0F) && now - burrowChatAt < 1500L) {
               double dx = p.getX() - mc.player.getX();
               double dy = p.getY() - mc.player.getY();
               double dz = p.getZ() - mc.player.getZ();
               if (dx * dx + dy * dy + dz * dz > 42.25) {
                  return;
               }

               int[] range = arrowRange(ox, oy, oz);
               if (range == null) {
                  return;
               }

               if (ARROW.isEmpty()) {
                  arrowFirstAt = now;
               }

               ARROW.add(new Burrows.P(p.getX(), p.getY(), p.getZ()));
               arrowRangeInts = range;
               arrowColor = range[0] == 0 ? -11141291 : (range[0] == 112 ? -171 : -43691);
            }
         }
      }
   }

   private static int[] arrowRange(float x, float y, float z) {
      float s = Math.max(x, Math.max(y, z)) <= 1.001F ? 255.0F : 1.0F;
      int r = Math.round(x * s);
      int g = Math.round(y * s);
      int b = Math.round(z * s);
      if (close(r, 0) && close(g, 128) && close(b, 0)) {
         return new int[]{0, 117};
      } else if (close(r, 255) && close(g, 255) && close(b, 0)) {
         return new int[]{112, 282};
      } else {
         return close(r, 255) && close(g, 0) && close(b, 0) ? new int[]{281, 600} : null;
      }
   }

   private static boolean close(int a, int b) {
      return Math.abs(a - b) <= 3;
   }

   private static double dist(Burrows.P a, Burrows.P b) {
      return Math.sqrt(Math.pow(a.x() - b.x(), 2.0) + Math.pow(a.y() - b.y(), 2.0) + Math.pow(a.z() - b.z(), 2.0));
   }

   public static void onChat(String raw) {
      String s = Theme.strip(raw).trim();
      boolean dug = false;
      Matcher m;
      if ((m = DUG.matcher(s)).find()) {
         chainPos = Integer.parseInt(m.group(1));
         chainLen = Integer.parseInt(m.group(2));
         dug = true;
      } else if ((m = FINISHED.matcher(s)).find()) {
         chainPos = 0;
         chainLen = Integer.parseInt(m.group(2));
         dug = true;
         Config.D.chains++;
         Stats.chain();
      }

      if (s.startsWith("Poof! You have cleared your griffin burrows")) {
         clear();
      } else {
         if (dug) {
            Config.D.burrows++;
            Stats.burrow();
            Config.save();
            burrowDug();
         }

         if (dug || s.contains("Defeat all the burrow defenders") || s.contains("Defeat the burrow defenders")) {
            burrowChatAt = System.currentTimeMillis();
            lastActivity = burrowChatAt;
         }
      }
   }

   private static void burrowDug() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         Vec3 me = mc.player.position();
         BlockPos best = null;
         double bd = 81.0;

         for (BlockPos p : FOUND.keySet()) {
            double d = p.distToCenterSqr(me);
            if (d < bd) {
               bd = d;
               best = p;
            }
         }

         if (best != null) {
            FOUND.remove(best);
         }

         lastDug = best != null ? best : mc.player.blockPosition();
         GUESSES.removeIf(g -> g.pos().distToCenterSqr(me) < 144.0);
         if (echoGuess != null) {
            GUESSES.remove(echoGuess);
            echoGuess = null;
         }

         GUESSES.removeIf(g -> g.echo);
         ARROW.clear();
         ECHO.clear();
         arrowDir = null;
         publish();
      }
   }

   public static void clear() {
      FOUND.clear();
      found = List.of();
      GUESSES.clear();
      echoGuess = null;
      ARROW.clear();
      ECHO.clear();
      arrowDir = null;
      arrowRange = "";
      publish();
   }

   private static void publish() {
      List<Burrows.Guess> l = new ArrayList<>(GUESSES.size());

      for (Burrows.Guess g : GUESSES) {
         if (!g.echo || Config.D.showEcho) {
            l.add(g);
         }
      }

      guesses = l;
   }

   public static void tick(Minecraft mc) {
      if (mc.player != null && mc.level != null) {
         if (mc.level != lastLevel) {
            lastLevel = mc.level;
            clear();
         }

         long now = System.currentTimeMillis();
         Vec3 me = mc.player.position();
         boolean spade = holdingSpade();
         FOUND.values().removeIf(fx -> now - fx.seen > 600000L || spade && now - fx.seen > 1500L && fx.pos.distToCenterSqr(me) < 196.0);
         List<Burrows.Found> fl = new ArrayList<>();

         for (Burrows.Found f : FOUND.values()) {
            if (f.ready()) {
               fl.add(f);
            }
         }

         found = fl;
         if (ARROW.size() >= 12 && arrowRangeInts != null && now - arrowFirstAt > 150L) {
            Burrows.Guess g = fromArrow(mc.level, new ArrayList<>(ARROW), arrowRangeInts, arrowColor, now);
            ARROW.clear();
            if (g != null) {
               addGuess(g);
            }
         } else if (!ARROW.isEmpty() && now - arrowFirstAt > 2000L) {
            ARROW.clear();
         }

         if (ECHO.size() >= 4 && ECHO.size() != lastEchoCount && now - spadeAt < 4000L) {
            lastEchoCount = ECHO.size();
            Burrows.Guess g = fromEcho(mc.level, new ArrayList<>(ECHO), now);
            if (g != null) {
               if (echoGuess != null) {
                  GUESSES.remove(echoGuess);
               }

               echoGuess = g;
               GUESSES.add(g);
            }
         }

         combine(mc.level, now);
         long keepArrow = Config.D.guessMinutes * 60000L;
         GUESSES.removeIf(g -> {
            if (now - g.at > (g.echo ? 120000L : keepArrow)) {
               return true;
            }

            BlockPos gp = g.pos();

            for (Burrows.Found fx : fl) {
               if (fx.pos.distSqr(gp) < (g.echo ? 196 : 81)) {
                  return true;
               }

               if (g.dir != null && onRay(g, Vec3.atCenterOf(fx.pos))) {
                  return true;
               }
            }

            double dx = gp.getX() + 0.5 - me.x;
            double dz = gp.getZ() + 0.5 - me.z;
            if (!(dx * dx + dz * dz < 324.0) || !(Math.abs(gp.getY() - me.y) < 20.0) || !mc.level.hasChunkAt(gp)) {
               g.nearSince = 0L;
            } else if (g.nearSince == 0L) {
               g.nearSince = now;
            } else if (now - g.nearSince > 3000L) {
               g.nearSince = 0L;
               if (g.echo || g.combined || g.idx + 1 >= g.cands.size()) {
                  return true;
               }

               g.idx++;
            }

            return false;
         });
         if (echoGuess != null && !GUESSES.contains(echoGuess)) {
            echoGuess = null;
         }

         while (GUESSES.size() > Config.D.maxGuesses) {
            GUESSES.remove(0);
         }

         publish();
         debug = found.size()
            + Theme.tr(" exakt · ", " exact · ")
            + guesses.size()
            + Theme.tr(" Schätzungen", " guesses")
            + (arrowRange.isEmpty() ? "" : " · " + Theme.tr("Pfeil ", "arrow ") + arrowRange)
            + (echoGuess != null ? " · Echo (" + lastEchoCount + ")" : "");
      }
   }

   private static boolean onRay(Burrows.Guess g, Vec3 p) {
      double from = Math.hypot(p.x - g.origin.x, p.z - g.origin.z);
      return !(from < g.rMin - 10) && !(from > g.rMax + 10) ? distToRay(g.origin, g.dir, p) < 3.0 + from * 0.035 : false;
   }

   private static void addGuess(Burrows.Guess g) {
      if (!Config.D.keepOldGuesses) {
         GUESSES.removeIf(o -> !o.echo);
      } else {
         GUESSES.removeIf(o -> !o.echo && (o.pos().distSqr(g.pos()) < 64.0 || o.dir != null && onRay(g, Vec3.atCenterOf(o.pos()))));
      }

      GUESSES.add(g);
   }

   private static void combine(ClientLevel level, long now) {
      Burrows.Guess e = echoGuess;
      if (e != null && !e.combined) {
         Burrows.Guess a = null;

         for (Burrows.Guess g : GUESSES) {
            if (g.dir != null && (a == null || g.at > a.at)) {
               a = g;
            }
         }

         if (a != null) {
            Vec3 ep = Vec3.atCenterOf(e.pos());
            double from = Math.hypot(ep.x - a.origin.x, ep.z - a.origin.z);
            if (!(distToRay(a.origin, a.dir, ep) > 12.0 + from * 0.05) && !(from < a.rMin - 25) && !(from > a.rMax + 25)) {
               double horiz = Math.hypot(a.dir.x, a.dir.z);
               BlockPos best = null;
               double bs = Double.MAX_VALUE;

               for (double d = from - 12.0; d <= from + 12.0; d += 0.5) {
                  if (!(d < 2.0)) {
                     Vec3 on = a.origin.add(a.dir.scale(d / horiz));

                     for (int ddx = -1; ddx <= 1; ddx++) {
                        for (int ddz = -1; ddz <= 1; ddz++) {
                           BlockPos gp = ground(level, (int)Math.floor(on.x) + ddx, (int)Math.floor(on.z) + ddz, (int)Math.floor(ep.y));
                           if (gp != null) {
                              Vec3 c = Vec3.atCenterOf(gp);
                              double s = c.distanceTo(ep) + 2.0 * distToRay(a.origin, a.dir, c);
                              if (s < bs) {
                                 bs = s;
                                 best = gp;
                              }
                           }
                        }
                     }
                  }
               }

               if (best == null) {
                  best = e.pos();
               }

               Burrows.Guess c = new Burrows.Guess(List.of(best), -1, Theme.tr("Pfeil + Echo", "Arrow + echo"), now, false);
               c.origin = a.origin;
               c.dir = a.dir;
               c.rMin = a.rMin;
               c.rMax = a.rMax;
               c.combined = true;
               GUESSES.remove(a);
               GUESSES.remove(e);
               GUESSES.add(c);
               echoGuess = null;
            }
         }
      }
   }

   private static Burrows.Guess fromArrow(ClientLevel level, List<Burrows.P> pts, int[] range, int col, long now) {
      double cx = 0.0;
      double cy = 0.0;
      double cz = 0.0;

      for (Burrows.P p : pts) {
         cx += p.x();
         cy += p.y();
         cz += p.z();
      }

      cx /= pts.size();
      cy /= pts.size();
      cz /= pts.size();
      double[][] c = new double[3][3];

      for (Burrows.P p : pts) {
         double[] v = new double[]{p.x() - cx, p.y() - cy, p.z() - cz};

         for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
               c[i][j] = c[i][j] + v[i] * v[j];
            }
         }
      }

      double[] ax = new double[]{1.0, 0.1, 0.3};

      for (int it = 0; it < 40; it++) {
         double[] n = new double[3];

         for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
               n[i] += c[i][j] * ax[j];
            }
         }

         double l = Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
         if (l < 1.0E-9) {
            return null;
         }

         for (int i = 0; i < 3; i++) {
            ax[i] = n[i] / l;
         }
      }

      double minT = Double.MAX_VALUE;
      double maxT = -Double.MAX_VALUE;
      Burrows.P lo = null;
      Burrows.P hi = null;

      for (Burrows.P p : pts) {
         double t = (p.x() - cx) * ax[0] + (p.y() - cy) * ax[1] + (p.z() - cz) * ax[2];
         if (t < minT) {
            minT = t;
            lo = p;
         }

         if (t > maxT) {
            maxT = t;
            hi = p;
         }
      }

      if (maxT - minT < 1.0) {
         return null;
      }

      int nLo = 0;
      int nHi = 0;

      for (Burrows.P p : pts) {
         if (dist(p, lo) < 0.45) {
            nLo++;
         }

         if (dist(p, hi) < 0.45) {
            nHi++;
         }
      }

      if (nLo > nHi) {
         for (int i = 0; i < 3; i++) {
            ax[i] = -ax[i];
         }

         lo = hi;
      }

      Vec3 dir = new Vec3(ax[0], ax[1], ax[2]).normalize();
      Vec3 origin = new Vec3(lo.x(), lo.y() - 1.5, lo.z());
      arrowDir = dir;
      arrowRange = range[0] + "–" + range[1] + "m";
      double horizPerUnit = Math.hypot(dir.x, dir.z);
      if (horizPerUnit < 0.05) {
         return null;
      }

      Map<BlockPos, Double> seen = new LinkedHashMap<>();

      for (double d = Math.max(2, range[0]); d <= range[1]; d += 0.5) {
         double t = d / horizPerUnit;
         Vec3 onRay = origin.add(dir.scale(t));
         int bx = (int)Math.floor(onRay.x);
         int bz = (int)Math.floor(onRay.z);
         int by = (int)Math.floor(onRay.y);

         for (int ddx = -1; ddx <= 1; ddx++) {
            for (int ddz = -1; ddz <= 1; ddz++) {
               BlockPos ground = ground(level, bx + ddx, bz + ddz, by);
               if (ground != null && !seen.containsKey(ground)) {
                  Vec3 center = Vec3.atCenterOf(ground);
                  double from = Math.hypot(center.x - origin.x, center.z - origin.z);
                  if (!(from < range[0]) && !(from > range[1]) && !(from < 1.0)) {
                     double toRay = distToRay(origin, dir, center);
                     seen.put(ground, Math.round(toRay * 500000.0 / from * 100.0) / 100.0);
                  }
               }
            }
         }
      }

      List<Burrows.Cand> all = new ArrayList<>();

      for (Entry<BlockPos, Double> e : seen.entrySet()) {
         all.add(new Burrows.Cand(e.getKey(), e.getValue()));
      }

      all.sort(Comparator.comparingDouble(Burrows.Cand::score));
      List<BlockPos> picks = new ArrayList<>();

      for (Burrows.Cand cd : all) {
         boolean far = true;

         for (BlockPos q : picks) {
            if (q.distSqr(cd.pos()) < 16.0) {
               far = false;
               break;
            }
         }

         if (far) {
            picks.add(cd.pos());
         }

         if (picks.size() >= Math.max(1, Config.D.subGuesses + 1)) {
            break;
         }
      }

      if (picks.isEmpty()) {
         return null;
      }

      Burrows.Guess gs = new Burrows.Guess(picks, col, Theme.tr("Pfeil ", "Arrow ") + arrowRange, now, false);
      gs.origin = origin;
      gs.dir = dir;
      gs.rMin = range[0];
      gs.rMax = range[1];
      return gs;
   }

   private static double distToRay(Vec3 o, Vec3 d, Vec3 p) {
      Vec3 v = p.subtract(o);
      double t = Math.max(0.0, v.dot(d));
      return v.subtract(d.scale(t)).length();
   }

   private static Burrows.Guess fromEcho(ClientLevel level, List<Burrows.P> pts, long now) {
      int n = pts.size();
      double[] ts = new double[n];
      double[] xs = new double[n];
      double[] ys = new double[n];
      double[] zs = new double[n];

      for (int i = 0; i < n; i++) {
         ts[i] = i;
         xs[i] = pts.get(i).x();
         ys[i] = pts.get(i).y();
         zs[i] = pts.get(i).z();
      }

      double[] fx = fit(ts, xs, 3);
      double[] fy = fit(ts, ys, 3);
      double[] fz = fit(ts, zs, 3);
      if (fx != null && fy != null && fz != null) {
         double dx = fx[1];
         double dy = fy[1];
         double dz = fz[1];
         double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
         if (len < 1.0E-6) {
            return null;
         } else {
            double w = pitchWeight(dx, dy, dz);
            double t = 3.0 * w / len;
            double x = ev(fx, t);
            double y = ev(fy, t) - 0.5;
            double z = ev(fz, t);
            if (!Double.isNaN(x) && !Double.isNaN(y) && !Double.isNaN(z)) {
               BlockPos raw = BlockPos.containing(x, y, z);
               BlockPos g = level.hasChunkAt(raw) ? groundNear(level, raw, 6) : raw;
               return new Burrows.Guess(List.of(g != null ? g : raw), -11141121, "Echo", now, true);
            } else {
               return null;
            }
         }
      } else {
         return null;
      }
   }

   private static double pitchWeight(double dx, double dy, double dz) {
      double target = -Math.atan2(dy, Math.sqrt(dx * dx + dz * dz));
      double guess = target;
      double lo = -Math.PI / 2;
      double hi = Math.PI / 2;
      double res = Math.atan2(Math.sin(guess) - 0.75, Math.cos(guess));

      for (int i = 0; i < 100; i++) {
         if (res < target) {
            lo = guess;
         } else {
            hi = guess;
         }

         guess = (lo + hi) / 2.0;
         res = Math.atan2(Math.sin(guess) - 0.75, Math.cos(guess));
         if (res == target) {
            break;
         }
      }

      return Math.sqrt(24.0 * Math.sin(guess - Math.PI) + 25.0);
   }

   private static double ev(double[] c, double t) {
      double r = 0.0;

      for (int i = c.length - 1; i >= 0; i--) {
         r = r * t + c[i];
      }

      return r;
   }

   private static double[] fit(double[] t, double[] v, int deg) {
      int k = deg + 1;
      if (t.length <= deg) {
         return null;
      }

      double[][] m = new double[k][k + 1];

      for (int i = 0; i < t.length; i++) {
         double[] pw = new double[2 * k];
         pw[0] = 1.0;

         for (int p = 1; p < 2 * k; p++) {
            pw[p] = pw[p - 1] * t[i];
         }

         for (int r = 0; r < k; r++) {
            for (int c = 0; c < k; c++) {
               m[r][c] = m[r][c] + pw[r + c];
            }

            m[r][k] = m[r][k] + v[i] * pw[r];
         }
      }

      for (int col = 0; col < k; col++) {
         int piv = col;

         for (int r = col + 1; r < k; r++) {
            if (Math.abs(m[r][col]) > Math.abs(m[piv][col])) {
               piv = r;
            }
         }

         double[] tmp = m[col];
         m[col] = m[piv];
         m[piv] = tmp;
         if (Math.abs(m[col][col]) < 1.0E-12) {
            return null;
         }

         for (int r = 0; r < k; r++) {
            if (r != col) {
               double f = m[r][col] / m[col][col];

               for (int c = col; c <= k; c++) {
                  m[r][c] = m[r][c] - f * m[col][c];
               }
            }
         }
      }

      double[] out = new double[k];

      for (int i = 0; i < k; i++) {
         out[i] = m[i][k] / m[i][i];
      }

      return out;
   }

   static BlockPos ground(ClientLevel level, int x, int z, int y) {
      return !level.hasChunkAt(new BlockPos(x, y, z)) ? new BlockPos(x, y, z) : groundNear(level, new BlockPos(x, y, z), 24);
   }

   private static BlockPos groundNear(ClientLevel level, BlockPos p0, int range) {
      for (int dy = 0; dy <= range; dy++) {
         for (int s : dy == 0 ? new int[]{0} : new int[]{dy, -dy}) {
            BlockPos p = p0.offset(0, s, 0);
            if (validGround(level, p)) {
               return p;
            }
         }
      }

      return null;
   }

   static boolean validGround(ClientLevel level, BlockPos p) {
      if (!level.getBlockState(p).is(Blocks.GRASS_BLOCK)) {
         return false;
      }

      BlockState above = level.getBlockState(p.above());
      return above.isAir()
         || above.is(BlockTags.LEAVES)
         || above.is(BlockTags.FENCES)
         || above.is(BlockTags.FLOWERS)
         || above.is(Blocks.SHORT_GRASS)
         || above.is(Blocks.TALL_GRASS)
         || above.getCollisionShape(level, p.above()).isEmpty();
   }

   public static Burrows.Target target() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return null;
      }

      Vec3 me = mc.player.position();
      if (Config.D.focusRare) {
         Share.Waypoint w = Share.nearest(me);
         if (w != null) {
            return new Burrows.Target(w.pos(), -43521, w.mob(), 2);
         }
      }

      Burrows.Target best = null;
      double bd = Double.MAX_VALUE;

      for (Burrows.Found f : found) {
         double d = f.pos.distToCenterSqr(me);
         if (d < bd) {
            bd = d;
            best = new Burrows.Target(f.pos, f.kind.color, f.kind.label(), 0);
         }
      }

      for (Burrows.Guess g : guesses) {
         double d = g.pos().distToCenterSqr(me);
         if (d < bd) {
            bd = d;
            best = new Burrows.Target(g.pos(), g.color, g.echo ? "Echo" : "Guess", 1);
         }
      }

      if (!Config.D.focusRare) {
         Share.Waypoint w = Share.nearest(me);
         if (w != null && w.pos().distToCenterSqr(me) < bd) {
            best = new Burrows.Target(w.pos(), -43521, w.mob(), 2);
         }
      }

      return best;
   }

   private record Cand(BlockPos pos, double score) {
   }

   public static final class Found {
      public final BlockPos pos;
      public Burrows.Kind kind;
      boolean enchant;
      long seen;
      long first;

      Found(BlockPos p) {
         this.pos = p;
         this.first = System.currentTimeMillis();
      }

      public boolean ready() {
         return this.enchant && this.kind != null;
      }
   }

   public static final class Guess {
      public final List<BlockPos> cands;
      public final int color;
      public final String how;
      public final long at;
      public final boolean echo;
      int idx;
      long nearSince;
      Vec3 origin;
      Vec3 dir;
      int rMin;
      int rMax;
      public boolean combined;

      Guess(List<BlockPos> cands, int color, String how, long at, boolean echo) {
         this.cands = new ArrayList<>(cands);
         this.color = color;
         this.how = how;
         this.at = at;
         this.echo = echo;
      }

      public BlockPos pos() {
         return this.cands.get(Math.min(this.idx, this.cands.size() - 1));
      }

      public List<BlockPos> subs() {
         return this.idx + 1 < this.cands.size() ? this.cands.subList(this.idx + 1, this.cands.size()) : List.of();
      }

      public int index() {
         return this.idx;
      }
   }

   public enum Kind {
      START(-11141291),
      MOB(-43691),
      TREASURE(-22016);

      public final int color;

      Kind(int c) {
         this.color = c;
      }

      public String label() {
         return switch (this) {
            case START -> "Start";
            case MOB -> "Mob";
            case TREASURE -> "Treasure";
         };
      }
   }

   private record P(double x, double y, double z) {
   }

   public record Target(BlockPos pos, int color, String label, int kind) {
      public boolean exact() {
         return this.kind == 0;
      }
   }
}
