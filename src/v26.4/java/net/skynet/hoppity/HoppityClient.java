package net.skynet.hoppity;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.skynet.Modules;
import net.skynet.Safe;
import net.skynet.common.HudBox;
import net.skynet.common.Theme;

/** SkyNet Hoppity & Rift: Eier, Chocolate Factory, Rift-Zeit. */
public class HoppityClient implements ClientModInitializer {
   private static int ticks = 0;

   public void onInitializeClient() {
      if (!Modules.on("hoppity")) {
         return;
      }
      HoppityConfig.load();
      HudBox eggs = HudBox.registerCard("hoppity", "Hoppity's Hunt", 0xFFFF8AD0, 0.86F, 0.3F, () -> HoppityConfig.D.hudPos, HoppityConfig::save, Eggs::visible, Eggs::card);
      HudBox rift = HudBox.registerCard("rift", "Rift", 0xFFB45CFF, 0.005F, 0.3F, () -> HoppityConfig.D.riftPos, HoppityConfig::save, Rift::visible, Rift::card);
      ClientReceiveMessageEvents.GAME.register((m, overlay) -> {
         if (!overlay) {
            Safe.run("hoppity chat", () -> Eggs.onChat(Theme.strip(m.getString()).trim()));
            Safe.run("factory chat", () -> Factory.onChat(Theme.strip(m.getString()).trim()));
         }
      });
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_hoppity", "hud"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("hoppity hud", () -> {
         eggs.render(g);
         rift.render(g);
      }); });
      ClientTickEvents.END_CLIENT_TICK.register(mc -> Safe.run("hoppity tick", () -> {
         Rift.tick(mc);
         Safe.run("factory", () -> Factory.tick(mc));
         if (++ticks % 20 == 0 && mc.gui.screen() instanceof AbstractContainerScreen<?> s) {
            Eggs.read(s);
         }
         if (ticks % 100 == 0) {
            HoppityConfig.flush();
         }
      }));
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> HoppityConfig.flush());
   }
}
