package net.skynet.qol;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.common.Overlays;
import net.skynet.gui.Theme;

/**
 * Aktuelles Pet als kleine Kristall-Pille links neben der Hotbar: Pet-Kopf mit Level, Name in Seltenheitsfarbe,
 * feiner XP-Strich. Quellen: Chat (summon/despawn/Autopet/Level-up, Farbe aus der Nachricht) und das Pets-Menü.
 */
public final class PetHud {
   static final Pattern SUMMON = Pattern.compile("^You summoned your (.+?)!$");
   static final Pattern DESPAWN = Pattern.compile("^You despawned your (.+?)!$");
   static final Pattern AUTOPET = Pattern.compile("^Autopet equipped your (.+?)! VIEW RULE$");
   static final Pattern LEVELUP = Pattern.compile("^Your (.+?) leveled up to level (\\d+)!$");
   static final Pattern LVL = Pattern.compile("^\\[Lvl (\\d+)] (.+)$");
   static final Pattern PROGRESS = Pattern.compile("^Progress to Level \\d+: ([\\d.]+)%");
   /** Legacy-Farbcode → Seltenheit (NEU-Index 0..5). */
   private static final String RARITY_CODES = "fa956dc";
   private static final int[] RARITY_RGB = {0xFFFFFFFF, 0xFF55FF55, 0xFF5555FF, 0xFFAA00AA, 0xFFFFAA00, 0xFFFF55FF, 0xFFFF5555};
   private static final Map<String, ItemStack> ICONS = new HashMap<>();
   private static final Map<String, Long> ICON_MISS = new HashMap<>();

   private PetHud() {
   }

   /** Name ohne Skin-Sterne; „[Lvl 100] X“ → {X, 100}. */
   static Object[] parse(String pet) {
      String n = pet.replaceAll("[✦⭐]", "").trim();
      Matcher m = LVL.matcher(n);
      if (m.matches()) {
         return new Object[]{m.group(2).trim(), Integer.parseInt(m.group(1))};
      }
      return new Object[]{n, -1};
   }

   /** Seltenheit 0..5 aus einer RGB-Farbe, -1 wenn keine Pet-Seltenheit. */
   static int rarityOf(int rgb) {
      for (int i = 0; i < RARITY_RGB.length; i++) {
         if ((RARITY_RGB[i] & 0xFFFFFF) == (rgb & 0xFFFFFF)) {
            return i;
         }
      }
      return -1;
   }

   /** Farbe des Pet-Namens in der Chat-Nachricht (Style oder §-Code davor). */
   static int colorIn(Component msg, String name) {
      if (msg == null) {
         return -1;
      }
      String key = name.split(" ")[0];
      Optional<Integer> styled = msg.visitUnbounded((Style st, String text) -> {
         TextColor c = st.getColor();
         return text.contains(key) && c != null ? Optional.of(c.getValue()) : Optional.empty();
      }, Style.EMPTY);
      if (styled.isPresent() && rarityOf(styled.get()) >= 0) {
         return styled.get() & 0xFFFFFF;
      }
      String raw = msg.getString();
      int at = raw.indexOf(key);
      for (int i = at - 1; i > 0; i--) {
         if (raw.charAt(i - 1) == '§') {
            int r = RARITY_CODES.indexOf(Character.toLowerCase(raw.charAt(i)));
            if (r >= 0) {
               return RARITY_RGB[r] & 0xFFFFFF;
            }
            if (Character.toLowerCase(raw.charAt(i)) != 'l') {
               break; // anderer Code (z. B. Grau für „[Lvl]“): weiter links nicht suchen
            }
         }
      }
      return -1;
   }

   /** Golden, Jade und Rose Dragon gehen bis 200, alle anderen bis 100. */
   static int maxLevel(String pet) {
      return pet.endsWith("Golden Dragon") || pet.endsWith("Jade Dragon") || pet.endsWith("Rose Dragon") ? 200 : 100;
   }

   static void onChat(String s, Component msg) {
      Matcher m = AUTOPET.matcher(s);
      if (!m.matches()) {
         m = SUMMON.matcher(s);
      }
      if (m.matches()) {
         Object[] p = parse(m.group(1));
         String name = (String)p[0];
         int lv = (Integer)p[1];
         QolConfig.Data d = QolConfig.D;
         boolean same = name.equals(d.petName);
         int col = colorIn(msg, name);
         set(name, lv > 0 ? lv : same ? d.petLevel : -1, same ? d.petProgress / 1000.0F : -1.0F, col != -1 ? col : same ? d.petColor : -1);
         return;
      }
      m = DESPAWN.matcher(s);
      if (m.matches()) {
         QolConfig.D.petName = "";
         QolConfig.save();
         return;
      }
      m = LEVELUP.matcher(s);
      if (m.matches() && ((String)parse(m.group(1))[0]).equals(QolConfig.D.petName)) {
         set(QolConfig.D.petName, Integer.parseInt(m.group(2)), 0.0F, QolConfig.D.petColor);
      }
   }

