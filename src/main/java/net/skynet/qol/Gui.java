package net.skynet.qol;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.skynet.gui.Theme;

/** Kleine gemeinsame Helfer für die Inventar-Funktionen: Menü-Maße, SkyBlock-Erkennung, Lore, Köpfe, Kristall-Optik. */
public final class Gui {
   public static final int VIOLET = 0xFF7A4CFF;
   public static final int LILAC = 0xFFB57CFF;
   public static final int GOLD = 0xFFFFC938;
   public static final int AQUA = 0xFF5CD0FF;
   public static final int INK = 0xFF0E0A2A;
   public static final int INK2 = 0xFF1A1240;

   private static Field fLeft;
   private static Field fTop;
   private static Field fW;
   private static Field fH;
   private static boolean sbOn = false;
   private static long sbAt = 0L;

   private Gui() {
   }

   private static Field field(String n) {
      try {
         Field f = AbstractContainerScreen.class.getDeclaredField(n);
         f.setAccessible(true);
         return f;
      } catch (Throwable t) {
         return null;
      }
   }

   private static int get(Field f, AbstractContainerScreen<?> s, int fallback) {
      try {
         return f == null ? fallback : f.getInt(s);
      } catch (Throwable t) {
         return fallback;
      }
   }

   public static int left(AbstractContainerScreen<?> s) {
      if (fLeft == null) {
         fLeft = field("leftPos");
      }
      return get(fLeft, s, (s.width - width(s)) / 2);
   }

   public static int top(AbstractContainerScreen<?> s) {
      if (fTop == null) {
         fTop = field("topPos");
      }
      return get(fTop, s, (s.height - height(s)) / 2);
   }

   public static int width(AbstractContainerScreen<?> s) {
      if (fW == null) {
         fW = field("imageWidth");
      }
      return get(fW, s, 176);
   }

   public static int height(AbstractContainerScreen<?> s) {
      if (fH == null) {
         fH = field("imageHeight");
      }
      return get(fH, s, 166);
   }

