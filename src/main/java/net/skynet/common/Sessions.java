package net.skynet.common;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Pause und Reset für alle Sessions (Mining, Farming, Foraging, Fishing, Slayer, Zealots, Diana, Money).
 * Die Zähler fragen {@link #paused}; Knöpfe erscheinen am Fenster, solange der Chat offen ist, und unten im jeweiligen Menü.
 */
public final class Sessions {
   /** Fenster einer Session, wie es zuletzt gezeichnet wurde */
   private static final class Win {
      final String title;
      final int accent;
      final Runnable reset;
      int[] rect;
      float scale = 1.0F;
      long at;

      Win(String title, int accent, Runnable reset) {
         this.title = title;
         this.accent = accent;
         this.reset = reset;
      }

      boolean shown() {
         return this.rect != null && System.currentTimeMillis() - this.at < 500L;
      }
   }

   private static final Map<String, Win> WINS = new LinkedHashMap<>();
   /** Pausen je Session: {von, bis}, bis = MAX_VALUE solange sie läuft */
   private static final Map<String, List<long[]>> PAUSES = new HashMap<>();
   private static final Map<String, Consumer<Boolean>> LISTEN = new HashMap<>();
   public static KeyMapping pauseKey;
   public static KeyMapping resetKey;

   private Sessions() {
   }

   public static void register(String id, String title, int accent, Runnable reset) {
      WINS.put(id, new Win(title, accent, reset));
   }

   /** Wird bei Pause (true) und Weiter (false) gerufen, nicht beim Zurücksetzen. */
   public static void listen(String id, Consumer<Boolean> l) {
      LISTEN.put(id, l);
   }

   public static boolean known(String id) {
      return id != null && WINS.containsKey(id);
   }

   private static long[] open(String id) {
      List<long[]> l = PAUSES.get(id);
      long[] p = l == null || l.isEmpty() ? null : l.get(l.size() - 1);
      return p != null && p[1] == Long.MAX_VALUE ? p : null;
   }

   public static synchronized boolean paused(String id) {
      return open(id) != null;
   }

   /** Lag dieser Zeitpunkt in einer Pause? (für Meldungen, die gebündelt später kommen) */
   public static synchronized boolean skipped(String id, long t) {
      for (long[] p : PAUSES.getOrDefault(id, List.of())) {
         if (t >= p[0] && t < p[1]) {
            return true;
         }
      }
      return false;
   }

   /** Pausiert und noch auf derselben Insel: das Fenster bleibt stehen, damit man es wieder starten kann. */
   public static synchronized boolean keep(String id) {
      long[] p = open(id);
      return p != null && p[0] >= World.levelAt();
   }

   public static void toggle(String id) {
      boolean now;
      synchronized (Sessions.class) {
         long[] p = open(id);
         now = p == null;
         if (now) {
            PAUSES.computeIfAbsent(id, k -> new ArrayList<>()).add(new long[]{System.currentTimeMillis(), Long.MAX_VALUE});
         } else {
            p[1] = System.currentTimeMillis();
         }
      }
      Consumer<Boolean> l = LISTEN.get(id);
      if (l != null) {
         l.accept(now);
      }
   }

   /** Neue Session: läuft wieder und vergisst alte Pausen. Rufen die Zähler in ihrem Reset selbst. */
   public static synchronized void clear(String id) {
      PAUSES.remove(id);
      DropLog.SESSION.remove(id);
   }

   public static void reset(String id) {
      Win w = WINS.get(id);
      if (w != null) {
         w.reset.run();
      }
   }

   private static String title(String id) {
      Win w = WINS.get(id);
      return w == null ? id : w.title;
   }

   // ---------------- Fenster ----------------

   /** Jedes Mal beim Zeichnen melden (GUI-Koordinaten). */
   public static void drawn(String id, int x, int y, int w, int h, float scale) {
      Spots.used(id, 0, new int[]{x, y, w, h}, 1.0F);
      Win o = WINS.get(id);
      if (o != null) {
         o.rect = new int[]{x, y, w, h};
         o.scale = Math.max(0.5F, scale);
         o.at = System.currentTimeMillis();
      }
   }

   static String label(String id, int button) {
      return button == 1 ? "↺ Reset" : paused(id) ? "Resume" : "Pause";
   }

   /** {x, y, w, h} eines Knopfs (0 = Pause, 1 = Reset) über dem Fenster, ganz oben darunter; null = Fenster nicht da. */
   public static int[] button(String id, int button) {
      Win o = WINS.get(id);
      if (o == null || !o.shown()) {
         return null;
      }
      Font f = Minecraft.getInstance().font;
      int h = Math.round(11 * o.scale);
      int w1 = Math.round((f.width(label(id, 1)) + 6) * o.scale);
      int w0 = Math.round((Math.max(f.width("Pause"), f.width("Resume")) + 6) * o.scale);
      int gap = Math.round(3 * o.scale);
      int y = o.rect[1] >= h + 1 ? o.rect[1] - h - 1 : o.rect[1] + o.rect[3] + 1;
      int right = Math.max(w0 + gap + w1, o.rect[0] + o.rect[2]);
      return button == 1 ? new int[]{right - w1, y, w1, h} : new int[]{right - w1 - gap - w0, y, w0, h};
   }

   private static boolean in(int[] r, double mx, double my) {
      return r != null && mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
   }

   static void buttons(GuiGraphicsExtractor g, int mx, int my) {
      Font f = Minecraft.getInstance().font;
      for (Map.Entry<String, Win> e : WINS.entrySet()) {
         pace(g, f, e.getKey(), e.getValue());
         for (int b = 0; b < 2; b++) {
            int[] r = button(e.getKey(), b);
            if (r == null) {
               continue;
            }
            boolean hot = in(r, mx, my);
            boolean go = b == 0 && paused(e.getKey());
            float sc = e.getValue().scale;
            String s = label(e.getKey(), b);
            int w = Math.round(r[2] / sc);
            g.pose().pushMatrix();
            g.pose().translate(r[0], r[1]);
            g.pose().scale(sc, sc);
            Theme.round(g, 0, 0, w, 11, hot ? e.getValue().accent : go ? 0xFF2F7D46 : 0xFF2A3346);
            g.text(f, s, (w - f.width(s)) / 2, 2, hot ? 0xFF10141E : 0xFFF2F5FA, !hot);
            g.pose().popMatrix();
         }
      }
   }

   /** Links über dem Fenster: laufende Session gegen den eigenen Schnitt (nur mit offenem Chat) */
   private static void pace(GuiGraphicsExtractor g, Font f, String id, Win w) {
      double p = History.pace(id);
      int[] b = button(id, 0);
      if (b == null || Double.isNaN(p)) {
         return;
      }
      String s = (p >= 0.0 ? "▲ " : "▼ ") + Math.round(Math.abs(p)) + "% vs. average";
      int tw = Math.round((f.width(s) + 6) * w.scale);
      if (w.rect[0] + tw + 2 > b[0]) {
         s = (p >= 0.0 ? "▲ " : "▼ ") + Math.round(Math.abs(p)) + "%";
         tw = Math.round((f.width(s) + 6) * w.scale);
         if (w.rect[0] + tw + 2 > b[0]) {
            return;
         }
      }
      g.pose().pushMatrix();
      g.pose().translate(w.rect[0], b[1]);
      g.pose().scale(w.scale, w.scale);
      Theme.round(g, 0, 0, f.width(s) + 6, 11, 0xE010141E);
      g.text(f, s, 3, 2, p >= 0.0 ? 0xFF55FF8A : 0xFFFF7A6A, false);
      g.pose().popMatrix();
   }

   static boolean click(double mx, double my, int button) {
      if (button != 0) {
         return false;
      }
      // zuletzt gezeichnet = oben, das bekommt den Klick
      List<String> ids = new ArrayList<>(WINS.keySet());
      for (int i = ids.size() - 1; i >= 0; i--) {
         String id = ids.get(i);
         if (in(button(id, 1), mx, my)) {
            reset(id);
            return true;
         }
         if (in(button(id, 0), mx, my)) {
            toggle(id);
            Fx.sound("ui.button.click", 1.0F, 0.4F);
            return true;
         }
      }
      return false;
   }

   // ---------------- Tasten ----------------

   private static boolean ready = false;

   /** Einmal nach dem Start: alle Zähler anmelden. */
   static void init() {
      for (HudBox b : HudBox.ALL) {
         if (b.reset != null) {
            register(b.id, b.title, b.accent, () -> b.reset.run());
         }
      }
      register("slayer", "Slayer", 0xFFE5484D, net.skynet.slayer.Session::reset);
      register("zealot", "Zealots", 0xFFFFC020, net.skynet.slayer.ZealotTracker::resetSession);
      register("diana", "Diana", 0xFF3DD68C, net.skynet.diana.Stats::reset);
      register("money", "Money", 0xFFFFB627, net.skynet.money.Tracker::resetSession);
   }

   public static void tick() {
      if (!ready) {
         ready = true;
         init();
      }
      History.tick();
      while (pauseKey != null && pauseKey.consumeClick()) {
         pauseShown();
      }
      while (resetKey != null && resetKey.consumeClick()) {
         resetShown();
      }
   }

   private static List<String> shown() {
      List<String> l = new ArrayList<>();
      WINS.forEach((id, w) -> {
         if (w.shown()) {
            l.add(id);
         }
      });
      return l;
   }

   /** Alle sichtbaren Sessions pausieren; ist schon eine pausiert, laufen alle pausierten weiter. */
   public static void pauseShown() {
      List<String> all = new ArrayList<>(WINS.keySet());
      all.removeIf(id -> !paused(id));
      boolean resume = !all.isEmpty();
      List<String> l = resume ? all : shown();
      if (l.isEmpty()) {
         Fx.msg("§6[SkyNet]", "§7No session window on screen");
         return;
      }
      l.forEach(Sessions::toggle);
      Fx.msg("§6[SkyNet]", (resume ? "§aSession resumed: §f" : "§eSession paused: §f") + names(l));
   }

   public static void resetShown() {
      List<String> l = shown();
      if (l.isEmpty()) {
         Fx.msg("§6[SkyNet]", "§7No session window on screen");
         return;
      }
      l.forEach(Sessions::reset);
      Fx.msg("§6[SkyNet]", "§7Session reset: §f" + names(l));
   }

   private static String names(List<String> l) {
      return String.join(", ", l.stream().map(Sessions::title).toList());
   }
}
