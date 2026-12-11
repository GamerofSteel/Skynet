package net.skynet.mixin;

import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.skynet.common.Pop3D;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hängt die SkyNet-3D-Modelle (Drop-Animationen) an den Totem-Effekt-Pass an. */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
   @Inject(method = "submit", at = @At("TAIL"))
   private void skynet$pop3d(boolean isFirstPerson, boolean isSleeping, float partialTicks, SubmitNodeCollector collector, boolean hideGui, CallbackInfo ci) {
      if (!hideGui) {
         Pop3D.submit(partialTicks, collector);
      }
   }
}
