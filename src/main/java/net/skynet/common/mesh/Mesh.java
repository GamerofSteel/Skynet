package net.skynet.common.mesh;

import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Kleiner 3D-Baukasten ohne Minecraft-Abhängigkeit: Boxen im Skin-Layout, Flächen, Kreuz-Pflanzen und Sprites
 * mit Matrix-Stapel. Die fertigen Flächen zeichnet {@link Raster} (Vollbild-GUI) oder {@code Pop3D} (in der Welt).
 * Koordinaten: y oben; ein Modell schaut nach +Z (Gesicht der Skin-Textur auf +Z).
 */
public final class Mesh {
   /** Fläche: Ecken TL, TR, BR, BL (von außen gesehen), UV in Pixeln der Textur. */
   public static final class Quad {
      public Tex tex;
      public final float[] p = new float[12];
      public float u0, v0, u1, v1;
      public int argb;
      public boolean twoSided;
      /** leuchtet selbst (kein Schatten) */
      public boolean glow;
      /** Sprite: zeigt immer zur Kamera; p[0..2] = Mitte, size = Kantenlänge, rot = Drehung (rad) */
      public boolean sprite;
      public float size;
      public float rot;
      /** Verschiebt die Sortiertiefe (negativ = weiter vorne) */
      public float bias;
   }

   public final List<Quad> quads = new ArrayList<>(2048);
   private final Matrix4f[] stack = new Matrix4f[32];
   private int sp;
   private int color = 0xFFFFFFFF;
   private boolean glow;
   private final Vector3f tmp = new Vector3f();

   public Mesh() {
      for (int i = 0; i < stack.length; i++) {
         stack[i] = new Matrix4f();
      }
   }

   // ---------------------------------------------------------------- Matrix-Stapel

   public Mesh push() {
      stack[sp + 1].set(stack[sp]);
      sp++;
      return this;
   }

   public Mesh pop() {
      if (sp > 0) {
         sp--;
      }
      return this;
   }

   public Matrix4f m() {
      return stack[sp];
   }

   public Mesh translate(double x, double y, double z) {
      stack[sp].translate((float)x, (float)y, (float)z);
      return this;
   }

   public Mesh rotX(double a) {
      stack[sp].rotateX((float)a);
      return this;
   }

   public Mesh rotY(double a) {
      stack[sp].rotateY((float)a);
      return this;
   }

   public Mesh rotZ(double a) {
      stack[sp].rotateZ((float)a);
      return this;
   }

   public Mesh scale(double s) {
      stack[sp].scale((float)s);
      return this;
   }

   public Mesh scale(double x, double y, double z) {
      stack[sp].scale((float)x, (float)y, (float)z);
      return this;
   }

   /** Farbe/Tönung (ARGB) für alle folgenden Flächen. */
   public Mesh color(int argb) {
      color = argb;
      return this;
   }

   public int color() {
      return color;
   }

   public Mesh glow(boolean g) {
      glow = g;
      return this;
   }

   private float[] world(double x, double y, double z) {
      stack[sp].transformPosition((float)x, (float)y, (float)z, tmp);
      return new float[]{tmp.x, tmp.y, tmp.z};
   }

   // ---------------------------------------------------------------- Primitive

   /** Fläche aus drei lokalen Ecken (TL, TR, BL von außen); BR wird ergänzt. UV in Pixeln. */
   public Quad face(double[] tl, double[] tr, double[] bl, Tex tex, float u0, float v0, float u1, float v1, boolean twoSided) {
      float[] a = world(tl[0], tl[1], tl[2]);
      float[] b = world(tr[0], tr[1], tr[2]);
      float[] c = world(bl[0], bl[1], bl[2]);
      Quad q = new Quad();
      q.tex = tex;
      q.p[0] = a[0];
      q.p[1] = a[1];
      q.p[2] = a[2];
      q.p[3] = b[0];
      q.p[4] = b[1];
      q.p[5] = b[2];
      q.p[6] = b[0] + c[0] - a[0];
      q.p[7] = b[1] + c[1] - a[1];
      q.p[8] = b[2] + c[2] - a[2];
      q.p[9] = c[0];
      q.p[10] = c[1];
      q.p[11] = c[2];
      q.u0 = u0;
      q.v0 = v0;
      q.u1 = u1;
      q.v1 = v1;
      q.argb = color;
      q.twoSided = twoSided;
      q.glow = glow;
      if (!Double.isNaN(clipY) && !clip(q)) {
         return q;
      }
      quads.add(q);
      return q;
   }

