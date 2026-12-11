package net.skynet.gui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.skynet.Http;
import org.joml.Matrix3x2f;

public final class SkinView {
   private static final Map<String, SkinView.Info> INFO = new ConcurrentHashMap<>();
   private static final Map<String, Boolean> ASKED = new ConcurrentHashMap<>();

   private SkinView() {
   }

   private static SkinView.Info info(String uuid) {
      SkinView.Info i = INFO.get(uuid);
      if (i == null && ASKED.putIfAbsent(uuid, true) == null) {
         CompletableFuture.runAsync(
            () -> {
               try {
                  JsonObject p = Http.json("https://sessionserver.mojang.com/session/minecraft/profile/" + uuid).join().getAsJsonObject();

                  for (JsonElement e : p.getAsJsonArray("properties")) {
                     JsonObject o = e.getAsJsonObject();
                     if ("textures".equals(o.get("name").getAsString())) {
                        JsonObject t = JsonParser.parseString(new String(Base64.getDecoder().decode(o.get("value").getAsString()), StandardCharsets.UTF_8))
                           .getAsJsonObject()
                           .getAsJsonObject("textures")
                           .getAsJsonObject("SKIN");
                        boolean slim = t.has("metadata") && "slim".equals(t.getAsJsonObject("metadata").get("model").getAsString());
                        INFO.put(uuid, new SkinView.Info(t.get("url").getAsString(), slim));
                        return;
                     }
                  }
               } catch (Exception var7) {
               }

               INFO.put(uuid, new SkinView.Info("https://mc-heads.net/skin/" + uuid, false));
            }
         );
         return null;
      } else {
         return i;
      }
   }

   public static boolean ready(String uuid) {
      SkinView.Info i = info(uuid);
      return i != null && WebIcons.getUrl("skin3d_" + uuid, i.url()) != null;
   }

   public static void draw(GuiGraphicsExtractor g, String uuid, int cx, int cy, float scale, float yaw, float pitch, float swing) {
      SkinView.Info info = info(uuid);
      if (info != null) {
         WebIcons.Tex tex = WebIcons.getUrl("skin3d_" + uuid, info.url());
         if (tex != null) {
            boolean legacy = tex.h() < tex.w();
            int aw = info.slim() ? 3 : 4;
            float ts = tex.w() / 64.0F;
            List<SkinView.Face> faces = new ArrayList<>();
            float cyw = (float)Math.cos(yaw);
            float syw = (float)Math.sin(yaw);
            float cp = (float)Math.cos(pitch);
            float sp = (float)Math.sin(pitch);
            SkinView.Proj pr = new SkinView.Proj(cx, cy - 16.0F * scale, scale, cyw, syw, cp, sp);
            box(faces, pr, -4.0F, 24.0F, -4.0F, 8, 8, 8, 0, 0, 0.0F, 0.0F, 0.0F, 0.0F);
            box(faces, pr, -4.0F, 24.0F, -4.0F, 8, 8, 8, 32, 0, 0.5F, 0.0F, 0.0F, 0.0F);
            box(faces, pr, -4.0F, 12.0F, -2.0F, 8, 12, 4, 16, 16, 0.0F, 0.0F, 0.0F, 0.0F);
            if (!legacy) {
               box(faces, pr, -4.0F, 12.0F, -2.0F, 8, 12, 4, 16, 32, 0.25F, 0.0F, 0.0F, 0.0F);
            }

            box(faces, pr, -4 - aw, 12.0F, -2.0F, aw, 12, 4, 40, 16, 0.0F, swing, 22.0F, 0.0F);
            if (!legacy) {
               box(faces, pr, -4 - aw, 12.0F, -2.0F, aw, 12, 4, 40, 32, 0.25F, swing, 22.0F, 0.0F);
            }

            box(faces, pr, 4.0F, 12.0F, -2.0F, aw, 12, 4, legacy ? 40 : 32, legacy ? 16 : 48, 0.0F, -swing, 22.0F, 0.0F);
            if (!legacy) {
               box(faces, pr, 4.0F, 12.0F, -2.0F, aw, 12, 4, 48, 48, 0.25F, -swing, 22.0F, 0.0F);
            }

            box(faces, pr, -4.0F, 0.0F, -2.0F, 4, 12, 4, 0, 16, 0.0F, -swing, 12.0F, 0.0F);
            if (!legacy) {
               box(faces, pr, -4.0F, 0.0F, -2.0F, 4, 12, 4, 0, 32, 0.25F, -swing, 12.0F, 0.0F);
            }

            box(faces, pr, 0.0F, 0.0F, -2.0F, 4, 12, 4, legacy ? 0 : 16, legacy ? 16 : 48, 0.0F, swing, 12.0F, 0.0F);
            if (!legacy) {
               box(faces, pr, 0.0F, 0.0F, -2.0F, 4, 12, 4, 0, 48, 0.25F, swing, 12.0F, 0.0F);
            }

            faces.sort((a, b) -> Float.compare(a.depth(), b.depth()));

            for (SkinView.Face f : faces) {
               g.pose().pushMatrix();
               g.pose().mul(f.m());
               g.blit(
                  RenderPipelines.GUI_TEXTURED, tex.id(), 0, 0, f.u() * ts, f.v() * ts, f.w(), f.h(), (int)(f.w() * ts), (int)(f.h() * ts), tex.w(), tex.h()
               );
               g.pose().popMatrix();
            }
         }
      }
   }

