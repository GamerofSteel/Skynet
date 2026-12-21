package net.skynet.slayer;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;

final class RevealArt {
   static final float PPU = 32.0F;
   private static final Map<String, RevealArt.Tex> CACHE = new HashMap<>();
   private static final Map<Integer, String> SKY_KEY = new HashMap<>();

   private RevealArt() {
   }

   static float hash(int x, int y, long seed) {
      long v = x * 73856093L ^ y * 19349663L ^ seed * 83492791L;
      v ^= v >>> 13;
      v *= 1540483477L;
      v ^= v >>> 15;
      return (float)(v & 16777215L) / 1.6777216E7F;
   }

   static int mix(int c1, int c2, float k) {
      k = Math.max(0.0F, Math.min(1.0F, k));
      int a = (int)((c1 >>> 24) * (1.0F - k) + (c2 >>> 24) * k);
      int r = (int)((c1 >> 16 & 0xFF) * (1.0F - k) + (c2 >> 16 & 0xFF) * k);
      int g = (int)((c1 >> 8 & 0xFF) * (1.0F - k) + (c2 >> 8 & 0xFF) * k);
      int b = (int)((c1 & 0xFF) * (1.0F - k) + (c2 & 0xFF) * k);
      return a << 24 | r << 16 | g << 8 | b;
   }

   static int shade(int c, float k) {
      int r = Math.max(0, Math.min(255, (int)((c >> 16 & 0xFF) * k)));
      int g = Math.max(0, Math.min(255, (int)((c >> 8 & 0xFF) * k)));
      int b = Math.max(0, Math.min(255, (int)((c & 0xFF) * k)));
      return c & 0xFF000000 | r << 16 | g << 8 | b;
   }

   static void draw(GuiGraphicsExtractor g, RevealArt.Tex t, float x, float y, float dw, float dh, int color) {
      if (t != null && !(dw < 0.5F) && !(dh < 0.5F)) {
         g.pose().pushMatrix();
         g.pose().translate(x, y);
         g.pose().scale(dw / t.w(), dh / t.h());
         g.blit(GuiPipeline.TEXTURED, t.id(), 0, 0, 0.0F, 0.0F, t.w(), t.h(), t.w(), t.h(), t.w(), t.h(), color);
         g.pose().popMatrix();
      }
   }

   static RevealArt.Tex sprite(int kind, int v) {
      String key = "p" + kind + "_" + v;
      if (CACHE.containsKey(key)) {
         return CACHE.get(key);
      }

      RevealArt.Tex t = null;

      try {
         t = paint(kind, v, key);
      } catch (Throwable var5) {
      }

      CACHE.put(key, t);
      return t;
   }

