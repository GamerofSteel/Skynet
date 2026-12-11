import java.util.regex.*;

public class RegexTest {
   static final Pattern PARTY = Pattern.compile(
      "^Party > (?:\\[[^\\]]+\\] )?([A-Za-z0-9_]{1,16})\\s*[^:]*: \\[SkyNet\\] RNG Drop: (.+?)(?: \\((.+?)\\))?(?: R(\\d))?(?: #([0-9a-f]{1,8}-[0-3]-\\d{1,3}-\\d{1,2}-[0-2](?:-[01])?))?$");
   static final Pattern DYE_FOUND = Pattern.compile(
      "^(?:[A-Z][A-Z !]*?! )?(?:\\[[^\\]]+\\] )?([A-Za-z0-9_]{1,16}) (?:found|dropped|got|obtained|looted) (?:an? |the )?(?:\\d+x )?([A-Za-z' -]+? Dye)(?: #[\\d,.]+)?(?: \\(.*\\))?\\s*!?$");
   static final Pattern DYE_DROP = Pattern.compile("^[A-Z][A-Z !]*?DROP!\\s+\\(?(?:\\d+x )?([A-Za-z' -]+? Dye)\\)?.*$");

   public static void main(String[] a) {
      String[] dye = {
         "WOW! [MVP+] Finlay found a Matcha Dye #1,234!",
         "WOW! You found a Matcha Dye!",
         "WOW! Finlay found Matcha Dye #12!",
         "WOW! [VIP] Other found a Celeste Dye #9!",
         "DYE DROP! Matcha Dye",
         "RNGESUS INCARNATE DROP! (Matcha Dye) (+250% ✯ Magic Find)",
         "[MVP+] Someone: I found a Matcha Dye!"
      };
      for (String s : dye) {
         Matcher m = DYE_FOUND.matcher(s);
         Matcher d = DYE_DROP.matcher(s);
         System.out.println(s + "  ->  found=" + (m.matches() ? m.group(1) + "|" + m.group(2) : "-") + "  drop=" + (d.matches() ? d.group(1) : "-"));
      }
      String[] party = {
         "Party > [MVP+] Finlay: [SkyNet] RNG Drop: Matcha Dye (Revenant Horror) R5 #1a2b3c-1-20-8-1-1",
         "Party > [MVP+] Finlay: [SkyNet] RNG Drop: Matcha Dye (Revenant Horror) R5 #1a2b3c-1-20-8-1"
      };
      for (String s : party) {
         Matcher m = PARTY.matcher(s);
         System.out.println(m.matches() ? m.group(1) + "|" + m.group(2) + "|" + m.group(3) + "|" + m.group(4) + "|" + m.group(5) : "NO MATCH: " + s);
      }
   }
}
