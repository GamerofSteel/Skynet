package net.skynet.experiments;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.Fmt;
import net.skynet.Safe;
import net.skynet.common.Fx;
import net.skynet.common.Slots;
import net.skynet.common.Theme;

/**
 * Solver für den Experimentation Table: Chronomatron, Ultrasequencer, Superpairs.
 * Die Mod klickt nie selbst – sie zeigt nur, welcher Slot als Nächstes dran ist.
 *
 * Ausgewertet wird nach jedem Slot-Paket (changed) und in jedem Tick. Slot 49 sagt, ob gerade gezeigt oder geklickt wird,
 * Slot 4 die Runde. Was der Server geschickt hat, steht danach in config/skynet-experiments-log.txt (ExpLog).
 */
public final class Experiments {
   enum Kind { NONE, CHRONO, ULTRA, PAIRS }

   /** SHOW: das Muster wird gezeigt, CLICK: die Zeit läuft. */
   enum Phase { NONE, SHOW, CLICK }

   private static final int FROM = 9;
   private static final int TO = 45; // Spielfeld: Reihe 2 bis 5
   /** „Chronomatron (Metaphysical)“. Die Menüs davor („… ➜ Stakes“) und danach („Superpairs Rewards“) sind keine Spiele. */
   private static final Pattern GAME = Pattern.compile("^(Chronomatron|Ultrasequencer|Superpairs)\\b(?!.*(?:➜|Stakes|Rewards))");
   private static final Pattern TABLE = Pattern.compile("(?i)chronomatron|ultrasequencer|superpairs|experiment");
   private static final Pattern ROUND = Pattern.compile("^Round: ?(\\d{1,3})");
   private static final Pattern NUMBER = Pattern.compile("^\\d{1,3}$");
   private static final Pattern ENCHANT = Pattern.compile("^[A-Z][A-Za-z'\\- ]+ (?:[IVX]+|\\d+)$");
   private static final String[] BLOCKS = {"_glazed_terracotta", "_terracotta", "_stained_glass", "_concrete", "_wool"};
   private static final int[] FILL = {0x8000FF55, 0x80FFD700, 0x60FF8800};
   private static final int[] FRAME = {0xFF00FF55, 0xFFFFD700, 0xFFFF8800};

   /** Die Kiste, wie der Server sie geschickt hat. Im Fenster verschiebt das Spiel beim Klicken schon vorher Items. */
   private static final ItemStack[] NOW = new ItemStack[54];
   /** false: die Pakete kommen nicht an (Mixin fehlt), dann zählt doch das Fenster */
   private static boolean hooked = false;

   private static Kind kind = Kind.NONE;
   private static AbstractContainerScreen<?> screen;
   private static String title = "";
   private static Phase phase = Phase.NONE;
   private static int round = -1;
   /** Die Runde hat begonnen, aber die Zeit läuft noch nicht. */
   private static boolean fresh = true;
   /** Richtige Klicks und alle Klicks in dieser Runde */
   static int clickIdx = 0;
   private static int clicks = 0;
   // Chronomatron: Farben der vorigen Runde, in dieser Runde gezeigte und daraus das Muster
   private static final List<String> PREV = new ArrayList<>();
   private static final List<String> SHOWN = new ArrayList<>();
   private static final List<String> SEQ = new ArrayList<>();
   /** Beim ersten Klick einer Runde stimmten Rundenzahl und Zahl der Farben überein */
   private static boolean exact = false;
   private static final Set<String> LIT = new HashSet<>();
   /** Geklickte Farben, deren Aufleuchten noch kommt */
   private static final Set<String> ECHO = new HashSet<>();
   private static final String[] COLOR = new String[TO];
   // Ultrasequencer: Zahl → Slot
   private static final Map<Integer, Integer> ORDER = new HashMap<>();
   /** Die Zahlen stehen im Namen. Sonst zählt die Anzahl der Items. */
   private static boolean named = false;
   // Superpairs: Slot → aufgedecktes Item
   private static final Map<Integer, ItemStack> SEEN = new HashMap<>();
   private static final Map<Integer, String> SEEN_NAME = new HashMap<>();
   // Superpairs-Statistik des laufenden Runs: Stufe, gewonnene (gleichzeitig offene Paare) und gesehene Belohnungen
   private static String pairsTier = "";
   private static final LinkedHashSet<String> RUN_WON = new LinkedHashSet<>();
   private static final LinkedHashSet<String> RUN_SEEN = new LinkedHashSet<>();
   private static final Map<String, String> RUN_IDS = new HashMap<>();

