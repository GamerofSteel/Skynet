package net.skynet.bazaar;

import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.skynet.Fmt;
import net.skynet.Modules;
import net.skynet.Safe;
import net.skynet.common.Fx;
import net.skynet.common.HudMoveScreen;
import net.skynet.common.Theme;
import net.skynet.qol.Gui;

/** SkyNet Bazaar: eigene Orders, Alarm beim Unterbieten, Flips. /skynetbz Menü, /skynetbz orders | hud. */
public class BazaarClient implements ClientModInitializer {
   private static volatile int pending = 0; // 1 Menü, 2 HUD verschieben, 3 zu den Orders
   private static int ticks = 0;
   private static Book.Snap checked;

   public static void open() {
      pending = 1;
   }

   static void msg(String text) {
      Fx.msg("§6[SkyNet Bazaar]", text);
   }

   public void onInitializeClient() {
      if (!Modules.on("bazaar")) {
         return;
      }
      BzConfig.load();
      Overlay.register();
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynetbz")
         .executes(c -> {
            pending = 1;
            return 1;
         })
         .then(ClientCommands.literal("orders").executes(c -> {
            pending = 3;
            return 1;
         }))
         .then(ClientCommands.literal("hud").executes(c -> {
            pending = 2;
            return 1;
         }))));
      ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
         if (!overlay) {
            Safe.run("bazaar chat", () -> onChat(message));
         }
      });
      HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skynet_bazaar", "hud"), (g) -> { net.minecraft.client.DeltaTracker dt = g.deltaTracker(); Safe.run("bazaar hud", () -> Overlay.render(g)); });
      ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
         if (screen instanceof AbstractContainerScreen<?> acs) {
            ScreenEvents.afterExtract(screen).register((sc, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks(); Safe.run("bazaar menu", () -> Nav.draw(acs, g)); });
         } else if (screen instanceof ChatScreen) {
            ScreenEvents.afterExtract(screen).register((sc, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks(); Safe.run("bazaar hover", () -> Overlay.hover(g, mx, my)); });
            ScreenMouseEvents.allowMouseClick(screen).register((sc, e) -> Safe.get("bazaar click", () -> !Overlay.click(e.x(), e.y(), net.skynet.compat.Mc.button(e)), true));
         }
      });
      ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> BzConfig.flush());
      ClientTickEvents.END_CLIENT_TICK.register(mc -> Safe.run("bazaar tick", () -> {
         if (pending != 0) {
            int p = pending;
            pending = 0;
            if (p == 3) {
               Nav.toOrder(null);
            } else {
               mc.gui.setScreen(p == 2 ? new HudMoveScreen(null, "bazaar") : new BazaarScreen());
            }
         }
         // jeden Tick: ein schneller Klick im Bestätigungs-Menü soll den Preis nicht verpassen
         Nav.tick(mc.gui.screen() instanceof AbstractContainerScreen<?> s && mc.player != null ? s : null, System.currentTimeMillis(), ++ticks % 4 == 0);
         if (ticks % 20 == 0) {
            poll(mc.gui.screen() instanceof BazaarScreen);
         }
         if (ticks % 200 == 0) {
            BzConfig.flush();
         }
      }));
   }

   /** Preise nur holen, wenn sie jemand braucht: mit Orders oder offenem Menü jede Minute, nur für Flips alle 5 min. */
   private static void poll(boolean menu) {
      if (menu || Gui.inSkyBlock()) {
         boolean orders = Orders.all().stream().anyMatch(o -> !o.done && !o.expired) && (BzConfig.D.hud || BzConfig.D.undercutAlert);
         if (menu || orders) {
            Book.want(60_000L);
         } else if (BzConfig.D.hud && BzConfig.D.showFlips) {
            Book.want(300_000L);
         }
      }
      Book.Snap s = Book.get();
      if (s != null && s != checked) {
         recheck();
      }
   }

   static void recheck() {
      Book.Snap s = Book.get();
      if (s == null) {
         return;
      }
      checked = s;
      List<Order> l = Orders.check(s);
      l = l.stream().filter(o -> o.own() || BzConfig.D.showCoop).toList();
      if (!l.isEmpty()) {
         BzConfig.saveState();
         if (BzConfig.D.undercutAlert) {
            alarm(l);
         }
      }
   }

   private static void alarm(List<Order> l) {
      for (Order o : l) {
         Component c = Component.literal("§6[SkyNet Bazaar] §c" + (o.sell ? "Undercut! " : "Outbid! ") + "§7Your " + (o.sell ? "sell offer" : "buy order") + " §f"
            + Fmt.num(o.amount) + "x " + o.name + " §7at §f" + price(o.price) + "§7, best is now §f" + price(o.verdict.best()) + " §8(" + Fmt.num(o.verdict.ahead())
            + " items ahead)");
         var mc = net.minecraft.client.Minecraft.getInstance();
         if (mc.player != null) {
            mc.player.sendSystemMessage(c);
         }
      }
      if (BzConfig.D.alertTitle) {
         Order o = l.get(0);
         Fx.title(l.size() > 1 ? "§c" + l.size() + " orders beaten" : (o.sell ? "§cUndercut!" : "§cOutbid!"), "§f" + o.name + (l.size() > 1 ? " §7and more" : ""), 50);
      }
      if (BzConfig.D.alertSound) {
         Fx.sound("block.note_block.bell", 0.7F, 0.8F);
      }
   }

   static String price(double p) {
      return String.format(java.util.Locale.US, p % 1.0 == 0.0 ? "%,.0f" : "%,.1f", p);
   }

   private static void onChat(Component m) {
      String raw = m.getString();
      if (raw == null) {
         return;
      }
      for (String line : raw.split("\n")) {
         String l = Theme.strip(line).trim();
         Nav.unknownCommand(l);
         if (l.startsWith("[Bazaar]")) {
            if (l.endsWith("was filled!")) {
               Nav.learn(m);
            }
            Orders.chat(l, System.currentTimeMillis());
         }
      }
   }
}
