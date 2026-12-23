package net.skynet.experiments;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.common.Fx;
import net.skynet.common.Slots;
import net.skynet.common.Theme;

/**
 * Solver für den Experimentation Table: Chronomatron, Ultrasequencer, Superpairs.
 * Die Mod klickt nie selbst – sie zeigt nur, welcher Slot als Nächstes dran ist.
 */
public final class Experiments {
   enum Kind { NONE, CHRONO, ULTRA, PAIRS }

   private static Kind kind = Kind.NONE;
   private static AbstractContainerScreen<?> screen;
   private static boolean showing = false;
   // Chronomatron
   private static final List<Set<Integer>> SEQ = new ArrayList<>();
   private static Set<Integer> prevLit = Set.of();
   private static int showIdx = 0;
   static int clickIdx = 0;
   // Ultrasequencer: Zahl → Slot
   private static final Map<Integer, Integer> ORDER = new HashMap<>();
   // Superpairs: Slot → aufgedecktes Item
   private static final Map<Integer, ItemStack> SEEN = new HashMap<>();
   private static final Map<Integer, String> SEEN_NAME = new HashMap<>();
   // Superpairs-Statistik des laufenden Runs: Stufe, gewonnene (gleichzeitig offene Paare) und gesehene Belohnungen
   private static String pairsTier = "";
   private static final java.util.LinkedHashSet<String> RUN_WON = new java.util.LinkedHashSet<>();
   private static final java.util.LinkedHashSet<String> RUN_SEEN = new java.util.LinkedHashSet<>();
   private static final Map<String, String> RUN_IDS = new HashMap<>();

   private Experiments() {
   }

   static Kind kindOf(String title) {
      if (title.startsWith("Chronomatron (")) {
         return Kind.CHRONO;
      }
      if (title.startsWith("Ultrasequencer (")) {
         return Kind.ULTRA;
      }
      if (title.startsWith("Superpairs (")) {
         return Kind.PAIRS;
      }
      return Kind.NONE;
   }

   private static void reset() {
      SEQ.clear();
      prevLit = Set.of();
      showIdx = 0;
      clickIdx = 0;
      ORDER.clear();
      SEEN.clear();
      SEEN_NAME.clear();
      showing = false;
   }

   private static String id(ItemStack st) {
      return st.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
   }

   private static boolean pane(ItemStack st) {
      return id(st).endsWith("stained_glass_pane") || id(st).equals("glass_pane");
   }

   /** Superpairs: noch zugedeckt. Verdeckte Karten sind Glasblöcke mit dem Namen „?“, der Rand sind Scheiben. */
   static boolean covered(ItemStack st) {
      return st.isEmpty() || pane(st) || id(st).endsWith("stained_glass") || Theme.strip(st.getHoverName().getString()).trim().equals("?");
   }

