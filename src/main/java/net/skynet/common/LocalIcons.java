package net.skynet.common;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

public final class LocalIcons {
   public static final LocalIcons SLAYER = new LocalIcons("slayer");
   public static final LocalIcons DIANA = new LocalIcons("diana");
   private static final int SIZE = 64;
   private static final Map<String, String> KEYS = new ConcurrentHashMap<>();
   public final Path DIR;
   private final String part;
   private final Map<String, LocalIcons.Tex> ready = new ConcurrentHashMap<>();
   private final Set<String> missing = ConcurrentHashMap.newKeySet();

   private LocalIcons(String part) {
      this.part = part;
      this.DIR = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve(part + "-icons");
   }

   static String key(String name) {
      String k = KEYS.get(name);
      if (k == null) {
         k = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
         if (KEYS.size() > 4096) {
            KEYS.clear();
         }
         KEYS.put(name, k);
      }
      return k;
   }

   public void reload() {
      try {
         Files.createDirectories(this.DIR);
      } catch (Exception var2) {
      }

      this.missing.clear();
   }

   private Path find(String name) {
      String k = key(name);
      if (!Files.isDirectory(this.DIR)) {
         return null;
      }

      try (Stream<Path> s = Files.list(this.DIR)) {
         return s.filter(p -> {
            String f = p.getFileName().toString();
            int dot = f.lastIndexOf(46);
            if (dot < 0) {
               return false;
            }

            String ext = f.substring(dot + 1).toLowerCase(Locale.ROOT);
            return (ext.equals("png") || ext.equals("gif") || ext.equals("jpg") || ext.equals("jpeg")) && key(f.substring(0, dot)).equals(k);
         }).findFirst().orElse(null);
      } catch (Exception e) {
         return null;
      }
   }

   public LocalIcons.Tex get(String name) {
      if (name != null && !name.isBlank()) {
         String k = key(name);
         LocalIcons.Tex t = this.ready.get(k);
         if (t == null && !this.missing.contains(k)) {
            Path p = this.find(name);
            byte[] bundled = null;
            if (p == null) {
               // Fallback: mit der Mod ausgelieferte Icons (z. B. Slayer-Fragments).
               try (java.io.InputStream in = LocalIcons.class.getResourceAsStream("/assets/skynet/icons/" + k + ".png")) {
                  if (in != null) {
                     bundled = in.readAllBytes();
                  }
               } catch (Exception var9) {
               }

               if (bundled == null) {
                  this.missing.add(k);
                  return null;
               }
            }

            try {
               NativeImage img = NativeImage.read(shrink(bundled != null ? bundled : Files.readAllBytes(p)));
               Identifier id = Identifier.fromNamespaceAndPath("skynet", this.part + "_local/" + k);
               Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "skynet " + this.part + " local " + k, img));
               t = new LocalIcons.Tex(id, img.getWidth(), img.getHeight());
               this.ready.put(k, t);
               return t;
            } catch (Exception e) {
               this.missing.add(k);
               return null;
            }
         } else {
            return t;
         }
      } else {
         return null;
      }
   }

   private static byte[] shrink(byte[] b) throws IOException {
      BufferedImage src = ImageIO.read(new ByteArrayInputStream(b));
      if (src == null) {
         throw new IOException("unknown image format");
      }

      src = WebIcons.trim(src);
      double sc = Math.min(1.0, 64.0 / Math.max(src.getWidth(), src.getHeight()));
      int w = Math.max(1, (int)Math.round(src.getWidth() * sc));
      int h = Math.max(1, (int)Math.round(src.getHeight() * sc));
      BufferedImage out = new BufferedImage(w, h, 2);
      Graphics2D g = out.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g.drawImage(src, 0, 0, w, h, null);
      g.dispose();
      ByteArrayOutputStream bo = new ByteArrayOutputStream();
      ImageIO.write(out, "png", bo);
      return bo.toByteArray();
   }

   public boolean draw(GuiGraphicsExtractor g, String name, int x, int y, int size) {
      LocalIcons.Tex t = this.get(name);
      if (t == null) {
         return false;
      }

      float sc = (float)size / Math.max(t.w(), t.h());
      int dw = Math.max(1, Math.round(t.w() * sc));
      int dh = Math.max(1, Math.round(t.h() * sc));
      g.blit(RenderPipelines.GUI_TEXTURED, t.id(), x + (size - dw) / 2, y + (size - dh) / 2, 0.0F, 0.0F, dw, dh, t.w(), t.h(), t.w(), t.h());
      return true;
   }

   public record Tex(Identifier id, int w, int h) {
   }
}
