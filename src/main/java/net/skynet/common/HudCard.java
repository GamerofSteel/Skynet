package net.skynet.common;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.skynet.qol.BarArt;

/**
 * Inhalt eines Skill-Fensters (Mining, Farming, Fishing, Foraging, Commissions): Kopf mit Icon und Status,
 * Kacheln mit Symbolen, Zeilen mit Item-Icons und Balken. Gezeichnet wird über {@link HudBox}.
 */
public final class HudCard {
   /** Pixel-Symbole, 7×7: '#' Farbe, '+' heller, 'o' dunkler. */
   public enum Glyph {
      /** Hypixels Sweep-Symbol (U+E023) */
      SWEEP(".##....", "#......", "#####..", ".#####.", "..#####", "......#", "....##."),
      COIN("..+##..", ".+###o.", "+##o##o", "+##o##o", "+##o##o", ".###oo.", "..ooo.."),
      GEM("..+#o..", ".++##o.", "+++##oo", "#######", ".+###o.", "..+#o..", "...#..."),
      POWDER("...+...", "..+#...", ".+###..", ".####o.", "+#####o", "######o", ".###oo."),
      CLOCK("..###..", ".#.#.#.", "#..#..#", "#..##.#", "#.....#", ".#...#.", "..###.."),
      FISH("..###.#", ".+#####", "+#o####", "#######", ".######", "..###.#", "......."),
      LEAF("...###.", ".+####.", "+####o.", "+###o#.", "###o##.", ".#o##..", "#......"),
      BUG("#.....#", ".#.#.#.", "..###..", "#+###o#", ".+###o.", "#+###o#", "..###..");

      final String[] px;

      Glyph(String... px) {
         this.px = px;
      }

      public void draw(GuiGraphicsExtractor g, int x, int y, int scale, int col) {
         int hi = BarArt.mix(col, 0xFFFFFFFF, 0.45F);
         int lo = BarArt.mix(col, 0xFF000000, 0.35F);
         for (int pass = 0; pass < 2; pass++) {
            for (int r = 0; r < this.px.length; r++) {
               String s = this.px[r];
               int i = 0;
               while (i < s.length()) {
                  char c = s.charAt(i);
                  int j = i + 1;
                  while (j < s.length() && s.charAt(j) == c) {
                     j++;
                  }
                  if (c != '.') {
                     int x0 = x + i * scale;
                     int y0 = y + r * scale;
                     int w = (j - i) * scale;
                     if (pass == 0) {
                        net.skynet.gui.Boxes.add(x0 + 1, y0 + 1, x0 + w + 1, y0 + scale + 1, 0x90000000);
                     } else {
                        net.skynet.gui.Boxes.add(x0, y0, x0 + w, y0 + scale, c == '+' ? hi : c == 'o' ? lo : col);
                     }
                  }
                  i = j;
               }
            }
         }
         net.skynet.gui.Boxes.flush(g);
      }
   }

   private static final int PAD = 6;
   private static final int HEAD = 25;
   private static final int WHITE = 0xFFF2F5FA;
   private static final int GREY = 0xFF8D99AE;
   public static final int GOLD = 0xFFFFC83D;
   public static final int GREEN = 0xFF5BE37D;
   public static final int RED = 0xFFFF6B6B;
   /** Farbe von Sweep auf Hypixel, für dunklen Grund aufgehellt */
   public static final int SWEEP = 0xFF35C759;

   /** Icon = Glyph oder ItemStack (null = keins). */
   private record Tile(Object icon, String value, String label, int color) {
   }

   private interface Block {
      int height();

      int width(Font f);

      void draw(GuiGraphicsExtractor g, Font f, int x, int y, int w);
   }

   private final String title;
   private final ItemStack icon;
   private final int accent;
   private String sub = "";
   private Boolean live;
   private final List<Block> blocks = new ArrayList<>();

   public HudCard(String title, ItemStack icon, int accent) {
      this.title = title;
      this.icon = icon;
      this.accent = accent;
   }

