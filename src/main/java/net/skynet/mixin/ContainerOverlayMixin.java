package net.skynet.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.skynet.qol.QolClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Quick-Nav, Suche und Kistenwert vor dem gehaltenen Item und dem Tooltip zeichnen (Tooltip bleibt oben). */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerOverlayMixin {
   @Inject(method = "extractRenderState", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractCarriedItem(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V"))
   private void skynet$overlays(GuiGraphicsExtractor g, int mx, int my, float pt, CallbackInfo ci) {
      QolClient.overlays((AbstractContainerScreen<?>)(Object)this, g, mx, my, true);
   }
}
