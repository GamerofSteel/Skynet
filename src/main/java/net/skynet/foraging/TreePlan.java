package net.skynet.foraging;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reine Rechenlogik (ohne Minecraft-Klassen): welche Stämme ein Schlag mitnimmt und in welcher Reihenfolge ein Baum am
 * schnellsten weg ist. Sweep breitet sich per Breitensuche über alle 26 Nachbarn aus.
 */
final class TreePlan {
   enum Kind {
      FIG("Fig"), MANGROVE("Mangrove"), HELIX("Helix"), PLAIN("Tree");

      final String label;

      Kind(String label) {
         this.label = label;
      }
   }

   /** Teile des Baums; bei Helix TRUNK = beige, BRANCH = rot. */
   static final byte TRUNK = 0, BRANCH = 1, ROOT = 2;
   /** Nötiger Sweep für 1, 2, 3 … Stämme pro Schlag. */
   private static final int[] FIG = {7, 9, 11, 16, 21, 26, 34, 42, 50, 62, 74, 86, 102, 118, 134, 154, 174, 194, 214, 234};
   private static final int[] MANGROVE = {50, 55, 60, 75, 90, 105, 130, 155, 180, 230, 280, 330, 405, 480, 555, 655, 755, 855, 955, 1055};
   private static final int[] HELIX = {150, 160, 170, 200, 230, 260, 320, 380, 440, 540, 640, 740, 890, 1040, 1190, 1390, 1590, 1790, 1990, 2190};
   static final int PLAIN_MAX = 36;
   static final double WRONG_STYLE = 0.5;
   /** Zielen + Serverantwort je Schlag, Sekunden (geschätzt). */
   private static final double AIM = 0.25;
   /** Falscher Stil nur, wenn es nicht anders geht (Sekunden Aufschlag). */
   private static final double STYLE = 0.6;
   /** Ab so vielen Stämmen übereinander gilt eine Säule als Hauptstamm. */
   private static final int TRUNK_RUN = 4;

   private TreePlan() {
   }

   static int[] table(Kind k) {
      return switch (k) {
         case FIG -> FIG;
         case MANGROVE -> MANGROVE;
         case HELIX -> HELIX;
         case PLAIN -> null;
      };
   }

   /** Stämme pro Schlag, mindestens der getroffene Block. */
   static int logs(Kind k, double sweep) {
      int[] t = table(k);
      if (t == null) {
         return (int)Math.max(1, Math.min(PLAIN_MAX, 1 + Math.floor(sweep)));
      }
      int n = 0;
      while (n < t.length && sweep >= t[n]) {
         n++;
      }
      return Math.max(1, n);
   }

   /** Sweep, ab dem ein weiterer Stamm mitkommt, -1 = schon am Maximum. */
   static int nextAt(Kind k, double sweep) {
      int[] t = table(k);
      if (t == null) {
         return sweep >= PLAIN_MAX - 1 ? -1 : (int)Math.floor(sweep) + 1;
      }
      for (int i = 1; i < t.length; i++) {
         if (sweep < t[i]) {
            return t[i];
         }
      }
      return -1;
   }

   static double toughness(Kind k, byte part) {
      return switch (k) {
         case FIG -> part == BRANCH ? 5 : 10;
         case MANGROVE -> part == BRANCH ? 25 : 50;
         case HELIX -> 150;
         case PLAIN -> 0;
      };
   }

   static double seconds(Kind k, byte part, double sweep) {
      return AIM + toughness(k, part) / (1.1 * Math.max(1.0, sweep));
   }

   /** Reihenfolge der Technik: 0 = zuerst. */
   static int rank(Kind k, byte part) {
      return switch (k) {
         case FIG, HELIX -> part == TRUNK ? 0 : 1;
         case MANGROVE -> part == BRANCH ? 0 : part == TRUNK ? 1 : 2;
         case PLAIN -> 0;
      };
   }

   static String part(Kind k, byte part) {
      return switch (k) {
         case HELIX -> part == TRUNK ? "beige logs" : "red logs";
         case PLAIN -> "any log";
         default -> part == TRUNK ? "trunk" : part == BRANCH ? "branches" : "roots";
      };
   }

   static String technique(Kind k) {
      return switch (k) {
         case FIG -> "trunk → branches";
         case MANGROVE -> "branches → trunk → roots";
         case HELIX -> "beige logs → red logs";
         case PLAIN -> "any order";
      };
   }

   static long key(int x, int y, int z) {
      return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | (y & 0xFFFL);
   }

   /** Unveränderliche Momentaufnahme eines Baums. */
   static final class Tree {
      final Kind kind;
      final int n;
      final int[] x, y, z;
      final byte[] part;
      /** Nachbarn in Sweep-Reihenfolge (x, y, z je -1..1). */
      final int[][] nb;
      /** Von außen erreichbar (mindestens eine Seite frei). */
      final boolean[] open;
      final int[][] faces;
      final Map<Long, Integer> index = new HashMap<>();

