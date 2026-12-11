import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Zombie + Spitzhacke aus island.png lösen (für die Kampf-Animation), Lücke in island_base.png füllen. */
public class Sprites {
   static BufferedImage isl;
   static int W, H;

   public static void main(String[] a) throws Exception {
      File dir = new File(a[0]);
      isl = ImageIO.read(new File(dir, "island.png"));
      W = isl.getWidth();
      H = isl.getHeight();
      boolean[] cut = new boolean[W * H];
      Polygon zp = poly(250, 287, 293, 266, 337, 288, 337, 330, 349, 338, 349, 414, 329, 428, 329, 494, 303, 507, 258, 484, 258, 421, 262, 393, 203, 381, 201, 352, 233, 342, 250, 346);
      Polygon sp = poly(106, 322, 150, 290, 195, 253, 226, 256, 226, 286, 200, 302, 160, 318, 152, 333, 118, 338, 106, 336);
      boolean[] cutPick = new boolean[W * H];
      sprite(dir, "zombie", zp, cut, true);
      sprite(dir, "pick", sp, cutPick, false);
      base(dir, cutPick, "island_nopick");
      for (int i = 0; i < cut.length; i++) {
         cut[i] |= cutPick[i];
      }
      base(dir, cut, "island_base");
   }

   static Polygon poly(int... p) {
      Polygon g = new Polygon();
      for (int i = 0; i < p.length; i += 2) {
         g.addPoint(p[i], p[i + 1]);
      }
      return g;
   }

   static void sprite(File dir, String name, Polygon pg, boolean[] cut, boolean zombie) throws Exception {
      java.awt.Rectangle b = pg.getBounds();
      BufferedImage o = new BufferedImage(b.width, b.height, BufferedImage.TYPE_INT_ARGB);
      BufferedImage hurt = new BufferedImage(b.width, b.height, BufferedImage.TYPE_INT_ARGB);
      BufferedImage prev = new BufferedImage(b.width * 3, b.height * 3, BufferedImage.TYPE_INT_RGB);
      for (int y = 0; y < b.height; y++) {
         for (int x = 0; x < b.width; x++) {
            int ix = b.x + x, iy = b.y + y;
            int p = isl.getRGB(ix, iy);
            int al = p >>> 24, r = p >> 16 & 255, g = p >> 8 & 255, bl = p & 255;
            boolean keep = al > 0 && pg.contains(ix + 0.5, iy + 0.5);
            if (keep) {
               cut[iy * W + ix] = true;
            }
            if (keep) {
               if (zombie) {
                  boolean grass = g > 170 && r > 100 && bl < 120 && g > r + 30;
                  boolean water = bl > 170 && bl > r + 60;
                  boolean coin = r > 190 && g > 170 && bl < 150;
                  keep = !grass && !water && !coin;
               } else {
                  boolean orange = r > bl + 40;
                  boolean green = g > r + 20 && g > bl + 20;
                  keep = !orange && !green;
               }
            }
            int pv = (x / 4 + y / 4) % 2 == 0 ? 0x00FF00 : 0x00AA00;
            if (keep) {
               o.setRGB(x, y, p);
               int hr = Math.min(255, (int)(r * 0.45 + 255 * 0.55)), hg = (int)(g * 0.45 + 40 * 0.55), hb = (int)(bl * 0.45 + 40 * 0.55);
               hurt.setRGB(x, y, 0xFF000000 | hr << 16 | hg << 8 | hb);
               pv = p & 0xFFFFFF;
            }
            for (int dy = 0; dy < 3; dy++) {
               for (int dx = 0; dx < 3; dx++) {
                  prev.setRGB(x * 3 + dx, y * 3 + dy, pv);
               }
            }
         }
      }
      ImageIO.write(o, "png", new File(dir, name + ".png"));
      if (zombie) {
         ImageIO.write(hurt, "png", new File(dir, name + "_hurt.png"));
      }
      ImageIO.write(prev, "png", new File(dir.getParentFile(), "prev_" + name + ".png"));
      System.out.println(name + " " + b.width + "x" + b.height + " at " + b.x + "," + b.y);
   }

   /** Lücke füllen: RGBA-Diffusion, danach Alpha schwellen (Himmel bleibt durchsichtig). */
   static void base(File dir, boolean[] cut, String name) throws Exception {
      boolean[] m = cut.clone();
      for (int it = 0; it < 2; it++) {
         boolean[] n = m.clone();
         for (int y = 1; y < H - 1; y++) {
            for (int x = 1; x < W - 1; x++) {
               if (m[y * W + x]) {
                  n[y * W + x + 1] = n[y * W + x - 1] = n[(y + 1) * W + x] = n[(y - 1) * W + x] = true;
               }
            }
         }
         m = n;
      }
      float[][] c = new float[4][W * H];
      for (int i = 0; i < W * H; i++) {
         int p = isl.getRGB(i % W, i / W);
         float al = (p >>> 24) / 255F;
         c[3][i] = al;
         c[0][i] = (p >> 16 & 255) * al;
         c[1][i] = (p >> 8 & 255) * al;
         c[2][i] = (p & 255) * al;
         if (m[i]) {
            c[0][i] = c[1][i] = c[2][i] = c[3][i] = 0;
         }
      }
      for (int it = 0; it < 2500; it++) {
         for (int y = 1; y < H - 1; y++) {
            for (int x = 1; x < W - 1; x++) {
               int i = y * W + x;
               if (m[i]) {
                  for (int ch = 0; ch < 4; ch++) {
                     c[ch][i] = (c[ch][i - 1] + c[ch][i + 1] + c[ch][i - W] + c[ch][i + W]) * 0.25F;
                  }
               }
            }
         }
      }
      BufferedImage o = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
      for (int i = 0; i < W * H; i++) {
         int x = i % W, y = i / W;
         if (!m[i]) {
            o.setRGB(x, y, isl.getRGB(x, y));
         } else if (c[3][i] > 0.5F) {
            float al = c[3][i];
            int r = Math.min(255, (int)(c[0][i] / al)), g = Math.min(255, (int)(c[1][i] / al)), b = Math.min(255, (int)(c[2][i] / al));
            o.setRGB(x, y, 0xFF000000 | r << 16 | g << 8 | b);
         }
      }
      ImageIO.write(o, "png", new File(dir, name + ".png"));
      System.out.println(name + " ok");
   }
}
