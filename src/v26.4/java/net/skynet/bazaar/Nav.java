package net.skynet.bazaar;

import java.util.HashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.bazaar.Order.Status;
import net.skynet.common.Fx;
import net.skynet.common.Slots;
import net.skynet.gui.Theme;
import net.skynet.qol.Gui;
import org.slf4j.LoggerFactory;

/**
 * Zur Order springen: öffnet auf Klick des Spielers das Order-Menü und markiert dort den Slot. Klickt selbst nie in Menüs.
 * Liest außerdem das Order-Menü und die Stückpreise der Bestätigungs-Menüs.
 */
public final class Nav {
   /** Bazaar-Untermenüs (Preis wählen, bestätigen …); der genaue Titel ist nicht belegt, daher großzügig */
   private static final java.util.regex.Pattern SUB = java.util.regex.Pattern.compile("(?i)bazaar|confirm|buy order|sell offer|price|pay|selling");
   private static Order focus;
   private static long focusUntil = 0L;
   private static long sentAt = 0L;
   private static long askedAt = 0L;
   private static AbstractContainerScreen<?> menu;
   private static String lastSig = "";
   private static String takenSig = "";
   private static Map<Integer, Order> slots = new HashMap<>();
   private static int manageSlot = -1;

   private Nav() {
   }

   private static boolean send(String cmd) {
      Minecraft mc = Minecraft.getInstance();
      long now = System.currentTimeMillis();
      if (mc.player == null || mc.getConnection() == null) {
         return false;
      }
      if (!Gui.inSkyBlock()) {
         BazaarClient.msg("§7Join SkyBlock first.");
         return false;
      }
      if (now - sentAt < 700L) {
         return false;
      }
      sentAt = now;
      Fx.sound("ui.button.click", 1.2F, 0.3F);
      mc.gui.setScreen(null);
      mc.getConnection().sendCommand(cmd);
      return true;
   }

   /** o = null: nur die Übersicht öffnen */
   static void toOrder(Order o) {
      boolean direct = !BzConfig.S.cmdBad;
      if (send(direct ? BzConfig.S.cmd : "bz")) {
         focus = o;
         focusUntil = System.currentTimeMillis() + 30_000L;
         askedAt = direct ? System.currentTimeMillis() : 0L;
      }
   }

   static void search(String name) {
      send("bz " + net.skynet.common.Theme.strip(name).replaceAll("[\\r\\n]", ""));
   }

   // ---------------- Befehl lernen ----------------

   /** Die „was filled!“-Meldung von Hypixel ist anklickbar: ihren Befehl für „zu meinen Orders“ übernehmen. */
   static void learn(Component msg) {
      String[] out = new String[1];
      msg.visitUnbounded((Style st, String txt) -> {
         if (out[0] == null && st.getClickEvent() instanceof ClickEvent.RunCommand c) {
            out[0] = c.command();
         }
         return java.util.Optional.empty();
      }, Style.EMPTY);
      String c = out[0] == null ? "" : out[0].replaceFirst("^/", "").trim();
      if (c.toLowerCase(Locale.ROOT).matches("[a-z]*bazaar[a-z]*( [a-z ]+)?") && (!c.equals(BzConfig.S.cmd) || BzConfig.S.cmdBad)) {
         BzConfig.S.cmd = c;
         BzConfig.S.cmdBad = false;
         BzConfig.saveState();
         LoggerFactory.getLogger("SkyNet").info("Bazaar: orders command is /{}", c);
      }
   }

   static void unknownCommand(String line) {
      if (askedAt > 0L && System.currentTimeMillis() - askedAt < 4000L && line.startsWith("Unknown command")) {
         askedAt = 0L;
         BzConfig.S.cmdBad = true;
         BzConfig.saveState();
         BazaarClient.msg("§7No direct command for your orders. Click again: SkyNet opens /bz and marks the way.");
      }
   }

   // ---------------- Menüs ----------------

   private static boolean own(Slot s) {
      return s.container instanceof Inventory;
   }

