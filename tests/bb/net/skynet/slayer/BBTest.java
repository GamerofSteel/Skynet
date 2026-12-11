package net.skynet.slayer;
public class BBTest { public static void main(String[] a) throws Exception {
 for (String x : new String[]{"2x Foul Flesh","Foul Flesh x3","Scythe Blade","1,200x Wolf Tooth"}) System.out.println(x+" -> "+Drops.amount(x));
 java.lang.reflect.Field f = Profit.class.getDeclaredField("SACK"); f.setAccessible(true);
 java.util.regex.Pattern p = (java.util.regex.Pattern) f.get(null);
 for (String x : new String[]{"  +338 Wolf Tooth (Combat Sack)","  -5 Null Sphere (Combat Sack)","+1,024 Revenant Flesh (Combat Sack, Large Sack)","Added items:"}) {
  java.util.regex.Matcher m = p.matcher(x); System.out.println(x+" -> "+(m.matches()? m.group(1)+"|"+m.group(2) : "no"));
 }
 System.out.printf("%.0f %.0f %.0f%n", Profit.net(null,5e6), Profit.net(null,5e7), Profit.net(null,2e8));
}}
