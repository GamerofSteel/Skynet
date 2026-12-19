package net.skynet.slayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Kleine 3D-Bühne für den Slayer-Reveal: Quader und Vierecke in Weltkoordinaten, ein Texturatlas, eine Tiefensortierung.
 * Bewusst ohne Minecraft-Klassen, damit tests/stage/StagePreview dieselben Bilder ohne Spiel rechnen kann.
 * Sortiert wird Objekt -> Teil -> Reihenfolge; Quader sind konvex, ihre sichtbaren Flächen überdecken sich nie.
 */
final class Stage {
   static final int AW = 512;
   static final int AH = 1024;
   private static final float NEAR = 0.3F;
   /** Ecken je Fläche (oben, unten, links, vorn, rechts, hinten): oben links, u-Richtung, v-Richtung. Bit 0 x, 1 y, 2 z. */
   private static final int[][] FACE = {{6, 7, 2}, {0, 1, 4}, {6, 2, 4}, {2, 3, 0}, {3, 7, 1}, {7, 6, 5}};

   interface Loader {
      /** ARGB-Pixel, size[0] = Breite, size[1] = Höhe; null = fehlt. */
      int[] load(String path, int[] size);
   }

   // ---------------------------------------------------------------- Atlas

   static final class Atlas {
      final int[] px = new int[AW * AH];
      private final Map<String, int[]> rects = new HashMap<>();
      private final Loader loader;
      private int x;
      private int y;
      private int row;
      boolean dirty = true;

      Atlas(Loader loader) {
         this.loader = loader;
         int[] w = this.alloc("white", 4, 4);
         this.fill(w, 0xFFFFFFFF);
         int[] s = this.alloc("soft", 32, 32);
         for (int j = 0; j < 32; j++) {
            for (int i = 0; i < 32; i++) {
               float d = (float)Math.hypot(i - 15.5F, j - 15.5F) / 15.5F;
               float k = Math.max(0.0F, 1.0F - d);
               this.px[(s[1] + j) * AW + s[0] + i] = (int)(255.0F * k * k) << 24 | 0xFFFFFF;
            }
         }
      }

      int[] alloc(String name, int w, int h) {
         if (this.x + w > AW) {
            this.x = 0;
            this.y += this.row;
            this.row = 0;
         }
         if (this.y + h > AH) {
            return new int[]{0, 0, 4, 4};
         }
         int[] r = {this.x, this.y, w, h};
         this.x += w;
         this.row = Math.max(this.row, h);
         this.rects.put(name, r);
         this.dirty = true;
         return r;
      }

      private void fill(int[] r, int c) {
         for (int j = 0; j < r[3]; j++) {
            Arrays.fill(this.px, (r[1] + j) * AW + r[0], (r[1] + j) * AW + r[0] + r[2], c);
         }
      }

      /** Textur in Vanilla-Auflösung (w breit); größere Resourcepacks werden heruntergerechnet, Animationen liegen untereinander. */
      int[] tex(String path, int w, int fallback) {
         int[] r = this.rects.get(path);
         if (r != null) {
            return r;
         }
         int[] size = new int[2];
         int[] src = null;
         try {
            src = this.loader.load(path, size);
         } catch (Throwable ignored) {
         }
         if (src == null || size[0] < w) {
            r = this.alloc(path, w, w);
            for (int j = 0; j < w; j++) {
               for (int i = 0; i < w; i++) {
                  this.px[(r[1] + j) * AW + r[0] + i] = shade(fallback, 0.8F + 0.35F * hash(i, j, path.hashCode()));
               }
            }
            return r;
         }
         int k = size[0] / w;
         int h = Math.min(512, size[1] / k);
         r = this.alloc(path, w, h);
         for (int j = 0; j < r[3] && j < h; j++) {
            for (int i = 0; i < r[2]; i++) {
               this.px[(r[1] + j) * AW + r[0] + i] = src[(j * k + k / 2) * size[0] + i * k + k / 2];
            }
         }
         return r;
      }

      int[] block(String name) {
         return this.tex("minecraft:textures/block/" + name + ".png", 16, 0xFF808080);
      }

      /** Ein Bild einer animierten 16×16-Textur. */
      int[] frame(String name, int i) {
         int[] r = this.block(name);
         int n = Math.max(1, r[3] / 16);
         return new int[]{r[0], r[1] + Math.floorMod(i, n) * 16, 16, 16};
      }

      int[] mob(String path) {
         return this.tex("minecraft:textures/entity/" + path + ".png", path.startsWith("end_crystal") ? 128 : path.startsWith("bat") ? 32 : 64, 0xFF808080);
      }

      int[] white() {
         return this.rects.get("white");
      }

