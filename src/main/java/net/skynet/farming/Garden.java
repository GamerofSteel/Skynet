package net.skynet.farming;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.Alerts;
import net.skynet.Data;
import net.skynet.common.Fx;
import net.skynet.common.HudCard;
import net.skynet.common.ItemData;
import net.skynet.common.ItemSession;
import net.skynet.common.World;
import net.skynet.qol.Gui;
import net.skynet.qol.SidePanel;

/** Garden: Visitors (Kosten, Gewinn, Einkaufsliste), Composter und Jacob's Contest aus Tab-Liste und Menü. */
public final class Garden {
   static final Pattern NEED = Pattern.compile("^(.+?)(?: x([\\d,]+))?$");
   static final Pattern REWARD = Pattern.compile("^\\+?([\\d,.]+[kM]?) (.+)$");
   static final Pattern ARRIVED = Pattern.compile("^(?!\\[|.*: )(.{2,40}) has arrived on your Garden!$");
   private static final int GREEN = 0xFF55FF7A;
   private static final int RED = 0xFFFF5B5B;
   private static final int WHITE = 0xFFF2F5FA;

   /** Stand aus der Tab-Liste. */
   static final class Info {
      int visitors = -1;
      final List<String> names = new ArrayList<>();
      String next = "";
      String matter = "";
      String fuel = "";
      String left = "";
      String compost = "";
      String contest = "";
      final List<String> crops = new ArrayList<>();
      String copper = "";

      boolean full() {
         return this.next.toLowerCase(Locale.ROOT).contains("queue full");
      }

      boolean composterOff() {
         return this.left.equalsIgnoreCase("INACTIVE") || this.matter.equals("0") || this.fuel.equals("0");
      }
   }

   /** Angebot eines Visitors. */
   static final class Offer {
      final Map<String, Integer> need = new LinkedHashMap<>();
      final Map<String, Integer> gain = new LinkedHashMap<>();
      long copper = 0L;
      final List<String> xp = new ArrayList<>();
      double cost = 0.0;
      double worth = 0.0;
      boolean unknown = false;
   }

   static Info info = new Info();
   /** Visitor → Angebot, solange er im Garden steht. */
   static final Map<String, Offer> OFFERS = new LinkedHashMap<>();
   private static int ticks = 0;
   private static boolean wasFull = false;
   private static boolean wasOff = false;

   private Garden() {
   }

   static Info parse(List<String> tab, List<String> side) {
      Info i = new Info();
      String part = "";
      for (String raw : tab) {
         String l = raw.trim();
         int c = l.indexOf(':');
         String key = c < 0 ? "" : l.substring(0, c).trim();
         String val = c < 0 ? "" : l.substring(c + 1).trim();
         switch (key) {
            case "Visitors" -> {
               part = "v";
               String n = val.replaceAll("[^0-9]", "");
               i.visitors = n.isEmpty() || n.length() > 3 ? 0 : Integer.parseInt(n);
               continue;
            }
            case "Next Visitor" -> i.next = val;
            case "Organic Matter" -> i.matter = val;
            case "Fuel" -> i.fuel = val;
            case "Time Left" -> i.left = val;
            case "Stored Compost" -> i.compost = val;
            case "Brass", "Copper" -> i.copper = val;
            case "Jacob's Contest" -> {
               part = "j";
               i.contest = val;
               continue;
            }
            default -> {
               if (c < 0 && part.equals("v") && i.names.size() < i.visitors && !l.isEmpty()) {
                  i.names.add(l);
                  continue;
               }
               if (part.equals("j") && i.crops.size() < 3 && !l.isEmpty()) {
                  if (c >= 0 && key.equals("Starts In")) {
                     i.contest = "in " + val;
                     continue;
                  }
                  i.crops.add(l);
                  continue;
               }
            }
         }
         if (!key.isEmpty()) {
            part = "";
         }
      }
      for (String l : side) {
         // Hypixel hat Copper in Brass umbenannt
         if (l.startsWith("Brass: ") || l.startsWith("Copper: ")) {
            i.copper = l.substring(l.indexOf(':') + 1).trim();
         }
      }
      return i;
   }

