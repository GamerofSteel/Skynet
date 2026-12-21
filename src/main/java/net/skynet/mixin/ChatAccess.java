package net.skynet.mixin;

import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Zugriff auf die sichtbaren Chat-Zeilen (für „Nachricht kopieren“). */
@Mixin(ChatComponent.class)
public interface ChatAccess {
   @Accessor("trimmedMessages")
   List<GuiMessage.Line> skynet$lines();

   @Accessor("chatScrollbarPos")
   int skynet$scroll();

   @Invoker("getScale")
   double skynet$scale();

   @Invoker("getLineHeight")
   int skynet$lineHeight();

   @Invoker("getWidth")
   int skynet$width();
}
