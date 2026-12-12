package net.skynet.common.mesh;

import java.util.ArrayList;
import java.util.List;

/**
 * Projiziert ein {@link Mesh} mit Perspektive auf den Bildschirm und liefert sortierte Zeichenbefehle (hinten zuerst):
 * jede Fläche als affin verzerrtes Texturstück, dazu Nebel-Schleier zwischen den Tiefen. Ohne Minecraft-Abhängigkeit,
 * damit dieselbe Szene auch offline als Bild geprüft werden kann.
 */
public final class Raster {
   /** Kamera: Position, Yaw (0 = schaut nach +Z, positiv dreht nach +X), Pitch (positiv = nach unten), Sichtfeld (Grad, vertikal). */
   public static final class Cam {
      public double x, y, z, yaw, pitch, fov = 70.0, roll;
      double[] f = new double[3], r = new double[3], u = new double[3];
      double F, cx, cy;

      void setup(int sw, int sh) {
         double cp = Math.cos(pitch);
         f[0] = Math.sin(yaw) * cp;
         f[1] = -Math.sin(pitch);
         f[2] = Math.cos(yaw) * cp;
         // rechts = f × oben
         double rx = -f[2], rz = f[0];
         double rl = Math.sqrt(rx * rx + rz * rz);
         rx /= rl;
         rz /= rl;
         // oben = rechts × f
         double ux = 0 * f[2] - rz * f[1], uy = rz * f[0] - rx * f[2], uz = rx * f[1] - 0 * f[0];
         double cr = Math.cos(roll), sr = Math.sin(roll);
         r[0] = rx * cr + ux * sr;
         r[1] = uy * sr;
         r[2] = rz * cr + uz * sr;
         u[0] = ux * cr - rx * sr;
         u[1] = uy * cr;
         u[2] = uz * cr - rz * sr;
         F = sh / 2.0 / Math.tan(Math.toRadians(fov) / 2.0);
         cx = sw / 2.0;
         cy = sh / 2.0;
      }

      /** Welt → {bildschirm x, y, tiefe}; tiefe < 0 = hinter der Kamera. */
      public double[] project(double px, double py, double pz) {
         double dx = px - x, dy = py - y, dz = pz - z;
         double zc = dx * f[0] + dy * f[1] + dz * f[2];
         double xc = dx * r[0] + dy * r[1] + dz * r[2];
         double yc = dx * u[0] + dy * u[1] + dz * u[2];
         if (zc < 0.05) {
            return new double[]{cx, cy, zc};
         }
         return new double[]{cx + xc / zc * F, cy - yc / zc * F, zc};
      }
   }

   /** Zeichenbefehl: Textur (tex != null) als Parallelogramm (Ursprung ox/oy, Kanten U und V) oder Rechteck-Füllung. */
   public static final class Op {
      public Tex tex;
      public float u0, v0, u1, v1;
      public float ox, oy, ux, uy, vx, vy;
      public int argb;
      public float x0, y0, x1, y1;
      public double depth;
   }

   public int sw, sh;
   public final Cam cam = new Cam();
   /** Richtung zum Licht (normiert) */
   public double lx = -0.35, ly = 0.85, lz = -0.4;
   public double ambient = 0.52, diffuse = 0.5;
   /** Nebel: Farbe, Beginn/Ende (Blöcke), maximale Deckkraft, Anzahl Schleier */
   public int fogRgb = 0xA0B8A0;
   public double fogStart = 14, fogEnd = 60, fogMax = 0.8;
   public int fogLayers = 7;
   public double far = 90;
   /** Gesamt-Deckkraft 0–255 */
   public int alpha = 255;

   public List<Op> render(Mesh mesh) {
      cam.setup(sw, sh);
      double l = Math.sqrt(lx * lx + ly * ly + lz * lz);
      double Lx = lx / l, Ly = ly / l, Lz = lz / l;
      List<Op> out = new ArrayList<>(mesh.quads.size() + fogLayers);
      for (Mesh.Quad q : mesh.quads) {
         if (q.sprite) {
            Op o = sprite(q);
            if (o != null) {
               out.add(o);
            }
         } else {
            quad(q, Lx, Ly, Lz, out, 0);
         }
      }
      // Nebel-Schleier: hinten zuerst, jeder dunstet alles dahinter etwas ein
      if (fogLayers > 0 && fogMax > 0) {
         double per = 1.0 - Math.pow(1.0 - fogMax, 1.0 / fogLayers);
         for (int i = 0; i < fogLayers; i++) {
            double d = fogStart + (fogEnd - fogStart) * (i + 0.5) / fogLayers;
            Op o = new Op();
            o.x0 = 0;
            o.y0 = 0;
            o.x1 = sw;
            o.y1 = sh;
            o.argb = Mesh.argb((int)(per * alpha), fogRgb);
            o.depth = d;
            out.add(o);
         }
      }
      out.sort((a, b) -> Double.compare(b.depth, a.depth));
      return out;
   }

