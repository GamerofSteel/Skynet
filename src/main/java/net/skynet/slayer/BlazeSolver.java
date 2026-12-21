package net.skynet.slayer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Fx;
import net.skynet.qol.Gui;

/**
 * Inferno Demonlord (alle Stufen): liest Hellion Shield, Dämonen (Quazii/Typhoeus) und Fire Pillar aus den Namensschildern,
 * kennt beide Dolche samt aktiver Seite und zeigt genau eine nächste Aktion ({@link BlazeHud}). Klickt nie selbst.
 * Mitschnitt zum Prüfen: config/skynet/blaze-log.txt.
 */
public final class BlazeSolver {
   /** Ein Ziel mit Schild (Boss oder Dämon). */
   static final class Foe {
      String who;
      BlazeLogic.Shield shield;
      String hp = "";
      Entity mob;
      Vec3 pos;
      double score;
   }

   /** Alles, was die Anzeige braucht (auch für Vorschau und Tests). */
   static final class State {
      final List<Foe> foes = new ArrayList<>();
      Foe target;
      BlazeLogic.Act act = BlazeLogic.Act.WAIT;
      int held = -1;
      final int[] slots = {-1, -1};
      final BlazeLogic.Att[] modes = {null, null};
      final ItemStack[] items = {ItemStack.EMPTY, ItemStack.EMPTY};
      BlazeLogic.Pillar pillar;
      double pillarLeft;
      Vec3 pillarPos;
      double pillarDist;
      boolean pits;
      int wrong;
      int swaps;
      long startedAt;
   }

   private record Tag(Entity e, String raw) {
   }

   private static State state;
   private static State done;
   private static long doneAt = 0L;
   private static long lostAt = 0L;
   private static final BlazeLogic.Att[] MODES = {null, null};
   private static final BlazeLogic.Att[] SEEN = {null, null};
   private static int lastTarget = -1;
   private static BlazeLogic.Att lastNeed;
   private static int lastPillar = -1;
   private static long pillarTick = 0L;
   private static boolean pitsShown = false;
   private static int lastHeld = -1;
   private static long lastRec = 0L;

   private BlazeSolver() {
   }

   static State state() {
      return state;
   }

   /** Boss ist nah und schon in der Schild-Farbe markiert: kein zweiter Kasten darüber. */
   static boolean marks() {
      State s = state;
      net.minecraft.world.entity.player.Player p = Minecraft.getInstance().player;
      return s != null && p != null && Config.D.blazeWorld && s.foes.stream().anyMatch(f -> f.who.equals("Boss") && f.pos.distanceToSqr(p.position()) < 400.0);
   }

   /** Zusammenfassung des letzten Kampfs, 8 s lang. */
   static State summary() {
      return done != null && System.currentTimeMillis() - doneAt < 8000L ? done : null;
   }

   private static boolean fighting() {
      return Config.D.blazeSolver && Slayer.type == SlayerType.INFERNO && (Slayer.status == Slayer.Status.BOSS || Entities.ownBoss != null);
   }

