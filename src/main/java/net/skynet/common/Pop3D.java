package net.skynet.common;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Echte 3D-Modelle vor der Kamera (wie der Totem-Effekt von Minecraft): wird aus dem Screen-Effekt-Pass aufgerufen
 * ({@code ScreenEffectRendererMixin}). Koordinaten im Kamera-Raum: x rechts, y oben, z negativ = vor dir (Totem: -1 … -10).
 */
public final class Pop3D {
   /** Ein Modell: Lage, Drehung (Grad), Größe. */
   public record Actor(ItemStack stack, float x, float y, float z, float yaw, float pitch, float roll, float scale) {
   }

   /** Liefert die Modelle für diesen Frame. */
   public interface Source {
      void collect(List<Actor> out);
   }

   private static final List<Source> SOURCES = new ArrayList<>();
   private static final List<Actor> BUF = new ArrayList<>();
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
      // hinten zuerst
      BUF.sort((a, b) -> Float.compare(a.z(), b.z()));
      PoseStack ps = new PoseStack();
      mc.gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);
      for (Actor a : BUF) {
         if (a.stack() == null || a.stack().isEmpty() || a.scale() <= 0.001F) {
            continue;
         }
         ps.pushPose();
         ps.translate(a.x(), a.y(), a.z());
         ps.scale(a.scale(), a.scale(), a.scale());
         ps.mulPose(Axis.YP.rotationDegrees(a.yaw()));
         ps.mulPose(Axis.XP.rotationDegrees(a.pitch()));
         ps.mulPose(Axis.ZP.rotationDegrees(a.roll()));
         STATE.clear();
         mc.getItemModelResolver().updateForTopItem(STATE, a.stack(), ItemDisplayContext.FIXED, mc.level, null, 0);
         STATE.submit(ps, collector, 15728880, OverlayTexture.NO_OVERLAY, 0);
         ps.popPose();
      }
   }
}
