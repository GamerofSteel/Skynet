package net.skynet.slayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import org.joml.Matrix3x2f;

final class Voxel {
   static final int TOP = 0;
   static final int BOT = 1;
   static final int LEFT = 2;
   static final int FRONT = 3;
   static final int RIGHT = 4;
   static final int BACK = 5;
   private static float[] MT = new float[0];
   private static float[] FD = new float[0];
   private static float[] FA = new float[0];
   private static int[] FI = new int[0];
   private static int[] FT = new int[0];
   private static int[] FO = new int[0];
   private static final float[] WC = new float[24];
   private static final float[] CC = new float[24];
   private static final float[] PP = new float[16];
   private static final float[] T3 = new float[3];
   private static final Matrix3x2f AFF = new Matrix3x2f();
   private static final int[][] FACE = new int[][]{{6, 7, 2}, {0, 1, 4}, {6, 2, 4}, {2, 3, 0}, {3, 7, 1}, {7, 6, 5}};
   private static final Map<String, Voxel.Model> CACHE = new HashMap<>();
   private static final float[] LEG_Z = new float[]{-4.5F, -2.0F, 0.5F, 3.0F};
   private static final float[] LEG_Y = new float[]{0.55F, 0.2F, -0.2F, -0.55F};

   private Voxel() {
   }

   static int[] reg(Voxel.Part p, int f) {
      int u = p.u;
      int v = p.v;
      int w = p.tw;
      int h = p.th;
      int d = p.td;

      return switch (f) {
         case 0 -> new int[]{u + d, v, w, d};
         case 1 -> new int[]{u + d + w, v, w, d};
         case 2 -> new int[]{u, v + d, d, h};
         case 3 -> new int[]{u + d, v + d, w, h};
         case 4 -> new int[]{u + d + w, v + d, d, h};
         default -> new int[]{u + 2 * d + w, v + d, w, h};
      };
   }

   static void fr(RevealArt.Canvas c, Voxel.Part p, int f, float x, float y, float w, float h, int col) {
      int[] r = reg(p, f);
      c.rect(Math.max(r[0], r[0] + x), Math.max(r[1], r[1] + y), Math.min(r[0] + r[2], r[0] + x + w), Math.min(r[1] + r[3], r[1] + y + h), col);
   }

   static void px(RevealArt.Canvas c, Voxel.Part p, int f, int x, int y, int col) {
      fr(c, p, f, x, y, 1.0F, 1.0F, col);
   }

   static void skin(RevealArt.Canvas c, Voxel.Part p, int col, float noise, long seed) {
      for (int f = 0; f < 6; f++) {
         int[] r = reg(p, f);
         c.rect(r[0], r[1], r[0] + r[2], r[1] + r[3], col);
         c.noise(r[0], r[1], r[0] + r[2], r[1] + r[3], noise, seed + f * 31L);
      }
   }

   static void edges(RevealArt.Canvas c, Voxel.Part p, float k) {
      for (int f = 0; f < 6; f++) {
         int[] r = reg(p, f);

         for (int y = r[1]; y < r[1] + r[3]; y++) {
            for (int x = r[0]; x < r[0] + r[2]; x++) {
               if (x == r[0] || y == r[1] || x == r[0] + r[2] - 1 || y == r[1] + r[3] - 1) {
                  int i = y * c.w + x;
                  if (c.px[i] >>> 24 != 0) {
                     c.px[i] = RevealArt.shade(c.px[i], k);
                  }
               }
            }
         }
      }
   }

   static void specks(RevealArt.Canvas c, Voxel.Part p, int col, float amount, long seed) {
      for (int f = 0; f < 6; f++) {
         int[] r = reg(p, f);

         for (int y = 0; y < r[3]; y++) {
            for (int x = 0; x < r[2]; x++) {
               if (RevealArt.hash(x + r[0], y + r[1], seed) < amount) {
                  c.blend(r[0] + x, r[1] + y, col);
               }
            }
         }
      }
   }

   static void bands(RevealArt.Canvas c, Voxel.Part p, int col, int every, int width) {
      for (int f = 2; f < 6; f++) {
         int[] r = reg(p, f);

         for (int y = 0; y < r[3]; y++) {
            if (y % every < width) {
               c.rect(r[0], r[1] + y, r[0] + r[2], r[1] + y + 1, col);
            }
         }
      }
   }

   static void vbands(RevealArt.Canvas c, Voxel.Part p, int col, int every, int width, int f0, int f1) {
      for (int f = f0; f <= f1; f++) {
         int[] r = reg(p, f);

         for (int x = 0; x < r[2]; x++) {
            if (x % every < width) {
               c.rect(r[0] + x, r[1], r[0] + x + 1, r[1] + r[3], col);
            }
         }
      }
   }

   static float[] rot(float rx, float ry, float rz) {
      float cx = (float)Math.cos(rx);
      float sx = (float)Math.sin(rx);
      float cy = (float)Math.cos(ry);
      float sy = (float)Math.sin(ry);
      float cz = (float)Math.cos(rz);
      float sz = (float)Math.sin(rz);
      float[] rxz = new float[]{cz, -sz, 0.0F, cx * sz, cx * cz, -sx, sx * sz, sx * cz, cx};
      return new float[]{
         cy * rxz[0] + sy * rxz[6],
         cy * rxz[1] + sy * rxz[7],
         cy * rxz[2] + sy * rxz[8],
         rxz[3],
         rxz[4],
         rxz[5],
         -sy * rxz[0] + cy * rxz[6],
         -sy * rxz[1] + cy * rxz[7],
         -sy * rxz[2] + cy * rxz[8]
      };
   }

   private static void ensure(int n) {
      if (MT.length < n * 12) {
         MT = new float[n * 12];
         FD = new float[n * 6];
         FA = new float[n * 6 * 6];
         FI = new int[n * 6];
         FT = new int[n * 6];
         FO = new int[n * 6];
      }
   }

   private static float rnd(int i) {
      int x = i * 668265261;
      x ^= x >>> 15;
      x *= 739982445;
      x ^= x >>> 12;
      return (x & 16777215) / 1.6777216E7F;
   }

