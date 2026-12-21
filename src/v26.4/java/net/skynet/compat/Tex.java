package net.skynet.compat;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/**
 * 26.4: Ersatz für DynamicTexture. Wie FaviconTexture: Bild hochladen (TextureResources.from2dImage) und über einen
 * ExternalTextureProvider registrieren. Der Provider schließt die Ressourcen nicht selbst, daher merken wir sie uns.
 * Das Bild bleibt offen, damit pixels() wie DynamicTexture.getPixels() funktioniert.
 */
public final class Tex {
   private record Entry(TextureResources res, NativeImage img) {
   }

   private static final Map<Identifier, Entry> MAP = new ConcurrentHashMap<>();

   private Tex() {
   }

   /** Registriert (oder ersetzt) die Textur id mit dem Bild img. Das Bild gehört danach Tex. */
   public static void register(Identifier id, Supplier<String> label, NativeImage img) {
      TextureManager tm = Minecraft.getInstance().getTextureManager();
      Entry old = MAP.remove(id);
      if (old != null) {
         tm.release(id);
      }
      TextureResources res = TextureResources.from2dImage(label, img);
      MAP.put(id, new Entry(res, img));
      tm.registerProvider(id, new ExternalTextureProvider(res));
      if (old != null) {
         old.res().close();
         if (old.img() != img) {
            old.img().close();
         }
      }
   }

   /** Bild einer mit register angelegten Textur, sonst null. */
   public static NativeImage pixels(Identifier id) {
      Entry e = MAP.get(id);
      return e == null ? null : e.img();
   }

   /** Nach Änderungen an pixels(id) neu hochladen. */
   public static void upload(Identifier id) {
      Entry e = MAP.get(id);
      if (e != null) {
         register(id, () -> "skynet " + id, e.img());
      }
   }

   public static void release(Identifier id) {
      Entry e = MAP.remove(id);
      Minecraft.getInstance().getTextureManager().release(id);
      if (e != null) {
         e.res().close();
         e.img().close();
      }
   }
}
