package net.skynet.qol;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Fertiges 3D-Modell einer Warp-Insel: sichtbare Blockflächen mit gerechnetem Licht (Sonnenschatten, Umgebungslicht, Lampen).
 * bake() = scharfes Standbild für die Übersicht, live() = Vierecke für die Grafikkarte (drehbar, Wasser und Lava bewegt).
 * Beide nutzen dieselbe Kamera. Reines Java ohne Minecraft-Klassen.
 */
final class IsleMesh {
   static final int ATLAS = 512;
   /** Texturen heller ablegen, damit Eckfarben (höchstens 1) auch Licht über 100 % zeigen. */
   private static final float BOOST = 1.45F;
   private static final float PITCH = 0.60F;
   private static final float DIST = 3.6F;
   private static final float SP = (float)Math.sin(PITCH);
   private static final float CP = (float)Math.cos(PITCH);
   /** Sonne von links vorn oben */
   private static final float SX = -0.30F, SY = 0.80F, SZ = 0.52F;

   /** Fertiges Bild; (cx, cy) = Mitte der Oberfläche darin. */
   record Art(BufferedImage img, int cx, int cy) {
   }

   // ---------------------------------------------------------------- Texturen

   /** Ein Atlas für alle Inseln: je Kachel 16×16, 8×8, 4×4 und 2×2 nebeneinander. */
   static final class Tiles {
      final int[] px = new int[ATLAS * ATLAS];
      private final Map<String, Integer> ids = new HashMap<>();
      private final Function<String, BufferedImage> tex;
      volatile int version;

      Tiles(Function<String, BufferedImage> tex) {
         this.tex = tex;
      }

      synchronized int id(String name, int tint, boolean fill) {
         String key = name + tint + fill;
         Integer i = this.ids.get(key);
         if (i != null) {
            return i;
         }
         int id = Math.min(this.ids.size(), 511);
         int[] t = new int[256];
         BufferedImage img = this.tex.apply(name);
         for (int k = 0; k < 256; k++) {
            // Animationen sind Streifen: nur das erste Bild; größere Resource Packs werden abgetastet
            t[k] = img == null ? 0xFF8A8A8A : argb(img, k % 16 * img.getWidth() / 16, k / 16 * img.getWidth() / 16);
         }
         for (int k = 0; k < 256; k++) {
            int c = t[k];
            boolean hole = c >>> 24 < 90;
            if (hole && !fill) {
               t[k] = 0;
               continue;
            }
            int a = 255 << 24;
            for (int s = 16; s >= 0; s -= 8) {
               float f = hole ? 58 : c >> s & 255;
               if (tint != -1) {
                  f = f * (tint >> s & 255) / 255.0F;
               }
               a |= Math.min(255, Math.round(f * BOOST)) << s;
            }
            t[k] = a;
         }
         int ox = id % 16 * 32;
         int oy = id / 16 * 16;
         int size = 16;
         int at = 0;
         while (size >= 2) {
            for (int y = 0; y < size; y++) {
               for (int x = 0; x < size; x++) {
                  this.px[(oy + y) * ATLAS + ox + at + x] = t[y * size + x];
               }
            }
            at += size;
            int half = size / 2;
            int[] m = new int[half * half];
            for (int y = 0; y < half; y++) {
               for (int x = 0; x < half; x++) {
                  int a = 0, r = 0, g = 0, b = 0;
                  for (int q = 0; q < 4; q++) {
                     int c = t[(y * 2 + q / 2) * size + x * 2 + q % 2];
                     if (c >>> 24 > 0) {
                        a++;
                        r += c >> 16 & 255;
                        g += c >> 8 & 255;
                        b += c & 255;
                     }
                  }
                  m[y * half + x] = a < 2 ? 0 : 0xFF000000 | r / a << 16 | g / a << 8 | b / a;
               }
            }
            t = m;
            size = half;
         }
         this.ids.put(key, id);
         this.version++;
         return id;
      }

      synchronized BufferedImage image() {
         BufferedImage img = new BufferedImage(ATLAS, ATLAS, BufferedImage.TYPE_INT_ARGB);
         img.setRGB(0, 0, ATLAS, ATLAS, this.px, 0, ATLAS);
         return img;
      }
   }

   /** Graustufen-PNGs (Stein, Gras) hellt getRGB auf: dort die Rohwerte nehmen. */
   private static int argb(BufferedImage img, int x, int y) {
      if (img.getColorModel().getColorSpace().getType() != java.awt.color.ColorSpace.TYPE_GRAY || img.getColorModel() instanceof java.awt.image.IndexColorModel) {
         return img.getRGB(x, y);
      }
      int v = img.getRaster().getSample(x, y, 0) * 255 / ((1 << img.getSampleModel().getSampleSize(0)) - 1);
      return img.getRGB(x, y) & 0xFF000000 | v << 16 | v << 8 | v;
   }

   // ---------------------------------------------------------------- Netz