   static void tick(AbstractContainerScreen<?> s, long now, boolean full) {
      if (s == null) {
         menu = null;
         lastSig = takenSig = "";
         slots = new HashMap<>();
         manageSlot = -1;
         return;
      }
      if (s != menu) {
         menu = s;
         lastSig = takenSig = "";
         slots = new HashMap<>();
         manageSlot = -1;
      }
      String title = Gui.title(s);
      if (Orders.TITLE.matcher(title).matches()) {
         if (full) {
            readOrders(s, now);
         }
      } else if (SUB.matcher(title).find() && !title.startsWith("Order options")) {
         manageSlot = -1;
         for (Slot sl : s.getMenu().slots) {
            ItemStack st = sl.getItem();
            if (own(sl) || st.isEmpty()) {
               continue;
            }
            if (Gui.name(st).equals("Manage Orders")) {
               manageSlot = sl.index;
            }
            for (String l : Gui.lore(st)) {
               var m = Orders.UNIT.matcher(l);
               if (m.matches()) {
                  Orders.sawPrice(Orders.num(m.group(1)), now);
               }
            }
         }
      }
   }

   private static void readOrders(AbstractContainerScreen<?> s, long now) {
      Minecraft mc = Minecraft.getInstance();
      String me = mc.getUser().getName();
      List<Order> found = new ArrayList<>();
      Map<Integer, Order> at = new HashMap<>();
      StringBuilder sig = new StringBuilder();
      boolean any = false;
      for (Slot sl : s.getMenu().slots) {
         ItemStack st = sl.getItem();
         if (own(sl) || st.isEmpty()) {
            continue;
         }
         any = true;
         String n = Gui.name(st);
         if (!n.startsWith("BUY ") && !n.startsWith("SELL ")) {
            continue;
         }
         List<String> lore = Gui.lore(st);
         sig.append(sl.index).append(n).append(lore).append('\n');
         Order o = Orders.parse(n, lore, me);
         if (o != null) {
            found.add(o);
            at.put(sl.index, o);
         }
      }
      // Slots kommen einzeln an: erst übernehmen, wenn sich zwischen zwei Ticks nichts mehr ändert
      String now1 = any + "|" + sig;
      boolean stable = any && now1.equals(lastSig);
      lastSig = now1;
      if (!stable || now1.equals(takenSig)) {
         return;
      }
      takenSig = now1;
      Orders.fromMenu(found, now);
      slots = at;
      BazaarClient.recheck();
      debug(sig.toString(), found.size());
   }

   /** Rohtext des zuletzt gelesenen Menüs, falls Hypixel den Wortlaut ändert. */
   private static void debug(String raw, int n) {
      try {
         var f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("bazaar-debug.txt");
         java.nio.file.Files.createDirectories(f.getParent());
         java.nio.file.Files.writeString(f, "orders read: " + n + "\ncommand: /" + BzConfig.S.cmd + (BzConfig.S.cmdBad ? " (unknown to server)" : "") + "\ntax: " + BzConfig.S.tax + "\n\n" + raw);
      } catch (Exception ignored) {
      }
   }

   private static boolean focused(Order o) {
      return focus != null && System.currentTimeMillis() < focusUntil && o.sell == focus.sell && o.amount == focus.amount
         && Ids.key(o.name).equals(Ids.key(focus.name)) && o.samePrice(focus.price, focus.eps());
   }

   static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      if (s != menu) {
         return;
      }
      boolean pulse = System.currentTimeMillis() / 300L % 2L == 0L;
      if (manageSlot >= 0 && System.currentTimeMillis() < focusUntil) {
         for (Slot sl : s.getMenu().slots) {
            if (sl.index == manageSlot) {
               Slots.frame(s, g, sl, pulse ? -1 : BazaarScreen.AC);
            }
         }
      }
      if (slots.isEmpty()) {
         return;
      }
      for (Slot sl : s.getMenu().slots) {
         Order o = slots.get(sl.index);
         if (o == null || sl.getItem().isEmpty()) {
            continue;
         }
         if (focused(o)) {
            Slots.fill(s, g, sl, pulse ? 0x60FFFFFF : 0x30FFFFFF);
            Slots.frame(s, g, sl, pulse ? -1 : BazaarScreen.AC);
         } else if (BzConfig.D.highlight) {
            int c = argb(o.status());
            if (c != 0) {
               Slots.frame(s, g, sl, c);
            }
         }
      }
   }

   static int argb(Status s) {
      return switch (s) {
         case FILLED -> Theme.GOLD;
         case TOP -> Theme.UP;
         case MATCHED, GONE -> 0xFFFFE04A;
         case BEHIND, EXPIRED -> Theme.DOWN;
         default -> 0;
      };
   }
}
