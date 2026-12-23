package net.skynet.qol;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Auktionen als Daten: eigene Angebote, Verkäufe, Chat-Zeilen und Menü-Lore auswerten. Ohne Minecraft-Klassen, damit testbar. */
public final class AucBook {
   public static final class Sale {
      public long t;
      public String item = "";
      /** nach Steuer, so wie es der Chat beim Abholen meldet */
      public double coins;
   }

   public static final class Listing {
      public String name = "";
      public String id = "";
      public double price;
      /** ohne Verzauberungen, Sterne usw.: nur dann ist der Preis mit dem Lowest BIN vergleichbar */
      public boolean plain;
      public boolean bin = true;
      public boolean mine = true;
      public boolean sold;
      public boolean expired;
      public boolean alerted;
      public long since;
      public long ends;

      boolean open(long now) {
         return !this.sold && !this.expired && (this.ends == 0L || this.ends > now);
      }
   }

   public static final class Data {
      public List<Sale> sales = new ArrayList<>();
      public List<Listing> listings = new ArrayList<>();
   }

   private static final String NUM = "([\\d,]+(?:\\.\\d+)?)";
   private static final Pattern STARTED = Pattern.compile("^(?:BIN )?Auction started for (.+)!$");
   private static final Pattern BOUGHT = Pattern.compile("^\\[Auction\\] \\S+ bought (.+) for " + NUM + " coins?(?: CLICK)?$");
   private static final Pattern COLLECTED = Pattern.compile("^You collected " + NUM + " coins? from selling (.+) to (?:\\[[^\\]]+\\] )?\\S+ in an auction!$");
   private static final Pattern BACK = Pattern.compile("^You claimed (.+) back from your expired auction!$");
   private static final Pattern CANCEL = Pattern.compile("^You cancelled your auction for (.+)!$");
   private static final Pattern PRICE = Pattern.compile("^(?:Buy it now|Sold for|Starting bid|Top bid|Highest bid): " + NUM + " coins?$");
   static final Pattern DRAFT = Pattern.compile("^(?:Item price|Starting bid): " + NUM + " coins?$");
   private static final Pattern STATUS = Pattern.compile("^Status: (Sold|Expired|Ended).*$");
   private static final Pattern ENDS = Pattern.compile("^Ends in: (.+)$");
   private static final Pattern SELLER = Pattern.compile("^Seller: (?:\\[[^\\]]+\\] )?(\\S+)$");
   private static final Pattern PART = Pattern.compile("(\\d+)\\s*(d|h|m|s)");
   private static final long KEEP = 60L * 86_400_000L;

   static Data D = new Data();
   /** zuletzt im Erstellen-Menü gesehen */
   static Listing draft;

   private AucBook() {
   }

   static double num(String s) {
      return Double.parseDouble(s.replace(",", ""));
   }

   /** „1d 3h“, „23h 4m“ → Millisekunden, 0 = nicht lesbar */
   static long span(String s) {
      long ms = 0L;
      Matcher m = PART.matcher(s);
      while (m.find()) {
         ms += Long.parseLong(m.group(1)) * switch (m.group(2)) {
            case "d" -> 86_400_000L;
            case "h" -> 3_600_000L;
            case "m" -> 60_000L;
            default -> 1000L;
         };
      }
      return ms;
   }

   /** Ein Slot aus „Manage Auctions“; null, wenn es keine Auktion ist. lore ohne Farbcodes. */
   static Listing parse(String name, List<String> lore, String me, long now) {
      Listing a = new Listing();
      a.name = name;
      a.bin = false;
      for (String raw : lore) {
         String l = raw.trim();
         Matcher m;
         if ((m = PRICE.matcher(l)).matches()) {
            a.price = num(m.group(1));
            a.bin |= l.startsWith("Buy it now") || l.startsWith("Sold for");
         } else if ((m = STATUS.matcher(l)).matches()) {
            a.sold = m.group(1).equals("Sold");
            a.expired = m.group(1).equals("Expired");
         } else if ((m = ENDS.matcher(l)).matches()) {
            long ms = span(m.group(1));
            a.ends = ms > 0L ? now + ms : 0L;
         } else if ((m = SELLER.matcher(l)).matches()) {
            a.mine = me.isEmpty() || m.group(1).equalsIgnoreCase(me);
         }
      }
      return a.price > 0.0 ? a : null;
   }