   static double buy(String id) {
      if (id == null || id.isEmpty()) {
         return Double.NaN;
      }
      double v = Alerts.currentPrice(id);
      return v > 0.0 ? v : Data.value(id);
   }

   /** Lore von „Accept Offer“. */
   static Offer offer(List<String> lore, java.util.function.ToDoubleFunction<String> price) {
      Offer o = new Offer();
      int part = 0;
      for (String raw : lore) {
         String l = raw.trim();
         if (l.startsWith("Items Required")) {
            part = 1;
            continue;
         }
         if (l.startsWith("Rewards")) {
            part = 2;
            continue;
         }
         if (l.isEmpty() || l.startsWith("Click") || l.startsWith("Missing") || l.startsWith("You don't")) {
            if (part == 2 || !l.isEmpty()) {
               part = 0;
            }
            continue;
         }
         if (part == 1) {
            add(o.need, l);
         } else if (part == 2) {
            Matcher m = REWARD.matcher(l);
            if (l.startsWith("+") && m.matches()) {
               String what = m.group(2);
               if (what.equals("Brass") || what.equals("Copper")) {
                  o.copper = (long)num(m.group(1));
               } else if (what.endsWith("XP") || what.contains("Experience") || what.contains("owder") || what.equals("Bits") || what.equals("Pelts")) {
                  o.xp.add("+" + m.group(1) + " " + what);
               } else {
                  o.gain.merge(what, (int)Math.max(1.0, num(m.group(1))), Integer::sum);
               }
            } else {
               add(o.gain, l);
            }
         }
      }
      for (Map.Entry<String, Integer> e : o.need.entrySet()) {
         double p = price.applyAsDouble(e.getKey());
         if (p > 0.0) {
            o.cost += p * e.getValue();
         } else {
            o.unknown = true;
         }
      }
      for (Map.Entry<String, Integer> e : o.gain.entrySet()) {
         double p = price.applyAsDouble(e.getKey());
         if (p > 0.0) {
            o.worth += p * e.getValue();
         }
      }
      return o;
   }

   private static void add(Map<String, Integer> m, String l) {
      Matcher x = NEED.matcher(l);
      if (x.matches()) {
         m.merge(x.group(1).trim(), x.group(2) == null ? 1 : Integer.parseInt(x.group(2).replace(",", "")), Integer::sum);
      }
   }

   static double num(String s) {
      String t = s.replace(",", "");
      double f = 1.0;
      if (t.endsWith("k")) {
         f = 1000.0;
      } else if (t.endsWith("M")) {
         f = 1_000_000.0;
      }
      try {
         return Double.parseDouble(t.replaceAll("[kM]", "")) * f;
      } catch (NumberFormatException e) {
         return 0.0;
      }
   }

   static void tick(Minecraft mc) {
      if (++ticks % 20 != 0) {
         return;
      }
      if (mc.player == null || !World.inGarden()) {
         return;
      }
      Info i = parse(World.tab(), World.sidebar());
      info = i;
      if (i.visitors >= 0 && System.currentTimeMillis() - World.levelAt() > 5000L) {
         OFFERS.keySet().removeIf(n -> !i.names.contains(n));
         boolean full = i.full();
         if (full && !wasFull && FarmingConfig.D.visitorAlert) {
            Fx.title("§e§lVISITOR QUEUE FULL", "§7Serve one so that new visitors can arrive", 40);
            Fx.sound("block.note_block.pling", 0.8F, 1.0F);
         }
         wasFull = full;
      }
      if (!i.left.isEmpty()) {
         boolean off = i.composterOff();
         if (off && !wasOff && FarmingConfig.D.composterAlert) {
            Fx.title("§6§lCOMPOSTER STOPPED", i.fuel.equals("0") ? "§7Out of fuel" : "§7Needs organic matter or fuel", 40);
            Fx.sound("block.note_block.bass", 0.8F, 1.0F);
         }
         wasOff = off;
      }
   }

