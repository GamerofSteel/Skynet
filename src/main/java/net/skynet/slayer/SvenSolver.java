package net.skynet.slayer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Sven Packmaster T5 („Packmaster Soul“), Alpha Council. Per Mitschnitt belegt:
 * - Fährt der Boss in eine Seele, wird er unsichtbar und steht ≤ 0,1 Blöcke auf dem besetzten Chief → Ziel.
 * - Chiefs: Wolf unter „☠ Warrior/Ranger/Howling/Explosive Wolf“ + „<Spieler>'s SLAYER BOSS“ (fremde ignorieren).
 * - In der Dematerialisierung sind auch die Chiefs unsichtbar (kein Ziel, warten).
 * - Schlagbarer Boss trägt ein Schild „Vulnerable (3s)“. ≤ 20 M HP (Polterage): keine Besessenheit, Boss direkt.
 * Anzeige: Vanilla-Gizmos (pro Tick, immer im Vordergrund) + HUD-Anweisung. Alles Englisch.
 */
public final class SvenSolver {
   private static final String[] KINDS = {"Warrior", "Ranger", "Howling", "Explosive"};
   private static final Pattern VULN = Pattern.compile("Vulnerable \\((\\d+)s\\)");
   public static volatile int targetId = -1;
   public static volatile String targetKind = "";
   public static volatile boolean polter = false;
   /** 0 nichts, 1 Boss schlagen, 2 Seele töten, 3 Polterage, 4 Boss versteckt (warten) */
   private static volatile int phase = 0;
   private static volatile int vulnSec = -1;
   private static boolean active = false;
   private static long lastRec = 0L;
   private static final List<Chief> CHIEFS = new ArrayList<>();
   /** Einmal erkannter besetzter Chief bleibt Ziel, bis er tot ist oder der Boss wieder sichtbar auftaucht. */
   private static int lockedId = -1;
   private static String lockedKind = "";
   private static final List<EvokerFangs> FANGS = new ArrayList<>();
   private static Wolf bossWolf = null;

   private SvenSolver() {
   }

   private record Chief(Wolf w, String kind) {
   }

   public static boolean isTarget(Entity e) {
      return e.getId() == targetId;
   }

   static boolean enabled() {
      return Config.D.svenSolver && Slayer.type == SlayerType.SVEN && Slayer.tier >= 5
         && (Slayer.status == Slayer.Status.BOSS || Entities.ownBoss != null);
   }

