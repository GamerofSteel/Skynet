package net.skynet.music;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

public final class Cover {
   private static final Map<String, Cover.Tex> READY = new ConcurrentHashMap<>();
   private static final Set<String> PENDING = ConcurrentHashMap.newKeySet();
   private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
   private static final ArrayDeque<String> ORDER = new ArrayDeque<>();
   private static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> {
      Thread t = new Thread(r, "SkyNet-Music-Covers");
      t.setDaemon(true);
      return t;
   });
   private static int counter = 0;

   private Cover() {
   }

   private static Cover.Tex get(String url) {
      if (url != null && !url.isEmpty()) {
         Cover.Tex t = READY.get(url);
         if (t == null && !FAILED.contains(url) && PENDING.add(url)) {
            POOL.submit(
               () -> {
                  try {
                     HttpResponse<byte[]> res = Http.CLIENT
                        .send(
                           HttpRequest.newBuilder(URI.create(url))
                              .header("User-Agent", "SkyNet-Music/1.0 (Minecraft mod)")
                              .timeout(Duration.ofSeconds(20L))
                              .GET()
                              .build(),
                           BodyHandlers.ofByteArray()
                        );
                     if (res.statusCode() != 200) {
                        throw new IllegalStateException();
                     }

                     byte[] png = toSmallPng(res.body());
                     Minecraft.getInstance().execute(() -> {
                        try {
                           NativeImage img = NativeImage.read(png);
                           Identifier id = Identifier.fromNamespaceAndPath("skynet_music", "cover/" + counter++);
                           Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "skynet music cover", img));
                           READY.put(url, new Cover.Tex(id, img.getWidth(), img.getHeight()));
                           ORDER.addLast(url);

                           while (ORDER.size() > 160) {
                              Cover.Tex old = READY.remove(ORDER.pollFirst());
                              if (old != null) {
                                 Minecraft.getInstance().getTextureManager().release(old.id());
                              }
                           }
                        } catch (Exception e) {
                           FAILED.add(url);
                        }

                        PENDING.remove(url);
                     });
                  } catch (Exception e) {
                     FAILED.add(url);
                     PENDING.remove(url);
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

   private static byte[] toSmallPng(byte[] b) throws IOException {
      BufferedImage src = ImageIO.read(new ByteArrayInputStream(b));
      if (src == null) {
         throw new IOException("unknown image format");
      }

      int s = 96;
      BufferedImage out = new BufferedImage(s, s, 2);
      Graphics2D g = out.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      int side = Math.min(src.getWidth(), src.getHeight());
      int ox = (src.getWidth() - side) / 2;
      int oy = (src.getHeight() - side) / 2;
      g.drawImage(src, 0, 0, s, s, ox, oy, ox + side, oy + side, null);
      g.dispose();
      ByteArrayOutputStream bo = new ByteArrayOutputStream();
      ImageIO.write(out, "png", bo);
      return bo.toByteArray();
   }

   public static void draw(GuiGraphicsExtractor g, String url, int x, int y, int size, int accent) {
      Cover.Tex t = get(url);
      if (t != null) {
         g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x, y, 0.0F, 0.0F, size, size, t.w(), t.h(), t.w(), t.h());
      } else {
         Theme.round(g, x, y, size, size, -15393746);
         g.fillGradient(x, y, x + size, y + size, Theme.alpha(accent, 80), Theme.alpha(accent, 16));
         int u = Math.max(1, size / 12);
         int cx = x + size / 2;
         int cy = y + size / 2;
         g.fill(cx - 3 * u, cy + u, cx, cy + 3 * u, Theme.alpha(accent, 221));
         g.fill(cx - u, cy - 4 * u, cx, cy + 2 * u, Theme.alpha(accent, 221));
         g.fill(cx - u, cy - 4 * u, cx + 3 * u, cy - 3 * u, Theme.alpha(accent, 221));
      }
   }

   private record Tex(Identifier id, int w, int h) {
   }
}
