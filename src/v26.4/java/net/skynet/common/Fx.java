package net.skynet.common;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Kleine Effekte: UI-Sound, großer Titel, Chat-Nachricht mit Präfix. */
public final class Fx {
   private Fx() {
   }

   public static void sound(String id, float pitch, float vol) {
      try {
         SoundEvent s = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id));
         Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.core.Holder.direct(s), pitch, vol));
      } catch (Throwable ignored) {
      }
   }

   public static void title(String title, String sub, int stayTicks) {
      Minecraft mc = Minecraft.getInstance();
      if (mc == null) {
         return;
      }
      try {
         mc.gui.hud.setTimes(3, stayTicks, 10);
         mc.gui.hud.setSubtitle(Component.literal(sub == null ? "" : sub));
         mc.gui.hud.setTitle(Component.literal(title));
      } catch (Throwable ignored) {
      }
   }

   public static void msg(String prefix, String text) {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.player != null) {
         mc.player.sendSystemMessage(Component.literal(prefix + " §r" + text));
      }
   }
}
