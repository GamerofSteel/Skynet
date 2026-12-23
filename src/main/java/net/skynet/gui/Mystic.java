package net.skynet.gui;

import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Gemeinsamer mystischer SkyBlock-Look: Nachthimmel, schwebende Insel, Logo und Schriftzug als Texturen. */
public final class Mystic {
   public static final Identifier BG = id("bg");
   public static final Identifier ISLAND = id("island");
   public static final int FR = 24;
   private static final Identifier[] LOGOS = new Identifier[FR];
   private static final Identifier[] WORDS = new Identifier[FR];

   static {
      for (int i = 0; i < FR; i++) {
         LOGOS[i] = id("logo_" + i);
         WORDS[i] = id("word_" + i);
      }
   }

   /** Aktuelles Bild der animierten Logo-/Schriftzug-Folge (wie das Discord-Icon). */
   public static Identifier logoNow() {
      return LOGOS[(int)(System.currentTimeMillis() / 60L % FR)];
   }

   public static Identifier wordNow() {
      return WORDS[(int)(System.currentTimeMillis() / 60L % FR)];
   }

   public static final int BG_W = 1600;
   public static final int BG_H = 900;
   public static final int ISL_W = 502;
   public static final int ISL_H = 567;
   public static final int WORD_W = 720;
   public static final int WORD_H = 150;
   private static final int[] SPARK = new int[]{0xFFFFE6A7, 0xFF5CD0FF, 0xFFB57CFF, 0xFFFFFFFF};

   private Mystic() {
   }

   private static Identifier id(String n) {
      return Identifier.fromNamespaceAndPath("skynet", "textures/gui/menu/" + n + ".png");
   }

   /** Textur (tw x th) auf Zielgroesse w x h zeichnen. */
   public static void tex(GuiGraphicsExtractor g, Identifier id, float x, float y, float w, float h, int tw, int th, int argb) {
      if ((argb >>> 24) < 3) {
         return;
      }
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(w / tw, h / th);
      g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0.0F, 0.0F, tw, th, tw, th, tw, th, argb);
      g.pose().popMatrix();
   }

   /** Hintergrund (Nachthimmel mit Kristallen) deckend, dazu Sternfunkeln und aufsteigende Funken. a = 0..255. */
   public static void background(GuiGraphicsExtractor g, int w, int h, long now, int a) {
      float sc = Math.max(w / (float)BG_W, h / (float)BG_H) * 1.04F;
      float bw = BG_W * sc;
      float bh = BG_H * sc;
      float dx = (float)Math.sin(now / 9000.0) * 6.0F;
      float dy = (float)Math.cos(now / 11000.0) * 4.0F;
      tex(g, BG, (w - bw) / 2.0F + dx, (h - bh) / 2.0F + dy, bw, bh, BG_W, BG_H, Theme.alpha(-1, a));
      Random r = new Random(99L);
      for (int i = 0; i < 46; i++) {
         float x = r.nextFloat() * w;
         float y = r.nextFloat() * h;
         float ph = r.nextFloat() * 6.28F;
         double tw = 0.35 + 0.65 * Math.max(0.0, Math.sin(now / 700.0 + ph));
         int c = SPARK[i % SPARK.length];
         int al = (int)(a * 0.55 * tw);
         int xi = (int)x;
         int yi = (int)y;
         g.fill(xi, yi, xi + 1, yi + 1, Theme.alpha(c, al));
         if (i % 9 == 0 && tw > 0.8) {
            g.fill(xi - 2, yi, xi + 3, yi + 1, Theme.alpha(c, al / 2));
            g.fill(xi, yi - 2, xi + 1, yi + 3, Theme.alpha(c, al / 2));
         }
      }
      for (int i = 0; i < 26; i++) {
         float sx = r.nextFloat() * w;
         float speed = 6.0F + r.nextFloat() * 14.0F;
         float ph = r.nextFloat() * 1000.0F;
         float y = h - (now % 3600000L / 1000.0F * speed + ph * 3.0F) % (h + 20);
         float x = sx + (float)Math.sin(now / 1700.0 + ph) * 8.0F;
         int c = i % 2 == 0 ? 0xFFB57CFF : 0xFF5CD0FF;
         g.fill((int)x, (int)y, (int)x + 2, (int)y + 2, Theme.alpha(c, (int)(a * 0.5F)));
      }
   }

   /** Schwebende Insel (Mitte bei cx/cy, Hoehe size) mit sanftem Schweben und violettem Schein. */
   public static void island(GuiGraphicsExtractor g, float cx, float cy, float size, long now, int a) {
      float bob = (float)Math.sin(now / 1400.0) * (size * 0.015F);
      float ih = size;
      float iw = size * ISL_W / ISL_H;
      float pulse = (float)(0.5 + 0.5 * Math.sin(now / 1200.0));
      for (int k = 4; k >= 1; k--) {
         int rw = (int)(iw * (0.55F + k * 0.1F));
         int rh = (int)(ih * (0.30F + k * 0.07F));
         Theme.rrect(g, (int)cx - rw / 2, (int)(cy + ih * 0.30F + bob) - rh / 2, rw, rh, rh / 2, Theme.alpha(0xFF7A4CFF, (int)(a * (0.05F + 0.025F * pulse) / k * 2.0F)));
      }
      tex(g, ISLAND, cx - iw / 2.0F, cy - ih / 2.0F + bob, iw, ih, ISL_W, ISL_H, Theme.alpha(-1, a));
   }

   /** Rundes Logo (Mitte cx, Oberkante y, Kantenlaenge s). */
   public static void logo(GuiGraphicsExtractor g, float cx, float y, float s, long now, int a) {
      float pulse = (float)(0.5 + 0.5 * Math.sin(now / 900.0));
      for (int k = 3; k >= 1; k--) {
         int pad = (int)(k * s * 0.07F);
         Theme.rrect(g, (int)(cx - s / 2) - pad, (int)y - pad, (int)s + pad * 2, (int)s + pad * 2, (int)s / 2 + pad, Theme.alpha(0xFF7A4CFF, (int)(a * (0.10F + 0.10F * pulse) / k)));
      }
      tex(g, logoNow(), cx - s / 2.0F, y, s, s, 192, 192, Theme.alpha(-1, a));
   }

   /** SKYNET-Schriftzug (Mitte cx, Oberkante y, Breite w). */
   public static void wordmark(GuiGraphicsExtractor g, float cx, float y, float w, int a) {
      tex(g, wordNow(), cx - w / 2.0F, y, w, w * WORD_H / WORD_W, WORD_W, WORD_H, Theme.alpha(-1, a));
   }
}