   final IsleWorld world;
   private final Tiles tiles;
   private final int n;
   private final float mid;
   /** Je Fläche: 12 Koordinaten (oben links, unten links, unten rechts, oben rechts) */
   private float[] P = new float[12 * 4096];
   private int[] C = new int[4 * 4096];
   private short[] T = new short[4096];
   /** Normale 0 oben, 1 +x, 2 -x, 3 +z, 4 -z, 5 Kreuz; Bit 4: Wasser, Bit 5: Lava, Bit 6: Seite einer Flüssigkeit */
   private byte[] F = new byte[4096];
   private int faces;
   /** Erste Fläche je Säule (z * n + x) */
   private final int[] col;
   private boolean[] solid;
   private float[] light;
   private final int[][] rotorTiles;
   /** Bildeinheiten: Insel in Grundansicht ist 1 breit; Mitte der Breite liegt bei offX. */
   private float unit = 1.0F;
   private float offX;
   private float wide;
   private float boxTop;
   private float boxBottom;

   IsleMesh(IsleWorld w, Tiles tiles) {
      this.world = w;
      this.tiles = tiles;
      this.n = w.n;
      this.mid = w.c + 0.5F;
      this.col = new int[this.n * this.n + 1];
      IsleWorld.Def[] defs = IsleWorld.defs();
      int cells = w.v.length;
      this.solid = new boolean[cells];
      for (int i = 0; i < cells; i++) {
         IsleWorld.Def d = defs[w.v[i]];
         this.solid[i] = w.v[i] != 0 && d.shape() == IsleWorld.FULL;
      }
      this.light = this.lamps(defs);
      int[] top = new int[defs.length];
      int[] side = new int[defs.length];
      Arrays.fill(top, -1);
      Random3 rays = new Random3();
      for (int z = 0; z < this.n; z++) {
         for (int x = 0; x < this.n; x++) {
            this.col[z * this.n + x] = this.faces;
            for (int y = 0; y < IsleWorld.H; y++) {
               int id = w.v[(y * this.n + z) * this.n + x];
               if (id == 0) {
                  continue;
               }
               IsleWorld.Def d = defs[id];
               if (top[id] < 0) {
                  boolean fill = d.shape() != IsleWorld.CROSS;
                  top[id] = tiles.id(d.top(), d.tintTop(), fill);
                  side[id] = tiles.id(d.side(), d.tintSide(), fill);
               }
               this.block(x, y, z, d, top[id], side[id], rays);
            }
         }
      }
      this.col[this.n * this.n] = this.faces;
      this.rotorTiles = new int[w.rotors.size()][];
      for (int i = 0; i < this.rotorTiles.length; i++) {
         IsleWorld.Rotor r = w.rotors.get(i);
         this.rotorTiles[i] = new int[]{tiles.id(defs[r.a()].side(), defs[r.a()].tintSide(), true), tiles.id(defs[r.b()].side(), defs[r.b()].tintSide(), true)};
      }
      this.solid = null;
      this.light = null;
      // nur noch Räder und Teilchenquellen werden gebraucht
      w.v = null;
      w.edge = null;
      w.base = null;
      this.measure();
   }

   int faces() {
      return this.faces;
   }

   private static final class Random3 {
      /** Gleichmäßig verteilte Richtungen der oberen Halbkugel */
      final float[] d = new float[3 * 14];

      Random3() {
         for (int i = 0; i < 14; i++) {
            float y = 0.12F + 0.86F * (i + 0.5F) / 14.0F;
            float s = (float)Math.sqrt(1 - y * y);
            double a = i * 2.39996;
            this.d[i * 3] = (float)Math.cos(a) * s;
            this.d[i * 3 + 1] = y;
            this.d[i * 3 + 2] = (float)Math.sin(a) * s;
         }
      }
   }

   private boolean solid(int x, int y, int z) {
      return x >= 0 && z >= 0 && y >= 0 && x < this.n && z < this.n && y < IsleWorld.H && this.solid[(y * this.n + z) * this.n + x];
   }

   /** Strahl durch die Welt; Rückgabe = Strecke bis zum Treffer oder max. */
   private float ray(float x, float y, float z, float dx, float dy, float dz, float max, float step) {
      for (float t = step * 0.6F; t < max; t += step) {
         float py = y + dy * t;
         if (py >= IsleWorld.H) {
            return max;
         }
         int ix = (int)Math.floor(x + dx * t), iz = (int)Math.floor(z + dz * t);
         if (ix < 0 || iz < 0 || ix >= this.n || iz >= this.n) {
            return max;
         }
         if (this.solid(ix, (int)Math.floor(py), iz)) {
            return t;
         }
      }
      return max;
   }

