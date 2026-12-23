package net.skynet.slayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.skynet.gui.Boxes;

/**
 * Slayer-Deko ohne Figuren/Köpfe: ein Effekt je Slayer, der am Kasten hängt (Schleim-/Bluttropfen, Netz,
 * Krallenrisse + Pfotenspur, Partikel, Flammen). full=false (Boss-Leiste): nur der Grundeffekt.
 */
public final class Deco {
   private Deco() {
   }

   private static final String[] WEB = {
      "WWWWWWWWWW", ".W..W...W.", "..W.W..W..", "...WWWW...", "W..WW.....", ".WWW......", "..W.......", ".W........", "W........."
   };

   public static void draw(GuiGraphicsExtractor g, SlayerType t, int w, int h, boolean full) {
      if (t == null || !Config.D.hudDeco) {
         return;
      }
      long now = System.currentTimeMillis();
      // Nur EIN Tierchen: sitzt auf der Boss-Leiste (oben, HP/XP), sonst auf dem Quest-Kasten
      boolean creature = !full || now - barAt > 250L;
      if (!full) {
         barAt = now;
      }
      if (creature) {
         try {
            switch (t) {
               case TARANTULA -> spider(g, w, now);
               case SVEN -> wolfPeek(g, w, now);
               case VOIDGLOOM -> enderman(g, w, now);
               case RIFTSTALKER -> fangs(g, w, now);
               default -> {
               }
            }
         } catch (Throwable ex) {
            // Deko optional
         }
         Boxes.flush(g);
      }
      switch (t) {
         case REVENANT -> drips(g, w, h, now, 0xFF7CFF3A, 0xFF2A8A18, true);
         case TARANTULA -> {
            if (full) {
               mirror(g, WEB, w - 11, 1, 0x70E0E0E0);
            }
         }
         case VOIDGLOOM -> particles(g, w, h, now, 0xFFC86BFF);
         case INFERNO -> flames(g, w, now);
         case SVEN -> sven(g, w, h, now, full);
         case RIFTSTALKER -> drips(g, w, h, now, 0xFFE0203A, 0xFF7A0010, true);
         default -> {
         }
      }
      Boxes.flush(g);
      // Keine schwebenden Köpfe/Figuren mehr (User-Wunsch): nur Effekte, die am Kasten selbst hängen.
   }

   /**
    * Sven: Krallenrisse über die rechte obere Ecke (alle ~7 s ein frischer Hieb mit Aufblitzen, danach Narbe)
    * und Pfotenabdrücke, die unter dem Kasten entlanglaufen und verblassen.
    */
   private static void sven(GuiGraphicsExtractor g, int w, int h, long now, boolean full) {
      long period = 7000L;
      double p = (now % period) / (double)period;
      double grow = Math.min(1.0, p * period / 160.0);
      int flash = p * period < 260 ? (int)(255 * (1 - p * period / 260.0)) : 0;
      int scar = (int)(210 - 90 * p);
      int len = 16;
      for (int k = 0; k < 3; k++) {
         int x0 = w - 6 - k * 5;
         int y0 = -5 + k;
         int n = (int)(len * grow) - k;
         for (int i = 0; i < n; i++) {
            int x = x0 - i * 2 / 3 - i / 3;
            int y = y0 + i;
            double taper = Math.sin(Math.PI * i / Math.max(1, len - k));
            Boxes.add(x - 1, y, x + 2, y + 1, withA(0xFF2A0404, (int)(scar * taper)));
            Boxes.add(x, y, x + 1, y + 1, withA(0xFFB81E1E, (int)(scar * taper)));
            if (taper > 0.5) {
               Boxes.add(x + 1, y, x + 2, y + 1, withA(0xFFFF9A8A, (int)(scar * 0.6 * taper)));
            }
            if (flash > 0) {
               Boxes.add(x - 2, y - 1, x + 3, y + 2, withA(0xFFFFFFFF, flash / 3));
            }
         }
      }
      if (true) {
         return; // Pfotenspur ersetzt durch den Wolf, der über den Rand schaut
      }
      // Pfotenspur über dem oberen Rand (unten stoßen gestapelte Kästen an), zwischen Icon und Krallen, läuft nach rechts
      int steps = (w - 64) / 14;
      double walk = (now % 6000L) / 6000.0 * (steps + 6);
      for (int i = 0; i < steps; i++) {
         double age = walk - i;
         if (age < 0 || age > 6) {
            continue;
         }
         int a = (int)(170 * (age < 0.3 ? age / 0.3 : 1 - (age - 0.3) / 5.7));
         int x = 30 + i * 14;
         int y = i % 2 == 0 ? -7 : -4;
         paw(g, x, y, a);
      }
   }