      int[] soft() {
         return this.rects.get("soft");
      }
   }

   // ---------------------------------------------------------------- Modelle

   static final class Part {
      int parent = -1;
      float px;
      float py;
      float pz;
      float x0;
      float y0;
      float z0;
      float w;
      float h;
      float d;
      /** Vanilla-Box-UV: linke obere Ecke im Atlas + Texturmaße; null-Rechteck = eigene Flächen. */
      int u;
      int v;
      int tw;
      int th;
      int td;
      int[][] faces;
      boolean mir;
      boolean glow;
      boolean both;
      float bias;
      float rx;
      float ry;
      float rz;
      float ox;
      float oy;
      float oz;
      float sc = 1.0F;
      int col = -1;
      boolean hide;

      Part rot(float x, float y, float z) {
         this.rx = x;
         this.ry = y;
         this.rz = z;
         return this;
      }

      Part glow() {
         this.glow = true;
         return this;
      }

      Part both() {
         this.both = true;
         return this;
      }

      Part mir() {
         this.mir = true;
         return this;
      }

      Part bias(float b) {
         this.bias = b;
         return this;
      }

      Part tint(int c) {
         this.col = c;
         return this;
      }
   }

   static final class Model {
      final List<Part> parts = new ArrayList<>();
      private final Map<String, Integer> names = new HashMap<>();
      float height = 32.0F;

      private Part base(String n, String parent, float px, float py, float pz, float x0, float y0, float z0, float w, float h, float d) {
         Part p = new Part();
         p.parent = parent == null ? -1 : this.names.get(parent);
         p.px = px;
         p.py = py;
         p.pz = pz;
         p.x0 = x0;
         p.y0 = y0;
         p.z0 = z0;
         p.w = w;
         p.h = h;
         p.d = d;
         this.parts.add(p);
         this.names.put(n, this.parts.size() - 1);
         return p;
      }

      /** Quader mit Vanilla-Layout ab (u, v) in der Textur t; inf = Aufblähung (Rüstung, Hut-Ebene). */
      Part uv(String n, String parent, int[] t, int u, int v, float px, float py, float pz, float x0, float y0, float z0, int w, int h, int d, float inf) {
         Part p = this.base(n, parent, px, py, pz, x0 - inf, y0 - inf, z0 - inf, w + 2.0F * inf, h + 2.0F * inf, d + 2.0F * inf);
         p.u = t[0] + u;
         p.v = t[1] + v;
         p.tw = w;
         p.th = h;
         p.td = d;
         p.bias = inf * 0.02F;
         return p;
      }

      /** Quader mit Blocktexturen (16 Einheiten = 1 Block), Ausschnitt passend zur Größe. */
      Part block(String n, String parent, int[] side, int[] top, float px, float py, float pz, float x0, float y0, float z0, float w, float h, float d) {
         Part p = this.base(n, parent, px, py, pz, x0, y0, z0, w, h, d);
         p.faces = new int[][]{crop(top, w, d), crop(top, w, d), crop(side, d, h), crop(side, w, h), crop(side, d, h), crop(side, w, h)};
         return p;
      }

      Part p(String n) {
         Integer i = this.names.get(n);
         return i == null ? null : this.parts.get(i);
      }

      void rot(String n, float x, float y, float z) {
         Part p = this.p(n);
         if (p != null) {
            p.rot(x, y, z);
         }
      }

      void off(String n, float x, float y, float z) {
         Part p = this.p(n);
         if (p != null) {
            p.ox = x;
            p.oy = y;
            p.oz = z;
         }
      }

      void hide(String n, boolean h) {
         Part p = this.p(n);
         if (p != null) {
            p.hide = h;
         }
      }

      void tint(int c) {
         for (Part p : this.parts) {
            p.col = c;
         }
      }
   }

   static int[] crop(int[] t, float w, float h) {
      return new int[]{t[0], t[1], Math.max(1, Math.min(t[2], Math.round(w))), Math.max(1, Math.min(Math.min(16, t[3]), Math.round(h)))};
   }

   // ---------------------------------------------------------------- Bild

   final Atlas atlas;
   float cosY = 1.0F;
   float sinY;
   float camX;
   float camY;
   float camZ;
   float fS;
   float cxS;
   float horS;
   float amb = 0.42F;
   float dif = 0.62F;
   int skyTint = -1;
   int fogCol = 0xFF000000;
   float fogFrom = 5.0F;
   float fogLen = 34.0F;
   float alpha = 1.0F;
   int rimC;
   float rim;

