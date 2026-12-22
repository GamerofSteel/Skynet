package net.skynet.slayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.skynet.compat.Mc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * Special-Zealot-Tracker (End). Hypixel hat KEINE garantierte Pity: jede Zealot-Tötung würfelt 1/420
 * (Bruiser 1/380). Angezeigt werden Kills seit dem letzten Special (gegen den Schnitt 420), die Chance,
 * bis jetzt einen gehabt zu haben, Zealots/h, Eyes/h, Session und Lebenszeit.
 * Kill = Zealot stirbt, den der Spieler in den letzten 5 s geschlagen hat ODER der binnen 12 Blöcken stirbt,
 * ohne dass ein anderer Spieler näher steht (Bogen/Fähigkeiten). Special = eigene Chat-Meldung (verlässlich).
 */
public final class ZealotTracker {
   static final double ODDS = 420.0;
   private static final Map<Integer, Long> HIT = new HashMap<>();
   private static final Set<Integer> ZEALOTS = new HashSet<>();
   private static final Set<Integer> COUNTED = new HashSet<>();
   private static final List<LivingEntity> SPECIALS = new ArrayList<>();
   /** IDs der Special Zealots (für den Glow-Mixin) */
   public static volatile Set<Integer> specialIds = Set.of();
   /** zuletzt ein Special gespawnt/gesehen → dessen Summoning Eye ist kein Slayer-Drop */
   private static volatile long lastSpecialAt = 0L;
   /** eigener Special Zealot (Entity-ID), -1 = keiner */
   private static volatile int ownSpecial = -1;
   private static final List<LivingEntity> OWN = new java.util.concurrent.CopyOnWriteArrayList<>();
   private static long sessKills = 0L;
   private static long sessSpecials = 0L;
   private static long sessEyes = 0L;
   private static long activeMs = 0L;
   private static long lastKill = 0L;
   private static long lastTick = 0L;
   private static int scan = 0;
   private static int nearby = 0;
   /** letzter Schlag auf einen Zealot */
   private static long lastHit = 0L;

   private ZealotTracker() {
   }

   public static void onAttack(Entity e) {
      if (e instanceof LivingEntity) {
         long now = System.currentTimeMillis();
         HIT.put(e.getId(), now);
         if (ZEALOTS.contains(e.getId())) {
            lastHit = now;
         }
      }
   }

   public static void onChat(String raw) {
      String s = Theme.strip(raw).trim();
      if (s.startsWith("A special Zealot has spawned nearby")) {
         lastSpecialAt = System.currentTimeMillis();
         Config.D.zealotSpecials++;
         if (!net.skynet.common.Sessions.paused("zealot")) {
            sessSpecials++;
         }
         Config.D.zealotSince = 0L;
         Config.save();
      } else if (s.contains("DROP!") && s.contains("Summoning Eye") && !s.contains(":")) {
         Config.D.zealotEyes++;
         if (!net.skynet.common.Sessions.paused("zealot")) {
            sessEyes++;
         }
         Config.save();
      }
   }

   static boolean inEnd(Minecraft mc) {
      return mc.level != null && mc.level.dimension() == Level.END;
   }