   private static void paw(GuiGraphicsExtractor g, int x, int y, int a) {
      int c = withA(0xFFB9C6D6, a);
      Boxes.add(x, y, x + 1, y + 1, c);
      Boxes.add(x + 2, y - 1, x + 3, y, c);
      Boxes.add(x + 4, y, x + 5, y + 1, c);
      Boxes.add(x + 1, y + 2, x + 4, y + 4, c);
      Boxes.add(x + 2, y + 4, x + 3, y + 5, c);
   }

   /**
    * Leuchtende Tropfen am unteren Rand: wachsen dick an, lösen sich, fallen als Tropfen mit Schweif.
    * Mit Glow-Hof (halbtransparent) und hellem Kern, damit es nach Schleim/Blut aussieht statt Strichen.
    */
   private static void drips(GuiGraphicsExtractor g, int w, int h, long now, int bright, int dark, boolean bottom) {
      goo(g, w, h, now, bright, dark);
   }

   /**
    * Schleimschicht unter dem unteren Rand (wellige Dicke, heller Glanz oben, Glow darunter).
    * Daraus wachsen langsam einzelne Tropfen: dünner Hals + runde Kugel, die sich löst und fällt.
    */
   private static void goo(GuiGraphicsExtractor g, int w, int h, long now, int bright, int dark) {
      int mid = blend(bright, dark);
      int y0 = h - 1;
      // Spalten gleicher Dicke zusammenfassen (vorher 4 Rechtecke pro Pixelspalte)
      Boxes.add(1, y0, w - 1, y0 + 1, withA(bright, 255));
      int runX = 1;
      int runTh = -1;
      for (int x = 1; x <= w - 1; x++) {
         int th = -1;
         if (x < w - 1) {
            double wv = Math.sin(x * 0.21 + now / 900.0) + 0.6 * Math.sin(x * 0.07 - now / 1400.0);
            th = 2 + (int)Math.round(wv + 1.0);
         }
         if (th != runTh) {
            if (runTh > 0) {
               Boxes.add(runX, y0 + runTh, x, y0 + runTh + 2, withA(bright, 40));
               Boxes.add(runX, y0 + 1, x, y0 + runTh - 1, withA(mid, 235));
               Boxes.add(runX, y0 + runTh - 1, x, y0 + runTh, withA(dark, 235));
            }
            runX = x;
            runTh = th;
         }
      }
      int n = Math.max(2, w / 45);
      for (int i = 0; i < n; i++) {
         int x = 8 + (int)((i + 0.5) * (w - 16) / n + Math.sin(i * 3.7) * 9);
         long period = 5200 + i * 900L;
         double p = ((now + i * 1700L) % period) / (double)period;
         int top = y0 + 3;
         if (p < 0.7) {
            // wachsen: Hals wird länger, Kugel dicker
            int len = (int)(p / 0.7 * 9);
            int r = len > 5 ? 2 : 1;
            Boxes.add(x - 1, y0 + 1, x + 2, top + len, withA(mid, 235));
            Boxes.add(x, y0 + 1, x + 1, top + len, withA(bright, 200));
            blob(g, x, top + len, r, bright, mid, dark, 255);
         } else {
            // Kugel löst sich und fällt, Stummel zieht sich zurück
            double q = (p - 0.7) / 0.3;
            int stub = (int)((1 - q) * 4);
            Boxes.add(x - 1, y0 + 1, x + 2, top + stub, withA(mid, 235));
            int fy = top + 9 + (int)(q * q * 26);
            blob(g, x, fy, 2, bright, mid, dark, (int)(255 * (1 - q)));
            Boxes.add(x, fy - 4, x + 1, fy - 2, withA(bright, (int)(120 * (1 - q))));
         }
      }
   }

   /** Runder Tropfen mit Glow, dunklem Rand und Glanzpunkt. r=1: 3 px, r=2: 5 px. */
   private static void blob(GuiGraphicsExtractor g, int x, int y, int r, int bright, int mid, int dark, int a) {
      Boxes.add(x - r - 1, y - r, x + r + 2, y + r + 2, withA(bright, a / 6));
      Boxes.add(x - r, y - r + 1, x + r + 1, y + r, withA(dark, a));
      Boxes.add(x - r + 1, y - r, x + r, y + r + 1, withA(dark, a));
      Boxes.add(x - r + 1, y - r + 1, x + r, y + r, withA(mid, a));
      Boxes.add(x - r + 1, y - r + 1, x - r + 2, y - r + 2, withA(0xFFFFFFFF, a * 3 / 4));
   }

