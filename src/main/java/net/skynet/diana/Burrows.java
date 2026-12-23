package net.skynet.diana;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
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
import net.skynet.compat.Pkt;

/**
 * Burrows (genau, aus ihren Partikeln) und Guesses (Pfeil nach dem Graben, Echo des Spatens). Gerechnet wird in
 * {@link BurrowMath}, geprüft gegen das gemerkte Gras aus {@link HubGround}. Rohdaten und Treffer stehen in
 * config/skynet/diana-log.txt.
 */
public final class Burrows {
   private static final Map<BlockPos, Burrows.Found> FOUND = new LinkedHashMap<>();
   public static volatile List<Burrows.Found> found = List.of();
   private static final List<Burrows.Guess> GUESSES = new ArrayList<>();
   /** Gegrabene Blöcke mit Sperre bis: Hypixel schickt nach dem Graben noch kurz Partikel, die den Burrow sonst zurückholen. */
   private static final Map<BlockPos, Long> DUG_AT = new LinkedHashMap<>();
   private static BlockPos clicked = null;
   private static long clickedAt = 0L;
   private static boolean hooked = false;
   /** Nummer des nächsten Burrows der zuletzt gegrabenen Kette, 0 = Kette fertig. */
   private static int nextStep = 0;
   public static volatile List<Burrows.Guess> guesses = List.of();
   private static Burrows.Guess echoGuess = null;
   public static volatile String arrowRange = "";
   public static volatile int chainPos = 0;
   public static volatile int chainLen = 0;
   public static volatile long lastActivity = 0L;
   public static volatile long spadeAt = 0L;
   public static volatile long burrowChatAt = 0L;
   public static volatile BlockPos lastDug = null;
   public static volatile String debug = "";
   private static Object lastLevel = null;
   private static final Pattern DUG = Pattern.compile("^[^:]*You dug out a Griffin Burrow!\\s*\\((\\d{1,4})/(\\d{1,4})\\)");
   private static final Pattern FINISHED = Pattern.compile("^[^:]*You finished the Griffin burrow chain!\\s*\\((\\d{1,4})/(\\d{1,4})\\)");

   /** Reichweite je Pfeilfarbe: Farbe r/g/b, von, bis, Anzeigefarbe. */
   private static final int[][] RANGES = {
      {0, 128, 0, 0, 117, -11141291}, {255, 255, 0, 112, 282, -171}, {255, 0, 0, 281, 600, -43691}
   };
   /** Staubpunkte je Farbe. Sie werden immer gesammelt, weil der Pfeil auch vor der Chatzeile kommen kann. */
   @SuppressWarnings("unchecked")
   private static final List<Burrows.Dust>[] DUST = new List[]{new ArrayList<>(), new ArrayList<>(), new ArrayList<>()};
   private static final List<Burrows.Seen> RECENT = new ArrayList<>();
   private static Burrows.Pending pending = null;

   /** Die laufende Echo-Spur und ihr Stand. */
   private static final List<BurrowMath.V> ECHO = new ArrayList<>();
   private static long echoAt = 0L;
   private static int echoDone = 0;
   private static BurrowMath.End echoEnd = null;

   /** Trefferquote dieser Sitzung: genau / alle Guesses, zu denen der Burrow danach gegraben wurde. */
   private static int exactHits = 0;
   private static int checked = 0;

