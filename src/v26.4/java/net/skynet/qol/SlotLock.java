package net.skynet.qol;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.skynet.common.Fx;

/**
 * Slot-Lock: L über einem Inventar-Slot sperrt ihn. Gesperrte Items lassen sich nicht anklicken, verschieben,
 * per Zahlentaste tauschen oder droppen (auch Q in der Welt). Nur Client-Sperre, nichts wird gesendet.
 */
public final class SlotLock {
   static KeyMapping key;
   private static long warnedAt = 0L;

   private SlotLock() {
   }

   /** Inventar-Index 0..35 (0–8 Hotbar) oder -1, wenn der Slot nicht zum Spieler-Inventar gehört. */
   static int invIndex(Slot sl) {
      if (sl == null || !(sl.container instanceof Inventory)) {
         return -1;
      }
      int i = sl.getContainerSlot();
      return i >= 0 && i < 36 ? i : -1;
   }

   static boolean locked(int inv) {
      if (QolConfig.D.lockedSlots == null) {
         QolConfig.D.lockedSlots = new java.util.ArrayList<>();
      }
      return QolConfig.D.slotLock && inv >= 0 && QolConfig.D.lockedSlots.contains(inv);
   }

   static boolean locked(Slot sl) {
      return locked(invIndex(sl));
   }

   static void toggle(int inv) {
      if (inv < 0) {
         return;
      }
      locked(inv); // Liste sicher anlegen
      if (!QolConfig.D.lockedSlots.remove((Integer)inv)) {
         QolConfig.D.lockedSlots.add(inv);
         sound(1.6F);
      } else {
         sound(0.8F);
      }
      QolConfig.save();
   }

   private static void sound(float pitch) {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.player != null) {
         SoundEvents.CHAIN.placeSound().ifPresent(h -> mc.player.playSound(h.value(), 0.6F, pitch));
      }
   }

   static void warn() {
      long now = System.currentTimeMillis();
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null) {
         mc.player.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 0.5F, 0.6F);
      }
      if (now - warnedAt > 3000L) {
         warnedAt = now;
         Fx.msg("§d[SkyNet]", "§7This slot is §dlocked§7. Press §fL §7on it to unlock.");
      }
   }

   /** Maus im Menü: false = Klick sperren. */
   static boolean allowClick(AbstractContainerScreen<?> s) {
      if (!QolConfig.D.slotLock || !Gui.inSkyBlock()) {
         return true;
      }
      if (locked(WikiLookup.hovered(s))) {
         warn();
         return false;
      }
      return true;
   }

   /** Tasten im Menü: false = sperren. L schaltet den Slot um. */
   static boolean allowKey(AbstractContainerScreen<?> s, KeyEvent e) {
      if (!QolConfig.D.slotLock || !Gui.inSkyBlock()) {
         return true;
      }
      Slot h = WikiLookup.hovered(s);
      if (key != null && key.matches(e)) {
         int inv = invIndex(h);
         if (inv >= 0) {
            toggle(inv);
            return false;
         }
         return true;
      }
      Minecraft mc = Minecraft.getInstance();
      boolean hov = locked(h);
      if (hov && (mc.options.keyDrop.matches(e) || mc.options.keySwapOffhand.matches(e))) {
         warn();
         return false;
      }
      for (int i = 0; i < 9; i++) {
         if (mc.options.keyHotbarSlots[i].matches(e) && h != null && (hov || locked(i))) {
            warn();
            return false;
         }
      }
      return true;
   }

   /** Mixin LocalPlayer.drop: true = Drop verhindern. */
   public static boolean blockDrop() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.gui.screen() != null || !QolConfig.D.slotLock || !Gui.inSkyBlock()) {
         return false;
      }
      if (locked(mc.player.getInventory().getSelectedSlot())) {
         warn();
         return true;
      }
      return false;
   }

   /** Schloss (7×8) oben rechts im Slot; x/y = Slot-Ecke. */
   static void icon(GuiGraphicsExtractor g, int x, int y) {
      int c = Gui.GOLD;
      int d = 0xFF7A4E00;
      int lx = x + 9;
      int ly = y;
      // Bügel
      g.fill(lx + 1, ly, lx + 6, ly + 1, c);
      g.fill(lx + 1, ly, lx + 2, ly + 3, c);
      g.fill(lx + 5, ly, lx + 6, ly + 3, c);
      // Körper
      g.fill(lx, ly + 3, lx + 7, ly + 8, c);
      g.fill(lx + 3, ly + 4, lx + 4, ly + 6, d);
      // Rahmen um den Slot (Kristall-Gold, leicht)
      g.fill(x, y, x + 16, y + 1, 0x80FFC938);
      g.fill(x, y + 15, x + 16, y + 16, 0x80FFC938);
      g.fill(x, y, x + 1, y + 16, 0x80FFC938);
      g.fill(x + 15, y, x + 16, y + 16, 0x80FFC938);
   }
}
