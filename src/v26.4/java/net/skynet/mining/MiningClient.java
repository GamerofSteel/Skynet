package net.skynet.mining;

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
import net.skynet.gui.SkyNetSettings;

/** SkyNet Mining: /skynetmi [reset|hud|debug] */
public class MiningClient implements ClientModInitializer {
   private static KeyMapping openKey;
   private static volatile int pending = 0;
   private static int ticks = 0;

   public static void open() {
      pending = 1;
   }

   public void onInitializeClient() {
      if (!Modules.on("mining")) {
         return;
      }
      MiningConfig.load();
      // Drop-Übersicht für Mining/Farming/Fishing (eine gemeinsame Chat-Erkennung)
      net.skynet.common.DropLog.register();
      // Modul-Leiste in Slayer/Dungeons/Hollows/Diana/Money-Menüs
      net.skynet.common.ModuleTabs.register();
      Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet_mining", "main"));
      openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_mining.open", InputConstants.UNKNOWN.getValue(), cat));
      HudBox box = HudBox.registerCard("mining", "Mining", 0xFF55FFFF, 0.005F, 0.30F, () -> MiningConfig.D.hudPos, MiningConfig::save,
         () -> MiningConfig.D.hud && Mining.active() && !(MiningConfig.D.hideIdle && Mining.SESSION.idle()), Mining::card);
      box.reset = () -> {
         Mining.reset();
         Fx.msg("§b[SkyNet Mining]", "§7Session reset.");
      };
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynetmi")
         .executes(c -> {
            pending = 1;
            return 1;
         })
         .then(ClientCommands.literal("reset").executes(c -> {
            Mining.reset();
            Fx.msg("§b[SkyNet Mining]", "§7Session reset.");
            return 1;
         }))
         .then(ClientCommands.literal("hud").executes(c -> {
            pending = 2;
            return 1;
         }))
         .then(ClientCommands.literal("debug").executes(c -> {
            Mining.debug = !Mining.debug;
            Fx.msg("§b[SkyNet Mining]", "§7Debug " + (Mining.debug ? "§aon" : "§coff") + " §7· area §f" + net.skynet.common.World.island()
               + " §7· Gemstone powder §f" + net.skynet.common.World.tabNumber("Gemstone:"));
            return 1;
         }))));
      ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
         if (!overlay) {
            Safe.run("mining chat", () -> Mining.onChat(message));
         }
      });
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_mining", "hud"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("mining hud", () -> box.render(g)); });
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> MiningConfig.flush());
      ClientTickEvents.END_CLIENT_TICK.register(mc -> Safe.run("mining tick", () -> {
         while (openKey.consumeClick()) {
            if (mc.gui.screen() == null) {
               pending = 1;
            }
         }
         if (pending != 0) {
            int p = pending;
            pending = 0;
            mc.gui.setScreen(p == 2 ? new HudMoveScreen(null, "mining") : net.skynet.common.SkillScreen.open("mining", null));
         }
         Mining.tick(mc);
         if (++ticks % 100 == 0) {
            MiningConfig.flush();
         }
      }));
   }
}