      /** pos: {x, y, z}; red: nur Helix; open: freie Seite laut Welt (null = aus den Nachbarn ableiten); before: Baum vor dem Hacken, dessen Einteilung gilt. */
      Tree(Kind kind, List<int[]> pos, boolean[] red, boolean[] open, Tree before) {
         this.kind = kind;
         this.n = pos.size();
         this.x = new int[this.n];
         this.y = new int[this.n];
         this.z = new int[this.n];
         this.part = new byte[this.n];
         this.nb = new int[this.n][];
         this.faces = new int[this.n][];
         this.open = new boolean[this.n];
         for (int i = 0; i < this.n; i++) {
            int[] p = pos.get(i);
            this.x[i] = p[0];
            this.y[i] = p[1];
            this.z[i] = p[2];
            this.index.put(key(p[0], p[1], p[2]), i);
         }
         int[] buf = new int[26];
         int[] fb = new int[6];
         for (int i = 0; i < this.n; i++) {
            int c = 0;
            int f = 0;
            for (int dx = -1; dx <= 1; dx++) {
               for (int dy = -1; dy <= 1; dy++) {
                  for (int dz = -1; dz <= 1; dz++) {
                     if (dx == 0 && dy == 0 && dz == 0) {
                        continue;
                     }
                     int j = this.at(this.x[i] + dx, this.y[i] + dy, this.z[i] + dz);
                     if (j < 0) {
                        continue;
                     }
                     if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 1) {
                        fb[f++] = j;
                     }
                     // Helix: Sweep bleibt in derselben Farbe
                     if (kind != Kind.HELIX || red == null || red[i] == red[j]) {
                        buf[c++] = j;
                     }
                  }
               }
            }
            this.nb[i] = Arrays.copyOf(buf, c);
            this.faces[i] = Arrays.copyOf(fb, f);
            this.open[i] = open == null ? f < 6 : open[i];
         }
         if (before != null) {
            for (int i = 0; i < this.n; i++) {
               int j = before.at(this.x[i], this.y[i], this.z[i]);
               this.part[i] = j < 0 ? BRANCH : before.part[j];
            }
         } else {
            this.parts(red);
         }
      }

      int at(int x, int y, int z) {
         return this.index.getOrDefault(key(x, y, z), -1);
      }

