package net.skynet.hunting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.Data;
import net.skynet.accessory.AccBag;
import net.skynet.common.Weak;
import net.skynet.qol.Gui;

/**
 * Liest Attribute Menu und Hunting Box, sobald der Spieler sie öffnet, hält den Stand über den Chat aktuell und rechnet aus, was die
 * nächste Stufe und Stufe 10 kosten. Fragt nichts beim Server ab.
 */
public final class ShardBook {
   private static final Pattern TIERED = Pattern.compile("^(.+?) ([IVXL]+)$");
   /** Zeile in der Hunting Box: „Yummy X (Foraging)“ */
   private static final Pattern SKILL = Pattern.compile("^(.+?) ?\\([A-Za-z ]+\\)$");
   private static final Pattern OWNED = Pattern.compile("^Owned: ([\\d,]+) Shards?");
   private static final Pattern SYPHON = Pattern.compile("Syphon ([\\d,]+)(?: more)?(?: shards?)?(?: more)? to (?:level up|unlock)!");
   private static final Pattern UP = Pattern.compile("^\\+([\\d,]+) (.+) Attribute \\(Level (\\d+)\\)(?: - ([\\d,]+) more to upgrade!| MAXED)$");
   private static final Pattern MORE = Pattern.compile("^and [\\d,]+ more\\.\\.\\.$");
   /** Alle Meldungen, nach denen Shards in der Hunting Box liegen (n = Anzahl, sonst 1; s = Shard). */
   private static final Pattern[] GAINS = {
      Pattern.compile("^You sent (?:an?|(?<n>[\\d,]+)) (?<s>.+?) Shards? to your Hunting Box\\.?$"),
      Pattern.compile("^CHARM! You charmed .+ and received (?:an?|(?<n>[\\d,]+)x?) (?<s>.+?) Shards?!$"),
      Pattern.compile("^You caught (?:an? |x(?<n>[\\d,]+) )?(?<s>.+?) Shards?!$"),
      Pattern.compile("^(?:\\S{1,2} )?(?:GOOD|GREAT|OUTSTANDING) CATCH! You caught (?:an? )*(?<s>.+?) Shard(?: x(?<n>[\\d,]+))?!$"),
      Pattern.compile("^LOOT SHARE!? You received (?:an?|(?<n>[\\d,]+)x?) (?<s>.+?) Shards? (?:for assisting|from) .+!$"),
      Pattern.compile("^CAPTURE! You (?:caught|found) .+ and .*?(?:gained|gave you) (?:an?|(?<n>[\\d,]+)x?) (?<s>.+?) Shards?!$"),
      Pattern.compile("^FLOOR DROP! You found (?:an? )?(?<s>.+?) Shard on the ground!$"),
      Pattern.compile("^SHARD! Your contribution earned you the (?<s>.+?) Shard!$")
   };
   private static final Pattern FUSED = Pattern.compile("^FUSION! You obtained(?: an?)? (.+?) Shard(?: x([\\d,]+))?!");

   /** Ein Attribut mit allem, was Fenster und Menü brauchen. left = Shards bis zur nächsten Stufe, own = Box und Inventar, price = pro Shard (0 = kein Angebot). */
   public record Goal(Shards.Shard shard, int level, int left, int own, double price, String req) {
      public boolean maxed() {
         return this.level >= Shards.MAX;
      }

      /** Shards bis Stufe 10, ohne die vorhandenen abzuziehen. */
      public int toMax() {
         return this.maxed() ? 0 : this.left + this.shard.rest(this.level + 1);
      }

      /** So viele fehlen noch für die nächste Stufe bzw. bis Stufe 10. */
      public int missing(boolean max) {
         return Math.max(0, (max ? this.toMax() : this.left) - this.own);
      }

      /** Coins dafür, -1 = kein Angebot. */
      public double cost(boolean max) {
         int n = this.missing(max);
         return n == 0 ? 0.0 : this.price > 0.0 ? n * this.price : -1.0;
      }

      public boolean locked() {
         return !this.req.isEmpty();
      }

      /** Die nächste Stufe geht sofort. */
      public boolean ready() {
         return !this.maxed() && !this.locked() && this.own >= this.left;
      }