   private static RevealArt.Tex paint(int kind, int v, String key) {
      Random r = new Random(kind * 131L + v * 17L + 5L);
      RevealArt.Canvas c;
      switch (kind) {
         case 0:
            switch (v) {
               case 0:
                  c = new RevealArt.Canvas(22, 30);
                  int st = -9208457;
                  c.rect(2.0F, 10.0F, 20.0F, 30.0F, st);
                  c.disc(11.0F, 11.0F, 9.0F, st);
                  c.noise(0, 0, 22, 30, 0.22F, 1L);
                  c.rect(2.0F, 10.0F, 5.0F, 30.0F, 822083583);
                  c.rect(16.0F, 10.0F, 20.0F, 30.0F, 1157627904);
                  c.rect(10.0F, 13.0F, 12.0F, 23.0F, -12169655);
                  c.rect(7.0F, 15.0F, 15.0F, 17.0F, -12169655);
                  c.line(15.0F, 9.0F, 13.0F, 19.0F, 1.0F, -12828098);
                  c.line(13.0F, 19.0F, 15.0F, 23.0F, 1.0F, -12828098);

                  for (int x = 2; x < 20; x++) {
                     for (int y = 22; y < 30; y++) {
                        if (r.nextFloat() < (y - 22) / 9.0F) {
                           c.blend(x, y, -12686796);
                        }
                     }
                  }

                  c.outline(-15065060);
                  return c.upload(key);
               case 1:
                  c = new RevealArt.Canvas(18, 38);
                  int wd = -10859974;
                  c.rect(7.0F, 1.0F, 11.0F, 38.0F, wd);
                  c.rect(2.0F, 9.0F, 16.0F, 13.0F, wd);
                  c.noise(0, 0, 18, 38, 0.3F, 2L);

                  for (int y = 2; y < 38; y += 3) {
                     c.blend(8, y, 1073741824);
                  }

                  for (int x = 7; x < 11; x++) {
                     for (int y = 30; y < 38; y++) {
                        if (r.nextFloat() < (y - 30) / 8.0F) {
                           c.blend(x, y, -12686796);
                        }
                     }
                  }

                  c.outline(-15068144);
                  return c.upload(key);
               case 2:
                  c = new RevealArt.Canvas(84, 104);
                  branch(c, r, 42.0F, 104.0F, -Math.PI / 2, 34.0F, 7.0F, 6, -14410987);
                  c.outline(-15857144);
                  return c.upload(key);
               default:
                  c = new RevealArt.Canvas(20, 64);
                  st = -9800592;
                  c.poly(st, 2.0F, 64.0F, 18.0F, 64.0F, 15.0F, 12.0F, 5.0F, 12.0F);
                  c.poly(shade(st, 1.2F), 5.0F, 12.0F, 15.0F, 12.0F, 10.0F, 1.0F);
                  c.noise(0, 0, 20, 64, 0.2F, 3L);
                  c.poly(1073741824, 10.0F, 64.0F, 18.0F, 64.0F, 15.0F, 12.0F, 10.0F, 12.0F);

                  for (int y = 20; y < 50; y += 5) {
                     c.rect(7.0F, y, 13.0F, y + 1, -11906483);
                  }

                  c.outline(-15065060);
                  return c.upload(key);
            }
         case 1:
            switch (v) {
               case 0:
               case 1:
                  c = new RevealArt.Canvas(34, 58);
                  int st = v == 0 ? -11649740 : -12175569;
                  c.poly(st, 1.0F, 58.0F, 33.0F, 58.0F, 19.0F, 0.0F);
                  c.poly(shade(st, 0.7F), 17.0F, 58.0F, 33.0F, 58.0F, 19.0F, 0.0F);
                  c.noise(0, 0, 34, 58, 0.3F, 4 + v);

                  for (int y = 10; y < 58; y += 7) {
                     c.rect(0.0F, y, 34.0F, y + 1, 419430399);
                  }

                  c.outline(-15594744);
                  return c.upload(key);
               case 2:
                  c = new RevealArt.Canvas(60, 60);
                  float cx = 30.0F;
                  float cy = 30.0F;
                  int wc = -1595350824;

                  for (int s = 0; s < 9; s++) {
                     double an = s * Math.PI * 2.0 / 9.0 + 0.2;
                     c.line(cx, cy, cx + (float)Math.cos(an) * 29.0F, cy + (float)Math.sin(an) * 29.0F, 1.0F, wc);
                  }

                  for (int k = 1; k <= 7; k++) {
                     float rr = k * 4.0F;

                     for (int s = 0; s < 9; s++) {
                        double a0 = s * Math.PI * 2.0 / 9.0 + 0.2;
                        double a1 = (s + 1) * Math.PI * 2.0 / 9.0 + 0.2;
                        c.line(
                           cx + (float)Math.cos(a0) * rr,
                           cy + (float)Math.sin(a0) * rr,
                           cx + (float)Math.cos(a1) * rr * 0.93F,
                           cy + (float)Math.sin(a1) * rr * 0.93F,
                           1.0F,
                           -2132221736
                        );
                     }
                  }

                  for (int i = 0; i < 12; i++) {
                     c.blend(r.nextInt(60), r.nextInt(60), -1056964609);
                  }

                  return c.upload(key);
               default:
                  c = new RevealArt.Canvas(38, 22);

                  for (int e = 0; e < 3; e++) {
                     float ex = 8 + e * 11;
                     float ey = 13 - (e == 1 ? 3 : 0);
                     c.ellipse(ex, ey, 7.0F, 8.0F, -2569032);
                     c.ellipse(ex - 2.0F, ey - 3.0F, 2.0F, 2.0F, -1862270977);
                     c.line(ex - 3.0F, ey + 4.0F, ex + 2.0F, ey - 3.0F, 1.0F, -2136985552);
                  }

                  c.noise(0, 0, 38, 22, 0.15F, 9L);
                  c.outline(-14016998);
                  return c.upload(key);
            }
         case 2:
            if (v == 3) {
               c = new RevealArt.Canvas(42, 24);
               c.poly(-10919830, 2.0F, 24.0F, 40.0F, 24.0F, 33.0F, 6.0F, 20.0F, 1.0F, 8.0F, 7.0F);
               c.noise(0, 0, 42, 24, 0.25F, 11L);
               c.poly(-1379585, 8.0F, 8.0F, 20.0F, 2.0F, 33.0F, 7.0F, 30.0F, 10.0F, 18.0F, 6.0F, 10.0F, 11.0F);
               c.outline(-15065562);
            } else {
               c = new RevealArt.Canvas(58, 104);
               c.rect(26.0F, 84.0F, 32.0F, 104.0F, -12966376);
               int leaf = v == 1 ? -15058394 : -15256798;

               for (int tier = 0; tier < 4; tier++) {
                  float yb = 88 - tier * 20;
                  float hw = 28.0F - tier * 5.5F;
                  float tt = 30.0F;
                  c.poly(leaf, 29.0F - hw, yb, 29.0F + hw, yb, 29.0F, yb - tt);
                  c.poly(shade(leaf, 1.35F), 29.0F - hw, yb, 29.0F, yb, 29.0F, yb - tt);

                  for (int x = (int)(29.0F - hw); x < 29.0F + hw; x++) {
                     if (r.nextFloat() < 0.55F) {
                        c.blend(x, (int)yb - 1 - r.nextInt(2), -1379585);
                     }
                  }

                  c.poly(-1379585, 29.0F - hw * 0.28F, yb - tt * 0.72F, 29.0F + hw * 0.28F, yb - tt * 0.72F, 29.0F, yb - tt);
               }

               c.noise(0, 0, 58, 104, 0.18F, 12 + v);
               c.outline(-16116722);
            }
            break;
         case 3:
            if (v == 3) {
               c = new RevealArt.Canvas(42, 14);
               c.ellipse(21.0F, 8.0F, 20.0F, 6.0F, -4606598);
               c.noise(0, 0, 42, 14, 0.3F, 14L);

               for (int i = 0; i < 10; i++) {
                  c.blend(4 + r.nextInt(34), 4 + r.nextInt(8), -7435686);
               }

               c.outline(-12962014);
            } else {
               c = new RevealArt.Canvas(30, 160);
               c.rect(1.0F, 6.0F, 29.0F, 160.0F, -15266271);
               c.rect(0.0F, 0.0F, 30.0F, 7.0F, -13886404);
               c.noise(0, 0, 30, 160, 0.35F, 15 + v);

               for (int i = 0; i < 160; i++) {
                  c.blend(1 + r.nextInt(28), 6 + r.nextInt(154), -12704168);
               }

               c.rect(1.0F, 6.0F, 6.0F, 160.0F, 587202559);
               c.rect(22.0F, 6.0F, 29.0F, 160.0F, 1342177280);

               for (int y = 20; y < 160; y += 18 + r.nextInt(10)) {
                  c.rect(1.0F, y, 29.0F, y + 1, 1073741824);
               }

               c.outline(-16448758);
            }
            break;
         case 4:
            if (v >= 2) {
               return null;
            }

            c = new RevealArt.Canvas(30, 88);
            int st = -12830919;
            c.rect(1.0F, 5.0F, 29.0F, 88.0F, st);
            c.rect(1.0F, 5.0F, 10.0F, 88.0F, shade(st, 1.15F));
            c.rect(20.0F, 5.0F, 29.0F, 88.0F, shade(st, 0.7F));
            c.rect(0.0F, 0.0F, 30.0F, 6.0F, -10857390);
            c.noise(0, 0, 30, 88, 0.25F, 17 + v);
            float lx = 12.0F;
            float ly = 20.0F;

            for (int s = 0; s < 6; s++) {
               float nx = lx + r.nextInt(9) - 4.0F;
               float ny = ly + 9.0F + r.nextInt(6);
               c.line(lx, ly, nx, ny, 1.5F, -30176);
               lx = nx;
               ly = ny;
            }

            for (int i = 0; i < 40; i++) {
               c.blend(r.nextInt(30), 10 + r.nextInt(78), 822042640);
            }

            c.outline(-15593970);
            break;
         default:
            if (v != 3) {
               return null;
            }

            c = new RevealArt.Canvas(64, 94);
            float x = 32.0F;
            float y = 94.0F;

            for (int s = 0; s < 10; s++) {
               float nx = 32.0F + (float)Math.sin(s * 0.9) * 8.0F;
               float ny = y - 7.0F;
               c.line(x, y, nx, ny, 6.0F - s * 0.4F, -10868118);
               x = nx;
               y = ny;
            }

            for (int b = 0; b < 9; b++) {
               float bx = 10 + r.nextInt(44);
               float by = 8 + r.nextInt(36);
               c.disc(bx, by, 6 + r.nextInt(5), -1069559632);
               c.disc(bx - 2.0F, by - 2.0F, 3.0F, -2135883792);
            }

            c.noise(0, 0, 64, 94, 0.2F, 21L);
            c.outline(-15595496);
      }

      return c.upload(key);
   }

