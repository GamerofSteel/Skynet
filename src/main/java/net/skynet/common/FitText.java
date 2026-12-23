package net.skynet.common;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;

/** Zu lange Texte: in SkyNet-Menüs laufen sie langsam durch, damit man alles lesen kann; überall sonst endet der Text mit „…“. */
public final class FitText {
   private static final long HOLD = 3500L;
   private static final long STEP = 110L;
   private static final long END = 2000L;
   private static final Map<String, List<String>> CACHE = new LinkedHashMap<>(64, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, List<String>> e) {
         return this.size() > 300;
      }
   };
   private static final Weak screen = new Weak();
   private static long since;

   private FitText() {
   }

   public static String cut(Font f, String s, int w) {
      Screen now = Minecraft.getInstance().gui.screen();
      if (!screen.is(now)) {
         screen.set(now);
         since = System.currentTimeMillis();
      }
      if (now == null || w < 30 || !now.getClass().getName().startsWith("net.skynet.")) {
         return end(f, s, w);
      }
      List<String> steps = CACHE.computeIfAbsent(w + "|" + s, k -> steps(f, s, w));
      long t = (System.currentTimeMillis() - since) % (HOLD + END + steps.size() * STEP);
      return steps.get((int)Math.max(0L, Math.min(steps.size() - 1L, (t - HOLD) / STEP)));
   }

   private static String end(Font f, String s, int w) {
      while (!s.isEmpty() && f.width(s + "…") > w) {
         s = s.substring(0, s.length() - 1);
      }
      return s + "…";
   }

   /** Alle Ausschnitte vom Anfang bis zum Ende; Farbcodes vor dem Ausschnitt bleiben erhalten. */
   private static List<String> steps(Font f, String s, int w) {
      List<String> out = new ArrayList<>();
      String code = "";
      int i = 0;
      while (i < s.length()) {
         if (s.charAt(i) == '§' && i + 1 < s.length()) {
            char c = Character.toLowerCase(s.charAt(i + 1));
            code = (c >= 'k' && c <= 'o' ? code : "") + s.substring(i, i + 2);
            i += 2;
            continue;
         }
         String rest = code + s.substring(i);
         if (f.width(rest) <= w) {
            out.add(rest);
            break;
         }
         out.add(end(f, rest, w));
         i += Character.charCount(s.codePointAt(i));
      }
      if (out.isEmpty()) {
         out.add("");
      }
      return out;
   }
}