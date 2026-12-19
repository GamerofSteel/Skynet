package net.skynet.mixin;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.skynet.Perf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Weit entfernte Entities nicht zeichnen (Leistung). */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityCullMixin {
   @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
   private <E extends Entity> void skynet$cull(E entity, Frustum frustum, double x, double y, double z, float partialTicks, CallbackInfoReturnable<Boolean> cir) {
      if (Perf.cull(entity, x, y, z)) {
         cir.setReturnValue(false);
      }
   }
}