   private static void branch(RevealArt.Canvas c, Random r, float x, float y, double an, float len, float wd, int depth, int col) {
      float nx = x + (float)Math.cos(an) * len;
      float ny = y + (float)Math.sin(an) * len;
      c.line(x, y, nx, ny, wd, col);
      if (depth > 0) {
         int kids = depth > 4 ? 1 + r.nextInt(2) : 2;
         if (depth == 6) {
            branch(c, r, nx, ny, an + (r.nextFloat() - 0.5F) * 0.3F, len * 0.8F, wd * 0.8F, depth - 1, col);
            kids = 1;
         }

         for (int k = 0; k < kids; k++) {
            double na = an + (k == 0 ? -1 : 1) * (0.35 + r.nextFloat() * 0.45);
            branch(c, r, nx, ny, na, len * (0.62F + r.nextFloat() * 0.15F), Math.max(1.0F, wd * 0.62F), depth - 1, col);
         }
      }
   }

   static RevealArt.Tex sky(int kind, int w, int h, int m, int hor, int skyTop, int skyBot, int far, int near) {
      String key = "sky" + kind + "_" + w + "x" + h;
      String old = SKY_KEY.get(kind);
      if (key.equals(old) && CACHE.get(key) != null) {
         return CACHE.get(key);
      }

      RevealArt.Tex t = null;

      try {
         t = paintSky(kind, w, h, m, hor, skyTop, skyBot, far, near, "sky" + kind);
      } catch (Throwable var13) {
      }

      if (old != null) {
         CACHE.remove(old);
      }

      SKY_KEY.put(kind, key);
      CACHE.put(key, t);
      return t;
   }

