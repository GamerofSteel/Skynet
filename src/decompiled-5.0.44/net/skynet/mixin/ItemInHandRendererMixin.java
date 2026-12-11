package net.skynet.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.skynet.Store;
import net.skynet.Store.State;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
   @Redirect(
      method = "submitArmWithItem",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;getUseItemRemainingTicks()I")
   )
   private int skynet$useAnim(AbstractClientPlayer player) {
      return scaled(player, player.getUseItemRemainingTicks());
   }

   @Redirect(method = "applyEatTransform", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getUseItemRemainingTicks()I"))
   private int skynet$eatAnim(Player player) {
      return scaled(player, player.getUseItemRemainingTicks());
   }

   private static int scaled(LivingEntity player, int remaining) {
      int pct = Store.S.useAnimSpeed;
      if (pct != 100 && pct > 0) {
         int dur = player.getUseItem().getUseDuration(player);
         if (dur <= 0) {
            return remaining;
         }

         double elapsed = (dur - remaining) * (pct / 100.0);
         return (int)Math.round(dur - elapsed);
      } else {
         return remaining;
      }
   }

   @Inject(
      method = "submitArmWithItem",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"
      )
   )
   private void skynet$scaleHeldItem(
      AbstractClientPlayer player,
      float frameInterp,
      float xRot,
      InteractionHand hand,
      float attack,
      ItemStack stack,
      float inverseArmHeight,
      PoseStack pose,
      SubmitNodeCollector collector,
      int light,
      CallbackInfo ci
   ) {
      State st = Store.S;
      if (st.heldItemX != 0 || st.heldItemY != 0 || st.heldItemZ != 0) {
         HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
         float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
         pose.translate(side * st.heldItemX / 100.0F, st.heldItemY / 100.0F, st.heldItemZ / 100.0F);
      }

      int pct = st.heldItemSize;
      if (pct != 100 && pct > 0) {
         float s = pct / 100.0F;
         pose.scale(s, s, s);
      }
   }
}
