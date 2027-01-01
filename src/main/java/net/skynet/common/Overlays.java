package net.skynet.common;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.qol.QolConfig;

/**
 * Liste aller SkyNet-Overlays für {@link OverlayScreen} (/skynet overlay).
 * Overlays mit eigener Position hängen über {@link View} dran. Alle anderen („frei“) zeichnen weiter an ihrer Standardstelle
 * und rahmen das mit {@link #begin}/{@link #end} ein; gespeichert wird nur der Versatz dazu in GUI-Pixeln.
 */
public final class Overlays {
   private static final Map<String, Entry> ALL = new LinkedHashMap<>();
   /** Bleiben länger stehen, nie verschobene Fenster weichen ihnen aus ({@link Spots}). */
   private static final java.util.Set<String> SOLID = java.util.Set.of("hollows_map", "hollows_timer", "hollows_divan", "music", "slayer_blaze", "slayer_vampire");

   private Overlays() {
   }

   /** Versatz eines freien Overlays zur Standardstelle (QolConfig). */
   public static final class Shift {
      public float x = 0.0F;
      public float y = 0.0F;
      public float scale = 1.0F;
      public boolean off = false;
   }

   /** Standardlage {x, y, w, h} in GUI-Pixeln und Zeichnung dafür; paint = null → Platzhalter-Kasten. */
   public record Part(int[] rect, Runnable paint) {
   }

   public interface View {
      /** Vorschau zeichnen, Lage {x, y, w, h} in GUI-Pixeln zurückgeben; null = gerade nichts zu zeigen. */
      int[] draw(GuiGraphicsExtractor g, Font f, int sw, int sh);

      void move(int x, int y, int sw, int sh);

      /** 0 = Größe nicht einstellbar */
      float scale();

      void scale(float s);

      void reset();

      void save();
   }

   public static final class Entry {
      public final String id;
      public final String title;
      public final String group;
      final String words;
      final BooleanSupplier on;
      final Consumer<Boolean> set;
      final View view;

      Entry(String id, String title, String group, String words, BooleanSupplier on, Consumer<Boolean> set, View view) {
         this.id = id;
         this.title = title;
         this.group = group;
         this.words = (title + " " + group + " " + words).toLowerCase(Locale.ROOT);
         this.on = on;
         this.set = set;
         this.view = view;
      }

      public String words() {
         return this.words;
      }

      boolean matches(String q) {
         for (String w : q.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
            if (!this.words.contains(w)) {
               return false;
            }
         }
         return true;
      }
   }

   public static List<Entry> all() {
      return new ArrayList<>(ALL.values());
   }

   public static void add(String id, String title, String group, String words, BooleanSupplier on, Consumer<Boolean> set, View view) {
      ALL.put(id, new Entry(id, title, group, words, on, set, view));
   }

   /** Fenster, das schon eine eigene gespeicherte Lage hat. */
   public static void box(HudBox b, String group, String words, BooleanSupplier on, Consumer<Boolean> set) {
      add(b.id, b.title, group, words, on, set, new View() {
         public int[] draw(GuiGraphicsExtractor g, Font f, int sw, int sh) {
            return b.draw(g, f, sw, sh, true);
         }

         public void move(int x, int y, int sw, int sh) {
            HudBox.Pos p = b.p();
            p.x = frac(x, sw);
            p.y = frac(y, sh);
         }

         public float scale() {
            return b.p().scale;
         }

         public void scale(float s) {
            b.p().scale = s;
         }

         public void reset() {
            HudBox.Pos p = b.p();
            p.x = -1.0F;
            p.y = -1.0F;
            p.scale = 1.0F;
         }

         public void save() {
            b.save.run();
         }
      });
   }

   /** Freies Overlay; on/set = null → eigener Schalter des Overlays. def.apply(sw, sh) liefert Standardlage und Vorschau. */
   public static void free(String id, String title, String group, String words, BooleanSupplier on, Consumer<Boolean> set,
      Drawer def) {
      BooleanSupplier get = () -> !shift(id).off && (on == null || on.getAsBoolean());
      Consumer<Boolean> put = v -> {
         edit(id).off = !v;
         if (v && set != null && on != null && !on.getAsBoolean()) {
            set.accept(true);
         }
         QolConfig.save();
      };
      add(id, title, group, words, get, put, new View() {
         public int[] draw(GuiGraphicsExtractor g, Font f, int sw, int sh) {
            Part p = def.part(g, f, sw, sh);
            if (p == null) {
               return null;
            }
            int[] d = p.rect();
            float sc = factor(id);
            float[] at = place(id, d[0], d[1], d[2], d[3], sw, sh);
            g.pose().pushMatrix();
            g.pose().translate(at[0], at[1]);
            g.pose().scale(sc, sc);
            g.pose().translate(-d[0], -d[1]);
            if (p.paint() != null) {
               p.paint().run();
            } else {
               Theme.box(g, d[0], d[1], d[2], d[3], Theme.alpha(Theme.CARD, 200), Theme.LINE2);
               String t = Theme.fit(f, title, d[2] - 6);
               g.text(f, t, d[0] + (d[2] - f.width(t)) / 2, d[1] + (d[3] - 8) / 2, Theme.TEXT, true);
            }
            g.pose().popMatrix();
            return new int[]{Math.round(at[0]), Math.round(at[1]), Math.round(d[2] * sc), Math.round(d[3] * sc)};
         }

         public void move(int x, int y, int sw, int sh) {
            Shift s = edit(id);
            if (s.x == 0.0F && s.y == 0.0F) {
               s.x = 0.01F; // gilt ab jetzt als verschoben, die Standardlage kann davon abhängen
            }
            Part p = def.part(null, Minecraft.getInstance().font, sw, sh);
            if (p != null) {
               s.x = x - p.rect()[0];
               s.y = y - p.rect()[1];
               if (s.x == 0.0F && s.y == 0.0F) {
                  s.x = 0.01F;
               }
            }
         }

         public float scale() {
            return factor(id);
         }

         public void scale(float v) {
            edit(id).scale = v;
         }

         public void reset() {
            Shift s = edit(id);
            s.x = 0.0F;
            s.y = 0.0F;
            s.scale = 1.0F;
         }

         public void save() {
            QolConfig.save();
         }
      });
   }

