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
import net.skynet.Fmt;
import net.skynet.common.Fx;

/** Taste (Standard F4) über einem Item: SkyBlock-Wiki im Browser öffnen. */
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
      open(page(st));
   }

   /** Seite mit genau diesem Namen, sonst die Suche. Das Wiki ist im April 2026 von Fandom hierher umgezogen. */
   public static void open(String name) {
      long now = System.currentTimeMillis();
      if (name.isEmpty() || now - lastAt < 1000L) {
         return;
      }
      lastAt = now;
      try {
         net.skynet.compat.Mc.openUri("https://hypixelskyblock.minecraft.wiki/w/Special:Search?search=" + URLEncoder.encode(name, StandardCharsets.UTF_8) + "&go=Go");
         Fx.msg("§d[SkyNet]", Fmt.tr("§7Öffne Wiki: §f", "§7Opening wiki: §f") + name);
      } catch (Throwable t) {
         Fx.msg("§d[SkyNet]", Fmt.tr("§cDer Browser ließ sich nicht öffnen.", "§cCould not open the browser."));
      }
   }
}
