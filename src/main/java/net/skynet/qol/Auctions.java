package net.skynet.qol;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.PriceStats;
import net.skynet.SkyNetClient;
import net.skynet.common.Fx;
import net.skynet.common.ItemSession;
import net.skynet.common.JsonCfg;
import net.skynet.common.Slots;

/** Auktionshaus: eigene Angebote gegen den Lowest BIN, Preis-Hilfe beim Erstellen, Verkaufs-Einnahmen, Hinweis beim Unterbieten. */
public final class Auctions {
   private static final Pattern MANAGE = Pattern.compile("^Manage Auctions$");
   private static final Pattern CREATE = Pattern.compile("^Create (?:BIN )?Auction$");
   private static final String[] CHANGED = {"enchantments", "modifier", "upgrade_level", "dungeon_item_level", "rarity_upgrades", "hot_potato_count", "gems",
      "ability_scroll", "runes", "attributes", "talisman_enrichment", "art_of_war_count", "skin", "dye_item"};
   private static final int GREEN = 0xFF4CE07A;
   private static final int RED = 0xFFFF5050;
   private static final int GRAY = 0xFF8D99AE;
   private static final JsonCfg<AucBook.Data> FILE = new JsonCfg<>("skynet-auctions.json", AucBook.Data.class, AucBook.Data::new);

   private static final net.skynet.common.Weak screen = new net.skynet.common.Weak();
   private static long readAt;
   private static String lastKey = "";
   private static String adopted = "";
   private static String dumped = "";
   private static SidePanel panel;
   private static final Map<Integer, AucBook.Listing> SLOTS = new HashMap<>();
   private static Map<String, Double> prices = Map.of();
   private static long pricesAt;
   private static int ticks;

   private Auctions() {
   }

   static void register() {
      AucBook.Data d = FILE.load();
      if (d.sales == null) {
         d.sales = new ArrayList<>();
      }
      if (d.listings == null) {
         d.listings = new ArrayList<>();
      }
      AucBook.D = d;
      ClientCommandRegistrationCallback.EVENT.register((ds, access) -> {
         for (String k : new String[]{"auctions", "ah"}) {
            ds.register(ClientCommands.literal("skynet").then(ClientCommands.literal(k).executes(c -> {
               summary();
               return 1;
            })));
         }
      });
   }

   static void flush() {
      FILE.flush();
   }

   static void onChat(String s) {
      if (Gui.inSkyBlock() && AucBook.chat(s, System.currentTimeMillis())) {
         FILE.save();
      }
   }

   static void tick(Minecraft mc) {
      if (++ticks % 20 != 0) {
         return;
      }
      if (ticks % 200 == 0) {
         FILE.flush();
      }
      // neue Preise erkennt man an der neuen Map: updatedAt springt auch, wenn der Abruf fehlschlug
      if (mc.player == null || !Gui.inSkyBlock() || Data.lbin == prices || Data.lbin.isEmpty()) {
         return;
      }
      prices = Data.lbin;
      pricesAt = System.currentTimeMillis();
      List<AucBook.Listing> l = AucBook.check(prices, pricesAt);
      if (l.isEmpty()) {
         return;
      }
      FILE.save();
      if (QolConfig.D.auctionAlert) {
         for (AucBook.Listing a : l) {
            Fx.msg("§6[SkyNet]", "§cUndercut! §7Your §f" + a.name + " §7is up for §f" + Fmt.coins(a.price) + "§7, the cheapest is now §f" + Fmt.coins(prices.get(a.id)));
         }
         Fx.sound("block.note_block.bell", 0.7F, 0.7F);
      }
   }

   private static long today() {
      return LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
   }

   private static void summary() {
      long now = System.currentTimeMillis();
      long week = now - 7L * 86_400_000L;
      int open = 0;
      int wait = 0;
      double collect = 0.0;
      for (AucBook.Listing a : AucBook.D.listings) {
         open += a.open(now) ? 1 : 0;
         if (a.sold) {
            wait++;
            collect += net(a.price);
         }
      }
      Fx.msg("§6[SkyNet]", "§7Auctions: §f" + open + " §7open, §a" + wait + " §7sold and waiting" + (wait > 0 ? " §8(§6" + Fmt.coins(collect) + "§8)" : ""));
      Fx.msg("§6[SkyNet]", "§7Sales today §6" + Fmt.coins(AucBook.sum(today())) + "§7, last 7 days §6" + Fmt.coins(AucBook.sum(week)));
      int n = 0;
      for (Map.Entry<String, double[]> e : AucBook.top(week).entrySet()) {
         if (n++ == 5) {
            break;
         }
         Fx.msg("§8-", "§f" + e.getKey() + " §7x" + (int)e.getValue()[0] + " §6" + Fmt.coins(e.getValue()[1]));
      }
   }

