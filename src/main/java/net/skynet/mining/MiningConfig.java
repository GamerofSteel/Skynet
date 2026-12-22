package net.skynet.mining;

import java.util.LinkedHashMap;
import java.util.Map;
import net.skynet.common.HudBox;
import net.skynet.common.JsonCfg;

/** config/skynet-mining.json */
public final class MiningConfig {
   private static final JsonCfg<Data> FILE = new JsonCfg<>("skynet-mining.json", Data.class, Data::new);
   public static Data D = new Data();

   private MiningConfig() {
   }

   public static void load() {
      D = FILE.load();
      if (D.drops == null) {
         D.drops = new java.util.LinkedHashMap<>();
      }
      if (D.hudPos == null) {
         D.hudPos = new HudBox.Pos();
      }
      if (D.corpses == null) {
         D.corpses = new LinkedHashMap<>();
      }
      if (D.corpseProfit == null) {
         D.corpseProfit = new LinkedHashMap<>();
      }
   }

   public static void save() {
      FILE.save();
   }

   public static void flush() {
      FILE.flush();
   }

   public static final class Data {
      /** Mining-Fenster anzeigen (in den Minen oder solange gesammelt wird) */
      public boolean hud = true;
      /** Nur Gemstones zählen (sonst auch Mithril, Glacite, Umber, Tungsten …) */
      public boolean gemstonesOnly = false;
      /** Powder/h aus der Tab-Liste */
      public boolean powder = true;
      /** Corpse-Loot (Glacite Mineshaft) auswerten */
      public boolean corpseTracker = true;
      /** Chat-Zusammenfassung nach jedem Corpse */
      public boolean corpseChat = true;
      /** Glacite Mineshaft: Fortschritt bis zum garantierten Schacht */
      public boolean mineshaftPity = true;
      /** Schlüssel-Kosten vom Corpse-Profit abziehen */
      public boolean corpseKeyCost = true;
      /** Inventar zusätzlich zu den Sacks zählen */
      public boolean inventory = true;
      /** Anzahl Top-Items im Fenster (0 = aus) */
      public int topItems = 5;
      /** Letzten Corpse im Fenster zeigen */
      public boolean showLastCorpse = true;
      /** Fenster ausblenden, solange die Session pausiert */
      public boolean hideIdle = false;
      /** Großer Titel, wenn ein Corpse geöffnet wurde */
      public boolean corpseTitle = true;
      /** Fossil Excavator: Chancen im Menue */
      public boolean fossilSolver = true;
      /** Corpses im Mineshaft markieren, sobald man sie sieht */
      public boolean corpseFinder = true;
      /** Orte der Commissions und Emissaries */
      public boolean commissionMarks = true;
      /** Teppiche in den Dwarven Mines markieren */
      public boolean carpets = true;
      /** Schatztruhen in den Crystal Hollows */
      public boolean chestFinder = true;
      public boolean keyDefaulted = false;
      public HudBox.Pos hudPos = new HudBox.Pos();
      /** Lebenszeit: Corpse-Typ → Anzahl / Profit */
      public Map<String, Long> corpses = new LinkedHashMap<>();
      public Map<String, Double> corpseProfit = new LinkedHashMap<>();
      /** Drop-Übersicht (RARE DROP! usw. in den Minen) */
      public Map<String, net.skynet.common.DropLog.Entry> drops = new LinkedHashMap<>();
   }
}