   private static RevealArt.Tex paintSky(int kind, int w, int h, int m, int hor, int skyTop, int skyBot, int far, int near, String name) {
      int W = w + 2 * m;
      RevealArt.Canvas c = new RevealArt.Canvas(W, h);
      Random r = new Random(kind * 977L + 3L);
      c.vgrad(0, 0, W, hor + 1, skyTop, skyBot);
      c.vgrad(0, hor, W, h, far, near);
      if (kind != 1 && kind != 4) {
         for (int i = 0; i < 160; i++) {
            c.blend(r.nextInt(W), r.nextInt(Math.max(1, (int)(hor * 0.92F))), 40 + r.nextInt(90) << 24 | (kind == 3 ? 15124735 : 16777215));
         }
      }

      float mx = m + w * 0.74F;
      float my = h * 0.16F;
      float mr = h * 0.07F;
      if (kind == 0 || kind == 2 || kind == 5) {
         int mc = kind == 0 ? -1769498 : (kind == 2 ? -722689 : -53168);
         c.soft(mx, my, mr * 3.4F, mc, 90);
         c.disc(mx, my, mr, mc);
         c.noise((int)(mx - mr), (int)(my - mr), (int)(mx + mr + 1.0F), (int)(my + mr + 1.0F), 0.08F, 31L);
         int cr = shade(mc, 0.84F);
         c.disc(mx - mr * 0.3F, my - mr * 0.2F, mr * 0.22F, cr);
         c.disc(mx + mr * 0.35F, my + mr * 0.25F, mr * 0.16F, cr);
         c.disc(mx + mr * 0.05F, my + mr * 0.5F, mr * 0.1F, cr);
         c.disc(mx - mr * 0.5F, my + mr * 0.35F, mr * 0.08F, cr);
         c.ellipse(mx + mr * 0.25F, my, mr * 0.9F, mr * 0.95F, 637534208);
      }

      if (kind == 3) {
         c.soft(m + w * 0.5F, hor * 0.42F, h * 0.3F, -7717633, 70);
      }

      if (kind == 4) {
         c.vgrad(0, hor - 110, W, hor, 16732176, -1862316016);
      }

      int sil = mix(skyBot, -16777216, kind == 4 ? 0.55F : 0.4F);

      for (int x = 0; x < W; x++) {
         double v = x / 90.0;
         float hh = (float)(Math.sin(v) * 9.0 + Math.sin(v * 2.7 + 1.0) * 5.0 + Math.sin(v * 0.37) * 14.0) + 18.0F + (kind == 1 ? 30 : 0);
         c.rect(x, hor - hh, x + 1, hor + 1, sil);
      }

      c.noise(0, hor - 80, W, hor + 1, 0.06F, 33L);
      switch (kind) {
         case 0:
            float x = m + w * 0.2F;
            float b = hor - 14;
            int col = shade(sil, 0.7F);
            c.rect(x - 22.0F, b - 34.0F, x + 22.0F, b + 14.0F, col);
            c.poly(col, x - 28.0F, b - 34.0F, x + 28.0F, b - 34.0F, x, b - 60.0F);
            c.rect(x + 8.0F, b - 74.0F, x + 18.0F, b - 34.0F, col);
            c.poly(col, x + 6.0F, b - 74.0F, x + 20.0F, b - 74.0F, x + 13.0F, b - 84.0F);
            c.rect(x + 12.0F, b - 98.0F, x + 14.0F, b - 82.0F, col);
            c.rect(x + 8.0F, b - 92.0F, x + 18.0F, b - 90.0F, col);
            c.rect(x - 6.0F, b - 22.0F, x + 2.0F, b - 10.0F, -7706064);

            for (float fx = 0.0F; fx < W; fx += 7.0F) {
               c.rect(fx, hor - 8 - (fx % 21.0F == 0.0F ? 3 : 0), fx + 2.0F, hor + 1, shade(sil, 0.8F));
            }

            c.rect(0.0F, hor - 6, W, hor - 5, shade(sil, 0.8F));
            break;
         case 1:
            for (int i = 0; i < 26; i++) {
               x = r.nextFloat() * W;
               float len = hor * (0.12F + r.nextFloat() * 0.48F);
               float wd = 10.0F + r.nextFloat() * 28.0F;
               c.poly(-15463928, x - wd / 2.0F, -2.0F, x + wd / 2.0F, -2.0F, x, len);
               c.poly(-14807028, x - wd / 2.0F, -2.0F, x, -2.0F, x, len);
            }

            web(c, m, 0.0F, h * 0.34F, 0.0, Math.PI / 2);
            web(c, W - m, 0.0F, h * 0.3F, Math.PI / 2, Math.PI);
            break;
         case 2:
            col = shade(sil, 0.8F);

            for (int i = 0; i < 60; i++) {
               x = i * (W / 58.0F) + r.nextFloat() * 6.0F;
               float hh = 22.0F + r.nextFloat() * 26.0F;
               c.poly(col, x - hh * 0.32F, hor - 6, x + hh * 0.32F, hor - 6, x, hor - 6 - hh);
               c.poly(1626010367, x - hh * 0.08F, hor - 6 - hh * 0.75F, x + hh * 0.08F, hor - 6 - hh * 0.75F, x, hor - 6 - hh);
            }
            break;
         case 3:
            for (int i = 0; i < 4; i++) {
               x = m + w * (0.12F + i * 0.26F);
               float y = hor * (0.55F + r.nextFloat() * 0.25F);
               float iw = 26.0F + r.nextFloat() * 34.0F;
               c.poly(-10593734, x - iw, y, x + iw, y, x, y + iw * 0.6F);
               c.ellipse(x, y, iw, 5.0F, -7435686);
               c.noise((int)(x - iw), (int)y - 6, (int)(x + iw), (int)(y + iw * 0.6F), 0.25F, 40 + i);
            }
            break;
         case 4:
            x = m + w * 0.68F;
            b = hor - 10;
            c.poly(shade(sil, 0.8F), x - 150.0F, b + 10.0F, x + 150.0F, b + 10.0F, x + 30.0F, b - 90.0F, x - 30.0F, b - 90.0F);
            c.noise((int)(x - 150.0F), (int)(b - 90.0F), (int)(x + 150.0F), (int)(b + 10.0F), 0.15F, 44L);

            for (int i = 0; i < 4; i++) {
               c.line(x - 20.0F + i * 12, b - 88.0F, x - 40.0F + i * 25, b - 20.0F, 2.0F, -1056998880);
            }
      }

      return c.upload(name);
   }