   private static void set(String name, int level, float progress, int color) {
      QolConfig.Data d = QolConfig.D;
      int prog = progress < 0.0F ? -1 : Math.round(progress * 1000.0F);
      color = color == -1 ? -1 : color & 0xFFFFFF;
      boolean changed = !name.equals(d.petName) || level != d.petLevel || prog != d.petProgress || color != d.petColor;
      d.petName = name;
      d.petLevel = level;
      d.petProgress = prog;
      d.petColor = color;
      if (changed) {
         QolConfig.save();
      }
   }

   /** Pets-Menü: aktives Pet mit Fortschritt übernehmen, Köpfe merken. */
   static void tick(Minecraft mc) {
      if (!QolConfig.D.petDisplay || !(mc.gui.screen() instanceof AbstractContainerScreen<?> s) || !Gui.plainTitle(s).startsWith("Pets")) {
         return;
      }
      for (Slot sl : s.getMenu().slots) {
         if (sl.container instanceof Inventory) {
            continue;
         }
         ItemStack st = sl.getItem();
         if (st.isEmpty()) {
            continue;
         }
         Matcher m = LVL.matcher(Gui.name(st).replaceAll("[✦⭐]", "").trim());
         if (!m.matches()) {
            continue;
         }
         String name = m.group(2).trim();
         List<String> lore = Gui.lore(st);
         boolean active = false;
         float prog = -1.0F;
         for (String l : lore) {
            if (l.contains("Click to despawn")) {
               active = true;
            }
            Matcher pm = PROGRESS.matcher(l);
            if (pm.find()) {
               try {
                  prog = Float.parseFloat(pm.group(1)) / 100.0F;
               } catch (NumberFormatException ignored) {
               }
            }
            if (l.contains("MAX LEVEL")) {
               prog = 1.0F;
            }
         }
         // Dasselbe Pet mehrfach (andere Seltenheit oder Skin): der Kopf des aktiven zählt
         if (active || !ICONS.containsKey(name)) {
            ICONS.put(name, st.copy());
         }
         if (active || QolConfig.D.petSkins == null || !QolConfig.D.petSkins.containsKey(name)) {
            rememberSkin(name, skinOf(st));
         }
         if (active) {
            SlotFx.Info in = SlotFx.info(st, Gui.plainTitle(s));
            set(name, Integer.parseInt(m.group(1)), prog, in.rarity != 0 ? in.rarity & 0xFFFFFF : QolConfig.D.petColor);
         }
      }
   }

   /** Kopf aus dem Pets-Menü, sonst aus den Item-Daten (NEU-ID „ENDER_DRAGON;4“). */
   static ItemStack icon(String name, int color) {
      ItemStack st = ICONS.get(name);
      if (st != null) {
         return st;
      }
      Long miss = ICON_MISS.get(name);
      if (miss != null && System.currentTimeMillis() - miss < 30_000L) {
         return null;
      }
      String saved = QolConfig.D.petSkins == null ? null : QolConfig.D.petSkins.get(name);
      if (saved != null) {
         ItemStack h = Gui.head(saved);
         if (!h.isEmpty()) {
            ICONS.put(name, h);
            return h;
         }
      }
      String base = name.toUpperCase(Locale.ROOT).replace(' ', '_').replace("'", "");
      int r = rarityOf(color);
      int[] order = r >= 0 ? new int[]{r, 4, 5, 3, 2, 1, 0} : new int[]{4, 5, 3, 2, 1, 0};
      for (int i : order) {
         ItemStack s = net.skynet.common.SbItems.forId(base + ";" + i);
         if (s != null && !s.isEmpty()) {
            ICONS.put(name, s);
            return s;
         }
      }
      ICON_MISS.put(name, System.currentTimeMillis());
      fetchSkin(name, base, order);
      return null;
   }

   private static final java.util.Set<String> FETCHING = java.util.concurrent.ConcurrentHashMap.newKeySet();
   static final java.util.regex.Pattern SKIN = java.util.regex.Pattern.compile("Value:\\\\?\"([A-Za-z0-9+/=]{40,})\\\\?\"");

