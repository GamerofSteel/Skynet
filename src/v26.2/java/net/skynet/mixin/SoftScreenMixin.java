package net.skynet.mixin;

import com.mojang.blaze3d.platform.Window;
import net.skynet.compat.GameWindow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Randloses Vollbild von Dock: Bildhöhe = Fensterhöhe - 1, wie Minecrafts eigenes randloses Vollbild. */
@Mixin(Window.class)
public abstract class SoftScreenMixin {
   @Shadow
   private boolean fullscreen;

   @Inject(method = "isSoftScreen", at = @At("HEAD"), cancellable = true)
   private void skynet$window(CallbackInfoReturnable<Boolean> cir) {
      if (this.fullscreen && GameWindow.softScreen()) {
         cir.setReturnValue(true);
      }
   }
}
