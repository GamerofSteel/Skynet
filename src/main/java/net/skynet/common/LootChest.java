package net.skynet.common;

import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Dungeon-Kiste von vorn, aus der Textur ihres Materials (Holz … Bedrock). Der Deckel hängt hinten am Scharnier und klappt
 * wirklich auf. Felder in Panel-Einheiten (176 breit), ein Kisten-Pixel ist {@link #U} groß.
 */
public final class LootChest {
   public static final float X = 88.0F, MOUTH = 44.0F;
   private static final int U = 5, W = 14 * U, H = 10 * U, L = 5 * U, FLOOR = 98;
   private static final String[][] TEX = {
      {"wood", "oak_planks"}, {"gold", "gold_block"}, {"diamond", "diamond_block"}, {"emerald", "emerald_block"}, {"obsidian", "obsidian"}, {"bedrock", "bedrock"}
   };

   private LootChest() {
   }

   /** Deckel: 0 zu, 1 offen. in = ms seit der Landung oder -1 */
   public static float lid(long ct, long in) {
      if (in >= 0L) {
         float k = Math.max(0.0F, Math.min(1.0F, (in - 330L) / 230.0F));
         return 1.0F - k * k;
      }
      float k = Math.max(0.0F, Math.min(1.0F, (ct - 200L) / 420.0F)) - 1.0F;
      return 1.0F + 2.2F * k * k * k + 1.2F * k * k;
   }

   private static Identifier tex(String chest) {
      String c = chest == null ? "" : chest.toLowerCase(Locale.ROOT);
      for (String[] t : TEX) {
         if (c.contains(t[0])) {
            return Identifier.withDefaultNamespace("textures/block/" + t[1] + ".png");
         }
      }
      return Identifier.withDefaultNamespace("textures/block/oak_planks.png");
   }

   private static void face(GuiGraphicsExtractor g, String chest, int x, int y, int w, int h, int rows, int tint) {
      if (h > 0) {
         net.skynet.compat.Mc.tex(g, tex(chest), x, y, 1.0F, 1.0F, w, h, 14, rows, 16, 16, tint);
      }
   }

   /** Rahmen und Nägel wie bei der Vanilla-Kiste */
   private static void edge(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
      int e = Math.min(U, Math.max(1, h / 2));
      g.fill(x, y, x + w, y + e, c);
      g.fill(x, y + h - e, x + w, y + h, c);
      g.fill(x, y, x + U, y + h, c);
      g.fill(x + w - U, y, x + w, y + h, c);
      g.fill(x, y, x + w, y + 1, 0x50FFFFFF);
   }

   /** Alles hinter dem Item: Innenraum und Unterseite des offenen Deckels */
   public static void back(GuiGraphicsExtractor g, String chest, float px, float py, float ps, float lid, int glow) {
      begin(g, px, py, ps);
      int x = (int)X - W / 2, top = FLOOR - H;
      g.fill(x - 6, FLOOR - 2, x + W + 6, FLOOR + 2, 0x60000000);
      int up = up(lid);
      if (up > 0) {
         face(g, chest, x, top - up, W, up, 14, 0xFF565050);
         g.fill(x, top - up, x + W, top, 0x70000000);
         g.fill(x + U, top - up + U, x + W - U, top, 0x50000000);
         int a = (int)(170.0F * lid);
         g.fillGradient(x + U, top - up + U, x + W - U, top, glow & 0xFFFFFF, a << 24 | glow & 0xFFFFFF);
      }
      g.pose().popMatrix();
   }

   /** Vorderseite, Deckel und Schloss: verdecken das Item, sobald es in der Kiste liegt */
   public static void front(GuiGraphicsExtractor g, String chest, float px, float py, float ps, float lid, int glow) {
      begin(g, px, py, ps);
      int x = (int)X - W / 2, top = FLOOR - H, up = up(lid);
      face(g, chest, x, top, W, H, 10, 0xFFE8E8E8);
      edge(g, x, top, W, H, 0x66000000);
      g.fillGradient(x, top + H / 2, x + W, FLOOR, 0x00000000, 0x66000000);
      double an = lid * Math.toRadians(68.0);
      int lh = Math.max(4, (int)Math.round(L * Math.cos(an)));
      face(g, chest, x, top - up - lh, W, lh, 5, 0xFFFFFFFF);
      edge(g, x, top - up - lh, W, lh, 0x55000000);
      g.fill(x, top - 1, x + W, top + 1, 0xFF18141C);
      // Schloss hängt am Deckel
      int ly = top - up - U, lk = (int)X - U;
      g.fill(lk - 1, ly - 1, lk + 2 * U + 1, ly + 4 * U + 1, 0xFF18141C);
      g.fill(lk, ly, lk + 2 * U, ly + 4 * U, 0xFFB8BCC4);
      g.fill(lk, ly, lk + 2 * U, ly + 2, 0xFFF4F6FA);
      g.fill(lk + 2 * U - 2, ly, lk + 2 * U, ly + 4 * U, 0xFF7C8088);
      g.fill(lk + U - 2, ly + 2 * U, lk + U + 2, ly + 2 * U + 5, 0xFF2A2630);
      if (lid > 0.02F) {
         g.fillGradient(x + 2, top, x + W - 2, top + 8, (int)(120.0F * Math.min(1.0F, lid)) << 24 | glow & 0xFFFFFF, glow & 0xFFFFFF);
      }
      g.pose().popMatrix();
   }

   private static int up(float lid) {
      return (int)Math.round(14 * U * 0.62 * Math.sin(Math.max(0.0F, lid) * Math.toRadians(68.0)));
   }

   private static void begin(GuiGraphicsExtractor g, float px, float py, float ps) {
      g.pose().pushMatrix();
      g.pose().translate(px, py);
      g.pose().scale(ps, ps);
   }

   public static String label(String chest, double cost) {
      String n = chest == null || chest.isBlank() ? Theme.tr("Kiste", "chest") : chest.trim();
      String s = Theme.tr("§7Liegt in der §f", "§7Waiting in the §f") + n;
      return cost > 0.0 ? s + Theme.tr(" §7· Öffnen kostet §6", " §7· opening costs §6") + Prices.coins(cost) : s;
   }
}