   /** Farbiges Lampenlicht breitet sich durch die Luft aus. */
   private float[] lamps(IsleWorld.Def[] defs) {
      IsleWorld w = this.world;
      int nn = this.n * this.n;
      float[] l = new float[w.v.length * 3];
      int[] queue = new int[w.v.length];
      int head = 0, tail = 0;
      boolean any = false;
      for (int i = 0; i < w.v.length; i++) {
         int g = w.v[i] == 0 ? 0 : defs[w.v[i]].glow();
         if (g != 0) {
            for (int c = 0; c < 3; c++) {
               l[i * 3 + c] = (g >> 16 - 8 * c & 255) / 255.0F;
            }
            queue[tail++] = i;
            any = true;
         }
      }
      if (!any) {
         return l;
      }
      int end = tail;
      for (int pass = 0; pass < 7 && head < end; pass++) {
         for (; head < end; head++) {
            int i = queue[head];
            int x = i % this.n, z = i / this.n % this.n, y = i / nn;
            for (int k = 0; k < 6; k++) {
               int a = x + (k == 0 ? 1 : k == 1 ? -1 : 0), b = y + (k == 2 ? 1 : k == 3 ? -1 : 0), c = z + (k == 4 ? 1 : k == 5 ? -1 : 0);
               if (a < 0 || b < 0 || c < 0 || a >= this.n || c >= this.n || b >= IsleWorld.H) {
                  continue;
               }
               int j = (b * this.n + c) * this.n + a;
               if (this.solid[j]) {
                  continue;
               }
               boolean up = false;
               boolean fresh = l[j * 3] + l[j * 3 + 1] + l[j * 3 + 2] == 0;
               for (int q = 0; q < 3; q++) {
                  float v = l[i * 3 + q] * 0.72F;
                  if (v > l[j * 3 + q] + 0.01F) {
                     l[j * 3 + q] = v;
                     up = true;
                  }
               }
               if (up && fresh && tail < queue.length) {
                  queue[tail++] = j;
               }
            }
         }
         end = tail;
      }
      return l;
   }

   private void block(int x, int y, int z, IsleWorld.Def d, int top, int side, Random3 rays) {
      int liq = d.kind() == IsleWorld.WATER ? 16 : d.kind() == IsleWorld.LAVA ? 32 : 0;
      float x0 = x, x1 = x + 1, z0 = z, z1 = z + 1, y0 = y, y1 = y + 1;
      boolean full = d.shape() == IsleWorld.FULL;
      switch (d.shape()) {
         case IsleWorld.SLAB -> y1 = y + 0.5F;
         case IsleWorld.FLAT -> y1 = y + 0.12F;
         case IsleWorld.POST -> {
            x0 = x + 0.28F;
            x1 = x + 0.72F;
            z0 = z + 0.28F;
            z1 = z + 0.72F;
         }
         case IsleWorld.CROSS -> {
            this.face(5, x + 0.1F, y1, z + 0.1F, x + 0.1F, y, z + 0.1F, x + 0.9F, y, z + 0.9F, x + 0.9F, y1, z + 0.9F, side, d, 0, rays);
            this.face(5, x + 0.1F, y1, z + 0.9F, x + 0.1F, y, z + 0.9F, x + 0.9F, y, z + 0.1F, x + 0.9F, y1, z + 0.1F, side, d, 0, rays);
            return;
         }
         default -> {
         }
      }
      if (liq == 16 && !this.solid(x, y + 1, z)) {
         y1 -= 0.1F;
      }
      if (!full || !this.solid(x, y + 1, z)) {
         this.face(0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, top, d, liq, rays);
      }
      int s = liq == 0 ? 0 : liq | 64;
      if (!full || !this.solid(x + 1, y, z)) {
         this.face(1, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, side, d, s, rays);
      }
      if (!full || !this.solid(x - 1, y, z)) {
         this.face(2, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, side, d, s, rays);
      }
      if (!full || !this.solid(x, y, z + 1)) {
         this.face(3, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, side, d, s, rays);
      }
      if (!full || !this.solid(x, y, z - 1)) {
         this.face(4, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, side, d, s, rays);
      }
   }

   private static final float[][] NORM = {{0, 1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}};