   private final float[] lights = new float[12 * 7];
   private int nl;
   private float[] V = new float[4096 * 16];
   private int[] C = new int[4096 * 4];
   private long[] K = new long[4096];
   private int n;
   private long objKey;
   private int seq;
   private float[] MT = new float[64 * 12];
   private final float[] W = new float[24];
   private final float[] Q = new float[12];
   private final float[] R = new float[9];
   private final float[] T = new float[12];
   private boolean sorted;
   private float inner;

   private final float[][] outV = new float[9][0];
   private final int[][] outC = new int[9][0];
   private int ring;

   Stage(Atlas atlas) {
      this.atlas = atlas;
   }

   void begin() {
      this.n = 0;
      this.nl = 0;
      this.seq = 0;
      this.sorted = false;
      this.alpha = 1.0F;
   }

   int quads() {
      return this.n;
   }

   /** Punktlicht; nur die ersten zwölf zählen. */
   void light(float x, float y, float z, int col, float power, float range) {
      if (this.nl < 12 && power > 0.01F) {
         int o = this.nl++ * 7;
         this.lights[o] = x;
         this.lights[o + 1] = y;
         this.lights[o + 2] = z;
         this.lights[o + 3] = power * (col >> 16 & 255) / 255.0F;
         this.lights[o + 4] = power * (col >> 8 & 255) / 255.0F;
         this.lights[o + 5] = power * (col & 255) / 255.0F;
         this.lights[o + 6] = 1.0F / (range * range);
      }
   }

   float depth(float x, float z) {
      return x * this.sinY + (z - 24.0F) * this.cosY + 24.0F - this.camZ;
   }

   private float dist(float x, float y, float z) {
      float rz = z - 24.0F;
      float a = x * this.cosY - rz * this.sinY - this.camX;
      float b = y - this.camY;
      float c = x * this.sinY + rz * this.cosY + 24.0F - this.camZ;
      return (float)Math.sqrt(a * a + b * b + c * c);
   }

   /** Beginnt ein Objekt; alles danach wird gemeinsam nach dieser Tiefe einsortiert. */
   void at(float x, float z) {
      this.key(this.depth(x, z));
   }

   void key(float d) {
      this.objKey = (long)(Math.max(0.0F, Math.min(120.0F, d + 2.0F)) * 8192.0F) << 37;
   }

   /** Bodenebene (immer zuerst) und Bodenschatten darüber. */
   void floor(int layer) {
      this.objKey = (long)(127 - layer) * 8192L << 37;
   }

   private void grow() {
      this.V = Arrays.copyOf(this.V, this.V.length * 2);
      this.C = Arrays.copyOf(this.C, this.C.length * 2);
      this.K = Arrays.copyOf(this.K, this.K.length * 2);
   }

   private static final int[] QI = {0, 1, 2, 3};

