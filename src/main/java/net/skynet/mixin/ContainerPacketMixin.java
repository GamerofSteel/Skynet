package net.skynet.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.skynet.experiments.Experiments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Kisten-Fenster: jede Slot-Änderung vom Server einzeln auswerten (Experiments). */
@Mixin(ClientPacketListener.class)
public abstract class ContainerPacketMixin {
   @Inject(method = "handleContainerSetSlot", at = @At("RETURN"))
   private void skynet$slot(ClientboundContainerSetSlotPacket packet, CallbackInfo ci) {
      Experiments.changed(packet.getContainerId(), packet.getSlot());
   }

   @Inject(method = "handleContainerContent", at = @At("RETURN"))
   private void skynet$content(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
      Experiments.changed(packet.containerId(), -1);
   }
}