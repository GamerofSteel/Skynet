package net.skynet.foraging;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.resources.Identifier;
import net.skynet.Modules;
import net.skynet.Safe;
import net.skynet.common.Fx;
import net.skynet.common.HudBox;
import net.skynet.common.HudMoveScreen;

/** SkyNet Foraging: /skynetfo [solver|reset|hud|tree] */
public class ForagingClient implements ClientModInitializer {
   private static KeyMapping openKey;
   private static KeyMapping solverKey;
   private static KeyMapping resetKey;
   private static volatile int pending = 0;
   private static int ticks = 0;

   private static void reset() {
      Foraging.reset();
      Fx.msg("§6[SkyNet Foraging]", "§7Session reset.");
   }

   private static void toggleSolver() {
      ForagingConfig.D.treeSolver = !ForagingConfig.D.treeSolver;
      ForagingConfig.save();
      Fx.msg("§6[SkyNet Foraging]", "§7Tree solver " + (ForagingConfig.D.treeSolver ? "§aon" : "§coff"));
   }

   public void onInitializeClient() {
      if (!Modules.on("foraging")) {
         return;
      }
      ForagingConfig.load();
      Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet_foraging", "main"));
      openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_foraging.open", InputConstants.UNKNOWN.getValue(), cat));
      solverKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_foraging.solver", InputConstants.UNKNOWN.getValue(), cat));
      resetKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_foraging.reset", InputConstants.UNKNOWN.getValue(), cat));
      HudBox box = HudBox.registerCard("foraging", "Foraging", ForagingScreen.ACCENT, 0.005F, 0.55F, () -> ForagingConfig.D.hudPos, ForagingConfig::save,
         () -> ForagingConfig.D.hud && Foraging.active(), Foraging::card);
      box.reset = ForagingClient::reset;
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynetfo")
         .executes(c -> {
            pending = 1;
            return 1;
         })
         .then(ClientCommands.literal("solver").executes(c -> {
            toggleSolver();
            return 1;
         }))
         .then(ClientCommands.literal("reset").executes(c -> {
            reset();
            return 1;
         }))
         .then(ClientCommands.literal("hud").executes(c -> {
            pending = 2;
            return 1;
         }))
         .then(ClientCommands.literal("tree").executes(c -> {
            Foraging.dump();
            return 1;
         }))));
      ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
         if (!overlay) {
            Safe.run("foraging chat", () -> Foraging.onChat(message));
         }
      });
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_foraging", "hud"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("foraging hud", () -> box.render(g)); });
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> ForagingConfig.flush());
      ClientTickEvents.END_CLIENT_TICK.register(mc -> Safe.run("foraging tick", () -> {
         while (openKey.consumeClick()) {
            if (mc.gui.screen() == null) {
               pending = 1;
            }
         }
         while (solverKey.consumeClick()) {
            if (mc.gui.screen() == null) {
               toggleSolver();
            }
         }
         while (resetKey.consumeClick()) {
            if (mc.gui.screen() == null) {
               reset();
            }
         }
         if (pending != 0) {
            int p = pending;
            pending = 0;
            mc.gui.setScreen(p == 2 ? new HudMoveScreen(null, "foraging") : net.skynet.common.SkillScreen.open("foraging", null));
         }
         Foraging.tick(mc);
         if (++ticks % 100 == 0) {
            ForagingConfig.flush();
         }
      }));
   }
}
