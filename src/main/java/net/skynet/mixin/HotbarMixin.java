package net.skynet.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Hud;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.skynet.slayer.HotbarVeil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Hotbar zeichnen: ein Drop, dessen Spin noch läuft, bleibt verdeckt. Nur die Anzeige, das Inventar bleibt, wie es ist. */
@Mixin(Hud.class)
public abstract class HotbarMixin {
   @WrapOperation(
      method = "extractItemHotbar",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;")
   )
   private ItemStack skynet$veil(Inventory inv, int slot, Operation<ItemStack> get) {
      return HotbarVeil.show(inv, slot, get.call(inv, slot));
   }
}
