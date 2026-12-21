package net.skynet.dungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.common.Prices;

public final class ChestProfit {
   private static final Pattern COINS = Pattern.compile("([\\d,]+) Coins");
   private static final Pattern ESSENCE = Pattern.compile("(\\w+) Essence(?: x([\\d,]+))?");
   private static final Pattern AMOUNT = Pattern.compile("\\sx([\\d,]+)$");
   private static final String[] CHESTS = new String[]{"Wood Chest", "Gold Chest", "Diamond Chest", "Emerald Chest", "Obsidian Chest", "Bedrock Chest"};
   private static final List<String> SKIP = List.of("Open Reward Chest", "Go Back", "Close", "Reroll Chest", "Previous Page", "Next Page", "Kismet Feather");

   private ChestProfit() {
   }

   public static boolean isRewardChest(String title) {
      String t = title.toLowerCase(Locale.ROOT);

      for (String c : CHESTS) {
         if (t.contains(c.toLowerCase(Locale.ROOT))) {
            return true;
         }
      }

      return false;
   }

   public static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Font f) {
      String title = Gui.title(s).trim();
      if (Config.D.chestProfit && !title.equals("Paid Chest") && !title.equals("Free Chest")) { // Kuudra-Truhen: crimson/Kuudra
         boolean titleOk = isRewardChest(Gui.title(s));
         List<ChestProfit.Line> lines = new ArrayList<>();
         double cost = 0.0;
         double total = 0.0;
         boolean hasOpen = false;
         boolean unknown = false;
         List<Slot> slots = Gui.chestSlots(s);

         for (Slot slot : slots) {
            if (!slot.getItem().isEmpty() && Gui.name(slot.getItem()).equals("Open Reward Chest")) {
               hasOpen = true;
               break;
            }
         }

         if (titleOk || hasOpen) {
            for (Slot slot : slots) {
               ItemStack st = slot.getItem();
               if (!st.isEmpty()) {
                  String name = Gui.name(st);
                  if (name.equals("Enchanted Book")) {
                     // Verzauberung steht in der ersten Lore-Zeile (z. B. "Ultimate Wise I")
                     for (String bl : Gui.lore(st)) {
                        if (!bl.isBlank()) {
                           name = bl.trim();
                           break;
                        }
                     }
                  }
                  if (name.equals("Open Reward Chest")) {
                     for (String l : Gui.lore(st)) {
                        Matcher m = COINS.matcher(l);
                        if (m.find()) {
                           cost += Double.parseDouble(m.group(1).replace(",", ""));
                        }

                        if (l.contains("Dungeon Chest Key")) {
                           double k = Prices.value("DUNGEON_CHEST_KEY");
                           if (!Double.isNaN(k)) {
                              cost += k;
                           }
                        }
                     }
                  } else {
                     String mcId = Gui.itemId(st);
                     if (!mcId.contains("glass_pane") && !mcId.equals("barrier") && (!mcId.equals("arrow") || !name.contains("Go Back"))) {
                        boolean skip = false;

                        for (String k : SKIP) {
                           if (name.startsWith(k)) {
                              skip = true;
                              break;
                           }
                        }

                        if (!skip) {
                           Matcher em = ESSENCE.matcher(name);
                           String id = Gui.skyblockId(st);
                           double v;
                           if (!em.find() || id != null && !id.startsWith("ESSENCE")) {
                              if (id == null) {
                                 continue;
                              }

                              int n = st.getCount();
                              Matcher am = AMOUNT.matcher(name);
                              if (am.find()) {
                                 n = Math.max(n, Integer.parseInt(am.group(1).replace(",", "")));
                              }

                              double per = Prices.value(id);
                              v = Double.isNaN(per) ? Double.NaN : per * n;
                           } else {
                              int n = em.group(2) != null ? Integer.parseInt(em.group(2).replace(",", "")) : st.getCount();
                              double per = Prices.value("ESSENCE_" + em.group(1).toUpperCase(Locale.ROOT));
                              v = Double.isNaN(per) ? Double.NaN : per * n;
                           }

                           boolean known = !Double.isNaN(v);
                           if (known) {
                              total += v;
                           } else {
                              unknown = true;
                           }

                           lines.add(new ChestProfit.Line(name, known ? v : 0.0, known, slot));
                        }
                     }
                  }
               }
            }

            if (hasOpen || !lines.isEmpty()) {
               lines.sort((a, b) -> Double.compare(b.value(), a.value()));
               double profit = total - cost;
               int col = profit >= 0.0 ? -13315175 : -303249;

               for (int i = 0; i < lines.size(); i++) {
                  ChestProfit.Line l = lines.get(i);
                  if (l.known() && (!(l.value() < 1000000.0) || i <= 0)) {
                     Gui.frame(g, s, l.slot(), Theme.alpha(-18905, 224));
                  }
               }

               int L = Gui.left(s);
               int T = Gui.top(s);
               int W = Gui.width(s);
               int sw = s.width;
               int sh = s.height;
               int pw = 160;
               int rowH = 10;
               int maxRows = Math.max(3, (sh - 90) / rowH);
               int rows = Math.min(lines.size(), maxRows);
               int ph = 44 + rows * rowH + 30 + (lines.size() > rows ? rowH : 0);
               int px = L + W + 6;
               if (px + pw > sw - 2) {
                  px = L - pw - 6;
               }

               if (px < 2) {
                  px = Math.max(2, sw - pw - 2);
               }

               int py = Math.max(2, Math.min(T, sh - ph - 2));
               Theme.box(g, px, py, pw, ph, -267710954, Theme.alpha(col, 204));
               g.fillGradient(px + 2, py + 2, px + pw - 2, py + 40, Theme.alpha(col, 48), Theme.alpha(col, 0));
               g.fill(px + 3, py + 1, px + pw - 3, py + 2, col);
               g.text(f, Theme.tr("KISTEN-PROFIT", "CHEST PROFIT"), px + 7, py + 6, -7892824, false);
               String big = (profit >= 0.0 ? "+" : "") + Prices.coins(profit);
               float scale = Math.min(2.0F, (pw - 14.0F) / Math.max(1, f.width(big)));
               Theme.big(g, f, big, px + 7, py + 18, scale, col);
               if (unknown) {
                  g.text(
                     f,
                     Theme.tr("§8teils ohne Preis", "§8some unpriced"),
                     px + pw - 7 - f.width(Theme.tr("teils ohne Preis", "some unpriced")),
                     py + 6,
                     -10656384,
                     false
                  );
               }

               int ly = py + 42;
               g.fill(px + 6, ly - 3, px + pw - 6, ly - 2, -13945515);

               for (int i = 0; i < rows; i++) {
                  ChestProfit.Line l = lines.get(i);
                  String v = l.known() ? Prices.coins(l.value()) : "?";
                  int vc = !l.known() ? -10656384 : (l.value() >= 1000000.0 ? -18905 : -10390);
                  g.text(f, Theme.fit(f, l.name(), pw - 18 - f.width(v)), px + 7, ly, -1446409, false);
                  g.text(f, v, px + pw - 7 - f.width(v), ly, vc, false);
                  ly += rowH;
               }

               if (lines.size() > rows) {
                  g.text(f, "§8+" + (lines.size() - rows) + Theme.tr(" weitere", " more"), px + 7, ly, -1446409, false);
                  ly += rowH;
               }

               g.fill(px + 6, ly + 1, px + pw - 6, ly + 2, -13945515);
               String w = Prices.coins(total);
               String c = cost > 0.0 ? "-" + Prices.coins(cost) : Theme.tr("gratis", "free");
               g.text(f, Theme.tr("Wert", "Value"), px + 7, ly + 5, -7892824, false);
               g.text(f, w, px + pw - 7 - f.width(w), ly + 5, -10390, false);
               g.text(f, Theme.tr("Kosten", "Cost"), px + 7, ly + 15, -7892824, false);
               g.text(f, c, px + pw - 7 - f.width(c), ly + 15, cost > 0.0 ? -303249 : -13315175, false);
               if (!Prices.ready()) {
                  g.text(f, Theme.tr("§8Preise laden…", "§8Loading prices…"), px + 7, py + ph + 3, -10656384, true);
               }
            }
         }
      }
   }

   private record Line(String name, double value, boolean known, Slot slot) {
   }
}
