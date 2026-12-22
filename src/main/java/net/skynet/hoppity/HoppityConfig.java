package net.skynet.hoppity;

import java.util.HashMap;
import java.util.Map;
import net.skynet.common.HudBox;
import net.skynet.common.JsonCfg;

/** config/skynet-hoppity.json */
public final class HoppityConfig {
   private static final JsonCfg<Data> FILE = new JsonCfg<>("skynet-hoppity.json", Data.class, Data::new);
   public static Data D = new Data();

   private HoppityConfig() {
   }

   public static void load() {
      D = FILE.load();
      if (D.hudPos == null) {
         D.hudPos = new HudBox.Pos();
      }
      if (D.riftPos == null) {
         D.riftPos = new HudBox.Pos();
      }
      if (D.found == null) {
         D.found = new HashMap<>();
      }
   }

   public static void save() {
      FILE.save();
   }

   public static void flush() {
      FILE.flush();
   }

   public static final class Data {
      /** Fenster während Hoppity's Hunt: welche Eier offen sind, wann das nächste kommt */
      public boolean hud = true;
      /** Fenster ausblenden, solange alle Eier gefunden sind */
      public boolean hideWhenDone = false;
      /** Leiser Ton, wenn ein neues Ei erscheint */
      public boolean eggSound = true;
      /** Chocolate Factory im Fenster: Schokolade/s und Time Tower */
      public boolean chocolateFactory = true;
      /** Chocolate Factory: bestes Upgrade, Amortisation, streunende Hasen */
      public boolean factoryHelper = true;
      /** Ton, wenn ein streunender Hase auftaucht */
      public boolean straySound = true;
      /** Nachricht, wenn der Time Tower abgelaufen ist */
      public boolean towerReminder = true;
      /** Eier in der Welt markieren, die heute noch fehlen */
      public boolean eggMarks = true;
      /** Rift: Restzeit und Motes */
      public boolean riftHud = true;
      /** Rift: Warnung bei 60 und 20 Sekunden */
      public boolean riftWarning = true;
      public HudBox.Pos hudPos = new HudBox.Pos();
      public HudBox.Pos riftPos = new HudBox.Pos();
      /** Ei → Zeitpunkt des letzten Funds */
      public Map<String, Long> found = new HashMap<>();
      public double chocolate = 0.0;
      public double perSecond = 0.0;
      public long factoryAt = 0L;
      public int towerCharges = -1;
      public int towerMax = 3;
      public long towerNext = 0L;
      public long towerUntil = 0L;
   }
}