   private static int blend(int a, int b) {
      return 0xFF000000 | ((a >> 17 & 0x7F) + (b >> 17 & 0x7F)) << 16 | ((a >> 9 & 0x7F) + (b >> 9 & 0x7F)) << 8 | ((a >> 1 & 0x7F) + (b >> 1 & 0x7F));
   }

   private static void flames(GuiGraphicsExtractor g, int w, long now) {
      Boxes.add(2, -2, w - 2, 0, 0x30FF8A1A); // Glut-Saum in einem Stück statt pro Flamme
      for (int x = 3; x < w - 3; x += 3) {
         double n = Math.sin(x * 0.7 + now / 110.0) + Math.sin(x * 0.23 - now / 170.0);
         int fh = (int)(3 + 3 * (n + 2) / 2);
         Boxes.add(x, -fh, x + 2, 0, 0xB0FF7A1A);
         Boxes.add(x, -Math.max(1, fh / 2), x + 2, 0, 0xD0FFD84A);
      }
   }

   private static void particles(GuiGraphicsExtractor g, int w, int h, long now, int col) {
      for (int i = 0; i < 8; i++) {
         long seed = i * 7919L;
         int x = (int)((seed * 31) % Math.max(1, w - 4)) + 2;
         double t = ((now + seed * 13) % 3000) / 3000.0;
         int y = (int)(h - 2 - t * (h - 4));
         int a = (int)(220 * (1 - t));
         Boxes.add(x - 1, y - 1, x + 2, y + 2, withA(col, a / 5));
         Boxes.add(x, y, x + 1, y + 1, withA(col, a));
      }
   }

   private static void mirror(GuiGraphicsExtractor g, String[] a, int x, int y, int col) {
      for (int r = 0; r < a.length; r++) {
         String row = a[r];
         for (int c = 0; c < row.length(); ) {
            int e = c + 1;
            boolean on = row.charAt(c) != '.';
            while (e < row.length() && (row.charAt(e) != '.') == on) {
               e++;
            }
            if (on) {
               // gespiegelt: Spalten c..e-1 → x+len-e .. x+len-c
               Boxes.add(x + row.length() - e, y + r, x + row.length() - c, y + r + 1, col);
            }
            c = e;
         }
      }
   }

   private static int withA(int c, int a) {
      return Math.max(0, Math.min(255, a)) << 24 | c & 0xFFFFFF;
   }

   private static long barAt = 0L;

   // ---------- Tierchen (Pixel-Sprites, nur am oberen Rand des Kastens) ----------

   /** Zeichnet ein Sprite; Zeichen → Farbe über pal (Zeichen, Farbe abwechselnd). Zeilen mit y >= clipY werden ausgelassen. */
   private static void sprite(GuiGraphicsExtractor g, String[] rows, int x, int y, int a, int clipY, Object... pal) {
      for (int r = 0; r < rows.length; r++) {
         int yy = y + r;
         if (yy >= clipY) {
            break;
         }
         String row = rows[r];
         // gleiche Zeichen nebeneinander als EIN Rechteck (jedes fill kostet im HUD spürbar Zeit)
         for (int c = 0; c < row.length(); ) {
            char ch = row.charAt(c);
            int e = c + 1;
            while (e < row.length() && row.charAt(e) == ch) {
               e++;
            }
            if (ch != '.' && ch != ' ') {
               for (int k = 0; k + 1 < pal.length; k += 2) {
                  if ((Character)pal[k] == ch) {
                     Boxes.add(x + c, yy, x + e, yy + 1, withA((Integer)pal[k + 1], a));
                     break;
                  }
               }
            }
            c = e;
         }
      }
   }

   // Spinne: läuft zufällig auf der Oberkante hin und her, bleibt mal stehen
   private static final String[] SPIDER_A = {"x.......x", ".x.bbb.x.", "..bbbbb..", ".x.beb.x.", "x.......x"};
   private static final String[] SPIDER_B = {".x.....x.", "x..bbb..x", "..bbbbb..", "x..beb..x", ".x.....x."};
   private static double spX = -1;
   private static double spT = 20;
   private static long spPause = 0L;
   private static long spLast = 0L;
   private static final Random RNG = new Random();

