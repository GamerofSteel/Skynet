package net.skynet.qol;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.skynet.Safe;
import net.skynet.common.Fx;

/** SkyNet Inventar & QoL: Quick-Nav, Seltenheit, Slot-Zahlen, Suche, Kistenwert, Wiki, Status-Leisten, Cooldowns, Dwarven-Solver. */
public class QolClient implements ClientModInitializer {
   private static boolean quiverEmptyShown = false;
   private static int ticks = 0;

   public void onInitializeClient() {
      QolConfig.load();
      SkyblockerOff.muteUpdates();
      Safe.run("museum init", net.skynet.museum.Museum::register);
      Category cat = Category.register(Identifier.fromNamespaceAndPath("skynet_qol", "main"));
      WikiLookup.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_qol.wiki", InputConstants.KEY_F4, cat));
      SlotLock.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_qol.lock", InputConstants.KEY_L, cat));

      WarpMenu.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_qol.warp", InputConstants.UNKNOWN.getValue(), cat));
      net.skynet.common.Sessions.pauseKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_qol.pause", InputConstants.UNKNOWN.getValue(), cat));
      net.skynet.common.Sessions.resetKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skynet_qol.reset", InputConstants.UNKNOWN.getValue(), cat));
      WarpMenu.register();
      Safe.run("helpers init", Helpers::register);
      Safe.run("waypoints init", Pins::register);
      Safe.run("auctions init", Auctions::register);
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynet").then(ClientCommands.literal("history").executes(c -> {
         net.skynet.common.History.show();
         return 1;
      })).then(ClientCommands.literal("trophies").executes(c -> {
         net.skynet.common.History.showTrophies();
         return 1;
      })).then(ClientCommands.literal("wrapped").executes(c -> {
         net.skynet.common.History.showWrapped();
         return 1;
      })).then(ClientCommands.literal("report").executes(c -> {
         net.skynet.common.Report.write();
         return 1;
      }))));
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynet").then(ClientCommands.literal("session")
         .then(ClientCommands.literal("pause").executes(c -> {
            net.skynet.common.Sessions.pauseShown();
            return 1;
         }))
         .then(ClientCommands.literal("reset").executes(c -> {
            net.skynet.common.Sessions.resetShown();
            return 1;
         })))));
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> {
         for (String k : new String[]{"warp", "warps"}) {
            d.register(ClientCommands.literal("skynet").then(ClientCommands.literal(k).executes(c -> {
               WarpMenu.request();
               return 1;
            })));
         }
      });

      ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
         if (!(screen instanceof AbstractContainerScreen<?> acs) || Gui.foreign(screen)) {
            return;
         }
         ScreenEvents.afterExtract(screen).register((sc, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks(); overlays(acs, g, mx, my, false); });
         ScreenMouseEvents.allowMouseClick(screen).register((sc, e) -> Safe.get("qol click",
            () -> Helpers.click(acs, e.hasControlDown()) && !(QuickNav.click(acs, e.x(), e.y(), net.skynet.compat.Mc.button(e)) || InvSearch.click(acs, e.x(), e.y(), net.skynet.compat.Mc.button(e))) && SlotLock.allowClick(acs), true));
         ScreenKeyboardEvents.allowKeyPress(screen).register((sc, e) -> Safe.get("qol key",
            () -> InvSearch.key(acs, e) && WikiLookup.key(acs, e) && SlotLock.allowKey(acs, e), true));
         ScreenKeyboardEvents.allowCharType(screen).register((sc, e) -> Safe.get("qol char", () -> InvSearch.chr(acs, e), true));
      });

      net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((st, ctx, flag, lines) -> Safe.run("qol tooltip", () -> { Tooltips.add(st, lines); Helpers.tooltip(st, lines); net.skynet.hoppity.Factory.tooltip(st, lines); Shops.tooltip(st, lines); }));
      ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
         String s = Gui.strip(msg.getString());
         if (overlay) {
            return; // Aktionsleiste läuft über ActionBarMixin (QolClient.actionBar)
         }
         Safe.run("dwarven chat", () -> Dwarven.onChat(s));
         Safe.run("souls chat", () -> Souls.onChat(s));
         Safe.run("waypoint chat", () -> Pins.onChat(s));
         Safe.run("events chat", () -> Events.onChat(s));
         Safe.run("cooldown chat", () -> Cooldowns.onChat(s));
         Safe.run("quiver chat", () -> quiver(s));
         Safe.run("reminder chat", () -> Reminders.onChat(s));
         Safe.run("island chat", () -> IslandMarks.onChat(s));
         Safe.run("helper chat", () -> Helpers.onChat(s, msg));
         Safe.run("pet chat", () -> PetHud.onChat(s, msg));
         Safe.run("auction chat", () -> Auctions.onChat(s));
      });

      // Chat-Filter: späte Phase, damit Slayer-/Hollows-Parser die Zeilen vorher sehen
      Identifier lateChat = Identifier.fromNamespaceAndPath("skynet_qol", "late");
      ClientReceiveMessageEvents.ALLOW_GAME.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, lateChat);
      ClientReceiveMessageEvents.ALLOW_GAME.register(lateChat, (msg, overlay) -> overlay || Safe.get("chat filter", () -> ChatFilter.allow(msg), true));

      // Status-Kapseln; Herzen, Hunger und Rüstung blendet HudBarsMixin aus
      HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.fromNamespaceAndPath("skynet_qol", "bars"),
         (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("status bars hud", () -> StatusBars.hud(g)); });
      HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.fromNamespaceAndPath("skynet_qol", "cooldowns"),
         (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("cooldown hud", () -> Cooldowns.hud(g)); });
      HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.fromNamespaceAndPath("skynet_qol", "pet"),
         (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("pet hud", () -> PetHud.hud(g)); });

      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_qol", "pickup"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("pickup hud", () -> PickupLog.hud(g)); });

      UseItemCallback.EVENT.register((player, world, hand) -> {
         if (world.isClientSide()) {
            Safe.run("cooldown use", () -> Cooldowns.use(player.getItemInHand(hand)));
         }
         return InteractionResult.PASS;
      });
      UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
         if (world.isClientSide()) {
            Safe.run("cooldown use", () -> Cooldowns.use(player.getItemInHand(hand)));
         }
         return InteractionResult.PASS;
      });

      ClientTickEvents.END_CLIENT_TICK.register(mc -> {
         Safe.run("warp menu", () -> WarpMenu.tick(mc));
         Safe.run("qol search tick", () -> InvSearch.tick(mc));
         Safe.run("puzzler", () -> Dwarven.tick(mc));
         Safe.run("compact damage", () -> CompactDamage.tick(mc));
         Safe.run("pickup log", () -> PickupLog.tick(mc));
         Safe.run("storage preview", () -> StoragePreview.tick(mc));
         Safe.run("pet menu", () -> PetHud.tick(mc));
         Safe.run("vitality", () -> StatusBars.tick(mc));
         Safe.run("window icon", () -> WindowIcon.apply(mc));
         Safe.run("reminders", () -> Reminders.tick(mc));
         Safe.run("island marks", () -> IslandMarks.tick(mc));
         Safe.run("tuner", () -> Tuner.tick(mc));
         Safe.run("souls", () -> Souls.tick(mc));
         Safe.run("events", () -> Events.tick(mc));
         Safe.run("teleport", () -> Teleport.tick(mc));
         Safe.run("sessions", net.skynet.common.Sessions::tick);
         Safe.run("waypoints", () -> Pins.tick(mc));
         Safe.run("builder", () -> Builder.tick(mc));
         Safe.run("auctions", () -> Auctions.tick(mc));
         if (++ticks % 200 == 0) {
            QolConfig.flush(); // sonst ginge bei einem Absturz verloren, was kurz nach dem letzten Speichern kam
         }
         if (mc.gui.screen() instanceof AbstractContainerScreen<?> menu) {
            Safe.run("menu seen", () -> Helpers.seen(menu));
         }
         Safe.run("library off", () -> SkyblockerOff.tick(mc));
      });
      ClientLifecycleEvents.CLIENT_STARTED.register(mc -> Safe.run("library hud off", SkyblockerOff::removeHud));
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
         StoragePreview.save();
         QolConfig.flush();
         Auctions.flush();
      });

      Identifier late = Identifier.fromNamespaceAndPath("skynet_qol", "late");
      ClientCommandRegistrationCallback.EVENT.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, late);
      ClientCommandRegistrationCallback.EVENT.register(late, (d, access) -> Safe.run("qol commands", () -> SkyblockerOff.hideCommands(d)));
      net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> Safe.run("qol commands join", () -> {
         var ad = net.fabricmc.fabric.api.client.command.v2.ClientCommands.getActiveDispatcher();
         if (ad != null) SkyblockerOff.hideCommands(ad);
      }));
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynetqol")
         .executes(c -> {
            Fx.msg("§d[SkyNet]", "§7Inventory & QoL options: §fRight Shift → Inventory & QoL");
            return 1;
         })
         .then(ClientCommands.literal("bars").executes(c -> {
            StatusBars.Stats s = StatusBars.last;
            Fx.msg("§d[SkyNet]", "§7HP §f" + s.hp + "/" + s.maxHp + " §7Def §f" + s.def + " §7Mana §f" + s.mana + "/" + s.maxMana
               + " §7Overflow §f" + s.overflow + " §7age §f" + (System.currentTimeMillis() - StatusBars.lastAt) + "ms");
            return 1;
         }))
         .then(ClientCommands.literal("fetchur").executes(c -> {
            Fx.msg("§d[SkyNet]", "§7Fetchur answers: §f" + String.join("§8, §f", Dwarven.ANSWERS.values()));
            return 1;
         }))));
   }

   /** Köcher-Warnung (Hypixel-Meldungen). */
   static void quiver(String s) {
      if (!QolConfig.D.quiverWarning || !s.contains("left in your Quiver!")) {
         return;
      }
      if (s.startsWith("You don't have any more")) {
         if (!quiverEmptyShown) {
            quiverEmptyShown = true;
            Fx.title("§c§lQUIVER EMPTY", "§7Refill your arrows", 50);
            Fx.sound("minecraft:block.note_block.bass", 1.0F, 0.6F);
         }
      } else if (s.startsWith("You only have 10")) {
         quiverEmptyShown = false;
         Fx.title("§c10 arrows left", "§7Quiver almost empty", 40);
         Fx.sound("minecraft:block.note_block.pling", 1.0F, 0.8F);
      } else if (s.startsWith("You only have 50")) {
         quiverEmptyShown = false;
         Fx.title("§e50 arrows left", "", 30);
      }
   }

   private static Component barIn;
   private static Component barOut;

   /** Mixin Hud.setOverlayMessage: jede Aktionsleiste (Chat-Overlay oder eigenes Paket) genau einmal auswerten. */
   public static Component actionBar(Component msg) {
      if (msg == null) {
         return null;
      }
      if (msg == barIn && barOut != null) {
         return barOut;
      }
      String raw = msg.getString();
      Safe.run("cooldown bar", () -> Cooldowns.onBar(Gui.strip(raw)));
      Safe.run("hollows actionbar", () -> net.skynet.hollows.Divan.onActionBar(raw));
      Safe.run("rift bar", () -> net.skynet.hoppity.Rift.onBar(Gui.strip(raw)));
      Component out = Safe.get("status bars", () -> StatusBars.modify(msg), msg);
      barIn = msg;
      barOut = out;
      return out;
   }

   private static AbstractContainerScreen<?> drawnBy;

   /** Called from the mixin (before the tooltip) or, if that hook is missing, from afterExtract. */
   public static void overlays(AbstractContainerScreen<?> acs, GuiGraphicsExtractor g, int mx, int my, boolean early) {
      if (Gui.foreign(acs)) {
         return;
      }
      if (!early && drawnBy == acs) {
         drawnBy = null;
         return;
      }
      if (early) drawnBy = acs;
      Safe.run("quick nav", () -> QuickNav.draw(acs, g, mx, my));
      Safe.run("inv search", () -> InvSearch.draw(acs, g, mx, my));
      Safe.run("chest value", () -> ChestValue.draw(acs, g, mx, my));
      Safe.run("minion menu", () -> MinionMenu.draw(acs, g));
      Safe.run("auction menu", () -> Auctions.draw(acs, g));
      Safe.run("visitor menu", () -> net.skynet.farming.Garden.menu(acs, g));
      Safe.run("crimson menu", () -> net.skynet.crimson.CrimsonClient.menu(acs, g));
   }
}
