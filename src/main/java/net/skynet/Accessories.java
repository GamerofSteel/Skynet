package net.skynet;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.skynet.accessory.AccBag;
import net.skynet.accessory.AccCalc;
import net.skynet.accessory.AccData;
import net.skynet.accessory.AccText;

/** Accessoires eines geladenen Profils für die Profilseite. Rechnet mit {@link AccCalc}, also gleich wie das Menü und das Fenster neben der Tasche. */
public final class Accessories {
   private Accessories() {
   }

   public static boolean isAccessory(String id) {
      Data.Item it = Data.items.get(id);
      return it != null && "ACCESSORY".equals(it.category()) || AccData.known(id) && !AccData.gone(id);
   }

   private static AccCalc.Own own(Profiles.PItem it, AccCalc calc) {
      String t = calc.tier(it.id());
      if (it.recomb()) {
         t = AccCalc.up(t);
      }
      return new AccCalc.Own(it.id(), t, it.recomb(), AccData.gone(it.id()) ? 0 : AccCalc.power(it.id(), t), "acc".equals(it.cont()), 0);
   }

   public static List<Acc> owned(Profiles.Prof p) {
      AccCalc calc = new AccCalc(AccBag.MARKET);
      Map<String, Acc> best = new HashMap<>();
      for (Profiles.PItem it : p.items()) {
         if (isAccessory(it.id())) {
            AccCalc.Own o = own(it, calc);
            Acc old = best.get(it.id());
            if (old == null || o.mp() > old.mp()) {
               best.put(it.id(), new Acc(it.id(), Data.name(it.id()), o.tier(), o.mp(), it.unit(), it.where(), it.recomb(), null));
            }
         }
      }
      List<Acc> out = new ArrayList<>(best.values());
      out.sort((a, b) -> Integer.compare(b.mp(), a.mp()));
      return out;
   }

   /** Was fehlt oder besser geht, je Reihe ein Vorschlag; mp = Zugewinn. Das Günstigste pro MP zuerst. */
   public static List<Acc> missing(Profiles.Prof p) {
      AccCalc calc = new AccCalc(AccBag.MARKET);
      List<AccCalc.Own> own = new ArrayList<>();
      Map<String, String> where = new HashMap<>();
      for (Profiles.PItem it : p.items()) {
         if (isAccessory(it.id())) {
            own.add(own(it, calc));
            where.putIfAbsent(it.id(), it.where());
         }
      }
      List<Acc> out = new ArrayList<>();
      for (AccCalc.Step s : calc.run(own).steps()) {
         String art = switch (s.kind()) {
            case FREE -> where.getOrDefault(s.id(), "");
            case NEW -> s.cost() == null ? AccText.how(s) : Fmt.tr("neu", "new");
            case UPGRADE, CHARGE -> "Upgrade";
            case RECOMB -> "Recomb";
         };
         out.add(new Acc(s.id(), s.name(), s.tier(), s.gain(), s.priced() ? s.cost().coins() : 0.0, art, s.kind() == AccCalc.Kind.RECOMB, s));
      }
      return out;
   }

   /** Günstigster Weg zu +goal MP: {gewonnene MP, Coins, Anzahl}. Je Reihe höchstens ein Kauf. */
   public static double[] plan(List<Acc> missing, int goal) {
      java.util.Set<String> done = new java.util.HashSet<>();
      double[] r = new double[3];
      for (Acc a : missing) {
         if (r[0] >= goal) {
            break;
         }
         if (a.step() != null && a.step().priced() && a.price() > 0.0 && done.add(a.step().family())) {
            r[0] += a.mp();
            r[1] += a.price();
            r[2]++;
         }
      }
      return r;
   }

   /** step = Vorschlag dazu, null = schon vorhanden */
   public record Acc(String id, String name, String tier, int mp, double price, String where, boolean recomb, AccCalc.Step step) {
      public double coinsPerMp() {
         return this.mp > 0 && this.price > 0.0 ? this.price / this.mp : Double.NaN;
      }
   }
}