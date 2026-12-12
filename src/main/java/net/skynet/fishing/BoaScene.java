package net.skynet.fishing;

import java.util.List;
import java.util.Random;
import net.skynet.common.mesh.Mesh;
import net.skynet.common.mesh.Raster;
import net.skynet.common.mesh.Tex;

/**
 * Titanoboa als echte 3D-Szene (Vollbild): ein Bayou-Fluss wie in der Backwater Bayou – Mangroven mit Stelzwurzeln,
 * Seerosen, Schilf, Lianen, Glühwürmchen, Nebel. Die Boa schlängelt sich aus dem Wasser heran: Kopf und Körperteile
 * sind Blöcke mit der Original-Hypixel-Kopftextur (Kopf mit Kiefer, Zunge, Brauen und Fangzähnen aus der Hut-Ebene).
 * Dann zoomt das Zielfernrohr heran und schießt Teil für Teil vom Schwanz nach vorne ab. Ohne Minecraft-Abhängigkeit,
 * damit die Szene auch offline als Bild geprüft werden kann.
 */
final class BoaScene {
   /** Ergebnis eines Frames. */
   static final class Frame {
      List<Raster.Op> ops;
      /** 0 = weit, 1 = voll im Zielfernrohr */
      double scope;
      boolean armed;
      int hits;
      boolean headshot;
      /** Weißer Blitz 0–1 */
      double flash;
   }

   /** Eingaben: Zeit seit Start (ms), Trefferzeit je Teil (0 = Kopf, 1–7 = Körperteile, -1 = nie), Zufall. */
   static final class In {
      long t;
      long seed;
      long[] hit = new long[8];
      long scopeAt = 1200L;
      long lastShot;
      /** Fehlschuss: Zeit (-1 = keiner) und verfehltes Teil (0 = Kopf) */
      long missAt = -1L;
      int missPart = -1;
      long end;
      int sw;
      int sh;
      int alpha = 255;
   }

   // ---------------------------------------------------------------- Texturen
   static final Tex SKIN = Tex.head("titanoboa");
   static final Tex WATER = Tex.anim("water_still", 32);
   static final Tex FLOW = new Tex("minecraft:textures/block/water_flow.png", 32, 1024);
   static final Tex MUD = Tex.block("mud"), GRASS_TOP = Tex.block("grass_block_top"), MOSS = Tex.block("moss_block"), DIRT = Tex.block("dirt"),
      MROOTS = Tex.block("muddy_mangrove_roots_side"), MLOG = Tex.block("mangrove_log"), MLOG_TOP = Tex.block("mangrove_log_top"),
      MLEAF = Tex.block("mangrove_leaves"), JLEAF = Tex.block("jungle_leaves"), LILY = Tex.block("lily_pad"), VINE = Tex.block("vine"),
      CANE = Tex.block("sugar_cane"), SEAGRASS = Tex.block("seagrass"), FERN = Tex.block("fern"), SGRASS = Tex.block("short_grass"),
      LFERN_T = Tex.block("large_fern_top"), LFERN_B = Tex.block("large_fern_bottom"), HROOTS = Tex.block("hanging_roots"),
      MOSSY = Tex.block("mossy_cobblestone"), DRIP = Tex.block("big_dripleaf_top"), ORCHID = Tex.block("blue_orchid");
   static final Tex[] SPLASH = new Tex[4];
   static final Tex[] BOOM = new Tex[16];
   static final Tex SMOKE = new Tex("minecraft:textures/particle/big_smoke_0.png", 16, 16);
   static final Tex GLOW = new Tex("minecraft:textures/particle/glow.png", 8, 8);
   static final Tex FIREFLY = new Tex("minecraft:textures/particle/firefly.png", 8, 8);

   static {
      for (int i = 0; i < 4; i++) {
         SPLASH[i] = new Tex("minecraft:textures/particle/splash_" + i + ".png", 8, 8);
      }
      for (int i = 0; i < 16; i++) {
         BOOM[i] = new Tex("minecraft:textures/particle/explosion_" + i + ".png", 32, 32);
      }
   }

   // Farben wie im Sumpf-Biom
   static final int WATER_TINT = 0x3E6A4E, SWAMP_GRASS = 0x6A7039, MANGROVE = 0x8DB127, LILY_TINT = 0x208030, CANE_TINT = 0x91BD59;
   static final int SKY_TOP = 0x7FA7A0, SKY_LOW = 0xD9D3A4, FOG = 0xB4BC96;

   // ---------------------------------------------------------------- Boa-Maße
   static final double HEAD = 2.6;
   /** Körperwürfel 1–14: Teil u = (i+1)/2, Größe nimmt zum Schwanz ab */
   static final int CUBES = 14;
   static final double[] SIZE = new double[CUBES + 1];
   static final double[] OFF = new double[CUBES + 1];

   static {
      SIZE[0] = HEAD;
      for (int i = 1; i <= CUBES; i++) {
         SIZE[i] = 2.15 - 0.085 * (i - 1);
      }
      OFF[0] = 0;
      for (int i = 1; i <= CUBES; i++) {
         OFF[i] = OFF[i - 1] + (SIZE[i - 1] + SIZE[i]) * 0.5 * (i == 1 ? 0.84 : 0.9);
      }
   }

   static int unitOf(int cube) {
      return (cube + 1) / 2;
   }

   // ---------------------------------------------------------------- Weg der Boa (Catmull-Rom, nach Bogenlänge)
   private static final double[][] CTRL = {{1.6, -6}, {1.2, 0}, {0.6, 6}, {0.1, 12}, {-0.3, 18}, {0.1, 24}, {0.4, 30}, {0.1, 36}, {0, 42}, {0, 48}, {0, 54}};
   private static final int SAMPLES = 900;
   private static final double[] PX = new double[SAMPLES], PZ = new double[SAMPLES], PS = new double[SAMPLES];

   static {
      int segs = CTRL.length - 3;
      for (int k = 0; k < SAMPLES; k++) {
         double g = k / (double)(SAMPLES - 1) * segs;
         int i = Math.min(segs - 1, (int)g);
         double u = g - i;
         double[] p0 = CTRL[i], p1 = CTRL[i + 1], p2 = CTRL[i + 2], p3 = CTRL[i + 3];
         PX[k] = cr(p0[0], p1[0], p2[0], p3[0], u);
         PZ[k] = cr(p0[1], p1[1], p2[1], p3[1], u);
         PS[k] = k == 0 ? 0 : PS[k - 1] + Math.hypot(PX[k] - PX[k - 1], PZ[k] - PZ[k - 1]);
      }
   }