   public static void tick(Minecraft mc) {
      long now = System.currentTimeMillis();
      if (lastTick > 0L && lastKill > 0L && now - lastKill < 90_000L && !net.skynet.common.Sessions.paused("zealot")) {
         activeMs += Math.min(1000L, now - lastTick);
      }
      lastTick = now;
      if (mc.level == null || mc.player == null || !Config.D.zealotHud) {
         HIT.clear();
         specialIds = Set.of();
         ownSpecial = -1;
         OWN.clear();
         ZEALOTS.clear();
         COUNTED.clear();
         SPECIALS.clear();
         return;
      }
      HIT.values().removeIf(t -> now - t > 5000L);

      // Zealots erkennen wie bei den Slayern: Namensschild (Armor Stand / Text-Display) mit „Zealot“
      // (auch „Zealot Bruiser“) über einem Mob, oder der Mob trägt den Namen selbst. Alle 5 Ticks.
      if (++scan % 5 == 0) {
         List<Entity> tags = new ArrayList<>();
         List<LivingEntity> mobs = new ArrayList<>();
         for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || e.isRemoved() || e.distanceToSqr(mc.player) > 48 * 48) {
               continue;
            }
            boolean nameTag = e instanceof ArmorStand || !(e instanceof LivingEntity);
            if (nameTag) {
               if (e.getCustomName() != null && !e.getCustomName().getString().isBlank()) {
                  tags.add(e);
               }
            } else if (e instanceof LivingEntity le && !(e instanceof Player)) {
               mobs.add(le);
            }
         }
         // Slayer-Bosse/Minibosse (eigene und fremde) nie als Zealot
         Set<Entity> slayerMobs = new HashSet<>();
         for (Entities.Target tg : Entities.targets) {
            slayerMobs.add(tg.mob);
         }
         // Jedes Schild gehört genau zum nächsten Mob darunter; ein Mob ist Zealot, wenn SEIN nächstes Schild „Zealot“ sagt
         Map<LivingEntity, Entity> nearestTag = new HashMap<>();
         Map<LivingEntity, Double> nearestD = new HashMap<>();
         for (Entity a : tags) {
            LivingEntity best = null;
            double bd = 2.25;
            for (LivingEntity m : mobs) {
               double dx = a.getX() - m.getX();
               double dz = a.getZ() - m.getZ();
               double dy = a.getY() - m.getY();
               double d = dx * dx + dz * dz;
               if (d < bd && dy > -0.5 && dy < 4.5) {
                  bd = d;
                  best = m;
               }
            }
            if (best != null && bd < nearestD.getOrDefault(best, Double.MAX_VALUE)) {
               nearestD.put(best, bd);
               nearestTag.put(best, a);
            }
         }
         Set<Integer> now5 = new HashSet<>();
         SPECIALS.clear();
         nearby = 0;
         for (LivingEntity m : mobs) {
            if (slayerMobs.contains(m)) {
               continue;
            }
            Entity tag = nearestTag.get(m);
            String n = tag != null ? Theme.strip(tag.getCustomName().getString())
               : m.getCustomName() != null ? Theme.strip(m.getCustomName().getString()) : "";
            boolean z = n.contains("Zealot") && !n.contains("Voidgloom") && !n.contains("Voidling") && !n.contains("Voidcrazed");
            if (m.isAlive() && Mc.carried(m) != null && Mc.carried(m).is(Blocks.END_PORTAL_FRAME)) {
               SPECIALS.add(m);
               z = true;
            }
            if (z) {
               now5.add(m.getId());
               if (m.isAlive() && m.distanceToSqr(mc.player) < 24 * 24) {
                  nearby++;
               }
            }
         }
         // gerade sterbende behalten, sonst neu aufbauen (falsch zugeordnete Mobs fallen so wieder raus)
         for (int id : ZEALOTS) {
            Entity e = mc.level.getEntity(id);
            if (e instanceof LivingEntity le && le.isDeadOrDying()) {
               now5.add(id);
            }
         }
         ZEALOTS.clear();
         ZEALOTS.addAll(now5);

