package net.skynet.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.skynet.qol.ModUsers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * SkyNet-Symbol in der Tabliste. Ergänzt nur den Aufruf beim Zeichnen, nicht getNameForDisplay selbst:
 * SkyHanni liest darüber die Zeilen aus und würde sie mit Symbol nicht mehr erkennen. Zum Übersetzen: MixinExtras liegt im Jar des Fabric-Loaders unter META-INF/jars.
 */
@Mixin(PlayerTabOverlay.class)
public class TabListMixin {
   /** gezeichnet wird in extractRenderState, ab 26.4 in extractContents */
   @WrapOperation(
      method = {"extractRenderState", "extractContents"},
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;getNameForDisplay(Lnet/minecraft/client/multiplayer/PlayerInfo;)Lnet/minecraft/network/chat/Component;")
   )
   private Component skynet$modUser(PlayerTabOverlay tab, PlayerInfo row, Operation<Component> name) {
      return ModUsers.markRow(row, name.call(tab, row));
   }
}