   private static double cr(double a, double b, double c, double d, double u) {
      return 0.5 * (2 * b + (-a + c) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (-a + 3 * b - 3 * c + d) * u * u * u);
   }

   static double pathLen() {
      return PS[SAMPLES - 1];
   }

   /** {x, z, Richtung x, Richtung z} bei Bogenlänge s. */
   static double[] path(double s) {
      s = Math.max(0, Math.min(PS[SAMPLES - 1] - 1e-6, s));
      int lo = 0, hi = SAMPLES - 1;
      while (hi - lo > 1) {
         int mid = (lo + hi) >>> 1;
         if (PS[mid] <= s) {
            lo = mid;
         } else {
            hi = mid;
         }
      }
      double k = (s - PS[lo]) / Math.max(1e-9, PS[hi] - PS[lo]);
      double dx = PX[hi] - PX[lo], dz = PZ[hi] - PZ[lo];
      double l = Math.max(1e-9, Math.hypot(dx, dz));
      return new double[]{PX[lo] + dx * k, PZ[lo] + dz * k, dx / l, dz / l};
   }

   static double ease(double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      return 1.0 - Math.pow(1.0 - t, 3.0);
   }

   static double smooth(double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      return t * t * (3 - 2 * t);
   }

   /** Bogenlänge des Kopfes zur Zeit t. */
   static double headS(long t) {
      double s = 17.0 + 13.5 * ease(t / 2100.0) + 0.22 * t / 1000.0;
      // nach dem Fehlschuss: schnell davon
      if (missAt >= 0 && t > missAt) {
         s += 5.0 * smooth((t - missAt - 200.0) / 1400.0);
      }
      return Math.min(pathLen() - 0.4, s);
   }

   /** Fehlschuss-Zeit dieses Frames (-1 = keiner): die Boa weicht aus und taucht ab. */
   static long missAt = -1L;
   static int missPart = -1;

   /** Schlängel-Stärke: am Anfang weite S-Kurven, ab dem Zielfernrohr fast eine gerade Linie. */
   static double amp(long t) {
      return 0.95 - 0.72 * smooth((t - 900.0) / 1000.0);
   }

   /** Lage eines Würfels (0 = Kopf) zur Zeit t: {x, y, z, yaw, pitch}. */
   static double[] seg(int i, long t) {
      double ts = t / 1000.0;
      double s = headS(t) - OFF[i];
      double[] p = path(s);
      // wandernde Schlängelwelle quer zum Weg (Kopf ruhiger)
      double a = amp(t);
      double wave = a * Math.sin(1.25 * s - 6.2 * ts) * (i == 0 ? 0.35 : Math.min(1.0, 0.45 + i * 0.12));
      double x = p[0] - p[3] * wave;
      double z = p[1] + p[2] * wave;
      double size = SIZE[i];
      // Auftauchen vom Kopf nach hinten
      double rise = ease((t - 90.0 * i) / 650.0);
      // Seeschlangen-Buckel: in der Linie flacher, damit jedes Teil sichtbar bleibt
      double hump = Math.max(0.0, Math.sin(0.62 * s - 3.4 * ts));
      double hk = 0.62 - 0.3 * smooth((t - 900.0) / 1000.0);
      double y = size * (0.2 + hk * hump * hump);
      if (i == 0) {
         // Kopf hebt sich, wenn das Zielfernrohr kommt
         y = size * 0.3 + 1.1 * smooth((t - 1500.0) / 800.0) + 0.06 * Math.sin(ts * 3.1);
      }
      y = -size * 1.1 + (y + size * 1.1) * rise;
      // Fehlschuss: der ganze Körper zuckt zur Seite, dann taucht die Boa ab
      if (missAt >= 0 && t > missAt) {
         double dodge = smooth((t - missAt) / 200.0) * (1 - smooth((t - missAt - 500.0) / 700.0));
         x += (i == 0 ? 1.7 : 1.1) * dodge * Math.sin(i * 0.5 + 1.0);
         y -= (size * 1.6 + 1.0) * smooth((t - missAt - 350.0 - 40.0 * (CUBES - i)) / 900.0);
      }
      // Richtung aus dem Weg (mit Welle)
      double[] q = path(s + 0.3);
      double wq = a * Math.sin(1.25 * (s + 0.3) - 6.2 * ts) * (i == 0 ? 0.35 : Math.min(1.0, 0.45 + i * 0.12));
      double qx = q[0] - q[3] * wq, qz = q[1] + q[2] * wq;
      double yaw = Math.atan2(qx - x, qz - z);
      if (i == 0) {
         // Kopf schaut über die Schulter zurück zum Schützen – je später der Schuss, desto mehr
         double toCam = Math.atan2(0.0 - x, -1.5 - z);
         double d = Math.atan2(Math.sin(toCam - yaw), Math.cos(toCam - yaw));
         yaw += d * (0.25 * smooth((t - 1300.0) / 900.0) + 0.45 * smooth((t - 4800.0) / 1500.0));
      }
      // Neigung entlang der Buckel
      double slope = size * hk * 2 * hump * Math.cos(0.62 * s - 3.4 * ts) * 0.62 * (hump > 0 ? 1 : 0);
      double pitch = i == 0 ? -0.18 * smooth((t - 1500.0) / 800.0) : -Math.atan(slope) * 0.8;
      return new double[]{x, y, z, yaw, pitch};
   }

   // ---------------------------------------------------------------- Szene

   static Frame frame(In in) {
      long t = in.t;
      missAt = in.missAt;
      missPart = in.missPart;
      Frame fr = new Frame();
      Mesh m = new Mesh();
      Raster r = new Raster();
      r.sw = in.sw;
      r.sh = in.sh;
      r.alpha = in.alpha;
      r.fogRgb = FOG;
      r.fogStart = 16;
      r.fogEnd = 64;
      r.fogMax = 0.86;
      r.fogLayers = 8;
      r.far = 80;
      r.lx = -0.45;
      r.ly = 0.8;
      r.lz = -0.35;

      terrain(m, t);
      boa(m, in, fr);
      fx(m, in);

      // --- Kamera
      camera(r.cam, in, fr);
      fr.ops = r.render(m);
      return fr;
   }

