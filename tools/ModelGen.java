import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Erzeugt Pixel-Texturen + Item-Modelle (Minecraft-Format) für die Fishing-Animationen. arg: assets/skynet-Ordner */
public class ModelGen {
   static Path root;
   static final int WOOD = 0x8B5A2B;
   static final int WOOD_D = 0x5E3A1A;
   static final int WOOD_L = 0xA8743C;
   static final int BONE = 0xF4E3B0;
   static final int DARK = 0x2A1608;

   static BufferedImage img() {
      return new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
   }

   static void px(BufferedImage b, int x, int y, int rgb) {
      if (x >= 0 && y >= 0 && x < 16 && y < 16) {
         b.setRGB(x, y, 0xFF000000 | rgb);
      }
   }

   static void rect(BufferedImage b, int x0, int y0, int x1, int y1, int rgb) {
      for (int y = y0; y <= y1; y++) {
         for (int x = x0; x <= x1; x++) {
            px(b, x, y, rgb);
         }
      }
   }

   static int shade(int rgb, double k) {
      int r = (int)Math.max(0, Math.min(255, ((rgb >> 16) & 255) * k));
      int g = (int)Math.max(0, Math.min(255, ((rgb >> 8) & 255) * k));
      int bl = (int)Math.max(0, Math.min(255, (rgb & 255) * k));
      return r << 16 | g << 8 | bl;
   }

   static void save(BufferedImage b, String name) throws Exception {
      File f = root.resolve("textures/item/" + name + ".png").toFile();
      f.getParentFile().mkdirs();
      ImageIO.write(b, "png", f);
   }

   static void json(String rel, String s) throws Exception {
      Path p = root.resolve(rel);
      Files.createDirectories(p.getParent());
      Files.writeString(p, s);
   }

   static BufferedImage wood() {
      BufferedImage b = img();
      java.util.Random r = new java.util.Random(3);
      for (int x = 0; x < 16; x++) {
         int base = x % 5 == 0 ? WOOD_D : (x % 5 == 2 ? WOOD_L : WOOD);
         for (int y = 0; y < 16; y++) {
            px(b, x, y, shade(base, 0.92 + r.nextDouble() * 0.16));
         }
      }
      return b;
   }

   /** Tiki-Gesicht: Farbe P, Ausdruck 0 wütend, 1 fröhlich, 2 staunend, 3 König */
   static BufferedImage face(int P, int expr) {
      BufferedImage b = wood();
      // Stirnband
      rect(b, 0, 0, 15, 1, P);
      for (int x = 0; x < 16; x += 4) {
         px(b, x + 1, 0, BONE);
         px(b, x + 2, 1, BONE);
      }
      // Brauen
      if (expr == 0) {
         rect(b, 2, 3, 6, 3, WOOD_D);
         px(b, 5, 4, WOOD_D);
         px(b, 6, 4, WOOD_D);
         rect(b, 9, 3, 13, 3, WOOD_D);
         px(b, 9, 4, WOOD_D);
         px(b, 10, 4, WOOD_D);
      } else {
         rect(b, 2, 2, 6, 3, WOOD_D);
         rect(b, 9, 2, 13, 3, WOOD_D);
      }
      // Augen
      int eye = expr == 3 ? 0x7CFF4A : BONE;
      int pupil = expr == 3 ? 0x1E8F12 : DARK;
      rect(b, 3, 5, 5, 7, eye);
      rect(b, 10, 5, 12, 7, eye);
      px(b, 4, 6, pupil);
      px(b, 11, 6, pupil);
      rect(b, 2, 5, 2, 7, P);
      rect(b, 13, 5, 13, 7, P);
      // Nase
      rect(b, 7, 5, 8, 9, WOOD_L);
      px(b, 6, 9, DARK);
      px(b, 9, 9, DARK);
      // Mund
      if (expr == 2) {
         rect(b, 5, 10, 10, 14, P);
         rect(b, 6, 11, 9, 13, DARK);
      } else {
         int my = expr == 1 ? 11 : 10;
         rect(b, 2, my - 1, 13, my - 1, P);
         rect(b, 3, my, 12, my + 3, DARK);
         rect(b, 2, my + 4, 13, my + 4, P);
         for (int x = 3; x <= 12; x += 2) {
            px(b, x, my, BONE);
            px(b, x + 1, my + 3, BONE);
         }
         if (expr == 1) {
            px(b, 2, my, P);
            px(b, 13, my, P);
         }
      }
      if (expr == 3) {
         // Goldkrone auf dem Stirnband
         for (int x = 1; x < 16; x += 3) {
            px(b, x, 0, 0xFFF07A);
         }
      }
      return b;
   }