   /** Menü-Stand übernehmen; bekannte Startzeit und schon gemeldete Alarme bleiben. */
   static void fromMenu(List<Listing> menu) {
      List<Listing> old = new ArrayList<>(D.listings);
      for (Listing n : menu) {
         for (Listing o : old) {
            if (o.name.equals(n.name) && (o.price == n.price || o.price == 0.0)) {
               n.since = o.since;
               n.alerted = o.alerted;
               old.remove(o);
               break;
            }
         }
      }
      D.listings = new ArrayList<>(menu);
   }

   private static Listing find(String name, java.util.function.Predicate<Listing> best) {
      Listing any = null;
      for (Listing l : D.listings) {
         if (l.name.equals(name)) {
            if (best.test(l)) {
               return l;
            }
            any = any == null ? l : any;
         }
      }
      return any;
   }

   /** Chat-Zeile ohne Farbcodes. true = etwas hat sich geändert. */
   static boolean chat(String line, long now) {
      String l = line.trim();
      Matcher m;
      if ((m = STARTED.matcher(l)).matches()) {
         Listing a = draft != null && draft.name.equals(m.group(1)) ? draft : new Listing();
         draft = null;
         a.name = m.group(1);
         a.bin = l.startsWith("BIN");
         a.since = now;
         D.listings.add(a);
         return true;
      }
      if ((m = BOUGHT.matcher(l)).matches()) {
         // nur vormerken: gezählt wird erst beim Abholen, sonst gäbe es jeden Verkauf doppelt
         double p = num(m.group(2));
         String name = m.group(1);
         Listing a = null;
         for (Listing x : D.listings) {
            if (!x.sold && x.name.equals(name) && (x.price == p || x.price == 0.0)) {
               a = x;
               break;
            }
         }
         if (a == null) {
            a = new Listing();
            a.name = name;
            D.listings.add(a);
         }
         a.price = p;
         a.sold = true;
         return true;
      }
      if ((m = COLLECTED.matcher(l)).matches()) {
         double got = num(m.group(1));
         Sale s = new Sale();
         s.t = now;
         s.item = m.group(2);
         s.coins = got;
         D.sales.add(s);
         D.sales.removeIf(x -> now - x.t > KEEP);
         D.listings.remove(find(s.item, x -> x.sold && x.price >= got && x.price * 0.95 <= got));
         return true;
      }
      if ((m = BACK.matcher(l)).matches()) {
         return D.listings.remove(find(m.group(1), x -> x.expired || !x.sold && !x.open(now)));
      }
      if ((m = CANCEL.matcher(l)).matches()) {
         return D.listings.remove(find(m.group(1), x -> !x.sold));
      }
      return false;
   }

   /** Günstigerer fremder Preis oder 0. fresh = wann die Preise geladen wurden. */
   static double beaten(Listing a, Map<String, Double> lbin, long fresh, long now) {
      if (!a.plain || !a.bin || a.price <= 0.0 || !a.open(now) || fresh < a.since + 60_000L) {
         return 0.0;
      }
      Double lb = lbin.get(a.id);
      if (lb == null || lb <= 0.0 || lb >= a.price) {
         return 0.0;
      }
      for (Listing x : D.listings) {
         if (x.mine && x.id.equals(a.id) && x.price == lb) {
            return 0.0; // der günstigere ist auch von mir
         }
      }
      return lb;
   }

   /** Neue Preise: Angebote, die seit der letzten Prüfung unterboten wurden (jedes nur einmal melden). */
   static List<Listing> check(Map<String, Double> lbin, long now) {
      List<Listing> out = new ArrayList<>();
      for (Listing a : D.listings) {
         boolean b = a.mine && beaten(a, lbin, now, now) > 0.0;
         if (b && !a.alerted) {
            out.add(a);
         }
         a.alerted = b;
      }
      return out;
   }

   static double sum(long from) {
      double s = 0.0;
      for (Sale x : D.sales) {
         s += x.t >= from ? x.coins : 0.0;
      }
      return s;
   }

   /** Verkäufe seit from je Item {Anzahl, Coins}, bestes zuerst. */
   static Map<String, double[]> top(long from) {
      Map<String, double[]> m = new LinkedHashMap<>();
      for (Sale x : D.sales) {
         if (x.t >= from) {
            double[] v = m.computeIfAbsent(x.item, k -> new double[2]);
            v[0]++;
            v[1] += x.coins;
         }
      }
      Map<String, double[]> out = new LinkedHashMap<>();
      m.entrySet().stream().sorted((a, b) -> Double.compare(b.getValue()[1], a.getValue()[1])).forEach(e -> out.put(e.getKey(), e.getValue()));
      return out;
   }
}