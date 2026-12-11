package net.skynet.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Die Join-Insel (wie im Bild: Herbstbaum, Truhe, Spieler mit lila Spitzhacke, Zombie, Fluss mit Wasserfall, Weizen)
 * als echte 3D-Szene aus Minecraft-Texturen. Reine Rechnung ohne Minecraft-Klassen: liefert projizierte, sortierte Flächen,
 * die {@link JoinIsland3D} im Spiel zeichnet (und ein Offline-Test als Bild).
 */
public final class IslandScene {
   /** Fertige Fläche: Textur-Schlüssel, Texturgröße, UV-Bereich, Bildschirm-Ecken a (oben links), b (oben rechts), c (unten links). */
   public record Quad(String tex, int tw, int th, float u, float v, float uw, float vh, float[] a, float[] b, float[] c, int argb, double depth) {
   }

   /** Ergebnis: Flächen + Ankerpunkte (Bildschirm) für 2D-Effekte. */
   public static final class Out {
      public final List<Quad> quads = new ArrayList<>(1400);
      public float[] zombieHead = {0, 0};
      public float[] zombieBody = {0, 0};
      public float[] playerHead = {0, 0};
      public float[] fallBottom = {0, 0};
   }

   /** Zustand für einen Frame. */
   public static final class State {
      /** ms seit Start */
      public long t;
      /** ms seit „fertig geladen“ (-1 = lädt noch) */
      public long e = -1L;
      /** Drehung der Insel (rad) */
      public double theta = -0.78;
      public float cx;
      public float cy;
      /** Pixel je Block */
      public float size = 40.0F;
      public int alpha = 255;
      /** Zeit für Wasser/Partikel (ms) */
      public long now;
      /** Schlag-Takt (ms) */
      public long hit = 1100L;
      public long tDeath = 260L;
      public long tPoof = 800L;
   }

   // ---------------------------------------------------------------- Blöcke
   static final int AIR = 0;
   static final int GRASS = 1;
   static final int DIRT = 2;
   static final int STONE = 3;
   static final int LOG = 4;
   static final int LEAF = 5;
   static final int WATER = 6;
   static final int FARM = 7;
   static final int ORE = 10;
   static final String[] ORES = {"block/coal_ore", "block/iron_ore", "block/gold_ore", "block/diamond_ore"};
   static final int N = 13;
   static final int OFF = 6;
   static final int YMIN = -9;
   static final int YN = 18;
   static int[][][] grid;
   /** Pflanzen: x, y, z, Art (0 Mohn, 1 Löwenzahn, 2 Tulpe, 3 Allium, 4 Gras, 5 Weizen) */
   static final List<int[]> PLANTS = new ArrayList<>();
   static final String[] PLANT_TEX = {"block/poppy", "block/dandelion", "block/pink_tulip", "block/allium", "block/short_grass", "block/wheat_stage7"};

   static final int GRASS_TINT = 0x8DBF55;
   static final int WATER_TINT = 0x3F76E4;
   /** Herbstlaub: Grundfarbe + Blattmuster, oben heller. */
   static final int LEAF_BASE = 0xE0761E;
   static final int LEAF_TOP_BASE = 0xF5A332;
   static final int LEAF_OVER = 0xFFB347;
   static final int LEAF_TOP_OVER = 0xFFE07A;

   /** Figuren etwas größer als Blöcke, wie im Bild */
   static final double FIG = 1.45;

   private IslandScene() {
   }

   static int get(int x, int y, int z) {
      int gx = x + OFF;
      int gz = z + OFF;
      int gy = y - YMIN;
      if (gx < 0 || gz < 0 || gx >= N || gz >= N || gy < 0 || gy >= YN) {
         return AIR;
      }
      return grid[gx][gy][gz];
   }

   static void set(int x, int y, int z, int v) {
      int gx = x + OFF;
      int gz = z + OFF;
      int gy = y - YMIN;
      if (gx >= 0 && gz >= 0 && gx < N && gz < N && gy >= 0 && gy < YN) {
         grid[gx][gy][gz] = v;
      }
   }

   static boolean opaque(int v) {
      return v != AIR && v != LEAF && v != WATER;
   }

   /** Oberfläche: Höhe der Grasdecke je Spalte (Integer.MIN = keine Insel). */
   static int top(int x, int z) {
      if (Math.abs(x) > 4 || Math.abs(z) > 4) {
         return Integer.MIN_VALUE;
      }
      if (Math.abs(x) == 4 && Math.abs(z) == 4) {
         return Integer.MIN_VALUE;
      }
      if (x == -4 && z == -3 || x == 3 && z == -4 || x == 4 && z == 3) {
         return Integer.MIN_VALUE;
      }
      // vorne links eine Stufe tiefer (Blumenwiese)
      return x <= -2 && z >= 2 ? -1 : 0;
   }

