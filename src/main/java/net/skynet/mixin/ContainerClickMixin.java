package net.skynet.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.skynet.experiments.Experiments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Klicks in Kisten-Fenstern, so wie sie an den Server gehen (egal ob Maus, Taste oder von einer anderen Mod umgewandelt). */
@Mixin(MultiPlayerGameMode.class)
public abstract class ContainerClickMixin {
   @Inject(method = "handleContainerInput", at = @At("HEAD"))
   private void skynet$click(int containerId, int slot, int button, ContainerInput input, Player player, CallbackInfo ci) {
      // Ein Doppelklick schickt nach zwei Klicks noch PICKUP_ALL hinterher, Ziehen ist kein Klick
      if (input != ContainerInput.PICKUP_ALL && input != ContainerInput.QUICK_CRAFT) {
         Experiments.clicked(containerId, slot);
      }
   }
}