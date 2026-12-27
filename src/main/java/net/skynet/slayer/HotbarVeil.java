package net.skynet.slayer;

import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.skynet.Safe;
import net.skynet.fishing.FishGamble;

/**
 * Spoiler-Schutz in der Hotbar: Beim Mini-Spin (Cocoon) und bei Fishing-Szenen bleibt sie sichtbar, weil man weiterspielt.
 * Der Platz mit dem neuen Drop zeigt so lange, was vorher darin lag. Nur die Anzeige: In welchen Platz ein Drop kommt, bestimmt Hypixel.
 */
public final class HotbarVeil {
   private static final int SLOTS = 9;
   /** Die Chat-Meldung kann nach dem Item kommen: so lange merken, was vorher im Platz lag (ms). */
   private static final long WAIT = 2500L;
   /** Sieht das Item nach einem seltenen Drop aus, bis dahin schon ohne Meldung verdecken (ms). */
   private static final long GUESS = 1500L;
   /** Notbremse, falls ein Spin nie zu Ende geht (ms). */
   private static final long MAX = 120_000L;
   private static final ItemStack[] REAL = new ItemStack[SLOTS];
   private static final int[] COUNT = new int[SLOTS];
   /** Inhalt vor dem neuen Item, null = in diesem Platz ist nichts zu verdecken. */
   private static final ItemStack[] BEFORE = new ItemStack[SLOTS];
   private static final String[] NAME = new String[SLOTS];
   private static final long[] AT = new long[SLOTS];
   private static final boolean[] RARE = new boolean[SLOTS];
   private static Inventory owner;
   private static long ownerAt;
   private static long frameAt;
   /** Hotbar war eben nicht zu sehen (Vollbild-Spin, F1): neue Items sind dann nicht gerade erst gekommen. */
   private static boolean stale;

   private HotbarVeil() {
   }

   /** Was die Hotbar in diesem Platz zeigen soll. Läuft je Bild neunmal, deshalb zuerst der schnelle Weg. */
   public static ItemStack show(Inventory inv, int slot, ItemStack st) {
      if (slot < 0 || slot >= SLOTS) {
         return st;
      }
      if (slot == 0) {
         long now = System.currentTimeMillis();
         stale = now - frameAt > 300L;
         frameAt = now;
      }
      return BEFORE[slot] == null && REAL[slot] == st && COUNT[slot] == st.getCount() ? st : Safe.get("hotbar veil", () -> look(inv, slot, st), st);
   }

   /** Ist das Item in der Hand gerade verdeckt? Dann auch seinen Namen über der Hotbar weglassen. */
   static boolean handHidden() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return false;
      }
      Inventory inv = mc.player.getInventory();
      int slot = inv.getSelectedSlot();
      return slot >= 0 && slot < SLOTS && inv == owner && hidden(slot, System.currentTimeMillis());
   }

   private static ItemStack look(Inventory inv, int slot, ItemStack st) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || inv != mc.player.getInventory()) {
         return st;
      }
      long now = System.currentTimeMillis();
      if (inv != owner) { // andere Lobby: Das Inventar kommt neu, nichts davon ist ein Drop
         owner = inv;
         ownerAt = now;
         Arrays.fill(REAL, null);
         Arrays.fill(BEFORE, null);
      }
      if (REAL[slot] != st || COUNT[slot] != st.getCount()) {
         changed(slot, st, now);
      }
      if (hidden(slot, now)) {
         return BEFORE[slot];
      }
      if (now - AT[slot] > WAIT) {
         BEFORE[slot] = null;
      }
      return st;
   }

   private static boolean hidden(int slot, long now) {
      long age = now - AT[slot];
      return BEFORE[slot] != null && age < MAX && (RARE[slot] && age < GUESS || Drops.ownSpin(NAME[slot]) || FishGamble.hides(NAME[slot]));
   }

   /** Neuer Inhalt: Merken lohnt nur, wenn etwas dazukam (Platz war leer oder der Stapel wächst). */
   private static void changed(int slot, ItemStack st, long now) {
      ItemStack was = REAL[slot];
      int n = COUNT[slot];
      REAL[slot] = st;
      COUNT[slot] = st.getCount();
      String name = name(st);
      if (BEFORE[slot] != null && !name.isEmpty() && name.equals(NAME[slot])) {
         return; // derselbe Drop, nur neu geschickt, oder noch einer dazu
      }
      BEFORE[slot] = null;
      if (was == null || name.isEmpty()) {
         return;
      }
      boolean empty = n <= 0 || was.isEmpty();
      if (empty || st.getCount() > n && name.equals(name(was))) {
         BEFORE[slot] = empty ? ItemStack.EMPTY : was.copyWithCount(n);
         NAME[slot] = name;
         AT[slot] = now;
         RARE[slot] = !stale && now - ownerAt > 3000L && Drops.maybeDrop(name);
      }
   }

   private static String name(ItemStack st) {
      return st.isEmpty() ? "" : Theme.clean(st.getHoverName().getString()).toLowerCase(Locale.ROOT);
   }
}
