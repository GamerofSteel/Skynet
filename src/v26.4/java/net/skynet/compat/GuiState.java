package net.skynet.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

/** Zugriff auf die privaten Felder guiRenderState/scissorStack von GuiGraphicsExtractor (per Reflection, kein Access Widener). */
public final class GuiState {
   private static Field state;
   private static Field scissor;
   private static Method peek;
   private static boolean broken;

   private GuiState() {
   }

   private static boolean init() {
      if (broken) {
         return false;
      }
      if (state == null) {
         try {
            Field s = GuiGraphicsExtractor.class.getDeclaredField("scissorStack");
            s.setAccessible(true);
            Method p = s.getType().getDeclaredMethod("peek");
            p.setAccessible(true);
            Field f = GuiGraphicsExtractor.class.getDeclaredField("guiRenderState");
            f.setAccessible(true);
            scissor = s;
            peek = p;
            state = f;
         } catch (Throwable e) {
            broken = true;
            System.err.println("[SkyNet] gui state unavailable: " + e);
            return false;
         }
      }
      return true;
   }

   /** Aktueller Scissor-Bereich oder null. */
   public static ScreenRectangle scissor(GuiGraphicsExtractor g) {
      try {
         return init() ? (ScreenRectangle)peek.invoke(scissor.get(g)) : null;
      } catch (Throwable e) {
         return null;
      }
   }

   /** Eigenes GUI-Element einreihen. false = ging nicht. */
   public static boolean add(GuiGraphicsExtractor g, GuiElementRenderState el) {
      try {
         if (!init()) {
            return false;
         }
         ((GuiRenderState)state.get(g)).addGuiElement(el);
         return true;
      } catch (Throwable e) {
         return false;
      }
   }
}
