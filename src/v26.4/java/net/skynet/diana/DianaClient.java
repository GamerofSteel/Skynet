package net.skynet.diana;

import com.mojang.blaze3d.platform.InputConstants.Type;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Locale;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.skynet.Modules;
import net.skynet.Safe;
import net.skynet.common.LocalIcons;
import net.skynet.common.Party;
import net.skynet.common.SkyblockerFx;
import net.skynet.common.SpinChat;

public class DianaClient implements ClientModInitializer {
   private static KeyMapping openKey;
   private static KeyMapping warpKey;
   private static KeyMapping shareKey;
   private static volatile boolean pendingOpen = false;
   private static volatile boolean pendingMove = false;
   private static int ticks = 0;

   public static String shareKeyName() {
      return shareKey == null ? "B" : shareKey.getTranslatedKeyMessage().getString();
   }

   public static String openKeyName() {
      return openKey == null ? "Z" : openKey.getTranslatedKeyMessage().getString();
   }

   public static String warpKeyName() {
      return warpKey == null ? "G" : warpKey.getTranslatedKeyMessage().getString();
   }

   private static void setEnabled(boolean on) {
      Config.D.enabled = on;
      Config.save();
      if (!on) {
         Burrows.clear();
      }

      msg(
         on
            ? Theme.tr("§aSkyNet Diana ist AN.", "§aSkyNet Diana is ON.")
            : Theme.tr("§cSkyNet Diana ist AUS §7(/skynetdi on zum Einschalten).", "§cSkyNet Diana is OFF §7(/skynetdi on to enable).")
      );
   }

   public static void open() {
      pendingOpen = true;
   }

