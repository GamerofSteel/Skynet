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
      if (D.runs == null) {
         D.runs = new java.util.ArrayList<>();
      }
      D.runs.removeIf(r -> r == null || r.seen == null || r.won == null);
   }

   /** Superpairs-Run speichern (höchstens 2000, älteste fliegen raus). */
   public static void addRun(Run r) {
      D.runs.add(r);
      while (D.runs.size() > 2000) {
         D.runs.remove(0);
      }
      save();
   }

   /** Ein Superpairs-Run: Stufe, gefundene Paare, alle aufgedeckten Belohnungen, Item-IDs für Icons. */
   public static final class Run {
      public String tier = "";
      public long at;
      public java.util.List<String> won = new java.util.ArrayList<>();
      public java.util.List<String> seen = new java.util.ArrayList<>();
      public java.util.Map<String, String> ids = new java.util.HashMap<>();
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
      /** Superpairs-Runs für die Statistik im Experiments-Menü */
      public java.util.List<Run> runs = new java.util.ArrayList<>();
   }
}
