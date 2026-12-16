package net.skynet.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.skynet.qol.QolClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Hypixel schickt die Aktionsleiste als eigenes Paket (ClientboundSetActionBarTextPacket → Hud.setOverlayMessage),
 * das an Fabrics Chat-Events vorbeigeht. Hier landen beide Wege.
 */
@Mixin(Hud.class)
public abstract class ActionBarMixin {
   @ModifyVariable(method = "setOverlayMessage", at = @At("HEAD"), argsOnly = true)
   private Component skynet$actionBar(Component msg) {
      return QolClient.actionBar(msg);
   }
}
