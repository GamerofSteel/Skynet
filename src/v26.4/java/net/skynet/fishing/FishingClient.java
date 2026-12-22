package net.skynet.fishing;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;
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

/** SkyNet Fishing: /skynetfi [reset|hud|debug|slot <Sea Creature>] */
public class FishingClient implements ClientModInitializer {
   private static KeyMapping openKey;
   private static volatile int pending = 0;
   private static int ticks = 0;

   public static void open() {
      pending = 1;
   }

   public void onInitializeClient() {
      if (!Modules.on("fishing")) {
         return;
      }
      FishingConfig.load();
      Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet_fishing", "main"));
      openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_fishing.open", InputConstants.UNKNOWN.getValue(), cat));
      HudBox box = HudBox.registerCard("fishing", "Fishing", 0xFF00AAAA, 0.005F, 0.30F, () -> FishingConfig.D.hudPos, FishingConfig::save,
         () -> FishingConfig.D.hud && Fishing.active() && !(FishingConfig.D.hideIdle && Fishing.idle()), Fishing::card);
      box.reset = () -> {
         Fishing.reset();
         Fx.msg("§3[SkyNet Fishing]", "§7Session reset.");
      };
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynetfi")
         .executes(c -> {
            pending = 1;
            return 1;
         })
         .then(ClientCommands.literal("reset").executes(c -> {
            Fishing.reset();
            Fx.msg("§3[SkyNet Fishing]", "§7Session reset.");
            return 1;
         }))
         .then(ClientCommands.literal("hud").executes(c -> {
            pending = 2;
            return 1;
         }))
         .then(ClientCommands.literal("debug").executes(c -> {
            Fishing.debug = !Fishing.debug;
            Fx.msg("§3[SkyNet Fishing]", "§7Debug " + (Fishing.debug ? "§aon" : "§coff"));
            return 1;
         }))
         .then(ClientCommands.literal("slot").then(ClientCommands.argument("creature", StringArgumentType.greedyString())
            .suggests((c, b) -> net.skynet.compat.Sugg.suggest(SeaCreature.ALL.stream().map(SeaCreature::name), b))
            .executes(c -> {
               SeaCreature sc = SeaCreature.byName(StringArgumentType.getString(c, "creature"));
               if (sc == null) {
                  Fx.msg("§3[SkyNet Fishing]", "§cUnknown sea creature.");
               } else {
                  FishGamble.test(sc);
               }
               return 1;
            })))));
      ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
         if (!overlay) {
            Safe.run("fishing chat", () -> Fishing.onChat(message));
            Safe.run("hotspot chat", () -> Hotspots.onChat(net.skynet.common.Theme.strip(message.getString()).trim()));
         }
      });
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_fishing", "hud"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("fishing hud", () -> {
         Fishing.drawWorld(g);
         Hotspots.draw(g);
         box.render(g);
         FishGamble.render(g);
      }); });
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> FishingConfig.flush());
      ClientTickEvents.END_CLIENT_TICK.register(mc -> Safe.run("fishing tick", () -> {
         while (openKey.consumeClick()) {
            if (mc.gui.screen() == null) {
               pending = 1;
            }
         }
         if (pending != 0) {
            int p = pending;
            pending = 0;
            mc.gui.setScreen(p == 2 ? new HudMoveScreen(null, "fishing") : net.skynet.common.SkillScreen.open("fishing", null));
         }
         Fishing.tick(mc);
         Hotspots.tick(mc);
         net.skynet.Safe.run("sea creatures", () -> Creatures.tick(mc));
         if (++ticks % 100 == 0) {
            FishingConfig.flush();
         }
      }));
   }
}
