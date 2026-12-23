package net.skynet.compat;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.textures.GpuTexture;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;

/** Holt das zuletzt fertig gezeichnete Bild aus der Grafikkarte, ohne dass das Spiel darauf wartet. */
public final class Grab {
   /** px: 4 Bytes je Bildpunkt (R, G, B, A), unterste Zeile zuerst. done genau einmal aufrufen, egal aus welchem Thread. */
   public interface Sink {
      void accept(ByteBuffer px, int w, int h, Runnable done);
   }

   private Grab() {
   }

   /** Nur im Render-Thread. false = Bildformat unbekannt, dann gibt es keinen Aufruf. */
   public static boolean frame(Sink sink) {
      RenderTarget rt = Minecraft.getInstance().gameRenderer.mainRenderTarget();
      GpuTexture tex = rt.getColorTexture();
      int w = rt.width;
      int h = rt.height;
      if (tex == null || w <= 0 || h <= 0 || tex.getFormat().blockSize() != 4) {
         return false;
      }
      GpuBuffer buf = RenderSystem.getDevice().createBuffer(() -> "SkyNet clip", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long)w * h * 4L);
      Runnable ready = () -> {
         GpuBufferSlice.MappedView view = buf.map(true, false);
         Runnable close = () -> {
            view.close();
            buf.close();
         };
         try {
            sink.accept(view.data(), w, h, () -> Minecraft.getInstance().execute(close));
         } catch (Throwable t) {
            close.run();
         }
      };
      RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(tex, buf, 0L, 0);
      RenderSystem.queueFencedTask(ready);
      return true;
   }
}