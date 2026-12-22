package net.skynet.common;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Markierungen in der Welt. Nur innerhalb von mc.collectPerTickGizmos() aufrufen. */
public final class Marks {
   private Marks() {
   }

   public static void box(AABB b, int color, float width, boolean through) {
      var g = Gizmos.cuboid(b, GizmoStyle.strokeAndFill(0xFF000000 | color, width, color & 0xFFFFFF | 0x40000000));
      if (through) {
         g.setAlwaysOnTop();
      }
   }

   public static void block(BlockPos p, int color, boolean through) {
      box(new AABB(p).inflate(0.01), color, 2.5F, through);
   }

   public static void line(Vec3 a, Vec3 b, int color) {
      Gizmos.line(a, b, 0xFF000000 | color, 3.0F).setAlwaysOnTop();
   }

   /** Text, aus jeder Entfernung gleich gross; size 1 = Wegpunkt. */
   public static void text(Minecraft mc, Vec3 p, String text, int color, float size) {
      Vec3 eye = mc.player.getEyePosition();
      double d = eye.distanceTo(p);
      Vec3 at = d > 40 ? eye.add(p.subtract(eye).scale(40 / d)) : p;
      Gizmos.billboardText(text, at, TextGizmo.Style.forColorAndCentered(0xFF000000 | color).withScale((float)Math.max(0.35, Math.min(40, d) * 0.032) * size)).setAlwaysOnTop();
   }

   /** Text mit Entfernung, nah dran unsichtbar. */
   public static void label(Minecraft mc, Vec3 p, String text, int color) {
      double d = mc.player.getEyePosition().distanceTo(p);
      if (d >= 2.5) {
         text(mc, p, text + String.format(Locale.ROOT, " %.0fm", d), color, 1.0F);
      }
   }
}
