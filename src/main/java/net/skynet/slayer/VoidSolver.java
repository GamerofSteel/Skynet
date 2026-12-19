package net.skynet.slayer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.LivingEntity;
import net.skynet.compat.Mc;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Voidgloom Seraph (alle Stufen):
 * - Hitshield: HP-Anzeige des Bosses lautet „N Hits“ → Treffer zählen, nicht Schaden.
 * - Yang Glyph: Boss trägt einen Beacon (Enderman-Block) und wirft ihn; liegt der Beacon, 5 s zum Zerstören (draufstellen).
 * - Nukekubi Fixations: kopftragende Armor Stands ohne Namen rund um den Boss → töten.
 * - Sitzender Boss (Passagier) = Laser-Phase.
 * Anzeige wie beim Sven-Solver: Vanilla-Gizmos + HUD-Anweisung. Mitschnitt: config/skynet/void-log.txt.
 */
public final class VoidSolver {
   private static final Pattern HITS = Pattern.compile("([\\d,]+)\\s*Hits");
   private static final long GLYPH_MS = 5000L;
   private static boolean active = false;
   private static long activeSince = 0L;
   private static long lastRec = 0L;
   private static int scanTick = 0;
   private static LivingEntity bossMob = null;
   private static int hits = -1;
   private static boolean holding = false;
   private static boolean seated = false;
   private static double hpVal = Double.NaN;
   /** Beacon-Position → erstmals gesehen (ms) */
   private static final Map<BlockPos, Long> GLYPHS = new HashMap<>();
   /** Beacons, die schon vor dem Boss da waren (Deko) */
   private static final Set<BlockPos> STATIC = new HashSet<>();
   private static final List<ArmorStand> HEADS = new ArrayList<>();
   /** Kopf-Stands, die schon vor dem Boss da waren (Deko) */
   private static final Set<Integer> OLD_HEADS = new HashSet<>();

   private VoidSolver() {
   }

   static boolean enabled() {
      return Config.D.voidSolver && Slayer.type == SlayerType.VOIDGLOOM
         && (Slayer.status == Slayer.Status.BOSS || Entities.ownBoss != null);
   }

