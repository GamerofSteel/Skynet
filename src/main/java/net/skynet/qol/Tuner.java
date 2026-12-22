package net.skynet.qol;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.skynet.gui.Theme;

/** Galatea, "Tune Frequency": wie oft Farbe, Tempo und Tonhöhe noch geklickt werden müssen. */
public final class Tuner {
   private static final Item[] DYES = {Items.DYE.magenta(), Items.DYE.lightBlue(), Items.DYE.yellow(), Items.DYE.lime(), Items.DYE.pink(), Items.DYE.cyan(), Items.DYE.purple(),
      Items.LAPIS_LAZULI, Items.COCOA_BEANS, Items.DYE.green(), Items.DYE.red(), Items.BONE_MEAL, Items.DYE.orange()};
   private static final Item[] PANES = {Items.STAINED_GLASS_PANE.magenta(), Items.STAINED_GLASS_PANE.lightBlue(), Items.STAINED_GLASS_PANE.yellow(), Items.STAINED_GLASS_PANE.lime(),
      Items.STAINED_GLASS_PANE.pink(), Items.STAINED_GLASS_PANE.cyan(), Items.STAINED_GLASS_PANE.purple(), Items.STAINED_GLASS_PANE.blue(), Items.STAINED_GLASS_PANE.brown(),
      Items.STAINED_GLASS_PANE.green(), Items.STAINED_GLASS_PANE.red(), Items.STAINED_GLASS_PANE.white(), Items.STAINED_GLASS_PANE.orange()};
   private static final float[] PITCH = {0.0952381F, 0.7936508F, 1.4920635F};
   private static final int NONE = 99;

   private static Object screen;
   private static int color = NONE;
   private static int speed = NONE;
   private static int pitch = NONE;
   private static int lastSlot;
   private static int still;
   private static int moves;
   static int wantSpeed;
   static int wantPitch;
   private static int samePitch;
   private static int havePitch;

   private Tuner() {
   }

   private static void reset() {
      color = speed = pitch = NONE;
      lastSlot = -1;
      still = 0;
      moves = 0;
      wantSpeed = 0;
      wantPitch = -1;
      samePitch = 0;
      havePitch = -1;
   }

   static void tick(Minecraft mc) {
      if (!QolConfig.D.tunerSolver || !(mc.gui.screen() instanceof AbstractContainerScreen<?> s) || !Gui.title(s).equals("Tune Frequency") || s.getMenu().slots.size() < 54) {
         screen = null;
         return;
      }
      if (s != screen) {
         reset();
         screen = s;
      }
      List<Slot> l = s.getMenu().slots;
      int target = -1;
      int at = -1;
      for (int i = 10; i <= 16 && at < 0; i++) {
         target = index(PANES, l.get(i).getItem());
         at = target < 0 ? -1 : i;
      }
      int dye = index(DYES, l.get(46).getItem());
      color = target < 0 || dye < 0 ? color : clicks(dye, target, DYES.length);
      if (at >= 0) {
         if (lastSlot >= 0 && at != lastSlot) {
            if (++moves > 1) { // die erste Pause ist angeschnitten
               int v = speedOf(still);
               wantSpeed = v > 0 ? v : wantSpeed;
            }
            still = 0;
         }
         still++;
         lastSlot = at;
      }
      int have = number(l.get(48).getItem());
      speed = have > 0 && wantSpeed > 0 ? clicks(have, wantSpeed, 5) : NONE;
      havePitch = pitchName(l.get(50).getItem());
      pitch = havePitch >= 0 && wantPitch >= 0 ? clicks(havePitch, wantPitch, 3) : NONE;
   }

   private static int index(Item[] all, ItemStack st) {
      for (int i = 0; i < all.length; i++) {
         if (st.is(all[i])) {
            return i;
         }
      }
      return -1;
   }

   /** Kürzester Weg im Kreis: plus = Linksklicks, minus = Rechtsklicks. */
   static int clicks(int from, int to, int n) {
      int f = Math.floorMod(to - from, n);
      return f <= n - f ? f : f - n;
   }

   /** Ticks je Schritt des oberen Felds → Tempo 1 bis 5 */
   static int speedOf(int t) {
      return t >= 50 && t <= 64 ? 1 : t >= 40 && t < 50 ? 2 : t >= 30 && t < 40 ? 3 : t >= 20 && t < 30 ? 4 : t >= 10 && t < 20 ? 5 : 0;
   }

   private static int number(ItemStack st) {
      for (String l : Gui.lore(st)) {
         String[] p = l.split(":");
         if (p.length == 2 && p[1].trim().matches("[1-5]")) {
            return Integer.parseInt(p[1].trim());
         }
      }
      return 0;
   }

   private static int pitchName(ItemStack st) {
      for (String l : Gui.lore(st)) {
         if (l.contains(":")) {
            String v = l.substring(l.indexOf(':') + 1).trim();
            int i = List.of("Low", "Normal", "High").indexOf(v);
            if (i >= 0) {
               return i;
            }
         }
      }
      return -1;
   }

   /** Eigener und gesuchter Ton klingen abwechselnd; fünfmal derselbe = passt schon. */
   public static void onSound(ClientboundSoundPacket p) {
      if (screen != null && p.getSound().value().location().equals(SoundEvents.NOTE_BLOCK_BASS.value().location())) {
         heard(p.getPitch(), havePitch);
      }
   }

   static void heard(float f, int have) {
      int k = -1;
      for (int i = 0; i < 3; i++) {
         k = Math.abs(f - PITCH[i]) < 0.02F ? i : k;
      }
      if (k < 0 || have < 0 || wantPitch >= 0) {
         return;
      }
      if (k != have) {
         wantPitch = k;
      } else if (++samePitch >= 5) {
         wantPitch = have;
      }
   }

   static void slot(AbstractContainerScreen<?> s, GuiGraphicsExtractor g, Slot sl) {
      if (s != screen || screen == null) {
         return;
      }
      int n = sl.index == 46 ? color : sl.index == 48 ? speed : sl.index == 50 ? pitch : NONE;
      if (n != NONE) {
         String t = n == 0 ? "OK" : (n > 0 ? "L" : "R") + Math.abs(n);
         g.fill(sl.x, sl.y, sl.x + 16, sl.y + 16, n == 0 ? 0xA020A040 : 0xA0402080);
         var f = Minecraft.getInstance().font;
         Theme.big(g, f, t, Math.round(sl.x + 8 - f.width(t) / 2.0F), sl.y + 4, 1.0F, 0xFFFFFFFF);
      }
   }

   public static String debug() {
      return "color " + color + ", speed " + speed + ", pitch " + pitch;
   }
}