   /**
    * Alles unterhalb clipY abschneiden (Figuren, die aus dem Boden steigen: Pop3D zeichnet über der Welt, ohne
    * Tiefe). NaN = aus. Gilt für alle folgenden Flächen.
    */
   public double clipY = Double.NaN;

   /** Schneidet q an clipY; false = ganz darunter. Schnitt entlang der steileren Kante (Parallelogramm bleibt). */
   private boolean clip(Quad q) {
      float[] p = q.p;
      float cy = (float)clipY;
      float lo = Math.min(Math.min(p[1], p[4]), Math.min(p[7], p[10])), hi = Math.max(Math.max(p[1], p[4]), Math.max(p[7], p[10]));
      if (lo >= cy) {
         return true;
      }
      if (hi <= cy) {
         return false;
      }
      float ax = p[0], ay = p[1], az = p[2];
      float ux = p[3] - ax, uy = p[4] - ay, uz = p[5] - az;
      float vx = p[9] - ax, vy = p[10] - ay, vz = p[11] - az;
      if (Math.abs(vy) >= Math.abs(uy)) {
         float t = (cy - ay - 0.5F * uy) / vy;
         float t0 = vy < 0 ? 0 : Math.max(0, t), t1 = vy < 0 ? Math.min(1, t) : 1;
         if (t1 - t0 < 1e-3F) {
            return false;
         }
         float nax = ax + t0 * vx, nay = ay + t0 * vy, naz = az + t0 * vz, dt = t1 - t0;
         set(p, nax, nay, naz, ux, uy, uz, vx * dt, vy * dt, vz * dt);
         float v0 = q.v0, dv = q.v1 - q.v0;
         q.v0 = v0 + t0 * dv;
         q.v1 = v0 + t1 * dv;
      } else {
         float s = (cy - ay - 0.5F * vy) / uy;
         float s0 = uy < 0 ? 0 : Math.max(0, s), s1 = uy < 0 ? Math.min(1, s) : 1;
         if (s1 - s0 < 1e-3F) {
            return false;
         }
         float nax = ax + s0 * ux, nay = ay + s0 * uy, naz = az + s0 * uz, ds = s1 - s0;
         set(p, nax, nay, naz, ux * ds, uy * ds, uz * ds, vx, vy, vz);
         float u0 = q.u0, du = q.u1 - q.u0;
         q.u0 = u0 + s0 * du;
         q.u1 = u0 + s1 * du;
      }
      return true;
   }

   private static void set(float[] p, float ax, float ay, float az, float ux, float uy, float uz, float vx, float vy, float vz) {
      p[0] = ax;
      p[1] = ay;
      p[2] = az;
      p[3] = ax + ux;
      p[4] = ay + uy;
      p[5] = az + uz;
      p[6] = ax + ux + vx;
      p[7] = ay + uy + vy;
      p[8] = az + uz + vz;
      p[9] = ax + vx;
      p[10] = ay + vy;
      p[11] = az + vz;
   }

   /**
    * Box (lokal: Ecke x0/y0/z0, Größe sx/sy/sz) mit Minecraft-Box-UV ab (u, v) und UV-Maßen uw/uh/ud in Pixeln,
    * so wie Köpfe und Körper in Skins liegen. inflate vergrößert die Geometrie (Hut-Ebene).
    */
   public void box(double x0, double y0, double z0, double sx, double sy, double sz, Tex tex, int u, int v, int uw, int uh, int ud, double inflate) {
      double ax = x0 - inflate, ay = y0 - inflate, az = z0 - inflate;
      double bx = x0 + sx + inflate, by = y0 + sy + inflate, bz = z0 + sz + inflate;
      // vorne (+Z) = Gesicht
      face(new double[]{ax, by, bz}, new double[]{bx, by, bz}, new double[]{ax, ay, bz}, tex, u + ud, v + ud, u + ud + uw, v + ud + uh, false);
      // hinten (-Z)
      face(new double[]{bx, by, az}, new double[]{ax, by, az}, new double[]{bx, ay, az}, tex, u + 2 * ud + uw, v + ud, u + 2 * ud + 2 * uw, v + ud + uh, false);
      // rechts der Figur (-X)
      face(new double[]{ax, by, az}, new double[]{ax, by, bz}, new double[]{ax, ay, az}, tex, u, v + ud, u + ud, v + ud + uh, false);
      // links der Figur (+X)
      face(new double[]{bx, by, bz}, new double[]{bx, by, az}, new double[]{bx, ay, bz}, tex, u + ud + uw, v + ud, u + 2 * ud + uw, v + ud + uh, false);
      // oben
      face(new double[]{ax, by, az}, new double[]{bx, by, az}, new double[]{ax, by, bz}, tex, u + ud, v, u + ud + uw, v + ud, false);
      // unten
      face(new double[]{ax, ay, bz}, new double[]{bx, ay, bz}, new double[]{ax, ay, az}, tex, u + ud + uw, v, u + ud + 2 * uw, v + ud, false);
   }