   /**
    * Weit: hinter dem Schwanz, Blick den Fluss hinauf. Zielfernrohr: zielt nacheinander vom nahen Schwanz bis zum
    * fernen Kopf; der Zoom passt sich der Entfernung an, damit jedes Teil gleich groß im Fadenkreuz liegt.
    */
   static void camera(Raster.Cam c, In in, Frame fr) {
      long t = in.t;
      double ts = t / 1000.0;
      double dolly = smooth(t / 3000.0);
      c.x = 0.6 - 0.2 * dolly + 0.06 * Math.sin(ts * 0.7);
      c.y = 3.6 - 0.2 * dolly + 0.04 * Math.sin(ts * 1.1);
      c.z = -1.5 - 0.6 * dolly;
      // Blick in der Totalen: Mitte des Körpers
      double[] mid = seg(7, t);
      double wx = mid[0], wy = 0.6, wz = mid[2] + 2.0;
      // Schussliste: Treffer (Schwanz → Kopf), dann evtl. der Fehlschuss
      List<long[]> shots = new java.util.ArrayList<>();
      for (int j = 7; j >= 0; j--) {
         if (in.hit[j] >= 0) {
            shots.add(new long[]{j, in.hit[j]});
         }
      }
      if (in.missAt >= 0 && in.missPart >= 0) {
         shots.add(new long[]{in.missPart, in.missAt});
      }
      double ax = wx, ay = wy, az = wz;
      long from = in.scopeAt;
      double[] prev = null;
      boolean armed = false;
      for (long[] sh : shots) {
         int j = (int)sh[0];
         long ha = sh[1];
         double[] tp = target(j, Math.min(t, ha));
         if (t < ha) {
            double[] start = prev != null ? prev : new double[]{wx, wy, wz};
            double e = smooth((t - from) / (double)Math.max(1L, (ha - from) * 6 / 10));
            ax = start[0] + (tp[0] - start[0]) * e;
            ay = start[1] + (tp[1] - start[1]) * e;
            az = start[2] + (tp[2] - start[2]) * e;
            armed = ha - t < 200L && t >= in.scopeAt;
            break;
         }
         prev = tp;
         from = ha + 80L;
         ax = tp[0];
         ay = tp[1];
         az = tp[2];
      }
      // Zoom: rein ab scopeAt, nach dem letzten Schuss (bzw. Fehlschuss) wieder raus
      long end = Math.max(in.lastShot, in.missAt);
      double zin = smooth((t - in.scopeAt) / 420.0);
      double zout = smooth((t - end - (in.missAt >= 0 ? 380.0 : 320.0)) / 520.0);
      double scope = t < in.scopeAt ? 0.0 : zin * (1.0 - zout);
      fr.scope = scope;
      fr.armed = armed && scope > 0.5;
      double lx = wx + (ax - wx) * scope, ly = wy + (ay - wy) * scope, lz = wz + (az - wz) * scope;
      // Sichtfeld je nach Entfernung des Ziels (fern = stärker gezoomt)
      double dist = Math.max(4.0, Math.sqrt((ax - c.x) * (ax - c.x) + (ay - c.y) * (ay - c.y) + (az - c.z) * (az - c.z)));
      double zoomFov = Math.toDegrees(2.0 * Math.atan(3.4 / dist));
      c.fov = 66.0 + (Math.max(11.0, Math.min(40.0, zoomFov)) - 66.0) * scope;
      c.yaw = Math.atan2(lx - c.x, lz - c.z);
      c.pitch = Math.atan2(c.y - ly, Math.hypot(lx - c.x, lz - c.z));
      // Rückstoß + Wackeln bei jedem Schuss
      for (long[] sh : shots) {
         long ha = sh[1];
         int j = (int)sh[0];
         if (t >= ha && t < ha + 420L) {
            double k = 1.0 - (t - ha) / 420.0;
            double kick = (j == 0 ? 0.07 : 0.035) * k * k * (c.fov / 30.0);
            c.pitch -= kick;
            c.roll += kick * 0.4 * Math.sin(ha);
            c.yaw += 0.006 * k * Math.sin(t * 1.7);
            boolean miss = ha == in.missAt;
            if (t < ha + 90L && !miss) {
               fr.flash = Math.max(fr.flash, (j == 0 ? 0.65 : 0.25) * (1.0 - (t - ha) / 90.0));
            }
         }
      }
      int hits = 0;
      for (int j = 1; j <= 7; j++) {
         if (in.hit[j] >= 0 && t >= in.hit[j]) {
            hits++;
         }
      }
      fr.hits = hits;
      fr.headshot = in.hit[0] >= 0 && t >= in.hit[0];
   }

   /** Zielpunkt eines Teils: Mitte seiner zwei Würfel bzw. der Kopf. */
   static double[] target(int j, long t) {
      if (j == 0) {
         double[] h = seg(0, t);
         return new double[]{h[0], h[1], h[2]};
      }
      double[] a = seg(2 * j - 1, t), b = seg(2 * j, t);
      return new double[]{(a[0] + b[0]) / 2, (a[1] + b[1]) / 2 + 0.1, (a[2] + b[2]) / 2};
   }

   // ---------------------------------------------------------------- Boa

