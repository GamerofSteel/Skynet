package net.skynet.fishing;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.phys.Vec3;
import net.skynet.common.Chat;
import net.skynet.common.Fx;
import net.skynet.common.HudCard;
import net.skynet.common.ItemSession;
import net.skynet.common.Sessions;
import net.skynet.common.Theme;
import net.skynet.slayer.Markers;

/** Fishing: Sea Creatures zählen (Session + Lebenszeit), „Fänge seit“, Double Hook, Bobber-Alarm, Strahl zu seltenen Mobs. */
public final class Fishing {
   static final Map<String, Long> SESSION = new LinkedHashMap<>();
   static long sessionTotal = 0L;
   static long activeMs = 0L;
   static long lastCatch = 0L;
   private static long lastTick = 0L;
   private static boolean doubleHook = false;
   private static long doubleAt = 0L;
   static String group = "Water";
   static SeaCreature last = null;
   // Bobber
   static long castAt = 0L;
   private static FishingHook hook = null;
   private static boolean bitten = false;
   /** Seltene Sea Creatures in der Nähe: {x, y, z, Entfernung, SeaCreature} */
   static final List<Object[]> RARE_NEAR = new ArrayList<>();
   private static int ticks = 0;
   static boolean debug = false;

   private Fishing() {
   }

   public static boolean active() {
      return lastCatch > net.skynet.common.World.levelAt() && System.currentTimeMillis() - lastCatch < 300_000L || castAt > 0L;
   }

   public static net.skynet.common.History.Now history() {
      return new net.skynet.common.History.Now("", activeMs, 0.0, sessionTotal);
   }

   public static void reset() {
      Sessions.clear("fishing");
      SESSION.clear();
      sessionTotal = 0L;
      activeMs = 0L;
      lastCatch = 0L;
   }

   public static void onChat(Component msg) {
      for (String raw : Theme.strip(msg.getString()).split("\n")) {
         String l = raw.trim();
         if (l.isEmpty() || Chat.isPlayer(l)) {
            continue;
         }
         if (l.contains("Double Hook")) {
            doubleHook = true;
            doubleAt = System.currentTimeMillis();
            continue;
         }
         SeaCreature c = SeaCreature.match(l);
         if (c != null) {
            int n = doubleHook && System.currentTimeMillis() - doubleAt < 3000L ? 2 : 1;
            if (n == 2) {
               FishingConfig.D.doubleHooks++;
            }
            doubleHook = false;
            caught(c, n);
            Creatures.caught(c.name(), n);
         }
      }
   }

   /** Gruppen der letzten 30 Fänge: daraus ergibt sich, was du gerade huntest (z. B. Hai-Event + normales Wasser parallel). */
   static final java.util.ArrayDeque<String> RECENT = new java.util.ArrayDeque<>();

   /** Aktuell gefischte Gegenden, häufigste zuerst (mind. 3 der letzten 30 Fänge, sonst die letzte). */
   static List<String> huntGroups() {
      Map<String, Integer> cnt = new java.util.LinkedHashMap<>();
      for (String g : RECENT) {
         cnt.merge(g, 1, Integer::sum);
      }
      List<String> out = new ArrayList<>();
      cnt.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(e -> {
         if (e.getValue() >= 3 || e.getKey().equals(group)) {
            out.add(e.getKey());
         }
      });
      if (out.isEmpty() && group != null) {
         out.add(group);
      }
      return out;
   }

