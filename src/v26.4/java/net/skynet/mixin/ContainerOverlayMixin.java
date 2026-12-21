package net.skynet.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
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
   protected abstract SlotWidget getHoveredSlot();

   @Inject(method = "extractRenderState", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractCarriedItem(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V"))
   private void skynet$overlays(GuiGraphicsExtractor g, CallbackInfo ci) {
      QolClient.overlays((AbstractContainerScreen<?>)(Object)this, g, g.mouseX(), g.mouseY(), true);
   }

   /** 26.4: Storage-Vorschau nach allen Slots zeichnen; den Tooltip unterdrückt ContainerSlotMixin. */
   @Inject(method = "extractRenderState", at = @At("TAIL"))
   private void skynet$storagePreview(GuiGraphicsExtractor g, CallbackInfo ci) {
      AbstractContainerScreen<?> s = (AbstractContainerScreen<?>)(Object)this;
      SlotWidget h = this.getHoveredSlot();
      if (h != null) {
         Safe.get("storage preview draw", () -> StoragePreview.draw(s, g, h.slot(), g.mouseX(), g.mouseY()), false);
      }
   }
}
