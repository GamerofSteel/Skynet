package net.skynet.slayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.skynet.Data;

/**
 * Einnahmen je Drop (netto nach Steuer) + normale Sack-Drops.
 * RNG-Drops: Config.D.drops (Wert eingefroren). Fragments: Config.D.fragments.
 * Rang-0-Drops (Wolf Tooth, Revenant Flesh …) kommen nur über die [Sacks]-Meldung → Config.D.common.
 */
public final class Profit {
   /** Hover der [Sacks]-Meldung: „+12 Wolf Tooth (Combat Sack)“. */
   private static final Pattern SACK = Pattern.compile("^\\s*([+-][\\d,]+)x?\\s+(.+?)\\s*(?:\\(.*\\))?\\s*$");
   public static boolean debug = false;

   private Profit() {
   }

   public record Earn(String name, String id, int rank, long count, double coins, boolean priced) {
   }

   /** Bazaar-IDs, die der Name nicht hergibt (Attribut-Shards). Geprüft gegen api.hypixel.net/v2/skyblock/bazaar. */
   private static final Map<String, String> BZ_ID = Map.of(
      "Paragon Shard", "SHARD_PARAGON",
      "Primordial Shard", "SHARD_PRIMORDIAL",
      "Packmaster Shard", "SHARD_PACKMASTER",
      "Inferno Demonlord Shard", "SHARD_BURNINGSOUL"
   );

   /**
    * Netto-Stückpreis. Bazaar-Items: live Sell-Offer-Preis (quick_status.buyPrice) − 1,25 % Steuer.
    * Sonst der eingefrorene Brutto-Stückpreis bzw. SkyItems.price, mit AH-Steuer.
    */
   public static double unit(String name, String id, double frozenUnit) {
      Map<String, Data.Bz> bz = Data.bazaar;
      if (bz != null && !bz.isEmpty()) {
         String alt = null;
         try {
            alt = SkyItems.idOf(name);
         } catch (Throwable ignored) {
         }
         for (String c : new String[]{BZ_ID.get(name), id, alt}) {
            Data.Bz b = c == null ? null : bz.get(c);
            if (b != null) {
               return stable(c, b) * 0.9875;
            }
         }
      }
      double g = frozenUnit;
      if (g <= 0.0) {
         g = SkyItems.price(name, id);
      }
      return Double.isNaN(g) || g <= 0.0 ? 0.0 : net(g);
   }

   private static final Map<String, double[]> BZ_CACHE = new HashMap<>();

   /**
    * Bazaar-Preis ohne Sprünge: höchstens alle 10 min neu, gleitend gemittelt (¼ neu). Fehlt kurz das Sell-Offer
    * (buy = 0), bleibt der alte Wert stehen. Vorher sprang der Profit dadurch um Millionen innerhalb eines Bosses.
    */
   private static synchronized double stable(String id, Data.Bz b) {
      long now = System.currentTimeMillis();
      double[] c = BZ_CACHE.get(id);
      if (c != null && now - c[1] < 600000L) {
         return c[0];
      }
      double v = b.buy() > 0.0 ? b.buy() : 0.0;
      if (v <= 0.0) {
         v = c != null ? c[0] : b.sell();
      }
      double p = c == null ? v : c[0] * 0.75 + v * 0.25;
      BZ_CACHE.put(id, new double[]{p, now});
      return p;
   }

   /** Auktionshaus netto: 1/2/2,5 % + 1 % Abholgebühr ab 1 M. */
   static double net(double gross) {
      if (gross <= 0.0) {
         return 0.0;
      }
      double tax = gross < 1.0E7 ? 0.01 : (gross < 1.0E8 ? 0.02 : 0.025);
      if (gross > 1.0E6) {
         tax += 0.01;
      }
      return gross * (1.0 - tax);
   }

