package net.skynet.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.skynet.Safe;
import net.skynet.slayer.BlazeSolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Titel vom Server mitlesen: nach dem Rechtsklick mit einem Blaze-Dolch steht dort die neue Seite. */
@Mixin(Hud.class)
public abstract class TitleMixin {
   @Inject(method = "setTitle", at = @At("HEAD"), cancellable = true)
   private void skynet$title(Component title, CallbackInfo ci) {
      if (title != null && Safe.get("blaze title", () -> BlazeSolver.onTitle(title.getString().replaceAll("§.", "")), false)) {
         ci.cancel();
      }
   }
}
