package net.skynet.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.skynet.qol.ModUsers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** SkyNet-Symbol im Nametag anderer SkyNet-Spieler. Ändert nur das gezeichnete Schild, nicht den Namen selbst. */
@Mixin(EntityRenderer.class)
public class NameTagMixin {
   @Inject(method = "getNameTag", at = @At("RETURN"), cancellable = true)
   private void skynet$modUser(Entity e, CallbackInfoReturnable<Component> cir) {
      if (e instanceof Player) {
         Component name = cir.getReturnValue();
         Component marked = ModUsers.mark(e.getUUID(), name);
         if (marked != name) {
            cir.setReturnValue(marked);
         }
      }
   }
}