   static void boa(Mesh m, In in, Frame fr) {
      long t = in.t;
      for (int i = CUBES; i >= 0; i--) {
         int u = i == 0 ? 0 : unitOf(i);
         long ha = in.hit[u];
         if (ha >= 0 && t >= ha) {
            debris(m, i, ha, t);
            continue;
         }
         double[] s = seg(i, t);
         m.push();
         m.translate(s[0], s[1], s[2]);
         m.rotY(s[3]);
         m.rotX(s[4]);
         if (i == 0) {
            head(m, t);
         } else {
            // Teile abwechselnd heller/dunkler, damit man sie zählen kann
            m.color(u % 2 == 0 ? 0xFFFFFFFF : 0xFFC4CAB0);
            body(m, SIZE[i]);
            m.color(0xFFFFFFFF);
         }
         m.pop();
         // Bugwelle: Gischt am Wasserrand
         if (s[1] < SIZE[i] * 0.55 && s[1] > -SIZE[i] * 0.6) {
            Random rr = new Random(i * 977L + t / 140L);
            for (int k = 0; k < 2; k++) {
               double a = rr.nextDouble() * Math.PI * 2;
               double rad = SIZE[i] * (0.55 + rr.nextDouble() * 0.2);
               m.color(Mesh.argb(150, 0xE8F4F0));
               m.sprite(s[0] + Math.cos(a) * rad, 0.08 + rr.nextDouble() * 0.15, s[2] + Math.sin(a) * rad, 0.22 + rr.nextDouble() * 0.15, 0,
                  SPLASH[rr.nextInt(4)], 0, 0, 8, 8);
            }
            m.color(0xFFFFFFFF);
         }
      }
   }

   /** Körperwürfel: Seiten = Schuppen (Rückseite der Kopftextur), oben = Oberseite, unten = Bauch. */
   static void body(Mesh m, double s) {
      double h = s / 2;
      m.face(new double[]{-h, h, h}, new double[]{h, h, h}, new double[]{-h, -h, h}, SKIN, 24, 8, 32, 16, false);
      m.face(new double[]{h, h, -h}, new double[]{-h, h, -h}, new double[]{h, -h, -h}, SKIN, 24, 8, 32, 16, false);
      m.face(new double[]{-h, h, -h}, new double[]{-h, h, h}, new double[]{-h, -h, -h}, SKIN, 24, 8, 32, 16, false);
      m.face(new double[]{h, h, h}, new double[]{h, h, -h}, new double[]{h, -h, h}, SKIN, 24, 8, 32, 16, false);
      m.face(new double[]{-h, h, -h}, new double[]{h, h, -h}, new double[]{-h, h, h}, SKIN, 8, 0, 16, 8, false);
      m.face(new double[]{-h, -h, h}, new double[]{h, -h, h}, new double[]{-h, -h, -h}, SKIN, 16, 0, 24, 8, false);
   }

   /** Teilbox der Kopftextur: Zeilen r0..r1 (von 8) der Seiten, Oberseite nur bei r0 = 0, Unterseite nur bei r1 = 8. */
   static void skinRows(Mesh m, double x0, double y0, double z0, double sx, double sy, double sz, int r0, int r1, int u, int v, boolean top, boolean bottom) {
      double ax = x0, ay = y0, az = z0, bx = x0 + sx, by = y0 + sy, bz = z0 + sz;
      m.face(new double[]{ax, by, bz}, new double[]{bx, by, bz}, new double[]{ax, ay, bz}, SKIN, u + 8, v + 8 + r0, u + 16, v + 8 + r1, false);
      m.face(new double[]{bx, by, az}, new double[]{ax, by, az}, new double[]{bx, ay, az}, SKIN, u + 24, v + 8 + r0, u + 32, v + 8 + r1, false);
      m.face(new double[]{ax, by, az}, new double[]{ax, by, bz}, new double[]{ax, ay, az}, SKIN, u, v + 8 + r0, u + 8, v + 8 + r1, false);
      m.face(new double[]{bx, by, bz}, new double[]{bx, by, az}, new double[]{bx, ay, bz}, SKIN, u + 16, v + 8 + r0, u + 24, v + 8 + r1, false);
      if (top) {
         m.face(new double[]{ax, by, az}, new double[]{bx, by, az}, new double[]{ax, by, bz}, SKIN, u + 8, v, u + 16, v + 8, false);
      }
      if (bottom) {
         m.face(new double[]{ax, ay, bz}, new double[]{bx, ay, bz}, new double[]{ax, ay, az}, SKIN, u + 16, v, u + 24, v + 8, false);
      }
   }

   /** Kopf: Schädel (Zeilen 0–5) + Unterkiefer (Zeilen 5–8) mit Gelenk hinten, Maulinneres, Zunge, Hut-Ebene. */
   static void head(Mesh m, long t) {
      double s = HEAD, h = s / 2;
      double ts = t / 1000.0;
      // Maul: zischt ab und zu, beim Zielfernrohr weit offen
      double jaw = 0.1 + 0.18 * Math.max(0, Math.sin(ts * 2.3)) + 0.32 * smooth((t - 1500.0) / 500.0);
      double cut = s * 5.0 / 8.0;
      // Schädel
      skinRows(m, -h, h - cut, -h, s, cut, s, 0, 5, 0, 0, true, false);
      // Gaumen (dunkelrot)
      m.color(0xFF5C1414);
      m.face(new double[]{-h + 0.02, h - cut - 0.001, h}, new double[]{h - 0.02, h - cut - 0.001, h}, new double[]{-h + 0.02, h - cut - 0.001, -h}, Tex.WHITE, 0, 0, 16, 16, true);
      m.color(0xFFFFFFFF);
      // Hut-Ebene (Brauen, Fangzähne) am Schädel, volle Höhe
      double inf = s / 16.0;
      m.face(new double[]{-h - inf, h + inf, h + inf}, new double[]{h + inf, h + inf, h + inf}, new double[]{-h - inf, -h - inf * 0.2, h + inf}, SKIN, 40, 8, 48, 16, false);
      m.face(new double[]{-h - inf, h + inf, -h - inf}, new double[]{-h - inf, h + inf, h + inf}, new double[]{-h - inf, h - cut, -h - inf}, SKIN, 32, 8, 40, 13, false);
      m.face(new double[]{h + inf, h + inf, h + inf}, new double[]{h + inf, h + inf, -h - inf}, new double[]{h + inf, h - cut, h + inf}, SKIN, 48, 8, 56, 13, false);
      // Unterkiefer: dreht um die Hinterkante nach unten
      m.push();
      m.translate(0, h - cut, -h);
      m.rotX(jaw);
      double jh = s - cut;
      skinRows(m, -h, -jh, 0, s, jh, s, 5, 8, 0, 0, false, true);
      m.color(0xFF7A1C1C);
      m.face(new double[]{-h + 0.03, 0.001, 0.02}, new double[]{h - 0.03, 0.001, 0.02}, new double[]{-h + 0.03, 0.001, s - 0.02}, Tex.WHITE, 0, 0, 16, 16, true);
      m.color(0xFFFFFFFF);
      // Zunge: schnellt ab und zu heraus, gespalten
      double flick = (t % 1100L) / 1100.0;
      double out = flick < 0.28 ? Math.sin(flick / 0.28 * Math.PI) : 0.0;
      if (out > 0.02) {
         double len = 0.9 * out;
         m.color(0xFFB0202A);
         m.push();
         m.translate(0, 0.04, s * 0.55);
         m.rotX(-jaw * 0.5);
         m.cube(-0.05, 0, 0, 0.1, 0.04, s * 0.45 + len * 0.6, Tex.WHITE, Tex.WHITE, 0, 0, 16, 16, 63);
         m.translate(0, 0, s * 0.45 + len * 0.6);
         m.push();
         m.rotY(0.45);
         m.cube(-0.03, 0, 0, 0.06, 0.035, len * 0.45, Tex.WHITE, Tex.WHITE, 0, 0, 16, 16, 63);
         m.pop();
         m.push();
         m.rotY(-0.45);
         m.cube(-0.03, 0, 0, 0.06, 0.035, len * 0.45, Tex.WHITE, Tex.WHITE, 0, 0, 16, 16, 63);
         m.pop();
         m.pop();
         m.color(0xFFFFFFFF);
      }
      m.pop();
   }