   /**
    * Viereck in Weltkoordinaten: oben links, unten links, unten rechts, oben rechts.
    * cull: nur von vorn sichtbar. glow: ungeschattet.
    */
   private void quad(float[] p, int[] r, boolean mir, int col, boolean glow, boolean cull, float partD) {
      float a = (col >>> 24) / 255.0F * this.alpha;
      if (a < 0.004F || this.n >= 60000) {
         return;
      }
      if (this.n >= this.K.length) {
         this.grow();
      }
      float far = 0.0F;
      float[] c = this.Q;
      int o = this.n * 16;
      for (int i = 0; i < 4; i++) {
         float rz = p[i * 3 + 2] - 24.0F;
         float x = p[i * 3] * this.cosY - rz * this.sinY - this.camX;
         float z = p[i * 3] * this.sinY + rz * this.cosY + 24.0F - this.camZ;
         if (z < NEAR) {
            return;
         }
         far = Math.max(far, z);
         float s = this.fS / z;
         c[i * 3] = this.cxS + x * s;
         c[i * 3 + 1] = this.horS - (p[i * 3 + 1] - this.camY) * s;
         c[i * 3 + 2] = z;
      }
      float wide = this.cxS * 2.0F;
      if (Math.max(Math.max(c[0], c[3]), Math.max(c[6], c[9])) < -20.0F || Math.min(Math.min(c[0], c[3]), Math.min(c[6], c[9])) > wide + 20.0F) {
         return;
      }
      float cross = (c[9] - c[0] + c[6] - c[3]) * (c[4] - c[1] + c[7] - c[10]) - (c[10] - c[1] + c[7] - c[4]) * (c[3] - c[0] + c[6] - c[9]);
      boolean back = cross < 0.0F;
      if (back && cull || Math.abs(cross) < 0.02F) {
         return;
      }
      // Normale in der Welt
      float ux = p[9] - p[0];
      float uy = p[10] - p[1];
      float uz = p[11] - p[2];
      float vx = p[3] - p[0];
      float vy = p[4] - p[1];
      float vz = p[5] - p[2];
      float nx = vy * uz - vz * uy;
      float ny = vz * ux - vx * uz;
      float nz = vx * uy - vy * ux;
      float nn = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
      if (nn > 1.0E-7F) {
         nx /= -nn;
         ny /= -nn;
         nz /= -nn;
      }
      if (back) {
         partD += this.inner; // Innenseite einer Hülle liegt hinter dem, was sie umhüllt
         nx = -nx;
         ny = -ny;
         nz = -nz;
      }
      float ndl = Math.max(0.0F, -0.496F * nx + 0.744F * ny - 0.447F * nz);
      float cr = (col >> 16 & 255) / 255.0F;
      float cg = (col >> 8 & 255) / 255.0F;
      float cb = (col & 255) / 255.0F;
      float u0 = r[0] + 0.02F;
      float u1 = r[0] + r[2] - 0.02F;
      if (mir) {
         float s = u0;
         u0 = u1;
         u1 = s;
      }
      float v0 = r[1] + 0.02F;
      float v1 = r[1] + r[3] - 0.02F;
      for (int i = 0; i < 4; i++) {
         int s = back ? 3 - i : i;
         int q = o + i * 4;
         this.V[q] = c[s * 3];
         this.V[q + 1] = c[s * 3 + 1];
         this.V[q + 2] = (s < 2 ? u0 : u1) / AW;
         this.V[q + 3] = (s == 0 || s == 3 ? v0 : v1) / AH;
         float lr = 1.0F;
         float lg = 1.0F;
         float lb = 1.0F;
         if (!glow) {
            float k = this.amb + this.dif * ndl;
            float rk = this.rim * Math.max(0.0F, 0.35F - ndl);
            lr = k * (this.skyTint >> 16 & 255) / 255.0F + rk * (this.rimC >> 16 & 255) / 255.0F;
            lg = k * (this.skyTint >> 8 & 255) / 255.0F + rk * (this.rimC >> 8 & 255) / 255.0F;
            lb = k * (this.skyTint & 255) / 255.0F + rk * (this.rimC & 255) / 255.0F;
            for (int l = 0; l < this.nl; l++) {
               int lo = l * 7;
               float dx = this.lights[lo] - p[s * 3];
               float dy = this.lights[lo + 1] - p[s * 3 + 1];
               float dz = this.lights[lo + 2] - p[s * 3 + 2];
               float dd = dx * dx + dy * dy + dz * dz;
               float fall = dd * this.lights[lo + 6];
               if (fall < 9.0F) {
                  float f = (1.0F - fall / 9.0F) / (1.0F + 2.0F * fall);
                  f *= 0.3F + 0.7F * Math.max(0.0F, (nx * dx + ny * dy + nz * dz) / (float)Math.sqrt(dd + 1.0E-4F));
                  lr += this.lights[lo + 3] * f;
                  lg += this.lights[lo + 4] * f;
                  lb += this.lights[lo + 5] * f;
               }
            }
         }
         float fk = Math.max(0.0F, Math.min(1.0F, (c[s * 3 + 2] - this.fogFrom) / this.fogLen));
         if (glow) {
            fk *= 0.5F;
         }
         lr = lr * cr * (1.0F - fk) + fk * (this.fogCol >> 16 & 255) / 255.0F;
         lg = lg * cg * (1.0F - fk) + fk * (this.fogCol >> 8 & 255) / 255.0F;
         lb = lb * cb * (1.0F - fk) + fk * (this.fogCol & 255) / 255.0F;
         this.C[this.n * 4 + i] = (int)(a * 255.0F) << 24 | (int)(255.0F * Math.min(1.0F, lr)) << 16 | (int)(255.0F * Math.min(1.0F, lg)) << 8 | (int)(255.0F * Math.min(1.0F, lb));
      }
      // absteigend: fern zuerst; bei Gleichstand zählt die Reihenfolge
      this.K[this.n] = this.objKey | (long)(Math.max(0.0F, Math.min(127.0F, partD)) * 8192.0F) << 17 | (long)(131071 - this.seq++ & 131071);
      this.n++;
   }

   // ---------------------------------------------------------------- Formen

   private final float[] P = new float[12];

   /** Freies Viereck, beidseitig. Punkte: oben links, unten links, unten rechts, oben rechts. */
   void quad(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, int[] tex, int col, boolean glow) {
      float[] p = this.P;
      p[0] = x0;
      p[1] = y0;
      p[2] = z0;
      p[3] = x1;
      p[4] = y1;
      p[5] = z1;
      p[6] = x2;
      p[7] = y2;
      p[8] = z2;
      p[9] = x3;
      p[10] = y3;
      p[11] = z3;
      this.quad(p, tex, false, col, glow, false, this.dist((x0 + x2) / 2.0F, (y0 + y2) / 2.0F, (z0 + z2) / 2.0F));
   }

