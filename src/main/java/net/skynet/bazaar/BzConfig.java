package net.skynet.bazaar;

import java.util.ArrayList;
import java.util.List;
import net.skynet.common.HudBox;
import net.skynet.common.JsonCfg;

/** config/skynet-bazaar.json (Optionen) und config/skynet-bazaar-orders.json (gemerkte Orders, Steuer, Befehl). */
public final class BzConfig {
   private static final JsonCfg<Data> FILE = new JsonCfg<>("skynet-bazaar.json", Data.class, Data::new);
   private static final JsonCfg<State> STATE = new JsonCfg<>("skynet-bazaar-orders.json", State.class, State::new);
   public static Data D = new Data();
   public static State S = new State();

   private BzConfig() {
   }

   public static void load() {
      D = FILE.load();
      if (D.hudPos == null) {
         D.hudPos = new HudBox.Pos();
      }
      S = STATE.load();
      if (S.orders == null) {
         S.orders = new ArrayList<>();
      }
      S.orders.removeIf(o -> o == null || o.name == null || o.amount <= 0);
      if (!(S.tax >= 0.0 && S.tax < 0.1)) {
         S.tax = 0.0125;
      }
      if (S.cmd == null || S.cmd.isBlank()) {
         S.cmd = State.DEFAULT_CMD;
      }
   }

   public static void save() {
      FILE.save();
   }

   public static void saveState() {
      STATE.save();
   }

   public static void flush() {
      FILE.flush();
      STATE.flush();
   }

   public static final class Data {
      /** Overlay anzeigen */
      public boolean hud = true;
      /** Top-3-Flips im Overlay */
      public boolean showFlips = true;
      /** Overlay auch ohne offene Orders zeigen */
      public boolean showWhenEmpty = true;
      /** Nur eine Zeile je Order */
      public boolean compact = false;
      /** Orders der Co-op-Mitglieder mit anzeigen */
      public boolean showCoop = false;
      /** Meldung, wenn jemand unter- oder überbietet */
      public boolean undercutAlert = true;
      /** Großer Titel bei der Meldung */
      public boolean alertTitle = true;
      /** Ton bei Meldungen */
      public boolean alertSound = true;
      /** Rahmen um die Orders im Bazaar-Menü */
      public boolean highlight = true;
      /** Höchstens so viele Orders im Overlay */
      public int maxOrders = 4;
      /** Budget in Millionen für die Flip-Rangliste */
      public int flipBudget = 50;
      public HudBox.Pos hudPos = new HudBox.Pos();
   }

   public static final class State {
      static final String DEFAULT_CMD = "managebazaarorders";
      public List<Order> orders = new ArrayList<>();
      /** Verkaufssteuer, aus den eigenen „Claimed“-Zeilen gelernt */
      public double tax = 0.0125;
      public boolean taxLearned = false;
      public String cmd = DEFAULT_CMD;
      /** Server kennt den Befehl nicht → über /bz gehen */
      public boolean cmdBad = false;
      public long menuSeen = 0L;
   }
}
