package net.skynet.fishing;

import java.util.LinkedHashMap;
import java.util.Map;
import net.skynet.common.HudBox;
import net.skynet.common.JsonCfg;

/** config/skynet-fishing.json */
public final class FishingConfig {
   private static final JsonCfg<Data> FILE = new JsonCfg<>("skynet-fishing.json", Data.class, Data::new);
   public static Data D = new Data();

   private FishingConfig() {
   }

   public static void load() {
      D = FILE.load();
      if (D.drops == null) {
         D.drops = new java.util.LinkedHashMap<>();
      }
      if (D.hudPos == null) {
         D.hudPos = new HudBox.Pos();
      }
      if (D.caught == null) {
         D.caught = new LinkedHashMap<>();
      }
      if (D.since == null) {
         D.since = new LinkedHashMap<>();
      }
      D.slotMinRarity = Math.max(0, Math.min(5, D.slotMinRarity));
      D.alertMinRarity = Math.max(0, Math.min(5, D.alertMinRarity));
      D.beamMinRarity = Math.max(0, Math.min(5, D.beamMinRarity));
      D.sinceMinRarity = Math.max(0, Math.min(5, D.sinceMinRarity));
      D.topCreatures = Math.max(0, Math.min(10, D.topCreatures));
   }

   public static void save() {
      FILE.save();
   }

   public static void flush() {
      FILE.flush();
   }

   public static final class Data {
      /** Fishing-Fenster (Catches/h, Since-Zähler, Bobber) */
      public boolean hud = true;
      /** Slot-Animation beim Fang seltener Sea Creatures */
      public boolean slot = true;
      /** Ab dieser Seltenheit gibt es die Slot-Animation (0 Common … 5 Mythic) */
      public int slotMinRarity = 3;
      /** Jackpot der Szene: true = wertvollster Drop der Kreatur, false = seltenster */
      public boolean jackpotValue = false;
      /** Großer Titel bei seltenen Fängen */
      public boolean rareAlert = true;
      /** Hinweis bei zu vielen eigenen Sea Creatures und bevor sie verschwinden */
      public boolean creatureAlerts = true;
      public int creatureCap = 10;
      /** Hotspots: Strahl, Bonus und Entfernung (mit Angel in der Hand) */
      public boolean hotspots = true;
      public int alertMinRarity = 4;
      /** Strahl + Linie zu seltenen Sea Creatures in der Nähe */
      public boolean rareBeam = true;
      public int beamMinRarity = 4;
      /** Ton, wenn der Bobber „!!!“ zeigt */
      public boolean bobberAlert = true;
      /** Seltene Fänge in den Party-Chat schreiben */
      public boolean partyShare = false;
      /** Töne der Slot-Animation */
      public boolean slotSound = true;
      /** „Fänge seit“-Liste im Fenster */
      public boolean showSince = true;
      /** Ab dieser Seltenheit in „Fänge seit“ (0 Common … 5 Mythic) */
      public int sinceMinRarity = 4;
      /** Anzahl Top-Fänge im Fenster (0 = aus) */
      public int topCreatures = 5;
      /** Bobber-Timer im Fenster */
      public boolean showBobber = true;
      /** Fenster ausblenden, solange nicht geangelt wird */
      public boolean hideIdle = false;
      public boolean keyDefaulted = false;
      public HudBox.Pos hudPos = new HudBox.Pos();
      /** Lebenszeit: Sea Creature → gefangen; Fänge seit dem letzten dieser Art */
      public Map<String, Long> caught = new LinkedHashMap<>();
      public Map<String, Long> since = new LinkedHashMap<>();
      public long total = 0L;
      public long doubleHooks = 0L;
      /** Drop-Übersicht (Sea-Creature-Drops, Treasure-Fänge) */
      public Map<String, net.skynet.common.DropLog.Entry> drops = new LinkedHashMap<>();
   }
}