   private static void spider(GuiGraphicsExtractor g, int w, long now) {
      int max = Math.max(6, w - 14);
      double dt = spLast == 0L ? 0 : Math.min(0.1, (now - spLast) / 1000.0);
      spLast = now;
      if (spX < 0 || spX > max) {
         spX = 4 + RNG.nextInt(max);
         spT = spX;
      }
      boolean moving = false;
      if (now >= spPause) {
         double d = spT - spX;
         if (Math.abs(d) < 0.5) {
            spPause = now + 400 + RNG.nextInt(2600);
            spT = 4 + RNG.nextInt(Math.max(1, max - 4));
         } else {
            spX += Math.signum(d) * Math.min(Math.abs(d), 16.0 * dt);
            moving = true;
         }
      }
      String[] f = moving && now / 110 % 2 == 0 ? SPIDER_B : SPIDER_A;
      int x = (int)Math.round(spX);
      // dünner Faden nach oben, wenn sie steht (wie frisch abgeseilt)
      if (!moving) {
         Boxes.add(x + 4, -9, x + 5, -5, 0x40E0E0E0);
      }
      sprite(g, f, x, -5, 255, 1, 'x', 0xFF1A1418, 'b', 0xFF3A2C40, 'e', 0xFFFF3A3A);
   }

   // Wolf: schaut alle paar Sekunden über die Kante (Kasten = Mauer), Pfoten halten sich fest, Augen wandern
   private static final String[] WOLF = {
      ".o.......o.", ".go.....og.", ".ggggggggg.", "ggggggggggg", "gg.glllg.gg", "ggglllllggg", ".gllnnnllg.", "..lllllll.."
   };
   private static int wolfX = -1;
   private static long wolfCycle = -1L;

   private static void wolfPeek(GuiGraphicsExtractor g, int w, long now) {
      long period = 8000L;
      long cyc = now / period;
      long ph = now % period;
      if (cyc != wolfCycle || wolfX < 0 || wolfX > w - 30) {
         wolfCycle = cyc;
         wolfX = 24 + RNG.nextInt(Math.max(1, w - 70));
      }
      if (ph > 3400L) {
         return;
      }
      double up;
      if (ph < 500L) {
         up = ph / 500.0;
      } else if (ph < 2900L) {
         up = 1.0;
      } else {
         up = 1.0 - (ph - 2900L) / 500.0;
      }
      int rise = (int)Math.round(up * 8);
      int y = -rise;
      sprite(g, WOLF, wolfX, y, 255, 0, 'o', 0xFF6A7280, 'g', 0xFFB9C3CF, 'l', 0xFFE6ECF2, 'n', 0xFF1A1A1A);
      // Augen: schauen links → rechts
      if (rise >= 5) {
         int look = ph < 1300L ? -1 : ph < 2100L ? 1 : 0;
         int ey = y + 4;
         if (ey < 0) {
            Boxes.add(wolfX + 2, ey, wolfX + 3, ey + 1, 0xFF2A2A2A);
            Boxes.add(wolfX + 8, ey, wolfX + 9, ey + 1, 0xFF2A2A2A);
            Boxes.add(wolfX + 2 + look, ey - 1, wolfX + 3 + look, ey, 0xFFFFD23C);
            Boxes.add(wolfX + 8 + look, ey - 1, wolfX + 9 + look, ey, 0xFFFFD23C);
         }
      }
      // Pfoten krallen sich an die Kante
      if (rise >= 6) {
         for (int px : new int[]{wolfX - 4, wolfX + 12}) {
            Boxes.add(px, -2, px + 3, 1, 0xFFB9C3CF);
            Boxes.add(px, -2, px + 3, -1, 0xFFE6ECF2);
            Boxes.add(px, 1, px + 1, 2, 0xFF6A7280);
            Boxes.add(px + 2, 1, px + 3, 2, 0xFF6A7280);
         }
      }
   }

   // Enderman: steht auf der Kante und teleportiert zufällig zwischen drei Plätzen (links, Mitte, rechts)
   private static final String[] ENDER = {
      ".kkkkk.", ".kkkkk.", ".kpkpk.", ".kkkkk.", "kkkkkkk", "k.kkk.k", "k.kkk.k", "k.kkk.k", "k.k.k.k", "..k.k..", "..k.k..", "..k.k.."
   };
   private static int enSpot = 1;
   private static int enPrev = 1;
   private static long enAt = 0L;
   private static long enNext = 0L;

