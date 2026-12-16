package net.skynet.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Player;
import net.skynet.Safe;
import net.skynet.qol.Gui;
import net.skynet.qol.StatusBars;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** SkyBlock: keine Herzen (wenn SkyNet-Balken laufen), kein Hunger, keine Vanilla-Rüstungspunkte. */
@Mixin(Hud.class)
public abstract class HudBarsMixin {
   @Inject(method = "extractHearts", at = @At("HEAD"), cancellable = true)
   private void skynet$hearts(GuiGraphicsExtractor g, Player p, int a, int b, int c, int d, float e, int f, int h, int i, boolean j, CallbackInfo ci) {
      if (Safe.get("bars hearts", StatusBars::fresh, false)) {
         ci.cancel();
      }
   }

   @Inject(method = "extractFood", at = @At("HEAD"), cancellable = true)
   private void skynet$food(GuiGraphicsExtractor g, Player p, int y, int x, CallbackInfo ci) {
      if (Safe.get("bars food", Gui::inSkyBlock, false)) {
         ci.cancel();
      }
   }

   @Inject(method = "extractArmor", at = @At("HEAD"), cancellable = true)
   private static void skynet$armor(GuiGraphicsExtractor g, Player p, int a, int b, int c, int d, CallbackInfo ci) {
      if (Safe.get("bars armor", Gui::inSkyBlock, false)) {
         ci.cancel();
      }
   }
}
