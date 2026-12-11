package net.skynet.common;
public class SbItemsTest {
   public static void main(String[] a) {
      String[][] t = {{"Emperor's Skull","emperors_skull"},{"Titanoboa Shed","titanboa_shed"},{"§6Deep Sea Orb","deep_sea_orb"},{"Baby Yeti","baby_yeti"},{" Radioactive Vial ","radioactive_vial"}};
      boolean ok = true;
      for (String[] x : t) { String r = SbItems.key(x[0]); if (!r.equals(x[1])) { ok = false; System.out.println("FAIL " + x[0] + " -> " + r); } }
      System.out.println(ok ? "ALL OK" : "FAILED");
   }
}