   /** Jeden Client-Tick. */
   public static void tick(Minecraft mc) {
      if (mc.level == null || mc.player == null || !enabled()) {
         if (active) {
            targetId = -1;
            polter = false;
            phase = 0;
            CHIEFS.clear();
            FANGS.clear();
            bossWolf = null;
            active = false;
         }
         return;
      }
      active = true;
      Entities.Target boss = Entities.ownBoss;
      double hp = boss == null ? Double.NaN : hp(boss.hp);
      polter = !Double.isNaN(hp) && hp > 0 && hp <= 20_000_000.0;
      String me = mc.player.getName().getString();

      List<ArmorStand> stands = new ArrayList<>();
      List<Wolf> wolves = new ArrayList<>();
      FANGS.clear();
      for (Entity e : mc.level.entitiesForRendering()) {
         if (e.isRemoved() || e.distanceToSqr(mc.player) > 40 * 40) {
            continue;
         }
         if (e instanceof ArmorStand a && a.getCustomName() != null) {
            stands.add(a);
         } else if (e instanceof Wolf w && w.isAlive()) {
            wolves.add(w);
         } else if (e instanceof EvokerFangs f) {
            FANGS.add(f);
         }
      }

      // Boss-Wolf: steht unter dem „Packmaster Soul“-Schild (nicht unter einem Chief-Schild)
      Wolf bw = null;
      vulnSec = -1;
      if (boss != null) {
         double bd = 2.25;
         for (Wolf w : wolves) {
            if (!"BOSS".equals(kindOf(w, stands, false))) {
               continue;
            }
            // Besetzter Chief steht exakt auf dem Boss → der unsichtbare Wolf ist der Boss
            double d = hd2(w, boss.stand) - (w.isInvisible() ? 10.0 : 0.0);
            if (d < bd) {
               bd = d;
               bw = w;
            }
         }
         for (ArmorStand a : stands) {
            if (hd2(a, boss.stand) < 1.0) {
               Matcher m = VULN.matcher(Theme.strip(a.getCustomName().getString()));
               if (m.find()) {
                  vulnSec = Integer.parseInt(m.group(1));
               }
            }
         }
      }
      bossWolf = bw;
      boolean hidden = bw != null && bw.isInvisible();

      // Eigene Chiefs
      CHIEFS.clear();
      for (Wolf w : wolves) {
         if (w == bw) {
            continue;
         }
         String k = kindOf(w, stands, true);
         if (k == null) {
            continue;
         }
         String owner = ownerOf(w, stands);
         if (owner != null && !owner.equalsIgnoreCase(me)) {
            continue; // Chief eines anderen Spielers
         }
         if (boss == null || w.distanceToSqr(boss.stand) < 30 * 30) {
            CHIEFS.add(new Chief(w, k));
         }
      }

      int tgt = -1;
      String tk = "";
      if (!polter && hidden) {
         double bd = 2.25;
         for (Chief c : CHIEFS) {
            if (!c.w.isInvisible()) {
               double d = c.w.distanceToSqr(bw);
               if (d < bd) {
                  bd = d;
                  tgt = c.w.getId();
                  tk = c.kind;
               }
            }
         }
      }
      if (tgt >= 0) {
         lockedId = tgt;
         lockedKind = tk;
      } else if (lockedId >= 0) {
         boolean alive = false;
         for (Chief c : CHIEFS) {
            if (c.w.getId() == lockedId && c.w.isAlive() && !c.w.isRemoved()) {
               alive = true;
               break;
            }
         }
         // Boss wieder sichtbar draußen, Boss weg oder Chief tot → Sperre lösen
         if (!alive || boss == null || polter || !hidden && bw != null) {
            lockedId = -1;
            lockedKind = "";
         } else {
            tgt = lockedId;
            tk = lockedKind;
         }
      }
      targetId = tgt;
      targetKind = tk;
      if (boss == null) {
         phase = 0;
      } else if (tgt >= 0) {
         phase = 2;
      } else if (polter) {
         phase = 3;
      } else if (hidden || bw == null) {
         phase = 4;
      } else {
         phase = 1;
      }

      emitGizmos(mc);
      record(mc, boss, stands);
   }

