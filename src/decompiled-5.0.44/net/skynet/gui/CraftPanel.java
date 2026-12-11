package net.skynet.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.world.item.ItemStack;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.PriceStats;
import net.skynet.SkyNetClient;
import net.skynet.Store;

public final class CraftPanel {
   private static final int RESULT = 23;

   private CraftPanel() {
   }

   public static void register() {
      ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
         if (screen instanceof ContainerScreen cs) {
            String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
            if (title.contains("craft item")) {
               ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> draw(cs, g));
            }
         }
      });
   }

   private static void draw(ContainerScreen cs, GuiGraphicsExtractor g) {
      if (Store.S.tooltips) {
         if (cs.getMenu().slots.size() > 23) {
            ItemStack st = cs.getMenu().slots.get(23).getItem();
            String id = st.isEmpty() ? null : SkyNetClient.skyblockId(st);
            Font f = Minecraft.getInstance().font;
            int rows = cs.getMenu().getRowCount();
            int imgH = 114 + rows * 18;
            int x = (cs.width + 176) / 2 + 6;
            int y = (cs.height - imgH) / 2;
            int w = 168;
            if (x + w <= cs.width - 2) {
               long now = System.currentTimeMillis();
               List<String[]> rowsTxt = new ArrayList<>();
               int accent = -18905;
               String head;
               if (id == null) {
                  head = Fmt.tr("SkyNet · Craften", "SkyNet · Crafting");
                  rowsTxt.add(new String[]{Fmt.tr("§7Leg ein Rezept ins Raster", "§7Place a recipe in the grid"), ""});
               } else {
                  head = Theme.fit(f, st.getHoverName().getString(), w - 20);
                  PriceStats.Stats ps = PriceStats.get(id);
                  Double lb = Data.lbin.get(id);
                  Data.Bz bz = Data.bazaar.get(id);
                  if (lb != null && lb > 0.0) {
                     rowsTxt.add(new String[]{"§7AH Lowest BIN", "§e" + Fmt.coins(lb)});
                  }

                  if (bz != null && bz.sell() > 0.0) {
                     rowsTxt.add(new String[]{Fmt.tr("§7Bazaar Verkauf", "§7Bazaar sell"), "§f" + Fmt.coins(bz.sell())});
                  }

                  if (ps != null && ps.avg1d > 0.0) {
                     rowsTxt.add(new String[]{"§7AH Avg 1d", "§f" + Fmt.coins(ps.avg1d)});
                  }

                  if (ps != null && ps.avg7d > 0.0) {
                     rowsTxt.add(new String[]{"§7AH Avg 7d", "§f" + Fmt.coins(ps.avg7d)});
                  }

                  PriceStats.Cost c = ps == null ? null : PriceStats.craftCost(ps.recipe);
                  double val = PriceStats.marketValue(id);
                  if (c != null) {
                     rowsTxt.add(new String[]{"§l" + Fmt.tr("§7Craften kostet", "§7Craft cost now"), "§b" + Fmt.coins(c.total()) + (c.complete() ? "" : "§8*")});
                     if (val > 0.0) {
                        double p = val - c.total();
                        accent = p >= 0.0 ? -13315175 : -303249;
                        rowsTxt.add(
                           new String[]{
                              "§7Profit", (p >= 0.0 ? "§a+" : "§c") + Fmt.coins(p) + " §8(" + (p >= 0.0 ? "+" : "") + Math.round(p / c.total() * 100.0) + "%)"
                           }
                        );
                     }

                     rowsTxt.add(new String[]{"", ""});

                     for (Entry<String, Integer> e : ps.recipe.entrySet()) {
                        double u = PriceStats.unitPrice(e.getKey());
                        rowsTxt.add(
                           new String[]{
                              "§8" + e.getValue() + "× §7" + Data.pretty(e.getKey()), u > 0.0 ? "§7" + Fmt.coins(u * e.getValue().intValue()) : "§8?"
                           }
                        );
                     }

                     if (!c.complete()) {
                        rowsTxt.add(new String[]{Fmt.tr("§8* ohne Preis für manche Zutaten", "§8* some ingredients have no price"), ""});
                     }
                  } else if (ps != null && ps.recipe != null) {
                     rowsTxt.add(new String[]{Fmt.tr("§8Kein Rezept bekannt", "§8No recipe known"), ""});
                  } else {
                     rowsTxt.add(new String[]{Fmt.tr("§8lädt Rezept…", "§8loading recipe…"), ""});
                  }
               }

               int h = 24 + rowsTxt.size() * 11 + 4;
               Theme.rrect(g, x + 2, y + 3, w, h, 6, 1342177280);
               Theme.rrect(g, x, y, w, h, 6, -267117778, -267710694);
               Theme.ring(g, x, y, w, h, 6, -13945515);
               Theme.hgrad(g, x + 6, y + 1, w - 12, 1, accent, Theme.alpha(-10696449, 80));
               int sx = (int)(now / 9L % (w + 60)) - 30;
               if (sx > 6 && sx < w - 26) {
                  g.fill(x + sx, y + 1, x + sx + 20, y + 2, -1862270977);
               }

               g.text(f, "§6◆ §f" + head, x + 8, y + 8, -1446409, false);
               g.fill(x + 8, y + 19, x + w - 8, y + 20, -14735552);
               int ry = y + 24;

               for (String[] r : rowsTxt) {
                  String right = r[1];
                  int rw = f.width(right);
                  g.text(f, Theme.fit(f, r[0], w - 20 - rw), x + 8, ry, -1446409, false);
                  if (!right.isEmpty()) {
                     g.text(f, right, x + w - 8 - rw, ry, -1446409, false);
                  }

                  ry += 11;
               }
            }
         }
      }
   }
}
