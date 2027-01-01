package net.skynet.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionfc;

/** Alles, was sich zwischen den Minecraft-Versionen unterscheidet (26.2). Gleiche Methoden in src/v26.3. */
public final class Mc {
   private Mc() {
   }

   /** 0 = links, 1 = rechts, 2 = Mitte, ab 3 Zusatztasten. */
   public static int button(MouseButtonEvent e) {
      return e.button();
   }

   public static void openUri(String url) {
      Util.getPlatform().openUri(url);
   }

   public static void rotate(PoseStack ps, Quaternionfc q) {
      ps.mulPose(q);
   }

   public static void fireworks(ClientLevel lv, Vec3 p, List<FireworkExplosion> l) {
      lv.createFireworks(p.x, p.y, p.z, 0.0, 0.0, 0.0, l);
   }

   /** Meldet ein HUD-Fenster an (die Signatur der Fabric API wechselt mit 26.4). */
   public static void hud(String namespace, java.util.function.Consumer<net.minecraft.client.gui.GuiGraphicsExtractor> draw) {
      net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(net.minecraft.resources.Identifier.fromNamespaceAndPath(namespace, "hud"), (g, dt) -> draw.accept(g));
   }

   public static boolean solid(BlockState st) {
      return st.blocksMotion();
   }

   public static boolean enderman(Entity e) {
      return e instanceof EnderMan;
   }

   /** Block in der Hand eines Enderman, sonst null. */
   public static BlockState carried(Entity e) {
      return e instanceof EnderMan m ? m.getCarriedBlock() : null;
   }

   public static boolean fullscreen(Minecraft mc) {
      return mc.getWindow().isFullscreen();
   }

   /** Ausschnitt (rw x rh ab u/v) einer Textur gestreckt auf w x h, eingefaerbt */
   public static void tex(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.resources.Identifier id, int x, int y, float u, float v, int w, int h, int rw, int rh, int tw, int th, int tint) {
      g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, id, x, y, u, v, w, h, rw, rh, tw, th, tint);
   }
}
