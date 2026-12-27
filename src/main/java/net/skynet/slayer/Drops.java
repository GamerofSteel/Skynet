package net.skynet.slayer;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.skynet.common.Cinematic;
import net.skynet.common.GroundItems;
import net.skynet.common.Party;

public final class Drops {
   private static final java.util.Set<String> FIXED_RANK = java.util.Set.of("Ever Regenerating Heart");
   private static final Pattern DROP = Pattern.compile("^(RARE|VERY RARE|CRAZY RARE|PRAY TO RNGESUS|INSANE|ULTRA RARE|RNGESUS INCARNATE) DROP!\\s+(.+)$");
   private static final Pattern PARTY = Pattern.compile(
      "^Party > (?:\\[[^\\]]+\\] )?([A-Za-z0-9_]{1,16})\\s*[^:]*: \\[SkyNet\\] RNG Drop: (.+?)(?: \\((.+?)\\))?(?: R(\\d))?(?: #([0-9a-f]{1,8}(?:-\\d{1,3}){4,10}))?$"
   );
   // Dyes kommen nicht als "RARE DROP!", sondern z. B. als "WOW! [MVP+] Name found a Matcha Dye #12!"
   private static final Pattern DYE_FOUND = Pattern.compile(
      "^(?:[A-Z][A-Z !]*?! )?(?:\\[[^\\]]+\\] )?([A-Za-z0-9_]{1,16}) (?:found|dropped|got|obtained|looted) (?:an? |the )?(?:\\d+x )?([A-Za-z' -]+? Dye)(?: #[\\d,.]+)?(?: \\(.*\\))?\\s*!?$"
   );
   private static final Pattern DYE_DROP = Pattern.compile("^[A-Z][A-Z !]*?DROP!\\s+\\(?(?:\\d+x )?([A-Za-z' -]+? Dye)\\)?.*$");
   private static final Map<String, Long> DYE_AT = new ConcurrentHashMap<>();
   private static final Pattern PURCHASE = Pattern.compile(
      "(?i)^(\\[Bazaar\\]|\\[Auction\\]|You purchased|You bought|Bought |BIN Auction|You claimed|Buy Order|Sell Offer|Escrow|Trade completed|You collected|from your Sacks|Moved \\d+)"
   );
   private static final Map<String, Long> HOLD = new ConcurrentHashMap<>();
   private static final Map<Integer, Long> PRE = new ConcurrentHashMap<>();
   private static final Map<Integer, Long> SEEN_AT = new ConcurrentHashMap<>();
   private static final Set<Integer> BOUND = ConcurrentHashMap.newKeySet();
   private static volatile long lastPartyDropAt = 0L;
   private static final Deque<Drops.Pending> QUEUE = new ArrayDeque<>();
   /** Eigener Drop im laufenden Mini-Fenster, null bei einem Party-Drop. */
   private static Drops.Pending miniOwn;
   /** Diana-Drops aus der Party; laufen wie Slayer-Drops im kleinen Fenster */
   private static final Deque<java.util.function.Supplier<net.skynet.common.SpinScreen>> OTHERS = new ArrayDeque<>();
   private static final Set<String> BOSS_ONLY = Set.of("Enchanted Blaze Powder");
   private static final List<Object[]> WATCH = new ArrayList<>();
   private static volatile long lastDropChatAt = 0L;
   private static volatile long lastPurchaseAt = 0L;
   private static volatile long lastContainerAt = 0L;
   private static volatile long ownAt = 0L;
   private static final String[] SILENT = new String[]{"paragon shard"};
   private static final Map<String, Integer> SILENT_COUNT = new HashMap<>();
   private static final Map<String, Long> CHAT_DROP_AT = new ConcurrentHashMap<>();
   private static final Map<String, Long> INV_HANDLED = new ConcurrentHashMap<>();
   private static Object silentLevel = null;
   private static int silentTicks = 0;

   private Drops() {
   }

   /** Spoiler-Schutz: eigene Drops, deren Reveal noch läuft. Profit, Chart, HUD-Listen sehen sie erst danach. */
   private static final List<Config.Drop> VEILED = new ArrayList<>();
   private static double veiledCoins = 0.0;
   public static int veilGen = 0;

