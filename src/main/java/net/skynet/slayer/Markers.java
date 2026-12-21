package net.skynet.slayer;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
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
      double fov = Math.toRadians(cam.getFov() > 1.0F ? cam.getFov() : ((Integer)mc.options.fov().get()).intValue());
      focal = sh / 2.0 / Math.tan(fov / 2.0);
      SW = sw;
      SH = sh;
   }

   /** Kamera für {@link #point} einmal pro Frame setzen. */
   public static void begin() {
      Minecraft mc = Minecraft.getInstance();
      camera(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
   }

   /**
    * Ziel markieren wie einen Miniboss: Linie vom Fadenkreuz, Lichtsäule und Schild (am Rand mit Pfeil, wenn außer Sicht).
    * Vorher {@link #begin()} aufrufen. Für andere Module (Pests, Sea Creatures …).
    */
   public static void point(GuiGraphicsExtractor g, double x, double y, double z, int col, String label, boolean tracer, boolean beam) {
      if (cp == null) {
         return;
      }
      if (beam) {
         beam(x, y, z, col, g);
      }
      if (tracer) {
         tracer(g, x, y, z, col);
      }
      if (label != null && !label.isEmpty()) {
         label(g, Minecraft.getInstance().font, x, y + 1.2, z, label, col, true);
      }
   }

   /** Goldene Linie vom Fadenkreuz zu jedem Special Zealot (wie bei Minibossen). */
   public static void zealots(GuiGraphicsExtractor g, java.util.List<? extends Entity> specials, float pt) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || specials.isEmpty()) {
         return;
      }
      camera(mc, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
      for (Entity e : specials) {
         if (!e.isRemoved()) {
            Vec3 p = e.getPosition(pt);
            tracer(g, p.x, p.y + e.getBbHeight() / 2.0F, p.z, 0xFFFFC020);
         }
      }
   }

   public static void draw(GuiGraphicsExtractor g, int sw, int sh, float pt) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         camera(mc, sw, sh);
         if (Config.D.xpTags && (Slayer.questActive || Slayer.recentlyActive()) && !Slayer.idle()) {
            headTags(g, mc, pt);
         }

         for (Entities.Target t : Entities.targets) {
            // Minibosse nur markieren, solange die eigene Quest läuft und zum Slayer passt.
            if (t.kind == Entities.Kind.MINIBOSS && !hunting(t)) {
               continue;
            }
            switch (t.kind) {
               case OWN_BOSS:
                  if (Config.D.markOwnBoss && !BlazeSolver.marks()) {
                     target(g, mc.font, t, pt, true);
                  }
                  break;
               case MINIBOSS:
                  if (Config.D.markMinibosses) {
                     target(g, mc.font, t, pt, true);
                  }
                  break;
               case OTHER_BOSS:
                  if (Config.D.markOtherBosses) {
                     target(g, mc.font, t, pt, false);
                  }
            }

            // Strahlen nur beim Grinden, nicht während oder nach dem eigenen Boss.
            if (t.kind == Entities.Kind.MINIBOSS && Config.D.minibossTracer && !t.mob.isRemoved()
               && Entities.ownBoss == null && Slayer.status == Slayer.Status.GRINDING) {
               Vec3 p = t.mob.getPosition(pt);
               double h = t.mob == t.stand ? -1.0 : t.mob.getBbHeight() / 2.0F;
               tracer(g, p.x, p.y + h, p.z, -43521);
            }
         }
      }
   }

   private static boolean hunting(Entities.Target t) {
      return Slayer.questActive && (Slayer.type == null || t.type == null || t.type == Slayer.type);
   }

   private static void tracer(GuiGraphicsExtractor g, double wx, double wy, double wz, int col) {
      double cx = SW / 2.0;
      double cy = SH / 2.0;
      double[] p = project(wx, wy, wz);
      double tx;
      double ty;
      if (p != null) {
         tx = p[0];
         ty = p[1];
      } else {
         double[] c = cam(wx, wy, wz);
         double vx = c[0] > 0.0 ? -1.0 : 1.0;
         double vy = -c[1] / Math.max(1.0, Math.abs(c[2]) + Math.abs(c[0]));
         double len = Math.max(Math.abs(vx) / (SW / 2.0), Math.abs(vy) / (SH / 2.0));
         tx = cx + vx / len;
         ty = cy + vy / len;
      }

      float pulse = (float)(0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 200.0));
      line2(g, cx, cy, tx, ty, 4, Theme.alpha(col, (int)(48.0F + 48.0F * pulse)));
      line2(g, cx, cy, tx, ty, 2, Theme.alpha(col, 224));
   }

   private static void target(GuiGraphicsExtractor g, Font f, Entities.Target t, float pt, boolean strong) {
      Entity e = t.mob;
      if (!e.isRemoved()) {
         Vec3 p = e.getPosition(pt);
         double hw = Math.max(0.35, e.getBbWidth() / 2.0 + 0.05);
         double h = e == t.stand ? 1.9 : e.getBbHeight() + 0.05;
         double y0 = e == t.stand ? p.y - 2.1 : p.y;
         double dist = Math.sqrt(Math.pow(p.x - cp.x, 2.0) + Math.pow(p.y - cp.y, 2.0) + Math.pow(p.z - cp.z, 2.0));
         if (!(dist > 96.0)) {
            int col = t.color();
            long now = System.currentTimeMillis();
            float pulse = (float)(0.5 + 0.5 * Math.sin(now / 220.0));
            boolean own = t.kind == Entities.Kind.OWN_BOSS;
            double[][] v = new double[][]{
               cam(p.x - hw, y0, p.z - hw),
               cam(p.x + hw, y0, p.z - hw),
               cam(p.x + hw, y0, p.z + hw),
               cam(p.x - hw, y0, p.z + hw),
               cam(p.x - hw, y0 + h, p.z - hw),
               cam(p.x + hw, y0 + h, p.z - hw),
               cam(p.x + hw, y0 + h, p.z + hw),
               cam(p.x - hw, y0 + h, p.z + hw)
            };
            int[][] edges = new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
            if (strong) {
               for (int[] k : edges) {
                  line3(g, v[k[0]], v[k[1]], own ? 6 : 4, Theme.alpha(col, (int)(34.0F + 48.0F * pulse)));
               }
            }

            for (int[] k : edges) {
               line3(g, v[k[0]], v[k[1]], strong ? 2 : 1, Theme.alpha(col, strong ? 240 : 144));
            }

            if (own && Config.D.beam) {
               beam(p.x, y0 + h, p.z, col, g);
            }

            if (Config.D.labels) {
               String txt;
               if (own) {
                  txt = Theme.tr("§6§lDEIN BOSS", "§6§lYOUR BOSS")
                     + (t.hp.isEmpty() ? "" : " §c" + t.hp)
                     + (t.timer.isEmpty() ? "" : " §e" + t.timer)
                     + " §8"
                     + Math.round(dist)
                     + "m";
               } else if (t.kind == Entities.Kind.MINIBOSS) {
                  txt = "§d§lMINIBOSS §r§f" + t.name + (t.hp.isEmpty() ? "" : " §c" + t.hp) + " §8" + Math.round(dist) + "m";
               } else {
                  txt = "§7" + t.name + (t.owner.isEmpty() ? "" : " §8(" + t.owner + ")");
               }

               label(g, f, p.x, y0 + h + (own ? 1.4 : 0.9), p.z, txt, col, own || t.kind == Entities.Kind.MINIBOSS);
            }
         }
      }
   }

   private static void headTags(GuiGraphicsExtractor g, Minecraft mc, float pt) {
      boolean firstPerson = mc.options.getCameraType().isFirstPerson();
      Font f = mc.font;

      for (Player p : mc.level.players()) {
         boolean self = p == mc.player;
         if ((!self || !firstPerson)
            && !p.isInvisible()
            && !p.isRemoved()
            && (self || mc.getConnection() != null && mc.getConnection().getPlayerInfo(p.getUUID()) != null)) {
            Vec3 pos = p.getPosition(pt);
            double d2 = Math.pow(pos.x - cp.x, 2.0) + Math.pow(pos.y - cp.y, 2.0) + Math.pow(pos.z - cp.z, 2.0);
            if (!(d2 > 576.0)) {
               SlayerType t = PlayerXp.doing(p);
               if (t != null) {
                  long xp = PlayerXp.xp(p, t);
                  if (xp > 0L) {
                     double[] s = project(pos.x, pos.y + p.getBbHeight() + 1.05, pos.z);
                     if (s != null) {
                        int lv = PlayerXp.level(t, xp);
                        long[] lvls = t.levels();
                        String txt = "§f" + t.mob + " §l" + lv + "§r §7" + Slayer.fmt(xp) + " XP";
                        int tw = f.width(txt);
                        int sx = (int)s[0];
                        int sy = (int)s[1];
                        if (sx >= -tw && sx <= SW + tw && sy >= -10 && sy <= SH + 10) {
                           int x0 = sx - tw / 2 - 5;
                           int y0 = sy - 13;
                           int w = tw + 10;
                           g.fill(x0, y0, x0 + w, y0 + 13, -1073017322);
                           g.fill(x0, y0, x0 + 2, y0 + 13, t.color);
                           double frac = 1.0;
                           if (lv < lvls.length) {
                              long lo = lv == 0 ? 0L : lvls[lv - 1];
                              long hi = lvls[lv];
                              frac = (double)(xp - lo) / Math.max(1L, hi - lo);
                           }

                           g.fill(x0, y0 + 12, x0 + w, y0 + 13, Theme.alpha(t.color, 64));
                           g.fill(x0, y0 + 12, x0 + (int)(w * Math.max(0.0, Math.min(1.0, frac))), y0 + 13, lv >= lvls.length ? -18905 : t.color);
                           g.text(f, txt, x0 + 6, y0 + 2, -1446409, false);
                        }
                     }
                  }
               }
            }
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

   private static void beam(double wx, double wy, double wz, int col, GuiGraphicsExtractor g) {
      double[] bot = project(wx, wy, wz);
      double[] top = project(wx, wy + 40.0, wz);
      if (bot != null) {
         if (top == null) {
            top = new double[]{bot[0], -50.0, bot[2]};
         }

         double half = Math.max(1.0, Math.min(5.0, 0.3 * focal / bot[2]));
         if (Math.abs(top[0] - bot[0]) > 3.0) {
            line2(g, bot[0], bot[1], top[0], top[1], (int)Math.max(2.0, half), Theme.alpha(col, 80));
            line2(g, bot[0], bot[1], top[0], top[1], 1, Theme.alpha(16777215, 144));
         } else {
            int x = (int)Math.round(bot[0]);
            int ya = (int)Math.min(top[1], bot[1]);
            int yb = (int)Math.max(top[1], bot[1]);
            if (x >= -20 && x <= SW + 20 && yb >= 0 && ya <= SH) {
               g.fillGradient((int)(x - half), Math.max(-10, ya), (int)(x + half), Math.min(SH + 10, yb), Theme.alpha(col, 0), Theme.alpha(col, 96));
               g.fillGradient(
                  (int)(x - half / 3.0),
                  Math.max(-10, ya),
                  (int)(x + half / 3.0 + 1.0),
                  Math.min(SH + 10, yb),
                  Theme.alpha(16777215, 0),
                  Theme.alpha(16777215, 56)
               );
            }
         }
      }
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
            g.fill(lx, ly, lx + tw + 8, ly + 11, edge ? -804581866 : -1610151665);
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
         float pulse = (float)(0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 250.0));
         diamond(g, ax, ay, 6 + (int)(pulse * 2.0F), Theme.alpha(col, 64));
         diamond(g, ax, ay, 4, col);
         String s = txt.replace("§l", "");
         g.text(f, s, Math.max(2, Math.min(SW - f.width(s) - 2, ax - f.width(s) / 2)), ay + 8, col, true);
      }
   }

   private static void diamond(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
      for (int i = 0; i < r; i++) {
         g.fill(cx - i, cy - r + i, cx + i + 1, cy - r + i + 1, color);
         g.fill(cx - i, cy + r - i, cx + i + 1, cy + r - i + 1, color);
      }

      g.fill(cx - r, cy, cx + r + 1, cy + 1, color);
   }
}
