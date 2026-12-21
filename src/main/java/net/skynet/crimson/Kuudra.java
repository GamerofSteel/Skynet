package net.skynet.crimson;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.skynet.Alerts;
import net.skynet.Data;
import net.skynet.SkyNetClient;
import net.skynet.common.Fx;
import net.skynet.common.HudCard;
import net.skynet.common.ItemSession;
import net.skynet.common.Theme;
import net.skynet.qol.Gui;
import net.skynet.qol.SidePanel;

/** Kuudra: Phasen aus den Elle-Zeilen, Bestzeiten je Stufe, Baufortschritt und Gewinn der Truhe nach Schlüssel. */
public final class Kuudra {
   static final String[] PHASES = {"Supplies", "Build", "Fuel & Stun", "Lair"};
   static final String[] TIERS = {"Basic", "Hot", "Burning", "Fiery", "Infernal"};
   private static final int[] KEY_COINS = {200_000, 400_000, 750_000, 1_500_000, 3_000_000};
   private static final int[] KEY_SAND = {2, 4, 16, 40, 80};
   static final Pattern AREA = Pattern.compile("Kuudra's Hollow \\(T(\\d)\\)");
   static final Pattern SUPPLY = Pattern.compile("recovered one of Elle's supplies! \\((\\d)/6\\)");
   static final Pattern BUILD = Pattern.compile("Building Progress (\\d+)%(?: \\((\\d+) Players? Helping\\))?");
   static final Pattern ESSENCE = Pattern.compile("^(\\w+) Essence(?: x([\\d,]+))?$");

   static int tier = 0;
   /** -1 = kein Run */
   static int phase = -1;
   static long phaseAt = 0L;
   static final long[] SPLIT = new long[4];
   static final long[] OLD = new long[4];
   static int supplies = 0;
   static int build = -1;
   static int helpers = 0;
   static long doneAt = 0L;
   static boolean failed = false;

   private Kuudra() {
   }

   static String phaseName() {
      return phase < 0 ? "-" : PHASES[phase];
   }

   static void reset() {
      phase = -1;
      doneAt = 0L;
      build = -1;
      supplies = 0;
      failed = false;
      java.util.Arrays.fill(SPLIT, 0L);
   }

   private static void go(int p, long now) {
      if (phase == p) {
         return;
      }
      if (phase >= 0 && p > phase) {
         SPLIT[phase] = now - phaseAt;
      }
      phase = p;
      phaseAt = now;
   }

   static void onChat(String l, long now) {
      if (l.startsWith("[NPC] Elle: ")) {
         String t = l.substring(12);
         if (t.startsWith("Okay adventurers, I will go and fish up Kuudra")) {
            reset();
         } else if (t.startsWith("ARGH! All of the supplies fell into the lava")) {
            reset();
            for (int i = 0; i < 4; i++) {
               OLD[i] = CrimsonConfig.D.best.getOrDefault(key(i), 0L);
            }
            go(0, now);
         } else if (t.startsWith("OMG! Great work collecting my supplies")) {
            go(1, now);
         } else if (t.startsWith("Phew! The Ballista is finally ready")) {
            if (phase == 0) {
               go(1, now); // Zwischenzeile verpasst
            }
            go(2, now);
         } else if (t.startsWith("POW! SURELY THAT'S IT") || t.startsWith("What just happened!? Is this Kuudra's real lair")) {
            go(3, now);
         }
         return;
      }
      Matcher m = SUPPLY.matcher(l);
      if (m.find() && !net.skynet.common.Chat.isPlayer(l)) {
         supplies = Integer.parseInt(m.group(1));
         return;
      }
      if (phase >= 0 && doneAt == 0L && (l.equals("KUUDRA DOWN!") || l.equals("DEFEAT"))) {
         finish(l.equals("DEFEAT"), now);
      }
   }

   static String key(int p) {
      return "T" + tier + "/" + (p < 0 ? "Total" : PHASES[p]);
   }