      /** Hypixel kennzeichnet Stamm/Äste nicht im Block: lange senkrechte Säulen = Stamm, Rest = Äste bzw. Wurzeln. */
      private void parts(boolean[] red) {
         if (this.kind == Kind.PLAIN) {
            return;
         }
         if (this.kind == Kind.HELIX) {
            for (int i = 0; i < this.n; i++) {
               this.part[i] = red != null && red[i] ? BRANCH : TRUNK;
            }
            return;
         }
         int trunkLow = Integer.MAX_VALUE;
         int trunks = 0;
         for (int i = 0; i < this.n; i++) {
            int run = 1;
            for (int d = 1; run < TRUNK_RUN && this.at(this.x[i], this.y[i] + d, this.z[i]) >= 0; d++) {
               run++;
            }
            for (int d = 1; run < TRUNK_RUN && this.at(this.x[i], this.y[i] - d, this.z[i]) >= 0; d++) {
               run++;
            }
            if (run >= TRUNK_RUN) {
               this.part[i] = TRUNK;
               trunks++;
               trunkLow = Math.min(trunkLow, this.y[i]);
            } else {
               this.part[i] = BRANCH;
            }
         }
         if (this.kind == Kind.MANGROVE && trunks > 0) {
            for (int i = 0; i < this.n; i++) {
               if (this.part[i] == BRANCH && this.y[i] <= trunkLow + 2) {
                  this.part[i] = ROOT;
               }
            }
         }
      }
   }

   /** Was ein Schlag auf start mitnimmt, in Sweep-Reihenfolge. */
   static int[] spread(Tree t, boolean[] alive, int start, int max) {
      int[] q = new int[Math.min(max, t.n)];
      boolean[] seen = new boolean[t.n];
      int head = 0;
      int tail = 0;
      q[tail++] = start;
      seen[start] = true;
      while (head < tail && tail < q.length) {
         for (int j : t.nb[q[head++]]) {
            if (alive[j] && !seen[j]) {
               seen[j] = true;
               q[tail++] = j;
               if (tail == q.length) {
                  break;
               }
            }
         }
      }
      return tail == q.length ? q : Arrays.copyOf(q, tail);
   }

   /** Niedrigster Technik-Rang, der noch steht; MAX_VALUE = Baum weg. */
   static int phase(Tree t, boolean[] alive) {
      int r = Integer.MAX_VALUE;
      for (int i = 0; i < t.n && r > 0; i++) {
         if (alive[i]) {
            r = Math.min(r, rank(t.kind, t.part[i]));
         }
      }
      return r;
   }

   record Step(int block, int[] logs, boolean wrongStyle) {
   }

   /** steps: die nächsten Schläge; hits/seconds: Schätzung bis der Baum weg ist. */
   record Plan(List<Step> steps, int hits, double seconds) {
   }

   private record State(boolean[] alive, List<Step> steps, double cost, double total, int hits) {
   }

   /**
    * Strahlsuche über die nächsten depth Schläge; der Rest wird über die Bruchstücke geschätzt (jedes Stück braucht
    * aufgerundet Größe / Stämme-pro-Schlag Schläge). access: Zusatz-Sekunden, um einen Block jetzt zu treffen
    * (Infinity = kommt für den ersten Schlag nicht in Frage).
    */
   static Plan solve(Tree t, double sweep, double[] access, int depth) {
      if (t.n == 0) {
         return null;
      }
      boolean[] all = new boolean[t.n];
      Arrays.fill(all, true);
      List<State> beam = List.of(new State(all, List.of(), 0.0, 0.0, 0));
      State best = null;
      int cap = Math.max(8, Math.min(48, 150_000 / t.n));
      for (int d = 0; d < depth; d++) {
         List<State> next = new ArrayList<>();
         for (State s : beam) {
            int phase = phase(t, s.alive);
            if (phase == Integer.MAX_VALUE) {
               next.add(s);
               continue;
            }
            for (int i : candidates(t, s.alive, phase, d == 0 ? access : null, cap)) {
               boolean wrong = rank(t.kind, t.part[i]) > phase;
               double sw = wrong ? sweep * WRONG_STYLE : sweep;
               int[] hit = spread(t, s.alive, i, logs(t.kind, sw));
               boolean[] left = s.alive.clone();
               for (int j : hit) {
                  left[j] = false;
               }
               double way = access == null ? 0.0 : d == 0 ? access[i] : Double.isInfinite(access[i]) ? 0.5 : Math.max(0.0, access[i]) * 0.5;
               double cost = s.cost + way + seconds(t.kind, t.part[i], sw) + (wrong ? STYLE : 0.0);
               double[] rest = rest(t, left, sweep);
               List<Step> steps = new ArrayList<>(s.steps);
               steps.add(new Step(i, hit, wrong));
               next.add(new State(left, steps, cost, cost + rest[0], steps.size() + (int)rest[1]));
            }
         }
         if (next.isEmpty()) {
            break;
         }
         next.sort((a, b) -> Double.compare(a.total, b.total));
         beam = List.copyOf(next.subList(0, Math.min(8, next.size())));
         State top = beam.get(0);
         // tiefere Suche ist genauer als die Schätzung, darum gilt immer die letzte Stufe
         best = top;
         if (top.hits == top.steps.size()) {
            break;
         }
      }
      return best == null ? null : new Plan(best.steps, best.hits, best.total);
   }

   /** Erster Schlag: alles Treffbare. Spätere Schläge: gleichmäßige Auswahl der passenden Technik-Stufe. */
   private static int[] candidates(Tree t, boolean[] alive, int phase, double[] access, int cap) {
      int[] c = new int[t.n];
      int n = 0;
      for (int i = 0; i < t.n; i++) {
         if (!alive[i] || !open(t, alive, i)) {
            continue;
         }
         if (access != null ? !Double.isInfinite(access[i]) : rank(t.kind, t.part[i]) == phase) {
            c[n++] = i;
         }
      }
      if (n == 0 && access == null) {
         // Technik-Stufe komplett eingebaut: dann irgendein freier Block
         for (int i = 0; i < t.n; i++) {
            if (alive[i] && open(t, alive, i)) {
               c[n++] = i;
            }
         }
      }
      int max = access != null ? cap * 4 : cap;
      if (n <= max) {
         return Arrays.copyOf(c, n);
      }
      int[] out = new int[max];
      for (int i = 0; i < max; i++) {
         out[i] = c[(int)((long)i * n / max)];
      }
      return out;
   }

   private static boolean open(Tree t, boolean[] alive, int i) {
      if (t.open[i]) {
         return true;
      }
      for (int j : t.faces[i]) {
         if (!alive[j]) {
            return true;
         }
      }
      return false;
   }

   /** {Sekunden, Schläge} für alles, was noch steht. */
   private static double[] rest(Tree t, boolean[] alive, double sweep) {
      int k = logs(t.kind, sweep);
      boolean[] seen = new boolean[t.n];
      int[] q = new int[t.n];
      double sec = 0.0;
      int hits = 0;
      for (int i = 0; i < t.n; i++) {
         if (!alive[i] || seen[i]) {
            continue;
         }
         int head = 0;
         int tail = 0;
         double tough = 0.0;
         q[tail++] = i;
         seen[i] = true;
         while (head < tail) {
            int b = q[head++];
            tough += seconds(t.kind, t.part[b], sweep);
            for (int j : t.nb[b]) {
               if (alive[j] && !seen[j]) {
                  seen[j] = true;
                  q[tail++] = j;
               }
            }
         }
         int h = (tail + k - 1) / k;
         hits += h;
         // kleiner Aufschlag je Bruchstück: neu hinlaufen/zielen; feiner Anteil zieht volle Schläge vor
         sec += h * (tough / tail) + 0.1 + 0.01 * tail / k;
      }
      return new double[]{sec, hits};
   }
}