   static void onChat(String line) {
      Matcher m = ARRIVED.matcher(line);
      if (m.matches() && FarmingConfig.D.visitorAlert) {
         Fx.title("§a§l" + m.group(1), "§7arrived on your Garden", 30);
         Fx.sound("block.note_block.chime", 1.2F, 0.8F);
      }
   }

   // ---- Visitor-Menü ----

   private static final net.skynet.common.Weak seenMenu = new net.skynet.common.Weak();
   private static long seenAt = 0L;
   private static Offer shown;
   private static String visitor = "";

   public static void menu(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      if (!FarmingConfig.D.visitorProfit || !Gui.inSkyBlock()) {
         return;
      }
      long now = System.currentTimeMillis();
      if (!seenMenu.is(s) || now - seenAt > 500L) {
         seenMenu.set(s);
         seenAt = now;
         shown = null;
         ItemStack accept = null;
         ItemStack npc = null;
         for (Slot sl : s.getMenu().slots) {
            if (!(sl.container instanceof Inventory) && !sl.getItem().isEmpty()) {
               String n = Gui.name(sl.getItem());
               if (n.equals("Accept Offer")) {
                  accept = sl.getItem();
               } else if (npc == null && Gui.lore(sl.getItem()).stream().anyMatch(l -> l.startsWith("Times Visited"))) {
                  npc = sl.getItem();
               }
            }
         }
         if (accept != null && npc != null) {
            visitor = Gui.name(npc);
            shown = offer(Gui.lore(accept), n -> buy(ItemData.idOf(n, null)));
            if (!shown.need.isEmpty() && World.inGarden()) {
               OFFERS.put(visitor, shown);
            }
         }
      }
      if (shown != null && !shown.need.isEmpty()) {
         panel(visitor, shown).draw(s, g);
      }
   }

   static SidePanel panel(String name, Offer o) {
      SidePanel p = new SidePanel(name, GREEN);
      p.section("Wants");
      for (Map.Entry<String, Integer> e : o.need.entrySet()) {
         double v = buy(ItemData.idOf(e.getKey(), null));
         p.row(icon(e.getKey()), e.getKey() + " §7x" + e.getValue(), v > 0.0 ? "§c" + ItemSession.coinsFmt(v * e.getValue()) : "§8no price");
      }
      if (!o.gain.isEmpty() || !o.xp.isEmpty()) {
         p.section("Gives");
         for (Map.Entry<String, Integer> e : o.gain.entrySet()) {
            double v = buy(ItemData.idOf(e.getKey(), null));
            p.row(icon(e.getKey()), "§b" + e.getKey() + (e.getValue() > 1 ? " §7x" + e.getValue() : ""), v > 0.0 ? "§a" + ItemSession.coinsFmt(v * e.getValue()) : "");
         }
         for (String x : o.xp) {
            p.row("§7" + x, "");
         }
      }
      p.section("Result");
      double net = o.worth - o.cost;
      p.row("Profit", (net >= 0.0 ? "§a+" : "§c") + ItemSession.coinsFmt(net) + (o.unknown ? "§8?" : ""));
      if (o.copper > 0L) {
         p.row("§6Brass", "§6" + o.copper);
         p.row("Coins per brass", "§f" + (net >= 0.0 ? "free" : ItemSession.coinsFmt(-net / o.copper)));
      }
      return p;
   }

   private static Object icon(String name) {
      return HudCard.named(name);
   }

   // ---- Fenster ----

   static boolean visible() {
      return FarmingConfig.D.gardenHud && World.inGarden();
   }