   @Override
   public void onInitializeClient() {
      if (Modules.on("diana")) {
         Config.load();
         SkyItems.load();
         LocalIcons.DIANA.reload();
         ItemTex.prefetch();
         Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet_diana", "main"));
         openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_diana.open", Type.KEYBOARD, 89, cat));
         warpKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_diana.warp", Type.KEYBOARD, 71, cat));
         shareKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_diana.share", Type.KEYBOARD, 66, cat));
         ClientCommandRegistrationCallback.EVENT
            .register(
               (d, access) -> {
                  for (String root : new String[]{"skynetdi", "sndiana"}) {
                     d.register(
                        ClientCommands.literal(root)
                           .executes(c -> {
                              pendingOpen = true;
                              return 1;
                           })
                           .then(ClientCommands.literal("spin").executes(c -> {
                              Drops.simulate(null);
                              return 1;
                           }).then(ClientCommands.argument("mob", StringArgumentType.greedyString()).executes(c -> {
                              Drops.simulate(parse(StringArgumentType.getString(c, "mob")));
                              return 1;
                           })))
                           .then(ClientCommands.literal("toggle").executes(c -> {
                              setEnabled(!Config.D.enabled);
                              return 1;
                           }))
                           .then(ClientCommands.literal("on").executes(c -> {
                              setEnabled(true);
                              return 1;
                           }))
                           .then(ClientCommands.literal("off").executes(c -> {
                              setEnabled(false);
                              return 1;
                           }))
                           .then(ClientCommands.literal("move").executes(c -> {
                              pendingMove = true;
                              return 1;
                           }))
                           .then(ClientCommands.literal("warp").executes(c -> {
                              Warps.use();
                              return 1;
                           }))
                           .then(ClientCommands.literal("share").executes(c -> {
                              Share.send();
                              return 1;
                           }))
                           .then(ClientCommands.literal("session").executes(c -> {
                              Stats.reset();
                              msg(Theme.tr("§7Sitzung zurückgesetzt.", "§7Session reset."));
                              return 1;
                           }))
                           .then(ClientCommands.literal("clear").executes(c -> {
                              Burrows.clear();
                              Share.clear();
                              msg(Theme.tr("§7Burrows zurückgesetzt.", "§7Burrows reset."));
                              return 1;
                           }))
                           .then(
                              ClientCommands.literal("debug")
                                 .executes(
                                    c -> {
                                       Burrows.Target t = Burrows.target();
                                       msg(
                                          "§e"
                                             + Burrows.debug
                                             + " §7· Ziel: §f"
                                             + (t == null ? "–" : t.label() + " " + t.pos().toShortString())
                                             + " §7· Mobs: §f"
                                             + Mobs.targets.size()
                                             + " §7· aktiv: §f"
                                             + Burrows.active()
                                       );
                                       return 1;
                                    }
                                 )
                           )
                     );
                  }
               }
            );
         ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) {
               String s = message.getString();
               Safe.run("diana Sphinx chat", () -> Sphinx.onChat(s));
               Safe.run("diana Burrows chat", () -> Burrows.onChat(s));
               Safe.run("diana Party chat", () -> Party.onChat(s));
               Safe.run("diana Share chat", () -> Share.onChat(s));
               Safe.run("diana Stats chat", () -> Stats.onChat(s));
               Safe.run("diana Pet chat", () -> Pet.onChat(s));
               Safe.run("diana Mobs chat", () -> Mobs.onChat(s));
               Safe.run("diana Drops chat", () -> Drops.onChat(s));
            }
         });
         ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> {
            if (!overlay && Config.D.enabled && Config.D.sphinxSolver) {
               try {
                  Sphinx.onChat(message.getString());
                  return Sphinx.modify(message);
               } catch (Exception e) {
                  return message;
               }
            } else {
               return message;
            }
         });
         ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof AbstractContainerScreen<?> acs) {
               ScreenEvents.afterExtract(screen).register((sc, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks(); 
                  if (Config.D.enabled && Config.D.sphinxSolver) {
                     try {
                        Sphinx.drawMenu(acs, g);
                     } catch (Exception var7) {
                     }
                  }
               });
            }
         });
         UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() && Burrows.holdingSpade()) {
               Burrows.onSpadeUse();
            }

            return InteractionResult.PASS;
         });
         HudElementRegistry.replaceElement(VanillaHudElements.CHAT, old -> (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); 
            if (!Config.D.hideChatOnSpin || !(Minecraft.getInstance().gui.screen() instanceof SpinScreen)) {
               old.extractRenderState(g);
            }
         });
         HudElementRegistry.addLast(
            Identifier.fromNamespaceAndPath("skynet_diana", "hud"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("diana hud", () -> Hud.render(g, dt.getGameTimeDeltaPartialTick(true)))
         ; });
         ClientTickEvents.END_CLIENT_TICK.register(mc -> Safe.run("diana tick", () -> {
            while (openKey.consumeClick()) {
               if (mc.gui.screen() == null) {
                  pendingOpen = true;
               }
            }

            if (pendingOpen) {
               pendingOpen = false;
               mc.gui.setScreen(new DianaScreen());
            }

            while (warpKey.consumeClick()) {
               if (mc.gui.screen() == null && Config.D.enabled) {
                  Warps.use();
               }
            }

            while (shareKey.consumeClick()) {
               if (mc.gui.screen() == null && Config.D.enabled && (Share.offerMob != null || Burrows.active())) {
                  Share.send();
               }
            }

            if (pendingMove) {
               pendingMove = false;
               mc.gui.setScreen(new HudMoveScreen(null));
            }

            ticks++;
            Burrows.tick(mc);
            if (ticks % 4 == 0) {
               Mobs.tick(mc);
            }

            Party.tick(mc);
            Share.tick(mc);
            if (ticks % 5 == 0) {
               Warps.tick(mc);
            }

            if (ticks % 20 == 0) {
               Pet.tick(mc);
            }

            if (ticks % 100 == 0) {
               OtherMods.tick();
            }

            Drops.tick(mc);
            SkyblockerFx.tick();
            SpinChat.init();
            SpinChat.tick(mc);
            if (ticks % 600 == 0) {
               ItemTex.clearCache();
            }
         }));
      }
   }

   static MythMob parse(String s) {
      String l = s.toLowerCase(Locale.ROOT).trim();
      if (l.startsWith("inq")) {
         return MythMob.MINOS_INQUISITOR;
      }

      if (l.startsWith("champ")) {
         return MythMob.MINOS_CHAMPION;
      }

      if (l.startsWith("lynx")) {
         return MythMob.SIAMESE_LYNXES;
      }

      if (l.startsWith("king")) {
         return MythMob.KING_MINOS;
      }

      if (l.startsWith("treas")) {
         return MythMob.TREASURE;
      }

      for (MythMob t : MythMob.values()) {
         if (t.display.toLowerCase(Locale.ROOT).startsWith(l) || t.name().toLowerCase(Locale.ROOT).replace('_', ' ').startsWith(l)) {
            return t;
         }
      }

      return null;
   }

   public static void msg(String text) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.sendSystemMessage(Component.literal("§a[SkyNet Diana] §r" + text));
      }
   }
}
