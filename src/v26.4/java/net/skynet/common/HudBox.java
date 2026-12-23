package net.skynet.common;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Verschiebbares Info-Fenster: Skills als {@link HudCard}, Bazaar als Textzeilen im gleichen Rahmen.
 * Alle Fenster lassen sich gemeinsam in {@link HudMoveScreen} verschieben (Ziehen, Mausrad = Größe, R = Reset).
 */
public final class HudBox {
   /** Textfenster: Beginn der ersten Zeile und Höhe der Kopfzeile */
   private static final int TOP = 4;
   private static final int HEAD_LINE = 15;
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
   /** belegter Platz am Rand (GUI-Pixel), dem das Fenster auf seiner Standardposition ausweicht; gilt auf der eigenen Seite */
   public java.util.function.IntSupplier reserve;
   /** Session zurücksetzen; gesetzt = Fenster bekommt Pause- und Reset-Knopf, siehe {@link Sessions} */
   public Runnable reset;
   private static boolean mouse = false;
   private Function<Boolean, HudCard> card;
   private HudCard cardCache;
   private int keepW = 0;
   private long keepAt = 0L;
   private List<String> cache;
   private long cacheAt = 0L;
   private int[] lastRect;
   private List<String> lastLines = List.of();
   private long drawnAt = 0L;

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

