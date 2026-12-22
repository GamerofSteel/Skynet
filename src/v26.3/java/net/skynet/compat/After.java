package net.skynet.compat;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Zeichnen nach einem Bildschirm; die Signatur unterscheidet sich je Minecraft-Version. */
public final class After {
   private After() {
   }

   public static void draw(Screen s, Consumer<GuiGraphicsExtractor> c) {
      ScreenEvents.afterExtract(s).register((sc, g, mx, my, pt) -> c.accept(g));
   }
}
