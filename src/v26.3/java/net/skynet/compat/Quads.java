package net.skynet.compat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

/** Viele frei verzerrte, texturierte Vierecke als ein einziges GUI-Element (3D-Szenen im Reveal). */
public final class Quads {
   private static Field state;
   private static Field scissor;
   private static Method peek;
   private static boolean broken;

   private Quads() {
   }

   /**
    * v: je Ecke x, y, u, v (4 Ecken je Viereck: oben links, unten links, unten rechts, oben rechts), c: ARGB je Ecke.
    * Die Arrays werden übernommen, nicht kopiert. false = geht hier nicht, Aufrufer zeichnet selbst.
    */
   public static boolean draw(GuiGraphicsExtractor g, Identifier tex, float[] v, int[] c, int quads) {
      if (broken || quads <= 0) {
         return !broken;
      }
      try {
         init();
         AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(tex);
         ScreenRectangle sc = (ScreenRectangle)peek.invoke(scissor.get(g));
         Matrix3x2f pose = new Matrix3x2f(g.pose());
         float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
         for (int i = 0; i < quads * 16; i += 4) {
            x0 = Math.min(x0, v[i]);
            x1 = Math.max(x1, v[i]);
            y0 = Math.min(y0, v[i + 1]);
            y1 = Math.max(y1, v[i + 1]);
         }
         x0 = Math.max(-8192.0F, x0);
         y0 = Math.max(-8192.0F, y0);
         x1 = Math.min(8192.0F, x1);
         y1 = Math.min(8192.0F, y1);
         ScreenRectangle b = new ScreenRectangle((int)x0 - 1, (int)y0 - 1, Math.max(1, (int)(x1 - x0) + 3), Math.max(1, (int)(y1 - y0) + 3)).transformMaxBounds(pose);
         if (sc != null) {
            b = sc.intersection(b);
         }
         if (b != null) {
            ((GuiRenderState)state.get(g)).addGuiElement(new Batch(TextureSetup.singleTexture(t.getTextureView(), t.getSampler()), pose, v, c, quads, sc, b));
         }
         return true;
      } catch (Throwable e) {
         broken = true;
         System.err.println("[SkyNet] quad batch unavailable: " + e);
         return false;
      }
   }

   private static void init() throws ReflectiveOperationException {
      if (state == null) {
         Field s = GuiGraphicsExtractor.class.getDeclaredField("scissorStack");
         s.setAccessible(true);
         Method p = s.getType().getDeclaredMethod("peek");
         p.setAccessible(true);
         Field f = GuiGraphicsExtractor.class.getDeclaredField("guiRenderState");
         f.setAccessible(true);
         scissor = s;
         peek = p;
         state = f;
      }
   }

