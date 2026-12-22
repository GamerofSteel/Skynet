package net.skynet.qol;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.World;

/** Vorschau für Builder's Wand, Builder's Ruler und Pickobulus: welche Blöcke der Klick trifft. */
public final class Builder {
   static final int MAX = 241;
   private static String last = "none";

   private Builder() {
   }

   static void tick(Minecraft mc) {
      last = "none";
      if (mc.level == null || mc.player == null || mc.gui.screen() != null || !QolConfig.D.builderPreview && !QolConfig.D.pickobulusPreview) {
         return;
      }
      ItemStack st = mc.player.getMainHandItem();
      String id = st.isEmpty() ? "" : Gui.sbId(st);
      if (id.isEmpty()) {
         return;
      }
      boolean wand = id.equals("BUILDERS_WAND"), ruler = id.equals("BUILDERS_RULER") && World.island().equals("Garden");
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         if (QolConfig.D.builderPreview && (wand || ruler)) {
            if (!(mc.hitResult instanceof BlockHitResult h) || h.getType() != HitResult.Type.BLOCK) {
               return;
            }
            boolean sneak = mc.player.isShiftKeyDown();
            Set<BlockPos> l = wand ? wand(p -> mc.level.getBlockState(p), h.getBlockPos(), h.getDirection())
               : ruler(p -> mc.level.getBlockState(p), h.getBlockPos(), h.getDirection(), mc.player.getDirection(), sneak);
            last = (wand ? "wand " : "ruler ") + l.size();
            draw(mc, l, ruler && sneak ? 0xFF4040 : 0x50D0FF);
         } else if (QolConfig.D.pickobulusPreview && String.join(" ", Gui.lore(st)).contains("Pickobulus") && ready()) {
            Vec3 eye = mc.player.getEyePosition();
            BlockHitResult h = mc.level.clip(new ClipContext(eye, eye.add(mc.player.getViewVector(1.0F).scale(20)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
            if (h.getType() == HitResult.Type.BLOCK) {
               Set<BlockPos> l = blast(p -> mc.level.getBlockState(p), h.getBlockPos());
               last = "pickobulus " + l.size();
               draw(mc, l, 0xFFB040);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private static boolean ready() {
      for (String l : World.tab()) {
         if (l.contains("Pickobulus:")) {
            return l.contains("Available");
         }
      }
      return false;
   }

   /** Verbundene gleiche Blöcke in der angeklickten Ebene, vor denen Platz ist: dort wird gebaut. */
   static Set<BlockPos> wand(Function<BlockPos, BlockState> at, BlockPos start, Direction face) {
      Set<BlockPos> seen = new LinkedHashSet<>();
      Set<BlockPos> out = new LinkedHashSet<>();
      BlockState want = at.apply(start);
      ArrayDeque<BlockPos> todo = new ArrayDeque<>(List.of(start));
      seen.add(start);
      while (!todo.isEmpty() && out.size() < MAX) {
         BlockPos p = todo.poll();
         if (!at.apply(p).equals(want) || !at.apply(p.relative(face)).isAir()) {
            continue;
         }
         out.add(p.relative(face));
         for (Direction d : Direction.values()) {
            if (d.getAxis() != face.getAxis() && seen.add(p.relative(d))) {
               todo.add(p.relative(d));
            }
         }
      }
      return out;
   }

   /** Reihe bis zum Plotrand; beim Schleichen werden Blöcke derselben Sorte abgebaut. */
   static Set<BlockPos> ruler(Function<BlockPos, BlockState> at, BlockPos hit, Direction face, Direction look, boolean sneak) {
      BlockPos from = sneak ? hit : hit.relative(face);
      Direction d = sneak && face.getAxis() != Direction.Axis.Y ? face.getOpposite() : look;
      BlockState want = at.apply(from);
      Set<BlockPos> out = new LinkedHashSet<>();
      for (BlockPos p = from; out.size() < MAX && plot(p.getX()) == plot(from.getX()) && plot(p.getZ()) == plot(from.getZ()); p = p.relative(d)) {
         BlockState s = at.apply(p);
         if (sneak ? !s.is(want.getBlock()) || s.isAir() : !s.isAir()) {
            break;
         }
         out.add(p);
      }
      return out;
   }

   static int plot(int v) {
      return Math.floorDiv(v + 48, 96);
   }

   /** 6 × 6 × 6 Blöcke um den Treffer, nur solche mit freier Seite */
   static Set<BlockPos> blast(Function<BlockPos, BlockState> at, BlockPos hit) {
      Set<BlockPos> out = new LinkedHashSet<>();
      for (BlockPos p : BlockPos.betweenClosed(hit.offset(-3, -3, -3), hit.offset(2, 2, 2))) {
         if (at.apply(p).isAir()) {
            continue;
         }
         for (Direction d : Direction.values()) {
            if (at.apply(p.relative(d)).isAir()) {
               out.add(p.immutable());
               break;
            }
         }
      }
      return out;
   }

   /** Nur die Außenflächen, die zum Auge zeigen, sonst wird das Bild unruhig. */
   private static void draw(Minecraft mc, Set<BlockPos> l, int color) {
      Vec3 eye = mc.player.getEyePosition();
      GizmoStyle style = GizmoStyle.strokeAndFill(0xD0000000 | color, 1.5F, 0x38000000 | color);
      List<BlockPos> all = new ArrayList<>(l);
      for (BlockPos p : all) {
         for (Direction d : Direction.values()) {
            if (l.contains(p.relative(d))) {
               continue;
            }
            Vec3 mid = Vec3.atCenterOf(p).add(d.getStepX() * 0.5, d.getStepY() * 0.5, d.getStepZ() * 0.5);
            if (eye.subtract(mid).dot(new Vec3(d.getStepX(), d.getStepY(), d.getStepZ())) <= 0) {
               continue;
            }
            double e = 0.004;
            Vec3 lo = new Vec3(p.getX() - e, p.getY() - e, p.getZ() - e), hi = new Vec3(p.getX() + 1 + e, p.getY() + 1 + e, p.getZ() + 1 + e);
            Gizmos.rect(lo, hi, d, style);
         }
      }
   }

   public static String debug() {
      return "builder " + last;
   }
}
