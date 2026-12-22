package net.skynet.hollows;

import java.util.List;

/** Rechnung des Wishing Compass ohne Minecraft: Gerade durch die Partikel legen, mehrere Geraden schneiden. */
final class CompassMath {
   private CompassMath() {
   }

   /** Startpunkt, Richtung (Laenge 1), Streuung der Partikel um die Gerade in Bloecken. */
   record Line(double[] p, double[] d, double spread, int n) {
      double[] at(double t) {
         return new double[]{p[0] + d[0] * t, p[1] + d[1] * t, p[2] + d[2] * t};
      }
   }

   /** Ziel, groesster Abstand zu einer der Geraden, geschaetzter Fehler in Bloecken. */
   record Fix(double[] pos, double gap, double error) {
   }

   static double dot(double[] a, double[] b) {
      return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
   }

   static double[] sub(double[] a, double[] b) {
      return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
   }

   static double len(double[] a) {
      return Math.sqrt(dot(a, a));
   }

   /** Ausgleichsgerade; Ausreisser (fremde Partikel) werden einmal aussortiert. null = nicht lesbar. */
   static Line fit(List<double[]> pts) {
      Line l = fitOnce(pts);
      if (l == null || l.spread() < 0.05) {
         return l;
      }
      double lim = Math.max(0.05, l.spread() * 1.5);
      List<double[]> keep = pts.stream().filter(q -> off(l, q) <= lim).toList();
      Line m = keep.size() >= 6 ? fitOnce(keep) : null;
      return m != null && m.spread() < l.spread() ? m : l;
   }

   private static Line fitOnce(List<double[]> pts) {
      int n = pts.size();
      if (n < 6) {
         return null;
      }
      double[] c = new double[3];
      for (double[] q : pts) {
         for (int i = 0; i < 3; i++) {
            c[i] += q[i] / n;
         }
      }
      double[][] m = new double[3][3];
      for (double[] q : pts) {
         double[] v = sub(q, c);
         for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
               m[i][j] += v[i] * v[j];
            }
         }
      }
      // Hauptachse per Potenzmethode, Start = Verbindung erster/letzter Punkt
      double[] d = sub(pts.get(n - 1), pts.get(0));
      if (len(d) < 1.0) {
         return null;
      }
      for (int k = 0; k < 60; k++) {
         double[] e = new double[]{dot(m[0], d), dot(m[1], d), dot(m[2], d)};
         double l = len(e);
         if (l < 1e-9) {
            return null;
         }
         d = new double[]{e[0] / l, e[1] / l, e[2] / l};
      }
      if (dot(d, sub(pts.get(n - 1), pts.get(0))) < 0) {
         d = new double[]{-d[0], -d[1], -d[2]};
      }
      Line l = new Line(c, d, 0, n);
      double s = 0;
      for (double[] q : pts) {
         double o = off(l, q);
         s += o * o;
      }
      return new Line(l.at(dot(sub(pts.get(0), c), d)), d, Math.sqrt(s / n), n);
   }

   static double off(Line l, double[] q) {
      double[] v = sub(q, l.p());
      double t = dot(v, l.d());
      return len(sub(v, new double[]{l.d()[0] * t, l.d()[1] * t, l.d()[2] * t}));
   }

   /** Punkt mit der kleinsten Summe der Abstandsquadrate zu allen Geraden. null = (fast) parallel oder Ziel hinter dem Spieler. */
   static Fix cross(List<Line> lines) {
      if (lines.size() < 2) {
         return null;
      }
      double[][] a = new double[3][3];
      double[] b = new double[3];
      double sin = 0;
      for (Line l : lines) {
         for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
               double v = (i == j ? 1 : 0) - l.d()[i] * l.d()[j];
               a[i][j] += v;
               b[i] += v * l.p()[j];
            }
         }
         for (Line o : lines) {
            double c = dot(l.d(), o.d());
            sin = Math.max(sin, Math.sqrt(Math.max(0, 1 - c * c)));
         }
      }
      if (sin < 0.02) { // unter gut 1 Grad ist der Schnitt nur noch Zufall
         return null;
      }
      double[] x = solve(a, b);
      if (x == null) {
         return null;
      }
      double gap = 0, far = 0, spread = 0.01;
      for (Line l : lines) {
         double t = dot(sub(x, l.p()), l.d());
         if (t < 0) {
            return null;
         }
         gap = Math.max(gap, off(l, x));
         far = Math.max(far, t);
         spread = Math.max(spread, l.spread());
      }
      return new Fix(x, gap, (gap + spread * far / 10.0) / sin);
   }

   private static double det(double[][] m) {
      return m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1]) - m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0])
         + m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0]);
   }

   private static double[] solve(double[][] a, double[] b) {
      double d = det(a);
      if (Math.abs(d) < 1e-9) {
         return null;
      }
      double[] x = new double[3];
      for (int k = 0; k < 3; k++) {
         double[][] m = new double[3][];
         for (int i = 0; i < 3; i++) {
            m[i] = a[i].clone();
            m[i][k] = b[i];
         }
         x[k] = det(m) / d;
      }
      return x;
   }

   /** Gebiet fuer den Kompass, "" = Nucleus (dort zeigt er nichts Brauchbares). */
   static String zone(double x, double y, double z) {
      if (y < 64) {
         return "MAGMA";
      }
      if (x > 462 && x < 564 && z > 461 && z < 565) {
         return "";
      }
      return x < 513 ? z < 513 ? "JUNGLE" : "GOBLIN" : z < 513 ? "MITHRIL" : "PRECURSOR";
   }

   /** Was der Kompass in diesem Gebiet sucht. */
   static String target(String zone, boolean jungleKey, boolean kingsScent) {
      return switch (zone) {
         case "JUNGLE" -> jungleKey ? "AMETHYST" : "ODAWA";
         case "MITHRIL" -> "JADE";
         case "GOBLIN" -> kingsScent ? "AMBER" : "KING";
         case "PRECURSOR" -> "SAPPHIRE";
         case "MAGMA" -> "TOPAZ";
         default -> "";
      };
   }
}
