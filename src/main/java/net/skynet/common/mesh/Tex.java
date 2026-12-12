package net.skynet.common.mesh;

/** Textur: Resource-ID „namespace:pfad.png“ und Größe in Pixeln. */
public record Tex(String id, int w, int h) {
   /** Vanilla-Blocktextur (16×16). */
   public static Tex block(String name) {
      return new Tex("minecraft:textures/block/" + name + ".png", 16, 16);
   }

   /** Animierte Vanilla-Blocktextur (Streifen aus 16×16-Bildern). */
   public static Tex anim(String name, int frames) {
      return new Tex("minecraft:textures/block/" + name + ".png", 16, 16 * frames);
   }

   /** Mitgelieferte SkyNet-Textur. */
   public static Tex sky(String path, int w, int h) {
      return new Tex("skynet:textures/" + path + ".png", w, h);
   }

   /** Original-Kopf einer Kreatur (64×64-Skin). */
   public static Tex head(String key) {
      return sky("item/head/" + key, 64, 64);
   }

   public static final Tex WHITE = block("white_concrete");
}
