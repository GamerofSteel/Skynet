package net.skynet.hoppity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.Fmt;
import net.skynet.common.Fx;
import net.skynet.common.Marks;
import net.skynet.qol.Gui;

/** Chocolate Factory: bestes Upgrade, wann es bezahlbar ist, streunende Hasen; dazu Eier in der Welt und das Ende des Time Towers. */
public final class Factory {
   static final Pattern GAIN = Pattern.compile("\\+([\\d,]+) Chocolate per second");
   static final Pattern GAIN_X = Pattern.compile("\\+([\\d.]+)x Chocolate per second");
   /** Gesamtproduktion, mit oder ohne "Chocolate" */
   static final Pattern CPS = Pattern.compile("^([\\d.,]*\\d) (?:Chocolate )?per second");
   static final Pattern COST = Pattern.compile("Cost ([\\d,]+) Chocolate");
   static final Pattern MULT = Pattern.compile("Total Multiplier: ([\\d.]+)x");
   static final Pattern TOWER = Pattern.compile("^TIME TOWER! Your Chocolate Factory production has increased by \\+[\\d.]+x for (\\d)h!");
   /** Kopf-Texturen der drei Eier; die zweite Tageshälfte sieht gleich aus */
   private static final String[] EGGS = {"a49333d85b8a315d0336eb2df37d8a714ca24c51b8c6074f1b5b927deb516c24", "7ae6d2d31d8167bcaf95293b68a4acd872d66e751db5a34f2cbc6766a0356d0a", "e5e36165819fd2850f98552edcd763ff986313119283c126ace0c4cc495e76a8"};
   private static final String[][] KIND = {{"Breakfast", "Brunch"}, {"Lunch", "Déjeuner"}, {"Dinner", "Supper"}};

   record Up(int slot, double gain, long cost) {
      double factor() {
         return cost / gain;
      }
   }

   private static final Map<Integer, Up> UPS = new HashMap<>();
   private static final Set<Integer> STRAY = new HashSet<>();
   private static final Map<Entity, Integer> FOUND = new HashMap<>();
   private static int best = -1;
   private static int now = -1;
   private static boolean prestige;
   private static Object screen;
   private static int ticks;

   private Factory() {
   }

   private static double num(String s) {
      return Double.parseDouble(s.replace(",", ""));
   }

   /** Upgrade aus der Beschreibung; mult = Gesamtmultiplikator, cps = Schokolade je Sekunde. */
   static Up parse(int slot, String lore, double mult, double cps) {
      Matcher c = COST.matcher(lore);
      if (!c.find()) {
         return null;
      }
      double m = mult <= 0 ? 1 : mult, gain;
      Matcher x = slot == 41 ? GAIN_X.matcher(lore) : GAIN.matcher(lore);
      if (!x.find()) {
         return null;
      }
      double a = num(x.group(1));
      double b = x.find() ? num(x.group(1)) : -1;
      double diff = b < 0 ? a : b - a; // erste Stufe: nur ein Wert
      gain = slot == 41 ? cps / m * diff : diff * m;
      return gain <= 0 ? null : new Up(slot, gain, (long)num(c.group(1)));
   }

   static void tick(Minecraft mc) {
      long t = System.currentTimeMillis();
      HoppityConfig.Data d = HoppityConfig.D;
      if (d.towerReminder && d.towerUntil > 0L && t >= d.towerUntil && mc.player != null && Gui.inSkyBlock()) {
         if (t - d.towerUntil < 6 * 3_600_000L) {
            Fx.msg("§6[SkyNet]", "§7Your §dTime Tower §7has run out.");
            Fx.sound("block.note_block.chime", 1.2F, 0.6F);
         }
         d.towerUntil = 0L;
         HoppityConfig.save();
      }
      if (d.factoryHelper && mc.gui.screen() instanceof AbstractContainerScreen<?> s && Gui.title(s).equals("Chocolate Factory") && s.getMenu().slots.size() >= 54) {
         if (s != screen || ticks % 5 == 0) {
            read(s, t);
         }
         screen = s;
      } else {
         screen = null;
         STRAY.clear();
      }
      ticks++;
      eggs(mc, t);
   }

   private static void read(AbstractContainerScreen<?> s, long t) {
      UPS.clear();
      HoppityConfig.Data d = HoppityConfig.D;
      double mult = 1;
      Matcher m = MULT.matcher(lore(s, 45));
      if (m.find()) {
         mult = num(m.group(1));
      }
      m = Eggs.CHOC.matcher(Gui.name(s.getMenu().slots.get(13).getItem()));
      if (m.matches()) {
         d.chocolate = num(m.group(1));
         d.factoryAt = t;
      }
      for (int i : new int[]{45, 13}) {
         for (String l : Gui.lore(s.getMenu().slots.get(i).getItem())) {
            if ((m = CPS.matcher(l)).find()) {
               d.perSecond = num(m.group(1));
            }
         }
      }
      prestige = lore(s, 27).contains("Click to prestige!");
      best = -1;
      now = -1;
      for (int i = 28; i <= 41; i++) {
         if (i > 34 && i != 41 || !s.getMenu().slots.get(i).getItem().is(Items.PLAYER_HEAD)) {
            continue;
         }
         Up u = parse(i, lore(s, i), mult, d.perSecond);
         if (u != null) {
            UPS.put(i, u);
            if (best < 0 || u.factor() < UPS.get(best).factor()) {
               best = i;
            }
            if (u.cost <= d.chocolate && (now < 0 || u.factor() < UPS.get(now).factor())) {
               now = i;
            }
         }
      }
      for (int i = 0; i < 27; i++) {
         ItemStack st = s.getMenu().slots.get(i).getItem();
         String n = Gui.name(st);
         if (st.is(Items.PLAYER_HEAD) && (n.contains("CLICK ME!") || n.startsWith("Golden Rabbit -"))) {
            if (STRAY.add(i) && d.straySound) {
               Fx.sound("block.note_block.pling", n.startsWith("Golden") ? 2.0F : 1.4F, 0.8F);
            }
         } else {
            STRAY.remove(i);
         }
      }
   }

