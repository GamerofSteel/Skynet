package net.skynet.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import net.skynet.Store;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Eigene Schlag-Animation schneller oder langsamer. */
@Mixin(LivingEntity.class)
public abstract class LivingEntitySwingMixin {
   @Inject(method = "getModifiedSwingDuration", at = @At("RETURN"), cancellable = true)
   private void skynet$swingSpeed(SwingAnimation anim, CallbackInfoReturnable<Integer> cir) {
      int pct = Store.S.swingSpeed;
      if (pct != 100 && pct > 0 && (Object)this == Minecraft.getInstance().player) {
         cir.setReturnValue(Math.max(1, Math.round(cir.getReturnValueI() * 100.0F / pct)));
      }
   }
}