   private static void emitGizmos(Minecraft mc) {
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         draw(mc);
      } catch (Throwable ex) {
         // Anzeige optional
      }
   }

   /** Welt-Markierungen (Vanilla-Gizmos, immer im Vordergrund). */
   private static void draw(Minecraft mc) {
      for (EvokerFangs f : FANGS) {
         Gizmos.cuboid(new AABB(f.getX() - 0.5, f.getY(), f.getZ() - 0.5, f.getX() + 0.5, f.getY() + 0.1, f.getZ() + 0.5),
            GizmoStyle.strokeAndFill(0xFFFF2020, 2.0F, 0x70FF0000));
      }
      if (phase == 2) {
         Chief target = null;
         for (Chief c : CHIEFS) {
            if (c.w.getId() == targetId) {
               target = c;
            } else if (!c.w.isInvisible()) {
               Gizmos.cuboid(c.w.getBoundingBox().inflate(0.1), GizmoStyle.stroke(0xC0FF4040, 2.0F)).setAlwaysOnTop();
               Gizmos.billboardTextOverMob(c.w, 0, "✖ DON'T KILL", 0xFFFF5050, 0.6F);
            }
         }
         if (target != null) {
            Gizmos.circle(feet(target.w), 5.0F, GizmoStyle.strokeAndFill(0xFFFF3030, 3.0F, 0x30FF0000));
            mark(mc, target.w, 0xFF3CFF5A, "▼ KILL THIS ONE ▼");
         }
      } else if ((phase == 1 || phase == 3) && bossWolf != null && !bossWolf.isInvisible()) {
         int col = phase == 1 && vulnSec < 0 ? 0xFFFFC832 : 0xFFFF3030;
         mark(mc, bossWolf, col, vulnSec >= 0 ? "▼ HIT NOW (" + vulnSec + "s) ▼" : "▼ HIT THE BOSS ▼");
      }
   }

   /** Ziel-Markierung: gefüllter Bodenkreis, Box, Lichtsäule, roter Pfeil vom Spieler, Text. */
   private static void mark(Minecraft mc, Wolf w, int col, String text) {
      int fill = 0x90000000 | col & 0xFFFFFF;
      Vec3 feet = feet(w);
      Vec3 mid = new Vec3(w.getX(), w.getY() + w.getBbHeight() * 0.5, w.getZ());
      Gizmos.circle(feet.add(0, 0.02, 0), 1.2F, GizmoStyle.strokeAndFill(col, 3.0F, fill)).setAlwaysOnTop();
      Gizmos.cuboid(w.getBoundingBox().inflate(0.15), GizmoStyle.strokeAndFill(col, 4.0F, 0x40000000 | col & 0xFFFFFF)).setAlwaysOnTop();
      Gizmos.line(feet, feet.add(0, 40, 0), col, 10.0F).setAlwaysOnTop();
      Vec3 p = mc.player.position().add(0, 0.9, 0);
      Vec3 dir = mid.subtract(p);
      double len = dir.length();
      if (len > 1.6) {
         Gizmos.arrow(p.add(dir.scale(1.2 / len)), mid, 0xFFFF2020, 6.0F).setAlwaysOnTop();
      }
      Gizmos.billboardTextOverMob(w, 0, text, col, 1.0F);
   }

   private static Vec3 feet(Wolf w) {
      return new Vec3(w.getX(), w.getY() + 0.05, w.getZ());
   }

   /** HUD-Anweisung über dem Fadenkreuz. */
   public static void hud(GuiGraphicsExtractor g) {
      if (!active || phase == 0) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      Font f = mc.font;
      int cx = mc.getWindow().getGuiScaledWidth() / 2;
      int y = mc.getWindow().getGuiScaledHeight() / 2 - 48;
      boolean blink = System.currentTimeMillis() / 300 % 2 == 0;
      String a;
      String b;
      String c = null;
      switch (phase) {
         case 2 -> {
            a = (blink ? "§a§l" : "§2§l") + "KILL THE GREEN " + targetKind.toUpperCase(Locale.ROOT) + " WOLF";
            b = "§f" + tip(targetKind);
            c = "§cDon't kill the other wolves (Spectrerush!)";
         }
         case 3 -> {
            a = "§c§lPHASE 3: HIT THE BOSS";
            b = "§fIgnore the wolves · stay out of red fields";
         }
         case 4 -> {
            a = "§7§lBOSS IS HIDING";
            b = "§7Wait – the red beam will show you where to go";
         }
         default -> {
            a = vulnSec >= 0 ? (blink ? "§c§l" : "§6§l") + "BOSS VULNERABLE – HIT NOW! (" + vulnSec + "s)" : "§e§lHIT THE BOSS";
            b = "§7Soon he enters a soul – then kill the wolf the beam points to";
         }
      }
      g.text(f, a, cx - f.width(a) / 2, y, -1, true);
      g.text(f, b, cx - f.width(b) / 2, y + 11, -1, true);
      if (c != null) {
         g.text(f, c, cx - f.width(c) / 2, y + 22, -1, true);
      }
   }

   private static String tip(String k) {
      return switch (k) {
         case "Explosive" -> "Teleports to you and explodes (5 blocks) – step out of the red circle";
         case "Howling" -> "Creates pits on the ground – leave red fields at once";
         case "Warrior" -> "Leaps at you 3× – sidestep, then hit";
         case "Ranger" -> "Jumps back and fires 5 shots – attack between volleys";
         default -> "";
      };
   }

   /** Kampf-Mitschnitt (1×/s) nach config/skynet/sven-log.txt. */
   private static void record(Minecraft mc, Entities.Target boss, List<ArmorStand> stands) {
      long now = System.currentTimeMillis();
      if (now - lastRec < 1000L) {
         return;
      }
      lastRec = now;
      try {
         Path f = mc.gameDirectory.toPath().resolve("config/skynet/sven-log.txt");
         Files.createDirectories(f.getParent());
         if (Files.exists(f) && Files.size(f) > 3_000_000L) {
            Files.move(f, f.resolveSibling("sven-log.old.txt"), StandardCopyOption.REPLACE_EXISTING);
         }
         Wolf bw = bossWolf;
         StringBuilder sb = new StringBuilder();
         sb.append(String.format(Locale.ROOT, "%tT v2 boss=%s hp=%s wolf=%s phase=%d target=%d %s vuln=%d fangs=%d%n", now,
            boss == null ? "-" : boss.name, boss == null ? "-" : boss.hp,
            bw == null ? "-" : "#" + bw.getId() + (bw.isInvisible() ? "(invis)" : ""), phase, targetId, targetKind, vulnSec, FANGS.size()));
         for (Chief c : CHIEFS) {
            sb.append(String.format(Locale.ROOT, "  C #%d %s %.1f/%.1f/%.1f invis=%b%s%n", c.w.getId(), c.kind,
               c.w.getX(), c.w.getY(), c.w.getZ(), c.w.isInvisible(),
               bw == null ? "" : String.format(Locale.ROOT, " dBoss=%.2f", Math.sqrt(c.w.distanceToSqr(bw)))));
         }
         for (ArmorStand a : stands) {
            if (a.distanceToSqr(mc.player) < 400.0) {
               sb.append(String.format(Locale.ROOT, "  T %.1f/%.1f/%.1f %s%n", a.getX(), a.getY(), a.getZ(), Theme.strip(a.getCustomName().getString())));
            }
         }
         Files.writeString(f, sb, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
      } catch (Exception ex) {
         // Mitschnitt optional
      }
   }

   /** /skynets sven: aktueller Stand. */
   public static List<String> dump(Minecraft mc) {
      List<String> out = new ArrayList<>();
      Entities.Target b = Entities.ownBoss;
      out.add("active=" + active + " (" + Slayer.type + " T" + Slayer.tier + " " + Slayer.status + ") boss=" + (b == null ? "-" : b.name + " " + b.hp)
         + " phase=" + phase + " target=" + targetId + " " + targetKind);
      for (Chief c : CHIEFS) {
         out.add("#" + c.w.getId() + " " + c.kind + (c.w.isInvisible() ? " (invisible)" : ""));
      }
      out.add("Log: config/skynet/sven-log.txt");
      return out;
   }

   /** Typ aus dem nächsten Mob-Schild („[Lv…]“) über dem Wolf: Chief-Typ, „BOSS“ oder null. */
   private static String kindOf(Wolf w, List<ArmorStand> stands, boolean chiefOnly) {
      String best = null;
      double bd = 1.44;
      for (ArmorStand a : stands) {
         double dy = a.getY() - w.getY();
         if (dy < 0.3 || dy > 2.8) {
            continue;
         }
         String n = a.getCustomName().getString();
         if (!n.contains("[Lv") || chiefOnly && n.contains("Packmaster")) {
            continue;
         }
         double d = hd2(a, w);
         if (d < bd) {
            bd = d;
            best = null;
            if (n.contains("Packmaster")) {
               best = "BOSS";
            } else {
               for (String k : KINDS) {
                  if (n.contains(k + " Wolf")) {
                     best = k;
                  }
               }
            }
         }
      }
      return best;
   }

   /** Besitzer aus „<Name>'s SLAYER BOSS“ über dem Wolf, sonst null. */
   private static String ownerOf(Wolf w, List<ArmorStand> stands) {
      for (ArmorStand a : stands) {
         double dy = a.getY() - w.getY();
         if (dy < 0.3 || dy > 3.0 || hd2(a, w) > 0.5) {
            continue;
         }
         String n = Theme.strip(a.getCustomName().getString());
         int i = n.indexOf("'s SLAYER BOSS");
         if (i > 0) {
            String o = n.substring(0, i).trim();
            int sp = o.lastIndexOf(' ');
            return sp >= 0 ? o.substring(sp + 1) : o;
         }
      }
      return null;
   }

   private static double hd2(Entity a, Entity b) {
      double dx = a.getX() - b.getX();
      double dz = a.getZ() - b.getZ();
      return dx * dx + dz * dz;
   }

   /** „19.5M❤“ → 19 500 000. */
   static double hp(String s) {
      if (s == null) {
         return Double.NaN;
      }
      String v = s.replace("❤", "").replace(",", "").trim();
      if (v.isEmpty() || v.endsWith("Hits")) {
         return Double.NaN;
      }
      double mul = 1.0;
      char c = Character.toLowerCase(v.charAt(v.length() - 1));
      if (c == 'k' || c == 'm' || c == 'b') {
         mul = c == 'k' ? 1e3 : c == 'm' ? 1e6 : 1e9;
         v = v.substring(0, v.length() - 1);
      }
      try {
         return Double.parseDouble(v) * mul;
      } catch (NumberFormatException ex) {
         return Double.NaN;
      }
   }
}