   private Experiments() {
   }

   static Kind kindOf(String title) {
      Matcher m = GAME.matcher(title);
      if (!m.find()) {
         return Kind.NONE;
      }
      return switch (m.group(1)) {
         case "Chronomatron" -> Kind.CHRONO;
         case "Ultrasequencer" -> Kind.ULTRA;
         default -> Kind.PAIRS;
      };
   }

   private static void reset() {
      java.util.Arrays.fill(NOW, ItemStack.EMPTY);
      phase = Phase.NONE;
      round = -1;
      fresh = true;
      clickIdx = 0;
      clicks = 0;
      PREV.clear();
      SHOWN.clear();
      SEQ.clear();
      exact = false;
      LIT.clear();
      ECHO.clear();
      java.util.Arrays.fill(COLOR, null);
      ORDER.clear();
      named = false;
      SEEN.clear();
      SEEN_NAME.clear();
   }

   static String id(ItemStack st) {
      return st.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
   }

   static String name(ItemStack st) {
      return st.isEmpty() ? "" : Theme.strip(st.getHoverName().getString()).trim();
   }

   private static boolean pane(ItemStack st) {
      return id(st).endsWith("stained_glass_pane") || id(st).equals("glass_pane");
   }

   /** Superpairs: noch zugedeckt. Verdeckte Karten sind Glasblöcke mit dem Namen „?“, der Rand sind Scheiben. */
   static boolean covered(ItemStack st) {
      return st.isEmpty() || pane(st) || id(st).endsWith("stained_glass") || name(st).equals("?");
   }

   /** Name der Belohnung. Bücher heißen alle „Enchanted Book“, die Verzauberung steht in der Beschreibung. */
   static String label(String name, List<String> lore) {
      if (name.equals("Enchanted Book")) {
         for (String l : lore) {
            if (ENCHANT.matcher(l.trim()).matches()) {
               return l.trim();
            }
         }
      }
      return name;
   }

   private static String label(ItemStack st) {
      return label(name(st), net.skynet.qol.Gui.lore(st));
   }

   // ---------------------------------------------------------------- Auslöser

   public static void tick(Minecraft mc) {
      AbstractContainerScreen<?> s = mc.gui.screen() instanceof AbstractContainerScreen<?> a ? a : null;
      if (s != screen) {
         String t = s == null ? "" : Theme.strip(s.getTitle().getString()).trim();
         Kind k = s != null && s.getMenu().slots.size() >= NOW.length ? kindOf(t) : Kind.NONE;
         if (k == Kind.NONE || !t.equals(title)) { // gleicher Titel direkt danach: der Server hat das Fenster nur neu geöffnet
            if (kind != Kind.NONE) {
               finishRun();
               ExpLog.close();
            }
            if (k != Kind.NONE) {
               reset();
               int a = t.indexOf('('), b = t.lastIndexOf(')');
               pairsTier = b > a ? t.substring(a + 1, b).trim() : "?";
               ExpLog.open(k.name(), t);
            } else if (TABLE.matcher(t).find()) {
               ExpLog.other(t);
            }
         }
         screen = s;
         title = t;
         kind = k;
         if (k != Kind.NONE) {
            load(-1);
         }
      }
      if (kind != Kind.NONE) {
         if (!hooked) {
            load(-1);
         }
         update();
      }
   }

   /** Der Server hat einen Slot geschickt, -1 = alle (ContainerPacketMixin). Hängt das Netz, kommen mehrere Farben in einem Tick. */
   public static void changed(int containerId, int slot) {
      hooked = true;
      if (kind != Kind.NONE && slot < NOW.length && screen.getMenu().containerId == containerId && Minecraft.getInstance().gui.screen() == screen) {
         Safe.run("experiments slots", () -> {
            load(slot);
            update();
         });
      }
   }

   private static void load(int slot) {
      List<Slot> slots = screen.getMenu().slots;
      for (int i = Math.max(0, slot); i < (slot < 0 ? NOW.length : slot + 1); i++) {
         NOW[i] = slots.get(i).getItem().copy(); // Kopie: ein Klick leert den Stapel selbst
      }
   }

   /** Ein Klick geht an den Server (ContainerClickMixin). */
   public static void clicked(int containerId, int slot) {
      if (kind != Kind.NONE && screen != null && screen.getMenu().containerId == containerId && slot >= FROM && slot < TO) {
         Safe.run("experiments click", () -> click(slot));
      }
   }

