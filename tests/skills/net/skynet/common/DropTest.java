package net.skynet.common;

public class DropTest {
   static int fails = 0;

   static void check(String line, String want) {
      String[] p = DropLog.parse(line);
      String got = p == null ? "null" : p[0] + "|" + p[1] + "|" + p[2];
      boolean ok = got.equals(want);
      if (!ok) {
         fails++;
      }
      System.out.println((ok ? "OK   " : "FAIL ") + line + " -> " + got);
   }

   public static void main(String[] a) {
      check("RARE DROP! Enchanted Gold (+152% ✯ Magic Find)", "RARE DROP|Enchanted Gold|1");
      check("§6§lRARE DROP! §9Bucket of Dye", "RARE DROP|Bucket of Dye|1");
      check("PET DROP! Rare Slug (+300% ✯ Pet Luck)", "PET DROP|Rare Slug|1");
      check("CRAZY RARE DROP! Radioactive Vial (+250% ✯ Magic Find)", "CRAZY RARE DROP|Radioactive Vial|1");
      check("GOOD CATCH! You found a Grand Experience Bottle.", "GOOD CATCH|Grand Experience Bottle|1");
      check("GREAT CATCH! You found 2x Enchanted Sponge.", "GREAT CATCH|Enchanted Sponge|2");
      check("OUTSTANDING CATCH! You found a Frosty the Snow Blaster.", "OUTSTANDING CATCH|Frosty the Snow Blaster|1");
      check("VERY RARE DROP! Lasso x3", "VERY RARE DROP|Lasso|3");
      check("[MVP+] Steve: RARE DROP! Necron's Handle", "null");
      check("Party > [VIP] Bob: PET DROP! Golden Dragon", "null");
      System.out.println(fails == 0 ? "ALL OK" : fails + " FAILED");
   }
}
