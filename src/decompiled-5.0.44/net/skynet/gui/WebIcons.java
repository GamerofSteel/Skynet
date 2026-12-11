package net.skynet.gui;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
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
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

public final class WebIcons {
   private static final Map<String, WebIcons.Tex> READY = new ConcurrentHashMap<>();
   private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
   private static final Map<String, Long> FAILED = new ConcurrentHashMap<>();
   private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("icons");
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).followRedirects(Redirect.NORMAL).build();
   private static final ExecutorService POOL = Executors.newFixedThreadPool(4, r -> {
      Thread t = new Thread(r, "SkyNet-Icons");
      t.setDaemon(true);
      return t;
   });
   private static final Map<String, String> URLS = new ConcurrentHashMap<>();

   private static boolean failed(String k) {
      Long at = FAILED.get(k);
      if (at == null) {
         return false;
      } else if (System.currentTimeMillis() - at > 300000L) {
         FAILED.remove(k);
         return false;
      } else {
         return true;
      }
   }

   private WebIcons() {
   }

   private static String key(String tag) {
      return tag.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
   }

   public static WebIcons.Tex get(String raw) {
      if (raw == null) {
         return null;
      } else {
         int semi = raw.indexOf(59);
         String tag = semi > 0 ? "PET_" + raw.substring(0, semi) : raw;
         WebIcons.Tex t = READY.get(tag);
         if (t == null && !failed(tag) && PENDING.add(tag)) {
            POOL.submit(() -> load(tag));
            return null;
         } else {
            return t;
         }
      }
   }

   public static WebIcons.Tex getUrl(String key, String url) {
      WebIcons.Tex t = READY.get(key);
      if (t == null && !failed(key) && PENDING.add(key)) {
         URLS.put(key, url);
         POOL.submit(() -> load(key));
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

   private static void load(String tag) {
      try {
         Path file = DIR.resolve(key(tag) + ".png");
         byte[] bytes;
         if (Files.exists(file) && !URLS.containsKey(tag)) {
            bytes = Files.readAllBytes(file);
         } else {
            String url = URLS.getOrDefault(tag, "https://sky.coflnet.com/static/icon/" + URLEncoder.encode(tag, StandardCharsets.UTF_8));
            HttpResponse<byte[]> res = HTTP.send(
               HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "SkyNet-Mod/2.2").timeout(Duration.ofSeconds(20L)).GET().build(),
               BodyHandlers.ofByteArray()
            );
            if (res.statusCode() != 200 || res.body().length < 8) {
               throw new IllegalStateException("HTTP " + res.statusCode());
            }

            bytes = res.body();
            if (!URLS.containsKey(tag)) {
               Files.createDirectories(DIR);
               Files.write(file, bytes);
            }
         }

         byte[] data = toPng(bytes);
         Minecraft.getInstance().execute(() -> {
            try {
               NativeImage img = NativeImage.read(data);
               Identifier id = Identifier.fromNamespaceAndPath("skynet", "icon/" + key(tag));
               Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "skynet icon " + tag, img));
               READY.put(tag, new WebIcons.Tex(id, img.getWidth(), img.getHeight()));
            } catch (Exception e) {
               FAILED.put(tag, System.currentTimeMillis());
               PENDING.remove(tag);
            }
         });
      } catch (Exception e) {
         FAILED.put(tag, System.currentTimeMillis());
         PENDING.remove(tag);
      }
   }

   public record Tex(Identifier id, int w, int h) {
   }
}
