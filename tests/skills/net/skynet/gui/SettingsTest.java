package net.skynet.gui;

import net.skynet.mining.SkillsTest;

public class SettingsTest {
   public static void run() throws Exception {
      SkillsTest.check("label", SkyNetSettings.label("markOwnBoss"), "Mark own boss");
      SkillsTest.check("label hud", SkyNetSettings.label("hudCorner"), "HUD corner");
      String[][] data = {
         {"general", "net.skynet.Store$State"}, {"slayer", "net.skynet.slayer.Config$Data"}, {"dungeons", "net.skynet.dungeons.Config$Data"},
         {"hollows", "net.skynet.hollows.Config$Data"}, {"mining", "net.skynet.mining.MiningConfig$Data"}, {"farming", "net.skynet.farming.FarmingConfig$Data"},
         {"fishing", "net.skynet.fishing.FishingConfig$Data"}, {"experiments", "net.skynet.experiments.ExpConfig$Data"},
         {"diana", "net.skynet.diana.Config$Data"}, {"money", "net.skynet.money.MoneyConfig$Data"}, {"music", "net.skynet.music.Config$Data"}
      };
      for (String[] d : data) {
         SkyNetSettings.Cat c = null;
         for (SkyNetSettings.Cat x : SkyNetSettings.CATS) {
            if (x.key().equals(d[0])) {
               c = x;
            }
         }
         SkillsTest.check("cat " + d[0], c != null, true);
         Class<?> k = Class.forName(d[1], false, SettingsTest.class.getClassLoader());
         var l = SkyNetSettings.scan(c, k);
         StringBuilder b = new StringBuilder();
         for (var o : l) {
            if (o.f.getType() != boolean.class) {
               b.append(o.f.getName()).append(' ');
            }
         }
         System.out.println("     " + d[0] + ": " + l.size() + " options; numbers: " + b.toString().trim());
         SkillsTest.check(d[0] + " has options", l.size() > 0, true);
      }
   }
}
