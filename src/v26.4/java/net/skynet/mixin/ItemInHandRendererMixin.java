package net.skynet.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.skynet.Store;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Größe und Lage des gehaltenen Items, Tempo der Benutzen-Animation. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class ItemInHandRendererMixin {
   @Inject(method = "submitHandsWithItems", at = @At("HEAD"))
   private void skynet$useAnim(float partialTicks, PoseStack pose, SubmitNodeCollector collector, PlayerRenderState player,
      FirstPersonHandsAndItemsRenderState hands, CallbackInfo ci) {
      int pct = Store.S.useAnimSpeed;
      LocalPlayer p = Minecraft.getInstance().player;
      if (pct == 100 || pct <= 0 || p == null || !p.isUsingItem()) {
         return;
      }
      int dur = p.getUseItem().getUseDuration(p);
      if (dur > 0) {
         // aus dem Spieler statt aus dem Zustand rechnen, damit doppeltes Zeichnen nicht doppelt beschleunigt
         hands.useItemRemainingTicks = (int)Math.round(dur - (dur - p.getUseItemRemainingTicks()) * (pct / 100.0));
      }
   }

   @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
   private void skynet$scaleHeldItem(PlayerRenderState state, FirstPersonHandsAndItemsRenderState hands, float frameInterp, float xRot, InteractionHand hand,
      float attack, ItemStack stack, float inverseArmHeight, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
      Store.State st = Store.S;
      LocalPlayer p = Minecraft.getInstance().player;
      if (p != null && (st.heldItemX != 0 || st.heldItemY != 0 || st.heldItemZ != 0)) {
         HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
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
