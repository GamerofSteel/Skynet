package net.skynet.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.skynet.qol.Helpers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Eingabe-Schilder von Hypixel: Rechnung beim Schliessen durch das Ergebnis ersetzen. */
@Mixin(AbstractSignEditScreen.class)
public abstract class SignCalcMixin {
   @Shadow
   @Final
   private String[] messages;

   @Inject(method = "tick", at = @At("HEAD"))
   private void skynet$signTick(CallbackInfo ci) {
      Helpers.sign = this.messages;
   }

   @Inject(method = "removed", at = @At("HEAD"))
   private void skynet$signDone(CallbackInfo ci) {
      Helpers.signDone(this.messages);
   }
}
