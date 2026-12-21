package net.skynet.common;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.skynet.money.Compact;

/**
 * Liest [Sacks]-Meldungen und verrechnet Kompaktiertes: „+5,957 Fig Log, +38 Enchanted Fig Log, -6,080 Fig Log“ sind
 * 38 × 160 umgewandelte Stämme, die abgezogen werden müssen. Entnahmen (Verkauf, Crafting) werden nicht abgezogen.
 */
public final class SackLedger {
   private static final Pattern LINE = Pattern.compile("^\\s*([+-])([\\d,]+)x?\\s+(.+?)\\s*(?:\\(.*\\))?\\s*$");
   private static final Pattern LAST = Pattern.compile("\\(Last (\\d+)s");
   /** Meldungen fassen bis zu 30 s zusammen */
   private static final long WINDOW = 45_000L;

   /** Eine Meldung: Zugänge und Abgänge je Item, Beginn des Zeitraums. */
   public record Msg(Map<String, Long> added, Map<String, Long> removed, long from, long at) {
      /** true, wenn der größere Teil des Zeitraums vor t liegt. */
      public boolean mostlyBefore(long t) {
         return (this.from + this.at) / 2L < t;
      }
   }

   private record Up(String item, long[] left, long at) {
   }

   /** Zuwächse im Inventar (Compactor legt Kompaktiertes dort ab, /gfs holt Items aus dem Sack) */
   private final ArrayDeque<Up> ups = new ArrayDeque<>();

   public void clear() {
      this.ups.clear();
   }

   public void up(String item, long n, long now) {
      this.ups.addLast(new Up(item, new long[]{n}, now));
      this.prune(now);
   }

   private void prune(long now) {
      while (!this.ups.isEmpty() && now - this.ups.peekFirst().at > WINDOW) {
         this.ups.removeFirst();
      }
   }

   /** Item-Name ohne Farbcodes; Edelsteine tragen ein Symbol davor (Font-Zeichen), das weg muss. */
   public static String name(String raw) {
      String n = Theme.strip(raw).replace('\u00A0', ' ').trim();
      return n.endsWith(" Gemstone") ? n.replaceFirst("^[^A-Za-z]+", "") : n;
   }

   /** null = keine [Sacks]-Meldung. */
   public static Msg read(Component msg, long now) {
      String plain = Theme.strip(msg.getString());
      if (!plain.contains("[Sacks]")) {
         return null;
      }
      List<String> hovers = new ArrayList<>();
      msg.visitUnbounded((Style st, String s) -> {
         if (st.getHoverEvent() instanceof HoverEvent.ShowText(Component v)) {
            String txt = v.getString();
            if (!hovers.contains(txt)) {
               hovers.add(txt);
            }
         }
         return Optional.empty();
      }, Style.EMPTY);
      return parse(plain, hovers, now);
   }

   static Msg parse(String plain, List<String> hovers, long now) {
      Map<String, Long> add = new LinkedHashMap<>();
      Map<String, Long> rem = new LinkedHashMap<>();
      for (String h : hovers) {
         for (String line : h.split("\n")) {
            Matcher m = LINE.matcher(Theme.strip(line).replace('\u00A0', ' '));
            if (m.matches()) {
               long n = Long.parseLong(m.group(2).replace(",", ""));
               (m.group(1).equals("+") ? add : rem).merge(name(m.group(3)), n, Long::sum);
            }
         }
      }
      Matcher l = LAST.matcher(plain);
      long secs = l.find() ? Long.parseLong(l.group(1)) : 30L;
      return new Msg(add, rem, now - secs * 1000L, now);
   }

   /** Wie viel von jedem Item abgezogen werden muss, weil es kompaktiert oder ins Inventar geholt wurde. */
   public Map<String, Long> spent(Msg m) {
      this.prune(m.at);
      Map<String, Long> out = new HashMap<>();
      for (Map.Entry<String, Long> r : m.removed.entrySet()) {
         String item = r.getKey();
         long left = r.getValue();
         long take = 0L;
         for (Map.Entry<String, Long> a : m.added.entrySet()) {
            take = Math.min(left, take + a.getValue() * Compact.ratio(item, a.getKey()));
         }
         for (Up u : this.ups) {
            long per = u.item.equals(item) ? 1L : Compact.ratio(item, u.item);
            if (per > 0L && take < left && u.left[0] > 0L) {
               long use = Math.min(u.left[0], (left - take + per - 1L) / per);
               u.left[0] -= use;
               take = Math.min(left, take + use * per);
            }
         }
         if (take > 0L) {
            out.put(item, take);
         }
      }
      return out;
   }
}