   static int draw(
      GuiGraphicsExtractor g,
      Voxel.Model m,
      Voxel.Cam cam,
      float fS,
      float cxS,
      float horS,
      float wx,
      float wy,
      float wz,
      float yaw,
      float s,
      Voxel.Light L,
      float boom,
      int seed,
      float[] eyesOut
   ) {
      if (m.tex == null) {
         return 0;
      }

      int n = m.parts.size();
      ensure(n);

      for (int i = 0; i < n; i++) {
         Voxel.Part p = m.parts.get(i);
         float[] R = rot(p.rx, p.ry, p.rz);
         float tx = p.px + p.ox;
         float ty = p.py + p.oy;
         float tz = p.pz + p.oz;
         int o = i * 12;
         if (p.parent < 0) {
            System.arraycopy(R, 0, MT, o, 9);
            MT[o + 9] = tx;
            MT[o + 10] = ty;
            MT[o + 11] = tz;
         } else {
            int q = p.parent * 12;

            for (int r = 0; r < 3; r++) {
               for (int c = 0; c < 3; c++) {
                  MT[o + r * 3 + c] = MT[q + r * 3] * R[c] + MT[q + r * 3 + 1] * R[3 + c] + MT[q + r * 3 + 2] * R[6 + c];
               }
            }

            for (int r = 0; r < 3; r++) {
               MT[o + 9 + r] = MT[q + r * 3] * tx + MT[q + r * 3 + 1] * ty + MT[q + r * 3 + 2] * tz + MT[q + 9 + r];
            }
         }
      }

      float cyw = (float)Math.cos(yaw);
      float syw = (float)Math.sin(yaw);
      float ll = (float)Math.sqrt(L.lx * L.lx + L.ly * L.ly + L.lz * L.lz);
      float lx = L.lx / ll;
      float ly = L.ly / ll;
      float lz = L.lz / ll;
      int nf = 0;

      for (int i = 0; i < n; i++) {
         Voxel.Part p = m.parts.get(i);
         if (!p.hide && p.col >>> 24 != 0) {
            int o = i * 12;
            float bx = 0.0F;
            float by = 0.0F;
            float bz = 0.0F;
            float ang1 = 0.0F;
            float ang2 = 0.0F;
            float bcx = 0.0F;
            float bcy = 0.0F;
            float bcz = 0.0F;
            if (boom >= 0.0F) {
               float mcx = p.x0 + p.w / 2.0F;
               float mcy = p.y0 + p.h / 2.0F;
               float mcz = p.z0 + p.d / 2.0F;
               bcx = MT[o] * mcx + MT[o + 1] * mcy + MT[o + 2] * mcz + MT[o + 9];
               bcy = MT[o + 3] * mcx + MT[o + 4] * mcy + MT[o + 5] * mcz + MT[o + 10];
               bcz = MT[o + 6] * mcx + MT[o + 7] * mcy + MT[o + 8] * mcz + MT[o + 11];
               float dx = bcx + (rnd(i * 7 + seed) - 0.5F) * 6.0F;
               float dy = bcy - m.height * 0.45F + 4.0F;
               float dz = bcz + (rnd(i * 7 + 3 + seed) - 0.5F) * 6.0F - 4.0F;
               float dl = (float)Math.max(0.01, Math.sqrt(dx * dx + dy * dy + dz * dz));
               float sp = m.height * (0.9F + 1.3F * rnd(i * 7 + 1 + seed));
               bx = dx / dl * sp * boom;
               by = dy / dl * sp * boom + m.height * 0.9F * boom - m.height * 1.6F * boom * boom;
               bz = dz / dl * sp * boom;
               ang1 = (rnd(i * 7 + 4 + seed) - 0.5F) * 14.0F * boom;
               ang2 = (rnd(i * 7 + 5 + seed) - 0.5F) * 14.0F * boom;
            }

            float c1 = (float)Math.cos(ang1);
            float s1 = (float)Math.sin(ang1);
            float c2 = (float)Math.cos(ang2);
            float s2 = (float)Math.sin(ang2);
            boolean ok = true;

            for (int k = 0; k < 8; k++) {
               float lx0 = p.x0 + ((k & 1) != 0 ? p.w : 0.0F);
               float ly0 = p.y0 + ((k & 2) != 0 ? p.h : 0.0F);
               float lz0 = p.z0 + ((k & 4) != 0 ? p.d : 0.0F);
               float mx = MT[o] * lx0 + MT[o + 1] * ly0 + MT[o + 2] * lz0 + MT[o + 9];
               float my = MT[o + 3] * lx0 + MT[o + 4] * ly0 + MT[o + 5] * lz0 + MT[o + 10];
               float mz = MT[o + 6] * lx0 + MT[o + 7] * ly0 + MT[o + 8] * lz0 + MT[o + 11];
               if (boom >= 0.0F) {
                  float rx0 = mx - bcx;
                  float ry0 = my - bcy;
                  float rz0 = mz - bcz;
                  float ry1 = ry0 * c1 - rz0 * s1;
                  float rz1 = ry0 * s1 + rz0 * c1;
                  float rx1 = rx0 * c2 + rz1 * s2;
                  float rz2 = -rx0 * s2 + rz1 * c2;
                  mx = bcx + rx1 + bx;
                  my = bcy + ry1 + by;
                  mz = bcz + rz2 + bz;
               }

               float X = wx + s * (mx * cyw + mz * syw);
               float Y = wy + s * m.sy * my;
               float Z = wz + s * (-mx * syw + mz * cyw);
               WC[k * 3] = X;
               WC[k * 3 + 1] = Y;
               WC[k * 3 + 2] = Z;
               cam.toCam(X, Y, Z, T3);
               if (T3[2] < 0.35F) {
                  ok = false;
                  break;
               }

               CC[k * 3] = T3[0];
               CC[k * 3 + 1] = T3[1];
               CC[k * 3 + 2] = T3[2];
            }

            if (ok) {
               for (int f = 0; f < 6; f++) {
                  int co = FACE[f][0];
                  int cu = FACE[f][1];
                  int cv = FACE[f][2];
                  int cw = co ^ co ^ cu ^ co ^ cv;
                  float ux = CC[cu * 3] - CC[co * 3];
                  float uy = CC[cu * 3 + 1] - CC[co * 3 + 1];
                  float uz = CC[cu * 3 + 2] - CC[co * 3 + 2];
                  float vx = CC[cv * 3] - CC[co * 3];
                  float vy = CC[cv * 3 + 1] - CC[co * 3 + 1];
                  float vz = CC[cv * 3 + 2] - CC[co * 3 + 2];
                  float nx = uy * vz - uz * vy;
                  float ny = uz * vx - ux * vz;
                  float nz = ux * vy - uy * vx;
                  float fx = (CC[cu * 3] + CC[cv * 3]) / 2.0F;
                  float fy = (CC[cu * 3 + 1] + CC[cv * 3 + 1]) / 2.0F;
                  float fz = (CC[cu * 3 + 2] + CC[cv * 3 + 2]) / 2.0F;
                  if (!(nx * fx + ny * fy + nz * fz >= 0.0F)) {
                     int[] cs = new int[]{co, cu, cv, cw};

                     for (int k = 0; k < 4; k++) {
                        float ps = fS / CC[cs[k] * 3 + 2];
                        PP[k * 2] = cxS + CC[cs[k] * 3] * ps;
                        PP[k * 2 + 1] = horS - CC[cs[k] * 3 + 1] * ps;
                     }

                     float Ux = (PP[2] - PP[0] + (PP[6] - PP[4])) / 2.0F;
                     float Uy = (PP[3] - PP[1] + (PP[7] - PP[5])) / 2.0F;
                     float Vx = (PP[4] - PP[0] + (PP[6] - PP[2])) / 2.0F;
                     float Vy = (PP[5] - PP[1] + (PP[7] - PP[3])) / 2.0F;
                     float lu = (float)Math.hypot(Ux, Uy);
                     float lv = (float)Math.hypot(Vx, Vy);
                     if (!(lu < 0.3F) && !(lv < 0.3F)) {
                        float iu = 1.0F + 0.7F / lu;
                        float iv = 1.0F + 0.7F / lv;
                        Ux *= iu;
                        Uy *= iu;
                        Vx *= iv;
                        Vy *= iv;
                        float mcx = (PP[0] + PP[2] + PP[4] + PP[6]) / 4.0F;
                        float mcy = (PP[1] + PP[3] + PP[5] + PP[7]) / 4.0F;
                        int b = nf * 6;
                        FA[b] = mcx - Ux / 2.0F - Vx / 2.0F;
                        FA[b + 1] = mcy - Uy / 2.0F - Vy / 2.0F;
                        FA[b + 2] = Ux;
                        FA[b + 3] = Uy;
                        FA[b + 4] = Vx;
                        FA[b + 5] = Vy;
                        FD[nf] = fz;
                        FI[nf] = i * 6 + f;
                        float wux = WC[cu * 3] - WC[co * 3];
                        float wuy = WC[cu * 3 + 1] - WC[co * 3 + 1];
                        float wuz = WC[cu * 3 + 2] - WC[co * 3 + 2];
                        float wvx = WC[cv * 3] - WC[co * 3];
                        float wvy = WC[cv * 3 + 1] - WC[co * 3 + 1];
                        float wvz = WC[cv * 3 + 2] - WC[co * 3 + 2];
                        float wnx = wuy * wvz - wuz * wvy;
                        float wny = wuz * wvx - wux * wvz;
                        float wnz = wux * wvy - wuy * wvx;
                        float wl = (float)Math.max(1.0E-6, Math.sqrt(wnx * wnx + wny * wny + wnz * wnz));
                        wnx /= wl;
                        wny /= wl;
                        wnz /= wl;
                        float r;
                        float gg;
                        float bb;
                        if (p.glow) {
                           r = gg = bb = Math.max(L.mul, 0.9F);
                        } else {
                           float k = L.amb + L.dif * Math.max(0.0F, wnx * lx + wny * ly + wnz * lz);
                           bb = k;
                           gg = k;
                           r = k;
                           if (L.pi > 0.0F) {
                              float cx0 = (WC[cu * 3] + WC[cv * 3]) / 2.0F;
                              float cy0 = (WC[cu * 3 + 1] + WC[cv * 3 + 1]) / 2.0F;
                              float cz0 = (WC[cu * 3 + 2] + WC[cv * 3 + 2]) / 2.0F;
                              float dx = L.px - cx0;
                              float dy = L.py - cy0;
                              float dz = L.pz - cz0;
                              float dd = (float)Math.sqrt(dx * dx + dy * dy + dz * dz) + 1.0E-4F;
                              float pd = Math.max(0.0F, (wnx * dx + wny * dy + wnz * dz) / dd) * L.pi / (1.0F + 0.06F * dd * dd);
                              r += pd * (L.pc >> 16 & 0xFF) / 255.0F;
                              gg += pd * (L.pc >> 8 & 0xFF) / 255.0F;
                              bb += pd * (L.pc & 0xFF) / 255.0F;
                           }

                           if (L.rim > 0.0F) {
                              float rk = L.rim * Math.max(0.0F, 0.35F - (wnx * lx + wny * ly + wnz * lz));
                              r += rk * (L.rimC >> 16 & 0xFF) / 255.0F;
                              gg += rk * (L.rimC >> 8 & 0xFF) / 255.0F;
                              bb += rk * (L.rimC & 0xFF) / 255.0F;
                           }

                           r *= L.mul;
                           gg *= L.mul;
                           bb *= L.mul;
                        }

                        if (p.col != -1) {
                           r *= (p.col >> 16 & 0xFF) / 255.0F;
                           gg *= (p.col >> 8 & 0xFF) / 255.0F;
                           bb *= (p.col & 0xFF) / 255.0F;
                        }

                        int al = (int)(255.0F * Math.max(0.0F, Math.min(1.0F, L.alpha * (p.col >>> 24) / 255.0F)));
                        FT[nf] = al << 24
                           | (int)(255.0F * Math.min(1.0F, r)) << 16
                           | (int)(255.0F * Math.min(1.0F, gg)) << 8
                           | (int)(255.0F * Math.min(1.0F, bb));
                        nf++;
                     }
                  }
               }
            }
         }
      }

      int i = 0;

      while (i < nf) {
         FO[i] = i++;
      }

      for (int ix = 1; ix < nf; ix++) {
         int x = FO[ix];
         float dx = FD[x];

         int j;
         for (j = ix - 1; j >= 0 && FD[FO[j]] < dx; j--) {
            FO[j + 1] = FO[j];
         }

         FO[j + 1] = x;
      }

      RevealArt.Tex tex = m.tex;

      for (int q = 0; q < nf; q++) {
         int ix = FO[q];
         int b = ix * 6;
         Voxel.Part p = m.parts.get(FI[ix] / 6);
         int[] r = reg(p, FI[ix] % 6);
         g.pose().pushMatrix();
         AFF.set(FA[b + 2] / r[2], FA[b + 3] / r[2], FA[b + 4] / r[3], FA[b + 5] / r[3], FA[b], FA[b + 1]);
         g.pose().mul(AFF);
         g.blit(RenderPipelines.GUI_TEXTURED, tex.id(), 0, 0, r[0], r[1], r[2], r[3], r[2], r[3], tex.w(), tex.h(), FT[ix]);
         g.pose().popMatrix();
      }

      int ne = 0;
      if (eyesOut != null && boom < 0.0F) {
         for (float[] e : m.eyes) {
            if (ne * 3 + 2 >= eyesOut.length) {
               break;
            }

            int o = (int)e[0] * 12;
            float mx = MT[o] * e[1] + MT[o + 1] * e[2] + MT[o + 2] * e[3] + MT[o + 9];
            float my = MT[o + 3] * e[1] + MT[o + 4] * e[2] + MT[o + 5] * e[3] + MT[o + 10];
            float mz = MT[o + 6] * e[1] + MT[o + 7] * e[2] + MT[o + 8] * e[3] + MT[o + 11];
            cam.toCam(wx + s * (mx * cyw + mz * syw), wy + s * my, wz + s * (-mx * syw + mz * cyw), T3);
            if (!(T3[2] < 0.35F)) {
               float ps = fS / T3[2];
               eyesOut[ne * 3] = cxS + T3[0] * ps;
               eyesOut[ne * 3 + 1] = horS - T3[1] * ps;
               eyesOut[ne * 3 + 2] = ps * s;
               ne++;
            }
         }
      }

      return ne;
   }

   static Voxel.Model boss(int kind, boolean golden) {
      String key = "boss" + kind + (golden ? "g" : "");
      Voxel.Model m = CACHE.get(key);
      if (m != null) {
         return m;
      }

      m = new Voxel.Model();
      if (kind >= 11) {
         Floors.model(m, kind);
      } else switch (kind) {
         case 0:
            zombie(m);
            break;
         case 1:
            spider(m);
            break;
         case 2:
            wolf(m);
            break;
         case 3:
            enderman(m);
            break;
         case 4:
            blaze(m);
            break;
         default:
            vampire(m);
      }

      if (golden) {
         crown(m);
      }

      RevealArt.Canvas c = m.pack();
      if (kind >= 11) {
         Floors.skin(c, m, kind);
      } else switch (kind) {
         case 0:
            zombieSkin(c, m);
            break;
         case 1:
            spiderSkin(c, m);
            break;
         case 2:
            wolfSkin(c, m);
            break;
         case 3:
            endermanSkin(c, m);
            break;
         case 4:
            blazeSkin(c, m);
            break;
         default:
            vampireSkin(c, m);
      }

      if (golden) {
         crownSkin(c, m);
      }

      m.tex = c.upload("vox_" + key);
      CACHE.put(key, m);
      return m;
   }

