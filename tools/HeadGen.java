import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/**
 * Original-SkyBlock-Köpfe als feste Item-Modelle: Skin (64×64, 64×32 wird aufgefüllt) → textures/item/head/<id>.png,
 * Modell = Kopf 8×8×8 + Hut-Schicht 9×9×9, Gesicht auf Norden (zeigt nach Pop3D-Drehung zur Kamera).
 * Aufruf: java HeadGen.java <skins-ordner> <assets/skynet>
 */
public class HeadGen {
   static String face(double u0, double v0, double u1, double v1, String tex) {
      return String.format(java.util.Locale.ROOT, "{\"uv\":[%s,%s,%s,%s],\"texture\":\"#%s\"}", u0, v0, u1, v1, tex);
   }

   /** Box mit Skin-UVs; ou = Spalten-Versatz in UV-Einheiten (0 = Kopf, 8 = Hut). */
   static String box(double a, double b, double ou) {
      String n = face(2 + ou, 2, 4 + ou, 4, "s");
      String s = face(6 + ou, 2, 8 + ou, 4, "s");
      String e = face(0 + ou, 2, 2 + ou, 4, "s");
      String w = face(4 + ou, 2, 6 + ou, 4, "s");
      String up = face(2 + ou, 0, 4 + ou, 2, "s");
      String dn = face(4 + ou, 2, 6 + ou, 0, "s");
      return String.format(java.util.Locale.ROOT,
         "{\"from\":[%s,%s,%s],\"to\":[%s,%s,%s],\"faces\":{\"north\":%s,\"south\":%s,\"east\":%s,\"west\":%s,\"up\":%s,\"down\":%s}}",
         a, a, a, b, b, b, n, s, e, w, up, dn);
   }

   public static void main(String[] args) throws Exception {
      File in = new File(args[0]);
      Path root = Path.of(args[1]);
      Files.createDirectories(root.resolve("textures/item/head"));
      Files.createDirectories(root.resolve("models/item"));
      Files.createDirectories(root.resolve("items"));
      int n = 0;
      for (File f : in.listFiles((d, name) -> name.endsWith(".png"))) {
         String id = f.getName().replace(".png", "");
         BufferedImage src = ImageIO.read(f);
         BufferedImage sq = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
         for (int y = 0; y < Math.min(64, src.getHeight()); y++) {
            for (int x = 0; x < 64; x++) {
               sq.setRGB(x, y, src.getRGB(x, y));
            }
         }
         ImageIO.write(sq, "png", root.resolve("textures/item/head/" + id + ".png").toFile());
         String model = "{\"textures\":{\"s\":\"skynet:item/head/" + id + "\",\"particle\":\"skynet:item/head/" + id + "\"},\"elements\":["
            + box(4, 12, 0) + "," + box(3.5, 12.5, 8) + "],\"display\":{\"fixed\":{\"translation\":[0,0,0],\"scale\":[1,1,1]}}}";
         Files.writeString(root.resolve("models/item/head_" + id + ".json"), model, StandardCharsets.UTF_8);
         Files.writeString(root.resolve("items/head_" + id + ".json"),
            "{\"model\":{\"type\":\"minecraft:model\",\"model\":\"skynet:item/head_" + id + "\"}}", StandardCharsets.UTF_8);
         n++;
      }
      System.out.println("heads: " + n);
   }
}
