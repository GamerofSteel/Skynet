package net.skynet.slayer;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.skynet.Profiles;
import net.skynet.common.Prices;

/**
 * MF-Schmiede: was bringt am billigsten mehr Magic Find – und was hast du schon?
 * Quellen (beste zuerst): live im Spiel (Tab-Liste, angezogene Rüstung, Chat), sonst Profil-API.
 */
public final class MfForge {
   public static final int MISSING = 0;
   public static final int HAVE = 1;
   public static final int PARTIAL = 2;
   public static final int ACTIVE = 3;
   private static final String HAB_ID = "ENCHANTMENT_ULTIMATE_HABANERO_TACTICS_5";
   private static final Pattern ROMAN = Pattern.compile("(?i)\\bMagic Find(?: Potion)? ([IVX]{1,4})\\b(.*)$");
   private static final Pattern BUFF = Pattern.compile("(?i)^BUFF!.*Magic Find(?: Potion)? ([IVX]{1,4})");
   private static final Pattern TIME = Pattern.compile("(\\d+[dhms](?:\\s*\\d+[hms])*|\\d{1,2}:\\d{2}(?::\\d{2})?)");
   private static volatile long buffAt = 0L;
   private static volatile int buffLevel = 0;
   private static Object dumpedFor = null;
   private static Object apiFor = MfForge.class;
   private static List<String> apiCache = new ArrayList<>();

   private MfForge() {
   }

   // ---------------------------------------------------------------- Chat

   static void onChat(String l) {
      Matcher m = BUFF.matcher(l);
      if (m.find()) {
         buffAt = System.currentTimeMillis();
         buffLevel = roman(m.group(1));
      }
   }

   // ---------------------------------------------------------------- Live-Daten

   /** Zeilen aus Tab-Footer und Tab-Widgets (bereinigt). */
   private static List<String> tabLines() {
      List<String> out = new ArrayList<>();
      Minecraft mc = Minecraft.getInstance();

      try {
         PlayerTabOverlay tab = mc.gui.hud.getTabList();
         Field f = PlayerTabOverlay.class.getDeclaredField("footer");
         f.setAccessible(true);
         Component c = (Component)f.get(tab);
         if (c != null) {
            for (String s : Theme.strip(c.getString()).split("\n")) {
               if (!s.isBlank()) {
                  out.add(s.trim());
               }
            }
         }
      } catch (Throwable var6) {
      }

      try {
         if (mc.getConnection() != null) {
            for (PlayerInfo pi : mc.getConnection().getListedOnlinePlayers()) {
               if (pi.getTabListDisplayName() != null) {
                  String s = Theme.clean(pi.getTabListDisplayName().getString()).trim();
                  if (!s.isEmpty()) {
                     out.add(s);
                  }
               }
            }
         }
      } catch (Throwable var5) {
      }

      return out;
   }

   /** [Status, Text] Status: 1 = aktiv, 0 = nicht aktiv, -1 = unbekannt */
   private static Object[] cookieLive(List<String> tab) {
      for (int i = 0; i < tab.size(); i++) {
         if (tab.get(i).toLowerCase(Locale.ROOT).startsWith("cookie buff")) {
            String rest = tab.get(i).substring("cookie buff".length()).replaceFirst("^[:\\s]+", "");
            if (rest.isEmpty() && i + 1 < tab.size()) {
               rest = tab.get(i + 1);
            }

            if (rest.toLowerCase(Locale.ROOT).contains("not active")) {
               return new Object[]{0, ""};
            }

            Matcher t = TIME.matcher(rest);
            return new Object[]{1, t.find() ? t.group(1) : ""};
         }
      }

      return new Object[]{-1, ""};
   }

   /** [Level (0 = keiner, -1 = unbekannt), Restzeit-Text] */
   private static Object[] potionLive(List<String> tab) {
      boolean sawEffects = false;
      boolean none = false;

      for (String s : tab) {
         String lo = s.toLowerCase(Locale.ROOT);
         if (lo.contains("active effects")) {
            sawEffects = true;
         }

         if (lo.contains("no effects active") || lo.contains("no active effects")) {
            none = true;
         }

         Matcher m = ROMAN.matcher(s);
         if (m.find()) {
            Matcher t = TIME.matcher(m.group(2));
            return new Object[]{roman(m.group(1)), t.find() ? t.group(1) : ""};
         }
      }

      if (none) {
         return new Object[]{0, ""};
      }

      return new Object[]{sawEffects ? -2 : -1, ""};
   }