   static HudCard card(boolean preview) {
      Info i = info;
      Map<String, Offer> offers = OFFERS;
      if (preview && i.visitors < 0) {
         i = parse(List.of("Visitors: (3)", "Jerry", "Librarian", "Weaponsmith", "Next Visitor: 11m", "Jacob's Contest: 12m left", "☘ Cactus", "○ Melon", "○ Wheat",
            "Organic Matter: 12.4k", "Fuel: 31k", "Time Left: 4h 12m", "Stored Compost: 218"), List.of("Brass: 1,204"));
      }
      HudCard c = new HudCard("Garden", HudCard.item("COPPER", Items.SUNFLOWER), GREEN).sub(i.copper.isEmpty() ? "" : i.copper + " Brass").live(true);
      if (i.visitors >= 0) {
         boolean full = i.full();
         c.wide(HudCard.Glyph.LEAF, i.visitors + (i.visitors == 1 ? " visitor" : " visitors"), full ? "Queue full" : "Garden visitors", full ? "FULL" : i.next.isEmpty() ? "-" : i.next,
            "Next", -1.0, full ? RED : GREEN);
         for (String n : i.names) {
            Offer o = offers.get(n);
            c.row(null, n, WHITE, "", o == null ? "" : o.copper + " Brass · " + ItemSession.coinsFmt(o.cost), o == null ? WHITE : HudCard.GOLD);
         }
         if (FarmingConfig.D.shoppingList && !offers.isEmpty()) {
            Map<String, Integer> sum = new LinkedHashMap<>();
            offers.values().forEach(o -> o.need.forEach((k, v) -> sum.merge(k, v, Integer::sum)));
            c.section("Shopping list");
            int left = 6;
            for (Map.Entry<String, Integer> e : sum.entrySet()) {
               if (left-- == 0) {
                  c.note("+" + (sum.size() - 6) + " more");
                  break;
               }
               int have = have(e.getKey());
               boolean ok = have >= e.getValue();
               c.row(HudCard.named(e.getKey()), e.getKey(), ok ? GREEN : WHITE, "", have + "/" + e.getValue(), ok ? GREEN : 0xFFFFC23D);
            }
         }
      }
      if (!i.contest.isEmpty() || !i.crops.isEmpty()) {
         c.section("Jacob's Contest " + i.contest);
         for (String s : i.crops) {
            boolean boost = !s.startsWith("○");
            String n = s.replaceFirst("^[^\\p{L}]+", "");
            c.row(HudCard.named(crop(n)), n, boost ? HudCard.GOLD : WHITE, "", boost ? "boosted" : "", HudCard.GOLD);
         }
      }
      if (!i.left.isEmpty() || !i.matter.isEmpty()) {
         c.section("Composter");
         if (i.composterOff()) {
            c.banner("COMPOSTER STOPPED", RED);
         }
         c.row(HudCard.Glyph.CLOCK, "Time left", WHITE, "", i.left, i.composterOff() ? RED : WHITE);
         c.row(null, "Matter / Fuel", WHITE, "", i.matter + " / " + i.fuel, HudCard.GOLD);
         if (!i.compost.isEmpty()) {
            c.row(null, "Compost", WHITE, "", i.compost, WHITE);
         }
      }
      if (i.visitors < 0 && i.left.isEmpty() && i.contest.isEmpty()) {
         c.note("Turn on Visitors, Composter and Jacob in /widget");
      }
      return c;
   }

   private static String crop(String n) {
      String t = n.replaceAll(" .*\\d.*$", "");
      return switch (t) {
         case "Mushroom" -> "Red Mushroom";
         case "Melon" -> "Melon Slice";
         default -> t;
      };
   }

   private static int have(String name) {
      Minecraft mc = Minecraft.getInstance();
      int n = 0;
      if (mc.player != null) {
         for (int k = 0; k < 36; k++) {
            ItemStack st = mc.player.getInventory().getItem(k);
            if (!st.isEmpty() && Gui.name(st).equals(name)) {
               n += st.getCount();
            }
         }
      }
      return n;
   }
}
