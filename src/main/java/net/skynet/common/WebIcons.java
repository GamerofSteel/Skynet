package net.skynet.common;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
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
   private static final long RETRY_MS = 300000L;
   private static final Map<String, WebIcons.Tex> READY = new ConcurrentHashMap<>();
   private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
   private static final Map<String, Long> FAILED = new ConcurrentHashMap<>();
   private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("icons");
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10L)).followRedirects(Redirect.NORMAL).build();
   private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> {
      Thread t = new Thread(r, "SkyNet-Icons");
      t.setDaemon(true);
      return t;
   });

   private WebIcons() {
   }

   private static String key(String tag) {
      return tag.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
   }

   private static boolean failedRecently(String tag) {
      Long at = FAILED.get(tag);
      if (at == null) {
         return false;
      }

      if (System.currentTimeMillis() - at < 300000L) {
         return true;
      }

      FAILED.remove(tag);
      return false;
   }

   /** true, wenn es dieses Bild (derzeit) nicht gibt. */
   public static boolean failed(String tag) {
      return failedRecently(tag);
   }

   public static WebIcons.Tex get(String tag) {
      if (tag != null && !tag.isEmpty()) {
         WebIcons.Tex t = READY.get(tag);
         if (t == null && !failedRecently(tag) && PENDING.add(tag)) {
            POOL.submit(
               () -> {
                  try {
                     Path file = DIR.resolve(key(tag) + ".png");
                     byte[] bytes;
                     if (Files.exists(file)) {
                        bytes = Files.readAllBytes(file);
                     } else {
                        HttpResponse<byte[]> res = HTTP.send(
                           HttpRequest.newBuilder(URI.create(tag.startsWith("https://") ? tag : "https://sky.coflnet.com/static/icon/" + tag))
                              .header("User-Agent", "SkyNet/1.0")
                              .timeout(Duration.ofSeconds(20L))
                              .GET()
                              .build(),
                           BodyHandlers.ofByteArray()
                        );
                        if (res.statusCode() != 200) {
                           FAILED.put(tag, Long.MAX_VALUE);
                           PENDING.remove(tag);
                           return;
                        }

                        bytes = res.body();
                        Files.createDirectories(DIR);
                        Files.write(file, bytes);
                     }

                     if (!tag.startsWith("https://") && isPlaceholder(bytes)) {
                        // Coflnet liefert für Items mit eigenem Hypixel-Modell (z. B. Sven-Drops) nur ein Papier-Bild:
                        // als "fehlt" behandeln, damit das Wiki-Bild genommen wird.
                        FAILED.put(tag, Long.MAX_VALUE);
                        PENDING.remove(tag);
                        return;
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
                        }

                        PENDING.remove(tag);
                     });
                  } catch (Exception e) {
                     try {
                        Files.deleteIfExists(DIR.resolve(key(tag) + ".png"));
                     } catch (Exception var4) {
                     }

                     FAILED.put(tag, System.currentTimeMillis());
                     PENDING.remove(tag);
                  }
               }
            );
            return null;
         } else {
            return t;
         }
      } else {
         return null;
      }
   }

   private static final Set<String> PLACEHOLDERS = Set.of("994376227dac7b5a257df63c5f5bea3d22bc2e32df9b7d203c4a9d1c07f6721d");

   static boolean isPlaceholder(byte[] b) {
      try {
         byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(b);
         StringBuilder sb = new StringBuilder();

         for (byte x : d) {
            sb.append(String.format("%02x", x & 255));
         }

         return PLACEHOLDERS.contains(sb.toString());
      } catch (Exception e) {
         return false;
      }
   }

   /**
    * Durchsichtigen Rand wegschneiden und quadratisch mit festem Rand (1/16 je Seite, wie Vanilla-Items im Slot)
    * neu setzen: Bilder mit viel Leerraum wirken sonst kleiner als andere (z. B. im Wheel).
    */
   public static BufferedImage trim(BufferedImage src) {
      int w = src.getWidth(), h = src.getHeight();
      int x0 = w, y0 = h, x1 = -1, y1 = -1;
      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            if ((src.getRGB(x, y) >>> 24) > 16) {
               if (x < x0) x0 = x;
               if (x > x1) x1 = x;
               if (y < y0) y0 = y;
               if (y > y1) y1 = y;
            }
         }
      }
      if (x1 < 0) {
         return src;
      }
      int bw = x1 - x0 + 1, bh = y1 - y0 + 1;
      int side = Math.max(1, (int)Math.ceil(Math.max(bw, bh) * 16.0 / 14.0));
      if (side >= w && side >= h && w == h && bw >= w - 2 && bh >= h - 2) {
         return src;
      }
      BufferedImage out = new BufferedImage(side, side, 2);
      Graphics2D g = out.createGraphics();
      g.drawImage(src, (side - bw) / 2, (side - bh) / 2, (side - bw) / 2 + bw, (side - bh) / 2 + bh, x0, y0, x1 + 1, y1 + 1, null);
      g.dispose();
      return out;
   }

   private static byte[] toPng(byte[] b) throws IOException {
      BufferedImage src = ImageIO.read(new ByteArrayInputStream(b));
      if (src == null) {
         throw new IOException("unknown image format");
      }

      BufferedImage tr = trim(src);
      boolean trimmed = tr != src;
      src = tr;
      double sc = Math.min(1.0, 64.0 / Math.max(src.getWidth(), src.getHeight()));
      boolean png = b.length > 8 && (b[0] & 255) == 137 && b[1] == 80 && b[2] == 78 && b[3] == 71;
      if (png && sc >= 1.0 && !trimmed) {
         return b;
      }

      int w = Math.max(1, (int)Math.round(src.getWidth() * sc));
      int h = Math.max(1, (int)Math.round(src.getHeight() * sc));
      BufferedImage argb = new BufferedImage(w, h, 2);
      Graphics2D g = argb.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
      g.drawImage(src, 0, 0, w, h, null);
      g.dispose();
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      ImageIO.write(argb, "png", out);
      return out.toByteArray();
   }

   public static boolean tryDraw(GuiGraphicsExtractor g, String tag, int x, int y, int size) {
      WebIcons.Tex t = get(tag);
      if (t == null) {
         return false;
      }

      float sc = (float)size / Math.max(t.w(), t.h());
      int dw = Math.max(1, Math.round(t.w() * sc));
      int dh = Math.max(1, Math.round(t.h() * sc));
      g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x + (size - dw) / 2, y + (size - dh) / 2, 0.0F, 0.0F, dw, dh, t.w(), t.h(), t.w(), t.h());
      return true;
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
