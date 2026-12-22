package net.skynet.crimson;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.skynet.Modules;
import net.skynet.Safe;
import net.skynet.common.Fx;
import net.skynet.common.HudBox;
import net.skynet.common.Theme;
import net.skynet.common.World;

/** SkyNet Crimson Isle: /skynetci */
public class CrimsonClient implements ClientModInitializer {
   private static int ticks = 0;

   public void onInitializeClient() {
      if (!Modules.on("crimson")) {
         return;
      }
      CrimsonConfig.load();
      HudBox box = HudBox.registerCard("crimson", "Crimson Isle", 0xFFFF7A3C, 0.005F, 0.3F, () -> CrimsonConfig.D.hudPos, CrimsonConfig::save, Crimson::visible, Crimson::card);
      ClientReceiveMessageEvents.GAME.register((m, overlay) -> {
         if (!overlay) {
            Safe.run("crimson chat", () -> {
               String l = Theme.strip(m.getString()).trim();
               Kuudra.onChat(l, System.currentTimeMillis());
               Crimson.onChat(l);
               Dojo.onChat(l);
            });
         }
      });
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_crimson", "hud"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("crimson hud", () -> box.render(g)); });
      ClientTickEvents.END_CLIENT_TICK.register(mc -> Safe.run("crimson tick", () -> {
         Crimson.tick(mc);
         Safe.run("kuudra marks", () -> KuudraMarks.tick(mc));
         Safe.run("dojo", () -> Dojo.tick(mc));
         if (++ticks % 100 == 0) {
            CrimsonConfig.flush();
         }
      }));
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> CrimsonConfig.flush());
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynetci").executes(c -> {
         Fx.msg("§6[SkyNet Crimson]", "§7Area §f" + World.area() + " §7· tier §f" + Kuudra.tier + " §7· phase §f" + Kuudra.phaseName() + " §7· best §f" + CrimsonConfig.D.best + " §7· " + KuudraMarks.debug() + " · " + Dojo.debug());
         return 1;
      }).then(ClientCommands.literal("resetbest").executes(c -> {
         CrimsonConfig.D.best.clear();
         CrimsonConfig.save();
         Fx.msg("§6[SkyNet Crimson]", "§7Kuudra best times cleared.");
         return 1;
      }))));
   }

   /** Aus QolClient.overlays (vor dem Tooltip). */
   public static void menu(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      if (Modules.on("crimson")) {
         Kuudra.menu(s, g);
         Crimson.menu(s, g);
      }
   }
}
