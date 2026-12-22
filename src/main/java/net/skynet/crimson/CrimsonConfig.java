package net.skynet.crimson;

import java.util.LinkedHashMap;
import java.util.Map;
import net.skynet.common.HudBox;
import net.skynet.common.JsonCfg;

/** config/skynet-crimson.json */
public final class CrimsonConfig {
   private static final JsonCfg<Data> FILE = new JsonCfg<>("skynet-crimson.json", Data.class, Data::new);
   public static Data D = new Data();

   private CrimsonConfig() {
   }

   public static void load() {
      D = FILE.load();
      if (D.hudPos == null) {
         D.hudPos = new HudBox.Pos();
      }
      if (D.best == null) {
         D.best = new LinkedHashMap<>();
      }
      if (D.trophy == null) {
         D.trophy = new LinkedHashMap<>();
      }
   }

   public static void save() {
      FILE.save();
   }

   public static void flush() {
      FILE.flush();
   }

   public static final class Data {
      /** Fenster auf der Crimson Isle: Kuudra-Splits, Ashfang, Trophy Fish */
      public boolean hud = true;
      /** Zeiten je Kuudra-Phase mit Bestzeit */
      public boolean kuudraSplits = true;
      /** Zusammenfassung im Chat nach jedem Run */
      public boolean kuudraSummary = true;
      /** Kosten des Kuudra-Schlüssels und Gewinn neben der Paid Chest */
      public boolean kuudraChest = true;
      /** Kuudra in der Welt: Supplies, Fuel, Ballista, Safe Spots, Perlenziele, Kuudra */
      public boolean kuudraMarks = true;
      /** Kuudra: Warnung bei gefährlichem Boden und wenig Arrow Poison */
      public boolean kuudraWarnings = true;
      /** Dojo: Hilfen in allen sieben Prüfungen */
      public boolean dojoHelper = true;
      /** Dojo-Menü: Punkte, Gürtel, was als Nächstes am meisten bringt */
      public boolean dojoPoints = true;
      /** Ashfang: Zeit bis die Orbs zurückkommen */
      public boolean ashfangTimer = true;
      /** Trophy Fish: Session, Stufen, was noch fehlt */
      public boolean trophyFish = true;
      public HudBox.Pos hudPos = new HudBox.Pos();
      /** "T5/Supplies" → Bestzeit in ms */
      public Map<String, Long> best = new LinkedHashMap<>();
      /** Fisch → {Bronze, Silber, Gold, Diamant} */
      public Map<String, int[]> trophy = new LinkedHashMap<>();
   }
}
