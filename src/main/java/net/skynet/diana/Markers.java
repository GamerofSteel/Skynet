package net.skynet.diana;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class Markers {
   private static Vec3 cp;
   private static double yaw;
   private static double pitch;
   private static double focal;
   private static int SW;
   private static int SH;

   private Markers() {
   }

   private static void camera(Minecraft mc, int sw, int sh) {
      Camera cam = mc.gameRenderer.mainCamera();
      cp = cam.position();
      yaw = Math.toRadians(cam.yRot());
      pitch = Math.toRadians(cam.xRot());
      double fov = cam.getFov() > 1.0F ? cam.getFov() : mc.options.fov().get().intValue();
      focal = sh / 2.0 / Math.tan(Math.toRadians(fov) / 2.0);
      SW = sw;
      SH = sh;
   }

   public static void draw(GuiGraphicsExtractor g, int sw, int sh, float pt) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         camera(mc, sw, sh);
         if (Config.D.enabled) {
            if (Config.D.markMobs) {
               for (Mobs.Target t : Mobs.targets) {
                  mob(g, mc.font, t, pt);
               }
            }

            if (Burrows.active()) {
               Burrows.Target target = Burrows.target();
               Warps.Suggestion warp = Warps.current;

               for (Share.Waypoint w : Share.waypoints) {
                  BlockPos p = w.pos();
                  boolean main = target != null && target.kind() == 2 && target.pos().equals(p);
                  block(g, p, -43521, true);
                  beam(g, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, -43521, true);
                  long left = Math.max(0L, Config.D.shareSec - (System.currentTimeMillis() - w.at()) / 1000L);
                  label(
                     g,
                     mc.font,
                     p.getX() + 0.5,
                     p.getY() + 2.6,
                     p.getZ() + 0.5,
                     "§d§l" + w.mob() + " §r§7" + w.from() + dist(p) + " §8" + left + "s",
                     -43521,
                     main
                  );
               }

               if (Config.D.guide) {
                  for (Burrows.Found f : Burrows.found) {
                     boolean main = target != null && target.exact() && target.pos().equals(f.pos);
                     block(g, f.pos, f.kind.color, true);
                     beam(g, f.pos.getX() + 0.5, f.pos.getY() + 1, f.pos.getZ() + 0.5, f.kind.color, main);
                     label(
                        g, mc.font, f.pos.getX() + 0.5, f.pos.getY() + 2.2, f.pos.getZ() + 0.5, "§l" + f.kind.label() + "§r" + dist(f.pos), f.kind.color, main
                     );
                  }

                  for (Burrows.Guess gs : Burrows.guesses) {
                     BlockPos p = gs.pos();
                     boolean main = target != null && target.kind() == 1 && target.pos().equals(p);
                     boolean warpTarget = main && warp != null && Config.D.warpHelper;
                     int col = warpTarget ? -11141121 : gs.color;
                     block(g, p, col, false);
                     beam(g, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, col, main);
                     String name = gs.echo ? "Echo" : "Guess" + (gs.step > 1 ? " " + gs.step + "/" + Burrows.chainLen : "") + (gs.combined ? " §a✔" : gs.index() > 0 ? " §8#" + (gs.index() + 1) : "");
                     label(g, mc.font, p.getX() + 0.5, p.getY() + 2.2, p.getZ() + 0.5, (warpTarget ? "§b§l" : "§f§l") + name + "§r" + dist(p), col, main);
                     if (Config.D.showSubGuesses) {
                        for (BlockPos s : gs.subs()) {
                           if (!(s.distToCenterSqr(cp) > 48400.0)) {
                              block(g, s, -5592406, false);
                              label(g, mc.font, s.getX() + 0.5, s.getY() + 1.8, s.getZ() + 0.5, "§7?" + dist(s), -8947849, false);
                           }
                        }
                     }
                  }

                  if (target != null && Config.D.tracer) {
                     int lc = target.kind() == 2 ? -43521 : (warp != null && Config.D.warpHelper ? -11141121 : (target.exact() ? target.color() : -1));
                     tracer(g, target.pos().getX() + 0.5, target.pos().getY() + 1, target.pos().getZ() + 0.5, lc, target.exact() ? 2 : 1);
                  }
               }
            }
         }
      }
   }

   private static String dist(BlockPos p) {
      if (!Config.D.showDistance) {
         return "";
      }

      double d = Math.sqrt(p.distToCenterSqr(cp));
      return d > 5.0 ? " §e" + Math.round(d) + "m" : "";
   }

   private static void block(GuiGraphicsExtractor g, BlockPos p, int col, boolean exact) {
      double x0 = p.getX();
      double y0 = p.getY();
      double z0 = p.getZ();
      double x1 = x0 + 1.0;
      double y1 = y0 + 1.0;
      double z1 = z0 + 1.0;
      double[][] v = new double[][]{
         cam(x0, y0, z0), cam(x1, y0, z0), cam(x1, y0, z1), cam(x0, y0, z1), cam(x0, y1, z0), cam(x1, y1, z0), cam(x1, y1, z1), cam(x0, y1, z1)
      };
      int[][] edges = new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
      float pulse = (float)(0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 250.0));

      for (int[] k : edges) {
         if (exact) {
            line3(g, v[k[0]], v[k[1]], 5, Theme.alpha(col, (int)(32.0F + 48.0F * pulse)));
            line3(g, v[k[0]], v[k[1]], 2, Theme.alpha(col, 240));
         } else {
            for (int s = 0; s < 4; s += 2) {
               double a = s / 4.0;
               double b = (s + 1) / 4.0;
               double[] pa = lerp(v[k[0]], v[k[1]], a);
               double[] pb = lerp(v[k[0]], v[k[1]], b);
               line3(g, pa, pb, 2, Theme.alpha(col, 192));
            }
         }
      }
   }

   private static double[] lerp(double[] a, double[] b, double t) {
      return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
   }

   private static void mob(GuiGraphicsExtractor g, Font f, Mobs.Target t, float pt) {
      Entity e = t.mob();
      if (!e.isRemoved()) {
         Vec3 p = e.getPosition(pt);
         double dist = p.distanceTo(cp);
         if (!(dist > 80.0)) {
            double hw = Math.max(0.4, e.getBbWidth() / 2.0F + 0.05);
            double h = e.getBbHeight() + 0.05;
            int col = t.type().color;
            float pulse = (float)(0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 220.0));
            double[][] v = new double[][]{
               cam(p.x - hw, p.y, p.z - hw),
               cam(p.x + hw, p.y, p.z - hw),
               cam(p.x + hw, p.y, p.z + hw),
               cam(p.x - hw, p.y, p.z + hw),
               cam(p.x - hw, p.y + h, p.z - hw),
               cam(p.x + hw, p.y + h, p.z - hw),
               cam(p.x + hw, p.y + h, p.z + hw),
               cam(p.x - hw, p.y + h, p.z + hw)
            };
            int[][] edges = new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
            boolean rare = t.type().elusive();

            for (int[] k : edges) {
               line3(g, v[k[0]], v[k[1]], rare ? 6 : 4, Theme.alpha(col, (int)(34.0F + 48.0F * pulse)));
            }

            for (int[] k : edges) {
               line3(g, v[k[0]], v[k[1]], 2, Theme.alpha(col, 240));
            }

            if (rare) {
               beam(g, p.x, p.y + h, p.z, col);
            }

            label(
               g,
               f,
               p.x,
               p.y + h + 0.9,
               p.z,
               (rare ? "§d§l" : "§f") + t.name() + (t.hp().isEmpty() ? "" : " §c" + t.hp() + "❤") + " §8" + Math.round(dist) + "m",
               col,
               rare
            );
         }
      }
   }

   private static double[] cam(double wx, double wy, double wz) {
      double dx = wx - cp.x;
      double dy = wy - cp.y;
      double dz = wz - cp.z;
      double x1 = dx * Math.cos(yaw) + dz * Math.sin(yaw);
      double z1 = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
      double y2 = dy * Math.cos(pitch) + z1 * Math.sin(pitch);
      double z2 = z1 * Math.cos(pitch) - dy * Math.sin(pitch);
      return new double[]{x1, y2, z2};
   }

   private static double[] project(double wx, double wy, double wz) {
      double[] c = cam(wx, wy, wz);
      return c[2] <= 0.1 ? null : new double[]{SW / 2.0 - c[0] / c[2] * focal, SH / 2.0 - c[1] / c[2] * focal, c[2]};
   }

   private static void line3(GuiGraphicsExtractor g, double[] a, double[] b, int w, int col) {
      double near = 0.15;
      if (!(a[2] < near) || !(b[2] < near)) {
         if (a[2] < near) {
            double t = (near - a[2]) / (b[2] - a[2]);
            a = new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, near};
         }

         if (b[2] < near) {
            double t = (near - b[2]) / (a[2] - b[2]);
            b = new double[]{b[0] + (a[0] - b[0]) * t, b[1] + (a[1] - b[1]) * t, near};
         }

         line2(g, SW / 2.0 - a[0] / a[2] * focal, SH / 2.0 - a[1] / a[2] * focal, SW / 2.0 - b[0] / b[2] * focal, SH / 2.0 - b[1] / b[2] * focal, w, col);
      }
   }

   private static void line2(GuiGraphicsExtractor g, double x0, double y0, double x1, double y1, int w, int col) {
      double[] c = clip(x0, y0, x1, y1, -20.0, -20.0, SW + 20, SH + 20);
      if (c != null) {
         x0 = c[0];
         y0 = c[1];
         x1 = c[2];
         y1 = c[3];
         int h = w / 2;
         double dx = x1 - x0;
         double dy = y1 - y0;
         boolean flat = Math.abs(dx) >= Math.abs(dy);
         int n = (int)Math.min(3000L, Math.max(1L, Math.round(flat ? Math.abs(dx) : Math.abs(dy))));
         int runStart = 0;
         int runMinor = Integer.MIN_VALUE;

         for (int i = 0; i <= n + 1; i++) {
            int major;
            int minor;
            if (i <= n) {
               double t = (double)i / n;
               major = (int)Math.round(flat ? x0 + dx * t : y0 + dy * t);
               minor = (int)Math.round(flat ? y0 + dy * t : x0 + dx * t);
            } else {
               major = Integer.MAX_VALUE;
               minor = -2147483647;
            }

            if (minor != runMinor) {
               if (runMinor != Integer.MIN_VALUE) {
                  int a = runStart;
                  int b = (int)Math.round(flat ? x0 + dx * Math.min(1.0, (double)(i - 1) / n) : y0 + dy * Math.min(1.0, (double)(i - 1) / n));
                  int lo = Math.min(a, b);
                  int hi = Math.max(a, b);
                  if (flat) {
                     g.fill(lo - h, runMinor - h, hi - h + w, runMinor - h + w, col);
                  } else {
                     g.fill(runMinor - h, lo - h, runMinor - h + w, hi - h + w, col);
                  }
               }

               runMinor = minor;
               runStart = major;
            }
         }
      }
   }

   private static double[] clip(double x0, double y0, double x1, double y1, double minX, double minY, double maxX, double maxY) {
      double t0 = 0.0;
      double t1 = 1.0;
      double dx = x1 - x0;
      double dy = y1 - y0;
      double[] p = new double[]{-dx, dx, -dy, dy};
      double[] q = new double[]{x0 - minX, maxX - x0, y0 - minY, maxY - y0};

      for (int i = 0; i < 4; i++) {
         if (p[i] == 0.0) {
            if (q[i] < 0.0) {
               return null;
            }
         } else {
            double t = q[i] / p[i];
            if (p[i] < 0.0) {
               if (t > t1) {
                  return null;
               }

               if (t > t0) {
                  t0 = t;
               }
            } else {
               if (t < t0) {
                  return null;
               }

               if (t < t1) {
                  t1 = t;
               }
            }
         }
      }

      return new double[]{x0 + dx * t0, y0 + dy * t0, x0 + dx * t1, y0 + dy * t1};
   }

   private static void beam(GuiGraphicsExtractor g, double wx, double wy, double wz, int col, boolean always) {
      if (Config.D.beam) {
         double dx = wx - cp.x;
         double dz = wz - cp.z;
         if (!(dx * dx + dz * dz < Config.D.beamFrom * Config.D.beamFrom)) {
            if (always || !(dx * dx + dz * dz > 62500.0)) {
               beam(g, wx, wy, wz, col);
            }
         }
      }
   }

   private static void beam(GuiGraphicsExtractor g, double wx, double wy, double wz, int col) {
      if (Config.D.beam) {
         double[] bot = project(wx, wy, wz);
         double[] top = project(wx, wy + 60.0, wz);
         if (bot != null) {
            if (top == null) {
               top = new double[]{bot[0], -50.0, bot[2]};
            }

            double half = Math.max(1.5, Math.min(6.0, 0.35 * focal / bot[2]));
            if (Math.abs(top[0] - bot[0]) > 3.0) {
               line2(g, bot[0], bot[1], top[0], top[1], (int)Math.max(2.0, half), Theme.alpha(col, 96));
            } else {
               int x = (int)Math.round(bot[0]);
               int ya = (int)Math.min(top[1], bot[1]);
               int yb = (int)Math.max(top[1], bot[1]);
               if (x >= -20 && x <= SW + 20 && yb >= 0 && ya <= SH) {
                  g.fillGradient((int)(x - half), Math.max(-10, ya), (int)(x + half), Math.min(SH + 10, yb), Theme.alpha(col, 0), Theme.alpha(col, 112));
                  g.fillGradient(
                     (int)(x - half / 3.0),
                     Math.max(-10, ya),
                     (int)(x + half / 3.0 + 1.0),
                     Math.min(SH + 10, yb),
                     Theme.alpha(16777215, 0),
                     Theme.alpha(16777215, 64)
                  );
               }
            }
         }
      }
   }

   private static void tracer(GuiGraphicsExtractor g, double wx, double wy, double wz, int col, int w) {
      double[] t = cam(wx, wy, wz);
      double sx;
      double sy;
      if (t[2] > 0.15) {
         sx = SW / 2.0 - t[0] / t[2] * focal;
         sy = SH / 2.0 - t[1] / t[2] * focal;
      } else {
         double vx = -t[0];
         double vy = -t[1];
         double m = Math.max(1.0E-6, Math.max(Math.abs(vx), Math.abs(vy)));
         sx = SW / 2.0 + vx / m * SW;
         sy = SH / 2.0 + vy / m * SH;
      }

      line2(g, SW / 2.0, SH / 2.0, sx, sy, w, Theme.alpha(col, 176));
   }

   private static void label(GuiGraphicsExtractor g, Font f, double wx, double wy, double wz, String txt, int col, boolean edge) {
      double[] p = project(wx, wy, wz);
      if (p != null) {
         int sx = (int)p[0];
         int sy = (int)p[1];
         if (sx > 4 && sx < SW - 4 && sy > 4 && sy < SH - 4) {
            int tw = f.width(txt);
            int lx = sx - tw / 2 - 4;
            int ly = sy - 12;
            g.fill(lx, ly, lx + tw + 8, ly + 11, -804581866);
            g.fill(lx, ly + 10, lx + tw + 8, ly + 11, Theme.alpha(col, 255));
            g.text(f, txt, lx + 4, ly + 2, -1446409, false);
            return;
         }
      }

      if (edge) {
         double[] c = cam(wx, wy, wz);
         double vx = -c[0];
         double vy = -c[1];
         if (c[2] <= 0.1) {
            vx = c[0] > 0.0 ? -1.0 : 1.0;
            vy = 0.0;
         } else {
            vx /= c[2];
            vy /= c[2];
         }

         double len = Math.max(1.0E-6, Math.max(Math.abs(vx) / (SW / 2.0 - 22.0), Math.abs(vy) / (SH / 2.0 - 22.0)));
         int ax = (int)(SW / 2.0 + vx / len);
         int ay = (int)(SH / 2.0 + vy / len);

         for (int i = 0; i < 5; i++) {
            g.fill(ax - i, ay - 5 + i, ax + i + 1, ay - 4 + i, col);
            g.fill(ax - i, ay + 5 - i, ax + i + 1, ay + 6 - i, col);
         }

         String s = txt.replace("§l", "");
         g.text(f, s, Math.max(2, Math.min(SW - f.width(s) - 2, ax - f.width(s) / 2)), ay + 8, col, true);
      }
   }
}