   /** Immer zur Kamera gedreht, Mittelpunkt (x, y, z). */
   void bill(float x, float y, float z, float w, float h, int[] tex, int col, boolean glow) {
      float ax = this.cosY * w / 2.0F;
      float az = -this.sinY * w / 2.0F;
      this.quad(x - ax, y + h / 2.0F, z - az, x - ax, y - h / 2.0F, z - az, x + ax, y - h / 2.0F, z + az, x + ax, y + h / 2.0F, z + az, tex, col, glow);
   }

   /** Weicher Lichtfleck. */
   void glow(float x, float y, float z, float r, int rgb, float al) {
      if (al > 0.01F) {
         this.bill(x, y, z, r * 2.0F, r * 2.0F, this.atlas.soft(), col(rgb, al), true);
      }
   }

   /** Weicher Fleck flach auf dem Boden (Schatten oder Licht). */
   void blot(float x, float z, float r, int rgb, float al, int layer) {
      long k = this.objKey;
      this.floor(layer);
      this.quad(x - r, 0.02F, z + r, x - r, 0.02F, z - r, x + r, 0.02F, z - r, x + r, 0.02F, z + r, this.atlas.soft(), col(rgb, al), true);
      this.objKey = k;
   }

   /** Linie als schmales, zur Kamera gedrehtes Band. */
   void beam(float x0, float y0, float z0, float x1, float y1, float z1, float w, int[] tex, int col, boolean glow) {
      float dx = x1 - x0;
      float dy = y1 - y0;
      float dz = z1 - z0;
      float ex = (x0 + x1) / 2.0F - (this.camX * this.cosY + (this.camZ - 24.0F) * this.sinY);
      float ey = (y0 + y1) / 2.0F - this.camY;
      float ez = (z0 + z1) / 2.0F - (-this.camX * this.sinY + (this.camZ - 24.0F) * this.cosY + 24.0F);
      float nx = dy * ez - dz * ey;
      float ny = dz * ex - dx * ez;
      float nz = dx * ey - dy * ex;
      float l = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
      if (l < 1.0E-5F) {
         return;
      }
      float k = w / 2.0F / l;
      nx *= k;
      ny *= k;
      nz *= k;
      this.quad(x0 + nx, y0 + ny, z0 + nz, x0 - nx, y0 - ny, z0 - nz, x1 - nx, y1 - ny, z1 - nz, x1 + nx, y1 + ny, z1 + nz, tex, col, glow);
   }

   private static void euler(float[] r, float rx, float ry, float rz) {
      float cx = (float)Math.cos(rx);
      float sx = (float)Math.sin(rx);
      float cy = (float)Math.cos(ry);
      float sy = (float)Math.sin(ry);
      float cz = (float)Math.cos(rz);
      float sz = (float)Math.sin(rz);
      // Rz * Ry * Rx
      r[0] = cz * cy;
      r[1] = cz * sy * sx - sz * cx;
      r[2] = cz * sy * cx + sz * sx;
      r[3] = sz * cy;
      r[4] = sz * sy * sx + cz * cx;
      r[5] = sz * sy * cx - cz * sx;
      r[6] = -sy;
      r[7] = cy * sx;
      r[8] = cy * cx;
   }

   /** Würfel oder Quader um seinen Mittelpunkt, frei gedreht. */
   void cube(float x, float y, float z, float w, float h, float d, float rx, float ry, float rz, int[] side, int[] top, int col, boolean glow) {
      euler(this.R, rx, ry, rz);
      for (int k = 0; k < 8; k++) {
         float a = ((k & 1) != 0 ? w : -w) / 2.0F;
         float b = ((k & 2) != 0 ? h : -h) / 2.0F;
         float c = ((k & 4) != 0 ? d : -d) / 2.0F;
         this.W[k * 3] = x + this.R[0] * a + this.R[1] * b + this.R[2] * c;
         this.W[k * 3 + 1] = y + this.R[3] * a + this.R[4] * b + this.R[5] * c;
         this.W[k * 3 + 2] = z + this.R[6] * a + this.R[7] * b + this.R[8] * c;
      }
      float pd = this.dist(x, y, z);
      for (int f = 0; f < 6; f++) {
         this.corners(f);
         this.quad(this.P, f < 2 ? top : side, false, col, glow, true, pd);
      }
   }

   void cube(float x, float y, float z, float s, int[] tex, int col) {
      this.cube(x, y, z, s, s, s, 0.0F, 0.0F, 0.0F, tex, tex, col, false);
   }