   /** Item aus dem SkyBlock-Datensatz, sonst das Vanilla-Item. */
   public static ItemStack item(String id, Item fallback) {
      ItemStack st = null;
      try {
         st = SbItems.forId(id);
      } catch (Throwable ignored) {
      }
      return st == null || st.isEmpty() ? Chrome.stack(fallback) : st;
   }

   /** Bild aus dem Netz (wird einmal geladen und gespeichert), bis dahin ein Punkt. */
   private record Web(String id) {
   }

   /** Icon zum Item-Namen: Original-Item, sonst Bild über die SkyBlock-ID. Nie null, damit die Namen bündig stehen. */
   public static Object named(String name) {
      try {
         ItemStack st = SbItems.forName(name);
         if (st != null && !st.isEmpty()) {
            return st;
         }
         String id = ItemData.idOf(name, null);
         if (id != null && !id.isEmpty()) {
            st = SbItems.forId(id);
            return st != null && !st.isEmpty() ? st : new Web(id);
         }
      } catch (Throwable ignored) {
      }
      return new Web("");
   }

   public HudCard sub(String s) {
      this.sub = s;
      return this;
   }

   private boolean held;

   /** von Hand pausiert */
   public HudCard held() {
      this.live = false;
      this.held = true;
      return this;
   }

   public HudCard live(boolean b) {
      this.live = b;
      return this;
   }

   /** Zwei Kacheln nebeneinander. */
   public HudCard tiles(Object i1, String v1, String l1, int c1, Object i2, String v2, String l2, int c2) {
      Tile a = new Tile(i1, v1, l1, c1);
      Tile b = new Tile(i2, v2, l2, c2);
      this.blocks.add(new Block() {
         public int height() {
            return 27;
         }

         public int width(Font f) {
            return 2 * Math.max(tileWidth(f, a), tileWidth(f, b)) + 4;
         }

         public void draw(GuiGraphicsExtractor g, Font f, int x, int y, int w) {
            int tw = (w - 4) / 2;
            tile(g, f, a, x, y, tw);
            tile(g, f, b, x + w - tw, y, tw);
         }
      });
      return this;
   }

   private static int tileWidth(Font f, Tile t) {
      return 22 + Math.max(f.width("§l" + t.value), f.width(t.label));
   }

   private static void tile(GuiGraphicsExtractor g, Font f, Tile t, int x, int y, int w) {
      panel(g, x, y, w, 24, t.color);
      icon(g, t.icon, x + 5, y + 6, 12, t.color);
      g.text(f, "§l" + t.value, x + 20, y + 4, t.color, true);
      g.text(f, t.label, x + 20, y + 14, GREY, false);
   }

   /** Breite Kachel mit großem Symbol, Text rechts und optionalem Balken (frac < 0 = keiner). */
   public HudCard wide(Glyph gl, String value, String label, String right, String rightLabel, double frac, int col) {
      this.blocks.add(new Block() {
         public int height() {
            return frac < 0.0 ? 27 : 32;
         }

         public int width(Font f) {
            return 26 + Math.max(f.width("§l" + value), f.width(label)) + 12 + Math.max(f.width(right), f.width(rightLabel)) + 6;
         }

         public void draw(GuiGraphicsExtractor g, Font f, int x, int y, int w) {
            panel(g, x, y, w, this.height() - 3, col);
            gl.draw(g, x + 5, y + 5, 2, col);
            g.text(f, "§l" + value, x + 24, y + 4, WHITE, true);
            g.text(f, label, x + 24, y + 14, col, false);
            g.text(f, right, x + w - 6 - f.width(right), y + 4, WHITE, true);
            g.text(f, rightLabel, x + w - 6 - f.width(rightLabel), y + 14, GREY, false);
            if (frac >= 0.0) {
               bar(g, x + 5, y + 25, w - 10, frac, col);
            }
         }
      });
      return this;
   }

