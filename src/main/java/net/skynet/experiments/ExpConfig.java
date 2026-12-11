package net.skynet.experiments;

import net.skynet.common.JsonCfg;

/** config/skynet-experiments.json */
public final class ExpConfig {
   private static final JsonCfg<Data> FILE = new JsonCfg<>("skynet-experiments.json", Data.class, Data::new);
   public static Data D = new Data();

   private ExpConfig() {
   }

   public static void load() {
      D = FILE.load();
   }

   public static void save() {
      FILE.save();
   }

   public static void flush() {
      FILE.flush();
   }

   public static final class Data {
      /** Chronomatron: Reihenfolge merken, nächsten Slot markieren */
      public boolean chronomatron = true;
      /** Ultrasequencer: Zahlen merken, Reihenfolge anzeigen */
      public boolean ultrasequencer = true;
      /** Superpairs: aufgedeckte Items merken und Paare markieren */
      public boolean superpairs = true;
      /** Wie viele kommende Klicks markiert werden (1–3) */
      public int lookahead = 2;
      /** Ton beim richtigen Zeitpunkt zum Klicken */
      public boolean sounds = true;
   }
}
