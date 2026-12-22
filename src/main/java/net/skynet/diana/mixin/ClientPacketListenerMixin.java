package net.skynet.diana.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.skynet.diana.Burrows;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
   @Inject(method = "handleSoundEvent", at = @At("HEAD"))
   private void skynet$sound(net.minecraft.network.protocol.game.ClientboundSoundPacket packet, CallbackInfo ci) {
      if (Minecraft.getInstance().isSameThread()) {
         try {
            net.skynet.qol.Tuner.onSound(packet);
         } catch (Exception ignored) {
         }
      }
   }

   @Inject(method = "handleMovePlayer", at = @At("HEAD"))
   private void skynet$beforeMove(net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.isSameThread() && mc.player != null) {
         net.skynet.dungeons.TeleportMaze.before(mc.player.getX(), mc.player.getZ());
      }
   }

   @Inject(method = "handleMovePlayer", at = @At("TAIL"))
   private void skynet$moved(net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket packet, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.isSameThread() && mc.player != null) {
         try {
            net.skynet.dungeons.TeleportMaze.moved(mc.player.getX(), mc.player.getZ(), mc.player.getYRot(),
               !packet.relatives().contains(net.minecraft.world.entity.Relative.Y_ROT));
         } catch (Exception ignored) {
         }
      }
   }

   @Inject(method = "handleParticleEvent", at = @At("HEAD"))
   private void skynet$particle(ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
      if (Minecraft.getInstance().isSameThread()) {
         try {
            Burrows.onParticle(packet);
         } catch (Exception ignored) {
         }
         try {
            net.skynet.hollows.Compass.onParticle(packet);
         } catch (Exception ignored) {
         }
         try {
            net.skynet.mining.MineMarks.onParticle(packet);
         } catch (Exception ignored) {
         }
         try {
            net.skynet.crimson.Dojo.onParticle(packet);
         } catch (Exception ignored) {
         }
         try {
            net.skynet.qol.Events.onParticle(packet);
         } catch (Exception ignored) {
         }
         try {
            net.skynet.qol.IslandMarks.onParticle(packet);
         } catch (Exception var4) {
         }
      }
   }
}