   private void face(int f, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, int tile, IsleWorld.Def def,
      int bits, Random3 rays) {
      if (this.faces * 12 + 12 > this.P.length) {
         this.P = Arrays.copyOf(this.P, this.P.length * 2);
         this.C = Arrays.copyOf(this.C, this.C.length * 2);
         this.T = Arrays.copyOf(this.T, this.T.length * 2);
         this.F = Arrays.copyOf(this.F, this.F.length * 2);
      }
      int o = this.faces * 12;
      float[] p = this.P;
      p[o] = ax;
      p[o + 1] = ay;
      p[o + 2] = az;
      p[o + 3] = bx;
      p[o + 4] = by;
      p[o + 5] = bz;
      p[o + 6] = cx;
      p[o + 7] = cy;
      p[o + 8] = cz;
      p[o + 9] = dx;
      p[o + 10] = dy;
      p[o + 11] = dz;
      float[] nv = NORM[f];
      float mx = (ax + cx) / 2, my = (ay + cy) / 2, mz = (az + cz) / 2;
      int sun = this.world.sun, sky = this.world.sky;
      float ndl = f == 5 ? 0.85F : Math.max(0.0F, nv[0] * SX + nv[1] * SY + nv[2] * SZ);
      boolean own = def.glow() != 0 && (def.kind() == IsleWorld.LAVA || (def.glow() >> 16 & 255) + (def.glow() >> 8 & 255) + (def.glow() & 255) > 300);
      for (int i = 0; i < 4; i++) {
         // leicht zur Mitte und vor die Fläche gerückt
         float vx = p[o + i * 3] * 0.9F + mx * 0.1F + nv[0] * 0.08F;
         float vy = p[o + i * 3 + 1] * 0.9F + my * 0.1F + nv[1] * 0.08F;
         float vz = p[o + i * 3 + 2] * 0.9F + mz * 0.1F + nv[2] * 0.08F;
         if (f == 5) {
            vx = mx;
            vy = my;
            vz = mz;
         }
         float shade = ndl <= 0 ? 0 : this.ray(vx, vy, vz, SX, SY, SZ, 60, 0.8F) >= 60 ? 1 : 0;
         if (shade > 0 && f != 5) {
            // zweiter, versetzter Strahl macht die Schattenkante weich
            shade = this.ray(vx, vy, vz, SX - 0.08F, SY, SZ + 0.06F, 60, 1.1F) >= 60 ? 1 : 0.55F;
         }
         float occ = 0, sum = 0;
         for (int k = 0; k < 14; k++) {
            float rx = rays.d[k * 3], ry = rays.d[k * 3 + 1], rz = rays.d[k * 3 + 2];
            float w = f == 5 ? 1 : rx * nv[0] + ry * nv[1] + rz * nv[2] + (f == 0 ? 0 : 0.18F);
            if (w <= 0) {
               continue;
            }
            sum += w;
            occ += w * Math.min(1, this.ray(vx, vy, vz, rx, ry, rz, 7, 0.9F) / 7);
         }
         float ao = sum == 0 ? 1 : occ / sum;
         ao = ao * ao * 0.55F + ao * 0.45F;
         // tief unter der Insel dunkler
         float low = Math.max(0.30F, Math.min(1, 1 + (vy - IsleWorld.DOWN + 2) * 0.030F));
         float amb = (f == 0 || f == 5 ? 0.74F : f == 3 ? 0.62F : f == 1 ? 0.50F : 0.55F) * (0.22F + 0.78F * ao) * low;
         float dir = 1.02F * ndl * shade * (f == 0 ? 0.92F : 1.35F) * (0.5F + 0.5F * low);
         int li = this.cell(vx, vy, vz) * 3;
         int out = 0xFF000000;
         for (int q = 0; q < 3; q++) {
            int s = 16 - 8 * q;
            float v = amb * (0.45F + 0.75F * (sky >> s & 255) / 255.0F) + dir * (sun >> s & 255) / 255.0F;
            if (li >= 0) {
               v += this.light[li + q] * 0.85F;
            }
            if (own) {
               v = Math.max(v, 1.15F);
            }
            out |= Math.min(255, (int)(v / BOOST * 255.0F)) << s;
         }
         this.C[this.faces * 4 + i] = out;
      }
      this.T[this.faces] = (short)tile;
      this.F[this.faces] = (byte)(f | bits);
      this.faces++;
   }

   private int cell(float x, float y, float z) {
      int a = (int)Math.floor(x), b = (int)Math.floor(y), c = (int)Math.floor(z);
      return a < 0 || b < 0 || c < 0 || a >= this.n || c >= this.n || b >= IsleWorld.H ? -1 : (b * this.n + c) * this.n + a;
   }

   // ---------------------------------------------------------------- Kamera

   /** Drehung, Augpunkt in Weltkoordinaten */
   private static final class Cam {
      float c, s, ex, ey, ez, f;
   }

   private Cam cam(float yaw) {
      Cam m = new Cam();
      double a = yaw + Math.PI / 4;
      m.c = (float)Math.cos(a);
      m.s = (float)Math.sin(a);
      float dist = DIST * this.n / 2.0F;
      m.f = dist;
      m.ex = this.mid + m.s * CP * dist;
      m.ez = this.mid + m.c * CP * dist;
      m.ey = IsleWorld.DOWN + 1 + SP * dist;
      return m;
   }

   /** Weltpunkt → Bild (x, y, Tiefe), Einheit = Blöcke in Inselmitte. */
   private static void project(Cam m, float x, float y, float z, float[] o, int at) {
      float dx = x - m.ex, dy = y - m.ey, dz = z - m.ez;
      float r = dx * m.c - dz * m.s;
      float d = -(dx * m.s + dz * m.c);
      float up = dy * CP + d * SP;
      float dep = d * CP - dy * SP;
      float k = m.f / dep;
      o[at] = r * k;
      o[at + 1] = -up * k;
      o[at + 2] = dep;
   }

   private boolean front(Cam m, int f, float x, float y, float z) {
      return switch (f) {
         case 0 -> m.ey > y;
         case 1 -> m.ex > x;
         case 2 -> m.ex < x;
         case 3 -> m.ez > z;
         case 4 -> m.ez < z;
         default -> true;
      };
   }