   private static void update() {
      ExpLog.slots(NOW);
      if (kind == Kind.PAIRS) {
         pairs();
         return;
      }
      Matcher m = ROUND.matcher(name(NOW[4]));
      int r = m.find() ? Integer.parseInt(m.group(1)) : -1;
      if (r > 0 && r != round) {
         // Slot 4 kommt im Paket-Strom vor dem Spielfeld und vor Slot 49: Die erste Farbe kann schon da sein, bevor dort „Remember“ steht
         boolean next = round > 0 && r > round && phase == Phase.CLICK && !fresh;
         round = r;
         if (next) {
            newRound();
         }
      }
      Phase p = phaseOf(NOW[49]);
      if (p != phase) {
         phase = p;
         if (p == Phase.SHOW && !fresh) {
            newRound();
         } else if (p == Phase.CLICK) {
            fresh = false;
            clickIdx = 0;
            clicks = 0;
            ECHO.clear();
            solve();
            if (ExpConfig.D.sounds && (kind == Kind.CHRONO ? ExpConfig.D.chronomatron : ExpConfig.D.ultrasequencer)) {
               Fx.sound("block.note_block.hat", 1.6F, 0.6F);
            }
         }
         ExpLog.note(p + ", round " + round);
      }
      if (kind == Kind.CHRONO) {
         chrono();
      } else {
         ultra();
      }
   }

   /** Slot 49: „Remember the pattern!“ oder „Timer: 5s“. Der Text zählt zuerst, das Item kann sich ändern. */
   private static Phase phaseOf(ItemStack st) {
      String n = name(st);
      if (n.startsWith("Remember")) {
         return Phase.SHOW;
      }
      if (n.startsWith("Timer")) {
         return Phase.CLICK;
      }
      return switch (id(st)) {
         case "glowstone" -> Phase.SHOW;
         case "clock" -> Phase.CLICK;
         default -> phase;
      };
   }

   private static void newRound() {
      PREV.clear();
      PREV.addAll(SEQ);
      SHOWN.clear();
      ORDER.clear();
      clickIdx = 0;
      clicks = 0;
      fresh = true;
   }

   private static void click(int slot) {
      if (phase != Phase.CLICK || fresh) {
         ExpLog.note("click " + slot);
         return;
      }
      if (clicks++ == 0) {
         exact |= SHOWN.size() == round;
      }
      boolean ok = false;
      if (kind == Kind.CHRONO) {
         String c = COLOR[slot];
         if (c != null) {
            ECHO.add(c);
            ok = clickIdx < SEQ.size() && SEQ.get(clickIdx).equals(c);
         }
      } else if (kind == Kind.ULTRA) {
         ok = Integer.valueOf(slot).equals(ORDER.get(clickIdx + 1));
      }
      if (ok) {
         clickIdx++;
      }
      ExpLog.note("click " + slot + (ok ? " ok, " : " not next, ") + clickIdx + "/" + (kind == Kind.CHRONO ? SEQ.size() : ORDER.size()));
   }

   // ---------------------------------------------------------------- Chronomatron

   /** Farbe eines Spielfeld-Blocks („light_blue“), null für Rand und alles andere. */
   static String color(String id) {
      for (String b : BLOCKS) {
         if (id.endsWith(b)) {
            return id.substring(0, id.length() - b.length());
         }
      }
      return null;
   }

   private static void chrono() {
      Set<String> clay = new LinkedHashSet<>();
      Set<String> foil = new LinkedHashSet<>();
      for (int i = FROM; i < TO; i++) {
         ItemStack st = NOW[i];
         String id = id(st);
         String c = color(id);
         if (c != null) {
            COLOR[i] = c;
            if (id.endsWith("terracotta")) {
               clay.add(c);
            }
            if (st.hasFoil()) {
               foil.add(c);
            }
         }
      }
      // Eine Farbe leuchtet: aus Glas wird Ton mit Glanz. Nur der Glanz zählt, wenn es keinen Ton gibt und nicht alles glänzt.
      Set<String> lit = !clay.isEmpty() ? clay : foil.size() <= 2 ? foil : Set.of();
      for (String c : lit) {
         if (!LIT.contains(c)) {
            note(c);
         }
      }
      LIT.clear();
      LIT.addAll(lit);
   }

