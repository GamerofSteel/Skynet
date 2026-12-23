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
      if (D.cakes == null) {
         D.cakes = new java.util.TreeSet<>();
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
      /** Drop-Animationen als GIF speichern (Ordner skynet-clips, /skynet clips) */
      public boolean dropClips = true;
      /** ab welcher Seltenheit (1 = Rare … 4 = RNGesus, 5 = Golden) */
      public int clipMinRank = 4;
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
      /** Rechnen in Eingabe-Schildern („3*64“, „1.5m+5%“), Enter schließt das Schild */
      public boolean signCalculator = true;
      /** Wardrobe: Hotbar-Tasten 1–9 ziehen das Outfit an */
      public boolean wardrobeKeys = true;
      /** Auktionshaus: fehlende New Year Cakes grün, vorhandene rot */
      public boolean cakeHelper = true;
      /** Jahre aus der Cake Bag */
      public java.util.TreeSet<Integer> cakes = new java.util.TreeSet<>();
      /** Amboss: passende Bücher im Inventar grün markieren */
      public boolean anvilHelper = true;
      /** Tooltip: „Starts in: 3d 2h“ zusätzlich als Uhrzeit */
      public boolean localTimes = true;
      /** Tooltip: Alter von Items, die beim Tragen reifen */
      public boolean evolvingItems = true;
      /** Chat: Anruf-Knopf nach einer Commission und bei schlechtem Empfang */
      public boolean callButtons = true;
      /** Galatea und Torrhus: versteckte Mobs (Hideonleaf, Invisibug, Blue Jay ...) */
      public boolean hiddenMobs = true;
      /** Lushlilac, Sea Lumies, Ruby Veilshroom, volle Bienennester */
      public boolean hiddenPlants = true;
      /** Sea Lumies erst ab so vielen in einem Block */
      public int seaLumiesMin = 3;
      /** Tempel auf Galatea und im Torrhus Canyon */
      public boolean templePuzzles = true;
      /** Galatea: Klicks im Menü Tune Frequency */
      public boolean tunerSolver = true;
      /** Bazaar: Strg+Klick auf Cancel Order kopiert die fehlende Menge */
      public boolean reorderCopy = true;
      /** Fairy Souls, Enigma Souls, Relikte als Wegpunkte */
      public boolean soulWaypoints = false;
      /** Profil/Art → gefundene Koordinaten */
      public java.util.Map<String, java.util.Set<String>> soulsFound = new java.util.HashMap<>();
      public boolean soulsImported = false;
      /** Rift: unsichtbare Wege im Mirrorverse */
      public boolean mirrorverse = true;
      /** Croesus: offene Läufe grün, angefangene gelb, leere dunkel */
      public boolean croesusHelper = true;
      /** Salvage: billige Dungeon-Items markieren */
      public boolean salvageHelper = true;
      /** Bits Shop: Coins je Bit im Tooltip */
      public boolean bitsValue = true;
      /** The End: Endermen stumm */
      public boolean muteEndermen = true;
      /** Hub, Karneval: gelbe Fische, Zombies nach Punkten, leuchtende Lampen */
      public boolean carnivalHelper = true;
      /** Rift: Effigies, die noch fehlen */
      public boolean effigies = true;
      /** Galatea, Torrhus, Safari: Funde am Boden */
      public boolean floorDrops = true;
      /** Great Spook: Rechenaufgaben lösen */
      public boolean quickMaths = true;
      /** Landepunkt von Etherwarp und Instant Transmission */
      public boolean teleportPreview = true;
      /** Ophelia, Booster Cookie: wertlose Dungeon-Funde markieren */
      public boolean sellHelper = true;
      /** Slayer: offene Level-Belohnungen markieren */
      public boolean slayerClaims = true;
      /** Galatea, Safari: Phantome stumm */
      public boolean mutePhantoms = true;
      /** Vorschau für Builder's Wand und Builder's Ruler */
      public boolean builderPreview = true;
      /** Blöcke, die Pickobulus trifft (wenn bereit) */
      public boolean pickobulusPreview = true;
      /** Koordinaten anderer Spieler im Chat für zwei Minuten anzeigen */
      public boolean chatWaypoints = true;
      /** eigene Wegpunkte je Insel */
      public java.util.List<Pins.Own> ownWaypoints = new java.util.ArrayList<>();
      /** Century Raffle: offene Aufgaben und Preise markieren */
      public boolean raffleHelper = true;
      /** Hunting Box: Attribute, die man sofort verbessern kann */
      public boolean huntingBox = true;
      /** Ender Nodes im End */
      public boolean enderNodes = true;
      /** Farming Islands: Trevors Tiere, Treasure Hunter, Hungry Hiker */
      public boolean barnHelper = true;
      /** Meldung, wenn ein Forge-Slot fertig ist (auf jeder Insel) */
      public boolean forgeReminder = true;
      /** Meldung, bevor Booster Cookie oder God Potion ablaufen */
      public boolean buffReminder = true;
      /** laufende Forge-Slots (Slot → Teil und Ende) */
      public java.util.Map<String, Reminders.Job> forgeJobs = new java.util.HashMap<>();
      public long cookieTold = 0L;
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
      /** Chat: „Autopet equipped your …“ ausblenden (das Pet-Fenster zeigt es) */
      public boolean hideAutopet = true;
      /** Chat: Zwischenschritte von Bazaar und Auktionshaus („Executing instant sell…“, „Putting goods in escrow…“) ausblenden */
      public boolean hideProgress = true;
      /** Chat: „Warping…“, „Sending to server …“ und die Profil-ID ausblenden */
      public boolean hideTravel = true;
      /** Chat: „Sweep Details“ beim Bäumefällen ausblenden */
      public boolean hideSweepDetails = false;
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
      /** Auktionen: Fenster neben Manage Auctions und Create BIN Auction, Hinweis beim Unterbieten */
      public boolean auctionPanel = true;
      public boolean auctionAlert = true;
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