   /** Getroffener Würfel zerfällt in 8 Stücke, die ins Wasser fallen. */
   static void debris(Mesh m, int i, long ha, long t) {
      double e = (t - ha) / 1000.0;
      if (e > 2.2) {
         return;
      }
      double[] s = seg(i, ha);
      double size = SIZE[i];
      Random r = new Random(i * 7919L + ha);
      double q = size / 2;
      for (int k = 0; k < 8; k++) {
         double ox = ((k & 1) == 0 ? -0.25 : 0.25) * size, oy = ((k & 2) == 0 ? -0.25 : 0.25) * size, oz = ((k & 4) == 0 ? -0.25 : 0.25) * size;
         double vx = ox * 6 + (r.nextDouble() - 0.5) * 3, vy = 3.5 + r.nextDouble() * 4 + oy * 4, vz = oz * 6 + (r.nextDouble() - 0.5) * 3;
         double x = s[0] + ox + vx * e, z = s[2] + oz + vz * e;
         double y = s[1] + oy + vy * e - 9.0 * e * e;
         if (y < -q) {
            continue;
         }
         // trifft aufs Wasser: Spritzer
         double tw = (vy + Math.sqrt(Math.max(0, vy * vy + 4 * 9.0 * (s[1] + oy)))) / 18.0;
         m.push();
         m.translate(x, Math.max(y, -q * 0.8), z);
         m.rotY(s[3] + r.nextDouble() * 6 + e * (r.nextDouble() * 8 - 4));
         m.rotX(e * (r.nextDouble() * 9 - 4.5));
         m.color(unitOf(Math.max(1, i)) % 2 == 0 || i == 0 ? 0xFFFFFFFF : 0xFFC4CAB0);
         if (i == 0) {
            // Kopfstücke zeigen das Gesicht
            m.cube(-q / 2, -q / 2, -q / 2, q, q, q, SKIN, SKIN, (k & 1) == 0 ? 8 : 12, (k & 2) == 0 ? 12 : 8, (k & 1) == 0 ? 12 : 16, (k & 2) == 0 ? 16 : 12, 15);
         } else {
            m.cube(-q / 2, -q / 2, -q / 2, q, q, q, SKIN, SKIN, 24, 8, 32, 16, 15);
         }
         m.pop();
         m.color(0xFFFFFFFF);
         if (e > tw && e < tw + 0.35) {
            double k2 = (e - tw) / 0.35;
            m.color(Mesh.argb((int)(220 * (1 - k2)), 0xDDEFF0));
            m.sprite(s[0] + ox + vx * tw, 0.2 + 0.6 * k2, s[2] + oz + vz * tw, 0.5 + 0.6 * k2, 0, SPLASH[(int)(k2 * 3.99)], 0, 0, 8, 8);
            m.color(0xFFFFFFFF);
         }
      }
      // Explosion + Blut/Schuppen-Fetzen
      if (e < 0.12) {
         m.color(Mesh.argb((int)(255 * (1 - e / 0.12)), 0xFFF6D8));
         m.sprite(s[0], s[1], s[2], size * (i == 0 ? 3.0 : 2.0), 0, GLOW, 0, 0, 8, 8).bias = -2F;
      }
      // Explosionswolke aus mehreren Minecraft-Explosionspartikeln
      Random er = new Random(i * 131L + ha);
      for (int k = 0; k < (i == 0 ? 7 : 4); k++) {
         double d0 = k * 0.05;
         double ee = e - d0;
         if (ee < 0 || ee >= 0.64) {
            continue;
         }
         int f = Math.min(15, (int)(ee / 0.04));
         m.color(Mesh.argb(200, 0xCFC6B8));
         m.sprite(s[0] + (er.nextDouble() - 0.5) * size, s[1] + (er.nextDouble() - 0.3) * size, s[2] + (er.nextDouble() - 0.5) * size,
            size * (0.45 + er.nextDouble() * 0.35), 0, BOOM[f], 0, 0, 32, 32).bias = -1.5F;
      }
      m.color(0xFFFFFFFF);
      if (e < 0.9) {
         for (int k = 0; k < (i == 0 ? 22 : 12); k++) {
            double vx = (r.nextDouble() - 0.5) * 7, vy = 2 + r.nextDouble() * 5, vz = (r.nextDouble() - 0.5) * 7;
            double y = s[1] + vy * e - 9.0 * e * e;
            if (y < 0) {
               continue;
            }
            int col = k % 3 == 0 ? 0x9E1A14 : (k % 3 == 1 ? 0x5E8A26 : 0xB9C06A);
            m.color(Mesh.argb((int)(255 * (1 - e / 0.9)), col));
            m.sprite(s[0] + vx * e, y, s[2] + vz * e, 0.09 + r.nextDouble() * 0.08, 0, Tex.WHITE, 0, 0, 16, 16);
         }
         m.color(0xFFFFFFFF);
      }
   }