      /** Mehr als das Attribut noch braucht. */
      public int spare() {
         return Math.max(0, this.own - this.toMax());
      }

      /** Stufe, die mit den vorhandenen Shards erreichbar ist. */
      public int reach() {
         int l = this.level;
         int have = this.own;
         int need = this.left;
         while (l < Shards.MAX && have >= need) {
            have -= need;
            l++;
            need = this.shard.step(l);
         }
         return l;
      }
   }

   /** open = offen ohne Ausgeblendetes in der gewählten Reihenfolge, all = alles Bekannte, spare = Erlös für alles Übrige. */
   public record View(List<Goal> all, List<Goal> open, Map<String, Goal> byAbility, ShardConfig.State state, int levels, int maxed, int ready, double maxCost, int unpriced, double spare, boolean prices) {
      public boolean known() {
         return !this.all.isEmpty();
      }

      public Goal of(String ability) {
         return ability == null ? null : this.byAbility.get(ability);
      }

      /** Anteil aller Stufen in Prozent. */
      public String percent() {
         return this.all.isEmpty() ? "" : (int)Math.floor(this.levels * 100.0 / (this.all.size() * Shards.MAX)) + "%";
      }
   }

   private static final Weak screen = new Weak();
   private static int seen;
   private static int version;
   private static View view;
   private static String viewKey = "";
   private static long checkedAt;
   private static long upAt;
   /** Slot → Fähigkeit auf der offenen Seite */
   static final Map<Integer, String> SLOTS = new HashMap<>();
   private static final Set<String> BOX_SEEN = new HashSet<>();
   private static final Set<Integer> BOX_PAGES = new HashSet<>();

   private ShardBook() {
   }

   static void changed() {
      version++;
      checkedAt = 0L;
   }

   // ---------- Menüs lesen ----------

   static boolean isAttributes(AbstractContainerScreen<?> s) {
      return Gui.plainTitle(s).equals("Attribute Menu");
   }

   static boolean isBox(AbstractContainerScreen<?> s) {
      return Gui.plainTitle(s).equals("Hunting Box");
   }

   /** Was ein Item aus einem der Menüs sagt; level und own = -1, wenn es dort nicht steht. */
   record Seen(Shards.Shard shard, int level, int left, int own, String req) {
   }

   private static Shards.Shard tiered(String text, int[] level) {
      Shards.Shard s = Shards.ability(text);
      if (s != null) {
         level[0] = 0;
         return s;
      }
      Matcher m = TIERED.matcher(text);
      if (m.matches() && (s = Shards.ability(m.group(1))) != null) {
         level[0] = Math.min(Shards.MAX, Gui.roman(m.group(2)));
      }
      return s;
   }

   static Seen read(String name, List<String> lore) {
      int[] level = {-1};
      Shards.Shard s = null;
      int left = -1;
      int own = -1;
      String req = "";
      for (String l : lore) {
         Matcher m;
         if (s == null && (m = SKILL.matcher(l)).matches()) {
            s = tiered(m.group(1).trim(), level);
         }
         if ((m = OWNED.matcher(l)).find()) {
            own = number(m.group(1));
         } else if ((m = SYPHON.matcher(l)).find()) {
            left = number(m.group(1));
         } else if (l.startsWith("Requires")) {
            req = l;
         }
      }
      // „Starborn“ ist ein Attribut und zugleich ein Shard für ein anderes: in der Box ist der Shard gemeint
      if (s == null && own < 0) {
         s = tiered(name, level);
      }
      if (s == null) {
         s = Shards.name(name.endsWith(" Shard") ? name.substring(0, name.length() - 6) : name);
      }
      if (s == null && (s = tiered(name, level)) == null) {
         return null;
      }
      return new Seen(s, level[0], level[0] >= Shards.MAX ? 0 : left, own, req);
   }

   /** Erster Absatz im Menü: was das Attribut bewirkt. Leer, wenn dort etwas anderes steht. */
   static String effect(List<String> lore) {
      StringBuilder sb = new StringBuilder();
      for (String l : lore) {
         String t = l.trim();
         if (t.isEmpty()) {
            if (sb.length() > 0) {
               break;
            }
         } else if (t.startsWith("Syphon ") || t.startsWith("Owned: ") || t.startsWith("Requires") || t.startsWith("Click ") || t.startsWith("Enabled: ")) {
            break;
         } else {
            sb.append(sb.length() == 0 ? "" : " ").append(t);
         }
      }
      return sb.toString().replaceAll("\\s+", " ");
   }

