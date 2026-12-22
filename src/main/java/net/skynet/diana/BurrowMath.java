package net.skynet.diana;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Rechenteil der Burrow-Guesses, ohne Minecraft-Klassen (Test: repo-dev/tests/diana/BurrowSim.java).
 *
 * Pfeil: Der Schaft (20 Punkte, Abstand 0,1) beginnt 1,5 über der Mitte des ausgegrabenen Blocks und zeigt genau auf
 * die Mitte des nächsten Burrows. Von Blockmitte zu Blockmitte ist der Weg ganzzahlig, also kommen auf dem Strahl nur
 * die Stellen in Frage, an denen alle drei Achsen gleichzeitig ganzzahlig sind.
 * Echo: Die Lava-Spur ist eine kubische Bézier-Kurve, deren Endpunkt der Burrow ist.
 */
public final class BurrowMath {
   private BurrowMath() {
   }

   public record V(double x, double y, double z) {
      V sub(V o) {
         return new V(this.x - o.x, this.y - o.y, this.z - o.z);
      }

      V add(V o, double s) {
         return new V(this.x + o.x * s, this.y + o.y * s, this.z + o.z * s);
      }

      double dot(V o) {
         return this.x * o.x + this.y * o.y + this.z * o.z;
      }

      double len() {
         return Math.sqrt(this.dot(this));
      }

      double dist(V o) {
         return this.sub(o).len();
      }

      V unit() {
         double l = this.len();
         return new V(this.x / l, this.y / l, this.z / l);
      }
   }

   /** origin = Mitte des ausgegrabenen Blocks, err = Winkelfehler (Blöcke Abweichung je Block Entfernung). */
   public record Ray(V origin, V dir, double err, int points) {
   }

   /** off = Abstand der Blockmitte vom Strahl, dist = Entfernung, cost = kleiner ist besser. */
   public record Hit(int x, int y, int z, double off, double dist, double cost) {
   }

   public record Hits(List<Hit> list, double err, boolean exact) {
   }

   public record End(V pos, double err, int points) {
   }

   /** 1 = Burrow möglich, 0 = unmöglich, -1 = unbekannt (Chunk nie gesehen). */
   public interface Ground {
      int check(int x, int y, int z);
   }

   // ---------- Pfeil ----------

