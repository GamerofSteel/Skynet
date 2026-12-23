package net.skynet.qol;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.common.JsonFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Storage-Vorschau: merkt sich den Inhalt jeder Ender-Chest-Seite und jedes Backpacks beim Öffnen und zeigt ihn im
 * Storage-Menü als Kristall-Raster, sobald die Maus über der Seite/dem Backpack liegt. Gespeichert pro Spieler.
 */
public final class StoragePreview {
   private static final Logger LOG = LoggerFactory.getLogger("SkyNet");
   static final Pattern ECHEST = Pattern.compile("^Ender Chest.*\\((\\d+)/\\d+\\)$");
   static final Pattern BACKPACK = Pattern.compile("^.*Backpack.*\\(Slot #(\\d+)\\)$");
   static final int COUNT = 27;
   private static final ItemStack[][] STORES = new ItemStack[COUNT][];
   private static String loadedFor = null;
   /** Geänderte Seiten, die noch nicht gespeichert sind (die Arrays werden nie verändert, nur ersetzt). */
   private static final Map<Integer, Page> CHANGED = new HashMap<>();
   private static long dirtyAt = 0L;
   /**
    * Nur im Speicher-Thread: Inhalt der Datei. Jede Seite wird genau einmal verschlüsselt, mit den Registries des Servers,
    * auf dem sie geöffnet war – nach einem Serverwechsel ließen sich ihre Items sonst nicht mehr speichern.
    */
   private static CompoundTag root = new CompoundTag();

   private record Page(RegistryOps<Tag> ops, ItemStack[] items) {
   }

   private StoragePreview() {
   }

   /** 0..8 = Ender-Chest-Seite 1..9, 9..26 = Backpack-Slot 1..18, sonst -1. */
   static int index(String title) {
      Matcher m = ECHEST.matcher(title);
      if (m.matches()) {
         int p = parse(m.group(1));
         return p >= 1 && p <= 9 ? p - 1 : -1;
      }
      m = BACKPACK.matcher(title);
      if (m.matches()) {
         int s = parse(m.group(1));
         return s >= 1 && s <= 18 ? s + 8 : -1;
      }
      return -1;
   }

   /** Slot im Storage-Menü → Index (Reihe 2 = Ender Chest, Reihen 4–5 = Backpacks). */
   static int indexOfStorageSlot(int slot) {
      if (slot >= 9 && slot < 18) {
         return slot - 9;
      }
      if (slot >= 27 && slot < 45) {
         return slot - 27 + 9;
      }
      return -1;
   }

   static String label(int idx) {
      return idx < 9 ? "Ender Chest Page " + (idx + 1) : "Backpack Slot " + (idx - 8);
   }

   private static int parse(String s) {
      try {
         return Integer.parseInt(s);
      } catch (NumberFormatException e) {
         return -1;
      }
   }

   static void tick(Minecraft mc) {
      if (!QolConfig.D.storagePreview || mc.player == null || mc.level == null) {
         return;
      }
      ensureLoaded(mc);
      if (mc.gui.screen() instanceof AbstractContainerScreen<?> s && s.getMenu() instanceof ChestMenu menu && Gui.inSkyBlock()) {
         int idx = index(Gui.title(s));
         if (idx >= 0) {
            int size = menu.getRowCount() * 9;
            // Kopfzeile noch leer = Inhalt noch unterwegs; sonst würde die gemerkte Seite mit Leere überschrieben
            if (size > 9 && !menu.getSlot(0).getItem().isEmpty()) {
               ItemStack[] old = STORES[idx];
               boolean same = old != null && old.length == size - 9;
               for (int i = 9; i < size && same; i++) {
                  ItemStack now = menu.getSlot(i).getItem();
                  if (!ItemStack.matches(now, old[i - 9])) {
                     same = false;
                  }
               }
               if (!same) {
                  ItemStack[] a = new ItemStack[size - 9];
                  for (int i = 9; i < size; i++) {
                     a[i - 9] = menu.getSlot(i).getItem().copy();
                  }
                  STORES[idx] = a;
                  CHANGED.put(idx, new Page(RegistryOps.create(NbtOps.INSTANCE, mc.level.registryAccess()), a));
                  dirtyAt = System.currentTimeMillis();
               }
            }
         }
      }
      if (!CHANGED.isEmpty() && System.currentTimeMillis() - dirtyAt > 2000L) {
         save();
      }
   }

   private static Path file(String who) {
      return FabricLoader.getInstance().getConfigDir().resolve("skynet-storage").resolve(who + ".nbt");
   }

