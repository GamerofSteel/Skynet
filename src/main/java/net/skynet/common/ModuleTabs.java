package net.skynet.common;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.skynet.Modules;

/**
 * Modul-Leiste: von jedem SkyNet-Menü (Slayer, Dungeons, Hollows, Diana, Mining, Farming, Fishing, Money)
 * direkt ins nächste wechseln. In den Skill-Menüs als Tabs, in den übrigen Menüs als schmale Leiste oben.
 */
public final class ModuleTabs {
   public static final String[][] MODS = {
      {"slayer", "Slayer", "-1750963"},
      {"dungeons", "Dungeons", "-5636096"},
      {"hollows", "Hollows", "-5796870"},
      {"diana", "Diana", "-12724596"},
      {"mining", "Mining", "-11141121"},
      {"farming", "Farming", "-11141291"},
      {"fishing", "Fishing", "-16733526"},
      {"foraging", "Foraging", "-2715062"},
      {"hunting", "Hunting", "-10707457"},
      {"money", "Money", "-18905"},
      {"bazaar", "Bazaar", "-24765"},
      {"accessories", "Accessories", "-34106"},
      {"experiments", "Experiments", "-3703297"},
      {"music", "Music", "-14829228"},
      {"stats", "Stats", "-11930"}
   };

   private ModuleTabs() {
   }

   /** Sichtbare Module (abgeschaltete Module fehlen). */
   public static List<String[]> visible() {
      List<String[]> l = new ArrayList<>();
      for (String[] m : MODS) {
         if (m[0].equals("stats") || Modules.on(m[0])) {
            l.add(m);
         }
      }
      return l;
   }

   /** Breite der Leiste, wenn die Tabs noch gut lesbar sein sollen. */
   static int width(net.minecraft.client.gui.Font font) {
      int w = 0;
      for (String[] m : visible()) {
         w += font.width(m[1]) + 10;
      }
      return w;
   }

   /** Schmale Modul-Leiste für Menüs ohne Chrome-Kopf (z. B. Music): gleiche Tabs, kleinere Höhe. */
   public static void strip(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int x, int y, String id, int mx, int my, Chrome.Hits hits) {
      strip(g, font, x, y, 100000, id, mx, my, hits);
   }

   /** Wie oben, aber höchstens bis maxX: Reicht der Platz nicht, werden die Tabs schmaler statt rechts abgeschnitten. */
   public static void strip(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, int x, int y, int maxX, String id, int mx, int my, Chrome.Hits hits) {
      List<String[]> mods = visible();
      int text = 0;
      for (String[] m : mods) {
         text += font.width(m[1]);
      }
      int n = Math.max(1, mods.size());
      int gap = text + n * 12 + (n - 1) * 3 <= maxX - x ? 3 : 2;
      int pad = Math.max(4, Math.min(12, (maxX - x - text - (n - 1) * gap) / n));
      int tx = x;
      for (String[] m : mods) {
         String t = m[0];
         int mc = Integer.parseInt(m[2]);
         boolean sel = t.equals(id);
         int tw = font.width(m[1]) + pad;
         boolean hov = mx >= tx && mx < tx + tw && my >= y && my < y + 16;
         net.skynet.gui.Theme.box(g, tx, y, tw, 16, sel ? net.skynet.gui.Theme.alpha(mc, 210) : (hov ? net.skynet.gui.Theme.alpha(mc, 70) : -15393746), sel || hov ? mc : -13945515);
         g.text(font, m[1], tx + pad / 2, y + 4, sel ? -16316145 : (hov ? -1446409 : net.skynet.gui.Theme.mix(mc, -7892824, 0.5F)), false);
         if (!sel) {
            hits.add(tx, y, tw, 16, () -> go(t));
         }
         tx += tw + gap;
      }
   }

   public static void go(String id) {
      Minecraft mc = Minecraft.getInstance();
      // Direkt Screen → Screen wechseln: kein setScreen(null) dazwischen, sonst fängt das Spiel die Maus
      // und setzt den Cursor in die Mitte.
      Screen next = switch (id) {
         case "mining", "farming", "fishing", "foraging" -> SkillScreen.open(id, null);
         case "slayer" -> new net.skynet.slayer.SlayerScreen();
         case "dungeons" -> new net.skynet.dungeons.DungeonsScreen();
         case "hollows" -> new net.skynet.hollows.HollowsScreen();
         case "diana" -> new net.skynet.diana.DianaScreen();
         case "money" -> new net.skynet.money.MoneyScreen();
         case "bazaar" -> new net.skynet.bazaar.BazaarScreen();
         case "experiments" -> new net.skynet.experiments.ExperimentsScreen();
         case "accessories" -> new net.skynet.accessory.AccScreen();
         case "hunting" -> new net.skynet.hunting.ShardScreen();
         case "music" -> new net.skynet.music.MusicScreen();
         case "stats" -> new StatsScreen();
         default -> null;
      };
      if (next != null) {
         mc.gui.setScreen(next);
      }
      Fx.sound("ui.button.click", 1.2F, 0.3F);
   }

   static String idOf(Screen s) {
      String n = s.getClass().getName();
      if (n.equals("net.skynet.slayer.SlayerScreen")) {
         return "slayer";
      } else if (n.equals("net.skynet.dungeons.DungeonsScreen")) {
         return "dungeons";
      } else if (n.equals("net.skynet.hollows.HollowsScreen")) {
         return "hollows";
      } else if (n.equals("net.skynet.diana.DianaScreen")) {
         return "diana";
      } else if (n.equals("net.skynet.money.MoneyScreen")) {
         return "money";
      } else if (n.equals("net.skynet.music.MusicScreen")) {
         return "music";
      } else if (n.equals("net.skynet.bazaar.BazaarScreen")) {
         return "bazaar";
      } else if (n.equals("net.skynet.experiments.ExperimentsScreen")) {
         return "experiments";
      } else if (n.equals("net.skynet.accessory.AccScreen")) {
         return "accessories";
      } else if (n.equals("net.skynet.hunting.ShardScreen")) {
         return "hunting";
      } else if (n.equals("net.skynet.common.StatsScreen")) {
         return "stats";
      }
      return null;
   }

   /** Früher: Leiste in alte Menüs eingehängt. Jetzt haben alle Menüs die Tabs im Kopf ({@link Chrome#header}). */
   public static void register() {
   }
}