   static void caught(SeaCreature c, int n) {
      long now = System.currentTimeMillis();
      if (lastCatch == 0L || now - lastCatch > 300_000L) {
         lastTick = now;
      }
      lastCatch = now;
      last = c;
      group = c.group();
      for (int i = 0; i < n; i++) {
         RECENT.addLast(group);
         if (RECENT.size() > 30) {
            RECENT.removeFirst();
         }
      }
      if (!Sessions.paused("fishing")) {
         SESSION.merge(c.name(), (long)n, Long::sum);
         sessionTotal += n;
      }
      FishingConfig.Data d = FishingConfig.D;
      d.total += n;
      d.caught.merge(c.name(), (long)n, Long::sum);
      long since = d.since.getOrDefault(c.name(), 0L);
      // „seit“-Zähler: jeder Fang zählt für ALLE anderen Sea Creatures (auch andere Gegenden), dieser auf 0
      for (SeaCreature o : SeaCreature.ALL) {
         if (o != c) {
            d.since.merge(o.name(), (long)n, Long::sum);
         }
      }
      d.since.put(c.name(), 0L);
      FishingConfig.save();
      if (debug) {
         Fx.msg("§3[Fishing debug]", c.colored() + " §7x" + n + " · since " + since);
      }
      if (d.rareAlert && c.rarity() >= d.alertMinRarity) {
         Fx.title(SeaCreature.COLOR[c.rarity()] + "§l" + c.name().toUpperCase(java.util.Locale.ROOT), SeaCreature.COLOR[c.rarity()] + SeaCreature.RARITY[c.rarity()]
            + (since > 0 ? " §7· after " + since + " catches" : ""), 50);
         Fx.sound("ui.toast.challenge_complete", 1.2F, 0.8F);
      }
      if (d.partyShare && c.rarity() >= d.alertMinRarity && net.skynet.common.Party.in) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.getConnection() != null) {
            mc.getConnection().sendCommand("pc [SkyNet] Caught " + c.name() + (n > 1 ? " x" + n : "") + (since > 0 ? " (" + since + " catches since last)" : ""));
         }
      }
   }

   public static void tick(Minecraft mc) {
      long now = System.currentTimeMillis();
      if (lastTick > 0L && lastCatch > 0L && now - lastCatch < 180_000L && !Sessions.paused("fishing")) {
         activeMs += Math.min(1000L, now - lastTick);
      }
      lastTick = now;
      if (mc.player == null || mc.level == null) {
         return;
      }
      FishingHook h = mc.player.fishing;
      if (h != hook) {
         hook = h;
         bitten = false;
         castAt = h == null ? 0L : now;
      }
      if (++ticks % 5 != 0) {
         return;
      }
      RARE_NEAR.clear();
      if (h == null && !active()) {
         return; // nur beim Fischen scannen
      }
      for (Entity e : mc.level.entitiesForRendering()) {
         if (e == mc.player) {
            continue;
         }
         List<String> names = net.skynet.common.World.names(e);
         if (names.isEmpty()) {
            continue;
         }
         String n = names.get(0);
         if (h != null && !bitten && n.equals("!!!") && e.distanceToSqr(h) < 4.0) {
            bitten = true;
            if (FishingConfig.D.bobberAlert) {
               Fx.sound("block.note_block.pling", 2.0F, 1.0F);
            }
         }
         if (FishingConfig.D.rareBeam && e.distanceToSqr(mc.player) < 64.0 * 64.0) {
            for (SeaCreature c : SeaCreature.ALL) {
               if (c.rarity() >= FishingConfig.D.beamMinRarity && n.contains(c.name()) && !n.contains("'s ")) {
                  Vec3 p = e.position();
                  RARE_NEAR.add(new Object[]{p.x, p.y - 1.0, p.z, Math.sqrt(e.distanceToSqr(mc.player)), c});
                  break;
               }
            }
         }
      }
   }

   public static void drawWorld(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      if (RARE_NEAR.isEmpty() || mc.gui.screen() != null) {
         return;
      }
      Markers.begin();
      for (Object[] p : new ArrayList<>(RARE_NEAR)) {
         SeaCreature c = (SeaCreature)p[4];
         Markers.point(g, (Double)p[0], (Double)p[1], (Double)p[2], c.argb(), c.colored() + " §7" + Math.round((Double)p[3]) + "m", true, true);
      }
   }

   static double perHour(double v) {
      return activeMs < 20_000L ? Double.NaN : v * 3_600_000.0 / activeMs;
   }

   public static boolean idle() {
      return lastCatch == 0L || System.currentTimeMillis() - lastCatch > 180_000L;
   }

   static HudCard card(boolean preview) {
      List<String> hunt = huntGroups();
      HudCard c = new HudCard("Fishing", HudCard.item("ROD_OF_THE_SEA", net.minecraft.world.item.Items.FISHING_ROD), 0xFF2BB8D9)
         .sub((hunt.isEmpty() ? "" : String.join(" + ", hunt) + " · ") + ItemSession.time(activeMs)).live(!idle());
      c.tiles(HudCard.Glyph.FISH, ItemSession.num(perHour(sessionTotal)), "Catches/h", 0xFF6FD8FF,
         HudCard.item("ENCHANTED_RAW_FISH", net.minecraft.world.item.Items.COD), String.valueOf(sessionTotal), "Session", 0xFFF2F5FA);
      if (FishingConfig.D.showBobber && castAt > 0L) {
         if (bitten) {
            c.banner("REEL IN!", HudCard.RED);
         } else {
            c.row(HudCard.Glyph.CLOCK, "Bobber", 0xFFB4BECF, "", (System.currentTimeMillis() - castAt) / 1000L + "s", 0xFFF2F5FA);
         }
      }
      if (last != null) {
         c.row(sea(last), last.name(), light(last), "", "last", 0xFF8D99AE);
      }
      // „Fänge seit“: seltene Sea Creatures der aktuellen Gegend
      boolean head = false;
      for (SeaCreature sc : SeaCreature.ALL) {
         if (FishingConfig.D.showSince && hunt.contains(sc.group()) && sc.rarity() >= FishingConfig.D.sinceMinRarity) {
            if (!head) {
               c.section("Catches since");
               head = true;
            }
            c.row(sea(sc), sc.name(), light(sc), "", String.valueOf(FishingConfig.D.since.getOrDefault(sc.name(), 0L)), 0xFFF2F5FA);
         }
      }
      if (!SESSION.isEmpty()) {
         c.section("Session");
         List<Map.Entry<String, Long>> es = new ArrayList<>(SESSION.entrySet());
         es.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
         for (int i = 0; i < Math.min(FishingConfig.D.topCreatures, es.size()); i++) {
            SeaCreature sc = SeaCreature.byName(es.get(i).getKey());
            c.row(sc == null ? null : sea(sc), es.get(i).getKey(), sc == null ? 0xFFF2F5FA : light(sc), "", "x" + es.get(i).getValue(), 0xFFF2F5FA);
         }
      } else if (preview) {
         c.note("Fish something to start…");
      }
      return c;
   }

   private static net.minecraft.world.item.ItemStack sea(SeaCreature sc) {
      return FishGamble.mob(sc, FishGamble.vanilla(sc.icon()));
   }

   /** Seltenheitsfarbe, aufgehellt für dunklen Grund (Blau und Lila sind sonst kaum lesbar). */
   private static int light(SeaCreature sc) {
      return sc.rarity() == 2 || sc.rarity() == 3 ? net.skynet.qol.BarArt.mix(sc.argb(), 0xFFFFFFFF, 0.3F) : sc.argb();
   }
}
