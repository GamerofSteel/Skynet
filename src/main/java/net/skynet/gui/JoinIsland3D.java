package net.skynet.gui;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;

/** Zeichnet die {@link IslandScene} im Spiel: jede Fläche als perspektivisch verzerrte Textur (pixelscharf, echte Minecraft-Texturen). */
final class JoinIsland3D {
   private static final Map<String, Identifier> IDS = new HashMap<>();
   private static final Identifier STEVE = Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png");

   private JoinIsland3D() {
   }

   private static Identifier id(String key) {
      if (key.equals("skin")) {
         try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
               return mc.player.getSkin().body().texturePath();
            }
         } catch (Throwable ignored) {
         }
         return STEVE;
      }
      return IDS.computeIfAbsent(key, k -> Identifier.withDefaultNamespace("textures/" + switch (k) {
         case "zombie" -> "entity/zombie/zombie";
         case "chest" -> "entity/chest/normal";
         default -> k;
      } + ".png"));
   }

   static IslandScene.Out draw(GuiGraphicsExtractor g, IslandScene.State s) {
      IslandScene.Out out = IslandScene.frame(s);
      for (IslandScene.Quad q : out.quads) {
         float ax = (q.b()[0] - q.a()[0]) / 16.0F;
         float ay = (q.b()[1] - q.a()[1]) / 16.0F;
         float bx = (q.c()[0] - q.a()[0]) / 16.0F;
         float by = (q.c()[1] - q.a()[1]) / 16.0F;
         // minimal größer gegen Haarrisse zwischen Flächen
         float gr = 1.03F;
         g.pose().pushMatrix();
         g.pose().mul(new Matrix3x2f(ax * gr, ay * gr, bx * gr, by * gr, q.a()[0] - (ax + bx) * 0.24F, q.a()[1] - (ay + by) * 0.24F));
         g.blit(RenderPipelines.GUI_TEXTURED, id(q.tex()), 0, 0, q.u(), q.v(), 16, 16, (int)q.uw(), (int)q.vh(), q.tw(), q.th(), q.argb());
         g.pose().popMatrix();
      }
      return out;
   }
}
