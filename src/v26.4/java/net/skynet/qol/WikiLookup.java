package net.skynet.qol;

import java.lang.reflect.Field;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.skynet.Data;
import net.skynet.common.Fx;

/** Taste (Standard F4) über einem Item: offizielle Wiki-Seite im Browser öffnen. */
public final class WikiLookup {
   static KeyMapping key;
   private static java.lang.reflect.Method hovered;
   private static long lastAt = 0L;

   private WikiLookup() {
   }

   static Slot hovered(AbstractContainerScreen<?> s) {
      try {
         if (hovered == null) {
            hovered = AbstractContainerScreen.class.getDeclaredMethod("getHoveredSlot");
            hovered.setAccessible(true);
         }
         Object w = hovered.invoke(s);
         return w instanceof net.minecraft.client.gui.components.inventory.SlotWidget sw ? sw.slot() : null;
      } catch (Throwable t) {
         return null;
      }
   }

   /** Taste im Menü. false = verbraucht. */
   static boolean key(AbstractContainerScreen<?> s, KeyEvent e) {
      if (key == null || !QolConfig.D.wikiLookup || !key.matches(e) || !Gui.inSkyBlock()) {
         return true;
      }
      Slot sl = hovered(s);
      if (sl == null || sl.getItem().isEmpty()) {
         return true;
      }
      open(sl.getItem());
      return false;
   }

   static String page(ItemStack st) {
      String id = Gui.sbId(st);
      String name = null;
      if (!id.isEmpty()) {
         try {
            name = Data.name(id);
         } catch (Throwable ignored) {
         }
      }
      if (name == null || name.isBlank()) {
         name = Gui.name(st).replaceAll("[✪➊➋➌➍➎⚚✦]", "").replaceAll("^\\[Lvl \\d+] ", "").trim();
      }
      return name;
   }

   static void open(ItemStack st) {
      long now = System.currentTimeMillis();
      if (now - lastAt < 1000L) {
         return;
      }
      lastAt = now;
      String name = page(st);
      if (name.isEmpty()) {
         return;
      }
      String url = "https://hypixel-skyblock.fandom.com/wiki/Special:Search?query=" + URLEncoder.encode(name, StandardCharsets.UTF_8) + "&go=Go";
      try {
         net.skynet.compat.Mc.openUri(url);
         Fx.msg("§d[SkyNet]", "§7Opening wiki: §f" + name);
      } catch (Throwable t) {
         Fx.msg("§d[SkyNet]", "§cCould not open the browser.");
      }
   }
}