   static Voxel.Model pillar(int kind, int stone) {
      String key = "pillar" + kind;
      Voxel.Model m = CACHE.get(key);
      if (m != null) {
         return m;
      }

      m = new Voxel.Model();
      m.add("base", null, 0.0F, 0.0F, 0.0F, -6.0F, 0.0F, -6.0F, 12.0F, 4.0F, 12.0F);
      m.add("base2", null, 0.0F, 0.0F, 0.0F, -5.0F, 4.0F, -5.0F, 10.0F, 2.0F, 10.0F);
      m.add("shaft", null, 0.0F, 0.0F, 0.0F, -4.0F, 6.0F, -4.0F, 8.0F, 30.0F, 8.0F);
      m.add("ring", null, 0.0F, 0.0F, 0.0F, -5.0F, 20.0F, -5.0F, 10.0F, 2.0F, 10.0F);
      m.add("cap", null, 0.0F, 0.0F, 0.0F, -5.0F, 36.0F, -5.0F, 10.0F, 2.0F, 10.0F);
      m.add("cap2", null, 0.0F, 0.0F, 0.0F, -6.0F, 38.0F, -6.0F, 12.0F, 3.0F, 12.0F);
      m.add("bowl", null, 0.0F, 0.0F, 0.0F, -4.5F, 41.0F, -4.5F, 9.0F, 3.0F, 9.0F);
      m.add("coal", null, 0.0F, 0.0F, 0.0F, -3.5F, 43.2F, -3.5F, 7.0F, 1.0F, 7.0F, true);
      m.height = 44.0F;
      RevealArt.Canvas c = m.pack();

      for (String s : new String[]{"base", "base2", "shaft", "ring", "cap", "cap2"}) {
         Voxel.Part p = m.p(s);
         int col = s.equals("ring") ? RevealArt.shade(stone, 0.8F) : stone;
         skin(c, p, col, 0.28F, s.hashCode());
         if (s.equals("shaft")) {
            for (int f = 2; f < 6; f++) {
               int[] r = reg(p, f);

               for (int y = 0; y < r[3]; y += 5) {
                  c.rect(r[0], r[1] + y, r[0] + r[2], r[1] + y + 1, RevealArt.shade(stone, 0.55F));
                  int off = y / 5 % 2 == 0 ? 0 : 4;

                  for (int x = off; x < r[2]; x += 8) {
                     c.rect(r[0] + x, r[1] + y, r[0] + x + 1, r[1] + y + 5, RevealArt.shade(stone, 0.6F));
                  }
               }
            }

            int moss = kind == 3 ? -10868102 : (kind == 4 ? -12972538 : (kind == 2 ? -1511169 : (kind == 1 ? -2568000 : -13673942)));

            for (int f = 2; f < 6; f++) {
               int[] r = reg(p, f);

               for (int x = 0; x < r[2]; x++) {
                  int len = (int)(RevealArt.hash(x, f, 77 + kind) * 9.0F);
                  c.rect(r[0] + x, r[1], r[0] + x + 1, r[1] + len, RevealArt.mix(moss, -16777216, 0.15F));
                  if (RevealArt.hash(x, f, 99L) < 0.2F) {
                     c.rect(r[0] + x, r[1] + r[3] - 1 - (int)(RevealArt.hash(f, x, 5L) * 6.0F), r[0] + x + 1, r[1] + r[3], RevealArt.mix(moss, -16777216, 0.3F));
                  }
               }

               c.line(r[0] + 2, r[1] + 12, r[0] + 5, r[1] + 19, 1.0F, RevealArt.shade(stone, 0.45F));
            }
         }

         if (s.equals("ring")) {
            for (int f = 2; f < 6; f++) {
               int[] r = reg(p, f);

               for (int x = 1; x < r[2]; x += 3) {
                  c.rect(r[0] + x, r[1], r[0] + x + 1, r[1] + r[3], -1523616);
               }
            }
         }

         edges(c, p, 0.78F);
      }

      Voxel.Part bowl = m.p("bowl");
      skin(c, bowl, -13882834, 0.3F, 11L);
      bands(c, bowl, -11909554, 3, 1);
      edges(c, bowl, 0.7F);
      Voxel.Part coal = m.p("coal");
      skin(c, coal, -34280, 0.5F, 12L);
      specks(c, coal, -8080, 0.3F, 13L);
      specks(c, coal, -9823740, 0.2F, 14L);
      m.tex = c.upload("vox_" + key);
      CACHE.put(key, m);
      return m;
   }

   private static void zombie(Voxel.Model m) {
      m.add("legL", null, -2.0F, 12.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4.0F, 12.0F, 4.0F);
      m.add("legR", null, 2.0F, 12.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4.0F, 12.0F, 4.0F);
      m.add("body", null, 0.0F, 12.0F, 0.0F, -4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F);
      m.add("belt", "body", 0.0F, 0.0F, 0.0F, -4.3F, 0.0F, -2.3F, 8.6F, 2.0F, 4.6F);
      m.add("head", "body", 0.0F, 12.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8.0F, 8.0F, 8.0F);
      m.add("jaw", "head", 0.0F, 1.5F, -4.0F, -3.0F, -1.5F, -0.6F, 6.0F, 1.5F, 1.0F);
      m.add("eyeL", "head", 0.0F, 0.0F, 0.0F, -3.0F, 3.5F, -4.25F, 2.0F, 1.0F, 0.3F, true);
      m.add("eyeR", "head", 0.0F, 0.0F, 0.0F, 1.0F, 3.5F, -4.25F, 2.0F, 1.0F, 0.3F, true);
      m.add("armL", "body", -6.0F, 10.0F, 0.0F, -2.0F, -10.0F, -2.0F, 4.0F, 12.0F, 4.0F);
      m.add("armR", "body", 6.0F, 10.0F, 0.0F, -2.0F, -10.0F, -2.0F, 4.0F, 12.0F, 4.0F);
      m.add("padL", "armL", 0.0F, 0.0F, 0.0F, -3.0F, -0.5F, -3.0F, 6.0F, 3.0F, 6.0F);
      m.add("padR", "armR", 0.0F, 0.0F, 0.0F, -3.0F, -0.5F, -3.0F, 6.0F, 3.0F, 6.0F);
      m.add("spikeL", "padL", 0.0F, 2.5F, 0.0F, -0.5F, 0.0F, -0.5F, 1.0F, 3.0F, 1.0F);
      m.add("spikeR", "padR", 0.0F, 2.5F, 0.0F, -0.5F, 0.0F, -0.5F, 1.0F, 3.0F, 1.0F);
      m.add("grip", "armR", 0.0F, -9.0F, 0.0F, -0.5F, -0.5F, -3.0F, 1.0F, 1.0F, 5.0F);
      m.add("guard", "grip", 0.0F, 0.0F, -3.0F, -3.0F, -1.0F, -1.0F, 6.0F, 2.0F, 1.0F);
      m.add("blade", "grip", 0.0F, 0.0F, -4.0F, -1.0F, -0.5F, -15.0F, 2.0F, 1.0F, 15.0F);
      m.add("tip", "blade", 0.0F, 0.0F, -15.0F, -0.5F, -0.5F, -2.0F, 1.0F, 1.0F, 2.0F);
      m.eye("head", -2.0F, 4.0F, -4.4F);
      m.eye("head", 2.0F, 4.0F, -4.4F);
      m.height = 32.0F;
   }

