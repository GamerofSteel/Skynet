package net.skynet;

import java.util.Locale;
import net.minecraft.client.Minecraft;

public final class Fmt {
   private Fmt() {
   }

   public static boolean de() {
      Minecraft mc = Minecraft.getInstance();
      return false; // Mod komplett auf Englisch
   }

   public static String tr(String de, String en) {
      return de() ? de : en;
   }

   private static Locale loc() {
      return de() ? Locale.GERMANY : Locale.US;
   }

   private static String dec(double x) {
      double a = Math.abs(x);
      return String.format(loc(), a < 10.0 ? "%.2f" : (a < 100.0 ? "%.1f" : "%.0f"), x);
   }

   public static String coins(double v) {
      if (!Double.isNaN(v) && !Double.isInfinite(v)) {
         double a = Math.abs(v);
         if (a >= 1.0E9) {
            return dec(v / 1.0E9) + "B";
         } else if (a >= 1000000.0) {
            return dec(v / 1000000.0) + "M";
         } else if (a >= 1000.0) {
            return dec(v / 1000.0) + "k";
         } else {
            return a < 10.0 && a != Math.rint(a) ? String.format(loc(), "%.1f", v) : String.format(loc(), "%,.0f", v);
         }
      } else {
         return "–";
      }
   }

   public static String signed(double v) {
      return Double.isNaN(v) ? "–" : (v >= 0.0 ? "+" : "") + coins(v);
   }

   public static String pct(double v) {
      return !Double.isNaN(v) && !Double.isInfinite(v) ? String.format(loc(), Math.abs(v) >= 100.0 ? "%+.0f%%" : "%+.1f%%", v) : "–";
   }

   public static String num(double v) {
      return String.format(loc(), "%,.0f", v);
   }

   public static double parseCoins(String s) {
      if (s == null) {
         return Double.NaN;
      }

      s = s.trim().toLowerCase(Locale.ROOT).replace(" ", "").replace(",", ".");
      if (s.isEmpty()) {
         return Double.NaN;
      }

      double mul = 1.0;
      char last = s.charAt(s.length() - 1);
      if (last == 'k') {
         mul = 1000.0;
      } else if (last == 'm') {
         mul = 1000000.0;
      } else if (last == 'b') {
         mul = 1.0E9;
      }

      if (mul != 1.0) {
         s = s.substring(0, s.length() - 1);
      }

      try {
         return Double.parseDouble(s) * mul;
      } catch (NumberFormatException e) {
         return Double.NaN;
      }
   }

   public static String dur(long ms) {
      long s = Math.max(0L, ms / 1000L);
      long d = s / 86400L;
      long h = s % 86400L / 3600L;
      long m = s % 3600L / 60L;
      if (d > 0L) {
         return d + (de() ? " T " : " d ") + h + " h";
      } else if (h > 0L) {
         return h + " h " + m + " min";
      } else {
         return m > 0L ? m + " min" : s + " s";
      }
   }

   public static String stripColor(String s) {
      return s == null ? "" : s.replaceAll("§.", "");
   }
}