   static BufferedImage band(int P) {
      BufferedImage b = wood();
      rect(b, 0, 5, 15, 10, P);
      for (int x = 0; x < 16; x++) {
         int y = 6 + (x % 4 < 2 ? x % 4 : 4 - x % 4);
         px(b, x, y, BONE);
      }
      rect(b, 0, 4, 15, 4, shade(P, 0.6));
      rect(b, 0, 11, 15, 11, shade(P, 0.6));
      return b;
   }

   static BufferedImage feathers() {
      BufferedImage b = img();
      int[] cols = {0xE8402E, 0xF6C431, 0x3FBF3F, 0x2E8BE6, 0xE8402E};
      for (int i = 0; i < 5; i++) {
         int cx = 1 + i * 3;
         int h = 10 + (i % 2 == 0 ? 4 : 1);
         for (int y = 16 - h; y < 16; y++) {
            int w = y < 16 - h + 3 ? 0 : 1;
            for (int x = cx - w; x <= cx + w; x++) {
               px(b, x, y, y == 16 - h ? shade(cols[i], 1.2) : cols[i]);
            }
            px(b, cx, y, shade(cols[i], 0.7));
         }
      }
      return b;
   }

   static BufferedImage ring() {
      BufferedImage b = wood();
      for (int y = 0; y < 16; y++) {
         for (int x = 0; x < 16; x++) {
            double d = Math.hypot(x - 7.5, y - 7.5);
            px(b, x, y, ((int)d) % 3 == 0 ? WOOD_D : (((int)d) % 3 == 1 ? WOOD : WOOD_L));
         }
      }
      return b;
   }

   static BufferedImage mask() {
      BufferedImage b = face(0x2FB389, 3);
      // türkis-grüne Kriegsbemalung wie die Tiki Mask
      rect(b, 1, 4, 1, 12, 0x2FB389);
      rect(b, 14, 4, 14, 12, 0x2FB389);
      rect(b, 7, 2, 8, 4, 0xE8402E);
      return b;
   }

   static BufferedImage scales(int base, int dark) {
      BufferedImage b = img();
      for (int y = 0; y < 16; y++) {
         for (int x = 0; x < 16; x++) {
            int dx = (x + (y / 4 % 2) * 2) % 4;
            boolean edge = dx == 0 || y % 4 == 0;
            px(b, x, y, edge ? dark : ((x + y) % 7 == 0 ? shade(base, 1.15) : base));
         }
      }
      // Rauten-Muster
      for (int y = 0; y < 16; y++) {
         int w = Math.abs((y % 8) - 4);
         px(b, 7 - w, y, 0x2B4D18);
         px(b, 8 + w, y, 0x2B4D18);
      }
      return b;
   }

   static BufferedImage snakeFace() {
      BufferedImage b = scales(0x4E8F2E, 0x3A6B22);
      rect(b, 2, 4, 4, 6, 0xF6E04A);
      rect(b, 11, 4, 13, 6, 0xF6E04A);
      px(b, 3, 5, DARK);
      px(b, 12, 5, DARK);
      px(b, 6, 8, DARK);
      px(b, 9, 8, DARK);
      rect(b, 1, 11, 14, 13, 0x7A1E14);
      rect(b, 1, 10, 14, 10, 0x2B4D18);
      px(b, 3, 11, BONE);
      px(b, 3, 12, BONE);
      px(b, 12, 11, BONE);
      px(b, 12, 12, BONE);
      return b;
   }

   static BufferedImage fin() {
      BufferedImage b = img();
      for (int y = 1; y < 16; y++) {
         int x0 = 2 + (16 - y) / 3;
         int x1 = 2 + (y * 12) / 15;
         for (int x = x0; x <= Math.min(14, x1); x++) {
            px(b, x, y, x == x1 ? 0xB8C4CF : (y > 13 ? 0x5C6670 : 0x7C8A99));
         }
      }
      return b;
   }

   static String face(String tex) {
      return "{\"uv\":[0,0,16,16],\"texture\":\"#" + tex + "\"}";
   }

   static String box(double[] f, double[] t, String n, String s, String e, String w, String u, String d) {
      return String.format(java.util.Locale.ROOT, "{\"from\":[%s,%s,%s],\"to\":[%s,%s,%s],\"faces\":{\"north\":%s,\"south\":%s,\"east\":%s,\"west\":%s,\"up\":%s,\"down\":%s}}",
         f[0], f[1], f[2], t[0], t[1], t[2], face(n), face(s), face(e), face(w), face(u), face(d));
   }

