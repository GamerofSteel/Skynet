package net.skynet.common;

import java.lang.reflect.Field;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

/** Container-Menüs: Lage der Slots und Markierungen darüber zeichnen. */
public final class Slots {
   private static Field leftF;
   private static Field topF;

   private Slots() {
   }

   private static int field(AbstractContainerScreen<?> s, boolean left, int fallback) {
      try {
         Field f = left ? leftF : topF;
         if (f == null) {
            f = AbstractContainerScreen.class.getDeclaredField(left ? "leftPos" : "topPos");
            f.setAccessible(true);
            if (left) {
               leftF = f;
            } else {
               topF = f;
            }
         }
         return f.getInt(s);
      } catch (Throwable t) {
         return fallback;
      }
   }

   public static int left(AbstractContainerScreen<?> s) {
      return field(s, true, (s.width - 176) / 2);
   }

   public static int top(AbstractContainerScreen<?> s) {
      return field(s, false, (s.height - 222) / 2);
   }

   /** Slot unter der Maus (oder null). */
   public static Slot at(AbstractContainerScreen<?> s, double mx, double my) {
      int l = left(s);
      int t = top(s);
      for (Slot sl : s.getMenu().slots) {
         int x = l + sl.x;
         int y = t + sl.y;
         if (mx >= x - 1 && mx < x + 17 && my >= y - 1 && my < y + 17) {
            return sl;
         }
      }
      return null;
   }

   public static void fill(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Slot sl, int argb) {
      int x = left(s) + sl.x;
      int y = top(s) + sl.y;
      g.fill(x, y, x + 16, y + 16, argb);
   }

   public static void frame(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Slot sl, int argb) {
      int x = left(s) + sl.x;
      int y = top(s) + sl.y;
      g.fill(x - 1, y - 1, x + 17, y, argb);
      g.fill(x - 1, y + 16, x + 17, y + 17, argb);
      g.fill(x - 1, y, x, y + 16, argb);
      g.fill(x + 16, y, x + 17, y + 16, argb);
   }

   public static void label(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Font f, Slot sl, String txt, int argb) {
      int x = left(s) + sl.x;
      int y = top(s) + sl.y;
      g.text(f, txt, x + 8 - f.width(txt) / 2, y + 4, argb, true);
   }
}
