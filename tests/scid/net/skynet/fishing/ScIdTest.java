package net.skynet.fishing;
public class ScIdTest {
   public static void main(String[] a) {
      String[][] t = {{"Great White Shark","GREAT_WHITE_SHARK_SC"},{"Sea Emperor","THE_LOCH_EMPEROR_SC"},{"Wiki Tiki","WIKI_TIKI_SC"},{"Lord Jawbus","LORD_JAWBUS_SC"},{"Blue Ringed Octopus","BLUE_RINGED_OCTOPUS_SC"}};
      boolean ok = true;
      for (String[] x : t) { String r = FishGamble.scId(x[0]); if (!r.equals(x[1])) { ok = false; System.out.println("FAIL " + x[0] + " -> " + r); } }
      System.out.println(ok ? "ALL OK" : "FAILED");
   }
}