   public static boolean veiled(Config.Drop d) {
      synchronized (VEILED) {
         for (Config.Drop v : VEILED) {
            if (v == d) {
               return true;
            }
         }
         return false;
      }
   }

   /** Läuft gerade (oder gleich) ein Spin/Reveal? */
   static boolean revealing(Minecraft mc) {
      synchronized (QUEUE) {
         if (!QUEUE.isEmpty()) {
            return true;
         }
      }
      return mc.gui.screen() instanceof Cinematic || Hud.miniBusy();
   }

   /** Nach dem Reveal: verschleierte Drops in Profit/Chart/HUD freigeben. */
   private static void unveil(Minecraft mc) {
      synchronized (VEILED) {
         if (VEILED.isEmpty() || revealing(mc)) {
            return;
         }
         VEILED.clear();
         Session.addNow(veiledCoins);
         veiledCoins = 0.0;
         veilGen++;
      }
   }

   /**
    * Vollbild-Spin läuft oder steht an → ganze Hotbar ausblenden. Während eines Cocoons oder Mini-Spins kämpft man weiter und
    * braucht sie, dort verdeckt HotbarVeil nur den Platz mit dem Drop.
    */
   static boolean spinSoon() {
      return Minecraft.getInstance().gui.screen() instanceof Cinematic
         || Config.D.spin && !Slayer.cocoonActive() && !Hud.miniBusy() && ownQueued(p -> true);
   }

   private static boolean ownQueued(java.util.function.Predicate<Drops.Pending> want) {
      synchronized (QUEUE) {
         for (Drops.Pending p : QUEUE) {
            if (p.from() == null && want.test(p)) {
               return true;
            }
         }
      }
      return false;
   }

   /** Wartet oder läuft gerade ein Spin für dieses eigene Item? (Name aufgeräumt und klein) */
   static boolean ownSpin(String name) {
      Drops.Pending p = miniOwn;
      return p != null && Hud.miniBusy() && isDrop(name, p) || ownQueued(q -> isDrop(name, q));
   }

   /** Bücher heißen im Inventar nur „Enchanted Book“, die Verzauberung steht erst in der Beschreibung. */
   private static boolean isDrop(String name, Drops.Pending p) {
      SlayerType.DropInfo di = SlayerType.info(p.name());
      return di != null && "ENCHANTED_BOOK".equals(di.fixedId()) && name.contains("enchanted book")
         || sameItem(name, Theme.clean(p.name()).toLowerCase(Locale.ROOT));
   }

   /** Item schon da, Chat-Meldung noch nicht: Sieht es nach einem Drop aus, für den gleich ein Spin kommt? */
   static boolean maybeDrop(String name) {
      long now = System.currentTimeMillis();
      return Config.D.spin && now - lastContainerAt > 1000L && (dropWindow(now) || Slayer.killPending()) && looksLikeRngDrop(name);
   }

   public static boolean spinPending() {
      synchronized (QUEUE) {
         if (!QUEUE.isEmpty()) {
            return true;
         }
      }

      return Minecraft.getInstance().gui.screen() instanceof Cinematic || !HOLD.isEmpty();
   }