   private void measure() {
      Cam m = this.cam(0);
      float[] q = new float[3];
      float x0 = 1e9F, x1 = -1e9F, y0 = 1e9F, y1 = -1e9F;
      for (int i = 0; i < this.faces * 4; i++) {
         project(m, this.P[i * 3], this.P[i * 3 + 1], this.P[i * 3 + 2], q, 0);
         x0 = Math.min(x0, q[0]);
         x1 = Math.max(x1, q[0]);
         y0 = Math.min(y0, q[1]);
         y1 = Math.max(y1, q[1]);
      }
      for (IsleWorld.Rotor r : this.world.rotors) {
         for (int i = 0; i < 16; i++) {
            float c = (float)Math.cos(i * Math.PI / 8) * r.r(), s = (float)Math.sin(i * Math.PI / 8) * r.r();
            project(m, r.x() + 0.5F + (r.alongX() ? c : 0), r.y() + IsleWorld.DOWN + 0.5F + s, r.z() + 0.5F + (r.alongX() ? 0 : c), q, 0);
            x0 = Math.min(x0, q[0]);
            x1 = Math.max(x1, q[0]);
            y0 = Math.min(y0, q[1]);
            y1 = Math.max(y1, q[1]);
         }
      }
      // Höhe höchstens 1, sonst ragt die Insel in die Reihe darüber; flache Inseln dürfen breiter werden
      this.unit = 1.0F / Math.max((x1 - x0) / (this.n > 100 ? 1.0F : 1.22F), (y1 - y0) * 1.02F);
      this.wide = (x1 - x0) * this.unit;
      this.offX = (x0 + x1) / 2;
      this.boxTop = y0 * this.unit;
      this.boxBottom = y1 * this.unit;
   }

   /** Ober- und Unterkante in Grundansicht, bezogen auf Breite 1 und die Mitte der Oberfläche. */
   float top() {
      return this.boxTop;
   }

   float bottom() {
      return this.boxBottom;
   }

   /** Weltpunkt ins Bild: für Rauch, Funken und Schnee. out = x, y bei Breite width. */
   void point(float yaw, float x, float y, float z, float width, float[] out) {
      project(this.cam(yaw), x + 0.5F, y + IsleWorld.DOWN, z + 0.5F, out, 0);
      out[0] = (out[0] - this.offX) * this.unit * width;
      out[1] = out[1] * this.unit * width;
   }

   private static int mip(float pxPerBlock) {
      return pxPerBlock > 11 ? 0 : pxPerBlock > 5.5F ? 1 : pxPerBlock > 2.8F ? 2 : 3;
   }

   private static final int[] MX = {0, 16, 24, 28};
   private static final int[] MS = {16, 8, 4, 2};

   // ---------------------------------------------------------------- Standbild

   Art bake(int width) {
      int ss = width > 420 ? 2 : 3;
      float k = width * this.unit * ss;
      int pad = 2 * ss;
      int w = (int)Math.ceil(width * this.wide * ss) + pad * 2;
      float ox = w / 2.0F;
      float oy = -this.boxTop / this.unit * k + pad;
      int h = (int)Math.ceil(oy + this.boxBottom / this.unit * k) + pad;
      w = (w + ss - 1) / ss * ss;
      h = (h + ss - 1) / ss * ss;
      int[] px = new int[w * h];
      float[] zb = new float[w * h];
      Arrays.fill(zb, 1e9F);
      Cam m = this.cam(0);
      float[] q = new float[12];
      int mip = mip(k);
      for (int i = 0; i < this.faces; i++) {
         int f = this.F[i] & 7;
         if (!this.front(m, f, this.P[i * 12], this.P[i * 12 + 1], this.P[i * 12 + 2])) {
            continue;
         }
         for (int j = 0; j < 4; j++) {
            project(m, this.P[i * 12 + j * 3], this.P[i * 12 + j * 3 + 1], this.P[i * 12 + j * 3 + 2], q, j * 3);
            q[j * 3] = (q[j * 3] - this.offX) * k + ox;
            q[j * 3 + 1] = q[j * 3 + 1] * k + oy;
         }
         this.paint(px, zb, w, h, q, i * 4, this.C, this.T[i], mip);
      }
      Buf b = new Buf();
      this.rotors(m, 0, k, 0, b, mip);
      for (int i = 0; i < b.n; i++) {
         for (int j = 0; j < 4; j++) {
            q[j * 3] = b.v[i * 16 + j * 4] + ox;
            q[j * 3 + 1] = b.v[i * 16 + j * 4 + 1] + oy;
            q[j * 3 + 2] = b.d[i];
         }
         this.paint(px, zb, w, h, q, i * 4, b.c, b.t[i], mip);
      }
      int sw = w / ss, sh = h / ss;
      int[] out = new int[sw * sh];
      for (int y = 0; y < sh; y++) {
         for (int x = 0; x < sw; x++) {
            int a = 0, r = 0, g = 0, bl = 0;
            for (int j = 0; j < ss; j++) {
               for (int i = 0; i < ss; i++) {
                  int c = px[(y * ss + j) * w + x * ss + i];
                  if (c != 0) {
                     a++;
                     r += c >> 16 & 255;
                     g += c >> 8 & 255;
                     bl += c & 255;
                  }
               }
            }
            if (a > 0) {
               out[y * sw + x] = a * 255 / (ss * ss) << 24 | r / a << 16 | g / a << 8 | bl / a;
            }
         }
      }
      BufferedImage img = new BufferedImage(sw, sh, BufferedImage.TYPE_INT_ARGB);
      img.setRGB(0, 0, sw, sh, out, 0, sw);
      return new Art(img, Math.round(ox / ss), Math.round(oy / ss));
   }

