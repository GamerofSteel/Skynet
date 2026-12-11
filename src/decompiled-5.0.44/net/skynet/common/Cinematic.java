package net.skynet.common;

import net.minecraft.client.Minecraft;

public interface Cinematic {
   static boolean open() {
      return Minecraft.getInstance().gui.screen() instanceof Cinematic;
   }
}
