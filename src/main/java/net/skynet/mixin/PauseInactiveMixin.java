package net.skynet.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import net.skynet.window.Dock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Kein Pausenmenü, während man das angedockte Fenster bedient. */
@Mixin(Minecraft.class)
public abstract class PauseInactiveMixin {
   @Shadow
   private long lastActiveTime;

   @Inject(method = "pauseIfInactive", at = @At("HEAD"), cancellable = true)
   private void skynet$window(CallbackInfo ci) {
      Dock.frameCheck();
      if (Dock.holdPause()) {
         this.lastActiveTime = Util.getMillis();
         ci.cancel();
      }
   }
}
