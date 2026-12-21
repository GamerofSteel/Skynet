package net.skynet.museum;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.skynet.Data;
import net.skynet.Fmt;
import net.skynet.Safe;
import net.skynet.common.Fx;
import net.skynet.common.Overlays;
import net.skynet.common.SbItems;
import net.skynet.common.Slots;
import net.skynet.qol.Gui;

/**
 * Museum-Helfer: liest die Museum-Seiten aus (gespendet/fehlt), merkt sich das pro Profil und zeigt neben der Kiste
 * die billigsten fehlenden Items (Sets = Summe der Teile). /skynetmuseum dump | reset.
 */
public final class Museum {
   private static final String API = "https://api.hypixel.net/v2/resources/skyblock/items";
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final int PANEL_W = 178;
   private static final String OVERLAY_ID = "museum";
   private static final int SHOW = 8;

   private static volatile MuseumData data;
   private static volatile boolean loading;
   private static long loadFailedAt;

   private static Store store = new Store();
   private static boolean storeLoaded;
   private static String profile = "default";

   /** Aktuelle Seite: Slot-Index → Eintrag und Zustand (1 gespendet, 0 fehlt). */
   private static final Map<Integer, MuseumData.Entry> pageEntry = new HashMap<>();
   private static final Map<Integer, Integer> pageState = new HashMap<>();
   private static AbstractContainerScreen<?> pageScreen;
   private static boolean pageActive;
   private static long scannedAt;
   private static String lastSig = "";
   /** Letzte Kiste mit „Museum“ im Titel, für /skynetmuseum dump. */
   private static List<String> lastDump = List.of();
   /** Alle Museum-Seiten dieser Sitzung (Titel → Zeilen), für /skynetmuseum dump. */
   private static final Map<String, List<String>> DUMPS = new LinkedHashMap<>();

   /** Pro Profil: Schlüssel → 1 gespendet / 0 fehlt. */
   static final class Store {
      Map<String, Map<String, Integer>> profiles = new LinkedHashMap<>();
   }

   private Museum() {
   }

