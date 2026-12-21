package net.skynet.qol;

import net.skynet.common.JsonCfg;

/** config/skynet-qol.json: Inventar- und Komfort-Funktionen. Alle public-Booleans erscheinen automatisch in SkyNet Settings. */
public final class QolConfig {
   private static final JsonCfg<Data> FILE = new JsonCfg<>("skynet-qol.json", Data.class, Data::new);
   public static Data D = new Data();

   private QolConfig() {
   }

   public static void load() {
      D = FILE.load();
      if (D == null) {
         D = new Data();
      }
      if (D.minionGen == null) {
         D.minionGen = new java.util.HashMap<>();
      }
      if (D.minionYield == null) {
         D.minionYield = new java.util.HashMap<>();
      }
      if (D.warpFavorites == null) {
         D.warpFavorites = new java.util.ArrayList<>();
      }
      if (D.minionEmptied == null) {
         D.minionEmptied = new java.util.HashMap<>();
      }
   }

   public static void save() {
      FILE.save();
   }

   public static void flush() {
      FILE.flush();
   }

   public static final class Data {
      /** Warp-Karte statt Hypixels Fast-Travel-Menü (/skynet warp und Taste gehen immer) */
      public boolean warpMenu = true;
      /** Favoriten der Warp-Karte (Ziel hinter /warp) */
      public java.util.List<String> warpFavorites = new java.util.ArrayList<>(java.util.List.of("is", "hub", "garden", "dungeon_hub"));
      /** Kristall-Leiste über und unter jedem SkyBlock-Menü (Skills, Collections, Pets, Wardrobe, Sacks, Accessories, Storage, Bazaar, AH, Crafting …) */
      public boolean quickNav = true;
      /** Untere Leiste (Auction House, Bazaar, Crafting, Island, Hub, Garden, Dungeon Hub) */
      public boolean quickNavBottom = true;
      /** Leuchtender Seltenheits-Hintergrund hinter jedem Item */
      public boolean rarityBackgrounds = true;
      /** Deckkraft des Seltenheits-Hintergrunds in Prozent */
      public int rarityOpacity = 70;
      /** Zahlen auf Slots: Pet-Level, Buch-Stufe, Skill-/Collection-Level, Minion-Stufe, HOTM-Perks */
      public boolean slotText = true;
      /** Gesamtwert von Kisten, Backpacks, Ender Chest und Vault */
      public boolean chestValue = true;
      /** Suche in jedem Menü (Strg+F oder Lupe) */
      public boolean inventorySearch = true;
      /** Taste über einem Item öffnet die Wiki-Seite */
      public boolean wikiLookup = true;
      /** Eigene Lebens-, Mana-, Defense-Leisten statt Herzen und Aktionsleisten-Text */
      public boolean statusBars = true;
      /** Zahlen auf den Leisten */
      public boolean statusBarText = true;
      /** Fetchur-Rätsel lösen (Dwarven Mines) */
      public boolean fetchurSolver = true;
      /** Puzzler-Pfeile lösen und Zielblock markieren */
      public boolean puzzlerSolver = true;
      /** Fertige Commissions im Menü grün markieren */
      public boolean commissionHighlight = true;
      /** Warnung, wenn der Köcher fast leer ist */
      public boolean quiverWarning = true;
      /** Item-Zeiten (Ability-Cooldowns) als Balken auf dem Slot */
      public boolean itemCooldowns = true;
      /** Chat: „This ability is on cooldown“ / „No more charges“ ausblenden (Cooldown steht schon auf dem Slot) */
      public boolean hideAbilityCooldown = true;
      /** Chat: Kill-Combo-Meldungen ausblenden */
      public boolean hideKillCombo = true;
      /** Chat: „No … Slayer Boss found!“ und „Removed N Bloodfrenzy!“ ausblenden */
      public boolean hideSlayerSpam = true;
      /** Chat: Heil-Meldungen ausblenden */
      public boolean hideHealMessages = true;
      /** Chat: Treffer-Meldungen von Implosion, Molten Wave und Spirit Sceptre ausblenden */
      public boolean hideAbilityDamage = true;
      /** Chat: „There are blocks in the way!“ ausblenden */
      public boolean hideBlocksInTheWay = true;
      /** Chat: Teleport-Pad-Meldungen ausblenden */
      public boolean hideTeleportPad = true;
      /** Chat: tägliche Sky-Mall-, Lottery- und Beekeeper-Buff-Meldungen ausblenden */
      public boolean hideDailyBuffs = false;
      /** Chat: Stash-Erinnerung als eine klickbare Zeile statt sieben */
      public boolean compactStash = true;
      /** Drill-Fuel als Balken auf dem Drill (Hotbar und Menüs) */
      public boolean drillFuel = true;
      /** Schadenszahlen kompakt (12.3M), kritische Treffer im Kristall-Verlauf */
      public boolean compactDamage = true;
      /** Schadenszahlen ganz ausblenden */
      public boolean hideDamage = false;
      /** Tooltip: fehlende und ausbaubare Verzauberungen (Shift = Liste) */
      public boolean missingEnchants = true;
      /** Rechtsklick im Chat kopiert die Nachricht (mit Shift nur die Zeile) */
      public boolean copyChat = true;
      /** Liste der aufgesammelten Items */
      public boolean pickupLog = true;
      /** Minion-Menü: Wert, Hopper und Coins pro Tag */
      public boolean minionPanel = true;
      /** Minion-Standort → zuletzt geleert */
      public java.util.Map<String, Long> minionEmptied = new java.util.HashMap<>();
      /** Minion-Standort → {Resources Generated, Zeitpunkt} beim ersten Öffnen (Messbasis) */
      public java.util.Map<String, double[]> minionGen = new java.util.HashMap<>();
      /** Minion-Art → gemessene Ressourcen je Ernte (2 Aktionen), für die Schätzung beim ersten Öffnen */
      public java.util.Map<String, Double> minionYield = new java.util.HashMap<>();
      /** Tooltip: Dungeon-Qualität und Floor */
      public boolean dungeonQuality = true;
      /** Tooltip: Fortschritt von Expertise, Compact, Cultivating, Champion … */
      public boolean stackingEnchants = true;
      /** Tooltip: wann das Item erhalten wurde */
      public boolean obtainedDate = true;
      /** Storage: Maus über Backpack/Ender-Chest-Seite zeigt den Inhalt */
      public boolean storagePreview = true;
      /** Tooltip: Inhalt von Personal Compactor/Deletor */
      public boolean compactorPreview = true;
      /** Tooltip: deckender Hintergrund, damit der Text auch mit durchsichtigen Texture-Packs lesbar bleibt */
      public boolean solidTooltips = true;
      /** Versatz, Größe und Schalter der Overlays ohne eigene Position (/skynet overlay) */
      public java.util.Map<String, net.skynet.common.Overlays.Shift> overlays = new java.util.LinkedHashMap<>();
      /** Slot-Lock: L über einem Inventar-Slot sperrt ihn (kein Klicken, Tauschen, Droppen) */
      public boolean slotLock = true;
      public java.util.List<Integer> lockedSlots = new java.util.ArrayList<>();
      /** Aktuelles Pet links neben der Hotbar (Kopf, Level, XP) */
      public boolean petDisplay = true;
      public String petName = "";
      public int petLevel = -1;
      public int petProgress = -1;
      public int petColor = -1;
      /** Pet-Name → Kopf-Textur (Base64), bleibt über Neustarts. */
      public java.util.Map<String, String> petSkins = new java.util.HashMap<>();
      /** Letzter bekannter Vitality-Wert (Tab-Liste / Profil-Menü), -1 = unbekannt. */
      public int vitality = -1;
   }
}
