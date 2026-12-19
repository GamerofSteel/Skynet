package net.skynet.foraging;

import net.skynet.common.HudBox;
import net.skynet.common.JsonCfg;

/** config/skynet-foraging.json */
public final class ForagingConfig {
   private static final JsonCfg<Data> FILE = new JsonCfg<>("skynet-foraging.json", Data.class, Data::new);
   public static Data D = new Data();

   private ForagingConfig() {
   }

   public static void load() {
      D = FILE.load();
      if (D.drops == null) {
         D.drops = new java.util.LinkedHashMap<>();
      }
      if (D.hudPos == null) {
         D.hudPos = new HudBox.Pos();
      }
      D.previewOpacity = Math.max(10, Math.min(100, D.previewOpacity));
      D.bestOpacity = Math.max(10, Math.min(100, D.bestOpacity));
      D.solverSteps = Math.max(1, Math.min(3, D.solverSteps));
   }

   public static void save() {
      FILE.save();
   }

   public static void flush() {
      FILE.flush();
   }

   public static final class Data {
      /** Alle Stämme markieren, die der anvisierte Schlag mitnimmt */
      public boolean sweepPreview = true;
      /** Dasselbe für die geworfene Axt, wenn kein Block in Reichweite ist */
      public boolean throwPreview = true;
      /** Block in Reichweite hervorheben, der am meisten bringt */
      public boolean bestBlock = true;
      /** Baumsolver: Reihenfolge für den ganzen Baum */
      public boolean treeSolver = false;
      /** So viele nächste Schläge zeigt der Solver */
      public int solverSteps = 3;
      public boolean blockLabels = true;
      /** Markierungen auch durch Blätter und Blöcke */
      public boolean seeThrough = true;
      public boolean onlyWithAxe = true;
      public int previewOpacity = 35;
      public int bestOpacity = 60;
      /** Farben 0xRRGGBB (Auswahl im Foraging-Menü) */
      public int previewColor = 0x40C4FF;
      public int bestColor = 0xFFD23F;
      /** Sweep von Hand, 0 = aus der Tab-Liste */
      public int manualSweep = 0;
      public boolean hud = true;
      public boolean inventory = true;
      public int topItems = 5;
      /** Fenster weg, wenn kein Stamm mehr fällt */
      public boolean autoHide = true;
      public HudBox.Pos hudPos = new HudBox.Pos();
      public long treesFelled = 0L;
      /** Abzug für geworfene Äxte in %, aus dem Chat gelernt */
      public int throwPenalty = 50;
      public java.util.Map<String, net.skynet.common.DropLog.Entry> drops = new java.util.LinkedHashMap<>();
   }
}