   static int number(String n) {
      try {
         return Integer.parseInt(n.replace(",", ""));
      } catch (NumberFormatException e) {
         return 0;
      }
   }

   /** Bei jeder Änderung auf der Seite neu lesen. Solange die Seite noch lädt (untere Reihe leer), nichts merken. */
   static void scan(AbstractContainerScreen<?> s) {
      Gui.Paged title = Gui.paged(Gui.title(s));
      boolean menu = title.name().equals("Attribute Menu");
      boolean box = title.name().equals("Hunting Box");
      if (!menu && !box && !title.name().equals("Fusion Box")) {
         return;
      }
      List<Slot> slots = s.getMenu().slots;
      int own = Math.max(0, slots.size() - 36);
      int sig = 1;
      boolean loaded = false;
      for (int i = 0; i < own; i++) {
         ItemStack st = slots.get(i).getItem();
         sig = sig * 31 + (st.isEmpty() ? 0 : System.identityHashCode(st));
         loaded |= i >= own - 9 && !st.isEmpty();
      }
      if (!loaded || screen.is(s) && sig == seen) {
         return;
      }
      screen.set(s);
      seen = sig;
      ShardConfig.State st = state();
      boolean dirty = false;
      boolean search = false;
      SLOTS.clear();
      Set<String> here = new HashSet<>();
      List<String> dump = new ArrayList<>();
      for (int i = 0; i < own; i++) {
         ItemStack it = slots.get(i).getItem();
         if (it.isEmpty()) {
            continue;
         }
         List<String> lore = Gui.lore(it);
         String name = Gui.name(it);
         if (i < 9 || i >= own - 9 || i % 9 == 0 || i % 9 == 8) {
            search |= lore.stream().anyMatch(l -> l.startsWith("Query: "));
            if (!name.isEmpty()) {
               dump.add("#" + i + " " + name + " | " + String.join(" / ", lore));
            }
            continue;
         }
         Seen x = read(name, lore);
         dump.add("#" + i + " " + name + " | " + x + " | " + String.join(" / ", lore));
         if (x == null) {
            continue;
         }
         here.add(x.shard().ability());
         SLOTS.put(i, x.shard().ability());
         dirty |= put(st, x);
         ShardIcons.learn(x.shard(), it);
         String effect = menu ? effect(lore) : "";
         if (!effect.isEmpty() && !effect.equals(ShardConfig.I.effects.put(x.shard().ability(), effect))) {
            ShardConfig.saveIcons();
         }
      }
      ShardPanel.DUMPS.put(Gui.title(s), dump);
      if (here.isEmpty()) {
         return;
      }
      if (menu && !search) {
         dirty |= st.read.add(title.page());
         if (title.pages() > st.pages) {
            st.pages = title.pages();
            dirty = true;
         }
         if (!st.complete && st.missing() == 0) {
            st.complete = true;
            dirty = true;
         }
      } else if (box && !search) {
         if (title.page() == 1) {
            BOX_SEEN.clear();
            BOX_PAGES.clear();
         }
         BOX_SEEN.addAll(here);
         BOX_PAGES.add(title.page());
         if (!st.box) {
            st.box = true;
            dirty = true;
         }
         if (BOX_PAGES.size() >= title.pages()) {
            // alle Seiten in einem Rutsch gesehen: was nicht dabei war, ist aufgebraucht
            for (Map.Entry<String, ShardConfig.Att> e : st.atts.entrySet()) {
               if (e.getValue().own > 0 && !BOX_SEEN.contains(e.getKey())) {
                  e.getValue().own = 0;
                  dirty = true;
               }
            }
         }
      }
      if (dirty) {
         ShardConfig.save();
      }
   }

