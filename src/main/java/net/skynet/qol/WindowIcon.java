package net.skynet.qol;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/** Setzt einmalig das SkyNet-Logo als Fenster-Icon (Windows/Linux; macOS kennt keine Fenster-Icons). */
public final class WindowIcon {
   private static boolean done;

   private WindowIcon() {
   }

   public static void apply(Minecraft mc) {
      if (done || mc.getWindow() == null) {
         return;
      }
      done = true;
      if (System.getProperty("os.name", "").toLowerCase().contains("mac")) {
         return;
      }
      try (InputStream in = WindowIcon.class.getResourceAsStream("/assets/skynet/icon.png"); MemoryStack st = MemoryStack.stackPush()) {
         if (in == null) {
            return;
         }
         byte[] b = in.readAllBytes();
         ByteBuffer buf = MemoryUtil.memAlloc(b.length);
         buf.put(b).flip();
         IntBuffer w = st.mallocInt(1);
         IntBuffer h = st.mallocInt(1);
         IntBuffer c = st.mallocInt(1);
         ByteBuffer px = STBImage.stbi_load_from_memory(buf, w, h, c, 4);
         MemoryUtil.memFree(buf);
         if (px == null) {
            return;
         }
         GLFWImage.Buffer imgs = GLFWImage.malloc(1);
         imgs.position(0).width(w.get(0)).height(h.get(0)).pixels(px);
         GLFW.glfwSetWindowIcon(mc.getWindow().handle(), imgs);
         imgs.free();
         STBImage.stbi_image_free(px);
      } catch (Throwable ignored) {
      }
   }
}
