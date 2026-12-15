package net.skynet.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.skynet.qol.SlotFx;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Seltenheits-Kristall hinter dem Item, Zahlen/Cooldown/Suche davor. */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerSlotMixin {
   @Inject(method = "extractSlot", at = @At("HEAD"))
   private void skynet$slotBack(GuiGraphicsExtractor g, Slot slot, int mx, int my, CallbackInfo ci) {
      SlotFx.back((AbstractContainerScreen<?>)(Object)this, g, slot);
   }

   @Inject(method = "extractSlot", at = @At("TAIL"))
   private void skynet$slotFront(GuiGraphicsExtractor g, Slot slot, int mx, int my, CallbackInfo ci) {
      SlotFx.front((AbstractContainerScreen<?>)(Object)this, g, slot);
   }
}