   private static boolean put(ShardConfig.State st, Seen x) {
      ShardConfig.Att a = att(st, x.shard());
      boolean levels = x.level() >= 0;
      int level = levels ? x.level() : a.level;
      int left = levels ? x.left() : a.left;
      int own = x.own() < 0 ? a.own : x.own();
      // Die Box nennt die Voraussetzung nicht: dort bleibt stehen, was das Attribute Menu gesagt hat
      String req = !levels || x.own() >= 0 && x.req().isEmpty() && level == a.level ? a.req : x.req();
      if (a.level == level && a.left == left && a.own == own && a.req.equals(req)) {
         return false;
      }
      a.level = level;
      a.left = left;
      a.own = own;
      a.req = req;
      return true;
   }

   private static ShardConfig.Att att(ShardConfig.State st, Shards.Shard s) {
      return st.atts.computeIfAbsent(s.ability(), k -> new ShardConfig.Att());
   }

   // ---------- Chat ----------

   /** Aufstieg, in die Box geschickt oder verschmolzen: Stand mitführen, ohne dass man das Menü neu öffnen muss. */
   static void chat(String line) {
      Matcher m;
      if (line.startsWith("+")) {
         if ((m = UP.matcher(line)).matches()) {
            Shards.Shard s = Shards.ability(m.group(2));
            upAt = System.currentTimeMillis();
            if (s != null) {
               ShardConfig.Att a = att(state(), s);
               a.level = Math.min(Shards.MAX, number(m.group(3)));
               a.left = m.group(4) == null || a.level >= Shards.MAX ? 0 : number(m.group(4));
               a.own = Math.max(0, a.own - number(m.group(1)));
               a.req = "";
               ShardConfig.save();
            }
         }
      } else if (line.startsWith("FUSION! ")) {
         if ((m = FUSED.matcher(line)).find()) {
            state().box = false; // welche Shards dafür draufgingen, steht nicht da
            gain(m.group(1), m.group(2), false);
            ShardConfig.save();
         }
      } else if (line.startsWith("and ") && System.currentTimeMillis() - upAt < 1500L && MORE.matcher(line).matches()) {
         state().read.clear(); // mehr Aufstiege, als im Chat stehen: Menü bitte neu durchblättern
         ShardConfig.save();
      } else {
         String[] g = gained(line);
         if (g != null) {
            gain(g[0], g[1], !line.startsWith("You sent "));
         }
      }
   }

   /** {Shard, Anzahl oder null}, wenn die Zeile einen Zugang in die Hunting Box meldet, sonst null. */
   static String[] gained(String line) {
      if (!line.contains(" Shard")) {
         return null;
      }
      for (Pattern p : GAINS) {
         Matcher m = p.matcher(line);
         if (m.matches()) {
            return new String[]{m.group("s"), p.pattern().contains("(?<n>") ? m.group("n") : null};
         }
      }
      return null;
   }

   /** caught = selbst gefangen; Gekauftes und Fusioniertes zählt nicht in die Session. */
   private static void gain(String name, String amount, boolean caught) {
      Shards.Shard s = Shards.name(name);
      if (s == null) {
         return;
      }
      int n = amount == null ? 1 : number(amount);
      ShardConfig.Att a = att(state(), s);
      boolean was = enough(a);
      a.own += n;
      ShardConfig.save();
      if (caught) {
         Hunt.caught(s, n);
      }
      if (!was && enough(a)) {
         Hunt.ready(s, a.level + 1);
      }
   }

   /** Reicht der Inhalt der Box für die nächste Stufe? Ohne gelesene Stufe (left = -1) unbekannt, also nein. */
   private static boolean enough(ShardConfig.Att a) {
      return a.level < Shards.MAX && a.left > 0 && a.req.isEmpty() && a.own >= a.left;
   }

   // ---------- Stand ----------

   static ShardConfig.State state() {
      String me = AccBag.owner();
      ShardConfig.State s = ShardConfig.D.states.get(me);
      if (s == null) {
         // Menü wurde vor der Profil-Zeile im Chat gelesen: unter dem richtigen Namen weiterführen
         String bare = me.substring(0, me.indexOf('/') + 1);
         s = bare.equals(me) ? null : ShardConfig.D.states.remove(bare);
         if (s == null) {
            s = new ShardConfig.State();
         }
         ShardConfig.D.states.put(me, s);
      }
      return s;
   }

   static void reset() {
      ShardConfig.D.states.remove(AccBag.owner());
      screen.set(null);
      BOX_SEEN.clear();
      BOX_PAGES.clear();
      ShardConfig.save();
   }

