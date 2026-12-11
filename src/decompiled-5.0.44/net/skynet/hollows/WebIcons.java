package net.skynet.hollows;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

public final class WebIcons {
   private static final Map<String, WebIcons.Tex> READY = new ConcurrentHashMap<>();
   private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
   private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
   private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("icons");
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).followRedirects(Redirect.NORMAL).build();
   private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> {
      Thread t = new Thread(r, "SkyNet-Hollows-Icons");
      t.setDaemon(true);
      return t;
   });

   private WebIcons() {
   }

   private static String key(String tag) {
      return tag.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
   }

   public static WebIcons.Tex get(String tag) {
      WebIcons.Tex t = READY.get(tag);
      if (t == null && !FAILED.contains(tag) && PENDING.add(tag)) {
         POOL.submit(
            () -> {
               try {
                  Path file = DIR.resolve(key(tag) + ".png");
                  byte[] bytes;
                  if (Files.exists(file)) {
                     bytes = Files.readAllBytes(file);
                  } else {
                     HttpResponse<byte[]> res = HTTP.send(
                        HttpRequest.newBuilder(URI.create("https://sky.coflnet.com/static/icon/" + tag))
                           .header("User-Agent", "SkyNet-Hollows/1.0")
                           .timeout(Duration.ofSeconds(20L))
                           .GET()
                           .build(),
                        BodyHandlers.ofByteArray()
                     );
                     if (res.statusCode() != 200) {
                        throw new IllegalStateException();
                     }

                     bytes = res.body();
                     Files.createDirectories(DIR);
                     Files.write(file, bytes);
                  }

                  byte[] data = toPng(bytes);
                  Minecraft.getInstance().execute(() -> {
                     try {
                        NativeImage img = NativeImage.read(data);
                        Identifier id = Identifier.fromNamespaceAndPath("skynet_hollows", "icon/" + key(tag));
                        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "skynet hollows " + tag, img));
                        READY.put(tag, new WebIcons.Tex(id, img.getWidth(), img.getHeight()));
                     } catch (Exception e) {
                        FAILED.add(tag);
                     }
                  });
               } catch (Exception e) {
                  FAILED.add(tag);
               }
            }
         );
         return null;
      } else {
         return t;
      }
   }

   private static byte[] toPng(byte[] b) throws IOException {
      if (b.length > 8 && (b[0] & 255) == 137 && b[1] == 80 && b[2] == 78 && b[3] == 71) {
         return b;
      }

      BufferedImage src = ImageIO.read(new ByteArrayInputStream(b));
      if (src == null) {
         throw new IOException("unknown image format");
      }

      BufferedImage argb = new BufferedImage(src.getWidth(), src.getHeight(), 2);
      Graphics2D g = argb.createGraphics();
      g.drawImage(src, 0, 0, null);
      g.dispose();
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      ImageIO.write(argb, "png", out);
      return out.toByteArray();
   }

   public static void draw(GuiGraphicsExtractor g, String tag, int x, int y, int size, int color) {
      WebIcons.Tex t = get(tag);
      if (t != null) {
         g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x, y, 0.0F, 0.0F, size, size, t.w(), t.h(), t.w(), t.h());
      } else {
         int c = size / 2;

         for (int i = 0; i < c; i++) {
            g.fill(x + c - i, y + i, x + c + i + 1, y + i + 1, color);
         }

         for (int i = 0; i < c; i++) {
            g.fill(x + i, y + c + i, x + size - i, y + c + i + 1, color);
         }
      }
   }

   public record Tex(Identifier id, int w, int h) {
   }
}
