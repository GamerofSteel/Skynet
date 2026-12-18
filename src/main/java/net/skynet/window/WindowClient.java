package net.skynet.window;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Type;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.skynet.Safe;
import net.skynet.common.Fx;

/** SkyNet Window: /skynet window (Menü), /skynet window debug, freie Taste in SkyNet Settings. */
public class WindowClient implements ClientModInitializer {
   private static boolean open;

   public void onInitializeClient() {
      Dock.load();
      Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet_window", "main"));
      KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_window.open", Type.KEYSYM, InputConstants.UNKNOWN.getValue(), cat));
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynet").then(ClientCommands.literal("window")
         .executes(c -> {
            open = true;
            return 1;
         })
         .then(ClientCommands.literal("debug").executes(c -> {
            Safe.run("window debug", () -> Fx.msg("§d[SkyNet]", "§7" + Dock.debug(Minecraft.getInstance())));
            return 1;
         })))));
      ClientTickEvents.END_CLIENT_TICK.register(mc -> {
         while (key.consumeClick()) {
            open = open || mc.gui.screen() == null;
         }
         if (open) {
            open = false;
            mc.gui.setScreen(new WindowScreen());
         }
         Safe.run("window dock", () -> Dock.tick(mc));
      });
      HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.fromNamespaceAndPath("skynet_window", "hint"),
         (g, dt) -> Safe.run("window hint", () -> {
            if (Minecraft.getInstance().gui.screen() == null) {
               Dock.hint(g);
            }
         }));
      ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> ScreenEvents.afterExtract(screen)
         .register((sc, g, mx, my, pt) -> Safe.run("window hint", () -> Dock.hint(g))));
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Dock.stop());
   }
}
