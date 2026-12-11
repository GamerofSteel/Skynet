package net.skynet.farming;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.skynet.mining.SkillsTest;

public class FarmingTest {
   public static void run() throws Exception {
      int[] c1 = Farming.plotCenter(1);
      SkillsTest.check("plot 1 center", c1[0] + "," + c1[1], "0,-96");
      int[] c24 = Farming.plotCenter(24);
      SkillsTest.check("plot 24 center", c24[0] + "," + c24[1], "192,192");
      SkillsTest.check("plotAt 1", Farming.plotAt(10, -100), 1);
      SkillsTest.check("plotAt 3", Farming.plotAt(100, 0), 3);
      SkillsTest.check("plotAt barn", Farming.plotAt(0, 0), 0);
      SkillsTest.check("pest ൠ", Farming.isPest(List.of("ൠ Fly 1❤")), true);
      SkillsTest.check("pest plain", Farming.isPest(List.of("Rat")), true);
      SkillsTest.check("pest lv", Farming.isPest(List.of("[Lv1] Mosquito 50❤")), true);
      SkillsTest.check("not pest player", Farming.isPest(List.of("Fly_Guy")), false);
      SkillsTest.check("not pest npc", Farming.isPest(List.of("Steve")), false);
      SkillsTest.check("crop enchanted carrot", Farming.counts("Enchanted Carrot"), true);
      SkillsTest.check("crop dicer", Farming.counts("Melon Dicer 3.0"), false);
      SkillsTest.check("crop hoe", Farming.counts("Euclid's Wheat Hoe"), false);
      java.lang.reflect.Field f = Farming.class.getDeclaredField("PEST_SPAWN");
      f.setAccessible(true);
      Pattern p = (Pattern)f.get(null);
      Matcher m = p.matcher("GROSS! A Pest has appeared in Plot - 4!");
      SkillsTest.check("spawn 1", m.find() ? m.group(1) + "/" + m.group(2) : "none", "null/4");
      m = p.matcher("EWW! 2 Pests have spawned in Plot - 12!");
      SkillsTest.check("spawn 2", m.find() ? m.group(1) + "/" + m.group(2) : "none", "2/12");
   }
}