   public static void register() {
      // im Overlay-Editor: Standardlage = rechts neben einer 6-reihigen Kiste in der Bildschirmmitte
      Overlays.free(OVERLAY_ID, "Museum helper", "Museum", "museum missing donate cheapest items xp", null, null, (g, f, sw, sh) -> {
         int left = (sw - 176) / 2;
         int x = left + 176 + 6;
         if (x + PANEL_W > sw - 2) {
            x = Math.max(2, left - PANEL_W - 6);
         }
         return new Overlays.Part(new int[]{x, Math.max(0, (sh - 222) / 2), PANEL_W, 196}, null);
      });
      ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
         if (screen instanceof AbstractContainerScreen<?> acs) {
            // afterForeground: nach Slots/Beschriftung, aber VOR dem Tooltip (afterExtract läge über dem Tooltip)
            ScreenEvents.afterForeground(screen).register((sc, g) -> { int mx = g.mouseX(); int my = g.mouseY(); float pt = g.partialTicks(); Safe.run("museum", () -> {
               org.joml.Matrix3x2fStack pose = g.pose();
               float tx = pose.m20();
               float ty = pose.m21();
               pose.pushMatrix();
               // falls Minecraft hier noch auf die Kiste verschoben ist: zurück auf Bildschirm-Koordinaten
               pose.translate(-tx, -ty);
               try {
                  frame(acs, g);
               } finally {
                  pose.popMatrix();
               }
            }); });
         }
      });
      ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
         if (!overlay) {
            Safe.run("museum chat", () -> onChat(Gui.strip(msg.getString())));
         }
      });
      ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(ClientCommands.literal("skynetmuseum")
         .executes(c -> {
            summary();
            return 1;
         })
         .then(ClientCommands.literal("dump").executes(c -> {
            dump();
            return 1;
         }))
         .then(ClientCommands.literal("reset").executes(c -> {
            states().clear();
            save();
            missingCache = null;
            msg("§7Museum-Daten für Profil §f" + profile + " §7gelöscht.");
            return 1;
         }))));
   }

   // ---------- Profil ----------

   /** Letzte Chat-Zeilen zum Museum (für den Dump, Wortlaut ist nicht sicher bekannt). */
   private static final List<String> CHAT = new ArrayList<>();

   static void onChat(String s) {
      String low = s.toLowerCase(Locale.ROOT);
      if (low.contains("museum") || low.contains("donat")) {
         synchronized (CHAT) {
            CHAT.add(s);
            if (CHAT.size() > 30) {
               CHAT.remove(0);
            }
         }
         // Spende im Chat: „… donated … to your Museum“ o. ä. → Eintrag sofort als gespendet merken
         MuseumData d = data;
         if (d != null && low.contains("donat") && !low.contains("not donated") && !low.contains("removed")) {
            MuseumData.Entry e = d.find(s);
            if (e != null) {
               Map<String, Integer> st = states();
               if (!Integer.valueOf(1).equals(st.put(e.key(), 1))) {
                  save();
               }
               missingCache = null;
               lastSig = "";
            }
         }
      }
      String p = null;
      if (s.startsWith("You are playing on profile: ")) {
         p = s.substring("You are playing on profile: ".length());
      } else if (s.startsWith("Your profile was changed to: ")) {
         p = s.substring("Your profile was changed to: ".length());
      }
      if (p != null) {
         p = p.replaceAll("\\(.*\\)", "").trim();
         if (!p.isEmpty()) {
            profile = p;
         }
      }
   }

   private static Map<String, Integer> states() {
      loadStore();
      return store.profiles.computeIfAbsent(profile, k -> new LinkedHashMap<>());
   }

   // ---------- Daten ----------

   private static MuseumData data() {
      MuseumData d = data;
      if (d == null && !loading && System.currentTimeMillis() - loadFailedAt > 60_000L) {
         loading = true;
         CompletableFuture.runAsync(() -> {
            try {
               HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
               HttpRequest req = HttpRequest.newBuilder(URI.create(API)).timeout(Duration.ofSeconds(30)).header("User-Agent", "SkyNet").GET().build();
               HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
               if (res.statusCode() != 200) {
                  throw new IllegalStateException("HTTP " + res.statusCode());
               }
               data = MuseumData.parse(JsonParser.parseString(res.body()).getAsJsonObject());
            } catch (Throwable t) {
               loadFailedAt = System.currentTimeMillis();
            } finally {
               loading = false;
            }
         });
      }
      return d;
   }

   /** Stückpreis: Bazaar-Sofortkauf, sonst Lowest BIN; -1 = kein Preis. */
   static double unit(String id) {
      try {
         Data.Bz bz = Data.bazaar.get(id);
         if (bz != null && bz.buy() > 0.0) {
            return bz.buy();
         }
         Double l = Data.lbin.get(id);
         return l != null && l > 0.0 ? l : -1.0;
      } catch (Throwable t) {
         return -1.0;
      }
   }

   // ---------- Seite auslesen ----------

   /** 1 gespendet, 0 fehlt, -1 unklar. Wortlaut im Spiel nicht geprüft: /skynetmuseum dump zeigt ihn. */
   static int classify(ItemStack st, List<String> lore) {
      String l = String.join("\n", lore).toLowerCase(Locale.ROOT);
      // „You have not donated this, but you have been credited … due to your X donation“ = erledigt
      if (l.contains("been credited") || l.contains("credited with the progress")) {
         return 1;
      }
      if (l.contains("not donated") || l.contains("haven't donated") || l.contains("has not been donated") || l.contains("missing")
         || l.contains("click to donate")) {
         return 0;
      }
      if (l.contains("donated")) {
         return 1;
      }
      // 26.x: Farbstoffe stecken in Items.DYE (ColorCollection), daher über die Registry-ID
      if ("gray_dye".equals(BuiltInRegistries.ITEM.getKey(st.getItem()).getPath())) {
         return 0;
      }
      return -1;
   }

   private static void scan(AbstractContainerScreen<?> s, MuseumData d) {
      String title = Gui.title(s);
      boolean museumTitle = title.toLowerCase(Locale.ROOT).contains("museum");
      StringBuilder sig = new StringBuilder(title);
      List<Slot> slots = new ArrayList<>();
      int containerSlots = Math.max(0, s.getMenu().slots.size() - 36);
      for (Slot sl : s.getMenu().slots) {
         if (sl.index >= containerSlots) {
            break;
         }
         ItemStack st = sl.getItem();
         if (!st.isEmpty()) {
            slots.add(sl);
            sig.append('|').append(sl.index).append(Gui.name(st)).append(st.getCount());
         }
      }
      String sg = sig.toString();
      if (sg.equals(lastSig) && s == pageScreen) {
         return;
      }
      lastSig = sg;
      pageScreen = s;
      pageEntry.clear();
      pageState.clear();
      List<String> dumpLines = new ArrayList<>();
      int classified = 0;
      for (Slot sl : slots) {
         ItemStack st = sl.getItem();
         String name = Gui.name(st);
         String id = Gui.sbId(st);
         List<String> lore = Gui.lore(st);
         MuseumData.Entry e = d.match(name, id);
         int v = -1;
         if (e != null) {
            v = classify(st, lore);
            pageEntry.put(sl.index, e);
            pageState.put(sl.index, v);
            classified += v >= 0 ? 1 : 0;
         }
         dumpLines.add("#" + sl.index + " " + BuiltInRegistries.ITEM.getKey(st.getItem()) + " | " + name + " | id=" + id
            + " | match=" + (e == null ? "-" : e.key()) + " | state=" + v + " | " + String.join(" / ", lore));
      }
      // Museum erkannt: Titel passt oder sehr viele Einträge, UND mindestens 3 Slots mit klarem Zustand
      // (Garderobe, Truhen, AH haben kein „Donated“/grauen Farbstoff und fallen so raus)
      pageActive = (museumTitle && pageEntry.size() >= 3 || pageEntry.size() >= 10) && classified >= 3;
      if (museumTitle || pageEntry.size() >= 3) {
         dumpLines.add(0, "Titel: " + title + " | Treffer: " + pageEntry.size() + " | mit Zustand: " + classified + " | aktiv: " + pageActive
            + " | Profil: " + profile);
         lastDump = dumpLines;
         DUMPS.put(title, dumpLines);
      }
      if (pageActive) {
         Map<String, Integer> st = states();
         boolean changed = false;
         for (Map.Entry<Integer, MuseumData.Entry> e : pageEntry.entrySet()) {
            int v = pageState.getOrDefault(e.getKey(), -1);
            if (v >= 0) {
               Integer old = st.put(e.getValue().key(), v);
               changed |= old == null || old != v;
            }
         }
         if (changed) {
            save();
         }
      }
   }

   // ---------- Anzeige ----------

   private static void frame(AbstractContainerScreen<?> s, GuiGraphicsExtractor g) {
      if (!Gui.inSkyBlock()) {
         return;
      }
      MuseumData d = data;
      if (d == null) {
         // Item-Liste (ca. 5 MB) erst laden, wenn eine Museum-Kiste offen ist
         if (Gui.title(s).toLowerCase(Locale.ROOT).contains("museum")) {
            data();
         }
         return;
      }
      if (migratedFor != d) {
         migratedFor = d;
         migrate(d);
      }
      long now = System.currentTimeMillis();
      if (s != pageScreen || now - scannedAt > 250L) {
         scannedAt = now;
         scan(s, d);
      }
      // Hauptmenü „Your Museum“ und die Kategorie-Übersichten: nur das Panel, keine Rahmen
      String low = Gui.title(s).toLowerCase(Locale.ROOT);
      boolean menu = !pageActive && (low.contains("your museum") || low.startsWith("museum") && !low.contains("special"));
      if (!pageActive && !menu) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (missingCache == null || now - missingAt > 500L) {
         missingCache = missing(d);
         missingAt = now;
      }
      List<Row> missing = missingCache;
      String best = missing.isEmpty() || missing.get(0).price <= 0 ? null : missing.get(0).e.key();
      // Seite: fehlende rot, das billigste fehlende der Seite golden
      Slot cheapest = null;
      double cheapestPrice = Double.MAX_VALUE;
      for (Map.Entry<Integer, MuseumData.Entry> e : menu ? Map.<Integer, MuseumData.Entry>of().entrySet() : pageEntry.entrySet()) {
         Integer v = pageState.get(e.getKey());
         if (v != null && v == 0) {
            Slot sl = s.getMenu().slots.get(e.getKey());
            Slots.frame(s, g, sl, 0xFFE04040);
            double p = MuseumData.price(e.getValue(), Museum::unit);
            if (p > 0 && p < cheapestPrice) {
               cheapestPrice = p;
               cheapest = sl;
            }
         }
      }
      if (cheapest != null) {
         Slots.fill(s, g, cheapest, 0x50FFC83D);
         Slots.frame(s, g, cheapest, 0xFFFFC83D);
      }
      panel(s, g, mc.font, d, missing, best);
   }

   private record Row(MuseumData.Entry e, double price) {
   }

   private static MuseumData migratedFor;

   /** Alte Schlüssel einzelner Ketten-Stufen (bis 5.0.181) auf den Ketten-Eintrag umschreiben; „gespendet“ gewinnt. */
   private static void migrate(MuseumData d) {
      loadStore();
      boolean changed = false;
      for (Map<String, Integer> st : store.profiles.values()) {
         for (String k : new ArrayList<>(st.keySet())) {
            if (d.entries.containsKey(k)) {
               continue;
            }
            MuseumData.Entry e = d.forItem(k);
            Integer v = st.remove(k);
            changed = true;
            if (e != null && v != null) {
               st.merge(e.key(), v, Math::max);
            }
         }
      }
      if (changed) {
         save();
      }
   }

   private static List<Row> missingCache;
   private static long missingAt;

   /** Fehlende (gesehene) Einträge: mit Preis aufsteigend, danach ohne Preis. */
   private static List<Row> missing(MuseumData d) {
      List<Row> out = new ArrayList<>();
      for (Map.Entry<String, Integer> e : states().entrySet()) {
         if (e.getValue() == 0 && !d.credited(e.getKey(), states())) {
            MuseumData.Entry en = d.entries.get(e.getKey());
            if (en != null) {
               out.add(new Row(en, MuseumData.price(en, Museum::unit)));
            }
         }
      }
      out.sort(Comparator.comparingDouble((Row r) -> r.price > 0 ? r.price : Double.MAX_VALUE).thenComparing(r -> r.e.name()));
      return out;
   }

   private static void panel(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Font f, MuseumData d, List<Row> missing, String best) {
      int x = Slots.left(s) + 176 + 6;
      if (x + PANEL_W > s.width - 2) {
         x = Math.max(2, Slots.left(s) - PANEL_W - 6);
      }
      int y = Slots.top(s);
      int seen = 0;
      int donated = 0;
      // nur aktuelle Einträge zählen (alte Schlüssel einzelner Ketten-Stufen aus 5.0.179–181 ignorieren)
      for (Map.Entry<String, Integer> e : states().entrySet()) {
         if (d.entries.containsKey(e.getKey())) {
            seen++;
            donated += e.getValue() == 1 || d.credited(e.getKey(), states()) ? 1 : 0;
         }
      }
      long noPrice = missing.stream().filter(r -> r.price <= 0).count();
      List<String> lines = new ArrayList<>();
      lines.add("§6§lSkyNet Museum");
      lines.add("§7Erfasst §f" + seen + "§7/" + d.entries.size() + " §8· §a" + donated + " §7gespendet §8· §c" + missing.size() + " §7fehlen");
      if (missing.isEmpty()) {
         lines.add(seen == 0 ? "§7Blätter die Museum-Seiten durch," : "§aKeine fehlenden Items gesehen.");
         if (seen == 0) {
            lines.add("§7ich merke mir, was fehlt.");
         }
      } else {
         lines.add("§eBilligstes nächstes:");
      }
      List<Row> priced = missing.stream().filter(r -> r.price > 0).toList();
      int shown = Math.min(SHOW, priced.size());
      int rowsY = y + 6 + lines.size() * 10;
      int h = 6 + lines.size() * 10 + shown * 18 + (noPrice > 0 ? 12 : 0) + (seen < d.entries.size() && seen > 0 ? 12 : 0) + 4;
      // Overlay-Editor: verschoben/skaliert/ausgeblendet über /skynet overlay
      if (!Overlays.begin(g, OVERLAY_ID, 1.0F, x, y, PANEL_W, h, s.width, s.height)) {
         return;
      }
      try {
         body(g, f, x, y, h, lines, priced, shown, rowsY, noPrice, seen < d.entries.size() && seen > 0, best);
      } finally {
         Overlays.end(g);
      }
   }

   private static void body(GuiGraphicsExtractor g, Font f, int x, int y, int h, List<String> lines, List<Row> priced, int shown, int rowsY,
      long noPrice, boolean more, String best) {
      g.fill(x, y, x + PANEL_W, y + h, 0xD0101018);
      g.fill(x, y, x + PANEL_W, y + 1, 0xFFFFC83D);
      int ly = y + 6;
      for (String l : lines) {
         g.text(f, cut(f, l, PANEL_W - 10), x + 5, ly, -1, true);
         ly += 10;
      }
      int i = 0;
      for (Row r : priced) {
         if (i >= shown) {
            break;
         }
         int ry = rowsY + i * 18;
         ItemStack icon = icon(r.e);
         if (icon != null) {
            g.item(icon, x + 4, ry);
         }
         String name = (r.e.key().equals(best) ? "§6" : "§f") + r.e.name();
         g.text(f, cut(f, name, PANEL_W - 28), x + 24, ry, -1, true);
         String sub = "§6" + Fmt.coins(r.price) + " §8· §7" + r.e.xp() + " XP §8· §7" + Fmt.coins(r.price / Math.max(1, r.e.xp())) + "/XP";
         g.text(f, cut(f, sub, PANEL_W - 28), x + 24, ry + 9, -1, true);
         i++;
      }
      ly = rowsY + shown * 18;
      if (noPrice > 0) {
         g.text(f, "§8+ " + noPrice + " ohne Preis (nicht kaufbar)", x + 5, ly + 2, -1, true);
         ly += 12;
      }
      if (more) {
         g.text(f, cut(f, "§8Weitere Seiten öffnen für mehr", PANEL_W - 10), x + 5, ly + 2, -1, true);
      }
   }

   private static ItemStack icon(MuseumData.Entry e) {
      try {
         String id = e.ids().get(0);
         ItemStack st = SbItems.pack(e.name(), id);
         if (st == null) {
            st = SbItems.forId(id);
         }
         return st;
      } catch (Throwable t) {
         return null;
      }
   }

   private static String cut(Font f, String s, int w) {
      if (f.width(s) <= w) {
         return s;
      }
      String t = s;
      while (t.length() > 1 && f.width(t + "…") > w) {
         t = t.substring(0, t.length() - 1);
      }
      return t + "…";
   }

   // ---------- Befehle ----------

   private static void msg(String s) {
      Fx.msg("§6[SkyNet Museum]", s);
   }

   private static void summary() {
      MuseumData d = data();
      if (d == null) {
         msg("§7Lade Museum-Liste … gleich nochmal.");
         return;
      }
      List<Row> m = missing(d);
      long seen = states().keySet().stream().filter(d.entries::containsKey).count();
      msg("§7Profil §f" + profile + "§7: §f" + seen + "§7/" + d.entries.size() + " erfasst, §c" + m.size() + " §7fehlen.");
      int n = 0;
      for (Row r : m) {
         if (r.price <= 0 || n++ >= 5) {
            break;
         }
         msg("§f" + r.e.name() + " §6" + Fmt.coins(r.price) + " §8(" + r.e.xp() + " XP)");
      }
   }

   private static void dump() {
      try {
         Path p = FabricLoader.getInstance().getConfigDir().resolve("skynet-museum-dump.txt");
         List<String> all = new ArrayList<>();
         for (List<String> page : DUMPS.values()) {
            all.addAll(page);
            all.add("");
         }
         synchronized (CHAT) {
            all.add("Museum-Chat (letzte " + CHAT.size() + "):");
            for (String c : CHAT) {
               all.add("  " + c);
            }
         }
         MuseumData d = data;
         if (d != null) {
            // Einträge, die auf keiner Seite erkannt wurden
            all.add("Nie erkannt (" + profile + "):");
            for (MuseumData.Entry e : d.entries.values()) {
               if (!states().containsKey(e.key())) {
                  all.add("  " + e.key() + " | " + e.name() + " | " + String.join(",", e.ids()));
               }
            }
         }
         Files.writeString(p, DUMPS.isEmpty() ? "(noch keine Museum-Kiste geöffnet)" : String.join("\n", all));
         msg("§7" + DUMPS.size() + " Museum-Seiten gespeichert: §fconfig/skynet-museum-dump.txt");
      } catch (Throwable t) {
         msg("§cDump fehlgeschlagen: " + t.getMessage());
      }
   }

   // ---------- Speichern ----------

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("skynet-museum.json");
   }

   private static void loadStore() {
      if (storeLoaded) {
         return;
      }
      storeLoaded = true;
      try {
         Path f = file();
         if (Files.exists(f)) {
            Store s = GSON.fromJson(Files.readString(f), Store.class);
            if (s != null && s.profiles != null) {
               store = s;
            }
         }
      } catch (Throwable ignored) {
      }
   }

   private static void save() {
      try {
         Path f = file();
         Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
         Files.writeString(tmp, GSON.toJson(store));
         Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
      } catch (Throwable ignored) {
      }
   }
}
