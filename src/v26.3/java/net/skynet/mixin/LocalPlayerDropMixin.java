package net.skynet.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.skynet.Safe;
import net.skynet.qol.SlotLock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Slot-Lock: Q in der Welt droppt kein gesperrtes Hotbar-Item. */
@Mixin(MultiPlayerGameMode.class)
public abstract class LocalPlayerDropMixin {
   @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
   private void skynet$lockedDrop(LocalPlayer p, boolean all, CallbackInfo ci) {
      if (Safe.get("slot lock drop", SlotLock::blockDrop, false)) {
         ci.cancel();
      }
   }
}
