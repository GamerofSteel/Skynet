package net.skynet.dungeons;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class Markers {
   private static Vec3 cp;
   private static double yaw;
   private static double pitch;
   private static double focal;
   private static int SW;
   private static int SH;
   public static final int WITHER_GREEN = -12723068;

   private Markers() {
   }

   private static void camera(Minecraft mc, int sw, int sh) {
      Camera cam = mc.gameRenderer.mainCamera();
      cp = cam.position();
      yaw = Math.toRadians(cam.yRot());
      pitch = Math.toRadians(cam.xRot());
      double fov = Math.toRadians(cam.getFov() > 1.0F ? cam.getFov() : mc.options.fov().get().intValue());
      focal = sh / 2.0 / Math.tan(fov / 2.0);
      SW = sw;
      SH = sh;
   }

   private static double[] project(double wx, double wy, double wz) {
      double dx = wx - cp.x;
      double dy = wy - cp.y;
      double dz = wz - cp.z;
      double x1 = dx * Math.cos(yaw) + dz * Math.sin(yaw);
      double z1 = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
      double y2 = dy * Math.cos(pitch) + z1 * Math.sin(pitch);
      double z2 = z1 * Math.cos(pitch) - dy * Math.sin(pitch);
      return z2 <= 0.1 ? null : new double[]{SW / 2.0 - x1 / z2 * focal, SH / 2.0 - y2 / z2 * focal, z2, x1, y2};
   }

   public static void draw(GuiGraphicsExtractor g, int sw, int sh) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && Dungeon.inDungeon) {
         camera(mc, sw, sh);
         boolean showPath = Config.D.bloodPath && (!Config.D.hidePathWhenOpen || !Dungeon.bloodEntered) && !Dungeon.inBoss;
         if (showPath) {
            path(g);
         }

         if (Config.D.puzzles) {
            Puzzles.draw(g, mc.font);
         }

         if (Config.D.puzzles && Dungeon.inBoss) {
            try {
               Livid.draw(g, mc.font);
            } catch (Exception var18) {
            }
         }

         Extras.draw(g, mc.font);
         if (!Dungeon.inBoss) {
            if (Config.D.witherDoorGlow) {
               List<Doors.Door> ws = new ArrayList<>(Doors.wither);
               ws.removeIf(dx -> Math.pow(dx.cx() - cp.x, 2.0) + Math.pow(dx.cz() - cp.z, 2.0) > 6400.0);
               ws.sort(
                  (a, bx) -> Double.compare(
                     Math.pow(a.cx() - cp.x, 2.0) + Math.pow(a.cz() - cp.z, 2.0), Math.pow(bx.cx() - cp.x, 2.0) + Math.pow(bx.cz() - cp.z, 2.0)
                  )
               );
               List<double[]> pp = DungeonMap.pathPoints;
               boolean first = true;

               for (int i = 0; i < Math.min(6, ws.size()); i++) {
                  Doors.Door d = ws.get(i);
                  boolean onPath = pp.size() >= 2 && distToPath(pp, d.cx(), d.cz()) < 4.0;
                  if (onPath || pp.size() < 2 && i == 0) {
                     door(g, mc.font, d, -12723068, first ? 2 : 1);
                     first = false;
                  } else {
                     door(g, mc.font, d, -12723068, 0);
                  }
               }
            }

            Doors.Door bd = Doors.blood;
            if (Config.D.bloodDoorGlow && bd != null && !Dungeon.bloodEntered) {
               door(g, mc.font, bd, -1750963, 2);
            }
         }

         if (Config.D.secrets) {
            Secrets.Secret next = Secrets.nearest();
            if (next != null) {
               if (Config.D.secretBeam) {
                  beam(next.lx(), next.ly() - 0.5, next.lz(), next.kind().color, g);
               }

               boolean walk = Config.D.secretNav && Nav.found && Nav.route.size() > 1;
               if (walk) {
                  route(g, Nav.route, next.kind().color);
               }

               if (Config.D.secretTracer && !walk) {
                  tracer(g, next.lx(), next.ly(), next.lz(), next.kind().color);
               }
            }

            List<Secrets.Secret> l = Secrets.list;
            Secrets.Secret after = null;

            for (Secrets.Secret s : l) {
               if (s != next && s.order() > 0 && !s.gone()) {
                  after = s;
                  break;
               }
            }

            if (!Config.D.secretBoxes) {
               if (next != null && next.ent() == null && next.pos() != null) {
                  BlockPos bp = next.kind() == Secrets.Kind.LEVER ? Secrets.leverAt(mc, next.pos()) : next.pos();
                  float pl = (float)(0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 220.0));
                  outline(
                     g,
                     bp.getX() - 0.02,
                     bp.getY() - 0.02,
                     bp.getZ() - 0.02,
                     bp.getX() + 1.02,
                     bp.getY() + 1.02,
                     bp.getZ() + 1.02,
                     Theme.alpha(next.kind().color, (int)(160.0F + 95.0F * pl))
                  );
                  ring(g, bp.getX() + 0.5, bp.getY() + 0.02, bp.getZ() + 0.5, next.kind().color);
               } else if (next != null) {
                  ring(g, next.lx(), next.ly() - 0.45, next.lz(), next.kind().color);
               }
            }

            if (next != null && after != null && !Config.D.secretBoxes) {
               line3(g, cam(next.lx(), next.ly(), next.lz()), cam(after.lx(), after.ly(), after.lz()), 1, Theme.alpha(after.kind().color, 96));
            }

            int n = 0;

            for (Secrets.Secret s : l) {
               if (!s.gone() && (!s.collected() || Config.D.showCollected && !Config.D.secretBoxes)) {
                  if (n++ >= 16) {
                     break;
                  }

                  double d = Math.sqrt(Math.pow(s.lx() - cp.x, 2.0) + Math.pow(s.ly() - cp.y, 2.0) + Math.pow(s.lz() - cp.z, 2.0));
                  int col = s.collected() ? Theme.alpha(s.kind().color, 112) : s.kind().color;
                  if (Config.D.secretBoxes) {
                     int bc = boxColor(s.kind());
                     boxOf(g, mc, s, s.collected() ? Theme.alpha(bc, 80) : bc);
                     double[] t = top(mc, s);
                     tag(g, mc.font, t[0], t[1], t[2], (s.order() > 0 ? s.order() + " - " : "") + s.kind().label, "§e" + Math.round(d) + "m");
                  } else if (s == next) {
                     String txt = kindName(s.kind()) + (!s.name().isBlank() && !s.name().equalsIgnoreCase(s.kind().label) ? " §7" + s.name() : "");
                     int left = 0;

                     for (Secrets.Secret o : l) {
                        if (!o.gone() && !o.collected()) {
                           left++;
                        }
                     }

                     badge(g, mc.font, s.lx(), s.ly(), s.lz(), txt, "§f" + Math.round(d) + "m §8· §7" + left + Theme.tr(" offen", " left"), col);
                  } else if (s != after && (!(d < 4.0) || s.collected())) {
                     dot(g, s.lx(), s.ly(), s.lz(), col);
                  } else {
                     marker(
                        g,
                        mc.font,
                        s.lx(),
                        s.ly(),
                        s.lz(),
                        "§7" + Theme.tr("danach: ", "then: ") + kindName(s.kind()) + " §8" + Math.round(d) + "m",
                        Theme.alpha(col, 160),
                        false,
                        false
                     );
                  }
               }
            }
         }

         if (showPath) {
            double[] b = DungeonMap.bloodCenter();
            if (b != null) {
               double d = Math.hypot(b[0] - mc.player.getX(), b[1] - mc.player.getZ());
               String wd = DungeonMap.witherDoorsOnPath > 0 ? " §8· §7" + DungeonMap.witherDoorsOnPath + " Wither" : "";
               marker(g, mc.font, b[0], 72.0, b[1], "§c§lBLOOD §r§7" + Math.round(d) + "m" + wd, -1750963, true, false);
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

   private static void door(GuiGraphicsExtractor g, Font f, Doors.Door d, int col, int level) {
      long now = System.currentTimeMillis();
      float pulse = (float)(0.5 + 0.5 * Math.sin(now / 260.0));
      double x0 = d.minX();
      double y0 = d.minY();
      double z0 = d.minZ();
      double x1 = d.maxX() + 1;
      double y1 = d.maxY() + 1;
      double z1 = d.maxZ() + 1;
      double dist = Math.sqrt(Math.pow(d.cx() - cp.x, 2.0) + Math.pow(d.cy() - cp.y, 2.0) + Math.pow(d.cz() - cp.z, 2.0));
      double[][] v = new double[][]{
         cam(x0, y0, z0), cam(x1, y0, z0), cam(x1, y0, z1), cam(x0, y0, z1), cam(x0, y1, z0), cam(x1, y1, z0), cam(x1, y1, z1), cam(x0, y1, z1)
      };
      int[][] e = new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
      if (level == 0) {
         for (int[] k : e) {
            line3(g, v[k[0]], v[k[1]], 1, Theme.alpha(col, 69));
         }
      } else if (Config.D.secretBoxes) {
         fillBox(g, x0 - 0.02, y0 - 0.02, z0 - 0.02, x1 + 0.02, y1 + 0.02, z1 + 0.02, col);
         if (level == 2 && Config.D.secretBeam) {
            beam(d.cx(), y1, d.cz(), col, g);
         }

         tag(g, f, d.cx(), y1 + 0.4, d.cz(), d.blood() ? "Blood Door" : "Wither Door", "§e" + Math.round(dist) + "m");
      } else {
         int glowA = (int)(38.0F + 38.0F * pulse);
         int core = dist < 30.0 ? 2 : 1;

         for (int[] k : e) {
            line3(g, v[k[0]], v[k[1]], core + 3, Theme.alpha(col, glowA));
         }

         for (int[] k : e) {
            line3(g, v[k[0]], v[k[1]], core, Theme.alpha(col, 240));
         }

         String name = d.blood() ? Theme.tr("§c§lBLOOD-TÜR", "§c§lBLOOD DOOR") : Theme.tr("§2§lWITHER-TÜR", "§2§lWITHER DOOR");
         if (level == 2) {
            beam(d.cx(), y1, d.cz(), col, g);
            String hint = !d.blood() && !Dungeon.bloodOpened ? Theme.tr(" §8· §7Schlüssel nötig", " §8· §7needs key") : "";
            marker(g, f, d.cx(), y1 + 1.2, d.cz(), "§e➜ " + name + " §r§7" + Math.round(dist) + "m" + hint, col, true, true);
         } else if (dist < 40.0) {
            marker(g, f, d.cx(), y1 + 0.8, d.cz(), name + " §r§8" + Math.round(dist) + "m", Theme.alpha(col, 160), false, false);
         }
      }
   }

   private static double distToPath(List<double[]> pts, double x, double z) {
      double best = Double.MAX_VALUE;

      for (int i = 1; i < pts.size(); i++) {
         double[] a = pts.get(i - 1);
         double[] b = pts.get(i);
         double vx = b[0] - a[0];
         double vz = b[1] - a[1];
         double l2 = vx * vx + vz * vz;
         double t = l2 < 1.0E-9 ? 0.0 : Math.max(0.0, Math.min(1.0, ((x - a[0]) * vx + (z - a[1]) * vz) / l2));
         best = Math.min(best, Math.hypot(a[0] + vx * t - x, a[1] + vz * t - z));
      }

      return best;
   }

   private static String kindName(Secrets.Kind k) {
      return switch (k) {
         case CHEST -> Theme.tr("§6Truhe", "§6Chest");
         case MIMIC -> Theme.tr("§cMimic?", "§cMimic?");
         case ESSENCE -> "§dWither Essence";
         case KEY -> Theme.tr("§cSchlüssel", "§cKey");
         case ITEM -> "§bItem";
         case BAT -> "§6Bat";
         case SKULL -> Theme.tr("§7Kopf", "§7Skull");
         case ENTRANCE -> Theme.tr("§aEingang", "§aEntrance");
         case SUPERBOOM -> Theme.tr("§6Superboom-Wand", "§6Superboom wall");
         case STONK -> Theme.tr("§7Stonk (abbauen)", "§7Stonk (mine)");
         case LEVER -> Theme.tr("§e§lHEBEL umlegen", "§e§lFLIP LEVER");
         case AOTV -> "§bAOTV";
         case PEARL -> Theme.tr("§3Perle", "§3Pearl");
      };
   }

   static void beamTo(GuiGraphicsExtractor g, double wx, double wy, double wz, int col) {
      beam(wx, wy, wz, col, g);
   }

   static void tracerTo(GuiGraphicsExtractor g, double wx, double wy, double wz, int col) {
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

      line2(g, SW / 2.0, SH / 2.0, sx, sy, 3, Theme.alpha(col, 85));
      line2(g, SW / 2.0, SH / 2.0, sx, sy, 1, Theme.alpha(col, 224));
   }

   private static void beam(double wx, double wy, double wz, int col, GuiGraphicsExtractor g) {
      double[] bot = project(wx, wy, wz);
      double[] top = project(wx, wy + 60.0, wz);
      if (bot != null) {
         if (top == null) {
            top = new double[]{bot[0], -50.0, bot[2]};
         }

         double half = Math.max(1.0, Math.min(5.0, 0.3 * focal / bot[2]));
         int x = (int)Math.round(bot[0]);
         int ya = (int)Math.min(top[1], bot[1]);
         int yb = (int)Math.max(top[1], bot[1]);
         if (x >= -20 && x <= SW + 20 && yb >= 0 && ya <= SH) {
            if (Math.abs(top[0] - bot[0]) > 3.0) {
               line2(g, bot[0], bot[1], top[0], top[1], (int)Math.max(2.0, half), Theme.alpha(col, 80));
               line2(g, bot[0], bot[1], top[0], top[1], 1, Theme.alpha(16777215, 144));
            } else {
               g.fillGradient((int)(x - half), Math.max(-10, ya), (int)(x + half), Math.min(SH + 10, yb), Theme.alpha(col, 0), Theme.alpha(col, 96));
               g.fillGradient(
                  (int)(x - half / 3.0),
                  Math.max(-10, ya),
                  (int)(x + half / 3.0 + 1.0),
                  Math.min(SH + 10, yb),
                  Theme.alpha(16777215, 0),
                  Theme.alpha(16777215, 56)
               );
               int span = Math.max(1, yb - ya);
               int ph = Math.max(4, span / 10);
               int py = yb - (int)(System.currentTimeMillis() / 6L % span);
               g.fillGradient(
                  (int)(x - half), Math.max(-10, py - ph), (int)(x + half), Math.min(SH + 10, py), Theme.alpha(16777215, 0), Theme.alpha(16777215, 64)
               );
            }
         }
      }
   }

   private static void tracer(GuiGraphicsExtractor g, double wx, double wy, double wz, int col) {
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

      line2(g, SW / 2.0, SH / 2.0, sx, sy, 1, Theme.alpha(col, 144));
   }

   private static void route(GuiGraphicsExtractor g, List<double[]> pts, int col) {
      long now = System.currentTimeMillis();
      int cut = 0;
      double best = Double.MAX_VALUE;

      for (int i = 0; i < Math.min(14, pts.size() - 1); i++) {
         double[] q = pts.get(i);
         double dd = Math.pow(q[0] - cp.x, 2.0) + Math.pow(q[2] - cp.z, 2.0) + Math.pow(q[1] - (cp.y - 1.6), 2.0) * 0.5;
         if (dd < best) {
            best = dd;
            cut = i;
         }
      }

      List<double[]> rest = new ArrayList<>();
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         rest.add(new double[]{mc.player.getX(), mc.player.getY() + 0.05, mc.player.getZ()});
      }

      rest.addAll(pts.subList(Math.min(cut + 1, pts.size() - 1), pts.size()));
      pts = rest;
      List<double[]> s = new ArrayList<>();

      for (double[] p : pts) {
         if (s.size() >= 2) {
            double[] a = s.get(s.size() - 2);
            double[] b = s.get(s.size() - 1);
            double ux = b[0] - a[0];
            double uy = b[1] - a[1];
            double uz = b[2] - a[2];
            double vx = p[0] - b[0];
            double vy = p[1] - b[1];
            double vz = p[2] - b[2];
            double cr = Math.abs(ux * vz - uz * vx) + Math.abs(uy * vx - ux * vy) + Math.abs(uy * vz - uz * vy);
            if (cr < 1.0E-6) {
               s.set(s.size() - 1, p);
               continue;
            }
         }

         s.add(p);
      }

      double run = 0.0;

      for (int i = 1; i < s.size(); i++) {
         double[] a = s.get(i - 1);
         double[] b = s.get(i);
         double seg = Math.sqrt(Math.pow(b[0] - a[0], 2.0) + Math.pow(b[1] - a[1], 2.0) + Math.pow(b[2] - a[2], 2.0));
         double[] ca = cam(a[0], a[1], a[2]);
         double[] cb = cam(b[0], b[1], b[2]);
         double fade = Math.max(0.45, 1.0 - run / 40.0);
         line3(g, ca, cb, 5, Theme.alpha(col, (int)(38.0 * fade)));
         double wave = 0.5 + 0.5 * Math.sin(run * 0.9 - now / 120.0);
         line3(g, ca, cb, 2, Theme.alpha(wave > 0.85 ? 16777215 : col, (int)(224.0 * fade)));
         run += seg;
      }

      double acc = 0.0;
      double next = 2.5;

      for (int i = 1; i < s.size(); i++) {
         double[] a0 = s.get(i - 1);
         double[] b0 = s.get(i);

         double sl;
         for (sl = Math.hypot(b0[0] - a0[0], b0[2] - a0[2]); next < acc + sl && sl > 1.0E-6; next += 3.5) {
            double t = (next - acc) / sl;
            double[] b = new double[]{a0[0] + (b0[0] - a0[0]) * t, a0[1] + (b0[1] - a0[1]) * t, a0[2] + (b0[2] - a0[2]) * t};
            double dx = (b0[0] - a0[0]) / sl;
            double dz = (b0[2] - a0[2]) / sl;
            double[] tip = new double[]{b[0], b[1], b[2]};
            double[] l1 = new double[]{b[0] - dx * 0.45 - dz * 0.3, b[1], b[2] - dz * 0.45 + dx * 0.3};
            double[] r1 = new double[]{b[0] - dx * 0.45 + dz * 0.3, b[1], b[2] - dz * 0.45 - dx * 0.3};
            line3(g, cam(l1[0], l1[1], l1[2]), cam(tip[0], tip[1], tip[2]), 2, Theme.alpha(16777215, 128));
            line3(g, cam(r1[0], r1[1], r1[2]), cam(tip[0], tip[1], tip[2]), 2, Theme.alpha(16777215, 128));
         }

         acc += sl;
      }
   }

   private static void path(GuiGraphicsExtractor g) {
      List<double[]> pts = DungeonMap.pathPoints;
      if (pts.size() >= 2) {
         long now = System.currentTimeMillis();
         double run = 0.0;
         double y = 69.15;

         for (int i = 1; i < pts.size(); i++) {
            double[] a = pts.get(i - 1);
            double[] b = pts.get(i);
            double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
            int steps = Math.max(1, (int)(len / 1.6));

            for (int k = 0; k < steps; k++) {
               double t = (double)k / steps;
               double x = a[0] + (b[0] - a[0]) * t;
               double z = a[1] + (b[1] - a[1]) * t;
               double dist = run + len * t;
               double[] p = project(x, y, z);
               if (p != null && !(p[2] > 90.0)) {
                  int sx = (int)p[0];
                  int sy = (int)p[1];
                  if (sx >= -4 && sy >= -4 && sx <= SW + 4 && sy <= SH + 4) {
                     double wave = 0.5 + 0.5 * Math.sin(dist * 0.55 - now / 140.0);
                     int r = (int)Math.max(1.0, Math.min(4.0, 9.0 / Math.max(1.5, p[2] / 3.0)));
                     int a2 = (int)(112.0 + 143.0 * wave);
                     g.fill(sx - r, sy - r / 2 - 1, sx + r + 1, sy + r / 2 + 1, Theme.alpha(-1750963, a2 / 3));
                     g.fill(sx - r / 2, sy - r / 2, sx + r / 2 + 1, sy + r / 2 + 1, Theme.alpha(wave > 0.8 ? -10390 : -1750963, a2));
                  }
               }
            }

            run += len;
         }
      }
   }

   static void outline(GuiGraphicsExtractor g, double x0, double y0, double z0, double x1, double y1, double z1, int col) {
      double[][] v = new double[][]{
         cam(x0, y0, z0), cam(x1, y0, z0), cam(x1, y0, z1), cam(x0, y0, z1), cam(x0, y1, z0), cam(x1, y1, z0), cam(x1, y1, z1), cam(x0, y1, z1)
      };
      int[][] e = new int[][]{{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};

      for (int[] k : e) {
         line3(g, v[k[0]], v[k[1]], 4, Theme.alpha(col, 48));
      }

      for (int[] k : e) {
         line3(g, v[k[0]], v[k[1]], 2, Theme.alpha(col, 240));
      }
   }

   static void fillBox(GuiGraphicsExtractor g, double x0, double y0, double z0, double x1, double y1, double z1, int col) {
      double[][] w = new double[][]{{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}};
      double[][] p = new double[8][];

      for (int i = 0; i < 8; i++) {
         p[i] = project(w[i][0], w[i][1], w[i][2]);
         if (p[i] == null) {
            outline(g, x0, y0, z0, x1, y1, z1, col);
            return;
         }
      }

      double[][] h = hull(p);
      double ymin = 1.0E9;
      double ymax = -1.0E9;
      double xmin = 1.0E9;
      double xmax = -1.0E9;

      for (double[] q : h) {
         ymin = Math.min(ymin, q[1]);
         ymax = Math.max(ymax, q[1]);
         xmin = Math.min(xmin, q[0]);
         xmax = Math.max(xmax, q[0]);
      }

      if (!(xmax < 0.0) && !(xmin > SW) && !(ymax < 0.0) && !(ymin > SH)) {
         if (h.length >= 3) {
            float[] xs = new float[h.length];
            float[] ys = new float[h.length];

            for (int i = 0; i < h.length; i++) {
               xs[i] = (float)h[h.length - 1 - i][0];
               ys[i] = (float)h[h.length - 1 - i][1];
            }

            int bx = (int)Math.floor(xmin);
            int by = (int)Math.floor(ymin);
            g.guiRenderState
               .addGuiElement(
                  new Markers.Poly(
                     new Matrix3x2f(g.pose()),
                     xs,
                     ys,
                     Theme.alpha(col, 180),
                     g.scissorStack.peek(),
                     new ScreenRectangle(bx, by, Math.max(1, (int)Math.ceil(xmax) - bx), Math.max(1, (int)Math.ceil(ymax) - by))
                  )
               );
         }
      }
   }

   private static double[][] hull(double[][] p) {
      double[][] s = (double[][])p.clone();
      Arrays.sort(s, (a, b) -> a[0] != b[0] ? Double.compare(a[0], b[0]) : Double.compare(a[1], b[1]));
      double[][] h = new double[16][];
      int k = 0;

      for (int i = 0; i < s.length; i++) {
         while (k >= 2 && cross(h[k - 2], h[k - 1], s[i]) <= 0.0) {
            k--;
         }

         h[k++] = s[i];
      }

      int i = s.length - 2;
      int t = k + 1;

      while (i >= 0) {
         while (k >= t && cross(h[k - 2], h[k - 1], s[i]) <= 0.0) {
            k--;
         }

         h[k++] = s[i];
         i--;
      }

      return Arrays.copyOf(h, Math.max(1, k - 1));
   }

   private static double cross(double[] o, double[] a, double[] b) {
      return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0]);
   }

   private static int boxColor(Secrets.Kind k) {
      return switch (k) {
         case CHEST -> -14494746;
         default -> k.color;
         case ESSENCE, SKULL -> -8133;
         case ENTRANCE -> -12852406;
         case SUPERBOOM -> -53200;
      };
   }

   private static void boxOf(GuiGraphicsExtractor g, Minecraft mc, Secrets.Secret s, int col) {
      if (s.ent() != null && !s.ent().isRemoved()) {
         AABB b = s.ent().getBoundingBox().inflate(0.05);
         fillBox(g, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, col);
      } else if (s.pos() != null) {
         BlockPos bp = s.kind() == Secrets.Kind.LEVER ? Secrets.leverAt(mc, s.pos()) : s.pos();
         fillBox(g, bp.getX(), bp.getY(), bp.getZ(), bp.getX() + 1, bp.getY() + 1, bp.getZ() + 1, col);
      } else {
         fillBox(g, s.x() - 0.5, s.y() - 0.5, s.z() - 0.5, s.x() + 0.5, s.y() + 0.5, s.z() + 0.5, col);
      }
   }

   private static double[] top(Minecraft mc, Secrets.Secret s) {
      if (s.ent() != null && !s.ent().isRemoved()) {
         return new double[]{s.ent().getX(), s.ent().getBoundingBox().maxY + 0.15, s.ent().getZ()};
      } else {
         return s.pos() != null ? new double[]{s.pos().getX() + 0.5, s.pos().getY() + 1.15, s.pos().getZ() + 0.5} : new double[]{s.x(), s.y() + 0.65, s.z()};
      }
   }

   static void tag(GuiGraphicsExtractor g, Font f, double x, double y, double z, String top, String sub) {
      double[] p = project(x, y, z);
      if (p != null) {
         int sx = (int)p[0];
         int sy = (int)p[1];
         if (sx >= -60 && sx <= SW + 60 && sy >= -20 && sy <= SH + 20) {
            float s = (float)Math.max(0.6, Math.min(1.6, 9.0 / p[2]));
            g.pose().pushMatrix();
            g.pose().translate(sx, sy);
            g.pose().scale(s, s);
            g.text(f, top, -f.width(top) / 2, -20, -1, true);
            g.text(f, sub, -f.width(sub) / 2, -10, -1, true);
            g.pose().popMatrix();
         }
      }
   }

   static void wline(GuiGraphicsExtractor g, double ax, double ay, double az, double bx, double by, double bz, int w, int col) {
      line3(g, cam(ax, ay, az), cam(bx, by, bz), w, col);
   }

   static void label(GuiGraphicsExtractor g, Font f, double x, double y, double z, String txt, int col) {
      marker(g, f, x, y, z, txt, col, false, true);
   }

   private static void dot(GuiGraphicsExtractor g, double wx, double wy, double wz, int col) {
      double[] p = project(wx, wy, wz);
      if (p != null) {
         int sx = (int)p[0];
         int sy = (int)p[1];
         if (sx >= 2 && sy >= 2 && sx <= SW - 2 && sy <= SH - 2) {
            g.fill(sx - 2, sy - 2, sx + 3, sy + 3, -1878587121);
            g.fill(sx - 1, sy - 1, sx + 2, sy + 2, Theme.alpha(col, 208));
         }
      }
   }

   private static void marker(GuiGraphicsExtractor g, Font f, double wx, double wy, double wz, String txt, int col, boolean edge, boolean near) {
      double[] p = project(wx, wy, wz);
      long now = System.currentTimeMillis();
      float pulse = (float)(0.5 + 0.5 * Math.sin(now / 300.0 + wx * 0.3));
      if (p != null) {
         int sx = (int)p[0];
         int sy = (int)p[1];
         if (sx > 4 && sx < SW - 4 && sy > 4 && sy < SH - 4) {
            if (near) {
               diamond(g, sx, sy, 5 + (int)(pulse * 1.5), Theme.alpha(col, 40));
            }

            diamond(g, sx, sy, 3, col);
            int tw = f.width(txt);
            int lx = sx - tw / 2 - 4;
            int ly = sy - 17;
            g.fill(lx, ly, lx + tw + 8, ly + 11, near ? -804581866 : -1710814961);
            g.fill(lx, ly + 10, lx + tw + 8, ly + 11, Theme.alpha(col, near ? 255 : 144));
            g.text(f, txt, lx + 4, ly + 2, -1446409, false);
            return;
         }
      }

      if (edge) {
         double vy;
         double vx;
         if (p != null) {
            vx = -p[3] / p[2];
            vy = -p[4] / p[2];
         } else {
            double dx = wx - cp.x;
            double dz = wz - cp.z;
            double x1 = dx * Math.cos(yaw) + dz * Math.sin(yaw);
            vx = x1 > 0.0 ? -1.0 : 1.0;
            vy = 0.0;
         }

         double len = Math.max(1.0E-6, Math.max(Math.abs(vx) / (SW / 2.0 - 22.0), Math.abs(vy) / (SH / 2.0 - 22.0)));
         int ax = (int)(SW / 2.0 + vx / len);
         int ay = (int)(SH / 2.0 + vy / len);
         diamond(g, ax, ay, 6 + (int)(pulse * 2.0F), Theme.alpha(col, 64));
         diamond(g, ax, ay, 4, col);
         double an = Math.atan2(vy, vx);

         for (int k = 0; k < 4; k++) {
            int qx = (int)(ax + Math.cos(an) * (8 + k + pulse * 2.0F));
            int qy = (int)(ay + Math.sin(an) * (8 + k + pulse * 2.0F));
            g.fill(qx, qy, qx + 2, qy + 2, Theme.alpha(col, 255 - k * 48));
         }

         String s = txt.replaceAll("§l", "");
         g.text(f, s, Math.max(2, Math.min(SW - f.width(s) - 2, ax - f.width(s) / 2)), ay + 8, col, true);
      }
   }

   private static void ring(GuiGraphicsExtractor g, double x, double y, double z, int col) {
      double t = System.currentTimeMillis() % 1400L / 1400.0;

      for (int k = 0; k < 2; k++) {
         double r = k == 0 ? 0.55 : 0.55 + t * 0.9;
         int a = k == 0 ? 192 : (int)(176.0 * (1.0 - t));
         double[] prev = null;

         for (int i = 0; i <= 20; i++) {
            double an = i * Math.PI * 2.0 / 20.0;
            double[] c = cam(x + Math.cos(an) * r, y, z + Math.sin(an) * r);
            if (prev != null) {
               line3(g, prev, c, 2, Theme.alpha(col, a));
            }

            prev = c;
         }
      }
   }

   private static void badge(GuiGraphicsExtractor g, Font f, double wx, double wy, double wz, String top, String sub, int col) {
      double[] p = project(wx, wy, wz);
      if (p != null && !(p[0] < 4.0) && !(p[0] > SW - 4) && !(p[1] < 4.0) && !(p[1] > SH - 4)) {
         int sx = (int)p[0];
         int sy = (int)p[1];
         float pulse = (float)(0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 300.0));
         diamond(g, sx, sy, 6 + (int)(pulse * 2.0F), Theme.alpha(col, 48));
         diamond(g, sx, sy, 3, col);
         int w = Math.max(f.width(top), f.width(sub)) + 14;
         int h = 22;
         int lx = sx - w / 2;
         int ly = sy - h - 9;
         g.fill(lx + 1, ly + h, lx + w + 1, ly + h + 1, 1610612736);
         g.fill(lx, ly, lx + w, ly + h, -536146410);
         g.fill(lx, ly, lx + 2, ly + h, col);
         g.fillGradient(lx + 2, ly, lx + w, ly + h, Theme.alpha(col, 48), Theme.alpha(col, 8));
         g.fill(sx - 1, ly + h, sx + 2, sy - 4, Theme.alpha(col, 160));
         g.text(f, top, lx + 8, ly + 3, -1446409, false);
         g.text(f, sub, lx + 8, ly + 12, -7892824, false);
      } else {
         marker(g, f, wx, wy, wz, top + " §8" + sub.replaceAll("§.", ""), col, true, true);
      }
   }

   private static void diamond(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
      for (int i = 0; i < r; i++) {
         g.fill(cx - i, cy - r + i, cx + i + 1, cy - r + i + 1, color);
         g.fill(cx - i, cy + r - i, cx + i + 1, cy + r - i + 1, color);
      }

      g.fill(cx - r, cy, cx + r + 1, cy + 1, color);
   }

   private record Poly(Matrix3x2fc pose, float[] xs, float[] ys, int col, ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
      @Override
      public void buildVertices(VertexConsumer vc) {
         int n = this.xs.length;

         for (int i = 1; i + 1 < n; i += 2) {
            int c = Math.min(i + 2, n - 1);
            vc.addVertexWith2DPose(this.pose, this.xs[0], this.ys[0]).setColor(this.col);
            vc.addVertexWith2DPose(this.pose, this.xs[i], this.ys[i]).setColor(this.col);
            vc.addVertexWith2DPose(this.pose, this.xs[i + 1], this.ys[i + 1]).setColor(this.col);
            vc.addVertexWith2DPose(this.pose, this.xs[c], this.ys[c]).setColor(this.col);
         }
      }

      @Override
      public RenderPipeline pipeline() {
         return RenderPipelines.GUI;
      }

      @Override
      public TextureSetup textureSetup() {
         return TextureSetup.noTexture();
      }
   }
}