   // ---------------------------------------------------------------- Effekte (Gischt beim Auftauchen, Glühwürmchen, Nebel)

   static void fx(Mesh m, In in) {
      long t = in.t;
      double ts = t / 1000.0;
      // Auftauchen: Gischt-Fontänen an den Würfeln
      for (int i = 0; i <= CUBES; i += 2) {
         long at = 90L * i + 120L;
         double e = (t - at) / 600.0;
         if (e < 0 || e > 1) {
            continue;
         }
         double[] s = seg(i, at + 300L);
         Random r = new Random(i * 31L + 5);
         for (int k = 0; k < 7; k++) {
            double a = r.nextDouble() * Math.PI * 2, sp = 1.2 + r.nextDouble() * 1.8, vy = 2.5 + r.nextDouble() * 3.5;
            double y = vy * e * 0.9 - 6.0 * e * e * 0.81;
            if (y < 0) {
               continue;
            }
            m.color(Mesh.argb((int)(230 * (1 - e)), 0xE6F2EE));
            m.sprite(s[0] + Math.cos(a) * sp * e, y, s[2] + Math.sin(a) * sp * e, 0.35 + 0.3 * e, 0, SPLASH[(int)(e * 3.99)], 0, 0, 8, 8);
         }
      }
      // Fehlschuss: die Kugel schlägt neben dem Ziel ins Wasser – Fontäne
      if (missAt >= 0 && t >= missAt && t < missAt + 900L) {
         double e = (t - missAt) / 900.0;
         double[] tp = target(Math.max(0, missPart), missAt);
         Random rm = new Random(99);
         for (int k = 0; k < 14; k++) {
            double a = rm.nextDouble() * Math.PI * 2, sp = 0.4 + rm.nextDouble() * 1.2, vy = 3.0 + rm.nextDouble() * 4.5;
            double y = vy * e * 0.9 - 7.0 * e * e;
            if (y < 0) {
               continue;
            }
            m.color(Mesh.argb((int)(235 * (1 - e)), 0xE6F2EE));
            m.sprite(tp[0] - 0.4 + Math.cos(a) * sp * e, y, tp[2] + 0.8 + Math.sin(a) * sp * e, 0.35 + 0.5 * e, 0, SPLASH[(int)(e * 3.99)], 0, 0, 8, 8);
         }
         m.color(0xFFFFFFFF);
      }
      // Glühwürmchen über dem Wasser und am Ufer
      Random r = new Random(4242);
      for (int k = 0; k < 46; k++) {
         double x = (r.nextDouble() - 0.5) * 22, z = 3 + r.nextDouble() * 36, y = 0.6 + r.nextDouble() * 3.5;
         double ph = r.nextDouble() * 6.28;
         double blink = 0.5 + 0.5 * Math.sin(ts * (1.5 + r.nextDouble() * 2) + ph);
         m.color(Mesh.argb((int)(90 + 165 * blink), 0xF6FF9A));
         m.sprite(x + 0.4 * Math.sin(ts * 0.8 + ph), y + 0.3 * Math.sin(ts * 1.3 + ph * 2), z + 0.4 * Math.cos(ts * 0.7 + ph), 0.12 + 0.06 * blink, 0, FIREFLY, 0, 0, 8, 8);
      }
      // Nebelschwaden knapp über dem Wasser
      for (int k = 0; k < 26; k++) {
         double x = (r.nextDouble() - 0.5) * 16 + ts * 0.35 * (k % 2 == 0 ? 1 : -1), z = 6 + r.nextDouble() * 40, y = 0.25 + r.nextDouble() * 0.5;
         m.color(Mesh.argb(34, 0xE8EEDC));
         m.sprite(x, y, z, 2.6 + r.nextDouble() * 2.4, r.nextDouble() * 6.28, SMOKE, 0, 0, 16, 16);
      }
      // fallende Blätter
      for (int k = 0; k < 14; k++) {
         double x = (r.nextDouble() - 0.5) * 14, z = 3 + r.nextDouble() * 18;
         double fall = (ts * (0.35 + r.nextDouble() * 0.3) + r.nextDouble() * 6) % 6.0;
         double y = 6.0 - fall;
         m.color(Mesh.argb(230, Mesh.mulRgb(MANGROVE, 0.85)));
         m.sprite(x + 0.6 * Math.sin(fall * 2 + k), y, z, 0.16, fall * 3 + k, Tex.block("mangrove_leaves"), 4, 4, 9, 9);
      }
      m.color(0xFFFFFFFF);
   }

   // ---------------------------------------------------------------- Landschaft

   private static int hash(int x, int z) {
      int h = x * 374761393 + z * 668265263;
      h = (h ^ (h >>> 13)) * 1274126177;
      return h ^ (h >>> 16);
   }

   private static double rnd(int x, int z) {
      return (hash(x, z) & 0xFFFF) / 65535.0;
   }

   /** Bodenhöhe (Oberkante) am Ufer; Fluss: |x| < 5. */
   static double ground(int x, int z) {
      int d = x < 0 ? -5 - x : x - 4; // 1 = direkt am Fluss
      double n = rnd(x >> 1, z >> 1) * 0.6 + rnd(x, z) * 0.4;
      int h = d <= 1 ? 1 : (d <= 3 ? (n > 0.55 ? 2 : 1) : (n > 0.4 ? 2 : 1) + (d > 5 && n > 0.7 ? 1 : 0));
      return h - 0.85;
   }