   /** God Potion aktiv? null = nein/unbekannt, sonst Restzeit-Text (evtl. leer). Quellen: Tab-Footer/Widgets, dann API-Effekte. */
   private static String godPotion(List<String> tab, Profiles.Prof p) {
      for (int i = 0; i < tab.size(); i++) {
         String lo = tab.get(i).toLowerCase(Locale.ROOT);
         if (lo.contains("god potion") && !lo.contains("no god potion") && !lo.contains("not active")) {
            Matcher t = TIME.matcher(tab.get(i));
            if (t.find()) {
               return t.group(1);
            }

            if (i + 1 < tab.size()) {
               Matcher n = TIME.matcher(tab.get(i + 1));
               if (n.find()) {
                  return n.group(1);
               }
            }

            return "";
         }
      }

      if (p != null && p.raw() != null) {
         JsonElement eff = path(p.raw(), "player_data", "active_effects");
         if (eff != null && eff.isJsonArray()) {
            int running = 0;
            long elapsed = (System.currentTimeMillis() - Profiles.mineAt) / 1000L;

            for (JsonElement e : eff.getAsJsonArray()) {
               if (e.isJsonObject()) {
                  JsonObject o = e.getAsJsonObject();
                  String name = o.has("effect") ? o.get("effect").getAsString().toLowerCase(Locale.ROOT) : "";
                  long left = (o.has("ticks_remaining") ? o.get("ticks_remaining").getAsLong() : 0L) / 20L - elapsed;
                  if (left > 0L) {
                     if (name.contains("god")) {
                        return left >= 3600L ? left / 3600L + "h" : left / 60L + "m";
                     }

                     running++;
                  }
               }
            }

            // Eine God Potion setzt ~30 Effekte gleichzeitig
            if (running >= 15) {
               return "";
            }
         }
      }

      return null;
   }

   public static boolean toggleable(Row r) {
      for (Src s : ITEMS) {
         if (s.kind == 1 && s.id.equals(r.id)) {
            return true;
         }
      }

      return false;
   }

   public static void toggleManual(String id) {
      if (!Config.D.mfManual.remove(id)) {
         Config.D.mfManual.add(id);
      }

      Config.save();
   }

   private static int roman(String r) {
      return switch (r.toUpperCase(Locale.ROOT)) {
         case "I" -> 1;
         case "II" -> 2;
         case "III" -> 3;
         case "IV" -> 4;
         case "V" -> 5;
         case "VI" -> 6;
         case "VII" -> 7;
         default -> 0;
      };
   }

   private static String romanOf(int n) {
      return n >= 1 && n <= 7 ? new String[]{"I", "II", "III", "IV", "V", "VI", "VII"}[n - 1] : String.valueOf(n);
   }

   // ---------------------------------------------------------------- Rüstung / Habanero

   public record Piece(String slot, String id, String name, int level) {
   }

   private static final String[] SLOT_DE = new String[]{"Helm", "Brust", "Hose", "Schuhe"};
   private static final String[] SLOT_EN = new String[]{"Helmet", "Chest", "Legs", "Boots"};

   private static int habanero(CompoundTag root) {
      if (root == null) {
         return 0;
      }

      CompoundTag en = root.getCompoundOrEmpty("enchantments");
      int best = 0;

      for (String k : en.keySet()) {
         if (k.toLowerCase(Locale.ROOT).contains("habanero")) {
            best = Math.max(best, en.getIntOr(k, 0));
         }
      }

      return best;
   }

   private static List<Piece> armor(Profiles.Prof p) {
      List<Piece> out = new ArrayList<>();
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         EquipmentSlot[] slots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
         boolean any = false;

         for (int i = 0; i < 4; i++) {
            ItemStack st = mc.player.getItemBySlot(slots[i]);
            if (st.isEmpty()) {
               out.add(new Piece(Theme.tr(SLOT_DE[i], SLOT_EN[i]), null, null, -1));
            } else {
               any = true;
               CustomData cd = (CustomData)st.get(DataComponents.CUSTOM_DATA);
               CompoundTag t = cd == null ? null : cd.copyTag();
               String id = t == null ? null : t.getStringOr("id", null);
               out.add(new Piece(Theme.tr(SLOT_DE[i], SLOT_EN[i]), id, Theme.clean(st.getHoverName().getString()), habanero(t)));
            }
         }

         if (any) {
            return out;
         }

         out.clear();
      }