   private void corners(int f) {
      int o = FACE[f][0] * 3;
      int u = FACE[f][1] * 3;
      int v = FACE[f][2] * 3;
      int w = (FACE[f][0] ^ FACE[f][0] ^ FACE[f][1] ^ FACE[f][0] ^ FACE[f][2]) * 3;
      for (int i = 0; i < 3; i++) {
         this.P[i] = this.W[o + i];
         this.P[3 + i] = this.W[v + i];
         this.P[6 + i] = this.W[w + i];
         this.P[9 + i] = this.W[u + i];
      }
   }

   /** Platz für Zusatzpunkte: Weltposition eines Punkts im Teil (nach draw). */
   float[] point(Model m, String part, float x, float y, float z) {
      int o = m.names.get(part) * 12;
      float[] t = this.MT;
      return new float[]{
         t[o] * x + t[o + 1] * y + t[o + 2] * z + t[o + 9], t[o + 3] * x + t[o + 4] * y + t[o + 5] * z + t[o + 10], t[o + 6] * x + t[o + 7] * y + t[o + 8] * z + t[o + 11]
      };
   }

   void draw(Model m, float x, float y, float z, float yaw, float s) {
      this.draw(m, x, y, z, yaw, 0.0F, 0.0F, s, -1, -1.0F, 0);
   }

   /** Drehung um die eigene Hochachse des Modells, vor allen anderen. */
   float spin;

   /** s = Welteinheiten je Modelleinheit. boom >= 0: Sekunden seit dem Zerplatzen. Alles unter y = 0 verschwindet im Boden. */
   void draw(Model m, float x, float y, float z, float yaw, float pitch, float roll, float s, int tint, float boom, int seed) {
      int np = m.parts.size();
      if (this.MT.length < np * 12) {
         this.MT = new float[np * 12];
      }
      float cy = (float)Math.cos(yaw);
      float sy = (float)Math.sin(yaw);
      float cp = (float)Math.cos(pitch);
      float sp = (float)Math.sin(pitch);
      float cr = (float)Math.cos(roll);
      float sr = (float)Math.sin(roll);
      // Wurzel: T * Ry * Rx * Rz * s
      float[] t = this.T;
      t[0] = s * (cy * cr + sy * sp * sr);
      t[1] = s * (-cy * sr + sy * sp * cr);
      t[2] = s * sy * cp;
      t[3] = s * cp * sr;
      t[4] = s * cp * cr;
      t[5] = -s * sp;
      t[6] = s * (-sy * cr + cy * sp * sr);
      t[7] = s * (sy * sr + cy * sp * cr);
      t[8] = s * cy * cp;
      t[9] = x;
      t[10] = y;
      t[11] = z;
      if (this.spin != 0.0F) {
         float c = (float)Math.cos(this.spin);
         float d = (float)Math.sin(this.spin);
         for (int r = 0; r < 9; r += 3) {
            float a = t[r];
            t[r] = c * a - d * t[r + 2];
            t[r + 2] = d * a + c * t[r + 2];
         }
      }
      float[] M = this.MT;
      for (int i = 0; i < np; i++) {
         Part p = m.parts.get(i);
         float[] q = p.parent < 0 ? t : M;
         int a = p.parent < 0 ? 0 : p.parent * 12;
         int o = i * 12;
         euler(this.R, p.rx, p.ry, p.rz);
         float tx = p.px + p.ox;
         float ty = p.py + p.oy;
         float tz = p.pz + p.oz;
         for (int r = 0; r < 3; r++) {
            float q0 = q[a + r * 3];
            float q1 = q[a + r * 3 + 1];
            float q2 = q[a + r * 3 + 2];
            float qt = q[a + 9 + r];
            for (int c = 0; c < 3; c++) {
               M[o + r * 3 + c] = p.sc * (q0 * this.R[c] + q1 * this.R[3 + c] + q2 * this.R[6 + c]);
            }
            M[o + 9 + r] = q0 * tx + q1 * ty + q2 * tz + qt;
         }
      }
      for (int i = 0; i < np; i++) {
         Part p = m.parts.get(i);
         if (p.hide || p.col >>> 24 == 0) {
            continue;
         }
         int o = i * 12;
         float mx = p.x0 + p.w / 2.0F;
         float my = p.y0 + p.h / 2.0F;
         float mz = p.z0 + p.d / 2.0F;
         float cx = M[o] * mx + M[o + 1] * my + M[o + 2] * mz + M[o + 9];
         float cyy = M[o + 3] * mx + M[o + 4] * my + M[o + 5] * mz + M[o + 10];
         float cz = M[o + 6] * mx + M[o + 7] * my + M[o + 8] * mz + M[o + 11];
         float bx = 0.0F;
         float by = 0.0F;
         float bz = 0.0F;
         float c1 = 1.0F;
         float s1 = 0.0F;
         float c2 = 1.0F;
         float s2 = 0.0F;
         if (boom >= 0.0F) {
            float H = m.height * s;
            float dx = cx - x + (rnd(i * 7 + seed) - 0.5F) * 0.4F * H;
            float dy = cyy - y - H * 0.4F;
            float dz = cz - z + (rnd(i * 7 + 3 + seed) - 0.5F) * 0.4F * H - 0.15F * H;
            float dl = (float)Math.max(0.01, Math.sqrt(dx * dx + dy * dy + dz * dz));
            float v = H * (0.9F + 1.3F * rnd(i * 7 + 1 + seed)) * boom;
            bx = dx / dl * v;
            by = dy / dl * v + H * 0.9F * boom - H * 1.6F * boom * boom;
            bz = dz / dl * v;
            by = Math.max(by, 0.1F - cyy);
            float a1 = (rnd(i * 7 + 4 + seed) - 0.5F) * 14.0F * boom;
            float a2 = (rnd(i * 7 + 5 + seed) - 0.5F) * 14.0F * boom;
            c1 = (float)Math.cos(a1);
            s1 = (float)Math.sin(a1);
            c2 = (float)Math.cos(a2);
            s2 = (float)Math.sin(a2);
         }
         boolean under = true;
         for (int k = 0; k < 8; k++) {
            float a = p.x0 + ((k & 1) != 0 ? p.w : 0.0F);
            float b = p.y0 + ((k & 2) != 0 ? p.h : 0.0F);
            float c = p.z0 + ((k & 4) != 0 ? p.d : 0.0F);
            float X = M[o] * a + M[o + 1] * b + M[o + 2] * c + M[o + 9];
            float Y = M[o + 3] * a + M[o + 4] * b + M[o + 5] * c + M[o + 10];
            float Z = M[o + 6] * a + M[o + 7] * b + M[o + 8] * c + M[o + 11];
            if (boom >= 0.0F) {
               float ex = X - cx;
               float ey = Y - cyy;
               float ez = Z - cz;
               float y1 = ey * c1 - ez * s1;
               float z1 = ey * s1 + ez * c1;
               X = cx + ex * c2 + z1 * s2 + bx;
               Y = cyy + y1 + by;
               Z = cz - ex * s2 + z1 * c2 + bz;
            }
            this.W[k * 3] = X;
            this.W[k * 3 + 1] = Y;
            this.W[k * 3 + 2] = Z;
            under &= Y <= 0.0F;
         }
         if (under) {
            continue;
         }
         int col = tint == -1 ? p.col : mul(p.col, tint);
         float pd = Math.max(0.0F, this.dist(cx + bx, cyy + by, cz + bz) - p.bias);
         for (int f = 0; f < 6; f++) {
            int[] r = this.region(p, f);
            if (r == null) {
               continue;
            }
            this.corners(f);
            if (!this.clip(r)) {
               continue;
            }
            this.inner = p.both ? s * Math.max(p.w, p.d) * 0.6F : 0.0F;
            this.quad(this.P, this.CR, p.mir, col, p.glow, !p.both, pd);
            this.inner = 0.0F;
         }
      }
   }

