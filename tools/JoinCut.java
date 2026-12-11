import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import javax.imageio.ImageIO;

/** Zerlegt das Discord-Bild in Ebenen: Hintergrund (aufgefüllt, Breitbild), Insel, Logo, Mini-Inseln. */
public class JoinCut {
   static BufferedImage src;
   static int W, H;

   public static void main(String[] a) throws Exception {
      File dir = new File(a[0]);
      src = ImageIO.read(new File(dir, "src.png"));
      W = src.getWidth();
      H = src.getHeight();
      File out = new File(a[1]);
      out.mkdirs();
      boolean[] fg = new boolean[W * H];
      int tol = Integer.parseInt(a.length > 2 ? a[2] : "22");
      cut(out, "island", 296, 24, 836, 730, tol, fg, true);
      boolean[] logoMask = new boolean[W * H];
      cut(out, "logo", 186, 716, 844, 948, tol, logoMask, false);
      soft(out, "mini_left", 40, 396, 200, 592, fg);
      soft(out, "mini_right", 850, 280, 990, 436, fg);
      plate(out, fg);
      hi(out);
   }

   static int dist(int c1, int c2) {
      int dr = (c1 >> 16 & 255) - (c2 >> 16 & 255);
      int dg = (c1 >> 8 & 255) - (c2 >> 8 & 255);
      int db = (c1 & 255) - (c2 & 255);
      return Math.abs(dr) + Math.abs(dg) + Math.abs(db);
   }

   static boolean moon(int x, int y) {
      int dx = x - 300, dy = y - 258;
      if (dx * dx + dy * dy > 60 * 60) {
         return false;
      }
      int c = src.getRGB(x, y);
      int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
      return b > 120 && r - b < 90; // blass (Mond/Schein), nicht orange
   }

