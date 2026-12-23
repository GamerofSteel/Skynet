package net.skynet.qol;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.SkyNetClient;
import net.skynet.common.ItemSession;

/** Minion-Menü: Wert im Lager (nur Lager-Plätze), Hopper-Coins, Ertrag pro Tag (gemessen über „Resources Generated“, sonst geschätzt). */
public final class MinionMenu {
   static final Pattern TITLE = Pattern.compile("^(.+ Minion) ([IVX]+)$");
   static final Pattern HELD = Pattern.compile("^Held Coins: ([\\d,.]+)");
   private static final net.skynet.common.Weak screen = new net.skynet.common.Weak();
   private static long at = 0L;
   private static String key = "";
   private static double lastValue = -1.0;
   private static SidePanel panel;

   private MinionMenu() {
   }

   static boolean is(AbstractContainerScreen<?> s) {
      return QolConfig.D.minionPanel && TITLE.matcher(Gui.title(s)).matches();
   }

   static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      if (!is(s) || !Gui.inSkyBlock()) {
         return;
      }
      long now = System.currentTimeMillis();
      if (!screen.is(s)) {
         screen.set(s);
         lastValue = -1.0;
         at = 0L;
         key = where(Gui.title(s));
      }
      if (now - at > 500L) {
         at = now;
         read(s, now);
      }
      if (panel != null) {
         panel.draw(s, g);
      }
   }

   /** Minion am Standort wiedererkennen (der Blick zeigt beim Öffnen noch auf ihn). */
   private static String where(String title) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.hitResult instanceof EntityHitResult h) {
         return (int)Math.floor(h.getEntity().getX()) + "," + (int)Math.floor(h.getEntity().getY()) + "," + (int)Math.floor(h.getEntity().getZ());
      }
      return title;
   }

   static final Pattern TBA = Pattern.compile("^Time Between Actions?: ([\\d.,]+)s");
   static final Pattern GEN = Pattern.compile("^Resources Generated: ([\\d,]+)");
   /** Fuel, Upgrades und Shipping: liegen nie im Lager, zählen nie zum Wert. */
   static final Pattern NOT_LOOT = Pattern.compile(
      "(?i).*(lava bucket|magma bucket|plasma bucket|hamster wheel|foul flesh|catalyst|solar panel|compactor|hopper|minion expander|flycatcher|"
         + "diamond spreading|potato spreading|corrupt soil|krampus helmet|sorter|berberis fuel injector|everburning flame|inferno minion fuel|tasty cheese|lesser soulflow engine|soulflow engine|mithril infusion|free will|postcard|minion skin).*");
   private static String dumped = "";

   /** Platz im Lager: Reihen 3–5, Spalten 4–8 (Hypixel-Menü, 54 Plätze). */
   static boolean storage(int slot) {
      int row = slot / 9;
      int col = slot % 9;
      return row >= 2 && row <= 4 && col >= 3 && col <= 7;
   }

   /** Kein Lager-Item: Glas (gesperrter Platz), Fuel, Upgrades. */
   static boolean loot(String name, ItemStack st) {
      return !st.is(net.minecraft.world.item.Items.GLASS_PANE) && !net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().endsWith("stained_glass_pane")
         && !NOT_LOOT.matcher(name).matches();
   }

   /** SkyBlock-ID, sonst über den Namen (Minion-Items tragen nicht immer eine ID). */
   static String idOf(ItemStack st, String name) {
      String id = SkyNetClient.skyblockId(st);
      return id != null && !id.isEmpty() ? id : net.skynet.common.ItemData.idOf(name, null);
   }

   private static void read(AbstractContainerScreen<?> s, long now) {
      double value = 0.0;
      double held = 0.0;
      double tba = 0.0;
      long gen = -1L;
      long units = 0L;
      Map<String, Object[]> items = new LinkedHashMap<>();
      StringBuilder dump = new StringBuilder(Gui.title(s)).append('\n');
      java.util.List<Slot> slots = s.getMenu().slots;
      int size = slots.size() - 36;
      for (int i = 0; i < size; i++) {
         ItemStack st = slots.get(i).getItem();
         if (st.isEmpty()) {
            continue;
         }
         String n = Gui.name(st);
         for (String l : Gui.lore(st)) {
            Matcher m = HELD.matcher(l);
            if (m.find()) {
               held += Double.parseDouble(m.group(1).replace(",", ""));
            }
            if ((m = TBA.matcher(l)).find() && tba == 0.0) {
               tba = Double.parseDouble(m.group(1).replace(",", ""));
            }
            if ((m = GEN.matcher(l)).find()) {
               gen = Long.parseLong(m.group(1).replace(",", ""));
            }
         }
         boolean count = size >= 54 && storage(i) && loot(n, st);
         String id = count ? idOf(st, n) : "";
         double v = count ? Data.value(id) * st.getCount() : 0.0;
         dump.append(i).append(' ').append(count ? "LOOT " : "-    ").append(n).append(" x").append(st.getCount()).append(' ').append(id).append(' ').append(count ? Math.round(v) : "").append('\n');
         if (!count) {
            continue;
         }
         if (v > 0.0) {
            value += v;
            units += net.skynet.money.Compact.units(n) * st.getCount();
         }
         Object[] o = items.computeIfAbsent(n, k -> new Object[]{st, 0, 0.0});
         o[1] = (Integer)o[1] + st.getCount();
         o[2] = (Double)o[2] + (v > 0.0 ? v : 0.0);
      }
      dump(dump.toString());
      double loot = value;
      value += held;
      if (lastValue > 0.0 && value < lastValue * 0.05) {
         QolConfig.D.minionEmptied.put(key, now);
         QolConfig.save();
      }
      lastValue = value;
      Matcher tm = TITLE.matcher(Gui.title(s));
      String type = tm.matches() ? tm.group(1) : Gui.title(s);
      // Wert je Grund-Item: aus dem Lager (so wie der Minion es gerade liefert), sonst Preis des Grund-Items
      double unit = units > 0L ? loot / units : Data.value(net.skynet.common.ItemData.idOf(type.replace(" Minion", ""), null));
      SidePanel p = new SidePanel(Gui.title(s), 0xFFFFC23D);
      for (Map.Entry<String, Object[]> e : items.entrySet()) {
         p.row((ItemStack)e.getValue()[0], e.getKey() + " §7x" + ItemSession.num((Integer)e.getValue()[1]), "§a" + ItemSession.coinsFmt((Double)e.getValue()[2]));
      }
      if (held > 0.0) {
         p.row("Hopper", "§6" + ItemSession.coinsFmt(held));
      }
      p.section("Result");
      p.row("Value", "§6" + ItemSession.coinsFmt(value));
      Long t = QolConfig.D.minionEmptied.get(key);
      if (t != null && now - t > 60_000L) {
         p.row("Since last collect", "§f" + Fmt.dur(now - t));
      }
      double[] rate = rate(type, tba, gen, now);
      LAST.put(type, rate);
      if (rate != null) {
         p.section(rate[1] > 0 ? "Per day §8(measured)" : "Per day §8(estimate)");
         p.row("Items", "§f" + ItemSession.num(Math.round(rate[0])));
         if (unit > 0.0) {
            p.row("Coins", "§6" + ItemSession.coinsFmt(rate[0] * unit));
         }
      }
      panel = p;
   }

   /** Letzte Rate je Minion-Art (für Tests). */
   public static double[] rateFor(String type) {
      return LAST.get(type);
   }

   private static final Map<String, double[]> LAST = new java.util.HashMap<>();

   /** Ressourcen pro Tag: gemessen über „Resources Generated“ (ab 10 min Abstand), sonst geschätzt aus der Aktionszeit. {Menge, 1 = gemessen} */
   static double[] rate(String type, double tba, long gen, long now) {
      if (gen >= 0L) {
         double[] base = QolConfig.D.minionGen.get(key);
         if (base == null || gen < base[0]) {
            QolConfig.D.minionGen.put(key, new double[]{gen, now});
            QolConfig.save();
         } else if (now - base[1] >= 600_000L && gen > base[0]) {
            double perDay = (gen - base[0]) * 86_400_000.0 / (now - base[1]);
            if (tba > 0.0) {
               QolConfig.D.minionYield.put(type, perDay / (86_400.0 / (2.0 * tba)));
            }
            return new double[]{perDay, 1.0};
         }
      }
      if (tba > 0.0) {
         // eine Ernte = zwei Aktionen (setzen/spawnen, abbauen/töten)
         return new double[]{86_400.0 / (2.0 * tba) * QolConfig.D.minionYield.getOrDefault(type, 1.0), 0.0};
      }
      return null;
   }

   /** Rohdaten zum Prüfen: config/skynet/minion-debug.txt (nur bei Änderung). */
   private static void dump(String s) {
      if (s.equals(dumped)) {
         return;
      }
      dumped = s;
      try {
         java.nio.file.Path f = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("minion-debug.txt");
         java.nio.file.Files.createDirectories(f.getParent());
         java.nio.file.Files.writeString(f, s);
      } catch (Exception ignored) {
      }
   }
}