   private final int[] CR = new int[4];

   private int[] region(Part p, int f) {
      if (p.faces != null) {
         return p.faces[f];
      }
      int[] r = this.FR;
      int g = p.mir && (f == 2 || f == 4) ? 6 - f : f;
      switch (g) {
         case 0 -> set(r, p.u + p.td, p.v, p.tw, p.td);
         case 1 -> set(r, p.u + p.td + p.tw, p.v, p.tw, p.td);
         case 2 -> set(r, p.u, p.v + p.td, p.td, p.th);
         case 3 -> set(r, p.u + p.td, p.v + p.td, p.tw, p.th);
         case 4 -> set(r, p.u + p.td + p.tw, p.v + p.td, p.td, p.th);
         default -> set(r, p.u + 2 * p.td + p.tw, p.v + p.td, p.tw, p.th);
      }
      return r;
   }

   private final int[] FR = new int[4];

   private static void set(int[] r, int a, int b, int c, int d) {
      r[0] = a;
      r[1] = b;
      r[2] = c;
      r[3] = d;
   }

   /** Schneidet die Fläche P am Boden ab (Texturausschnitt wird mitgekürzt). false = ganz im Boden. */
   private boolean clip(int[] r) {
      System.arraycopy(r, 0, this.CR, 0, 4);
      float[] p = this.P;
      boolean a = p[1] < 0.0F;
      boolean b = p[4] < 0.0F;
      boolean c = p[7] < 0.0F;
      boolean d = p[10] < 0.0F;
      if (!a && !b && !c && !d) {
         return true;
      }
      if (a && b && c && d) {
         return false;
      }
      // je Kante zum Boden hin kürzen
      cut(p, 0, 3);
      cut(p, 9, 6);
      cut(p, 0, 9);
      cut(p, 3, 6);
      if (b && c && !a && !d) {
         float full = r[3];
         this.CR[3] = Math.max(1, Math.round(full * Math.max(0.05F, this.keep)));
      } else if (a && d && !b && !c) {
         int k = Math.max(1, Math.round(r[3] * Math.max(0.05F, this.keep)));
         this.CR[1] = r[1] + r[3] - k;
         this.CR[3] = k;
      }
      return true;
   }

