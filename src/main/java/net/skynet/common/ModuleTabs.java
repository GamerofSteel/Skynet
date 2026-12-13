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
      {"money", "Money", "-18905"},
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

   public static void go(String id) {
      Minecraft mc = Minecraft.getInstance();
      // Direkt Screen → Screen wechseln: kein setScreen(null) dazwischen, sonst fängt das Spiel die Maus
      // und setzt den Cursor in die Mitte.
      Screen next = switch (id) {
         case "mining", "farming", "fishing" -> SkillScreen.open(id, null);
         case "slayer" -> new net.skynet.slayer.SlayerScreen();
         case "dungeons" -> new net.skynet.dungeons.DungeonsScreen();
         case "hollows" -> new net.skynet.hollows.HollowsScreen();
         case "diana" -> new net.skynet.diana.DianaScreen();
         case "money" -> new net.skynet.money.MoneyScreen();
         case "experiments" -> net.skynet.gui.SkyNetSettings.create("experiments");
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
      } else if (n.equals("net.skynet.common.StatsScreen")) {
         return "stats";
      }
      return null;
   }

   /** Früher: Leiste in alte Menüs eingehängt. Jetzt haben alle Menüs die Tabs im Kopf ({@link Chrome#header}). */
   public static void register() {
   }
}