   private static String lore(AbstractContainerScreen<?> s, int slot) {
      return String.join(" ", Gui.lore(s.getMenu().slots.get(slot).getItem()));
   }

   static double chocolate(long t) {
      HoppityConfig.Data d = HoppityConfig.D;
      return d.chocolate + d.perSecond * (t - d.factoryAt) / 1000.0;
   }

   /** aus SlotFx.front */
   public static void slot(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Slot sl) {
      if (s != screen || screen == null) {
         return;
      }
      int i = sl.index, c = STRAY.contains(i) ? 0xFFFF50E0 : i == 27 && prestige ? 0xFF50FF70 : i == now ? 0xFF50FF70 : i == best ? 0xFFFFD040 : 0;
      if (c != 0) {
         g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, c & 0x60FFFFFF);
         g.fill(sl.x - 1, sl.y - 1, sl.x + 17, sl.y, c);
         g.fill(sl.x - 1, sl.y + 16, sl.x + 17, sl.y + 17, c);
         g.fill(sl.x - 1, sl.y, sl.x, sl.y + 16, c);
         g.fill(sl.x + 16, sl.y, sl.x + 17, sl.y + 16, c);
      }
   }

   public static void tooltip(ItemStack st, List<Component> lines) {
      if (!(screen instanceof AbstractContainerScreen<?> s)) {
         return;
      }
      for (Up u : UPS.values()) {
         if (s.getMenu().slots.get(u.slot).getItem() == st) {
            lines.addAll(info(u, System.currentTimeMillis()).stream().map(x -> (Component)Component.literal(x)).toList());
         }
      }
   }

   static List<String> info(Up u, long t) {
      List<String> out = new ArrayList<>();
      double have = chocolate(t), cps = HoppityConfig.D.perSecond;
      out.add("§6SkyNet §7+§f" + String.format(Locale.ROOT, "%,.1f", u.gain) + "§7/s, pays off in §f" + Fmt.dur((long)(u.factor() * 1000)) + (u.slot == best ? " §a(best)" : ""));
      if (have < u.cost && cps > 0) {
         out.add("§6SkyNet §7Affordable in §f" + Fmt.dur((long)((u.cost - have) / cps * 1000)));
      }
      return out;
   }

   static void onChat(String l) {
      Matcher m = TOWER.matcher(l);
      if (m.find()) {
         HoppityConfig.D.towerUntil = System.currentTimeMillis() + Integer.parseInt(m.group(1)) * 3_600_000L;
         HoppityConfig.save();
      }
   }

   /** Welches Ei die Textur zeigt, -1 = keins. */
   static int egg(String base64) {
      try {
         String s = new String(java.util.Base64.getDecoder().decode(base64), java.nio.charset.StandardCharsets.UTF_8);
         for (int i = 0; i < 3; i++) {
            if (s.contains(EGGS[i])) {
               return i;
            }
         }
      } catch (IllegalArgumentException ignored) {
      }
      return -1;
   }

   private static void eggs(Minecraft mc, long t) {
      if (!HoppityConfig.D.eggMarks || mc.level == null || mc.player == null || !Eggs.season(t)) {
         FOUND.clear();
         return;
      }
      if (ticks % 20 == 0) {
         FOUND.clear();
         if (!Gui.inSkyBlock()) {
            return;
         }
         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ArmorStand a) {
               ItemStack h = a.getItemBySlot(EquipmentSlot.HEAD);
               String tex = h.is(Items.PLAYER_HEAD) ? net.skynet.qol.PetHud.skinOf(h) : null;
               int k = tex == null ? -1 : egg(tex);
               if (k >= 0) {
                  FOUND.put(e, k);
               }
            }
         }
      }
      if (FOUND.isEmpty()) {
         return;
      }
      try (Gizmos.TemporaryCollection c = mc.collectPerTickGizmos()) {
         for (Map.Entry<Entity, Integer> e : FOUND.entrySet()) {
            Eggs.Egg egg = null;
            for (Eggs.Egg x : Eggs.ALL) {
               if ((x.name().equals(KIND[e.getValue()][0]) || x.name().equals(KIND[e.getValue()][1])) && Eggs.open(x, t)) {
                  egg = x;
               }
            }
            if (egg != null && e.getKey().isAlive()) {
               Marks.box(e.getKey().getBoundingBox().inflate(0.1), egg.color() & 0xFFFFFF, 3.0F, true);
               Marks.label(mc, e.getKey().position().add(0, 2.6, 0), egg.name() + " Egg", egg.color() & 0xFFFFFF);
            }
         }
      } catch (Throwable ignored) {
      }
   }

   public static String debug() {
      return "upgrades " + UPS.size() + ", best " + best + ", now " + now + ", stray " + STRAY.size() + ", eggs " + FOUND.size();
   }
}
