package net.skynet.accessory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.skynet.Data;
import net.skynet.Profiles;
import net.skynet.common.Weak;
import net.skynet.qol.Gui;

/**
 * Liest die Accessory Bag Seite für Seite aus, sobald der Spieler sie öffnet, und merkt sich den Inhalt je Profil. Fragt nichts
 * beim Server ab. Seltenheit und Accessory Power kommen aus dem Item-Text, damit auch Sonderfälle stimmen.
 */
public final class AccBag {
   private static final Pattern POWER = Pattern.compile("^(?:Accessory|Magical) Power: \\+?([\\d,.]+)");
   private static final Pattern RARITY = Pattern.compile("(VERY SPECIAL|SPECIAL|UNCOMMON|COMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE) (?:DUNGEON )?ACCESSORY");
   private static final Pattern GOAL = Pattern.compile("Reach ([\\d,.]+)([kKmM]?) Charge");
   private static final Pattern CHARGE = Pattern.compile("^Charge: ([\\d,.]+)([kKmM]?)");
   private static final double PER_BOTTLE = 50000.0;

   /** Alles, was Fenster und Menü brauchen. steps = ohne Ausgeblendetes, hidden = nur Ausgeblendetes. */
   public record View(AccCalc.Result result, List<AccCalc.Step> steps, List<AccCalc.Step> hidden, List<AccCalc.Own> owned, AccConfig.Bag bag, boolean prices) {
      /** Die Tasche wurde auf diesem Profil schon einmal ganz gelesen. */
      public boolean complete() {
         return this.bag != null && this.bag.missing() == 0;
      }

      public int count(AccCalc.Kind k) {
         int n = 0;
         for (AccCalc.Step s : this.steps) {
            n += s.kind() == k ? 1 : 0;
         }
         return n;
      }
   }

   private static final Weak screen = new Weak();
   private static int seen;
   private static int version;
   private static View view;
   private static String viewKey = "";
   private static long checkedAt;

   private AccBag() {
   }

   static void changed() {
      version++;
      checkedAt = 0L;
   }

   // ---------- Tasche lesen ----------

   static boolean isBag(AbstractContainerScreen<?> s) {
      return Gui.plainTitle(s).equals("Accessory Bag");
   }

