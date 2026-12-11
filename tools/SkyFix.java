import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Himmel-Platte säubern: verschmierte Mitte (wo die Insel ausgeschnitten wurde) neu malen. */
public class SkyFix {
   static int lerp(int a, int b, double t) {
      return (int)Math.round(a + (b - a) * t);
   }

   public static void main(String[] a) throws Exception {
      BufferedImage src = ImageIO.read(new File(a[0]));
      int W = src.getWidth();
      int H = src.getHeight();
      BufferedImage out = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
      for (int y = 0; y < H; y++) {
         for (int x = 0; x < W; x++) {
            out.setRGB(x, y, src.getRGB(x, y));
         }
      }
      int skyEnd = 612;
      // 1) Himmel oberhalb der Wolken: Zeilenverlauf aus sauberen Randbereichen
      for (int y = 0; y < skyEnd; y++) {
         long[] l = avg(src, 90, 480, y);
         long[] r = avg(src, 1560, 1960, y);
         for (int x = 0; x < W; x++) {
            double t = Math.max(0, Math.min(1, (x - 300) / 1400.0));
            t = t * t * (3 - 2 * t);
            int R = lerp((int)l[0], (int)r[0], t);
            int G = lerp((int)l[1], (int)r[1], t);
            int B = lerp((int)l[2], (int)r[2], t);
            // weicher Übergang zu den Original-Wolken (letzte 20 Zeilen)
            if (y > skyEnd - 20) {
               double k = (y - (skyEnd - 20)) / 20.0;
               int o = (x >= 770 && x < 1330) ? src.getRGB(x + 560, y) : src.getRGB(x, y);
               R = lerp(R, (o >> 16) & 255, k);
               G = lerp(G, (o >> 8) & 255, k);
               B = lerp(B, o & 255, k);
            }
            out.setRGB(x, y, 0xFF000000 | R << 16 | G << 8 | B);
         }
      }
      // 2) Mond neu: Scheibe + warmer Schein
      int mx = 811;
      int my = 259;
      for (int y = 0; y < skyEnd; y++) {
         for (int x = mx - 260; x < mx + 260; x++) {
            double d = Math.hypot(x - mx, y - my);
            int o = out.getRGB(x, y);
            double R = (o >> 16) & 255;
            double G = (o >> 8) & 255;
            double B = o & 255;
            double glow = Math.exp(-Math.pow(Math.max(0, d - 48) / 95.0, 1.6)) * 0.55;
            R = R + (255 - R) * glow * 0.75;
            G = G + (236 - G) * glow * 0.7;
            B = B + (200 - B) * glow * 0.6;
            double disc = Math.max(0, Math.min(1, 50.5 - d));
            R = R + (255 - R) * disc;
            G = G + (248 - G) * disc;
            B = B + (214 - B) * disc;
            out.setRGB(x, y, 0xFF000000 | (int)R << 16 | (int)G << 8 | (int)B);
         }
      }
      // 3) Wolkenlücke in der Mitte (über dem Logo) aus sauberem Bereich rechts füllen
      int x0 = 770;
      int x1 = 1330;
      int shift = 560;
      for (int y = skyEnd - 20; y < 716; y++) {
         for (int x = x0; x < x1; x++) {
            int c = src.getRGB(x + shift, y);
            double e = Math.min(1, Math.min(x - x0, x1 - x) / 80.0);
            int o = out.getRGB(x, y);
            if (y < skyEnd) {
               // im Übergangsband: Himmel-Neumalung + Wolke mischen wie am Rand
               double k = (y - (skyEnd - 20)) / 20.0;
               e *= k;
            }
            int R = lerp((o >> 16) & 255, (c >> 16) & 255, e);
            int G = lerp((o >> 8) & 255, (c >> 8) & 255, e);
            int B = lerp(o & 255, c & 255, e);
            out.setRGB(x, y, 0xFF000000 | R << 16 | G << 8 | B);
         }
      }
      // 3b) Logo-Zone: verschmierte helle Pixel um die Buchstaben durch Wolke ersetzen (Logo-Pixel bleiben)
      for (int y = 716; y < 800; y++) {
         for (int x = x0; x < x1; x++) {
            int o = src.getRGB(x, y);
            int R = (o >> 16) & 255;
            int G = (o >> 8) & 255;
            int B = o & 255;
            boolean gold = R > 140 && R - B > 70 && G > 70;
            boolean dark = R + G + B < 260;
            if (gold || dark || near(src, x, y)) {
               continue;
            }
            int c = src.getRGB(x + shift, y);
            double e = Math.min(1, Math.min(x - x0, x1 - x) / 80.0);
            out.setRGB(x, y, 0xFF000000 | lerp(R, (c >> 16) & 255, e) << 16 | lerp(G, (c >> 8) & 255, e) << 8 | lerp(B, c & 255, e));
         }
      }
      // 4) Boden unter den Wolken: Flecken weg (Zeilenmittel ohne Logo); im Logo-Bereich nur hintergrundnahe Pixel
      for (int y = 790; y < H; y++) {
         long[] l = avg(src, 0, 690, y);
         long[] r = avg(src, 1360, W, y);
         long[] m = new long[]{(l[0] + r[0]) / 2, (l[1] + r[1]) / 2, (l[2] + r[2]) / 2};
         double k = Math.min(1, (y - 790) / 40.0);
         for (int x = 0; x < W; x++) {
            int o = src.getRGB(x, y);
            int R = (o >> 16) & 255;
            int G = (o >> 8) & 255;
            int B = o & 255;
            boolean zone = x > 690 && x < 1360 && y < 926;
            int lim = y > 872 ? 90 : 45;
            if (zone && Math.abs(R - m[0]) + Math.abs(G - m[1]) + Math.abs(B - m[2]) > lim) {
               continue;
            }
            out.setRGB(x, y, 0xFF000000 | lerp(R, (int)m[0], k) << 16 | lerp(G, (int)m[1], k) << 8 | lerp(B, (int)m[2], k));
         }
      }      ImageIO.write(out, "png", new File(a[1]));
      System.out.println("ok " + W + "x" + H);
   }

   /** Liegt ein Logo-Pixel (gold/dunkel) direkt daneben? */
   static boolean near(BufferedImage im, int x, int y) {
      for (int dy = -2; dy <= 2; dy++) {
         for (int dx = -2; dx <= 2; dx++) {
            int o = im.getRGB(x + dx, y + dy);
            int R = (o >> 16) & 255;
            int G = (o >> 8) & 255;
            int B = o & 255;
            if (R > 140 && R - B > 70 && G > 70 || R + G + B < 260) {
               return true;
            }
         }
      }
      return false;
   }

   static long[] avg(BufferedImage im, int xa, int xb, int y) {
      long r = 0;
      long g = 0;
      long b = 0;
      int n = 0;
      for (int x = xa; x < xb; x++) {
         int c = im.getRGB(x, y);
         int R = (c >> 16) & 255;
         int G = (c >> 8) & 255;
         int B = c & 255;
         // Sterne auslassen
         if (R + G + B > 600) {
            continue;
         }
         r += R;
         g += G;
         b += B;
         n++;
      }
      n = Math.max(1, n);
      return new long[]{r / n, g / n, b / n};
   }
}
