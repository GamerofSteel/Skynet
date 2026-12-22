package net.skynet.mixin;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.SoundEngine.PlayResult;
import net.skynet.music.MusicClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundManager.class)
public class SoundMuteMixin {
   @Inject(method = "play", at = @At("HEAD"), cancellable = true)
   private void skynet$mute(SoundInstance s, CallbackInfoReturnable<PlayResult> cir) {
      if (MusicClient.muteAll || net.skynet.qol.Helpers.mute(s)) {
         cir.setReturnValue(PlayResult.NOT_STARTED);
      }
   }

   @Inject(method = "playDelayed", at = @At("HEAD"), cancellable = true)
   private void skynet$muteDelayed(SoundInstance s, int delay, CallbackInfo ci) {
      if (MusicClient.muteAll || net.skynet.qol.Helpers.mute(s)) {
         ci.cancel();
      }
   }
}