   /** Eine Farbe leuchtet neu auf: Teil des Musters oder die Antwort auf einen Klick. */
   private static void note(String c) {
      if (phase == Phase.CLICK) {
         if (ECHO.remove(c)) {
            return;
         }
         // Die letzte Farbe des Musters leuchtet oft erst, wenn die Zeit schon läuft
         boolean open = fresh || (exact ? SHOWN.size() < Math.max(round, PREV.size() + 1) : clicks == 0);
         if (!open) {
            return;
         }
      }
      SHOWN.add(c);
      solve();
      ExpLog.note("note " + SHOWN.size() + " " + c);
   }

   /** Muster dieser Runde. Jede Runde hängt eine Farbe an die vorige an, damit lässt sich eine verpasste ausgleichen. */
   private static void solve() {
      int want = round > 0 ? round : PREV.size() + 1;
      SEQ.clear();
      if (!PREV.isEmpty() && SHOWN.size() != want && PREV.size() == want - 1) {
         SEQ.addAll(PREV);
         if (SHOWN.size() >= want || !PREV.subList(0, SHOWN.size()).equals(SHOWN)) {
            SEQ.add(SHOWN.get(SHOWN.size() - 1));
         }
      } else {
         SEQ.addAll(SHOWN);
      }
   }

   /** Das Muster hat eine Lücke, und auch die vorige Runde hilft nicht: lieber nichts markieren als etwas Falsches. */
   private static boolean unsure() {
      return kind == Kind.CHRONO && exact && SEQ.size() < round && PREV.size() != round - 1;
   }

   private static Set<Integer> slotsOf(String color) {
      Set<Integer> r = new TreeSet<>();
      for (int i = FROM; i < TO; i++) {
         if (color.equals(COLOR[i])) {
            r.add(i);
         }
      }
      return r;
   }

   // ---------------------------------------------------------------- Ultrasequencer

   private static void ultra() {
      if (phase != Phase.SHOW) {
         return;
      }
      Map<Integer, Integer> counted = new HashMap<>();
      for (int i = FROM; i < TO; i++) {
         ItemStack st = NOW[i];
         if (!st.isEmpty() && !pane(st)) {
            String n = name(st);
            if (NUMBER.matcher(n).matches()) {
               if (!named) {
                  named = true;
                  ORDER.clear();
               }
               ORDER.put(Integer.parseInt(n), i);
            } else {
               counted.put(st.getCount(), i);
            }
         }
      }
      if (!named) {
         ORDER.putAll(counted);
      }
   }

   // ---------------------------------------------------------------- Superpairs

   private static void pairs() {
      track();
      if (!ExpConfig.D.superpairs) {
         return;
      }
      for (int i = FROM; i < TO; i++) {
         ItemStack st = NOW[i];
         if (!covered(st)) {
            String n = label(st);
            if (!n.isEmpty()) {
               SEEN.put(i, st);
               SEEN_NAME.put(i, n);
            }
         }
      }
   }

   /** Power-ups (Klicks, Instant Find) sind keine Belohnungen. */
   static boolean powerUp(String n) {
      String l = n.toLowerCase(Locale.ROOT);
      return l.equals("?") || l.contains("click") || l.contains("instant find"); // "?": verdeckte Karten aus alten Runs
   }

   /** Merkt gesehene Belohnungen und Paare, die gleichzeitig offen sind (= gefunden). Läuft auch ohne Solver. */
   private static void track() {
      Map<String, Integer> open = new HashMap<>();
      for (int i = FROM; i < TO; i++) {
         ItemStack st = NOW[i];
         if (covered(st)) {
            continue;
         }
         String n = label(st);
         if (n.isEmpty() || powerUp(n)) {
            continue;
         }
         RUN_SEEN.add(n);
         RUN_IDS.putIfAbsent(n, id(st));
         open.merge(n, 1, Integer::sum);
      }
      for (Map.Entry<String, Integer> e : open.entrySet()) {
         if (e.getValue() >= 2) {
            RUN_WON.add(e.getKey());
         }
      }
   }

   /** Run zu Ende (Menü zu oder neues Menü): speichern, wenn etwas aufgedeckt wurde. */
   private static void finishRun() {
      if (kind == Kind.PAIRS && !pairsTier.equals("?") && !RUN_SEEN.isEmpty()) {
         ExpConfig.Run r = new ExpConfig.Run();
         r.tier = pairsTier;
         r.at = System.currentTimeMillis();
         r.won = new ArrayList<>(RUN_WON);
         r.seen = new ArrayList<>(RUN_SEEN);
         r.ids = new HashMap<>(RUN_IDS);
         ExpConfig.addRun(r);
      }
      RUN_WON.clear();
      RUN_SEEN.clear();
      RUN_IDS.clear();
   }

