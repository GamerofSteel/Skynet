package net.skynet.fishing;

public class GambleTest {
   static int fail = 0;
   static void eq(Object a, Object b, String w) { if (!String.valueOf(a).equals(String.valueOf(b))) { fail++; System.out.println("FAIL " + w + ": " + a + " != " + b); } }
   public static void main(String[] x) {
      String[] p = net.skynet.common.DropLog.parse("§d§lCRAZY RARE DROP! §6Tiki Mask §b(+312% ✯ Magic Find)");
      eq(p == null ? null : p[1], "Tiki Mask", "parse tiki");
      eq(FishGamble.creatureFor("Tiki Mask").name(), "Wiki Tiki", "tiki->creature");
      eq(FishGamble.styleFor(FishGamble.creatureFor("Tiki Mask")), "TIKI", "tiki style");
      eq(FishGamble.styleFor(SeaCreature.byName("Titanoboa")), "SNIPE", "boa");
      eq(FishGamble.styleFor(SeaCreature.byName("Lord Jawbus")), "JAWS", "jawbus");
      eq(FishGamble.styleFor(SeaCreature.byName("Thunder")), "STORM", "thunder");
      eq(FishGamble.styleFor(null), "CASE", "none");
      eq(FishGamble.creatureFor("Radioactive Vial").name(), "Lord Jawbus", "vial");
      eq(FishGamble.isBig("VERY RARE DROP"), true, "big very");
      eq(FishGamble.isBig("RARE DROP"), false, "rare not big");
      eq(FishGamble.isBig("GOOD CATCH"), false, "good catch");
      eq(FishGamble.isBig("OUTSTANDING CATCH"), true, "outstanding");
      eq(FishGamble.creatureFor("Lily Pad"), null, "filler");
      eq(FishGamble.custom().size() >= 15, true, "custom count " + FishGamble.custom().size());
      // jede seltene Kreatur hat ihre eigene Animation (keine Doppelten)
      java.util.Map<Object, String> seen = new java.util.HashMap<>();
      for (String n : new String[]{"Wiki Tiki", "Titanoboa", "Thunder", "Ragnarok", "Lord Jawbus", "Alligator", "Plhlegblast", "Fiery Scuttler",
         "Grim Reaper", "Phantom Fisher", "Great White Shark", "Blue Ringed Octopus", "Sea Emperor", "Water Hydra", "Yeti", "Reindrake"}) {
         SeaCreature c = SeaCreature.byName(n);
         eq(c != null, true, "exists " + n);
         if (c == null) continue;
         Object st = FishGamble.styleFor(c);
         eq(st.toString().equals("CASE"), false, "own style " + n);
         String prev = seen.put(st, n);
         eq(prev, null, "unique style " + st + " for " + n);
      }
      eq(net.skynet.common.SbItems.key("Water Hydra Head"), "water_hydra_head", "drop head key");
      eq(net.skynet.common.SbItems.key("Radioactive Vial"), "radioactive_vial", "vial key");
      System.out.println(fail == 0 ? "ALL OK" : fail + " FAILED");
   }
}