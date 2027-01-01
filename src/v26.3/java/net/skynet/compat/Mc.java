package net.skynet.compat;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import java.net.URI;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionfc;

/** Alles, was sich zwischen den Minecraft-Versionen unterscheidet (26.3, SDL statt GLFW). Gleiche Methoden in src/v26.2. */
public final class Mc {
   private Mc() {
   }

   /** 0 = links, 1 = rechts, 2 = Mitte, ab 3 Zusatztasten (SDL zählt links 1, Mitte 2, rechts 3). */
   public static int button(MouseButtonEvent e) {
      return switch (e.button()) {
         case InputConstants.MOUSE_BUTTON_LEFT -> 0;
         case InputConstants.MOUSE_BUTTON_RIGHT -> 1;
         case InputConstants.MOUSE_BUTTON_MIDDLE -> 2;
         default -> e.button() - 1;
      };
   }

   public static void openUri(String url) {
      try {
         Blaze3D.openUri(URI.create(url));
      } catch (IllegalArgumentException e) {
         org.slf4j.LoggerFactory.getLogger("SkyNet").warn("bad link: {}", e.toString());
      }
   }

   public static void rotate(PoseStack ps, Quaternionfc q) {
      ps.mulPose(new Matrix4f().rotation(q));
   }

   public static void fireworks(ClientLevel lv, Vec3 p, List<FireworkExplosion> l) {
      lv.createFireworks(p.x, p.y, p.z, 0.0, 0.0, 0.0, l, false);
   }

   /** Meldet ein HUD-Fenster an (die Signatur der Fabric API wechselt mit 26.4). */
   public static void hud(String namespace, java.util.function.Consumer<net.minecraft.client.gui.GuiGraphicsExtractor> draw) {
      net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(net.minecraft.resources.Identifier.fromNamespaceAndPath(namespace, "hud"), (g, dt) -> draw.accept(g));
   }

   public static boolean solid(BlockState st) {
      return st.isSolid() && !st.is(Blocks.COBWEB) && !st.is(Blocks.BAMBOO_SAPLING);
   }

   public static boolean enderman(Entity e) {
      return e instanceof Enderman;
   }

   /** Block in der Hand eines Enderman, sonst null. */
   public static BlockState carried(Entity e) {
      return e instanceof Enderman m ? m.getCarriedBlock() : null;
   }

   public static boolean fullscreen(Minecraft mc) {
      return mc.options.fullscreen().get();
   }

   // ---- nur für Klassen ohne Quelltext: tools/Port263 biegt deren Aufrufe hierher um ----

   /** Tastencode im alten Zahlenraum (nur die dort benutzten Tasten). */
   public static int key(KeyEvent e) {
      return switch (e.key()) {
         case InputConstants.KEY_R -> 82;
         case InputConstants.KEY_ESCAPE -> 256;
         default -> -1;
      };
   }

   /** Alte Standardtaste (Buchstabe als ASCII) → neuer Code. */
   public static int keyCode(int old) {
      return old >= 'A' && old <= 'Z' ? InputConstants.KEY_A + old - 'A' : InputConstants.UNKNOWN.getValue();
   }

   public static void openUri(net.minecraft.util.Util.OS os, String url) {
      openUri(url);
   }

   /** Ausschnitt (rw x rh ab u/v) einer Textur gestreckt auf w x h, eingefaerbt */
   public static void tex(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.resources.Identifier id, int x, int y, float u, float v, int w, int h, int rw, int rh, int tw, int th, int tint) {
      g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, id, x, y, u, v, w, h, rw, rh, tw, th, tint);
   }
}
