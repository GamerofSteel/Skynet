package net.skynet.qol;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.common.Overlays;

/** Lage und Vorschau der großen Popups (Minecraft-Titel: 4-fache Schrift über, 2-fache unter der Mitte). */
public final class Popups {
   public static final String TITLES = "popup_titles";

   private Popups() {
   }

   public static int[] rect(int sw, int sh) {
      return new int[]{sw / 2 - 140, sh / 2 - 43, 280, 73};
   }

   public static Overlays.Part preview(GuiGraphicsExtractor g, Font f, int sw, int sh) {
      return new Overlays.Part(rect(sw, sh), () -> {
         line(g, f, "§d§lMINIBOSS!", sw / 2, sh / 2, 4.0F, -10);
         line(g, f, "§fKindleheart Demon §c17.5M❤", sw / 2, sh / 2, 2.0F, 5);
      });
   }

   private static void line(GuiGraphicsExtractor g, Font f, String t, int x, int y, float sc, int dy) {
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(sc, sc);
      g.text(f, t, -f.width(t) / 2, dy, -1, true);
      g.pose().popMatrix();
   }
}