   /** Wie {@link #box}, aber gespiegelt (linke Gliedmaßen aus den Texturen der rechten, wie bei alten 64×32-Skins). */
   public void boxMirror(double x0, double y0, double z0, double sx, double sy, double sz, Tex tex, int u, int v, int uw, int uh, int ud, double inflate) {
      double ax = x0 - inflate, ay = y0 - inflate, az = z0 - inflate;
      double bx = x0 + sx + inflate, by = y0 + sy + inflate, bz = z0 + sz + inflate;
      face(new double[]{ax, by, bz}, new double[]{bx, by, bz}, new double[]{ax, ay, bz}, tex, u + ud + uw, v + ud, u + ud, v + ud + uh, false);
      face(new double[]{bx, by, az}, new double[]{ax, by, az}, new double[]{bx, ay, az}, tex, u + 2 * ud + 2 * uw, v + ud, u + 2 * ud + uw, v + ud + uh, false);
      face(new double[]{ax, by, az}, new double[]{ax, by, bz}, new double[]{ax, ay, az}, tex, u + 2 * ud + uw, v + ud, u + ud + uw, v + ud + uh, false);
      face(new double[]{bx, by, bz}, new double[]{bx, by, az}, new double[]{bx, ay, bz}, tex, u + ud, v + ud, u, v + ud + uh, false);
      face(new double[]{ax, by, az}, new double[]{bx, by, az}, new double[]{ax, by, bz}, tex, u + ud + uw, v, u + ud, v + ud, false);
      face(new double[]{ax, ay, bz}, new double[]{bx, ay, bz}, new double[]{ax, ay, az}, tex, u + ud + 2 * uw, v, u + ud + uw, v + ud, false);
   }

   /** Kopf (8×8×8 Skin) zentriert um den Ursprung mit Kantenlänge s, optional mit Hut-Ebene. */
   public void head(Tex skin, double s, boolean hat) {
      box(-s / 2, -s / 2, -s / 2, s, s, s, skin, 0, 0, 8, 8, 8, 0.0);
      if (hat) {
         box(-s / 2, -s / 2, -s / 2, s, s, s, skin, 32, 0, 8, 8, 8, s / 16.0);
      }
   }

   /** Box, deren sechs Seiten alle dieselbe Fläche der Textur zeigen (z. B. Blöcke, Schuppen). faces: Bitmaske 1 vorne,2 hinten,4 -X,8 +X,16 oben,32 unten. */
   public void cube(double x0, double y0, double z0, double sx, double sy, double sz, Tex side, Tex top, float u0, float v0, float u1, float v1, int faces) {
      double ax = x0, ay = y0, az = z0, bx = x0 + sx, by = y0 + sy, bz = z0 + sz;
      if ((faces & 1) != 0) {
         face(new double[]{ax, by, bz}, new double[]{bx, by, bz}, new double[]{ax, ay, bz}, side, u0, v0, u1, v1, false);
      }
      if ((faces & 2) != 0) {
         face(new double[]{bx, by, az}, new double[]{ax, by, az}, new double[]{bx, ay, az}, side, u0, v0, u1, v1, false);
      }
      if ((faces & 4) != 0) {
         face(new double[]{ax, by, az}, new double[]{ax, by, bz}, new double[]{ax, ay, az}, side, u0, v0, u1, v1, false);
      }
      if ((faces & 8) != 0) {
         face(new double[]{bx, by, bz}, new double[]{bx, by, az}, new double[]{bx, ay, bz}, side, u0, v0, u1, v1, false);
      }
      // Deckel: gleiche Textur wie die Seiten → gleicher Ausschnitt, sonst die ganze 16×16-Kachel
      boolean same = top == side;
      float tu0 = same ? u0 : 0, tv0 = same ? v0 : 0, tu1 = same ? u1 : 16, tv1 = same ? v1 : 16;
      if ((faces & 16) != 0) {
         face(new double[]{ax, by, az}, new double[]{bx, by, az}, new double[]{ax, by, bz}, top, tu0, tv0, tu1, tv1, false);
      }
      if ((faces & 32) != 0) {
         face(new double[]{ax, ay, bz}, new double[]{bx, ay, bz}, new double[]{ax, ay, az}, top, tu0, tv0, tu1, tv1, false);
      }
   }

