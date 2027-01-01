package net.skynet.accessory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.skynet.common.JsonCfg;

/** config/skynet-accessories.json: Einstellungen und der gemerkte Inhalt der Accessory Bag je Spieler und Profil. */
public final class AccConfig {
   private static final JsonCfg<Data> FILE = new JsonCfg<>("skynet-accessories.json", Data.class, Data::new);
   public static Data D = new Data();

   private AccConfig() {
   }

   public static void load() {
      D = FILE.load();
      if (D.hidden == null) {
         D.hidden = new LinkedHashSet<>();
      }
      if (D.lastProfile == null) {
         D.lastProfile = new LinkedHashMap<>();
      }
      if (D.bags == null) {
         D.bags = new LinkedHashMap<>();
      }
      D.bags.values().removeIf(b -> b == null || b.content == null);
      for (Bag b : D.bags.values()) {
         b.content.values().removeIf(l -> l == null);
         b.content.values().forEach(l -> l.removeIf(p -> p == null || p.id == null || p.tier == null));
      }
   }

   public static void save() {
      AccBag.changed();
      FILE.save();
   }

   public static void flush() {
      FILE.flush();
   }

   public static final class Data {
      /** Fenster neben der Accessory Bag */
      public boolean bagPanel = true;
      /** Recombobulator als Upgrade vorschlagen */
      public boolean recombobulatorUpgrades = true;
      /** Teile in der Tasche markieren, die wegen einer besseren Stufe nichts zählen */
      public boolean markUselessPieces = true;
      /** per Rechtsklick ausgeblendet: Reihe, „r:ID“ (Recombobulator) oder „c:ID“ (Aufladen) */
      public Set<String> hidden = new LinkedHashSet<>();
      /** Spieler-UUID → zuletzt gespieltes Profil */
      public Map<String, String> lastProfile = new LinkedHashMap<>();
      /** Spieler-UUID/Profil → Inhalt der Tasche */
      public Map<String, Bag> bags = new LinkedHashMap<>();
   }

   public static final class Bag {
      public int pages = 1;
      public long at;
      /** Seite → Teile; eine noch nicht geöffnete Seite fehlt */
      public Map<Integer, List<Piece>> content = new TreeMap<>();

      public int read() {
         int n = 0;
         for (int p : this.content.keySet()) {
            n += p <= this.pages ? 1 : 0;
         }
         return n;
      }

      /** Erste Seite, die noch fehlt, 0 = alles gelesen. */
      public int missing() {
         for (int p = 1; p <= this.pages; p++) {
            if (!this.content.containsKey(p)) {
               return p;
            }
         }
         return 0;
      }
   }

   public static final class Piece {
      public String id;
      public String tier;
      public boolean recomb;
      public int mp;
      public int charge;

      public Piece() {
      }

      Piece(AccCalc.Own o) {
         this.id = o.id();
         this.tier = o.tier();
         this.recomb = o.recomb();
         this.mp = o.mp();
         this.charge = o.charge();
      }

      AccCalc.Own own() {
         return new AccCalc.Own(this.id, this.tier, this.recomb, this.mp, true, this.charge);
      }
   }

   static List<AccCalc.Own> pieces(Bag b) {
      List<AccCalc.Own> l = new ArrayList<>();
      if (b != null) {
         for (Map.Entry<Integer, List<Piece>> e : b.content.entrySet()) {
            if (e.getKey() <= b.pages) {
               e.getValue().forEach(p -> l.add(p.own()));
            }
         }
      }
      return l;
   }
}