   /** Shards, die noch im Inventar liegen: Fähigkeit → Anzahl. */
   private static Map<String, Integer> carried() {
      Map<String, Integer> l = new HashMap<>();
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || !Gui.inSkyBlock()) {
         return l;
      }
      for (int i = 0; i < 36; i++) {
         carry(l, mc.player.getInventory().getItem(i));
      }
      carry(l, mc.player.containerMenu.getCarried());
      return l;
   }

   private static void carry(Map<String, Integer> l, ItemStack st) {
      if (st.isEmpty() || !"ATTRIBUTE_SHARD".equals(Gui.sbId(st))) {
         return;
      }
      String n = Gui.name(st);
      Shards.Shard s = Shards.name(n.endsWith(" Shard") ? n.substring(0, n.length() - 6) : n);
      if (s != null) {
         l.merge(s.ability(), st.getCount(), Integer::sum);
      }
   }

   static double price(Shards.Shard s, boolean order) {
      Data.Bz b = s.id().isEmpty() ? null : Data.bazaar.get(s.id());
      if (b == null) {
         return 0.0;
      }
      return order && b.sell() > 0.0 ? b.sell() : Math.max(0.0, b.buy());
   }

   /** Aktueller Stand; rechnet nur neu, wenn sich etwas geändert hat. */
   public static View view() {
      long now = System.currentTimeMillis();
      if (view != null && now - checkedAt < 200L) {
         return view;
      }
      checkedAt = now;
      String me = AccBag.owner();
      Map<String, Integer> inv = carried();
      String key = me + "|" + version + "|" + Data.version + "|" + inv.hashCode();
      if (view != null && key.equals(viewKey)) {
         return view;
      }
      viewKey = key;
      ShardConfig.State st = state();
      boolean max = ShardConfig.D.sortByLevelTen;
      List<Goal> all = new ArrayList<>();
      List<Goal> open = new ArrayList<>();
      Map<String, Goal> byAbility = new HashMap<>();
      double spare = 0.0;
      int levels = 0;
      int maxed = 0;
      int ready = 0;
      int unpriced = 0;
      double cost = 0.0;
      for (Shards.Shard s : Shards.all()) {
         ShardConfig.Att a = st.atts.get(s.ability());
         if (!st.complete && (a == null || a.level == 0 && a.left < 0)) {
            continue; // noch nicht gelesen; aus dem Chat kennt man nur die Anzahl, nicht die Stufe
         }
         int level = a == null ? 0 : a.level;
         int left = level >= Shards.MAX ? 0 : a == null || a.left < 0 ? s.step(level) : a.left;
         Goal g = new Goal(s, level, left, (a == null ? 0 : a.own) + inv.getOrDefault(s.ability(), 0), price(s, ShardConfig.D.buyOrderPrices), a == null ? "" : a.req);
         all.add(g);
         byAbility.put(s.ability(), g);
         spare += g.spare() * price(s, true);
         levels += level;
         maxed += g.maxed() ? 1 : 0;
         double c = g.cost(true);
         cost += Math.max(0.0, c);
         unpriced += c < 0.0 ? 1 : 0;
         if (!g.maxed() && !ShardConfig.D.hidden.contains(s.ability())) {
            open.add(g);
            ready += g.ready() ? 1 : 0;
         }
      }
      open.sort(Comparator.comparing((Goal g) -> !ShardConfig.D.pinned.contains(g.shard().ability())).thenComparing(order(max)));
      view = new View(all, open, byAbility, st, levels, maxed, ready, cost, unpriced, spare, !Data.bazaar.isEmpty());
      return view;
   }

   /** Was sofort geht, zuerst, dann nach Kosten; ohne Angebot, Gesperrtes und Fertiges ans Ende. */
   static Comparator<Goal> order(boolean max) {
      return Comparator.comparingInt((Goal g) -> g.maxed() ? 4 : g.locked() ? 3 : g.missing(max) == 0 ? 0 : g.cost(max) < 0.0 ? 2 : 1)
         .thenComparingDouble(g -> g.cost(max)).thenComparing(g -> g.shard().ability());
   }

   static void toggle(Set<String> set, Shards.Shard s) {
      if (!set.remove(s.ability())) {
         set.add(s.ability());
      }
      ShardConfig.save();
   }
}