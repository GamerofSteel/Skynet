package net.skynet.dungeons;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.common.Prices;

/** Croesus, Übersicht eines Laufs: Gewinn jeder Kiste direkt auf dem Symbol, die beste ist umrahmt. Inhalt und Kosten stehen in der Beschreibung. */
public final class ChestValues {
   private static final Pattern MENU = Pattern.compile("^(?:Master (?:Mode )?)?(?:The )?Catacombs - .*");
   private static final Pattern CHEST = Pattern.compile("^(?:Wood|Gold|Diamond|Emerald|Obsidian|Bedrock)(?: Chest)?$");
   private static final Pattern AMOUNT = Pattern.compile("^(.+?) x([\\d,]+)$");
   private static final Pattern BOOK = Pattern.compile("^Enchanted Book \\((.+)\\)$");
   private static final Pattern COINS = Pattern.compile("^([\\d,]+) Coins$");

   private static final net.skynet.common.Weak screen = new net.skynet.common.Weak();
   private static long at;
   private static final Map<Integer, Value> VALUES = new HashMap<>();
   private static int best = -1;

   private ChestValues() {
   }

   /** missing = Zahl der Items ohne Preis, opened = schon gekauft */
   public record Value(double worth, double cost, int items, int missing, boolean opened) {
      public double profit() {
         return this.worth - this.cost;
      }
   }

   /** Kistenbeschreibung lesen; null, wenn kein Inhalt drinsteht. price: Zeile ohne Anzahl → Preis je Stück, NaN = unbekannt */
   static Value read(List<String> lore, ToDoubleFunction<String> price) {
      double worth = 0.0, cost = 0.0;
      int items = 0, missing = 0, part = 0;
      boolean opened = false;
      for (String raw : lore) {
         String l = Gamble.strip(raw);
         if (l.startsWith("Contents")) {
            part = 1;
         } else if (l.startsWith("Cost")) {
            part = 2;
         } else if (l.toLowerCase(Locale.ROOT).contains("already opened")) {
            opened = true;
         } else if (l.isEmpty()) {
            part = part == 1 ? 0 : part;
         } else if (part == 1) {
            int n = 1;
            Matcher m = AMOUNT.matcher(l);
            if (m.matches()) {
               l = m.group(1);
               n = Integer.parseInt(m.group(2).replace(",", ""));
            }
            double p = price.applyAsDouble(l);
            items++;
            if (Double.isNaN(p)) {
               missing++;
            } else {
               worth += p * n;
            }
         } else if (part == 2) {
            Matcher m = COINS.matcher(l);
            if (m.matches()) {
               cost += Double.parseDouble(m.group(1).replace(",", ""));
            } else if (l.contains("Dungeon Chest Key")) {
               double p = price.applyAsDouble("Dungeon Chest Key");
               cost += Double.isNaN(p) ? 0.0 : p;
            }
         }
      }
      return items == 0 ? null : new Value(worth, cost, items, missing, opened);
   }

   /** Preis zu einem Namen aus der Beschreibung */
   static double price(String name) {
      Matcher b = BOOK.matcher(name);
      if (b.matches()) {
         return Gamble.bookValue(Gamble.bookInfo(b.group(1), List.of()));
      }
      if (name.endsWith(" Shard")) {
         return Prices.value(Gamble.shardId(name));
      }
      if (name.endsWith(" Essence")) {
         return Prices.value("ESSENCE_" + name.substring(0, name.length() - 8).toUpperCase(Locale.ROOT));
      }
      if (name.equals("Dungeon Chest Key")) {
         return Prices.value("DUNGEON_CHEST_KEY");
      }
      String id = Gamble.idByName(name);
      return id == null ? Double.NaN : Prices.value(id);
   }

   private static void scan(AbstractContainerScreen<?> s) {
      long now = System.currentTimeMillis();
      if (screen.is(s) && now - at < 500L) {
         return;
      }
      screen.set(s);
      at = now;
      VALUES.clear();
      best = -1;
      if (!Config.D.chestProfit || !MENU.matcher(Gui.title(s)).matches()) {
         return;
      }
      for (Slot sl : Gui.chestSlots(s)) {
         ItemStack st = sl.getItem();
         if (st.isEmpty() || !CHEST.matcher(Gui.name(st)).matches()) {
            continue;
         }
         Value v = read(Gui.lore(st), ChestValues::price);
         if (v != null) {
            VALUES.put(sl.index, v);
            if (!v.opened() && v.profit() > 0.0 && (best < 0 || v.profit() > VALUES.get(best).profit())) {
               best = sl.index;
            }
         }
      }
   }

   /** Zeichnet über dem Item, Koordinaten sind die des Slots. */
   public static void slot(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Slot sl) {
      scan(s);
      Value v = VALUES.get(sl.index);
      if (v == null || !(sl.index < s.getMenu().slots.size() - 36)) {
         return;
      }
      int x = sl.x, y = sl.y;
      if (v.opened()) {
         g.fill(x, y, x + 16, y + 16, 0xA0202028);
         return;
      }
      boolean plus = v.profit() >= 0.0;
      if (sl.index == best) {
         float p = 0.6F + 0.4F * (float)Math.sin(System.currentTimeMillis() / 220.0);
         int c = (int)(255.0F * p) << 24 | 0xFFD23C;
         g.fill(x - 1, y - 1, x + 17, y, c);
         g.fill(x - 1, y + 16, x + 17, y + 17, c);
         g.fill(x - 1, y, x, y + 16, c);
         g.fill(x + 16, y, x + 17, y + 16, c);
      }
      String t = (plus ? "+" : "-") + brief(Math.abs(v.profit()));
      var f = Minecraft.getInstance().font;
      float sc = Math.min(0.75F, 16.0F / Math.max(1, f.width(t)));
      g.pose().pushMatrix();
      g.pose().translate(x + 8.0F - f.width(t) * sc / 2.0F, y + 17.0F - 8.0F * sc);
      g.pose().scale(sc, sc);
      g.fill(-1, -1, f.width(t) + 1, 8, 0xC0101014);
      g.text(f, t, 0, 0, plus ? 0xFF55FF6A : 0xFFFF6A6A, false);
      g.pose().popMatrix();
   }

   /** höchstens drei Ziffern, sonst passt es nicht auf den Slot */
   static String brief(double v) {
      String u = "";
      if (v >= 999_500.0) {
         v /= 1.0E6;
         u = "M";
      } else if (v >= 1000.0) {
         v /= 1000.0;
         u = "k";
      }
      return String.format(Locale.ROOT, v < 9.95 && !u.isEmpty() ? "%.1f%s" : "%.0f%s", v, u);
   }

   public static void tooltip(ItemStack st, List<Component> lines) {
      if (!Config.D.chestProfit || !(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> s) || !screen.is(s) || VALUES.isEmpty()
         || !CHEST.matcher(Gui.name(st)).matches()) {
         return;
      }
      Value v = read(Gui.lore(st), ChestValues::price);
      if (v != null) {
         lines.add(Component.empty());
         lines.add(Component.literal("§6SkyNet §7Worth §6" + Prices.coins(v.worth()) + (v.cost() > 0.0 ? " §7- Cost §c" + Prices.coins(v.cost()) : "")
            + " §7= " + (v.profit() >= 0.0 ? "§a+" : "§c-") + Prices.coins(Math.abs(v.profit())) + (v.missing() > 0 ? " §8(" + v.missing() + " without a price)" : "")));
      }
   }

   public static String debug() {
      return "chests " + VALUES.size() + ", best " + best;
   }
}
