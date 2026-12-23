package net.skynet.diana;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.skynet.common.GroundItems;
import net.skynet.diana.Config.Drop;

public final class Drops {
   private static final Pattern DROP = Pattern.compile("^(RARE|VERY RARE|CRAZY RARE|PRAY TO RNGESUS|INSANE|ULTRA RARE) DROP!\\s+(.+)$");
   private static final Pattern DUG = Pattern.compile("^(?:[A-Za-z ]+! )?You dug out (?:an? )?(.+?)!$");
   private static final Deque<Drops.Pending> QUEUE = new ArrayDeque<>();
   private static final Map<String, Long> HANDLED = new ConcurrentHashMap<>();
   private static final Map<String, Long> HOLD = new ConcurrentHashMap<>();
   private static final Map<Integer, Long> PRE = new ConcurrentHashMap<>();
   private static final List<Object[]> WATCH = new ArrayList<>();

   private Drops() {
   }

   public static void onChat(String raw) {
      for (String line : Theme.strip(raw).split("\n")) {
         handle(line.trim(), false, null);
      }
   }

   static boolean handle(String line, boolean test, MythMob forced) {
      int chatRank = 0;
      Matcher m = DROP.matcher(line);
      String rest;
      if (m.matches()) {
         chatRank = switch (m.group(1)) {
            case "RARE" -> 1;
            case "VERY RARE" -> 2;
            case "CRAZY RARE" -> 3;
            default -> 4;
         };
         rest = m.group(2);
      } else {
         Matcher d = DUG.matcher(line);
         if (!d.matches()) {
            return false;
         }

         rest = d.group(1);
      }

      rest = rest.replaceAll("(?i)\\s*\\([^()]*magic\\s*find.*$", "").trim();
      rest = rest.replaceFirst("^You dug out (?:an? )?", "").replaceFirst("!$", "").trim();
      if (rest.startsWith("(") && rest.contains(")")) {
         rest = rest.substring(1, rest.lastIndexOf(41));
      }

      rest = rest.replaceFirst("^\\d+x\\s+", "").replaceFirst("\\s+x\\d+$", "").trim();
      String chatName = Theme.clean(rest);
      if (chatName.isEmpty()) {
         return false;
      }

      MythMob owner = forced;
      MythMob.DropInfo di = null;
      if (owner != null) {
         di = owner.findDrop(chatName);
      }

      MythMob last = Mobs.lastMob;
      if (di == null && last != null && System.currentTimeMillis() - Mobs.lastMobAt < 120000L) {
         di = last.findDrop(chatName);
         if (di != null) {
            owner = last;
         }
      }

      if (di == null) {
         di = MythMob.TREASURE.findDrop(chatName);
         if (di != null) {
            owner = MythMob.TREASURE;
         }
      }

      if (di == null) {
         di = MythMob.findAny(chatName);
         if (di != null) {
            owner = MythMob.ownerOf(di);
         }
      }

      if (di == null) {
         return false;
      }

      if (!test && !Burrows.active()) {
         return false;
      }

      String name = di.name();
      long now = System.currentTimeMillis();
      if (!test) {
         Long l = HANDLED.get(name.toLowerCase(Locale.ROOT));
         if (l != null && now - l < 3000L) {
            return true;
         }

         HANDLED.put(name.toLowerCase(Locale.ROOT), now);
         Burrows.lastActivity = now;
      }

      int rank = Math.max(chatRank, di.rank());
      String id = SkyItems.idOf(di);
      String key = owner == null ? "" : owner.name();
      int before = (int)Config.D.drops.stream().filter(d -> d.name.equalsIgnoreCase(name)).count();
      if (!test) {
         Config.D.drops.add(new Drop(name, id, key, rank));

         while (Config.D.drops.size() > 5000) {
            Config.D.drops.remove(0);
         }

         Config.saveNow();
      }

      synchronized (WATCH) {
         WATCH.add(new Object[]{name.toLowerCase(Locale.ROOT), now + 8000L});
      }

      boolean treasure = owner == MythMob.TREASURE;
      boolean sphinxReward = !test && Sphinx.rewardWindow() && owner != MythMob.SPHINX;
      boolean allowed = !treasure || Config.D.spinTreasure;
      int need = treasure ? Config.D.treasureMinRank : Math.min(Config.D.minRank, 5);
      String sync = makeSync();
      if (!test && Config.D.partyDrops && allowed && !sphinxReward && rank >= Math.max(1, need)) {
         sendParty(name, owner, rank, sync);
      }

      if (test || Config.D.spin && allowed && !sphinxReward && rank >= need) {
         HOLD.put(name.toLowerCase(Locale.ROOT), now + 300000L);
         if (test) {
            net.skynet.common.Clip.test(name);
         }
         synchronized (QUEUE) {
            QUEUE.add(new Drops.Pending(name, id, owner, rank, 0.0, before + (test ? 0 : 1), before == 0, null, sync));
         }

         Minecraft.getInstance().execute(() -> openNext(Minecraft.getInstance()));
      }

      return true;
   }

