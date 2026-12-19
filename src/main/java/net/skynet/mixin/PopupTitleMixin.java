package net.skynet.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.skynet.common.Overlays;
import net.skynet.qol.Popups;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Große Popups (Miniboss, Fragment, Pest, Hypixel-Titel …) laufen über die Titel-Anzeige: verschiebbar über /skynet overlay. */
@Mixin(Hud.class)
public abstract class PopupTitleMixin {
   @Inject(method = "extractTitle", at = @At("HEAD"), cancellable = true)
   private void skynet$popup(GuiGraphicsExtractor g, DeltaTracker dt, CallbackInfo ci) {
      int[] r = Popups.rect(g.guiWidth(), g.guiHeight());
      if (!Overlays.begin(g, Popups.TITLES, 1.0F, r[0], r[1], r[2], r[3], g.guiWidth(), g.guiHeight())) {
         ci.cancel();
      }
   }

   /** Trifft jeden Ausgang der Methode, auch „gerade kein Titel“. */
   @Inject(method = "extractTitle", at = @At("RETURN"))
   private void skynet$popupEnd(GuiGraphicsExtractor g, DeltaTracker dt, CallbackInfo ci) {
      Overlays.end(g);
   }
}