   private static void ensureLoaded(Minecraft mc) {
      String who = mc.player.getUUID().toString();
      if (who.equals(loadedFor)) {
         return;
      }
      save(); // erst die Seiten der alten Person
      loadedFor = who;
      Arrays.fill(STORES, null);
      Path f = file(who);
      RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, mc.level.registryAccess());
      JsonFile.io(() -> {
         ItemStack[][] got = read(f, ops);
         mc.execute(() -> {
            for (int i = 0; i < COUNT && who.equals(loadedFor); i++) {
               if (STORES[i] == null) {
                  STORES[i] = got[i];
               }
            }
         });
      });
   }

   private static ItemStack[][] read(Path f, RegistryOps<Tag> ops) {
      ItemStack[][] got = new ItemStack[COUNT][];
      root = new CompoundTag();
      if (!Files.exists(f)) {
         return got;
      }
      try {
         root = NbtIo.readCompressed(f, NbtAccounter.unlimitedHeap());
         for (int i = 0; i < COUNT; i++) {
            if (!root.contains("s" + i)) {
               continue;
            }
            ListTag l = root.getListOrEmpty("s" + i);
            ItemStack[] a = new ItemStack[l.size()];
            for (int k = 0; k < l.size(); k++) {
               a[k] = ItemStack.OPTIONAL_CODEC.parse(ops, l.get(k)).result().orElse(ItemStack.EMPTY);
            }
            got[i] = a;
         }
      } catch (Exception e) {
         JsonFile.broken(f, e);
      }
      return got;
   }

   /** Beim Beenden: offene Seiten sofort. */
   static void save() {
      if (CHANGED.isEmpty()) {
         return;
      }
      Map<Integer, Page> pages = new HashMap<>(CHANGED);
      CHANGED.clear();
      Path f = file(loadedFor);
      JsonFile.io(() -> {
         try {
            pages.forEach((i, p) -> {
               ListTag l = new ListTag();
               for (ItemStack st : p.items()) {
                  l.add(ItemStack.OPTIONAL_CODEC.encodeStart(p.ops(), st).result().orElseGet(CompoundTag::new));
               }
               root.put("s" + i, l);
            });
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
            NbtIo.writeCompressed(root, tmp);
            Files.move(tmp, f, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
         } catch (Exception e) {
            LOG.warn("SkyNet: could not save storage preview: {}", e.toString());
         }
      });
   }
   /** Mixin (extractTooltip): true = Vorschau gezeichnet, normaler Tooltip entfällt. */
   /** Zeigt die Vorschau für diesen Slot etwas an? (26.4: Tooltip-Unterdrückung getrennt vom Zeichnen) */
   public static boolean shows(AbstractContainerScreen<?> s, Slot hovered) {
      if (!QolConfig.D.storagePreview || hovered == null || !(s.getMenu() instanceof ChestMenu)) {
         return false;
      }
      if (!"Storage".equals(Gui.title(s)) || !Gui.inSkyBlock()) {
         return false;
      }
      int idx = indexOfStorageSlot(hovered.index);
      return idx >= 0 && STORES[idx] != null && STORES[idx].length != 0 && !hovered.getItem().isEmpty();
   }

   public static boolean draw(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Slot hovered, int mx, int my) {
      if (!shows(s, hovered)) {
         return false;
      }
      int idx = indexOfStorageSlot(hovered.index);
      ItemStack[] a = STORES[idx];
      Font f = Minecraft.getInstance().font;
      int rows = (a.length + 8) / 9;
      int w = 9 * 18 + 10;
      int h = rows * 18 + 22;
      int x = mx + 12;
      int y = my - 14;
      if (x + w > g.guiWidth() - 4) {
         x = mx - w - 12;
      }
      x = Math.max(4, x);
      y = Math.max(4, Math.min(y, g.guiHeight() - h - 4));
      g.nextStratum();
      float glow = 0.5F + 0.5F * (float)Math.sin(System.currentTimeMillis() / 400.0);
      Gui.panel(g, x, y, w, h, idx < 9 ? Gui.VIOLET : Gui.AQUA, glow);
      g.text(f, "§d✦ §f" + label(idx), x + 6, y + 6, 0xFFFFFFFF, true);
      long value = 0L;
      for (int k = 0; k < a.length; k++) {
         ItemStack st = a[k];
         int ix = x + 5 + (k % 9) * 18;
         int iy = y + 18 + (k / 9) * 18;
         g.fill(ix, iy, ix + 18, iy + 18, 0x33000000);
         if (st == null || st.isEmpty()) {
            continue;
         }
         SlotFx.Info in = SlotFx.info(st, "Storage");
         if (in.rarity != 0 && QolConfig.D.rarityBackgrounds) {
            SlotFx.crystal(g, ix + 1, iy + 1, in.rarity, QolConfig.D.rarityOpacity);
         }
         g.item(st, ix + 1, iy + 1);
         g.itemDecorations(f, st, ix + 1, iy + 1);
      }
      return true;
   }
}
