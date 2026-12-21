package net.skynet;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class Events {
   public static final long SB0 = 1560275700000L;
   public static final long DAY = 1200000L;
   public static final long MONTH = 37200000L;
   public static final long YEAR = 446400000L;
   public static final String[] MONTHS = new String[]{
      "Early Spring",
      "Spring",
      "Late Spring",
      "Early Summer",
      "Summer",
      "Late Summer",
      "Early Autumn",
      "Autumn",
      "Late Autumn",
      "Early Winter",
      "Winter",
      "Late Winter"
   };
   private static final int[] ALL = new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};

   private Events() {
   }

   private static long t(long y, int m, int d) {
      return 1560275700000L + (y - 1L) * 446400000L + m * 37200000L + (d - 1) * 1200000L;
   }

   public static long year(long now) {
      return (now - 1560275700000L) / 446400000L + 1L;
   }

   public static String date(long now) {
      long into = now - 1560275700000L;
      long y = into / 446400000L + 1L;
      long m = into % 446400000L / 37200000L;
      long d = into % 37200000L / 1200000L + 1L;
      return MONTHS[(int)m] + " " + d + Fmt.tr(", Jahr ", ", Year ") + y;
   }

   private static long[] sb(int[] months, int[] days, long len, long now) {
      long y0 = year(now);
      long[] best = null;

      for (long y = y0; y <= y0 + 1L; y++) {
         for (int m : months) {
            for (int d : days) {
               long s = t(y, m, d);
               long e = s + len;
               if (e > now && (best == null || s < best[0])) {
                  best = new long[]{s, e};
               }
            }
         }
      }

      return best;
   }

   private static long[] hourly(int minute, long len, long now) {
      long s = now - now % 3600000L + minute * 60000L;
      if (s + len <= now) {
         s += 3600000L;
      }

      return new long[]{s, s + len};
   }

   private static void add(List<Events.Ev> l, String key, String name, String sub, long[] x) {
      if (x != null) {
         l.add(new Events.Ev(key, name, sub, x[0], x[1]));
      }
   }

   public static List<Events.Ev> list(long now) {
      List<Events.Ev> l = new ArrayList<>();
      add(l, "dark_auction", "Dark Auction", Fmt.tr("jede Stunde um :55 · Sirius im Hub", "every hour at :55 · Sirius in the hub"), hourly(55, 240000L, now));
      add(l, "jacob", "Jacob's Farming Contest", Fmt.tr("jede Stunde um :15 · 20 Minuten", "every hour at :15 · 20 minutes"), hourly(15, 1200000L, now));
      add(
         l,
         "star_cult",
         "Cult of the Fallen Star",
         Fmt.tr("Tag 7, 14, 21, 28 · 0–6 Uhr SkyBlock-Zeit", "day 7, 14, 21, 28 · 0–6 am SkyBlock time"),
         sb(ALL, new int[]{7, 14, 21, 28}, 300000L, now)
      );
      add(
         l,
         "bank",
         Fmt.tr("Bank-Zinsen", "Bank interest"),
         Fmt.tr("Anfang jeder Jahreszeit", "start of every season"),
         sb(new int[]{0, 3, 6, 9}, new int[]{1}, 50000L, now)
      );
      add(l, "hoppity", "Hoppity's Hunt", Fmt.tr("ganzer Frühling · 6 Eier in 2 Tagen", "all of Spring · 6 eggs every 2 days"), sb(new int[]{0}, new int[]{1}, 3L * MONTH, now));
      add(l, "zoo", "Traveling Zoo", "Early Summer / Early Winter 1–3", sb(new int[]{3, 9}, new int[]{1}, 3600000L, now));
      add(l, "spooky", "Spooky Festival", "Autumn 29–31", sb(new int[]{7}, new int[]{29}, 3600000L, now));
      add(l, "jerry_workshop", "Jerry's Workshop", Fmt.tr("ganzer Late Winter", "all of Late Winter"), sb(new int[]{11}, new int[]{1}, 37200000L, now));
      add(l, "season_jerry", "Season of Jerry", "Late Winter 24–26", sb(new int[]{11}, new int[]{24}, 3600000L, now));
      add(
         l,
         "new_year",
         "New Year Celebration",
         Fmt.tr("Late Winter 29–31 · gratis Kuchen", "Late Winter 29–31 · free cake"),
         sb(new int[]{11}, new int[]{29}, 3600000L, now)
      );
      add(l, "election_end", Fmt.tr("Mayor-Wahl endet", "Mayor election closes"), "Late Spring 27", sb(new int[]{2}, new int[]{27}, 1200000L, now));
      add(l, "election_open", Fmt.tr("Wahlbüro öffnet", "Election booth opens"), "Late Summer 27", sb(new int[]{5}, new int[]{27}, 1200000L, now));
      if (Data.perkNames.contains("Fishing Festival")) {
         add(
            l,
            "fishing",
            "Fishing Festival",
            Fmt.tr("Marina-Perk · Tag 1–3 jedes Monats", "Marina perk · days 1–3 of every month"),
            sb(ALL, new int[]{1}, 3600000L, now)
         );
      }

      if (Data.perkNames.contains("Mining Fiesta")) {
         add(l, "fiesta", "Mining Fiesta", Fmt.tr("Cole-Perk", "Cole perk"), sb(ALL, new int[]{1}, 8400000L, now));
      }

      for (Data.FireSale f : Data.firesales) {
         if (f.end() > now) {
            add(
               l,
               "firesale:" + f.id(),
               "Firesale: " + Data.name(f.id()),
               f.amount() + Fmt.tr(" Stück · ", " units · ") + f.price() + Fmt.tr(" Gems · Elizabeth im Hub", " gems · Elizabeth in the hub"),
               new long[]{f.start(), f.end()}
            );
         }
      }

      l.sort(Comparator.comparingLong(Events.Ev::start));
      return l;
   }

   public record Ev(String key, String name, String sub, long start, long end) {
      public boolean running(long now) {
         return now >= this.start && now < this.end;
      }
   }
}