   static void terrain(Mesh m, long t) {
      int frame = (int)(t / 100L % 32L);
      // --- Wasser: nah 1er-Kacheln, weiter weg größer
      for (double z = 0.0; z < 72; ) {
         double b = z < 16 ? 1 : (z < 32 ? 2 : 4);
         for (double x = -5; x < 5; x += b) {
            m.color(Mesh.argb(214, WATER_TINT));
            m.flat(x, 0, z, b, b, WATER, 0, frame * 16, 16, frame * 16 + 16, false);
            if (z < 22) {
               // Strömung zur Kamera
               m.color(Mesh.argb(34, 0xC8DDD0));
               m.flat(x, 0.002, z, b, b, FLOW, 0, ((frame * 2 + (int)z) % 64) * 16, 16, ((frame * 2 + (int)z) % 64) * 16 + 16, false).bias = -0.02F;
            }
         }
         z += b;
      }
      m.color(0xFFFFFFFF);
      // Flussbett (nah, durchs Wasser sichtbar)
      for (int z = 1; z < 22; z += 2) {
         for (int x = -5; x < 5; x += 2) {
            m.color(0xFF6A5A48);
            m.flat(x, -1.4, z, 2, 2, MUD, 0, 0, 16, 16, false);
         }
      }
      // Seegras am Grund
      for (int k = 0; k < 14; k++) {
         int x = (hash(k, 77) & 0xFF) % 10 - 5;
         double z = 2 + (hash(k, 91) & 0xFFFF) % 20;
         m.color(0xFF2F7A2A);
         m.cross(x + 0.5, -1.4, z, 0.9, 1.3 + rnd(k, 3) * 0.6, SEAGRASS, rnd(k, 5) * 3);
      }
      // --- Ufer: Blocksäulen, LOD nach Entfernung
      for (int side = -1; side <= 1; side += 2) {
         for (int z = -2; z < 72; ) {
            int b = z < 22 ? 1 : (z < 40 ? 2 : 4);
            for (int k = 0; k < 9; k += b) {
               int x = side < 0 ? -6 - k : 5 + k;
               if (side < 0 && b > 1) {
                  x -= b - 1;
               }
               double top = ground(x, z);
               boolean edge = k == 0;
               Tex tt;
               int tint;
               double n = rnd(x * 3, z * 5);
               if (edge && top < 0.5) {
                  tt = n > 0.5 ? MUD : MROOTS;
                  tint = 0xFFFFFFFF;
               } else if (n > 0.72) {
                  tt = MOSS;
                  tint = 0xFFFFFFFF;
               } else {
                  tt = GRASS_TOP;
                  tint = 0xFF000000 | SWAMP_GRASS;
               }
               m.color(tint);
               m.flat(x, top, z, b, b, tt, 0, 0, 16, 16, false);
               m.color(0xFFFFFFFF);
               // Seite zum Fluss (bis zum Grund)
               if (edge) {
                  double fx = side < 0 ? x + b : x;
                  for (double y = top; y > -1.4; y -= 1.0) {
                     double y0 = Math.max(-1.4, y - 1.0);
                     Tex st = y > top - 0.5 ? MROOTS : MUD;
                     if (side < 0) {
                        m.face(new double[]{fx, y, z + b}, new double[]{fx, y, z}, new double[]{fx, y0, z + b}, st, 0, 0, 16, (float)(16 * (y - y0)), false);
                     } else {
                        m.face(new double[]{fx, y, z}, new double[]{fx, y, z + b}, new double[]{fx, y0, z}, st, 0, 0, 16, (float)(16 * (y - y0)), false);
                     }
                  }
               }
               // Stufe zur Kamera (-Z), wenn der Nachbar davor niedriger ist
               double front = ground(x, z - b);
               if (front < top - 0.1) {
                  m.face(new double[]{x, top, z}, new double[]{x + b, top, z}, new double[]{x, front, z}, k == 0 ? MROOTS : DIRT, 0, 0, 16, (float)Math.min(16, 16 * (top - front)), false);
               }
               // Stufe zum Fluss hin (innere Kante)
               if (!edge) {
                  int nx = side < 0 ? x + b : x - 1;
                  double inner = ground(nx, z);
                  if (inner < top - 0.1) {
                     double fx = side < 0 ? x + b : x;
                     if (side < 0) {
                        m.face(new double[]{fx, top, z + b}, new double[]{fx, top, z}, new double[]{fx, inner, z + b}, DIRT, 0, 0, 16, 16, false);
                     } else {
                        m.face(new double[]{fx, top, z}, new double[]{fx, top, z + b}, new double[]{fx, inner, z}, DIRT, 0, 0, 16, 16, false);
                     }
                  }
               }
               // Bewuchs
               double p = rnd(x * 7 + 1, z * 3 + 2);
               if (b == 1 && p < 0.42) {
                  Tex pl = p < 0.2 ? SGRASS : (p < 0.3 ? FERN : (p < 0.36 ? LFERN_B : (p < 0.39 ? ORCHID : SGRASS)));
                  m.color(pl == ORCHID ? 0xFFFFFFFF : 0xFF000000 | Mesh.mulRgb(SWAMP_GRASS, 1.05 + p));
                  m.cross(x + 0.5, top, z + 0.5, 1, pl == LFERN_B ? 1.0 : 0.9, pl, p * 9);
                  if (pl == LFERN_B) {
                     m.cross(x + 0.5, top + 1, z + 0.5, 1, 1, LFERN_T, p * 9);
                  }
                  m.color(0xFFFFFFFF);
               }
               // Schilf am Wasser
               if (edge && p > 0.84 && b <= 2) {
                  m.color(0xFF000000 | Mesh.mulRgb(CANE_TINT, 0.8));
                  int hgt = 1 + (int)((p - 0.84) * 12);
                  for (int c = 0; c < hgt; c++) {
                     m.cross(x + 0.5, top + c, z + 0.5, 1, 1, CANE, p * 5);
                  }
                  m.color(0xFFFFFFFF);
               }
            }
            z += b;
         }
      }
      // --- Seerosen
      for (int k = 0; k < 34; k++) {
         double x = (rnd(k, 11) < 0.5 ? -1 : 1) * (2.2 + rnd(k, 13) * 2.6);
         double z = 3 + rnd(k, 17) * 42;
         double a = rnd(k, 19) * 6.28;
         m.color(0xFF000000 | LILY_TINT);
         m.push();
         m.translate(x, 0.015 + 0.01 * Math.sin(t / 700.0 + k), z);
         m.rotY(a + 0.05 * Math.sin(t / 900.0 + k));
         m.flat(-0.5, 0, -0.5, 1, 1, LILY, 0, 0, 16, 16, true).bias = -0.25F;
         m.pop();
      }
      m.color(0xFFFFFFFF);
      // --- Mangroven auf beiden Ufern
      for (int k = 0; k < 16; k++) {
         int side = k % 2 == 0 ? -1 : 1;
         double z = 7 + k * 3.6 + rnd(k, 23) * 2.5;
         int x = side < 0 ? -7 - (int)(rnd(k, 29) * 3.5) : 6 + (int)(rnd(k, 29) * 3.5);
         mangrove(m, x, ground(x, (int)z), z, k, t);
      }
      // Hohe Bäume weit hinten (Silhouetten im Dunst)
      for (int k = 0; k < 10; k++) {
         double x = (k - 4.5) * 3.4 + rnd(k, 41) * 1.5;
         double z = 62 + rnd(k, 43) * 8;
         leafBlob(m, x - 2, 3 + rnd(k, 47) * 4, z, 5, 4, 4, JLEAF, 0xFF000000 | Mesh.mulRgb(MANGROVE, 0.7));
         m.color(0xFFFFFFFF);
         m.cube(x, -1, z + 1, 1, 4 + rnd(k, 47) * 4, 1, MLOG, MLOG_TOP, 0, 0, 16, 16, 1 | 4 | 8);
      }
      // --- Blätterdach über der Kamera (rahmt das Bild oben) + hängende Lianen
      for (int side = -1; side <= 1; side += 2) {
         for (int k = 0; k < 3; k++) {
            double x0 = side < 0 ? -10 + k : 4 - k * 0.5;
            leafBlob(m, x0, 6.2 + k * 0.4, 1 + k * 3.5, 6, 1.6, 3.5, MLEAF, 0xFF000000 | Mesh.mulRgb(MANGROVE, 0.82));
         }
      }
      m.color(0xFF000000 | Mesh.mulRgb(SWAMP_GRASS, 1.15));
      for (int k = 0; k < 22; k++) {
         double x = (rnd(k, 51) < 0.5 ? -1 : 1) * (3.6 + rnd(k, 53) * 5);
         double z = 1.5 + rnd(k, 57) * 10;
         int len = 2 + (int)(rnd(k, 59) * 3);
         double sway = 0.06 * Math.sin(t / 800.0 + k);
         for (int c = 0; c < len; c++) {
            double y = 6.2 - c;
            m.face(new double[]{x - 0.5, y, z + sway * c}, new double[]{x + 0.5, y, z + sway * c}, new double[]{x - 0.5, y - 1, z + sway * (c + 1)}, VINE, 0, 0, 16, 16, true);
         }
      }
      m.color(0xFFFFFFFF);
   }