   /** Zeile: Icon, Name (grau dahinter: Anzahl), Wert rechts. */
   public HudCard row(Object icon, String name, int nameColor, String count, String right, int rightColor) {
      this.blocks.add(new Block() {
         public int height() {
            return 13;
         }

         public int width(Font f) {
            return (icon == null ? 0 : 15) + f.width(name) + (count.isEmpty() ? 0 : 4 + f.width(count)) + (right.isEmpty() ? 0 : 10 + f.width(right));
         }

         public void draw(GuiGraphicsExtractor g, Font f, int x, int y, int w) {
            int tx = x;
            if (icon != null) {
               HudCard.icon(g, icon, x, y, 12, nameColor);
               tx += 15;
            }
            g.text(f, name, tx, y + 2, nameColor, true);
            if (!count.isEmpty()) {
               g.text(f, count, tx + f.width(name) + 4, y + 2, GREY, false);
            }
            if (!right.isEmpty()) {
               g.text(f, right, x + w - f.width(right), y + 2, rightColor, true);
            }
         }
      });
      return this;
   }

   /** Zeile mit Fortschrittsbalken darunter. */
   public HudCard progress(String name, String right, double frac, int col) {
      this.blocks.add(new Block() {
         public int height() {
            return 17;
         }

         public int width(Font f) {
            return f.width(name) + 12 + f.width(right);
         }

         public void draw(GuiGraphicsExtractor g, Font f, int x, int y, int w) {
            g.text(f, name, x, y + 1, WHITE, true);
            g.text(f, right, x + w - f.width(right), y + 1, col, true);
            bar(g, x, y + 11, w, frac, col);
         }
      });
      return this;
   }

   /** Überschrift mit Linie. */
   public HudCard section(String s) {
      this.blocks.add(new Block() {
         public int height() {
            return 13;
         }

         public int width(Font f) {
            return f.width(s) + 30;
         }

         public void draw(GuiGraphicsExtractor g, Font f, int x, int y, int w) {
            g.text(f, s, x, y + 2, GREY, false);
            int lx = x + f.width(s) + 5;
            g.fill(lx, y + 6, x + w, y + 7, 0x28FFFFFF);
         }
      });
      return this;
   }

   /** Farbiger Hinweis (Warnung, „Reel in“ …). */
   public HudCard banner(String s, int col) {
      this.blocks.add(new Block() {
         public int height() {
            return 16;
         }

         public int width(Font f) {
            return f.width("§l" + s) + 14;
         }

         public void draw(GuiGraphicsExtractor g, Font f, int x, int y, int w) {
            BarArt.rrect(g, x, y, w, 13, 2, BarArt.alpha(col, 0x48), BarArt.alpha(col, 0x28));
            g.fill(x, y + 2, x + 2, y + 11, col);
            g.text(f, "§l" + s, x + (w - f.width("§l" + s)) / 2 + 1, y + 3, col, true);
         }
      });
      return this;
   }

   public HudCard note(String s) {
      this.blocks.add(new Block() {
         public int height() {
            return 11;
         }

         public int width(Font f) {
            return f.width(s);
         }

         public void draw(GuiGraphicsExtractor g, Font f, int x, int y, int w) {
            g.text(f, s, x, y + 1, GREY, false);
         }
      });
      return this;
   }

   // ---- Zeichnen ----

   public static void icon(GuiGraphicsExtractor g, Object o, int x, int y, int size, int col) {
      if (o instanceof Glyph gl) {
         gl.draw(g, x + (size - 7) / 2, y + (size - 7) / 2, 1, col);
      } else if (o instanceof ItemStack st && !st.isEmpty()) {
         ItemTex.fitItem(g, st, x, y, size);
      } else if (o instanceof Web(String id) && (id.isEmpty() || !WebIcons.tryDraw(g, id, x, y, size))) {
         g.fill(x + size / 2 - 1, y + size / 2 - 1, x + size / 2 + 1, y + size / 2 + 1, GREY);
      }
   }

