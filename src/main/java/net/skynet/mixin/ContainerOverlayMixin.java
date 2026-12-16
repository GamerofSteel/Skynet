package net.skynet.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.skynet.Safe;
import net.skynet.qol.QolClient;
import net.skynet.qol.StoragePreview;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Quick-Nav, Suche und Kistenwert vor dem gehaltenen Item und dem Tooltip zeichnen (Tooltip bleibt oben). */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerOverlayMixin {
   @Shadow
   protected Slot hoveredSlot;

   @Inject(method = "extractRenderState", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractCarriedItem(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V"))
   private void skynet$overlays(GuiGraphicsExtractor g, int mx, int my, float pt, CallbackInfo ci) {
      QolClient.overlays((AbstractContainerScreen<?>)(Object)this, g, mx, my, true);
   }

   /** Storage-Vorschau ersetzt den Tooltip von Backpack/Ender-Chest-Seite. */
   @Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
   private void skynet$storagePreview(GuiGraphicsExtractor g, int mx, int my, CallbackInfo ci) {
      AbstractContainerScreen<?> s = (AbstractContainerScreen<?>)(Object)this;
      if (Safe.get("storage preview draw", () -> StoragePreview.draw(s, g, this.hoveredSlot, mx, my), false)) {
         ci.cancel();
      }
   }
}
