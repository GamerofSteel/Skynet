package net.skynet.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.skynet.Store;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntitySwingMixin {
   @Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
   private void skynet$swingSpeed(CallbackInfoReturnable<Integer> cir) {
      int pct = Store.S.swingSpeed;
      if (pct != 100 && pct > 0) {
         if (this == Minecraft.getInstance().player) {
            cir.setReturnValue(Math.max(1, Math.round(cir.getReturnValueI() * 100.0F / pct)));
         }
      }
   }
}
