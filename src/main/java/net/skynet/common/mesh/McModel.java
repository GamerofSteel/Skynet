package net.skynet.common.mesh;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Vanilla-Entity-Modell 1:1 aus den Minecraft-Modellklassen (createBodyLayer, per Reflection exportiert nach
 * assets/skynet/mcmodels/*.txt): Teile mit Pose und Würfeln, Box-UV wie ModelPart.Cube. Rendert in den Mesh im
 * Entity-Raum: Füße bei y = 0, Blick nach +Z, 1 Block = 1.
 * <p>Format: „T b h“ Texturgröße, „P name x y z xr yr zr [S sx sy sz]“ Teil (Einrückung = Kind), „C u v x y z w h d gx gy gz mirror“.
 */
public final class McModel {
   public static final class Part {
      public final String name;
      float x, y, z, xr, yr, zr, sx = 1, sy = 1, sz = 1;
      final List<float[]> cubes = new ArrayList<>();
      final List<Part> kids = new ArrayList<>();

      Part(String name) {
         this.name = name;
      }
   }

   /** Animation je Teil: zusätzliche Drehung (rad), Verschiebung (Modell-Pixel), Sichtbarkeit. */
   public static final class Pose {
      final Map<String, float[]> m = new HashMap<>();

      public Pose rot(String part, double xr, double yr, double zr) {
         float[] v = get(part);
         v[0] += (float)xr;
         v[1] += (float)yr;
         v[2] += (float)zr;
         return this;
      }

      /** Drehung ersetzen statt addieren (z. B. Flügel). */
      public Pose set(String part, double xr, double yr, double zr) {
         float[] v = get(part);
         v[0] = (float)xr;
         v[1] = (float)yr;
         v[2] = (float)zr;
         v[7] = 1;
         return this;
      }

      public Pose move(String part, double dx, double dy, double dz) {
         float[] v = get(part);
         v[3] += (float)dx;
         v[4] += (float)dy;
         v[5] += (float)dz;
         return this;
      }

      /** Zusatzgeometrie im Koordinatensystem des Teils (Modell-Pixel, y nach unten wie in Minecraft): Helm, Waffe … */
      public Pose attach(String part, java.util.function.Consumer<Mesh> f) {
         att.put(part, f);
         return this;
      }

      final Map<String, java.util.function.Consumer<Mesh>> att = new HashMap<>();

      /** Teil ohne eigene Würfel zeichnen (Kinder und Anhänge bleiben), z. B. Kopf unter einem Helm-Skull. */
      public Pose bare(String part) {
         get(part)[10] = 1;
         return this;
      }

      public Pose hide(String part) {
         get(part)[6] = 1;
         return this;
      }

      /** Ganzes Teil (mit Kindern) einfärben (ARGB). */
      public Pose tint(String part, int argb) {
         get(part)[8] = Float.intBitsToFloat(argb);
         get(part)[9] = 1;
         return this;
      }

      float[] get(String p) {
         return m.computeIfAbsent(p, k -> new float[11]);
      }
   }

   public final int tw, th;
   public final Part root;
   private final Map<String, Part> byName = new LinkedHashMap<>();
   private static final Map<String, McModel> CACHE = new HashMap<>();

   private McModel(int tw, int th, Part root) {
      this.tw = tw;
      this.th = th;
      this.root = root;
      index(root);
   }

   private void index(Part p) {
      byName.put(p.name, p);
      for (Part k : p.kids) {
         index(k);
      }
   }

   public Part part(String n) {
      return byName.get(n);
   }

   /** Modell aus assets/skynet/mcmodels/&lt;name&gt;.txt (gecacht). */
   public static McModel get(String name) {
      return CACHE.computeIfAbsent(name, McModel::load);
   }

   private static McModel load(String name) {
      try (InputStream in = McModel.class.getResourceAsStream("/assets/skynet/mcmodels/" + name + ".txt")) {
         if (in == null) {
            throw new IllegalStateException("model missing: " + name);
         }
         return parse(new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines().toList());
      } catch (java.io.IOException e) {
         throw new IllegalStateException(e);
      }
   }

   static McModel parse(List<String> lines) {
      int tw = 64, th = 64;
      List<Part> stack = new ArrayList<>();
      List<Integer> depth = new ArrayList<>();
      Part root = null;
      for (String raw : lines) {
         if (raw.isBlank()) {
            continue;
         }
         int ind = 0;
         while (ind < raw.length() && raw.charAt(ind) == ' ') {
            ind++;
         }
         String[] t = raw.trim().split(" +");
         switch (t[0]) {
            case "T" -> {
               tw = Integer.parseInt(t[1]);
               th = Integer.parseInt(t[2]);
            }
            case "P" -> {
               Part p = new Part(t[1]);
               p.x = f(t[2]);
               p.y = f(t[3]);
               p.z = f(t[4]);
               p.xr = f(t[5]);
               p.yr = f(t[6]);
               p.zr = f(t[7]);
               if (t.length > 11 && t[8].equals("S")) {
                  p.sx = f(t[9]);
                  p.sy = f(t[10]);
                  p.sz = f(t[11]);
               }
               while (!depth.isEmpty() && depth.get(depth.size() - 1) >= ind) {
                  depth.remove(depth.size() - 1);
                  stack.remove(stack.size() - 1);
               }
               if (stack.isEmpty()) {
                  root = p;
               } else {
                  stack.get(stack.size() - 1).kids.add(p);
               }
               stack.add(p);
               depth.add(ind);
            }
            case "C" -> {
               float[] c = new float[12];
               for (int i = 0; i < 12; i++) {
                  c[i] = f(t[i + 1]);
               }
               stack.get(stack.size() - 1).cubes.add(c);
            }
            default -> {
            }
         }
      }
      return new McModel(tw, th, root);
   }

   private static float f(String s) {
      return Float.parseFloat(s);
   }

   /** Rendert das Modell (mit Pose, darf null sein) in m an der aktuellen Matrix. */
   public void render(Mesh m, Tex tex, Pose pose) {
      m.push();
      // Entity-Raum von Minecraft: y nach unten, Blick -Z, Ursprung 24 px über den Füßen → bei uns y hoch, Blick +Z
      m.scale(1.0 / 16.0);
      m.rotX(Math.PI);
      m.translate(0, -24, 0);
      int base = m.color();
      part(m, tex, root, pose, base);
      m.color(base);
      m.pop();
   }

   private void part(Mesh m, Tex tex, Part p, Pose pose, int color) {
      float[] a = pose == null ? null : pose.m.get(p.name);
      if (a != null && a[6] != 0) {
         return;
      }
      int col = color;
      if (a != null && a[9] != 0) {
         int t = Float.floatToRawIntBits(a[8]);
         col = Mesh.argb((int)(((t >>> 24) & 255) * ((color >>> 24) & 255) / 255.0), mulColor(t, color));
      }
      m.color(col);
      m.push();
      m.translate(p.x + (a == null ? 0 : a[3]), p.y + (a == null ? 0 : a[4]), p.z + (a == null ? 0 : a[5]));
      float xr = p.xr, yr = p.yr, zr = p.zr;
      if (a != null) {
         if (a[7] != 0) {
            xr = a[0];
            yr = a[1];
            zr = a[2];
         } else {
            xr += a[0];
            yr += a[1];
            zr += a[2];
         }
      }
      // Minecraft: rotationZYX(z, y, x) = Rz · Ry · Rx
      if (zr != 0) {
         m.rotZ(zr);
      }
      if (yr != 0) {
         m.rotY(yr);
      }
      if (xr != 0) {
         m.rotX(xr);
      }
      if (p.sx != 1 || p.sy != 1 || p.sz != 1) {
         m.scale(p.sx, p.sy, p.sz);
      }
      if (a == null || a[10] == 0) {
         for (float[] c : p.cubes) {
            cube(m, tex, c);
         }
      }
      for (Part k : p.kids) {
         part(m, tex, k, pose, col);
      }
      java.util.function.Consumer<Mesh> at = pose == null ? null : pose.att.get(p.name);
      if (at != null) {
         at.accept(m);
         m.color(col);
      }
      m.pop();
      m.color(color);
   }

   private static int mulColor(int a, int b) {
      int r = ((a >> 16) & 255) * ((b >> 16) & 255) / 255, g = ((a >> 8) & 255) * ((b >> 8) & 255) / 255, bl = (a & 255) * (b & 255) / 255;
      return r << 16 | g << 8 | bl;
   }

   /** Würfel wie net.minecraft.client.model.geom.ModelPart.Cube (Ecken, UV-Felder, Spiegelung). */
   private void cube(Mesh m, Tex tex, float[] c) {
      float u = c[0], v = c[1];
      float x = c[2], y = c[3], z = c[4], w = c[5], h = c[6], d = c[7];
      float gx = c[8], gy = c[9], gz = c[10];
      boolean mirror = c[11] != 0;
      float x1 = x + w + gx, y1 = y + h + gy, z1 = z + d + gz;
      float x0 = x - gx, y0 = y - gy, z0 = z - gz;
      if (mirror) {
         float t = x1;
         x1 = x0;
         x0 = t;
      }
      double[] v0 = {x0, y0, z0}, v1 = {x1, y0, z0}, v2 = {x1, y1, z0}, v3 = {x0, y1, z0};
      double[] v4 = {x0, y0, z1}, v5 = {x1, y0, z1}, v6 = {x1, y1, z1}, v7 = {x0, y1, z1};
      float j = u, k = u + d, l = u + d + w, mm = u + d + w + w, n = u + d + w + d, o = u + d + w + d + w;
      float p = v, q = v + d, r = v + d + h;
      // Texturgröße kann vom Tex abweichen (z. B. 64×32-Rüstung auf 64×64-Atlas): UV in Tex-Pixel umrechnen
      float su = tex.w() / (float)tw, sv = tex.h() / (float)th;
      poly(m, tex, new double[][]{v5, v4, v0, v1}, k, p, l, q, su, sv, mirror);
      poly(m, tex, new double[][]{v2, v3, v7, v6}, l, q, mm, p, su, sv, mirror);
      poly(m, tex, new double[][]{v0, v4, v7, v3}, j, q, k, r, su, sv, mirror);
      poly(m, tex, new double[][]{v1, v0, v3, v2}, k, q, l, r, su, sv, mirror);
      poly(m, tex, new double[][]{v5, v1, v2, v6}, l, q, n, r, su, sv, mirror);
      poly(m, tex, new double[][]{v4, v5, v6, v7}, n, q, o, r, su, sv, mirror);
   }

   /**
    * Polygon wie ModelPart.Polygon: Ecke 0 → (u2, v1), 1 → (u1, v1), 2 → (u1, v2), 3 → (u2, v2). Als Mesh-Fläche:
    * TL = Ecke 1, TR = Ecke 0, BL = Ecke 2 (bei Spiegelung umgekehrte Reihenfolge, damit die Vorderseite stimmt).
    */
   private static void poly(Mesh m, Tex tex, double[][] vs, float u1, float v1, float u2, float v2, float su, float sv, boolean mirror) {
      if (Math.abs(u2 - u1) < 1e-4 || Math.abs(v2 - v1) < 1e-4) {
         return;
      }
      if (!mirror) {
         m.face(vs[1], vs[0], vs[2], tex, u1 * su, v1 * sv, u2 * su, v2 * sv, false);
      } else {
         // gespiegelt: Ecken umgedreht (3,2,1,0) – UV gehören weiter zu den Ecken
         m.face(vs[0], vs[1], vs[3], tex, u2 * su, v1 * sv, u1 * su, v2 * sv, false);
      }
   }
}
