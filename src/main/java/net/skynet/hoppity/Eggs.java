package net.skynet.hoppity;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Items;
import net.skynet.Events;
import net.skynet.Fmt;
import net.skynet.common.Fx;
import net.skynet.common.HudCard;
import net.skynet.common.ItemSession;
import net.skynet.qol.Gui;

/** Hoppity's Hunt: sechs Eier im Wechsel von zwei SkyBlock-Tagen (7, 14 und 21 Uhr) und Stand der Chocolate Factory. */
public final class Eggs {
   record Egg(String name, int hour, boolean alt, int color) {
   }

   static final List<Egg> ALL = List.of(new Egg("Breakfast", 7, false, 0xFFFFB03A), new Egg("Lunch", 14, false, 0xFF6C8CFF), new Egg("Dinner", 21, false, 0xFF55E67A),
      new Egg("Brunch", 7, true, 0xFFFFB03A), new Egg("Déjeuner", 14, true, 0xFF6C8CFF), new Egg("Supper", 21, true, 0xFF55E67A));
   private static final long HOUR = Events.DAY / 24L;
   static final Pattern SPAWN = Pattern.compile("^HOPPITY'S HUNT A Chocolate (\\S+) Egg has appeared!");
   static final Pattern FOUND = Pattern.compile("^HOPPITY'S HUNT You found a Chocolate (\\S+) Egg ");
   static final Pattern AGAIN = Pattern.compile("^You have already collected this Chocolate (\\S+) Egg!");
   static final Pattern SEC = Pattern.compile("^([\\d.,]+) per second");
   static final Pattern CHOC = Pattern.compile("^([\\d,]+) Chocolate$");
   static final Pattern CHARGES = Pattern.compile("^Charges: (\\d+)/(\\d+)");
   static final Pattern NEXT = Pattern.compile("^Next Charge: (.+)$");
   static final Pattern ACTIVE = Pattern.compile("^Status: ACTIVE (.+)$");
   static final Pattern DUR = Pattern.compile("(\\d+)([dhms])");
   private static int rabbits = 0;
   private static int fresh = 0;

   private Eggs() {
   }

   /** Beginn des SkyBlock-Tags. */
   private static long day(long now) {
      return now - Math.floorMod(now - Events.SB0, Events.DAY);
   }

   /** Tag 1 des Jahres hat Breakfast, Tag 2 Brunch (ein Jahr hat 372 Tage, der Wechsel bleibt gleich). */
   private static boolean alt(long dayStart) {
      return Math.floorMod((dayStart - Events.SB0) / Events.DAY, 2L) == 1L;
   }

   /** Nächster Zeitpunkt, an dem dieses Ei erscheint. */
   static long next(Egg e, long now) {
      long d = day(now);
      if (alt(d) != e.alt) {
         d += Events.DAY;
      }
      long t = d + e.hour * HOUR;
      return t > now ? t : t + 2L * Events.DAY;
   }

   static long last(Egg e, long now) {
      return next(e, now) - 2L * Events.DAY;
   }

   static boolean season(long now) {
      return Math.floorMod(now - Events.SB0, Events.YEAR) < 3L * Events.MONTH;
   }

   /** Ei liegt gerade irgendwo und ist noch nicht gefunden. */
   static boolean open(Egg e, long now) {
      long l = last(e, now);
      return season(l) && HoppityConfig.D.found.getOrDefault(e.name, 0L) < l;
   }

   static void onChat(String l) {
      long now = System.currentTimeMillis();
      Matcher m = FOUND.matcher(l);
      if (m.find()) {
         HoppityConfig.D.found.put(m.group(1), now);
         HoppityConfig.save();
         return;
      }
      m = AGAIN.matcher(l);
      if (m.find()) {
         HoppityConfig.D.found.put(m.group(1), now);
         HoppityConfig.save();
         return;
      }
      if (SPAWN.matcher(l).find()) {
         if (HoppityConfig.D.eggSound) {
            Fx.sound("block.note_block.chime", 1.5F, 0.5F);
         }
         return;
      }
      if (l.startsWith("NEW RABBIT!")) {
         rabbits++;
         fresh++;
      } else if (l.startsWith("DUPLICATE RABBIT!")) {
         rabbits++;
      }
   }