   private static float[] rot(float x, float y, float z, float a, float py, float pz) {
      if (a == 0.0F) {
         return new float[]{x, y, z};
      }

      float dy = y - py;
      float dz = z - pz;
      float c = (float)Math.cos(a);
      float s = (float)Math.sin(a);
      return new float[]{x, py + dy * c - dz * s, pz + dy * s + dz * c};
   }

   private static void box(
      List<SkinView.Face> out,
      SkinView.Proj pr,
      float x0,
      float y0,
      float z0,
      int w,
      int h,
      int d,
      int u,
      int v,
      float inf,
      float a,
      float pivotY,
      float pivotZ
   ) {
      float X0 = x0 - inf;
      float Y0 = y0 - inf;
      float Z0 = z0 - inf;
      float X1 = x0 + w + inf;
      float Y1 = y0 + h + inf;
      float Z1 = z0 + d + inf;
      face(out, pr, a, pivotY, pivotZ, X0, Y1, Z1, X1, Y1, Z1, X0, Y0, Z1, u + d, v + d, w, h);
      face(out, pr, a, pivotY, pivotZ, X1, Y1, Z0, X0, Y1, Z0, X1, Y0, Z0, u + 2 * d + w, v + d, w, h);
      face(out, pr, a, pivotY, pivotZ, X0, Y1, Z0, X0, Y1, Z1, X0, Y0, Z0, u, v + d, d, h);
      face(out, pr, a, pivotY, pivotZ, X1, Y1, Z1, X1, Y1, Z0, X1, Y0, Z1, u + d + w, v + d, d, h);
      face(out, pr, a, pivotY, pivotZ, X0, Y1, Z0, X1, Y1, Z0, X0, Y1, Z1, u + d, v, w, d);
      face(out, pr, a, pivotY, pivotZ, X0, Y0, Z1, X1, Y0, Z1, X0, Y0, Z0, u + d + w, v, w, d);
   }

   private static void face(
      List<SkinView.Face> out,
      SkinView.Proj pr,
      float a,
      float py,
      float pz,
      float ox,
      float oy,
      float oz,
      float ux,
      float uy,
      float uz,
      float vx,
      float vy,
      float vz,
      int tu,
      int tv,
      int tw,
      int th
   ) {
      float[] o = pr.p(rot(ox, oy, oz, a, py, pz));
      float[] pu = pr.p(rot(ux, uy, uz, a, py, pz));
      float[] pv = pr.p(rot(vx, vy, vz, a, py, pz));
      float ax = pu[0] - o[0];
      float ay = pu[1] - o[1];
      float bx = pv[0] - o[0];
      float by = pv[1] - o[1];
      if (!(ax * by - ay * bx <= 0.0F)) {
         Matrix3x2f m = new Matrix3x2f(ax / tw, ay / tw, bx / th, by / th, o[0], o[1]);
         float depth = o[2] + (pu[2] - o[2] + pv[2] - o[2]) / 2.0F;
         out.add(new SkinView.Face(depth, m, tu, tv, tw, th));
      }
   }

   private record Face(float depth, Matrix3x2f m, int u, int v, int w, int h) {
   }

   private record Info(String url, boolean slim) {
   }

   private record Proj(float cx, float cy, float s, float cyw, float syw, float cp, float sp) {
      float[] p(float x, float y, float z) {
         y -= 16.0F;
         float x1 = x * this.cyw + z * this.syw;
         float z1 = -x * this.syw + z * this.cyw;
         float y2 = y * this.cp - z1 * this.sp;
         float z2 = y * this.sp + z1 * this.cp;
         return new float[]{this.cx + x1 * this.s, this.cy - y2 * this.s, z2};
      }

      float[] p(float[] v) {
         return this.p(v[0], v[1], v[2]);
      }
   }
}