   private static void finish(boolean lost, long now) {
      SPLIT[phase] = now - phaseAt;
      doneAt = now;
      failed = lost;
      if (lost) {
         return;
      }
      long total = 0L;
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < 4; i++) {
         if (SPLIT[i] <= 0L) {
            continue;
         }
         total += SPLIT[i];
         boolean pb = best(key(i), SPLIT[i]);
         sb.append(sb.isEmpty() ? "" : " §8· ").append("§7").append(PHASES[i]).append(pb ? " §d§l" : " §f").append(time(SPLIT[i]));
      }
      boolean pb = best(key(-1), total);
      CrimsonConfig.save();
      if (CrimsonConfig.D.kuudraSummary) {
         Fx.msg("§6[SkyNet Kuudra]", "§fT" + tier + " §7in §6§l" + time(total) + (pb ? " §d§lNEW BEST!" : ""));
         Fx.msg("§6[SkyNet Kuudra]", sb.toString());
      }
   }

   private static boolean best(String k, long ms) {
      Long b = CrimsonConfig.D.best.get(k);
      if (tier > 0 && (b == null || ms < b)) {
         CrimsonConfig.D.best.put(k, ms);
         return true;
      }
      return false;
   }

   static String time(long ms) {
      return ms >= 60_000L ? String.format(Locale.ROOT, "%d:%04.1f", ms / 60_000L, ms % 60_000L / 1000.0) : String.format(Locale.ROOT, "%.1fs", ms / 1000.0);
   }

   static void tick(Minecraft mc, String area) {
      Matcher m = AREA.matcher(area);
      if (m.find()) {
         tier = Integer.parseInt(m.group(1));
      } else {
         return;
      }
      if (phase == 1) {
         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ArmorStand && e.getCustomName() != null) {
               Matcher b = BUILD.matcher(Theme.strip(e.getCustomName().getString()));
               if (b.find()) {
                  build = Integer.parseInt(b.group(1));
                  helpers = b.group(2) == null ? 0 : Integer.parseInt(b.group(2));
                  break;
               }
            }
         }
      }
   }

   static void card(HudCard c, long now) {
      long total = 0L;
      for (int i = 0; i < PHASES.length; i++) {
         if (i == 3 && tier > 0 && tier < 5 && SPLIT[3] == 0L && phase != 3) {
            continue;
         }
         boolean cur = i == phase && doneAt == 0L;
         long t = cur ? now - phaseAt : SPLIT[i];
         total += t;
         long b = OLD[i];
         String right = t <= 0L ? b > 0L ? "best " + time(b) : "-" : time(t);
         int col = t <= 0L ? 0xFF8D99AE : b > 0L && t > b ? 0xFFFFC23D : 0xFF4CF07A;
         String diff = !cur && t > 0L && b > 0L ? String.format(Locale.ROOT, "%+.1fs", (t - b) / 1000.0) : "";
         c.row(null, (cur ? "▶ " : "") + PHASES[i], cur ? 0xFFFFFFFF : 0xFFB4BECF, diff, right, col);
      }
      c.row(HudCard.Glyph.CLOCK, failed ? "Failed" : doneAt > 0L ? "Finished" : "Total", HudCard.GOLD, "", time(total), HudCard.GOLD);
      if (phase == 0) {
         c.progress("Supplies", supplies + "/6", supplies / 6.0, 0xFFFFC23D);
      } else if (phase == 1 && build >= 0) {
         c.progress("Ballista" + (helpers > 0 ? " · " + helpers + " helping" : ""), build + "%", build / 100.0, 0xFF6FD8FF);
      }
   }

   // ---- Truhe ----

   static double keyCost(int t) {
      if (t < 1 || t > 5) {
         return Double.NaN;
      }
      double sand = Alerts.currentPrice("ENCHANTED_RED_SAND");
      double myc = Alerts.currentPrice("ENCHANTED_MYCELIUM");
      double star = Alerts.currentPrice("CORRUPTED_NETHER_STAR");
      double s = Math.min(sand > 0.0 ? sand : 1e18, myc > 0.0 ? myc : 1e18);
      return KEY_COINS[t - 1] + (s < 1e17 ? s * KEY_SAND[t - 1] : 0.0) + (star > 0.0 ? star * 2.0 : 0.0);
   }

   /** Schlüssel-Stufe aus der Lore von „Open Reward Chest“, 0 = keiner. */
   static int keyTier(List<String> lore) {
      for (String l : lore) {
         if (l.contains("Kuudra Key")) {
            for (int i = 4; i > 0; i--) {
               if (l.contains(TIERS[i])) {
                  return i + 1;
               }
            }
            return 1;
         }
      }
      return 0;
   }

   static void menu(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      String t = Gui.title(s);
      if (!CrimsonConfig.D.kuudraChest || !t.equals("Paid Chest") && !t.equals("Free Chest")) {
         return;
      }
      int key = 0;
      boolean chest = false;
      double sum = 0.0;
      List<Object[]> items = new ArrayList<>();
      for (Slot sl : s.getMenu().slots) {
         if (sl.container instanceof Inventory || sl.getItem().isEmpty()) {
            continue;
         }
         String n = Gui.name(sl.getItem());
         if (n.equals("Open Reward Chest")) {
            key = keyTier(Gui.lore(sl.getItem()));
            chest = true;
            continue;
         }
         int count = sl.getItem().getCount();
         String id = SkyNetClient.skyblockId(sl.getItem());
         Matcher m = ESSENCE.matcher(n);
         if (m.matches()) {
            id = "ESSENCE_" + m.group(1).toUpperCase(Locale.ROOT);
            count = m.group(2) == null ? count : Integer.parseInt(m.group(2).replace(",", ""));
         }
         if (id == null || id.isEmpty()) {
            continue;
         }
         double v = Data.value(id) * count;
         if (v > 0.0) {
            sum += v;
         }
         items.add(new Object[]{sl.getItem(), !m.matches() && count > 1 ? n + " §7x" + count : n, v});
      }
      if (!chest || items.isEmpty()) {
         return;
      }
      SidePanel p = new SidePanel(t.equals("Paid Chest") ? "Kuudra paid chest" : "Kuudra free chest", 0xFFFF7A3C);
      for (Object[] o : items) {
         double v = (double)o[2];
         p.row((net.minecraft.world.item.ItemStack)o[0], (String)o[1], v > 0.0 ? "§a" + ItemSession.coinsFmt(v) : "§8no price");
      }
      p.section("Result");
      p.row("Loot", "§f" + ItemSession.coinsFmt(sum));
      double cost = key > 0 ? keyCost(key) : 0.0;
      if (key > 0) {
         p.row(TIERS[key - 1] + " key", "§c-" + ItemSession.coinsFmt(cost));
      }
      double net = sum - cost;
      p.row("§lProfit", (net >= 0.0 ? "§a§l+" : "§c§l") + ItemSession.coinsFmt(net));
      p.draw(s, g);
   }
}