   /** g ist null, wenn nur die Lage gefragt ist; gezeichnet wird nur in {@link Part#paint}. */
   public interface Drawer {
      Part part(GuiGraphicsExtractor g, Font f, int sw, int sh);
   }

   /** Overlay mit eigener Lage als Anteil des (durch base geteilten) Schirms. */
   public static View view(Supplier<Float> base, DrawAt draw, BiFunction<Float, Float, Boolean> pos, Supplier<Float> scale, Consumer<Float> setScale,
      Runnable reset, Runnable save) {
      return new View() {
         public int[] draw(GuiGraphicsExtractor g, Font f, int sw, int sh) {
            float s = base.get();
            g.pose().pushMatrix();
            g.pose().scale(s, s);
            int[] r = draw.draw(g, f, (int)(sw / s), (int)(sh / s));
            g.pose().popMatrix();
            return r == null ? null : new int[]{Math.round(r[0] * s), Math.round(r[1] * s), Math.round(r[2] * s), Math.round(r[3] * s)};
         }

         public void move(int x, int y, int sw, int sh) {
            pos.apply(frac(x, sw), frac(y, sh));
         }

         public float scale() {
            return scale == null ? 0.0F : scale.get();
         }

         public void scale(float v) {
            if (setScale != null) {
               setScale.accept(v);
            }
         }

         public void reset() {
            reset.run();
         }

         public void save() {
            save.run();
         }
      };
   }

   public interface DrawAt {
      int[] draw(GuiGraphicsExtractor g, Font f, int vw, int vh);
   }

   static float frac(int v, int size) {
      return Math.max(0.0F, Math.min(1.0F, (float)v / Math.max(1, size)));
   }

   // ---------------- freie Overlays im Spiel ----------------

   private static final Shift NONE = new Shift();

   static Shift shift(String id) {
      Map<String, Shift> m = QolConfig.D.overlays;
      Shift s = m == null ? null : m.get(id);
      return s == null ? NONE : s;
   }

   private static Shift edit(String id) {
      if (QolConfig.D.overlays == null) {
         QolConfig.D.overlays = new LinkedHashMap<>();
      }
      return QolConfig.D.overlays.computeIfAbsent(id, k -> new Shift());
   }

   private static float factor(String id) {
      float s = shift(id).scale;
      return s >= 0.4F && s <= 3.0F ? s : 1.0F;
   }

   public static boolean moved(String id) {
      Shift s = shift(id);
      return s.x != 0.0F || s.y != 0.0F;
   }

   /** Der Editor zeigt seine eigene Vorschau, das echte HUD pausiert solange. */
   public static boolean editing() {
      return Minecraft.getInstance().gui.screen() instanceof OverlayScreen || net.skynet.qol.Gui.foreign(Minecraft.getInstance().gui.screen());
   }

   /** Linke obere Ecke auf dem Schirm; unverschoben bleibt die Standardstelle exakt erhalten. */
   static float[] place(String id, float x, float y, float w, float h, float sw, float sh) {
      Shift s = shift(id);
      float sc = factor(id);
      if (s.x == 0.0F && s.y == 0.0F && sc == 1.0F) {
         return new float[]{x, y};
      }
      return new float[]{Math.max(0.0F, Math.min(sw - w * sc, x + s.x)), Math.max(0.0F, Math.min(sh - h * sc, y + s.y))};
   }

   /**
    * Vor dem Zeichnen eines freien Overlays; true = zeichnen und danach {@link #end} aufrufen, false = ausgeblendet.
    * x, y, w, h = Standardlage, sw/sh = Schirm im selben Maßstab, base = schon gesetzte Skalierung.
    */
   public static boolean begin(GuiGraphicsExtractor g, String id, float base, float x, float y, float w, float h, float sw, float sh) {
      if (shift(id).off || editing()) {
         return false;
      }
      float sc = factor(id);
      float[] at = place(id, x * base, y * base, w * base, h * base, sw * base, sh * base);
      if (SOLID.contains(id)) {
         Spots.used(id, 0, new int[]{Math.round(at[0]), Math.round(at[1]), Math.round(w * base * sc), Math.round(h * base * sc)}, 1.0F);
      }
      g.pose().pushMatrix();
      g.pose().translate(at[0] / base, at[1] / base);
      g.pose().scale(sc, sc);
      g.pose().translate(-x, -y);
      return true;
   }

   /** Schirm-Koordinate (Maus) → Koordinate in einem Overlay, das mit denselben Werten durch {@link #begin} gezeichnet wurde. */
   public static double[] inside(String id, double mx, double my, float base, float x, float y, float w, float h, float sw, float sh) {
      float sc = factor(id);
      float[] at = place(id, x * base, y * base, w * base, h * base, sw * base, sh * base);
      return new double[]{(mx - at[0]) / (base * sc) + x, (my - at[1]) / (base * sc) + y};
   }

   public static void end(GuiGraphicsExtractor g) {
      g.pose().popMatrix();
   }
}
