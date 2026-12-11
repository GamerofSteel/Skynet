package net.skynet.slayer.mixin;

import net.minecraft.world.entity.Entity;
import net.skynet.slayer.SvenSolver;
import net.skynet.slayer.ZealotTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sven-T5-Solver: besetzten Alpha Chief grün leuchten lassen. */
@Mixin(Entity.class)
public abstract class EntityGlowMixin {
   @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
   private void skynet$svenGlow(CallbackInfoReturnable<Boolean> cir) {
      if (SvenSolver.targetId >= 0 && SvenSolver.isTarget((Entity)(Object)this) || ZealotTracker.isSpecial((Entity)(Object)this)) {
         cir.setReturnValue(true);
      }
   }

   @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
   private void skynet$svenColor(CallbackInfoReturnable<Integer> cir) {
      if (SvenSolver.targetId >= 0 && SvenSolver.isTarget((Entity)(Object)this)) {
         cir.setReturnValue(0x3CFF5A);
      } else if (ZealotTracker.isSpecial((Entity)(Object)this)) {
         cir.setReturnValue(0xFFC020);
      }
   }
}
