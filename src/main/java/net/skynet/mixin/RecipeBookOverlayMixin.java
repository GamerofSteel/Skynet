package net.skynet.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.skynet.qol.QolClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Spieler-Inventar, Werkbank, Öfen: AbstractRecipeBookScreen rendert ohne AbstractContainerScreen.extractRenderState,
 * daher hier derselbe Hook wie in ContainerOverlayMixin (Overlays vor gehaltenem Item und Tooltip).
 */
@Mixin(AbstractRecipeBookScreen.class)
public abstract class RecipeBookOverlayMixin {
   @Inject(method = "extractRenderState", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/gui/screens/inventory/AbstractRecipeBookScreen;extractCarriedItem(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V"))
   private void skynet$overlays(GuiGraphicsExtractor g, int mx, int my, float pt, CallbackInfo ci) {
      QolClient.overlays((AbstractContainerScreen<?>)(Object)this, g, mx, my, true);
   }
}