   // ---------------------------------------------------------------- Anzeige

   /** Slots, die als Nächstes dran sind (leer, solange das Muster gezeigt wird). */
   static Set<Integer> next() {
      if (phase != Phase.CLICK || fresh || unsure()) {
         return Set.of();
      }
      if (kind == Kind.CHRONO) {
         return clickIdx < SEQ.size() ? slotsOf(SEQ.get(clickIdx)) : Set.of();
      }
      Integer o = ORDER.get(clickIdx + 1);
      return o == null ? Set.of() : Set.of(o);
   }

   public static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      if (s != screen || kind == Kind.NONE) {
         return;
      }
      Font f = Minecraft.getInstance().font;
      List<Slot> slots = s.getMenu().slots;
      int look = Math.max(1, Math.min(3, ExpConfig.D.lookahead));
      boolean go = phase == Phase.CLICK && !fresh;
      g.nextStratum();
      switch (kind) {
         case CHRONO -> {
            if (!ExpConfig.D.chronomatron) {
               return;
            }
            for (int k = look - 1; go && !unsure() && k >= 0; k--) {
               int i = clickIdx + k;
               if (i >= SEQ.size() || SEQ.subList(clickIdx, i).contains(SEQ.get(i))) {
                  continue; // dieselbe Farbe ist schon früher dran
               }
               int times = 1;
               while (i + times < SEQ.size() && SEQ.get(i + times).equals(SEQ.get(i))) {
                  times++;
               }
               int n = 0;
               for (int idx : slotsOf(SEQ.get(i))) {
                  Slots.fill(s, g, slots.get(idx), FILL[k]);
                  Slots.frame(s, g, slots.get(idx), FRAME[k]);
                  if (n == 0) {
                     Slots.label(s, g, f, slots.get(idx), String.valueOf(i + 1), -1);
                  } else if (n == 1 && times > 1) {
                     Slots.label(s, g, f, slots.get(idx), "x" + times, -1);
                  }
                  n++;
               }
            }
            status(s, g, f, go ? (unsure() ? "?" : clickIdx) + "/" + Math.max(SEQ.size(), round) : Fmt.tr("Muster ", "Pattern ") + SHOWN.size());
         }
         case ULTRA -> {
            if (!ExpConfig.D.ultrasequencer) {
               return;
            }
            for (Map.Entry<Integer, Integer> e : ORDER.entrySet()) {
               int rel = e.getKey() - (clickIdx + 1);
               if (!go || rel < 0) {
                  continue;
               }
               Slot sl = slots.get(e.getValue());
               if (rel < look) {
                  Slots.fill(s, g, sl, FILL[rel]);
                  Slots.frame(s, g, sl, FRAME[rel]);
               }
               Slots.label(s, g, f, sl, String.valueOf(e.getKey()), rel == 0 ? 0xFF55FF55 : -1);
            }
            status(s, g, f, go ? clickIdx + "/" + ORDER.size() : Fmt.tr("Muster ", "Pattern ") + ORDER.size());
         }
         case PAIRS -> {
            if (!ExpConfig.D.superpairs) {
               return;
            }
            Map<String, Integer> pairs = new HashMap<>();
            for (String n : SEEN_NAME.values()) {
               pairs.merge(n, 1, Integer::sum);
            }
            for (Map.Entry<Integer, ItemStack> e : SEEN.entrySet()) {
               Slot sl = slots.get(e.getKey());
               if (covered(NOW[e.getKey()])) {
                  boolean pair = pairs.getOrDefault(SEEN_NAME.get(e.getKey()), 0) >= 2;
                  Slots.fill(s, g, sl, pair ? 0x9000AA44 : 0x90202838);
                  g.item(e.getValue(), Slots.left(s) + sl.x, Slots.top(s) + sl.y);
                  if (pair) {
                     Slots.frame(s, g, sl, 0xFF55FF55);
                  }
               }
            }
         }
         default -> {
         }
      }
   }

   /** Stand rechts in der Zeile „Inventory“. Über dem Fenster sitzen schon die Reiter von QuickNav. */
   private static void status(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Font f, String txt) {
      String t = "§aSkyNet §f" + txt;
      int x = Slots.left(s) + 168 - f.width(t);
      int y = Slots.top(s) + 128;
      g.fill(x - 3, y - 2, x + f.width(t) + 2, y + 9, 0xE0101820);
      g.text(f, t, x, y, -1, false);
   }
}
