import java.util.regex.*;

public class RegexTest2 {
   static final Pattern PARTY = Pattern.compile(
      "^Party > (?:\\[[^\\]]+\\] )?([A-Za-z0-9_]{1,16})\\s*[^:]*: \\[SkyNet\\] RNG Drop: (.+?)(?: \\((.+?)\\))?(?: R(\\d))?(?: #([0-9a-f]{1,8}(?:-\\d{1,3}){4,10}))?$");

   static boolean playerChat(String l) {
      return l.startsWith("[")
         || l.matches("^(Party|Guild|Co-op|Officer) >.*")
         || l.startsWith("From ")
         || l.startsWith("To ")
         || l.matches("^[A-Za-z0-9_]{1,16}: .*");
   }

   public static void main(String[] a) {
      String[] party = {
         "Party > [MVP+] Finlay: [SkyNet] RNG Drop: Primordial Eye (Tarantula Broodfather) R5 #1a2b3c-3-20-8-1",
         "Party > [MVP+] Finlay: [SkyNet] RNG Drop: Primordial Eye (Tarantula Broodfather) R5 #1a2b3c-2-20-8-1-1",
         "Party > [MVP+] Finlay: [SkyNet] RNG Drop: Primordial Eye (Tarantula Broodfather) R5 #1a2b3c-2-20-8-1-1-7-0",
         "Party > Finlay: [SkyNet] RNG Drop: Primordial Eye (Tarantula Broodfather) R5"
      };
      for (String s : party) {
         Matcher m = PARTY.matcher(s);
         System.out.println(m.matches() ? "item=" + m.group(2) + " type=" + m.group(3) + " R=" + m.group(4) + " sync=" + m.group(5) : "NO MATCH: " + s);
      }
      String[] chat = {
         "Party > [MVP+] Bob: my boss got cocooned lol",
         "[MVP+] Bob: cocoon boss",
         "Bob: boss cocoon",
         "Guild > Bob: cocoon boss",
         "Your Slayer Boss has been cocooned!",
         "BOSS COCOONED! Kill it before it hatches"
      };
      for (String s : chat) System.out.println((playerChat(s) ? "ignored : " : "COUNTS  : ") + s);
   }
}