   /** Alle Einnahmequellen eines Slayers, nach Coins absteigend. */
   public static List<Earn> earnings(SlayerType t) {
      Map<String, double[]> agg = new LinkedHashMap<>(); // count, coins, rank, unpriced
      Map<String, String> ids = new HashMap<>();
      boolean froze = false;
      for (List<Config.Drop> l : List.of(Config.D.drops, Config.D.fragments)) {
         for (Config.Drop d : l) {
            if (!t.name().equals(d.slayer) || Drops.veiled(d)) {
               continue;
            }
            int n = Math.max(1, d.count);
            if (d.value <= 0.0) {
               double v = SkyItems.price(d.name, d.id);
               if (!Double.isNaN(v) && v > 0.0) {
                  d.value = v * n;
                  froze = true;
               }
            }
            double[] a = agg.computeIfAbsent(d.name, k -> new double[4]);
            a[0] += n;
            double u = unit(d.name, d.id, d.value / n);
            a[1] += u * n;
            a[2] = Math.max(a[2], d.rank);
            if (u <= 0.0) {
               a[3]++;
            }
            ids.putIfAbsent(d.name, d.id);
         }
      }
      if (froze) {
         Config.save();
      }

      Map<String, Long> com = Config.D.common.get(t.name());
      if (com != null) {
         for (Map.Entry<String, Long> e : com.entrySet()) {
            SlayerType.DropInfo di = t.findDrop(e.getKey());
            String id = di != null ? SkyItems.idOf(di) : SkyItems.idOf(e.getKey());
            double u = unit(e.getKey(), id, 0.0);
            double[] a = agg.computeIfAbsent(e.getKey(), k -> new double[4]);
            a[0] += e.getValue();
            if (u > 0.0) {
               a[1] += u * e.getValue();
            } else {
               a[3]++;
            }
            ids.putIfAbsent(e.getKey(), id);
         }
      }

      List<Earn> out = new ArrayList<>();
      for (Map.Entry<String, double[]> e : agg.entrySet()) {
         double[] a = e.getValue();
         out.add(new Earn(e.getKey(), ids.get(e.getKey()), (int)a[2], (long)a[0], a[1], a[3] == 0.0));
      }
      out.sort((a, b) -> Double.compare(b.coins, a.coins));
      return out;
   }

   /** [Ausgaben, Einnahmen netto, Einträge ohne Preis]. */
   public static double[] money(SlayerType t) {
      if (t == null) {
         return new double[]{0.0, 0.0, 0.0};
      }
      double earned = 0.0;
      int unpriced = 0;
      for (Earn e : earnings(t)) {
         earned += e.coins;
         if (!e.priced) {
            unpriced++;
         }
      }
      return new double[]{Slayer.spent(t), earned, unpriced};
   }

   /** [Sacks]-Meldung: Hover-Text auslesen, Rang-0-Drops des aktiven Slayers zählen. */
   public static void onChat(Component msg) {
      String plain = Theme.clean(msg.getString());
      if (!plain.contains("[Sacks]")) {
         return;
      }
      SlayerType t = Slayer.type != null ? Slayer.type : Slayer.lastType;
      if (t == null) {
         return;
      }
      List<String> hovers = new ArrayList<>();
      msg.visitUnbounded((Style st, String s) -> {
         HoverEvent h = st.getHoverEvent();
         if (h instanceof HoverEvent.ShowText(Component v)) {
            String txt = v.getString();
            if (!hovers.contains(txt)) {
               hovers.add(txt);
            }
         }
         return Optional.empty();
      }, Style.EMPTY);

      logRaw(plain, hovers);
      if (!Slayer.recentlyActive()) {
         return;
      }
      Map<String, Long> com = Config.D.common.computeIfAbsent(t.name(), k -> new HashMap<>());
      boolean changed = false;
      for (String h : hovers) {
         for (String line : h.split("\n")) {
            // nicht Theme.clean(): das entfernt "+" (Mathe-Symbol) → Muster traf nie
            Matcher m = SACK.matcher(net.skynet.common.Theme.strip(line).replace('\u00a0', ' ').trim());
            if (!m.matches() || m.group(1).startsWith("-")) {
               continue;
            }
            String item = m.group(2).trim();
            SlayerType.DropInfo di = t.findDrop(item);
            // Standard-Drops des Slayers (Rang 0, z. B. Wolf Tooth, Revenant Flesh) zählen zum Profit, ohne Spin
            boolean ok = di != null && di.rank() == 0 && di.name().equalsIgnoreCase(item);
            if (debug) {
               SlayerClient.msg("§8Sack: " + m.group(1) + " " + item + (ok ? " §a✔" : " §7–"));
            }
            if (ok) {
               long n = Long.parseLong(m.group(1).substring(1).replace(",", ""));
               com.merge(di.name(), n, Long::sum);
               Session.add(unit(di.name(), SkyItems.idOf(di), 0.0) * n);
               changed = true;
            }
         }
      }
      if (changed) {
         Config.save();
      }
   }

   private static int rawLogged = 0;

   /** Rohe [Sacks]-Meldungen (max. 40 je Spielstart) nach config/skynet/sacks-log.txt – zum Prüfen des Hover-Formats. */
   private static void logRaw(String plain, List<String> hovers) {
      if (rawLogged >= 40) {
         return;
      }
      rawLogged++;
      try {
         java.nio.file.Path f = net.minecraft.client.Minecraft.getInstance().gameDirectory.toPath().resolve("config/skynet/sacks-log.txt");
         java.nio.file.Files.createDirectories(f.getParent());
         StringBuilder sb = new StringBuilder(String.format("%tT %s%n", System.currentTimeMillis(), plain));
         for (String h : hovers) {
            sb.append("  H: ").append(h.replace("\n", "\n     ")).append('\n');
         }
         java.nio.file.Files.writeString(f, sb, java.nio.charset.StandardCharsets.UTF_8,
            java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
      } catch (Exception ex) {
         // optional
      }
   }
}