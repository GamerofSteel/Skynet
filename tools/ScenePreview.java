import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import net.skynet.gui.IslandScene;

/** Rendert Frames der Join-Szene offline (gleiche Szenen-Logik wie im Spiel). args: jar out [w h] */
public class ScenePreview {
   static ZipFile jar;
   static Map<String, BufferedImage> raw = new HashMap<>();

   static BufferedImage tex(String key) throws Exception {
      BufferedImage b = raw.get(key);
      if (b != null) {
         return b;
      }
      String path = switch (key) {
         case "skin" -> "entity/player/wide/steve";
         case "zombie" -> "entity/zombie/zombie";
         case "chest" -> "entity/chest/normal";
         default -> key;
      };
      var e = jar.getEntry("assets/minecraft/textures/" + path + ".png");
      b = ImageIO.read(jar.getInputStream(e));
      BufferedImage c = new BufferedImage(b.getWidth(), b.getHeight(), BufferedImage.TYPE_INT_ARGB);
      c.getGraphics().drawImage(b, 0, 0, null);
      raw.put(key, c);
      return c;
   }

   static BufferedImage tinted(IslandScene.Quad q) throws Exception {
      BufferedImage src = tex(q.tex());
      int u = (int)q.u();
      int v = (int)q.v();
      int w = Math.max(1, (int)q.uw());
      int h = Math.max(1, (int)q.vh());
      BufferedImage o = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
      int col = q.argb();
      double ca = (col >>> 24) / 255.0;
      double cr = ((col >> 16) & 255) / 255.0;
      double cg = ((col >> 8) & 255) / 255.0;
      double cb = (col & 255) / 255.0;
      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            int sx = Math.min(src.getWidth() - 1, u + x);
            int sy = Math.min(src.getHeight() - 1, v + y);
            int p = src.getRGB(sx, sy);
            int a = (int)((p >>> 24) * ca);
            int r = (int)(((p >> 16) & 255) * cr);
            int g = (int)(((p >> 8) & 255) * cg);
            int b = (int)((p & 255) * cb);
            o.setRGB(x, y, a << 24 | r << 16 | g << 8 | b);
         }
      }
      return o;
   }

   static void render(Graphics2D g, IslandScene.State s) throws Exception {
      IslandScene.Out out = IslandScene.frame(s);
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
      for (IslandScene.Quad q : out.quads) {
         float w = q.uw();
         float h = q.vh();
         float ax = (q.b()[0] - q.a()[0]) / w;
         float ay = (q.b()[1] - q.a()[1]) / w;
         float bx = (q.c()[0] - q.a()[0]) / h;
         float by = (q.c()[1] - q.a()[1]) / h;
         AffineTransform at = new AffineTransform(ax * 1.03, ay * 1.03, bx * 1.03, by * 1.03, q.a()[0] - (ax * w + bx * h) * 0.015, q.a()[1] - (ay * w + by * h) * 0.015);
         g.drawImage(tinted(q), at, null);
      }
      g.setColor(Color.RED);
      g.fillRect((int)out.zombieHead[0] - 2, (int)out.zombieHead[1] - 2, 4, 4);
   }

   public static void main(String[] a) throws Exception {
      jar = new ZipFile(a[0]);
      long[][] states = {
         // t, e, theta*1000
         {3300 + 300, -1, -780}, {3300 + 520, -1, -780}, {3300 + 650, -1, -780}, {5000, 200, -780},
         {5000, 600, -780}, {5000, 950, -780}, {3300 + 300, -1, -780}, {3300 + 300, -2, -780}
      };
      int cw = 420;
      int ch = 420;
      BufferedImage img = new BufferedImage(cw * 4, ch * 2, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = img.createGraphics();
      g.setColor(new Color(0x5B3A6E));
      g.fillRect(0, 0, img.getWidth(), img.getHeight());
      for (int i = 0; i < states.length; i++) {
         IslandScene.State s = new IslandScene.State();
         s.t = states[i][0];
         s.e = states[i][1];
         s.theta = states[i][2] / 1000.0;
         boolean close = states[i][1] == -2;
         if (close) { s.e = -1; }
         s.now = s.t;
         s.cx = (i % 4) * cw + cw / 2.0F;
         s.cy = (i / 4) * ch + ch * 0.42F;
         s.size = close ? 70.0F : 26.0F;
         if (close) { s.cy += 140; s.cx += 40; }
         s.alpha = 255;
         render(g, s);
         g.setColor(Color.WHITE);
         g.drawString("t=" + s.t + " e=" + s.e, (i % 4) * cw + 6, (i / 4) * ch + 14);
      }
      ImageIO.write(img, "png", new File(a[1]));
      System.out.println("ok");
   }
}
