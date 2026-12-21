package net.skynet.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Unscharfe Suche ohne Minecraft: Tippfehler (vertauscht, fehlend, zu viel, falsch), halb getippte Wörter,
 * zusammengeschriebene Wörter („summoningeye“) und Stichwörter. Höher = besser, 0 = passt nicht.
 */
public final class Fuzzy {
   private Fuzzy() {
   }

   /** Kleinbuchstaben, ohne §-Farben, nur Buchstaben/Ziffern, einfache Leerzeichen. */
   public static String norm(String s) {
      if (s == null) {
         return "";
      }
      String t = s.replaceAll("§.", "").toLowerCase(Locale.ROOT)
         .replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss").replace("'", "");
      return t.replaceAll("[^a-z0-9]+", " ").trim();
   }

   static List<String> words(String n) {
      List<String> l = new ArrayList<>();
      for (String w : n.split(" ")) {
         if (!w.isEmpty()) {
            l.add(w);
         }
      }
      return l;
   }

   /** Wörter plus je zwei Nachbarn zusammengeschrieben, damit „summoningeye“ und „summoning eye“ beide passen. */
   static List<String> forms(String n) {
      List<String> w = words(n);
      List<String> l = new ArrayList<>(w);
      for (int i = 0; i + 1 < w.size(); i++) {
         l.add(w.get(i) + w.get(i + 1));
      }
      return l;
   }

   /** Optimal-String-Alignment-Abstand (Levenshtein + Vertauschen), bricht über max ab. */
   static int dist(String a, String b, int max) {
      int n = a.length();
      int m = b.length();
      if (Math.abs(n - m) > max) {
         return max + 1;
      }
      int[] p2 = new int[m + 1];
      int[] p = new int[m + 1];
      int[] c = new int[m + 1];
      for (int j = 0; j <= m; j++) {
         p[j] = j;
      }
      for (int i = 1; i <= n; i++) {
         c[0] = i;
         int best = c[0];
         for (int j = 1; j <= m; j++) {
            int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
            int v = Math.min(Math.min(p[j] + 1, c[j - 1] + 1), p[j - 1] + cost);
            if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
               v = Math.min(v, p2[j - 2] + 1);
            }
            c[j] = v;
            best = Math.min(best, v);
         }
         if (best > max) {
            return max + 1;
         }
         int[] t = p2;
         p2 = p;
         p = c;
         c = t;
      }
      return p[m];
   }

   /** Erlaubte Tippfehler je Wortlänge. */
   static int tolerance(int len) {
      return len <= 2 ? 0 : len <= 4 ? 1 : len <= 7 ? 2 : 3;
   }

   /** Wie gut ein Suchwort zu einem Wort passt (0..1). */
   static double word(String q, String w) {
      if (w.equals(q)) {
         return 1.0;
      }
      if (w.startsWith(q)) {
         return q.length() >= 2 || w.length() <= 3 ? 0.9 : 0.55;
      }
      if (q.length() >= 3 && w.contains(q)) {
         return 0.7;
      }
      int tol = tolerance(q.length());
      if (tol == 0) {
         return 0.0;
      }
      int d = dist(q, w, tol);
      if (d <= tol) {
         return 0.86 - 0.12 * d;
      }
      // halb getippt mit Fehler: „summni“ → „summoning“
      if (w.length() > q.length() + 1) {
         int dp = dist(q, w.substring(0, q.length()), tol);
         if (dp <= Math.max(1, tol - 1)) {
            return 0.74 - 0.12 * dp;
         }
      }
      return 0.0;
   }

   private static double best(String q, List<String> ws) {
      double b = 0.0;
      for (String w : ws) {
         b = Math.max(b, word(q, w));
         if (b >= 1.0) {
            break;
         }
      }
      return b;
   }

   /** Passt die Suche zu Titel und Stichwörtern? Alle Texte vorher mit {@link #norm} normalisieren. */
   public static double score(String query, String title, String keys) {
      List<String> qs = words(query);
      if (qs.isEmpty()) {
         return 0.0;
      }
      List<String> tw = forms(title);
      List<String> kw = forms(keys);
      double sum = 0.0;
      int miss = 0;
      for (String q : qs) {
         double b = Math.max(best(q, tw), best(q, kw) * 0.82);
         if (b <= 0.0) {
            miss++;
         }
         sum += b;
      }
      // ein Wort darf fehlen, wenn es mehrere sind („wie heißt nochmal summoning eye“)
      if (miss > 0 && (qs.size() < 3 || miss * 2 > qs.size())) {
         return 0.0;
      }
      double s = sum / qs.size() - 0.25 * miss / qs.size();
      String joined = query.replace(" ", "");
      if (title.equals(query)) {
         s += 0.5;
      } else if (title.startsWith(query)) {
         s += 0.3;
      } else if (title.contains(query) || title.replace(" ", "").contains(joined)) {
         s += 0.15;
      }
      return s;
   }
}
