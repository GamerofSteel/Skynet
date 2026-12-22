package net.skynet.qol;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Locale;

/** Rechner fuer Eingabe-Schilder: + - * x / ^ % ( ), Endungen k m b t, s = Stack (64). */
public final class CalcMath {
   private final String s;
   private int i;

   private CalcMath(String s) {
      this.s = s;
   }

   /** Ergebnis fuer das Schild oder null, wenn es keine Rechnung ist. */
   public static String solve(String in) {
      String t = in.trim().toLowerCase(Locale.ROOT).replace(" ", "").replace(",", "").replace("×", "*").replace("÷", "/");
      // eine blosse Zahl (auch "1.5m") versteht Hypixel selbst
      if (t.length() < 3 || t.length() > 60 || !t.matches("[0-9.kmbtsx*/+\\-^%()]+") || !t.matches(".*[0-9)kmbts%][x*/+\\-^(].*[0-9)kmbts%]") && !t.matches("[0-9.]+s")) {
         return null;
      }
      try {
         CalcMath c = new CalcMath(t);
         BigDecimal v = c.sum();
         if (c.i != t.length() || v.signum() < 0 || v.compareTo(new BigDecimal("1e15")) > 0) {
            return null;
         }
         return v.setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
      } catch (RuntimeException e) {
         return null;
      }
   }

   private char at() {
      return i < s.length() ? s.charAt(i) : 0;
   }

   private BigDecimal sum() {
      BigDecimal v = product();
      while (at() == '+' || at() == '-') {
         boolean plus = s.charAt(i++) == '+';
         int from = i;
         BigDecimal r = product();
         if (i - from > 1 && s.charAt(i - 1) == '%' && s.substring(from, i - 1).matches("[0-9.]+")) {
            r = v.multiply(r); // "1m+5%" = fuenf Prozent dazu
         }
         v = plus ? v.add(r) : v.subtract(r);
      }
      return v;
   }

   private BigDecimal product() {
      BigDecimal v = power();
      while (true) {
         char c = at();
         if (c == '*' || c == 'x') {
            i++;
            v = v.multiply(power(), MathContext.DECIMAL64);
         } else if (c == '/') {
            i++;
            v = v.divide(power(), MathContext.DECIMAL64);
         } else if (c == '(') {
            v = v.multiply(power(), MathContext.DECIMAL64);
         } else {
            return v;
         }
      }
   }

   private BigDecimal power() {
      BigDecimal v = value();
      if (at() == '^') {
         i++;
         int e = power().intValueExact();
         if (e > 64) {
            throw new ArithmeticException();
         }
         v = v.pow(e, MathContext.DECIMAL64);
      }
      return v;
   }

   private BigDecimal value() {
      if (at() == '-') {
         i++;
         return value().negate();
      }
      BigDecimal v;
      if (at() == '(') {
         i++;
         v = sum();
         if (at() != ')') {
            throw new ArithmeticException();
         }
         i++;
      } else {
         int from = i;
         while (Character.isDigit(at()) || at() == '.') {
            i++;
         }
         v = new BigDecimal(s.substring(from, i));
      }
      while (true) {
         String m = switch (at()) {
            case 'k' -> "1e3";
            case 'm' -> "1e6";
            case 'b' -> "1e9";
            case 't' -> "1e12";
            case 's' -> "64";
            case '%' -> "0.01";
            default -> null;
         };
         if (m == null) {
            return v;
         }
         i++;
         v = v.multiply(new BigDecimal(m));
      }
   }
}
