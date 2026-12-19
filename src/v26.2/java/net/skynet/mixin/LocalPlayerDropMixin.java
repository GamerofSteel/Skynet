package net.skynet.mixin;

import net.minecraft.client.player.LocalPlayer;
import net.skynet.Safe;
import net.skynet.qol.SlotLock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Slot-Lock: Q in der Welt droppt kein gesperrtes Hotbar-Item. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerDropMixin {
   @Inject(method = "drop", at = @At("HEAD"), cancellable = true)
   private void skynet$lockedDrop(boolean all, CallbackInfoReturnable<Boolean> cir) {
      if (Safe.get("slot lock drop", SlotLock::blockDrop, false)) {
         cir.setReturnValue(false);
      }
   }
}