   static long dur(String s) {
      long ms = 0L;
      Matcher m = DUR.matcher(s);
      while (m.find()) {
         ms += Long.parseLong(m.group(1)) * switch (m.group(2)) {
            case "d" -> 86_400_000L;
            case "h" -> 3_600_000L;
            case "m" -> 60_000L;
            default -> 1000L;
         };
      }
      return ms;
   }

   /** Offenes Factory-Menü lesen. */
   static void read(AbstractContainerScreen<?> s) {
      if (!Gui.title(s).equals("Chocolate Factory")) {
         return;
      }
      long now = System.currentTimeMillis();
      HoppityConfig.Data d = HoppityConfig.D;
      for (Slot sl : s.getMenu().slots) {
         if (sl.container instanceof Inventory || sl.getItem().isEmpty()) {
            continue;
         }
         Matcher m = CHOC.matcher(Gui.name(sl.getItem()));
         if (m.matches()) {
            d.chocolate = Double.parseDouble(m.group(1).replace(",", ""));
            d.factoryAt = now;
         }
         boolean tower = Gui.name(sl.getItem()).startsWith("Time Tower");
         if (tower) {
            d.towerUntil = 0L;
            d.towerNext = 0L;
         }
         for (String l : Gui.lore(sl.getItem())) {
            if (d.factoryAt == now && (m = SEC.matcher(l)).find()) {
               d.perSecond = Double.parseDouble(m.group(1).replace(",", ""));
            }
            if (!tower) {
               continue;
            }
            if ((m = CHARGES.matcher(l)).find()) {
               d.towerCharges = Integer.parseInt(m.group(1));
               d.towerMax = Integer.parseInt(m.group(2));
            } else if ((m = NEXT.matcher(l)).find()) {
               d.towerNext = now + dur(m.group(1));
            } else if ((m = ACTIVE.matcher(l)).find()) {
               d.towerUntil = now + dur(m.group(1));
            }
         }
      }
      HoppityConfig.save();
   }

   static boolean visible() {
      long now = System.currentTimeMillis();
      if (!HoppityConfig.D.hud || !season(now) || !Gui.inSkyBlock()) {
         return false;
      }
      return !HoppityConfig.D.hideWhenDone || ALL.stream().anyMatch(e -> open(e, now));
   }

   static HudCard card(boolean preview) {
      long now = System.currentTimeMillis();
      int open = (int)ALL.stream().filter(e -> open(e, now)).count();
      HudCard c = new HudCard("Hoppity's Hunt", HudCard.item("CHOCOLATE_EGG", Items.EGG), 0xFFFF8AD0).sub(rabbits > 0 ? rabbits + " rabbits · " + fresh + " new" : "");
      if (open > 0) {
         c.live(true);
         c.banner(open + (open == 1 ? " EGG TO FIND" : " EGGS TO FIND"), 0xFF4CF07A);
      }
      for (Egg e : ALL) {
         boolean o = open(e, now);
         long t = next(e, now) - now;
         c.row(null, "● " + e.name, o ? e.color : 0xFF6B7486, "", o ? "open · " + Fmt.dur(t) : "in " + Fmt.dur(t), o ? 0xFFF2F5FA : 0xFF8D99AE);
      }
      HoppityConfig.Data d = HoppityConfig.D;
      if (d.chocolateFactory && d.factoryAt > 0L) {
         c.section("Chocolate Factory");
         c.row(null, "Chocolate", 0xFFB4BECF, "", "~" + ItemSession.num(d.chocolate + d.perSecond * (now - d.factoryAt) / 1000.0), HudCard.GOLD);
         c.row(null, "Per second", 0xFFB4BECF, "", String.format(Locale.ROOT, "%,.0f", d.perSecond), 0xFFF2F5FA);
         if (d.towerCharges >= 0) {
            boolean on = now < d.towerUntil;
            int ch = Math.min(d.towerMax, d.towerCharges + (d.towerNext > 0L && now >= d.towerNext ? 1 + (int)((now - d.towerNext) / 28_800_000L) : 0));
            c.row(HudCard.Glyph.CLOCK, "Time Tower", on ? 0xFF4CF07A : 0xFFB4BECF, "", on ? "active " + Fmt.dur(d.towerUntil - now) : ch + "/" + d.towerMax + " charges",
               ch >= d.towerMax && !on ? 0xFFFFC23D : 0xFFF2F5FA);
         }
      }
      return c;
   }
}