   private static void web(RevealArt.Canvas c, float x, float y, float r, double a0, double a1) {
      int spokes = 7;

      for (int i = 0; i <= spokes; i++) {
         double an = a0 + (a1 - a0) * i / spokes;
         c.line(x, y, x + (float)Math.cos(an) * r, y + (float)Math.sin(an) * r, 1.0F, 1625874648);
      }

      for (int k = 1; k <= 6; k++) {
         float rr = r * k / 6.5F;

         for (int i = 0; i < spokes; i++) {
            double b0 = a0 + (a1 - a0) * i / spokes;
            double b1 = a0 + (a1 - a0) * (i + 1) / spokes;
            c.line(
               x + (float)Math.cos(b0) * rr,
               y + (float)Math.sin(b0) * rr,
               x + (float)Math.cos(b1) * rr * 0.96F,
               y + (float)Math.sin(b1) * rr * 0.96F,
               1.0F,
               1357439192
            );
         }
      }
   }

   static final class Canvas {
      final int w;
      final int h;
      final int[] px;

      Canvas(int w, int h) {
         this.w = w;
         this.h = h;
         this.px = new int[w * h];
      }

      void blend(int x, int y, int c) {
         if (x >= 0 && y >= 0 && x < this.w && y < this.h) {
            int sa = c >>> 24;
            if (sa != 0) {
               int i = y * this.w + x;
               if (sa == 255) {
                  this.px[i] = c;
               } else {
                  int d = this.px[i];
                  int da = d >>> 24;
                  float s = sa / 255.0F;
                  float dd = da / 255.0F * (1.0F - s);
                  float oa = s + dd;
                  if (!(oa <= 0.0F)) {
                     int r = (int)(((c >> 16 & 0xFF) * s + (d >> 16 & 0xFF) * dd) / oa);
                     int g = (int)(((c >> 8 & 0xFF) * s + (d >> 8 & 0xFF) * dd) / oa);
                     int b = (int)(((c & 0xFF) * s + (d & 0xFF) * dd) / oa);
                     this.px[i] = Math.min(255, (int)(oa * 255.0F)) << 24 | r << 16 | g << 8 | b;
                  }
               }
            }
         }
      }