   /** Gleiches Format wie bei den Slayer-Drops; damit läuft der Spin bei allen in der Party gleich ab. */
   static String makeSync() {
      return Integer.toHexString(ThreadLocalRandom.current().nextInt())
         + "-" + Math.max(0, Math.min(3, Config.D.gambleMode))
         + "-" + Math.max(0, Math.min(100, Config.D.teaseChance))
         + "-" + Math.max(3, Math.min(15, Config.D.spinSec))
         + "-0-0";
   }

   static String message(String name, MythMob owner, int rank, String sync) {
      return "[SkyNet] RNG Drop: " + name + (owner != null ? " (" + owner.display + ")" : "") + " R" + Math.max(1, Math.min(5, rank)) + " #" + sync;
   }

   private static void sendParty(String name, MythMob owner, int rank, String sync) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getConnection() != null && net.skynet.common.Party.in) {
         mc.getConnection().sendCommand("pc " + message(name, owner, rank, sync));
      }
   }

   /** Drop eines Mitspielers: fertiger Spin für das kleine Fenster, null = kein Diana-Drop */
   public static java.util.function.Supplier<net.skynet.common.SpinScreen> party(String who, String item, String mob, int rank, String sync) {
      MythMob t = null;
      for (MythMob m : MythMob.values()) {
         if (mob != null && m.display.equalsIgnoreCase(mob.trim())) {
            t = m;
         }
      }
      MythMob.DropInfo di = t != null ? t.findDrop(item) : mob == null ? MythMob.findAny(item) : null;
      if (t == null && di == null) {
         return null;
      }
      MythMob owner = t != null ? t : MythMob.ownerOf(di);
      String name = di != null ? di.name() : item;
      String id = di != null ? SkyItems.idOf(di) : SkyItems.idOf(item);
      int r = rank > 0 ? Math.min(5, rank) : di != null ? Math.max(1, di.rank()) : 3;
      return () -> new SpinScreen(new Drops.Pending(name, id, owner, r, 0.0, 0, false, who, sync));
   }

   public static void tick(Minecraft mc) {
      if (mc.player != null) {
         capture(mc);
         openNext(mc);
      }
   }

   private static void openNext(Minecraft mc) {
      if (mc.player != null && mc.gui.screen() == null) {
         Drops.Pending p;
         synchronized (QUEUE) {
            p = QUEUE.poll();
         }

         if (p != null) {
            mc.gui.setScreen(new SpinScreen(p));
         }
      }
   }

   public static void spinFinished(String name) {
      if (name != null) {
         HOLD.remove(Theme.clean(name).toLowerCase(Locale.ROOT));
      }
   }

   public static boolean hideOnGround(ItemEntity e) {
      if (!Config.D.spin) {
         return false;
      }

      if (HOLD.isEmpty() && PRE.isEmpty() && !Burrows.active()) {
         return false;
      }

      String n = GroundItems.name(e);
      if (n.isEmpty()) {
         return false;
      }

      long now = System.currentTimeMillis();

      for (Entry<String, Long> h : HOLD.entrySet()) {
         if (h.getValue() >= now) {
            if (n.equals(h.getKey()) || n.contains(h.getKey()) || h.getKey().contains(n) && n.length() >= 4) {
               return true;
            }
         } else {
            HOLD.remove(h.getKey());
         }
      }

      Long until = PRE.get(e.getId());
      if (until != null) {
         return until > now;
      }

      if (Burrows.active() && e.tickCount <= 100 && rare(n)) {
         if (PRE.size() > 200) {
            PRE.values().removeIf(v -> v < now);
         }

         PRE.put(e.getId(), now + 6000L);
         return true;
      } else {
         return false;
      }
   }

   private static boolean rare(String groundName) {
      if (groundName.equals("enchanted book")) {
         return true;
      }

      int min = Math.max(1, Config.D.minRank);

      for (MythMob t : MythMob.values()) {
         for (MythMob.DropInfo di : t.allDrops()) {
            if (di.rank() >= min && di.matchLen(groundName) > 0) {
               return true;
            }
         }
      }

      return false;
   }

   private static void capture(Minecraft mc) {
      List<String> want = new ArrayList<>();
      synchronized (WATCH) {
         long now = System.currentTimeMillis();
         WATCH.removeIf(o -> (Long)o[1] < now);

         for (Object[] o : WATCH) {
            want.add((String)o[0]);
         }
      }

      if (!want.isEmpty()) {
         for (ItemStack st : mc.player.getInventory().getNonEquipmentItems()) {
            if (!st.isEmpty()) {
               String n = Theme.clean(st.getHoverName().getString()).toLowerCase(Locale.ROOT);

               for (String w : want) {
                  if (n.equals(w) || n.startsWith(w + " ") || n.endsWith(" " + w)) {
                     ItemTex.capture(w, st);
                     synchronized (WATCH) {
                        WATCH.removeIf(o -> o[0].equals(w));
                        break;
                     }
                  }
               }
            }
         }
      }
   }

   public static int count(MythMob t, String name) {
      int n = 0;

      for (Drop d : Config.D.drops) {
         if (d.mob.equals(t.name()) && d.name.equalsIgnoreCase(name)) {
            n++;
         }
      }

      return n;
   }

   public static void adjust(MythMob t, MythMob.DropInfo di, int delta) {
      if (delta > 0) {
         Drop d = new Drop(di.name(), SkyItems.idOf(di), t.name(), di.rank());
         d.manual = true;
         d.at = 0L;
         Config.D.drops.add(0, d);
      } else {
         int idx = -1;

         for (int i = 0; i < Config.D.drops.size(); i++) {
            Drop d = Config.D.drops.get(i);
            if (d.mob.equals(t.name()) && d.name.equalsIgnoreCase(di.name())) {
               idx = i;
               if (d.manual) {
                  break;
               }
            }
         }

         if (idx < 0) {
            return;
         }

         Config.D.drops.remove(idx);
      }

      Config.save();
   }

   public static void simulate(MythMob t) {
      ThreadLocalRandom r = ThreadLocalRandom.current();
      if (t == null) {
         t = MythMob.values()[r.nextInt(MythMob.values().length)];
      }

      List<MythMob.DropInfo> pool = t.allDrops().stream().filter(dx -> dx.rank() >= Math.max(1, Math.min(Config.D.minRank, 3))).toList();
      if (pool.isEmpty()) {
         pool = t.allDrops();
      }

      int total = 0;

      for (MythMob.DropInfo d : pool) {
         total += d.reelWeight();
      }

      int x = r.nextInt(Math.max(1, total));
      MythMob.DropInfo pick = pool.get(0);

      for (MythMob.DropInfo d : pool) {
         x -= d.reelWeight();
         if (x < 0) {
            pick = d;
            break;
         }
      }

      DianaClient.msg(
         Theme.tr("§7Simuliere einen Drop von §f", "§7Simulating a drop from §f")
            + t.display
            + Theme.tr(" §7(nur bei dir, nicht im Verlauf).", " §7(only on your screen, not saved).")
      );
      handle("RARE DROP! (" + pick.name() + ")", true, t);
   }

   public record Pending(String name, String id, MythMob type, int rank, double mf, int count, boolean first, String from, String sync) {
   }
}