   public static boolean hideOnGround(ItemEntity e) {
      if (!Config.D.spin) {
         return false;
      }

      long now = System.currentTimeMillis();
      if (e.tickCount > 40 && BOUND.isEmpty() && HOLD.isEmpty() && PRE.isEmpty()) {
         return false;
      }

      int id = e.getId();
      if (BOUND.contains(id)) {
         if (spinPending()) {
            return true;
         }

         BOUND.clear();
      }

      Long until = PRE.get(id);
      String n = GroundItems.name(e);
      if (!n.isEmpty()) {
         for (Entry<String, Long> h : HOLD.entrySet()) {
            if (h.getValue() < now) {
               HOLD.remove(h.getKey());
            } else if (sameItem(n, h.getKey())) {
               BOUND.add(id);
               return true;
            }
         }
      }

      if (until != null) {
         if (until > now && !n.isEmpty() && until - now < 6000L && looksLikeRngDrop(n)) {
            PRE.put(id, now + 8000L);
         }

         return until > now;
      } else {
         if (e.tickCount > 40) {
            return false;
         }

         if (SEEN_AT.size() > 400) {
            SEEN_AT.values().removeIf(v -> now - v > 30000L);
         }

         SEEN_AT.putIfAbsent(id, now);
         if (!dropWindow(now)) {
            return false;
         }

         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.player.distanceToSqr(e) > 1024.0) {
            return false;
         }

         if (PRE.size() > 300) {
            PRE.values().removeIf(v -> v < now);
            SEEN_AT.values().removeIf(v -> now - v > 60000L);
         }

         PRE.put(id, now + (!n.isEmpty() && looksLikeRngDrop(n) ? 8000 : 1800));
         return true;
      }
   }

   private static boolean dropWindow(long now) {
      return Slayer.status == Slayer.Status.BOSS || now - Slayer.completeAt < 5000L || now - lastDropChatAt < 3000L || partyWindow(now);
   }

   private static boolean partyWindow(long now) {
      return Config.D.partyRolls && (Entities.otherBossNear || now - Entities.otherBossGoneAt < 5000L || now - lastPartyDropAt < 3000L);
   }

   private static boolean looksLikeRngDrop(String groundName) {
      if (groundName.equals("enchanted book")) {
         return true;
      }

      SlayerType cur = Slayer.type != null ? Slayer.type : Slayer.lastType;
      int min = Math.max(1, Config.minRank(cur));
      boolean all = cur == null || partyWindow(System.currentTimeMillis());

      for (SlayerType t : all ? SlayerType.values() : new SlayerType[]{cur}) {
         for (SlayerType.DropInfo di : t.allDrops()) {
            if (di.rank() >= min && di.matchLen(groundName) > 0) {
               return true;
            }
         }
      }

      return false;
   }

   private static boolean sameItem(String ground, String drop) {
      return ground.equals(drop) || ground.contains(drop) || drop.contains(ground) && ground.length() >= 4;
   }

   private static void bindRecent() {
      long now = System.currentTimeMillis();

      for (Entry<Integer, Long> en : SEEN_AT.entrySet()) {
         if (now - en.getValue() < 6000L) {
            BOUND.add(en.getKey());
         }
      }
   }

   public static void spinFinished(String name) {
      if (name != null) {
         HOLD.remove(Theme.clean(name).toLowerCase(Locale.ROOT));
      }

      if (!spinPending()) {
         BOUND.clear();
         PRE.clear();
      }
   }

   public static void repairHistory() {
      boolean changed = false;
      if (!Config.D.learned.isEmpty()) {
         Config.D.learned.clear();
         changed = true;
      }

      changed |= Config.D.drops.removeIf(dx -> !dx.manual && SlayerType.info(fixName(dx.name)) == null && dx.rank < 2);

      for (Config.Drop d : Config.D.drops) {
         SlayerType.DropInfo di = SlayerType.info(fixName(d.name));
         if (di != null && di.rank() != d.rank) { // auch Herabstufung (z. B. Overflux Capacitor → Crazy Rare)
            d.rank = di.rank();
            Session.forget(d.slayer); // „Bosse seit“ neu berechnen
            changed = true;
         }

         String f = di != null ? di.name() : fixName(d.name);
         if (!f.equals(d.name)) {
            d.name = f;
            d.id = di != null ? SkyItems.idOf(di) : SkyItems.idOf(f);
            changed = true;
         }

         if (d.magicFind != 0.0) {
            d.magicFind = 0.0;
            changed = true;
         }
      }

      if (changed) {
         Config.save();
         ItemTex.clearCache();
      }
   }

   private static String fixName(String s) {
      if (s == null) {
         return "";
      }

      String r = s.replaceAll("(?i)\\)?\\s*\\([^()]*magic\\s*find.*$", "").trim();
      if (r.startsWith("(")) {
         r = r.substring(1);
      }

      if (r.endsWith(")") && !r.contains("(")) {
         r = r.substring(0, r.length() - 1);
      }

      return r.replaceFirst("^\\d+x\\s+", "").replaceFirst("\\s+x\\d+$", "").trim();
   }

   static String makeSync(int rank) {
      int seed = ThreadLocalRandom.current().nextInt();
      boolean myst = Config.D.mystery && Config.D.reveal; // jeder Spin mit ?
      return Integer.toHexString(seed)
         + "-"
         + Math.max(0, Math.min(3, Config.D.gambleMode))
         + "-"
         + Math.max(0, Math.min(100, Config.D.teaseChance))
         + "-"
         + Math.max(3, Math.min(15, Config.D.spinSec))
         + "-"
         + (!myst ? 0 : (Config.D.mysteryWin ? 2 : 1))
         + "-"
         + (Config.D.reveal && (rank >= 4 || myst) ? 1 : 0);
   }

   public static long[] parseSync(String s) {
      if (s == null) {
         return null;
      }

      try {
         // Tolerant: Felder 0-4 sind Pflicht, Feld 5 (Reveal) optional, weitere Felder (neuere Versionen) werden ignoriert.
         String[] p = s.split("-");
         long seed = Long.parseLong(p[0], 16);
         int mode = Math.max(0, Math.min(3, Integer.parseInt(p[1])));
         int tease = Math.max(0, Math.min(100, Integer.parseInt(p[2])));
         int sec = Math.max(3, Math.min(15, Integer.parseInt(p[3])));
         int myst = Math.max(0, Math.min(2, Integer.parseInt(p[4])));
         return p.length > 5
            ? new long[]{seed, mode, tease, sec, myst, Integer.parseInt(p[5]) == 1 ? 1 : 0}
            : new long[]{seed, mode, tease, sec, myst};
      } catch (Exception e) {
         return null;
      }
   }

   public static void onChat(String raw) {
      for (String line : Theme.strip(raw).split("\n")) {
         String l = line.trim();
         if (PURCHASE.matcher(l).find()) {
            lastPurchaseAt = System.currentTimeMillis();
         }

         net.skynet.Safe.run("mf forge chat", () -> MfForge.onChat(l));
         if (net.skynet.Safe.get("fragments chat", () -> Fragments.onChat(l), false)) {
            continue;
         }

         if (!party(l) && !handle(l, false)) {
            dye(l);
         }
      }
   }

   /** Erkennt Dye-Drops, die Hypixel mit einer eigenen Chat-Nachricht meldet. */
   private static boolean dye(String line) {
      if (!line.contains("Dye") || line.startsWith("Party >") || line.startsWith("Guild >") || line.startsWith("Co-op >") || line.startsWith("From ") || line.startsWith("To ")) {
         return false;
      }

      String dyeName = null;
      Matcher m = DYE_FOUND.matcher(line);
      if (m.matches()) {
         Minecraft mc = Minecraft.getInstance();
         String who = m.group(1);
         boolean me = who.equalsIgnoreCase("You") || mc.player != null && who.equalsIgnoreCase(mc.player.getName().getString());
         if (!me) {
            return false;
         }

         dyeName = m.group(2).trim();
      } else {
         Matcher d = DYE_DROP.matcher(line);
         if (!d.matches()) {
            return false;
         }

         dyeName = d.group(1).trim();
      }

      SlayerType.DropInfo di = SlayerType.info(dyeName);
      if (di == null || !di.name().endsWith(" Dye")) {
         return false;
      }

      long now = System.currentTimeMillis();
      String key = di.name().toLowerCase(Locale.ROOT);
      Long chat = CHAT_DROP_AT.get(key);
      Long seen = DYE_AT.get(key);
      if (chat != null && now - chat < 15000L || seen != null && now - seen < 15000L) {
         return true;
      }

      boolean ok = handle((di.rank() >= 5 ? "PRAY TO RNGESUS" : "CRAZY RARE") + " DROP! (" + di.name() + ")", false);
      if (ok) {
         DYE_AT.put(key, now);
      }

      return ok;
   }

   /** Menge aus „2x Foul Flesh“ oder „Foul Flesh x2“, sonst 1. */
   static int amount(String s) {
      Matcher a = AMOUNT.matcher(s.trim());
      if (!a.find()) {
         return 1;
      }
      try {
         int n = Integer.parseInt((a.group(1) != null ? a.group(1) : a.group(2)).replace(",", ""));
         return Math.max(1, Math.min(10000, n));
      } catch (NumberFormatException e) {
         return 1;
      }
   }

   private static final Pattern AMOUNT = Pattern.compile("^([\\d,]+)x\\s+|\\s+x([\\d,]+)$");

   static boolean handle(String line, boolean test) {
      return handle(line, test, false);
   }

   private static boolean handle(String line, boolean test, boolean fromInventory) {
      Matcher m = DROP.matcher(line);
      if (!m.matches()) {
         return false;
      }

      int chatRank = switch (m.group(1)) {
         case "RARE" -> 1;
         case "VERY RARE" -> 2;
         case "CRAZY RARE" -> 3;
         default -> 4;
      };
      double mf = test ? 0.0 : Wrapped.mf(m.group(2));
      String rest = m.group(2).replaceAll("(?i)\\s*\\([^()]*magic\\s*find.*$", "").trim();
      if (rest.startsWith("(") && rest.contains(")")) {
         rest = rest.substring(1, rest.lastIndexOf(41));
      }

      int amt = amount(rest);
      rest = rest.replaceFirst("^[\\d,]+x\\s+", "").replaceFirst("\\s+x[\\d,]+$", "").trim();
      String chatName = Theme.clean(rest);
      if (chatName.isEmpty()) {
         return false;
      }

      long now = System.currentTimeMillis();
      // Summoning Eye vom Special Zealot ist garantiert → kein Slayer-Drop, kein Rad (nur Hypixel-Meldung)
      if (!test && chatName.equalsIgnoreCase("Summoning Eye")
         && (ZealotTracker.eyeFromZealot() || !(Slayer.type == SlayerType.VOIDGLOOM && Slayer.bossPhase()))) {
         return true;
      }
      CHAT_DROP_AT.put(chatName.toLowerCase(Locale.ROOT), now);
      SlayerType cur = Slayer.type != null ? Slayer.type : Slayer.lastType;
      SlayerType.DropInfo di = cur != null ? cur.findDrop(chatName) : null;
      if (di == null) {
         di = SlayerType.findAny(chatName);
      }

      if (di == null) {
         boolean atKill = Slayer.status == Slayer.Status.BOSS || now - Slayer.completeAt < 6000L;
         if (test || chatRank < 2 || !atKill) {
            return false;
         }

         di = new SlayerType.DropInfo(chatName, chatRank, null, null, null);
      }

      // Fest eingestufte Drops (eigene Wahl statt Hypixel-Chat), z. B. Ever Regenerating Heart = Crazy Rare
      if (chatRank > di.rank() && di.rank() < 5 && !FIXED_RANK.contains(di.name())) {
         di = new SlayerType.DropInfo(di.name(), chatRank, di.fixedId(), di.fallback(), di.alias());
      }

      String name = di.name();
      Long dyeAt = DYE_AT.get(name.toLowerCase(Locale.ROOT));
      if (!test && dyeAt != null && now - dyeAt < 15000L) {
         return true;
      }

      if (!test && BOSS_ONLY.contains(name) && Slayer.status != Slayer.Status.BOSS && now - Slayer.completeAt >= 6000L) {
         return false;
      }

      CHAT_DROP_AT.put(name.toLowerCase(Locale.ROOT), now);
      if (!test && !Slayer.recentlyActive()) {
         return false;
      }

      if (!test) {
         String key = name.toLowerCase(Locale.ROOT);
         Long inv = INV_HANDLED.get(key);
         if (!fromInventory && inv != null && now - inv < 30000L) {
            INV_HANDLED.remove(key);
            return true;
         }

         if (fromInventory) {
            INV_HANDLED.put(key, now);
         }

         lastDropChatAt = now;
      }

      String dn = di.name();
      SlayerType owner = cur != null && cur.allDrops().stream().anyMatch(x -> x.name().equals(dn)) ? cur : SlayerType.ownerOf(di);
      if (owner == null) {
         owner = cur;
      }

      int rank = di.rank();
      String id = SkyItems.idOf(di);
      String okey = owner == null ? "" : owner.name();
      int before = (int)Config.D.drops.stream().filter(d -> d.name.equalsIgnoreCase(name) && d.slayer.equals(okey)).count();
      if (!test) {
         Config.Drop nd = new Config.Drop(name, id, okey, rank, 0.0);
         nd.count = amt;
         if (mf > 0.0 && owner != null) {
            Config.D.mfSeen.merge(owner.name(), mf, (o, n) -> o * 0.9 + n * 0.1);
         }
         double pv = SkyItems.price(name, id);
         if (!Double.isNaN(pv) && pv > 0.0) {
            nd.value = pv * amt;
         }

         double coins = Profit.unit(name, id, nd.value / amt) * amt;
         if (Config.D.spin && rank >= Config.minRank(owner)) {
            // Erst nach dem Reveal in Profit/Chart/HUD zeigen, sonst verrät der Chart den Drop.
            synchronized (VEILED) {
               VEILED.add(nd);
               if (!Double.isNaN(coins) && !net.skynet.common.Sessions.paused("slayer")) {
                  veiledCoins += coins;
               }
            }
         }
         if (owner != null) {
            Session.markDrop(owner, rank);
         }
         Config.D.drops.add(nd);
         Config.save();
         if (!veiled(nd)) {
            Session.add(coins);
         }
      }

      synchronized (WATCH) {
         WATCH.add(new Object[]{name.toLowerCase(Locale.ROOT), now + 8000L});
      }

      boolean spin = test || Config.D.spin && rank >= Config.minRank(owner);
      String sync = makeSync(rank);
      if (!test && Config.D.partySend && rank >= Config.minRank(owner)) {
         sendParty(name, owner, rank, sync);
      }

      if (spin) {
         HOLD.put(name.toLowerCase(Locale.ROOT), now + 300000L);
         bindRecent();
         if (!test) {
            ownAt = now;
         } else {
            net.skynet.common.Clip.test(name);
         }

         synchronized (QUEUE) {
            QUEUE.add(new Drops.Pending(name, id, owner, rank, 0.0, before + (test ? 0 : 1), before == 0, null, sync));
         }

         Minecraft.getInstance().execute(() -> openNext(Minecraft.getInstance()));
      } else {
         SlayerClient.msg(Theme.tr("§7RNG-Drop gespeichert: ", "§7RNG drop saved: ") + "§r" + name);
      }

      return true;
   }

   private static void sendParty(String name, SlayerType owner, int rank, String sync) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getConnection() != null && Party.in) {
         String msg = "[SkyNet] RNG Drop: " + name + (owner != null ? " (" + owner.display + ")" : "") + " R" + Math.max(1, Math.min(5, rank)) + " #" + sync;

         try {
            mc.getConnection().sendCommand("pc " + msg);
         } catch (Exception var7) {
         }
      }
   }

   private static boolean party(String line) {
      if (!line.startsWith("Party >")) {
         return false;
      }

      Matcher m = PARTY.matcher(line);
      if (!m.matches()) {
         return false;
      }

      Minecraft mc = Minecraft.getInstance();
      String who = m.group(1);
      if (mc.player != null && who.equalsIgnoreCase(mc.player.getName().getString())) {
         return true;
      }

      if (!Config.D.partyRolls) {
         return true;
      }

      String item = m.group(2).trim();
      if (m.group(5) == null) {
         SlayerClient.msg(
            Theme.tr(
               "§e" + who + " §7nutzt eine andere SkyNet-Version – der Roll ist nicht synchron. Beide auf dieselbe Version updaten!",
               "§e" + who + " §7uses a different SkyNet version – the roll is not in sync. Update both to the same version!"
            )
         );
      }

      SlayerType t = null;
      if (m.group(3) != null) {
         for (SlayerType c : SlayerType.values()) {
            if (c.display.equalsIgnoreCase(m.group(3).trim())) {
               t = c;
            }
         }
      }

      SlayerType.DropInfo di = t != null ? t.findDrop(item) : null;
      if (di == null) {
         di = SlayerType.findAny(item);
      }

      if (t == null && (di == null || m.group(3) != null)) {
         java.util.function.Supplier<net.skynet.common.SpinScreen> diana = net.skynet.Safe.get("diana party drop",
            () -> net.skynet.diana.Drops.party(who, item, m.group(3), m.group(4) == null ? 0 : Integer.parseInt(m.group(4)), m.group(5)), null);
         if (diana != null) {
            synchronized (OTHERS) {
               if (OTHERS.size() < 12) {
                  OTHERS.add(diana);
               }
            }
            mc.execute(() -> openNext(mc));
            return true;
         }
      }

      String name = di != null ? di.name() : item;
      int rank = m.group(4) != null ? Math.max(1, Math.min(5, Integer.parseInt(m.group(4)))) : (di != null ? di.rank() : 3);
      if (t == null && di != null) {
         t = SlayerType.ownerOf(di);
      }

      String id = di != null ? SkyItems.idOf(di) : SkyItems.idOf(name);
      long now = System.currentTimeMillis();
      lastPartyDropAt = now;
      HOLD.put(name.toLowerCase(Locale.ROOT), now + 300000L);
      bindRecent();
      synchronized (QUEUE) {
         QUEUE.add(new Drops.Pending(name, id, t, rank, 0.0, 0, false, who, m.group(5)));
      }

      mc.execute(() -> openNext(mc));
      return true;
   }

   public static void tick(Minecraft mc) {
      if (mc.player != null) {
         if (mc.gui.screen() instanceof AbstractContainerScreen) {
            lastContainerAt = System.currentTimeMillis();
         }

         net.skynet.Safe.run("slayer capture", () -> capture(mc));
         net.skynet.Safe.run("slayer silent drops", () -> silentDrops(mc));
         net.skynet.Safe.run("slayer fragments", () -> Fragments.tick(mc));
         openNext(mc);
         unveil(mc);
      }
   }

   private static void openNext(Minecraft mc) {
      if (mc.player != null) {
         net.skynet.common.SpinScreen mini = Hud.mini;
         if (mini != null && mini.miniDone()) {
            Hud.mini = null;
         }

         // Cocoon gilt bis zur nächsten Quest (max. 60 s): ALLE eigenen Drops dieses Bosses laufen nacheinander im Mini-Fenster.
         // (Vorher wurde der Cocoon nach dem ersten Mini-Spin gelöscht → 2. Drop kam im Vollbild, über dem Mini-Fenster.)
         boolean cocoon = Slayer.cocoonActive();
         // Party-Drops laufen immer im Mini-Fenster (gleiche Animation wie beim Dropper, nur klein).
         if (!Hud.miniBusy()) {
            Drops.Pending m = null;
            synchronized (QUEUE) {
               Iterator<Drops.Pending> it = QUEUE.iterator();

               while (it.hasNext()) {
                  Drops.Pending q = it.next();
                  if (q.from() != null || cocoon) {
                     m = q;
                     it.remove();
                     break;
                  }
               }
            }

            if (m != null) {
               miniOwn = m.from() == null ? m : null;
               Hud.mini = new SpinScreen(m).asMini(480, 270);
            } else {
               java.util.function.Supplier<net.skynet.common.SpinScreen> o;
               synchronized (OTHERS) {
                  o = OTHERS.poll();
               }
               if (o != null) {
                  miniOwn = null;
                  Hud.mini = o.get().asMini(480, 270);
               }
            }
         }

         // Kein Vollbild-Spin, solange gecocoont (Boss greift an) oder das Mini-Fenster noch läuft.
         if (mc.gui.screen() == null && !cocoon && !Hud.miniBusy()) {
            Drops.Pending p = null;
            synchronized (QUEUE) {
               Iterator<Drops.Pending> it = QUEUE.iterator();

               while (it.hasNext()) {
                  Drops.Pending q = it.next();
                  if (q.from() == null && System.currentTimeMillis() - ownAt >= 1000L) {
                     p = q;
                     it.remove();
                     break;
                  }
               }
            }

            if (p != null) {
               mc.gui.setScreen(new SpinScreen(p));
            }
         }
      }
   }

   private static void silentDrops(Minecraft mc) {
      if (++silentTicks % 10 == 0) {
         if (mc.level != silentLevel) {
            silentLevel = mc.level;
            SILENT_COUNT.clear();
         }

         long now = System.currentTimeMillis();

         for (String s : SILENT) {
            int n = 0;

            for (ItemStack st : mc.player.getInventory().getNonEquipmentItems()) {
               if (!st.isEmpty() && Theme.clean(st.getHoverName().getString()).toLowerCase(Locale.ROOT).equals(s)) {
                  n += st.getCount();
               }
            }

            Integer before = SILENT_COUNT.put(s, n);
            if (before != null && n > before) {
               Long chat = CHAT_DROP_AT.get(s);
               if ((chat == null || now - chat >= 60000L) && now - lastContainerAt >= 4000L && now - lastPurchaseAt >= 15000L && mc.gui.screen() == null) {
                  boolean atKill = Slayer.status == Slayer.Status.BOSS || now - Slayer.completeAt < 8000L;
                  if (atKill && Slayer.recentlyActive()) {
                     CHAT_DROP_AT.put(s, now);
                     handle("CRAZY RARE DROP! (" + Character.toUpperCase(s.charAt(0)) + s.substring(1).replace(" s", " S") + ")", false, true);
                  }
               }
            }
         }
      }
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
                  if (n.equals(w) || n.startsWith(w + " ") || w.startsWith(n + " ") || n.endsWith(" " + w)) {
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

   public static void adjust(SlayerType t, SlayerType.DropInfo di, int delta) {
      if (delta > 0) {
         Config.Drop d = new Config.Drop(di.name(), SkyItems.idOf(di), t.name(), di.rank(), 0.0);
         d.manual = true;
         d.at = 0L;
         Config.D.drops.add(0, d);
      } else {
         int idx = -1;

         for (int i = 0; i < Config.D.drops.size(); i++) {
            Config.Drop d = Config.D.drops.get(i);
            if (d.slayer.equals(t.name()) && d.name.equalsIgnoreCase(di.name())) {
               if (d.manual) {
                  idx = i;
                  break;
               }

               if (idx < 0) {
                  idx = i;
               }
            }
         }

         if (idx < 0) {
            return;
         }

         if (!Config.D.drops.remove(idx).manual) {
            Session.forget(t.name());
         }
      }

      Config.save();
   }

   public static int count(SlayerType t, String name) {
      int n = 0;

      for (Config.Drop d : Config.D.drops) {
         if (d.slayer.equals(t.name()) && d.name.equalsIgnoreCase(name)) {
            n++;
         }
      }

      return n;
   }

   /** Vorführ-Drop mit großem Reveal (/skynet clips test): ein zufälliger RNGesus-Drop, wird nicht gezählt. */
   public static void showcase() {
      List<SlayerType> l = new ArrayList<>(List.of(SlayerType.values()));
      Collections.shuffle(l);
      for (SlayerType t : l) {
         List<SlayerType.DropInfo> top = t.allDrops().stream().filter(d -> d.rank() == 4).toList();
         if (!top.isEmpty()) {
            SlayerType prevType = Slayer.type;
            SlayerType prevLast = Slayer.lastType;
            Slayer.type = t;
            handle("PRAY TO RNGESUS DROP! (" + top.get(ThreadLocalRandom.current().nextInt(top.size())).name() + ")", true);
            Slayer.type = prevType;
            Slayer.lastType = prevLast;
            return;
         }
      }
   }

   public static void simulate(SlayerType t) {
      ThreadLocalRandom r = ThreadLocalRandom.current();
      if (t == null) {
         t = Slayer.lastType != null ? Slayer.lastType : SlayerType.values()[r.nextInt(SlayerType.values().length)];
      }

      SlayerType tt = t;
      List<SlayerType.DropInfo> pool = t.allDrops().stream().filter(d -> d.rank() >= Math.max(1, Config.minRank(tt))).toList();
      if (pool.isEmpty()) {
         pool = t.allDrops().stream().filter(d -> d.rank() >= 1).toList();
      }

      int total = 0;

      for (SlayerType.DropInfo d : pool) {
         total += d.reelWeight();
      }

      int x = r.nextInt(Math.max(1, total));
      SlayerType.DropInfo pick = pool.get(0);

      for (SlayerType.DropInfo d : pool) {
         x -= d.reelWeight();
         if (x < 0) {
            pick = d;
            break;
         }
      }
      String head = switch (pick.rank()) {
         case 1 -> "RARE";
         case 2 -> "VERY RARE";
         case 3 -> "CRAZY RARE";
         default -> "PRAY TO RNGESUS";
      };
      SlayerType prevType = Slayer.type;
      SlayerType prevLast = Slayer.lastType;
      Slayer.type = t;
      SlayerClient.msg(
         Theme.tr(
            "§7Simuliere einen Slayer-Drop (nur auf deinem Bildschirm, nicht im Verlauf).", "§7Simulating a slayer drop (only on your screen, not saved)."
         )
      );
      handle(head + " DROP! (" + pick.name() + ") (+" + (100 + r.nextInt(300)) + "% ✯ Magic Find)", true);
      Slayer.type = prevType;
      Slayer.lastType = prevLast;
   }

   public record Pending(String name, String id, SlayerType type, int rank, double mf, int count, boolean first, String from, String sync) {
   }
}