      void rect(float x0, float y0, float x1, float y1, int c) {
         for (int y = Math.max(0, Math.round(y0)); y < Math.min(this.h, Math.round(y1)); y++) {
            for (int x = Math.max(0, Math.round(x0)); x < Math.min(this.w, Math.round(x1)); x++) {
               this.blend(x, y, c);
            }
         }
      }

      void vgrad(int x0, int y0, int x1, int y1, int c0, int c1) {
         for (int y = Math.max(0, y0); y < Math.min(this.h, y1); y++) {
            int c = RevealArt.mix(c0, c1, (float)(y - y0) / Math.max(1, y1 - y0 - 1));

            for (int x = Math.max(0, x0); x < Math.min(this.w, x1); x++) {
               this.blend(x, y, c);
            }
         }
      }

      void ellipse(float cx, float cy, float rx, float ry, int c) {
         for (int y = (int)Math.floor(cy - ry); y <= Math.ceil(cy + ry); y++) {
            float v = (y + 0.5F - cy) / ry;
            if (!(Math.abs(v) > 1.0F)) {
               float hw = rx * (float)Math.sqrt(1.0F - v * v);

               for (int x = Math.round(cx - hw); x < Math.round(cx + hw); x++) {
                  this.blend(x, y, c);
               }
            }
         }
      }

      void disc(float cx, float cy, float r, int c) {
         this.ellipse(cx, cy, r, r, c);
      }