   /** Mangrove: Stelzwurzeln, Stamm, zwei Laubschichten, hängende Wurzeln. */
   static void mangrove(Mesh m, int x, double top, double z, int k, long t) {
      double cx = x + 0.5, cz = z + 0.5;
      double lift = 1.4;
      // Stelzwurzeln: vier schräge Balken zum Boden
      for (int a = 0; a < 4; a++) {
         double ang = a * Math.PI / 2 + 0.6 + rnd(k, a) * 0.5;
         m.push();
         m.translate(cx + Math.cos(ang) * 0.95, top, cz + Math.sin(ang) * 0.95);
         m.rotY(-ang + Math.PI / 2);
         m.rotZ(0);
         m.rotX(-0.55);
         m.cube(-0.15, 0, -0.15, 0.3, lift + 0.5, 0.3, MLOG, MLOG_TOP, 0, 0, 16, 16, 15);
         m.pop();
      }
      double h = 4 + rnd(k, 61) * 3;
      m.cube(x, top + lift - 0.2, z, 1, h, 1, MLOG, MLOG_TOP, 0, 0, 16, 16, 15);
      double ct = top + lift + h - 1.2;
      int tint = 0xFF000000 | Mesh.mulRgb(MANGROVE, 0.9 + rnd(k, 67) * 0.15);
      leafBlob(m, x - 2, ct, z - 2, 5, 1.2, 5, MLEAF, tint);
      leafBlob(m, x - 1, ct + 1.2, z - 1, 3, 1.4, 3, MLEAF, tint);
      m.color(0xFFFFFFFF);
      // hängende Wurzeln/Moos unter dem Laub
      for (int c = 0; c < 3; c++) {
         double hx = x - 1.5 + rnd(k, 70 + c) * 4, hz = z - 1.5 + rnd(k, 80 + c) * 4;
         m.cross(hx, ct - 1, hz, 0.8, 1, HROOTS, c);
      }
   }

   /** Laubquader aus 1×1-Flächen (Blatt-Textur mit Löchern wie in Minecraft). */
   static void leafBlob(Mesh m, double x0, double y0, double z0, double w, double h, double d, Tex tex, int tint) {
      m.color(tint);
      int nw = Math.max(1, (int)Math.round(w)), nh = Math.max(1, (int)Math.round(h)), nd = Math.max(1, (int)Math.round(d));
      double sw = w / nw, sh = h / nh, sd = d / nd;
      for (int i = 0; i < nw; i++) {
         for (int j = 0; j < nd; j++) {
            double x = x0 + i * sw, z = z0 + j * sd;
            m.face(new double[]{x, y0 + h, z}, new double[]{x + sw, y0 + h, z}, new double[]{x, y0 + h, z + sd}, tex, 0, 0, 16, 16, false);
            m.face(new double[]{x, y0, z + sd}, new double[]{x + sw, y0, z + sd}, new double[]{x, y0, z}, tex, 0, 0, 16, 16, false);
         }
      }
      for (int i = 0; i < nw; i++) {
         for (int j = 0; j < nh; j++) {
            double x = x0 + i * sw, y = y0 + h - j * sh;
            m.face(new double[]{x + sw, y, z0}, new double[]{x, y, z0}, new double[]{x + sw, y - sh, z0}, tex, 0, 0, 16, 16, false);
            m.face(new double[]{x, y, z0 + d}, new double[]{x + sw, y, z0 + d}, new double[]{x, y - sh, z0 + d}, tex, 0, 0, 16, 16, false);
         }
      }
      for (int i = 0; i < nd; i++) {
         for (int j = 0; j < nh; j++) {
            double z = z0 + i * sd, y = y0 + h - j * sh;
            m.face(new double[]{x0, y, z}, new double[]{x0, y, z + sd}, new double[]{x0, y - sh, z}, tex, 0, 0, 16, 16, false);
            m.face(new double[]{x0 + w, y, z + sd}, new double[]{x0 + w, y, z}, new double[]{x0 + w, y - sh, z + sd}, tex, 0, 0, 16, 16, false);
         }
      }
   }
}