   /** Kopf-Textur aus dem öffentlichen NEU-Item-Repo laden (einmal pro Pet, Ergebnis wird gespeichert). */
   private static void fetchSkin(String name, String base, int[] order) {
      if (!FETCHING.add(name)) {
         return;
      }
      java.util.concurrent.CompletableFuture.runAsync(() -> {
         try {
            java.net.http.HttpClient hc = java.net.http.HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(8)).build();
            for (int i : order) {
               String url = "https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/items/" + base + "%3B" + i + ".json";
               java.net.http.HttpResponse<String> res = hc.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).timeout(java.time.Duration.ofSeconds(8)).GET().build(), java.net.http.HttpResponse.BodyHandlers.ofString());
               if (res.statusCode() == 200) {
                  String skin = skinFromJson(res.body());
                  if (skin != null) {
                     Minecraft.getInstance().execute(() -> {
                        rememberSkin(name, skin);
                        ICON_MISS.remove(name);
                     });
                     return;
                  }
               }
            }
         } catch (Exception ignored) {
         }
      });
   }

   static String skinFromJson(String json) {
      Matcher m = SKIN.matcher(json);
      return m.find() ? m.group(1) : null;
   }

   public static String skinOf(ItemStack st) {
      try {
         net.minecraft.world.item.component.ResolvableProfile p = st.get(net.minecraft.core.component.DataComponents.PROFILE);
         if (p != null) {
            for (com.mojang.authlib.properties.Property pr : p.partialProfile().properties().get("textures")) {
               return pr.value();
            }
         }
      } catch (Throwable ignored) {
      }
      return null;
   }

   static void rememberSkin(String name, String skin) {
      if (skin == null || skin.isEmpty()) {
         return;
      }
      if (QolConfig.D.petSkins == null) {
         QolConfig.D.petSkins = new java.util.HashMap<>();
      }
      if (!skin.equals(QolConfig.D.petSkins.put(name, skin))) {
         QolConfig.save();
      }
   }

   static void hud(GuiGraphicsExtractor g) {
      Minecraft mc = Minecraft.getInstance();
      QolConfig.Data d = QolConfig.D;
      if (!d.petDisplay || mc.player == null || d.petName == null || d.petName.isEmpty() || !Gui.inSkyBlock()) {
         return;
      }
      if (d.petName.startsWith("[Lvl")) {
         Object[] p = parse(d.petName); // alter Eintrag aus 5.0.140
         set((String)p[0], (Integer)p[1], d.petProgress / 1000.0F, d.petColor);
      }
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      int[] r = rect(mc.font, d.petName, sw, sh);
      if (r[0] < 2 && !Overlays.moved("pet")) {
         return;
      }
      if (Overlays.begin(g, "pet", 1.0F, r[0], r[1], r[2], r[3], sw, sh)) {
         draw(g, mc.font, d, r);
         Overlays.end(g);
      }
   }

   private static int[] rect(Font f, String name, int sw, int sh) {
      int w = 21 + f.width(name) + 5;
      return new int[]{sw / 2 - 91 - 6 - w, sh - 18 - 2, w, 18};
   }

   /** Vorschau für den Overlay-Editor: aktuelles Pet, sonst ein Beispiel. */
   public static Overlays.Part preview(GuiGraphicsExtractor g, Font f, int sw, int sh) {
      QolConfig.Data d = QolConfig.D;
      if (d.petName == null || d.petName.isEmpty() || d.petName.startsWith("[Lvl")) {
         d = new QolConfig.Data();
         d.petName = "Golden Dragon";
         d.petLevel = 200;
         d.petColor = 0xFFAA00;
      }
      QolConfig.Data p = d;
      int[] r = rect(f, p.petName, sw, sh);
      return new Overlays.Part(r, () -> draw(g, f, p, r));
   }

   private static void draw(GuiGraphicsExtractor g, Font f, QolConfig.Data d, int[] r) {
      int col = d.petColor >= 0 ? 0xFF000000 | d.petColor : Gui.LILAC;
      int x = r[0];
      int y = r[1];
      int w = r[2];
      int h = r[3];
      Gui.panel(g, x, y, w, h, col, 0.2F);
      ItemStack icon = icon(d.petName, col);
      if (icon != null) {
         g.item(icon, x + 1, y + 1);
      } else {
         Theme.big(g, f, "✦", x + 5, y + 5, 1.0F, col);
      }
      if (d.petLevel > 0) {
         String lv = String.valueOf(d.petLevel);
         float sc = 0.6F;
         int lw = (int)Math.ceil(f.width(lv) * sc);
         boolean max = d.petLevel >= maxLevel(d.petName);
         Theme.big(g, f, lv, x + 18 - lw, y + 12, sc, max ? Gui.GOLD : 0xFFFFFFFF);
      }
      g.text(f, d.petName, x + 20, y + 5, col, true);
      if (d.petProgress >= 0) {
         float p = Math.min(1.0F, d.petProgress / 1000.0F);
         int bx = x + 20;
         int bw = w - 25;
         g.fill(bx, y + 14, bx + bw, y + 15, 0x50000000);
         g.fill(bx, y + 14, bx + Math.round(bw * p), y + 15, p >= 1.0F ? Gui.GOLD : col);
      }
   }
}