   private static void zombieSkin(RevealArt.Canvas c, Voxel.Model m) {
      int sk = -11765190;
      int rot = -13413078;
      int pants = -14011568;
      int iron = -8485488;

      for (String s : new String[]{"legL", "legR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, pants, 0.25F, s.hashCode());

         for (int f = 2; f < 6; f++) {
            for (int x = 0; x < 4; x++) {
               int tear = 8 + (int)(RevealArt.hash(x, f, s.hashCode()) * 3.0F);
               fr(c, p, f, x, tear, 1.0F, 12 - tear, sk);
            }
         }

         fr(c, p, 1, 0.0F, 0.0F, 4.0F, 4.0F, RevealArt.shade(sk, 0.8F));
         specks(c, p, rot, 0.08F, 3L);
         edges(c, p, 0.8F);
      }

      Voxel.Part b = m.p("body");
      skin(c, b, iron, 0.22F, 5L);
      specks(c, b, -9749986, 0.12F, 6L);
      specks(c, b, -6643026, 0.06F, 7L);
      fr(c, b, 3, 3.5F, 0.0F, 1.0F, 10.0F, RevealArt.shade(iron, 0.7F));
      fr(c, b, 3, 1.0F, 3.0F, 2.0F, 1.0F, RevealArt.shade(iron, 0.65F));
      fr(c, b, 3, 5.0F, 3.0F, 2.0F, 1.0F, RevealArt.shade(iron, 0.65F));
      fr(c, b, 3, 1.0F, 6.0F, 6.0F, 1.0F, RevealArt.shade(iron, 0.7F));
      fr(c, b, 3, 2.0F, 1.0F, 1.0F, 1.0F, -8585314);
      fr(c, b, 3, 2.0F, 2.0F, 1.0F, 2.0F, -12660886);
      edges(c, b, 0.75F);
      Voxel.Part belt = m.p("belt");
      skin(c, belt, -14016480, 0.2F, 8L);
      fr(c, belt, 3, 3.0F, 0.0F, 3.0F, 2.0F, -5207494);
      fr(c, belt, 3, 4.0F, 0.5F, 1.0F, 1.0F, -14016480);
      Voxel.Part h = m.p("head");
      skin(c, h, sk, 0.3F, 9L);
      specks(c, h, rot, 0.15F, 10L);
      specks(c, h, -9528754, 0.06F, 11L);
      fr(c, h, 3, 1.0F, 3.0F, 2.0F, 2.0F, -15985654);
      fr(c, h, 3, 5.0F, 3.0F, 2.0F, 2.0F, -15985654);
      fr(c, h, 3, 3.0F, 5.0F, 2.0F, 1.0F, RevealArt.shade(sk, 0.6F));
      fr(c, h, 3, 2.0F, 6.0F, 4.0F, 2.0F, -15069686);

      for (int x = 2; x < 6; x += 2) {
         px(c, h, 3, x, 6, -2568288);
      }

      fr(c, h, 0, 1.0F, 1.0F, 3.0F, 2.0F, -3159888);
      fr(c, h, 2, 2.0F, 2.0F, 2.0F, 1.0F, -3159888);
      edges(c, h, 0.8F);
      Voxel.Part j = m.p("jaw");
      skin(c, j, RevealArt.shade(sk, 0.75F), 0.2F, 12L);

      for (int x = 0; x < 6; x += 2) {
         px(c, j, 3, x, 0, -2568288);
      }

      for (String s : new String[]{"eyeL", "eyeR"}) {
         skin(c, m.p(s), -54752, 0.15F, 13L);
      }

      for (String s : new String[]{"armL", "armR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, sk, 0.28F, s.hashCode());
         specks(c, p, rot, 0.14F, 14L);

         for (int f = 2; f < 6; f++) {
            for (int x = 0; x < 4; x++) {
               fr(c, p, f, x, 0.0F, 1.0F, 3 + (int)(RevealArt.hash(x, f, 15L) * 3.0F), pants);
            }
         }

         fr(c, p, 1, 0.0F, 0.0F, 4.0F, 4.0F, RevealArt.shade(sk, 0.7F));

         for (int f = 2; f < 6; f++) {
            fr(c, p, f, 0.0F, 10.0F, 4.0F, 1.0F, -15064044);
         }

         edges(c, p, 0.8F);
      }

      for (String s : new String[]{"padL", "padR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, -10854293, 0.25F, s.hashCode());
         bands(c, p, -12433326, 2, 1);
         specks(c, p, -9749986, 0.1F, 16L);
         edges(c, p, 0.7F);
      }

      for (String s : new String[]{"spikeL", "spikeR"}) {
         skin(c, m.p(s), -4669752, 0.2F, 17L);
      }

      skin(c, m.p("grip"), -11915754, 0.3F, 18L);
      Voxel.Part gd = m.p("guard");
      skin(c, gd, -2842592, 0.25F, 19L);
      fr(c, gd, 3, 2.5F, 0.0F, 1.0F, 2.0F, -53200);
      Voxel.Part bl = m.p("blade");
      skin(c, bl, -4668721, 0.12F, 20L);
      vbands(c, bl, -7563613, 15, 1, 2, 2);
      fr(c, bl, 0, 0.0F, 0.0F, 1.0F, 15.0F, -1511690);

      for (int y = 2; y < 14; y += 3) {
         fr(c, bl, 0, 1.0F, y, 1.0F, 1.0F, -8585314);
      }

      skin(c, m.p("tip"), -1511690, 0.1F, 21L);
   }

   private static void spider(Voxel.Model m) {
      m.add("abd", null, 0.0F, 8.0F, 2.0F, -6.5F, -5.0F, 0.0F, 13.0F, 10.0F, 15.0F);
      m.add("abd2", "abd", 0.0F, 0.0F, 0.0F, -4.5F, 4.5F, 2.0F, 9.0F, 2.0F, 10.0F);
      m.add("thorax", null, 0.0F, 7.0F, 2.0F, -4.5F, -3.5F, -8.0F, 9.0F, 7.0F, 8.0F);
      m.add("head", "thorax", 0.0F, 0.0F, -8.0F, -3.5F, -3.0F, -6.0F, 7.0F, 6.0F, 6.0F);
      m.add("fangL", "head", -1.8F, -2.5F, -5.5F, -0.8F, -4.0F, -0.8F, 1.6F, 4.0F, 1.6F);
      m.add("fangR", "head", 1.8F, -2.5F, -5.5F, -0.8F, -4.0F, -0.8F, 1.6F, 4.0F, 1.6F);
      float[][] eyes = new float[][]{
         {-2.6F, 0.6F, 1.2F},
         {1.4F, 0.6F, 1.2F},
         {-1.2F, 1.6F, 0.9F},
         {0.3F, 1.6F, 0.9F},
         {-3.1F, -0.9F, 0.8F},
         {2.3F, -0.9F, 0.8F},
         {-1.4F, -0.4F, 0.8F},
         {0.6F, -0.4F, 0.8F}
      };

      for (int i = 0; i < eyes.length; i++) {
         float[] e = eyes[i];
         m.add("eye" + i, "head", 0.0F, 0.0F, 0.0F, e[0], e[1], -6.25F, e[2], e[2], 0.3F, true);
         if (i < 4) {
            m.eye("head", e[0] + e[2] / 2.0F, e[1] + e[2] / 2.0F, -6.4F);
         }
      }

      for (int side = 0; side < 2; side++) {
         for (int i = 0; i < 4; i++) {
            String up = "up" + side + i;
            String lo = "lo" + side + i;
            float sx = side == 0 ? -1.0F : 1.0F;
            m.add(up, "thorax", sx * 4.0F, 0.0F, LEG_Z[i], side == 0 ? -11.0F : 0.0F, -1.2F, -1.2F, 11.0F, 2.4F, 2.4F);
            m.add(lo, up, sx * 11.0F, 0.0F, 0.0F, side == 0 ? -14.0F : 0.0F, -1.0F, -1.0F, 14.0F, 2.0F, 2.0F);
            m.add("ft" + side + i, lo, sx * 14.0F, 0.0F, 0.0F, side == 0 ? -2.5F : 0.0F, -0.8F, -0.8F, 2.5F, 1.6F, 1.6F);
         }
      }

      m.height = 20.0F;
   }

   private static void spiderSkin(RevealArt.Canvas c, Voxel.Model m) {
      int dark = -13753829;
      int hair = -10863062;
      int orange = -4692962;
      Voxel.Part a = m.p("abd");
      skin(c, a, dark, 0.45F, 1L);
      specks(c, a, hair, 0.25F, 2L);

      for (int f : new int[]{0, 5, 2, 4}) {
         int[] r = reg(a, f);

         for (int y = 2; y < r[3]; y += 4) {
            c.rect(r[0], r[1] + y, r[0] + r[2], r[1] + y + 1, RevealArt.mix(orange, dark, 0.35F));
         }
      }

      fr(c, a, 0, 5.0F, 3.0F, 3.0F, 1.0F, -4055522);
      fr(c, a, 0, 5.5F, 4.0F, 2.0F, 2.0F, -2086358);
      fr(c, a, 0, 5.0F, 6.0F, 3.0F, 1.0F, -4055522);
      fr(c, a, 0, 4.0F, 9.0F, 5.0F, 4.0F, -2568000);
      fr(c, a, 0, 5.0F, 10.0F, 1.0F, 1.0F, -15594486);
      fr(c, a, 0, 7.0F, 10.0F, 1.0F, 1.0F, -15594486);
      fr(c, a, 5, 4.0F, 2.0F, 5.0F, 5.0F, RevealArt.mix(-4055522, dark, 0.3F));
      edges(c, a, 0.7F);
      Voxel.Part a2 = m.p("abd2");
      skin(c, a2, RevealArt.shade(dark, 1.15F), 0.5F, 3L);
      specks(c, a2, orange, 0.12F, 4L);
      Voxel.Part th = m.p("thorax");
      skin(c, th, RevealArt.shade(dark, 0.9F), 0.4F, 5L);
      specks(c, th, hair, 0.2F, 6L);
      fr(c, th, 0, 3.5F, 1.0F, 2.0F, 6.0F, RevealArt.mix(orange, dark, 0.5F));
      edges(c, th, 0.7F);
      Voxel.Part h = m.p("head");
      skin(c, h, -14411243, 0.35F, 7L);
      specks(c, h, hair, 0.15F, 8L);
      fr(c, h, 3, 1.0F, 4.0F, 5.0F, 2.0F, -15594486);
      edges(c, h, 0.75F);

      for (String s : new String[]{"fangL", "fangR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, -15068656, 0.3F, 9L);

         for (int f = 2; f < 6; f++) {
            fr(c, p, f, 0.0F, 2.5F, 2.0F, 2.0F, -4675440);
         }
      }

      for (int i = 0; i < 8; i++) {
         skin(c, m.p("eye" + i), i < 2 ? -57312 : -2090984, 0.2F, 10 + i);
      }

      for (int side = 0; side < 2; side++) {
         for (int i = 0; i < 4; i++) {
            Voxel.Part up = m.p("up" + side + i);
            Voxel.Part lo = m.p("lo" + side + i);
            Voxel.Part ft = m.p("ft" + side + i);
            skin(c, up, dark, 0.4F, 20 + i);
            specks(c, up, hair, 0.3F, 30 + i);
            vbands(c, up, RevealArt.mix(orange, dark, 0.3F), 5, 1, 2, 5);
            vbands(c, up, RevealArt.mix(orange, dark, 0.3F), 5, 1, 0, 1);
            skin(c, lo, dark, 0.4F, 40 + i);
            specks(c, lo, hair, 0.3F, 50 + i);
            vbands(c, lo, RevealArt.mix(orange, dark, 0.3F), 5, 1, 0, 5);
            skin(c, ft, -15594486, 0.3F, 60 + i);
            edges(c, up, 0.7F);
            edges(c, lo, 0.7F);
         }
      }
   }

   private static void wolf(Voxel.Model m) {
      m.add("body", null, 0.0F, 9.0F, 2.0F, -4.0F, -3.5F, -1.0F, 8.0F, 7.0F, 12.0F);
      m.add("mane", null, 0.0F, 9.5F, 0.0F, -5.5F, -4.5F, -7.0F, 11.0F, 10.0F, 7.0F);
      m.add("head", "mane", 0.0F, 2.5F, -7.0F, -4.0F, -3.5F, -6.0F, 8.0F, 7.0F, 6.0F);
      m.add("snout", "head", 0.0F, -1.5F, -6.0F, -2.0F, -1.5F, -4.5F, 4.0F, 3.0F, 4.5F);
      m.add("jaw", "head", 0.0F, -3.0F, -5.5F, -2.0F, -1.5F, -4.5F, 4.0F, 1.5F, 4.5F);
      m.add("earL", "head", -2.5F, 3.5F, -1.5F, -1.2F, 0.0F, -0.6F, 2.4F, 3.0F, 1.2F);
      m.add("earR", "head", 2.5F, 3.5F, -1.5F, -1.2F, 0.0F, -0.6F, 2.4F, 3.0F, 1.2F);
      m.add("eyeL", "head", 0.0F, 0.0F, 0.0F, -3.0F, 0.8F, -6.25F, 1.8F, 1.0F, 0.3F, true);
      m.add("eyeR", "head", 0.0F, 0.0F, 0.0F, 1.2F, 0.8F, -6.25F, 1.8F, 1.0F, 0.3F, true);
      m.add("legFL", null, -2.5F, 6.0F, -4.0F, -1.5F, -6.0F, -1.5F, 3.0F, 6.0F, 3.0F);
      m.add("legFR", null, 2.5F, 6.0F, -4.0F, -1.5F, -6.0F, -1.5F, 3.0F, 6.0F, 3.0F);
      m.add("legBL", null, -2.5F, 6.0F, 9.0F, -1.5F, -6.0F, -1.5F, 3.0F, 6.0F, 3.0F);
      m.add("legBR", null, 2.5F, 6.0F, 9.0F, -1.5F, -6.0F, -1.5F, 3.0F, 6.0F, 3.0F);
      m.add("tail", "body", 0.0F, 2.5F, 11.0F, -1.2F, -1.2F, 0.0F, 2.4F, 2.4F, 9.0F);
      m.eye("head", -2.1F, 1.3F, -6.4F);
      m.eye("head", 2.1F, 1.3F, -6.4F);
      m.height = 17.0F;
   }

   private static void wolfSkin(RevealArt.Canvas c, Voxel.Model m) {
      int fur = -2499357;
      int back = -5722438;
      int dark = -9801604;

      for (String s : new String[]{"body", "mane", "head", "tail", "earL", "earR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, fur, 0.18F, s.hashCode());
         specks(c, p, back, 0.18F, s.hashCode() + 1);
         if (!s.startsWith("ear")) {
            int[] r = reg(p, 0);
            c.rect(r[0], r[1], r[0] + r[2], r[1] + r[3], back);
            c.noise(r[0], r[1], r[0] + r[2], r[1] + r[3], 0.25F, 3L);
         }

         edges(c, p, 0.82F);
      }

      Voxel.Part mane = m.p("mane");

      for (int f = 2; f < 6; f++) {
         int[] r = reg(mane, f);

         for (int x = 0; x < r[2]; x++) {
            c.rect(r[0] + x, r[1] + r[3] - 1 - (int)(RevealArt.hash(x, f, 4L) * 3.0F), r[0] + x + 1, r[1] + r[3], RevealArt.shade(fur, 0.85F));
         }
      }

      Voxel.Part h = m.p("head");
      fr(c, h, 3, 0.0F, 0.0F, 8.0F, 1.5F, back);
      fr(c, h, 3, 1.0F, 1.5F, 2.0F, 1.0F, -12965334);
      fr(c, h, 3, 5.0F, 1.5F, 2.0F, 1.0F, -12965334);
      fr(c, h, 3, 0.0F, 4.0F, 1.0F, 3.0F, RevealArt.shade(fur, 0.8F));
      fr(c, h, 3, 7.0F, 4.0F, 1.0F, 3.0F, RevealArt.shade(fur, 0.8F));
      Voxel.Part sn = m.p("snout");
      skin(c, sn, -3617580, 0.15F, 5L);
      fr(c, sn, 3, 1.0F, 0.0F, 2.0F, 1.2F, -15066594);
      fr(c, sn, 0, 1.2F, 3.5F, 1.6F, 1.0F, -15066594);
      fr(c, sn, 3, 0.0F, 2.0F, 4.0F, 1.0F, -8775142);

      for (int x = 0; x < 4; x++) {
         px(c, sn, 3, x, 2, x % 2 == 0 ? -723724 : -8775142);
      }

      for (int f : new int[]{2, 4}) {
         fr(c, sn, f, 0.0F, 2.0F, 5.0F, 1.0F, -723724);
      }

      Voxel.Part j = m.p("jaw");
      skin(c, j, -4670266, 0.15F, 6L);
      fr(c, j, 0, 0.5F, 0.0F, 3.0F, 4.5F, -7725538);

      for (int y = 0; y < 5; y += 2) {
         px(c, j, 0, 0, y, -723724);
         px(c, j, 0, 3, y, -723724);
      }

      for (String s : new String[]{"earL", "earR"}) {
         fr(c, m.p(s), 3, 0.6F, 0.8F, 1.2F, 2.0F, -7710118);
      }

      for (String s : new String[]{"eyeL", "eyeR"}) {
         skin(c, m.p(s), -54742, 0.15F, 7L);
      }

      for (String s : new String[]{"legFL", "legFR", "legBL", "legBR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, fur, 0.18F, s.hashCode());

         for (int f = 2; f < 6; f++) {
            fr(c, p, f, 0.0F, 5.0F, 3.0F, 1.0F, dark);
         }

         fr(c, p, 1, 0.0F, 0.0F, 3.0F, 3.0F, -14013904);
         edges(c, p, 0.8F);
      }

      Voxel.Part b = m.p("body");

      for (int f : new int[]{2, 4}) {
         for (int x = 1; x < 12; x += 3) {
            fr(c, b, f, x, 1.0F, 1.0F, 3.0F, -7720912);
         }
      }
   }

   private static void enderman(Voxel.Model m) {
      m.add("legL", null, -2.0F, 28.0F, 0.0F, -1.0F, -28.0F, -1.0F, 2.0F, 28.0F, 2.0F);
      m.add("legR", null, 2.0F, 28.0F, 0.0F, -1.0F, -28.0F, -1.0F, 2.0F, 28.0F, 2.0F);
      m.add("body", null, 0.0F, 28.0F, 0.0F, -4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F);
      m.add("head", "body", 0.0F, 12.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8.0F, 8.0F, 8.0F);
      m.add("jaw", "head", 0.0F, 0.0F, 0.0F, -4.0F, -1.5F, -4.0F, 8.0F, 2.0F, 8.0F);
      m.add("eyeL", "head", 0.0F, 0.0F, 0.0F, -3.6F, 3.0F, -4.25F, 3.0F, 1.0F, 0.3F, true);
      m.add("eyeR", "head", 0.0F, 0.0F, 0.0F, 0.6F, 3.0F, -4.25F, 3.0F, 1.0F, 0.3F, true);
      m.add("armL", "body", -5.0F, 11.0F, 0.0F, -1.0F, -27.0F, -1.0F, 2.0F, 28.0F, 2.0F);
      m.add("armR", "body", 5.0F, 11.0F, 0.0F, -1.0F, -27.0F, -1.0F, 2.0F, 28.0F, 2.0F);
      m.add("halo", "head", 0.0F, 11.0F, 0.0F, -5.0F, 0.0F, -5.0F, 10.0F, 1.0F, 10.0F, true);
      m.add("beacon", null, 11.0F, 24.0F, -4.0F, -3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F, true);
      m.add("core", "beacon", 0.0F, 0.0F, 0.0F, -1.5F, -1.5F, -3.4F, 3.0F, 3.0F, 0.3F, true);
      m.eye("head", -2.1F, 3.5F, -4.4F);
      m.eye("head", 2.1F, 3.5F, -4.4F);
      m.height = 48.0F;
   }

   private static void endermanSkin(RevealArt.Canvas c, Voxel.Model m) {
      int black = -15396840;
      int purple = -12902574;

      for (String s : new String[]{"legL", "legR", "body", "head", "jaw", "armL", "armR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, black, 0.3F, s.hashCode());
         specks(c, p, purple, 0.12F, s.hashCode() + 1);
         specks(c, p, -10604922, 0.03F, s.hashCode() + 2);
         edges(c, p, 0.8F);
      }

      Voxel.Part b = m.p("body");

      for (int y = 2; y < 11; y += 2) {
         fr(c, b, 3, 1.0F, y, 6.0F, 1.0F, -14017992);
      }

      fr(c, b, 3, 3.0F, 1.0F, 2.0F, 10.0F, -16120308);

      for (String s : new String[]{"eyeL", "eyeR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, -2065409, 0.1F, 3L);
         fr(c, p, 3, 1.0F, 0.0F, 1.0F, 1.0F, -1);
      }

      Voxel.Part halo = m.p("halo");
      skin(c, halo, 0, 0.0F, 4L);
      int[] r = reg(halo, 0);
      c.rect(r[0], r[1], r[0] + r[2], r[1] + 1, -2065409);
      c.rect(r[0], r[1] + r[3] - 1, r[0] + r[2], r[1] + r[3], -2065409);
      c.rect(r[0], r[1], r[0] + 1, r[1] + r[3], -2065409);
      c.rect(r[0] + r[2] - 1, r[1], r[0] + r[2], r[1] + r[3], -2065409);

      for (int f = 2; f < 6; f++) {
         fr(c, halo, f, 0.0F, 0.0F, 10.0F, 1.0F, -3642369);
      }

      Voxel.Part bc = m.p("beacon");
      skin(c, bc, -4197121, 0.12F, 5L);

      for (int f = 0; f < 6; f++) {
         int[] q = reg(bc, f);
         c.rect(q[0] + 1, q[1] + 1, q[0] + q[2] - 1, q[1] + q[3] - 1, -8398612);
      }

      for (int f = 2; f < 6; f++) {
         fr(c, bc, f, 0.0F, 5.0F, 6.0F, 1.0F, -14673872);
      }

      skin(c, m.p("core"), -1, 0.05F, 6L);
   }

   private static void blaze(Voxel.Model m) {
      m.add("head", null, 0.0F, 26.0F, 0.0F, -4.0F, -4.0F, -4.0F, 8.0F, 8.0F, 8.0F);
      m.add("hornL", "head", -3.0F, 4.0F, -1.0F, -0.8F, 0.0F, -0.8F, 1.6F, 4.0F, 1.6F);
      m.add("hornR", "head", 3.0F, 4.0F, -1.0F, -0.8F, 0.0F, -0.8F, 1.6F, 4.0F, 1.6F);
      m.add("eyeL", "head", 0.0F, 0.0F, 0.0F, -3.0F, 0.0F, -4.25F, 2.0F, 1.0F, 0.3F, true);
      m.add("eyeR", "head", 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, -4.25F, 2.0F, 1.0F, 0.3F, true);

      for (int ring = 0; ring < 3; ring++) {
         m.add("ring" + ring, null, 0.0F, 20.0F - ring * 6.5F, 0.0F, -0.1F, -0.1F, -0.1F, 0.2F, 0.2F, 0.2F);
         int n = 4;
         float r = 7.0F - ring * 1.5F;

         for (int i = 0; i < n; i++) {
            double an = i * Math.PI * 2.0 / n + ring * 0.6;
            m.add("rod" + ring + i, "ring" + ring, (float)Math.cos(an) * r, 0.0F, (float)Math.sin(an) * r, -1.0F, -4.0F, -1.0F, 2.0F, 8.0F, 2.0F);
         }
      }

      m.add("core", null, 0.0F, 13.0F, 0.0F, -1.5F, -9.0F, -1.5F, 3.0F, 18.0F, 3.0F, true);
      m.eye("head", -2.0F, 0.5F, -4.4F);
      m.eye("head", 2.0F, 0.5F, -4.4F);
      m.height = 32.0F;
   }

   private static void blazeSkin(RevealArt.Canvas c, Voxel.Model m) {
      Voxel.Part h = m.p("head");
      skin(c, h, -1527776, 0.25F, 1L);
      specks(c, h, -3118576, 0.25F, 2L);
      specks(c, h, -8080, 0.12F, 3L);
      fr(c, h, 3, 0.0F, 2.0F, 8.0F, 1.0F, -5223928);
      fr(c, h, 3, 1.0F, 3.0F, 2.0F, 2.0F, -12969468);
      fr(c, h, 3, 5.0F, 3.0F, 2.0F, 2.0F, -12969468);
      fr(c, h, 3, 2.0F, 6.0F, 4.0F, 1.0F, -12969468);
      px(c, h, 3, 1, 7, -12969468);
      px(c, h, 3, 6, 7, -12969468);
      edges(c, h, 0.75F);

      for (String s : new String[]{"hornL", "hornR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, -15068140, 0.2F, 4L);

         for (int f = 2; f < 6; f++) {
            fr(c, p, f, 0.0F, 0.0F, 2.0F, 1.0F, -50672);
         }
      }

      for (String s : new String[]{"eyeL", "eyeR"}) {
         skin(c, m.p(s), -2896, 0.1F, 5L);
      }

      for (int ring = 0; ring < 3; ring++) {
         skin(c, m.p("ring" + ring), 0, 0.0F, 6L);

         for (int i = 0; i < 4; i++) {
            Voxel.Part p = m.p("rod" + ring + i);
            skin(c, p, -999376, 0.2F, 7 + i);
            bands(c, p, -3117032, 3, 1);
            fr(c, p, 0, 0.0F, 0.0F, 2.0F, 2.0F, -3936);
            edges(c, p, 0.8F);
         }
      }

      Voxel.Part core = m.p("core");
      skin(c, core, -24528, 0.4F, 9L);
      specks(c, core, -3936, 0.3F, 10L);
   }

   private static void vampire(Voxel.Model m) {
      m.add("legL", null, -2.0F, 12.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4.0F, 12.0F, 4.0F);
      m.add("legR", null, 2.0F, 12.0F, 0.0F, -2.0F, -12.0F, -2.0F, 4.0F, 12.0F, 4.0F);
      m.add("body", null, 0.0F, 12.0F, 0.0F, -4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F);
      m.add("head", "body", 0.0F, 12.0F, 0.0F, -4.0F, 0.0F, -4.0F, 8.0F, 8.0F, 8.0F);
      m.add("eyeL", "head", 0.0F, 0.0F, 0.0F, -3.0F, 3.5F, -4.25F, 2.0F, 1.0F, 0.3F, true);
      m.add("eyeR", "head", 0.0F, 0.0F, 0.0F, 1.0F, 3.5F, -4.25F, 2.0F, 1.0F, 0.3F, true);
      m.add("collar", "body", 0.0F, 10.0F, 2.0F, -5.5F, 0.0F, 0.0F, 11.0F, 7.0F, 1.2F);
      m.add("cape", "body", 0.0F, 11.5F, 2.2F, -6.0F, -22.0F, 0.0F, 12.0F, 22.0F, 1.0F);
      m.add("armL", "body", -6.0F, 10.0F, 0.0F, -2.0F, -10.0F, -2.0F, 4.0F, 12.0F, 4.0F);
      m.add("armR", "body", 6.0F, 10.0F, 0.0F, -2.0F, -10.0F, -2.0F, 4.0F, 12.0F, 4.0F);
      m.add("clawL", "armL", 0.0F, -10.0F, 0.0F, -2.0F, -2.5F, -1.5F, 4.0F, 2.5F, 3.0F);
      m.add("clawR", "armR", 0.0F, -10.0F, 0.0F, -2.0F, -2.5F, -1.5F, 4.0F, 2.5F, 3.0F);
      m.add("orb", null, -10.0F, 20.0F, -5.0F, -2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F, true);
      m.eye("head", -2.0F, 4.0F, -4.4F);
      m.eye("head", 2.0F, 4.0F, -4.4F);
      m.height = 32.0F;
   }

   private static void vampireSkin(RevealArt.Canvas c, Voxel.Model m) {
      int pale = -2502709;
      int suit = -15068136;
      int red = -7729374;
      int hair = -15462380;
      Voxel.Part h = m.p("head");
      skin(c, h, pale, 0.12F, 1L);
      int[] r = reg(h, 0);
      c.rect(r[0], r[1], r[0] + r[2], r[1] + r[3], hair);
      c.noise(r[0], r[1], r[0] + r[2], r[1] + r[3], 0.3F, 2L);
      fr(c, h, 3, 0.0F, 0.0F, 8.0F, 1.5F, hair);
      fr(c, h, 3, 3.0F, 1.5F, 2.0F, 1.0F, hair);

      for (int f : new int[]{2, 4, 5}) {
         fr(c, h, f, 0.0F, 0.0F, 8.0F, f == 5 ? 6.0F : 3.0F, hair);
      }

      fr(c, h, 3, 1.0F, 3.0F, 2.0F, 2.0F, -12969952);
      fr(c, h, 3, 5.0F, 3.0F, 2.0F, 2.0F, -12969952);
      fr(c, h, 3, 3.5F, 4.5F, 1.0F, 1.0F, RevealArt.shade(pale, 0.8F));
      fr(c, h, 3, 2.0F, 6.0F, 4.0F, 1.0F, -10876396);
      px(c, h, 3, 2, 7, -1);
      px(c, h, 3, 5, 7, -1);
      edges(c, h, 0.85F);

      for (String s : new String[]{"eyeL", "eyeR"}) {
         skin(c, m.p(s), -57280, 0.12F, 3L);
      }

      Voxel.Part b = m.p("body");
      skin(c, b, suit, 0.2F, 4L);
      fr(c, b, 3, 1.0F, 0.0F, 6.0F, 9.0F, red);
      fr(c, b, 3, 3.0F, 0.0F, 2.0F, 12.0F, -1513240);
      fr(c, b, 3, 3.5F, 0.0F, 1.0F, 3.0F, -7729374);

      for (int y = 4; y < 10; y += 2) {
         px(c, b, 3, 2, y, -2842592);
      }

      fr(c, b, 3, 0.0F, 9.0F, 8.0F, 1.0F, -14016480);
      edges(c, b, 0.75F);

      for (String s : new String[]{"legL", "legR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, suit, 0.2F, s.hashCode());

         for (int f = 2; f < 6; f++) {
            fr(c, p, f, 0.0F, 10.0F, 4.0F, 2.0F, -16119800);
         }

         edges(c, p, 0.8F);
      }

      for (String s : new String[]{"armL", "armR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, suit, 0.2F, s.hashCode());

         for (int f = 2; f < 6; f++) {
            fr(c, p, f, 0.0F, 7.0F, 4.0F, 1.0F, red);
            fr(c, p, f, 0.0F, 8.0F, 4.0F, 4.0F, pale);
         }

         edges(c, p, 0.8F);
      }

      for (String s : new String[]{"clawL", "clawR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, pale, 0.15F, 5L);

         for (int f = 2; f < 6; f++) {
            for (int x = 0; x < 4; x += 2) {
               fr(c, p, f, x, 1.0F, 1.0F, 1.5F, -14022126);
            }
         }
      }

      Voxel.Part co = m.p("collar");
      skin(c, co, suit, 0.2F, 6L);
      fr(c, co, 3, 0.5F, 0.5F, 10.0F, 6.0F, red);
      Voxel.Part ca = m.p("cape");
      skin(c, ca, -15594994, 0.25F, 7L);
      int[] q = reg(ca, 3);
      c.rect(q[0], q[1], q[0] + q[2], q[1] + q[3], red);
      c.noise(q[0], q[1], q[0] + q[2], q[1] + q[3], 0.3F, 8L);

      for (int x = 0; x < 12; x++) {
         int len = 1 + (int)(RevealArt.hash(x, 0, 9L) * 3.0F);

         for (int f : new int[]{3, 5, 2, 4}) {
            int[] z = reg(ca, f);
            if (x < z[2]) {
               for (int y = z[3] - len; y < z[3]; y++) {
                  c.px[(z[1] + y) * c.w + z[0] + x] = 0;
               }
            }
         }
      }

      for (int x = 1; x < 12; x += 3) {
         fr(c, ca, 5, x, 0.0F, 1.0F, 18.0F, -16120312);
      }

      Voxel.Part orb = m.p("orb");
      skin(c, orb, -53168, 0.3F, 10L);
      specks(c, orb, -16184, 0.2F, 11L);
   }

   private static void crown(Voxel.Model m) {
      Voxel.Part h = m.p("head");
      if (h != null) {
         String hn = "head";
         float top = h.y0 + h.h;
         m.add("crown", hn, 0.0F, 0.0F, 0.0F, h.x0 - 0.4F, top, h.z0 - 0.4F, h.w + 0.8F, 2.5F, h.d + 0.8F);
         float[][] sp = new float[][]{
            {h.x0 - 0.4F, h.z0 - 0.4F},
            {h.x0 + h.w - 0.6F, h.z0 - 0.4F},
            {h.x0 + h.w / 2.0F - 0.5F, h.z0 - 0.4F},
            {h.x0 - 0.4F, h.z0 + h.d - 0.6F},
            {h.x0 + h.w - 0.6F, h.z0 + h.d - 0.6F}
         };

         for (int i = 0; i < sp.length; i++) {
            m.add("cs" + i, "crown", 0.0F, 0.0F, 0.0F, sp[i][0], top + 2.5F, sp[i][1], 1.0F, i == 2 ? 3.0F : 2.0F, 1.0F);
         }

         m.add("gem", "crown", 0.0F, 0.0F, 0.0F, h.x0 + h.w / 2.0F - 0.8F, top + 0.5F, h.z0 - 0.7F, 1.6F, 1.6F, 0.3F, true);
      }
   }

   private static void crownSkin(RevealArt.Canvas c, Voxel.Model m) {
      Voxel.Part cr = m.p("crown");
      if (cr != null) {
         skin(c, cr, -14288, 0.2F, 1L);
         bands(c, cr, -5211632, 3, 1);
         int[] r = reg(cr, 0);
         c.rect(r[0] + 1, r[1] + 1, r[0] + r[2] - 1, r[1] + r[3] - 1, -9814008);

         for (int f = 2; f < 6; f++) {
            for (int x = 1; x < reg(cr, f)[2]; x += 3) {
               px(c, cr, f, x, 1, x % 2 == 0 ? -13590273 : -53184);
            }
         }

         edges(c, cr, 0.8F);

         for (int i = 0; i < 5; i++) {
            Voxel.Part p = m.p("cs" + i);
            skin(c, p, -8080, 0.15F, 2 + i);
            fr(c, p, 0, 0.0F, 0.0F, 1.0F, 1.0F, -1);
         }

         skin(c, m.p("gem"), -54720, 0.15F, 9L);
      }
   }

   static Voxel.Model chest(boolean gold) {
      String key = "chest" + (gold ? "g" : "");
      Voxel.Model m = CACHE.get(key);
      if (m != null) {
         return m;
      }

      m = new Voxel.Model();
      m.add("base", null, 0.0F, 0.0F, 0.0F, -7.0F, 0.0F, -5.0F, 14.0F, 6.0F, 10.0F);
      m.add("inner", null, 0.0F, 0.0F, 0.0F, -6.4F, 5.6F, -4.4F, 12.8F, 0.5F, 8.8F, true);

      for (int i = 0; i < 4; i++) {
         m.add("post" + i, null, 0.0F, 0.0F, 0.0F, (i & 1) == 0 ? -7.35F : 6.15F, 0.0F, (i & 2) == 0 ? -5.35F : 4.15F, 1.2F, 6.0F, 1.2F, true);
      }

      m.add("foot", null, 0.0F, 0.0F, 0.0F, -7.4F, -0.4F, -5.4F, 14.8F, 0.8F, 10.8F);
      m.add("strapL", null, 0.0F, 0.0F, 0.0F, -5.0F, 0.0F, -5.3F, 1.6F, 6.0F, 0.4F);
      m.add("strapR", null, 0.0F, 0.0F, 0.0F, 3.4F, 0.0F, -5.3F, 1.6F, 6.0F, 0.4F);
      m.add("lid", null, 0.0F, 6.0F, 5.0F, -7.2F, 0.0F, -10.2F, 14.4F, 3.4F, 10.4F);
      m.add("lidBand", "lid", 0.0F, 0.0F, 0.0F, -7.45F, -0.05F, -10.45F, 14.9F, 0.9F, 10.9F, true);
      m.add("lidTop", "lid", 0.0F, 0.0F, 0.0F, -7.45F, 3.1F, -10.45F, 14.9F, 0.6F, 10.9F, true);
      m.add("lstrapL", "lid", 0.0F, 0.0F, 0.0F, -5.0F, 0.8F, -10.55F, 1.6F, 2.4F, 0.4F);
      m.add("lstrapR", "lid", 0.0F, 0.0F, 0.0F, 3.4F, 0.8F, -10.55F, 1.6F, 2.4F, 0.4F);
      m.add("lock", "lid", 0.0F, 0.0F, 0.0F, -1.2F, -1.8F, -10.9F, 2.4F, 2.8F, 0.8F);
      m.add("gemL", "lid", 0.0F, 0.0F, 0.0F, -0.5F, 1.6F, -10.7F, 1.0F, 1.0F, 0.3F, true);
      m.height = 9.4F;
      RevealArt.Canvas c = m.pack();
      int wood = gold ? -2844124 : -9748705;
      int metal = gold ? -7709164 : -6381394;

      for (String s : new String[]{"base", "lid"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, wood, 0.22F, s.hashCode());

         for (int f = 0; f < 6; f++) {
            int[] r = reg(p, f);

            for (int y = 0; y < r[3]; y++) {
               for (int x = 0; x < r[2]; x++) {
                  float gr = RevealArt.hash(x / 3, y, 5 + f);
                  if (gr < 0.18F) {
                     c.blend(r[0] + x, r[1] + y, 1073741824);
                  }
               }
            }

            int step = f < 2 ? 3 : 2;

            for (int y = step; y < r[3]; y += step + 1) {
               c.rect(r[0], r[1] + y, r[0] + r[2], r[1] + y + 1, RevealArt.shade(wood, 0.6F));
            }

            for (int y = 1; y < r[3]; y += step + 1) {
               c.blend(r[0] + 1, r[1] + y, -3618608);
               c.blend(r[0] + r[2] - 2, r[1] + y, -3618608);
            }
         }

         edges(c, p, 0.7F);
      }

      Voxel.Part inner = m.p("inner");
      skin(c, inner, -2880, 0.15F, 7L);
      specks(c, inner, -1, 0.25F, 8L);

      for (String s : new String[]{"post0", "post1", "post2", "post3", "lidBand", "lidTop"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, -986896, 0.12F, s.hashCode());
         bands(c, p, -4671304, 3, 1);
         edges(c, p, 0.75F);
      }

      Voxel.Part ft = m.p("foot");
      skin(c, ft, RevealArt.shade(wood, 0.5F), 0.2F, 9L);

      for (String s : new String[]{"strapL", "strapR", "lstrapL", "lstrapR"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, metal, 0.15F, s.hashCode());

         for (int f = 2; f < 6; f++) {
            int[] r = reg(p, f);

            for (int y = 1; y < r[3]; y += 2) {
               c.blend(r[0] + r[2] / 2, r[1] + y, RevealArt.shade(metal, 1.5F));
            }
         }
      }

      Voxel.Part lk = m.p("lock");
      skin(c, lk, gold ? -3408 : -3618604, 0.15F, 10L);
      fr(c, lk, 3, 1.0F, 1.0F, 1.0F, 2.0F, -15461356);
      edges(c, lk, 0.7F);
      skin(c, m.p("gemL"), -1, 0.1F, 11L);
      m.tex = c.upload("vox_" + key);
      CACHE.put(key, m);
      return m;
   }

   static Voxel.Model altar(int kind, int stone) {
      String key = "altar" + kind;
      Voxel.Model m = CACHE.get(key);
      if (m != null) {
         return m;
      }

      m = new Voxel.Model();
      m.add("step1", null, 0.0F, 0.0F, 0.0F, -17.6F, 0.0F, -17.6F, 35.2F, 8.8F, 35.2F);
      m.add("trim1", null, 0.0F, 0.0F, 0.0F, -18.0F, 7.8F, -18.0F, 36.0F, 1.4F, 36.0F);
      m.add("step2", null, 0.0F, 0.0F, 0.0F, -11.2F, 8.8F, -11.2F, 22.4F, 6.4F, 22.4F);
      m.add("trim2", null, 0.0F, 0.0F, 0.0F, -11.6F, 14.4F, -11.6F, 23.2F, 1.0F, 23.2F);

      for (int i = 0; i < 4; i++) {
         m.add("rune" + i, null, 0.0F, 0.0F, 0.0F, -8.0F + i * 4.6F, 10.0F, -11.55F, 1.6F, 3.8F, 0.4F, true);
      }

      for (int i = 0; i < 4; i++) {
         m.add("srune" + i, null, 0.0F, 0.0F, 0.0F, -13.0F + i * 8.2F, 2.5F, -17.95F, 2.4F, 3.6F, 0.4F, true);
      }

      float[][] cp = new float[][]{{-15.0F, -15.0F}, {13.4F, -15.0F}, {-15.0F, 13.4F}, {13.4F, 13.4F}};

      for (int i = 0; i < 4; i++) {
         m.add("cand" + i, null, 0.0F, 0.0F, 0.0F, cp[i][0], 8.8F, cp[i][1], 1.6F, 3.5F + i % 2 * 1.5F, 1.6F);
         m.add("wick" + i, null, 0.0F, 0.0F, 0.0F, cp[i][0] + 0.6F, 12.3F + i % 2 * 1.5F, cp[i][1] + 0.6F, 0.4F, 0.8F, 0.4F, true);
      }

      m.height = 15.4F;
      RevealArt.Canvas c = m.pack();

      for (String s : new String[]{"step1", "step2"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, stone, 0.25F, s.hashCode() + kind);

         for (int f = 2; f < 6; f++) {
            int[] r = reg(p, f);

            for (int y = 0; y < r[3]; y += 4) {
               c.rect(r[0], r[1] + y, r[0] + r[2], r[1] + y + 1, RevealArt.shade(stone, 0.6F));

               for (int x = y / 4 % 2 * 4; x < r[2]; x += 8) {
                  c.rect(r[0] + x, r[1] + y, r[0] + x + 1, r[1] + y + 4, RevealArt.shade(stone, 0.65F));
               }
            }
         }

         int[] r = reg(p, 0);
         float cx = r[0] + r[2] / 2.0F;
         float cy = r[1] + r[3] / 2.0F;

         for (int y = 0; y < r[3]; y++) {
            for (int x = 0; x < r[2]; x++) {
               float d = (float)Math.hypot(x + 0.5F - r[2] / 2.0F, y + 0.5F - r[3] / 2.0F);
               if (Math.abs(d - r[2] * 0.36F) < 0.7F) {
                  c.blend(r[0] + x, r[1] + y, RevealArt.shade(stone, 0.55F));
               }
            }
         }

         c.rect(r[0] + 1, r[1] + 1, r[0] + r[2] - 1, r[1] + 2, RevealArt.shade(stone, 1.25F));
         c.line(cx - 4.0F, cy - 6.0F, cx + 2.0F, cy + 3.0F, 1.0F, RevealArt.shade(stone, 0.5F));
         edges(c, p, 0.72F);
      }

      for (String s : new String[]{"trim1", "trim2"}) {
         Voxel.Part p = m.p(s);
         skin(c, p, RevealArt.shade(stone, 1.2F), 0.2F, s.hashCode());

         for (int f = 2; f < 6; f++) {
            int[] r = reg(p, f);

            for (int x = 2; x < r[2]; x += 5) {
               c.blend(r[0] + x, r[1], -2842592);
            }
         }

         edges(c, p, 0.7F);
      }

      for (int i = 0; i < 4; i++) {
         Voxel.Part p = m.p("rune" + i);
         Voxel.Part q = m.p("srune" + i);
         skin(c, p, -1, 0.1F, 20 + i);
         skin(c, q, -1, 0.1F, 30 + i);
         Voxel.Part cd = m.p("cand" + i);
         skin(c, cd, -1515320, 0.12F, 40 + i);

         for (int f = 2; f < 6; f++) {
            fr(c, cd, f, 0.0F, 0.0F, 2.0F, 1 + i % 2, -16);
         }

         skin(c, m.p("wick" + i), -8080, 0.1F, 50 + i);
      }

      m.tex = c.upload("vox_" + key);
      CACHE.put(key, m);
      return m;
   }

   static Voxel.Model bits(String key, int n, float w, float h, float d, boolean glow, int c0, int c1) {
      Voxel.Model m = CACHE.get(key);
      if (m != null) {
         return m;
      }

      m = new Voxel.Model();

      for (int i = 0; i < n; i++) {
         m.add("b" + i, null, 0.0F, 0.0F, 0.0F, -w / 2.0F, -h / 2.0F, -d / 2.0F, w, h, d, glow);
      }

      RevealArt.Canvas c = m.pack();

      for (int i = 0; i < n; i++) {
         Voxel.Part p = m.p("b" + i);
         skin(c, p, i % 3 == 0 ? c1 : c0, 0.3F, i * 7L);
         if (glow && key.startsWith("orb")) {
            for (int f = 0; f < 6; f++) {
               int[] r = reg(p, f);
               c.rect(r[0] + 0.5F, r[1] + 0.5F, r[0] + r[2] - 0.5F, r[1] + r[3] - 0.5F, -1);
            }
         }

         edges(c, p, 0.7F);
      }

      m.tex = c.upload("vox_" + key);
      CACHE.put(key, m);
      return m;
   }

   static void pose(Voxel.Model m, int kind, float ts, float rise, float rage) {
      for (Voxel.Part p : m.parts) {
         p.rx = p.ry = p.rz = 0.0F;
         p.ox = p.oy = p.oz = 0.0F;
      }

      float br = (float)Math.sin(ts * 2.2);
      if (kind >= 11) {
         Floors.pose(m, kind, ts, rise, rage);
         return;
      }

      switch (kind) {
         case 0:
         case 5: {
            boolean vamp = kind == 5;
            float walk = (float)Math.sin(ts * 3.0F) * 0.25F * (1.0F - rise * 0.6F);
            set(m, "legL", walk, 0.0F, 0.0F);
            set(m, "legR", -walk, 0.0F, 0.0F);
            Voxel.Part body = m.p("body");
            body.rx = -0.05F - 0.1F * rage;
            body.oy = br * 0.3F;
            if (vamp) {
               float up = 1.9F + 0.15F * br + 0.35F * rage;
               set(m, "armL", up, 0.0F, -0.45F - 0.1F * br);
               set(m, "armR", up, 0.0F, 0.45F + 0.1F * br);
               set(m, "cape", -0.25F - 0.12F * (float)Math.sin(ts * 3.1) - 0.2F * rage, 0.0F, 0.0F);
               Voxel.Part orb = m.p("orb");
               orb.ry = ts * 2.0F;
               orb.rx = ts * 1.3F;
               orb.oy = (float)Math.sin(ts * 2.4) * 2.0F;
               orb.ox = (float)Math.cos(ts * 1.2) * 2.0F;
            } else {
               float a = 1.45F + 0.12F * (float)Math.sin(ts * 2.6) + 0.3F * rage;
               set(m, "armL", a, 0.0F, 0.05F);
               set(m, "armR", a - 0.25F + 0.4F * rage, 0.0F, -0.05F);
               Voxel.Part j = m.p("jaw");
               if (j != null) {
                  j.rx = 0.25F + 0.25F * Math.max(0.0F, br) + 0.5F * rage;
               }
            }

            set(m, "head", 0.1F * (float)Math.sin(ts * 1.7) - 0.25F * rage, 0.25F * (float)Math.sin(ts * 0.9), 0.08F * br);
            break;
         }
         case 1:
            for (int side = 0; side < 2; side++) {
               for (int i = 0; i < 4; i++) {
                  float sx = side == 0 ? -1.0F : 1.0F;
                  float tw = (float)Math.sin(ts * 7.0F + i * 1.7 + side * 2.4) * (0.08F + 0.18F * rage);
                  Voxel.Part up = m.p("up" + side + i);
                  Voxel.Part lo = m.p("lo" + side + i);
                  Voxel.Part ft = m.p("ft" + side + i);
                  up.ry = sx * LEG_Y[i];
                  up.rz = sx * (0.75F + tw);
                  lo.rz = -sx * (2.0F + tw * 0.5F);
                  ft.rz = -sx * 0.3F;
                  if (i == 0) {
                     up.rz = sx * (1.1F + tw * 2.0F + 0.4F * rage);
                     lo.rz = -sx * (1.5F + 0.3F * (float)Math.sin(ts * 5.0F));
                  }
               }
            }

            Voxel.Part a = m.p("abd");
            a.rx = 0.12F * br - 0.1F;
            a.oy = br * 0.4F;
            Voxel.Part h = m.p("head");
            h.rx = -0.08F + 0.06F * br;
            h.ry = 0.12F * (float)Math.sin(ts * 1.3);
            float fang = 0.15F + 0.35F * Math.max(0.0F, (float)Math.sin(ts * 5.0F)) + 0.4F * rage;
            set(m, "fangL", -fang, 0.0F, -0.2F);
            set(m, "fangR", -fang, 0.0F, 0.2F);
            m.p("thorax").oy = br * 0.25F;
            break;
         case 2: {
            float w2 = (float)Math.sin(ts * 3.5) * 0.18F;
            set(m, "legFL", w2, 0.0F, 0.0F);
            set(m, "legFR", -w2, 0.0F, 0.0F);
            set(m, "legBL", -w2, 0.0F, 0.0F);
            set(m, "legBR", w2, 0.0F, 0.0F);
            Voxel.Part mane = m.p("mane");
            mane.oy = br * 0.3F;
            mane.rx = -0.05F;
            Voxel.Part body = m.p("body");
            body.oy = br * 0.25F;
            set(m, "head", -0.15F + 0.1F * (float)Math.sin(ts * 1.9) - 0.2F * rage, 0.2F * (float)Math.sin(ts * 0.8), 0.0F);
            m.p("jaw").rx = 0.25F + 0.3F * Math.max(0.0F, (float)Math.sin(ts * 2.8)) + 0.4F * rage;
            set(m, "tail", -0.9F + 0.15F * br, 0.4F * (float)Math.sin(ts * 6.0F), 0.0F);
            set(m, "earL", -0.25F - 0.2F * rage, 0.0F, -0.15F);
            set(m, "earR", -0.25F - 0.2F * rage, 0.0F, 0.15F);
            break;
         }
         case 3:
            float sw = (float)Math.sin(ts * 1.8) * 0.12F;
            set(m, "legL", sw, 0.0F, 0.0F);
            set(m, "legR", -sw, 0.0F, 0.0F);
            m.p("body").oy = br * 0.4F;
            set(m, "armL", -sw + 0.1F, 0.0F, -0.08F - 0.05F * br);
            set(m, "armR", 0.9F + 0.2F * br + 0.4F * rage, 0.0F, 0.5F);
            set(m, "head", 0.1F * (float)Math.sin(ts * 1.5), 0.3F * (float)Math.sin(ts * 0.7), 0.0F);
            m.p("jaw").oy = -1.0F - 1.2F * Math.max(0.0F, (float)Math.sin(ts * 2.5)) - 1.5F * rage;
            Voxel.Part hl = m.p("halo");
            hl.ry = ts * 1.5F;
            hl.oy = 0.5F * br;
            Voxel.Part b = m.p("beacon");
            b.ry = ts * 1.7F;
            b.rx = ts * 0.9F;
            b.oy = (float)Math.sin(ts * 2.0F) * 2.5F;
            break;
         case 4:
            for (int ring = 0; ring < 3; ring++) {
               Voxel.Part r = m.p("ring" + ring);
               r.ry = ts * (ring % 2 == 0 ? 1.6F : -2.1F) * (1.0F + rage);
               r.oy = (float)Math.sin(ts * 2.5 + ring) * 1.2F;
            }

            Voxel.Part hd = m.p("head");
            hd.oy = br * 0.8F;
            hd.ry = 0.3F * (float)Math.sin(ts * 0.8);
            hd.rx = -0.1F * rage;
            m.p("core").oy = br * 0.5F;
      }
   }

   private static void set(Voxel.Model m, String n, float rx, float ry, float rz) {
      Voxel.Part p = m.p(n);
      if (p != null) {
         p.rx = rx;
         p.ry = ry;
         p.rz = rz;
      }
   }

   interface Cam {
      void toCam(float var1, float var2, float var3, float[] var4);
   }

   static final class Light {
      float amb = 0.45F;
      float dif = 0.6F;
      float lx = -0.5F;
      float ly = 0.75F;
      float lz = -0.45F;
      float px;
      float py;
      float pz;
      float pi;
      int pc = -1;
      float mul = 1.0F;
      float alpha = 1.0F;
      float rim;
      int rimC = -11702;
   }

   static final class Model {
      final List<Voxel.Part> parts = new ArrayList<>();
      final Map<String, Integer> names = new HashMap<>();
      final List<float[]> eyes = new ArrayList<>();
      RevealArt.Tex tex;
      float height = 32.0F;
      float sy = 1.0F;

      Voxel.Part add(String n, String parent, float px, float py, float pz, float x0, float y0, float z0, float w, float h, float d) {
         return this.add(n, parent, px, py, pz, x0, y0, z0, w, h, d, false);
      }

      Voxel.Part add(String n, String parent, float px, float py, float pz, float x0, float y0, float z0, float w, float h, float d, boolean glow) {
         Voxel.Part p = new Voxel.Part(parent == null ? -1 : this.names.get(parent), px, py, pz, x0, y0, z0, w, h, d, glow);
         this.parts.add(p);
         this.names.put(n, this.parts.size() - 1);
         return p;
      }

      Voxel.Part p(String n) {
         Integer i = this.names.get(n);
         return i == null ? null : this.parts.get(i);
      }

      void eye(String part, float x, float y, float z) {
         this.eyes.add(new float[]{this.names.get(part).intValue(), x, y, z});
      }

      RevealArt.Canvas pack() {
         int x = 0;
         int y = 0;
         int row = 0;
         int W = 256;

         for (Voxel.Part p : this.parts) {
            int rw = 2 * (p.td + p.tw);
            int rh = p.td + p.th;
            if (x + rw > W) {
               x = 0;
               y += row;
               row = 0;
            }

            p.u = x;
            p.v = y;
            x += rw;
            row = Math.max(row, rh);
         }

         return new RevealArt.Canvas(W, Math.max(1, y + row));
      }
   }

   static final class Part {
      final int parent;
      final float px;
      final float py;
      final float pz;
      final float x0;
      final float y0;
      final float z0;
      final float w;
      final float h;
      final float d;
      final int tw;
      final int th;
      final int td;
      final boolean glow;
      int u;
      int v;
      float rx;
      float ry;
      float rz;
      float ox;
      float oy;
      float oz;
      int col = -1;
      boolean hide;

      Part(int parent, float px, float py, float pz, float x0, float y0, float z0, float w, float h, float d, boolean glow) {
         this.parent = parent;
         this.px = px;
         this.py = py;
         this.pz = pz;
         this.x0 = x0;
         this.y0 = y0;
         this.z0 = z0;
         this.w = w;
         this.h = h;
         this.d = d;
         this.glow = glow;
         this.tw = Math.max(1, Math.round(w));
         this.th = Math.max(1, Math.round(h));
         this.td = Math.max(1, Math.round(d));
      }
   }
}
