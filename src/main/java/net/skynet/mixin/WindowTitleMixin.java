package net.skynet.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fenstertitel: „SkyNet 5.0.x · Minecraft …“. */
@Mixin(Minecraft.class)
public abstract class WindowTitleMixin {
   @Inject(method = "createTitle", at = @At("RETURN"), cancellable = true)
   private void skynet$title(CallbackInfoReturnable<String> cir) {
      try {
         String v = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("skynet")
            .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");
         cir.setReturnValue("SkyNet " + v + " · " + cir.getReturnValue());
      } catch (Throwable ignored) {
      }
   }
}
