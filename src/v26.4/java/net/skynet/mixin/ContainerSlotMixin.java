package net.skynet.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.skynet.Safe;
import net.skynet.qol.SlotFx;
import net.skynet.qol.StoragePreview;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.4: Slots sind eigene SlotWidgets. Seltenheits-Kristall hinter dem Item, Zahlen/Cooldown/Suche davor.
 * SlotFx rechnet in slot.x/slot.y (Menü-Koordinaten), daher wird auf die Item-Position des Widgets verschoben.
 */
@Mixin(SlotWidget.class)
public abstract class ContainerSlotMixin {
   private static AbstractContainerScreen<?> skynet$screen() {
      return Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> s ? s : null;
   }

   private void skynet$run(GuiGraphicsExtractor g, boolean front) {
      AbstractContainerScreen<?> s = skynet$screen();
      if (s == null) {
         return;
      }
      SlotWidget w = (SlotWidget)(Object)this;
      Slot sl = w.slot();
      float dx = w.getX() + (w.getWidth() - 16) / 2 - sl.x;
      float dy = w.getY() + (w.getHeight() - 16) / 2 - sl.y;
      g.pose().pushMatrix();
      g.pose().translate(dx, dy);
      try {
         if (front) {
            SlotFx.front(s, g, sl);
         } else {
            SlotFx.back(s, g, sl);
         }
      } finally {
         g.pose().popMatrix();
      }
   }

   @Inject(method = "extractWidgetRenderState", at = @At("HEAD"))
   private void skynet$slotBack(GuiGraphicsExtractor g, CallbackInfo ci) {
      this.skynet$run(g, false);
   }

   @Inject(method = "extractWidgetRenderState", at = @At("TAIL"))
   private void skynet$slotFront(GuiGraphicsExtractor g, CallbackInfo ci) {
      this.skynet$run(g, true);
   }

   /** Storage-Vorschau ersetzt den Tooltip von Backpack/Ender-Chest-Seite (gezeichnet in ContainerOverlayMixin). */
   @Inject(method = "extractTooltipForNextRenderPass", at = @At("HEAD"), cancellable = true)
   private void skynet$storageTooltip(GuiGraphicsExtractor g, CallbackInfo ci) {
      AbstractContainerScreen<?> s = skynet$screen();
      if (s != null && Safe.get("storage preview check", () -> StoragePreview.shows(s, ((SlotWidget)(Object)this).slot()), false)) {
         ci.cancel();
      }
   }
}