   private void quad(Mesh.Quad q, double Lx, double Ly, double Lz, List<Op> out, int split) {
      float[] p = q.p;
      double[] A = cam.project(p[0], p[1], p[2]);
      double[] B = cam.project(p[3], p[4], p[5]);
      double[] C = cam.project(p[6], p[7], p[8]);
      double[] D = cam.project(p[9], p[10], p[11]);
      if (A[2] < 0.12 || B[2] < 0.12 || C[2] < 0.12 || D[2] < 0.12) {
         return;
      }
      double mz = (A[2] + B[2] + C[2] + D[2]) / 4.0;
      if (mz > far) {
         return;
      }
      // außerhalb des Bildes?
      double minX = Math.min(Math.min(A[0], B[0]), Math.min(C[0], D[0])), maxX = Math.max(Math.max(A[0], B[0]), Math.max(C[0], D[0]));
      double minY = Math.min(Math.min(A[1], B[1]), Math.min(C[1], D[1])), maxY = Math.max(Math.max(A[1], B[1]), Math.max(C[1], D[1]));
      if (maxX < 0 || maxY < 0 || minX > sw || minY > sh) {
         return;
      }
      // Perspektive weicht stark vom Parallelogramm ab → in 4 Teile teilen (gegen Lücken und schwimmende Texturen)
      double err = Math.hypot(A[0] + C[0] - B[0] - D[0], A[1] + C[1] - B[1] - D[1]) / 4.0;
      float du = Math.abs(q.u1 - q.u0), dv = Math.abs(q.v1 - q.v0);
      if (err > 0.9 && split < 3 && du >= 2 && dv >= 2 && du % 2 == 0 && dv % 2 == 0) {
         float um = (q.u0 + q.u1) / 2, vm = (q.v0 + q.v1) / 2;
         float[] tm = mid(p, 0, 3), rm = mid(p, 3, 6), bm = mid(p, 6, 9), lm = mid(p, 9, 0), cc = mid(p, 0, 6);
         float[] tl = {p[0], p[1], p[2]}, tr = {p[3], p[4], p[5]}, br = {p[6], p[7], p[8]}, bl = {p[9], p[10], p[11]};
         sub(q, tl, tm, cc, lm, q.u0, q.v0, um, vm, Lx, Ly, Lz, out, split + 1);
         sub(q, tm, tr, rm, cc, um, q.v0, q.u1, vm, Lx, Ly, Lz, out, split + 1);
         sub(q, cc, rm, br, bm, um, vm, q.u1, q.v1, Lx, Ly, Lz, out, split + 1);
         sub(q, lm, cc, bm, bl, q.u0, vm, um, q.v1, Lx, Ly, Lz, out, split + 1);
         return;
      }
      double ux = ((B[0] - A[0]) + (C[0] - D[0])) / 2.0, uy = ((B[1] - A[1]) + (C[1] - D[1])) / 2.0;
      double vx = ((D[0] - A[0]) + (C[0] - B[0])) / 2.0, vy = ((D[1] - A[1]) + (C[1] - B[1])) / 2.0;
      double cross = ux * vy - uy * vx;
      if (!q.twoSided && cross <= 0) {
         return;
      }
      if (Math.abs(cross) < 0.02) {
         return;
      }
      // Licht aus der Normalen (außen = V × U)
      float k = 1.0F;
      if (!q.glow) {
         double Ux = p[3] - p[0], Uy = p[4] - p[1], Uz = p[5] - p[2];
         double Vx = p[9] - p[0], Vy = p[10] - p[1], Vz = p[11] - p[2];
         double nx = Vy * Uz - Vz * Uy, ny = Vz * Ux - Vx * Uz, nz = Vx * Uy - Vy * Ux;
         double nl = Math.sqrt(nx * nx + ny * ny + nz * nz);
         if (nl > 1e-9) {
            nx /= nl;
            ny /= nl;
            nz /= nl;
            if (q.twoSided && cross < 0) {
               nx = -nx;
               ny = -ny;
               nz = -nz;
            }
            double dot = nx * Lx + ny * Ly + nz * Lz;
            k = (float)Math.max(0.42, Math.min(1.08, ambient + diffuse * Math.max(0, dot) + 0.08 * ny));
         }
      }
      // gegen Haarrisse: um ~0,6 px vergrößern
      double ul = Math.hypot(ux, uy), vl = Math.hypot(vx, vy);
      // durchscheinende Flächen kaum vergrößern, sonst werden die Überlappungen als dunkle Linien sichtbar
      double grow = (q.argb >>> 24) < 250 ? 0.15 : 1.2;
      double gu = 1.0 + Math.min(0.25, grow / Math.max(1e-3, ul)), gv = 1.0 + Math.min(0.25, grow / Math.max(1e-3, vl));
      double mx = (A[0] + B[0] + C[0] + D[0]) / 4.0, my = (A[1] + B[1] + C[1] + D[1]) / 4.0;
      Op o = new Op();
      o.tex = q.tex;
      o.u0 = q.u0;
      o.v0 = q.v0;
      o.u1 = q.u1;
      o.v1 = q.v1;
      o.ux = (float)(ux * gu);
      o.uy = (float)(uy * gu);
      o.vx = (float)(vx * gv);
      o.vy = (float)(vy * gv);
      o.ox = (float)(mx - (o.ux + o.vx) / 2.0);
      o.oy = (float)(my - (o.uy + o.vy) / 2.0);
      int a = (int)(((q.argb >>> 24) & 255) * alpha / 255.0);
      o.argb = Mesh.argb(a, Mesh.mulRgb(q.argb, k));
      double[] c = cam.project((p[0] + p[6]) / 2.0, (p[1] + p[7]) / 2.0, (p[2] + p[8]) / 2.0);
      o.depth = c[2] + q.bias;
      out.add(unflip(o));
   }

