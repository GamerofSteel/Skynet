package net.skynet.farming;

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
import net.skynet.common.World;
import net.skynet.gui.SkyNetSettings;

/** SkyNet Farming: /skynetfa [reset|hud|pests] */
public class FarmingClient implements ClientModInitializer {
   private static KeyMapping openKey;
   private static volatile int pending = 0;
   private static int ticks = 0;

   public static void open() {
      pending = 1;
   }

   public void onInitializeClient() {
      if (!Modules.on("farming")) {
         return;
      }
      FarmingConfig.load();
      Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet_farming", "main"));
      openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_farming.open", InputConstants.UNKNOWN.getValue(), cat));
      HudBox box = HudBox.registerCard("farming", "Farming", 0xFF55FF55, 0.005F, 0.55F, () -> FarmingConfig.D.hudPos, FarmingConfig::save,
         () -> FarmingConfig.D.hud && Farming.active() && !(FarmingConfig.D.hideIdle && Farming.SESSION.idle()), Farming::card);
      HudBox garden = HudBox.registerCard("garden", "Garden", 0xFF55FF7A, 0.005F, 0.2F, () -> FarmingConfig.D.gardenPos, FarmingConfig::save, Garden::visible, Garden::card);
      box.reset = () -> {
         Farming.reset();
         Fx.msg("§a[SkyNet Farming]", "§7Session reset.");
      };
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynetfa")
         .executes(c -> {
            pending = 1;
            return 1;
         })
         .then(ClientCommands.literal("reset").executes(c -> {
            Farming.reset();
            Fx.msg("§a[SkyNet Farming]", "§7Session reset.");
            return 1;
         }))
         .then(ClientCommands.literal("hud").executes(c -> {
            pending = 2;
            return 1;
         }))
         .then(ClientCommands.literal("pests").executes(c -> {
            Fx.msg("§a[SkyNet Farming]", "§7Garden §f" + World.inGarden() + " §7· area §f" + World.area() + " §7· alive §f" + Farming.alive
               + " §7· plots §f" + Farming.INFESTED.keySet() + " §7· visible §f" + Farming.PESTS_SEEN.size());
            return 1;
         }))));
      ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
         if (!overlay) {
            Safe.run("farming chat", () -> Farming.onChat(message));
            Safe.run("garden chat", () -> Garden.onChat(net.skynet.common.Theme.strip(message.getString()).trim()));
         }
      });
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_farming", "hud"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("farming hud", () -> {
         Farming.drawWorld(g);
         box.render(g);
         garden.render(g);
      }); });
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> FarmingConfig.flush());
      ClientTickEvents.END_CLIENT_TICK.register(mc -> Safe.run("farming tick", () -> {
         while (openKey.consumeClick()) {
            if (mc.gui.screen() == null) {
               pending = 1;
            }
         }
         if (pending != 0) {
            int p = pending;
            pending = 0;
            mc.gui.setScreen(p == 2 ? new HudMoveScreen(null, "farming") : net.skynet.common.SkillScreen.open("farming", null));
         }
         Farming.tick(mc);
         Safe.run("garden tick", () -> Garden.tick(mc));
         if (++ticks % 100 == 0) {
            FarmingConfig.flush();
         }
      }));
   }
}
