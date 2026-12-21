package net.skynet.mixin;

import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.skynet.Safe;
import net.skynet.compat.Mc;
import net.skynet.qol.ChatCopy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Rechtsklick auf eine Chat-Nachricht kopiert sie. */
@Mixin(ChatScreen.class)
public abstract class ChatCopyMixin {
   @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
   private void skynet$copy(MouseButtonEvent e, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
      if (Mc.button(e) == 1 && Safe.get("chat copy", () -> ChatCopy.click(e.x(), e.y()), false)) {
         cir.setReturnValue(true);
      }
   }
}
