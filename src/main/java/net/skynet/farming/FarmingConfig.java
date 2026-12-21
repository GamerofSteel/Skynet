package net.skynet.farming;

import net.skynet.common.HudBox;
import net.skynet.common.JsonCfg;

/** config/skynet-farming.json */
public final class FarmingConfig {
   private static final JsonCfg<Data> FILE = new JsonCfg<>("skynet-farming.json", Data.class, Data::new);
   public static Data D = new Data();

   private FarmingConfig() {
   }

   public static void load() {
      D = FILE.load();
      if (D.drops == null) {
         D.drops = new java.util.LinkedHashMap<>();
      }
      if (D.gardenPos == null) {
         D.gardenPos = new HudBox.Pos();
      }
      if (D.hudPos == null) {
         D.hudPos = new HudBox.Pos();
      }
   }

   public static void save() {
      FILE.save();
   }

   public static void flush() {
      FILE.flush();
   }

   public static final class Data {
      /** Farming-Fenster (im Garden oder solange geerntet wird) */
      public boolean hud = true;
      /** Lichtsäule über jedem Pest */
      public boolean pestBeam = true;
      /** Linie vom Fadenkreuz zu jedem Pest (wie bei Minibossen) */
      public boolean pestTracer = true;
      /** Schild mit Name und Entfernung über dem Pest */
      public boolean pestLabels = true;
      /** Nicht geladene Pests: Strahl zur Mitte des befallenen Plots */
      public boolean plotBeam = true;
      /** Großer Titel + Ton, wenn ein Pest erscheint */
      public boolean pestAlert = true;
      /** Inventar zusätzlich zu den Sacks zählen */
      public boolean inventory = true;
      /** Anzahl Top-Items im Fenster (0 = aus) */
      public int topItems = 5;
      /** Ton beim Pest-Spawn (Titel = pestAlert) */
      public boolean pestSound = true;
      /** Pest-Zeile (lebende Pests, Plots, nächster) im Fenster */
      public boolean pestLine = true;
      /** Strahlen zu Pests: der nächste bekommt Linie + Strahl, bis zu so vielen einen Strahl (1–3) */
      public int maxBeams = 2;
      /** Skyblockers Farming-HUD ausschalten (SkyNet zeigt das eigene Fenster) */
      public boolean hideSkyblockerHud = true;
      /** Fenster ausblenden, solange die Session pausiert */
      public boolean hideIdle = false;
      public boolean keyDefaulted = false;
      public HudBox.Pos hudPos = new HudBox.Pos();
      /** Garden-Fenster: Visitors, Composter, Jacob */
      public boolean gardenHud = true;
      /** Kosten, Gewinn und Coins pro Copper neben dem Visitor-Menü */
      public boolean visitorProfit = true;
      /** Titel + Ton: neuer Visitor, Warteschlange voll */
      public boolean visitorAlert = true;
      /** Titel + Ton, wenn der Composter steht */
      public boolean composterAlert = true;
      /** Benötigte Items aller Visitors im Garden-Fenster */
      public boolean shoppingList = true;
      public HudBox.Pos gardenPos = new HudBox.Pos();
      public long pestsSeen = 0L;
      /** Drop-Übersicht (Pest-Drops usw. im Garden) */
      public java.util.Map<String, net.skynet.common.DropLog.Entry> drops = new java.util.LinkedHashMap<>();
   }
}
