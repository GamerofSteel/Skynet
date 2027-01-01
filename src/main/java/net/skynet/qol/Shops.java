package net.skynet.qol;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.Alerts;

/** Kleine Menü-Hilfen: Croesus (was ist noch offen), Salvage (was kann weg), Bits Shop (Coins je Bit). */
final class Shops {
   private static final Pattern CROESUS = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?(?:Croesus|Vesuvius)$");
   private static final Pattern BITS = Pattern.compile("Cost ([\\d,]+) Bits");
   private static final Pattern BITS_MENU = Pattern.compile("Community Shop|Bits Shop");
   private static final Pattern DUNGEON = Pattern.compile("DUNGEON(?! ITEM)");
   private static final double CHEAP = 100_000;

   private Shops() {
   }

   private static final java.util.Set<String> JUNK = java.util.Set.of("DEFUSE_KIT", "TRAINING_WEIGHTS", "DUNGEON_LORE_PAPER", "REVIVE_STONE");

   /** wertlose Funde aus Dungeons, die man beim Händler verkaufen kann */
   static boolean junk(String id, String name) {
      return JUNK.contains(id) || id.equals("POTION") && name.contains("Healing VIII Splash Potion");
   }

   private static final Pattern HUNTING_BOX = Pattern.compile("^(?:\\(\\d+/\\d+\\) )?Hunting Box$");
   private static final Pattern OWNED = Pattern.compile("Owned: ([\\d,]+) Shards?");
   private static final Pattern SYPHON = Pattern.compile("Syphon ([\\d,]+)(?: more)?(?: shards?)?(?: more)? to (?:level up|unlock)!");

   /** Hunting Box: 1 = genug Shards fuer die naechste Stufe, -1 = noch gesperrt, 0 = nichts zu tun */
   static int shards(List<String> lore) {
      String all = String.join(" ", lore);
      Matcher o = OWNED.matcher(all), s = SYPHON.matcher(all);
      if (!o.find() || !s.find()) {
         return 0;
      }
      boolean enough = Integer.parseInt(o.group(1).replace(",", "")) >= Integer.parseInt(s.group(1).replace(",", ""));
      return !enough ? 0 : lore.stream().anyMatch(l -> l.trim().startsWith("Requires")) ? -1 : 1;
   }

   /** 2 = nichts mehr zu holen, 1 = eine Truhe geöffnet, 0 = unberührt, -1 = kein Lauf */
   static int run(List<String> lore) {
      String all = String.join("\n", lore);
      return all.contains("No more chests to open!") ? 2 : all.contains("Opened Chest:") ? 1 : all.toLowerCase(Locale.ROOT).contains("no chests opened") || all.contains("Click to view chests!") ? 0 : -1;
   }

   /** Kosten in Bits oder 0 */
   static long bits(List<String> lore) {
      Matcher m = BITS.matcher(String.join(" ", lore));
      return m.find() ? Long.parseLong(m.group(1).replace(",", "")) : 0;
   }

   static boolean salvage(String id, List<String> lore, double price) {
      return !id.isEmpty() && price >= 0 && price < CHEAP && lore.stream().anyMatch(l -> DUNGEON.matcher(l).find());
   }

   static void slot(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Slot sl) {
      ItemStack st = sl.getItem();
      if (st.isEmpty()) {
         return;
      }
      net.skynet.dungeons.ChestValues.slot(s, g, sl);
      String t = Gui.title(s);
      if (QolConfig.D.croesusHelper && CROESUS.matcher(t).find()) {
         int r = run(Gui.lore(st));
         if (r == 2) {
            g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, 0xB0202028);
         } else if (r >= 0) {
            g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, r == 0 ? 0x7040FF60 : 0x70FFC030);
         }
      } else if (QolConfig.D.sellHelper && (t.equals("Ophelia") || t.equals("Booster Cookie"))) {
         if (sl.container instanceof net.minecraft.world.entity.player.Inventory && junk(Gui.sbId(st), Gui.name(st))) {
            g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, 0x8040FF60);
         }
      } else if (QolConfig.D.raffleHelper && sl.index < 54 && t.contains("Raffle Tasks")) {
         String all = String.join(" ", Gui.lore(st));
         if (all.contains("INCOMPLETE")) {
            g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, 0x70FFC030);
         } else if (all.contains("COMPLETE")) {
            g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, 0xA0202028);
         }
      } else if (QolConfig.D.raffleHelper && sl.index < 54 && t.contains("Previous Raffles")) {
         if (String.join(" ", Gui.lore(st)).contains("Click to reveal your prize!")) {
            g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, 0x9040FF60);
         }
      } else if (QolConfig.D.huntingBox && sl.index < 54 && HUNTING_BOX.matcher(t).find()) {
         int r = shards(Gui.lore(st));
         if (r != 0) {
            g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, r == 1 ? 0x8040FF60 : 0x70FF5050);
         }
      } else if (QolConfig.D.slayerClaims && t.endsWith("Slayer LVL Rewards")) {
         if (Gui.lore(st).contains("Click to claim rewards!")) {
            g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, 0x9040FF60);
         }
      } else if (QolConfig.D.salvageHelper && t.startsWith("Salvage Items") && salvage(Gui.sbId(st), Gui.lore(st), Alerts.currentPrice(Gui.sbId(st)))) {
         g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, 0x80FFE040);
      }
   }

   static void tooltip(ItemStack st, List<Component> lines) {
      net.skynet.dungeons.ChestValues.tooltip(st, lines);
      if (!QolConfig.D.bitsValue || !(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> s) || !BITS_MENU.matcher(Gui.title(s)).find()) {
         return;
      }
      long b = bits(Gui.lore(st));
      double p = b == 0 ? 0 : Alerts.currentPrice(Gui.sbId(st)) * st.getCount();
      if (p > 0) {
         lines.add(Component.literal(String.format(Locale.ROOT, "§6SkyNet §7Worth §f%,.0f §7coins per Bit", p / b)));
      }
   }
}