   /** Fenster mit Kopf, Kacheln und Icons; card.apply(preview) liefert den Inhalt. */
   public static HudBox registerCard(String id, String title, int accent, float defX, float defY, Supplier<Pos> pos, Runnable save,
      BooleanSupplier visible, Function<Boolean, HudCard> card) {
      HudBox b = register(id, title, accent, defX, defY, pos, save, visible, p -> List.of());
      b.card = card;
      if (!mouse) {
         mouse = true;
         ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen instanceof ChatScreen) {
               ScreenEvents.afterExtract(screen).register((sc, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks(); net.skynet.Safe.run("hud buttons", () -> buttons(g, mx, my)); });
               ScreenMouseEvents.allowMouseClick(screen).register((sc, e) -> net.skynet.Safe.get("hud click",
                  () -> !click(e.x(), e.y(), net.skynet.compat.Mc.button(e)), true));
            }
         });
      }
      return b;
   }

   private HudCard card(boolean preview) {
      long now = System.currentTimeMillis();
      if (!preview && this.cardCache != null && now - this.cacheAt < 500L) {
         return this.cardCache;
      }
      HudCard c;
      try {
         c = this.card.apply(preview);
         if (!preview && Sessions.paused(this.id)) {
            c.held();
         }
      } catch (Throwable t) {
         c = new HudCard(this.title, null, this.accent).note("error");
      }
      if (!preview) {
         this.cardCache = c;
         this.cacheAt = now;
      }
      return c;
   }

   /** Breite erst nach 5 s wieder verkleinern, sonst springt das Fenster mit jeder Zahl. */
   private int steady(int w) {
      long now = System.currentTimeMillis();
      if (w >= this.keepW || now - this.keepAt > 5000L) {
         this.keepW = w;
         this.keepAt = now;
      }
      return this.keepW;
   }

   private int[] drawCard(GuiGraphicsExtractor g, Font f, int sw, int sh, boolean preview) {
      HudCard c = this.card(preview);
      int w = preview ? c.width(f) : this.steady(c.width(f));
      int h = c.height();
      int[] r = this.rect(sw, sh, w, h);
      int rank = preview ? 0 : this.settle(r, sw, sh);
      if (!preview) {
         this.lastRect = r;
         this.drawnAt = System.currentTimeMillis();
         Sessions.drawn(this.id, r[0], r[1], r[2], r[3], this.p().scale);
         Spots.used(this.id, rank, r, 1.0F);
      }
      float sc = this.p().scale;
      g.pose().pushMatrix();
      g.pose().translate(r[0], r[1]);
      g.pose().scale(sc, sc);
      c.draw(g, f, w, h);
      g.pose().popMatrix();
      return r;
   }

   /** {x, y, w, h} des Reset-Knopfs auf dem Schirm, null = Fenster nicht da. */
   int[] resetRect() {
      return Sessions.button(this.id, 1);
   }

   private static void buttons(GuiGraphicsExtractor g, int mx, int my) {
      Sessions.buttons(g, mx, my);
   }

   static boolean click(double mx, double my, int button) {
      if (!Sessions.click(mx, my, button)) {
         return false;
      }
      ALL.forEach(b -> b.cardCache = null);
      return true;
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
         return this.visible.getAsBoolean() || this.reset != null && Sessions.keep(this.id);
      } catch (Throwable t) {
         return false;
      }
   }

   public void render(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.gui.screen() instanceof HudMoveScreen || Overlays.editing() || !this.shown()) {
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
      if (this.card != null) {
         return this.drawCard(g, f, sw, sh, preview);
      }
      List<String> l = this.lines(preview);
      int w = 120;
      int h = TOP + 5;
      for (String s : l) {
         w = Math.max(w, f.width(s) + 16);
         h += s.isEmpty() ? 4 : h == TOP + 5 ? HEAD_LINE : 10;
      }
      int[] r = this.rect(sw, sh, w, h);
      int rank = preview ? 0 : this.settle(r, sw, sh);
      if (!preview) {
         this.lastRect = r;
         this.lastLines = l;
         Spots.used(this.id, rank, r, 1.0F);
         this.drawnAt = System.currentTimeMillis();
      }
      float sc = this.p().scale;
      g.pose().pushMatrix();
      g.pose().translate(r[0], r[1]);
      g.pose().scale(sc, sc);
      HudCard.frame(g, w, h, 15, this.accent);
      int y = TOP;
      for (String s : l) {
         if (s.isEmpty()) {
            g.fill(8, y + 1, w - 8, y + 2, 0x30FFFFFF);
            y += 4;
         } else {
            g.text(f, s, 8, y, -1, true);
            y += y == TOP ? HEAD_LINE : 10;
         }
      }
      g.pose().popMatrix();
      return r;
   }

   /** Index der Zeile unter der Maus (zuletzt gezeichneter Stand), -1 = keine. */
   public int lineAt(double mx, double my) {
      int[] r = this.lineRect(-1);
      if (r == null || mx < r[0] || mx >= r[0] + r[2] || my < r[1] || my >= r[1] + r[3]) {
         return -1;
      }
      for (int i = 0; i < this.lastLines.size(); i++) {
         int[] l = this.lineRect(i);
         if (my >= l[1] && my < l[1] + l[3]) {
            return i;
         }
      }
      return -1;
   }

   /** Lage einer Zeile auf dem Schirm {x, y, w, h}, i = -1 = ganzes Fenster, null = gerade nicht sichtbar. */
   public int[] lineRect(int i) {
      if (this.lastRect == null || System.currentTimeMillis() - this.drawnAt > 500L || i >= this.lastLines.size()) {
         return null;
      }
      if (i < 0) {
         return this.lastRect;
      }
      float sc = this.p().scale;
      int y = TOP - 1;
      for (int k = 0; k < i; k++) {
         y += this.lastLines.get(k).isEmpty() ? 4 : k == 0 ? HEAD_LINE : 10;
      }
      int h = this.lastLines.get(i).isEmpty() ? 4 : 10;
      int top = this.lastRect[1] + Math.round(y * sc);
      return new int[]{this.lastRect[0], top, this.lastRect[2], this.lastRect[1] + Math.round((y + h) * sc) - top};
   }

   /** Nie verschobene Fenster rücken neben oder unter andere; Rang für {@link Spots}, 0 = vom Spieler platziert. */
   private int settle(int[] r, int sw, int sh) {
      Pos p = this.p();
      if (p.x >= 0.0F || p.y >= 0.0F) {
         return 0;
      }
      int rank = ALL.indexOf(this) + 1;
      net.minecraft.client.gui.screens.Screen s = Minecraft.getInstance().gui.screen();
      boolean right = r[0] + r[2] / 2 > sw / 2;
      Spots.place(this.id, rank, r, sw, sh, s != null && !(s instanceof ChatScreen), System.currentTimeMillis(), () -> Spots.soft(right, sw, sh));
      return rank;
   }

   int[] rect(int sw, int sh, int w, int h) {
      Pos p = this.p();
      int rw = Math.round(w * p.scale);
      int rh = Math.round(h * p.scale);
      int x = Math.round((p.x < 0.0F ? this.defX : p.x) * sw);
      int y = Math.round((p.y < 0.0F ? this.defY : p.y) * sh);
      x = Math.max(0, Math.min(sw - rw, x));
      if (p.x < 0.0F && this.reserve != null) {
         int res = this.reserve.getAsInt();
         x = Math.max(0, this.defX < 0.5F ? Math.max(x, res) : Math.min(x, sw - rw - res));
      }
      y = Math.max(0, Math.min(sh - rh, y));
      return new int[]{x, y, rw, rh};
   }
}