   /** Auf Hypixel SkyBlock? (Sidebar-Titel „SKYBLOCK“, 1 s Cache) */
   public static boolean inSkyBlock() {
      long now = System.currentTimeMillis();
      if (now - sbAt < 1000L) {
         return sbOn;
      }
      sbAt = now;
      boolean on = false;
      try {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            Objective o = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
            if (o != null) {
               String t = strip(o.getDisplayName().getString()).toUpperCase(Locale.ROOT);
               on = t.contains("SKYBLOCK") || t.contains("SKIBLOCK");
            }
         }
      } catch (Throwable t) {
         on = false;
      }
      sbOn = on;
      return on;
   }

   /** Eigenes Menü einer anderen Mod (z. B. Modern Warp Menu): dort gehören unsere Leisten und Fenster nicht hin. */
   public static boolean foreign(Object screen) {
      if (!(screen instanceof AbstractContainerScreen<?>)) {
         return false;
      }
      String n = screen.getClass().getName();
      return !n.startsWith("net.minecraft.") && !n.startsWith("net.skynet.") && !n.startsWith("de.hysky.skyblocker.");
   }

   public static String strip(String s) {
      return net.skynet.common.Theme.strip(s).trim();
   }

   public static String title(AbstractContainerScreen<?> s) {
      return strip(s.getTitle().getString());
   }

   /** Menü-Titel ohne Seitenzahl, dazu Seite und Seitenzahl (1 von 1, wenn keine dasteht). */
   public record Paged(String name, int page, int pages) {
   }

   private static final Pattern PAGE_FRONT = Pattern.compile("^\\((\\d{1,4})/(\\d{1,4})\\)\\s*(.+)$");
   private static final Pattern PAGE_BACK = Pattern.compile("^(.+?)\\s*\\((?:Page )?(\\d{1,4})/(\\d{1,4})\\)$");

   /** Hypixel schreibt die Seite je nach Menü davor („(1/3) Accessory Bag“) oder dahinter („Ender Chest (1/9)“). */
   public static Paged paged(String title) {
      if (title.startsWith("(")) {
         Matcher m = PAGE_FRONT.matcher(title);
         if (m.matches()) {
            return new Paged(m.group(3).trim(), Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
         }
      } else if (title.endsWith(")")) {
         Matcher m = PAGE_BACK.matcher(title);
         if (m.matches()) {
            return new Paged(m.group(1).trim(), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
         }
      }
      return new Paged(title, 1, 1);
   }

   /** Titel ohne Seitenzahl, zum Vergleichen. */
   public static String plainTitle(AbstractContainerScreen<?> s) {
      return paged(title(s)).name();
   }

   public static String name(ItemStack st) {
      return st == null || st.isEmpty() ? "" : strip(st.getHoverName().getString());
   }

   /** Lore-Zeilen ohne Farbcodes. */
   public static List<String> lore(ItemStack st) {
      List<String> out = new ArrayList<>();
      if (st == null || st.isEmpty()) {
         return out;
      }
      ItemLore l = st.get(DataComponents.LORE);
      if (l != null) {
         for (Component c : l.lines()) {
            out.add(strip(c.getString()));
         }
      }
      return out;
   }

   /** SkyBlock-ID aus custom_data („id“), sonst "". */
   public static String sbId(ItemStack st) {
      if (st == null || st.isEmpty()) {
         return "";
      }
      CustomData cd = st.get(DataComponents.CUSTOM_DATA);
      return cd == null ? "" : cd.copyTag().getStringOr("id", "");
   }

   /** Spielerkopf mit Skin (Base64-Textur). */
   public static ItemStack head(String texture) {
      try {
         ItemStack st = new ItemStack(Items.PLAYER_HEAD);
         Multimap<String, Property> mm = LinkedHashMultimap.create();
         mm.put("textures", new Property("textures", texture));
         UUID uuid = UUID.nameUUIDFromBytes(texture.getBytes(StandardCharsets.UTF_8));
         st.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(uuid, "skynet", new PropertyMap(mm))));
         return st;
      } catch (Throwable t) {
         return ItemStack.EMPTY;
      }
   }

   public static ItemStack stack(Item it) {
      try {
         return new ItemStack(it);
      } catch (Throwable t) {
         return ItemStack.EMPTY;
      }
   }

   /** Römische Zahl → int (0 bei Fehler). */
   public static int roman(String r) {
      if (r == null || r.isEmpty()) {
         return 0;
      }
      int sum = 0;
      int prev = 0;
      for (int i = r.length() - 1; i >= 0; i--) {
         int v = switch (r.charAt(i)) {
            case 'I' -> 1;
            case 'V' -> 5;
            case 'X' -> 10;
            case 'L' -> 50;
            case 'C' -> 100;
            case 'D' -> 500;
            case 'M' -> 1000;
            default -> -1;
         };
         if (v < 0) {
            return 0;
         }
         sum += v < prev ? -v : v;
         prev = Math.max(prev, v);
      }
      return sum;
   }

   /** Kristall-Panel: dunkler Verlauf, violetter Rand, leuchtender Kantenschein. */
   public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int accent, float glow) {
      net.skynet.gui.Boxes.hold();
      try {
         if (glow > 0.0F) {
            Theme.rrect(g, x - 2, y - 2, w + 4, h + 4, 6, Theme.alpha(accent, (int)(70 * glow)));
         }
         Theme.rrect(g, x, y, w, h, 5, 0xF01A1240, 0xF00E0A2A);
         Theme.ring(g, x, y, w, h, 5, Theme.alpha(accent, 0xD0));
         // Lichtkante oben
         net.skynet.gui.Boxes.add(x + 4, y + 1, x + w - 4, y + 2, Theme.alpha(0xFFFFFFFF, 0x28));
      } finally {
         net.skynet.gui.Boxes.release(g);
      }
   }

   /** Kleiner Kristallsplitter (Raute) als Funkeln. */
   public static void sparkle(GuiGraphicsExtractor g, int cx, int cy, int r, int c) {
      net.skynet.gui.Boxes.add(cx - r, cy, cx + r + 1, cy + 1, c);
      net.skynet.gui.Boxes.add(cx, cy - r, cx + 1, cy + r + 1, c);
      if (r >= 2) {
         net.skynet.gui.Boxes.add(cx - 1, cy - 1, cx + 2, cy + 2, Theme.alpha(c, (c >>> 24) / 2));
      }
      net.skynet.gui.Boxes.flush(g);
   }
}