      void soft(float cx, float cy, float r, int c, int alpha) {
         for (int y = (int)(cy - r); y <= cy + r; y++) {
            for (int x = (int)(cx - r); x <= cx + r; x++) {
               float d = (float)Math.hypot(x + 0.5F - cx, y + 0.5F - cy) / r;
               if (d < 1.0F) {
                  this.blend(x, y, (int)(alpha * (1.0F - d) * (1.0F - d)) << 24 | c & 16777215);
               }
            }
         }
      }

      void poly(int c, float... p) {
         int n = p.length / 2;
         float minY = Float.MAX_VALUE;
         float maxY = -Float.MAX_VALUE;

         for (int i = 0; i < n; i++) {
            minY = Math.min(minY, p[2 * i + 1]);
            maxY = Math.max(maxY, p[2 * i + 1]);
         }

         for (int y = (int)Math.floor(minY); y < Math.ceil(maxY); y++) {
            float yc = y + 0.5F;
            float lo = Float.MAX_VALUE;
            float hi = -Float.MAX_VALUE;

            for (int i = 0; i < n; i++) {
               float ax = p[2 * i];
               float ay = p[2 * i + 1];
               float bx = p[(2 * i + 2) % (2 * n)];
               float by = p[(2 * i + 3) % (2 * n)];
               if (ay <= yc && by > yc || by <= yc && ay > yc) {
                  float x = ax + (yc - ay) / (by - ay) * (bx - ax);
                  lo = Math.min(lo, x);
                  hi = Math.max(hi, x);
               }
            }

            for (int x = Math.round(lo); x < Math.round(hi); x++) {
               this.blend(x, y, c);
            }
         }
      }

      void line(float x0, float y0, float x1, float y1, float wd, int c) {
         float len = (float)Math.hypot(x1 - x0, y1 - y0);
         int steps = Math.max(1, (int)(len * 1.5F));
         float r = Math.max(0.5F, wd / 2.0F);
         HashSet<Integer> done = new HashSet<>();

         for (int i = 0; i <= steps; i++) {
            float f = (float)i / steps;
            float x = x0 + (x1 - x0) * f;
            float y = y0 + (y1 - y0) * f;

            for (int yy = (int)Math.floor(y - r); yy <= y + r; yy++) {
               for (int xx = (int)Math.floor(x - r); xx <= x + r; xx++) {
                  if (!((xx + 0.5F - x) * (xx + 0.5F - x) + (yy + 0.5F - y) * (yy + 0.5F - y) > r * r + 0.25F) && done.add(yy * 100000 + xx)) {
                     this.blend(xx, yy, c);
                  }
               }
            }
         }
      }

      void noise(int x0, int y0, int x1, int y1, float amount, long seed) {
         for (int y = Math.max(0, y0); y < Math.min(this.h, y1); y++) {
            for (int x = Math.max(0, x0); x < Math.min(this.w, x1); x++) {
               int c = this.px[y * this.w + x];
               if (c >>> 24 != 0) {
                  float k = 1.0F + (RevealArt.hash(x, y, seed) - 0.5F) * amount;
                  this.px[y * this.w + x] = RevealArt.shade(c, k);
               }
            }
         }
      }

      void outline(int c) {
         int[] copy = (int[])this.px.clone();

         for (int y = 0; y < this.h; y++) {
            for (int x = 0; x < this.w; x++) {
               if (copy[y * this.w + x] >>> 24 <= 40) {
                  boolean edge = false;

                  for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                     int nx = x + d[0];
                     int ny = y + d[1];
                     if (nx >= 0 && ny >= 0 && nx < this.w && ny < this.h && copy[ny * this.w + nx] >>> 24 > 200) {
                        edge = true;
                        break;
                     }
                  }

                  if (edge) {
                     this.px[y * this.w + x] = c;
                  }
               }
            }
         }
      }

      RevealArt.Tex upload(String name) {
         NativeImage img = new NativeImage(this.w, this.h, true);

         for (int y = 0; y < this.h; y++) {
            for (int x = 0; x < this.w; x++) {
               img.setPixel(x, y, this.px[y * this.w + x]);
            }
         }

         Identifier id = Identifier.fromNamespaceAndPath("skynet", "fx/" + name);
         net.skynet.compat.Tex.register(id, () -> "skynet " + name, img);
         return new RevealArt.Tex(id, this.w, this.h);
      }
   }

   record Tex(Identifier id, int w, int h) {
   }
}