   /** Sucht den Schaft in allen Staubpunkten; null = (noch) nicht vollständig genug. */
   public static Ray arrow(List<V> raw) {
      List<V> pts = new ArrayList<>();
      for (V p : raw) {
         boolean dup = false;
         for (V q : pts) {
            if (p.dist(q) < 1.0E-4) {
               dup = true;
               break;
            }
         }
         if (!dup) {
            pts.add(p);
         }
      }
      int n = pts.size();
      if (n < 10) {
         return null;
      }
      List<V> line = null;
      for (int i = 0; i < n; i++) {
         for (int j = i + 1; j < n; j++) {
            V a = pts.get(i);
            V d = pts.get(j).sub(a);
            double l = d.len();
            if (l < 0.8 || l > 2.6) {
               continue;
            }
            d = d.unit();
            List<V> in = new ArrayList<>();
            for (V p : pts) {
               V v = p.sub(a);
               double t = v.dot(d);
               if (Math.abs(t) < 2.6 && v.add(d, -t).len() < 0.004) {
                  in.add(p);
               }
            }
            if (line == null || in.size() > line.size()) {
               line = in;
            }
         }
      }
      if (line == null || line.size() < 10) {
         return null;
      }
      V d = direction(line, null);
      V c = center(line);
      V f = d;
      line.sort(Comparator.comparingDouble(p -> p.sub(c).dot(f)));
      double step = step(line, d);
      if (step < 0.03 || step > 0.3) {
         return null;
      }
      // Der Anfang liegt genau auf einem halben Block (x,5 / z,5). Fehlt er, liegt er ein paar Schritte weiter draußen.
      V base = null;
      double bestCost = Double.MAX_VALUE;
      int side = 0;
      for (int s = 0; s < 2; s++) {
         V end = s == 0 ? line.get(0) : line.get(line.size() - 1);
         V out = s == 0 ? new V(-d.x, -d.y, -d.z) : d;
         for (int k = 0; k <= 4; k++) {
            V b = end.add(out, k * step);
            double o = halfOff(b);
            double cost = o + k * 0.004;
            if (o < (k == 0 ? 0.01 : 0.02) && cost < bestCost) {
               bestCost = cost;
               base = b;
               side = s;
            }
         }
      }
      if (base == null) {
         return null;
      }
      // Gegenprobe: neben der Spitze liegen die Punkte des Pfeilkopfs, neben dem Anfang keine
      int headA = 0;
      int headB = 0;
      for (V p : pts) {
         V v = p.sub(line.get(0));
         double t = v.dot(d);
         if (v.add(d, -t).len() > 0.02) {
            if (p.dist(line.get(0)) < p.dist(line.get(line.size() - 1))) {
               headA++;
            } else {
               headB++;
            }
         }
      }
      if (side == 0 ? headA > headB : headB > headA) {
         return null;
      }
      V snap = new V(Math.floor(base.x) + 0.5, Math.round(base.y * 2.0) / 2.0, Math.floor(base.z) + 0.5);
      V dir = direction(line, snap);
      if (dir.dot(line.get(line.size() / 2).sub(snap)) < 0.0) {
         dir = new V(-dir.x, -dir.y, -dir.z);
      }
      double ss = 0.0;
      double len = 0.0;
      for (V p : line) {
         V v = p.sub(snap);
         double t = v.dot(dir);
         ss += Math.pow(v.add(dir, -t).len(), 2.0);
         len = Math.max(len, t);
      }
      double err = Math.max(3.0E-8, 2.0 * Math.sqrt(ss / line.size()) / Math.max(0.5, len));
      return new Ray(new V(snap.x, snap.y - 1.5, snap.z), dir, err, line.size());
   }

   /** Kleinster Punktabstand entlang der Linie, robust gegen einzelne fehlende Punkte. */
   private static double step(List<V> line, V d) {
      double[] gap = new double[line.size() - 1];
      for (int i = 0; i < gap.length; i++) {
         gap[i] = line.get(i + 1).sub(line.get(i)).dot(d);
      }
      java.util.Arrays.sort(gap);
      return gap[gap.length / 3];
   }

   private static double halfOff(V b) {
      double x = Math.abs(b.x - Math.floor(b.x) - 0.5);
      double z = Math.abs(b.z - Math.floor(b.z) - 0.5);
      double y = Math.abs(b.y * 2.0 - Math.round(b.y * 2.0)) / 2.0;
      return Math.max(x, Math.max(y, z));
   }

   private static V center(List<V> l) {
      V c = new V(0.0, 0.0, 0.0);
      for (V p : l) {
         c = c.add(p, 1.0 / l.size());
      }
      return c;
   }

   /** Ausgleichsgerade; mit through = feste Gerade durch diesen Punkt. */
   private static V direction(List<V> l, V through) {
      V c = through != null ? through : center(l);
      V far = l.get(0);
      for (V p : l) {
         if (p.dist(c) > far.dist(c)) {
            far = p;
         }
      }
      V d = far.sub(c).unit();
      for (int it = 0; it < 30; it++) {
         V s = new V(0.0, 0.0, 0.0);
         for (V p : l) {
            V v = p.sub(c);
            s = s.add(v, v.dot(d));
         }
         d = s.unit();
      }
      return d;
   }

   /**
    * Alle Blöcke auf dem Strahl, bester zuerst. Der angenommene Winkelfehler wächst nur so weit, bis ein Block passt:
    * bei einem sauberen Pfeil bleibt damit fast immer genau einer übrig.
    */
   public static Hits hits(Ray r, int min, int max, Ground ground) {
      double err = r.err;
      while (true) {
         List<Hit> l = collect(r, min, max, ground, err);
         boolean ok = false;
         for (Hit h : l) {
            ok |= h.off <= 3.0 * tolerance(err, h.dist) && h.dist > min - 1.5 && h.dist < max + 1.5;
         }
         if (ok || err > 0.02) {
            l.sort(Comparator.comparingDouble(Hit::cost));
            return new Hits(l, err, err < 2.0E-4);
         }
         err = Math.max(err * 3.0, 1.0E-7);
      }
   }