   private static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int col) {
      BarArt.rrect(net.skynet.gui.Boxes::add, x, y, w, h, 3, BarArt.mix(0xFF2A3346, col, 0.18F), 0xFF1C2332);
      BarArt.rrect(g, x + 1, y + 1, w - 2, h - 2, 2, BarArt.mix(0xFF1D2433, col, 0.07F), 0xFF151A26);
   }

   private static void bar(GuiGraphicsExtractor g, int x, int y, int w, double frac, int col) {
      net.skynet.gui.Boxes.add(x, y, x + w, y + 3, 0xFF0A0D14);
      int fw = (int)Math.round(w * Math.max(0.0, Math.min(1.0, frac)));
      if (fw > 0) {
         net.skynet.gui.Boxes.add(x, y, x + fw, y + 3, col);
         net.skynet.gui.Boxes.add(x, y, x + fw, y + 1, BarArt.mix(col, 0xFFFFFFFF, 0.4F));
      }
      net.skynet.gui.Boxes.flush(g);
   }

   /** Deckender Rahmen aller Info-Fenster; head = Höhe des farbigen Kopfes. */
   static void frame(GuiGraphicsExtractor g, int w, int h, int head, int accent) {
      BarArt.Px px = net.skynet.gui.Boxes::add;
      BarArt.rrect(px, 1, 2, w, h, 5, 0x50000000);
      BarArt.rrect(px, 0, 0, w, h, 5, BarArt.mix(accent, 0xFFFFFFFF, 0.15F), BarArt.mix(accent, 0xFF10141E, 0.55F), BarArt.mix(accent, 0xFF10141E, 0.75F));
      BarArt.rrect(px, 1, 1, w - 2, h - 2, 4, 0xFF141926, 0xFF0D111A);
      if (head > 2) {
         net.skynet.gui.Boxes.add(3, 1, w - 3, head, BarArt.alpha(accent, 0x50), BarArt.alpha(accent, 0x10));
         net.skynet.gui.Boxes.add(5, head, w - 5, head + 1, BarArt.alpha(accent, 0x90));
      }
      net.skynet.gui.Boxes.flush(g);
   }

   int width(Font f) {
      int w = 30 + Math.max(f.width("§l" + this.title) + (this.live == null ? 0 : 52), f.width(this.sub) + 56) + PAD;
      for (Block b : this.blocks) {
         w = Math.max(w, b.width(f) + 2 * PAD);
      }
      return Math.max(160, w + 1 & ~1);
   }

   int height() {
      int h = HEAD + 5;
      for (Block b : this.blocks) {
         h += b.height();
      }
      return h + 3;
   }

   void draw(GuiGraphicsExtractor g, Font f, int w, int h) {
      frame(g, w, h, HEAD, this.accent);
      if (this.icon != null && !this.icon.isEmpty()) {
         ItemTex.fitItem(g, this.icon, 6, 4, 18);
      }
      int tx = 29;
      g.text(f, "§l" + this.title, tx, this.sub.isEmpty() ? 9 : 4, BarArt.mix(this.accent, 0xFFFFFFFF, 0.35F), true);
      if (!this.sub.isEmpty()) {
         g.text(f, this.sub, tx, 14, 0xFFB4BECF, true);
      }
      if (this.live != null) {
         String s = this.live ? "LIVE" : "PAUSED";
         int c = this.live ? GREEN : this.held ? GOLD : GREY;
         int sw = f.width(s);
         int x = w - PAD - sw;
         float p = this.live ? (float)(0.55 + 0.45 * Math.sin(System.currentTimeMillis() / 300.0)) : 1.0F;
         BarArt.rrect(g, x - 6, 6, 4, 4, 1, BarArt.alpha(c, (int)(255 * Math.max(0.25F, p))));
         g.text(f, s, x, 4, c, true);
      }
      int y = HEAD + 5;
      for (Block b : this.blocks) {
         b.draw(g, f, PAD, y, w - 2 * PAD);
         y += b.height();
      }
   }
}