   /** Kantenbasierte Füllung vom Rechteckrand: Himmel/Wolken weg, Objekt bleibt. */
   static void cut(File out, String name, int x0, int y0, int x1, int y1, int tol, boolean[] fg, boolean moonBg) throws Exception {
      int w = x1 - x0, h = y1 - y0;
      boolean[] bg = new boolean[w * h];
      ArrayDeque<int[]> q = new ArrayDeque<>();
      for (int x = 0; x < w; x++) {
         q.add(new int[]{x, 0});
         q.add(new int[]{x, h - 1});
      }
      for (int y = 0; y < h; y++) {
         q.add(new int[]{0, y});
         q.add(new int[]{w - 1, y});
      }
      for (int[] p : q) {
         bg[p[1] * w + p[0]] = true;
      }
      if (moonBg) {
         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               if (moon(x0 + x, y0 + y) && !bg[y * w + x]) {
                  bg[y * w + x] = true;
                  q.add(new int[]{x, y});
               }
            }
         }
      }
      int[][] nb = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
      while (!q.isEmpty()) {
         int[] p = q.poll();
         int c = src.getRGB(x0 + p[0], y0 + p[1]);
         for (int[] d : nb) {
            int nx = p[0] + d[0], ny = p[1] + d[1];
            if (nx < 0 || ny < 0 || nx >= w || ny >= h || bg[ny * w + nx]) {
               continue;
            }
            if (dist(c, src.getRGB(x0 + nx, y0 + ny)) <= tol) {
               bg[ny * w + nx] = true;
               q.add(new int[]{nx, ny});
            }
         }
      }
      if (name.equals("island")) {
         for (int y = 560; y < h; y++) {
            for (int x = 0; x < w; x++) {
               int p = src.getRGB(x0 + x, y0 + y);
               int r = p >> 16 & 255, gg = p >> 8 & 255, b = p & 255;
               boolean fall = x >= 380 && x <= 460;
               if (!fall && r > 165 && r >= b + 8 && gg > 95) {
                  bg[y * w + x] = true;
               }
            }
         }
      }
      // kleine Inseln (Sterne, Krümel) entfernen
      boolean[] seen = new boolean[w * h];
      for (int i = 0; i < w * h; i++) {
         if (bg[i] || seen[i]) {
            continue;
         }
         java.util.List<Integer> comp = new java.util.ArrayList<>();
         ArrayDeque<Integer> s = new ArrayDeque<>();
         s.add(i);
         seen[i] = true;
         while (!s.isEmpty()) {
            int k = s.poll();
            comp.add(k);
            int kx = k % w, ky = k / w;
            for (int[] d : nb) {
               int nx = kx + d[0], ny = ky + d[1];
               if (nx >= 0 && ny >= 0 && nx < w && ny < h && !bg[ny * w + nx] && !seen[ny * w + nx]) {
                  seen[ny * w + nx] = true;
                  s.add(ny * w + nx);
               }
            }
         }
         if (comp.size() < (name.equals("island") ? 300 : 24)) {
            for (int k : comp) {
               bg[k] = true;
            }
         }
      }
      BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      BufferedImage prev = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            int c = src.getRGB(x0 + x, y0 + y);
            boolean f = !bg[y * w + x];
            img.setRGB(x, y, f ? c | 0xFF000000 : 0);
            prev.setRGB(x, y, f ? c : ((x / 8 + y / 8) % 2 == 0 ? 0x00FF00 : 0x00AA00));
            if (f) {
               fg[(y0 + y) * W + x0 + x] = true;
            }
         }
      }
      ImageIO.write(img, "png", new File(out, name + ".png"));
      ImageIO.write(prev, "png", new File(out.getParentFile(), "prev_" + name + ".png"));
      System.out.println(name + " " + w + "x" + h + " at " + x0 + "," + y0);
   }

   /** Weiche Freistellung (unscharfe Mini-Inseln): Abstand zur zeilenweise interpolierten Himmelsfarbe. */
   static void soft(File out, String name, int x0, int y0, int x1, int y1, boolean[] fg) throws Exception {
      int w = x1 - x0, h = y1 - y0;
      BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      BufferedImage prev = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
      for (int y = 0; y < h; y++) {
         int L = src.getRGB(x0, y0 + y), R = src.getRGB(x1 - 1, y0 + y);
         for (int x = 0; x < w; x++) {
            float t = x / (float)(w - 1);
            int sky = lerp(L, R, t);
            int c = src.getRGB(x0 + x, y0 + y);
            float a = Math.max(0F, Math.min(1F, (dist(c, sky) - 14) / 40F));
            int A = (int)(a * 255);
            // Farbe entmischen: c = a*fg + (1-a)*sky
            int col = c;
            if (a > 0.02F) {
               int rr = clamp((int)(((c >> 16 & 255) - (1 - a) * (sky >> 16 & 255)) / a));
               int gg = clamp((int)(((c >> 8 & 255) - (1 - a) * (sky >> 8 & 255)) / a));
               int bb = clamp((int)(((c & 255) - (1 - a) * (sky & 255)) / a));
               col = rr << 16 | gg << 8 | bb;
            }
            img.setRGB(x, y, A << 24 | col & 0xFFFFFF);
            prev.setRGB(x, y, lerp((x / 8 + y / 8) % 2 == 0 ? 0x00FF00 : 0x00AA00, col, a));
            if (A > 8) {
               fg[(y0 + y) * W + x0 + x] = true;
            }
         }
      }
      ImageIO.write(img, "png", new File(out, name + ".png"));
      ImageIO.write(prev, "png", new File(out.getParentFile(), "prev_" + name + ".png"));
      System.out.println(name + " " + w + "x" + h + " at " + x0 + "," + y0);
   }

   static int clamp(int v) {
      return Math.max(0, Math.min(255, v));
   }

   static int lerp(int a, int b, float t) {
      int r = (int)((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
      int g = (int)((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
      int bl = (int)((a & 255) + ((b & 255) - (a & 255)) * t);
      return r << 16 | g << 8 | bl;
   }

   /** Aufgehellte Logo-Version für den Glanz-Streifen. */
   static void hi(File out) throws Exception {
      BufferedImage l = ImageIO.read(new File(out, "logo.png"));
      for (int y = 0; y < l.getHeight(); y++) {
         for (int x = 0; x < l.getWidth(); x++) {
            int p = l.getRGB(x, y);
            if ((p >>> 24) > 0) {
               int lum = ((p >> 16 & 255) * 3 + (p >> 8 & 255) * 5 + (p & 255) * 2) / 10;
               int col = lerp(p, 0xFFFFF0, lum > 150 ? 0.75F : 0.25F);
               l.setRGB(x, y, (lum > 150 ? 0xFF : 0x60) << 24 | col);
            }
         }
      }
      ImageIO.write(l, "png", new File(out, "logo_hi.png"));
   }

   /** Hintergrund: Objekte auffüllen (Diffusion), Seiten für Breitbild verlängern (2048 breit). */
   static void plate(File out, boolean[] fg) throws Exception {
      // Rand um Objekte mit auffüllen (Farbsaum)
      boolean[] m = fg.clone();
      for (int it = 0; it < 6; it++) {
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
      float[][] c = new float[3][W * H];
      for (int i = 0; i < W * H; i++) {
         int p = src.getRGB(i % W, i / W);
         c[0][i] = p >> 16 & 255;
         c[1][i] = p >> 8 & 255;
         c[2][i] = p & 255;
      }
      // Startwert: zeilenweise lineare Interpolation, dann Diffusion
      for (int y = 0; y < H; y++) {
         int x = 0;
         while (x < W) {
            if (!m[y * W + x]) {
               x++;
               continue;
            }
            int s = x;
            while (x < W && m[y * W + x]) {
               x++;
            }
            int l = s - 1, r = x;
            for (int k = s; k < x; k++) {
               float t = (k - l) / (float)(r - l);
               for (int ch = 0; ch < 3; ch++) {
                  float lv = l >= 0 ? c[ch][y * W + l] : (r < W ? c[ch][y * W + r] : 0);
                  float rv = r < W ? c[ch][y * W + r] : lv;
                  c[ch][y * W + k] = lv + (rv - lv) * t;
               }
            }
         }
      }
      for (int it = 0; it < 1500; it++) {
         for (int y = 1; y < H - 1; y++) {
            for (int x = 1; x < W - 1; x++) {
               int i = y * W + x;
               if (m[i]) {
                  for (int ch = 0; ch < 3; ch++) {
                     c[ch][i] = (c[ch][i - 1] + c[ch][i + 1] + c[ch][i - W] + c[ch][i + W]) * 0.25F;
                  }
               }
            }
         }
      }
      int PW = 2048, off = (PW - W) / 2;
      BufferedImage img = new BufferedImage(PW, H, BufferedImage.TYPE_INT_RGB);
      java.util.Random rnd = new java.util.Random(7);
      for (int y = 0; y < H; y++) {
         for (int x = 0; x < PW; x++) {
            int sx = x - off;
            int col;
            if (sx >= 0 && sx < W) {
               int i = y * W + sx;
               col = (int)c[0][i] << 16 | (int)c[1][i] << 8 | (int)c[2][i];
            } else {
               // Seiten: Himmel = geglättete Randfarbe, Wolkenband = Ping-Pong des sauberen Randstreifens (ohne Logo-Schatten)
               boolean left = sx < 0;
               int d = left ? -sx : sx - (W - 1);
               int m2 = d % 340 < 170 ? d % 170 : 169 - d % 170;
               int mx = left ? m2 : W - 1 - m2;
               int[] tile = new int[3];
               for (int ch = 0; ch < 3; ch++) {
                  tile[ch] = (int)c[ch][y * W + mx];
               }
               int[] edge = new int[3];
               for (int ch = 0; ch < 3; ch++) {
                  float sum = 0;
                  int n = 0;
                  for (int yy = Math.max(0, y - 6); yy <= Math.min(H - 1, y + 6); yy++) {
                     for (int xx = 0; xx < 24; xx++) {
                        int ex = left ? xx : W - 1 - xx;
                        sum += c[ch][yy * W + ex];
                        n++;
                     }
                  }
                  edge[ch] = (int)(sum / n);
               }
               float bl = Math.max(0F, Math.min(1F, (y - 560) / 40F));
               int[] o = new int[3];
               for (int ch = 0; ch < 3; ch++) {
                  o[ch] = Math.round(edge[ch] + (tile[ch] - edge[ch]) * bl);
               }
               col = o[0] << 16 | o[1] << 8 | o[2];
            }            img.setRGB(x, y, col);
         }
      }
      ImageIO.write(img, "png", new File(out, "sky.png"));
      ImageIO.write(img.getSubimage(off - 200, 0, W + 400, H), "png", new File(out.getParentFile(), "prev_sky.png"));
      System.out.println("sky " + PW + "x" + H);
   }
}
