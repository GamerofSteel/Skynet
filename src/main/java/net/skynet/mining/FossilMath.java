package net.skynet.mining;

import java.util.ArrayList;
import java.util.List;

/** Fossil Excavator ohne Minecraft: welche Fossilien passen noch, wo lohnt sich der naechste Meissel. Feld 9x6, zeilenweise. */
final class FossilMath {
   static final int W = 9, H = 6;
   static final byte UNKNOWN = 0, EMPTY = 1, HIT = 2;

   record Place(String name, int size, int[] cells) {
   }

   /** Chance je Feld (0..1), beste Felder, moegliche Lagen, Name (null = mehrere), kleinste/groesste Zahl fehlender Teile. */
   record Result(double[] chance, int best, int places, String name, int minLeft, int maxLeft) {
   }

   private static final List<Place> ALL = new ArrayList<>();

   private FossilMath() {
   }

   // Lagen: n = normal, r/u/l = 90/180/270 Grad, grossgeschrieben = vorher gespiegelt
   static {
      add("Claw", "nuRU", ".#....", "####..", ".##.#.", ".#.#.#", "..#.#.");
      add("Tusk", "nruL", "....#", ".#..#", "#...#", ".#.#.", "..#..");
      add("Ugly", "nrul", "..##..", ".####.", "######", ".####.");
      add("Helix", "nruL", "#####", "#...#", "#.#.#", "#.###");
      add("Webbed", "nN", "...#...", "#..#..#", ".#.#.#.", "..###..");
      add("Footprint", "nrul", "#.#.#", "#.#.#", ".###.", ".###.", "..#..");
      add("Clubbed", "nuNU", "......##", ".#....##", "#....#..", ".####...");
      add("Spine", "nrul", "..##..", ".####.", "######");
   }

   private static void add(String name, String turns, String... rows) {
      java.util.Set<String> seen = new java.util.HashSet<>();
      for (char t : turns.toCharArray()) {
         String[] g = Character.isUpperCase(t) ? flip(rows) : rows;
         int n = "nrul".indexOf(Character.toLowerCase(t));
         for (int i = 0; i < n; i++) {
            g = turn(g);
         }
         if (seen.add(String.join("/", g))) {
            place(name, g);
         }
      }
   }

   /** Zeilen in umgekehrter Reihenfolge */
   static String[] flip(String[] g) {
      String[] o = new String[g.length];
      for (int i = 0; i < g.length; i++) {
         o[i] = g[g.length - 1 - i];
      }
      return o;
   }

   /** 90 Grad im Uhrzeigersinn */
   static String[] turn(String[] g) {
      String[] o = new String[g[0].length()];
      for (int x = 0; x < o.length; x++) {
         StringBuilder s = new StringBuilder();
         for (int y = g.length - 1; y >= 0; y--) {
            s.append(g[y].charAt(x));
         }
         o[x] = s.toString();
      }
      return o;
   }

   private static void place(String name, String[] g) {
      for (int oy = 0; oy + g.length <= H; oy++) {
         for (int ox = 0; ox + g[0].length() <= W; ox++) {
            List<Integer> c = new ArrayList<>();
            for (int y = 0; y < g.length; y++) {
               for (int x = 0; x < g[0].length(); x++) {
                  if (g[y].charAt(x) == '#') {
                     c.add((oy + y) * W + ox + x);
                  }
               }
            }
            ALL.add(new Place(name, c.size(), c.stream().mapToInt(Integer::intValue).toArray()));
         }
      }
   }

   static List<Place> all() {
      return ALL;
   }

   /** @param percent "Fossil Excavation Progress" oder -1; verraet die Groesse des Fossils */
   static Result solve(byte[] grid, double percent) {
      int hits = 0;
      for (byte b : grid) {
         hits += b == HIT ? 1 : 0;
      }
      List<Place> ok = fitting(grid, hits, percent);
      if (ok.isEmpty() && percent > 0) {
         ok = fitting(grid, hits, -1);
      }
      double[] ch = new double[W * H];
      String name = ok.isEmpty() ? null : ok.get(0).name();
      int min = 99, max = 0;
      for (Place p : ok) {
         for (int c : p.cells()) {
            if (grid[c] == UNKNOWN) {
               ch[c]++;
            }
         }
         if (name != null && !name.equals(p.name())) {
            name = null;
         }
         min = Math.min(min, p.size() - hits);
         max = Math.max(max, p.size() - hits);
      }
      int best = -1;
      for (int i = 0; i < ch.length; i++) {
         ch[i] /= Math.max(1, ok.size());
         if (ch[i] > 0 && (best < 0 || ch[i] > ch[best])) {
            best = i;
         }
      }
      return new Result(ch, best, ok.size(), name, ok.isEmpty() ? 0 : min, max);
   }

   private static List<Place> fitting(byte[] grid, int hits, double percent) {
      List<Place> ok = new ArrayList<>();
      for (Place p : ALL) {
         // der Wert wird abgeschnitten oder gerundet angezeigt, z. B. 6,2 fuer 6,25
         if (percent > 0 && hits > 0 && Math.abs(hits * 100.0 / p.size() - percent) > 0.11) {
            continue;
         }
         int in = 0;
         boolean fits = true;
         for (int c : p.cells()) {
            if (grid[c] == EMPTY) {
               fits = false;
               break;
            }
            in += grid[c] == HIT ? 1 : 0;
         }
         if (fits && in == hits) {
            ok.add(p);
         }
      }
      return ok;
   }
}