   /** Bei jeder Änderung auf der Seite neu lesen. Solange die Seite noch lädt (untere Reihe leer), nichts merken. */
   static void scan(AbstractContainerScreen<?> s) {
      Gui.Paged title = Gui.paged(Gui.title(s));
      if (!title.name().equals("Accessory Bag")) {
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
      int page = title.page();
      int pages = title.pages();
      List<AccConfig.Piece> now = new ArrayList<>();
      for (int i = 0; i < own; i++) {
         AccCalc.Own o = piece(slots.get(i).getItem(), true);
         if (o != null) {
            now.add(new AccConfig.Piece(o));
         }
      }
      AccConfig.Bag b = AccConfig.D.bags.computeIfAbsent(owner(), k -> new AccConfig.Bag());
      boolean same = b.pages == pages && same(b.content.get(page), now);
      b.at = System.currentTimeMillis();
      if (!same) {
         b.pages = pages;
         b.content.put(page, now);
         b.content.keySet().removeIf(p -> p > pages);
         AccConfig.save();
      }
   }

   private static boolean same(List<AccConfig.Piece> a, List<AccConfig.Piece> b) {
      if (a == null || a.size() != b.size()) {
         return false;
      }
      for (int i = 0; i < a.size(); i++) {
         if (!a.get(i).own().equals(b.get(i).own())) {
            return false;
         }
      }
      return true;
   }

   /** Ein Accessoire aus seinem Item-Text, null = keins. */
   static AccCalc.Own piece(ItemStack st, boolean bag) {
      if (st == null || st.isEmpty()) {
         return null;
      }
      CustomData cd = st.get(DataComponents.CUSTOM_DATA);
      if (cd == null) {
         return null;
      }
      CompoundTag tag = cd.copyTag();
      String id = tag.getStringOr("id", "");
      return id.isEmpty() ? null : piece(id, tag.getIntOr("rarity_upgrades", 0) > 0, Gui.lore(st), bag);
   }

   static AccCalc.Own piece(String id, boolean recomb, List<String> lore, boolean bag) {
      String tier = null;
      int mp = -1;
      double goal = -1.0;
      double charge = 0.0;
      for (String l : lore) {
         Matcher m = RARITY.matcher(l);
         if (m.find()) {
            tier = m.group(1).replace(' ', '_');
         }
         m = POWER.matcher(l);
         if (m.find()) {
            mp = (int)number(m.group(1), "");
         }
         m = GOAL.matcher(l);
         if (m.find()) {
            goal = number(m.group(1), m.group(2));
         }
         m = CHARGE.matcher(l);
         if (m.find()) {
            charge = number(m.group(1), m.group(2));
         }
      }
      if (tier == null) {
         return null;
      }
      if (mp < 0) {
         mp = AccData.gone(id) ? 0 : AccCalc.power(id, tier);
      }
      int bottles = goal > charge && "PULSE_RING".equals(id) ? (int)Math.ceil((goal - charge) / PER_BOTTLE) : 0;
      return new AccCalc.Own(id, tier, recomb, mp, bag, bottles);
   }

   private static double number(String n, String unit) {
      try {
         double v = Double.parseDouble(unit.isEmpty() ? n.replaceAll("[,.]", "") : n.replace(",", ""));
         return v * switch (unit.toLowerCase(Locale.ROOT)) {
            case "k" -> 1000.0;
            case "m" -> 1000000.0;
            default -> 1.0;
         };
      } catch (NumberFormatException e) {
         return 0.0;
      }
   }

   // ---------- Spieler und Profil ----------

   private static String uuid() {
      return String.valueOf(Minecraft.getInstance().getUser().getProfileId());
   }

   public static String profile() {
      String u = uuid();
      String p = Profiles.profil();
      if (p == null || p.isEmpty()) {
         return AccConfig.D.lastProfile.getOrDefault(u, "");
      }
      if (!p.equals(AccConfig.D.lastProfile.put(u, p))) {
         // Tasche wurde vor der Profil-Zeile im Chat gelesen: unter dem richtigen Namen weiterführen
         AccConfig.Bag b = AccConfig.D.bags.remove(u + "/");
         if (b != null) {
            AccConfig.D.bags.putIfAbsent(u + "/" + p, b);
         }
         AccConfig.save();
      }
      return p;
   }

   /** Spieler und Profil, unter dem gemerkt wird. */
   public static String owner() {
      return uuid() + "/" + profile();
   }

   static void reset() {
      AccConfig.D.bags.remove(owner());
      screen.set(null);
      AccConfig.save();
   }

   /** Accessoires im Inventar und an der Maus: schon da, zählen aber erst in der Tasche. */
   private static List<AccCalc.Own> carried() {
      Minecraft mc = Minecraft.getInstance();
      List<AccCalc.Own> l = new ArrayList<>();
      if (mc.player == null || !Gui.inSkyBlock()) {
         return l;
      }
      for (int i = 0; i < 36; i++) {
         add(l, mc.player.getInventory().getItem(i));
      }
      add(l, mc.player.containerMenu.getCarried());
      return l;
   }

   private static void add(List<AccCalc.Own> l, ItemStack st) {
      AccCalc.Own o = piece(st, false);
      if (o != null) {
         l.add(o);
      }
   }

   // ---------- Auswertung ----------

   /** Aktueller Stand; rechnet nur neu, wenn sich Tasche, Inventar, Preise oder Einstellungen geändert haben. */
   public static View view() {
      long now = System.currentTimeMillis();
      if (view != null && now - checkedAt < 200L) {
         return view;
      }
      checkedAt = now;
      String me = owner();
      List<AccCalc.Own> inv = carried();
      String key = me + "|" + version + "|" + Data.version + "|" + Data.items.size() + "|" + inv.hashCode();
      if (view != null && key.equals(viewKey)) {
         return view;
      }
      viewKey = key;
      AccConfig.Bag bag = AccConfig.D.bags.get(me);
      List<AccCalc.Own> owned = AccConfig.pieces(bag);
      owned.addAll(inv);
      AccCalc.Result r = new AccCalc(MARKET).run(owned);
      List<AccCalc.Step> shown = new ArrayList<>();
      List<AccCalc.Step> off = new ArrayList<>();
      for (AccCalc.Step s : r.steps()) {
         if (AccConfig.D.hidden.contains(key(s))) {
            off.add(s);
         } else if (s.kind() != AccCalc.Kind.RECOMB || AccConfig.D.recombobulatorUpgrades) {
            shown.add(s);
         }
      }
      view = new View(r, shown, off, owned, bag, !Data.bazaar.isEmpty() && !Data.lbin.isEmpty());
      return view;
   }

   /** Unter diesem Namen wird ein Vorschlag ausgeblendet. */
   static String key(AccCalc.Step s) {
      return s.kind() == AccCalc.Kind.RECOMB ? "r:" + s.id() : s.kind() == AccCalc.Kind.CHARGE ? "c:" + s.id() : s.family();
   }

   static void hide(AccCalc.Step s, boolean on) {
      if (on ? AccConfig.D.hidden.add(key(s)) : AccConfig.D.hidden.remove(key(s))) {
         AccConfig.save();
      }
   }

   // ---------- Preise ----------

   private static Map<String, Double> crafts = Map.of();
   private static int craftsFor = -1;

   /** Bazaar-Sofortkauf, sonst Lowest BIN; Zutaten ohne Angebot zum Preis des Herstellens. */
   public static final AccCalc.Market MARKET = new AccCalc.Market() {
      @Override
      public double buy(String id) {
         Data.Bz bz = Data.bazaar.get(id);
         if (bz != null && bz.buy() > 0.0) {
            return bz.buy();
         }
         Double l = Data.lbin.get(id);
         if (l != null && l > 0.0) {
            return l;
         }
         if (AccData.known(id)) {
            return -1.0;
         }
         if (craftsFor != Data.version) {
            Map<String, Double> m = new HashMap<>();
            for (Data.Craft c : Data.crafts) {
               if (c.cost() > 0.0) {
                  m.put(c.id(), c.cost());
               }
            }
            crafts = m;
            craftsFor = Data.version;
         }
         return crafts.getOrDefault(id, -1.0);
      }

      @Override
      public String name(String id) {
         return Data.name(id);
      }

      @Override
      public String tier(String id) {
         return Data.tier(id);
      }

      @Override
      public boolean open(String npc) {
         return AccShops.open(npc, System.currentTimeMillis());
      }

      @Override
      public Collection<String> all() {
         TreeSet<String> ids = new TreeSet<>();
         for (Data.Item it : Data.items.values()) {
            if ("ACCESSORY".equals(it.category())) {
               ids.add(it.id());
            }
         }
         return ids.size() > 100 ? ids : AccData.all();
      }
   };
}