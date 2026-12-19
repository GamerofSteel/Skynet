package net.skynet.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.resources.Identifier;
import net.skynet.qol.QolConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Deckende Fläche hinter dem Tooltip, damit durchsichtige Texture-Packs den Text nicht verschlucken. */
@Mixin(TooltipRenderUtil.class)
public abstract class TooltipBackgroundMixin {
   @Inject(method = "extractTooltipBackground", at = @At("HEAD"))
   private static void skynet$solid(GuiGraphicsExtractor g, int x, int y, int w, int h, Identifier style, CallbackInfo ci) {
      if (QolConfig.D.solidTooltips) {
         g.fill(x - 3, y - 3, x + w + 3, y + h + 3, 0xFF12081A);
      }
   }
}