   static String plane(double[] f, double[] t, String tex) {
      return String.format(java.util.Locale.ROOT, "{\"from\":[%s,%s,%s],\"to\":[%s,%s,%s],\"faces\":{\"north\":%s,\"south\":%s}}",
         f[0], f[1], f[2], t[0], t[1], t[2], face(tex), face(tex));
   }

   static void model(String id, String textures, String elements, double ty) throws Exception {
      json("models/item/" + id + ".json", "{\"textures\":{" + textures + "},\"elements\":[" + elements + "],\"display\":{\"fixed\":{\"translation\":[0," + ty
         + ",0],\"scale\":[1,1,1]}}}");
      json("items/" + id + ".json", "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"skynet:item/" + id + "\"}}");
   }

   static void generated(String id) throws Exception {
      json("models/item/" + id + ".json", "{\"parent\":\"minecraft:item/generated\",\"textures\":{\"layer0\":\"skynet:item/" + id + "\"}}");
      json("items/" + id + ".json", "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"skynet:item/" + id + "\"}}");
   }

   public static void main(String[] a) throws Exception {
      root = Path.of(a[0]);
      save(wood(), "tiki_wood");
      save(ring(), "tiki_top");
      save(feathers(), "tiki_feathers");
      String[] names = {"red", "green", "blue", "gold"};
      int[] cols = {0xD8342C, 0x3FAE3A, 0x2E7FD6, 0xF2B71F};
      for (int i = 0; i < 4; i++) {
         save(face(cols[i], i), "tiki_face_" + names[i]);
         save(band(cols[i]), "tiki_band_" + names[i]);
         String tx = "\"face\":\"skynet:item/tiki_face_" + names[i] + "\",\"wood\":\"skynet:item/tiki_wood\",\"top\":\"skynet:item/tiki_top\",\"band\":\"skynet:item/tiki_band_"
            + names[i] + "\",\"fe\":\"skynet:item/tiki_feathers\",\"particle\":\"skynet:item/tiki_wood\"";
         String el = box(new double[]{3, 0, 3}, new double[]{13, 16, 13}, "face", "face", "wood", "wood", "top", "top") + ","
            + box(new double[]{2.5, 16, 2.5}, new double[]{13.5, 19, 13.5}, "band", "band", "band", "band", "top", "top") + ","
            + box(new double[]{1, 6, 6}, new double[]{3, 11, 10}, "wood", "wood", "wood", "wood", "top", "top") + ","
            + box(new double[]{13, 6, 6}, new double[]{15, 11, 10}, "wood", "wood", "wood", "wood", "top", "top") + ","
            + plane(new double[]{3, 19, 8}, new double[]{13, 27, 8}, "fe");
         model("tiki_" + names[i], tx, el, -5.5);
      }
      save(mask(), "tiki_mask_face");
      String mtx = "\"face\":\"skynet:item/tiki_mask_face\",\"wood\":\"skynet:item/tiki_wood\",\"fe\":\"skynet:item/tiki_feathers\",\"particle\":\"skynet:item/tiki_wood\"";
      String mel = box(new double[]{2, 1, 6}, new double[]{14, 15, 10}, "face", "face", "wood", "wood", "wood", "wood") + ","
         + plane(new double[]{2, 13, 8}, new double[]{14, 23, 8}, "fe") + ","
         + box(new double[]{0, 6, 7}, new double[]{2, 9, 9}, "wood", "wood", "wood", "wood", "wood", "wood") + ","
         + box(new double[]{14, 6, 7}, new double[]{16, 9, 9}, "wood", "wood", "wood", "wood", "wood", "wood");
      model("tiki_mask", mtx, mel, -3.0);
      save(scales(0x4E8F2E, 0x3A6B22), "snake_skin");
      save(scales(0xCDBF5A, 0xA89A3E), "snake_belly");
      save(snakeFace(), "snake_face");
      String stx = "\"skin\":\"skynet:item/snake_skin\",\"belly\":\"skynet:item/snake_belly\",\"face\":\"skynet:item/snake_face\",\"particle\":\"skynet:item/snake_skin\"";
      model("snake_head", stx, box(new double[]{2, 4, 1}, new double[]{14, 11, 15}, "face", "skin", "skin", "skin", "skin", "belly") + ","
         + box(new double[]{4, 2, 1}, new double[]{5, 4, 2}, "belly", "belly", "belly", "belly", "belly", "belly") + ","
         + box(new double[]{11, 2, 1}, new double[]{12, 4, 2}, "belly", "belly", "belly", "belly", "belly", "belly"), 0.0);
      model("snake_body", stx, box(new double[]{3, 4, 3}, new double[]{13, 12, 13}, "skin", "skin", "skin", "skin", "skin", "belly"), 0.0);
      save(fin(), "shark_fin");
      generated("shark_fin");
      System.out.println("ok");
   }
}