   /** Einfarbige Flächen als ein Element. b: je Fläche x0, y0, x1, y1, Farbe oben, Farbe unten; das Array wird übernommen. */
   public static boolean fills(GuiGraphicsExtractor g, int[] b, int count) {
      if (broken) {
         return false;
      }
      try {
         init();
         int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE;
         for (int i = 0; i < count * 6; i += 6) {
            x0 = Math.min(x0, b[i]);
            y0 = Math.min(y0, b[i + 1]);
            x1 = Math.max(x1, b[i + 2]);
            y1 = Math.max(y1, b[i + 3]);
         }
         ScreenRectangle sc = (ScreenRectangle)peek.invoke(scissor.get(g));
         Matrix3x2f pose = new Matrix3x2f(g.pose());
         ScreenRectangle r = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose);
         if (sc != null) {
            r = sc.intersection(r);
         }
         if (r != null) {
            ((GuiRenderState)state.get(g)).addGuiElement(new Fills(TextureSetup.noTexture(), pose, b, count, sc, r));
         }
         return true;
      } catch (Throwable e) {
         broken = true;
         System.err.println("[SkyNet] box batch unavailable: " + e);
         return false;
      }
   }

   /** Freie einfarbige Vierecke als ein Element. v: je Ecke x, y (Reihenfolge wie bei draw), c: ARGB je Ecke; die Arrays werden übernommen. */
   public static boolean shapes(GuiGraphicsExtractor g, float[] v, int[] c, int quads) {
      if (broken) {
         return false;
      }
      try {
         init();
         float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
         for (int i = 0; i < quads * 8; i += 2) {
            x0 = Math.min(x0, v[i]);
            x1 = Math.max(x1, v[i]);
            y0 = Math.min(y0, v[i + 1]);
            y1 = Math.max(y1, v[i + 1]);
         }
         x0 = Math.max(-8192.0F, x0);
         y0 = Math.max(-8192.0F, y0);
         x1 = Math.min(8192.0F, x1);
         y1 = Math.min(8192.0F, y1);
         ScreenRectangle sc = (ScreenRectangle)peek.invoke(scissor.get(g));
         Matrix3x2f pose = new Matrix3x2f(g.pose());
         ScreenRectangle b = new ScreenRectangle((int)x0 - 1, (int)y0 - 1, Math.max(1, (int)(x1 - x0) + 3), Math.max(1, (int)(y1 - y0) + 3)).transformMaxBounds(pose);
         if (sc != null) {
            b = sc.intersection(b);
         }
         if (b != null) {
            ((GuiRenderState)state.get(g)).addGuiElement(new Shapes(TextureSetup.noTexture(), pose, v, c, quads, sc, b));
         }
         return true;
      } catch (Throwable e) {
         broken = true;
         System.err.println("[SkyNet] line batch unavailable: " + e);
         return false;
      }
   }

   private record Fills(TextureSetup textureSetup, Matrix3x2f pose, int[] b, int count, ScreenRectangle scissorArea, ScreenRectangle bounds)
      implements GuiElementRenderState {
      @Override
      public void buildVertices(VertexConsumer o) {
         for (int i = 0; i < this.count * 6; i += 6) {
            int x0 = this.b[i], y0 = this.b[i + 1], x1 = this.b[i + 2], y1 = this.b[i + 3], t = this.b[i + 4], u = this.b[i + 5];
            o.addVertexWith2DPose(this.pose, x0, y0).setColor(t);
            o.addVertexWith2DPose(this.pose, x0, y1).setColor(u);
            o.addVertexWith2DPose(this.pose, x1, y1).setColor(u);
            o.addVertexWith2DPose(this.pose, x1, y0).setColor(t);
         }
      }

      @Override
      public RenderPipeline pipeline() {
         return RenderPipelines.GUI;
      }
   }

   private record Shapes(TextureSetup textureSetup, Matrix3x2f pose, float[] v, int[] c, int quads, ScreenRectangle scissorArea, ScreenRectangle bounds)
      implements GuiElementRenderState {
      @Override
      public void buildVertices(VertexConsumer o) {
         for (int i = 0; i < this.quads * 4; i++) {
            o.addVertexWith2DPose(this.pose, this.v[i * 2], this.v[i * 2 + 1]).setColor(this.c[i]);
         }
      }

      @Override
      public RenderPipeline pipeline() {
         return RenderPipelines.GUI;
      }
   }

   private record Batch(TextureSetup textureSetup, Matrix3x2f pose, float[] v, int[] c, int quads, ScreenRectangle scissorArea, ScreenRectangle bounds)
      implements GuiElementRenderState {
      @Override
      public void buildVertices(VertexConsumer o) {
         for (int i = 0; i < this.quads * 4; i++) {
            int k = i * 4;
            o.addVertexWith2DPose(this.pose, this.v[k], this.v[k + 1]).setUv(this.v[k + 2], this.v[k + 3]).setColor(this.c[i]);
         }
      }

      @Override
      public RenderPipeline pipeline() {
         return RenderPipelines.GUI_TEXTURED;
      }
   }
}