   private void paint(int[] px, float[] zb, int w, int h, float[] q, int ci, int[] col, int tile, int mip) {
      this.tri(px, zb, w, h, q, 0, 1, 2, ci, col, tile, mip);
      this.tri(px, zb, w, h, q, 0, 2, 3, ci, col, tile, mip);
   }

   private void tri(int[] px, float[] zb, int w, int h, float[] q, int a, int b, int c, int ci, int[] col, int tile, int mip) {
      float x0 = q[a * 3], y0 = q[a * 3 + 1], x1 = q[b * 3], y1 = q[b * 3 + 1], x2 = q[c * 3], y2 = q[c * 3 + 1];
      float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
      if (Math.abs(area) < 1e-4F) {
         return;
      }
      int ax = (int)Math.max(0, Math.floor(Math.min(x0, Math.min(x1, x2)))), bx = (int)Math.min(w - 1, Math.ceil(Math.max(x0, Math.max(x1, x2))));
      int ay = (int)Math.max(0, Math.floor(Math.min(y0, Math.min(y1, y2)))), by = (int)Math.min(h - 1, Math.ceil(Math.max(y0, Math.max(y1, y2))));
      int tx = tile % 16 * 32 + MX[mip], ty = tile / 16 * 16, ts = MS[mip];
      int ca = col[ci + a], cb = col[ci + b], cc = col[ci + c];
      float ua = a > 1 ? 1 : 0, ub = b > 1 ? 1 : 0, uc = c > 1 ? 1 : 0;
      float va = a == 1 || a == 2 ? 1 : 0, vb = b == 1 || b == 2 ? 1 : 0, vc = c == 1 || c == 2 ? 1 : 0;
      for (int y = ay; y <= by; y++) {
         for (int x = ax; x <= bx; x++) {
            float fx = x + 0.5F, fy = y + 0.5F;
            float w1 = ((fx - x0) * (y2 - y0) - (x2 - x0) * (fy - y0)) / area;
            float w2 = ((x1 - x0) * (fy - y0) - (fx - x0) * (y1 - y0)) / area;
            float w0 = 1 - w1 - w2;
            if (w0 < -0.001F || w1 < -0.001F || w2 < -0.001F) {
               continue;
            }
            float d = q[a * 3 + 2] * w0 + q[b * 3 + 2] * w1 + q[c * 3 + 2] * w2;
            int o = y * w + x;
            if (d >= zb[o]) {
               continue;
            }
            int iu = Math.max(0, Math.min(ts - 1, (int)((ua * w0 + ub * w1 + uc * w2) * ts)));
            int iv = Math.max(0, Math.min(ts - 1, (int)((va * w0 + vb * w1 + vc * w2) * ts)));
            int t = this.tiles.px[(ty + iv) * ATLAS + tx + iu];
            if (t == 0) {
               continue;
            }
            int out = 0xFF000000;
            for (int s = 16; s >= 0; s -= 8) {
               float l = (ca >> s & 255) * w0 + (cb >> s & 255) * w1 + (cc >> s & 255) * w2;
               out |= Math.max(0, Math.min(255, (int)((t >> s & 255) * l / 255.0F))) << s;
            }
            zb[o] = d;
            px[o] = out;
         }
      }
   }

   // ---------------------------------------------------------------- Live

   /** Vierecke für compat/Quads: x, y, u, v je Ecke und ARGB je Ecke. */
   static final class Buf {
      float[] v = new float[16 * 1024];
      int[] c = new int[4 * 1024];
      /** nur für das Standbild */
      float[] d = new float[64];
      short[] t = new short[64];
      int n;

      private void room() {
         if (this.n * 16 + 16 > this.v.length) {
            this.v = Arrays.copyOf(this.v, this.v.length * 2);
            this.c = Arrays.copyOf(this.c, this.c.length * 2);
         }
         if (this.n < 4096 && this.n >= this.d.length) {
            this.d = Arrays.copyOf(this.d, this.d.length * 2);
            this.t = Arrays.copyOf(this.t, this.t.length * 2);
         }
      }
   }

