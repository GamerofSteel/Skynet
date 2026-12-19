package net.skynet.compat;

import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.glfw.GLFWVidMode;

/** Das Minecraft-Fenster selbst (26.2: GLFW). Gleiche Methoden in src/v26.3. */
public final class GameWindow {
   private static boolean borderless;
   private static long monitor;

   private GameWindow() {
   }

   public static boolean borderless() {
      return borderless;
   }

   /** Window.isSoftScreen: im randlosen Vollbild ist das Fenster 1 px höher, das Bild nicht. */
   public static boolean softScreen() {
      return borderless;
   }

   /** Windows-Handle des Spielfensters. */
   public static long hwnd(Minecraft mc) {
      return GLFWNativeWin32.glfwGetWin32Window(mc.getWindow().handle());
   }

   /** Spielfläche auf dem Bildschirm. Window.getX/Y sind im Vollbild 0, also GLFW direkt fragen. */
   public static int[] area(Minecraft mc) {
      long w = mc.getWindow().handle();
      int[] x = new int[1];
      int[] y = new int[1];
      int[] ww = new int[1];
      int[] hh = new int[1];
      GLFW.glfwGetWindowPos(w, x, y);
      GLFW.glfwGetWindowSize(w, ww, hh);
      return new int[]{x[0], y[0], ww[0], borderless ? hh[0] - 1 : hh[0]};
   }

   /**
    * Echtes Vollbild verdeckt andere Fenster und minimiert sich beim Klick in den Browser.
    * Solange etwas angedockt ist, läuft Minecraft deshalb randlos (1 px höher, sonst schaltet der Treiber wieder auf exklusiv).
    */
   public static void update(Minecraft mc, boolean docked) {
      long w = mc.getWindow().handle();
      boolean full = mc.getWindow().isFullscreen();
      long mon = GLFW.glfwGetWindowMonitor(w);
      if (borderless && !full) {
         // F11 wird erst am Frame-Ende ausgeführt; Minecraft setzt dort selbst die alte Fenstergröße
         borderless = false;
         GLFW.glfwSetWindowAttrib(w, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
      } else if (docked && full && mon != 0L) {
         GLFWVidMode v = GLFW.glfwGetVideoMode(mon);
         if (v == null) {
            return;
         }
         int vw = v.width();
         int vh = v.height();
         int[] x = new int[1];
         int[] y = new int[1];
         GLFW.glfwGetMonitorPos(mon, x, y);
         monitor = mon;
         borderless = true;
         GLFW.glfwSetWindowAttrib(w, GLFW.GLFW_DECORATED, GLFW.GLFW_FALSE);
         GLFW.glfwSetWindowMonitor(w, 0L, x[0], y[0], vw, vh + 1, GLFW.GLFW_DONT_CARE);
         mc.framebufferSizeChanged();
      } else if (!docked && borderless) {
         borderless = false;
         GLFW.glfwSetWindowAttrib(w, GLFW.GLFW_DECORATED, GLFW.GLFW_TRUE);
         GLFWVidMode v = GLFW.glfwGetVideoMode(monitor);
         if (v != null) {
            GLFW.glfwSetWindowMonitor(w, monitor, 0, 0, v.width(), v.height(), v.refreshRate());
            mc.framebufferSizeChanged();
         }
      }
   }

   public static String debug(Minecraft mc) {
      return "borderless=" + borderless + " monitor=" + (GLFW.glfwGetWindowMonitor(mc.getWindow().handle()) != 0L);
   }

   /** Fenster-Symbol, Pixel als RGBA. */
   public static void icon(Minecraft mc, ByteBuffer px, int w, int h) {
      GLFWImage.Buffer imgs = GLFWImage.malloc(1);
      imgs.position(0).width(w).height(h).pixels(px);
      GLFW.glfwSetWindowIcon(mc.getWindow().handle(), imgs);
      imgs.free();
   }
}