   private static float[] mid(float[] p, int i, int j) {
      return new float[]{(p[i] + p[j]) / 2, (p[i + 1] + p[j + 1]) / 2, (p[i + 2] + p[j + 2]) / 2};
   }

   /** Teilfläche mit Ecken TL, TR, BR, BL und UV-Ausschnitt. */
   private void sub(Mesh.Quad q, float[] tl, float[] tr, float[] br, float[] bl, float u0, float v0, float u1, float v1, double Lx, double Ly, double Lz, List<Op> out, int split) {
      Mesh.Quad s = new Mesh.Quad();
      s.tex = q.tex;
      System.arraycopy(tl, 0, s.p, 0, 3);
      System.arraycopy(tr, 0, s.p, 3, 3);
      System.arraycopy(br, 0, s.p, 6, 3);
      System.arraycopy(bl, 0, s.p, 9, 3);
      s.u0 = u0;
      s.v0 = v0;
      s.u1 = u1;
      s.v1 = v1;
      s.argb = q.argb;
      s.twoSided = q.twoSided;
      s.glow = q.glow;
      s.bias = q.bias;
      quad(s, Lx, Ly, Lz, out, split);
   }

   /** Gespiegelte UV (u1 < u0) in gespiegelte Kanten umwandeln, damit die Backends nur positive Bereiche zeichnen. */
   private static Op unflip(Op o) {
      if (o.u1 < o.u0) {
         float t = o.u0;
         o.u0 = o.u1;
         o.u1 = t;
         o.ox += o.ux;
         o.oy += o.uy;
         o.ux = -o.ux;
         o.uy = -o.uy;
      }
      if (o.v1 < o.v0) {
         float t = o.v0;
         o.v0 = o.v1;
         o.v1 = t;
         o.ox += o.vx;
         o.oy += o.vy;
         o.vx = -o.vx;
         o.vy = -o.vy;
      }
      return o;
   }

   private Op sprite(Mesh.Quad q) {
      double[] c = cam.project(q.p[0], q.p[1], q.p[2]);
      if (c[2] < 0.15 || c[2] > far) {
         return null;
      }
      double s = q.size / c[2] * cam.F;
      if (s < 0.3 || c[0] + s < 0 || c[1] + s < 0 || c[0] - s > sw || c[1] - s > sh) {
         return null;
      }
      double cr = Math.cos(q.rot) * s, sr = Math.sin(q.rot) * s;
      Op o = new Op();
      o.tex = q.tex;
      o.u0 = q.u0;
      o.v0 = q.v0;
      o.u1 = q.u1;
      o.v1 = q.v1;
      o.ux = (float)cr;
      o.uy = (float)sr;
      o.vx = (float)-sr;
      o.vy = (float)cr;
      o.ox = (float)(c[0] - (o.ux + o.vx) / 2.0);
      o.oy = (float)(c[1] - (o.uy + o.vy) / 2.0);
      int a = (int)(((q.argb >>> 24) & 255) * alpha / 255.0);
      o.argb = Mesh.argb(a, q.argb);
      o.depth = c[2] + q.bias;
      return unflip(o);
   }
}
