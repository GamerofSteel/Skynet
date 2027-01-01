package net.skynet;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.ByteArrayInputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

public final class Profiles {
   /** nicht final, damit der Selbsttest einen Server auf dem eigenen PC einsetzen kann */
   static String cofl = "https://sky.coflnet.com/api";
   static String playerDb = "https://playerdb.co/api";
   /** So lange gilt ein geladenes Profil. Danach holt es erst das nächste Öffnen einer Seite neu, nie die Mod von selbst. */
   public static final long KEEP_MS = 21600000L;
   /** so viele Spieler bleiben gemerkt */
   private static final int KEEP_MAX = 5;
   private static final Map<String, Stand> STAND = new LinkedHashMap<>(8, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, Stand> e) {
         return this.size() > KEEP_MAX;
      }
   };
   private static final Map<String, CompletableFuture<Stand>> LAEUFT = new HashMap<>();
   /** Stände hinter mine und current */
   private static volatile Stand meins;
   private static volatile Stand gezeigt;
   /** aktives SkyBlock-Profil laut Chat, und wie oft es gewechselt hat */
   private static volatile String profil = "";
   private static volatile int wechsel = 0;
   private static boolean wartetAufSkills = false;
   public static final long[] CATA = cum(
      new long[]{
         50L,
         75L,
         110L,
         160L,
         230L,
         330L,
         470L,
         670L,
         950L,
         1340L,
         1890L,
         2665L,
         3760L,
         5260L,
         7380L,
         10300L,
         14400L,
         20000L,
         27600L,
         38000L,
         52500L,
         71500L,
         97000L,
         132000L,
         180000L,
         243000L,
         328000L,
         445000L,
         600000L,
         800000L,
         1065000L,
         1410000L,
         1900000L,
         2500000L,
         3300000L,
         4300000L,
         5600000L,
         7200000L,
         9200000L,
         12000000L,
         15000000L,
         19000000L,
         24000000L,
         30000000L,
         38000000L,
         48000000L,
         60000000L,
         75000000L,
         93000000L,
         116250000L
      }
   );
   private static final String[][] SLAYERS = new String[][]{
      {"zombie", "Revenant"}, {"spider", "Tarantula"}, {"wolf", "Sven"}, {"enderman", "Voidgloom"}, {"blaze", "Inferno"}, {"vampire", "Riftstalker"}
   };
   private static final long[] SL_STD = new long[]{5L, 15L, 200L, 1000L, 5000L, 20000L, 100000L, 400000L, 1000000L};
   private static final long[] SL_WOLF = new long[]{10L, 30L, 250L, 1500L, 5000L, 20000L, 100000L, 400000L, 1000000L};
   private static final long[] SL_SPIDER = new long[]{5L, 25L, 200L, 1000L, 5000L, 20000L, 100000L, 400000L, 1000000L};
   private static final long[] SL_VAMP = new long[]{20L, 75L, 240L, 840L, 2400L};
   public static volatile Profiles.Prof current;
   public static volatile String status = "";
   public static volatile boolean loading = false;
   public static volatile int version = 0;
   public static volatile Profiles.Prof mine;
   public static volatile boolean mineLoading = false;
   public static volatile long mineAt = 0L;
   public static volatile String mineStatus = "";
   public static volatile long currentAt = 0L;
   public static volatile boolean refreshing = false;
   public static volatile int player = 0;
   private static volatile String queued = null;

   /** Profil eines Spielers direkt anzeigen (SkyNet View): alte Anzeige verwerfen, sofort laden. */
   public static void view(String name) {
      if (name == null || name.isBlank()) {
         return;
      }
      Store.S.lastPlayer = name.trim();
      if (loading) {
         queued = name.trim();
      } else {
         gezeigt = null;
         current = null;
         version++;
         load(name.trim());
      }
   }

   private Profiles() {
   }

   private static long[] cum(long[] a) {
      long s = 0L;
      long[] r = new long[a.length];

      for (int i = 0; i < a.length; i++) {
         r[i] = s += a[i];
      }

      return r;
   }

   public static double level(double xp, long[] cum, int max) {
      max = Math.min(max, cum.length);
      int l = 0;

      while (l < max && xp >= cum[l]) {
         l++;
      }

      if (l >= max) {
         return max;
      }

      double prev = l == 0 ? 0.0 : cum[l - 1];
      double next = cum[l];
      return l + Math.max(0.0, (xp - prev) / (next - prev));
   }

   /**
    * ein geladenes Profil: wann es geholt wurde und wie oft das SkyBlock-Profil bis dahin gewechselt hatte.
    * alt: Der Dienst konnte nichts Frisches holen und gab nur heraus, was er noch hatte. Wie alt das ist, sagt er nicht.
    */
   private record Stand(Profiles.Prof prof, long at, int wechsel, boolean alt) {
   }

   /** Gilt der Stand noch? Nach KEEP_MS nicht mehr (Alter unbekannt: nach 5 min), der eigene auch nach einem Profilwechsel nicht. */
   private static boolean gilt(Stand s) {
      long alter = System.currentTimeMillis() - s.at();
      return alter >= 0L && alter < (s.alt() ? 300000L : KEEP_MS) && (s.wechsel() == wechsel || !isMe(s.prof()));
   }

   /**
    * Das gemerkte Profil oder, wenn es nicht mehr gilt, ein frisch geladenes. Läuft für den Spieler schon eine Abfrage, wird auf
    * sie gewartet. Blockiert, also nie im Spiel-Thread. Nur auf eine Aktion des Nutzers hin aufrufen (Seite geöffnet, Knopf
    * gedrückt): Hypixels Regeln verbieten, einzelne Spieler von selbst oder im Hintergrund abzufragen.
    */
   private static Stand holen(String[] who, boolean neu, long maxAgeSec) {
      int w = wechsel;
      boolean selbst = false;
      CompletableFuture<Stand> f;
      synchronized (STAND) {
         Stand s = STAND.get(who[0]);
         Stand m = meins;
         if (s == null && m != null && m.prof().uuid().equals(who[0])) {
            // das eigene bleibt auch gemerkt, wenn inzwischen viele andere angesehen wurden
            s = m;
         }

         if (!neu && s != null && gilt(s)) {
            return s;
         }

         if (neu || s != null && s.wechsel() != w) {
            // nach einem Wechsel hat der Dienst sonst evtl. selbst noch das alte Profil
            maxAgeSec = 20L;
         }

         f = LAEUFT.get(who[0]);
         if (f == null) {
            f = new CompletableFuture<>();
            LAEUFT.put(who[0], f);
            selbst = true;
         }
      }

      if (selbst) {
         try {
            boolean[] alt = new boolean[1];
            JsonObject roh = profileJson(who[0], maxAgeSec, alt);
            Stand s = new Stand(parse(who[1], who[0], roh), System.currentTimeMillis(), w, alt[0]);
            boolean ohneSkills = false;
            synchronized (STAND) {
               STAND.put(who[0], s);
               LAEUFT.remove(who[0]);
               if (s.prof().skills().isEmpty() && !wartetAufSkills) {
                  wartetAufSkills = ohneSkills = true;
               }
            }

            f.complete(s);
            if (ohneSkills) {
               nachrechnen();
            }
         } catch (Throwable t) {
            synchronized (STAND) {
               LAEUFT.remove(who[0]);
            }

            f.completeExceptionally(t);
         }
      }

      return f.join();
   }

   /**
    * Kam ein Profil an, bevor die Skill-Tabellen geladen waren, fehlen ihm die Skills. Sobald die Tabellen da sind, wird aus den
    * schon geladenen Daten nachgerechnet, ohne neue Abfrage.
    */
   private static void nachrechnen() {
      if (Data.skills.isEmpty()) {
         CompletableFuture.delayedExecutor(2L, TimeUnit.SECONDS).execute(Profiles::nachrechnen);
         return;
      }

      List<Stand> alle;
      synchronized (STAND) {
         wartetAufSkills = false;
         alle = new ArrayList<>(STAND.values());
      }

      for (Stand s : alle) {
         Profiles.Prof p = s.prof();
         if (p.skills().isEmpty()) {
            Stand n = new Stand(parse(p.name(), p.uuid(), p.raw()), s.at(), s.wechsel(), s.alt());
            synchronized (STAND) {
               if (STAND.get(p.uuid()) == s) {
                  STAND.put(p.uuid(), n);
               }
            }

            if (meins == s) {
               meins = n;
               mine = n.prof();
            }

            if (gezeigt == s) {
               gezeigt = n;
               current = n.prof();
            }
         }
      }

      version++;
   }

   /** Neuen Stand überall einsetzen, wo dieser Spieler gezeigt wird. */
   private static void zeigen(Stand s) {
      if (isMe(s.prof())) {
         meins = s;
         mine = s.prof();
         mineAt = s.at();
         if (!mineLoading) {
            mineStatus = "";
         }
      }

      Profiles.Prof c = current;
      if (c != null && c.uuid().equals(s.prof().uuid())) {
         gezeigt = s;
         current = s.prof();
         currentAt = s.at();
      }
   }

   /**
    * Eigenes Profil. false: eine Seite wurde geöffnet, lädt nur, wenn noch nichts da ist oder der Stand nicht mehr gilt.
    * true: Knopf „neu laden“. Nie aus einer Zeichen- oder Tick-Schleife aufrufen, sonst fragt die Mod von selbst ab.
    */
   public static void loadMine(boolean force) {
      Stand m = meins;
      if (!mineLoading && (force || m == null || !gilt(m))) {
         String name = Minecraft.getInstance().getUser().getName();
         mineLoading = true;
         mineStatus = Fmt.tr("Lade deine Inventare…", "Loading your inventories…");
         version++;
         CompletableFuture.runAsync(() -> {
            try {
               String[] who = resolve(name);
               if (who != null) {
                  Stand s = holen(who, force, 180L);
                  meins = s;
                  mine = s.prof();
                  mineAt = s.at();
                  zeigen(s);
                  mineStatus = "";
                  return;
               }

               mineStatus = Fmt.tr("§cDein Account wurde nicht gefunden.", "§cYour account was not found.");
            } catch (Exception e) {
               mineStatus = Fmt.tr("§cInventare konnten nicht geladen werden: ", "§cInventories could not be loaded: ") + grund(e);
               return;
            } finally {
               mineLoading = false;
               version++;
            }
         });
      }
   }

   public static void load(String name) {
      if (!loading && name != null && !name.isBlank()) {
         loading = true;
         status = Fmt.tr("Suche Spieler…", "Looking up player…");
         version++;
         CompletableFuture.runAsync(() -> {
            try {
               String[] who = resolve(name.trim());
               if (who != null) {
                  status = Fmt.tr("Lade SkyBlock-Profil…", "Loading SkyBlock profile…");
                  version++;
                  Stand s = holen(who, false, 600L);
                  if (current == null || !current.uuid().equals(s.prof().uuid())) {
                     player++;
                  }

                  current = s.prof();
                  zeigen(s);
                  Minecraft.getInstance().execute(() -> {
                     Store.S.lastPlayer = who[1];
                     Store.save();
                  });
                  status = "";
                  return;
               }

               status = Fmt.tr("§cSpieler nicht gefunden.", "§cPlayer not found.");
            } catch (Exception e) {
               status = Fmt.tr("§cProfil konnte nicht geladen werden: ", "§cProfile could not be loaded: ") + grund(e);
               return;
            } finally {
               loading = false;
               version++;
               String qn = queued;
               queued = null;
               if (qn != null) {
                  gezeigt = null;
                  current = null;
                  load(qn);
               }
            }
         });
      }
   }

   /** Das gezeigte Profil. false: Seite geöffnet, lädt nur, wenn der Stand nicht mehr gilt. true: Knopf „neu laden“. */
   public static void refresh(boolean force) {
      Stand c = gezeigt;
      if (c != null && !loading && !refreshing && (force || !gilt(c))) {
         refreshing = true;
         version++;
         CompletableFuture.runAsync(() -> {
            try {
               zeigen(holen(new String[]{c.prof().uuid(), c.prof().name()}, force, 600L));
               status = "";
            } catch (Exception e) {
               // Daten und Zeit bleiben stehen, sonst sähe der alte Stand frisch aus
               status = Fmt.tr("§cNeu laden ging nicht: ", "§cCould not reload: ") + grund(e);
            } finally {
               refreshing = false;
               version++;
            }
         });
      }
   }

   /** Name des aktiven SkyBlock-Profils, leer = im Chat noch nicht genannt. */
   public static String profil() {
      return profil;
   }

   /**
    * Der Chat nennt das aktive SkyBlock-Profil. Nach einem Wechsel gilt der gemerkte eigene Stand nicht mehr; geladen wird erst,
    * wenn das nächste Mal eine Seite geöffnet wird.
    */
   public static void profil(String name, boolean gewechselt) {
      String alt = profil;
      profil = name;
      if (!name.equals(alt) && (gewechselt || !alt.isEmpty())) {
         wechsel++;
      }
   }

   /** „just now“, „12 min ago“, „3 h ago“ */
   public static String age(long at) {
      long m = Math.max(0L, System.currentTimeMillis() - at) / 60000L;
      if (m < 1L) {
         return Fmt.tr("gerade eben", "just now");
      } else {
         return m < 60L ? Fmt.tr("vor " + m + " Min", m + " min ago") : Fmt.tr("vor " + m / 60L + " Std", m / 60L + " h ago");
      }
   }

   private static String alter(Stand s, long at) {
      return s != null && s.alt() ? Fmt.tr("Alter unbekannt", "age unknown") : age(at);
   }

   /** Alter des angezeigten Profils, z. B. „updated 3 h ago“ */
   public static String currentAge() {
      Stand s = gezeigt;
      return (s != null && s.alt() ? "" : Fmt.tr("Stand ", "updated ")) + alter(s, currentAt);
   }

   /** false: das angezeigte Profil ist zu alt oder sein Alter unbekannt */
   public static boolean currentFresh() {
      Stand s = gezeigt;
      return (s == null || !s.alt()) && System.currentTimeMillis() - currentAt < KEEP_MS;
   }

   /** Von wann dieses Profil ist, 0 = unbekannt oder nicht mehr gemerkt. */
   public static long at(Profiles.Prof p) {
      synchronized (STAND) {
         for (Stand s : STAND.values()) {
            if (s.prof() == p) {
               return s.alt() ? 0L : s.at();
            }
         }
      }

      return 0L;
   }

   /** Beschriftung des Knopfs, der das eigene Profil neu lädt: zugleich Alter oder Fehler. */
   public static String mineLabel() {
      if (mineLoading) {
         return Fmt.tr("lädt…", "loading…");
      } else if (!mineStatus.isEmpty()) {
         return Fmt.tr("§cfehlgeschlagen · neu versuchen", "§cfailed · click to retry");
      } else {
         return mine == null ? Fmt.tr("zum Laden klicken", "click to load") : alter(meins, mineAt) + Fmt.tr(" · neu laden", " · reload");
      }
   }

   /** Kurzer Grund ohne Adresse, z. B. „HTTP 502“. */
   public static String grund(Throwable t) {
      while (t.getCause() != null) {
         t = t.getCause();
      }

      String m = t.getMessage();
      return m == null || m.isBlank() ? t.getClass().getSimpleName() : m.replaceAll(" \\(https?://\\S+\\)", "");
   }

   /** maxAgeSec: wie alt die Daten bei SkyCofl hoechstens sein duerfen (kleiner = frischer, aber langsamer). alt[0] = true: es gab nur einen Stand unbekannten Alters. */
   private static JsonObject profileJson(String uuid, long maxAgeSec, boolean[] alt) {
      String since = DateTimeFormatter.ISO_INSTANT.format(Instant.now().minusSeconds(maxAgeSec).truncatedTo(ChronoUnit.SECONDS));

      try {
         return Http.json(cofl + "/profile/" + uuid + "/auto?maxAge=" + since).join().getAsJsonObject();
      } catch (Exception e) {
         if (grund(e).startsWith("HTTP 429")) {
            // zu viele Anfragen: nicht gleich noch eine hinterher
            throw e;
         }

         JsonObject o = Http.json(cofl + "/profile/" + uuid + "/auto").join().getAsJsonObject();
         alt[0] = true;
         return o;
      }
   }

   public static boolean isMe(Profiles.Prof p) {
      try {
         return p != null && p.name().equalsIgnoreCase(Minecraft.getInstance().getUser().getName());
      } catch (Exception e) {
         return false;
      }
   }

   public static double livePurse() {
      try {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level == null) {
            return -1.0;
         }

         Scoreboard sb = mc.level.getScoreboard();
         Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
         if (obj == null || !Fmt.stripColor(obj.getDisplayName().getString()).toUpperCase(Locale.ROOT).contains("SKYBLOCK")) {
            return -1.0;
         }

         for (PlayerScoreEntry e : sb.listPlayerScores(obj)) {
            PlayerTeam t = sb.getPlayersTeam(e.owner());
            String line = t != null
               ? t.getPlayerPrefix().getString() + e.owner() + t.getPlayerSuffix().getString()
               : (e.display() != null ? e.display().getString() : e.owner());
            if (e.display() != null && t != null && Fmt.stripColor(line).length() < 3) {
               line = e.display().getString();
            }

            Matcher m = Pattern.compile("(?:Purse|Piggy): ([\\d,.]+)").matcher(Fmt.stripColor(line));
            if (m.find()) {
               return Double.parseDouble(m.group(1).replace(",", ""));
            }
         }
      } catch (Exception var8) {
      }

      return -1.0;
   }

   public static Profiles.Prof fetch(String name) {
      String[] who = resolve(name.trim());
      if (who == null) {
         throw new IllegalStateException(Fmt.tr("Spieler „", "Player \"") + name + Fmt.tr("“ nicht gefunden", "\" not found"));
      } else {
         Stand s = holen(who, false, 600L);
         zeigen(s);
         return s.prof();
      }
   }

   public static double itemValue(Profiles.Prof p) {
      double s = 0.0;

      for (Profiles.PItem it : p.items()) {
         double v = it.unit();
         if (v > 0.0) {
            s += v * it.count();
         }
      }

      return s;
   }

   private static final java.util.Map<String, String[]> WHO = new java.util.concurrent.ConcurrentHashMap<>();

   private static String[] viaCofl(String q) {
      try {
         JsonElement r = Http.json(cofl + "/search/player/" + URLEncoder.encode(q, StandardCharsets.UTF_8)).join();
         if (r.isJsonArray()) {
            for (JsonElement e : r.getAsJsonArray()) {
               JsonObject o = e.getAsJsonObject();
               if (o.has("name") && o.get("name").getAsString().equalsIgnoreCase(q)) {
                  return new String[]{o.get("uuid").getAsString().replace("-", ""), o.get("name").getAsString()};
               }
            }
         }
      } catch (Exception var6) {
      }
      return null;
   }

   private static String[] viaPlayerDb(String q) {
      try {
         JsonObject p = Http.json(playerDb + "/player/minecraft/" + URLEncoder.encode(q, StandardCharsets.UTF_8)).join().getAsJsonObject().getAsJsonObject("data").getAsJsonObject("player");
         return new String[]{p.get("raw_id").getAsString(), p.get("username").getAsString()};
      } catch (Exception var5) {
         return null;
      }
   }

   /** Beide Dienste gleichzeitig fragen (der erste brauchbare gewinnt), Ergebnis merken. Sich selbst kennt die Mod ohne Abfrage. */
   private static String[] resolve(String q) {
      User ich = Minecraft.getInstance().getUser();
      if (ich != null && q.equalsIgnoreCase(ich.getName()) && ich.getProfileId() != null && ich.getProfileId().version() == 4) {
         return new String[]{ich.getProfileId().toString().replace("-", ""), ich.getName()};
      }

      String key = q.toLowerCase(Locale.ROOT);
      String[] hit = WHO.get(key);
      if (hit != null) {
         return hit;
      }
      java.util.concurrent.CompletableFuture<String[]> a = java.util.concurrent.CompletableFuture.supplyAsync(() -> viaCofl(q));
      java.util.concurrent.CompletableFuture<String[]> b = java.util.concurrent.CompletableFuture.supplyAsync(() -> viaPlayerDb(q));
      String[] ra = a.join();
      String[] res = ra != null ? ra : b.join();
      if (res != null) {
         WHO.put(key, res);
      }
      return res;
   }

   private static JsonObject obj(JsonObject o, String... path) {
      for (String k : path) {
         if (o == null || !o.has(k) || !o.get(k).isJsonObject()) {
            return null;
         }

         o = o.getAsJsonObject(k);
      }

      return o;
   }

   private static double num(JsonObject o, String k) {
      return o != null && o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsDouble() : 0.0;
   }

   private static Profiles.Prof parse(String name, String uuid, JsonObject m) {
      List<Profiles.SkillLv> skills = new ArrayList<>();
      JsonObject exp = obj(m, "player_data", "experience");
      double sum = 0.0;
      int cnt = 0;
      String[] order = new String[]{
         "FARMING", "MINING", "COMBAT", "FORAGING", "FISHING", "ENCHANTING", "ALCHEMY", "TAMING", "CARPENTRY", "RUNECRAFTING", "SOCIAL", "HUNTING"
      };

      for (String k : order) {
         Data.Skill sk = Data.skills.get(k);
         double xp = num(exp, "SKILL_" + k);
         if (sk != null) {
            int max = sk.max();
            double lv = level(xp, sk.cum(), max);
            skills.add(new Profiles.SkillLv(k, sk.name(), (int)lv, max, lv - (int)lv, xp));
            if (!k.equals("RUNECRAFTING") && !k.equals("SOCIAL") && !k.equals("HUNTING")) {
               sum += Math.min(lv, max);
               cnt++;
            }
         }
      }

      List<Profiles.Slayer> sl = new ArrayList<>();
      JsonObject bosses = obj(m, "slayer", "slayer_bosses");

      for (String[] s : SLAYERS) {
         double xp = num(obj(bosses, s[0]), "xp");
         long[] t = !s[0].equals("wolf") && !s[0].equals("enderman") && !s[0].equals("blaze")
            ? (s[0].equals("spider") ? SL_SPIDER : (s[0].equals("vampire") ? SL_VAMP : SL_STD))
            : SL_WOLF;
         int l = 0;

         while (l < t.length && xp >= t[l]) {
            l++;
         }

         sl.add(new Profiles.Slayer(s[1], l, xp));
      }

      double cata = level(num(obj(m, "dungeons", "dungeon_types", "catacombs"), "experience"), CATA, 50);
      List<Profiles.PItem> items = new ArrayList<>();
      List<Profiles.Cont> conts = new ArrayList<>();
      JsonObject inv = obj(m, "inventory");
      if (inv != null) {
         nbt(inv, "inv_contents", Fmt.tr("Inventar", "Inventory"), "inv", 0, "", 0, items, conts);
         nbt(inv, "inv_armor", Fmt.tr("Rüstung", "Armor"), "armor", 0, "", 1, items, conts);
         nbt(inv, "equipment_contents", "Equipment", "equip", 0, "equipment", 2, items, conts);
         nbt(inv, "ender_chest_contents", "Ender Chest", "ec", 45, "ec", 10, items, conts);
         JsonObject bp = obj(inv, "backpack_contents");
         if (bp != null) {
            List<String> keys = new ArrayList<>(bp.keySet());
            keys.sort(Comparator.comparingInt(Integer::parseInt));

            for (String k : keys) {
               int n = Integer.parseInt(k) + 1;
               nbt(bp, k, "Backpack " + n, "bp:" + n, 0, "bp " + n, 100 + n, items, conts);
            }
         }

         JsonObject bag = obj(inv, "bag_contents");
         if (bag != null) {
            nbt(bag, "talisman_bag", "Accessory Bag", "acc", 0, "accessories", 200, items, conts);
            nbt(bag, "potion_bag", Fmt.tr("Trank-Tasche", "Potion Bag"), "potion", 0, "potionbag", 201, items, conts);
            nbt(bag, "quiver", Fmt.tr("Köcher", "Quiver"), "quiver", 0, "quiver", 202, items, conts);
         }

         nbt(inv, "wardrobe_contents", "Wardrobe", "wardrobe", 0, "wardrobe", 300, items, conts);
         nbt(inv, "personal_vault_contents", Fmt.tr("Tresor", "Vault"), "vault", 0, "", 301, items, conts);
      }

      conts.sort(Comparator.comparingInt(Profiles.Cont::order));
      JsonObject pets = obj(m, "pets_data");
      if (pets != null && pets.has("pets") && pets.get("pets").isJsonArray()) {
         for (JsonElement e : pets.getAsJsonArray("pets")) {
            JsonObject p = e.getAsJsonObject();
            String type = p.has("type") ? p.get("type").getAsString() : null;
            String tier = p.has("tier") ? p.get("tier").getAsString() : "";
            int idx = List.of(Data.PET_TIERS).indexOf(tier);
            if (type != null) {
               items.add(new Profiles.PItem(type + ";" + Math.max(0, idx), Data.pretty(type) + " (" + tier + ")", 1, "Pets", "", false, false));
            }

            if (p.has("skin") && !p.get("skin").isJsonNull()) {
               String skin = "PET_SKIN_" + p.get("skin").getAsString();
               items.add(new Profiles.PItem(skin, Data.name(skin), 1, Fmt.tr("Pet ", "Pet ") + Data.pretty(type), "", true, false));
            }
         }
      }

      JsonObject acc = obj(m, "accessory_bag_storage");
      String sel = acc != null && acc.has("selected_power") && !acc.get("selected_power").isJsonNull()
         ? Data.pretty(acc.get("selected_power").getAsString())
         : "–";
      return new Profiles.Prof(
         name,
         uuid,
         num(obj(m, "leveling"), "experience") / 100.0,
         num(obj(m, "currencies"), "coin_purse"),
         (int)num(obj(m, "fairy_soul"), "total_collected"),
         cata,
         skills,
         sl,
         items,
         cnt == 0 ? 0.0 : sum / cnt,
         (int)num(acc, "highest_magical_power"),
         sel,
         num(obj(m, "profile"), "bank_account"),
         conts,
         m
      );
   }

   private static void nbt(
      JsonObject parent, String key, String where, String contKey, int pageSize, String cmd, int order, List<Profiles.PItem> out, List<Profiles.Cont> conts
   ) {
      JsonObject c = obj(parent, key);
      if (c != null && c.has("data")) {
         try {
            byte[] b = Base64.getDecoder().decode(c.get("data").getAsString());
            CompoundTag root = NbtIo.readCompressed(new ByteArrayInputStream(b), NbtAccounter.unlimitedHeap());
            ListTag list = root.getListOrEmpty("i");
            int size = list.size();
            if (pageSize > 0) {
               int pages = (size + pageSize - 1) / pageSize;

               for (int pg = 1; pg <= pages; pg++) {
                  conts.add(
                     new Profiles.Cont(
                        contKey + ":" + pg, where + " " + pg, Math.min(pageSize, size - (pg - 1) * pageSize), cmd.isEmpty() ? "" : cmd + " " + pg, order + pg
                     )
                  );
               }
            } else {
               conts.add(new Profiles.Cont(contKey, where, size, cmd, order));
            }

            for (int i = 0; i < size; i++) {
               CompoundTag it = list.getCompoundOrEmpty(i);
               if (!it.isEmpty()) {
                  CompoundTag tag = it.getCompoundOrEmpty("tag");
                  CompoundTag ea = tag.getCompoundOrEmpty("ExtraAttributes");
                  String id = SkyNetClient.idFromTag(ea);
                  if (id != null) {
                     String nm = Fmt.stripColor(tag.getCompoundOrEmpty("display").getStringOr("Name", Data.name(id)));
                     int count = Math.max(1, it.getByteOr("Count", (byte)1));
                     String ck = pageSize > 0 ? contKey + ":" + (i / pageSize + 1) : contKey;
                     int slot = pageSize > 0 ? i % pageSize : i;
                     String label = pageSize > 0 ? where + " " + (i / pageSize + 1) : where;
                     out.add(
                        new Profiles.PItem(
                           id,
                           nm,
                           count,
                           label + " · Slot " + (slot + 1),
                           ea.getStringOr("uuid", ""),
                           Skins.isSkin(tag, id),
                           ea.getIntOr("rarity_upgrades", 0) > 0,
                           ck,
                           slot,
                           ea,
                           new double[]{Double.NaN, 0.0}
                        )
                     );
                  }
               }
            }
         } catch (Exception var24) {
         }
      }
   }

   public static String search(Profiles.PItem it) {
      return (it.name() + " " + it.id() + " " + it.where()).toLowerCase(Locale.ROOT);
   }

   public record Cont(String key, String label, int size, String command, int order) {
   }

   public record PItem(
      String id, String name, int count, String where, String uuid, boolean skin, boolean recomb, String cont, int slot, CompoundTag ea, double[] memo
   ) {
      public PItem(String id, String name, int count, String where, String uuid, boolean skin, boolean recomb) {
         this(id, name, count, where, uuid, skin, recomb, "", -1, null, new double[]{Double.NaN, 0.0});
      }

      public double unit() {
         long now = System.currentTimeMillis();
         if (now - this.memo[1] > 30000.0 || Double.isNaN(this.memo[0])) {
            this.memo[0] = ItemWorth.of(this.id, this.ea);
            this.memo[1] = now;
         }

         return this.memo[0];
      }
   }

   public record Prof(
      String name,
      String uuid,
      double sbLevel,
      double purse,
      int fairy,
      double cataLevel,
      List<Profiles.SkillLv> skills,
      List<Profiles.Slayer> slayers,
      List<Profiles.PItem> items,
      double skillAvg,
      int magicalPower,
      String selectedPower,
      double bank,
      List<Profiles.Cont> containers,
      JsonObject raw
   ) {
   }

   public record SkillLv(String key, String name, int level, int max, double progress, double xp) {
   }

   public record Slayer(String name, int level, double xp) {
   }
}
