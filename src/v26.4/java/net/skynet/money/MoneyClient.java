package net.skynet.money;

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
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.skynet.Modules;
import net.skynet.Safe;

/**
 * SkyNet Money – Money-Methoden-Tracker (eigene Submod).
 * /skynetmm (oder /mm) bzw. Taste M: Menü. /skynetmm start <Name> | stop | reset | hud.
 */
public class MoneyClient implements ClientModInitializer {
   private static KeyMapping openKey;
   private static volatile int pending = 0; // 1 Menü, 2 HUD verschieben
   private static int ticks = 0;

   public static void open() {
      pending = 1;
   }

   public static void msg(String text) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.sendSystemMessage(Component.literal("§6[SkyNet Money] §r" + text));
      }
   }

   public void onInitializeClient() {
      if (!Modules.on("money")) {
         return;
      }
      MoneyConfig.load();
      Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet_money", "main"));
      openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_money.open", InputConstants.KEY_M, cat));
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> {
         for (String root : new String[]{"skynetmm", "mm"}) {
            d.register(ClientCommands.literal(root)
               .executes(c -> {
                  pending = 1;
                  return 1;
               })
               .then(ClientCommands.literal("start").then(ClientCommands.argument("method", StringArgumentType.greedyString()).executes(c -> {
                  MoneyConfig.Method m = MoneyConfig.find(StringArgumentType.getString(c, "method"));
                  if (m == null) {
                     msg("§cNo method with that name. Open /skynetmm to create one.");
                  } else {
                     Tracker.start(m);
                     msg("§7Tracking §f" + m.name + "§7.");
                  }
                  return 1;
               })))
               .then(ClientCommands.literal("stop").executes(c -> {
                  Tracker.stop();
                  msg("§7Tracking stopped.");
                  return 1;
               }))
               .then(ClientCommands.literal("reset").executes(c -> {
                  Tracker.resetSession();
                  msg("§7Session reset.");
                  return 1;
               }))
               .then(ClientCommands.literal("hud").executes(c -> {
                  pending = 2;
                  return 1;
               })));
         }
      });
      ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
         if (!overlay) {
            Safe.run("money sacks", () -> Tracker.onChat(message));
            Safe.run("money alerts", () -> MoneyAlerts.onChat(message.getString()));
         }
      });
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_money", "hud"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("money hud", () -> {
         MoneyHud.render(g);
         MoneyAlerts.render(g);
      }); });
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> MoneyConfig.flush());
      ClientTickEvents.END_CLIENT_TICK.register(mc -> Safe.run("money tick", () -> {
         while (openKey.consumeClick()) {
            if (mc.gui.screen() == null) {
               pending = 1;
            }
         }
         if (pending != 0) {
            int p = pending;
            pending = 0;
            mc.gui.setScreen(p == 2 ? new MoneyMoveScreen(null) : new MoneyScreen());
         }
         Tracker.tick(mc);
         MoneyAlerts.tick();
         if (++ticks % 200 == 0) {
            MoneyConfig.flush();
         }
      }));
   }
}
