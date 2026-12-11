package net.skynet.hollows;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;
import net.skynet.hollows.Config.WP;

public final class Markers {
   private Markers() {
   }

   public static void draw(GuiGraphicsExtractor g, int sw, int sh) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         Camera cam = mc.gameRenderer.mainCamera();
         Vec3 cp = cam.position();
         double yaw = Math.toRadians(cam.yRot());
         double pitch = Math.toRadians(cam.xRot());
         double fov = Math.toRadians(cam.getFov() > 1.0F ? cam.getFov() : mc.options.fov().get().intValue());
         double focal = sh / 2.0 / Math.tan(fov / 2.0);
         Font f = mc.font;
         WP guide = Config.D.divanGuide && Divan.inMines() ? Divan.target() : null;
         if (guide != null) {
            guide(g, f, guide, cp, yaw, pitch, focal, sw, sh);
         }

         for (WP w : Hollows.displayed()) {
            double dx = w.x + 0.5 - cp.x;
            double dy = w.y + 1.0 - cp.y;
            double dz = w.z + 0.5 - cp.z;
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (!(dist > Config.D.markerRange) && !(dist < 3.0)) {
               boolean done = false;

               for (Crystal c : Crystal.values()) {
                  if (c.name().equals(w.kind) && Hollows.STATES.get(c) == Crystal.State.PLACED) {
                     done = true;
                  }
               }

               double x1 = dx * Math.cos(yaw) + dz * Math.sin(yaw);
               double z1 = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
               double y2 = dy * Math.cos(pitch) + z1 * Math.sin(pitch);
               double z2 = z1 * Math.cos(pitch) - dy * Math.sin(pitch);
               int col = done ? Theme.alpha(w.color, 136) : (w.approx ? Theme.alpha(w.color, 176) : w.color);
               long now = System.currentTimeMillis();
               float ph = (float)(w.x * 0.37 + w.z * 0.11);
               float pulse = (float)(0.5 + 0.5 * Math.sin(now / 320.0 + ph));
               String tag = w.prec >= 5 ? " §a✔" : (w.prec == 3 ? " §b?" : "");
               String txt = w.name + tag + " §7" + Math.round(dist) + "m";
               if (Config.D.beams && z2 > 0.1) {
                  beam(g, w, cp, yaw, pitch, focal, sw, sh, col, done);
               }

               if (z2 > 0.1) {
                  int sx = (int)(sw / 2.0 - x1 / z2 * focal);
                  int sy = (int)(sh / 2.0 - y2 / z2 * focal);
                  if (sx > 4 && sx < sw - 4 && sy > 4 && sy < sh - 4) {
                     int bob = (int)Math.round(Math.sin(now / 450.0 + ph) * 1.5);
                     if (w.prec >= 4 && !done) {
                        for (int k = 0; k < 2; k++) {
                           float t = (float)((now + k * 700) % 1400L) / 1400.0F;
                           ring(g, sx, sy + bob, 6.0F + t * 12.0F, Theme.alpha(col, (int)((1.0F - t) * 176.0F)));
                        }
                     }

                     diamond(g, sx, sy + bob, 7 + (int)(pulse * 2.0F), Theme.alpha(col, 48));
                     diamond(g, sx, sy + bob, 5 + (int)(pulse * 1.2F), col);
                     g.fill(sx, sy + bob - 1, sx + 1, sy + bob, -855638017);
                     int tw = f.width(txt);
                     int lx = sx - tw / 2 - 5;
                     int ly = sy + bob - 22;
                     boolean near = dist < 25.0 && !done;
                     Theme.box(
                        g, lx, ly, tw + 10, 13, near ? Theme.alpha(-15393746, 224) : -1341716209, Theme.alpha(col, near ? (int)(128.0F + 127.0F * pulse) : 85)
                     );
                     g.fill(lx + 1, ly + 3, lx + 3, ly + 10, col);
                     g.text(f, txt, lx + 6, ly + 3, near ? -1446409 : col, false);
                     continue;
                  }
               }

               double vy;
               double vx;
               if (z2 > 0.1) {
                  vx = -x1 / z2;
                  vy = -y2 / z2;
               } else {
                  vx = x1 > 0.0 ? -1.0 : 1.0;
                  vy = 0.0;
               }

               double len = Math.max(1.0E-6, Math.max(Math.abs(vx) / (sw / 2.0 - 22.0), Math.abs(vy) / (sh / 2.0 - 22.0)));
               int ax = (int)(sw / 2.0 + vx / len);
               int ay = (int)(sh / 2.0 + vy / len);
               float ep = (float)(0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 250.0));
               diamond(g, ax, ay, 6 + (int)(ep * 2.0F), Theme.alpha(col, 64));
               diamond(g, ax, ay, 4, col);
               double an = Math.atan2(vy, vx);

               for (int k = 0; k < 4; k++) {
                  int px = (int)(ax + Math.cos(an) * (8 + k + ep * 2.0F));
                  int py = (int)(ay + Math.sin(an) * (8 + k + ep * 2.0F));
                  g.fill(px, py, px + 2, py + 2, Theme.alpha(col, 255 - k * 48));
               }

               String sh2 = w.name.split(" ")[0] + " " + Math.round(dist) + "m";
               g.text(f, sh2, Math.max(2, Math.min(sw - f.width(sh2) - 2, ax - f.width(sh2) / 2)), ay + 7, col, true);
            }
         }
      }
   }

   private static void guide(GuiGraphicsExtractor g, Font f, WP w, Vec3 cp, double yaw, double pitch, double focal, int sw, int sh) {
      int col = -18905;
      long now = System.currentTimeMillis();
      double tx = w.x + 0.5;
      double ty = w.y + 0.5;
      double tz = w.z + 0.5;
      double dist = Math.sqrt(Math.pow(tx - cp.x, 2.0) + Math.pow(ty - cp.y, 2.0) + Math.pow(tz - cp.z, 2.0));
      double horiz = Math.hypot(tx - cp.x, tz - cp.z);
      double[] bot = project(tx, w.y, tz, cp, yaw, pitch, focal, sw, sh);
      double[] top = project(tx, w.y + 60, tz, cp, yaw, pitch, focal, sw, sh);
      if (bot != null) {
         if (top == null) {
            top = new double[]{bot[0], -50.0, bot[2]};
         }

         double half = Math.max(3.0, Math.min(12.0, 0.5 * focal / bot[2]));
         if (Math.abs(top[0] - bot[0]) > 3.0) {
            line(g, bot[0], bot[1], top[0], top[1], (int)Math.max(4.0, half), Theme.alpha(col, 144));
            line(g, bot[0], bot[1], top[0], top[1], 2, Theme.alpha(16777215, 192));
         } else {
            int x = (int)Math.round(bot[0]);
            int ya = (int)Math.min(top[1], bot[1]);
            int yb = (int)Math.max(top[1], bot[1]);
            g.fillGradient((int)(x - half), Math.max(-10, ya), (int)(x + half), Math.min(sh + 10, yb), Theme.alpha(col, 32), Theme.alpha(col, 208));
            g.fillGradient(
               (int)(x - half / 3.0),
               Math.max(-10, ya),
               (int)(x + half / 3.0 + 1.0),
               Math.min(sh + 10, yb),
               Theme.alpha(16777215, 16),
               Theme.alpha(16777215, 160)
            );
            int span = Math.max(1, yb - ya);
            int ph = Math.max(4, span / 10);
            int py = yb - (int)(now / 5L % span);
            g.fillGradient(
               (int)(x - half), Math.max(-10, py - ph), (int)(x + half), Math.min(sh + 10, py), Theme.alpha(16777215, 0), Theme.alpha(16777215, 112)
            );
         }
      }

      double cx = sw / 2.0;
      double cy = sh / 2.0;
      double[] t = project(tx, ty, tz, cp, yaw, pitch, focal, sw, sh);
      double ex;
      double ey;
      if (t != null) {
         ex = t[0];
         ey = t[1];
      } else {
         double dx = tx - cp.x;
         double dz = tz - cp.z;
         double x1 = dx * Math.cos(yaw) + dz * Math.sin(yaw);
         double vx = x1 > 0.0 ? -1.0 : 1.0;
         ex = cx + vx * sw;
         ey = cy;
      }

      if (Math.hypot(ex - cx, ey - cy) > 12.0) {
         line(g, cx, cy, ex, ey, 4, Theme.alpha(col, 48));
         float wave = (float)(0.5 + 0.5 * Math.sin(now / 160.0));
         line(g, cx, cy, ex, ey, 2, Theme.alpha(Theme.mix(col, -1, wave * 0.4F), 208));
      }

      String txt;
      if (horiz < 1.6 && cp.y > ty) {
         txt = tr("§a▼ Hier graben", "§a▼ Dig here") + " §7" + Math.max(1L, Math.round(cp.y - ty)) + tr(" Blöcke tief", " blocks down");
      } else {
         txt = (Divan.candidates() == 1 ? tr("Schatz ", "Treasure ") : tr("Nächste Stelle ", "Nearest spot "))
            + "§f"
            + Math.round(dist)
            + "m"
            + (Divan.candidates() > 1 ? " §8(" + Divan.candidates() + ")" : "");
      }

      int tw = f.width(txt);
      int lx = (int)cx - tw / 2 - 5;
      int ly = (int)cy + 14;
      Theme.box(g, lx, ly, tw + 10, 13, Theme.alpha(-15789022, 208), Theme.alpha(col, 176));
      g.text(f, txt, lx + 5, ly + 3, col, false);
   }

   private static void line(GuiGraphicsExtractor g, double x0, double y0, double x1, double y1, int w, int col) {
      Minecraft mc = Minecraft.getInstance();
      double[] c = clip(x0, y0, x1, y1, -30.0, -30.0, mc.getWindow().getGuiScaledWidth() + 30, mc.getWindow().getGuiScaledHeight() + 30);
      if (c != null) {
         x0 = c[0];
         y0 = c[1];
         x1 = c[2];
         y1 = c[3];
         double len = Math.hypot(x1 - x0, y1 - y0);
         if (!(len < 1.0)) {
            int n = (int)Math.min(2500.0, len);
            int h = Math.max(0, w / 2);
            int lastX = Integer.MIN_VALUE;
            int lastY = Integer.MIN_VALUE;

            for (int i = 0; i <= n; i++) {
               int x = (int)Math.round(x0 + (x1 - x0) * i / n);
               int y = (int)Math.round(y0 + (y1 - y0) * i / n);
               if (x != lastX || y != lastY) {
                  lastX = x;
                  lastY = y;
                  if (x >= -30 && y >= -30 && x <= 6000 && y <= 6000) {
                     g.fill(x - h, y - h, x - h + Math.max(1, w), y - h + Math.max(1, w), col);
                  }
               }
            }
         }
      }
   }

   private static double[] clip(double x0, double y0, double x1, double y1, double minX, double minY, double maxX, double maxY) {
      double dx = x1 - x0;
      double dy = y1 - y0;
      double t0 = 0.0;
      double t1 = 1.0;
      double[] p = new double[]{-dx, dx, -dy, dy};
      double[] q = new double[]{x0 - minX, maxX - x0, y0 - minY, maxY - y0};

      for (int i = 0; i < 4; i++) {
         if (p[i] == 0.0) {
            if (q[i] < 0.0) {
               return null;
            }
         } else {
            double r = q[i] / p[i];
            if (p[i] < 0.0) {
               if (r > t1) {
                  return null;
               }

               if (r > t0) {
                  t0 = r;
               }
            } else {
               if (r < t0) {
                  return null;
               }

               if (r < t1) {
                  t1 = r;
               }
            }
         }
      }

      return new double[]{x0 + t0 * dx, y0 + t0 * dy, x0 + t1 * dx, y0 + t1 * dy};
   }

   private static String tr(String de, String en) {
      return Theme.tr(de, en);
   }

   private static double[] project(double wx, double wy, double wz, Vec3 cp, double yaw, double pitch, double focal, int sw, int sh) {
      double dx = wx - cp.x;
      double dy = wy - cp.y;
      double dz = wz - cp.z;
      double x1 = dx * Math.cos(yaw) + dz * Math.sin(yaw);
      double z1 = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
      double y2 = dy * Math.cos(pitch) + z1 * Math.sin(pitch);
      double z2 = z1 * Math.cos(pitch) - dy * Math.sin(pitch);
      return z2 <= 0.1 ? null : new double[]{sw / 2.0 - x1 / z2 * focal, sh / 2.0 - y2 / z2 * focal, z2};
   }

   private static void beam(GuiGraphicsExtractor g, WP w, Vec3 cp, double yaw, double pitch, double focal, int sw, int sh, int col, boolean done) {
      double[] bot = project(w.x + 0.5, w.y, w.z + 0.5, cp, yaw, pitch, focal, sw, sh);
      double[] top = project(w.x + 0.5, w.y + 80, w.z + 0.5, cp, yaw, pitch, focal, sw, sh);
      if (bot != null && top != null) {
         double half = Math.max(1.5, Math.min(14.0, 0.6 * focal / bot[2]));
         int x = (int)Math.round((bot[0] + top[0]) / 2.0);
         int y0 = (int)Math.min(top[1], bot[1]);
         int y1 = (int)Math.max(top[1], bot[1]);
         if (x >= -20 && x <= sw + 20 && y1 >= 0 && y0 <= sh) {
            int a = done ? 48 : (w.approx ? 56 : 112);
            if (w.approx) {
               half = Math.max(1.5, half * 0.5);
            }

            g.fillGradient((int)(x - half), Math.max(-10, y0), (int)(x + half), Math.min(sh + 10, y1), Theme.alpha(col, 0), Theme.alpha(col, a));
            g.fillGradient(
               (int)(x - half / 3.0),
               Math.max(-10, y0),
               (int)(x + half / 3.0 + 1.0),
               Math.min(sh + 10, y1),
               Theme.alpha(16777215, 0),
               Theme.alpha(16777215, a / 2)
            );
            int span = Math.max(1, y1 - y0);
            int py = y1 - (int)((System.currentTimeMillis() / 6L + w.x * 7L) % span);
            int ph = Math.max(4, span / 10);
            if (!done) {
               g.fillGradient(
                  (int)(x - half), Math.max(-10, py - ph), (int)(x + half), Math.min(sh + 10, py), Theme.alpha(16777215, 0), Theme.alpha(16777215, a)
               );
            }
         }
      }
   }

   private static void ring(GuiGraphicsExtractor g, int cx, int cy, float r, int color) {
      int n = Math.max(12, (int)(r * 2.2));

      for (int i = 0; i < n; i++) {
         double a = i * Math.PI * 2.0 / n;
         int px = (int)Math.round(cx + Math.cos(a) * r);
         int py = (int)Math.round(cy + Math.sin(a) * r);
         g.fill(px, py, px + 1, py + 1, color);
      }
   }

   private static void diamond(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
      for (int i = 0; i <= r; i++) {
         g.fill(cx - i, cy - r + i - 1, cx + i + 1, cy - r + i, -16316145);
      }

      for (int i = 0; i < r; i++) {
         g.fill(cx - i, cy - r + i, cx + i + 1, cy - r + i + 1, color);
         g.fill(cx - i, cy + r - i, cx + i + 1, cy + r - i + 1, color);
      }

      g.fill(cx - r, cy, cx + r + 1, cy + 1, color);
   }
}
