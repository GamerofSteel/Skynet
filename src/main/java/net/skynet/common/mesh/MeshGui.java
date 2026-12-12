package net.skynet.common.mesh;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

/** Führt die Zeichenbefehle von {@link Raster} im GUI aus: jede Fläche als verzerrtes Texturstück (pixelscharf). */
public final class MeshGui {
   private static final Map<String, Identifier> IDS = new HashMap<>();

   private MeshGui() {
   }

   public static Identifier id(Tex t) {
      return IDS.computeIfAbsent(t.id(), Identifier::parse);
   }

   public static void draw(GuiGraphicsExtractor g, List<Raster.Op> ops) {
      for (Raster.Op o : ops) {
         if ((o.argb >>> 24) == 0) {
            continue;
         }
         if (o.tex == null) {
            g.fill((int)o.x0, (int)o.y0, (int)Math.ceil(o.x1), (int)Math.ceil(o.y1), o.argb);
            continue;
         }
         int uw = Math.max(1, Math.round(o.u1 - o.u0));
         int vh = Math.max(1, Math.round(o.v1 - o.v0));
         g.pose().pushMatrix();
         g.pose().mul(new Matrix3x2f(o.ux / 16.0F, o.uy / 16.0F, o.vx / 16.0F, o.vy / 16.0F, o.ox, o.oy));
         g.blit(RenderPipelines.GUI_TEXTURED, id(o.tex), 0, 0, o.u0, o.v0, 16, 16, uw, vh, o.tex.w(), o.tex.h(), o.argb);
         g.pose().popMatrix();
      }
   }
}
