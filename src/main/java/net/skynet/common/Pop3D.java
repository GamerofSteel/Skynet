package net.skynet.common;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/**
 * Echte 3D-Modelle wie der Totem-Effekt von Minecraft, aus dem Screen-Effekt-Pass ({@code ScreenEffectRendererMixin}).
 * Kamera-Raum: x rechts, y oben, z negativ = vor dir (Totem: -1 … -10). Mit {@code world=true} sind x/y/z Welt-Koordinaten
 * und werden jeden Frame in den Kamera-Raum umgerechnet (Modell bleibt an der Stelle in der Welt). Wird über allem gezeichnet.
 */
public final class Pop3D {
   /** Ein Modell: Lage, Drehung (Grad, Yaw 0 = Vorderseite zu dir), Größe. */
   public record Actor(ItemStack stack, double x, double y, double z, float yaw, float pitch, float roll, float scale, boolean world) {
      public Actor(ItemStack stack, float x, float y, float z, float yaw, float pitch, float roll, float scale) {
         this(stack, x, y, z, yaw, pitch, roll, scale, false);
      }

      /** Welt-Position; yaw = Blickrichtung in der Welt (Grad, wie Minecraft-Yaw). */
      public static Actor at(ItemStack stack, Vec3 p, float worldYaw, float pitch, float roll, float scale) {
         return new Actor(stack, p.x, p.y, p.z, worldYaw, pitch, roll, scale, true);
      }
   }

   /** Liefert die Modelle für diesen Frame. */
   public interface Source {
      void collect(List<Actor> out);
   }

   private record Placed(Actor a, float x, float y, float z, float yaw) {
   }

   /** Liefert freie 3D-Geometrie für diesen Frame in Welt-Koordinaten (Figuren mit Skin, Effekte). */
   public interface MeshSource {
      void collect(net.skynet.common.mesh.Mesh worldMesh);
   }

   private static final List<MeshSource> MESHES = new ArrayList<>();
   private static final net.skynet.common.mesh.Mesh MESH = new net.skynet.common.mesh.Mesh();
   private static boolean meshFailed;

   /** false, wenn das Mesh-Rendern im Spiel gescheitert ist (dann zeigen Aufrufer ihre alte Darstellung). */
   public static boolean meshOk() {
      return !meshFailed;
   }

   public static void addMesh(MeshSource s) {
      MESHES.add(s);
   }

   private static final List<Source> SOURCES = new ArrayList<>();
   private static final List<Actor> BUF = new ArrayList<>();
   private static final List<Placed> PLACED = new ArrayList<>();
   private static final ItemStackRenderState STATE = new ItemStackRenderState();

   private Pop3D() {
   }

   public static void add(Source s) {
      SOURCES.add(s);
   }