   /** Was beim Abholen ankommt: 1 % Steuer ab 1M (im Chat so gesehen: 7,000,000 → 6,930,000). */
   static double net(double p) {
      return p >= 1_000_000.0 ? p * 0.99 : p;
   }

   private static boolean plain(ItemStack st, String id) {
      CustomData cd = st.get(DataComponents.CUSTOM_DATA);
      if (cd == null || id == null || id.isEmpty() || id.contains(";") || id.startsWith("RUNE") || st.getCount() != 1) {
         return false;
      }
      CompoundTag t = cd.copyTag();
      for (String k : CHANGED) {
         if (t.contains(k)) {
            return false;
         }
      }
      return true;
   }

   /** Fenster und Rahmen neben „Manage Auctions“ und „Create BIN Auction“. */
   static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      if (!QolConfig.D.auctionPanel || !Gui.inSkyBlock()) {
         return;
      }
      String t = Gui.plainTitle(s);
      boolean manage = MANAGE.matcher(t).matches();
      if (!manage && !CREATE.matcher(t).matches()) {
         return;
      }
      long now = System.currentTimeMillis();
      if (!screen.is(s)) {
         screen.set(s);
         readAt = 0L;
         lastKey = "";
         adopted = "";
         panel = null;
         SLOTS.clear();
      }
      if (now - readAt > 400L) {
         readAt = now;
         if (manage) {
            manage(s, now);
         } else {
            create(s, now);
         }
      }
      if (manage) {
         for (Slot sl : s.getMenu().slots) {
            AucBook.Listing a = SLOTS.get(sl.index);
            if (a != null && !sl.getItem().isEmpty()) {
               int c = a.sold ? GREEN : !a.open(now) ? GRAY : AucBook.beaten(a, Data.lbin, pricesAt, now) > 0.0 ? RED : 0;
               if (c != 0) {
                  Slots.frame(s, g, sl, c);
               }
            }
         }
      }
      if (panel != null) {
         panel.draw(s, g);
      }
   }

   private static void manage(AbstractContainerScreen<?> s, long now) {
      Minecraft mc = Minecraft.getInstance();
      String me = mc.player == null ? "" : mc.player.getGameProfile().name();
      List<AucBook.Listing> l = new ArrayList<>();
      StringBuilder key = new StringBuilder();
      StringBuilder dump = new StringBuilder(Gui.title(s)).append('\n');
      boolean loaded = false;
      SLOTS.clear();
      for (Slot sl : s.getMenu().slots) {
         ItemStack st = sl.getItem();
         if (sl.container instanceof Inventory || st.isEmpty()) {
            continue;
         }
         String n = Gui.name(st);
         List<String> lore = Gui.lore(st);
         loaded |= n.equals("Create Auction") || n.equals("Go Back");
         AucBook.Listing a = AucBook.parse(n, lore, me, now);
         note(dump, sl.index, n, lore, a != null);
         if (a == null) {
            continue;
         }
         String id = SkyNetClient.skyblockId(st);
         a.id = id == null ? "" : id;
         a.plain = plain(st, id);
         l.add(a);
         SLOTS.put(sl.index, a);
         key.append(sl.index).append(n).append(a.price).append(a.sold).append(a.expired).append('|');
      }
      dump(dump.toString());
      if (!loaded && l.isEmpty()) {
         return; // Menü lädt noch
      }
      // erst übernehmen, wenn zwei Lesungen gleich sind: Slots können einzeln ankommen
      String k = key.append('#').toString();
      if (k.equals(lastKey) && !k.equals(adopted)) {
         adopted = k;
         AucBook.fromMenu(l);
         FILE.save();
      }
      lastKey = k;

      SidePanel p = new SidePanel("Auctions", 0xFFFFC23D);
      double collect = 0.0;
      double open = 0.0;
      for (AucBook.Listing a : l) {
         String r;
         if (a.sold) {
            collect += net(a.price);
            r = "§asold";
         } else if (!a.open(now)) {
            r = "§8expired";
         } else {
            open += a.price;
            double b = AucBook.beaten(a, Data.lbin, pricesAt, now);
            Double lb = Data.lbin.get(a.id);
            r = b > 0.0 ? "§cbest " + ItemSession.coinsFmt(b) : a.plain && lb != null && pricesAt >= a.since + 60_000L ? "§acheapest" : lb != null ? "§8base " + ItemSession.coinsFmt(lb) : "§8-";
         }
         String n = a.name.length() > 24 ? a.name.substring(0, 23) + "…" : a.name;
         p.row((a.mine ? "" : "§7") + n + " §6" + ItemSession.coinsFmt(a.price), r);
      }
      if (!l.isEmpty()) {
         p.section("Total");
         p.row("Still up", "§6" + ItemSession.coinsFmt(open));
         p.row("To collect", (collect > 0.0 ? "§a" : "§8") + ItemSession.coinsFmt(collect));
      }
      p.section("Sales");
      p.row("Today", "§6" + ItemSession.coinsFmt(AucBook.sum(today())));
      p.row("Last 7 days", "§6" + ItemSession.coinsFmt(AucBook.sum(now - 7L * 86_400_000L)));
      panel = p;
   }

   private static void create(AbstractContainerScreen<?> s, long now) {
      ItemStack item = ItemStack.EMPTY;
      double price = 0.0;
      StringBuilder dump = new StringBuilder(Gui.title(s)).append('\n');
      for (Slot sl : s.getMenu().slots) {
         ItemStack st = sl.getItem();
         if (sl.container instanceof Inventory || st.isEmpty()) {
            continue;
         }
         String n = Gui.name(st);
         List<String> lore = Gui.lore(st);
         note(dump, sl.index, n, lore, false);
         String id = SkyNetClient.skyblockId(st);
         if (item.isEmpty() && id != null && !id.isEmpty()) {
            item = st;
         }
         Matcher m = AucBook.DRAFT.matcher(n.trim());
         if (m.matches()) {
            price = AucBook.num(m.group(1));
         }
         for (String l : lore) {
            if ((m = AucBook.DRAFT.matcher(l.trim())).matches()) {
               price = AucBook.num(m.group(1));
            }
         }
      }
      dump(dump.toString());
      if (item.isEmpty()) {
         panel = null;
         return;
      }
      String id = SkyNetClient.skyblockId(item);
      boolean plain = plain(item, id);
      AucBook.Listing a = new AucBook.Listing();
      a.name = Gui.name(item);
      a.id = id;
      a.price = price;
      a.plain = plain;
      AucBook.draft = a;

      SidePanel p = new SidePanel("Price check", 0xFFFFC23D);
      p.row(item, a.name, "");
      Double lb = Data.lbin.get(id);
      PriceStats.Stats st = PriceStats.get(id);
      p.row(plain ? "Lowest BIN" : "Lowest BIN (base item)", lb == null ? "§8none" : "§6" + ItemSession.coinsFmt(lb));
      if (st != null && st.median1d > 0.0) {
         p.row("Median (1 day)", "§6" + ItemSession.coinsFmt(st.median1d));
      }
      if (st != null && st.vol1d >= 0.0) {
         p.row("Sold per day", "§f" + ItemSession.num(Math.round(st.vol1d)));
      }
      if (lb != null && plain) {
         boolean own = false;
         for (AucBook.Listing x : AucBook.D.listings) {
            own |= x.mine && x.open(now) && x.id.equals(id) && x.price == lb;
         }
         p.section("Tip");
         p.row(own ? "You are the cheapest" : "To be the cheapest", "§a" + String.format(java.util.Locale.US, "%,.0f", own ? lb : Math.max(1.0, lb - 1.0)));
         if (st != null && st.median1d > 0.0 && lb < st.median1d * 0.75) {
            p.row("§eLowest BIN is far below the median", "");
         }
      } else if (!plain) {
         p.row("§8Upgrades and levels are not included", "");
      }
      if (price > 0.0) {
         p.section("Your price");
         p.row("Price", "§6" + ItemSession.coinsFmt(price));
         p.row("After fees", "§6" + ItemSession.coinsFmt(price - Data.ahFee(price)));
      }
      panel = p;
   }

   private static void note(StringBuilder b, int slot, String name, List<String> lore, boolean hit) {
      b.append(slot).append(hit ? " AUCTION " : " - ").append(name).append('\n');
      for (String l : lore) {
         if (!l.contains("Seller:") && !l.contains("Buyer:") && !l.contains("Bidder:") && l.matches(".*(?:: |coins|Click).*")) {
            b.append("     ").append(l).append('\n');
         }
      }
   }

   /** Rohdaten zum Prüfen: config/skynet/auction-debug.txt (letztes Menü, ohne Spielernamen). */
   private static void dump(String s) {
      String k = s.replaceAll("Ends in: .*", "");
      if (k.equals(dumped)) {
         return;
      }
      dumped = k;
      try {
         java.nio.file.Path f = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve(s.startsWith("Manage") ? "auction-debug.txt" : "auction-create-debug.txt");
         java.nio.file.Files.createDirectories(f.getParent());
         java.nio.file.Files.writeString(f, s);
      } catch (Exception ignored) {
      }
   }
}