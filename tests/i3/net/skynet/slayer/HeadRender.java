package net.skynet.slayer;
import net.minecraft.resources.Identifier;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
public class HeadRender {
  static BufferedImage tex, out;
  static int OX, OY;
  static void raster(float ox, float oy, float e1x, float e1y, float e2x, float e2y, int u0, int v0, int uw, int vh, int tw, int th, int col, boolean t) {
    ox += OX; oy += OY;
    float det = e1x * e2y - e1y * e2x;
    if (det == 0) return;
    float minx = Math.min(Math.min(ox, ox + e1x), Math.min(ox + e2x, ox + e1x + e2x)), maxx = Math.max(Math.max(ox, ox + e1x), Math.max(ox + e2x, ox + e1x + e2x));
    float miny = Math.min(Math.min(oy, oy + e1y), Math.min(oy + e2y, oy + e1y + e2y)), maxy = Math.max(Math.max(oy, oy + e1y), Math.max(oy + e2y, oy + e1y + e2y));
    for (int y = Math.max(0, (int)miny); y <= Math.min(out.getHeight() - 1, (int)maxy); y++)
      for (int x = Math.max(0, (int)minx); x <= Math.min(out.getWidth() - 1, (int)maxx); x++) {
        float px = x + 0.5f - ox, py = y + 0.5f - oy;
        float s = (px * e2y - py * e2x) / det, q = (e1x * py - e1y * px) / det; if (det < 0) { }
        if (s < 0 || s > 1 || q < 0 || q > 1) continue;
        int c = col;
        if (t) {
          int u = (int)Math.floor(u0 + s * uw); int v = (int)Math.floor(v0 + q * vh);
          if (uw < 0) u = (int)Math.floor(u0 + s * uw - 1e-4);
          u = Math.max(0, Math.min(tex.getWidth() - 1, u * tex.getWidth() / tw)); v = Math.max(0, Math.min(tex.getHeight() - 1, v * tex.getHeight() / th));
          int p = tex.getRGB(u, v);
          if ((p >>> 24) < 110) continue;
          float k = ((col >> 16) & 255) / 255f;
          int r = (int)(((p >> 16) & 255) * k), g = (int)(((p >> 8) & 255) * k), b = (int)((p & 255) * k);
          c = 0xFF000000 | r << 16 | g << 8 | b;
        }
        out.setRGB(x, y, c | 0xFF000000);
      }
  }
  public static void main(String[] a) throws Exception {
    tex = ImageIO.read(new File(a[0]));
    out = new BufferedImage(8 * 140, 140, BufferedImage.TYPE_INT_ARGB);
    Item3D.Sink sink = new Item3D.Sink() {
      public void fill(float ox, float oy, float e1x, float e1y, float e2x, float e2y, int c) { raster(ox, oy, e1x, e1y, e2x, e2y, 0, 0, 1, 1, 1, 1, c, false); }
      public void tex(Identifier id, float ox, float oy, float e1x, float e1y, float e2x, float e2y, int u0, int v0, int uw, int vh, int tw, int th, int c) { if (false) System.out.printf("u0=%d v0=%d uw=%d vh=%d tw=%d th=%d e1=(%.1f,%.1f) e2=(%.1f,%.1f)%n", u0, v0, uw, vh, tw, th, e1x, e1y, e2x, e2y); raster(ox, oy, e1x, e1y, e2x, e2y, u0, v0, uw, vh, tw, th, c, true); }
    };
    Item3D m = new Item3D("t", "t");
    java.lang.reflect.Field fh = Item3D.class.getDeclaredField("SKIN_H"); fh.setAccessible(true);
    ((java.util.Map<Identifier, Integer>)fh.get(null)).put(Identifier.fromNamespaceAndPath("t", "h"), tex.getHeight() >= 64 ? 64 : 32);
    m.testHead(Identifier.fromNamespaceAndPath("t", "h"));
    for (int i = 0; i < 8; i++) {
      OX = i * 140; OY = 0;
      m.render(sink, 70, 70, 100, (float)Math.toRadians(i * 45), -0.35f, 0f, 1f, 0xFFFFFFFF, 0f, 0L, 0f, 1f);
    }
    ImageIO.write(out, "png", new File(a[1]));
  }
}