   public static void submit(float partialTicks, SubmitNodeCollector collector) {
      if (!MESHES.isEmpty() && !meshFailed) {
         try {
            submitMeshes(collector);
         } catch (Throwable e) {
            // nur einmal melden, dann abschalten (sonst jeden Frame)
            meshFailed = true;
            System.err.println("[SkyNet] 3D mesh rendering disabled: " + e);
         }
      }
      if (SOURCES.isEmpty()) {
         return;
      }
      BUF.clear();
      for (Source s : SOURCES) {
         try {
            s.collect(BUF);
         } catch (Throwable ignored) {
         }
      }
      if (BUF.isEmpty()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return;
      }
      Camera cam = mc.gameRenderer.mainCamera();
      Vec3 cp = cam.position();
      Vector3fc fw = cam.forwardVector();
      Vector3fc up = cam.upVector();
      Vector3fc lf = cam.leftVector();
      PLACED.clear();
      for (Actor a : BUF) {
         if (a.stack() == null || a.stack().isEmpty() || a.scale() <= 0.001F) {
            continue;
         }
         if (a.world()) {
            double dx = a.x() - cp.x;
            double dy = a.y() - cp.y;
            double dz = a.z() - cp.z;
            float x = (float)-(dx * lf.x() + dy * lf.y() + dz * lf.z());
            float y = (float)(dx * up.x() + dy * up.y() + dz * up.z());
            float z = (float)-(dx * fw.x() + dy * fw.y() + dz * fw.z());
            if (z > -0.3F) {
               continue; // hinter der Kamera
            }
            // Welt-Yaw relativ zur Blickrichtung (0 = schaut dich an)
            PLACED.add(new Placed(a, x, y, z, a.yaw() - cam.yRot() + 180.0F));
         } else {
            PLACED.add(new Placed(a, (float)a.x(), (float)a.y(), (float)a.z(), a.yaw()));
         }
      }
      // hinten zuerst
      PLACED.sort((p, q) -> Float.compare(p.z(), q.z()));
      PoseStack ps = new PoseStack();
      mc.gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);
      for (Placed p : PLACED) {
         Actor a = p.a();
         ps.pushPose();
         ps.translate(p.x(), p.y(), p.z());
         ps.scale(a.scale(), a.scale(), a.scale());
         // FIXED zeigt Items wie im Rahmen von hinten → 180° drehen, damit die Vorderseite zu dir zeigt
         net.skynet.compat.Mc.rotate(ps, Axis.YP.rotationDegrees(p.yaw() + 180.0F));
         net.skynet.compat.Mc.rotate(ps, Axis.XP.rotationDegrees(a.pitch()));
         net.skynet.compat.Mc.rotate(ps, Axis.ZP.rotationDegrees(a.roll()));
         STATE.clear();
         mc.getItemModelResolver().updateForTopItem(STATE, a.stack(), ItemDisplayContext.FIXED, mc.level, null, 0);
         STATE.submit(ps, collector, 15728880, OverlayTexture.NO_OVERLAY, 0);
         ps.popPose();
      }
   }

   /** Welt-Geometrie der MeshSources: je Textur ein Auftrag, Flächen in den Kamera-Raum umgerechnet. */
   private static void submitMeshes(SubmitNodeCollector collector) {
      net.skynet.common.mesh.Mesh m = MESH;
      m.quads.clear();
      for (MeshSource s : MESHES) {
         try {
            s.collect(m);
         } catch (Throwable ignored) {
         }
      }
      if (m.quads.isEmpty()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return;
      }
      Camera cam = mc.gameRenderer.mainCamera();
      Vec3 cp = cam.position();
      Vector3fc fw = cam.forwardVector();
      Vector3fc up = cam.upVector();
      Vector3fc lf = cam.leftVector();
      // Kamera-Raum: x rechts, y oben, z negativ = vorne
      float[] c = new float[m.quads.size() * 12];
      int n = 0;
      for (net.skynet.common.mesh.Mesh.Quad q : m.quads) {
         int k = q.sprite ? 1 : 4;
         for (int i = 0; i < k; i++) {
            double dx = q.p[i * 3] - cp.x, dy = q.p[i * 3 + 1] - cp.y, dz = q.p[i * 3 + 2] - cp.z;
            c[n * 12 + i * 3] = (float)-(dx * lf.x() + dy * lf.y() + dz * lf.z());
            c[n * 12 + i * 3 + 1] = (float)(dx * up.x() + dy * up.y() + dz * up.z());
            c[n * 12 + i * 3 + 2] = (float)-(dx * fw.x() + dy * fw.y() + dz * fw.z());
         }
         if (q.sprite) {
            // Sprite: Quadrat in der Bildebene
            float x = c[n * 12], y = c[n * 12 + 1], z = c[n * 12 + 2], h = q.size / 2;
            float cr = (float)Math.cos(q.rot) * h, sr = (float)Math.sin(q.rot) * h;
            // Ecken (-h,+h), (+h,+h), (+h,-h), (-h,-h) um rot gedreht
            float[] tl = {-cr - sr, -sr + cr}, tr = {cr - sr, sr + cr}, br = {cr + sr, sr - cr}, bl = {-cr + sr, -sr - cr};
            c[n * 12] = x + tl[0];
            c[n * 12 + 1] = y + tl[1];
            c[n * 12 + 3] = x + tr[0];
            c[n * 12 + 4] = y + tr[1];
            c[n * 12 + 5] = z;
            c[n * 12 + 6] = x + br[0];
            c[n * 12 + 7] = y + br[1];
            c[n * 12 + 8] = z;
            c[n * 12 + 9] = x + bl[0];
            c[n * 12 + 10] = y + bl[1];
            c[n * 12 + 11] = z;
         }
         n++;
      }
      // nach Textur + Durchsichtigkeit gruppieren
      java.util.Map<String, List<Integer>> groups = new java.util.LinkedHashMap<>();
      for (int i = 0; i < m.quads.size(); i++) {
         net.skynet.common.mesh.Mesh.Quad q = m.quads.get(i);
         boolean tr = (q.argb >>> 24) < 250 || q.sprite;
         groups.computeIfAbsent((tr ? "T" : "C") + q.tex.id(), x -> new ArrayList<>()).add(i);
      }
      PoseStack ps = new PoseStack();
      mc.gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);
      for (java.util.Map.Entry<String, List<Integer>> e : groups.entrySet()) {
         List<Integer> idx = e.getValue();
         net.skynet.common.mesh.Mesh.Quad first = m.quads.get(idx.get(0));
         net.minecraft.resources.Identifier id = net.skynet.common.mesh.MeshGui.id(first.tex);
         boolean translucent = e.getKey().charAt(0) == 'T';
         net.minecraft.client.renderer.rendertype.RenderType rt = translucent
            ? net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucent(id)
            : net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(id);
         collector.submitCustomGeometry(ps, rt, (pose, vc) -> {
            for (int i : idx) {
               net.skynet.common.mesh.Mesh.Quad q = m.quads.get(i);
               emit(pose, vc, q, c, i);
            }
         });
      }
   }

   /** Eine Fläche: Ecken TL, BL, BR, TR (gegen den Uhrzeigersinn von vorne), bei beidseitigen auch die Rückseite. */
   private static void emit(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer vc, net.skynet.common.mesh.Mesh.Quad q, float[] c, int n) {
      int o = n * 12;
      float tw = q.tex.w(), th = q.tex.h();
      float u0 = q.u0 / tw, v0 = q.v0 / th, u1 = q.u1 / tw, v1 = q.v1 / th;
      // Normale = (BL - TL) × (TR - TL) zeigt nach außen
      float ax = c[o + 3] - c[o], ay = c[o + 4] - c[o + 1], az = c[o + 5] - c[o + 2];
      float bx = c[o + 9] - c[o], by = c[o + 10] - c[o + 1], bz = c[o + 11] - c[o + 2];
      float nx = by * az - bz * ay, ny = bz * ax - bx * az, nz = bx * ay - by * ax;
      float l = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
      if (l < 1e-9F) {
         return;
      }
      nx /= l;
      ny /= l;
      nz /= l;
      int col = q.argb;
      int light = 15728880;
      int ov = OverlayTexture.NO_OVERLAY;
      vc.addVertex(pose, c[o], c[o + 1], c[o + 2]).setColor(col).setUv(u0, v0).setOverlay(ov).setLight(light).setNormal(pose, nx, ny, nz);
      vc.addVertex(pose, c[o + 9], c[o + 10], c[o + 11]).setColor(col).setUv(u0, v1).setOverlay(ov).setLight(light).setNormal(pose, nx, ny, nz);
      vc.addVertex(pose, c[o + 6], c[o + 7], c[o + 8]).setColor(col).setUv(u1, v1).setOverlay(ov).setLight(light).setNormal(pose, nx, ny, nz);
      vc.addVertex(pose, c[o + 3], c[o + 4], c[o + 5]).setColor(col).setUv(u1, v0).setOverlay(ov).setLight(light).setNormal(pose, nx, ny, nz);
      if (q.twoSided) {
         vc.addVertex(pose, c[o + 3], c[o + 4], c[o + 5]).setColor(col).setUv(u1, v0).setOverlay(ov).setLight(light).setNormal(pose, -nx, -ny, -nz);
         vc.addVertex(pose, c[o + 6], c[o + 7], c[o + 8]).setColor(col).setUv(u1, v1).setOverlay(ov).setLight(light).setNormal(pose, -nx, -ny, -nz);
         vc.addVertex(pose, c[o + 9], c[o + 10], c[o + 11]).setColor(col).setUv(u0, v1).setOverlay(ov).setLight(light).setNormal(pose, -nx, -ny, -nz);
         vc.addVertex(pose, c[o], c[o + 1], c[o + 2]).setColor(col).setUv(u0, v0).setOverlay(ov).setLight(light).setNormal(pose, -nx, -ny, -nz);
      }
   }
}