      // Fallback: Profil-API (inv_armor: Schuhe, Hose, Brust, Helm)
      Piece[] arr = new Piece[4];
      if (p != null && p.items() != null) {
         for (Profiles.PItem it : p.items()) {
            if ("armor".equals(it.cont()) && it.slot() >= 0 && it.slot() < 4) {
               int i = 3 - it.slot();
               arr[i] = new Piece(Theme.tr(SLOT_DE[i], SLOT_EN[i]), it.id(), it.name(), habanero(it.ea()));
            }
         }
      }

      for (int i = 0; i < 4; i++) {
         out.add(arr[i] != null ? arr[i] : new Piece(Theme.tr(SLOT_DE[i], SLOT_EN[i]), null, null, -1));
      }

      return out;
   }

   // ---------------------------------------------------------------- Profil-API

   private static JsonElement path(JsonObject o, String... keys) {
      JsonElement e = o;

      for (String k : keys) {
         if (e == null || !e.isJsonObject() || !e.getAsJsonObject().has(k)) {
            return null;
         }

         e = e.getAsJsonObject().get(k);
      }

      return e;
   }

   /** Sucht im ganzen Profil nach Schlüsseln/Werten (Hypixel ändert Feldnamen gern). Gibt "pfad=wert" zurück. */
   private static void scan(JsonElement e, String path, Pattern want, List<String> out, int depth) {
      if (e == null || depth > 9 || out.size() > 400) {
         return;
      }

      if (e.isJsonObject()) {
         for (Map.Entry<String, JsonElement> en : e.getAsJsonObject().entrySet()) {
            String p = path.isEmpty() ? en.getKey() : path + "." + en.getKey();
            JsonElement v = en.getValue();
            if (want.matcher(en.getKey()).find() && (v.isJsonPrimitive() || v.isJsonArray() && v.getAsJsonArray().size() < 50)) {
               out.add(p + "=" + v);
            }

            if (!en.getKey().endsWith("_contents") && !en.getKey().equals("data")) {
               scan(v, p, want, out, depth + 1);
            }
         }
      } else if (e.isJsonArray()) {
         JsonArray a = e.getAsJsonArray();

         for (int i = 0; i < Math.min(a.size(), 60); i++) {
            JsonElement v = a.get(i);
            if (v.isJsonPrimitive() && want.matcher(v.getAsString()).find()) {
               out.add(path + "[" + i + "]=" + v);
            } else {
               scan(v, path + "[" + i + "]", want, out, depth + 1);
            }
         }
      }
   }

   private static boolean truthy(String kv) {
      String v = kv.substring(kv.indexOf('=') + 1).replace("\"", "").trim().toLowerCase(Locale.ROOT);
      if (v.equals("true")) {
         return true;
      }

      if (v.equals("false") || v.equals("[]") || v.isEmpty() || v.equals("null")) {
         return false;
      }

      try {
         return Double.parseDouble(v) > 0.0;
      } catch (Exception e) {
         return kv.contains("[") || v.length() > 0;
      }
   }

   private static int number(String kv) {
      String v = kv.substring(kv.indexOf('=') + 1).replace("\"", "").trim();

      try {
         return (int)Double.parseDouble(v);
      } catch (Exception e) {
         return truthy(kv) ? 1 : 0;
      }
   }

   private static long dumpedAt = 0L;

   /** Alle Schlüsselpfade (ohne Inventar-Daten) bis Tiefe 3 – damit lassen sich unbekannte Hypixel-Feldnamen finden. */
   private static void keys(JsonElement e, String path, List<String> out, int depth) {
      if (e == null || !e.isJsonObject() || depth > 3 || out.size() > 3000) {
         return;
      }

      for (Map.Entry<String, JsonElement> en : e.getAsJsonObject().entrySet()) {
         String k = en.getKey();
         if (k.endsWith("_contents") || k.equals("data") || k.matches("[0-9a-f]{32}")) {
            continue;
         }

         String p = path.isEmpty() ? k : path + "." + k;
         JsonElement v = en.getValue();
         out.add(p + (v.isJsonPrimitive() ? "=" + v : (v.isJsonArray() ? "[" + v.getAsJsonArray().size() + "]" : "")));
         keys(v, p, out, depth + 1);
      }
   }

   private static void dump(Profiles.Prof p, List<String> tab) {
      long now = System.currentTimeMillis();
      if (p == null || p.raw() == null || dumpedFor == p && now - dumpedAt < 30000L) {
         return;
      }

      dumpedFor = p;
      dumpedAt = now;

      try {
         List<String> hits = new ArrayList<>();
         hits.add("=== TAB (Footer + Widgets) ===");
         hits.addAll(tab);
         hits.add("=== TREFFER ===");
         scan(p.raw(), "", Pattern.compile("(?i)cookie|effect|bookshelf|ladder|mason|jar|divine|gift|consum|magic_?find|mixin|wolf_fur|habanero|god|potion|buff|perk"), hits, 0);
         hits.add("=== ALLE SCHLÜSSEL ===");
         keys(p.raw(), "", hits, 0);
         Path f = FabricLoader.getInstance().getConfigDir().resolve("skynet").resolve("mf-forge-debug.txt");
         String text = String.join("\n", hits);
         Thread w = new Thread(() -> {
            try {
               Files.createDirectories(f.getParent());
               Files.writeString(f, text, StandardCharsets.UTF_8);
            } catch (Exception var2) {
            }
         }, "SkyNet-MfDebug");
         w.setDaemon(true);
         w.start();
      } catch (Exception var3) {
      }
   }

   // ---------------------------------------------------------------- Zeilen

   private record Src(String name, String id, String alt, double mf, String noteDe, String noteEn, boolean slayerOnly, int kind, String key) {
   }

   // kind: 0 = Accessory/Item besitzen, 1 = verbraucht (dauerhaft), 2 = zeitlich, 3 = nur Info
   private static final Src[] ITEMS = new Src[]{
      new Src("Booster Cookie", "BOOSTER_COOKIE", "cookie", 10.0, "zeitlich · 4 Tage", "timed · 4 days", false, 2, "cookie"),
      new Src("Divine Gift", "DIVINE_GIFT", "nether_star", 1.0, "verbrauchen, bis 5×", "consume, up to 5×", false, 1, "divine_?gift"),
      new Src("Diana's Bookshelf", "DIANAS_BOOKSHELF", "bookshelf", 1.0, "verbrauchen, dauerhaft", "consume, permanent", false, 1, "bookshelf"),
      new Src("Necron's Ladder", "NECRONS_LADDER", "ladder", 1.0, "verbrauchen, dauerhaft", "consume, permanent", false, 1, "necron.?s?_?ladder"),
      new Src("Celestial Mason Jar", "CELESTIAL_MASON_JAR", "glass_bottle", 1.0, "verbrauchen, dauerhaft", "consume, permanent", false, 1, "mason_?jar"),
      new Src("Wolf Fur Mixin", "WOLF_FUR_MIXIN", "potion", 5.0, "Mixin · nur Slayer-Bosse", "mixin · slayer bosses only", true, 2, "wolf_?fur"),
      new Src("Shriveled Bracelet", "SHRIVELED_BRACELET", "chain", 5.0, "Accessory · nur Tarantula/Arachne", "accessory · Tarantula/Arachne only", true, 0, null),
      new Src("Anguish Artifact", "ANGUISH_ARTIFACT", "ender_eye", 1.5, "Accessory", "accessory", false, 0, null),
      new Src("Pulse Ring", "PULSE_RING", "heart_of_the_sea", 0.5, "Accessory · aufrüstbar bis +2", "accessory · upgrades to +2", false, 0, null),
      new Src("Beastslayer's Codex", "BEASTSLAYERS_CODEX", "book", 1.0, "Accessory", "accessory", false, 0, null)
   };

   public static List<Row> rows(Profiles.Prof p) {
      List<Row> out = new ArrayList<>();
      Set<String> have = new HashSet<>();
      Map<String, String> where = new HashMap<>();
      if (p != null && p.items() != null) {
         for (Profiles.PItem it : p.items()) {
            if (it.id() != null) {
               have.add(it.id());
               where.putIfAbsent(it.id(), it.where());
            }
         }
      }

      // Live-Inventar zählt auch (frisch gekauft, API noch alt)
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         for (ItemStack st : mc.player.getInventory().getNonEquipmentItems()) {
            CustomData cd = st.isEmpty() ? null : (CustomData)st.get(DataComponents.CUSTOM_DATA);
            if (cd != null) {
               String id = cd.copyTag().getStringOr("id", "");
               if (!id.isEmpty()) {
                  have.add(id);
                  where.putIfAbsent(id, Theme.tr("Inventar", "Inventory"));
               }
            }
         }
      }

      List<String> tab = tabLines();
      dump(p, tab);
      // Profil-JSON nur einmal pro geladenem Profil durchsuchen (rows() läuft alle 2 s)
      if (apiFor != p) {
         apiFor = p;
         apiCache = new ArrayList<>();
         if (p != null && p.raw() != null) {
            scan(p.raw(), "", Pattern.compile("(?i)cookie|bookshelf|ladder|mason|divine|consum|wolf_fur"), apiCache, 0);
         }
      }

      List<String> api = apiCache;

      for (Src s : ITEMS) {
         double c = Prices.value(s.id);
         int state = MISSING;
         String status = "";
         String note = Theme.tr(s.noteDe, s.noteEn);
         switch (s.kind) {
            case 0:
               if (have.contains(s.id)) {
                  state = HAVE;
                  status = Theme.tr("✔ hast du", "✔ owned");
               }
               break;
            case 1: {
               int n = 0;
               Pattern k = Pattern.compile("(?i)" + s.key);

               for (String kv : api) {
                  String key = kv.substring(0, kv.indexOf('='));
                  if (k.matcher(key).find() || k.matcher(kv).find() && kv.contains("[")) {
                     n = Math.max(n, number(kv));
                  }
               }

               if (s.id.equals("DIVINE_GIFT")) {
                  if (n >= 5) {
                     state = HAVE;
                     status = "✔ 5/5";
                  } else if (n > 0) {
                     state = PARTIAL;
                     status = n + "/5";
                     note = Theme.tr("noch " + (5 - n) + "× verbrauchen", (5 - n) + "× more to consume");
                  }
               } else if (n > 0) {
                  state = HAVE;
                  status = Theme.tr("✔ verbraucht", "✔ consumed");
               }

               // Manuell abgehakt (die API liefert diese Felder nicht zuverlässig)
               if (state != HAVE && Config.D.mfManual.contains(s.id)) {
                  state = HAVE;
                  status = s.id.equals("DIVINE_GIFT") ? "✔ 5/5" : Theme.tr("✔ verbraucht", "✔ consumed");
                  note = Theme.tr("manuell abgehakt · Klick = zurücksetzen", "checked manually · click = undo");
               } else if (state != HAVE) {
                  note = note + Theme.tr(" · Klick = hab ich", " · click = done");
               }

               if (state != HAVE && have.contains(s.id)) {
                  state = PARTIAL;
                  status = Theme.tr("im Besitz!", "owned!");
                  note = Theme.tr("liegt in: " + where.get(s.id) + " – Rechtsklick zum Verbrauchen", "in: " + where.get(s.id) + " – right-click to consume");
               }
               break;
            }
            case 2:
               if (s.id.equals("BOOSTER_COOKIE")) {
                  Object[] ck = cookieLive(tab);
                  int st = (Integer)ck[0];
                  if (st < 0 && p != null && p.raw() != null) {
                     JsonElement e = path(p.raw(), "profile", "cookie_buff_active");
                     if (e != null && e.isJsonPrimitive()) {
                        st = e.getAsBoolean() ? 1 : 0;
                     }
                  }

                  if (st == 1) {
                     state = ACTIVE;
                     status = Theme.tr("aktiv", "active") + (((String)ck[1]).isEmpty() ? "" : " · " + ck[1]);
                  } else if (st == 0) {
                     status = Theme.tr("nicht aktiv", "not active");
                  }
               } else {
                  for (String kv : api) {
                     if (kv.toLowerCase(Locale.ROOT).contains("wolf_fur") && kv.toLowerCase(Locale.ROOT).contains("effect")) {
                        state = ACTIVE;
                        status = Theme.tr("aktiv", "active");
                     }
                  }
               }
         }

         out.add(new Row(s.name, s.id, s.alt, s.mf, c, state, note, status, s.slayerOnly, null, s.kind == 2 ? 1 : 0));
      }

      // Habanero Tactics: Ultimate-Verzauberung auf der Rüstung, pro Teil
      List<Piece> parts = armor(p);
      int done = 0;
      int worn = 0;

      for (Piece pc : parts) {
         if (pc.level >= 0) {
            worn++;
         }

         if (pc.level >= 5) {
            done++;
         }
      }

      double hc = Prices.value(HAB_ID);
      if (Double.isNaN(hc) || hc <= 0.0) {
         hc = Prices.value("ENCHANTMENT_HABANERO_TACTICS_5");
      }

      StringBuilder miss = new StringBuilder();

      for (Piece pc : parts) {
         if (pc.level < 5) {
            if (miss.length() > 0) {
               miss.append(", ");
            }

            miss.append(pc.slot).append(pc.level > 0 ? " (" + romanOf(pc.level) + ")" : "");
         }
      }

      String hNote = worn == 0
         ? Theme.tr("keine Rüstung erkannt · braucht Smoldering Polarization", "no armor found · needs Smoldering Polarization")
         : (done >= 4
            ? Theme.tr("auf allen 4 Teilen · braucht Smoldering Polarization", "on all 4 pieces · needs Smoldering Polarization")
            : Theme.tr("fehlt auf: ", "missing on: ") + miss + Theme.tr(" · Preis pro Buch", " · price per book"));
      out.add(
         new Row(
            "Habanero Tactics V",
            HAB_ID,
            "enchanted_book",
            5.0,
            hc,
            done >= 4 ? HAVE : (done > 0 ? PARTIAL : MISSING),
            hNote,
            worn == 0 ? "" : done + "/4",
            true,
            parts,
            0
         )
      );
      // Magic-Find-Trank
      Object[] pot = potionLive(tab);
      int lvl = (Integer)pot[0];
      String ptxt = (String)pot[1];
      if (lvl == -1 && p != null && p.raw() != null) {
         JsonElement eff = path(p.raw(), "player_data", "active_effects");
         if (eff != null && eff.isJsonArray()) {
            lvl = 0;

            for (JsonElement e : eff.getAsJsonArray()) {
               if (e.isJsonObject()) {
                  JsonObject o = e.getAsJsonObject();
                  String name = o.has("effect") ? o.get("effect").getAsString().toLowerCase(Locale.ROOT) : "";
                  if (name.contains("magic_find")) {
                     long ticks = o.has("ticks_remaining") ? o.get("ticks_remaining").getAsLong() : 0L;
                     long left = ticks / 20L - (System.currentTimeMillis() - Profiles.mineAt) / 1000L;
                     if (left > 0L || o.has("infinite") && o.get("infinite").getAsBoolean()) {
                        lvl = o.has("level") ? o.get("level").getAsInt() : 1;
                        ptxt = left > 0L ? (left >= 3600L ? left / 3600L + "h " : "") + left % 3600L / 60L + "m" : "";
                     }
                  }
               }
            }
         }
      }

      if (lvl < 0 && buffLevel > 0 && System.currentTimeMillis() - buffAt < 3600000L) {
         lvl = buffLevel;
         ptxt = Theme.tr("getrunken", "drunk");
      }

      // God Potion enthält Magic Find IV
      String god = godPotion(tab, p);
      boolean viaGod = false;
      if (lvl <= 0 && god != null) {
         lvl = 4;
         viaGod = true;
         ptxt = "God Potion" + (god.isEmpty() ? "" : " · " + god);
      }

      out.add(
         new Row(
            "Magic Find Potion" + (lvl > 0 ? " " + romanOf(lvl) : " IV"),
            "POTION",
            "potion",
            10.0,
            0.0,
            lvl > 0 ? ACTIVE : MISSING,
            viaGod ? Theme.tr("über God Potion (enthält Magic Find IV)", "via God Potion (includes Magic Find IV)") : Theme.tr("brauen/kaufen oder God Potion · zeitlich", "brew/buy or God Potion · timed"),
            lvl > 0 ? Theme.tr("aktiv", "active") + (ptxt.isEmpty() ? "" : " · " + ptxt) : (lvl == 0 ? Theme.tr("nicht aktiv", "not active") : ""),
            false,
            null,
            1
         )
      );
      if (p == null) {
         return sort(out);
      }

      if (p.slayers() != null) {
         for (Profiles.Slayer s : p.slayers()) {
            SlayerType t = type(s.name());
            if (t != null) {
               long[] lv = t.levels();
               int l = s.level();
               boolean rift = t == SlayerType.RIFTSTALKER;
               int max = lv.length;
               double left = 0.0;

               for (int i = l + 1; i <= max; i++) {
                  left += mfAt(i, rift);
               }

               String alt = rift ? "redstone" : null;
               if (l >= max) {
                  out.add(new Row(t.display + " " + max, t.iconId, alt, mfAt(max, rift), 0.0, HAVE, "max", "✔ max", true, null, 2));
               } else {
                  int tier = 4;
                  long kills = (long)Math.ceil(Math.max(0.0, lv[l] - s.xp()) / Math.max(1L, t.killXp(tier)));
                  double cost = (double)kills * t.questCost(tier);
                  String note = Theme.tr(
                     "Level " + (l + 1) + ": ~" + kills + " T4-Kills · noch +" + fmt(left) + " MF bis Max",
                     "Level " + (l + 1) + ": ~" + kills + " T4 kills · +" + fmt(left) + " MF left to max"
                  );
                  out.add(new Row(t.display + " Slayer " + (l + 1), t.iconId, alt, mfAt(l + 1, rift), cost, MISSING, note, "LVL " + l, false, null, 0));
               }
            }
         }
      }

      if (p.skills() != null) {
         for (Profiles.SkillLv s : p.skills()) {
            if (s.key().toLowerCase(Locale.ROOT).contains("combat")) {
               double left = 0.0;

               for (int i = s.level() + 1; i <= 60; i++) {
                  left += combatMf(i);
               }

               boolean max = left <= 0.0;
               out.add(
                  new Row(
                     max ? "Combat 60" : "Combat " + (s.level() + 1),
                     "STONE_SWORD",
                     "stone_sword",
                     max ? 0.0 : combatMf(s.level() + 1),
                     0.0,
                     max ? HAVE : MISSING,
                     Theme.tr("XP · noch +" + fmt(left) + " MF bis Combat 60", "XP · +" + fmt(left) + " MF left to Combat 60"),
                     max ? "✔ max" : "LVL " + s.level(),
                     false,
                     null,
                     max ? 2 : 0
                  )
               );
            }
         }
      }

      return sort(out);
   }

   private static double mfAt(int level, boolean rift) {
      return rift ? (level >= 5 ? 2 : 1) : (level >= 9 ? 2 : 1);
   }

   private static double combatMf(int level) {
      return level <= 10 ? 0.1 : (level <= 20 ? 0.2 : (level <= 30 ? 0.3 : (level <= 40 ? 0.4 : 0.5)));
   }

   private static SlayerType type(String name) {
      String n = name.toLowerCase(Locale.ROOT);

      for (SlayerType t : SlayerType.values()) {
         if (t.display.toLowerCase(Locale.ROOT).contains(n) || n.contains(t.display.toLowerCase(Locale.ROOT))) {
            return t;
         }
      }

      return null;
   }

   /** Abschnitt: 0 = fehlt (billigstes MF zuerst), 1 = zeitlich, 2 = erledigt */
   public static int section(Row r) {
      if (r.state == HAVE || r.state == ACTIVE && r.group != 1) {
         return 2;
      }

      return r.group == 1 ? 1 : 0;
   }

   private static List<Row> sort(List<Row> l) {
      l.sort((a, b) -> {
         int sa = section(a);
         int sb = section(b);
         if (sa != sb) {
            return sa - sb;
         }

         if (a.state == PARTIAL != (b.state == PARTIAL)) {
            return a.state == PARTIAL ? -1 : 1;
         }

         return Double.compare(a.perMf(), b.perMf());
      });
      return l;
   }

   public static String fmt(double v) {
      return v == Math.floor(v) ? Long.toString((long)v) : String.format(Locale.ROOT, "%.1f", v);
   }

   /**
    * @param state  MISSING / HAVE / PARTIAL / ACTIVE
    * @param status kurzer Status rechts (z. B. "aktiv · 3d 4h", "2/4", "✔ verbraucht")
    * @param pieces Rüstungsteile (nur Habanero), sonst null
    * @param group  0 = dauerhaft, 1 = zeitlich, 2 = erledigt
    */
   public record Row(
      String name, String id, String alt, double mf, double coins, int state, String note, String status, boolean slayerOnly, List<Piece> pieces, int group
   ) {
      public boolean have() {
         return this.state == HAVE || this.state == ACTIVE;
      }

      public double perMf() {
         return this.coins > 0.0 && this.mf > 0.0 ? this.coins / this.mf : Double.MAX_VALUE;
      }
   }
}