   /**
    * Insel von hinten nach vorn als Vierecke, (0, 0) = Mitte der Oberfläche, width = Breite in GUI-Einheiten, dev = Pixel je Einheit.
    * Zellen werden je Achse zur Kamera hin durchlaufen: damit stimmt die Überdeckung ohne Sortieren.
    */
   void live(float yaw, float width, float dev, float time, float alpha, Buf b) {
      b.n = 0;
      Cam m = this.cam(yaw);
      float k = width * this.unit;
      // beim Drehen zur Mitte hin ausrichten
      float ox = this.offX * (float)Math.max(0, Math.cos(yaw));
      int mip = mip(k * dev);
      int al = (int)(255 * Math.max(0, Math.min(1, alpha))) << 24;
      float[] q = new float[12];
      int cx = Math.max(-1, Math.min(this.n, (int)Math.floor(m.ex)));
      int cz = Math.max(-1, Math.min(this.n, (int)Math.floor(m.ez)));
      // Räder nach ihrer Zelle einreihen
      int rn = this.world.rotors.size();
      for (int iz = 0; iz < this.n; iz++) {
         int z = iz < cz ? iz : this.n - 1 - (iz - Math.max(0, cz));
         for (int ix = 0; ix < this.n; ix++) {
            int x = ix < cx ? ix : this.n - 1 - (ix - Math.max(0, cx));
            int e = this.col[z * this.n + x + 1];
            for (int i = this.col[z * this.n + x]; i < e; i++) {
               int bits = this.F[i];
               int o = i * 12;
               if (!this.front(m, bits & 7, this.P[o], this.P[o + 1], this.P[o + 2])) {
                  continue;
               }
               for (int j = 0; j < 4; j++) {
                  project(m, this.P[o + j * 3], this.P[o + j * 3 + 1], this.P[o + j * 3 + 2], q, j * 3);
               }
               b.room();
               int t = this.T[i];
               this.corners(b, q, k, ox, t, mip, (bits & 7) == 5);
               for (int j = 0; j < 4; j++) {
                  int c = this.C[i * 4 + j] & 0xFFFFFF;
                  if ((bits & 48) != 0) {
                     c = wave(c, bits, this.P[o + j * 3], this.P[o + j * 3 + 1], this.P[o + j * 3 + 2], time);
                  }
                  b.c[b.n * 4 + j] = al | c;
               }
               b.n++;
            }
            for (int r = 0; r < rn; r++) {
               IsleWorld.Rotor w = this.world.rotors.get(r);
               if ((int)w.x() == x && (int)w.z() == z) {
                  this.rotor(m, r, k, ox, time, al, b, mip);
               }
            }
         }
      }
   }

   private static int wave(int c, int bits, float x, float y, float z, float t) {
      float f;
      if ((bits & 32) != 0) {
         f = 0.90F + 0.14F * (float)Math.sin(x * 0.7 + z * 0.9 + y * 0.8 + t * 1.7);
      } else if ((bits & 64) != 0) {
         // Wasserfall: helle Streifen laufen nach unten
         f = 0.94F + 0.30F * (float)Math.pow(0.5 + 0.5 * Math.sin(y * 1.1 + t * 6.5 + (x * 3.1 + z * 1.7) % 6.0), 3);
      } else {
         f = 0.93F + 0.10F * (float)Math.sin(x * 0.9 + t * 1.3) + 0.09F * (float)Math.sin(z * 1.1 - t * 1.6 + x * 0.3);
      }
      return Math.min(255, (int)((c >> 16 & 255) * f)) << 16 | Math.min(255, (int)((c >> 8 & 255) * f)) << 8 | Math.min(255, (int)((c & 255) * f));
   }

   private void corners(Buf b, float[] q, float k, float ox, int tile, int mip, boolean both) {
      float s = MS[mip];
      float u0 = (tile % 16 * 32 + MX[mip] + 0.02F) / ATLAS, v0 = (tile / 16 * 16 + 0.02F) / ATLAS;
      float u1 = u0 + (s - 0.04F) / ATLAS, v1 = v0 + (s - 0.04F) / ATLAS;
      // Kreuzflächen sind von beiden Seiten sichtbar: Umlaufrichtung anpassen
      boolean flip = both && (q[3] - q[0]) * (q[7] - q[1]) - (q[6] - q[0]) * (q[4] - q[1]) > 0;
      for (int j = 0; j < 4; j++) {
         int g = flip ? 3 - j : j;
         int o = b.n * 16 + j * 4;
         b.v[o] = (q[g * 3] - ox) * k;
         b.v[o + 1] = q[g * 3 + 1] * k;
         b.v[o + 2] = g > 1 ? u1 : u0;
         b.v[o + 3] = g == 1 || g == 2 ? v1 : v0;
      }
   }

   private void rotors(Cam m, float yaw, float k, float time, Buf b, int mip) {
      for (int r = 0; r < this.world.rotors.size(); r++) {
         this.rotor(m, r, k, this.offX, time, 0xFF000000, b, mip);
      }
   }

   /** Windmühlenflügel oder Wasserrad: Balken und Tuch als flache Quader-Vorderseiten in der Radebene. */
   private void rotor(Cam m, int id, float k, float ox, float time, int al, Buf b, int mip) {
      IsleWorld.Rotor w = this.world.rotors.get(id);
      double a0 = time * w.speed() + 0.35;
      float X = w.x() + 0.5F, Y = w.y() + IsleWorld.DOWN + 0.5F, Z = w.z() + 0.5F;
      for (int i = 0; i < w.blades(); i++) {
         double a = a0 + i * Math.PI * 2 / w.blades();
         if (w.rim()) {
            double e = a0 + (i + 1) * Math.PI * 2 / w.blades();
            this.plank(m, X, Y, Z, w.alongX(), a, w.r() - 1.1F, e, w.r() - 1.1F, w.r(), this.rotorTiles[id][0], k, ox, al, b, mip, 0.80F);
         }
         this.spoke(m, X, Y, Z, w.alongX(), a, 0, w.r(), 0.35F, 0.35F, this.rotorTiles[id][1], k, ox, al, b, mip, 0.62F);
         if (!w.rim()) {
            this.spoke(m, X, Y, Z, w.alongX(), a, w.r() * 0.22F, w.r(), 0.0F, w.r() * 0.24F, this.rotorTiles[id][0], k, ox, al, b, mip, 0.86F);
         }
      }
   }

