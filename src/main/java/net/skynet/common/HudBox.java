package net.skynet.common;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Transparentes, verschiebbares Info-Fenster (Mining, Farming, Fishing …).
 * Alle Fenster lassen sich gemeinsam in {@link HudMoveScreen} verschieben (Ziehen, Mausrad = Größe, R = Reset).
 */
public final class HudBox {
   public static final List<HudBox> ALL = new ArrayList<>();

   /** Gespeicherte Lage: Anteil der Bildschirmbreite/-höhe, -1 = Standard. */
   public static final class Pos {
      public float x = -1.0F;
      public float y = -1.0F;
      public float scale = 1.0F;
   }

   public final String id;
   public final String title;
   final Supplier<Pos> pos;
   final Runnable save;
   final Function<Boolean, List<String>> lines;
   final BooleanSupplier visible;
   final int accent;
   final float defX;
   final float defY;
   private List<String> cache;
   private long cacheAt = 0L;

   private HudBox(String id, String title, int accent, float defX, float defY, Supplier<Pos> pos, Runnable save, BooleanSupplier visible,
      Function<Boolean, List<String>> lines) {
      this.id = id;
      this.title = title;
      this.accent = accent;
      this.defX = defX;
      this.defY = defY;
      this.pos = pos;
      this.save = save;
      this.visible = visible;
      this.lines = lines;
   }

   /** lines.apply(preview) liefert die Zeilen; "" = Trennlinie. */
   public static HudBox register(String id, String title, int accent, float defX, float defY, Supplier<Pos> pos, Runnable save,
      BooleanSupplier visible, Function<Boolean, List<String>> lines) {
      HudBox b = new HudBox(id, title, accent, defX, defY, pos, save, visible, lines);
      ALL.removeIf(o -> o.id.equals(id));
      ALL.add(b);
      return b;
   }

   Pos p() {
      Pos p = this.pos.get();
      if (p.scale < 0.5F || p.scale > 3.0F) {
         p.scale = 1.0F;
      }
      return p;
   }

   public boolean shown() {
      try {
         return this.visible.getAsBoolean();
      } catch (Throwable t) {
         return false;
      }
   }

   public void render(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.gui.screen() instanceof HudMoveScreen || !this.shown()) {
         return;
      }
      this.draw(g, mc.font, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), false);
   }

   List<String> lines(boolean preview) {
      long now = System.currentTimeMillis();
      if (!preview && this.cache != null && now - this.cacheAt < 1000L) {
         return this.cache;
      }
      List<String> l;
      try {
         l = this.lines.apply(preview);
      } catch (Throwable t) {
         l = List.of("§c" + this.title + ": error");
      }
      if (!preview) {
         this.cache = l;
         this.cacheAt = now;
      }
      return l;
   }

   /** Zeichnet das Fenster, gibt {x, y, w, h} (GUI-Koordinaten) zurück. */
   public int[] draw(GuiGraphicsExtractor g, Font f, int sw, int sh, boolean preview) {
      List<String> l = this.lines(preview);
      int w = 120;
      int h = 6;
      for (String s : l) {
         w = Math.max(w, f.width(s) + 10);
         h += s.isEmpty() ? 4 : 10;
      }
      int[] r = this.rect(sw, sh, w, h);
      float sc = this.p().scale;
      g.pose().pushMatrix();
      g.pose().translate(r[0], r[1]);
      g.pose().scale(sc, sc);
      g.fill(0, 0, w, h, 0x78101418);
      g.fill(0, 0, 2, h, Theme.alpha(this.accent, 0xC0));
      int y = 4;
      for (String s : l) {
         if (s.isEmpty()) {
            g.fill(6, y + 1, w - 6, y + 2, 0x30FFFFFF);
            y += 4;
         } else {
            g.text(f, s, 6, y, -1, true);
            y += 10;
         }
      }
      g.pose().popMatrix();
      return r;
   }

   int[] rect(int sw, int sh, int w, int h) {
      Pos p = this.p();
      int rw = Math.round(w * p.scale);
      int rh = Math.round(h * p.scale);
      int x = Math.round((p.x < 0.0F ? this.defX : p.x) * sw);
      int y = Math.round((p.y < 0.0F ? this.defY : p.y) * sh);
      x = Math.max(0, Math.min(sw - rw, x));
      y = Math.max(0, Math.min(sh - rh, y));
      return new int[]{x, y, rw, rh};
   }
}
