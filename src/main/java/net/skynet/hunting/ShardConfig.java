package net.skynet.hunting;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.skynet.common.HudBox;
import net.skynet.common.JsonCfg;
import net.skynet.common.Look;

/** config/skynet-hunting.json: Einstellungen und die gemerkten Attribute je Spieler und Profil. Icons liegen in einer eigenen Datei. */
public final class ShardConfig {
   private static final JsonCfg<Data> FILE = new JsonCfg<>("skynet-hunting.json", Data.class, Data::new);
   private static final JsonCfg<Icons> ICONS = new JsonCfg<>("skynet-hunting-icons.json", Icons.class, Icons::new);
   public static Data D = new Data();
   static Icons I = new Icons();

   private ShardConfig() {
   }

   public static void load() {
      D = FILE.load();
      I = ICONS.load();
      if (I.looks == null) {
         I.looks = new LinkedHashMap<>();
      }
      I.looks.values().removeIf(l -> l == null);
      if (I.effects == null) {
         I.effects = new LinkedHashMap<>();
      }
      I.effects.values().removeIf(e -> e == null);
      if (D.hudPos == null) {
         D.hudPos = new HudBox.Pos();
      }
      if (D.hidden == null) {
         D.hidden = new LinkedHashSet<>();
      }
      if (D.pinned == null) {
         D.pinned = new LinkedHashSet<>();
      }
      if (D.states == null) {
         D.states = new LinkedHashMap<>();
      }
      D.states.values().removeIf(s -> s == null || s.atts == null);
      for (State s : D.states.values()) {
         s.atts.values().removeIf(a -> a == null);
         s.atts.values().forEach(a -> a.req = a.req == null ? "" : a.req);
         if (s.read == null) {
            s.read = new TreeSet<>();
         }
      }
   }

   public static void save() {
      ShardBook.changed();
      FILE.save();
   }

   static void saveIcons() {
      ICONS.save();
   }

   public static void flush() {
      FILE.flush();
      ICONS.flush();
   }

   public static final class Data {
      /** Fenster neben Attribute Menu und Hunting Box */
      public boolean menuPanel = true;
      /** mit Kauf-Orders rechnen statt mit Sofortkauf */
      public boolean buyOrderPrices = false;
      /** nach den Kosten bis Stufe 10 sortieren statt nach der nächsten Stufe */
      public boolean sortByLevelTen = false;
      /** im Attribute Menu markieren, was sofort aufsteigen kann */
      public boolean markReady = true;
      /** in der Hunting Box markieren, was das Attribut nicht mehr braucht */
      public boolean markSpareShards = true;
      /** Session-Fenster beim Jagen: Shards und Coins pro Stunde, Weg zur nächsten Stufe */
      public boolean hud = true;
      /** Session-Fenster auch während einer Slayer-Quest; gezählt wird immer */
      public boolean hudDuringSlayer = false;
      /** so viele Shards im Session-Fenster */
      public int topShards = 5;
      public HudBox.Pos hudPos = new HudBox.Pos();
      /** Meldung im Chat, sobald ein Fang für die nächste Stufe reicht */
      public boolean readyMessage = true;
      /** ausgeblendete und angeheftete Fähigkeiten */
      public Set<String> hidden = new LinkedHashSet<>();
      public Set<String> pinned = new LinkedHashSet<>();
      /** Spieler-UUID/Profil → Stand */
      public Map<String, State> states = new LinkedHashMap<>();
   }

   public static final class State {
      /** Seiten des Attribute Menu und welche davon gelesen sind */
      public int pages;
      public Set<Integer> read = new TreeSet<>();
      /** einmal alle Seiten gelesen: was nicht dabei war, ist noch gesperrt */
      public boolean complete;
      /** Hunting Box gelesen; nach einer Fusion stimmt ihr Inhalt nicht mehr */
      public boolean box;
      /** Fähigkeit → Stand */
      public Map<String, Att> atts = new LinkedHashMap<>();

      /** Erste Seite, die noch fehlt, 0 = alles gelesen. */
      public int missing() {
         for (int p = 1; p <= Math.max(1, this.pages); p++) {
            if (!this.read.contains(p)) {
               return p;
            }
         }
         return 0;
      }
   }

   public static final class Att {
      public int level;
      /** Shards bis zur nächsten Stufe, -1 = unbekannt */
      public int left = -1;
      /** in der Hunting Box */
      public int own;
      /** „Requires …“ aus dem Menü, leer = frei */
      public String req = "";
   }

   static final class Icons {
      public Map<String, Look> looks = new LinkedHashMap<>();
      /** Fähigkeit → was sie bewirkt, so wie es zuletzt im Menü stand */
      public Map<String, String> effects = new LinkedHashMap<>();
   }
}