   private void spoke(Cam m, float X, float Y, float Z, boolean ax, double a, float r0, float r1, float l, float r, int tile, float k, float ox, int al, Buf b, int mip, float shade) {
      float c = (float)Math.cos(a), s = (float)Math.sin(a);
      this.wheelQuad(m, X, Y, Z, ax, c * r1 - s * -l, s * r1 + c * -l, c * r0 - s * -l, s * r0 + c * -l, c * r0 - s * r, s * r0 + c * r, c * r1 - s * r, s * r1 + c * r, tile, k, ox, al, b,
         mip, shade);
   }

   private void plank(Cam m, float X, float Y, float Z, boolean ax, double a, float in, double e, float in2, float out, int tile, float k, float ox, int al, Buf b, int mip, float shade) {
      float c0 = (float)Math.cos(a), s0 = (float)Math.sin(a), c1 = (float)Math.cos(e), s1 = (float)Math.sin(e);
      this.wheelQuad(m, X, Y, Z, ax, c0 * out, s0 * out, c0 * in, s0 * in, c1 * in2, s1 * in2, c1 * out, s1 * out, tile, k, ox, al, b, mip, shade);
   }

   private void wheelQuad(Cam m, float X, float Y, float Z, boolean ax, float p0, float h0, float p1, float h1, float p2, float h2, float p3, float h3, int tile, float k, float ox, int al,
      Buf b, int mip, float shade) {
      float[] q = new float[12];
      float[] p = {p0, h0, p1, h1, p2, h2, p3, h3};
      for (int j = 0; j < 4; j++) {
         project(m, ax ? X + p[j * 2] : X, Y + p[j * 2 + 1], ax ? Z : Z + p[j * 2], q, j * 3);
      }
      b.room();
      if (b.n < b.d.length) {
         b.d[b.n] = (q[2] + q[8]) / 2 - 0.3F;
         b.t[b.n] = (short)tile;
      }
      this.corners(b, q, k, ox, tile, mip, true);
      int v = (int)(255 * shade / BOOST * 1.15F);
      for (int j = 0; j < 4; j++) {
         b.c[b.n * 4 + j] = al | v << 16 | v << 8 | (int)(v * 0.95F);
      }
      b.n++;
   }

   // ---------------------------------------------------------------- Bildhelfer

   /** Weicher runder Schein hinter der Insel unter der Maus. */
   static BufferedImage halo() {
      BufferedImage img = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
      for (int y = 0; y < 256; y++) {
         for (int x = 0; x < 256; x++) {
            double d = Math.hypot(x - 127.5, y - 127.5) / 128.0;
            double a = d >= 1 ? 0 : (1 - d) * (1 - d) * (3 - 2 * (1 - d));
            img.setRGB(x, y, (int)(210 * Math.max(0, a)) << 24 | 0xFFFFFF);
         }
      }
      return img;
   }

   /** Kantenlänge eines Blocks im Bild. */
   float block(float width) {
      return this.unit * width;
   }

   static BufferedImage pad(BufferedImage src, int p) {
      BufferedImage out = new BufferedImage(src.getWidth() + p * 2, src.getHeight() + p * 2, BufferedImage.TYPE_INT_ARGB);
      out.setRGB(p, p, src.getWidth(), src.getHeight(), src.getRGB(0, 0, src.getWidth(), src.getHeight(), null, 0, src.getWidth()), 0, src.getWidth());
      return out;
   }

   /** Leuchtender Umriss in Weiß (wird beim Zeichnen eingefärbt), nach außen weicher. */
   static BufferedImage glow(BufferedImage src, int p) {
      int w = src.getWidth();
      int h = src.getHeight();
      int[] in = src.getRGB(0, 0, w, h, null, 0, w);
      int[] out = new int[w * h];
      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            if (in[y * w + x] >>> 24 < 100) {
               continue;
            }
            // nur Randpixel strahlen
            if (x > 0 && y > 0 && x < w - 1 && y < h - 1 && in[y * w + x - 1] >>> 24 >= 100 && in[y * w + x + 1] >>> 24 >= 100 && in[(y - 1) * w + x] >>> 24 >= 100
               && in[(y + 1) * w + x] >>> 24 >= 100) {
               out[y * w + x] = 0xFFFFFFFF;
               continue;
            }
            for (int b = Math.max(0, y - p); b <= Math.min(h - 1, y + p); b++) {
               for (int a = Math.max(0, x - p); a <= Math.min(w - 1, x + p); a++) {
                  double d = Math.hypot(a - x, b - y);
                  int v = d > p + 0.5 ? 0 : (int)(255 * (1.0 - d / (p + 1.0)));
                  if (v > out[b * w + a] >>> 24) {
                     out[b * w + a] = v << 24 | 0xFFFFFF;
                  }
               }
            }
         }
      }
      BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      img.setRGB(0, 0, w, h, out, 0, w);
      return img;
   }
}
