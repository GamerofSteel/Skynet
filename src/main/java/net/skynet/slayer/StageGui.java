package net.skynet.slayer;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.skynet.compat.Quads;
import org.joml.Matrix3x2f;

/** Bindeglied zwischen {@link Stage} und Minecraft: Texturen aus dem Spiel, Atlas hochladen, Stapel zeichnen. */
final class StageGui {
   private static final Map<Integer, StageGui> CACHE = new HashMap<>();
   /** Slayer-Szene; null bei Fishing. */
   final SlayerStage scene;
   /** Dungeon-Bossraum; sonst null. */
   DungeonStage room;
   private final Stage stage;
   private final Stage.Atlas atlas;
   private final String name;
   private RevealArt.Tex tex;

   private StageGui(int kind, boolean golden) {
      this.name = "stage" + kind + (golden ? "g" : "");
      this.atlas = new Stage.Atlas(StageGui::load);
      this.scene = new SlayerStage(kind, golden, this.atlas);
      this.stage = this.scene.s;
   }

   /** Für {@link FishReveal}: eigener Atlas, die Szene baut der Aufrufer. */
   StageGui(String name, java.util.function.Function<Stage.Atlas, Stage> make) {
      this.name = name;
      this.atlas = new Stage.Atlas(StageGui::load);
      this.scene = null;
      this.stage = make.apply(this.atlas);
   }

   /** null, wenn etwas schiefgeht; der Reveal zeichnet dann seine alte Szene. */
   static StageGui of(int kind, boolean golden) {
      int k = kind * 2 + (golden ? 1 : 0);
      StageGui s = CACHE.get(k);
      if (s == null) {
         try {
            s = new StageGui(kind, golden);
            CACHE.put(k, s);
         } catch (Throwable e) {
            System.err.println("[SkyNet] reveal stage " + kind + ": " + e);
         }
      }
      return s;
   }

   /** Bossraum für F1–F7; null, wenn etwas schiefgeht. */
   static StageGui ofFloor(int floor, boolean golden) {
      int k = 100 + floor * 2 + (golden ? 1 : 0);
      StageGui s = CACHE.get(k);
      if (s == null) {
         try {
            DungeonStage[] d = new DungeonStage[1];
            s = new StageGui("floor" + floor + (golden ? "g" : ""), at -> (d[0] = new DungeonStage(floor, golden, at)).s);
            s.room = d[0];
            CACHE.put(k, s);
         } catch (Throwable e) {
            System.err.println("[SkyNet] reveal floor " + floor + ": " + e);
            return null;
         }
      }
      return s;
   }

   private static int[] load(String path, int[] size) {
      try (InputStream in = Minecraft.getInstance().getResourceManager().open(Identifier.parse(path)); NativeImage img = NativeImage.read(in)) {
         int w = size[0] = img.getWidth();
         int h = size[1] = img.getHeight();
         int[] o = new int[w * h];
         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               o[y * w + x] = img.getPixel(x, y);
            }
         }
         return o;
      } catch (Exception e) {
         System.err.println("[SkyNet] reveal texture " + path + ": " + e);
         return null;
      }
   }

   void draw(GuiGraphicsExtractor g, boolean back, float split) {
      if (this.tex == null || this.atlas.dirty) {
         RevealArt.Canvas c = new RevealArt.Canvas(Stage.AW, Stage.AH);
         System.arraycopy(this.atlas.px, 0, c.px, 0, c.px.length);
         this.tex = c.upload(this.name);
         this.atlas.dirty = false;
      }
      Stage.Batch b = this.stage.batch(back, split);
      if (b.n > 0 && !Quads.draw(g, this.tex.id(), b.v, b.c, b.n)) {
         this.slow(g, b);
      }
   }

   /** Ersatzweg ohne Sammelzeichnen: jedes Viereck als Parallelogramm. */
   private void slow(GuiGraphicsExtractor g, Stage.Batch b) {
      Matrix3x2f m = new Matrix3x2f();
      for (int i = 0; i < b.n; i++) {
         int o = i * 16;
         float[] v = b.v;
         float u = Math.min(v[o + 2], v[o + 10]) * Stage.AW;
         float t = v[o + 3] * Stage.AH;
         float w = Math.abs(v[o + 10] - v[o + 2]) * Stage.AW;
         float h = (v[o + 7] - v[o + 3]) * Stage.AH;
         int iw = Math.max(1, Math.round(w));
         int ih = Math.max(1, Math.round(h));
         g.pose().pushMatrix();
         m.set((v[o + 12] - v[o]) / iw, (v[o + 13] - v[o + 1]) / iw, (v[o + 4] - v[o]) / ih, (v[o + 5] - v[o + 1]) / ih, v[o], v[o + 1]);
         g.pose().mul(m);
         g.blit(RenderPipelines.GUI_TEXTURED, this.tex.id(), 0, 0, Math.round(u), Math.round(t), iw, ih, iw, ih, Stage.AW, Stage.AH, b.c[i * 4]);
         g.pose().popMatrix();
      }
   }
}