   public static void tick(Minecraft mc) {
      long now = System.currentTimeMillis();
      if (mc.level == null || mc.player == null || !fighting()) {
         // Beim Aufteilen in Dämonen fehlt der Boss kurz: erst nach 3 s beenden
         if (state != null && (mc.level == null || now - lostAt > 3000L)) {
            if (now - state.startedAt > 8000L) {
               done = state;
               doneAt = now;
            }
            state = null;
            lastTarget = -1;
            lastNeed = null;
            lastPillar = -1;
            pitsShown = false;
         }
         return;
      }
      lostAt = now;
      State s = new State();
      s.startedAt = state == null ? now : state.startedAt;
      if (state != null) {
         s.wrong = state.wrong;
         s.swaps = state.swaps;
      } else {
         done = null;
      }
      daggers(mc, s);
      scan(mc, s, now);
      pick(mc, s);
      BlazeLogic.Att need = s.target == null ? null : s.target.shield.att();
      s.act = BlazeLogic.act(need, s.held, s.slots, s.modes);
      s.pits = pits();
      state = s;
      sounds(s, need);
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         draw(mc, s, now);
      } catch (Throwable t) {
         // Markierung optional
      }
      record(mc, s, now);
   }

   private static void daggers(Minecraft mc, State s) {
      int sel = mc.player.getInventory().getSelectedSlot();
      for (int i = 0; i < 9; i++) {
         ItemStack st = mc.player.getInventory().getItem(i);
         int d = st.isEmpty() ? -1 : BlazeLogic.dagger(Gui.name(st), Gui.sbId(st));
         if (d < 0) {
            continue;
         }
         if (i == sel) {
            s.held = d;
         }
         if (s.slots[d] >= 0 && i != sel) {
            continue;
         }
         s.slots[d] = i;
         s.items[d] = st;
         BlazeLogic.Att a = null;
         for (String l : Gui.lore(st)) {
            a = BlazeLogic.lore(l);
            if (a != null) {
               break;
            }
         }
         if (a == null) {
            a = BlazeLogic.material(d, BuiltInRegistries.ITEM.getKey(st.getItem()).getPath());
         }
         // Item geändert → gilt; sonst gewinnt der Titel vom letzten Rechtsklick
         if (a != null && a.dagger == d && a != SEEN[d]) {
            SEEN[d] = a;
            MODES[d] = a;
         }
      }
      s.modes[0] = MODES[0];
      s.modes[1] = MODES[1];
      if (s.held >= 0 && lastHeld >= 0 && s.held != lastHeld) {
         s.swaps++;
      }
      if (s.held >= 0) {
         lastHeld = s.held;
      }
   }

   private static void scan(Minecraft mc, State s, long now) {
      List<Tag> tags = new ArrayList<>();
      List<LivingEntity> mobs = new ArrayList<>();
      for (Entity e : mc.level.entitiesForRendering()) {
         if (e.isRemoved() || e.distanceToSqr(mc.player) > 40 * 40) {
            continue;
         }
         if (e instanceof ArmorStand) {
            if (e.getCustomName() != null) {
               String r = Theme.strip(e.getCustomName().getString()).trim();
               if (!r.isEmpty()) {
                  tags.add(new Tag(e, r));
               }
            }
         } else if (e instanceof LivingEntity le && !(e instanceof Player) && le.isAlive()) {
            mobs.add(le);
         }
      }
      String me = mc.player.getName().getString();
      double pillarBest = 22 * 22;
      for (Tag t : tags) {
         BlazeLogic.Pillar p = BlazeLogic.pillar(t.raw);
         if (p != null) {
            double d = t.e.distanceToSqr(mc.player);
            if (d < pillarBest) {
               pillarBest = d;
               s.pillar = p;
               s.pillarPos = t.e.position();
               s.pillarDist = Math.sqrt(d);
            }
            continue;
         }
         BlazeLogic.Shield sh = BlazeLogic.shield(t.raw);
         if (sh == null) {
            continue;
         }
         Foe f = new Foe();
         f.shield = sh;
         String owner = null;
         for (Tag o : tags) {
            if (!near(o.e, t.e, 1.5, 3.5)) {
               continue;
            }
            String w = BlazeLogic.mob(o.raw);
            if (w != null && f.who == null) {
               f.who = w;
               int i = o.raw.lastIndexOf('❤');
               int j = i < 0 ? -1 : o.raw.lastIndexOf(' ', i);
               f.hp = i < 0 ? "" : o.raw.substring(j + 1, i + 1);
            }
            if (o.raw.startsWith("Spawned by")) {
               owner = o.raw;
            }
         }
         if (f.who == null || owner != null && !owner.contains(me)) {
            continue; // fremder Boss oder unbekanntes Schild
         }
         f.pos = t.e.position();
         double bd = 2.6;
         for (LivingEntity m : mobs) {
            double dx = m.getX() - t.e.getX();
            double dz = m.getZ() - t.e.getZ();
            double dy = t.e.getY() - m.getY();
            double hd = dx * dx + dz * dz;
            if (hd < bd && dy > -1.0 && dy < 5.0) {
               bd = hd;
               f.mob = m;
            }
         }
         if (f.mob != null) {
            f.pos = f.mob.position();
         }
         boolean twin = false;
         for (Foe o : s.foes) {
            twin |= o.who.equals(f.who) && o.pos.distanceToSqr(f.pos) < 1.0;
         }
         if (!twin) {
            s.foes.add(f);
         }
      }
      if (s.pillar != null) {
         if (s.pillar.seconds() != lastPillar) {
            if (lastPillar < 0) {
               Fx.sound("entity.blaze.shoot", 0.6F, 0.8F);
            }
            lastPillar = s.pillar.seconds();
            pillarTick = now;
         }
         s.pillarLeft = Math.max(0.0, s.pillar.seconds() - Math.min(1.0, (now - pillarTick) / 1000.0));
      } else {
         lastPillar = -1;
      }
   }

   /** Ziel = das, worauf man schaut (Winkel), mit etwas Trägheit, damit die Anzeige nicht springt. */
   private static void pick(Minecraft mc, State s) {
      Vec3 eye = mc.player.getEyePosition();
      Vec3 look = mc.player.getLookAngle();
      Foe best = null;
      for (Foe f : s.foes) {
         if (f.shield.immune()) {
            continue;
         }
         Vec3 to = f.pos.add(0, 1.0, 0).subtract(eye);
         double len = Math.max(0.5, to.length());
         f.score = (1.0 - look.dot(to.scale(1.0 / len))) * 6.0 + len / 12.0 - (f.mob != null && f.mob.getId() == lastTarget ? 0.35 : 0.0);
         if (best == null || f.score < best.score) {
            best = f;
         }
      }
      s.target = best;
      lastTarget = best == null || best.mob == null ? -1 : best.mob.getId();
   }

   private static boolean pits() {
      Entities.Target b = Entities.ownBoss;
      if (b == null || Slayer.tier < 3) {
         return false;
      }
      double hp = BossBar.parse(b.hp);
      double max = BossBar.tableMax(SlayerType.INFERNO, Slayer.tier);
      boolean low = hp > 0.0 && max > 0.0 && hp < max * 0.33 && "Inferno Demonlord".equals(b.name);
      if (low && !pitsShown) {
         pitsShown = true;
         Fx.sound("block.note_block.pling", 0.7F, 1.0F);
      }
      return low;
   }

   private static void sounds(State s, BlazeLogic.Att need) {
      if (need != lastNeed) {
         if (need != null && lastNeed != null && Config.D.blazeSounds) {
            // je Farbe ein eigener Ton: man hört, welche Seite dran ist
            Fx.sound("block.note_block.bell", new float[]{0.7F, 0.94F, 1.26F, 1.68F}[need.ordinal()], 0.9F);
         }
         lastNeed = need;
      }
   }

   private static void draw(Minecraft mc, State s, long now) {
      if (!Config.D.blazeWorld) {
         return;
      }
      for (Foe f : s.foes) {
         int col = f.shield.immune() ? 0xFF666C7A : f.shield.att().color;
         boolean main = f == s.target;
         AABB box = f.mob != null ? f.mob.getBoundingBox().inflate(0.15) : new AABB(f.pos.x - 0.5, f.pos.y, f.pos.z - 0.5, f.pos.x + 0.5, f.pos.y + 1.9, f.pos.z + 0.5);
         Gizmos.cuboid(box, main ? GizmoStyle.strokeAndFill(col, 4.0F, 0x30000000 | col & 0xFFFFFF) : GizmoStyle.stroke(col, 2.0F)).setAlwaysOnTop();
         if (main) {
            float r = 1.3F + (float)(Math.sin(now / 180.0) * 0.12);
            Gizmos.circle(new Vec3(f.pos.x, f.pos.y + 0.05, f.pos.z), r, GizmoStyle.strokeAndFill(col, 4.0F, 0x38000000 | col & 0xFFFFFF)).setAlwaysOnTop();
         }
         String txt = f.shield.immune() ? "IMMUNE" : f.shield.att().name() + (f.shield.hits() >= 0 ? "  " + f.shield.hits() : "");
         Gizmos.billboardText(txt, new Vec3(box.getCenter().x, box.maxY + 1.35, box.getCenter().z),
            TextGizmo.Style.forColorAndCentered(col).withScale(main ? 0.55F : 0.4F)).setAlwaysOnTop();
      }
      if (s.pillar != null) {
         boolean blink = now / 160 % 2 == 0;
         int col = blink ? 0xFFFF3A1E : 0xFFFFA040;
         Vec3 p = s.pillarPos;
         Gizmos.circle(p.add(0, 0.05, 0), 1.6F, GizmoStyle.strokeAndFill(col, 5.0F, 0x50FF3000)).setAlwaysOnTop();
         Gizmos.line(p, p.add(0, 30, 0), col, 10.0F).setAlwaysOnTop();
         Vec3 eye = mc.player.position().add(0, 0.9, 0);
         Vec3 dir = p.add(0, 1, 0).subtract(eye);
         if (dir.length() > 2.5) {
            Gizmos.arrow(eye.add(dir.scale(1.3 / dir.length())), p.add(0, 1, 0), col, 6.0F).setAlwaysOnTop();
         }
         Gizmos.billboardText(String.format(Locale.ROOT, "%.1fs  -  %d HITS", s.pillarLeft, s.pillar.hits()), p.add(0, 2.6, 0),
            TextGizmo.Style.forColorAndCentered(col).withScale(0.6F)).setAlwaysOnTop();
      }
   }

   /** Chat: true = Zeile ausblenden (falscher Dolch; steht schon in der Anzeige). */
   public static boolean onChat(String line) {
      boolean wrong = line.startsWith("Strike using the ") && line.endsWith(" attunement on your dagger!")
         || line.equals("Your hit was reduced by Hellion Shield!");
      if (!wrong) {
         return false;
      }
      if (state != null) {
         state.wrong++;
         BlazeHud.wrongAt = System.currentTimeMillis();
      }
      return Config.D.blazeSolver && Config.D.hideDaggerWarnings;
   }

   /** Titel vom Server: true = nicht zeigen (die Seite steht schon in der Anzeige). */
   public static boolean onTitle(String title) {
      BlazeLogic.Att a = BlazeLogic.title(title);
      if (a == null) {
         return false;
      }
      MODES[a.dagger] = a;
      return state != null;
   }

   private static void record(Minecraft mc, State s, long now) {
      if (now - lastRec < 1000L) {
         return;
      }
      lastRec = now;
      try {
         Path f = mc.gameDirectory.toPath().resolve("config/skynet/blaze-log.txt");
         Files.createDirectories(f.getParent());
         if (Files.exists(f) && Files.size(f) > 2_000_000L) {
            Files.delete(f);
         }
         StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "%tT act=%s held=%d slots=%d/%d modes=%s/%s foes=%d pillar=%s wrong=%d%n", now, s.act, s.held,
            s.slots[0], s.slots[1], s.modes[0], s.modes[1], s.foes.size(), s.pillar, s.wrong));
         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ArmorStand && e.getCustomName() != null && e.distanceToSqr(mc.player) < 225.0) {
               sb.append(String.format(Locale.ROOT, "  A %.1f/%.1f/%.1f %s%n", e.getX(), e.getY(), e.getZ(), Theme.strip(e.getCustomName().getString())));
            }
         }
         Files.writeString(f, sb, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
      } catch (Exception ex) {
         // optional
      }
   }

   public static List<String> dump() {
      List<String> o = new ArrayList<>();
      State s = state;
      o.add(s == null ? "Blaze solver: no fight (" + Slayer.type + " T" + Slayer.tier + " " + Slayer.status + ")"
         : "act=" + s.act + " held=" + s.held + " slots=" + s.slots[0] + "/" + s.slots[1] + " modes=" + s.modes[0] + "/" + s.modes[1] + " foes=" + s.foes.size()
            + " pillar=" + s.pillar + " wrong=" + s.wrong);
      o.add("Log: config/skynet/blaze-log.txt");
      return o;
   }

   private static boolean near(Entity a, Entity b, double h, double v) {
      double dx = a.getX() - b.getX();
      double dz = a.getZ() - b.getZ();
      return dx * dx + dz * dz <= h * h && Math.abs(a.getY() - b.getY()) <= v;
   }
}