   private static void enderman(GuiGraphicsExtractor g, int w, long now) {
      if (now >= enNext) {
         enPrev = enSpot;
         int n;
         do {
            n = RNG.nextInt(3);
         } while (n == enSpot);
         enSpot = n;
         enAt = now;
         enNext = now + 2200 + RNG.nextInt(2600);
      }
      long since = now - enAt;
      int xNew = spotX(w, enSpot);
      int xOld = spotX(w, enPrev);
      if (since < 260L) {
         // alter Platz: flackert weg + Partikel
         int a = (int)(255 * (1 - since / 260.0));
         if (since / 40 % 2 == 0) {
            sprite(g, ENDER, xOld, -12, a, 1, 'k', 0xFF120C18, 'p', 0xFFE07BFF);
         }
         burst(g, xOld + 3, -6, since / 260.0);
      }
      if (since > 120L) {
         int a = since < 380L ? (int)(255 * (since - 120) / 260.0) : 255;
         sprite(g, ENDER, xNew, -12, a, 1, 'k', 0xFF120C18, 'p', 0xFFE07BFF);
         // Augen-Glow
         Boxes.add(xNew + 1, -11, xNew + 6, -8, withA(0xFFC86BFF, a / 6));
         if (since < 520L) {
            burst(g, xNew + 3, -6, (since - 120) / 400.0);
         }
      }
   }

   private static int spotX(int w, int spot) {
      return spot == 0 ? 10 : spot == 1 ? w / 2 - 3 : w - 18;
   }

   private static void burst(GuiGraphicsExtractor g, int cx, int cy, double p) {
      p = Math.max(0, Math.min(1, p));
      int a = (int)(220 * (1 - p));
      for (int i = 0; i < 10; i++) {
         double ang = i * 0.628 + i * i * 0.37;
         int r = (int)(2 + p * 9);
         int x = cx + (int)(Math.cos(ang) * r);
         int y = cy + (int)(Math.sin(ang) * r * 0.8);
         Boxes.add(x, y, x + 1, y + 1, withA(i % 3 == 0 ? 0xFFFFFFFF : 0xFFC86BFF, a));
      }
   }

   // Vampir: Oberkiefer mit Fangzähnen beißt ab und zu in die Kante, Bluttropfen laufen herunter
   private static final String[] JAW = {
      ".rrrrrrrrrrrrr.", "rrrrrrrrrrrrrrr", "rwwwwwwwwwwwwwr", ".ww.ww.w.ww.ww.", "..w.........w..", "..w.........w..", "..w.........w.."
   };
   private static int jawX = -1;
   private static long jawCycle = -1L;

   private static void fangs(GuiGraphicsExtractor g, int w, long now) {
      long period = 6500L;
      long cyc = now / period;
      long ph = now % period;
      if (cyc != jawCycle || jawX < 0 || jawX > w - 20) {
         jawCycle = cyc;
         jawX = 10 + RNG.nextInt(Math.max(1, w - 34));
      }
      if (ph > 2600L) {
         return;
      }
      double down;
      if (ph < 350L) {
         down = ph / 350.0;
      } else if (ph < 1500L) {
         down = 1.0;
      } else if (ph < 1900L) {
         down = 1.0 - (ph - 1500L) / 400.0;
      } else {
         down = 0;
      }
      int shake = ph > 350L && ph < 1500L && now / 60 % 2 == 0 ? 1 : 0;
      int y = -14 + (int)Math.round(down * 10) + shake; // Biss: Fangspitzen bei y≈+2 (im Kasten)
      if (down > 0) {
         sprite(g, JAW, jawX, y, 255, 99, 'r', 0xFF7A0010, 'w', 0xFFF4EFE6);
         Boxes.add(jawX + 1, y + 1, jawX + 14, y + 2, 0x60FF4A5A);
      }
      // Blut an den Bissstellen
      if (ph > 350L) {
         double q = Math.min(1.0, (ph - 350L) / 2000.0);
         int a = (int)(230 * (1 - q * q));
         for (int fx : new int[]{jawX + 2, jawX + 12}) {
            int by = 3 + (int)(q * 8);
            Boxes.add(fx, 2, fx + 1, by, withA(0xFF9A0018, a));
            Boxes.add(fx - 1, by, fx + 2, by + 2, withA(0xFFC8102A, a));
         }
      }
   }}