   public static void tick(Minecraft mc) {
      if (mc.level == null || mc.player == null || !enabled()) {
         if (active) {
            active = false;
            bossMob = null;
            GLYPHS.clear();
            STATIC.clear();
            HEADS.clear();
            OLD_HEADS.clear();
            hits = -1;
         }
         return;
      }
      long now = System.currentTimeMillis();
      boolean first = !active;
      if (first) {
         activeSince = now;
      }
      active = true;
      Entities.Target boss = Entities.ownBoss;
      Entity anchor = boss == null ? null : boss.stand;

      // Boss-Enderman: nächster Enderman unter dem Boss-Schild
      LivingEntity bm = null;
      HEADS.clear();
      if (anchor != null) {
         double bd = 9.0;
         for (Entity e : mc.level.entitiesForRendering()) {
            if (e.isRemoved() || e.distanceToSqr(anchor) > 30 * 30) {
               continue;
            }
            if (e instanceof LivingEntity m && Mc.enderman(m) && m.isAlive()) {
               double d = hd2(m, anchor);
               if (d < bd && anchor.getY() - m.getY() > -1.0 && anchor.getY() - m.getY() < 5.0) {
                  bd = d;
                  bm = m;
               }
            } else if (e instanceof ArmorStand a && a.getCustomName() == null
               && a.getItemBySlot(EquipmentSlot.HEAD).is(Items.PLAYER_HEAD) && hd2(a, anchor) > 0.5) {
               if (now - activeSince < 1500L) {
                  OLD_HEADS.add(a.getId());
               } else if (!OLD_HEADS.contains(a.getId())) {
                  HEADS.add(a);
               }
            }
         }
      }
      bossMob = bm;
      holding = bm != null && Mc.carried(bm) != null && Mc.carried(bm).is(Blocks.BEACON);
      seated = bm != null && bm.isPassenger();

      hits = -1;
      hpVal = Double.NaN;
      if (boss != null && boss.hp != null) {
         Matcher m = HITS.matcher(Theme.strip(boss.hp));
         if (m.find()) {
            hits = Integer.parseInt(m.group(1).replace(",", ""));
         } else {
            hpVal = SvenSolver.hp(Theme.strip(boss.hp));
         }
      }

      // Beacon-Suche (alle 4 Ticks, um Boss und Spieler)
      if (first || ++scanTick % 4 == 0) {
         Set<BlockPos> seen = new HashSet<>();
         scan(mc, mc.player.blockPosition(), seen);
         if (anchor != null) {
            scan(mc, anchor.blockPosition(), seen);
         }
         if (first) {
            STATIC.addAll(seen);
         }
         GLYPHS.keySet().retainAll(seen);
         for (BlockPos p : seen) {
            if (!STATIC.contains(p)) {
               GLYPHS.putIfAbsent(p, now);
            }
         }
      }

      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         draw(mc, now);
      } catch (Throwable ex) {
         // Anzeige optional
      }
      record(mc, boss, now);
   }

   private static void scan(Minecraft mc, BlockPos c, Set<BlockPos> out) {
      BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
      for (int dx = -16; dx <= 16; dx++) {
         for (int dz = -16; dz <= 16; dz++) {
            for (int dy = -6; dy <= 6; dy++) {
               p.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
               if (mc.level.getBlockState(p).is(Blocks.BEACON)) {
                  out.add(p.immutable());
               }
            }
         }
      }
   }

   private static void draw(Minecraft mc, long now) {
      Vec3 eye = mc.player.position().add(0, 0.9, 0);
      for (Map.Entry<BlockPos, Long> g : GLYPHS.entrySet()) {
         BlockPos b = g.getKey();
         Vec3 mid = Vec3.atCenterOf(b);
         Gizmos.cuboid(new AABB(b).inflate(0.05), GizmoStyle.strokeAndFill(0xFFFF2020, 4.0F, 0x80FF0000)).setAlwaysOnTop();
         Gizmos.circle(new Vec3(mid.x, b.getY() + 0.02, mid.z), 1.5F, GizmoStyle.strokeAndFill(0xFFFF3030, 3.0F, 0x50FF0000)).setAlwaysOnTop();
         Gizmos.line(Vec3.atBottomCenterOf(b), Vec3.atBottomCenterOf(b).add(0, 40, 0), 0xFFFF2020, 10.0F).setAlwaysOnTop();
         Vec3 dir = mid.subtract(eye);
         double len = dir.length();
         if (len > 1.6) {
            Gizmos.arrow(eye.add(dir.scale(1.2 / len)), mid, 0xFFFF2020, 6.0F).setAlwaysOnTop();
         }
         double left = Math.max(0.0, (GLYPH_MS - (now - g.getValue())) / 1000.0);
         Gizmos.billboardText(String.format(Locale.ROOT, "STAND ON IT! %.1fs", left), mid.add(0, 1.4, 0), net.minecraft.gizmos.TextGizmo.Style.forColorAndCentered(0xFFFF4040).withScale(1.0F)).setAlwaysOnTop();
      }
      for (ArmorStand h : HEADS) {
         Vec3 hp = new Vec3(h.getX(), h.getY() + h.getBbHeight() - 0.3, h.getZ());
         Gizmos.cuboid(new AABB(hp.x - 0.4, hp.y - 0.4, hp.z - 0.4, hp.x + 0.4, hp.y + 0.4, hp.z + 0.4),
            GizmoStyle.strokeAndFill(0xFFD050FF, 3.0F, 0x50B000FF)).setAlwaysOnTop();
         Gizmos.billboardText("KILL HEAD", hp.add(0, 0.7, 0), net.minecraft.gizmos.TextGizmo.Style.forColorAndCentered(0xFFE080FF).withScale(0.6F)).setAlwaysOnTop();
      }
      LivingEntity bm = bossMob;
      if (bm != null) {
         int col = holding ? 0xFFFF3030 : hits >= 0 ? 0xFFC060FF : 0xFF3CFF5A;
         Gizmos.cuboid(bm.getBoundingBox().inflate(0.15), GizmoStyle.stroke(col, 3.0F)).setAlwaysOnTop();
         Gizmos.circle(new Vec3(bm.getX(), bm.getY() + 0.05, bm.getZ()), 1.2F, GizmoStyle.strokeAndFill(col, 3.0F, 0x40000000 | col & 0xFFFFFF)).setAlwaysOnTop();
      }
   }

   public static void hud(GuiGraphicsExtractor g) {
      if (!active || Entities.ownBoss == null) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      Font f = mc.font;
      long now = System.currentTimeMillis();
      boolean blink = now / 300 % 2 == 0;
      List<String> l = new ArrayList<>();
      long glyphLeft = -1L;
      for (long t0 : GLYPHS.values()) {
         glyphLeft = Math.max(glyphLeft, GLYPH_MS - (now - t0));
      }
      if (!GLYPHS.isEmpty()) {
         l.add((blink ? "§c§l" : "§4§l") + "BREAK THE BEACON – STAND ON IT! " + String.format(Locale.ROOT, "%.1fs", Math.max(0, glyphLeft) / 1000.0));
         l.add("§fIf it stays 5s it kills everyone");
      } else if (holding) {
         l.add((blink ? "§6§l" : "§e§l") + "BEACON INCOMING");
         l.add("§7He is about to throw a beacon – get ready to run to it");
      }
      if (!HEADS.isEmpty()) {
         l.add("§d§lKILL " + HEADS.size() + " NUKEKUBI HEAD" + (HEADS.size() == 1 ? "" : "S") + " §7(purple boxes)");
      }
      if (seated) {
         l.add("§b§lLASER PHASE §7– boss is seated, keep moving / dodge the beams");
      } else if (hits >= 0) {
         l.add("§5§lHITSHIELD: §f" + hits + " hits left §7– fast, many hits count, not damage");
      } else if (!Double.isNaN(hpVal)) {
         l.add("§a§lDAMAGE PHASE §7– use your strongest weapon");
      }
      if (l.isEmpty()) {
         return;
      }
      int cx = mc.getWindow().getGuiScaledWidth() / 2;
      int y = mc.getWindow().getGuiScaledHeight() / 2 - 48;
      for (String s : l) {
         g.text(f, s, cx - f.width(s) / 2, y, -1, true);
         y += 11;
      }
   }

   private static void record(Minecraft mc, Entities.Target boss, long now) {
      if (now - lastRec < 1000L) {
         return;
      }
      lastRec = now;
      try {
         Path f = mc.gameDirectory.toPath().resolve("config/skynet/void-log.txt");
         Files.createDirectories(f.getParent());
         if (Files.exists(f) && Files.size(f) > 2_000_000L) {
            Files.move(f, f.resolveSibling("void-log.old.txt"), StandardCopyOption.REPLACE_EXISTING);
         }
         LivingEntity bm = bossMob;
         StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "%tT boss=%s hp=%s mob=%s carried=%s seated=%b hits=%d glyphs=%s heads=%d static=%d%n",
            now, boss == null ? "-" : boss.name, boss == null ? "-" : boss.hp, bm == null ? "-" : "#" + bm.getId(),
            bm == null || Mc.carried(bm) == null ? "-" : Mc.carried(bm).getBlock().getDescriptionId(), seated, hits, GLYPHS.keySet(), HEADS.size(), STATIC.size()));
         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ArmorStand a && a.distanceToSqr(mc.player) < 225.0) {
               sb.append(String.format(Locale.ROOT, "  A %.1f/%.1f/%.1f %s head=%s%n", a.getX(), a.getY(), a.getZ(),
                  a.getCustomName() == null ? "-" : Theme.strip(a.getCustomName().getString()), a.getItemBySlot(EquipmentSlot.HEAD).getItem()));
            }
         }
         Files.writeString(f, sb, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
      } catch (Exception ex) {
         // optional
      }
   }

   public static List<String> dump() {
      List<String> o = new ArrayList<>();
      o.add("active=" + active + " (" + Slayer.type + " T" + Slayer.tier + " " + Slayer.status + ") mob=" + (bossMob == null ? "-" : bossMob.getId())
         + " hits=" + hits + " holding=" + holding + " seated=" + seated + " glyphs=" + GLYPHS.size() + " heads=" + HEADS.size());
      o.add("Log: config/skynet/void-log.txt");
      return o;
   }

   private static double hd2(Entity a, Entity b) {
      double dx = a.getX() - b.getX();
      double dz = a.getZ() - b.getZ();
      return dx * dx + dz * dz;
   }
}
