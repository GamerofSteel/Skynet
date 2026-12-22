package net.skynet.qol;

import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Marks;

/** Zeigt, wo ein Teleport-Item landet: Etherwarp-Block beim Schleichen (rot = geht nicht), sonst das Ende von Instant Transmission, wenn dort Boden ist. */
public final class Teleport {
   private static final Set<String> BLADES = Set.of("HYPERION", "ASTRAEA", "SCYLLA", "VALKYRIE", "NECRON_BLADE");
   static String last = "none";

   private Teleport() {
   }

   /** {Reichweite, 1 = Etherwarp} oder null */
   static int[] range(String id, CompoundTag tag, boolean sneak) {
      int tuned = tag.getIntOr("tuned_transmission", 0);
      return switch (id) {
         case "ETHERWARP_CONDUIT" -> new int[]{57, 1};
         case "ASPECT_OF_THE_END", "ASPECT_OF_THE_VOID" -> sneak && tag.getIntOr("ethermerge", 0) == 1 ? new int[]{57 + tuned, 1} : new int[]{8 + tuned, 0};
         case "ASPECT_OF_THE_LEECH_1" -> new int[]{3, 0};
         case "ASPECT_OF_THE_LEECH_2" -> new int[]{4, 0};
         case "ASPECT_OF_THE_LEECH_3" -> new int[]{5, 0};
         case "SINSEEKER_SCYTHE" -> sneak ? null : new int[]{4 + tuned, 0};
         default -> BLADES.contains(id) && tag.getListOrEmpty("ability_scroll").toString().contains("IMPLOSION_SCROLL") ? new int[]{10, 0} : null;
      };
   }

   static void tick(Minecraft mc) {
      last = "none";
      if (!QolConfig.D.teleportPreview || mc.level == null || mc.player == null || mc.gui.screen() != null) {
         return;
      }
      ItemStack st = mc.player.getMainHandItem();
      String id = st.isEmpty() ? "" : Gui.sbId(st);
      if (id.isEmpty()) {
         return;
      }
      CustomData cd = st.get(DataComponents.CUSTOM_DATA);
      int[] r = range(id, cd == null ? new CompoundTag() : cd.copyTag(), mc.player.isShiftKeyDown());
      if (r == null) {
         return;
      }
      Vec3 eye = mc.player.getEyePosition(), dir = mc.player.getViewVector(1.0F);
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         if (r[1] == 1) {
            BlockHitResult hit = mc.level.clip(new ClipContext(eye, eye.add(dir.scale(r[0])), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() == HitResult.Type.BLOCK) {
               boolean ok = room(mc.level, hit.getBlockPos());
               last = "ether " + ok + " " + hit.getBlockPos().toShortString();
               Marks.block(hit.getBlockPos(), ok ? 0x40FF80 : 0xFF4040, false);
            }
         } else {
            Vec3 end = land(mc.level, eye, dir, r[0]);
            // mitten in der Luft kein Kästchen: dort steht man ohnehin nicht
            if (end != null && !free(mc.level, BlockPos.containing(end).below())) {
               last = "transmission " + BlockPos.containing(end).toShortString();
               Marks.box(new AABB(end.x - 0.3, end.y, end.z - 0.3, end.x + 0.3, end.y + 0.08, end.z + 0.3), 0xB57CFF, 2.0F, false);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   /** Über dem Zielblock müssen zwei Blöcke frei sein. */
   static boolean room(Level l, BlockPos p) {
      return free(l, p.above()) && free(l, p.above(2));
   }

   private static boolean free(Level l, BlockPos p) {
      return l.getBlockState(p).getCollisionShape(l, p).isEmpty();
   }

   /** Vom Auge blockweise nach vorn, bis kein Platz für den Körper ist; die Füße landen im letzten freien Block. */
   static Vec3 land(Level l, Vec3 eye, Vec3 dir, int range) {
      Vec3 end = null;
      for (int i = 1; i <= range; i++) {
         BlockPos b = BlockPos.containing(eye.add(dir.scale(i)));
         if (!free(l, b) || !free(l, b.above())) {
            break;
         }
         end = Vec3.atBottomCenterOf(b);
      }
      return end;
   }

   public static String debug() {
      return "teleport " + last;
   }
}