   private float keep = 1.0F;

   private void cut(float[] p, int i, int j) {
      float a = p[i + 1];
      float b = p[j + 1];
      if (a < 0.0F == b < 0.0F) {
         return;
      }
      int lo = a < b ? i : j;
      int hi = a < b ? j : i;
      float k = p[hi + 1] / (p[hi + 1] - p[lo + 1]);
      p[lo] = p[hi] + (p[lo] - p[hi]) * k;
      p[lo + 1] = 0.0F;
      p[lo + 2] = p[hi + 2] + (p[lo + 2] - p[hi + 2]) * k;
      this.keep = k;
   }

   // ---------------------------------------------------------------- Ausgabe

   /** Fertiger Stapel: v, c und Anzahl. */
   static final class Batch {
      float[] v;
      int[] c;
      int n;
   }

   private final Batch[] batches = {new Batch(), new Batch(), new Batch(), new Batch(), new Batch(), new Batch(), new Batch(), new Batch(), new Batch()};

   /** Alle Vierecke mit Objekttiefe >= split (hinten) bzw. < split (vorn), von fern nach nah. Puffer gelten drei Bilder lang. */
   Batch batch(boolean back, float split) {
      if (!this.sorted) {
         Arrays.sort(this.K, 0, this.n);
         this.sorted = true;
      }
      long lim = (long)(Math.max(0.0F, Math.min(120.0F, split + 2.0F)) * 8192.0F) << 37;
      int lo = 0;
      int hi = this.n;
      while (lo < hi) {
         int m = lo + hi >>> 1;
         if (this.K[m] < lim) {
            lo = m + 1;
         } else {
            hi = m;
         }
      }
      int from = back ? lo : 0;
      int to = back ? this.n : lo;
      int cnt = to - from;
      int b = this.ring = (this.ring + 1) % 9;
      if (this.outV[b].length < cnt * 16) {
         this.outV[b] = new float[cnt * 20];
         this.outC[b] = new int[cnt * 5];
      }
      for (int i = 0; i < cnt; i++) {
         int q = 131071 - (int)(this.K[to - 1 - i] & 131071L);
         System.arraycopy(this.V, q * 16, this.outV[b], i * 16, 16);
         System.arraycopy(this.C, q * 4, this.outC[b], i * 4, 4);
      }
      Batch r = this.batches[b];
      r.v = this.outV[b];
      r.c = this.outC[b];
      r.n = cnt;
      return r;
   }

   // ---------------------------------------------------------------- Rechnen

   static float rnd(int i) {
      int x = i * 668265261;
      x ^= x >>> 15;
      x *= 739982445;
      x ^= x >>> 12;
      return (x & 16777215) / 1.6777216E7F;
   }

   static float hash(int x, int y, long seed) {
      long v = x * 73856093L ^ y * 19349663L ^ seed * 83492791L;
      v ^= v >>> 13;
      v *= 1540483477L;
      v ^= v >>> 15;
      return (float)(v & 16777215L) / 1.6777216E7F;
   }

   static int shade(int c, float k) {
      return c & 0xFF000000 | (int)Math.min(255.0F, (c >> 16 & 255) * k) << 16 | (int)Math.min(255.0F, (c >> 8 & 255) * k) << 8 | (int)Math.min(255.0F, (c & 255) * k);
   }

   static int mix(int a, int b, float k) {
      k = Math.max(0.0F, Math.min(1.0F, k));
      int o = 0;
      for (int s = 0; s < 32; s += 8) {
         o |= (int)((a >>> s & 255) * (1.0F - k) + (b >>> s & 255) * k) << s;
      }
      return o;
   }

   static int mul(int a, int b) {
      int o = 0;
      for (int s = 0; s < 32; s += 8) {
         o |= (a >>> s & 255) * (b >>> s & 255) / 255 << s;
      }
      return o;
   }

   static int col(int rgb, float al) {
      return (int)(255.0F * Math.max(0.0F, Math.min(1.0F, al))) << 24 | rgb & 0xFFFFFF;
   }
}