         // Eigener Special: nach der eigenen Chat-Meldung der nächste Special beim Spieler
         if (ownSpecial >= 0) {
            Entity e = mc.level.getEntity(ownSpecial);
            if (e == null || !e.isAlive()) {
               ownSpecial = -1;
            }
         }
         if (ownSpecial < 0 && now - lastSpecialAt < 6000L) {
            double bd = 30 * 30;
            for (LivingEntity em : SPECIALS) {
               double d = em.distanceToSqr(mc.player);
               if (d < bd) {
                  bd = d;
                  ownSpecial = em.getId();
               }
            }
         }
      }
      // Tode zählen
      for (Iterator<Integer> it = ZEALOTS.iterator(); it.hasNext(); ) {
         int id = it.next();
         Entity e = mc.level.getEntity(id);
         if (e == null) {
            it.remove();
            continue;
         }
         if (e instanceof LivingEntity m && m.isDeadOrDying() && COUNTED.add(id)) {
            if (mine(mc, m, now)) {
               kill(now);
            }
            it.remove();
         }
      }
      if (COUNTED.size() > 512) {
         COUNTED.clear();
      }

      List<LivingEntity> mineS = new ArrayList<>();
      for (LivingEntity m : SPECIALS) {
         if (m.getId() == ownSpecial) {
            mineS.add(m);
         }
      }
      OWN.clear();
      OWN.addAll(mineS);
      specialIds = ownSpecial >= 0 ? Set.of(ownSpecial) : Set.of();
      if (!mineS.isEmpty()) {
         try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
            for (LivingEntity m : mineS) {
               Gizmos.cuboid(m.getBoundingBox().inflate(0.2), GizmoStyle.strokeAndFill(0xFFFFC020, 4.0F, 0x40FFC020)).setAlwaysOnTop();
               Gizmos.line(m.position(), m.position().add(0, 40, 0), 0xFFFFC020, 10.0F).setAlwaysOnTop();
               Gizmos.billboardTextOverMob(m, 0, "★ SPECIAL ZEALOT ★", 0xFFFFD040, 1.0F);
            }
         } catch (Throwable ex) {
            // optional
         }
      }
   }

   private static boolean mine(Minecraft mc, LivingEntity m, long now) {
      Long h = HIT.get(m.getId());
      if (h != null && now - h < 5000L) {
         return true;
      }
      double my = m.distanceToSqr(mc.player);
      if (my > 12 * 12) {
         return false;
      }
      for (Player p : mc.level.players()) {
         if (p != mc.player && !p.isInvisible() && p.getUUID().version() == 4 && m.distanceToSqr(p) < my) {
            return false;
         }
      }
      return true;
   }

   private static void kill(long now) {
      if (lastKill == 0L || now - lastKill > 90_000L) {
         lastKill = now;
      }
      lastKill = now;
      if (!net.skynet.common.Sessions.paused("zealot")) {
         sessKills++;
      }
      Config.D.zealotKills++;
      Config.D.zealotSince++;
      Config.D.zealotBest = Math.max(Config.D.zealotBest, Config.D.zealotSince);
      if (Config.D.zealotKills % 20 == 0) {
         Config.save();
      }
   }

   public static net.skynet.common.History.Now history() {
      return new net.skynet.common.History.Now("", activeMs, 0.0, sessKills);
   }

   public static void resetSession() {
      net.skynet.common.Sessions.clear("zealot");
      sessKills = 0L;
      sessSpecials = 0L;
      sessEyes = 0L;
      activeMs = 0L;
      lastKill = 0L;
   }

   /** Automatisch wie bei den Slayern: an, sobald man Zealots tötet/schlägt; aus, 2 min nach dem letzten Zealot. */
   static boolean visible(Minecraft mc) {
      long now = System.currentTimeMillis();
      return Config.D.zealotHud && mc.player != null
         && (lastKill > 0L && now - lastKill < 120_000L || lastHit > 0L && now - lastHit < 60_000L || net.skynet.common.Sessions.keep("zealot"));
   }

   public static List<String> dump(Minecraft mc) {
      List<String> o = new ArrayList<>();
      o.add("visible=" + visible(mc) + " tracked=" + ZEALOTS.size() + " nearby=" + nearby + " specials=" + SPECIALS.size()
         + " session=" + sessKills + " since=" + Config.D.zealotSince);
      if (mc.level != null && mc.player != null) {
         int n = 0;
         for (Entity e : mc.level.entitiesForRendering()) {
            if (n < 8 && e.getCustomName() != null && e.distanceToSqr(mc.player) < 20 * 20
               && (e instanceof ArmorStand || !(e instanceof LivingEntity))) {
               o.add(e.getType().toShortString() + ": " + Theme.strip(e.getCustomName().getString()));
               n++;
            }
         }
      }
      return o;
   }

   public static boolean isSpecial(Entity e) {
      return specialIds.contains(e.getId());
   }

   /** Summoning Eye stammt vom Special Zealot (gespawnt/gesehen in den letzten 3 min). */
   public static boolean eyeFromZealot() {
      return System.currentTimeMillis() - lastSpecialAt < 180_000L;
   }

   public static void hud(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      if (Config.D.zealotHud && !OWN.isEmpty()) {
         Markers.zealots(g, new ArrayList<>(OWN), 1.0F);
      }
      if (!visible(mc) || mc.gui.screen() instanceof ZealotMoveScreen || net.skynet.common.Overlays.editing()) {
         return;
      }
      int[] r = draw(g, mc.font, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
      net.skynet.common.Sessions.drawn("zealot", r[0], r[1], r[2], r[3], Config.D.zealotScale);
   }

   static final int W = 150;

   static List<String> lines() {
      List<String> l = new ArrayList<>();
      long since = Config.D.zealotSince;
      double chance = 1.0 - Math.pow(1.0 - 1.0 / ODDS, since);
      double hrs = activeMs / 3_600_000.0;
      l.add("§6§lSpecial Zealot");
      l.add("§7Since last: §f" + fmt(since) + " §7kills");
      l.add("§7Chance by now: " + (chance > 0.8 ? "§c" : chance > 0.5 ? "§e" : "§a") + String.format(Locale.ROOT, "%.0f%%", chance * 100.0)
         + " §8(avg 1/" + (int)ODDS + ")");
      l.add("§7Zealots/h: §f" + (hrs > 0.01 ? fmt(Math.round(sessKills / hrs)) : "–") + " §7· Eyes/h: §d"
         + (hrs > 0.01 ? String.format(Locale.ROOT, "%.1f", sessEyes / hrs) : "–"));
      l.add((net.skynet.common.Sessions.paused("zealot") ? "§6Paused: §f" : "§7Session: §f") + fmt(sessKills) + " §7kills · §6" + sessSpecials + " §7spec · §d" + sessEyes + " §7eyes · §f" + time(activeMs));
      l.add("§7Total: §f" + fmt(Config.D.zealotKills) + " §7· §6" + Config.D.zealotSpecials + " §7spec · §d" + Config.D.zealotEyes
         + " §7eyes · worst " + fmt(Config.D.zealotBest));
      return l;
   }

   /** Zeichnet das Fenster; gibt {x, y, w, h} (skaliert, GUI-Koordinaten) zurück. */
   static int[] draw(GuiGraphicsExtractor g, Font f, int sw, int sh) {
      List<String> l = lines();
      float sc = Config.D.zealotScale;
      int w = W;
      for (String s : l) {
         w = Math.max(w, f.width(s) + 8);
      }
      int h = l.size() * 10 + 4 + 6;
      int[] r = rect(sw, sh, w, h);
      g.pose().pushMatrix();
      g.pose().translate(r[0], r[1]);
      g.pose().scale(sc, sc);
      g.fill(0, 0, w, h, 0xA0101018);
      g.fill(0, 0, w, 1, 0xFFFFC020);
      int y = 3;
      for (int i = 0; i < l.size(); i++) {
         g.text(f, l.get(i), 4, y, -1, true);
         y += 10;
         if (i == 1) {
            // Balken: Kills seit letztem Special gegen den Schnitt
            double k = Math.min(1.0, Config.D.zealotSince / ODDS);
            int bc = k < 0.5 ? 0xFF3CFF5A : k < 1.0 ? 0xFFFFC832 : 0xFFFF4040;
            g.fill(4, y, w - 4, y + 3, 0x60FFFFFF);
            g.fill(4, y, 4 + (int)((w - 8) * k), y + 3, bc);
            y += 5;
         }
      }
      g.pose().popMatrix();
      return r;
   }

   static int[] rect(int sw, int sh, int w, int h) {
      float sc = Config.D.zealotScale;
      int rw = Math.round(w * sc);
      int rh = Math.round(h * sc);
      int x = Config.D.zealotX < 0 ? sw - rw - 4 : Math.round(Config.D.zealotX * sw);
      int y = Config.D.zealotY < 0 ? sh / 2 - rh / 2 : Math.round(Config.D.zealotY * sh);
      x = Math.max(0, Math.min(sw - rw, x));
      y = Math.max(0, Math.min(sh - rh, y));
      return new int[]{x, y, rw, rh};
   }

   static String fmt(long n) {
      return String.format(Locale.ROOT, "%,d", n);
   }

   static String time(long ms) {
      long s = ms / 1000L;
      return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
   }
}