   private static double tolerance(double err, double dist) {
      return err * dist + 2.0E-6;
   }

   private static List<Hit> collect(Ray r, int min, int max, Ground ground, double err) {
      List<Hit> out = new ArrayList<>();
      double ax = Math.abs(r.dir.x);
      double az = Math.abs(r.dir.z);
      double major = Math.max(ax, az);
      if (major < 1.0E-3) {
         return out;
      }
      for (int i = 1; i <= max + 8; i++) {
         double t = i / major;
         if (t > max + 8) {
            break;
         }
         if (t < min - 8) {
            continue;
         }
         V p = r.origin.add(r.dir, t);
         double tol = tolerance(err, t);
         // bei ungenauem Pfeil kommen auch die Nachbarblöcke in Frage
         int spread = Math.min(3, (int)Math.floor(3.0 * tol + 0.5));
         double fy = r.origin.y - Math.floor(r.origin.y);
         int bx = (int)Math.floor(p.x);
         int bz = (int)Math.floor(p.z);
         int by = (int)Math.round(p.y - fy);
         int sx = ax >= az ? 0 : spread;
         int sz = ax >= az ? spread : 0;
         for (int dx = -sx; dx <= sx; dx++) {
            for (int dz = -sz; dz <= sz; dz++) {
               for (int dy = -spread; dy <= spread; dy++) {
                  V c = new V(bx + dx + 0.5, by + dy + fy, bz + dz + 0.5);
                  V v = c.sub(r.origin);
                  double along = v.dot(r.dir);
                  double off = v.add(r.dir, -along).len();
                  if (off > 4.0 * tol) {
                     continue;
                  }
                  int g = ground.check(bx + dx, by + dy, bz + dz);
                  double cost = off * off / (2.0 * tol * tol) + (g == 1 ? 0.0 : g == 0 ? 14.0 : 3.0);
                  double over = Math.max(min - v.len(), v.len() - max);
                  if (over > 0.0) {
                     cost += over < 1.5 ? 1.0 : 12.0 + over;
                  }
                  out.add(new Hit(bx + dx, by + dy, bz + dz, off, v.len(), cost));
               }
            }
         }
      }
      return out;
   }

   // ---------- Echo ----------

   /** Endpunkt der Echo-Kurve; null = zu wenige Punkte. err schätzt, wie stark der Endpunkt noch wandert. */
   public static End echo(List<V> pts) {
      int n = pts.size();
      if (n < 5) {
         return null;
      }
      double[] idx = index(pts);
      V full = solve(pts, idx, n);
      if (full == null) {
         return null;
      }
      double err = n < 6 ? 6.0 : 0.3;
      if (n >= 6) {
         V a = solve(pts, idx, n - 1);
         err = Math.max(err, a == null ? 6.0 : a.dist(full));
      }
      if (n >= 8) {
         V b = solve(pts, idx, n - 2);
         err = Math.max(err, b == null ? 6.0 : b.dist(full) * 0.7);
      }
      if (residual(pts, idx) > 0.05) {
         err = Math.max(err, 30.0);
      }
      return new End(full, err, n);
   }