   private static final ExecutorService LOG = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "SkyNet Diana log");
      t.setDaemon(true);
      return t;
   });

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

   /** Nur merken: Eine laufende Spur bleibt, auch wenn man mehrmals klickt. Neu begonnen wird erst mit neuen Partikeln. */
   public static void onSpadeUse() {
      spadeAt = System.currentTimeMillis();
      lastActivity = spadeAt;
   }

   private static boolean near(float a, float b) {
      return Math.abs(a - b) < 0.006F;
   }

   public static void onParticle(ClientboundLevelParticlesPacket packet) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null || !Config.D.enabled) {
         return;
      }
      Pkt p = Pkt.of(packet);
      ParticleOptions o = p.type();
      int count = p.count();
      float speed = p.speed();
      long now = System.currentTimeMillis();
      if (o.getType() == ParticleTypes.DUST) {
         if (count == 0 && near(speed, 1.0F)) {
            dust(mc, p, now);
         }
         return;
      }
      int type = -2;
      if (o.getType() == ParticleTypes.ENCHANT && count == 5 && near(speed, 0.05F) && near(p.ox(), 0.5F) && near(p.oy(), 0.4F) && near(p.oz(), 0.5F)) {
         type = -1;
      } else if (o.getType() == ParticleTypes.ENCHANTED_HIT && count == 4 && near(speed, 0.01F) && near(p.ox(), 0.5F) && near(p.oy(), 0.1F) && near(p.oz(), 0.5F)) {
         type = 0;
      } else if (o.getType() == ParticleTypes.CRIT && count == 3 && near(speed, 0.01F) && near(p.ox(), 0.5F) && near(p.oy(), 0.1F) && near(p.oz(), 0.5F)) {
         type = 1;
      } else if (o.getType() == ParticleTypes.DRIPPING_LAVA && count == 2 && near(speed, 0.01F) && near(p.ox(), 0.35F) && near(p.oy(), 0.1F) && near(p.oz(), 0.35F)) {
         type = 2;
      }
      if (type >= -1) {
         BlockPos pos = snap(mc.level, BlockPos.containing(p.x(), p.y(), p.z()).below());
         if (justDug(pos, now)) {
            return;
         }
         Burrows.Found f = FOUND.computeIfAbsent(pos, Burrows.Found::new);
         if (type == -1) {
            f.enchant = true;
         } else {
            f.kind = Burrows.Kind.values()[type];
         }
         f.seen = now;
         lastActivity = now;
      } else if (o.getType() == ParticleTypes.DRIPPING_LAVA && count == 2 && near(speed, -0.5F)) {
         echoPoint(mc, new BurrowMath.V(p.x(), p.y(), p.z()), now);
      }
   }

   private static boolean justDug(BlockPos pos, long now) {
      for (Map.Entry<BlockPos, Long> e : DUG_AT.entrySet()) {
         if (now < e.getValue() && e.getKey().distSqr(pos) <= 2.0) {
            return true;
         }
      }
      return false;
   }

   /** Nimmt einen gegrabenen Burrow weg und lässt ihn für die Zeit auch durch späte Partikel nicht wiederkommen. */
   private static void forget(BlockPos pos, long ms) {
      long now = System.currentTimeMillis();
      FOUND.keySet().removeIf(q -> q.distSqr(pos) <= 2.0);
      DUG_AT.values().removeIf(t -> t < now);
      DUG_AT.merge(pos.immutable(), now + ms, Math::max);
   }

   private static void click(BlockPos pos) {
      if (holdingSpade()) {
         clicked = pos.immutable();
         clickedAt = System.currentTimeMillis();
      }
   }

   private static void hook() {
      if (!hooked) {
         hooked = true;
         net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> {
            if (level.isClientSide()) {
               click(pos);
            }
            return net.minecraft.world.InteractionResult.PASS;
         });
         net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide()) {
               click(hit.getBlockPos());
            }
            return net.minecraft.world.InteractionResult.PASS;
         });
      }
   }

   /** Liegt die Partikelhöhe knapp neben der Blockgrenze, ist der Block darüber oder darunter gemeint. */
   private static BlockPos snap(ClientLevel level, BlockPos pos) {
      if (FOUND.containsKey(pos) || !level.hasChunkAt(pos) || validGround(level, pos)) {
         return pos;
      }
      return validGround(level, pos.above()) ? pos.above() : validGround(level, pos.below()) ? pos.below() : pos;
   }

   // ---------- Pfeil ----------

   private static void dust(Minecraft mc, Pkt p, long now) {
      float s = Math.max(p.ox(), Math.max(p.oy(), p.oz())) <= 1.001F ? 255.0F : 1.0F;
      int r = Math.round(p.ox() * s);
      int g = Math.round(p.oy() * s);
      int b = Math.round(p.oz() * s);
      for (int i = 0; i < RANGES.length; i++) {
         if (Math.abs(r - RANGES[i][0]) <= 3 && Math.abs(g - RANGES[i][1]) <= 3 && Math.abs(b - RANGES[i][2]) <= 3) {
            if (mc.player.position().distanceToSqr(p.x(), p.y(), p.z()) < 100.0 && DUST[i].size() < 400) {
               DUST[i].add(new Burrows.Dust(new BurrowMath.V(p.x(), p.y(), p.z()), now));
            }
            return;
         }
      }
   }

   private static void arrows(long now) {
      for (int i = 0; i < DUST.length; i++) {
         List<Burrows.Dust> l = DUST[i];
         l.removeIf(d -> now - d.at > 3000L);
         if (l.size() < 10) {
            continue;
         }
         long last = l.get(l.size() - 1).at;
         // Der Pfeil kommt in einem Schwung: rechnen, sobald er steht (100 ms nichts Neues) oder reichlich Punkte da sind
         if (now - last < 100L && l.size() < 60) {
            continue;
         }
         List<BurrowMath.V> pts = new ArrayList<>();
         for (Burrows.Dust d : l) {
            pts.add(d.p);
         }
         if (pts.size() > 90) {
            pts = new ArrayList<>(pts.subList(pts.size() - 90, pts.size()));
         }
         BurrowMath.Ray ray = BurrowMath.arrow(pts);
         if (ray == null) {
            if (now - last > 600L) {
               if (now - burrowChatAt < 5000L) {
                  log("PFEIL unlesbar", pts);
               }
               l.clear();
            }
            continue;
         }
         l.clear();
         boolean old = false;
         for (Burrows.Seen s : RECENT) {
            if (s.ray.origin().dist(ray.origin()) < 0.01 && s.ray.dir().dist(ray.dir()) < 0.002) {
               s.at = now; // Hypixel zeichnet denselben Pfeil mehrmals
               old = true;
            }
         }
         RECENT.removeIf(s -> now - s.at > 20000L);
         if (!old) {
            RECENT.add(new Burrows.Seen(ray, now));
            pending = new Burrows.Pending(ray, i, now);
            log("PFEIL " + RANGES[i][3] + "-" + RANGES[i][4], pts);
         }
      }
   }

   /** Der Pfeil gilt nur, wenn man selbst gerade gegraben hat (Chatzeile kurz davor oder danach). */
   private static void usePending(ClientLevel level, long now) {
      Burrows.Pending p = pending;
      if (p == null) {
         return;
      }
      if (now - p.at > 3000L) {
         pending = null;
         return;
      }
      if (Math.abs(p.at - burrowChatAt) > 3000L) {
         return;
      }
      pending = null;
      // Der Pfeil beginnt über dem gegrabenen Block: kam er erst nach der Chatzeile, ist der Burrow jetzt sicher bekannt
      BlockPos from = BlockPos.containing(p.ray.origin().x(), p.ray.origin().y(), p.ray.origin().z());
      if (lastDug == null || from.distSqr(lastDug) < 144.0) {
         forget(from, 60000L);
      }
      Burrows.Guess g = new Burrows.Guess(List.of(), RANGES[p.range][5], "", now, false);
      g.step = nextStep;
      g.ray = p.ray;
      g.rMin = RANGES[p.range][3];
      g.rMax = RANGES[p.range][4];
      if (aim(level, g)) {
         arrowRange = g.rMin + "–" + g.rMax + "m";
         GUESSES.removeIf(o -> !o.echo && (o.step == 0 || o.pos().distSqr(g.pos()) < 64.0));
         if (!Config.D.keepOldGuesses) {
            // andere angefangene Ketten bleiben stehen, aber höchstens zwei
            while (GUESSES.stream().filter(o -> !o.echo).count() > 2) {
               GUESSES.remove(GUESSES.stream().filter(o -> !o.echo).findFirst().get());
            }
         }
         GUESSES.add(g);
         log("GUESS Pfeil " + g.pos().toShortString() + (g.exact ? " genau" : " ungefähr") + " Fehler=" + g.err + " Plätze=" + g.cands, null);
      } else {
         log("GUESS Pfeil ohne Treffer", null);
      }
   }

   /** Rechnet die möglichen Blöcke eines Pfeils aus (nochmal, wenn mehr Chunks bekannt sind). */
   private static boolean aim(ClientLevel level, Burrows.Guess g) {
      BurrowMath.Hits h = BurrowMath.hits(g.ray, g.rMin, g.rMax, (x, y, z) -> HubGround.check(level, x, y, z));
      List<BlockPos> picks = new ArrayList<>();
      int max = Math.max(3, Config.D.subGuesses + 1);
      double first = h.list().isEmpty() ? 0.0 : h.list().get(0).cost();
      for (BurrowMath.Hit c : h.list()) {
         BlockPos p = new BlockPos(c.x(), c.y(), c.z());
         boolean far = true;
         for (BlockPos q : picks) {
            far &= q.distSqr(p) >= (h.exact() ? 1.0 : 9.0);
         }
         if (far) {
            picks.add(p);
         }
         if (picks.size() >= max || c.cost() > first + 13.0) {
            break;
         }
      }
      if (picks.isEmpty()) {
         return false;
      }
      g.cands.clear();
      g.cands.addAll(picks);
      g.idx = 0;
      g.exact = h.exact();
      g.err = h.err();
      return true;
   }

   // ---------- Echo ----------

   private static void echoPoint(Minecraft mc, BurrowMath.V v, long now) {
      if (now - spadeAt > 6000L && ECHO.isEmpty()) {
         return;
      }
      if (!ECHO.isEmpty() && now - echoAt < 1500L) {
         for (BurrowMath.V q : ECHO) {
            if (q.dist(v) < 0.01) {
               return; // Hypixel schickt Punkte doppelt
            }
         }
         BurrowMath.V last = ECHO.get(ECHO.size() - 1);
         if (last.dist(v) <= 3.0) {
            // nach hinten springt die Spur nie: das wäre der Anfang einer zweiten
            if (ECHO.size() < 3 || v.sub(last).dot(last.sub(ECHO.get(ECHO.size() - 3))) > 0.0) {
               ECHO.add(v);
               echoAt = now;
               return;
            }
         }
      }
      // Neue Spur: beginnt immer beim Spieler, kurz nach dem Rechtsklick
      if (now - spadeAt < 3000L && mc.player.getEyePosition().distanceToSqr(v.x(), v.y(), v.z()) < 25.0) {
         logEcho();
         ECHO.clear();
         ECHO.add(v);
         echoAt = now;
         echoDone = 0;
         echoEnd = null;
         dropEcho();
         for (Burrows.Guess g : GUESSES) {
            g.combined = false;
         }
      }
   }

   private static void dropEcho() {
      if (echoGuess != null) {
         GUESSES.remove(echoGuess);
         echoGuess = null;
      }
   }

   private static void echo(ClientLevel level, long now) {
      if (ECHO.size() < 6 || ECHO.size() == echoDone) {
         if (!ECHO.isEmpty() && now - echoAt > 2000L) {
            logEcho();
            ECHO.clear();
         }
         return;
      }
      echoDone = ECHO.size();
      BurrowMath.End e = BurrowMath.echo(ECHO);
      if (e == null || e.err() > 25.0) {
         return;
      }
      echoEnd = e;
      BlockPos raw = BlockPos.containing(e.pos().x(), e.pos().y() - 0.5, e.pos().z());
      BlockPos best = raw;
      if (HubGround.check(level, raw.getX(), raw.getY(), raw.getZ()) != 1) {
         // nächster Grasblock im Rahmen der Ungenauigkeit
         int r = (int)Math.min(6.0, Math.ceil(e.err()) + 2.0);
         double bd = Double.MAX_VALUE;
         for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
               for (int dy = -r - 2; dy <= r + 2; dy++) {
                  double d = Math.sqrt(dx * dx + dz * dz + dy * dy * 0.6);
                  if (d < bd && HubGround.check(level, raw.getX() + dx, raw.getY() + dy, raw.getZ() + dz) == 1) {
                     bd = d;
                     best = raw.offset(dx, dy, dz);
                  }
               }
            }
         }
      }
      dropEcho();
      echoGuess = new Burrows.Guess(List.of(best), -11141121, "Echo ±" + String.format(Locale.ROOT, "%.1f", e.err()) + "m", now, true);
      GUESSES.add(echoGuess);
   }

   /** Liegt das Echo auf einem der möglichen Pfeil-Blöcke, ist das der Burrow. Gilt immer mit dem neuesten Echo-Stand. */
   private static void combine() {
      if (echoGuess == null || echoEnd == null) {
         return;
      }
      Burrows.Guess a = null;
      for (Burrows.Guess g : GUESSES) {
         if (g.ray != null && (a == null || g.at > a.at)) {
            a = g;
         }
      }
      if (a == null) {
         return;
      }
      double tol = Math.max(4.0, 3.0 * echoEnd.err());
      Vec3 e = new Vec3(echoEnd.pos().x(), echoEnd.pos().y() - 0.5, echoEnd.pos().z());
      BlockPos best = null;
      double bd = tol * tol;
      // alle Blöcke auf dem Strahl, nicht nur die angezeigten
      ClientLevel level = Minecraft.getInstance().level;
      for (BurrowMath.Hit h : BurrowMath.hits(a.ray, a.rMin, a.rMax, (x, y, z) -> HubGround.check(level, x, y, z)).list()) {
         if (h.off() > 3.0 * (a.err * h.dist() + 1.0E-5)) {
            continue;
         }
         BlockPos p = new BlockPos(h.x(), h.y(), h.z());
         double d = p.distToCenterSqr(e);
         if (d < bd) {
            bd = d;
            best = p;
         }
      }
      if (best != null) {
         BlockPos b = best;
         a.cands.remove(b);
         a.cands.add(0, b);
         a.idx = 0;
         a.combined = true;
         dropEcho();
      }
   }

   // ---------- Chat ----------

   public static void onChat(String raw) {
      String s = Theme.strip(raw).trim();
      boolean dug = false;
      Matcher m;
      int step = 0;
      if ((m = DUG.matcher(s)).find()) {
         chainPos = Integer.parseInt(m.group(1));
         chainLen = Integer.parseInt(m.group(2));
         step = chainPos;
         nextStep = chainPos + 1;
         dug = true;
      } else if ((m = FINISHED.matcher(s)).find()) {
         chainPos = 0;
         chainLen = Integer.parseInt(m.group(2));
         step = Integer.parseInt(m.group(1));
         nextStep = 0;
         dug = true;
         Config.D.chains++;
         Stats.chain();
      }

      if (s.startsWith("Poof! You have cleared your griffin burrows")) {
         clear();
      } else {
         // Zuerst der Zeitstempel: ohne ihn gilt der nächste Pfeil nicht, also darf ihn kein Fehler weiter unten verhindern
         if (dug || s.contains("Defeat all the burrow defenders") || s.contains("Defeat the burrow defenders")) {
            burrowChatAt = System.currentTimeMillis();
            lastActivity = burrowChatAt;
         }

         if (dug) {
            Config.D.burrows++;
            Stats.burrow();
            burrowDug(step);
            Config.save();
         }
      }
   }

   private static void burrowDug(int step) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return;
      }
      long now = System.currentTimeMillis();
      Vec3 me = mc.player.position();
      BlockPos best = null;
      boolean sure = false;
      double bd = 81.0;
      for (BlockPos p : FOUND.keySet()) {
         double d = p.distToCenterSqr(me);
         if (d < bd) {
            bd = d;
            best = p;
         }
      }
      // Der Block, der mit dem Spaten angeklickt wurde
      if (clicked != null && now - clickedAt < 3000L && clicked.distToCenterSqr(me) < 81.0) {
         best = clicked;
         sure = true;
      }
      // Der Pfeil beginnt genau über dem gegrabenen Block
      Burrows.Pending p = pending;
      if (p != null && now - p.at < 3000L) {
         BurrowMath.V o = p.ray.origin();
         BlockPos from = BlockPos.containing(o.x(), o.y(), o.z());
         if (from.distToCenterSqr(me) < 81.0) {
            best = from;
            sure = true;
         }
      }
      clicked = null;
      if (best != null) {
         forget(best, sure ? 60000L : 2500L);
         measure(best, step);
      }
      lastDug = best != null ? best : mc.player.blockPosition();
      // Jeder Guess kennt seine Nummer in der Kette. Burrow k gegraben: der nächste Guess mit Nummer k ist erledigt, egal wie weit er daneben lag.
      Burrows.Guess done = null;
      for (Burrows.Guess g : GUESSES) {
         if (!g.echo && step > 1 && g.step == step && now - g.at > 300L && (done == null || g.pos().distSqr(lastDug) < done.pos().distSqr(lastDug))) {
            done = g;
         }
      }
      GUESSES.remove(done);
      GUESSES.removeIf(g -> g.pos().distToCenterSqr(me) < 144.0 && now - g.at > 1500L);
      log("GEGRABEN " + step + "/" + chainLen + " " + lastDug.toShortString() + (sure ? "" : " unsicher") + (done == null ? "" : " Guess erledigt " + done.pos().toShortString())
         + " offen=" + GUESSES.size() + " Burrows=" + FOUND.size(), null);
      dropEcho();
      logEcho();
      ECHO.clear();
      echoEnd = null;
      publish();
   }

   /** Vergleicht den Guess mit dem Block, der dann wirklich gegraben wurde. */
   private static void measure(BlockPos dug, int step) {
      Burrows.Guess near = null;
      List<Burrows.Guess> all = new ArrayList<>(GUESSES);
      if (arrived != null) {
         all.add(arrived);
      }
      arrived = null;
      for (Burrows.Guess g : all) {
         // andere Ketten nicht mitzählen: der Guess muss zu diesem Burrow der Kette gehören (Echo und unbekannte immer)
         if (g.first == null || System.currentTimeMillis() - g.at <= 1500L || g.step > 0 && step > 0 && g.step != step) {
            continue;
         }
         if (near == null || g.first.distSqr(dug) < near.first.distSqr(dug)) {
            near = g;
         }
      }
      if (near == null || near.first.distSqr(dug) > 2500.0) {
         return;
      }
      double off = Math.sqrt(near.first.distSqr(dug));
      checked++;
      if (off < 1.5) {
         exactHits++;
      }
      log(String.format(Locale.ROOT, "ERGEBNIS gegraben %s, Guess %s, daneben %.1f Blöcke (%s%s%s), Quote %d/%d", dug.toShortString(), near.first.toShortString(), off,
         near.echo ? "Echo" : "Pfeil", near.exact ? " genau" : "", near.combined ? " + Echo" : "", exactHits, checked), null);
   }

   /** Guess, der schon durch den gefundenen Burrow ersetzt ist, für die Trefferquote. */
   private static Burrows.Guess arrived = null;

   public static void clear() {
      FOUND.clear();
      DUG_AT.clear();
      clicked = null;
      nextStep = 0;
      found = List.of();
      GUESSES.clear();
      echoGuess = null;
      echoEnd = null;
      arrived = null;
      pending = null;
      RECENT.clear();
      ECHO.clear();
      for (List<Burrows.Dust> l : DUST) {
         l.clear();
      }
      arrowRange = "";
      publish();
   }

   private static void publish() {
      List<Burrows.Guess> l = new ArrayList<>(GUESSES.size());
      for (Burrows.Guess g : GUESSES) {
         if (g.first == null) {
            g.first = g.pos();
         }
         if (!g.echo || Config.D.showEcho) {
            l.add(g);
         }
      }
      guesses = l;
   }

   private static int ticks = 0;

   public static void tick(Minecraft mc) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      if (mc.level != lastLevel) {
         lastLevel = mc.level;
         clear();
         HubGround.newWorld();
      }
      hook();
      long now = System.currentTimeMillis();
      Vec3 me = mc.player.position();
      boolean spade = holdingSpade();
      ticks++;
      // Boden nur merken, wenn die Tab-Liste sicher den Hub nennt
      if (ticks % 2 == 0 && active() && Island.area().equalsIgnoreCase("Hub")) {
         HubGround.tick(mc);
      }
      FOUND.values().removeIf(fx -> now - fx.seen > 600000L || spade && now - fx.seen > 1500L && fx.pos.distToCenterSqr(me) < 196.0);
      List<Burrows.Found> fl = new ArrayList<>();
      for (Burrows.Found f : FOUND.values()) {
         if (f.ready()) {
            fl.add(f);
         }
      }
      found = fl;

      arrows(now);
      usePending(mc.level, now);
      echo(mc.level, now);
      if (ticks % 20 == 0) {
         // unterwegs werden neue Chunks sichtbar: Plätze, an denen kein Gras ist, fallen dann weg
         for (Burrows.Guess g : GUESSES) {
            if (g.ray != null && !g.combined && g.idx == 0 && g.cands.size() > 1) {
               aim(mc.level, g);
            }
         }
      }
      combine();

      long keep = Config.D.guessMinutes * 60000L;
      GUESSES.removeIf(g -> {
         if (now - g.at > (g.echo ? 120000L : keep)) {
            return true;
         }
         BlockPos gp = g.pos();
         for (Burrows.Found fx : fl) {
            // der Burrow selbst ist sichtbar: Guess hat seine Arbeit getan
            double off = fx.pos.distSqr(gp);
            if (off < (g.echo ? 64 : 20) || g.exact && g.cands.contains(fx.pos) || !g.echo && !g.exact && fx.kind != Burrows.Kind.START && off < 900.0) {
               arrived = g;
               return true;
            }
         }
         double dx = gp.getX() + 0.5 - me.x;
         double dz = gp.getZ() + 0.5 - me.z;
         if (!spade || dx * dx + dz * dz > 324.0 || Math.abs(gp.getY() - me.y) > 20.0 || !mc.level.hasChunkAt(gp)) {
            g.nearSince = 0L;
         } else if (g.nearSince == 0L) {
            g.nearSince = now;
         } else if (now - g.nearSince > 3000L) {
            // 3 Sekunden mit Spaten daneben und keine Burrow-Partikel: nächster möglicher Platz
            g.nearSince = 0L;
            if (g.echo || g.idx + 1 >= g.cands.size()) {
               log("GUESS leer " + gp.toShortString(), null);
               return true;
            }
            g.combined = false;
            g.idx++;
         }
         return false;
      });
      if (echoGuess != null && !GUESSES.contains(echoGuess)) {
         echoGuess = null;
         echoEnd = null;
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
         + (checked > 0 ? " · " + Theme.tr("Treffer ", "hits ") + exactHits + "/" + checked : "")
         + (echoGuess != null ? " · " + echoGuess.how : "");
   }

   // ---------- Protokoll ----------

   private static void logEcho() {
      if (ECHO.size() >= 6) {
         log("ECHO " + ECHO.size() + (echoEnd == null ? "" : " Ende " + echoEnd.pos() + " Fehler=" + echoEnd.err()), ECHO);
      }
   }

   private static void log(String what, List<BurrowMath.V> pts) {
      StringBuilder b = new StringBuilder(java.time.LocalDateTime.now().withNano(0).toString()).append(' ').append(what);
      if (pts != null) {
         for (BurrowMath.V v : pts) {
            b.append("\n  ").append(v.x()).append(' ').append(v.y()).append(' ').append(v.z());
         }
      }
      String line = b.append('\n').toString();
      LOG.execute(() -> {
         try {
            Path f = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("diana-log.txt");
            Files.createDirectories(f.getParent());
            if (Files.exists(f) && Files.size(f) > 2_000_000L) {
               Files.move(f, f.resolveSibling("diana-log.old.txt"), StandardCopyOption.REPLACE_EXISTING);
            }
            Files.writeString(f, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
         } catch (Exception ignored) {
         }
      });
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

   private record Dust(BurrowMath.V p, long at) {
   }

   private record Pending(BurrowMath.Ray ray, int range, long at) {
   }

   private static final class Seen {
      final BurrowMath.Ray ray;
      long at;

      Seen(BurrowMath.Ray ray, long at) {
         this.ray = ray;
         this.at = at;
      }
   }

   public static final class Found {
      public final BlockPos pos;
      public Burrows.Kind kind;
      boolean enchant;
      long seen;

      Found(BlockPos p) {
         this.pos = p;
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
      /** Strahl trifft den Block auf den Millimeter, nicht bloß ungefähr. */
      public boolean exact;
      public boolean combined;
      double err;
      int idx;
      /** Der wievielte Burrow der Kette das ist, 0 = unbekannt. */
      public int step;
      long nearSince;
      BurrowMath.Ray ray;
      int rMin;
      int rMax;
      /** Zuerst angezeigter Platz (für die Trefferquote). */
      BlockPos first;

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
         return this.idx + 1 < this.cands.size() ? List.copyOf(this.cands.subList(this.idx + 1, this.cands.size())) : List.of();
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

   public record Target(BlockPos pos, int color, String label, int kind) {
      public boolean exact() {
         return this.kind == 0;
      }
   }
}