   static synchronized void build() {
      if (grid != null) {
         return;
      }
      int[][][] gr = new int[N][YN][N];
      grid = gr;
      Random r = new Random(2024L);
      for (int x = -OFF; x <= OFF; x++) {
         for (int z = -OFF; z <= OFF; z++) {
            int ty = top(x, z);
            if (ty == Integer.MIN_VALUE) {
               continue;
            }
            set(x, ty, z, GRASS);
            double edge = Math.max(Math.abs(x + 0.5), Math.abs(z + 0.5));
            int depth = 2 + (int)Math.round((5.0 - edge) * 1.25 + r.nextFloat() * 0.9);
            for (int y = ty - 1; y >= ty - depth && y > YMIN; y--) {
               int v = y >= ty - 2 ? DIRT : STONE;
               if (v == STONE && r.nextFloat() < 0.13F) {
                  v = ORE + r.nextInt(ORES.length);
               }
               set(x, y, z, v);
            }
         }
      }
      // Fluss von der Quelle hinter dem Spieler bis zur rechten Kante, dann Wasserfall
      for (int x = -1; x <= 4; x++) {
         if (get(x, 0, 2) == GRASS) {
            set(x, 0, 2, WATER);
         }
      }
      for (int y = 0; y >= -8; y--) {
         set(5, y, 2, WATER);
      }
      // Weizenfeld hinten rechts
      for (int x = 1; x <= 3; x++) {
         for (int z = -3; z <= -1; z++) {
            if (get(x, 0, z) == GRASS) {
               set(x, 0, z, FARM);
               PLANTS.add(new int[]{x, 1, z, 5});
            }
         }
      }
      // Herbstbaum hinten links
      int tx = -2;
      int tz = -2;
      for (int y = 1; y <= 5; y++) {
         set(tx, y, tz, LOG);
      }
      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            for (int y = 5; y <= 6; y++) {
               boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
               if (corner && y == 6) {
                  continue;
               }
               if (get(tx + dx, y, tz + dz) == AIR) {
                  set(tx + dx, y, tz + dz, LEAF);
               }
            }
         }
      }
      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            set(tx + dx, 7, tz + dz, LEAF);
            if (dx == 0 || dz == 0) {
               set(tx + dx, 8, tz + dz, LEAF);
            }
         }
      }
      // Blumen und Gras
      int[][] flowers = {{-4, 2, 0}, {-3, 3, 1}, {-2, 4, 2}, {-4, 1, 3}, {-3, 2, 4}, {0, 3, 1}, {2, 2, 4}, {-1, -4, 0}, {3, 3, 4},
         {1, 4, 4}, {-4, -1, 4}, {0, 2, 3}};
      for (int[] f : flowers) {
         int ty = top(f[0], f[1]);
         if (ty != Integer.MIN_VALUE && get(f[0], ty, f[1]) == GRASS && get(f[0], ty + 1, f[1]) == AIR) {
            PLANTS.add(new int[]{f[0], ty + 1, f[1], f[2]});
         }
      }
   }

   // ---------------------------------------------------------------- Kamera / Mathe
   private static double ct;
   private static double st;
   private static double cp;
   private static double sp;
   private static float CX;
   private static float CY;
   private static float S;
   private static int ALPHA;
   private static Out OUT;

   /** Welt → {sx, sy, tiefe} */
   static float[] proj(double x, double y, double z) {
      double x1 = x * ct + z * st;
      double z1 = -x * st + z * ct;
      double y2 = y * cp - z1 * sp;
      double z2 = y * sp + z1 * cp;
      double per = 40.0 / (40.0 - z2);
      return new float[]{(float)(CX + x1 * S * per), (float)(CY - y2 * S * per), (float)z2};
   }

   /** Helligkeit aus der Normalen in Kamera-Raum. */
   static float light(double nx, double ny, double nz) {
      double x1 = nx * ct + nz * st;
      double z1 = -nx * st + nz * ct;
      double y2 = ny * cp - z1 * sp;
      double z2 = ny * sp + z1 * cp;
      double l = -0.35 * x1 + 0.8 * y2 + 0.48 * z2;
      return (float)Math.max(0.5, Math.min(1.0, 0.62 + 0.42 * l));
   }

   static int shade(int rgb, float k, int a) {
      int r = Math.min(255, (int)(((rgb >> 16) & 255) * k));
      int g = Math.min(255, (int)(((rgb >> 8) & 255) * k));
      int b = Math.min(255, (int)((rgb & 255) * k));
      return (a << 24) | (r << 16) | (g << 8) | b;
   }

   /**
    * Fläche in Weltkoordinaten: p00 = Textur oben links, U = Textur nach rechts, V = Textur nach unten (von außen gesehen).
    * twoSided = auch von hinten sichtbar (Pflanzen, Spitzhacke). bias verschiebt die Sortiertiefe (Overlay über Grundfläche).
    */
   static void quad(String tex, int tw, int th, float u, float v, float uw, float vh, double[] p, double[] U, double[] V, int rgb, int a,
      boolean twoSided, double bias, boolean lit) {
      float[] p00 = proj(p[0], p[1], p[2]);
      float[] p10 = proj(p[0] + U[0], p[1] + U[1], p[2] + U[2]);
      float[] p01 = proj(p[0] + V[0], p[1] + V[1], p[2] + V[2]);
      double ax = p10[0] - p00[0];
      double ay = p10[1] - p00[1];
      double bx = p01[0] - p00[0];
      double by = p01[1] - p00[1];
      double cross = ax * by - ay * bx;
      if (!twoSided && cross <= 0.0) {
         return;
      }
      if (Math.abs(cross) < 0.05) {
         return;
      }
      float k = 1.0F;
      if (lit) {
         // Normale nach außen = V × U
         double nx = V[1] * U[2] - V[2] * U[1];
         double ny = V[2] * U[0] - V[0] * U[2];
         double nz = V[0] * U[1] - V[1] * U[0];
         double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
         if (len > 0) {
            if (twoSided && cross < 0) {
               nx = -nx;
               ny = -ny;
               nz = -nz;
            }
            k = light(nx / len, ny / len, nz / len);
         }
      }
      float[] mid = proj(p[0] + (U[0] + V[0]) * 0.5, p[1] + (U[1] + V[1]) * 0.5, p[2] + (U[2] + V[2]) * 0.5);
      OUT.quads.add(new Quad(tex, tw, th, u, v, uw, vh, p00, p10, p01, shade(rgb, k, a), mid[2] + bias));
   }

   /** Achsparallele Box (Welt), alle 6 Seiten mit eigener Textur/UV. faces: Index 0 vorne(+Z) 1 hinten 2 rechts(-X) 3 links(+X) 4 oben 5 unten. */
   interface FaceTex {
      /** {tex, tw, th, u, v, uw, vh, rgb} oder null = nicht zeichnen */
      Object[] get(int face);
   }

   // ---------------------------------------------------------------- Figuren (Box-Modelle wie Minecraft)
   /** 3x3-Matrix (Zeilen) */
   static double[] rotX(double a) {
      double c = Math.cos(a);
      double s = Math.sin(a);
      return new double[]{1, 0, 0, 0, c, -s, 0, s, c};
   }

   static double[] rotY(double a) {
      double c = Math.cos(a);
      double s = Math.sin(a);
      return new double[]{c, 0, s, 0, 1, 0, -s, 0, c};
   }

   static double[] rotZ(double a) {
      double c = Math.cos(a);
      double s = Math.sin(a);
      return new double[]{c, -s, 0, s, c, 0, 0, 0, 1};
   }

   static double[] mul(double[] a, double[] b) {
      double[] r = new double[9];
      for (int i = 0; i < 3; i++) {
         for (int j = 0; j < 3; j++) {
            r[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j];
         }
      }
      return r;
   }

   static double[] ap(double[] m, double[] v) {
      return new double[]{m[0] * v[0] + m[1] * v[1] + m[2] * v[2], m[3] * v[0] + m[4] * v[1] + m[5] * v[2], m[6] * v[0] + m[7] * v[1] + m[8] * v[2]};
   }

   /** Figur: Weltposition der Füße, Ausrichtung (Blickrichtung als Drehung um Y; 0 = schaut nach +Z), Kipp-Matrix (Tod). */
   static final class Fig {
      double[] pos;
      double[] orient;
      String tex;
      int tint = 0xFFFFFF;
      int a = 255;
      /** Größe (1 = Minecraft-Maßstab) */
      double sc = 1.0;
   }

   /** Teil einer Figur: Box in Pixeln (Figur schaut nach +Z, Y nach oben, Füße bei 0), UV-Start, Drehpunkt, Drehung. */
   static void part(Fig f, double x0, double y0, double z0, int w, int h, int d, int u, int v, double[] pivot, double[] rot, double inflate) {
      double ix0 = x0 - inflate;
      double iy0 = y0 - inflate;
      double iz0 = z0 - inflate;
      double ix1 = x0 + w + inflate;
      double iy1 = y0 + h + inflate;
      double iz1 = z0 + d + inflate;
      // lokale Ecken → Welt
      double[][] P = new double[8][];
      int idx = 0;
      for (int xi = 0; xi < 2; xi++) {
         for (int yi = 0; yi < 2; yi++) {
            for (int zi = 0; zi < 2; zi++) {
               double[] lp = {xi == 0 ? ix0 : ix1, yi == 0 ? iy0 : iy1, zi == 0 ? iz0 : iz1};
               P[idx++] = toWorld(f, lp, pivot, rot);
            }
         }
      }
      // Ecke (xi,yi,zi) → Index xi*4+yi*2+zi
      boolean over = inflate > 0;
      // vorne (+Z): oben links = (x0, y1, z1)
      face(f, P[0 * 4 + 1 * 2 + 1], P[1 * 4 + 1 * 2 + 1], P[0 * 4 + 0 * 2 + 1], u + d, v + d, w, h, over);
      // hinten (-Z): oben links = (x1, y1, z0)
      face(f, P[1 * 4 + 1 * 2 + 0], P[0 * 4 + 1 * 2 + 0], P[1 * 4 + 0 * 2 + 0], u + 2 * d + w, v + d, w, h, over);
      // rechts (-X): oben links = (x0, y1, z0)
      face(f, P[0 * 4 + 1 * 2 + 0], P[0 * 4 + 1 * 2 + 1], P[0 * 4 + 0 * 2 + 0], u, v + d, d, h, over);
      // links (+X): oben links = (x1, y1, z1)
      face(f, P[1 * 4 + 1 * 2 + 1], P[1 * 4 + 1 * 2 + 0], P[1 * 4 + 0 * 2 + 1], u + d + w, v + d, d, h, over);
      // oben: oben links = (x0, y1, z0), V Richtung +Z
      face(f, P[0 * 4 + 1 * 2 + 0], P[1 * 4 + 1 * 2 + 0], P[0 * 4 + 1 * 2 + 1], u + d, v, w, d, over);
      // unten
      face(f, P[0 * 4 + 0 * 2 + 1], P[1 * 4 + 0 * 2 + 1], P[0 * 4 + 0 * 2 + 0], u + d + w, v, w, d, over);
   }

   static double[] toWorld(Fig f, double[] lp, double[] pivot, double[] rot) {
      double[] q = {lp[0] - pivot[0], lp[1] - pivot[1], lp[2] - pivot[2]};
      q = ap(rot, q);
      q[0] += pivot[0];
      q[1] += pivot[1];
      q[2] += pivot[2];
      q = ap(f.orient, new double[]{q[0] / 16.0 * f.sc, q[1] / 16.0 * f.sc, q[2] / 16.0 * f.sc});
      return new double[]{f.pos[0] + q[0], f.pos[1] + q[1], f.pos[2] + q[2]};
   }

   static void face(Fig f, double[] p00, double[] p10, double[] p01, int u, int v, int uw, int vh, boolean overlay) {
      double[] U = {p10[0] - p00[0], p10[1] - p00[1], p10[2] - p00[2]};
      double[] V = {p01[0] - p00[0], p01[1] - p00[1], p01[2] - p00[2]};
      quad(f.tex, 64, 64, u, v, uw, vh, p00, U, V, f.tint, f.a, false, overlay ? 0.004 : 0.0, true);
   }

   /** Mensch/Zombie im Minecraft-Format (64x64). armR/armL/legR/legL/head = Drehmatrizen. */
   static void humanoid(Fig f, double[] armR, double[] armL, double[] legR, double[] legL, double[] head, boolean hat) {
      double[] I = rotX(0);
      part(f, -4, 0, -2, 4, 12, 4, 0, 16, new double[]{-2, 12, 0}, legR, 0);
      part(f, 0, 0, -2, 4, 12, 4, 16, 48, new double[]{2, 12, 0}, legL, 0);
      part(f, -4, 12, -2, 8, 12, 4, 16, 16, new double[]{0, 12, 0}, I, 0);
      part(f, -8, 12, -2, 4, 12, 4, 40, 16, new double[]{-6, 22, 0}, armR, 0);
      part(f, 4, 12, -2, 4, 12, 4, 32, 48, new double[]{6, 22, 0}, armL, 0);
      part(f, -4, 24, -4, 8, 8, 8, 0, 0, new double[]{0, 24, 0}, head, 0);
      if (hat) {
         part(f, -4, 24, -4, 8, 8, 8, 32, 0, new double[]{0, 24, 0}, head, 0.5);
         part(f, -4, 12, -2, 8, 12, 4, 16, 32, new double[]{0, 12, 0}, I, 0.25);
      }
   }

   // ---------------------------------------------------------------- Animation
   static double ease(double t) {
      t = Math.max(0, Math.min(1, t));
      return 1 - Math.pow(1 - t, 3);
   }

   static double easeIn(double t) {
      t = Math.max(0, Math.min(1, t));
      return t * t * t;
   }

   /** Armwinkel (rad, negativ = nach vorne/oben) im Schlag 0..1. */
   static double swing(double p) {
      double deg;
      if (p < 0.38) {
         deg = -25 - 140 * ease(p / 0.38);
      } else if (p < 0.47) {
         deg = -165 + 120 * easeIn((p - 0.38) / 0.09);
      } else if (p < 0.62) {
         deg = -45;
      } else {
         deg = -45 + 20 * ease((p - 0.62) / 0.38);
      }
      return Math.toRadians(deg);
   }

   /** Handgelenk-Knick (rad) im Schlag 0..1: ausholen = zurück, Treffer = nach vorne schnappen, dann zurückfedern. */
   static double wrist(double p) {
      double deg;
      if (p < 0.38) {
         deg = 25 * ease(p / 0.38);
      } else if (p < 0.47) {
         deg = 25 - 55 * easeIn((p - 0.38) / 0.09);
      } else if (p < 0.6) {
         deg = -30 + 8 * Math.sin((p - 0.47) / 0.13 * Math.PI * 2) * (1 - (p - 0.47) / 0.13);
      } else {
         deg = -30 + 30 * ease((p - 0.6) / 0.4);
      }
      return Math.toRadians(deg);
   }

   /** Szene für einen Frame berechnen. */
   public static Out frame(State s) {
      build();
      Out out = new Out();
      OUT = out;
      ct = Math.cos(s.theta);
      st = Math.sin(s.theta);
      double pitch = Math.toRadians(27.0);
      cp = Math.cos(pitch);
      sp = Math.sin(pitch);
      CX = s.cx;
      CY = s.cy;
      S = s.size;
      ALPHA = s.alpha;
      int A = s.alpha;
      int frame = (int)(s.now / 110L % 32L);
      blocks(A, frame);
      plants(A, s.now);
      // --- Kampf ---
      long e = s.e;
      double p = e < 0 ? (s.t % s.hit) / (double)s.hit : Math.min(1.0, 0.38 + e / (double)s.tDeath * 0.24);
      long hitNo = s.t / s.hit;
      double since = p - 0.47;
      boolean hurt = since >= 0 && since < 0.27 && s.t > 900L || e >= 0 && e < s.tPoof;
      double knock = since >= 0 && since < 0.4 && s.t > 900L ? Math.sin(Math.min(1.0, since / 0.4) * Math.PI) * 0.22 : 0.0;
      // Spieler
      Fig pl = new Fig();
      double jump = 0.0;
      if (e >= s.tPoof) {
         double jt = (e - s.tPoof) / 380.0;
         jump = jt < 1.0 ? Math.sin(jt * Math.PI) * 0.45 : 0.0;
      }
      pl.pos = new double[]{-0.9, 1.0 + jump, 1.35};
      pl.sc = FIG;
      pl.orient = rotY(Math.toRadians(108));
      pl.tex = "skin";
      pl.a = A;
      double arm = e >= s.tPoof ? Math.toRadians(-170 + 10 * Math.sin(s.now / 160.0)) : swing(p);
      double breathe = Math.sin(s.now / 700.0) * 0.04;
      double[] armR = rotX(arm);
      double[] armL = mul(rotX(-0.15 + breathe), rotZ(-0.08));
      double step = Math.sin(s.now / 900.0) * 0.05;
      humanoid(pl, armR, armL, rotX(step), rotX(-step), rotY(Math.sin(s.now / 1700.0) * 0.08), true);
      // Spitzhacke in der rechten Hand (Ebene längs der Blickrichtung)
      // Handgelenk: beim Ausholen nach hinten, beim Treffer schnappt der Kopf nach vorne
      double wrist = e >= s.tPoof ? Math.toRadians(-20) : wrist(p);
      pick(pl, arm, wrist, A);
      float[] ph = proj(pl.pos[0], pl.pos[1] + 2.1 * FIG, pl.pos[2]);
      out.playerHead = new float[]{ph[0], ph[1]};
      // Zombie
      if (e < s.tPoof) {
         Fig z = new Fig();
         double fall = e >= s.tDeath ? Math.sqrt(Math.min(1.0, (e - s.tDeath) / 420.0)) : 0.0;
         z.sc = FIG;
         double back = knock + (e >= 0 ? Math.min(0.3, e / 900.0) : 0);
         z.pos = new double[]{0.6 + back * 0.71, 1.0, -0.05 - back * 0.71};
         z.orient = mul(rotY(Math.toRadians(-18)), rotZ(fall * Math.PI / 2));
         z.tex = "zombie";
         z.tint = hurt ? 0xFF9A9A : 0xFFFFFF;
         z.a = A;
         double sway = Math.sin(s.now / 520.0) * 0.06;
         double zs = Math.sin(s.now / 450.0) * 0.12;
         humanoid(z, rotX(-Math.PI / 2 + sway), rotX(-Math.PI / 2 - sway), rotX(zs), rotX(-zs), mul(rotX(knock * 0.8), rotY(Math.sin(s.now / 1300.0) * 0.1)), false);
         float[] zh = proj(z.pos[0], z.pos[1] + (2.2 - fall * 1.2) * FIG, z.pos[2]);
         float[] zb = proj(z.pos[0], z.pos[1] + (1.0 - fall * 0.5) * FIG, z.pos[2]);
         out.zombieHead = new float[]{zh[0], zh[1]};
         out.zombieBody = new float[]{zb[0], zb[1]};
      } else {
         float[] zb = proj(0.85, 1.5, -0.3);
         out.zombieBody = new float[]{zb[0], zb[1]};
         out.zombieHead = new float[]{zb[0], zb[1]};
      }
      // Truhe neben dem Baum
      chest(-4.0, 1.0, -1.0, A);
      // fallende Blätter + Gischt
      fx(s, A);
      float[] fb = proj(5.5, -8.0, 2.5);
      out.fallBottom = new float[]{fb[0], fb[1]};
      out.quads.sort((q1, q2) -> Double.compare(q1.depth(), q2.depth()));
      return out;
   }

   /** Deckkraft-Maske der Vanilla-Netherite-Spitzhacke (16×16), für die 3D-Kanten wie beim echten Item. */
   static final String[] PICK = {
      "................", "................", "......#####.....", ".....#########..", "......########..", "..........####..",
      ".........######.", "........###.###.", ".......###..###.", "......###...###.", ".....###....###.", "....###......#..",
      "...###..........", "..###...........", "..##............", "................"
   };

   static boolean pickPx(int x, int y) {
      return x >= 0 && y >= 0 && x < 16 && y < 16 && PICK[y].charAt(x) == '#';
   }

   /**
    * Spitzhacke als echtes 3D-Item (1 Pixel dick, Kanten aus den Randpixeln) fest in der rechten Hand: Griff (Pixel 3,13)
    * sitzt in der Faust, der Stiel zeigt im Arm-Raum nach vorne, der Kopf nach oben. wrist = zusätzliches Abknicken beim Schlag.
    */
   static void pick(Fig pl, double arm, double wrist, int A) {
      double[] pivot = {-6, 22, 0};
      double[] rot = rotX(arm);
      double k = 0.85; // Item-Pixel in Skin-Einheiten
      double[] hand = {-6.0, 12.6, 0.0};
      // Textur-Achsen im Arm-Raum vor dem Kippen: +x Pixel → +Z (vorne), +y Pixel → -Y (unten)
      double[] tilt = mul(rotX(Math.toRadians(40) + wrist), rotY(Math.toRadians(-8)));
      double[] ux = ap(tilt, new double[]{0, 0, k});
      double[] vy = ap(tilt, new double[]{0, -k, 0});
      double[] nn = ap(tilt, new double[]{k * 0.5, 0, 0});
      // Ursprung (Pixel 0,0) so, dass die Griffmitte (3.5,13.5) in der Hand liegt
      double[] o = {hand[0] - ux[0] * 3.5 - vy[0] * 13.5, hand[1] - ux[1] * 3.5 - vy[1] * 13.5, hand[2] - ux[2] * 3.5 - vy[2] * 13.5};
      int tint = 0xE0A8FF; // lila wie im Bild
      // Vorder- und Rückseite
      for (int sgn = -1; sgn <= 1; sgn += 2) {
         double[] p = {o[0] + nn[0] * sgn, o[1] + nn[1] * sgn, o[2] + nn[2] * sgn};
         pickQuad(pl, p, new double[]{ux[0] * 16, ux[1] * 16, ux[2] * 16}, new double[]{vy[0] * 16, vy[1] * 16, vy[2] * 16}, pivot, rot, 0, 0, 16, 16, tint, A);
      }
      // Kanten: jede Pixelseite ohne Nachbar bekommt eine 1-Pixel-Wand in der Farbe des Pixels
      double[] th = {nn[0] * 2, nn[1] * 2, nn[2] * 2};
      for (int y = 0; y < 16; y++) {
         for (int x = 0; x < 16; x++) {
            if (!pickPx(x, y)) {
               continue;
            }
            double[] c0 = {o[0] - nn[0] + ux[0] * x + vy[0] * y, o[1] - nn[1] + ux[1] * x + vy[1] * y, o[2] - nn[2] + ux[2] * x + vy[2] * y};
            if (!pickPx(x + 1, y)) {
               pickQuad(pl, add(c0, ux), th, vy, pivot, rot, x, y, 1, 1, tint, A);
            }
            if (!pickPx(x - 1, y)) {
               pickQuad(pl, c0, th, vy, pivot, rot, x, y, 1, 1, tint, A);
            }
            if (!pickPx(x, y + 1)) {
               pickQuad(pl, add(c0, vy), th, ux, pivot, rot, x, y, 1, 1, tint, A);
            }
            if (!pickPx(x, y - 1)) {
               pickQuad(pl, c0, th, ux, pivot, rot, x, y, 1, 1, tint, A);
            }
         }
      }
   }

   static double[] add(double[] a, double[] b) {
      return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]};
   }

   /** Quad im Arm-Raum (p, U, V) → Welt, Textur der Spitzhacke. */
   static void pickQuad(Fig pl, double[] p, double[] U, double[] V, double[] pivot, double[] rot, float u, float v, float uw, float vh, int tint, int A) {
      double[] w00 = toWorld(pl, p, pivot, rot);
      double[] w10 = toWorld(pl, add(p, U), pivot, rot);
      double[] w01 = toWorld(pl, add(p, V), pivot, rot);
      quad("item/netherite_pickaxe", 16, 16, u, v, uw, vh, w00, new double[]{w10[0] - w00[0], w10[1] - w00[1], w10[2] - w00[2]},
         new double[]{w01[0] - w00[0], w01[1] - w00[1], w01[2] - w00[2]}, tint, A, true, -0.01, true);
   }

   static double[] rotAbout(double[] m, double[] p, double[] c) {
      double[] q = ap(m, new double[]{p[0] - c[0], p[1] - c[1], p[2] - c[2]});
      return new double[]{q[0] + c[0], q[1] + c[1], q[2] + c[2]};
   }

   /** Vanilla-Truhe (Entity-Textur 64x64): Korpus 14x10x14 bei (0,19), Deckel 14x5x14 bei (0,0), Schloss 2x4x1 bei (0,0). */
   static void chest(double x, double y, double z, int A) {
      Fig c = new Fig();
      c.pos = new double[]{x + 0.5, y, z + 0.5};
      c.orient = rotY(Math.PI / 2);
      c.tex = "chest";
      c.a = A;
      double[] I = rotX(0);
      part(c, -7, 0, -7, 14, 10, 14, 0, 19, new double[]{0, 0, 0}, I, 0);
      part(c, -7, 9, -7, 14, 5, 14, 0, 0, new double[]{0, 0, 0}, I, 0);
      part(c, -1, 7, 7, 2, 4, 1, 0, 0, new double[]{0, 0, 0}, I, 0);
   }

   static void blocks(int A, int frame) {
      for (int x = -OFF; x <= OFF; x++) {
         for (int y = YMIN; y < YMIN + YN; y++) {
            for (int z = -OFF; z <= OFF; z++) {
               int b = get(x, y, z);
               if (b == AIR) {
                  continue;
               }
               block(x, y, z, b, A, frame);
            }
         }
      }
   }

   static final int[][] NB = {{0, 0, 1}, {0, 0, -1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};

   static void block(int x, int y, int z, int b, int A, int frame) {
      for (int f = 0; f < 6; f++) {
         int n = get(x + NB[f][0], y + NB[f][1], z + NB[f][2]);
         if (b == WATER) {
            if (n == WATER || opaque(n) && f != 4) {
               continue;
            }
         } else if (b == LEAF) {
            if (n == LEAF || opaque(n)) {
               continue;
            }
         } else if (opaque(n)) {
            continue;
         }
         double h = 1.0;
         if (b == WATER && get(x, y + 1, z) != WATER) {
            h = 0.86;
         }
         if (b == FARM) {
            h = 0.94;
         }
         if (b == WATER) {
            water(x, y, z, f, h, A, frame);
            continue;
         }
         double[][] g = geom(x, y, z, f, h);
         String tex;
         int rgb = 0xFFFFFF;
         int tw = 16;
         int th = 16;
         float v = 0;
         float uw = 16;
         float vh = 16;
         switch (b) {
            case GRASS -> {
               if (f == 4) {
                  tex = "block/grass_block_top";
                  rgb = GRASS_TINT;
               } else if (f == 5) {
                  tex = "block/dirt";
               } else {
                  tex = "block/grass_block_side";
               }
            }
            case FARM -> tex = f == 4 ? "block/farmland_moist" : "block/dirt";
            case DIRT -> tex = "block/dirt";
            case STONE -> tex = "block/stone";
            case LOG -> tex = f >= 4 ? "block/oak_log_top" : "block/oak_log";
            case WATER -> {
               if (f == 4 || f == 5) {
                  tex = "block/water_still";
                  th = 512;
                  v = frame * 16;
               } else {
                  tex = "block/water_flow";
                  tw = 32;
                  th = 1024;
                  uw = 32;
                  vh = 32;
                  v = frame * 32;
               }
               rgb = WATER_TINT;
            }
            case LEAF -> {
               boolean topf = f == 4;
               quad("block/white_concrete", 16, 16, 0, 0, 16, 16, g[0], g[1], g[2], topf ? LEAF_TOP_BASE : LEAF_BASE, A, false, 0.0, true);
               quad("block/oak_leaves", 16, 16, 0, 0, 16, 16, g[0], g[1], g[2], topf ? LEAF_TOP_OVER : LEAF_OVER, A, false, 0.0005, true);
               continue;
            }
            default -> tex = b >= ORE ? ORES[(b - ORE) % ORES.length] : "block/stone";
         }
         int a = b == WATER ? (int)(A * 0.86) : A;
         quad(tex, tw, th, 0, v, uw, vh, g[0], g[1], g[2], rgb, a, false, 0.0, true);
      }
   }

   /**
    * Wasser wie in Minecraft: fließende Textur, je Block ein 16×16-Ausschnitt (nahtlos über Nachbarblöcke), auf der
    * Oberfläche in Flussrichtung (+x zum Wasserfall), an den Seiten nach unten.
    */
   static void water(int x, int y, int z, int f, double h, int A, int frame) {
      if (f == 5) {
         return;
      }
      int a = (int)(A * 0.82);
      float v0 = frame * 32;
      if (f == 4) {
         double[] p = {x, y + h, z};
         quad("block/water_flow", 32, 1024, (z & 1) * 16, v0 + (x & 1) * 16, 16, 16, p, new double[]{0, 0, 1}, new double[]{1, 0, 0},
            WATER_TINT, a, true, 0.0, true);
         return;
      }
      double[][] g = geom(x, y, z, f, h);
      quad("block/water_flow", 32, 1024, ((x + z) & 1) * 16, v0 + (y & 1) * 16, 16, 16, g[0], g[1], g[2], WATER_TINT, a, false, 0.0, true);
   }

   /** Geometrie einer Blockseite (p00, U, V) – Textur oben links von außen gesehen. h = Höhe (Wasser/Ackerboden). */
   static double[][] geom(int x, int y, int z, int f, double h) {
      double x0 = x;
      double x1 = x + 1;
      double y0 = y;
      double y1 = y + h;
      double z0 = z;
      double z1 = z + 1;
      return switch (f) {
         case 0 -> new double[][]{{x0, y1, z1}, {1, 0, 0}, {0, -h, 0}};
         case 1 -> new double[][]{{x1, y1, z0}, {-1, 0, 0}, {0, -h, 0}};
         case 2 -> new double[][]{{x0, y1, z0}, {0, 0, 1}, {0, -h, 0}};
         case 3 -> new double[][]{{x1, y1, z1}, {0, 0, -1}, {0, -h, 0}};
         case 4 -> new double[][]{{x0, y1, z0}, {1, 0, 0}, {0, 0, 1}};
         default -> new double[][]{{x0, y0, z1}, {1, 0, 0}, {0, 0, -1}};
      };
   }

   static void plants(int A, long now) {
      for (int[] p : PLANTS) {
         String tex = PLANT_TEX[p[3]];
         int rgb = p[3] == 4 ? GRASS_TINT : 0xFFFFFF;
         double x = p[0];
         double y = p[1] - (p[3] == 5 ? 0.06 : 0.0);
         double z = p[2];
         double wv = Math.sin(now / 600.0 + x * 1.3 + z) * 0.05;
         if (p[3] == 5) {
            // Weizen: 4 Ebenen wie im Spiel (#-Muster)
            for (int i = 0; i < 2; i++) {
               double o = 0.25 + i * 0.5;
               quad(tex, 16, 16, 0, 0, 16, 16, new double[]{x + wv, y + 1, z + o}, new double[]{1, 0, 0}, new double[]{-wv, -1, 0}, rgb, A, true, 0, true);
               quad(tex, 16, 16, 0, 0, 16, 16, new double[]{x + o + wv, y + 1, z}, new double[]{0, 0, 1}, new double[]{-wv, -1, 0}, rgb, A, true, 0, true);
            }
         } else {
            quad(tex, 16, 16, 0, 0, 16, 16, new double[]{x + 0.15 + wv, y + 1, z + 0.15}, new double[]{0.7, 0, 0.7}, new double[]{-wv, -1, 0}, rgb, A, true, 0, true);
            quad(tex, 16, 16, 0, 0, 16, 16, new double[]{x + 0.85 + wv, y + 1, z + 0.15}, new double[]{-0.7, 0, 0.7}, new double[]{-wv, -1, 0}, rgb, A, true, 0, true);
         }
      }
   }

   /** Fallende Herbstblätter und Gischt am Wasserfall (kleine Quads in der Welt). */
   static void fx(State s, int A) {
      Random r = new Random(77L);
      for (int i = 0; i < 14; i++) {
         double ph = ((s.now / (4200.0 + i * 260)) + r.nextDouble()) % 1.0;
         double x = -4.2 + r.nextDouble() * 4.4 + Math.sin(ph * 8 + i) * 0.5;
         double z = -4.2 + r.nextDouble() * 4.4;
         double y = 5.6 - ph * 7.5;
         int a = (int)(A * Math.min(1.0, ph * 6) * (1 - ph));
         double rot = s.now / 300.0 + i;
         double sz = 0.18;
         int col = i % 3 == 0 ? LEAF_TOP_OVER : (i % 3 == 1 ? LEAF_OVER : 0xD0702A);
         quad("block/white_concrete", 16, 16, 0, 0, 16, 16, new double[]{x, y, z}, new double[]{Math.cos(rot) * sz, Math.sin(rot) * sz * 0.5, Math.sin(rot) * sz},
            new double[]{0, -sz, 0}, col, a, true, 0, false);
      }
      for (int i = 0; i < 10; i++) {
         double ph = ((s.now / 900.0) + i * 0.137) % 1.0;
         double x = 5.0 + r.nextDouble();
         double z = 2.0 + r.nextDouble();
         double y = -8.0 + ph * 1.2;
         int a = (int)(A * 0.8 * (1 - ph));
         double sz = 0.22 * (1 - ph * 0.5);
         quad("block/white_concrete", 16, 16, 0, 0, 16, 16, new double[]{x, y, z}, new double[]{sz, 0, 0}, new double[]{0, -sz, 0}, 0xE8F4FF, a, true, 0.5, false);
      }
   }
}
