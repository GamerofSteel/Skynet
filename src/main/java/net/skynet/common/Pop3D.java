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
         ps.mulPose(Axis.YP.rotationDegrees(p.yaw() + 180.0F));
         ps.mulPose(Axis.XP.rotationDegrees(a.pitch()));
         ps.mulPose(Axis.ZP.rotationDegrees(a.roll()));
         STATE.clear();
         mc.getItemModelResolver().updateForTopItem(STATE, a.stack(), ItemDisplayContext.FIXED, mc.level, null, 0);
         STATE.submit(ps, collector, 15728880, OverlayTexture.NO_OVERLAY, 0);
         ps.popPose();
      }
   }
}