   /**
    * Laufnummern der Punkte, normalerweise 0, 1, 2 … Passt die Kurve damit nicht, fehlt unterwegs ein Partikel:
    * dann wird die Lücke gesucht, mit der die Kurve wieder glatt ist.
    */
   static double[] index(List<V> p) {
      double[] t = new double[p.size()];
      for (int i = 0; i < t.length; i++) {
         t[i] = i;
      }
      if (t.length < 7) {
         return t;
      }
      double res = residual(p, t);
      for (int round = 0; round < 5 && res > 1.0E-5; round++) {
         double[] best = null;
         double bs = res;
         for (int at = 1; at < t.length; at++) {
            for (int gap = 1; gap <= 3; gap++) {
               double[] c = t.clone();
               for (int i = at; i < c.length; i++) {
                  c[i] += gap;
               }
               double r = residual(p, c);
               if (r < bs) {
                  bs = r;
                  best = c;
               }
            }
         }
         // nur wenn es deutlich besser passt, sonst ist es bloß Rauschen
         if (best == null || bs > res * 0.6) {
            break;
         }
         t = best;
         res = bs;
      }
      return t;
   }

   /** Mittlerer Abstand der Punkte von ihrer Ausgleichskurve. */
   private static double residual(List<V> p, double[] idx) {
      V[] k = fit(p, idx, p.size());
      if (k == null) {
         return Double.MAX_VALUE;
      }
      double scale = Math.max(1.0, idx[p.size() - 1]);
      double s = 0.0;
      for (int i = 0; i < p.size(); i++) {
         s += Math.pow(at(k, idx[i] / scale).dist(p.get(i)), 2.0);
      }
      return Math.sqrt(s / Math.max(1, p.size() - 4));
   }

   private static V at(V[] k, double t) {
      V e = k[3];
      for (int i = 2; i >= 0; i--) {
         e = k[i].add(e, t);
      }
      return e;
   }

   private static V solve(List<V> pts, double[] idx, int to) {
      V[] k = fit(pts, idx, to);
      if (k == null || k[1].len() < 1.0E-9) {
         return null;
      }
      V e = at(k, 3.0 * handle(k[1].x, k[1].y, k[1].z) / k[1].len());
      return Double.isFinite(e.x) && Double.isFinite(e.y) && Double.isFinite(e.z) && e.dist(pts.get(0)) < 1200.0 ? e : null;
   }

   /** Kubische Ausgleichskurve durch die ersten to Punkte, Parameter auf 0–1 skaliert. */
   private static V[] fit(List<V> pts, double[] idx, int to) {
      double scale = Math.max(1.0, idx[to - 1]);
      double[][] m = new double[4][7];
      for (int i = 0; i < to; i++) {
         double t = idx[i] / scale;
         double[] pw = {1.0, t, t * t, t * t * t};
         V v = pts.get(i);
         for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
               m[r][c] += pw[r] * pw[c];
            }
            m[r][4] += pw[r] * v.x;
            m[r][5] += pw[r] * v.y;
            m[r][6] += pw[r] * v.z;
         }
      }
      for (int col = 0; col < 4; col++) {
         int piv = col;
         for (int r = col + 1; r < 4; r++) {
            if (Math.abs(m[r][col]) > Math.abs(m[piv][col])) {
               piv = r;
            }
         }
         double[] sw = m[col];
         m[col] = m[piv];
         m[piv] = sw;
         if (Math.abs(m[col][col]) < 1.0E-13) {
            return null;
         }
         for (int r = 0; r < 4; r++) {
            if (r != col) {
               double f = m[r][col] / m[col][col];
               for (int c = col; c < 7; c++) {
                  m[r][c] -= f * m[col][c];
               }
            }
         }
      }
      V[] k = new V[4];
      for (int i = 0; i < 4; i++) {
         k[i] = new V(m[i][4] / m[i][i], m[i][5] / m[i][i], m[i][6] / m[i][i]);
      }
      return k;
   }

   /**
    * Länge des ersten Kontrollarms: 4 × Blickrichtung + 3 nach oben. Aus der Startrichtung der Kurve folgt der Blickwinkel
    * (Gerade mit Steigung der Tangente, geschnitten mit dem Kreis 4·(cos, sin) + (0, 3)).
    */
   static double handle(double dx, double dy, double dz) {
      double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
      double u = dy / l;
      // |s·u − (0,3)| = 4  →  s² − 6·s·u_y − 7 = 0
      return 3.0 * u + Math.sqrt(9.0 * u * u + 7.0);
   }
}
