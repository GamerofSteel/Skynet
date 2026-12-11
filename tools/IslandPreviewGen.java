import java.nio.file.Files;
import java.nio.file.Path;

/** Baut IslandPreview.java aus dem echten Renderer-Kern (get/set/build) + Java2D-Zeichnen. */
public class IslandPreviewGen {
   public static void main(String[] a) throws Exception {
      String core = Files.readString(Path.of(a[0]));
      String src = """
         import java.awt.*;
         import java.awt.geom.AffineTransform;
         import java.awt.image.BufferedImage;
         import java.io.File;
         import java.util.*;
         import java.util.List;
         import javax.imageio.ImageIO;

         public class IslandPreview {
            static final int AIR = 0, GRASS = 1, DIRT_B = 2, STONE_B = 3, LOG_B = 4, LEAF_B = 5, ORE0 = 10;
            static final int N = 15, OFF = 7, YMIN = -6, YMAX = 7;
            static int[][][] grid;
            static final List<int[]> PLANTS = new ArrayList<>();
            static final String[] ORES = {"coal_ore", "iron_ore", "gold_ore", "diamond_ore"};
            static String dir;
            static Map<String, BufferedImage> cache = new HashMap<>();
            static BufferedImage tex(String n, int rgb, float k) throws Exception {
               String key = n + rgb + k;
               BufferedImage c = cache.get(key);
               if (c != null) return c;
               BufferedImage s = ImageIO.read(new File(dir + "/" + n + ".png"));
               BufferedImage o = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
               for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
                  int p = s.getRGB(x, y);
                  int A = p >>> 24;
                  int R = (int)(((p >> 16) & 255) * ((rgb >> 16) & 255) / 255.0 * k);
                  int G = (int)(((p >> 8) & 255) * ((rgb >> 8) & 255) / 255.0 * k);
                  int B = (int)((p & 255) * (rgb & 255) / 255.0 * k);
                  o.setRGB(x, y, A << 24 | R << 16 | G << 8 | B);
               }
               cache.put(key, o);
               return o;
            }
            static float[] proj(float x, float y, float z, double ct, double st, double cp, double sp, float cx, float cy, float s) {
               double x1 = x * ct + z * st;
               double z1 = -x * st + z * ct;
               double y2 = y * cp - z1 * sp;
               double z2 = y * sp + z1 * cp;
               double per = 46.0 / (46.0 - z2);
               return new float[]{(float)(cx + x1 * s * per), (float)(cy - y2 * s * per), (float)z2};
            }
            static float facing(float nx, float ny, float nz, double ct, double st, double cp, double sp) {
               double x1 = nx * ct + nz * st;
               double z1 = -nx * st + nz * ct;
               double y2 = ny * cp - z1 * sp;
               double z2 = ny * sp + z1 * cp;
               if (z2 <= 0.02) return -1.0F;
               double l = 0.45 * -x1 + 0.75 * y2 + 0.5 * z2;
               return (float)Math.max(0.42, Math.min(1.0, 0.55 + 0.5 * l));
            }
            record F(float d, String t, int col, float lit, float[] a, float[] b, float[] c) {}
            CORE
            public static void main(String[] args) throws Exception {
               dir = args[0];
               build();
               int W = 1200, H = 420;
               BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
               Graphics2D g = img.createGraphics();
               g.setColor(new Color(0x6A3A7A));
               g.fillRect(0, 0, W, H);
               double[] th = {-0.55, 0.4, 1.6, 2.8};
               for (int i = 0; i < th.length; i++) render(g, 150 + i * 300, 200, 22, th[i]);
               ImageIO.write(img, "png", new File(args[1]));
               System.out.println("ok");
            }
            static void render(Graphics2D g, float cx, float cy, float size, double theta) throws Exception {
               double pitch = Math.toRadians(24.0);
               double ct = Math.cos(theta), st = Math.sin(theta), cp = Math.cos(pitch), sp = Math.sin(pitch);
               float[][] nrm = {{0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
               float[][] org = {{1, 1, 0}, {0, 1, 1}, {1, 1, 1}, {0, 1, 0}, {0, 1, 0}, {0, 0, 1}};
               float[][] us = {{-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {1, 0, 0}};
               float[][] vs = {{0, -1, 0}, {0, -1, 0}, {0, -1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
               int[][] nb = {{0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
               float[] lit = new float[6];
               for (int f = 0; f < 6; f++) lit[f] = facing(nrm[f][0], nrm[f][1], nrm[f][2], ct, st, cp, sp);
               List<F> faces = new ArrayList<>();
               for (int x = -OFF; x <= OFF; x++) for (int y = YMIN; y <= YMAX; y++) for (int z = -OFF; z <= OFF; z++) {
                  int b = get(x, y, z);
                  if (b == AIR) continue;
                  for (int f = 0; f < 6; f++) {
                     if (lit[f] < 0) continue;
                     int nbB = get(x + nb[f][0], y + nb[f][1], z + nb[f][2]);
                     if (solid(nbB) || b == LEAF_B && nbB == LEAF_B) continue;
                     String t; int col = 0xFFFFFF;
                     switch (b) {
                        case GRASS -> { if (f == 4) { t = "grass_block_top"; col = 0x91BD59; } else if (f == 5) t = "dirt"; else t = "grass_block_side"; }
                        case DIRT_B -> t = "dirt";
                        case STONE_B -> t = "stone";
                        case LOG_B -> t = f >= 4 ? "oak_log_top" : "oak_log";
                        case LEAF_B -> { t = "oak_leaves"; col = 0x5DA02F; }
                        default -> t = ORES[(b - ORE0) % 4];
                     }
                     float ox = x + org[f][0], oy = y + org[f][1], oz = z + org[f][2];
                     float[] p00 = proj(ox, oy, oz, ct, st, cp, sp, cx, cy, size);
                     float[] p10 = proj(ox + us[f][0], oy + us[f][1], oz + us[f][2], ct, st, cp, sp, cx, cy, size);
                     float[] p01 = proj(ox + vs[f][0], oy + vs[f][1], oz + vs[f][2], ct, st, cp, sp, cx, cy, size);
                     float[] mid = proj(ox + (us[f][0] + vs[f][0]) * 0.5F, oy + (us[f][1] + vs[f][1]) * 0.5F, oz + (us[f][2] + vs[f][2]) * 0.5F, ct, st, cp, sp, cx, cy, size);
                     faces.add(new F(mid[2], t, col, lit[f], p00, p10, p01));
                  }
               }
               for (int[] p : PLANTS) {
                  String t = p[3] == 0 ? "poppy" : (p[3] == 1 ? "dandelion" : "short_grass");
                  int col = p[3] == 2 ? 0x91BD59 : 0xFFFFFF;
                  float x = p[0], y = p[1], z = p[2];
                  float[][][] planes = {{{x + 0.15F, y + 1, z + 0.15F}, {0.7F, 0, 0.7F}}, {{x + 0.85F, y + 1, z + 0.15F}, {-0.7F, 0, 0.7F}}};
                  for (float[][] pl : planes) {
                     float[] o = pl[0], u = pl[1];
                     float[] p00 = proj(o[0], o[1], o[2], ct, st, cp, sp, cx, cy, size);
                     float[] p10 = proj(o[0] + u[0], o[1], o[2] + u[2], ct, st, cp, sp, cx, cy, size);
                     float[] p01 = proj(o[0], o[1] - 1, o[2], ct, st, cp, sp, cx, cy, size);
                     float[] mid = proj(o[0] + u[0] * 0.5F, o[1] - 0.5F, o[2] + u[2] * 0.5F, ct, st, cp, sp, cx, cy, size);
                     faces.add(new F(mid[2] + 0.01F, t, col, 0.95F, p00, p10, p01));
                  }
               }
               faces.sort((p, q) -> Float.compare(p.d(), q.d()));
               g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
               for (F fc : faces) {
                  float ax = (fc.b()[0] - fc.a()[0]) / 16f, ay = (fc.b()[1] - fc.a()[1]) / 16f;
                  float bx = (fc.c()[0] - fc.a()[0]) / 16f, by = (fc.c()[1] - fc.a()[1]) / 16f;
                  float gr = 1.04f;
                  AffineTransform at = new AffineTransform(ax * gr, ay * gr, bx * gr, by * gr, fc.a()[0] - (ax + bx) * 0.3f, fc.a()[1] - (ay + by) * 0.3f);
                  g.drawImage(tex(fc.t(), fc.col(), fc.lit()), at, null);
               }
            }
         }
         """.replace("CORE", core.replace("private static", "static"));
      Files.writeString(Path.of(a[1]), src);
   }
}
