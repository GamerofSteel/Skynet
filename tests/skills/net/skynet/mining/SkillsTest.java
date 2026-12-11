package net.skynet.mining;

import java.util.List;
import net.skynet.common.Chat;
import net.skynet.fishing.SeaCreature;

/** Offline-Tests der neuen Logik (ohne Spiel). */
public class SkillsTest {
   static int fail = 0;

   static void eq(String what, Object got, Object want) {
      boolean ok = want == null ? got == null : want.equals(got);
      if (!ok) {
         fail++;
      }
      System.out.println((ok ? "OK   " : "FAIL ") + what + " -> " + got + (ok ? "" : " (want " + want + ")"));
   }

   public static void main(String[] a) throws Exception {
      // Chat-Filter
      eq("player rank", Chat.isPlayer("[MVP+] Steve: hello"), true);
      eq("player lvl+rank", Chat.isPlayer("[280] [MVP+] Steve: hi"), true);
      eq("party", Chat.isPlayer("Party > [VIP] Bob: x"), true);
      eq("plain player fake catch", Chat.isPlayer("Steve: A Squid appeared."), true);
      eq("ironman", Chat.isPlayer("♲ Steve: hi"), true);
      eq("guild tag", Chat.isPlayer("[MVP+] Steve [GLD]: hi"), true);
      eq("system catch", Chat.isPlayer("A Squid appeared."), false);
      eq("rare drop", Chat.isPlayer("RARE DROP! Foo: x"), false);
      eq("npc", Chat.isPlayer("[NPC] King Yolkar: hi"), false);
      eq("corpse", Chat.isPlayer("LAPIS CORPSE LOOT!"), false);
      eq("pest", Chat.isPlayer("GROSS! A Pest has appeared in Plot - 4!"), false);

      // Sea Creatures
      eq("jawbus", name(SeaCreature.match("You have angered a legendary creature... Lord Jawbus has arrived.")), "Lord Jawbus");
      eq("poison worm", name(SeaCreature.match("A Poisoned Water Worm surfaces!")), "Poisoned Water Worm");
      eq("water worm", name(SeaCreature.match("A Water Worm surfaces!")), "Water Worm");
      eq("double hook none", name(SeaCreature.match("It's a Double Hook! Woot woot!")), null);
      eq("catfish", name(SeaCreature.match("Huh? A Catfish!")), "Catfish");
      eq("wiki tiki", name(SeaCreature.match("The water bubbles and froths. A massive form emerges- you have disturbed the Wiki Tiki! You shall pay the price.")), "Wiki Tiki");
      eq("plhleg", name(SeaCreature.match("WOAH! A Plhlegblast appeared.")), "Plhlegblast");
      eq("carrot king", name(SeaCreature.match("Is this even a fish? It's the Carrot King!")), "Carrot King");
      eq("sea witch", name(SeaCreature.match("It looks like you've disrupted the Sea Witch's brewing session. Watch out, she's furious!")), "Sea Witch");
      eq("thunder", name(SeaCreature.match("You hear a massive rumble as Thunder emerges.")), "Thunder");
      // Doppelte Fang-Texte?
      for (SeaCreature x : SeaCreature.ALL) {
         SeaCreature m = SeaCreature.match(x.text());
         if (m != x) {
            eq("own text " + x.name(), name(m), x.name());
         }
      }

      // Mining
      eq("gem rough", Mining.isGem("Rough Ruby Gemstone"), true);
      eq("gem flawless", Mining.isGem("Flawless Onyx Gemstone"), true);
      eq("counts mithril", Mining.counts("Mithril"), true);
      eq("counts enchanted mithril", Mining.counts("Enchanted Mithril"), true);
      eq("not drill", Mining.counts("Ruby Drill XX"), false);
      eq("not pickaxe", Mining.counts("Diamond Pickaxe"), false);
      eq("not menu", Mining.counts("SkyBlock Menu (Click)"), false);
      MiningConfig.D = new MiningConfig.Data();
      Mining.line("  LAPIS CORPSE LOOT! ");
      Mining.line("  REWARDS");
      Mining.line("    Glacite Powder x1,500");
      Mining.line("    Flawless Onyx Gemstone");
      Mining.line("    Enchanted Glacite x3");
      Mining.line("You are playing on profile: Apple");
      eq("corpse count", Mining.sessionCorpses, 1);
      eq("corpse lifetime", MiningConfig.D.corpses.get("Lapis"), 1L);
      eq("glacite powder", Mining.POWDER.get("Glacite"), 1500L);
      eq("last corpse", Mining.lastCorpse.contains("Lapis"), true);
      Mining.line("[MVP+] Troll: UMBER CORPSE LOOT!");
      eq("player corpse ignored", Mining.sessionCorpses, 1);
      eq("key umber", Mining.keyFor("Umber"), "Umber Key");
      eq("key vanguard", Mining.keyFor("Vanguard"), "Skeleton Key");

      net.skynet.farming.FarmingTest.run();
      net.skynet.gui.SettingsTest.run();
      net.skynet.experiments.ExpTest.run();
      System.out.println(fail == 0 ? "ALL OK" : fail + " FAILED");
      System.exit(fail == 0 ? 0 : 1);
   }

   static String name(SeaCreature c) {
      return c == null ? null : c.name();
   }

   public static void check(String what, Object got, Object want) {
      eq(what, got, want);
   }

   static List<String> l(String... s) {
      return List.of(s);
   }
}
