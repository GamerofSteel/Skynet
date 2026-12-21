package net.skynet.compat;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLPixels;
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDLSurface;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_Surface;
import org.lwjgl.system.MemoryStack;

/** Das Minecraft-Fenster selbst (26.3: SDL). Gleiche Methoden in src/v26.2. */
public final class GameWindow {
   /** true = exklusives Vollbild des Users ist gerade gegen Minecrafts eigenes randloses Vollbild getauscht. */
   private static boolean borderless;

   private GameWindow() {
   }

   public static boolean borderless() {
      return borderless;
   }

   /** Windows-Handle des Spielfensters. */
   public static long hwnd(Minecraft mc) {
      int props = SDLVideo.SDL_GetWindowProperties(mc.getWindow().handle());
      return SDLProperties.SDL_GetPointerProperty(props, SDLVideo.SDL_PROP_WINDOW_WIN32_HWND_POINTER, 0L);
   }

   /** Spielfläche auf dem Bildschirm. */
   public static int[] area(Minecraft mc) {
      try (MemoryStack st = MemoryStack.stackPush()) {
         IntBuffer x = st.mallocInt(1);
         IntBuffer y = st.mallocInt(1);
         SDLVideo.SDL_GetWindowPosition(mc.getWindow().handle(), x, y);
         return new int[]{x.get(0), y.get(0), mc.getWindow().getScreenWidth(), mc.getWindow().getScreenHeight()};
      }
   }

   /** Exklusives Vollbild verdeckt andere Fenster: solange etwas angedockt ist, Minecrafts randloses Vollbild nehmen. */
   public static void update(Minecraft mc, boolean docked) {
      if (docked && !borderless && mc.getWindow().isExclusiveFullscreen()) {
         borderless = true;
         mc.getWindow().setExclusiveFullscreen(false);
      } else if (!docked && borderless) {
         borderless = false;
         mc.getWindow().setExclusiveFullscreen(mc.options.exclusiveFullscreen().get());
      }
   }

   public static String debug(Minecraft mc) {
      return "borderless=" + borderless + " exclusive=" + mc.getWindow().isExclusiveFullscreen();
   }

   /** Fenster-Symbol, Pixel als RGBA. */
   public static void icon(Minecraft mc, ByteBuffer px, int w, int h) {
      SDL_Surface s = SDLSurface.SDL_CreateSurfaceFrom(w, h, SDLPixels.SDL_PIXELFORMAT_RGBA32, px, w * 4);
      if (s != null) {
         SDLVideo.SDL_SetWindowIcon(mc.getWindow().handle(), s);
         SDLSurface.SDL_DestroySurface(s);
      }
   }
}
