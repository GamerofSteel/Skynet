package net.skynet.experiments;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.skynet.Modules;
import net.skynet.Safe;
import net.skynet.gui.SkyNetSettings;

/** SkyNet Experiments: Solver für Chronomatron, Ultrasequencer und Superpairs. /skynetex öffnet die Einstellungen. */
public class ExperimentsClient implements ClientModInitializer {
   private static volatile boolean pending = false;

   public void onInitializeClient() {
      if (!Modules.on("experiments")) {
         return;
      }
      ExpConfig.load();
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynetex").executes(c -> {
         pending = true;
         return 1;
      })));
      ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
         if (screen instanceof AbstractContainerScreen<?> acs) {
            ScreenEvents.afterExtract(screen).register((sc, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks(); Safe.run("experiments draw", () -> Experiments.draw(acs, g)); });
            ScreenMouseEvents.allowMouseClick(screen).register((sc, e) -> {
               Safe.run("experiments click", () -> Experiments.onClick(acs, e.x(), e.y()));
               return true;
            });
         }
      });
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> ExpConfig.flush());
      ClientTickEvents.END_CLIENT_TICK.register(mc -> Safe.run("experiments tick", () -> {
         if (pending) {
            pending = false;
            mc.gui.setScreen(new ExperimentsScreen());
         }
         Experiments.tick(mc);
      }));
   }
}
