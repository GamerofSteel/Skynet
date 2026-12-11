package net.skynet.experiments;

import net.skynet.mining.SkillsTest;

public class ExpTest {
   public static void run() {
      SkillsTest.check("chrono", Experiments.kindOf("Chronomatron (High)").name(), "CHRONO");
      SkillsTest.check("ultra", Experiments.kindOf("Ultrasequencer (Supreme)").name(), "ULTRA");
      SkillsTest.check("pairs", Experiments.kindOf("Superpairs (Metaphysical)").name(), "PAIRS");
      SkillsTest.check("none", Experiments.kindOf("Experimentation Table").name(), "NONE");
   }
}
