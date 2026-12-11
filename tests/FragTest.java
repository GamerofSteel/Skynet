import java.util.regex.Pattern;

public class FragTest {
   static final Pattern PLAYER_CHAT = Pattern.compile("^(?:Party|Guild|Co-op|Officer) >.*|^(?:From|To) .*|^\\[[^\\]]+\\] [A-Za-z0-9_]{1,16}: .*|^[A-Za-z0-9_]{1,16}: .*");
   static final Pattern NOT_A_DROP = Pattern.compile(
      "(?i)\\[SkyNet\\]|bazaar|auction|\\bBIN\\b|bought|purchased|sold|listed|claimed|collected|trade|sack|withdr|deposit|crafted|salvag|upgraded|applied|combined"
   );
   static final Pattern DROP_WORD = Pattern.compile("(?i)drop|found|obtain|got |received|loot|extract|\\+\\d|^\\S*!");

   static boolean is(String l) {
      if (NOT_A_DROP.matcher(l).find()) return false;
      if (!l.toLowerCase().contains("revenant fragment")) return false;
      if (PLAYER_CHAT.matcher(l).matches()) return false;
      return DROP_WORD.matcher(l).find() || l.equalsIgnoreCase("Revenant Fragment");
   }

   public static void main(String[] a) {
      String[][] c = {
         {"RARE DROP! Revenant Fragment", "true"},
         {"RARE DROP! Revenant Fragment (+250% ✯ Magic Find)", "true"},
         {"VERY RARE DROP! (Revenant Fragment)", "true"},
         {"FRAGMENT! You extracted a Revenant Fragment!", "true"},
         {"You found a Revenant Fragment!", "true"},
         {"+1 Revenant Fragment", "true"},
         {"[MVP+] Someone: I got a Revenant Fragment", "false"},
         {"Party > [VIP] Bob: Revenant Fragment dropped", "false"},
         {"Someone: revenant fragment drop!", "false"},
         {"You bought Revenant Fragment for 1,000,000 coins!", "false"},
         {"[Auction] Bob bought Revenant Fragment for 2M coins CLICK", "false"},
         {"You applied a Revenant Fragment to your Reaper Mask!", "false"},
      };
      int bad = 0;
      for (String[] x : c) {
         boolean r = is(x[0]);
         boolean ok = r == Boolean.parseBoolean(x[1]);
         if (!ok) bad++;
         System.out.println((ok ? "OK   " : "FAIL ") + r + "  " + x[0]);
      }
      System.out.println(bad == 0 ? "ALL OK" : bad + " FAILED");
   }
}