   /** Ganzer Block (1×1×1) bei x/y/z mit einer 16×16-Textur je Seite. */
   public void block(double x, double y, double z, Tex side, Tex top, int faces) {
      cube(x, y, z, 1, 1, 1, side, top, 0, 0, 16, 16, faces);
   }

   /** Pflanze wie in Minecraft: zwei gekreuzte, beidseitige Flächen, Fuß bei x/y/z. */
   public void cross(double x, double y, double z, double w, double h, Tex tex, double turn) {
      push();
      translate(x, y, z);
      rotY(turn);
      double r = w / 2;
      face(new double[]{-r, h, -r}, new double[]{r, h, r}, new double[]{-r, 0, -r}, tex, 0, 0, 16, 16, true);
      face(new double[]{-r, h, r}, new double[]{r, h, -r}, new double[]{-r, 0, r}, tex, 0, 0, 16, 16, true);
      pop();
   }

   /** Waagrechte Fläche (z. B. Seerose, Wasser) bei Höhe y, Ecke x/z, Größe w×d. */
   public Quad flat(double x, double y, double z, double w, double d, Tex tex, float u0, float v0, float u1, float v1, boolean twoSided) {
      return face(new double[]{x, y, z}, new double[]{x + w, y, z}, new double[]{x, y, z + d}, tex, u0, v0, u1, v1, twoSided);
   }

   /** Sprite (zeigt immer zur Kamera), Mitte x/y/z, Kantenlänge size, UV in Pixeln. */
   public Quad sprite(double x, double y, double z, double size, double rot, Tex tex, float u0, float v0, float u1, float v1) {
      float[] c = world(x, y, z);
      Quad q = new Quad();
      q.tex = tex;
      q.sprite = true;
      q.p[0] = c[0];
      q.p[1] = c[1];
      q.p[2] = c[2];
      // Maßstab der Matrix übernehmen
      q.size = (float)(size * stack[sp].getScale(new Vector3f()).x);
      q.rot = (float)rot;
      q.u0 = u0;
      q.v0 = v0;
      q.u1 = u1;
      q.v1 = v1;
      q.argb = color;
      q.twoSided = true;
      q.glow = true;
      quads.add(q);
      return q;
   }

   /** Weltposition eines lokalen Punkts (für Fadenkreuz, Partikel usw.). */
   public double[] at(double x, double y, double z) {
      float[] w = world(x, y, z);
      return new double[]{w[0], w[1], w[2]};
   }

   public static int argb(int a, int rgb) {
      return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0xFFFFFF);
   }

   public static int mulRgb(int rgb, double k) {
      int r = (int)Math.max(0, Math.min(255, ((rgb >> 16) & 255) * k));
      int g = (int)Math.max(0, Math.min(255, ((rgb >> 8) & 255) * k));
      int b = (int)Math.max(0, Math.min(255, (rgb & 255) * k));
      return (rgb & 0xFF000000) | (r << 16) | (g << 8) | b;
   }

   public static int lerpRgb(int a, int b, double k) {
      k = Math.max(0, Math.min(1, k));
      int r = (int)(((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * k);
      int g = (int)(((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * k);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * k);
      return (a & 0xFF000000) | (r << 16) | (g << 8) | bl;
   }
}