   private static final java.util.regex.Pattern ENCHANT = java.util.regex.Pattern.compile("^[A-Z][A-Za-z'\\- ]+ (?:[IVX]+|\\d+)$");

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
      return label(Theme.strip(st.getHoverName().getString()).trim(), net.skynet.qol.Gui.lore(st));
   }

   public static void tick(Minecraft mc) {
      if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s)) {
         if (kind != Kind.NONE) {
            finishRun();
            kind = Kind.NONE;
            screen = null;
            reset();
         }
         return;
      }
      Kind k = kindOf(Theme.strip(s.getTitle().getString()));
      if (k != kind || s != screen) {
         finishRun();
         if (k == Kind.PAIRS) {
            String ti = Theme.strip(s.getTitle().getString());
            int a = ti.indexOf('('), b = ti.lastIndexOf(')');
            pairsTier = a >= 0 && b > a ? ti.substring(a + 1, b).trim() : "?";
         }
         kind = k;
         screen = s;
         reset();
      }
      if (k == Kind.NONE || s.getMenu().slots.size() < 54) {
         return;
      }
      String ind = id(s.getMenu().slots.get(49).getItem());
      boolean show = ind.equals("glowstone");
      boolean input = ind.equals("clock");
      switch (k) {
         case CHRONO -> chrono(s, show, input);
         case ULTRA -> ultra(s, show, input);
         case PAIRS -> pairs(s);
         default -> {
         }
      }
   }

   private static void chrono(AbstractContainerScreen<?> s, boolean show, boolean input) {
      if (!ExpConfig.D.chronomatron) {
         return;
      }
      Set<Integer> lit = new HashSet<>();
      for (int i = 0; i < 45; i++) {
         ItemStack st = s.getMenu().slots.get(i).getItem();
         if (!st.isEmpty() && (id(st).endsWith("terracotta") || st.hasFoil())) {
            lit.add(i);
         }
      }
      if (show && !showing) {
         showIdx = 0; // neue Runde: Muster wird von vorn gezeigt
      }
      if (input && showing) {
         clickIdx = 0;
         if (ExpConfig.D.sounds) {
            Fx.sound("block.note_block.hat", 1.6F, 0.6F);
         }
      }
      showing = show;
      boolean fresh = !lit.isEmpty() && !lit.equals(prevLit);
      if (fresh) {
         if (show) {
            if (showIdx < SEQ.size()) {
               SEQ.set(showIdx, lit);
            } else {
               SEQ.add(lit);
            }
            showIdx++;
         } else if (input) {
            clickIdx++;
         }
      }
      prevLit = lit;
   }

   private static void ultra(AbstractContainerScreen<?> s, boolean show, boolean input) {
      if (!ExpConfig.D.ultrasequencer) {
         return;
      }
      if (show) {
         if (!showing) {
            ORDER.clear();
            clickIdx = 0;
         }
         for (int i = 0; i < 45; i++) {
            ItemStack st = s.getMenu().slots.get(i).getItem();
            if (!st.isEmpty() && !pane(st)) {
               ORDER.put(st.getCount(), i);
            }
         }
      }
      if (input && showing && ExpConfig.D.sounds) {
         Fx.sound("block.note_block.hat", 1.6F, 0.6F);
      }
      showing = show;
   }

   private static void pairs(AbstractContainerScreen<?> s) {
      track(s);
      if (!ExpConfig.D.superpairs) {
         return;
      }
      for (int i = 0; i < 45; i++) {
         ItemStack st = s.getMenu().slots.get(i).getItem();
         if (!covered(st)) {
            String n = label(st);
            if (!n.isEmpty()) {
               SEEN.put(i, st.copy());
               SEEN_NAME.put(i, n);
            }
         }
      }
   }

   /** Power-ups (Klicks, Instant Find) sind keine Belohnungen. */
   static boolean powerUp(String n) {
      String l = n.toLowerCase(java.util.Locale.ROOT);
      return l.equals("?") || l.contains("click") || l.contains("instant find"); // "?": verdeckte Karten aus alten Runs
   }

   /** Merkt gesehene Belohnungen und Paare, die gleichzeitig offen sind (= gefunden). Läuft auch ohne Solver. */
   private static void track(AbstractContainerScreen<?> s) {
      Map<String, Integer> open = new HashMap<>();
      for (int i = 0; i < 45; i++) {
         ItemStack st = s.getMenu().slots.get(i).getItem();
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
      if (kind == Kind.PAIRS && !RUN_SEEN.isEmpty()) {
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

   /** Klick in einem Experiment-Menü (Ultrasequencer zählt so mit). */
   public static void onClick(AbstractContainerScreen<?> s, double mx, double my) {
      if (kind != Kind.ULTRA || s != screen || showing) {
         return;
      }
      Slot sl = Slots.at(s, mx, my);
      Integer want = ORDER.get(clickIdx + 1);
      if (sl != null && want != null && sl.index == want) {
         clickIdx++;
      }
   }

   public static void draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      if (s != screen || kind == Kind.NONE) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      g.nextStratum();
      int look = Math.max(1, Math.min(3, ExpConfig.D.lookahead));
      int[] cols = {0xC000FF55, 0x90FFD700, 0x70FF8800};
      List<Slot> slots = s.getMenu().slots;
      switch (kind) {
         case CHRONO -> {
            if (showing || !ExpConfig.D.chronomatron) {
               return;
            }
            for (int k = look - 1; k >= 0; k--) {
               int i = clickIdx + k;
               if (i < SEQ.size()) {
                  for (int idx : SEQ.get(i)) {
                     Slots.fill(s, g, slots.get(idx), cols[k] & 0x80FFFFFF);
                     Slots.frame(s, g, slots.get(idx), cols[k] | 0xFF000000);
                  }
                  int first = SEQ.get(i).iterator().next();
                  Slots.label(s, g, mc.font, slots.get(first), String.valueOf(i + 1), 0xFFFFFFFF);
               }
            }
            String info = "§aSkyNet §7· " + clickIdx + "/" + SEQ.size();
            g.text(mc.font, info, Slots.left(s), Slots.top(s) - 10, -1, true);
         }
         case ULTRA -> {
            if (!ExpConfig.D.ultrasequencer) {
               return;
            }
            for (Map.Entry<Integer, Integer> e : ORDER.entrySet()) {
               int n = e.getKey();
               int rel = n - (clickIdx + 1);
               if (showing || rel < 0) {
                  continue;
               }
               Slot sl = slots.get(e.getValue());
               if (rel < look) {
                  Slots.fill(s, g, sl, cols[rel] & 0x80FFFFFF);
                  Slots.frame(s, g, sl, cols[rel] | 0xFF000000);
               }
               Slots.label(s, g, mc.font, sl, String.valueOf(n), rel == 0 ? 0xFF55FF55 : 0xFFFFFFFF);
            }
            String info = "§aSkyNet §7· " + clickIdx + "/" + ORDER.size();
            g.text(mc.font, info, Slots.left(s), Slots.top(s) - 10, -1, true);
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
               boolean covered = covered(sl.getItem());
               boolean pair = pairs.getOrDefault(SEEN_NAME.get(e.getKey()), 0) >= 2;
               if (covered) {
                  Slots.fill(s, g, sl, pair ? 0x9000AA44 : 0x90202838);
                  int x = Slots.left(s) + sl.x;
                  int y = Slots.top(s) + sl.y;
                  g.item(e.getValue(), x, y);
               }
               if (pair && covered) {
                  Slots.frame(s, g, sl, 0xFF55FF55);
               }
            }
         }
         default -> {
         }
      }
   }
}
